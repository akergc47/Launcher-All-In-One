package com.aio.ui

import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import org.jetbrains.skia.ClipMode
import org.jetbrains.skia.ColorMatrix
import org.jetbrains.skia.FilterBlurMode
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.MaskFilter
import org.jetbrains.skia.PathFillMode
import org.jetbrains.skia.RRect
import org.jetbrains.skia.Rect
import org.jetbrains.skia.ColorFilter as SkColorFilter
import org.jetbrains.skia.Paint as SkPaint
import org.jetbrains.skia.PathBuilder

/**
 * Equivalentes de CSS que Compose no trae: box-shadow (afuera y adentro), degradado radial elíptico
 * y backdrop-filter (desenfoque + saturación + brillo). Valores en px de CSS = dp a densidad 1.
 */

/** Una capa de box-shadow de CSS. [desenfoque] es el «blur radius» de CSS (sigma = desenfoque / 2). */
data class Sombra(
    val color: Color,
    val x: Float = 0f,
    val y: Float = 0f,
    val desenfoque: Float = 0f,
    val extension: Float = 0f,
    val interior: Boolean = false,
)

private fun rrect(l: Float, t: Float, r: Float, b: Float, radio: Float): RRect =
    RRect.makeLTRB(l, t, r, b, radio.coerceAtLeast(0f))

private fun pintura(s: Sombra, d: Float): SkPaint = SkPaint().apply {
    color = s.color.toArgb()
    isAntiAlias = true
    if (s.desenfoque > 0f) maskFilter = MaskFilter.makeBlur(FilterBlurMode.NORMAL, s.desenfoque * d / 2f)
}

private fun DrawScope.pintarSombraExterior(s: Sombra, radio: Float) {
    val d = density
    drawIntoCanvas { c ->
        val canvas = c.nativeCanvas
        val e = s.extension * d
        canvas.save()
        // CSS no pinta la sombra exterior debajo del elemento.
        canvas.clipRRect(rrect(0f, 0f, size.width, size.height, radio * d), ClipMode.DIFFERENCE, true)
        canvas.drawRRect(
            rrect(-e + s.x * d, -e + s.y * d, size.width + e + s.x * d, size.height + e + s.y * d, radio * d + e),
            pintura(s, d),
        )
        canvas.restore()
    }
}

private fun DrawScope.pintarSombraInterior(s: Sombra, radio: Float, margen: Float) {
    val d = density
    drawIntoCanvas { c ->
        val canvas = c.nativeCanvas
        val e = s.extension * d
        val m = margen * d
        val (l, t, r, b) = listOf(m, m, size.width - m, size.height - m)
        canvas.save()
        canvas.clipRRect(rrect(l, t, r, b, radio * d), ClipMode.INTERSECT, true)
        val anillo = PathBuilder(PathFillMode.EVEN_ODD).apply {
            addRect(Rect.makeLTRB(-size.width, -size.height, size.width * 2, size.height * 2))
            addRRect(rrect(l + s.x * d + e, t + s.y * d + e, r + s.x * d - e, b + s.y * d - e, radio * d - e))
        }.detach()
        canvas.drawPath(anillo, pintura(s, d))
        canvas.restore()
    }
}

/** Sombras de CSS (en el orden de CSS: la primera queda arriba). Las exteriores van detrás del contenido. */
fun Modifier.sombras(radio: Float, vararg capas: Sombra): Modifier = this
    .drawBehind { capas.filter { !it.interior }.asReversed().forEach { pintarSombraExterior(it, radio) } }

/**
 * Sombras «inset» de CSS encima del contenido de este Modifier. [margen]: cuánto más adentro empieza la caja
 * de la sombra (CSS las pinta dentro del borde: con borde de 1 px, margen 1 y radio exterior − 1).
 */
fun Modifier.sombrasInteriores(radio: Float, vararg capas: Sombra, margen: Float = 0f): Modifier = this
    .drawWithContent {
        drawContent()
        capas.filter { it.interior }.asReversed().forEach { pintarSombraInterior(it, radio, margen) }
    }

/**
 * linear-gradient(<ángulo>deg, …) de CSS: 0° hacia arriba, 90° hacia la derecha; la línea pasa por el centro
 * y mide |ancho·sen| + |alto·cos|, así que las esquinas quedan exactamente en el 0 % y el 100 %.
 */
fun degradadoLinealCss(anguloGrados: Float, vararg paradas: Pair<Float, Color>): Brush = object : ShaderBrush() {
    override fun createShader(size: Size): Shader {
        val a = Math.toRadians(anguloGrados.toDouble())
        val dx = sin(a).toFloat()
        val dy = -cos(a).toFloat()
        val largo = abs(size.width * dx) + abs(size.height * dy)
        val c = Offset(size.width / 2f, size.height / 2f)
        val mitad = Offset(dx * largo / 2f, dy * largo / 2f)
        return LinearGradientShader(
            from = c - mitad,
            to = c + mitad,
            colors = paradas.map { it.second },
            colorStops = paradas.map { it.first },
        )
    }
}

/**
 * Grosor de borde como lo pinta el navegador: se redondea hacia abajo a píxeles de la pantalla y nunca baja de 1.
 * Ej.: «1.5px» se ve de 1 px con escala 100 % y de 2 px con 150 %.
 */
@Composable
fun bordeCss(ancho: Dp): Dp {
    val d = LocalDensity.current.density
    return (floor(ancho.value * d).coerceAtLeast(1f) / d).dp
}

/**
 * border: dashed de CSS como lo pinta el navegador: guiones de 3 × grosor y huecos de 2 × grosor a lo largo de todo
 * el contorno redondeado, ajustados para que quepa un número entero de guiones.
 */
@Composable
fun Modifier.bordePunteadoCss(ancho: Dp, color: Color, radio: Dp): Modifier {
    val grosor = bordeCss(ancho)
    return this.drawBehind {
        val w = grosor.toPx()
        val r = (radio.toPx() - w / 2f).coerceAtLeast(0f)
        val ancho2 = size.width - w
        val alto2 = size.height - w
        val perimetro = 2f * (ancho2 - 2f * r) + 2f * (alto2 - 2f * r) + 2f * Math.PI.toFloat() * r
        val periodoBase = 5f * w
        val n = (perimetro / periodoBase).roundToInt().coerceAtLeast(1)
        val periodo = perimetro / n
        val guion = 3f * w * (periodo / periodoBase)
        val camino = Path().apply {
            addRoundRect(RoundRect(w / 2f, w / 2f, size.width - w / 2f, size.height - w / 2f, CornerRadius(r)))
        }
        drawPath(camino, color, style = Stroke(width = w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(guion, periodo - guion))))
    }
}

/**
 * outline: [ancho] solid [color] con outline-offset [separacion], como lo pinta Chrome: afuera de la caja (o
 * adentro, con separación negativa), encima del contenido y siguiendo el border-radius [radio] (el radio crece con la
 * separación y el grosor; si la caja no tiene radio, el contorno queda en esquinas rectas). Con [punteado], guiones
 * de 3 × grosor y huecos de 2 × grosor, como border: dashed.
 */
fun Modifier.contornoCss(
    ancho: Dp,
    color: Color,
    radio: Dp = 0.dp,
    separacion: Dp = 0.dp,
    punteado: Boolean = false,
): Modifier = this.drawWithContent {
    drawContent()
    val w = ancho.toPx()
    val o = separacion.toPx()
    val r = radio.toPx()
    fun radioCon(extra: Float) = if (r <= 0f) 0f else (r + extra).coerceAtLeast(0f)
    if (punteado) {
        // el trazo va por la mitad del grosor del contorno
        val m = o + w / 2f
        val rr = radioCon(m)
        val ancho2 = size.width + 2f * m
        val alto2 = size.height + 2f * m
        val perimetro = 2f * (ancho2 - 2f * rr) + 2f * (alto2 - 2f * rr) + 2f * Math.PI.toFloat() * rr
        val periodoBase = 5f * w
        val n = (perimetro / periodoBase).roundToInt().coerceAtLeast(1)
        val periodo = perimetro / n
        val guion = 3f * w * (periodo / periodoBase)
        val camino = Path().apply { addRoundRect(RoundRect(-m, -m, size.width + m, size.height + m, CornerRadius(rr))) }
        drawPath(camino, color, style = Stroke(width = w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(guion, periodo - guion))))
        return@drawWithContent
    }
    val afuera = o + w
    val camino = Path().apply {
        fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
        addRoundRect(RoundRect(-afuera, -afuera, size.width + afuera, size.height + afuera, CornerRadius(radioCon(afuera))))
        addRoundRect(RoundRect(-o, -o, size.width + o, size.height + o, CornerRadius(radioCon(o))))
    }
    drawPath(camino, color)
}

/** text-shadow de CSS (x, y y desenfoque en px de CSS; sigma = desenfoque / 2). Compose lo recibe en px de pantalla. */
@Composable
fun sombraTextoCss(color: Color, x: Float, y: Float, desenfoque: Float): Shadow {
    val d = LocalDensity.current.density
    return remember(color, x, y, desenfoque, d) { Shadow(color, Offset(x * d, y * d), desenfoque * d / 2f) }
}

/** radial-gradient(Wx% Hy% at Cx% Cy%, color, transparente parada%) de CSS, recortado a la forma. */
fun DrawScope.degradadoRadialElipse(
    anchoPct: Float, altoPct: Float, cxPct: Float, cyPct: Float,
    color: Color, paradaFinal: Float,
) {
    val rx = size.width * anchoPct
    val ry = size.height * altoPct
    val c = Offset(size.width * cxPct, size.height * cyPct)
    if (rx <= 0f || ry <= 0f) return
    withTransform({ scale(1f, ry / rx, pivot = c) }) {
        drawRect(
            brush = Brush.radialGradient(
                0f to color,
                paradaFinal to color.copy(alpha = 0f),
                1f to color.copy(alpha = 0f),
                center = c,
                radius = rx,
            ),
            topLeft = Offset(0f, c.y - c.y * rx / ry),
            size = Size(size.width, size.height * rx / ry),
        )
    }
}

/**
 * radial-gradient de CSS con varias paradas, en toda la caja: elipse de radios [rx] × [ry] (px) con centro en [c];
 * para «circle» se pasa el mismo radio. Más allá de la última parada se queda su color, como en CSS.
 */
fun DrawScope.radialCss(rx: Float, ry: Float, c: Offset, vararg paradas: Pair<Float, Color>) {
    if (rx <= 0f || ry <= 0f) return
    clipRect {
        withTransform({ scale(1f, ry / rx, pivot = c) }) {
            val k = rx / ry
            drawRect(
                brush = Brush.radialGradient(*paradas, center = c, radius = rx),
                topLeft = Offset(0f, c.y - c.y * k),
                size = Size(size.width, size.height * k),
            )
        }
    }
}

/** Radio de «circle» sin tamaño (farthest-corner): la distancia del centro a la esquina más lejana. */
fun DrawScope.esquinaMasLejana(c: Offset): Float =
    maxOf(c.x, size.width - c.x).let { x -> maxOf(c.y, size.height - c.y).let { y -> kotlin.math.sqrt(x * x + y * y) } }

/** backdrop-filter de CSS: blur(desenfoque) saturate(saturacion) brightness(brillo). */
fun filtroFondo(desenfoque: Float, saturacion: Float = 1f, brillo: Float = 1f, densidad: Float = 1f): RenderEffect {
    val s = saturacion
    val b = brillo
    val m = floatArrayOf(
        (0.213f + 0.787f * s) * b, (0.715f - 0.715f * s) * b, (0.072f - 0.072f * s) * b, 0f, 0f,
        (0.213f - 0.213f * s) * b, (0.715f + 0.285f * s) * b, (0.072f - 0.072f * s) * b, 0f, 0f,
        (0.213f - 0.213f * s) * b, (0.715f - 0.715f * s) * b, (0.072f + 0.928f * s) * b, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )
    val desenf = if (desenfoque > 0f) ImageFilter.makeBlur(desenfoque * densidad, desenfoque * densidad, FilterTileMode.CLAMP) else null
    return ImageFilter.makeColorFilter(SkColorFilter.makeMatrix(ColorMatrix(m[0], m[1], m[2], m[3], m[4], m[5], m[6], m[7], m[8], m[9], m[10], m[11], m[12], m[13], m[14], m[15], m[16], m[17], m[18], m[19])), desenf, null).asComposeRenderEffect()
}

/** filter: blur(n) de CSS (sigma = n). */
fun filtroDesenfoque(desenfoque: Float, densidad: Float = 1f): RenderEffect =
    ImageFilter.makeBlur(desenfoque * densidad, desenfoque * densidad, FilterTileMode.CLAMP).asComposeRenderEffect()

/** ease-in-out de CSS. */
val EaseInOutCss = androidx.compose.animation.core.CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

/**
 * Fondo «.anim-cov» de las ilustraciones: un linear-gradient de [angulo] del 220 % del tamaño que se mueve de
 * background-position [desde] a [hasta] (en fracción, 0–1) en [duracionMs], ida y vuelta, con ease-in-out.
 */
@Composable
fun Modifier.fondoMovilCss(
    angulo: Float,
    vararg paradas: Pair<Float, Color>,
    desde: Offset = Offset(0f, 0.3f),
    hasta: Offset = Offset(1f, 0.7f),
    duracionMs: Int = 7000,
): Modifier {
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "fondo")
    val avance = t.animateFloat(
        0f, 1f,
        androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(duracionMs, easing = EaseInOutCss),
            androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "avance",
    )
    val brocha = remember(angulo, paradas.toList()) { degradadoLinealCss(angulo, *paradas) as ShaderBrush }
    return this.drawBehind {
        val p = avance.value
        val w = size.width * 2.2f
        val h = size.height * 2.2f
        val x = (size.width - w) * (desde.x + (hasta.x - desde.x) * p)
        val y = (size.height - h) * (desde.y + (hasta.y - desde.y) * p)
        // el degradado se calcula para la imagen del 220 % (drawRect con brocha usaría el tamaño del lienzo)
        val imagen = ShaderBrush(brocha.createShader(Size(w, h)))
        clipRect {
            translate(x, y) { drawRect(imagen, size = Size(w, h)) }
        }
    }
}

/**
 * -webkit-box-reflect: below [separacion] linear-gradient(transparent [corte], rgba(255,255,255,[alfa])) y, si
 * [brillo] ≠ 1, filter: brightness(brillo) para el elemento y su reflejo. El reflejo es la parte de abajo del
 * elemento volteada, justo debajo, que se desvanece hacia el elemento.
 */
fun Modifier.reflejoCss(separacion: Dp, corte: Float, alfa: Float, brillo: Float = 1f): Modifier = reflejoCss(separacion, corte, alfa) { brillo }

/** Lo mismo, con el brillo leído al dibujar (cambia cuadro a cuadro sin volver a componer, como en el carrusel). */
fun Modifier.reflejoCss(separacion: Dp, corte: Float, alfa: Float, brilloAlDibujar: () -> Float): Modifier = this.drawWithContent {
    val h = size.height
    val gap = separacion.toPx()
    val brillo = brilloAlDibujar()
    val capa = androidx.compose.ui.graphics.Paint().apply {
        if (brillo != 1f) {
            colorFilter = androidx.compose.ui.graphics.ColorFilter.colorMatrix(
                androidx.compose.ui.graphics.ColorMatrix(
                    floatArrayOf(brillo, 0f, 0f, 0f, 0f, 0f, brillo, 0f, 0f, 0f, 0f, 0f, brillo, 0f, 0f, 0f, 0f, 0f, 1f, 0f),
                ),
            )
        }
    }
    drawIntoCanvas { it.saveLayer(androidx.compose.ui.geometry.Rect(-h, -h, size.width + h, 2 * h + gap + h), capa) }
    drawContent()
    drawIntoCanvas { it.saveLayer(androidx.compose.ui.geometry.Rect(0f, h + gap, size.width, 2 * h + gap), androidx.compose.ui.graphics.Paint()) }
    withTransform({
        translate(0f, 2 * h + gap)
        scale(1f, -1f, pivot = Offset.Zero)
    }) {
        this@drawWithContent.drawContent()
        drawRect(
            Brush.verticalGradient(0f to Color.Transparent, corte to Color.Transparent, 1f to Color.White.copy(alpha = alfa), startY = 0f, endY = h),
            blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
        )
    }
    drawIntoCanvas { it.restore() }
    drawIntoCanvas { it.restore() }
}
