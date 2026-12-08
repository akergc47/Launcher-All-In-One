package com.aio.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.ParentDataModifier
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

/*
 * Filas, columnas y cajas que acomodan como el navegador de las ilustraciones.
 *
 * Compose mide en píxeles enteros y redondea cada texto hacia arriba; el navegador usa decimales y solo redondea
 * al pintar. En una fila de varios textos esa diferencia se suma (2–4 px al final). Aquí cada elemento avisa a su
 * contenedor cuánto le sobra respecto a su medida exacta («sobra»: lo que el entero tiene de más), y el contenedor
 * coloca a cada hijo donde lo pondría el navegador (posición exacta acumulada y redondeada).
 */

/** Lo que un hijo le dice a su FilaCss/ColumnaCss/CajaCss. */
class DatosCss {
    /** Píxeles de más que tiene el ancho entero medido respecto al exacto (0 ≤ sobra < 1 normalmente). */
    var sobraAncho: Float = 0f
    var sobraAlto: Float = 0f
    /** flex: <peso> (con base 0, como «flex:1»). 0 = tamaño propio. */
    var peso: Float = 0f
    /** align-self en una fila. */
    var alinearV: Alignment.Vertical? = null
    /** align-self en una columna. */
    var alinearH: Alignment.Horizontal? = null
    /**
     * Lo que el contenedor tuvo que redondear al colocar este nodo (posición exacta − entera). El nodo lo suma a las
     * posiciones de sus hijos, así solo se redondea la posición final en la pantalla, como hace el navegador.
     */
    var residuoX: Float = 0f
    var residuoY: Float = 0f
}

private class ModificadorDatosCss(val propio: DatosCss?, val cambio: (DatosCss) -> Unit) : ParentDataModifier {
    override fun Density.modifyParentData(parentData: Any?): Any {
        val d = propio ?: (parentData as? DatosCss) ?: DatosCss()
        if (propio != null && parentData is DatosCss && parentData !== propio) {
            // Un modificador de afuera (peso, alineación) ya creó datos: se pasan a los propios.
            propio.peso = parentData.peso
            propio.alinearV = parentData.alinearV
            propio.alinearH = parentData.alinearH
        }
        cambio(d)
        return d
    }

    override fun equals(other: Any?) = other is ModificadorDatosCss && other.propio === propio && other.cambio === cambio
    override fun hashCode() = (propio?.hashCode() ?: 0) * 31 + cambio.hashCode()
}

private val sinCambio: (DatosCss) -> Unit = {}

/** El nodo publica sus [datos] (sobra exacta) a su contenedor CSS. */
fun Modifier.datosCss(datos: DatosCss): Modifier = this.then(ModificadorDatosCss(datos, sinCambio))

/** flex: [peso] (base 0, como «flex:1; min-width:0»). Solo en FilaCss/ColumnaCss. */
fun Modifier.pesoCss(peso: Float = 1f): Modifier = this.then(ModificadorDatosCss(null) { it.peso = peso })

/** align-self en una FilaCss. */
fun Modifier.alinearCss(v: Alignment.Vertical): Modifier = this.then(ModificadorDatosCss(null) { it.alinearV = v })

/** align-self en una ColumnaCss. */
fun Modifier.alinearCss(h: Alignment.Horizontal): Modifier = this.then(ModificadorDatosCss(null) { it.alinearH = h })

private val Measurable.css: DatosCss? get() = parentData as? DatosCss
private fun Placeable.anchoExacto(d: DatosCss?) = width - (d?.sobraAncho ?: 0f)
private fun Placeable.altoExacto(d: DatosCss?) = height - (d?.sobraAlto ?: 0f)

/** justify-content. */
enum class Justificar { Inicio, Centro, Fin, Entre }

/** Redondeo del navegador al pintar: la mitad sube. */
private fun px(v: Float): Int = floor(v + 0.5f).toInt()

private fun alinear(a: Alignment.Vertical, espacio: Float): Float = when (a) {
    Alignment.Top -> 0f
    Alignment.Bottom -> espacio
    else -> espacio / 2f
}

private fun alinear(a: Alignment.Horizontal, espacio: Float): Float = when (a) {
    Alignment.Start -> 0f
    Alignment.End -> espacio
    else -> espacio / 2f
}

/**
 * Tamaño entero que el contenedor reporta para un tamaño exacto (redondeado, como el navegador al pintar el fondo
 * y el borde) y la diferencia que publica (puede ser negativa: el entero quedó más chico que el exacto).
 */
private fun enteroYSobra(exacto: Float, min: Int, max: Int, lleno: Boolean): Pair<Int, Float> {
    if (lleno) return max to 0f
    val e = max(exacto, min.toFloat())
    val entero = px(e).coerceIn(min, max)
    return entero to (entero - e)
}

/** Coloca [p] en la posición exacta (más el residuo del contenedor) y le pasa al hijo lo que se redondeó. */
private fun Placeable.PlacementScope.colocar(p: Placeable, d: DatosCss?, x: Float, y: Float) {
    val ix = px(x)
    val iy = px(y)
    d?.residuoX = x - ix
    d?.residuoY = y - iy
    p.place(ix, iy)
}

/**
 * «.row» de las ilustraciones: display:flex en fila, con gap, align-items y, si [envolver], flex-wrap.
 * Los hijos con [pesoCss] se reparten el espacio libre (flex:1).
 */
@Composable
fun FilaCss(
    modifier: Modifier = Modifier,
    separacion: Dp = 0.dp,
    alinear: Alignment.Vertical = Alignment.CenterVertically,
    justificar: Justificar = Justificar.Inicio,
    envolver: Boolean = false,
    separacionFilas: Dp = separacion,
    contenido: @Composable () -> Unit,
) {
    val datos = remember { DatosCss() }
    Layout(contenido, modifier.datosCss(datos)) { medibles, c ->
        val gap = separacion.toPx()
        val gapFilas = separacionFilas.toPx()
        val disponible = if (c.hasBoundedWidth) c.maxWidth.toFloat() else Float.POSITIVE_INFINITY
        // 1) los de tamaño propio
        val propios = arrayOfNulls<Placeable>(medibles.size)
        var usado = 0f
        medibles.forEachIndexed { i, m ->
            if ((m.css?.peso ?: 0f) <= 0f) {
                // Sin envolver, cada uno tiene lo que queda de la fila; envolviendo, la fila completa.
                val resto = if (disponible.isInfinite()) Constraints.Infinity
                else if (envolver) c.maxWidth
                else max(0, floor(disponible - usado).toInt())
                val p = m.measure(Constraints(maxWidth = resto, maxHeight = c.maxHeight))
                propios[i] = p
                usado += p.anchoExacto(m.css) + gap
            }
        }
        // 2) acomodo en líneas (una sola si no envuelve)
        data class Linea(val indices: List<Int>)
        val lineas = mutableListOf<Linea>()
        if (!envolver) {
            lineas += Linea(medibles.indices.toList())
        } else {
            var actual = mutableListOf<Int>()
            var x = 0f
            medibles.forEachIndexed { i, m ->
                val w = propios[i]?.anchoExacto(m.css) ?: 0f
                if (actual.isNotEmpty() && x + w > disponible + 0.01f) {
                    lineas += Linea(actual); actual = mutableListOf(); x = 0f
                }
                actual += i
                x += w + gap
            }
            if (actual.isNotEmpty()) lineas += Linea(actual)
        }
        val placeables = propios.copyOf()
        val xs = FloatArray(medibles.size)
        val ys = FloatArray(medibles.size)
        var yLinea = 0f
        var anchoMax = 0f
        val hayPeso = medibles.any { (it.css?.peso ?: 0f) > 0f }
        val lleno = c.hasBoundedWidth && (hayPeso || justificar != Justificar.Inicio || c.minWidth == c.maxWidth)
        for ((n, linea) in lineas.withIndex()) {
            val idx = linea.indices
            val fijos = idx.filter { placeables[it] != null }.sumOf { placeables[it]!!.anchoExacto(medibles[it].css).toDouble() }.toFloat()
            val gaps = gap * (idx.size - 1).coerceAtLeast(0)
            val pesoTotal = idx.sumOf { (medibles[it].css?.peso ?: 0f).toDouble() }.toFloat()
            val libre = if (disponible.isInfinite()) 0f else max(0f, disponible - fijos - gaps)
            val anchos = FloatArray(idx.size) { k ->
                val i = idx[k]
                val p = medibles[i].css?.peso ?: 0f
                if (p > 0f) (if (pesoTotal > 0f) libre * p / pesoTotal else 0f) else placeables[i]!!.anchoExacto(medibles[i].css)
            }
            val total = anchos.sum() + gaps
            val sobrante = if (disponible.isInfinite()) 0f else max(0f, disponible - total)
            var x = when (justificar) {
                Justificar.Inicio, Justificar.Entre -> 0f
                Justificar.Centro -> sobrante / 2f
                Justificar.Fin -> sobrante
            }
            val extra = if (justificar == Justificar.Entre && idx.size > 1) sobrante / (idx.size - 1) else 0f
            for ((k, i) in idx.withIndex()) {
                xs[i] = x
                if (placeables[i] == null) {
                    val w = px(x + anchos[k]) - px(x)
                    placeables[i] = medibles[i].measure(Constraints(minWidth = max(0, w), maxWidth = max(0, w), maxHeight = c.maxHeight))
                }
                x += anchos[k] + gap + extra
            }
            anchoMax = max(anchoMax, total)
            val altoLinea = idx.maxOfOrNull { placeables[it]!!.altoExacto(medibles[it].css) } ?: 0f
            for (i in idx) {
                val a = medibles[i].css?.alinearV ?: alinear
                ys[i] = yLinea + alinear(a, altoLinea - placeables[i]!!.altoExacto(medibles[i].css))
            }
            yLinea += altoLinea + if (n < lineas.lastIndex) gapFilas else 0f
        }
        val (ancho, sobraW) = enteroYSobra(anchoMax, c.minWidth, c.maxWidth, lleno)
        val (alto, sobraH) = enteroYSobra(yLinea, c.minHeight, c.maxHeight, c.minHeight == c.maxHeight)
        datos.sobraAncho = sobraW
        datos.sobraAlto = sobraH
        // Con alto fijo mayor que el contenido, la línea se centra/alinea en todo el alto (align-content: normal ≈ stretch).
        val desplazY = if (lineas.size == 1 && alto > yLinea) alinear(alinear, alto - yLinea) else 0f
        layout(ancho, alto) {
            placeables.forEachIndexed { i, p ->
                colocar(p!!, medibles[i].css, datos.residuoX + xs[i], datos.residuoY + ys[i] + desplazY)
            }
        }
    }
}

/**
 * «.col» de las ilustraciones: display:flex en columna, con gap. [alinear] es align-items (los textos quedan a la
 * izquierda igual que con stretch). Los hijos con [pesoCss] se reparten el alto libre.
 */
@Composable
fun ColumnaCss(
    modifier: Modifier = Modifier,
    separacion: Dp = 0.dp,
    alinear: Alignment.Horizontal = Alignment.Start,
    justificar: Justificar = Justificar.Inicio,
    contenido: @Composable () -> Unit,
) {
    val datos = remember { DatosCss() }
    Layout(contenido, modifier.datosCss(datos)) { medibles, c ->
        val gap = separacion.toPx()
        val disponible = if (c.hasBoundedHeight) c.maxHeight.toFloat() else Float.POSITIVE_INFINITY
        val placeables = arrayOfNulls<Placeable>(medibles.size)
        var usado = 0f
        medibles.forEachIndexed { i, m ->
            if ((m.css?.peso ?: 0f) <= 0f) {
                val p = m.measure(Constraints(maxWidth = c.maxWidth, maxHeight = if (disponible.isInfinite()) Constraints.Infinity else max(0, floor(disponible - usado).toInt())))
                placeables[i] = p
                usado += p.altoExacto(m.css) + gap
            }
        }
        val gaps = gap * (medibles.size - 1).coerceAtLeast(0)
        val fijos = placeables.indices.filter { placeables[it] != null }.sumOf { placeables[it]!!.altoExacto(medibles[it].css).toDouble() }.toFloat()
        val pesoTotal = medibles.sumOf { (it.css?.peso ?: 0f).toDouble() }.toFloat()
        val libre = if (disponible.isInfinite()) 0f else max(0f, disponible - fijos - gaps)
        val altos = FloatArray(medibles.size) { i ->
            val p = medibles[i].css?.peso ?: 0f
            if (p > 0f) (if (pesoTotal > 0f) libre * p / pesoTotal else 0f) else placeables[i]!!.altoExacto(medibles[i].css)
        }
        val total = altos.sum() + gaps
        val llenoAlto = c.hasBoundedHeight && (pesoTotal > 0f || justificar != Justificar.Inicio || c.minHeight == c.maxHeight)
        val sobrante = if (llenoAlto) max(0f, c.maxHeight - total) else 0f
        var y = when (justificar) {
            Justificar.Inicio, Justificar.Entre -> 0f
            Justificar.Centro -> sobrante / 2f
            Justificar.Fin -> sobrante
        }
        val extra = if (justificar == Justificar.Entre && medibles.size > 1) sobrante / (medibles.size - 1) else 0f
        val ys = FloatArray(medibles.size)
        for (i in medibles.indices) {
            ys[i] = y
            if (placeables[i] == null) {
                val h = px(y + altos[i]) - px(y)
                placeables[i] = medibles[i].measure(Constraints(maxWidth = c.maxWidth, minHeight = max(0, h), maxHeight = max(0, h)))
            }
            y += altos[i] + gap + extra
        }
        val anchoExacto = placeables.indices.maxOfOrNull { placeables[it]!!.anchoExacto(medibles[it].css) } ?: 0f
        val (ancho, sobraW) = enteroYSobra(anchoExacto, c.minWidth, c.maxWidth, c.minWidth == c.maxWidth)
        val (alto, sobraH) = enteroYSobra(total, c.minHeight, c.maxHeight, llenoAlto)
        datos.sobraAncho = sobraW
        datos.sobraAlto = sobraH
        val anchoRef = if (c.minWidth == c.maxWidth) ancho.toFloat() else max(anchoExacto, c.minWidth.toFloat())
        layout(ancho, alto) {
            placeables.forEachIndexed { i, p ->
                val a = medibles[i].css?.alinearH ?: alinear
                colocar(p!!, medibles[i].css, datos.residuoX + alinear(a, anchoRef - p.anchoExacto(medibles[i].css)), datos.residuoY + ys[i])
            }
        }
    }
}

/**
 * Caja que coloca a sus hijos con [alineacion] usando sus medidas exactas (p. ej. el nombre abajo a la izquierda
 * de la portada, o el texto centrado de una pastilla).
 */
@Composable
fun CajaCss(
    modifier: Modifier = Modifier,
    alineacion: Alignment = Alignment.TopStart,
    contenido: @Composable () -> Unit,
) {
    val datos = remember { DatosCss() }
    Layout(contenido, modifier.datosCss(datos)) { medibles, c ->
        val placeables = medibles.map { it.measure(c.copy(minWidth = 0, minHeight = 0)) }
        val wExacto = placeables.indices.maxOfOrNull { placeables[it].anchoExacto(medibles[it].css) } ?: 0f
        val hExacto = placeables.indices.maxOfOrNull { placeables[it].altoExacto(medibles[it].css) } ?: 0f
        val (ancho, sobraW) = enteroYSobra(wExacto, c.minWidth, c.maxWidth, c.minWidth == c.maxWidth)
        val (alto, sobraH) = enteroYSobra(hExacto, c.minHeight, c.maxHeight, c.minHeight == c.maxHeight)
        datos.sobraAncho = sobraW
        datos.sobraAlto = sobraH
        val w = if (c.minWidth == c.maxWidth) ancho.toFloat() else max(wExacto, c.minWidth.toFloat())
        val h = if (c.minHeight == c.maxHeight) alto.toFloat() else max(hExacto, c.minHeight.toFloat())
        layout(ancho, alto) {
            placeables.forEachIndexed { i, p ->
                val ew = p.anchoExacto(medibles[i].css)
                val eh = p.altoExacto(medibles[i].css)
                // misma regla de Alignment, pero con decimales
                val fx = when (alineacion) {
                    Alignment.TopStart, Alignment.CenterStart, Alignment.BottomStart -> 0f
                    Alignment.TopEnd, Alignment.CenterEnd, Alignment.BottomEnd -> w - ew
                    else -> (w - ew) / 2f
                }
                val fy = when (alineacion) {
                    Alignment.TopStart, Alignment.TopCenter, Alignment.TopEnd -> 0f
                    Alignment.BottomStart, Alignment.BottomCenter, Alignment.BottomEnd -> h - eh
                    else -> (h - eh) / 2f
                }
                colocar(p, medibles[i].css, datos.residuoX + fx, datos.residuoY + fy)
            }
        }
    }
}
