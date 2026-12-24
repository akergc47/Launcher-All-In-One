package com.aio.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min

/** Curva de las ilustraciones para el enfoque de portadas: cubic-bezier(.2,.8,.2,1), 280 ms. */
val CurvaEnfoque = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
const val DuracionEnfoque = 280

/**
 * text-shadow heredado como en CSS: lo pone un contenedor (portada, vidrio) para todos los textos de adentro.
 * Un texto con su propia sombra en el estilo usa la suya.
 */
val LocalSombraTexto = compositionLocalOf<Shadow?> { null }

@Composable
fun Texto(
    texto: String,
    estilo: TextStyle,
    modifier: Modifier = Modifier,
    lineas: Int = Int.MAX_VALUE,
    sinCorte: Boolean = false,
    puntal: TextUnit = TextUnit.Unspecified,
    alDibujar: (DrawScope.(TextLayoutResult) -> Unit)? = null,
) = Texto(AnnotatedString(texto), estilo, modifier, lineas, sinCorte, puntal, alDibujar)

/** Texto con partes de otro estilo (p. ej. «<b>Águilas vs Halcones</b> · Red Deportiva 2»). */
@Composable
fun Texto(
    texto: AnnotatedString,
    estilo: TextStyle,
    modifier: Modifier = Modifier,
    lineas: Int = Int.MAX_VALUE,
    sinCorte: Boolean = false,
    /**
     * Tamaño de letra del bloque que contiene a este texto cuando el texto es un <span> en línea dentro de él (con
     * letra Inter e interlineado normal): el renglón mide lo del más alto de los dos y la línea base queda donde
     * la pone el más alto arriba de ella, como en CSS («strut»).
     */
    puntal: TextUnit = TextUnit.Unspecified,
    /** Dibujo extra sobre el texto, en sus coordenadas (p. ej. el borde de abajo de una parte, como un <span>). */
    alDibujar: (DrawScope.(TextLayoutResult) -> Unit)? = null,
) {
    val heredada = LocalSombraTexto.current
    val capa = remember { arrayOfNulls<TextLayoutResult>(1) }
    val datos = remember { DatosCss() }
    val densidad = LocalDensity.current
    val medidor = rememberTextMeasurer(cacheSize = 0)
    // [0]: línea base del navegador (px desde arriba); [1]: cuánto hay que mover el dibujo para llegar a ella
    val base = remember { FloatArray(2) }
    // Compose redondea hacia arriba el alto de cada línea (15.6 → 16); con varias líneas y un interlineado con
    // decimales cada línea se dibuja aparte en su lugar exacto (línea i en i × interlineado + línea base).
    val lineasAparte = remember { arrayOfNulls<List<Pair<TextLayoutResult, Offset>>>(1) }
    val conSombra = if (estilo.shadow == null && heredada != null) estilo.copy(shadow = heredada) else estilo
    val lhPuntal = if (puntal.isSpecified) interlineadoNormal(puntal, AioLetras.Inter) else TextUnit.Unspecified
    val estiloFinal = if (puntal.isSpecified && (!conSombra.lineHeight.isSpecified || conSombra.lineHeight.value < lhPuntal.value))
        conSombra.copy(lineHeight = lhPuntal) else conSombra
    BasicText(
        text = texto,
        style = estiloFinal,
        modifier = modifier
            .medida("txt", texto.text) { base[0] }
            .datosCss(datos)
            .drawWithContent {
                // Cada línea base cae en un píxel entero de la pantalla (como en el navegador): se toma en cuenta
                // lo que el contenedor redondeó al colocar este texto (residuoY).
                val r = datos.residuoY
                val aparte = lineasAparte[0]
                if (aparte == null) translate(top = base[1] + (floor(r + base[0] + 0.5f) - base[0])) {
                    this@drawWithContent.drawContent()
                    val extra = alDibujar
                    val l = capa[0]
                    if (extra != null && l != null) extra(l)
                }
                else aparte.forEach { (linea, pos) -> drawText(linea, topLeft = Offset(pos.x, floor(r + pos.y + 0.5f) - linea.firstBaseline)) }
            },
        onTextLayout = { r ->
            val e = r.layoutInput.style
            val tam = with(densidad) { if (e.fontSize.isSpecified) e.fontSize.toPx() else 0f }
            val interlineado = with(densidad) { if (e.lineHeight.isSpecified) e.lineHeight.toPx() else Float.NaN }
            // lo que el entero de Compose tiene de más respecto al ancho y alto exactos del texto
            // (los intrínsecos de Compose ya vienen redondeados hacia arriba: se usa el ancho real de la línea;
            // un texto de varias líneas ocupa todo el ancho disponible, igual que en el navegador)
            val c = r.layoutInput.constraints
            // El navegador guarda los anchos en 1/64 de píxel redondeando hacia arriba (LayoutUnit): igual aquí,
            // para que las posiciones que caen justo en .5 se redondeen igual.
            datos.sobraAncho = if (c.minWidth >= r.size.width || r.lineCount != 1) 0f
            else (r.size.width - min(ceil((r.getLineRight(0) - r.getLineLeft(0)) * 64f) / 64f, r.size.width.toFloat())).coerceAtLeast(0f)
            val altoExacto = if (interlineado.isNaN()) r.size.height.toFloat() else r.lineCount * interlineado
            datos.sobraAlto = if (c.minHeight >= r.size.height) 0f else (r.size.height - altoExacto).coerceAtLeast(0f)
            // la línea base donde la pone el navegador (Compose la centra con decimales)
            capa[0] = r
            if (!interlineado.isNaN() && tam > 0f) {
                base[0] = if (puntal.isSpecified) {
                    // el texto (con su interlineado normal) y el puntal del bloque, en el mismo renglón
                    val propio = with(densidad) { interlineadoNormal(e.fontSize, e.fontFamily ?: AioLetras.Inter).toPx() }
                    val tamPuntal = with(densidad) { puntal.toPx() }
                    val lhP = with(densidad) { lhPuntal.toPx() }
                    maxOf(lineaBaseCss(tam, e.fontFamily, propio), lineaBaseCss(tamPuntal, AioLetras.Inter, lhP))
                } else lineaBaseCss(tam, e.fontFamily, interlineado)
                base[1] = base[0] - r.firstBaseline
            } else {
                base[0] = r.firstBaseline
                base[1] = 0f
            }
            val conDecimales = !interlineado.isNaN() && interlineado != interlineado.toInt().toFloat()
            lineasAparte[0] = if (r.lineCount > 1 && conDecimales && (0 until r.lineCount).none { r.isLineEllipsized(it) }) {
                (0 until r.lineCount).map { i ->
                    val trozo = texto.subSequence(r.getLineStart(i), r.getLineEnd(i, visibleEnd = true))
                    val linea = medidor.measure(trozo, e, softWrap = false, maxLines = 1, density = densidad)
                    // y = línea base de esta línea (desde arriba del texto); al dibujar se ajusta al píxel
                    linea to Offset(r.getLineLeft(i), i * interlineado + base[0])
                }
            } else null
        },
        maxLines = if (sinCorte) 1 else lineas,
        // una sola línea con «…» corta letra por letra, como white-space:nowrap; text-overflow:ellipsis
        softWrap = !(sinCorte || lineas == 1),
        overflow = if (lineas != Int.MAX_VALUE) TextOverflow.Ellipsis else TextOverflow.Clip,
    )
}

/** «.ic»: ícono de trazo teñido. */
@Composable
fun AioIcono(icono: ImageVector, color: Color, tamano: Dp = 20.dp, modifier: Modifier = Modifier) {
    Image(
        painter = rememberVectorPainter(icono),
        contentDescription = null,
        colorFilter = ColorFilter.tint(color),
        modifier = modifier.size(tamano).medida("icon", icono.name),
    )
}

/** «.kbd»: pastilla con el nombre de un botón del control. */
@Composable
fun Kbd(etiqueta: String, modifier: Modifier = Modifier) {
    // box-sizing: border-box: el borde va dentro de los 22 de alto y el relleno de 6 empieza después del borde
    val borde = bordeCss(1.5.dp)
    CajaCss(
        modifier
            .medida("caja", "kbd")
            .defaultMinSize(minWidth = 22.dp)
            .height(22.dp)
            .border(borde, AioColores.TextoSecundario, RoundedCornerShape(999.dp))
            .padding(horizontal = 6.dp + borde),
        alineacion = Alignment.Center,
    ) {
        Texto(GlifosBotones.etiqueta(etiqueta, GlifosBotones.Local.current), texto(11.sp, FontWeight.Bold, AioColores.Texto), sinCorte = true)
    }
}

/** «.ib»: botón cuadrado de 40 con ícono. */
@Composable
fun BotonIcono(
    icono: ImageVector,
    modifier: Modifier = Modifier,
    color: Color = AioColores.TextoSecundario,
    fondo: Color = Color.Transparent,
    redondo: Boolean = false,
    tamanoIcono: Dp = 20.dp,
) {
    Box(
        modifier
            .medida("caja", "ib")
            .size(40.dp)
            .clip(if (redondo) CircleShape else RoundedCornerShape(12.dp))
            .background(fondo),
        contentAlignment = Alignment.Center,
    ) { AioIcono(icono, color, tamanoIcono) }
}

/** «.btn»: botón con texto (14 px, radio 12, relleno 10×16, fondo #1C2130, separación 8). */
@Composable
fun Boton(
    modifier: Modifier = Modifier,
    fondo: Color = AioColores.Boton,
    forma: RoundedCornerShape = RoundedCornerShape(12.dp),
    relleno: PaddingValues = PaddingValues(vertical = 10.dp, horizontal = 16.dp),
    separacion: Dp = 8.dp,
    justificar: Justificar = Justificar.Inicio,
    /** Clase de la ilustración para la revisión con medir.py («btn», «chip»…). */
    clase: String = "btn",
    contenido: @Composable () -> Unit,
) {
    FilaCss(
        modifier.medida("caja", clase).clip(forma).background(fondo).padding(relleno),
        separacion = separacion,
        justificar = justificar,
        contenido = contenido,
    )
}

/** «.bdg»: insignia de tienda (20 de alto, mínimo 22 de ancho, relleno 0 5, radio 6, 10 px ExtraBold). */
@Composable
fun Insignia(
    etiqueta: String,
    fondo: Color,
    modifier: Modifier = Modifier,
    /** letter-spacing: .3 en las portadas; 0 en las opciones de imágenes de Agregar. */
    espaciado: TextUnit = 0.3.sp,
    interlineado: TextUnit = 12.sp,
) {
    CajaCss(
        modifier
            .medida("caja", "bdg")
            .defaultMinSize(minWidth = 22.dp)
            .height(20.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(fondo)
            .padding(horizontal = 5.dp),
        alineacion = Alignment.Center,
    ) {
        // «.bdg» lleva text-shadow:none aunque la portada tenga sombra
        CompositionLocalProvider(LocalSombraTexto provides null) {
            Texto(etiqueta, texto(10.sp, FontWeight.ExtraBold, Color.White, espaciado = espaciado, interlineado = interlineado), sinCorte = true)
        }
    }
}

/**
 * Base de «.cov»: caja con radio 12, el color de fondo, la insignia de tienda (a 6 de arriba y de la derecha) y,
 * con [enfocada], anillo blanco de 3, sombra 0 18 34 al 55 %, sube 6 y crece a 1.1 en 280 ms con
 * cubic-bezier(.2,.8,.2,1), y queda encima de las demás (z-index 2). El [contenido] lleva el text-shadow de «.cov».
 */
@Composable
fun PortadaBase(
    color: Color,
    enfocada: Boolean,
    modifier: Modifier = Modifier,
    ancho: Dp = 132.dp,
    alto: Dp = 186.dp,
    radio: Dp = 12.dp,
    insignia: String? = null,
    colorInsignia: Color = Color.Black.copy(alpha = 0.72f),
    /** «.anim-cov»: degradado de 135° que se mueve en lugar del color liso. */
    fondoMovil: List<Pair<Float, Color>>? = null,
    /** Imagen de la portada (archivo o dirección); mientras carga (o si no hay) se ve el color. */
    imagen: String? = null,
    /** Clic en la portada (con el ratón). */
    alTocar: (() -> Unit)? = null,
    /** transform-origin: 50% 0 (crece desde arriba, como en Descubrir) en vez del centro. */
    origenArriba: Boolean = false,
    /** Si la imagen es un GIF o WebP animado, se mueve (si no, su primer cuadro). */
    animada: Boolean = false,
    /** La imagen se ve borrosa (episodios que aún no has visto). */
    desenfocada: Boolean = false,
    /** Portada ligera (miniatura de ~300 px, de [Miniaturas]) en lugar de [imagen]; solo se baja mientras [cargarMiniatura]. */
    miniatura: String? = null,
    cargarMiniatura: Boolean = true,
    /** Lo mismo para [imagen]: false mientras la portada está lejos de la vista. */
    cargarImagen: Boolean = true,
    contenido: @Composable () -> Unit,
) {
    val escala by animateFloatAsState(if (enfocada) 1.1f else 1f, tween(DuracionEnfoque, easing = CurvaEnfoque))
    val subida by animateFloatAsState(if (enfocada) -6f else 0f, tween(DuracionEnfoque, easing = CurvaEnfoque))
    val brillo by animateFloatAsState(if (enfocada) 1f else 0f, tween(DuracionEnfoque, easing = CurvaEnfoque))
    val forma = RoundedCornerShape(radio)
    // CajaCss (y no Box) para que lo que se redondeó al colocar la portada llegue a la insignia y al texto
    CajaCss(
        modifier
            .flexCss(encoger = 0f) // «.cov»: flex:none
            .zIndex(if (enfocada) 2f else 0f)
            .let { if (ancho.isSpecified && alto.isSpecified) it.size(ancho, alto) else it }
            .graphicsLayer {
                scaleX = escala; scaleY = escala
                translationY = subida * density
                if (origenArriba) transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
            }
            .medida("caja", "cov")
            .sombras(
                radio.value,
                Sombra(Color.White.copy(alpha = brillo), extension = 3f),
                Sombra(Color.Black.copy(alpha = 0.55f * brillo), y = 18f, desenfoque = 34f),
            )
            .clip(forma)
            .let { if (fondoMovil != null && imagen == null && miniatura == null) it.fondoMovilCss(135f, *fondoMovil.toTypedArray()) else it.background(color) }
            .let { m -> if (alTocar != null) m.clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null, onClick = alTocar) else m },
    ) {
        if (miniatura != null) ImagenMiniatura(miniatura, cargarMiniatura, Modifier.fillMaxSize())
        else if (imagen != null) {
            val m = Modifier.fillMaxSize().let { if (desenfocada) it.blur(16.dp) else it }
            // al tamaño en que se dibuja con el enfoque (1.1): leer la original entera para cada una cuesta 2 MB de memoria
            if (ancho.isSpecified && alto.isSpecified) ImagenPortadaEscalada(imagen, ancho * 1.1f, alto * 1.1f, m, cargar = cargarImagen)
            else ImagenPortada(imagen, m)
            // la animada, solo mientras se mueve
            if (animada) ImagenPortada(imagen, m, animada = true)
        }
        // .cov: text-shadow 0 1px 3px rgba(0,0,0,.6) para todo el texto de adentro
        CompositionLocalProvider(LocalSombraTexto provides sombraTextoCss(Color.Black.copy(alpha = 0.6f), 0f, 1f, 3f)) {
            contenido()
        }
        if (insignia != null) {
            CajaCss(Modifier.fillMaxSize().padding(6.dp), alineacion = Alignment.TopEnd) {
                Insignia(insignia, colorInsignia)
            }
        }
    }
}

/** «.cov»: portada con insignia, nombre (13 negritas) y horas (11, al 85 %) abajo a la izquierda, relleno 10. */
@Composable
fun Portada(
    nombre: String,
    detalle: String?,
    color: Color,
    insignia: String?,
    colorInsignia: Color,
    enfocada: Boolean,
    modifier: Modifier = Modifier,
    ancho: Dp = 132.dp,
    alto: Dp = 186.dp,
    radio: Dp = 12.dp,
    imagen: String? = null,
    alTocar: (() -> Unit)? = null,
) {
    PortadaBase(color, enfocada, modifier, ancho, alto, radio, insignia, colorInsignia, imagen = imagen, alTocar = alTocar) {
        CajaCss(Modifier.fillMaxSize().padding(10.dp), alineacion = Alignment.BottomStart) {
            ColumnaCss {
                Texto(nombre, texto(13.sp, FontWeight.Bold, Color.White, interlineado = 15.6.sp))
                if (detalle != null) {
                    // opacity .85 en CSS aplica al texto y a su sombra juntos
                    Texto(
                        detalle,
                        texto(11.sp, FontWeight.Medium, Color.White, interlineado = 13.2.sp),
                        Modifier.padding(top = 3.dp).graphicsLayer { alpha = 0.85f },
                    )
                }
            }
        }
    }
}

private val cacheRelleno = HashMap<ImageVector, ImageVector>()

/** Mismo ícono con relleno (p. ej. estrellas llenas de la calificación: fill y stroke del mismo color). */
fun rellenar(icono: ImageVector): ImageVector = cacheRelleno.getOrPut(icono) {
    val b = ImageVector.Builder(icono.name + "-relleno", icono.defaultWidth, icono.defaultHeight, icono.viewportWidth, icono.viewportHeight)
    for (n in icono.root) {
        if (n is androidx.compose.ui.graphics.vector.VectorPath) {
            b.addPath(
                pathData = n.pathData,
                fill = androidx.compose.ui.graphics.SolidColor(Color.Black),
                stroke = n.stroke,
                strokeLineWidth = n.strokeLineWidth,
                strokeLineCap = n.strokeLineCap,
                strokeLineJoin = n.strokeLineJoin,
            )
        }
    }
    b.build()
}

private val cacheGrosor = HashMap<Pair<ImageVector, Float>, ImageVector>()

/** El mismo ícono con otro grosor de trazo (stroke-width en las unidades del viewBox de 24). Conserva su nombre. */
fun conGrosor(icono: ImageVector, grosor: Float): ImageVector = cacheGrosor.getOrPut(icono to grosor) {
    val b = ImageVector.Builder(icono.name, icono.defaultWidth, icono.defaultHeight, icono.viewportWidth, icono.viewportHeight)
    for (n in icono.root) {
        if (n is androidx.compose.ui.graphics.vector.VectorPath) {
            b.addPath(
                pathData = n.pathData,
                fill = n.fill,
                stroke = n.stroke,
                strokeLineWidth = grosor,
                strokeLineCap = n.strokeLineCap,
                strokeLineJoin = n.strokeLineJoin,
            )
        }
    }
    b.build()
}
