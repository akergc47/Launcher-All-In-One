package com.aio.cine

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.aio.video.EstadoVideo
import com.aio.video.VideoMpv
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

/*
 * El tráiler corto dentro del póster que se abre a lo ancho en el Inicio de Cine. Mientras el póster sigue cerrado se busca y
 * se abre en pausa; empieza a correr justo cuando la tarjeta se abre. Si para entonces no está listo, se queda la imagen y
 * entra con un fundido cuando lo esté; si no hay o falla, la imagen y nada más.
 *
 * Se oye (Configuración › Cine › Tráileres y avisos), pero cede: si está sonando tu música o si AIO no está al frente, va sin
 * sonido. Al perder el enfoque el sonido se apaga con un fundido corto y el siguiente no empieza hasta que terminó: nunca se
 * oyen dos. Con una película corriendo en la ventanita no se reproduce ninguno; al pausarla, sí, con sonido.
 */

/** Lo que se reproduce en la tarjeta. [audio]: el sonido, si viene aparte. [subtitulos]: si no se encontró en tu idioma. */
data class TrailerCorto(val video: String, val audio: String? = null, val subtitulos: String? = null)

/** Un video chico, sin controles. Se abre en pausa y en silencio; todo se llama desde la interfaz, menos [cerrar]. */
interface VideoTarjeta {
    /** Empieza a abrir [t] en pausa, con cuadros de [ancho] × [alto]. [conSonido]: si no, ni se pide el audio. Bloquea un instante: fuera de la interfaz. */
    fun abrir(t: TrailerCorto, ancho: Int, alto: Int, conSonido: Boolean): Boolean
    /** De 0 a 100. */
    fun volumen(v: Int)
    /** Ya tiene su primer cuadro. */
    val listo: Boolean
    /** Terminó o falló. */
    val acabado: Boolean
    val posicionMs: Long
    val cuadro: ImageBitmap?
    /** 0: todavía no se sabe. */
    val duracionMs: Long get() = 0L
    /** No se pudo abrir o se cortó. */
    val fallo: Boolean get() = false
    fun correr()
    /** Se queda en el cuadro que se ve. */
    fun pausar() = Unit
    /** Otra vez desde el principio (solo los de los juegos, que no se cierran al llegar al final). */
    fun volverAlInicio() = Unit
    /** Pasa a pantalla completa: cuadros de [ancho] × [alto] y el video entero. Sigue corriendo donde va. */
    fun agrandar(ancho: Int, alto: Int) = Unit
    /** Regresa al tamaño con que se abrió. */
    fun achicar() = Unit
    /** Adelanta o atrasa. */
    fun saltar(ms: Long) = Unit
    /** Se había abierto sin sonido: se le pone el de [t] (puede tardar: fuera de la interfaz). */
    fun ponerAudio(t: TrailerCorto) = Unit
    /** Suelta todo (puede tardar: fuera de la interfaz). */
    fun cerrar()
}

/** El de verdad: libmpv dibujando dentro de Compose. */
class VideoTarjetaMpv(rutaLibmpv: () -> String?, opciones: Map<String, String> = emptyMap(), idiomas: List<String> = emptyList()) : VideoTarjeta {
    private val video = VideoMpv(
        rutaLibmpv,
        // ligero (hasta 720p: los de Steam son de 2.6 Mb/s): sin precargar minutos y llenando la tarjeta aunque el tráiler no sea 16:9
        mapOf(
            "alang" to idiomas.joinToString(","), "sid" to "auto", "sub-auto" to "no", "sub-font-size" to "46", "pause" to "yes", "panscan" to "1.0", "network-timeout" to "10", "cache-secs" to "8", "demuxer-max-bytes" to "12MiB",
            "demuxer-max-back-bytes" to "24MiB", "vd-lavc-threads" to "2", "hls-bitrate" to "2800000",
        ) + opciones,
    )

    private var chico = 0 to 0

    override fun abrir(t: TrailerCorto, ancho: Int, alto: Int, conSonido: Boolean): Boolean {
        chico = ancho to alto
        video.tamano(ancho, alto)
        return video.abrir(t.video, 0, audio = t.audio.takeIf { conSonido }, subtitulos = t.subtitulos)
    }
    override fun volumen(v: Int) = video.volumen(v)
    override val listo get() = video.hayImagen
    override val acabado get() = video.estado == EstadoVideo.Fallo || video.estado == EstadoVideo.Terminado || video.enElFinal
    override val fallo get() = video.estado == EstadoVideo.Fallo
    override val duracionMs get() = video.duracionMs
    override val posicionMs get() = video.posicionMs
    override val cuadro get() = video.fotograma
    override fun correr() = video.pausar(false)
    override fun pausar() = video.pausar(true)
    override fun volverAlInicio() = video.volverAlInicio()
    override fun agrandar(ancho: Int, alto: Int) { video.tamano(ancho, alto); video.llenar(false); video.adelantarDescarga() }
    override fun achicar() { video.tamano(chico.first, chico.second); video.llenar(true) }
    override fun saltar(ms: Long) = video.saltar(ms)
    override fun ponerAudio(t: TrailerCorto) { t.audio?.let(video::agregarAudio) }
    override fun cerrar() = video.cerrar()
}

/**
 * El sonido de los tráileres de las tarjetas de Cine. De fábrica manda el ajuste de Configuración ([deFabrica]); L3, M o el botón
 * de la tarjeta lo quitan o lo ponen solo por esta sesión, para el que se ve y los que siguen: el ajuste no cambia.
 */
@Stable
class SonidoTrailerCine(
    /** El volumen de ahora según Configuración; 0 también si suena tu música. */
    private val deFabrica: () -> Int = { 0 },
    /** El volumen si lo pediste tú: aunque en Configuración estén sin sonido o suene tu música (que se pausa mientras tanto). */
    private val pedido: () -> Int = deFabrica,
) {
    /** Lo que elegiste en esta sesión; null: lo de Configuración. */
    var elegido by mutableStateOf<Boolean?>(null)
        private set

    fun nivel(): Int = when (elegido) { null -> deFabrica(); true -> pedido(); false -> 0 }

    fun poner(si: Boolean) { elegido = if (!si) false else if (deFabrica() > 0) null else true }

    /** Cambió el ajuste de Configuración: manda él. */
    fun olvidar() { elegido = null }
}

/** El tráiler de la tarjeta enfocada. [alfa]: 0 la imagen, 1 el video. */
@Stable
internal class TrailerEnTarjeta {
    /** De qué título es lo que se ve (su clave); null: ninguno. */
    var clave by mutableStateOf<String?>(null)
    var video by mutableStateOf<VideoTarjeta?>(null)
    val alfa = Animatable(0f)
    /** El título del que ya se sabe que no tiene. */
    var sinTrailer by mutableStateOf<String?>(null)
    /** «Pantalla completa» en la tarjeta abierta. */
    var alAgrandar: (TituloCine) -> Unit = {}
    /** Hay una película corriendo en la ventanita: no se reproduce ninguno hasta que la pauses. */
    var detenido by mutableStateOf(false)
    /** Se oye el que se ve (o se oirá, si apenas se está abriendo). */
    var suena by mutableStateOf(false)
    /** Quita o pone el sonido, de este y de los que siguen. */
    var alCambiarSonido: () -> Unit = {}
}

internal val LocalTrailerTarjeta = staticCompositionLocalOf<TrailerEnTarjeta?> { null }

/** Cuánto dura el tráiler corto, y cuánto se espera quieto en un título antes de buscarlo (al pasar rápido no se busca nada). */
internal const val TrailerCortoMs = 40_000L
internal const val BuscarTrailerMs = 700L
/** Cada cuánto se ve si la película de la ventanita está en pausa. */
private const val VerVentanitaMs = 200L

/** Uno a la vez: el que sigue espera a que el de antes se haya cerrado. */
internal val unVideoALaVez = Mutex()

/**
 * El tráiler de [titulo] (el enfocado; null: ninguno). [abierta]: su tarjeta ya se abre a lo ancho. Al cambiar de título (o de
 * pantalla) se detiene y se cierra.
 */
@Composable
internal fun rememberTrailerTarjeta(motor: MotorCine, titulo: TituloCine?, abierta: Boolean): TrailerEnTarjeta {
    val sonidoCine = LocalSonidoTrailer.current
    // mientras no se sepa si la película de la ventanita está en pausa, se cuenta como corriendo
    val t = remember { TrailerEnTarjeta().apply { detenido = motor.enImagenEnImagen; suena = sonidoCine.nivel() > 0 } }
    LaunchedEffect(motor) { while (true) { t.detenido = withContext(Dispatchers.IO) { motor.corriendoEnVentanita }; delay(VerVentanitaMs) } }
    t.alCambiarSonido = { sonidoCine.poner(!t.suena); t.suena = sonidoCine.nivel() > 0 }
    val ya by rememberUpdatedState(abierta)
    val detenido = t.detenido
    fun nivel() = sonidoCine.nivel()
    val d = LocalDensity.current
    val ancho = with(d) { MedidasCine.AnchoFondo.roundToPx() }.coerceAtMost(1280)
    val alto = with(d) { MedidasCine.AltoPoster.roundToPx() }.let { h -> (h * (ancho / with(d) { MedidasCine.AnchoFondo.toPx() })).roundToInt() }
    val clave = titulo?.clave
    val grande = LocalTrailerGrande.current
    // a pantalla completa con el de esta tarjeta ya terminado (o aún sin abrir): se abre otra vez
    val intento = grande?.intento ?: 0
    LaunchedEffect(motor, clave, intento, detenido) {
        if (titulo == null || clave == null) return@LaunchedEffect
        // sigue la película de la ventanita: el tráiler se calla y se cierra (lo hace el finally del que corría)
        if (detenido) { if (grande?.esta(clave) == true) grande.cerrar(); return@LaunchedEffect }
        fun enGrande() = grande?.esta(clave) == true
        fun nada() { t.sinTrailer = clave; grande?.noHay(clave) }
        if (!enGrande()) delay(BuscarTrailerMs)
        val corto = try { withContext(Dispatchers.IO) { motor.trailerCorto(titulo) } } catch (e: CancellationException) { throw e } catch (_: Throwable) { null } ?: return@LaunchedEffect nada()
        unVideoALaVez.lock()
        var v: VideoTarjeta? = null
        var suena = 0
        // la música se pausó por verlo a pantalla completa
        var pausando = false
        try {
            v = motor.videoDeTarjeta() ?: return@LaunchedEffect nada()
            val video = v
            var conSonido = nivel() > 0 || enGrande()
            // a pantalla completa, o si pediste su sonido con tu música puesta: la música se pausa mientras tanto
            fun pausaLoDemas() = enGrande() || sonidoCine.elegido == true
            if (!withContext(Dispatchers.IO) { video.abrir(corto, ancho, alto, conSonido) }) return@LaunchedEffect nada()
            // en pausa hasta que la tarjeta se abre
            snapshotFlow { ya }.first { it }
            video.correr()
            withTimeoutOrNull(15_000L) { while (!video.listo && !video.acabado) delay(16) }
            if (!video.listo) return@LaunchedEffect nada()
            t.alfa.snapTo(0f)
            t.video = video
            t.clave = clave
            t.sinTrailer = null
            grande?.poner(clave, video)
            // si se vio a pantalla completa ya no es un tráiler corto: sigue hasta su final
            var completo = enGrande()
            // la imagen entra con un fundido y el sonido también; si a la mitad pones música, baja hasta callarse
            coroutineScope {
                val sonido = launch {
                    while (true) {
                        val g = enGrande()
                        val pausa = pausaLoDemas()
                        if (pausa && !pausando) { pausando = true; grande?.alEmpezar?.invoke() }
                        // se abrió callado: su sonido se pide hasta ahora
                        if (!conSonido && (g || nivel() > 0)) { conSonido = true; launch(Dispatchers.IO) { video.ponerAudio(corto) } }
                        t.suena = nivel() > 0
                        if (!pausa && pausando) {
                            // si va a seguir tu música, el tráiler se calla antes: nunca se oyen los dos
                            if (grande?.pausoAlgo?.invoke() == true) { suena = 0; video.volumen(0) }
                            pausando = false; grande?.alTerminar?.invoke()
                        }
                        val quiere = when {
                            video.acabado || !conSonido -> 0
                            g -> grande!!.volumen()
                            !completo && video.posicionMs > TrailerCortoMs - FundidoSonidoMs -> 0
                            else -> nivel()
                        }
                        if (suena != quiere) { suena = if (suena < quiere) minOf(quiere, suena + PasoSonido) else maxOf(quiere, suena - PasoSonido); video.volumen(suena) }
                        delay(40)
                    }
                }
                t.alfa.animateTo(1f, tween(420, easing = MovimientoCine.EaseInOut))
                while (!video.acabado && (completo || video.posicionMs < TrailerCortoMs)) { completo = completo || enGrande(); delay(50) }
                sonido.cancel()
                grande?.termino(clave)
                t.alfa.animateTo(0f, tween(420, easing = MovimientoCine.EaseInOut))
            }
        } finally {
            grande?.termino(clave)
            if (pausando) { if (grande?.pausoAlgo?.invoke() == true && suena > 0) { suena = 0; v?.volumen(0) }; grande?.alTerminar?.invoke() }
            t.clave = null
            t.video = null
            val cerrar = v
            val nivelFinal = suena
            // cerrar espera a los hilos de mpv
            if (cerrar == null) unVideoALaVez.unlock()
            else kotlin.concurrent.thread(isDaemon = true, name = "cerrar-trailer-cine") { try { apagar(cerrar, nivelFinal); cerrar.cerrar() } finally { unVideoALaVez.unlock() } }
        }
    }
    return t
}

/** Cuánto cambia el volumen cada 40 ms, y cuánto antes del final empieza a bajar. */
private const val PasoSonido = 5
private const val FundidoSonidoMs = 600L

/** El sonido se apaga en un cuarto de segundo (en el hilo que cierra). */
internal fun apagar(v: VideoTarjeta, desde: Int) { if (desde > 0) for (i in 5 downTo 0) { v.volumen(desde * i / 6); Thread.sleep(40) } }

/** El video de la tarjeta de [clave], encima de su imagen. Cada cuadro solo vuelve a dibujar esta caja. */
@Composable
internal fun CuadroTrailer(clave: String) {
    val t = LocalTrailerTarjeta.current ?: return
    if (t.clave != clave) return
    Box(
        Modifier.fillMaxSize().drawBehind {
            val c = t.video?.cuadro ?: return@drawBehind
            drawImage(
                c, dstOffset = IntOffset.Zero, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), alpha = t.alfa.value,
                filterQuality = FilterQuality.Medium,
            )
        },
    )
}

/** Configuración › Cine › Tráileres y avisos. [idioma]: el de audio preferido, como se lee («español latino»); null: cualquiera. */
fun gruposDeVistaPrevia(s: ServiciosCine, idioma: String?): List<GrupoCineAjustes> {
    val p = s.preferenciasReproductor
    val vista = s.vistaPrevia()
    val lengua = when (idioma) {
        null -> "Van en su idioma original."
        "español latino" -> "Se busca en español latino; si no hay, en español de España y, si tampoco, en su idioma original con subtítulos cuando los tiene."
        else -> "Se busca en $idioma; si no hay, en su idioma original con subtítulos cuando los tiene."
    }
    return listOf(
        GrupoCineAjustes(
            "Tráileres y avisos",
            listOf(
                FilaInterruptor("vista:previa", "Vista previa al enfocar", "Al detenerte 3 s en un póster del Inicio, se abre a lo ancho con su tráiler", vista, cambiar = s.ponerVistaPrevia),
                FilaInterruptor("trailer:sonido", "Sonido de los tráileres", "Si está sonando tu música, va sin sonido. En la tarjeta, L3 (M en el teclado) lo quita o lo pone solo por esta vez", p.datos.sonidoTrailers, vista) { on -> p.cambiar { it.copy(sonidoTrailers = on) } },
                FilaBarra("trailer:volumen", "Volumen de los tráileres", "Aparte del volumen de las películas", p.datos.volumenTrailers, 5, 100, 5, vista && p.datos.sonidoTrailers) { v -> p.cambiar { it.copy(volumenTrailers = v) } },
            ),
            "$lengua El idioma es el de «Idioma de audio preferido». El tráiler dura hasta 40 segundos; si el título no tiene, se queda su imagen.",
        ),
        GrupoCineAjustes(
            "Avisos",
            listOf(FilaInterruptor("aviso:estreno", "Aviso de estreno en el Inicio", "Arriba a la derecha, cuando una serie de tu calendario estrena hoy, mañana o pasado mañana", s.avisoEstreno(), cambiar = s.ponerAvisoEstreno)),
        ),
    )
}
