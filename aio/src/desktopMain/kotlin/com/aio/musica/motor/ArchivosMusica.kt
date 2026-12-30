package com.aio.musica.motor

import com.aio.musica.CancionMusica
import java.io.File
import java.io.RandomAccessFile
import java.net.ProxySelector
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

/*
 * Lo que Música escribe en disco: dónde va cada canción, bajar el audio tal cual (sin recomprimir) y la portada en
 * WebP de 600 px.
 */
object ArchivosMusica {
    private val Prohibidos = Regex("""[<>:"/\\|?*\u0000-\u001F]""")
    private val Reservados = setOf("CON", "PRN", "AUX", "NUL") + (1..9).flatMap { listOf("COM$it", "LPT$it") }

    /** Un nombre que Windows acepta («AC/DC: Live?» → «AC_DC_ Live_»), de hasta [maximo] letras. */
    fun nombreSeguro(s: String, maximo: Int = 80): String {
        var n = s.replace(Prohibidos, "_").trim().trimEnd('.', ' ').take(maximo).trim().trimEnd('.', ' ')
        if (n.isEmpty()) n = "_"
        if (n.uppercase() in Reservados) n = "_$n"
        return n
    }

    /** «<carpeta>\<artista>\<álbum>\<título>.<ext>» (sin álbum: «Sencillos»). Si ya existe otro archivo, agrega « (2)». */
    fun destino(carpeta: File, c: CancionMusica, extension: String): File {
        val artista = nombreSeguro(c.artistas.firstOrNull()?.nombre ?: "Desconocido")
        val album = nombreSeguro(c.album ?: "Sencillos")
        val dir = File(File(carpeta, artista), album)
        val base = nombreSeguro(c.titulo)
        var f = File(dir, "$base.$extension")
        var n = 2
        while (f.exists()) { f = File(dir, "$base ($n).$extension"); n++ }
        return f
    }

    /** La letra va junto a la canción, con el mismo nombre («Luces de neón.lrc»). */
    fun letraJunto(audio: File): File = File(audio.parentFile, audio.nameWithoutExtension + ".lrc")

    /** La portada: «portada.webp» del álbum, o «<título>.webp» si no es de un álbum. */
    fun portadaJunto(audio: File, c: CancionMusica): File =
        if (c.album != null) File(audio.parentFile, "portada.webp") else File(audio.parentFile, audio.nameWithoutExtension + ".webp")

    private val cliente: HttpClient by lazy {
        HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(20))
            .proxy(ProxySelector.getDefault()).build()
    }

    /**
     * Baja [url] a [destino] por pedazos de [pedazo] bytes (YouTube corta las descargas sin rango a la velocidad de
     * reproducción). Primero a «.part»; si se corta, sigue desde donde iba. [avance] recibe (bajado, total).
     * Los bytes se guardan tal cual llegan: no se recomprime nada.
     */
    fun bajar(
        url: String,
        cabeceras: Map<String, String>,
        tamano: Long,
        destino: File,
        cancelado: () -> Boolean = { false },
        pedazo: Long = 4L * 1024 * 1024,
        avance: (Long, Long) -> Unit = { _, _ -> },
    ) {
        destino.parentFile?.mkdirs()
        val parte = File(destino.parentFile, destino.name + ".part")
        var total = tamano
        RandomAccessFile(parte, "rw").use { raf ->
            var hecho = raf.length()
            raf.seek(hecho)
            var intentos = 0
            while (total <= 0 || hecho < total) {
                if (cancelado()) throw InterruptedException("Descarga cancelada")
                val fin = hecho + pedazo - 1
                val b = HttpRequest.newBuilder(URI(url)).timeout(Duration.ofSeconds(40)).GET()
                cabeceras.forEach { (k, v) -> b.header(k, v) }
                b.header("Range", "bytes=$hecho-${if (total > 0) minOf(fin, total - 1) else fin}")
                val r = runCatching { cliente.send(b.build(), HttpResponse.BodyHandlers.ofInputStream()) }.getOrElse { e ->
                    if (++intentos > 4) throw e
                    Thread.sleep(800L * intentos)
                    null
                } ?: continue
                when (r.statusCode()) {
                    206, 200 -> {
                        if (total <= 0) {
                            total = r.headers().firstValue("Content-Range").map { it.substringAfterLast('/').toLongOrNull() ?: -1L }.orElse(-1L)
                                .takeIf { it > 0 } ?: r.headers().firstValueAsLong("Content-Length").orElse(-1L).let { if (r.statusCode() == 200) it else -1L }
                        }
                        if (r.statusCode() == 200 && hecho > 0) { raf.setLength(0); raf.seek(0); hecho = 0 }
                        val buf = ByteArray(64 * 1024)
                        var leidos = 0L
                        r.body().use { ent ->
                            while (true) {
                                if (cancelado()) throw InterruptedException("Descarga cancelada")
                                val n = ent.read(buf)
                                if (n < 0) break
                                raf.write(buf, 0, n)
                                hecho += n
                                leidos += n
                                avance(hecho, total)
                            }
                        }
                        intentos = 0
                        // sin tamaño conocido y nada más que leer: terminó
                        if (leidos == 0L || (total <= 0 && leidos < pedazo)) break
                        if (r.statusCode() == 200) break
                    }
                    416 -> break
                    else -> {
                        r.body().close()
                        throw java.io.IOException("YouTube respondió ${r.statusCode()} al bajar el audio.")
                    }
                }
            }
        }
        if (destino.exists()) destino.delete()
        if (!parte.renameTo(destino)) parte.copyTo(destino, overwrite = true).also { parte.delete() }
    }

    /**
     * Baja (o lee) una imagen y la guarda como WebP de hasta [lado] px; false si no se pudo. Se pide del tamaño que se guarda
     * (la que traía la búsqueda era de 120 px y así se quedaba la portada de las canciones descargadas); si ese no existe, la
     * que se tenía.
     */
    fun guardarPortadaWebp(origen: String, destino: File, lado: Int = 600): Boolean {
        val grande = com.aio.ui.direccionNitida(origen, lado, lado)
        return (grande != origen && guardarUna(grande, destino, lado)) || guardarUna(origen, destino, lado)
    }

    /** El lado mayor de la imagen guardada en [f] (solo lee su encabezado); 0 si no se puede. */
    fun ladoDe(f: File): Int = runCatching {
        org.jetbrains.skia.Codec.makeFromData(org.jetbrains.skia.Data.makeFromBytes(f.readBytes())).use { maxOf(it.imageInfo.width, it.imageInfo.height) }
    }.getOrDefault(0)

    private fun guardarUna(origen: String, destino: File, lado: Int): Boolean = runCatching {
        val bytes = if (origen.startsWith("http", true)) {
            val r = cliente.send(HttpRequest.newBuilder(URI(origen)).timeout(Duration.ofSeconds(20)).GET().build(), HttpResponse.BodyHandlers.ofByteArray())
            if (r.statusCode() !in 200..299) return@runCatching false
            r.body()
        } else File(origen).readBytes()
        guardarWebp(bytes, destino, lado)
    }.getOrDefault(false)

    fun guardarWebp(bytes: ByteArray, destino: File, lado: Int = 600): Boolean = runCatching {
        val img = org.jetbrains.skia.Image.makeFromEncoded(bytes)
        // las miniaturas de YouTube vienen en 16:9 con barras: se recorta el cuadro del centro
        val l = minOf(img.width, img.height).toFloat()
        val sx = (img.width - l) / 2f
        val sy = (img.height - l) / 2f
        val t = minOf(lado.toFloat(), l).toInt().coerceAtLeast(1)
        val sup = org.jetbrains.skia.Surface.makeRasterN32Premul(t, t)
        sup.canvas.drawImageRect(
            img, org.jetbrains.skia.Rect.makeXYWH(sx, sy, l, l), org.jetbrains.skia.Rect.makeWH(t.toFloat(), t.toFloat()),
            org.jetbrains.skia.SamplingMode.MITCHELL, null, true,
        )
        val datos = sup.makeImageSnapshot().encodeToData(org.jetbrains.skia.EncodedImageFormat.WEBP, 80) ?: return@runCatching false
        destino.parentFile?.mkdirs()
        // primero a un archivo aparte: si ya había portada, nunca queda a medias mientras se lee
        val parte = File(destino.path + ".part")
        parte.writeBytes(datos.bytes)
        java.nio.file.Files.move(parte.toPath(), destino.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        true
    }.getOrDefault(false)

    /** Bytes de todo lo que hay en [f] (archivo o carpeta). */
    fun tamano(f: File): Long = if (f.isFile) f.length() else f.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    /** Borra [f] y las carpetas que queden vacías hacia arriba, sin pasar de [raiz]. */
    fun borrarYLimpiar(f: File, raiz: File) {
        f.delete()
        var d = f.parentFile
        val r = raiz.canonicalFile
        while (d != null && d.canonicalFile != r && d.canonicalPath.startsWith(r.canonicalPath) && (d.list()?.isEmpty() == true)) {
            d.delete()
            d = d.parentFile
        }
    }
}
