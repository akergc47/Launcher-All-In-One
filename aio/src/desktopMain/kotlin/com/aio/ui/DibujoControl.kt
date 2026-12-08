package com.aio.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Dibujo del control (DualSense) de la tarjeta «Control»: el mismo SVG de 300×190 de las ilustraciones, a
 * [ancho] × [alto]. La línea de luz va en morado fijo (#7C5CFF) como en el original.
 */
@Composable
fun DibujoControl(modifier: Modifier = Modifier, ancho: Dp = 110.dp, alto: Dp = 69.dp) {
    val medidor = rememberTextMeasurer()
    val cuerpo = remember {
        PathParser().parsePathString(
            "M62 42 Q84 24 122 28 L178 28 Q216 24 238 42 Q268 72 284 140 Q292 176 262 181 Q238 184 220 152 L201 127 " +
                "L99 127 L80 152 Q62 184 38 181 Q8 176 16 140 Q32 72 62 42 Z",
        ).toPath()
    }
    val luz = remember { PathParser().parsePathString("M108 84 Q150 96 192 84").toPath() }
    val cruceta = remember { PathParser().parsePathString("M66 54 h12 v12 h12 v12 h-12 v12 h-12 v-12 h-12 v-12 h12 z").toPath() }
    Canvas(modifier.size(ancho, alto).medida("icon", "icono-079")) {
        // viewBox 300×190 con preserveAspectRatio xMidYMid meet: misma escala en los dos ejes y centrado
        val k = minOf(size.width / 300f, size.height / 190f)
        translate((size.width - 300f * k) / 2f, (size.height - 190f * k) / 2f) {
        scale(k, k, pivot = Offset.Zero) {
            drawPath(cuerpo, Color(0xFFE8EAF0))
            drawRoundRect(Color(0xFFD2D6DE), Offset(108f, 34f), Size(84f, 50f), CornerRadius(10f))
            drawPath(luz, Color(0xFF7C5CFF).copy(alpha = 0.8f), style = Stroke(3f))
            drawPath(cruceta, Color(0xFF9AA1B0))
            val botones = listOf(
                Triple(Offset(228f, 55f), "△", false), Triple(Offset(245f, 72f), "○", false),
                Triple(Offset(228f, 89f), "✕", true), Triple(Offset(211f, 72f), "□", false),
            )
            for ((c, simbolo, claro) in botones) {
                drawCircle(if (claro) Color(0xFFF2F4F8) else Color(0xFFC3C8D2), 9.5f, c)
                drawCircle(if (claro) Color.White else Color(0xFF596278), 9.5f, c, style = Stroke(1.5f))
                // <text x y text-anchor="middle">: la línea base a 4 debajo del centro
                val t = medidor.measure(
                    simbolo,
                    TextStyle(fontFamily = AioLetras.Inter, fontWeight = FontWeight.Bold, fontSize = (11f / density).sp, color = if (claro) Color(0xFF0B0D12) else Color(0xFF3A4357)),
                )
                drawText(t, topLeft = Offset(c.x - t.size.width / 2f, c.y + 4f - t.firstBaseline))
            }
            for (x in listOf(118f, 182f)) {
                drawCircle(Color(0xFF3A4357), 17f, Offset(x, 112f))
                drawCircle(Color(0xFF596278), 17f, Offset(x, 112f), style = Stroke(2f))
                drawCircle(Color(0xFF2A3142), 10f, Offset(x, 112f))
            }
        }
        }
    }
}
