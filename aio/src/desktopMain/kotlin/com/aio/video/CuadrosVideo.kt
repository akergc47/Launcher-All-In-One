package com.aio.video

import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import java.io.File
import java.util.PriorityQueue
import java.util.Locale

/**
 * Cuadros sueltos de una película mientras se ve en el reproductor de Cine: la miniatura al recorrer la barra, las de los
 * capítulos y las muestras del recorte automático.
 *
 * Es otra instancia de libmpv, sin ventana ni sonido y en pausa: salta al cuadro clave más cercano, guarda un JPG pequeño en
 * [carpeta] y espera el siguiente pedido. No toca al reproductor que se está viendo. Abre la fuente la primera vez que se le
 * pide algo, no antes. Todo corre en su propio hilo; los avisos salen de ahí (quien los usa pasa al hilo de la interfaz).
 */
class CuadrosVideo(private val rutaLibreria: () -> String?, private val carpeta: File) {
    /** Lo que se pide: [clave] la pone quien lo pide y [prioridad] menor va primero. */
    private class Pedido(val clave: String, val ms: Long, val prioridad: Int, val numero: Long, val alTener: (File?) -> Unit)

    private val candado = Object()
    private val pedidos = PriorityQueue<Pedido>(compareBy<Pedido> { it.prioridad }.thenBy { it.numero })
    private var numero = 0L
    private var hilo: Thread? = null
    @Volatile private var cerrado = false

    private var fuente: String? = null
    private var cabeceras: List<String> = emptyList()
    @Volatile private var generacion = 0

    /** Pone la película ([cabeceras]: «Nombre: valor»). Lo pedido de la anterior se olvida. */
    fun poner(url: String, cabeceras: List<String>) = synchronized(candado) {
        if (url == fuente && cabeceras == this.cabeceras) return@synchronized
        fuente = url
        this.cabeceras = cabeceras
        generacion++
        pedidos.clear()
        candado.notifyAll()
    }

    /**
     * Pide el cuadro de [ms]. Si [clave] ya estaba pedida, este lo reemplaza (al recorrer la barra solo importa el último).
     * [alTener] recibe null si no se pudo.
     */
    fun pedir(clave: String, ms: Long, prioridad: Int = 1, alTener: (File?) -> Unit) {
        synchronized(candado) {
            if (cerrado || fuente == null) return
            pedidos.removeAll { it.clave == clave }
            pedidos += Pedido(clave, ms, prioridad, numero++, alTener)
            if (hilo == null) hilo = Thread(::trabajar, "aio-cuadros-video").apply { isDaemon = true; priority = Thread.MIN_PRIORITY; start() }
            candado.notifyAll()
        }
    }

    /** Olvida lo pedido con [clave] que aún no empieza. */
    fun olvidar(clave: String) = synchronized(candado) { pedidos.removeAll { it.clave == clave } }

    fun cerrar() = synchronized(candado) {
        cerrado = true
        pedidos.clear()
        candado.notifyAll()
    }

    private fun trabajar() {
        var lib: LibMpvVideo? = null
        var ctx: Pointer? = null
        var abierta = -1
        var fallas = 0
        carpeta.mkdirs()
        try {
            while (true) {
                val p = synchronized(candado) {
                    while (!cerrado && pedidos.isEmpty()) candado.wait()
                    if (cerrado) return
                    pedidos.poll()
                }
                val g = generacion
                if (ctx == null || abierta != g) {
                    if (abierta != g) fallas = 0
                    if (fallas >= 2) { p.alTener(null); continue }
                    ctx?.let { c -> lib?.mpv_terminate_destroy(c) }
                    val (url, lineas) = synchronized(candado) { fuente to cabeceras }
                    val l = lib ?: cargar().also { lib = it }
                    ctx = if (l != null && url != null) abrir(l, url, lineas) else null
                    abierta = g
                    if (ctx == null) { fallas++; if (l == null) fallas = 2; p.alTener(null); continue }
                }
                val archivo = File(carpeta, "c-$g-${p.numero}.jpg")
                val bien = sacar(lib!!, ctx!!, p.ms, archivo)
                if (!bien) fallas++
                if (g == generacion && !cerrado) p.alTener(archivo.takeIf { bien })
            }
        } catch (_: InterruptedException) {
        } finally {
            ctx?.let { c -> runCatching { lib?.mpv_terminate_destroy(c) } }
            carpeta.listFiles()?.forEach { it.delete() }
            carpeta.delete()
        }
    }

    private fun cargar(): LibMpvVideo? = listOfNotNull(rutaLibreria(), "libmpv-2.dll", "libmpv.so.2", "libmpv.so", "libmpv.2.dylib", "mpv")
        .firstNotNullOfOrNull { ruta -> runCatching { Native.load(ruta, LibMpvVideo::class.java, mapOf(Library.OPTION_STRING_ENCODING to "UTF-8")) }.getOrNull() }

    private fun abrir(l: LibMpvVideo, url: String, lineas: List<String>): Pointer? {
        val c = l.mpv_create() ?: return null
        linkedMapOf(
            "config" to "no", "terminal" to "no", "load-scripts" to "no", "ytdl" to "no", "osc" to "no",
            "vo" to "null", "ao" to "null", "aid" to "no", "sid" to "no", "pause" to "yes", "keep-open" to "yes",
            // solo cuadros clave, sin adornos y sin leer por delante: lo más rápido y lo que menos descarga
            "hr-seek" to "no", "hwdec" to "no", "vd-lavc-skiploopfilter" to "all", "vd-lavc-fast" to "yes", "vd-lavc-threads" to "4",
            "demuxer-readahead-secs" to "0", "demuxer-max-bytes" to "8MiB", "demuxer-max-back-bytes" to "0", "cache" to "no",
            "vf" to "lavfi=[scale=$Ancho:-2:flags=fast_bilinear]",
            "screenshot-format" to "jpg", "screenshot-jpeg-quality" to "82", "screenshot-high-bit-depth" to "no",
        ).forEach { (k, v) -> l.mpv_set_option_string(c, k, v) }
        if (lineas.isNotEmpty()) l.mpv_set_option_string(c, "http-header-fields", lineas.joinToString(",") { it.replace("\\", "\\\\").replace(",", "\\,") })
        if (l.mpv_initialize(c) < 0 || l.mpv_command(c, arrayOf("loadfile", url, null)) < 0 || !esperar(l, c, 20_000)) {
            l.mpv_terminate_destroy(c)
            return null
        }
        // el HDR sin convertir se ve deslavado: se le devuelve algo de contraste y color
        val gamma = l.mpv_get_property_string(c, "video-params/gamma")?.let { p -> try { p.getString(0) } finally { l.mpv_free(p) } }
        if (gamma == "pq" || gamma == "hlg") l.mpv_set_property_string(c, "vf", "lavfi=[scale=$Ancho:-2:flags=fast_bilinear,eq=contrast=1.35:saturation=1.7:gamma=1.15]")
        return c
    }

    private fun sacar(l: LibMpvVideo, c: Pointer, ms: Long, archivo: File): Boolean {
        // lo que haya quedado en la cola es de antes de este salto
        while (l.mpv_wait_event(c, 0.0).getInt(0) != 0) Unit
        if (l.mpv_command(c, arrayOf("seek", String.format(Locale.ROOT, "%.3f", ms / 1000.0), "absolute+keyframes", null)) < 0) return false
        if (!esperar(l, c, 8_000)) return false
        return l.mpv_command(c, arrayOf("screenshot-to-file", archivo.absolutePath, "video", null)) >= 0 && archivo.length() > 0
    }

    /** Hasta que el cuadro esté listo (MPV_EVENT_PLAYBACK_RESTART); false si falla o tarda más de [ms]. */
    private fun esperar(l: LibMpvVideo, c: Pointer, ms: Long): Boolean {
        val fin = System.nanoTime() + ms * 1_000_000
        while (System.nanoTime() < fin && !cerrado) when (l.mpv_wait_event(c, 0.1).getInt(0)) {
            21 -> return true
            1, 7 -> return false // SHUTDOWN, END_FILE
        }
        return false
    }

    companion object { const val Ancho = 480 }
}
