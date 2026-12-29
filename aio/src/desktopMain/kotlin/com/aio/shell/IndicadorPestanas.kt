package com.aio.shell

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import com.aio.ui.CajaCss
import com.aio.ui.LocalAnimacionesVivas
import com.aio.ui.LocalRegistroMedidas
import com.aio.ui.Texto

/** Lo que tarda el resaltado en llegar a la pestaña nueva, y en aparecer o irse cuando no viene de otra. */
internal const val DuracionPestanasMs = 240f
private const val DuracionAparecerMs = 140f

/** Un cuadro que tardó más (armar la pantalla nueva) cuenta como este: el resaltado sigue su camino en vez de brincar. */
private const val CuadroMaximoMs = 40f

private val CurvaPestanas = CubicBezierEasing(0.3f, 0.1f, 0.15f, 1f)

private fun entre(a: Float, b: Float, t: Float) = a + (b - a) * t

/**
 * El resaltado de una barra de pestañas (o de una lista vertical), que se desliza de la elegida a la nueva. El acomodo de la barra cambia
 * de una vez; lo que se anima es el dibujo: cada cuadro solo vuelve a dibujar, sin componer ni medir. Las pestañas se
 * distinguen por su clave (su número o un texto) y todo va en píxeles del eje de la barra.
 */
@Stable
class IndicadorPestanas internal constructor(private val lugares: HashMap<Any, Lugar>) {
    constructor() : this(HashMap())

    /** Uno más sobre las mismas pestañas (en Cine, el del enfoque sobre el de la elegida). */
    internal fun otro() = IndicadorPestanas(lugares)

    internal class Lugar(val centro: Float, val ancho: Float)

    /** De 0 (acaba de cambiar) a 1 (quieto), ya con su curva. */
    internal var avance by mutableFloatStateOf(1f)
        private set
    private var pasados = 0f
    private var duracion = DuracionPestanasMs
    private var empezo = false
    private var elegida: Any? = null
    // de dónde sale cada cosa: lo que se veía al cambiar
    private var deLugares: Map<Any, Lugar> = emptyMap()
    private var deBrillo: Map<Any, Float> = emptyMap()
    private var deBarra: Lugar? = null
    private var deAlfa = 0f

    // con más pestañas que ancho: de dónde a dónde se ven
    internal var desborda = false
    internal var ventana = 0f..0f

    internal fun anotar(clave: Any, centro: Float, ancho: Float) { lugares[clave] = Lugar(centro, ancho) }
    internal fun olvidar(clave: Any) { lugares.remove(clave) }
    internal fun vaciar() = lugares.clear()

    /** La elegida ahora es [nueva] (null: ninguna). La primera vez, o sin [animar], queda en su lugar de una vez. */
    internal fun mover(nueva: Any?, animar: Boolean) {
        if (empezo && nueva == elegida) return
        if (empezo && animar) {
            val lugaresAhora = lugares.keys.associateWith { lugarVisible(it)!! }
            val brilloAhora = (lugares.keys + listOfNotNull(elegida)).associateWith { brillo(it, elegida) }
            val barra = barra(elegida)
            val alfa = alfa(elegida)
            deLugares = lugaresAhora; deBrillo = brilloAhora; deAlfa = alfa
            // sin una elegida de la cual salir, aparece en su lugar
            deBarra = barra.takeIf { elegida != null }
            duracion = if (elegida == null || nueva == null || barra == null) DuracionAparecerMs else DuracionPestanasMs
            // al irse, se apaga donde estaba
            if (nueva == null) deBarra = barra
            pasados = 0f; avance = 0f
        } else avance = 1f
        empezo = true
        elegida = nueva
    }

    /** Lleva el cambio hasta el final, cuadro por cuadro. */
    internal suspend fun correr(animar: Boolean) {
        if (!animar) { avance = 1f; return }
        if (avance >= 1f) return
        var antes = withFrameNanos { it }
        while (avance < 1f) withFrameNanos { t ->
            pasados += ((t - antes) / 1_000_000f).coerceIn(0f, CuadroMaximoMs); antes = t
            avance = if (pasados >= duracion) 1f else CurvaPestanas.transform(pasados / duracion)
        }
    }

    private fun lugarVisible(clave: Any): Lugar? {
        val p = avance
        val a = lugares[clave] ?: return null
        val de = deLugares[clave]
        return if (p >= 1f || de == null) a else Lugar(entre(de.centro, a.centro, p), entre(de.ancho, a.ancho, p))
    }

    /** Cuánto de elegida tiene la pestaña [clave]: 1 la [actual], 0 las demás y, al cambiar, algo entre los dos. */
    internal fun brillo(clave: Any, actual: Any?): Float {
        val p = avance
        val final = if (clave == actual) 1f else 0f
        return if (p >= 1f) final else entre(deBrillo[clave] ?: final, final, p)
    }

    /** Cuánto falta para que [clave] llegue a su lugar (se dibuja corrida eso). */
    internal fun corrimiento(clave: Any): Float = (lugarVisible(clave)?.centro ?: 0f) - (lugares[clave]?.centro ?: 0f)

    /** Dónde va el resaltado, o null si ninguna está elegida. */
    internal fun barra(actual: Any?): Lugar? {
        val p = avance
        val a = actual?.let { lugares[it] } ?: return deBarra.takeIf { p < 1f }
        val de = deBarra
        return if (p >= 1f || de == null) a else Lugar(entre(de.centro, a.centro, p), entre(de.ancho, a.ancho, p))
    }

    internal fun alfa(actual: Any?): Float {
        val p = avance
        val final = if (actual != null && lugares[actual] != null) 1f else 0f
        return if (p >= 1f) final else entre(deAlfa, final, p)
    }

    /** Qué parte de [clave] tapa el resaltado: lo de adentro cambia de color conforme pasa por él. */
    internal fun cobertura(clave: Any, actual: Any?): Float {
        val b = barra(actual) ?: return 0f
        val l = lugarVisible(clave) ?: return 0f
        if (l.ancho <= 0f) return 0f
        val comun = minOf(b.centro + b.ancho / 2, l.centro + l.ancho / 2) - maxOf(b.centro - b.ancho / 2, l.centro - l.ancho / 2)
        return (comun / l.ancho).coerceIn(0f, 1f) * alfa(actual)
    }

    /** Recorta a la parte que se ve, si las pestañas no caben. [x0]: dónde está en la barra el origen del dibujo. */
    internal inline fun ContentDrawScope.enVentana(x0: Float, dibujar: ContentDrawScope.() -> Unit) {
        if (!desborda) { dibujar(); return }
        val extra = 24.dp.toPx()
        clipRect(ventana.start - x0, -extra, ventana.endInclusive - x0, size.height + extra) { this@enVentana.dibujar() }
    }

    /** La pestaña [clave] se dibuja de camino a su lugar. */
    internal fun Modifier.deCamino(clave: Any): Modifier = drawWithContent {
        val dx = corrimiento(clave)
        val l = lugares[clave]
        translate(left = dx) { this@drawWithContent.enVentana((l?.let { it.centro - it.ancho / 2 } ?: 0f) + dx) { drawContent() } }
    }

    /**
     * Lo que queda debajo del resaltado (una cápsula de [alto]) se dibuja de [oscuro] y lo demás de su color, [claro]: el texto se lee
     * siempre, también con el resaltado a la mitad. Va en la pestaña [clave], antes de su relleno.
     */
    internal fun Modifier.tintarDebajo(clave: Any, actual: Any?, alto: Dp, claro: Color, oscuro: Color): Modifier = drawWithContent {
        val b = barra(actual); val l = lugarVisible(clave); val alfa = alfa(actual)
        if (b == null || l == null || alfa <= 0f || cobertura(clave, actual) <= 0f) { drawContent(); return@drawWithContent }
        val izq = (b.centro - b.ancho / 2) - (l.centro - l.ancho / 2)
        val h = alto.toPx(); val arriba = arribaCentrado(h)
        val capsula = Path().apply { addRoundRect(RoundRect(izq, arriba, izq + b.ancho, arriba + h, CornerRadius(h / 2))) }
        clipPath(capsula, ClipOp.Difference) { this@drawWithContent.drawContent() }
        clipPath(capsula) { this@drawWithContent.dibujarDe(lerp(claro, oscuro, alfa)) }
    }
}

/**
 * El resaltado de las pestañas de Juegos: el Inicio y las demás son pantallas distintas, cada una con su barra, y con él la nueva sigue desde
 * donde se quedó la anterior. Lo pone AppAio mientras se está en Juegos; al llegar de otra sección es nuevo y no se anima.
 */
internal val LocalIndicadorJuegos = staticCompositionLocalOf<IndicadorPestanas?> { null }

/** Mantiene el resaltado en [actual] y lo desliza al cambiar, si van las animaciones ([LocalAnimacionesVivas]). */
@Composable
internal fun IndicadorPestanas.Seguir(actual: Any?) {
    val vivas = LocalAnimacionesVivas.current
    // antes de acomodar y dibujar este mismo cuadro: así no se ve un instante en su lugar final
    SideEffect { mover(actual, vivas) }
    LaunchedEffect(this, actual, vivas) { mover(actual, vivas); correr(vivas) }
}

/** En una lista vertical: anota dónde está [clave], para que el resaltado llegue a ella. */
@Composable
internal fun Modifier.lugarDe(indicador: IndicadorPestanas, clave: Any): Modifier {
    androidx.compose.runtime.DisposableEffect(indicador, clave) { onDispose { indicador.olvidar(clave) } }
    return onPlaced { indicador.anotar(clave, it.positionInParent().y + it.size.height / 2f, it.size.height.toFloat()) }
}

/** Todo lo de adentro, del color que diga [color] al dibujar (null: el suyo). */
internal fun Modifier.tintar(color: () -> Color?): Modifier = drawWithContent {
    val c = color()
    if (c == null) drawContent() else dibujarDe(c)
}

private fun ContentDrawScope.dibujarDe(c: Color) {
    val m = 4.dp.toPx()
    drawContext.canvas.saveLayer(Rect(-m, -m, size.width + m, size.height + m), Paint().apply { colorFilter = ColorFilter.tint(c) })
    drawContent()
    drawContext.canvas.restore()
}

/**
 * Un texto con dos aspectos, el de la pestaña elegida y el de las demás, que se funden según [brillo] (1: elegida). Ocupa lo que mide el que
 * le toca al final ([si]).
 */
@Composable
internal fun TextoFundido(
    texto: String, si: Boolean, elegido: TextStyle, normal: TextStyle, brillo: () -> Float,
    modifier: Modifier = Modifier, lineas: Int = Int.MAX_VALUE, sinCorte: Boolean = false, centrado: Boolean = false,
) {
    CajaCss(modifier, alineacion = if (centrado) Alignment.TopCenter else Alignment.TopStart) {
        Texto(texto, if (si) elegido else normal, Modifier.graphicsLayer { alpha = brillo().let { if (si) it else 1f - it } }, lineas, sinCorte)
        // el otro aspecto, encima y sin ocupar lugar; no cuenta como texto de la pantalla
        CompositionLocalProvider(LocalRegistroMedidas provides null) {
            Texto(
                texto, if (si) normal else elegido,
                Modifier.clearAndSetSemantics { }.layout { m, c ->
                    val p = m.measure(c.copy(minWidth = 0, minHeight = 0))
                    layout(0, 0) { p.place(if (centrado) -p.width / 2 else 0, 0) }
                }.graphicsLayer { alpha = brillo().let { if (si) 1f - it else it } },
                lineas, sinCorte,
            )
        }
    }
}

/**
 * Una fila de pestañas con su [indicador]: [antes], las pestañas y [despues], centradas a lo alto. Si no caben, se corren para que la [actual]
 * quede a la vista (al cambiar, se deslizan). [repartidas]: ocupan todo el ancho, por igual. [ancla]: el punto de la fila que no se mueve
 * al cambiar su ancho (0, la orilla izquierda; 0.5, el centro). Cada [pestana] es un solo elemento. En [detras] se dibuja el resaltado.
 */
@Composable
internal fun FilaDePestanas(
    indicador: IndicadorPestanas,
    cantidad: Int,
    actual: Int,
    separacion: Dp,
    modifier: Modifier = Modifier,
    separacionLados: Dp = separacion,
    antes: (@Composable () -> Unit)? = null,
    despues: (@Composable () -> Unit)? = null,
    repartidas: Boolean = false,
    ancla: Float = 0f,
    /** El resaltado: su centro y su ancho en la fila, y cuánto se ve (0–1). */
    detras: ContentDrawScope.(centro: Float, ancho: Float, alfa: Float) -> Unit,
    pestana: @Composable (Int) -> Unit,
) {
    val elegida = actual.takeIf { it in 0 until cantidad }
    indicador.Seguir(elegida)
    Layout(
        contents = listOf(antes ?: {}, { repeat(cantidad) { pestana(it) } }, despues ?: {}),
        modifier = modifier.drawWithContent {
            val b = indicador.barra(elegida)
            val x0 = size.width * ancla
            if (b != null) with(indicador) { translate(left = x0) { this@drawWithContent.enVentana(0f) { detras(b.centro, b.ancho, indicador.alfa(elegida)) } } }
            drawContent()
        },
    ) { (mAntes, mPestanas, mDespues), c ->
        val libre = Constraints(maxHeight = c.maxHeight)
        val izq = mAntes.map { it.measure(libre) }
        val der = mDespues.map { it.measure(libre) }
        val lados = separacionLados.roundToPx()
        val paso = separacion.roundToPx()
        val inicio = izq.sumOf { it.width + lados }
        val fin = der.sumOf { it.width + lados }
        val espacio = if (c.hasBoundedWidth) (c.maxWidth - inicio - fin).coerceAtLeast(0) else Constraints.Infinity
        val pasos = paso * (mPestanas.size - 1).coerceAtLeast(0)
        val ps = if (repartidas && c.hasBoundedWidth && mPestanas.isNotEmpty()) {
            val total = (espacio - pasos).coerceAtLeast(0)
            val n = mPestanas.size
            mPestanas.mapIndexed { i, m -> m.measure(Constraints.fixedWidth(total * (i + 1) / n - total * i / n).copy(maxHeight = c.maxHeight)) }
        } else mPestanas.map { it.measure(libre) }
        val mide = ps.sumOf { it.width } + pasos
        val seVe = minOf(mide, espacio)
        val ancho = c.constrainWidth(inicio + seVe + fin)
        val alto = c.constrainHeight((izq + ps + der).maxOfOrNull { it.height } ?: 0)
        layout(ancho, alto) {
            fun y(h: Int) = Alignment.CenterVertically.align(h, alto)
            var x = 0
            izq.forEach { it.place(x, y(it.height)); x += it.width + lados }
            val x0 = ancho * ancla
            var centro = 0f
            ps.forEachIndexed { i, p -> if (i < actual) centro += p.width + paso else if (i == actual) centro += p.width / 2f }
            val corrida = if (mide > seVe && elegida != null) (centro - seVe / 2f).toInt().coerceIn(0, mide - seVe) else 0
            indicador.vaciar()
            indicador.desborda = mide > seVe
            indicador.ventana = (x - x0)..(x + seVe - x0)
            var xp = x - corrida
            ps.forEachIndexed { i, p ->
                p.place(xp, y(p.height))
                indicador.anotar(i, xp + p.width / 2f - x0, p.width.toFloat())
                xp += p.width + paso
            }
            x += seVe
            der.forEach { x += lados; it.place(x, y(it.height)); x += it.width }
        }
    }
}

/** La orilla de arriba de algo de [alto] píxeles, centrado. */
internal fun ContentDrawScope.arribaCentrado(alto: Float) = (size.height - alto) / 2f
