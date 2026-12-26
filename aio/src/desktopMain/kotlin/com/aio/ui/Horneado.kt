package com.aio.ui

import androidx.compose.runtime.remember
import androidx.compose.runtime.Composable
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import kotlin.math.ceil

/*
 * Lo que no cambia se dibuja una sola vez en una imagen y en cada cuadro solo se copia. Compose vuelve a pintar toda la ventana en
 * cada cuadro en que algo se mueve: un degradado o una sombra a pantalla completa se calculaban otra vez 60 veces por segundo aunque
 * lo único que se moviera fuera un brillo.
 */

/** [dibujo] (que mide [tamano]) hecho imagen. */
internal fun CacheDrawScope.hornear(tamano: Size = size, dibujo: DrawScope.() -> Unit): ImageBitmap? {
    val w = ceil(tamano.width).toInt(); val h = ceil(tamano.height).toInt()
    if (w <= 0 || h <= 0 || w > 8192 || h > 8192) return null
    val imagen = ImageBitmap(w, h)
    CanvasDrawScope().draw(this, layoutDirection, Canvas(imagen), tamano, dibujo)
    return imagen
}

/**
 * Un fondo de degradados que solo depende de su tamaño y de lo que lea [dibujo] (si eso cambia, se vuelve a hacer). Se guarda del
 * tamaño en que se ve: más chico ocuparía menos, pero estirarlo en cada cuadro cuesta tanto como calcularlo. [claves]: de qué depende; mientras no cambien, no se vuelve a hacer aunque se
 * vuelva a componer quien lo usa.
 */
@Composable
internal fun Modifier.fondoHorneado(vararg claves: Any?, dibujo: DrawScope.() -> Unit): Modifier = this.then(remember(*claves) { Modifier.drawWithCache {
    val imagen = hornear(dibujo = dibujo)
    onDrawBehind { if (imagen != null) drawImage(imagen, dstOffset = IntOffset.Zero, filterQuality = FilterQuality.None) else dibujo() }
} })

/** Las últimas sombras hechas: la de la portada enfocada es la misma en todas, y al recorrer el carrusel no se calcula en cada paso. */
private val sombras = object : LinkedHashMap<Any, ImageBitmap>(8, 0.75f, true) {
    override fun removeEldestEntry(viejo: MutableMap.MutableEntry<Any, ImageBitmap>) = size > 3
}

/** Las [capas] de sombra de una caja que no cambia de forma. [aire]: cuánto se sale la sombra. */
internal fun Modifier.sombraHorneada(radio: Float, aire: Float, vararg capas: Sombra): Modifier = drawWithCache {
    val m = ceil(aire * density)
    val caja = size
    val clave = listOf(caja, density, radio, aire, capas.toList())
    val imagen = sombras[clave] ?: hornear(Size(caja.width + 2 * m, caja.height + 2 * m)) {
        drawContext.transform.translate(m, m)
        val antes = drawContext.size
        drawContext.size = caja
        capas.filter { !it.interior }.asReversed().forEach { pintarSombraExterior(it, radio) }
        drawContext.size = antes
        drawContext.transform.translate(-m, -m)
    }?.also { sombras[clave] = it }
    onDrawBehind { if (imagen != null) drawImage(imagen, Offset(-m, -m)) }
}

/**
 * Un degradado derecho (a lo ancho o, con [vertical], a lo alto) de [paradas] en la parte de la caja que diga [donde]. Se calcula una
 * línea y se estira: a pantalla completa cuesta la décima parte que calcularlo en cada punto.
 */
internal fun Modifier.velo(vararg paradas: Pair<Float, Color>, vertical: Boolean = false, donde: (Size) -> Rect = { Rect(Offset.Zero, it) }): Modifier = drawWithCache {
    val r = donde(size)
    val largo = if (vertical) r.height else r.width
    val linea = hornear(if (vertical) Size(1f, largo) else Size(largo, 1f)) {
        drawRect(if (vertical) Brush.verticalGradient(*paradas, startY = 0f, endY = largo) else Brush.horizontalGradient(*paradas, startX = 0f, endX = largo))
    }
    onDrawBehind {
        if (linea != null) drawImage(linea, dstOffset = IntOffset(r.left.roundToInt(), r.top.roundToInt()), dstSize = IntSize(r.width.roundToInt(), r.height.roundToInt()), filterQuality = FilterQuality.None)
    }
}
