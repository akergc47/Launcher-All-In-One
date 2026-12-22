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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

/*
 * El tráiler corto dentro del póster que se abre a lo ancho en el Inicio de Cine. Mientras el póster sigue cerrado se busca y
 * se abre en pausa; empieza a correr justo cuando la tarjeta se abre. Si para entonces no está listo, se queda la imagen y
 * entra con un fundido cuando lo esté; si no hay o falla, la imagen y nada más. Sin sonido.
 */

/** Un video chico sin sonido, sin controles. Se abre en pausa y todo se llama desde la interfaz, menos [cerrar]. */
interface VideoTarjeta {
    /** Empieza a abrir [url] en pausa, con cuadros de [ancho] × [alto]. Bloquea un instante: fuera de la interfaz. */
    fun abrir(url: String, ancho: Int, alto: Int): Boolean
    /** Ya tiene su primer cuadro. */
    val listo: Boolean
    /** Terminó o falló. */
    val acabado: Boolean
    val posicionMs: Long
    val cuadro: ImageBitmap?
    fun correr()
    /** Suelta todo (puede tardar: fuera de la interfaz). */
    fun cerrar()
}

/** El de verdad: libmpv dibujando dentro de Compose. */
class VideoTarjetaMpv(rutaLibmpv: () -> String?, opciones: Map<String, String> = emptyMap()) : VideoTarjeta {
    private val video = VideoMpv(
        rutaLibmpv,
        // ligero: sin audio, sin precargar minutos y llenando la tarjeta aunque el tráiler no sea 16:9
        mapOf(
            "aid" to "no", "pause" to "yes", "panscan" to "1.0", "network-timeout" to "10", "cache-secs" to "8", "demuxer-max-bytes" to "12MiB",
            "demuxer-max-back-bytes" to "1MiB", "vd-lavc-threads" to "2", "hls-bitrate" to "2500000",
        ) + opciones,
    )

    override fun abrir(url: String, ancho: Int, alto: Int): Boolean { video.tamano(ancho, alto); return video.abrir(url, 0) }
    override val listo get() = video.hayImagen
    override val acabado get() = video.estado == EstadoVideo.Fallo || video.estado == EstadoVideo.Terminado
    override val posicionMs get() = video.posicionMs
    override val cuadro get() = video.fotograma
    override fun correr() = video.pausar(false)
    override fun cerrar() = video.cerrar()
}

/** El tráiler de la tarjeta enfocada. [alfa]: 0 la imagen, 1 el video. */
@Stable
internal class TrailerEnTarjeta {
    /** De qué título es lo que se ve (su clave); null: ninguno. */
    var clave by mutableStateOf<String?>(null)
    var video by mutableStateOf<VideoTarjeta?>(null)
    val alfa = Animatable(0f)
}

internal val LocalTrailerTarjeta = staticCompositionLocalOf<TrailerEnTarjeta?> { null }

/** Cuánto dura el tráiler corto, y cuánto se espera quieto en un título antes de buscarlo (al pasar rápido no se busca nada). */
internal const val TrailerCortoMs = 40_000L
internal const val BuscarTrailerMs = 700L

/** Uno a la vez: el que sigue espera a que el de antes se haya cerrado. */
private val uno = Mutex()

/**
 * El tráiler de [titulo] (el enfocado; null: ninguno). [abierta]: su tarjeta ya se abre a lo ancho. Al cambiar de título (o de
 * pantalla) se detiene y se cierra.
 */
@Composable
internal fun rememberTrailerTarjeta(motor: MotorCine, titulo: TituloCine?, abierta: Boolean): TrailerEnTarjeta {
    val t = remember { TrailerEnTarjeta() }
    val ya by rememberUpdatedState(abierta)
    val d = LocalDensity.current
    val ancho = with(d) { MedidasCine.AnchoFondo.roundToPx() }.coerceAtMost(1280)
    val alto = with(d) { MedidasCine.AltoPoster.roundToPx() }.let { h -> (h * (ancho / with(d) { MedidasCine.AnchoFondo.toPx() })).roundToInt() }
    val clave = titulo?.clave
    LaunchedEffect(motor, clave) {
        if (titulo == null) return@LaunchedEffect
        delay(BuscarTrailerMs)
        val url = try { withContext(Dispatchers.IO) { motor.trailerCorto(titulo) } } catch (e: CancellationException) { throw e } catch (_: Throwable) { null } ?: return@LaunchedEffect
        uno.lock()
        var v: VideoTarjeta? = null
        try {
            v = motor.videoDeTarjeta() ?: return@LaunchedEffect
            val video = v
            if (!withContext(Dispatchers.IO) { video.abrir(url, ancho, alto) }) return@LaunchedEffect
            // en pausa hasta que la tarjeta se abre
            snapshotFlow { ya }.first { it }
            video.correr()
            withTimeoutOrNull(15_000L) { while (!video.listo && !video.acabado) delay(16) }
            if (!video.listo) return@LaunchedEffect
            t.alfa.snapTo(0f)
            t.video = video
            t.clave = clave
            t.alfa.animateTo(1f, tween(420, easing = MovimientoCine.EaseInOut))
            while (!video.acabado && video.posicionMs < TrailerCortoMs) delay(100)
            t.alfa.animateTo(0f, tween(420, easing = MovimientoCine.EaseInOut))
        } finally {
            t.clave = null
            t.video = null
            val cerrar = v
            // cerrar espera a los hilos de mpv
            if (cerrar == null) uno.unlock()
            else kotlin.concurrent.thread(isDaemon = true, name = "cerrar-trailer-cine") { try { cerrar.cerrar() } finally { uno.unlock() } }
        }
    }
    return t
}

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
