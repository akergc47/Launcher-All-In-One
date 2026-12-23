package com.aio.juegos

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.aio.cine.MovimientoCine
import com.aio.cine.TrailerCorto
import com.aio.cine.TrailerGrande
import com.aio.cine.VideoTarjeta
import com.aio.cine.apagar
import com.aio.cine.unVideoALaVez
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** El tráiler de un juego listo para abrirse. [idioma]: «Español latino» si está hablado en el tuyo; null: el original. */
data class TrailerHallado(val corto: TrailerCorto, val idioma: String? = null)

/** Cuánto se ve de un tráiler en una portada y cuánto en la página del juego (que lo repite). */
internal const val TrailerPortadaMs = 40_000L
internal const val MiniTrailerPaginaMs = 30_000L
/** Cuántas veces se ve el mini tráiler de la página; después se queda quieto en su último cuadro. */
internal const val VecesMiniTrailer = 2
/** Lo que hay que quedarse en una portada de Descubrir para que pase de vertical a horizontal con su tráiler (en Cine son 3 s). */
internal const val EsperaPortadaMs = 5_000L
/** Desde cuándo se busca su tráiler, para que empiece justo al abrirse. Al pasar rápido no se busca nada. */
internal const val BuscarTrailerPortadaMs = 700L

/**
 * Los tráileres de Descubrir y de la página de un juego: uno a la vez (contando los de Cine), con el sonido que diga [volumen]
 * y su fundido. Mientras se oye, [alEmpezar] pausa la música y la película en imagen en imagen; [alTerminar] las sigue poco
 * después de salir, no entre una portada y la siguiente.
 */
@Stable
internal class TrailersDeJuegos(
    private val alcance: CoroutineScope,
    private val buscar: suspend (clave: String) -> TrailerHallado?,
    private val crear: () -> VideoTarjeta?,
    private val volumen: () -> Int,
    private val alEmpezar: () -> Unit,
    private val alTerminar: () -> Unit,
    private val pausaEntreMs: Long = 1_500L,
    /** El de pantalla completa: agranda el mismo video, que por eso sigue donde iba. */
    private val grande: TrailerGrande? = null,
) {
    /** De qué juego es lo que se ve; null: ninguno. */
    var clave by mutableStateOf<String?>(null)
        private set
    var video by mutableStateOf<VideoTarjeta?>(null)
        private set
    var idioma by mutableStateOf<String?>(null)
        private set
    /** Se oye (con su ajuste encendido y sin silenciarlo con X). */
    var conSonido by mutableStateOf(false)
        private set
    /** Callado con X: vale para los que siguen. */
    var silenciado by mutableStateOf(false)
    /** Terminó sus repeticiones y se quedó en su último cuadro. */
    var quieto by mutableStateOf(false)
        private set
    /** Cuántas veces empezó el que se ve (lo leen las pruebas). */
    var vuelta by mutableStateOf(0)
        private set
    /** De 0 a 1. */
    val avance: Float get() = video?.let { v -> (v.posicionMs / largo.toFloat()).coerceIn(0f, 1f) } ?: 0f
    private var largo = 1L
    val alfa = Animatable(0f)
    private var cediendo: Job? = null

    private fun nivel() = when { grande?.esta(clave) == true -> grande.volumen(); silenciado -> 0; else -> volumen() }

    /** Un juego del que ya se sabe que no tiene tráiler. */
    var sinTrailer by mutableStateOf<String?>(null)
        private set

    /** Lo busca desde antes (queda guardado): al abrirse la portada ya se sabe cuál es. */
    suspend fun preparar(de: String) { try { if (buscar(de) == null) sinTrailer = de } catch (e: CancellationException) { throw e } catch (_: Throwable) { } }

    /** Pasa a pantalla completa el tráiler de [de]: el que corre o, si ya terminó, desde el principio. */
    fun agrandar(de: String, titulo: String, fondo: String?) { grande?.abrir(de, titulo, fondo, comoCine = false, corriendo = video.takeIf { clave == de && !quieto }) }

    private fun oir() {
        cediendo?.cancel(); cediendo = null
        alEmpezar()
    }

    /** Se fue de Descubrir y de la página: lo que se pausó sigue ya. */
    fun soltarSonido() { cediendo?.cancel(); cediendo = null; alTerminar() }

    private fun cederDespues() {
        cediendo?.cancel()
        cediendo = alcance.launch { delay(pausaEntreMs); alTerminar() }
    }

    /**
     * Busca, abre y ve el tráiler de [de] hasta [hastaMs], [veces] veces. [quedarse]: al acabar se queda en su último cuadro (si
     * no, se funde y vuelve la imagen). Termina al cancelarse (otro enfoque, otra pantalla). false: no había o no abrió.
     */
    suspend fun ver(de: String, ancho: Int, alto: Int, hastaMs: Long, veces: Int = 1, quedarse: Boolean = false): Boolean =
        abrirYVer(de, ancho, alto, hastaMs, veces, quedarse).also { if (!it) { sinTrailer = de; grande?.noHay(de) } }

    private suspend fun abrirYVer(de: String, ancho: Int, alto: Int, hastaMs: Long, veces: Int, quedarse: Boolean): Boolean {
        val hallado = try { buscar(de) } catch (e: CancellationException) { throw e } catch (_: Throwable) { null } ?: return false
        unVideoALaVez.lock()
        var v: VideoTarjeta? = null
        var suena = 0
        var oido = false
        try {
            v = crear() ?: return false
            val x = v
            if (!withContext(Dispatchers.IO) { x.abrir(hallado.corto, ancho, alto, true) }) return false
            x.correr()
            var esperado = 0
            while (!x.listo && !x.acabado && esperado < 15_000) { delay(16); esperado += 16 }
            if (!x.listo) return false
            alfa.snapTo(0f)
            largo = hastaMs
            idioma = hallado.idioma
            quieto = false
            vuelta = 1
            video = x
            clave = de
            sinTrailer = null
            grande?.poner(de, x)
            // visto a pantalla completa ya no es un tráiler corto: sigue hasta su final
            var completo = grande?.esta(de) == true
            coroutineScope {
                val sonido = launch {
                    while (true) {
                        val quiere = nivel()
                        // primero se pausa lo demás y luego se oye: nunca suenan los dos
                        if (quiere > 0 && !oido) { oir(); oido = true }
                        if (quiere == 0 && oido && suena == 0) { oido = false; cederDespues() }
                        conSonido = quiere > 0
                        if (suena != quiere) { suena = if (suena < quiere) minOf(quiere, suena + 5) else maxOf(quiere, suena - 5); x.volumen(suena) }
                        delay(40)
                    }
                }
                alfa.animateTo(1f, tween(320, easing = MovimientoCine.EaseInOut))
                for (n in 1..veces) {
                    // al terminar a pantalla completa se vuelve a la página: no empieza otra vuelta
                    if (n > 1 && completo) break
                    vuelta = n
                    while (true) {
                        completo = completo || grande?.esta(de) == true
                        if (x.duracionMs > 0 && (completo || x.duracionMs < hastaMs)) largo = x.duracionMs
                        if (x.acabado || (!completo && x.posicionMs >= hastaMs)) break
                        delay(50)
                    }
                    if (n < veces && !x.fallo && !completo) {
                        x.volverAlInicio()
                        var e = 0
                        while ((x.acabado || x.posicionMs > hastaMs / 2) && e < 3_000) { delay(20); e += 20 }
                    }
                }
                sonido.cancel()
            }
            grande?.termino(de)
            x.pausar()
            if (suena > 0) { withContext(Dispatchers.IO) { apagar(x, suena) }; suena = 0 }
            conSonido = false
            if (oido) { oido = false; cederDespues() }
            if (quedarse) { quieto = true; awaitCancellation() }
            alfa.animateTo(0f, tween(320, easing = MovimientoCine.EaseInOut))
            return true
        } finally {
            grande?.termino(de)
            clave = null; video = null; quieto = false; conSonido = false; idioma = null
            if (oido) cederDespues()
            val cerrar = v
            val nivelFinal = suena
            // cerrar espera a los hilos de mpv: fuera de la interfaz
            if (cerrar == null) unVideoALaVez.unlock()
            else kotlin.concurrent.thread(isDaemon = true, name = "cerrar-trailer-juego") { try { apagar(cerrar, nivelFinal); cerrar.cerrar() } finally { unVideoALaVez.unlock() } }
        }
    }
}

/** El tráiler de [clave] encima de su imagen. Cada cuadro solo vuelve a dibujar esta caja. */
@Composable
internal fun CuadroTrailerJuego(t: TrailersDeJuegos?, clave: String) {
    if (t == null || t.clave != clave) return
    Box(
        Modifier.fillMaxSize().drawBehind {
            val c = t.video?.cuadro ?: return@drawBehind
            drawImage(c, dstOffset = IntOffset.Zero, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), alpha = t.alfa.value, filterQuality = FilterQuality.Medium)
        },
    )
}

/** El aviso de lo que se pausó: «Música en pausa · se reanuda al salir del tráiler». */
internal fun textoPausado(que: Set<String>): String? = when {
    que.isEmpty() -> null
    que.size > 1 -> "Música y película en pausa · siguen al salir del tráiler"
    "Película" in que -> "Película en pausa · se reanuda al salir del tráiler"
    else -> "Música en pausa · se reanuda al salir del tráiler"
}
