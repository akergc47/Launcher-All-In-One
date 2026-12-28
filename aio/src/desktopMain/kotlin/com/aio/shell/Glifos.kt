package com.aio.shell

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

/*
 * Lo que va dentro de los botones, dibujado a trazos: no depende de ninguna tipografía. Las letras son de 1 de alto y se pintan del
 * tamaño que haga falta.
 */

/** Una letra: su ancho (con 1 de alto) y su trazo. */
private class Letra(val ancho: Float, val trazo: Path.() -> Unit)

private val Letras: Map<Char, Letra> = mapOf(
    'A' to Letra(0.82f) { moveTo(0f, 1f); lineTo(0.41f, 0f); lineTo(0.82f, 1f); moveTo(0.15f, 0.66f); lineTo(0.67f, 0.66f) },
    'B' to Letra(0.66f) {
        moveTo(0f, 0.47f); lineTo(0.36f, 0.47f); cubicTo(0.70f, 0.47f, 0.70f, 0f, 0.36f, 0f); lineTo(0f, 0f); lineTo(0f, 1f); lineTo(0.38f, 1f)
        cubicTo(0.76f, 1f, 0.76f, 0.47f, 0.36f, 0.47f)
    },
    'X' to Letra(0.74f) { moveTo(0f, 0f); lineTo(0.74f, 1f); moveTo(0.74f, 0f); lineTo(0f, 1f) },
    'Y' to Letra(0.78f) { moveTo(0f, 0f); lineTo(0.39f, 0.52f); lineTo(0.78f, 0f); moveTo(0.39f, 0.52f); lineTo(0.39f, 1f) },
    'L' to Letra(0.52f) { moveTo(0f, 0f); lineTo(0f, 1f); lineTo(0.52f, 1f) },
    'R' to Letra(0.66f) { moveTo(0f, 1f); lineTo(0f, 0f); lineTo(0.35f, 0f); cubicTo(0.74f, 0f, 0.74f, 0.55f, 0.35f, 0.55f); lineTo(0f, 0.55f); moveTo(0.35f, 0.55f); lineTo(0.66f, 1f) },
    'T' to Letra(0.70f) { moveTo(0f, 0f); lineTo(0.70f, 0f); moveTo(0.35f, 0f); lineTo(0.35f, 1f) },
    'Z' to Letra(0.66f) { moveTo(0f, 0f); lineTo(0.66f, 0f); lineTo(0f, 1f); lineTo(0.66f, 1f) },
    'P' to Letra(0.62f) { moveTo(0f, 1f); lineTo(0f, 0f); lineTo(0.34f, 0f); cubicTo(0.74f, 0f, 0.74f, 0.58f, 0.34f, 0.58f); lineTo(0f, 0.58f) },
    'S' to Letra(0.62f) {
        moveTo(0.60f, 0.16f); cubicTo(0.48f, -0.06f, 0.02f, -0.06f, 0.02f, 0.25f); cubicTo(0.02f, 0.53f, 0.62f, 0.44f, 0.62f, 0.74f)
        cubicTo(0.62f, 1.06f, 0.12f, 1.06f, 0f, 0.82f)
    },
    '1' to Letra(0.34f) { moveTo(0f, 0.2f); lineTo(0.30f, 0f); lineTo(0.30f, 1f) },
    '2' to Letra(0.60f) { moveTo(0.02f, 0.24f); cubicTo(0.06f, -0.08f, 0.60f, -0.08f, 0.58f, 0.28f); cubicTo(0.57f, 0.52f, 0.20f, 0.72f, 0f, 1f); lineTo(0.60f, 1f) },
    '3' to Letra(0.60f) {
        moveTo(0.02f, 0.14f); cubicTo(0.16f, -0.06f, 0.57f, -0.06f, 0.57f, 0.24f); cubicTo(0.57f, 0.46f, 0.36f, 0.47f, 0.22f, 0.47f)
        cubicTo(0.40f, 0.47f, 0.60f, 0.50f, 0.60f, 0.74f); cubicTo(0.60f, 1.08f, 0.12f, 1.06f, 0f, 0.84f)
    },
)

private const val EntreLetras = 0.32f

/** ¿Se puede escribir [t] a trazos? */
internal fun seDibuja(t: String) = t.isNotEmpty() && t.all { it in Letras }

/** El ancho de [t] con letras de 1 de alto. */
internal fun anchoDe(t: String): Float = t.sumOf { Letras.getValue(it).ancho.toDouble() }.toFloat() + EntreLetras * (t.length - 1)

/** Escribe [t] centrado, con letras de [alto] px. */
internal fun DrawScope.letras(t: String, tinta: Color, alto: Float, grueso: Float = alto * 0.2f) {
    var x = center.x - anchoDe(t) * alto / 2
    val y = center.y - alto / 2
    for (c in t) {
        val l = Letras.getValue(c)
        val p = Path().apply { l.trazo(this) }
        p.transform(androidx.compose.ui.graphics.Matrix().apply { translate(x, y); scale(alto, alto) })
        drawPath(p, tinta, style = Stroke(grueso, cap = StrokeCap.Round, join = StrokeJoin.Round))
        x += (l.ancho + EntreLetras) * alto
    }
}

/** Los botones que no llevan letra. */
internal enum class Dibujo {
    /** ≡ (Xbox y Opciones de PlayStation). */
    Menu,

    /** ⧉: las dos ventanas de Vista en Xbox. */
    Vista,

    /** Crear, de PlayStation: tres rayitas que salen de un punto. */
    Crear, Mas, Menos,
}

internal fun DrawScope.dibujo(d: Dibujo, tinta: Color) {
    val u = size.minDimension
    val g = u * 0.085f
    val c = center
    fun raya(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(tinta, Offset(c.x + x1 * u, c.y + y1 * u), Offset(c.x + x2 * u, c.y + y2 * u), g, StrokeCap.Round)
    when (d) {
        Dibujo.Menu -> for (y in listOf(-0.17f, 0f, 0.17f)) raya(-0.21f, y, 0.21f, y)
        Dibujo.Vista -> {
            val lado = Size(u * 0.30f, u * 0.26f)
            drawRoundRect(tinta, Offset(c.x - u * 0.08f, c.y - u * 0.06f), lado, CornerRadius(u * 0.05f), style = Stroke(g))
            // la de atrás: solo lo que asoma
            drawPath(
                Path().apply { moveTo(c.x - u * 0.08f, c.y + u * 0.05f); lineTo(c.x - u * 0.22f, c.y + u * 0.05f); lineTo(c.x - u * 0.22f, c.y - u * 0.20f); lineTo(c.x + u * 0.08f, c.y - u * 0.20f); lineTo(c.x + u * 0.08f, c.y - u * 0.06f) },
                tinta, style = Stroke(g, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
        Dibujo.Crear -> { raya(0f, 0.10f, 0f, -0.18f); raya(-0.12f, 0.15f, -0.27f, -0.07f); raya(0.12f, 0.15f, 0.27f, -0.07f) }
        Dibujo.Mas -> { raya(-0.19f, 0f, 0.19f, 0f); raya(0f, -0.19f, 0f, 0.19f) }
        Dibujo.Menos -> raya(-0.19f, 0f, 0.19f, 0f)
    }
}
