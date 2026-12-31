package com.aio.musica.motor

import com.aio.juegos.motor.Http
import com.aio.musica.LetraLeida
import com.aio.musica.leerLetra
import com.aio.musica.normalizar
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

/**
 * Letras de LRCLIB (https://lrclib.net): servicio público, gratis y sin clave, con letras sincronizadas (LRC) y, en
 * algunas, por palabra. Se pide la canción exacta (título, artista, álbum, duración) y, si no está, se busca y se
 * elige la de duración más parecida. Bloquea: se llama desde un hilo de fondo.
 */
object ClienteLrclib {
    private const val Base = "https://lrclib.net/api"
    // LRCLIB pide un User-Agent que diga qué programa es
    private val cabeceras = mapOf("User-Agent" to "AIO-Launcher (musica; https://lrclib.net)")

    /** La letra (sincronizada si hay, si no simple); null si LRCLIB no la tiene o es instrumental. */
    fun buscar(titulo: String, artista: String, album: String?, duracionSeg: Int?): LetraLeida? {
        val titulo2 = limpiarTitulo(titulo)
        val exacta = runCatching {
            val q = Http.query(
                mapOf(
                    "track_name" to titulo2, "artist_name" to artista, "album_name" to album,
                    "duration" to duracionSeg?.takeIf { it > 0 }?.toString(),
                ),
            )
            val r = Http.request("$Base/get?$q", headers = cabeceras, timeoutMs = 15_000)
            if (r.status == 200) JSONObject(r.body) else null
        }.getOrNull()
        exacta?.let { letraDe(it) }?.let { return it }
        val lista = runCatching {
            val r = Http.request("$Base/search?" + Http.query(mapOf("track_name" to titulo2, "artist_name" to artista)), headers = cabeceras, timeoutMs = 15_000)
            if (r.status == 200) JSONArray(r.body) else null
        }.getOrNull() ?: return null
        return mejor(lista, titulo2, artista, duracionSeg)?.let { letraDe(it) }
    }

    /** Busca letras que contengan [texto] en el título, el artista o el álbum (LRCLIB no busca dentro de la letra). */
    fun buscarTexto(texto: String): List<JSONObject> = runCatching {
        val r = Http.request("$Base/search?" + Http.query(mapOf("q" to texto)), headers = cabeceras, timeoutMs = 15_000)
        if (r.status != 200) emptyList() else JSONArray(r.body).let { a -> List(a.length()) { a.getJSONObject(it) } }
    }.getOrDefault(emptyList())

    /** La letra [id] de LRCLIB (la que elegiste a mano); null si ya no está o no hay red. */
    fun porId(id: Long): LetraLeida? = runCatching {
        val r = Http.request("$Base/get/$id", headers = cabeceras, timeoutMs = 15_000)
        if (r.status == 200) letraDe(JSONObject(r.body)) else null
    }.getOrNull()

    /** La de LRCLIB que mejor se parece (mismo título y artista, duración a menos de 4 s). */
    internal fun mejor(lista: JSONArray, titulo: String, artista: String, duracionSeg: Int?): JSONObject? {
        val t = normalizar(titulo)
        val a = normalizar(artista)
        return List(lista.length()) { lista.getJSONObject(it) }
            .filter { !it.optBoolean("instrumental") && (it.optString("syncedLyrics").isNotBlank() || it.optString("plainLyrics").isNotBlank()) }
            .map { o ->
                var puntos = 0.0
                if (normalizar(o.optString("trackName")) == t) puntos += 3
                else if (normalizar(o.optString("trackName")).contains(t)) puntos += 1.5
                val ar = normalizar(o.optString("artistName"))
                if (ar == a) puntos += 3 else if (ar.contains(a) || a.contains(ar)) puntos += 1.5
                if (duracionSeg != null && duracionSeg > 0) {
                    val d = abs(o.optDouble("duration", 0.0) - duracionSeg)
                    puntos += if (d <= 2) 2.0 else if (d <= 4) 1.0 else -2.0
                }
                if (o.optString("syncedLyrics").isNotBlank()) puntos += 1
                o to puntos
            }
            .filter { it.second >= 3 }
            .maxByOrNull { it.second }?.first
    }

    internal fun letraDe(o: JSONObject): LetraLeida? {
        if (o.optBoolean("instrumental")) return null
        val sinc = o.optString("syncedLyrics").takeIf { it.isNotBlank() && o.opt("syncedLyrics") != JSONObject.NULL }
        val simple = o.optString("plainLyrics").takeIf { it.isNotBlank() && o.opt("plainLyrics") != JSONObject.NULL }
        val l = leerLetra(sinc ?: simple ?: return null)
        return l.takeIf { it.lineas.isNotEmpty() }
    }

    /** «Luces de neón (Remastered 2011)» → «Luces de neón»; «… (feat. X)» igual. */
    internal fun limpiarTitulo(t: String): String =
        t.replace(Regex("""\s*[(\[](?:[^)\]]*(?:remaster|remasterizad|official|oficial|video|audio|lyric|letra|feat\.|ft\.|en vivo|live)[^)\]]*)[)\]]""", RegexOption.IGNORE_CASE), "")
            .trim()
}
