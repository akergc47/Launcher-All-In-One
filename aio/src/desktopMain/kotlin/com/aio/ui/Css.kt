package com.aio.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.ParentDataModifier
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/*
 * Filas, columnas y cajas que acomodan como el navegador de las ilustraciones (flexbox).
 *
 * Compose mide en píxeles enteros y redondea cada texto hacia arriba; el navegador usa decimales y solo redondea
 * al pintar. En una fila de varios textos esa diferencia se suma (2–4 px al final). Aquí cada elemento avisa a su
 * contenedor cuánto le sobra respecto a su medida exacta («sobra»), y el contenedor coloca a cada hijo donde lo
 * pondría el navegador (posición exacta acumulada y redondeada solo al final, ver [DatosCss.residuoX]).
 */

/** align-items / align-self. [Estirar] es el valor de CSS por omisión en columnas («.col»). */
enum class AlinearCss { Inicio, Centro, Fin, Estirar }

/** justify-content. */
enum class Justificar { Inicio, Centro, Fin, Entre }

/** Lo que un hijo le dice a su FilaCss/ColumnaCss/CajaCss. */
class DatosCss {
    /** Píxeles de más (o de menos, si es negativo) del tamaño entero medido respecto al exacto. */
    var sobraAncho: Float = 0f
    var sobraAlto: Float = 0f
    /** flex-grow. */
    var crecer: Float = 0f
    /** flex-shrink (CSS: 1). Solo encoge a los hijos flexibles (con [crecer] o [base]). */
    var encoger: Float = 1f
    /** flex-basis en dp; NaN = auto (su tamaño propio). */
    var base: Float = Float.NaN
    /**
     * La base es «0%» (flex:1): si el contenedor no tiene tamaño en ese eje (p. ej. mientras se calcula el alto de
     * una fila de la rejilla) cuenta su contenido, como en CSS.
     */
    var basePorcentaje: Boolean = false
    /** min-width (o min-height en columna) en dp al encoger; NaN = 0. */
    var minimo: Float = Float.NaN
    /** align-self. */
    var alinear: AlinearCss? = null
    /**
     * Lo que el contenedor tuvo que redondear al colocar este nodo (posición exacta − entera). El nodo lo suma a las
     * posiciones de sus hijos, así solo se redondea la posición final en la pantalla, como hace el navegador.
     */
    var residuoX: Float = 0f
    var residuoY: Float = 0f
    /**
     * Cuando el contenedor lo mide con un tamaño fijo (flex, estirar, rejilla): lo que el tamaño exacto que le tocó
     * tiene de más (o de menos) respecto al entero con que lo midió; NaN si no. Como el relleno es entero, sirve
     * igual por dentro del relleno: así se centra y se reparte con el tamaño real y no con el entero.
     */
    var deltaAncho: Float = Float.NaN
    var deltaAlto: Float = Float.NaN
    /** position:absolute dentro de una CajaCss (ver [absolutoCss]). */
    var absoluto: Absoluto? = null
    /** grid-column: span n dentro de una RejillaCss. */
    var columnas: Int = 1
    /** margin-top:auto (en columna) o margin-left:auto (en fila): se lleva el espacio libre antes de él. */
    var margenAuto: Boolean = false

    internal val flexible get() = crecer > 0f || !base.isNaN()

    internal fun copiarFlexDe(o: DatosCss) {
        crecer = o.crecer; encoger = o.encoger; base = o.base; basePorcentaje = o.basePorcentaje
        minimo = o.minimo; alinear = o.alinear; absoluto = o.absoluto
        columnas = o.columnas
        margenAuto = o.margenAuto
    }
}

/** top/right/bottom/left y tamaño de un hijo con position:absolute (dp; NaN = auto; los % sobre la caja). */
data class Absoluto(
    val arriba: Float, val derecha: Float, val abajo: Float, val izquierda: Float,
    val ancho: Float, val alto: Float, val anchoPct: Float, val altoPct: Float,
)

private class ModificadorDatosCss(val propio: DatosCss?, val cambio: (DatosCss) -> Unit) : ParentDataModifier {
    override fun Density.modifyParentData(parentData: Any?): Any {
        val d = propio ?: (parentData as? DatosCss) ?: DatosCss()
        // Un modificador de más adentro (flex, alineación) ya creó datos: se pasan a los propios.
        if (propio != null && parentData is DatosCss && parentData !== propio) propio.copiarFlexDe(parentData)
        cambio(d)
        return d
    }

    override fun equals(other: Any?) = other is ModificadorDatosCss && other.propio === propio && other.cambio === cambio
    override fun hashCode() = (propio?.hashCode() ?: 0) * 31 + cambio.hashCode()
}

private val sinCambio: (DatosCss) -> Unit = {}

/** El nodo publica sus [datos] (sobra exacta) a su contenedor CSS. */
fun Modifier.datosCss(datos: DatosCss): Modifier = this.then(ModificadorDatosCss(datos, sinCambio))

/** flex: [crecer] [encoger] [base] y min-width/min-height [minimo]. Solo en FilaCss/ColumnaCss. */
fun Modifier.flexCss(crecer: Float = 0f, encoger: Float = 1f, base: Dp = Dp.Unspecified, minimo: Dp = Dp.Unspecified): Modifier =
    this.then(
        ModificadorDatosCss(null) {
            it.crecer = crecer; it.encoger = encoger
            it.base = if (base.isSpecified) base.value else Float.NaN
            it.minimo = if (minimo.isSpecified) minimo.value else Float.NaN
            it.basePorcentaje = false
        },
    )

/** «flex:1; min-width:0»: se reparte el espacio libre. */
fun Modifier.pesoCss(peso: Float = 1f): Modifier = this.then(
    ModificadorDatosCss(null) {
        it.crecer = peso; it.encoger = 1f; it.base = 0f; it.minimo = 0f; it.basePorcentaje = true
    },
)

/**
 * margin-top:auto (en una columna) o margin-left:auto (en una fila): el espacio libre de la línea va antes de este
 * hijo (si no hay espacio libre, nada; el hijo no se aprieta).
 */
fun Modifier.margenAutoCss(): Modifier = this.then(ModificadorDatosCss(null) { it.margenAuto = true })

/**
 * width:100% con aspect-ratio [anchoSobreAlto] (p. ej. 3/4): el alto exacto suele tener decimales (157 × 4/3 =
 * 209.33). Se mide con el entero más cercano y se avisa del resto al contenedor (sobraAlto: coloca lo que sigue
 * con el alto exacto) y a la caja (deltaAlto: lo de adentro que va abajo, p. ej. bottom:8, queda en su lugar
 * exacto), como en el navegador. Solo en una [CajaCss] (o algo que publique sus [DatosCss]).
 */
fun Modifier.proporcionCss(anchoSobreAlto: Float): Modifier = composed {
    val ref = remember { arrayOfNulls<DatosCss>(1) }
    val guardar = remember { { d: DatosCss -> ref[0] = d } }
    this.layout { m, c ->
        val d = ref[0]
        val w = c.maxWidth
        val wExacto = w + (d?.deltaAncho?.takeIf { !it.isNaN() } ?: 0f)
        val hExacto = wExacto / anchoSobreAlto
        val h = kotlin.math.round(hExacto).toInt()
        d?.deltaAlto = hExacto - h
        val p = m.measure(Constraints.fixed(w, h))
        d?.sobraAlto = h - hExacto
        layout(w, h) { p.place(0, 0) }
    }.then(ModificadorDatosCss(null, guardar))
}

/** align-self. */
fun Modifier.alinearCss(a: AlinearCss): Modifier = this.then(ModificadorDatosCss(null) { it.alinear = a })

/**
 * position:absolute dentro de una [CajaCss] (la caja es el bloque contenedor). Lo que no se da queda en auto:
 * con izquierda y derecha el ancho sale de la caja; con [anchoPct] es ese porcentaje del ancho de la caja.
 */
fun Modifier.absolutoCss(
    arriba: Dp = Dp.Unspecified,
    derecha: Dp = Dp.Unspecified,
    abajo: Dp = Dp.Unspecified,
    izquierda: Dp = Dp.Unspecified,
    ancho: Dp = Dp.Unspecified,
    alto: Dp = Dp.Unspecified,
    anchoPct: Float = Float.NaN,
    altoPct: Float = Float.NaN,
): Modifier {
    fun v(d: Dp) = if (d.isSpecified) d.value else Float.NaN
    val a = Absoluto(v(arriba), v(derecha), v(abajo), v(izquierda), v(ancho), v(alto), anchoPct, altoPct)
    return this.then(ModificadorDatosCss(null) { it.absoluto = a })
}

private val Measurable.css: DatosCss? get() = parentData as? DatosCss
private fun Placeable.anchoExacto(d: DatosCss?) = width - (d?.sobraAncho ?: 0f)
private fun Placeable.altoExacto(d: DatosCss?) = height - (d?.sobraAlto ?: 0f)

/** Redondeo del navegador al pintar: la mitad sube. */
internal fun px(v: Float): Int = floor(v + 0.5f).toInt()

private fun desplazar(a: AlinearCss, espacio: Float): Float = when (a) {
    AlinearCss.Inicio, AlinearCss.Estirar -> 0f
    AlinearCss.Centro -> espacio / 2f
    AlinearCss.Fin -> espacio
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
 * Flexbox de una línea o varias ([envolver]) en la dirección [horizontal].
 *
 * Los hijos sin flex se miden una vez con su tamaño propio; los flexibles ([flexCss]/[pesoCss]) parten de su base,
 * crecen con el espacio libre o encogen (respetando su mínimo) y se miden al final con su tamaño exacto.
 * Con [alinear] = Estirar, los hijos toman el tamaño del contenedor en el otro eje cuando ese tamaño es fijo.
 */
private fun MeasureScope.flex(
    datos: DatosCss,
    horizontal: Boolean,
    medibles: List<Measurable>,
    c: Constraints,
    separacion: Dp,
    separacionLineas: Dp,
    alinear: AlinearCss,
    justificar: Justificar,
    envolver: Boolean,
): MeasureResult {
    val gap = separacion.toPx()
    val gapLineas = separacionLineas.toPx()
    val maxPrin = if (horizontal) c.maxWidth else c.maxHeight
    val minPrin = if (horizontal) c.minWidth else c.minHeight
    val maxCruz = if (horizontal) c.maxHeight else c.maxWidth
    val minCruz = if (horizontal) c.minHeight else c.minWidth
    val acotado = maxPrin != Constraints.Infinity
    val deltaPrin = if (horizontal) datos.deltaAncho else datos.deltaAlto
    val deltaCruz = if (horizontal) datos.deltaAlto else datos.deltaAncho
    val disponible = if (!acotado) Float.POSITIVE_INFINITY
    else if (minPrin == maxPrin && !deltaPrin.isNaN()) maxPrin + deltaPrin else maxPrin.toFloat()
    val cruzFija = minCruz == maxCruz && maxCruz != Constraints.Infinity
    val cruzExacta = if (cruzFija && !deltaCruz.isNaN()) maxCruz + deltaCruz else maxCruz.toFloat()
    // le dice al hijo cuánto difiere el tamaño exacto que le toca del entero con que se le mide (NaN = no aplica)
    fun asignar(d: DatosCss?, prin: Float, cruz: Float) {
        if (d == null) return
        if (horizontal) { d.deltaAncho = prin; d.deltaAlto = cruz } else { d.deltaAlto = prin; d.deltaAncho = cruz }
    }
    fun prin(p: Placeable, d: DatosCss?) = if (horizontal) p.anchoExacto(d) else p.altoExacto(d)
    fun cruz(p: Placeable, d: DatosCss?) = if (horizontal) p.altoExacto(d) else p.anchoExacto(d)
    fun restr(prinMin: Int, prinMax: Int, cruzMin: Int, cruzMax: Int) =
        if (horizontal) Constraints(prinMin, prinMax, cruzMin, cruzMax) else Constraints(cruzMin, cruzMax, prinMin, prinMax)
    fun estira(d: DatosCss?) = (d?.alinear ?: alinear) == AlinearCss.Estirar && cruzFija
    // Con align-self: stretch puesto a mano y el otro eje sin tamaño fijo (p. ej. una barra debajo de un texto
    // en una columna que mide lo que su texto): se mide al final con el tamaño de los demás en el otro eje.
    fun diferido(d: DatosCss?) = !cruzFija && d?.alinear == AlinearCss.Estirar
    // flex:1 (base 0%) sin tamaño del contenedor en ese eje: cuenta como de tamaño propio
    fun flexible(d: DatosCss?) = d?.flexible == true && !(d.basePorcentaje && !acotado)

    val n = medibles.size
    val placeables = arrayOfNulls<Placeable>(n)
    val hip = FloatArray(n)
    // 1) tamaño hipotético: los que no son flexibles se miden ya
    var usado = 0f
    // position:absolute dentro de la fila o columna: no entra en el acomodo (se coloca al final, ver abajo)
    val esAbsoluto = BooleanArray(n) { medibles[it].css?.absoluto != null }
    for (i in 0 until n) {
        val d = medibles[i].css
        if (esAbsoluto[i] || diferido(d)) continue
        if (flexible(d)) {
            hip[i] = if (d!!.base.isNaN()) 0f else d.base * density
        } else {
            // flex:none (encoger = 0): no se aprieta aunque no quepa (se sale y, si el contenedor recorta, se corta)
            // lo que queda, redondeado hacia arriba: el contenedor ya se midió con un entero (p. ej. 596 en vez de
            // 596.66) y con floor un hijo que sí cabe (88.2 en 88.87) se apretaría a 88
            // en columna el alto de un hijo nunca se limita a lo que queda (CSS: min-height:auto; si no cabe, se sale)
            val resto = if (!acotado || d?.encoger == 0f || !horizontal) Constraints.Infinity
            else if (envolver) maxPrin else max(0, kotlin.math.ceil(disponible - usado - 0.001f).toInt())
            asignar(d, Float.NaN, if (estira(d)) cruzExacta - maxCruz else Float.NaN)
            val p = medibles[i].measure(restr(0, resto, if (estira(d)) maxCruz else 0, maxCruz))
            placeables[i] = p
            hip[i] = prin(p, d)
            usado += hip[i] + gap
        }
    }
    val cruzDiferidos = (0 until n).filter { placeables[it] != null }.maxOfOrNull { cruz(placeables[it]!!, medibles[it].css) } ?: 0f
    for (i in 0 until n) {
        val d = medibles[i].css
        if (esAbsoluto[i] || !diferido(d)) continue
        val cz = px(cruzDiferidos)
        hip[i] = if (flexible(d)) (if (d!!.base.isNaN()) 0f else d.base * density)
        else (if (horizontal) medibles[i].maxIntrinsicWidth(cz) else medibles[i].maxIntrinsicHeight(cz)).toFloat()
    }
    // 2) líneas
    val lineas = mutableListOf<List<Int>>()
    val enFlujo = (0 until n).filter { !esAbsoluto[it] }
    if (!envolver || !acotado) {
        lineas += enFlujo
    } else {
        var actual = mutableListOf<Int>()
        var pos = 0f
        for (i in enFlujo) {
            if (actual.isNotEmpty() && pos + hip[i] > disponible + 0.01f) {
                lineas += actual; actual = mutableListOf(); pos = 0f
            }
            actual += i
            pos += hip[i] + gap
        }
        if (actual.isNotEmpty()) lineas += actual
    }
    // 3) por línea: crecer o encoger, posiciones y tamaño en el otro eje
    val tam = hip.copyOf()
    val posPrin = FloatArray(n)
    val posCruz = FloatArray(n)
    var cruzTotal = 0f
    var prinMax = 0f
    val hayCrecer = enFlujo.any { (medibles[it].css?.crecer ?: 0f) > 0f }
    for ((k, linea) in lineas.withIndex()) {
        val gaps = gap * (linea.count() - 1).coerceAtLeast(0)
        var libre = if (acotado) disponible - linea.sumOf { tam[it].toDouble() }.toFloat() - gaps else 0f
        if (libre > 0f) {
            val sumaCrecer = linea.sumOf { (medibles[it].css?.crecer ?: 0f).toDouble() }.toFloat()
            if (sumaCrecer > 0f) for (i in linea) tam[i] += libre * (medibles[i].css?.crecer ?: 0f) / sumaCrecer
        } else if (libre < 0f) {
            // encoger con base × flex-shrink; quien llega a su mínimo se congela y se reparte de nuevo
            val congelado = BooleanArray(n) { i -> esAbsoluto[i] || medibles[i].css?.flexible != true || (medibles[i].css?.encoger ?: 0f) <= 0f }
            var vueltas = 0
            while (libre < -0.001f && vueltas++ < n) {
                val peso = linea.filter { !congelado[it] }.sumOf { (medibles[it].css!!.encoger * hip[it]).toDouble() }.toFloat()
                if (peso <= 0f) break
                var nuevoLibre = libre
                for (i in linea) {
                    if (congelado[i]) continue
                    val d = medibles[i].css!!
                    val minimo = if (d.minimo.isNaN()) 0f else d.minimo * density
                    val quita = -libre * d.encoger * hip[i] / peso
                    val nuevo = tam[i] - quita
                    if (nuevo <= minimo) {
                        nuevoLibre += tam[i] - minimo; tam[i] = minimo; congelado[i] = true
                    } else {
                        nuevoLibre += quita; tam[i] = nuevo
                    }
                }
                libre = nuevoLibre
            }
        }
        val total = linea.sumOf { tam[it].toDouble() }.toFloat() + gaps
        // sin tope (p. ej. dentro de algo que se desplaza) pero con alto mínimo: el contenedor mide al menos eso
        // (min-height de CSS) y ese espacio se reparte igual
        val sobrante = if (acotado) max(0f, disponible - total) else max(0f, minPrin - total)
        // los márgenes automáticos se llevan el espacio libre antes que justify-content
        val autos = linea.count { medibles[it].css?.margenAuto == true }
        val porAuto = if (autos > 0) sobrante / autos else 0f
        var x = if (autos > 0) 0f else when (justificar) {
            Justificar.Inicio, Justificar.Entre -> 0f
            Justificar.Centro -> sobrante / 2f
            Justificar.Fin -> sobrante
        }
        val extra = if (autos == 0 && justificar == Justificar.Entre && linea.count() > 1) sobrante / (linea.count() - 1) else 0f
        // flex-wrap con align-items: stretch y sin tamaño fijo en el otro eje: la línea mide lo que su hijo más
        // grande (con el tamaño que le tocó) y los que se miden aquí se estiran a eso (null: no aplica o no se pudo
        // saber, p. ej. un hijo que no da sus medidas intrínsecas)
        val cruzLineaEstirada: Int? = if (!envolver || alinear != AlinearCss.Estirar || cruzFija) null else runCatching {
            linea.maxOf { i ->
                placeables[i]?.let { kotlin.math.ceil(cruz(it, medibles[i].css) - 0.001f).toInt() }
                    ?: if (horizontal) medibles[i].maxIntrinsicHeight(max(0, px(tam[i]))) else medibles[i].maxIntrinsicWidth(max(0, px(tam[i])))
            }.coerceAtMost(maxCruz)
        }.getOrNull()
        for (i in linea) {
            if (medibles[i].css?.margenAuto == true) x += porAuto
            posPrin[i] = x
            if (placeables[i] == null) {
                val t = max(0, px(x + tam[i]) - px(x))
                val d = medibles[i].css
                val cz = px(cruzDiferidos)
                asignar(d, tam[i] - t, if (estira(d)) cruzExacta - maxCruz else if (diferido(d)) cruzDiferidos - cz else Float.NaN)
                val estirado = cruzLineaEstirada != null && (d?.alinear ?: alinear) == AlinearCss.Estirar
                placeables[i] = medibles[i].measure(
                    if (diferido(d)) restr(t, t, cz, cz)
                    else if (estirado) restr(t, t, cruzLineaEstirada!!, cruzLineaEstirada)
                    else restr(t, t, if (estira(d)) maxCruz else 0, maxCruz),
                )
                // su tamaño en el eje principal es el exacto que le tocó
                if (d != null) {
                    if (horizontal) d.sobraAncho = t - tam[i] else d.sobraAlto = t - tam[i]
                }
            }
            x += tam[i] + gap + extra
        }
        prinMax = max(prinMax, total)
        val cruzLinea = if (cruzFija && lineas.size == 1) cruzExacta
        else linea.maxOfOrNull { cruz(placeables[it]!!, medibles[it].css) } ?: 0f
        for (i in linea) {
            val a = medibles[i].css?.alinear ?: alinear
            posCruz[i] = cruzTotal + desplazar(a, cruzLinea - cruz(placeables[i]!!, medibles[i].css))
        }
        cruzTotal += cruzLinea + if (k < lineas.lastIndex) gapLineas else 0f
    }
    val hayAutos = enFlujo.any { medibles[it].css?.margenAuto == true }
    val llenoPrin = acotado && (hayCrecer || hayAutos || justificar != Justificar.Inicio || minPrin == maxPrin)
    val (prinEntero, sobraPrin) = enteroYSobra(prinMax, minPrin, maxPrin, llenoPrin)
    val (cruzEntero, sobraCruz) = enteroYSobra(cruzTotal, minCruz, maxCruz, cruzFija)
    if (horizontal) {
        datos.sobraAncho = sobraPrin; datos.sobraAlto = sobraCruz
    } else {
        datos.sobraAlto = sobraPrin; datos.sobraAncho = sobraCruz
    }
    val ancho = if (horizontal) prinEntero else cruzEntero
    val alto = if (horizontal) cruzEntero else prinEntero
    // los absolutos, respecto a la caja de esta fila o columna (que es su bloque contenedor)
    val posAbs = if (esAbsoluto.any { it }) {
        val w = ancho - (if (horizontal) sobraPrin else sobraCruz)
        val h = alto - (if (horizontal) sobraCruz else sobraPrin)
        medirAbsolutos(medibles, placeables, w, h, c)
    } else emptyMap()
    return layout(ancho, alto) {
        for (i in 0 until n) {
            val abs = posAbs[i]
            val x = abs?.first ?: if (horizontal) posPrin[i] else posCruz[i]
            val y = abs?.second ?: if (horizontal) posCruz[i] else posPrin[i]
            colocar(placeables[i]!!, medibles[i].css, datos.residuoX + x, datos.residuoY + y)
        }
    }
}

/**
 * «.row» de las ilustraciones: display:flex en fila con gap, align-items (por omisión centro, como «.row»),
 * justify-content y, si [envolver], flex-wrap.
 */
@Composable
fun FilaCss(
    modifier: Modifier = Modifier,
    separacion: Dp = 0.dp,
    alinear: AlinearCss = AlinearCss.Centro,
    justificar: Justificar = Justificar.Inicio,
    envolver: Boolean = false,
    separacionFilas: Dp = separacion,
    contenido: @Composable () -> Unit,
) {
    val datos = remember { DatosCss() }
    Layout(contenido, modifier.datosCss(datos), PoliticaFlex(datos, true, separacion, separacionFilas, alinear, justificar, envolver))
}

/**
 * «.col» de las ilustraciones: display:flex en columna con gap. [alinear] es align-items (CSS: estirar; con
 * ancho fijo los hijos toman todo el ancho). Los hijos con [pesoCss] se reparten el alto libre («flex:1»).
 */
@Composable
fun ColumnaCss(
    modifier: Modifier = Modifier,
    separacion: Dp = 0.dp,
    alinear: AlinearCss = AlinearCss.Estirar,
    justificar: Justificar = Justificar.Inicio,
    contenido: @Composable () -> Unit,
) {
    val datos = remember { DatosCss() }
    Layout(contenido, modifier.datosCss(datos), PoliticaFlex(datos, false, separacion, 0.dp, alinear, justificar, false))
}

/**
 * FilaCss y ColumnaCss: miden con [flex] y dan sus medidas intrínsecas con la misma lógica (p. ej. el alto de una
 * fila que se envuelve con el ancho que le tocaría a cada hijo), para quien las pide (la rejilla que estira sus filas,
 * una fila envuelta que estira sus líneas).
 */
private class PoliticaFlex(
    val datos: DatosCss,
    val horizontal: Boolean,
    val separacion: Dp,
    val separacionLineas: Dp,
    val alinear: AlinearCss,
    val justificar: Justificar,
    val envolver: Boolean,
) : MeasurePolicy {
    override fun MeasureScope.measure(medibles: List<Measurable>, c: Constraints): MeasureResult =
        flex(datos, horizontal, medibles, c, separacion, separacionLineas, alinear, justificar, envolver)

    private fun List<IntrinsicMeasurable>.normales() = filter { (it.parentData as? DatosCss)?.absoluto == null }

    /** A lo largo (el ancho de una fila, el alto de una columna): uno tras otro, con su separación. */
    private fun IntrinsicMeasureScope.largo(medibles: List<IntrinsicMeasurable>, otro: Int, minimo: Boolean): Int {
        val m = medibles.normales()
        if (m.isEmpty()) return 0
        fun de(x: IntrinsicMeasurable) =
            if (horizontal) (if (minimo) x.minIntrinsicWidth(otro) else x.maxIntrinsicWidth(otro))
            else (if (minimo) x.minIntrinsicHeight(otro) else x.maxIntrinsicHeight(otro))
        // lo más angosto de una fila que se envuelve: su hijo más ancho (cada uno puede ir en su propia línea)
        if (horizontal && envolver && minimo) return m.maxOf { de(it) }
        return kotlin.math.ceil(m.sumOf { de(it).toDouble() }.toFloat() + separacion.toPx() * (m.size - 1) - 0.001f).toInt()
    }

    /** A lo ancho (el alto de una fila, el ancho de una columna). */
    private fun IntrinsicMeasureScope.ancho(medibles: List<IntrinsicMeasurable>, otro: Int, minimo: Boolean): Int {
        val m = medibles.normales()
        if (m.isEmpty()) return 0
        fun cruzDe(x: IntrinsicMeasurable, t: Int) =
            if (horizontal) (if (minimo) x.minIntrinsicHeight(t) else x.maxIntrinsicHeight(t))
            else (if (minimo) x.minIntrinsicWidth(t) else x.maxIntrinsicWidth(t))
        // columna: lo que mide su hijo más ancho
        if (!horizontal) return m.maxOf { cruzDe(it, otro) }
        // fila: el ancho se reparte como al medir (sin tope: cada uno con su ancho propio, en una sola línea) y cada
        // línea mide lo que su hijo más alto con el ancho que le tocó
        val acotado = otro != Constraints.Infinity
        val disponible = if (acotado) otro.toFloat() else Float.POSITIVE_INFINITY
        val gap = separacion.toPx()
        val n = m.size
        val d = m.map { it.parentData as? DatosCss }
        fun flexible(k: Int) = d[k]?.flexible == true && !(d[k]!!.basePorcentaje && !acotado)
        val hip = FloatArray(n)
        var usado = 0f
        for (k in 0 until n) {
            if (flexible(k)) {
                hip[k] = d[k]!!.base.takeIf { !it.isNaN() }?.times(density) ?: 0f
            } else {
                val resto = if (!acotado || d[k]?.encoger == 0f) Float.POSITIVE_INFINITY
                else if (envolver) disponible else max(0f, kotlin.math.ceil(disponible - usado - 0.001f))
                hip[k] = min(m[k].maxIntrinsicWidth(Constraints.Infinity).toFloat(), resto)
                usado += hip[k] + gap
            }
        }
        val lineas = mutableListOf<List<Int>>()
        if (!envolver || !acotado) {
            lineas += (0 until n).toList()
        } else {
            var actual = mutableListOf<Int>()
            var pos = 0f
            for (k in 0 until n) {
                if (actual.isNotEmpty() && pos + hip[k] > disponible + 0.01f) {
                    lineas += actual; actual = mutableListOf(); pos = 0f
                }
                actual += k
                pos += hip[k] + gap
            }
            if (actual.isNotEmpty()) lineas += actual
        }
        val tam = hip.copyOf()
        var total = 0f
        for ((j, linea) in lineas.withIndex()) {
            val gaps = gap * (linea.size - 1).coerceAtLeast(0)
            var libre = if (acotado) disponible - linea.sumOf { tam[it].toDouble() }.toFloat() - gaps else 0f
            if (libre > 0f) {
                val suma = linea.sumOf { (d[it]?.crecer ?: 0f).toDouble() }.toFloat()
                if (suma > 0f) for (k in linea) if (flexible(k)) tam[k] += libre * (d[k]?.crecer ?: 0f) / suma
            } else if (libre < 0f) {
                val congelado = BooleanArray(n) { k -> !flexible(k) || (d[k]?.encoger ?: 0f) <= 0f }
                var vueltas = 0
                while (libre < -0.001f && vueltas++ < n) {
                    val peso = linea.filter { !congelado[it] }.sumOf { (d[it]!!.encoger * hip[it]).toDouble() }.toFloat()
                    if (peso <= 0f) break
                    var nuevoLibre = libre
                    for (k in linea) {
                        if (congelado[k]) continue
                        val minimoK = d[k]!!.minimo.let { if (it.isNaN()) 0f else it * density }
                        val quita = -libre * d[k]!!.encoger * hip[k] / peso
                        val nuevo = tam[k] - quita
                        if (nuevo <= minimoK) {
                            nuevoLibre += tam[k] - minimoK; tam[k] = minimoK; congelado[k] = true
                        } else {
                            nuevoLibre += quita; tam[k] = nuevo
                        }
                    }
                    libre = nuevoLibre
                }
            }
            total += linea.maxOf { k -> cruzDe(m[k], if (tam[k].isInfinite()) Constraints.Infinity else max(0, px(tam[k]))) }
            if (j < lineas.lastIndex) total += separacionLineas.toPx()
        }
        return kotlin.math.ceil(total - 0.001f).toInt()
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) =
        if (horizontal) largo(measurables, height, true) else ancho(measurables, height, true)
    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) =
        if (horizontal) largo(measurables, height, false) else ancho(measurables, height, false)
    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) =
        if (horizontal) ancho(measurables, width, true) else largo(measurables, width, true)
    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) =
        if (horizontal) ancho(measurables, width, false) else largo(measurables, width, false)
}

/**
 * Caja que coloca a sus hijos con [alineacion] usando sus medidas exactas (p. ej. el nombre abajo a la izquierda
 * de la portada, o el texto centrado de una pastilla). Los hijos con [absolutoCss] van con position:absolute
 * respecto a la caja (no cuentan para su tamaño), en el orden en que aparecen (los de después quedan encima).
 */
@Composable
fun CajaCss(
    modifier: Modifier = Modifier,
    alineacion: Alignment = Alignment.TopStart,
    contenido: @Composable () -> Unit,
) {
    val datos = remember { DatosCss() }
    Layout(contenido, modifier.datosCss(datos), PoliticaCajaCss(datos, alineacion))
}

/** Medidas «intrínsecas» de una CajaCss: las de sus hijos normales (los absolutos no cuentan, como en CSS). */
private abstract class IntrinsecosCaja : MeasurePolicy {
    private fun List<IntrinsicMeasurable>.normales() = filter { (it.parentData as? DatosCss)?.absoluto == null }
    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) =
        measurables.normales().maxOfOrNull { it.minIntrinsicWidth(height) } ?: 0
    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) =
        measurables.normales().maxOfOrNull { it.maxIntrinsicWidth(height) } ?: 0
    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) =
        measurables.normales().maxOfOrNull { it.minIntrinsicHeight(width) } ?: 0
    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) =
        measurables.normales().maxOfOrNull { it.maxIntrinsicHeight(width) } ?: 0
}

private class PoliticaCajaCss(val datos: DatosCss, val alineacion: Alignment) : IntrinsecosCaja() {
    override fun MeasureScope.measure(medibles: List<Measurable>, c: Constraints): MeasureResult {
        // primero los normales (dan el tamaño de la caja); los absolutos no cuentan para el tamaño
        val normales = medibles.indices.filter { medibles[it].css?.absoluto == null }
        val placeables = arrayOfNulls<Placeable>(medibles.size)
        // La caja pasa a sus hijos lo que su tamaño exacto tiene de más que el entero: un hijo que la llena (p. ej.
        // fillMaxWidth) recibe el ancho exacto, no el entero, como en CSS. Si ningún hijo la llena, no se usa.
        val pasaAncho = c.hasBoundedWidth && !datos.deltaAncho.isNaN()
        val pasaAlto = c.hasBoundedHeight && !datos.deltaAlto.isNaN()
        for (i in normales) {
            medibles[i].css?.let { d ->
                d.deltaAncho = if (pasaAncho) datos.deltaAncho else Float.NaN
                d.deltaAlto = if (pasaAlto) datos.deltaAlto else Float.NaN
            }
            placeables[i] = medibles[i].measure(c.copy(minWidth = 0, minHeight = 0))
        }
        val wExacto = normales.maxOfOrNull { placeables[it]!!.anchoExacto(medibles[it].css) } ?: 0f
        val hExacto = normales.maxOfOrNull { placeables[it]!!.altoExacto(medibles[it].css) } ?: 0f
        val (ancho, sobraW) = enteroYSobra(wExacto, c.minWidth, c.maxWidth, c.minWidth == c.maxWidth)
        val (alto, sobraH) = enteroYSobra(hExacto, c.minHeight, c.maxHeight, c.minHeight == c.maxHeight)
        datos.sobraAncho = sobraW
        datos.sobraAlto = sobraH
        val w = if (c.minWidth == c.maxWidth) ancho + (datos.deltaAncho.takeIf { !it.isNaN() } ?: 0f) else max(wExacto, c.minWidth.toFloat())
        val h = if (c.minHeight == c.maxHeight) alto + (datos.deltaAlto.takeIf { !it.isNaN() } ?: 0f) else max(hExacto, c.minHeight.toFloat())
        // los absolutos, con el tamaño de la caja ya conocido
        val posAbs = medirAbsolutos(medibles, placeables, w, h, c)
        return layout(ancho, alto) {
            placeables.forEachIndexed { i, p ->
                p!!
                val abs = posAbs[i]
                if (abs != null) {
                    colocar(p, medibles[i].css, datos.residuoX + abs.first, datos.residuoY + abs.second)
                    return@forEachIndexed
                }
                val ew = p.anchoExacto(medibles[i].css)
                val eh = p.altoExacto(medibles[i].css)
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

/**
 * Mide los hijos con position:absolute de una caja de [w]×[h] (exactos) y devuelve dónde va cada uno (respecto a la
 * caja). Deja su Placeable en [placeables].
 */
private fun MeasureScope.medirAbsolutos(
    medibles: List<Measurable>,
    placeables: Array<Placeable?>,
    w: Float,
    h: Float,
    c: Constraints,
): Map<Int, Pair<Float, Float>> {
    val posAbs = HashMap<Int, Pair<Float, Float>>()
    for (i in medibles.indices) {
        val a = medibles[i].css?.absoluto ?: continue
        val d = density
        fun f(v: Float) = if (v.isNaN()) Float.NaN else v * d
        val (ar, de, ab, iz) = listOf(f(a.arriba), f(a.derecha), f(a.abajo), f(a.izquierda))
        val anchoFijo = when {
            !a.ancho.isNaN() -> a.ancho * d
            !a.anchoPct.isNaN() -> w * a.anchoPct
            !iz.isNaN() && !de.isNaN() -> max(0f, w - iz - de)
            else -> Float.NaN
        }
        val altoFijo = when {
            !a.alto.isNaN() -> a.alto * d
            !a.altoPct.isNaN() -> h * a.altoPct
            !ar.isNaN() && !ab.isNaN() -> max(0f, h - ar - ab)
            else -> Float.NaN
        }
        val x0 = if (!iz.isNaN()) iz else if (!de.isNaN() && !anchoFijo.isNaN()) w - de - anchoFijo else Float.NaN
        val y0 = if (!ar.isNaN()) ar else if (!ab.isNaN() && !altoFijo.isNaN()) h - ab - altoFijo else Float.NaN
        // sin ancho: se acomoda («shrink-to-fit») en el ancho de la caja menos left y right
        val cw = if (anchoFijo.isNaN()) {
            val disp = w - (iz.takeIf { !it.isNaN() } ?: 0f) - (de.takeIf { !it.isNaN() } ?: 0f)
            Constraints(maxWidth = if (w > 0f) max(0, kotlin.math.ceil(disp - 0.01f).toInt()) else c.maxWidth)
        } else {
            val t = max(0, px((x0.takeIf { !it.isNaN() } ?: 0f) + anchoFijo) - px(x0.takeIf { !it.isNaN() } ?: 0f)); Constraints(t, t)
        }
        val ch = if (altoFijo.isNaN()) (0 to c.maxHeight) else {
            val t = max(0, px((y0.takeIf { !it.isNaN() } ?: 0f) + altoFijo) - px(y0.takeIf { !it.isNaN() } ?: 0f)); t to t
        }
        val p = medibles[i].measure(Constraints(cw.minWidth, cw.maxWidth, ch.first, ch.second))
        placeables[i] = p
        val ew = if (anchoFijo.isNaN()) p.anchoExacto(medibles[i].css) else anchoFijo
        val eh = if (altoFijo.isNaN()) p.altoExacto(medibles[i].css) else altoFijo
        val x = if (!x0.isNaN()) x0 else if (!de.isNaN()) w - de - ew else 0f
        val y = if (!y0.isNaN()) y0 else if (!ab.isNaN()) h - ab - eh else 0f
        posAbs[i] = x to y
    }
    return posAbs
}

/** Ancho exacto (con decimales) que un hijo CSS publicó; para contenedores hechos a mano. */
fun anchoExacto(m: Measurable, p: Placeable): Float = p.anchoExacto(m.css)

/** Alto exacto (con decimales) que un hijo CSS publicó. */
fun altoExacto(m: Measurable, p: Placeable): Float = p.altoExacto(m.css)

/** Para contenedores hechos a mano: coloca con decimales y pasa el residuo al hijo. */
fun Placeable.PlacementScope.colocarCss(m: Measurable, p: Placeable, x: Float, y: Float) = colocar(p, m.css, x, y)

/** max-width en % del ancho disponible (con decimales hacia abajo, como el navegador al acomodar). */
fun Modifier.anchoMaximoPct(pct: Float): Modifier = this.layout { m, c ->
    val tope = if (c.hasBoundedWidth) floor(c.maxWidth * pct).toInt() else Constraints.Infinity
    val p = m.measure(c.copy(minWidth = minOf(c.minWidth, tope), maxWidth = tope))
    layout(p.width, p.height) { p.place(0, 0) }
}

/** grid-column: span [n] en una [RejillaCss]. */
fun Modifier.columnasCss(n: Int): Modifier = this.then(ModificadorDatosCss(null) { it.columnas = n })

/**
 * display:grid con [columnas] columnas iguales (repeat(n, minmax(0, 1fr))) y [separacion] entre celdas; cada hijo
 * ocupa [columnasCss] columnas y se acomodan en orden, fila por fila. Sin [estirar], cada hijo va al inicio de su
 * celda con su propio tamaño (a lo más el de la celda) y la fila mide lo del más alto. Con [estirar] (lo normal en
 * CSS para tarjetas) todos toman el ancho de su celda y el alto de su fila.
 */
@Composable
fun RejillaCss(
    columnas: Int,
    modifier: Modifier = Modifier,
    separacion: Dp = 0.dp,
    separacionFilas: Dp = separacion,
    estirar: Boolean = false,
    /** grid-template-columns con fracciones distintas (p. ej. 1.25fr 1fr .8fr); null = todas iguales. */
    fracciones: List<Float>? = null,
    /**
     * justify-items:start con hijos más anchos que su celda (minmax(0, 1fr)): el hijo se mide sin el tope de la
     * celda y se sale de ella, como en el navegador.
     */
    desbordar: Boolean = false,
    /**
     * repeat(auto-fill, minmax([autoLlenar], 1fr)): caben tantas columnas como quepan de ese ancho mínimo (con la
     * separación) y se reparten el ancho; [columnas] no se usa.
     */
    autoLlenar: Dp = Dp.Unspecified,
    contenido: @Composable () -> Unit,
) {
    val datos = remember { DatosCss() }
    Layout(contenido, modifier.datosCss(datos)) { medibles, c ->
        val gap = separacion.toPx()
        val gapF = separacionFilas.toPx()
        val total = if (c.hasBoundedWidth) c.maxWidth.toFloat() else 0f
        @Suppress("NAME_SHADOWING")
        val columnas = if (autoLlenar.isSpecified) max(1, floor((total + gap) / (autoLlenar.toPx() + gap)).toInt()) else columnas
        val libre = max(0f, total - gap * (columnas - 1))
        val fr = fracciones?.takeIf { it.size == columnas } ?: List(columnas) { 1f }
        val suma = fr.sum()
        // inicio de cada columna y su ancho exactos
        val anchoCol = FloatArray(columnas) { libre * fr[it] / suma }
        val inicioCol = FloatArray(columnas)
        for (k2 in 1 until columnas) inicioCol[k2] = inicioCol[k2 - 1] + anchoCol[k2 - 1] + gap
        fun anchoSpan(k0: Int, span: Int): Float = (k0 until k0 + span).sumOf { anchoCol[it].toDouble() }.toFloat() + (span - 1) * gap
        // acomodo: (fila, columna) de cada hijo
        val fila = IntArray(medibles.size)
        val col = IntArray(medibles.size)
        var f = 0
        var k = 0
        medibles.forEachIndexed { i, m ->
            val span = (m.css?.columnas ?: 1).coerceIn(1, columnas)
            if (k + span > columnas) { f++; k = 0 }
            fila[i] = f; col[i] = k
            k += span
            if (k >= columnas) { f++; k = 0 }
        }
        val filas = (fila.maxOrNull() ?: -1) + 1
        fun span(i: Int) = (medibles[i].css?.columnas ?: 1).coerceIn(1, columnas)
        fun x(i: Int) = inicioCol[col[i]]
        fun anchoExactoCelda(i: Int) = anchoSpan(col[i], span(i))
        fun ancho(i: Int): Int = max(0, px(x(i) + anchoExactoCelda(i)) - px(x(i)))
        val altoFila = FloatArray(filas)
        val placeables = arrayOfNulls<Placeable>(medibles.size)
        if (estirar) {
            for (i in medibles.indices) altoFila[fila[i]] = max(altoFila[fila[i]], medibles[i].maxIntrinsicHeight(ancho(i)).toFloat())
            for (i in medibles.indices) {
                val w = ancho(i)
                val h = px(altoFila[fila[i]])
                medibles[i].css?.let { it.deltaAncho = anchoExactoCelda(i) - w; it.deltaAlto = altoFila[fila[i]] - h }
                placeables[i] = medibles[i].measure(Constraints(w, w, h, h))
            }
        } else {
            for (i in medibles.indices) {
                val p = medibles[i].measure(if (desbordar) Constraints() else Constraints(maxWidth = ancho(i)))
                placeables[i] = p
                altoFila[fila[i]] = max(altoFila[fila[i]], p.altoExacto(medibles[i].css))
            }
        }
        val ys = FloatArray(filas)
        var y = 0f
        for (r in 0 until filas) {
            ys[r] = y
            y += altoFila[r] + if (r < filas - 1) gapF else 0f
        }
        val (alto, sobraH) = enteroYSobra(y, c.minHeight, c.maxHeight, false)
        datos.sobraAlto = sobraH
        layout(if (c.hasBoundedWidth) c.maxWidth else 0, alto) {
            placeables.forEachIndexed { i, p ->
                colocar(p!!, medibles[i].css, datos.residuoX + x(i), datos.residuoY + ys[fila[i]])
            }
        }
    }
}

/**
 * Fila de tarjetas con flex-wrap y align-items:stretch: cada hijo tiene su flex-basis y flex-grow ([flexCss]); se
 * acomodan por líneas como en CSS y todas las de una línea toman el alto de la más alta. (Se componen dos veces: una
 * para saber el alto natural de cada tarjeta con su ancho final y otra, la que se ve, con el alto de su línea.)
 */
@Composable
fun FilaTarjetasCss(
    modifier: Modifier = Modifier,
    separacion: Dp = 0.dp,
    separacionFilas: Dp = separacion,
    contenido: @Composable () -> Unit,
) {
    val datos = remember { DatosCss() }
    androidx.compose.ui.layout.SubcomposeLayout(modifier.datosCss(datos)) { c ->
        val gap = separacion.toPx()
        val gapF = separacionFilas.toPx()
        val total = if (c.hasBoundedWidth) c.maxWidth.toFloat() + (datos.deltaAncho.takeIf { !it.isNaN() && c.minWidth == c.maxWidth } ?: 0f) else 0f
        // la copia para medir no se anota para la revisión
        val medir = subcompose("medir") {
            androidx.compose.runtime.CompositionLocalProvider(LocalRegistroMedidas provides null, content = contenido)
        }
        val base = FloatArray(medir.size) { i -> medir[i].css?.base?.takeIf { !it.isNaN() }?.times(density) ?: medir[i].maxIntrinsicWidth(Constraints.Infinity).toFloat() }
        val crecer = FloatArray(medir.size) { i -> medir[i].css?.crecer ?: 0f }
        val lineas = mutableListOf<List<Int>>()
        var actual = mutableListOf<Int>()
        var pos = 0f
        for (i in medir.indices) {
            if (actual.isNotEmpty() && pos + base[i] > total + 0.01f) { lineas += actual; actual = mutableListOf(); pos = 0f }
            actual += i
            pos += base[i] + gap
        }
        if (actual.isNotEmpty()) lineas += actual
        val x = FloatArray(medir.size)
        val w = FloatArray(medir.size)
        val alto = IntArray(lineas.size)
        for ((k, linea) in lineas.withIndex()) {
            val usado = linea.sumOf { base[it].toDouble() }.toFloat() + gap * (linea.size - 1)
            val libre = max(0f, total - usado)
            val suma = linea.sumOf { crecer[it].toDouble() }.toFloat()
            var cx = 0f
            for (i in linea) {
                w[i] = base[i] + if (suma > 0f) libre * crecer[i] / suma else 0f
                x[i] = cx
                cx += w[i] + gap
            }
        }
        fun ancho(i: Int) = max(0, px(x[i] + w[i]) - px(x[i]))
        for ((k, linea) in lineas.withIndex()) {
            alto[k] = linea.maxOf { i ->
                medir[i].css?.let { it.deltaAncho = w[i] - ancho(i); it.deltaAlto = Float.NaN }
                medir[i].measure(Constraints(ancho(i), ancho(i), 0, Constraints.Infinity)).height
            }
        }
        val finales = subcompose("final", contenido)
        val placeables = arrayOfNulls<Placeable>(finales.size)
        val ys = FloatArray(lineas.size)
        var y = 0f
        for ((k, linea) in lineas.withIndex()) {
            for (i in linea) {
                if (i >= finales.size) continue
                finales[i].css?.let { it.deltaAncho = w[i] - ancho(i); it.deltaAlto = Float.NaN }
                placeables[i] = finales[i].measure(Constraints(ancho(i), ancho(i), alto[k], alto[k]))
            }
            ys[k] = y
            y += alto[k] + if (k < lineas.lastIndex) gapF else 0f
        }
        val (h, sobraH) = enteroYSobra(y, c.minHeight, c.maxHeight, false)
        datos.sobraAlto = sobraH
        layout(if (c.hasBoundedWidth) c.maxWidth else total.toInt(), h) {
            for ((k, linea) in lineas.withIndex()) for (i in linea) {
                val p = placeables.getOrNull(i) ?: continue
                colocar(p, finales[i].css, datos.residuoX + x[i], datos.residuoY + ys[k])
            }
        }
    }
}
