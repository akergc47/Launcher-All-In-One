package com.aio.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing

/** ease de CSS. */
val EaseCss: Easing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)

/** ease-out de CSS. */
val EaseOutCss: Easing = CubicBezierEasing(0f, 0f, 0.58f, 1f)

/** ease-in de CSS. */
val EaseInCss: Easing = CubicBezierEasing(0.42f, 0f, 1f, 1f)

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

/** Curva lineal (para avanceCss + clavesCss con su propia curva). */
val LinealCss: Easing = LinearEasing
