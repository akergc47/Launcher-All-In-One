package com.aio.cine

import com.aio.ui.velo
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.ui.AioColores
import com.aio.ui.CacheImagenes
import com.aio.ui.Texto
import com.aio.ui.texto
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sqrt

/*
 * El aspecto de Cine: las medidas, los colores y los movimientos son los de NuvioTVOS (Apple TV; GPL-3.0), reescritos en
 * Kotlin a partir de su interfaz (TVHomeLayout, AppCardStyle, BackdropScrim, HeroLogoLayout…). La app de Apple TV se
 * dibuja en 1920 × 1080 puntos y AIO en 1440 × 810: [tv] y [tvsp] pasan de una a otra.
 */

/** Puntos de la pantalla del Apple TV (1920 × 1080) en la de AIO (1440 × 810). */
internal val Int.tv: Dp get() = (this * 0.75f).dp

/** Lo mismo para el tamaño de la letra. */
internal val Int.tvsp: TextUnit get() = (this * 0.75f).sp

/** El ancho de la pantalla de Cine (en pantallas más anchas que 16:9 caben más portadas). Lo pone SeccionCine. */
internal val LocalAnchoCine = staticCompositionLocalOf { 1440.dp }

/** Dónde empieza lo de cada pantalla: 48 adentro de los 80 que el Apple TV deja a los lados. */
internal val MargenCine = 128.tv

/** El margen de las rejillas de 7 columnas (141 puntos). */
internal val MargenRejilla = 141.tv

internal object MedidasCine {
    val AnchoPoster = 210.tv
    val AltoPoster = 315.tv
    val AnchoFondo = 560.tv
    val Separacion = 28.tv
    val Radio = 16.tv
    /** Aire arriba y abajo de las portadas de una fila (el borde y la sombra de la enfocada caben ahí). */
    val AireFila = 24.tv
    val Contorno = 4.tv
}

/** El fondo de Cine: carbón (#0D0D0D) o negro puro (Configuración › Pantalla y sonido). */
internal val FondoCine: Color get() = if (AioColores.negroPuro) Color.Black else Color(0xFF0D0D0D)

/** Movimientos: los resortes y curvas de la app de Apple TV. */
internal object MovimientoCine {
    /** Un resorte por su respuesta (segundos) y su amortiguación, como los de SwiftUI. */
    fun <T> resorte(respuesta: Float, amortiguacion: Float): FiniteAnimationSpec<T> {
        val w = 2 * PI.toFloat() / respuesta
        return spring(dampingRatio = amortiguacion, stiffness = w * w)
    }

    /** La fila que se corre para dejar lo enfocado bajo su título (0.36 s, sin rebote). */
    val Fila: FiniteAnimationSpec<Float> = resorte(0.26f, 1f)
    /** La fila que se soltó con impulso: se frena sola en su lugar. */
    val Soltar: FiniteAnimationSpec<Float> = resorte(0.55f, 1f)
    /** Pasar de una fila a otra. */
    val Vertical: FiniteAnimationSpec<Float> = resorte(0.30f, 0.96f)
    /** El póster que se abre en su fondo y al revés (más rápido, para no estorbar al movimiento). */
    val Abrir: FiniteAnimationSpec<Float> = resorte(0.42f, 1f)
    val Cerrar: FiniteAnimationSpec<Float> = resorte(0.26f, 1f)
    val EaseOut = CubicBezierEasing(0f, 0f, 0.58f, 1f)
    val EaseInOut = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)
    fun <T> foco(): FiniteAnimationSpec<T> = tween(140, easing = EaseOut)

    /** Cuánto hay que quedarse en un título para que cambien el fondo y sus datos (al pasar rápido, no cambian). */
    const val AsentarMs = 300L
    /** Cuánto para que el póster se abra en su fondo. */
    const val ExpandirMs = 3000L
    /** Con una dirección mantenida, un paso cada tanto. */
    const val PasoMinimoMs = 110L
}

/** El reloj del ritmo de repetición, en ms (las pruebas lo cambian por el de sus cuadros). */
internal var relojCineMs: () -> Long = { System.nanoTime() / 1_000_000L }

/** Cuántas veces se compusieron las piezas que se mueven (lo lee la prueba de fluidez). */
internal object MedidorCine {
    var filas = 0
    var tarjetas = 0
    fun reiniciar() { filas = 0; tarjetas = 0 }
}

/** Letra de Cine (Inter) en puntos del Apple TV. */
internal fun letra(puntos: Int, peso: FontWeight = FontWeight.Normal, color: Color = Color.White, interlineado: Int? = null): TextStyle =
    if (interlineado == null) texto(puntos.tvsp, peso, color) else texto(puntos.tvsp, peso, color, interlineado = interlineado.tvsp)

// ───────────── Imágenes grandes ─────────────

/** Los fondos ya leídos, del tamaño de la pantalla: hasta 96 MB (seis en 2560 × 1440). */
private val fondos = CacheImagenes(8, 96L * 1024 * 1024)
private val fondosDesenfocados = CacheImagenes(8)
private val logos = CacheImagenes(60, 48L * 1024 * 1024)

private fun reducir(original: org.jetbrains.skia.Image, ancho: Int): org.jetbrains.skia.Image {
    if (ancho >= original.width) return com.aio.ui.reescalar(original, Rect.makeWH(original.width.toFloat(), original.height.toFloat()), original.width, original.height)
    return com.aio.ui.reescalar(original, Rect.makeWH(original.width.toFloat(), original.height.toFloat()), ancho, (original.height * ancho.toFloat() / original.width).roundToInt().coerceAtLeast(1))
}

/** Una más chica que la pantalla (los fondos de Cinemeta miden 1280) se agranda aquí una vez, con el filtro bueno, y no en cada cuadro. */
private fun agrandar(original: org.jetbrains.skia.Image, ancho: Int): org.jetbrains.skia.Image {
    val alto = (original.height * ancho.toFloat() / original.width).roundToInt().coerceAtLeast(1)
    val s = Surface.makeRasterN32Premul(ancho, alto)
    s.canvas.drawImageRect(original, Rect.makeWH(original.width.toFloat(), original.height.toFloat()), Rect.makeWH(ancho.toFloat(), alto.toFloat()), org.jetbrains.skia.SamplingMode.MITCHELL, null, true)
    return s.makeImageSnapshot().also { s.close() }
}

/** El fondo de [url] para llenar [anchoPx] × [altoPx]: se baja del tamaño justo y se reduce si es más grande. */
internal suspend fun cargarFondo(url: String, anchoPx: Int, altoPx: Int = anchoPx * 9 / 16): ImageBitmap? {
    val ancho = maxOf(anchoPx, (altoPx * 16f / 9f).roundToInt())
    return fondos.cargar(url, "f$ancho", ancho, altoPx) { if (it.width < ancho) agrandar(it, ancho) else reducir(it, ancho) }
}

/** Su copia chica, solo si la nítida todavía hay que bajarla. */
private suspend fun cargarFondoMini(url: String, anchoPx: Int, altoPx: Int): ImageBitmap? {
    if (fondos.lista(url, "f${maxOf(anchoPx, (altoPx * 16f / 9f).roundToInt())}") != null) return null
    val mini = fondos.mini(url, anchoPx, altoPx) ?: return null
    return fondosDesenfocados.cargar(mini, "mini") { it }
}

/** El fondo desenfocado (22 puntos de una pantalla de 1920) hecho una sola vez en chico: el desenfoque no deja detalle que guardar. */
internal suspend fun cargarFondoDesenfocado(url: String): ImageBitmap? = fondosDesenfocados.cargar(url, "borroso", 480, 270) { original ->
    val chico = reducir(original, 480)
    val radio = 22f * chico.width / 1920f
    val s = Surface.makeRasterN32Premul(chico.width, chico.height)
    s.canvas.drawImage(chico, 0f, 0f, Paint().apply { imageFilter = ImageFilter.makeBlur(radio, radio, FilterTileMode.CLAMP) })
    s.makeImageSnapshot()
}

/** Un logo sin sus orillas transparentes (así todos quedan alineados y del mismo tamaño a la vista). */
private fun recortarLogo(original: org.jetbrains.skia.Image, ancho: Int): org.jetbrains.skia.Image? {
    val o = reducir(original, ancho)
    val bmp = org.jetbrains.skia.Bitmap.makeFromImage(o)
    val px = bmp.readPixels() ?: return o
    val w = o.width; val h = o.height
    val fila = px.size / h
    var x0 = w; var x1 = -1; var y0 = h; var y1 = -1
    for (y in 0 until h) for (x in 0 until w) {
        val a = px[y * fila + x * 4 + 3].toInt() and 0xFF
        if (a > 12) { if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y }
    }
    if (x1 < x0 || y1 < y0) return null
    val s = Surface.makeRasterN32Premul(x1 - x0 + 1, y1 - y0 + 1)
    s.canvas.drawImage(o, -x0.toFloat(), -y0.toFloat())
    return s.makeImageSnapshot()
}

/** El tamaño de un logo: la misma área a la vista (la mitad del máximo) sin pasarse del ancho ni del alto. */
internal fun medidaLogo(proporcion: Float, anchoMax: Float, altoMax: Float): Size {
    if (!proporcion.isFinite() || proporcion <= 0f) return Size(anchoMax, altoMax)
    var h = sqrt(0.5f * anchoMax * altoMax / proporcion)
    var w = h * proporcion
    if (w > anchoMax) { w = anchoMax; h = w / proporcion }
    if (h > altoMax) { h = altoMax; w = h * proporcion }
    return Size(w, h)
}

/** El logo de un título (o su nombre, mientras se lee o si no tiene): cambia de uno a otro con un fundido corto. */
@Composable
internal fun LogoTitulo(url: String?, nombre: String, anchoMax: Dp, altoMax: Dp, letraNombre: Int, modifier: Modifier = Modifier) {
    // en píxeles y con lugar para sus orillas transparentes, que se recortan
    val ancho = with(LocalDensity.current) { (anchoMax.toPx() * 1.25f).roundToInt() }.coerceIn(300, 1600)
    val variante = "logo$ancho"
    var imagen by remember { mutableStateOf<ImageBitmap?>(url?.let { logos.lista(it, variante) }) }
    var deUrl by remember { mutableStateOf(if (imagen != null) url else null) }
    val alfa = remember { Animatable(1f) }
    LaunchedEffect(url) {
        if (url == null) { imagen = null; deUrl = null; return@LaunchedEffect }
        if (deUrl == url) return@LaunchedEffect
        val nueva = logos.cargar(url, variante, ancho, ancho / 3) { recortarLogo(it, ancho) }
        imagen = nueva
        deUrl = url
        if (nueva != null) { alfa.snapTo(0f); alfa.animateTo(1f, tween(140, easing = MovimientoCine.EaseInOut)) }
    }
    val img = imagen.takeIf { url != null && deUrl == url }
    if (img != null) {
        val m = medidaLogo(img.width.toFloat() / img.height, anchoMax.value, altoMax.value)
        Image(img, nombre, modifier.size(m.width.dp, m.height.dp).graphicsLayer { alpha = alfa.value }, contentScale = ContentScale.Fit, filterQuality = FilterQuality.Medium)
    } else {
        Texto(nombre, letra(letraNombre, FontWeight.Bold), modifier.widthIn(max = anchoMax * 1.4f), lineas = 2)
    }
}

/** Lo que va de fondo: una imagen o, sin ella, el color del título. */
internal data class ArteFondo(val url: String?, val color: Color)

internal fun TituloCine.arteFondo() = ArteFondo((fondo ?: poster)?.takeIf { it.isNotBlank() }, colorFondo)

/**
 * El fondo a pantalla completa: la imagen de antes se queda hasta que la nueva está lista y se funden en 0.3 s (al pasar
 * rápido nunca parpadea). [desenfoque] (0 a 1): la copia borrosa encima de la nítida. [oscuro] (0 a 1): cuánto se
 * oscurece, como la ficha al bajar.
 */
@Composable
internal fun FondoPantalla(arte: ArteFondo?, modifier: Modifier = Modifier, alinear: Alignment = Alignment.TopCenter, desenfoque: () -> Float = { 0f }, conDesenfoque: Boolean = false) {
    var actual by remember { mutableStateOf<Triple<ArteFondo, ImageBitmap?, ImageBitmap?>?>(null) }
    var anterior by remember { mutableStateOf<Triple<ArteFondo, ImageBitmap?, ImageBitmap?>?>(null) }
    var listo by remember { mutableStateOf<Triple<ArteFondo, Int, Int>?>(null) }
    val alfa = remember { Animatable(1f) }
    BoxWithConstraints(modifier.fillMaxSize()) {
        // los píxeles de verdad: en 16:10 el fondo se recorta de los lados y tiene que ser más ancho que la pantalla
        val ancho = constraints.maxWidth.coerceIn(960, 3840)
        val alto = constraints.maxHeight.coerceIn(540, 2160)
        LaunchedEffect(arte, ancho, alto) {
            if (arte == null || listo == Triple(arte, ancho, alto)) return@LaunchedEffect
            suspend fun poner(nitida: ImageBitmap?, borrosa: ImageBitmap?) {
                anterior = actual
                if (anterior != null) alfa.snapTo(0f)
                actual = Triple(arte, nitida, borrosa)
                alfa.animateTo(1f, tween(300, easing = MovimientoCine.EaseInOut))
                anterior = null
            }
            val url = arte.url
            // la primera vez, la chica mientras baja la nítida, que entra después con otro fundido
            if (url != null && actual?.first != arte) cargarFondoMini(url, ancho, alto)?.let { poner(it, if (conDesenfoque) cargarFondoDesenfocado(url) else null) }
            val nitida = url?.let { cargarFondo(it, ancho, alto) }
            val borrosa = if (conDesenfoque && nitida != null) cargarFondoDesenfocado(url) else null
            if (nitida != null || actual?.first != arte) poner(nitida, borrosa)
            listo = Triple(arte, ancho, alto)
        }
        anterior?.let { CapaFondo(it, alinear, constraints.maxWidth, constraints.maxHeight, { 1f }, desenfoque) }
        actual?.let { CapaFondo(it, alinear, constraints.maxWidth, constraints.maxHeight, { alfa.value }, desenfoque) }
    }
}

@Composable
private fun CapaFondo(c: Triple<ArteFondo, ImageBitmap?, ImageBitmap?>, alinear: Alignment, ancho: Int, alto: Int, alfa: () -> Float, desenfoque: () -> Float) {
    val (arte, nitida, borrosa) = c
    // ya viene a la medida de la pantalla: el filtro bueno (veinte veces más caro) solo mientras se ve la copia chica
    val completa = nitida != null && nitida.width >= ancho && nitida.height >= alto
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = alfa() }) {
        if (nitida == null) Box(
            Modifier.fillMaxSize().drawBehind {
                drawRect(Brush.radialGradient(listOf(arte.color, arte.color.copy(alpha = 0.25f)), center = androidx.compose.ui.geometry.Offset(size.width * 0.68f, size.height * 0.3f), radius = size.width * 0.6f))
            },
        ) else Image(nitida, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = alinear, filterQuality = if (completa) FilterQuality.Low else FilterQuality.High)
        if (borrosa != null) Image(borrosa, null, Modifier.fillMaxSize().graphicsLayer { alpha = desenfoque() }, contentScale = ContentScale.Crop, alignment = alinear)
    }
}

/** El velo de la izquierda (detrás del texto): cubre el 58 % del ancho. */
internal fun Modifier.veloIzquierdo(): Modifier {
    val f = FondoCine
    return velo(
        0f to f.copy(alpha = 0.96f), 0.22f to f.copy(alpha = 0.85f), 0.46f to f.copy(alpha = 0.52f), 0.76f to f.copy(alpha = 0.14f), 1f to f.copy(alpha = 0f),
        donde = { androidx.compose.ui.geometry.Rect(0f, 0f, it.width * 0.58f, it.height) },
    )
}

/** El velo de abajo del Inicio (detrás de las filas): el 40 % del alto. */
internal fun Modifier.veloAbajo(): Modifier {
    val f = FondoCine
    return velo(
        0f to f.copy(alpha = 0f), 0.42f to f.copy(alpha = 0.20f), 0.78f to f.copy(alpha = 0.58f), 1f to f, vertical = true,
        donde = { androidx.compose.ui.geometry.Rect(0f, it.height * 0.60f, it.width, it.height) },
    )
}

/** Un giro sin fin (el «cargando» de las pantallas): ocho rayitas, como el del sistema del Apple TV. */
@Composable
internal fun Cargando(modifier: Modifier = Modifier, tamano: Dp = 44.tv) {
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "cargando")
    val giro = t.animateFloat(0f, 8f, androidx.compose.animation.core.infiniteRepeatable(tween(800, easing = LinearEasing)), label = "giro")
    Box(
        modifier.size(tamano).drawBehind {
            val paso = giro.value.toInt()
            for (i in 0 until 8) {
                val a = 1f - ((paso - i + 8) % 8) / 9f
                rotate(i * 45f) {
                    drawRoundRect(
                        Color.White.copy(alpha = a),
                        topLeft = androidx.compose.ui.geometry.Offset(size.width / 2 - size.width * 0.05f, 0f),
                        size = Size(size.width * 0.10f, size.height * 0.28f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.width * 0.05f),
                    )
                }
            }
        },
    )
}

private inline fun androidx.compose.ui.graphics.drawscope.DrawScope.rotate(g: Float, bloque: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit) {
    drawContext.transform.rotate(g, center)
    bloque()
    drawContext.transform.rotate(-g, center)
}

/** Lo que se dice cuando no hay nada que mostrar: un título y, si hace falta, cómo seguir. */
@Composable
internal fun BoxScope.AvisoVacio(titulo: String, detalle: String? = null) {
    androidx.compose.foundation.layout.Column(
        Modifier.align(Alignment.Center).widthIn(max = 700.tv), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.tv),
    ) {
        Texto(titulo, letra(32, FontWeight.Bold).copy(textAlign = androidx.compose.ui.text.style.TextAlign.Center))
        if (detalle != null) Texto(detalle, letra(22, color = Color.White.copy(alpha = 0.6f), interlineado = 30).copy(textAlign = androidx.compose.ui.text.style.TextAlign.Center))
    }
}

/** «Vista previa al enfocar» (Configuración › Cine): si el póster enfocado del Inicio se abre en su fondo a los 3 s. */
val LocalVistaPreviaCine = androidx.compose.runtime.compositionLocalOf { true }

/** Si se oyen los tráileres de las tarjetas de Cine y a qué volumen (uno por app: lo pone AppAio). */
val LocalSonidoTrailer = androidx.compose.runtime.staticCompositionLocalOf { SonidoTrailerCine() }
