package com.aio.configuracion

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.aio.datos.Rutas
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.Properties

/**
 * Las claves se guardan solo en esta PC (claves.properties en la carpeta de datos de AIO); nunca se suben. Cada
 * prueba llama al servicio con la clave y solo mira si responde que es válida.
 */
object AlmacenClaves {
    private val archivo get() = Rutas.archivo("claves.properties")

    /** Sube con cada cambio guardado: Cuentas y las fuentes de descarga muestran las mismas claves a la vez. */
    var version by androidx.compose.runtime.mutableIntStateOf(0)
        private set

    fun cargar(): Map<ServicioClave, Clave> {
        val p = Properties()
        runCatching { archivo.inputStream().use { p.load(it) } }
        return ServicioClave.entries.mapNotNull { s ->
            val v = p.getProperty(s.name)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val estado = runCatching { EstadoClave.valueOf(p.getProperty(s.name + ".estado") ?: "") }.getOrDefault(EstadoClave.SinClave)
            s to Clave(v, if (estado == EstadoClave.Probando) EstadoClave.SinClave else estado)
        }.toMap()
    }

    fun guardar(claves: Map<ServicioClave, Clave>) {
        val p = Properties()
        for ((s, c) in claves) if (c.valor.isNotBlank()) {
            p.setProperty(s.name, c.valor)
            p.setProperty(s.name + ".estado", c.estado.name)
        }
        runCatching { archivo.outputStream().use { p.store(it, "Claves de servicios de AIO (solo en esta PC)") } }
        version++
    }
}

/** Lo que haya copiado en el portapapeles (texto), sin espacios a los lados. */
fun textoDelPortapapeles(): String? = runCatching {
    Toolkit.getDefaultToolkit().systemClipboard.getData(DataFlavor.stringFlavor) as? String
}.getOrNull()?.trim()?.takeIf { it.isNotEmpty() }

/**
 * Pegar en IGDB: pide dos datos. El primer pegado es el Client ID; el segundo, el Client Secret (quedan como
 * «id:secreto»). En los demás servicios, lo pegado reemplaza la clave.
 */
fun pegarEn(s: ServicioClave, actual: String, pegado: String): String =
    if (!s.dosCampos) pegado
    else if (actual.isEmpty() || actual.contains(':') && actual.substringAfter(':').isNotEmpty()) "$pegado:"
    else actual.removeSuffix(":") + ":" + pegado

private val cliente: HttpClient by lazy { HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NORMAL).build() }

private fun cod(v: String) = URLEncoder.encode(v, Charsets.UTF_8)

/** Prueba la clave con el servicio: true si la acepta. */
suspend fun probarClave(s: ServicioClave, clave: String): Boolean = withContext(Dispatchers.IO) {
    if (clave.isBlank()) return@withContext false
    fun get(url: String, vararg cabeceras: Pair<String, String>): HttpResponse<String> {
        val b = HttpRequest.newBuilder(URI(url)).timeout(Duration.ofSeconds(15)).header("User-Agent", "AIO").GET()
        cabeceras.forEach { (k, v) -> b.header(k, v) }
        return cliente.send(b.build(), HttpResponse.BodyHandlers.ofString())
    }
    runCatching {
        when (s) {
            ServicioClave.SteamGridDB -> get("https://www.steamgriddb.com/api/v2/search/autocomplete/hades", "Authorization" to "Bearer $clave")
                .let { it.statusCode() == 200 && it.body().contains("\"success\":true") }
            ServicioClave.SteamWeb -> get("https://api.steampowered.com/ISteamWebAPIUtil/GetSupportedAPIList/v1/?key=${cod(clave)}").statusCode() == 200
            ServicioClave.Igdb -> {
                val id = clave.substringBefore(':')
                val secreto = clave.substringAfter(':', "")
                if (secreto.isEmpty()) false
                else {
                    val pedido = HttpRequest.newBuilder(URI("https://id.twitch.tv/oauth2/token?client_id=${cod(id)}&client_secret=${cod(secreto)}&grant_type=client_credentials"))
                        .timeout(Duration.ofSeconds(15)).POST(HttpRequest.BodyPublishers.noBody()).build()
                    cliente.send(pedido, HttpResponse.BodyHandlers.ofString()).let { it.statusCode() == 200 && it.body().contains("access_token") }
                }
            }
            ServicioClave.OpenCritic -> get(
                "https://opencritic-api.p.rapidapi.com/game/hall-of-fame",
                "X-RapidAPI-Key" to clave, "X-RapidAPI-Host" to "opencritic-api.p.rapidapi.com",
            ).statusCode() == 200
            ServicioClave.MdbList -> get("https://api.mdblist.com/user?apikey=${cod(clave)}").statusCode() == 200
            // la clave de la API (v3) va en la dirección; el token de lectura (v4, largo) va en la cabecera
            ServicioClave.Tmdb -> (if (clave.length > 60) get("https://api.themoviedb.org/3/configuration", "Authorization" to "Bearer $clave")
            else get("https://api.themoviedb.org/3/configuration?api_key=${cod(clave)}")).statusCode() == 200
            // el Client Secret solo se comprueba al conectar la cuenta
            ServicioClave.Trakt -> clave.substringAfter(':', "").isNotEmpty() && get("https://api.trakt.tv/movies/trending?limit=1", "trakt-api-version" to "2", "trakt-api-key" to clave.substringBefore(':')).statusCode() == 200
            ServicioClave.TorBox -> get("https://api.torbox.app/v1/api/user/me", "Authorization" to "Bearer $clave")
                .let { it.statusCode() == 200 && it.body().contains("\"success\":true") }
            ServicioClave.RealDebrid -> get("https://api.real-debrid.com/rest/1.0/user", "Authorization" to "Bearer $clave").statusCode() == 200
            ServicioClave.AllDebrid -> get("https://api.alldebrid.com/v4/user?agent=AIO&apikey=${cod(clave)}", "Authorization" to "Bearer $clave")
                .let { it.statusCode() == 200 && it.body().contains("\"status\":\"success\"") }
        }
    }.getOrDefault(false)
}
