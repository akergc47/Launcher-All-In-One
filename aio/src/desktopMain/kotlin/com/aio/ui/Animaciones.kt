package com.aio.ui

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing

/** ease de CSS. */
val EaseCss: Easing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)

/** ease-out de CSS. */
val EaseOutCss: Easing = CubicBezierEasing(0f, 0f, 0.58f, 1f)

/**
 * @keyframes de CSS: el valor en el momento [t] (0–1) entre los [puntos] (momento, valor), con [curva] en cada
 * tramo (como animation-timing-function, que se aplica por tramo, no a toda la animación).
 */
fun clavesCss(t: Float, curva: Easing, vararg puntos: Pair<Float, Float>): Float {
    if (t <= puntos.first().first) return puntos.first().second
    for (i in 1 until puntos.size) {
        val (t1, v1) = puntos[i]
        val (t0, v0) = puntos[i - 1]
        if (t <= t1) {
            val f = if (t1 > t0) curva.transform((t - t0) / (t1 - t0)) else 1f
            return v0 + (v1 - v0) * f
        }
    }
    return puntos.last().second
}

/** Avance (0–1) de una animación de CSS de [duracionMs] que empieza después de [retrasoMs], a los [ms] de iniciar. */
fun avanceCss(ms: Float, duracionMs: Float, retrasoMs: Float = 0f): Float =
    ((ms - retrasoMs) / duracionMs).coerceIn(0f, 1f)

/**
 * ¿Van las animaciones que no paran (el borde naranja, las guías…)? No, con AIO detrás de otra ventana, con «Reducir animaciones sin
 * cargador» sin el cargador, con las transiciones en «Ninguna» o si Windows tiene apagados los efectos de animación. Lo pone AppAio.
 */
val LocalAnimacionesVivas = staticCompositionLocalOf { true }

/** El salvapantallas cubre toda la ventana: lo de atrás no se mueve. (Aparte de [LocalAnimacionesVivas]: cambiarlo compone todo otra vez.) */
internal object AnimacionesTapadas { var si by mutableStateOf(false) }

/**
 * Nadie ha tocado AIO en un rato: lo decorativo que no para (el borde naranja, el aro de una guía) se queda quieto hasta que alguien la use.
 * Es lo que hacía que una pantalla sin tocar gastara lo mismo que en movimiento.
 */
internal object Reposo {
    const val EsperaMs = 60_000L
    var si by mutableStateOf(false)
        private set
    @Volatile private var ultimo = System.nanoTime() / 1_000_000L

    /** Se usó AIO (tecla, botón, puntero). Solo anota la hora. */
    fun usar() { ultimo = System.nanoTime() / 1_000_000L; if (si) si = false }

    /** El único temporizador: despierta una vez por minuto mientras se usa y ninguna cuando ya reposa. */
    suspend fun vigilar(esperaMs: Long = EsperaMs) {
        try {
            while (true) {
                val quieto = System.nanoTime() / 1_000_000L - ultimo
                if (quieto < esperaMs) kotlinx.coroutines.delay(esperaMs - quieto)
                else { si = true; androidx.compose.runtime.snapshotFlow { si }.first { !it } }
            }
        } finally { si = false }
    }
}

/**
 * ¿Algo cubre esta pantalla (la página de un juego, el menú lateral, un tráiler grande)? Sus animaciones que no paran esperan a quedar
 * otra vez a la vista. Es un estado que se consulta fuera de la composición: cambiarlo no compone nada.
 */
internal val LocalTapada = staticCompositionLocalOf<() -> Boolean> { { false } }

/** Cuánto descansa una animación que no termina entre un cuadro y el siguiente: unos 30 por segundo, sea la pantalla de 60 o de 144 Hz. */
private const val DescansoCicloMs = 26L

/**
 * El avance, de 0 a 1 y otra vez, de una animación decorativa de [duracionMs] que no termina. Se lee al dibujar: no vuelve a componer
 * nada. Sin animaciones ([LocalAnimacionesVivas]) se queda en [quieto] y no pide ningún cuadro; tapada, tampoco.
 */
@Composable
fun cicloInfinito(duracionMs: Int, quieto: Float = 0f): State<Float> {
    val vivas = LocalAnimacionesVivas.current
    val tapada = LocalTapada.current
    val avance = remember { mutableFloatStateOf(quieto) }
    LaunchedEffect(vivas, duracionMs) {
        if (!vivas) { avance.floatValue = quieto; return@LaunchedEffect }
        var inicio = -1L
        while (true) {
            if (AnimacionesTapadas.si || Reposo.si || tapada()) androidx.compose.runtime.snapshotFlow { AnimacionesTapadas.si || Reposo.si || tapada() }.first { !it }
            withInfiniteAnimationFrameNanos { t ->
                if (inicio < 0) inicio = t
                avance.floatValue = ((t - inicio) / 1_000_000L % duracionMs) / duracionMs.toFloat()
            }
            kotlinx.coroutines.delay(DescansoCicloMs)
        }
    }
    return avance
}

/** De un [cicloInfinito], ida y vuelta con ease-in-out: 0 al empezar, 1 a la mitad y 0 al final. */
fun idaYVuelta(t: Float): Float = EaseInOutCss.transform(if (t < 0.5f) t * 2 else 2 - t * 2)
