package com.aio.video

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import com.sun.jna.Library
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.ptr.PointerByReference
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ImageInfo

/*
 * Video con libmpv dibujado dentro de Compose, sin ventana propia.
 *
 * Por qué así (y no una ventana de mpv encima de AIO, ni el reproductor de Cine):
 * - El reproductor de Cine es la interfaz HTML sobre WebView2 con su propia ventana nativa (player_bridge.dll): solo
 *   existe en Windows, trae sus controles de película y no se puede poner debajo de «Mantén A para saltar» ni del
 *   mensaje de bienvenida que AIO dibuja encima.
 * - Una ventana de mpv (o su `wid` dentro del HWND de la ventana de AIO) tendría que ir sobre la de Compose, que pinta con
 *   Skia: el orden de capas, el foco del teclado y el control dependen del sistema.
 * - La API de dibujo por software de libmpv (`mpv_render_context` con «sw») le pide a mpv cada cuadro en memoria y
 *   AIO lo dibuja como cualquier imagen: el video queda en la misma capa que el resto de la interfaz, el control y el
 *   teclado siguen llegando a AIO, y es la misma libmpv-2.dll que ya trae Cine (cada instancia es independiente).
 *   El costo es procesador (mpv escala el cuadro a ≤ 1280 px de ancho); para un video de arranque corto es poco.
 */

@Suppress("FunctionName")
internal interface LibMpvVideo : Library {
    fun mpv_create(): Pointer?
    fun mpv_initialize(ctx: Pointer): Int
    fun mpv_set_option_string(ctx: Pointer, name: String, data: String): Int
    fun mpv_set_property_string(ctx: Pointer, name: String, data: String): Int
    fun mpv_get_property_string(ctx: Pointer, name: String): Pointer?
    fun mpv_command(ctx: Pointer, args: Array<String?>): Int
    fun mpv_wait_event(ctx: Pointer, timeout: Double): Pointer
    fun mpv_wakeup(ctx: Pointer)
    fun mpv_free(data: Pointer)
    fun mpv_terminate_destroy(ctx: Pointer)
    fun mpv_render_context_create(res: PointerByReference, mpv: Pointer, params: Pointer): Int
    fun mpv_render_context_update(rc: Pointer): Long
    fun mpv_render_context_render(rc: Pointer, params: Pointer): Int
    fun mpv_render_context_free(rc: Pointer)
    fun mpv_render_context_set_update_callback(rc: Pointer, aviso: AvisoCuadro?, dato: Pointer?)
}

/** mpv avisa que hay algo nuevo que dibujar (desde un hilo suyo: aquí no se le puede llamar). */
internal fun interface AvisoCuadro : com.sun.jna.Callback { fun hay(dato: Pointer?) }

/** Lo que dice mpv de cómo va el video. */
enum class EstadoVideo { SinIniciar, Cargando, Reproduciendo, Terminado, Fallo }

/**
 * Un video de mpv dibujado por software. [rutaLibreria] da la ruta de libmpv-2.dll (la de Cine); null o si no carga:
 * [disponible] es false. [opcionesExtra]: opciones de mpv de más (las pruebas usan «ao=null»).
 *
 * Los estados son de Compose: [fotograma] (el último cuadro, ya del tamaño de [tamano]), [posicionMs], [duracionMs],
 * [estado] y [mensaje] (por qué falló).
 */
class VideoMpv(
    private val rutaLibreria: () -> String?,
    private val opcionesExtra: Map<String, String> = emptyMap(),
) {
    private var lib: LibMpvVideo? = null
    private var ctx: Pointer? = null
    private var render: Pointer? = null
    private var hiloEventos: Thread? = null
    private var hiloCuadros: Thread? = null
    @Volatile private var vivo = false
    @Volatile private var sinLibreria = false
    @Volatile private var anchoPedido = 1280
    @Volatile private var altoPedido = 720

    var fotograma by mutableStateOf<ImageBitmap?>(null)
        private set
    var posicionMs by mutableStateOf(0L)
        private set
    var duracionMs by mutableStateOf(0L)
        private set
    var estado by mutableStateOf(EstadoVideo.SinIniciar)
        private set
    var mensaje by mutableStateOf<String?>(null)
        private set
    /** Se dibujó al menos un cuadro del video abierto (no un fotograma negro de espera). */
    var hayImagen by mutableStateOf(false)
        private set

    /** Llegó al final y se quedó en su último cuadro (solo con «keep-open»). */
    var enElFinal by mutableStateOf(false)
        private set

    val disponible: Boolean get() = iniciar() != null

    /** El tamaño en que mpv entrega cada cuadro (con barras negras si el video no es de esa proporción). */
    fun tamano(ancho: Int, alto: Int) {
        anchoPedido = ancho.coerceIn(16, 1920) and 1.inv()
        altoPedido = alto.coerceIn(16, 1080) and 1.inv()
    }

    @Synchronized
    private fun iniciar(): Pointer? {
        ctx?.let { return it }
        if (sinLibreria) return null
        sinLibreria = true
        val candidatos = listOfNotNull(rutaLibreria(), "libmpv-2.dll", "libmpv.so.2", "libmpv.so", "libmpv.2.dylib", "mpv")
        val l = candidatos.firstNotNullOfOrNull { ruta ->
            runCatching { Native.load(ruta, LibMpvVideo::class.java, mapOf(Library.OPTION_STRING_ENCODING to "UTF-8")) }.getOrNull()
        } ?: return null
        val c = l.mpv_create() ?: return null
        // sin ventana, sin teclas ni scripts de mpv, sin la configuración del usuario de mpv
        val opciones = linkedMapOf(
            "config" to "no", "terminal" to "no", "idle" to "yes", "vo" to "libmpv",
            // decodifica la tarjeta de video si puede (y copia el cuadro); si no, el procesador, como siempre
            "hwdec" to "auto-copy-safe", "osc" to "no",
            "input-default-bindings" to "no", "input-vo-keyboard" to "no", "load-scripts" to "no", "ytdl" to "no",
            "keep-open" to "no", "audio-client-name" to "AIO", "scale" to "bilinear", "dscale" to "bilinear", "cscale" to "bilinear",
            "sub" to "no", "sid" to "no", "volume-max" to "100", "volume" to "60", "loop-file" to "no",
        )
        (opciones + opcionesExtra).forEach { (k, v) -> l.mpv_set_option_string(c, k, v) }
        if (l.mpv_initialize(c) < 0) { l.mpv_terminate_destroy(c); return null }
        // el dibujo por software: «sw»
        val tipo = Memory(3).apply { setString(0, "sw") }
        val params = Memory(32).apply {
            setInt(0, 1); setPointer(8, tipo) // MPV_RENDER_PARAM_API_TYPE
            setInt(16, 0); setPointer(24, null)
        }
        val rc = PointerByReference()
        if (l.mpv_render_context_create(rc, c, params) < 0 || rc.value == null) { l.mpv_terminate_destroy(c); return null }
        lib = l
        ctx = c
        render = rc.value
        vivo = true
        sinLibreria = false
        runCatching { l.mpv_render_context_set_update_callback(rc.value, avisoCuadro, null) }
        hiloEventos = Thread({ bucleEventos(l, c) }, "aio-video-eventos").apply { isDaemon = true; start() }
        hiloCuadros = Thread({ bucleCuadros(l, rc.value) }, "aio-video-cuadros").apply { isDaemon = true; start() }
        return c
    }

    private val hayCuadro = java.util.concurrent.Semaphore(0)
    /** Se guarda aquí para que Java no la recoja mientras mpv la usa. */
    private val avisoCuadro = AvisoCuadro { hayCuadro.release() }

    /** Duerme hasta que mpv avise (o un rato, por si un aviso se perdió). En pausa no gasta nada. */
    private fun esperarCuadro() { hayCuadro.tryAcquire(200, java.util.concurrent.TimeUnit.MILLISECONDS); hayCuadro.drainPermits() }

    private fun poner(nombre: String, valor: String) {
        val c = iniciar() ?: return
        lib?.mpv_set_property_string(c, nombre, valor)
    }

    private fun leer(l: LibMpvVideo, c: Pointer, nombre: String): String? {
        val p = l.mpv_get_property_string(c, nombre) ?: return null
        return try { p.getString(0, "UTF-8") } finally { l.mpv_free(p) }
    }

    /** Una propiedad de mpv, para las pruebas. */
    internal fun propiedad(nombre: String): String? = ctx?.let { c -> lib?.let { leer(it, c, nombre) } }

    /** Abre [ruta] y suena a [volumen] (0 a 100). Devuelve false si no hay libmpv. */
    fun abrir(ruta: String, volumen: Int, inicioPorciento: Int = 0, /** El sonido, si viene aparte. */ audio: String? = null, subtitulos: String? = null): Boolean {
        val c = iniciar() ?: run { estado = EstadoVideo.Fallo; mensaje = "No se encontró libmpv para el video."; return false }
        hayImagen = false
        enElFinal = false
        fotograma = null
        posicionMs = 0
        duracionMs = 0
        mensaje = null
        estado = EstadoVideo.Cargando
        poner("volume", volumen.coerceIn(0, 100).toString())
        poner("start", if (inicioPorciento > 0) "$inicioPorciento%" else "none")
        // «change-list … append» no parte la dirección en sus dos puntos
        for ((lista, url) in listOf("audio-files" to audio, "sub-files" to subtitulos)) {
            lib?.mpv_command(c, arrayOf("change-list", lista, "clr", "", null))
            if (url != null) lib?.mpv_command(c, arrayOf("change-list", lista, "append", url, null))
        }
        lib?.mpv_command(c, arrayOf("loadfile", ruta, "replace", null))
        return true
    }

    fun volumen(v: Int) = poner("volume", v.coerceIn(0, 100).toString())
    fun pausar(pausa: Boolean) = poner("pause", if (pausa) "yes" else "no")

    /** Otra vez desde el principio, sin volver a abrirlo. */
    fun volverAlInicio() {
        val c = ctx ?: return
        lib?.mpv_command(c, arrayOf("seek", "0", "absolute", null))
        pausar(false)
    }

    /**
     * Salta [ms] adelante o atrás, dentro de lo que ya bajó: en los tráileres de Steam (HLS), un salto más allá lo mandaba al
     * final. Con [adelantarDescarga], en unos segundos está casi todo.
     */
    fun saltar(ms: Long) {
        val c = ctx ?: return
        val l = lib ?: return
        val va = leer(l, c, "time-pos")?.toDoubleOrNull() ?: return
        val hasta = leer(l, c, "demuxer-cache-time")?.toDoubleOrNull() ?: return
        val a = (va + ms / 1000.0).coerceAtMost(hasta - 1).coerceAtLeast(0.0)
        if (ms > 0 && a <= va) return
        l.mpv_command(c, arrayOf("seek", a.toString(), "absolute", null))
    }

    /** Baja lo que falta del video en lugar de solo unos segundos: para poder saltar en él. */
    fun adelantarDescarga() { poner("cache-secs", "300"); poner("demuxer-max-bytes", "96MiB"); poner("demuxer-max-back-bytes", "96MiB") }

    /** true: llena el cuadro aunque se recorte; false: el video entero. */
    fun llenar(si: Boolean) = poner("panscan", if (si) "1.0" else "0.0")

    /** Le pone el sonido de [url] a lo que ya corre (se abrió sin él). Espera a que abra: fuera de la interfaz. */
    fun agregarAudio(url: String) {
        val c = ctx ?: return
        lib?.mpv_command(c, arrayOf("audio-add", url, "select", null))
    }

    fun detener() {
        val c = ctx ?: return
        lib?.mpv_command(c, arrayOf("stop", null))
        if (estado != EstadoVideo.Fallo) estado = EstadoVideo.Terminado
    }

    fun cerrar() {
        vivo = false
        val c = ctx ?: return
        val l = lib ?: return
        ctx = null
        runCatching { l.mpv_wakeup(c) }
        hayCuadro.release()
        runCatching { hiloCuadros?.join(1500) }
        runCatching { hiloEventos?.join(1500) }
        render?.let { runCatching { l.mpv_render_context_set_update_callback(it, null, null) }; runCatching { l.mpv_render_context_free(it) } }
        render = null
        runCatching { l.mpv_terminate_destroy(c) }
    }

    private fun bucleEventos(l: LibMpvVideo, c: Pointer) {
        var ultimoAviso = 0L
        while (vivo) {
            val ev = l.mpv_wait_event(c, 0.1)
            when (ev.getInt(0)) {
                1 -> return // SHUTDOWN
                8 -> estado = EstadoVideo.Reproduciendo // FILE_LOADED
                7 -> { // END_FILE: mpv_event_end_file { int reason; int error; … }
                    val datos = ev.getPointer(16)
                    val motivo = datos?.getInt(0) ?: -1
                    val error = datos?.getInt(4) ?: 0
                    when (motivo) {
                        0 -> estado = EstadoVideo.Terminado // EOF
                        4 -> { estado = EstadoVideo.Fallo; mensaje = mensajeError(error) }
                        else -> if (estado == EstadoVideo.Cargando || estado == EstadoVideo.Reproduciendo) estado = EstadoVideo.Terminado
                    }
                }
            }
            val ahora = System.currentTimeMillis()
            if (estado == EstadoVideo.Reproduciendo && ahora - ultimoAviso >= 100) {
                ultimoAviso = ahora
                leer(l, c, "time-pos")?.toDoubleOrNull()?.let { posicionMs = (it * 1000).toLong() }
                if (opcionesExtra["keep-open"] == "yes") enElFinal = leer(l, c, "eof-reached") == "yes"
                leer(l, c, "duration")?.toDoubleOrNull()?.let { duracionMs = (it * 1000).toLong() }
            }
        }
    }

    private companion object { const val CuadrosQueSeGuardan = 8 }

    /** Pide cada cuadro nuevo a mpv, lo copia a una imagen y la deja en [fotograma]. */
    private fun bucleCuadros(l: LibMpvVideo, rc: Pointer?) {
        rc ?: return
        var buffer: Memory? = null
        // el mismo para todos los cuadros (Skia hace su copia): antes eran 3.7 MB nuevos por cuadro
        var bytes = ByteArray(0)
        val recientes = ArrayDeque<Bitmap>()
        var ancho = 0
        var alto = 0
        val tam = Memory(8)
        val paso = Memory(8)
        val formato = Memory(8).apply { setString(0, "bgr0") }
        while (vivo) {
            // MPV_RENDER_UPDATE_FRAME = 1: hay un cuadro nuevo
            val bandera = l.mpv_render_context_update(rc)
            if (bandera and 1L == 0L) { esperarCuadro(); continue }
            if (estado != EstadoVideo.Reproduciendo && estado != EstadoVideo.Cargando) { esperarCuadro(); continue }
            val w = anchoPedido
            val h = altoPedido
            if (buffer == null || w != ancho || h != alto) {
                ancho = w; alto = h
                buffer = Memory(w.toLong() * h * 4)
                bytes = ByteArray(w * h * 4)
            }
            tam.setInt(0, w); tam.setInt(4, h)
            paso.setLong(0, w.toLong() * 4)
            val params = Memory(16L * 5).apply {
                setInt(0, 17); setPointer(8, tam)       // SW_SIZE
                setInt(16, 18); setPointer(24, formato) // SW_FORMAT
                setInt(32, 19); setPointer(40, paso)    // SW_STRIDE
                setInt(48, 20); setPointer(56, buffer)  // SW_POINTER
                setInt(64, 0); setPointer(72, null)
            }
            if (l.mpv_render_context_render(rc, params) < 0) continue
            buffer.read(0, bytes, 0, bytes.size)
            // «bgr0»: el cuarto byte viene en cero; se pone opaco para que ninguna conversión lo tome por transparente
            var i = 3
            while (i < bytes.size) { bytes[i] = -1; i += 4 }
            val mapa = Bitmap().apply { installPixels(ImageInfo(w, h, ColorType.BGRA_8888, ColorAlphaType.OPAQUE), bytes, w * 4); setImmutable() }
            fotograma = mapa.asComposeImageBitmap()
            // cada cuadro ocupa 3.7 MB fuera de lo que Java ve: si se le dejan a ella, se juntan cientos de MB antes de que los suelte.
            // Se cierran aquí, ya que hay otros más nuevos (el que se está dibujando nunca es tan viejo)
            recientes.addLast(mapa)
            if (recientes.size > CuadrosQueSeGuardan) recientes.removeFirst().close()
            hayImagen = true
        }
    }

    private fun mensajeError(codigo: Int): String = when (codigo) {
        -13 -> "No se pudo abrir el video."
        -16, -17 -> "El video no se puede leer."
        else -> "No se pudo reproducir el video (error $codigo de mpv)."
    }
}
