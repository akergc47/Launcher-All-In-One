package com.aio.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.Boton
import com.aio.entrada.FamiliaControl

/**
 * Los dibujos del control de Configuración › Controles y atajos › Control y botones (los SVG de 300×190 de Controles.dc.html): PlayStation
 * (DualSense), Xbox y Nintendo (los dos Joy-Con). Los botones de la cara llevan las letras o los símbolos de su marca y
 * se llenan de blanco cuando están en [presionados] (los botones de Xbox: A abajo, B derecha, X izquierda y Y arriba).
 */
@Composable
fun DibujoMando(familia: FamiliaControl, presionados: Set<Boton>, modifier: Modifier = Modifier, ancho: Dp = 330.dp, alto: Dp = 209.dp) {
    val medidor = rememberTextMeasurer()
    val trazos = remember {
        mapOf(
            "cuerpo" to PathParser().parsePathString(
                "M62 42 Q84 24 122 28 L178 28 Q216 24 238 42 Q268 72 284 140 Q292 176 262 181 Q238 184 220 152 L201 127 " +
                    "L99 127 L80 152 Q62 184 38 181 Q8 176 16 140 Q32 72 62 42 Z",
            ).toPath(),
            "luz" to PathParser().parsePathString("M108 84 Q150 96 192 84").toPath(),
            "crucetaPs" to PathParser().parsePathString("M66 54 h12 v12 h12 v12 h-12 v12 h-12 v-12 h-12 v-12 h12 z").toPath(),
            "crucetaXbox" to PathParser().parsePathString("M106 94 h12 v12 h12 v12 h-12 v12 h-12 v-12 h-12 v-12 h12 z").toPath(),
        )
    }
    Canvas(modifier.size(ancho, alto)) {
        // viewBox 300×190 con preserveAspectRatio xMidYMid meet
        val k = minOf(size.width / 300f, size.height / 190f)
        translate((size.width - 300f * k) / 2f, (size.height - 190f * k) / 2f) {
            scale(k, k, pivot = Offset.Zero) {
                when (familia) {
                    FamiliaControl.PlayStation -> {
                        drawPath(trazos.getValue("cuerpo"), Color(0xFFE8EAF0))
                        drawRoundRect(Color(0xFFD2D6DE), Offset(108f, 34f), Size(84f, 50f), CornerRadius(10f))
                        drawPath(trazos.getValue("luz"), Color(0xFF7C5CFF).copy(alpha = 0.8f), style = Stroke(3f))
                        drawPath(trazos.getValue("crucetaPs"), Color(0xFF9AA1B0))
                        caras(medidor, presionados, 228f, 72f, 17f, 17f, 9.5f, listOf("△", "○", "✕", "□"), claroPorDefecto = true)
                        palanca(118f, 112f, 17f, 10f); palanca(182f, 112f, 17f, 10f)
                    }
                    FamiliaControl.Xbox -> {
                        drawPath(trazos.getValue("cuerpo"), Color(0xFF2A2F3A))
                        drawCircle(Color(0xFF3A4357), 11f, Offset(150f, 54f))
                        drawCircle(Color(0xFF7C8496), 11f, Offset(150f, 54f), style = Stroke(1f))
                        palanca(76f, 70f, 17f, 10f)
                        drawPath(trazos.getValue("crucetaXbox"), Color(0xFF4A5368))
                        palanca(188f, 112f, 17f, 10f)
                        caras(medidor, presionados, 230f, 70f, 17f, 17f, 9.5f, listOf("Y", "B", "A", "X"))
                    }
                    FamiliaControl.Nintendo -> {
                        drawRoundRect(Color(0xFF4A5B78), Offset(38f, 18f), Size(78f, 158f), CornerRadius(34f))
                        drawRoundRect(Color(0xFF78524E), Offset(184f, 18f), Size(78f, 158f), CornerRadius(34f))
                        palanca(77f, 62f, 15f, 8f)
                        for (c in listOf(Offset(77f, 107f), Offset(92f, 122f), Offset(77f, 137f), Offset(62f, 122f))) drawCircle(Color(0xFF2A3142), 8f, c)
                        caras(medidor, presionados, 223f, 62f, 17f, 17f, 9.5f, listOf("X", "A", "B", "Y"))
                        palanca(223f, 124f, 15f, 8f)
                    }
                }
            }
        }
    }
}

private fun DrawScope.palanca(x: Float, y: Float, r: Float, interior: Float) {
    drawCircle(Color(0xFF3A4357), r, Offset(x, y))
    drawCircle(Color(0xFF596278), r, Offset(x, y), style = Stroke(2f))
    drawCircle(Color(0xFF2A3142), interior, Offset(x, y))
}

/**
 * Los cuatro botones de la cara: [etiquetas] en el orden arriba, derecha, abajo, izquierda alrededor de (cx, cy) a
 * [dx] y [dy] del centro. Se llenan los que están presionados (arriba = Y, derecha = B, abajo = A, izquierda = X).
 */
private fun DrawScope.caras(
    medidor: TextMeasurer, presionados: Set<Boton>, cx: Float, cy: Float, dx: Float, dy: Float, r: Float,
    etiquetas: List<String>, claroPorDefecto: Boolean = false,
) {
    val lugares = listOf(
        Triple(Offset(cx, cy - dy), Boton.Y, etiquetas[0]), Triple(Offset(cx + dx, cy), Boton.B, etiquetas[1]),
        Triple(Offset(cx, cy + dy), Boton.A, etiquetas[2]), Triple(Offset(cx - dx, cy), Boton.X, etiquetas[3]),
    )
    for ((c, boton, simbolo) in lugares) {
        val lleno = boton in presionados
        // PlayStation: los botones son grises claros; Xbox y Nintendo: oscuros
        val fondo = if (lleno) Color(0xFFF2F4F8) else if (claroPorDefecto) Color(0xFFC3C8D2) else Color(0xFF2A3142)
        drawCircle(fondo, r, c)
        drawCircle(if (lleno) Color.White else Color(0xFF596278), r, c, style = Stroke(1.5f))
        val texto = medidor.measure(
            simbolo,
            TextStyle(
                fontFamily = AioLetras.Inter, fontWeight = FontWeight.Bold, fontSize = (11f / density).sp,
                color = if (lleno) Color(0xFF0B0D12) else if (claroPorDefecto) Color(0xFF3A4357) else Color(0xFFC9D0DD),
            ),
        )
        drawText(texto, topLeft = Offset(c.x - texto.size.width / 2f, c.y + 4f - texto.firstBaseline))
    }
}
