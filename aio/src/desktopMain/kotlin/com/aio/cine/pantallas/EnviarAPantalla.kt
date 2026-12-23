package com.aio.cine.pantallas

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.InetAddress

/** En qué va «Enviar a pantalla». */
enum class FaseEnvio(val id: String) {
    /** No se comparte nada. */
    Apagado("apagado"),
    /** Compartida para VLC (o cualquier app que abra una dirección): espera a que la otra pantalla la pida. */
    Compartiendo("compartiendo"),
    /** Se le está mandando a una pantalla DLNA. */
    Enviando("enviando"),
    /** La otra pantalla la está viendo. */
    Viendo("viendo"),
}

/** Lo que ve la pantalla «Enviar a pantalla». */
data class VistaEnvio(
    val fase: FaseEnvio = FaseEnvio.Apagado,
    val buscando: Boolean = false,
    val pantallas: List<PantallaDlna> = emptyList(),
    /** A cuál se mandó; null: a VLC. */
    val destino: PantallaDlna? = null,
    /** «192.168.1.30»: desde dónde la piden (VLC no dice su nombre). */
    val quien: String? = null,
    val enlace: String? = null,
    val enlaceDesdeAqui: String? = null,
    /** El código QR de [enlace], como un trazo de SVG de [ladoQr] × [ladoQr]. */
    val qr: String? = null, val ladoQr: Int = 0,
    /** AIO aparece sola en la red local de VLC. */
    val seAnuncia: Boolean = false,
    /** Dónde se quedó aquí. */
    val posicionMs: Long = 0,
    /** Por dónde va allá; null: no se sabe (VLC no lo dice). */
    val posicionAlla: Long? = null,
    val enPausaAlla: Boolean = false,
    val error: String? = null,
)

/** Lo que el reproductor da y hace. Todo se llama desde el hilo de la interfaz. */
interface ReproductorLocal {
    /** Lo que se ve ahora, con su lugar; null: todavía no hay película. */
    fun flujo(): FlujoCompartido?
    fun pausar()
    /** Sigue desde [ms] (null: donde se quedó). */
    fun seguir(ms: Long?)
}

/**
 * «Enviar a pantalla»: lleva la película a otra pantalla de la red local. Al empezar a verse allá, aquí se pausa; al regresar, sigue
 * desde donde iba allá (si la pantalla lo dice) o donde se quedó aquí. Uno por película abierta.
 */
class EnviarAPantalla(
    private val alcance: CoroutineScope,
    private val local: ReproductorLocal,
    private val alCambiar: (VistaEnvio) -> Unit,
    private val direccion: () -> InetAddress? = RedLocal::direccion,
    private val crearPantallas: (InetAddress) -> Pantallas = { Pantallas(it) },
    private val puertoSsdp: Int = 1900,
    private val puerto: Int = 8765,
) {
    var vista = VistaEnvio()
        private set(v) { if (field != v) { field = v; alCambiar(v) } }

    private var servidor: ServidorFlujo? = null
    private var medios: ServidorMedios? = null
    private var pantallas: Pantallas? = null
    private var busqueda: Job? = null
    private var trabajo: Job? = null
    /** Aquí está en pausa por esto (no porque la hayas pausado tú). */
    private var pausadaAqui = false
    private fun pausarAqui() { pausadaAqui = true; local.pausar() }
    val activo: Boolean get() = vista.fase != FaseEnvio.Apagado

    /** Se abrió la pantalla: busca las que reciben video. Todavía no se comparte nada. */
    fun abrir() {
        if (busqueda?.isActive == true) return
        val d = direccion() ?: run { vista = vista.copy(error = SinRed, pantallas = emptyList()); return }
        val p = crearPantallas(d).also { pantallas = it }
        vista = vista.copy(buscando = true, error = null)
        busqueda = alcance.launch {
            val l = withContext(Dispatchers.IO) {
                runCatching { p.buscar { h -> alcance.launch { if (vista.pantallas.none { it.id == h.id }) vista = vista.copy(pantallas = vista.pantallas + h) } } }.getOrDefault(emptyList())
            }
            // las que ya no contestan se van
            vista = vista.copy(buscando = false, pantallas = l)
        }
    }

    private fun encender(): ServidorFlujo? {
        val f = local.flujo() ?: run { vista = vista.copy(error = "Espera a que empiece la película."); return null }
        val s = servidor ?: run {
            val d = direccion() ?: run { vista = vista.copy(error = SinRed); return null }
            runCatching { ServidorFlujo(d, puerto) { quien -> alcance.launch { laPidieron(quien) } } }.getOrElse { vista = vista.copy(error = "Windows no dejó compartir en la red (${it.message})."); return null }.also { servidor = it }
        }
        s.poner(f)
        val qr = qr(s.enlace)
        vista = vista.copy(enlace = s.enlace, enlaceDesdeAqui = s.enlaceDesdeAqui.takeIf { f.posicionMs > 60_000 }, qr = qr.first, ladoQr = qr.second, posicionMs = f.posicionMs, error = null)
        return s
    }

    /** Destino: VLC en el Apple TV (o en otro aparato). Se comparte y AIO se anuncia; desde allá se elige. */
    fun compartir() {
        trabajo?.cancel()
        vista = vista.copy(destino = null, posicionAlla = null, quien = null)
        val s = encender() ?: return
        if (medios == null) medios = runCatching { ServidorMedios(s, puertoSsdp = puertoSsdp) }.getOrNull()
        vista = vista.copy(fase = FaseEnvio.Compartiendo, seAnuncia = medios?.seAnuncia == true)
    }

    /** Alguien pidió el video: aquí se pausa para que no suenen las dos. */
    private fun laPidieron(quien: InetAddress) {
        if (vista.fase != FaseEnvio.Compartiendo) return
        pausarAqui()
        vista = vista.copy(fase = FaseEnvio.Viendo, quien = quien.hostAddress, posicionMs = local.flujo()?.posicionMs ?: vista.posicionMs)
    }

    /** Destino: una pantalla DLNA de las que se hallaron. */
    fun enviarA(id: String) {
        val p = vista.pantallas.firstOrNull { it.id == id } ?: return
        val x = pantallas ?: return
        val s = encender() ?: return
        val f = s.flujo ?: return
        trabajo?.cancel()
        pausarAqui()
        vista = vista.copy(fase = FaseEnvio.Enviando, destino = p, quien = null, posicionAlla = null, enPausaAlla = false)
        trabajo = alcance.launch {
            val r = withContext(Dispatchers.IO) { runCatching { x.poner(p, s, f) } }
            if (r.isFailure) {
                apagar()
                vista = vista.copy(error = "${p.nombre} no pudo abrir la película (${r.exceptionOrNull()?.message ?: "no contestó"}). Prueba con VLC.")
                return@launch
            }
            vista = vista.copy(fase = FaseEnvio.Viendo, error = if (r.getOrDefault(true)) null else "${p.nombre} no deja elegir el lugar: empezó desde el principio.")
            var sinRespuesta = 0
            while (isActive) {
                delay(CadaMs)
                val (e, pos) = withContext(Dispatchers.IO) { x.estado(p) to x.posicion(p) }
                sinRespuesta = if (e == null) sinRespuesta + 1 else 0
                // la apagaron o terminó
                if (sinRespuesta >= 5 || e == "STOPPED" || e == "NO_MEDIA_PRESENT") {
                    val donde = vista.posicionAlla
                    apagar()
                    vista = vista.copy(posicionAlla = donde, error = if (sinRespuesta >= 5) "${p.nombre} dejó de contestar." else null)
                    break
                }
                vista = vista.copy(posicionAlla = pos?.takeIf { it > 0 } ?: vista.posicionAlla, enPausaAlla = e == "PAUSED_PLAYBACK")
            }
        }
    }

    private fun mandar(hacer: (Pantallas, PantallaDlna) -> Unit) {
        val p = vista.destino ?: return
        val x = pantallas ?: return
        alcance.launch { withContext(Dispatchers.IO) { runCatching { hacer(x, p) } }.onFailure { vista = vista.copy(error = it.message) } }
    }

    fun alternarPausa() { val pausada = vista.enPausaAlla; vista = vista.copy(enPausaAlla = !pausada); mandar { x, p -> if (pausada) x.seguir(p) else x.pausar(p) } }
    fun saltar(ms: Long) { val a = ((vista.posicionAlla ?: return) + ms).coerceAtLeast(0); vista = vista.copy(posicionAlla = a); mandar { x, p -> x.irA(p, a) } }

    /** Deja de enviar; con [seguirAqui], la película sigue en esta PC desde donde iba allá. */
    fun terminar(seguirAqui: Boolean) {
        val donde = vista.posicionAlla
        mandar { x, p -> x.detener(p) }
        apagar()
        if (seguirAqui && pausadaAqui) local.seguir(donde)
        pausadaAqui = false
    }

    /** Cambió la fuente o el episodio: lo que se comparte también. Una pantalla DLNA lo pone sola; en VLC hay que abrirla otra vez. */
    fun cambioLaPelicula() {
        if (!activo) return
        val p = vista.destino
        if (p != null) enviarA(p.id) else compartir()
    }

    private fun apagar() {
        trabajo?.cancel(); trabajo = null
        val s = servidor; val m = medios
        servidor = null; medios = null
        // despedirse y cerrar puede tardar
        if (s != null || m != null) Thread({ m?.close(); s?.close() }, "enviar-a-pantalla-cerrar").apply { isDaemon = true }.start()
        vista = VistaEnvio(pantallas = vista.pantallas, buscando = vista.buscando)
    }

    /** Se cerró la película: la otra pantalla se detiene y no queda nada compartido. */
    fun cerrar() {
        val p = vista.destino; val x = pantallas
        if (p != null && x != null && activo) Thread({ runCatching { x.detener(p) } }, "enviar-a-pantalla-detener").apply { isDaemon = true }.start()
        busqueda?.cancel()
        apagar()
    }

    companion object {
        const val SinRed = "Esta PC no está conectada a tu red local."
        private const val CadaMs = 1_000L

        /** El QR de [t] como trazo de SVG (un cuadrito = 1) y cuánto mide de lado. */
        internal fun qr(t: String): Pair<String, Int> {
            val m = QRCodeWriter().encode(t, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 0))
            val d = buildString {
                for (y in 0 until m.height) {
                    var x = 0
                    while (x < m.width) {
                        if (!m[x, y]) { x++; continue }
                        var n = 1
                        while (x + n < m.width && m[x + n, y]) n++
                        append("M$x ${y}h${n}v1h-${n}z")
                        x += n
                    }
                }
            }
            return d to m.width
        }
    }
}
