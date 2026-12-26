package com.aio.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.jetbrains.skia.Color4f
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Gradient
import org.jetbrains.skia.Matrix33
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.RRect
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos

/** Lo que tarda el haz en darle la vuelta al marco (el resplandor late al mismo ritmo). */
internal const val VueltaHazMs = 2400

/**
 * El margen naranja: un aro tenue fijo, un haz de luz que recorre el borde a velocidad pareja y un resplandor que late. Es una sola
 * animación y solo se vuelve a dibujar este marco: el resplandor son unos aros cada vez más tenues (sin desenfocar nada en cada
 * cuadro) y el haz, un solo trazo con su degradado girado. [fuerza], de 0 a 1: qué tan encendido está (se lee al dibujar).
 */
@Composable
fun Modifier.hazNaranja(radio: Dp, grosor: Dp = 3.75.dp, fuerza: () -> Float = { 1f }): Modifier {
    val vivas = LocalAnimacionesVivas.current
    val avance = cicloInfinito(VueltaHazMs)
    return drawWithCache {
        val g = grosor.toPx()
        val r = radio.toPx()
        val marco = Rect(g / 2, g / 2, size.width - g / 2, size.height - g / 2)
        // el ángulo de la punta en cada parte de la vuelta: sobre un marco tan largo, girar parejo la haría correr por los lados largos
        val medida = PathMeasure().apply { setPath(Path().apply { addRoundRect(RoundRect(marco, CornerRadius(r - g / 2))) }, true) }
        val angulos = FloatArray(Puntos + 1) { i -> medida.getPosition(medida.length * i / Puntos).let { p -> atan2(p.y - size.height / 2, p.x - size.width / 2) * 180f / PI.toFloat() } }
        for (i in 1..Puntos) { while (angulos[i] - angulos[i - 1] > 180f) angulos[i] -= 360f; while (angulos[i] - angulos[i - 1] < -180f) angulos[i] += 360f }
        val apagado = AioColores.NaranjaVivo.copy(alpha = 0f)
        val centro = Offset(size.width / 2, size.height / 2)
        val haz = org.jetbrains.skia.Shader.makeSweepGradient(
            centro.x, centro.y,
            Gradient(Gradient.Colors(listOf(apagado, apagado, AioColores.NaranjaVivo, AioColores.NaranjaClaro, apagado).map { Color4f(it.red, it.green, it.blue, it.alpha) }.toTypedArray(), floatArrayOf(0f, 0.45f, 0.85f, 0.985f, 1f), FilterTileMode.CLAMP), Gradient.Interpolation()),
        )
        val pincel = org.jetbrains.skia.Paint().apply { isAntiAlias = true; mode = PaintMode.STROKE; strokeWidth = g }
        val contorno = RRect.makeLTRB(marco.left, marco.top, marco.right, marco.bottom, r - g / 2)
        onDrawWithContent {
            val f = fuerza()
            if (f > 0f) {
                val t = avance.value
                val late = if (vivas) 0.5f - 0.5f * cos(2f * PI.toFloat() * t) else 0.6f
                // el resplandor: de adentro hacia afuera, cada vez menos
                val paso = 2.6.dp.toPx()
                for (n in 1..Aros) {
                    val d = (n - 0.5f) * paso
                    val a = (1f - (n - 1f) / Aros).let { it * it } * (0.13f + 0.27f * late) * f
                    drawRoundRect(AioColores.NaranjaVivo.copy(alpha = a), Offset(-d, -d), Size(size.width + 2 * d, size.height + 2 * d), CornerRadius(r + d), style = Stroke(paso * 1.04f))
                }
            }
            drawContent()
            if (f <= 0f) return@onDrawWithContent
            drawRoundRect(AioColores.NaranjaVivo.copy(alpha = 0.45f * f), marco.topLeft, marco.size, CornerRadius(r - g / 2), style = Stroke(g))
            if (!vivas) return@onDrawWithContent
            val x = avance.value * Puntos
            val i = x.toInt().coerceIn(0, Puntos - 1)
            val punta = angulos[i] + (angulos[i + 1] - angulos[i]) * (x - i)
            // la punta del degradado (el final de la vuelta) queda en ese punto del marco
            val girado = haz.makeWithLocalMatrix(Matrix33.makeRotate(punta, centro.x, centro.y))
            pincel.shader = girado
            pincel.setAlphaf(f)
            drawIntoCanvas { it.nativeCanvas.drawRRect(contorno, pincel) }
            // es memoria nativa: se suelta en cuanto se usó, sin esperar al recolector
            girado.close()
        }
    }
}

private const val Puntos = 96
private const val Aros = 7
