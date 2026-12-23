package com.aio.cine.pantallas

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/*
 * «Enviar a pantalla»: la película de esta PC en otra pantalla de la casa. Un servidor HTTP chico le da el video a quien lo pida en la
 * red local, porque la otra pantalla no puede abrir la dirección de aquí: pide cabeceras, es de un archivo o la descarga esta PC (P2P).
 *
 * Solo en la red de la casa: escucha en la dirección local de esta PC (nunca en todas), no abre puertos en el módem y rechaza a quien
 * no venga de una dirección privada. Nada se comparte hasta que eliges un destino, y se apaga al cerrar la película.
 */

/** Lo que se envía. [url]: http(s) o un archivo (file:/// o su ruta). [cabeceras]: las que pide su servidor. */
data class FlujoCompartido(
    val titulo: String, val url: String, val cabeceras: Map<String, String> = emptyMap(), val duracionMs: Long = 0, val posicionMs: Long = 0, val subtitulo: SubtituloCompartido? = null,
)

/** Un subtítulo externo (.srt, .vtt); los que vienen dentro del video los lee el receptor. */
data class SubtituloCompartido(val url: String, val idioma: String = "es", val cabeceras: Map<String, String> = emptyMap())

/** Las direcciones de esta PC en redes de casa. */
object RedLocal {
    /** ¿Es de una red de casa? (10.x, 172.16-31.x, 192.168.x). */
    fun esLocal(a: InetAddress): Boolean = a is Inet4Address && a.isSiteLocalAddress

    /** La que usa Windows para salir a la red, primero; luego las demás (sin las de máquinas virtuales). null: no hay red. */
    fun direccion(): Inet4Address? {
        // no manda nada: solo pregunta por dónde saldría
        val deSalida = runCatching { DatagramSocket().use { it.connect(InetAddress.getByName("192.0.2.1"), 9); it.localAddress } }.getOrNull()
        val todas = direcciones()
        return todas.firstOrNull { it == deSalida } ?: todas.firstOrNull()
    }

    private val Virtual = Regex("virtualbox|vmware|hyper-v|vethernet|wsl|docker|loopback|vpn|tap-|tailscale|zerotier", RegexOption.IGNORE_CASE)

    fun direcciones(): List<Inet4Address> = runCatching {
        NetworkInterface.getNetworkInterfaces().toList().filter { it.isUp && !it.isLoopback && !it.isPointToPoint }
            .sortedBy { if (Virtual.containsMatchIn("${it.name} ${it.displayName}")) 1 else 0 }
            .flatMap { it.inetAddresses.toList() }.filterIsInstance<Inet4Address>().filter(::esLocal)
    }.getOrDefault(emptyList())
}

/** El rango pedido («bytes=0-», «bytes=100-199», «bytes=-500») dentro de [total] bytes; null: no lo hay o no se entiende. */
internal fun rangoDe(cabecera: String?, total: Long): LongRange? {
    val m = Regex("""^bytes=(\d*)-(\d*)$""").find(cabecera?.trim() ?: return null) ?: return null
    val (a, b) = m.destructured
    return when {
        a.isEmpty() && b.isEmpty() -> null
        a.isEmpty() -> (total - b.toLong()).coerceAtLeast(0) until total
        else -> a.toLong()..minOf(b.toLongOrNull() ?: (total - 1), total - 1)
    }
}

/** El servidor de una película. [direccion]: la de esta PC en la red local. [alPedir]: alguien empezó a verla (su dirección). */
class ServidorFlujo(val direccion: InetAddress, puertoPreferido: Int = 8765, private val alPedir: (InetAddress) -> Unit = {}) : AutoCloseable {
    @Volatile var flujo: FlujoCompartido? = null
        private set
    /** Lo que identifica al video en su dirección: corto para escribirlo con el control de la tele, y nuevo cada vez. */
    @Volatile var codigo = nuevoCodigo()
        private set

    private val hilos: ExecutorService = Executors.newCachedThreadPool { r -> Thread(r, "enviar-a-pantalla").apply { isDaemon = true } }
    private val http: HttpServer = runCatching { HttpServer.create(InetSocketAddress(direccion, puertoPreferido), 0) }.getOrElse { HttpServer.create(InetSocketAddress(direccion, 0), 0) }
    private val cliente: HttpClient = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).followRedirects(HttpClient.Redirect.ALWAYS).connectTimeout(Duration.ofSeconds(15)).build()
    /** Las partes de una lista HLS (cada una con su número). */
    private val partes = ConcurrentHashMap<Int, String>()
    private val numeros = ConcurrentHashMap<String, Int>()

    val base: String get() = "http://${direccion.hostAddress}:${http.address.port}"
    val enlace: String get() = "$base/$codigo"
    /** Una lista .m3u que le dice a VLC en qué segundo empezar. */
    val enlaceDesdeAqui: String get() = "$base/$codigo.m3u"
    val enlaceSubtitulo: String? get() = flujo?.subtitulo?.let { "$base/$codigo.srt" }

    init {
        http.executor = hilos
        http.createContext("/") { x -> atender(x) }
        http.start()
    }

    fun poner(f: FlujoCompartido) {
        // la misma película sigue en su dirección (cambió la posición o el subtítulo)
        if (f.url != flujo?.url) { codigo = nuevoCodigo(); partes.clear(); numeros.clear(); medido = null }
        flujo = f
    }

    /** Otras rutas (la descripción y el catálogo para que la otra pantalla encuentre a AIO sola). */
    fun ruta(r: String, hacer: (HttpExchange) -> Unit) { http.createContext(r) { x -> cuidar(x) { hacer(x) } } }

    override fun close() { http.stop(0); hilos.shutdownNow() }

    private fun cuidar(x: HttpExchange, hacer: () -> Unit) {
        try {
            if (!RedLocal.esLocal(x.remoteAddress.address) && !x.remoteAddress.address.isLoopbackAddress) { x.sendResponseHeaders(403, -1); return }
            hacer()
        } catch (_: IOException) {
            // la otra pantalla cortó (adelantó o cerró): es lo normal
        } catch (_: Exception) {
            runCatching { x.sendResponseHeaders(502, -1) }
        } finally { x.close() }
    }

    private fun atender(x: HttpExchange) = cuidar(x) {
        val f = flujo
        val ruta = x.requestURI.path.trimStart('/')
        when {
            f == null || x.requestMethod !in setOf("GET", "HEAD") -> x.sendResponseHeaders(if (f == null) 404 else 405, -1)
            ruta == codigo -> { if (x.requestMethod == "GET") alPedir(x.remoteAddress.address); video(x, f.url, f) }
            ruta == "$codigo.m3u" -> texto(x, "audio/x-mpegurl", listaDesde(f))
            ruta == "$codigo.srt" && f.subtitulo != null -> subtitulo(x, f.subtitulo)
            ruta.startsWith("$codigo/") -> partes[ruta.removePrefix("$codigo/").substringBefore('.').toIntOrNull() ?: -1]?.let { video(x, it, f) } ?: x.sendResponseHeaders(404, -1)
            else -> x.sendResponseHeaders(404, -1)
        }
    }

    internal fun listaDesde(f: FlujoCompartido): String = buildString {
        append("#EXTM3U\n#EXTINF:${if (f.duracionMs > 0) f.duracionMs / 1000 else -1},${f.titulo.replace('\n', ' ')}\n")
        if (f.posicionMs > 0) append("#EXTVLCOPT:start-time=${f.posicionMs / 1000}\n")
        append(enlace).append('\n')
    }

    // ───────────── El video ─────────────

    private fun video(x: HttpExchange, url: String, f: FlujoCompartido) {
        val archivo = archivoDe(url)
        x.responseHeaders.apply {
            set("Accept-Ranges", "bytes")
            // DLNA: que se puede adelantar y que se transmite al ritmo que se pida
            set("transferMode.dlna.org", "Streaming"); set("contentFeatures.dlna.org", RasgosDlna)
        }
        if (archivo != null) deArchivo(x, archivo) else deInternet(x, url, f.cabeceras)
    }

    private fun deArchivo(x: HttpExchange, a: File) {
        if (!a.isFile) { x.sendResponseHeaders(404, -1); return }
        val total = a.length()
        val pedido = x.requestHeaders.getFirst("Range")
        val r = rangoDe(pedido, total)
        x.responseHeaders.set("Content-Type", tipoDe(a.name))
        if (pedido != null && (r == null || r.first >= total || r.isEmpty())) { x.responseHeaders.set("Content-Range", "bytes */$total"); x.sendResponseHeaders(416, -1); return }
        val de = r ?: (0 until total)
        val largo = de.last - de.first + 1
        if (r != null) x.responseHeaders.set("Content-Range", "bytes ${de.first}-${de.last}/$total")
        if (x.requestMethod == "HEAD") { x.responseHeaders.set("Content-Length", "$largo"); x.sendResponseHeaders(if (r != null) 206 else 200, -1); return }
        x.sendResponseHeaders(if (r != null) 206 else 200, if (largo == 0L) -1 else largo)
        a.inputStream().use { e -> e.channel.position(de.first); copiar(e, x, largo) }
    }

    /** El tipo y el tamaño del video, para contestar HEAD (muchos servidores no lo aceptan). */
    private class Medida(val url: String, val tipo: String, val total: Long)
    @Volatile private var medido: Medida? = null

    private fun pedir(url: String, cabeceras: Map<String, String>, rango: String?): HttpResponse<InputStream> {
        val b = HttpRequest.newBuilder(URI(url)).timeout(Duration.ofSeconds(40)).GET()
        cabeceras.forEach { (k, v) -> if (k.lowercase() !in NoReenviar) runCatching { b.header(k, v) } }
        rango?.let { b.header("Range", it) }
        return cliente.send(b.build(), HttpResponse.BodyHandlers.ofInputStream())
    }

    private fun deInternet(x: HttpExchange, url: String, cabeceras: Map<String, String>) {
        val rango = x.requestHeaders.getFirst("Range")
        if (x.requestMethod == "HEAD") {
            val m = medido?.takeIf { it.url == url } ?: medir(url, cabeceras).also { medido = it }
            x.responseHeaders.set("Content-Type", m.tipo)
            if (m.total > 0) x.responseHeaders.set("Content-Length", "${m.total}")
            x.sendResponseHeaders(200, -1)
            return
        }
        val r = pedir(url, cabeceras, rango)
        r.body().use { cuerpo ->
            val tipo = r.headers().firstValue("content-type").orElse(null)
            if (r.statusCode() >= 400) { x.sendResponseHeaders(if (r.statusCode() == 416) 416 else 502, -1); return }
            if (esLista(url, tipo)) { lista(x, r.uri(), cuerpo.readNBytes(4 shl 20).decodeToString()); return }
            x.responseHeaders.set("Content-Type", tipoUtil(tipo, url))
            r.headers().firstValue("content-range").ifPresent { x.responseHeaders.set("Content-Range", it) }
            val largo = r.headers().firstValueAsLong("content-length").orElse(-1)
            x.sendResponseHeaders(r.statusCode(), if (largo > 0) largo else 0)
            copiar(cuerpo, x, if (largo > 0) largo else Long.MAX_VALUE)
        }
    }

    private fun medir(url: String, cabeceras: Map<String, String>): Medida = pedir(url, cabeceras, "bytes=0-0").let { r ->
        r.body().close()
        val total = r.headers().firstValue("content-range").map { it.substringAfterLast('/').toLongOrNull() ?: 0 }.orElseGet { if (r.statusCode() == 200) r.headers().firstValueAsLong("content-length").orElse(0) else 0 }
        Medida(url, tipoUtil(r.headers().firstValue("content-type").orElse(null), url), total)
    }

    private fun copiar(e: InputStream, x: HttpExchange, largo: Long) {
        val b = ByteArray(128 * 1024)
        var falta = largo
        x.responseBody.use { s ->
            while (falta > 0) {
                val n = e.read(b, 0, minOf(b.size.toLong(), falta).toInt())
                if (n < 0) break
                s.write(b, 0, n)
                falta -= n
            }
        }
    }

    // ───────────── HLS: la lista apunta a otras direcciones, que también pasan por aquí ─────────────

    private fun esLista(url: String, tipo: String?) = tipo?.contains("mpegurl", true) == true || url.substringBefore('?').endsWith(".m3u8", true)

    private fun lista(x: HttpExchange, de: URI, t: String) = texto(x, "application/vnd.apple.mpegurl", reescribir(t) { parte(de.resolve(it).toString()) })

    private fun parte(url: String): String {
        val n = numeros.computeIfAbsent(url) { numeros.size + 1 }
        partes[n] = url
        val ext = url.substringBefore('?').substringAfterLast('/').substringAfterLast('.', "").takeIf { it.length in 2..4 }?.let { ".$it" }.orEmpty()
        return "$base/$codigo/$n$ext"
    }

    // ───────────── Textos ─────────────

    private fun subtitulo(x: HttpExchange, s: SubtituloCompartido) {
        val b = archivoDe(s.url)?.readBytes() ?: pedir(s.url, s.cabeceras, null).body().use { it.readNBytes(8 shl 20) }
        texto(x, "text/srt; charset=utf-8", aSrt(b.decodeToString()))
    }

    internal fun texto(x: HttpExchange, tipo: String, t: String) {
        val b = t.encodeToByteArray()
        x.responseHeaders.set("Content-Type", tipo)
        if (x.requestMethod == "HEAD") { x.responseHeaders.set("Content-Length", "${b.size}"); x.sendResponseHeaders(200, -1) }
        else { x.sendResponseHeaders(200, b.size.toLong()); x.responseBody.use { it.write(b) } }
    }

    companion object {
        /** Se puede adelantar por bytes; lo envía el servidor; al ritmo que se pida. */
        const val RasgosDlna = "DLNA.ORG_OP=01;DLNA.ORG_CI=0;DLNA.ORG_FLAGS=01700000000000000000000000000000"
        private val NoReenviar = setOf("host", "connection", "content-length", "expect", "upgrade", "range", "accept-encoding", "transfer-encoding")
        private val Tipos = mapOf(
            "mp4" to "video/mp4", "m4v" to "video/mp4", "mkv" to "video/x-matroska", "webm" to "video/webm", "avi" to "video/x-msvideo", "mov" to "video/quicktime", "ts" to "video/mp2t", "m2ts" to "video/mp2t",
            "mpg" to "video/mpeg", "wmv" to "video/x-ms-wmv", "m3u8" to "application/vnd.apple.mpegurl", "aac" to "audio/aac", "vtt" to "text/vtt",
        )

        internal fun tipoDe(nombre: String): String = Tipos[nombre.substringBefore('?').substringAfterLast('.').lowercase()] ?: "video/mp4"

        /** El tipo que dice el servidor, si dice algo útil; si no, el de la extensión. */
        internal fun tipoUtil(tipo: String?, url: String): String = tipo?.takeIf { it.startsWith("video/") || it.startsWith("audio/") || it.startsWith("application/vnd") } ?: tipoDe(url)

        internal fun archivoDe(url: String): File? = when {
            url.startsWith("http://", true) || url.startsWith("https://", true) -> null
            url.startsWith("file:", true) -> runCatching { File(URI(url)) }.getOrElse { File(url.replaceFirst(Regex("^file:/{1,3}", RegexOption.IGNORE_CASE), "")) }
            else -> File(url)
        }

        /** Sin 0/o ni 1/l/i: se escribe con el control de la tele. */
        private fun nuevoCodigo(): String { val r = java.security.SecureRandom(); return String(CharArray(5) { "abcdefghjkmnpqrstuvwxyz23456789"[r.nextInt(31)] }) }

        /** Una lista HLS con cada dirección cambiada por [nueva] (también las de URI="…" de las llaves y los audios). */
        internal fun reescribir(t: String, nueva: (String) -> String): String = t.lines().joinToString("\n") { l ->
            when {
                l.isBlank() -> l
                l.startsWith("#") -> Regex("""URI="([^"]+)"""").replace(l) { m -> if (m.groupValues[1].startsWith("data:")) m.value else "URI=\"${nueva(m.groupValues[1])}\"" }
                else -> nueva(l.trim())
            }
        }

        /** WebVTT a SRT (lo que leen las teles); lo que ya es SRT se queda igual. */
        internal fun aSrt(t: String): String {
            val s = t.removePrefix("\uFEFF").replace("\r\n", "\n")
            if (!s.startsWith("WEBVTT")) return s
            var n = 0
            return s.split(Regex("\n\n+")).drop(1).mapNotNull { b ->
                val l = b.lines(); val i = l.indexOfFirst { "-->" in it }
                if (i < 0) return@mapNotNull null
                fun hora(h: String) = h.trim().substringBefore(' ').let { if (it.count { c -> c == ':' } == 1) "00:$it" else it }.replace('.', ',')
                val (a, z) = l[i].split("-->")
                "${++n}\n${hora(a)} --> ${hora(z)}\n${l.drop(i + 1).joinToString("\n")}"
            }.joinToString("\n\n", postfix = "\n")
        }
    }
}
