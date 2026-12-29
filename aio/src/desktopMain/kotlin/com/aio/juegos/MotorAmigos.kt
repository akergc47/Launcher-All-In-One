package com.aio.juegos

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.aio.juegos.motor.Friend
import com.aio.juegos.motor.FriendPlatform
import com.aio.juegos.motor.FriendStatus
import com.aio.juegos.motor.Game
import com.aio.juegos.motor.GameSource
import com.aio.juegos.motor.Http
import com.aio.juegos.motor.SteamFriends
import com.aio.juegos.motor.tiendas.SteamLibrary
import java.nio.file.Files
import java.nio.file.Path
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Lo que tiene un amigo de un juego: sus minutos (0 si lo tiene sin jugar). */
internal data class AmigoTiene(val amigo: String, val minutos: Long)

/** Cuántos logros llevas de los que tiene un juego. */
internal data class LogrosJuego(val tuyos: Int, val total: Int)

/**
 * Amigos de Steam (Steam Web API con tu clave y tu cuenta de la PC): quiénes son, si están en línea o jugando, y qué
 * juegos tiene cada uno con sus horas (solo de los que tienen su biblioteca pública). Se guarda en Amigos.json y se
 * renueva cada [cada] milisegundos; los estados (en línea, jugando) cada vez que se pide.
 */
internal class MotorAmigos(private val carpeta: Path, private val cada: Long = 12 * 3_600_000L) {
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val archivo: Path get() = carpeta.resolve("Amigos.json")

    var amigos by mutableStateOf<List<Friend>>(emptyList())
        private set
    /** App de Steam → quién la tiene. */
    var porJuego by mutableStateOf<Map<String, List<AmigoTiene>>>(emptyMap())
        private set
    var aviso by mutableStateOf<String?>(null)
        private set
    /** Ya se leyó tu lista de amigos alguna vez (aunque esté vacía). */
    var leida by mutableStateOf(false)
        private set
    private var bibliotecasMs = 0L
    @Volatile private var buscando = false

    fun cargar() = runCatching {
        if (!Files.isRegularFile(archivo)) return@runCatching
        val (a, p, ms) = leer(JSONObject(Files.readString(archivo)))
        amigos = a
        porJuego = p
        bibliotecasMs = ms
        leida = true
    }

    /**
     * Pide los amigos y, si toca, sus bibliotecas. [clave]: la de Steam Web API; [idSteam]: tu cuenta (si está vacía,
     * la última cuenta que abrió Steam en esta PC).
     */
    fun actualizar(clave: String, idSteam: String = "", forzar: Boolean = false) {
        if (buscando || clave.isBlank()) return
        buscando = true
        alcance.launch {
            try {
                val id = idSteam.ifBlank { miCuenta().orEmpty() }
                if (id.isBlank()) {
                    withContext(Dispatchers.Main) { aviso = "No se encontró tu cuenta de Steam en esta PC" }
                    return@launch
                }
                val lista = runCatching { SteamFriends.fetch(clave, id) }.getOrElse { e ->
                    withContext(Dispatchers.Main) { aviso = e.message }
                    return@launch
                }.sortedBy { it.name.lowercase() }
                withContext(Dispatchers.Main) { amigos = lista; aviso = null; leida = true }
                val ahora = System.currentTimeMillis()
                var mapa = porJuego
                if (forzar || ahora - bibliotecasMs > cada) {
                    val nuevo = HashMap<String, MutableList<AmigoTiene>>()
                    for (a in lista.take(MaxAmigos)) {
                        com.aio.sistema.Jugando.esperar()
                        val juegos = runCatching { juegosDe(clave, a.id) }.getOrNull() ?: continue
                        juegos.forEach { (app, min) -> nuevo.getOrPut(app) { ArrayList() } += AmigoTiene(a.id, min) }
                        delay(150)
                    }
                    mapa = nuevo.mapValues { (_, v) -> v.sortedByDescending { it.minutos } }
                    bibliotecasMs = ahora
                }
                withContext(Dispatchers.Main) { porJuego = mapa }
                runCatching {
                    Files.createDirectories(carpeta)
                    Files.writeString(archivo, escribir(lista, mapa, bibliotecasMs).toString())
                }
            } finally {
                buscando = false
            }
        }
    }

    /** Lee lo guardado y, cada 10 minutos, renueva quién está en línea (y las bibliotecas cuando toca). */
    fun iniciar(clave: () -> String) {
        cargar()
        alcance.launch {
            delay(20_000)
            while (true) {
                com.aio.sistema.Jugando.esperar()
                val c = runCatching(clave).getOrDefault("")
                if (c.isNotBlank()) withContext(Dispatchers.Main) { actualizar(c) }
                delay(10 * 60_000L)
            }
        }
    }

    fun detener() = alcance.cancel()

    companion object {
        /** Hasta cuántos amigos se leen sus bibliotecas (una consulta por amigo). */
        const val MaxAmigos = 100

        /** La última cuenta que abrió Steam en esta PC (null: no hay Steam). */
        fun miCuenta(): String? = SteamLibrary.findRoot()?.let { r -> SteamLibrary.users(r).maxByOrNull { u -> if (u.mostRecent) Long.MAX_VALUE else u.timestamp }?.steamId64 }?.takeIf { it.isNotBlank() }

        /** Tus logros de un juego de Steam; null: no tiene, tu perfil es privado o no contestó. Bloquea: en IO. */
        fun logrosDe(clave: String, idSteam: String, app: String): LogrosJuego? = runCatching {
            leerLogros(Http.getJson("https://api.steampowered.com/ISteamUserStats/GetPlayerAchievements/v1/?" + Http.query(mapOf("key" to clave, "steamid" to idSteam, "appid" to app))))
        }.getOrNull()

        fun leerLogros(json: JSONObject): LogrosJuego? {
            val a = json.optJSONObject("playerstats")?.optJSONArray("achievements")?.takeIf { it.length() > 0 } ?: return null
            return LogrosJuego((0 until a.length()).count { a.optJSONObject(it)?.optInt("achieved") == 1 }, a.length())
        }

        /** Los juegos de un amigo con sus minutos; vacío si su biblioteca es privada. */
        fun juegosDe(clave: String, idAmigo: String): List<Pair<String, Long>> {
            val json = Http.getJson(
                "https://api.steampowered.com/IPlayerService/GetOwnedGames/v1/?" +
                    Http.query(mapOf("key" to clave, "steamid" to idAmigo, "include_played_free_games" to "1")),
            )
            return leerJuegos(json)
        }

        fun leerJuegos(json: JSONObject): List<Pair<String, Long>> {
            val juegos = json.optJSONObject("response")?.optJSONArray("games") ?: return emptyList()
            return (0 until juegos.length()).mapNotNull { i ->
                val g = juegos.optJSONObject(i) ?: return@mapNotNull null
                val app = g.optLong("appid", -1).takeIf { it > 0 } ?: return@mapNotNull null
                app.toString() to g.optLong("playtime_forever", 0L)
            }
        }

        fun escribir(amigos: List<Friend>, porJuego: Map<String, List<AmigoTiene>>, ms: Long): JSONObject = JSONObject()
            .put("bibliotecasMs", ms)
            .put(
                "amigos",
                JSONArray(amigos.map { a ->
                    JSONObject().put("id", a.id).put("nombre", a.name).putOpt("avatar", a.avatarUrl)
                        .put("estado", a.status.name).putOpt("jugando", a.activity)
                }),
            )
            .put(
                "juegos",
                JSONObject(porJuego.mapValues { (_, v) -> JSONArray(v.map { JSONObject().put("a", it.amigo).put("m", it.minutos) }) }),
            )

        fun leer(json: JSONObject): Triple<List<Friend>, Map<String, List<AmigoTiene>>, Long> {
            val a = json.optJSONArray("amigos") ?: JSONArray()
            val amigos = (0 until a.length()).mapNotNull { i ->
                val o = a.optJSONObject(i) ?: return@mapNotNull null
                Friend(
                    FriendPlatform.STEAM, o.optString("id"), o.optString("nombre"), o.optString("avatar").takeIf { it.isNotBlank() },
                    // lo guardado no dice si siguen en línea: hasta la próxima consulta, desconectados
                    FriendStatus.OFFLINE, null, null,
                )
            }.filter { it.id.isNotBlank() }
            val j = json.optJSONObject("juegos") ?: JSONObject()
            val porJuego = j.keySet().associateWith { app ->
                val l = j.optJSONArray(app) ?: JSONArray()
                (0 until l.length()).mapNotNull { k -> l.optJSONObject(k)?.let { AmigoTiene(it.optString("a"), it.optLong("m")) } }
            }
            return Triple(amigos, porJuego, json.optLong("bibliotecasMs", 0L))
        }
    }
}

/** La app de Steam de un juego (la suya o la que se le encontró). */
internal val Game.appSteam: String?
    get() = steamAppId?.takeIf { it.isNotBlank() } ?: sourceId.takeIf { source == GameSource.STEAM && it.isNotEmpty() && it.all(Char::isDigit) }

/** Los amigos que tienen [g], con su nombre, en el orden de más horas. */
internal fun MotorAmigos.deJuego(g: Game): List<Pair<Friend, AmigoTiene>> {
    val app = g.appSteam ?: return emptyList()
    val porId = amigos.associateBy { it.id }
    return porJuego[app].orEmpty().mapNotNull { t -> porId[t.amigo]?.let { it to t } }
}

/** Colores de los avatares de los amigos (los del primer inicio para el color principal). */
private val ColoresAmigo = listOf(0xFFE5484D, 0xFF2F7BFF, 0xFF3FCF8E, 0xFFF5A524, 0xFF7C5CFF, 0xFFEC4899, 0xFF00B8D9, 0xFFFF7A45)
    .map { androidx.compose.ui.graphics.Color(it) }

/** Un color fijo por amigo. */
internal fun colorAmigo(id: String): androidx.compose.ui.graphics.Color = ColoresAmigo[Math.floorMod(id.hashCode(), ColoresAmigo.size)]

/** Las iniciales de quienes tienen [g], para su portada. */
internal fun MotorAmigos.enPortada(g: Game): List<AmigoJuego> = deJuego(g).map { (f, _) -> AmigoJuego(f.name, colorAmigo(f.id)) }
