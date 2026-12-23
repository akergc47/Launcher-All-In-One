package com.aio.actualizar

import com.aio.juegos.motor.Http
import com.aio.juegos.motor.HttpException
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest
import org.json.JSONObject

/** Un archivo publicado: su nombre, cuánto pesa y su huella SHA-256. */
class PaqueteAio(val archivo: String, val bytes: Long, val sha256: String)

/**
 * Lo que dice aio-version.json de la última versión publicada. [cambios]: el paquete chico para quien tiene cada una de las
 * versiones anteriores (número → paquete); sirve igual para la portable y la instalada.
 */
class PublicacionAio(
    val numero: Int, val commit: String, val fecha: String, val notas: List<String>, val portable: PaqueteAio?, val instalador: PaqueteAio?,
    val cambios: Map<Int, PaqueteAio> = emptyMap(),
) {
    fun para(i: Instalacion): PaqueteAio? = when (i) { is Instalacion.Portable -> portable; is Instalacion.Instalada -> instalador; Instalacion.NoSePuede -> null }

    companion object {
        /** Los únicos nombres que se aceptan: lo que venga con otro no se descarga. */
        const val Portable = "AIO-Windows-x64-portable.zip"
        const val Instalador = "AIO-Windows-x64-instalador.msi"
        fun nombreCambios(desde: Int, numero: Int) = "AIO-cambios-$desde-a-$numero.zip"

        /** Lanza IllegalArgumentException si no es lo que publica el workflow. */
        fun leer(texto: String): PublicacionAio {
            val o = JSONObject(texto)
            fun paquete(x: JSONObject, nombre: String): PaqueteAio {
                val sha = x.optString("sha256").lowercase()
                require(x.optString("archivo") == nombre && x.optLong("bytes") > 0 && Regex("[0-9a-f]{64}").matches(sha)) { "aio-version.json no es válido ($nombre)" }
                return PaqueteAio(nombre, x.getLong("bytes"), sha)
            }
            fun paquete(clave: String, nombre: String): PaqueteAio? = o.optJSONObject(clave)?.let { paquete(it, nombre) }
            val numero = o.optInt("numero")
            require(numero > 0) { "aio-version.json no trae número" }
            val notas = o.optJSONArray("notas")?.let { a -> (0 until a.length()).map { a.optString(it).trim() } }.orEmpty().filter { it.isNotEmpty() }.take(8)
            // sin estos (o con uno mal escrito) se baja la completa
            val cambios = o.optJSONArray("cambios")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) } }.orEmpty()
                .mapNotNull { x -> val desde = x.optInt("desde"); runCatching { desde to paquete(x, nombreCambios(desde, numero)) }.getOrNull() }.filter { it.first in 1 until numero }.toMap()
            return PublicacionAio(numero, o.optString("commit"), o.optString("fecha"), notas, paquete("portable", Portable), paquete("instalador", Instalador), cambios)
        }
    }
}

/** De dónde salen las actualizaciones (las pruebas ponen otra). Todo bloquea: en IO. */
interface FuenteActualizaciones {
    /** La última publicada; null: el repositorio todavía no publica ninguna. */
    fun ultima(): PublicacionAio?
    /** Descarga [paquete] de la publicación [numero] en [destino]; [avance] recibe los bytes que lleva. */
    fun descargar(numero: Int, paquete: PaqueteAio, destino: File, cancelado: () -> Boolean, avance: (Long) -> Unit)
}

/**
 * Las publicaciones de github.com/akergc47/Launcher-All-In-One, y de ningún otro lado: la dirección la arma AIO (nunca sale de
 * aio-version.json), siempre por HTTPS, y si GitHub manda a su almacén tiene que ser *.githubusercontent.com.
 */
object PublicacionesGithub : FuenteActualizaciones {
    private const val Repo = "https://github.com/akergc47/Launcher-All-In-One"

    /** ¿Es una dirección a la que puede ir la descarga? */
    internal fun permitida(u: URI): Boolean = u.scheme == "https" && u.userInfo == null && (u.port == -1 || u.port == 443) &&
        u.host.orEmpty().lowercase().let { (it == "github.com" && u.path.startsWith("/akergc47/Launcher-All-In-One/releases/", ignoreCase = true)) || it.endsWith(".githubusercontent.com") }

    /** La dirección que sigue después de [aqui] (una redirección relativa vale). Lanza si sale de GitHub. */
    internal fun siguiente(aqui: URI, destino: String?): URI {
        val u = runCatching { aqui.resolve(destino ?: throw IOException("GitHub no dijo a dónde ir")) }.getOrElse { throw IOException("Dirección de descarga no válida") }
        if (!permitida(u)) throw IOException("La descarga salía de GitHub (${u.host}): se canceló")
        return u
    }

    private fun abrir(url: String): HttpURLConnection {
        var u = URI(url)
        repeat(6) {
            if (!permitida(u)) throw IOException("Dirección no permitida")
            val c = u.toURL().openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false
            c.connectTimeout = 15_000
            c.readTimeout = 30_000
            c.setRequestProperty("User-Agent", "AIO-Launcher")
            val estado = try { c.responseCode } catch (e: IOException) { c.disconnect(); throw e }
            if (estado in 300..399) { val a = c.getHeaderField("Location"); c.disconnect(); u = siguiente(u, a) }
            else if (estado !in 200..299) { c.disconnect(); throw HttpException(estado, "GitHub contestó $estado") }
            else return c
        }
        throw IOException("Demasiadas redirecciones")
    }

    override fun ultima(): PublicacionAio? {
        val c = try { abrir("$Repo/releases/latest/download/aio-version.json") } catch (e: HttpException) { if (e.status == 404) return null else throw e }
        try {
            val texto = c.inputStream.use { it.readNBytes(256 * 1024) }.toString(Charsets.UTF_8)
            return try { PublicacionAio.leer(texto) } catch (e: Exception) { throw IOException("No se entendió la versión publicada", e) }
        } finally { c.disconnect() }
    }

    override fun descargar(numero: Int, paquete: PaqueteAio, destino: File, cancelado: () -> Boolean, avance: (Long) -> Unit) {
        val c = abrir("$Repo/releases/download/aio-$numero/${paquete.archivo}")
        try {
            c.inputStream.use { entrada ->
                destino.outputStream().use { salida ->
                    val pedazo = ByteArray(128 * 1024)
                    var van = 0L
                    while (true) {
                        if (cancelado()) throw IOException("Descarga cancelada")
                        val n = entrada.read(pedazo)
                        if (n < 0) break
                        van += n
                        if (van > paquete.bytes) throw IOException("El archivo pesa más de lo que dice la publicación")
                        salida.write(pedazo, 0, n)
                        avance(van)
                    }
                }
            }
        } finally { c.disconnect() }
    }
}

/** ¿[f] es exactamente [p]? (tamaño y SHA-256). */
internal fun esElPaquete(f: File, p: PaqueteAio): Boolean = f.isFile && f.length() == p.bytes && huellaDe(f) == p.sha256

/** SHA-256 de [f], en minúsculas. */
internal fun huellaDe(f: File): String {
    val d = MessageDigest.getInstance("SHA-256")
    f.inputStream().use { e -> val b = ByteArray(128 * 1024); while (true) { val n = e.read(b); if (n < 0) break; d.update(b, 0, n) } }
    return d.digest().joinToString("") { "%02x".format(it) }
}
