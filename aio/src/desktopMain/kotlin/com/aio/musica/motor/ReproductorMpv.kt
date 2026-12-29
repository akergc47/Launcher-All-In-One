package com.aio.musica.motor

import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import org.json.JSONArray

/*
 * Audio de Música con libmpv, sin video y sin ventana.
 *
 * Por qué libmpv: AIO ya trae libmpv-2.dll para Cine (el flujo de Windows la baja fija y revisa su sha256), así que
 * no hay que empaquetar nada nuevo. Lee todo lo que hace falta (Opus/WebM y AAC/M4A de YouTube, y MP3, FLAC, OGG,
 * WMA, ALAC, WAV de «En mi PC»), abre direcciones de internet con sus cabeceras y adelanta dentro de ellas, cambia de
 * canción sin cortes, iguala el volumen (dynaudnorm) y elige la salida de audio (WASAPI). Con «vid=no», «vo=null» y
 * «force-window=no» no abre ninguna ventana. Java Sound solo lee WAV/AIFF (Opus y AAC pedirían ffmpeg u otros
 * decodificadores), JavaFX no lee Opus y VLC tendría que estar instalado.
 *
 * Cada instancia es un mpv propio, independiente del reproductor de Cine (libmpv admite varias en un proceso). La API
 * de cliente de mpv se puede llamar desde cualquier hilo; los eventos se leen en un hilo propio.
 */

@Suppress("FunctionName")
internal interface LibMpvAudio : Library {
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
}

/** Lo que avisa el reproductor (desde su hilo de eventos). */
interface OyenteReproductor {
    /** Cada ~250 ms mientras hay algo cargado. */
    fun alAvanzar(posicionMs: Long, duracionMs: Long, enPausa: Boolean, cargando: Boolean) {}
    /** Terminó la canción sola (fin del archivo). */
    fun alTerminar() {}
    /** No se pudo abrir o se cortó (dirección vencida, sin red, archivo dañado). */
    fun alFallar(mensaje: String) {}
}

/** Lo que el motor necesita del audio (el real es [ReproductorMpv]; las pruebas usan uno falso). */
interface Reproductor {
    val disponible: Boolean
    var oyente: OyenteReproductor?
    /** Abre [url] (dirección o ruta) con [cabeceras], empieza en [inicioMs] y suena (o queda en pausa con [pausado]). */
    fun abrir(url: String, cabeceras: Map<String, String> = emptyMap(), inicioMs: Long = 0, pausado: Boolean = false)
    fun pausar(pausa: Boolean)
    fun irA(ms: Long)
    fun volumen(v: Int)
    fun silencio(s: Boolean)
    fun detener()
    fun normalizar(si: Boolean)
    /** «auto» o el id de [salidas]. */
    fun salida(id: String)
    fun salidas(): List<Pair<String, String>>
    fun cerrar()
}

/**
 * libmpv solo audio. [rutaLibreria] da la ruta de libmpv-2.dll (la de Cine); null o si no carga: [disponible] es false
 * y nada suena (la sección lo dice).
 */
class ReproductorMpv(
    private val rutaLibreria: () -> String?,
    /** Opciones de mpv de más (las pruebas usan «ao=null»: sin tarjeta de sonido). */
    private val opcionesExtra: Map<String, String> = emptyMap(),
) : Reproductor {
    private var lib: LibMpvAudio? = null
    private var ctx: Pointer? = null
    private var hilo: Thread? = null
    @Volatile private var vivo = false
    @Volatile override var oyente: OyenteReproductor? = null
    @Volatile private var cargado = false
    @Volatile private var inicioPendiente: Long = 0
    @Volatile private var ultimoError: String? = null

    override val disponible: Boolean get() = iniciar() != null

    /** Ya se intentó cargar libmpv y no se pudo (no se vuelve a intentar en cada canción). */
    @Volatile private var sinLibreria = false

    @Synchronized
    private fun iniciar(): Pointer? {
        ctx?.let { return it }
        if (sinLibreria) return null
        sinLibreria = true
        val candidatos = listOfNotNull(rutaLibreria(), "libmpv-2.dll", "libmpv.so.2", "libmpv.so", "libmpv.2.dylib", "mpv")
        val l = candidatos.firstNotNullOfOrNull { ruta ->
            runCatching { Native.load(ruta, LibMpvAudio::class.java, mapOf(Library.OPTION_STRING_ENCODING to "UTF-8")) }.getOrNull()
        } ?: return null
        val c = l.mpv_create() ?: return null
        // solo audio, sin ventana, sin teclas ni scripts de mpv, sin configuración del usuario de mpv
        val opciones = linkedMapOf(
            "config" to "no", "terminal" to "no", "idle" to "yes", "vid" to "no", "vo" to "null", "force-window" to "no",
            "audio-display" to "no", "osc" to "no", "input-default-bindings" to "no", "input-vo-keyboard" to "no",
            "load-scripts" to "no", "ytdl" to "no", "keep-open" to "no", "cache" to "yes", "demuxer-max-bytes" to "32MiB",
            "demuxer-readahead-secs" to "30", "network-timeout" to "20", "audio-client-name" to "AIO",
            "gapless-audio" to "weak", "volume-max" to "100", "volume" to "70",
        )
        (opciones + opcionesExtra).forEach { (k, v) -> l.mpv_set_option_string(c, k, v) }
        if (l.mpv_initialize(c) < 0) { l.mpv_terminate_destroy(c); return null }
        lib = l
        ctx = c
        vivo = true
        sinLibreria = false
        pendientes.forEach { (k, v) -> l.mpv_set_property_string(c, k, v) }
        pendientes.clear()
        hilo = Thread({ bucle(l, c) }, "aio-musica-mpv").apply { isDaemon = true; start() }
        return c
    }

    /** Lo que se pidió (volumen, normalizar, salida…) antes de que hiciera falta libmpv: se pone al cargarla. */
    private val pendientes = LinkedHashMap<String, String>()

    /** Adelantar o detener no tienen sentido sin nada abierto: no cargan libmpv. */
    private fun comando(vararg args: String) {
        val c = ctx ?: return
        lib?.mpv_command(c, arrayOf(*args, null))
        lib?.mpv_wakeup(c)
    }

    /** libmpv pesa 115 MB: no se carga por un ajuste, solo al sonar la primera canción ([abrir]). */
    @Synchronized
    private fun poner(nombre: String, valor: String) {
        val c = ctx ?: run { pendientes[nombre] = valor; return }
        lib?.mpv_set_property_string(c, nombre, valor)
        lib?.mpv_wakeup(c)
    }

    private fun leer(l: LibMpvAudio, c: Pointer, nombre: String): String? {
        val p = l.mpv_get_property_string(c, nombre) ?: return null
        return try { p.getString(0, "UTF-8") } finally { l.mpv_free(p) }
    }

    override fun abrir(url: String, cabeceras: Map<String, String>, inicioMs: Long, pausado: Boolean) {
        iniciar() ?: run { oyente?.alFallar("No se encontró libmpv para el audio."); return }
        cargado = false
        ultimoError = null
        poner("user-agent", cabeceras["User-Agent"] ?: "Mozilla/5.0")
        // «Campo: valor» separados por comas (sin el User-Agent, que va aparte; un valor con coma no se puede mandar)
        poner("http-header-fields", cabeceras.filter { !it.key.equals("User-Agent", true) && ',' !in it.value }.entries.joinToString(",") { "${it.key}: ${it.value}" })
        inicioPendiente = inicioMs
        poner("start", if (inicioMs > 0) "+%.3f".format(java.util.Locale.US, inicioMs / 1000.0) else "none")
        poner("pause", if (pausado) "yes" else "no")
        comando("loadfile", url, "replace")
    }

    override fun pausar(pausa: Boolean) = poner("pause", if (pausa) "yes" else "no")
    override fun irA(ms: Long) = comando("seek", "%.3f".format(java.util.Locale.US, ms / 1000.0), "absolute")
    override fun volumen(v: Int) = poner("volume", v.coerceIn(0, 100).toString())
    override fun silencio(s: Boolean) = poner("mute", if (s) "yes" else "no")
    override fun detener() { cargado = false; comando("stop") }
    override fun normalizar(si: Boolean) = poner("af", if (si) "lavfi=[dynaudnorm=f=500:g=31:p=0.95]" else "")
    override fun salida(id: String) = poner("audio-device", id.ifBlank { "auto" })

    override fun salidas(): List<Pair<String, String>> {
        val c = iniciar() ?: return emptyList()
        val l = lib ?: return emptyList()
        val json = leer(l, c, "audio-device-list") ?: return emptyList()
        return runCatching {
            val a = JSONArray(json)
            List(a.length()) { i -> a.getJSONObject(i).let { it.optString("name") to it.optString("description").ifEmpty { it.optString("name") } } }
        }.getOrDefault(emptyList())
    }

    override fun cerrar() {
        vivo = false
        val c = ctx ?: return
        val l = lib ?: return
        ctx = null
        runCatching { l.mpv_wakeup(c) }
        runCatching { hilo?.join(1500) }
        runCatching { l.mpv_terminate_destroy(c) }
    }

    private fun bucle(l: LibMpvAudio, c: Pointer) {
        var ultimoAviso = 0L
        var quieto = false
        while (vivo) {
            // sonando, el avance se lee cuatro veces por segundo; en pausa o sin nada, duerme hasta que se le pida algo (cada orden lo despierta)
            val ev = l.mpv_wait_event(c, if (cargado && !quieto) 0.25 else 30.0)
            when (ev.getInt(0)) {
                1 -> return // SHUTDOWN
                8 -> { // FILE_LOADED
                    cargado = true
                    quieto = false
                    // «start» solo vale para la canción que se abrió con él
                    if (inicioPendiente > 0) { inicioPendiente = 0; l.mpv_set_property_string(c, "start", "none") }
                }
                7 -> { // END_FILE: mpv_event_end_file { int reason; int error; … }
                    val datos = ev.getPointer(16)
                    val motivo = datos?.getInt(0) ?: -1
                    val error = datos?.getInt(4) ?: 0
                    cargado = false
                    when (motivo) {
                        0 -> oyente?.alTerminar()
                        4 -> oyente?.alFallar(mensajeError(error))
                    }
                }
            }
            val ahora = System.currentTimeMillis()
            if (cargado && (quieto || ahora - ultimoAviso >= 240)) {
                ultimoAviso = ahora
                val pos = leer(l, c, "time-pos")?.toDoubleOrNull()
                val dur = leer(l, c, "duration")?.toDoubleOrNull()
                val pausa = leer(l, c, "pause") == "yes"
                // (la pausa por falta de datos o al buscar un lugar no cuenta: esa termina sola)
                quieto = pausa
                val espera = leer(l, c, "paused-for-cache") == "yes" || leer(l, c, "seeking") == "yes"
                oyente?.alAvanzar(((pos ?: 0.0) * 1000).toLong(), ((dur ?: 0.0) * 1000).toLong(), pausa, espera)
            }
        }
    }

    private fun mensajeError(codigo: Int): String = when (codigo) {
        -13 -> "No se pudo abrir el audio (la dirección venció o no hay red)."
        -14 -> "No hay salida de audio."
        -16, -17 -> "El archivo no se puede leer."
        else -> "No se pudo reproducir (error $codigo de mpv)."
    }
}
