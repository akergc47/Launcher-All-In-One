package com.aio.cine.franquicias

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.ParentDataModifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.datos.Rutas
import com.aio.ui.AioLetras
import com.aio.ui.cargarImagenEscalada
import com.aio.ui.imagenEscaladaEnCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/*
 * El aspecto de los mapas de Doomsday (tjklint/jellyfin-doomsday, GPL-3.0) como lo hace Nuvio One: todo va en las unidades del
 * diseño, una pantalla mide 1440 × 810 de ellas, sea cual sea la ventana.
 */

internal object RoadColors {
    val Ink = Color(0xFF0A0A0B)
    val Ink2 = Color(0xFF111113)
    val Ink3 = Color(0xFF19191C)
    val Line = Color.White.copy(alpha = 0.1f)
    val LineStrong = Color.White.copy(alpha = 0.22f)
    val Text = Color(0xFFF5F5F4)
    val Soft = Color(0xFFB9B9B5)
    val Muted = Color(0xFFA3A3A0)
    val Doom = Color(0xFF5CE39A)

    fun on(accent: Color): Color = if (accent.luminance() > 0.3f) Ink else Color.White
}

/** Big Shoulders Display (OFL 1.1), la letra angosta de los mapas. */
internal val DisplayFont: FontFamily by lazy { FontFamily(Font("aio/franquicias/big_shoulders_display.ttf", FontWeight.Bold)) }

/** Una unidad del diseño: dentro de [RoadStage] la página mide 1440 de ellas de ancho. */
internal val Float.u: Dp get() = this.dp
internal val Int.u: Dp get() = this.dp
internal val Int.t: TextUnit get() = this.sp

private val renglonJusto = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

internal fun displayStyle(size: Int, color: Color, spacing: Float = 0f, line: Float = 1.05f, align: TextAlign = TextAlign.Start) = TextStyle(
    fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = size.t, color = color, letterSpacing = (size * spacing).sp,
    lineHeight = (size * line).sp, lineHeightStyle = renglonJusto, textAlign = align,
)

/** Títulos y etiquetas: mayúsculas angostas y gruesas. */
@Composable
internal fun DisplayText(
    text: String, size: Int, modifier: Modifier = Modifier, color: Color = RoadColors.Text, spacing: Float = 0f,
    line: Float = 1.05f, align: TextAlign = TextAlign.Start, maxLines: Int = 1,
) = BasicText(text.uppercase(), modifier, displayStyle(size, color, spacing, line, align), overflow = TextOverflow.Ellipsis, maxLines = maxLines)

@Composable
internal fun BodyText(
    text: String, size: Int, modifier: Modifier = Modifier, color: Color = RoadColors.Muted, bold: Boolean = false,
    align: TextAlign = TextAlign.Start, maxLines: Int = 1,
) = BasicText(
    text, modifier,
    TextStyle(fontFamily = AioLetras.Inter, fontSize = size.t, color = color, lineHeight = (size * 1.4f).sp, textAlign = align, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal),
    overflow = TextOverflow.Ellipsis, maxLines = maxLines,
)

/** La página a pantalla completa: 1440 unidades son siempre su ancho. */
@Composable
internal fun RoadStage(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    BoxWithConstraints(modifier.fillMaxSize().background(RoadColors.Ink)) {
        val density = Density(constraints.maxWidth / PAGE_W, 1f)
        CompositionLocalProvider(LocalDensity provides density, content = content)
    }
}

private data class Place(val x: Float, val y: Float, val z: Float) : ParentDataModifier {
    override fun Density.modifyParentData(parentData: Any?): Any = this@Place
}

/** Dónde va un hijo de [RoadPlane], en unidades. */
internal fun Modifier.at(x: Float, y: Float, z: Float = 0f): Modifier = this.then(Place(x, y, z))

/**
 * Pone a sus hijos en lugares fijos de una página de cualquier alto, corrida [desplazamiento] unidades hacia arriba. La corrida
 * se hace al colocarlos y no con una capa: en escritorio una capa solo guarda lo que cabe en su tamaño, y lo de abajo de la
 * página (el resto del camino) se perdía al bajar.
 */
@Composable
internal fun RoadPlane(modifier: Modifier, desplazamiento: () -> Float = { 0f }, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints ->
        val placed = measurables.map { (it.parentData as? Place ?: Place(0f, 0f, 0f)) to it.measure(Constraints()) }
        layout(constraints.maxWidth, constraints.maxHeight) {
            val dy = desplazamiento().u.roundToPx()
            placed.forEach { (at, p) -> p.place(at.x.u.roundToPx(), at.y.u.roundToPx() - dy, at.z) }
        }
    }
}

/** El resaltado del control: un aro blanco, separado del elemento. */
internal fun Modifier.focusRing(focused: Boolean, radius: Float, gap: Float = 4f): Modifier = if (!focused) this else drawBehind {
    val out = (gap + 2f).u.toPx()
    drawRoundRect(Color.White, Offset(-out, -out), Size(size.width + 2 * out, size.height + 2 * out), CornerRadius(radius.u.toPx() + out), Stroke(4.u.toPx()))
}

private val grises = ColorFilter.colorMatrix(ColorMatrix().apply {
    setToSaturation(0f)
    timesAssign(ColorMatrix().apply { setToScale(0.72f, 0.72f, 0.72f, 1f) })
})

/**
 * Una imagen de internet (o un archivo), leída del tamaño en que se dibuja. Si no hay o no carga, se intenta [fallback] y si
 * tampoco, se avisa con [onMissing] (y no se dibuja nada).
 */
@Composable
internal fun RoadImage(
    url: String?, modifier: Modifier, grey: Boolean = false, scale: ContentScale = ContentScale.Crop,
    alignment: Alignment = Alignment.Center, onMissing: () -> Unit = {}, fallback: String? = null,
) {
    var tam by remember { mutableStateOf(IntSize.Zero) }
    var cual by remember(url, fallback) { mutableStateOf(url ?: fallback) }
    var img by remember(cual, tam) { mutableStateOf<ImageBitmap?>(cual?.takeIf { tam.width > 0 }?.let { imagenEscaladaEnCache(it, tam.width, tam.height) }) }
    LaunchedEffect(cual, tam) {
        val u = cual
        if (u == null) { onMissing(); return@LaunchedEffect }
        if (tam.width <= 0 || img != null) return@LaunchedEffect
        val leida = runCatching { cargarImagenEscalada(u, tam.width, tam.height) }.getOrNull()
        if (leida != null) img = leida
        else if (u != fallback && fallback != null) cual = fallback
        else onMissing()
    }
    Box(modifier.onSizeChanged { if (it.width > 0 && it.height > 0 && it != tam) tam = it }) {
        img?.let {
            Image(it, null, Modifier.fillMaxSize(), alignment = alignment, contentScale = scale, colorFilter = if (grey) grises else null, filterQuality = FilterQuality.Medium)
        }
    }
}

/** El arte de siempre de un título por su IMDb, el mismo de donde salen los pósteres de los complementos. */
internal fun artOf(node: FranchiseNode, kind: String): String? = when (kind) {
    "poster" -> node.imdb?.let { "https://images.metahub.space/poster/medium/$it/img" } ?: node.poster
    "background" -> node.imdb?.let { "https://images.metahub.space/background/medium/$it/img" } ?: node.fondo
    else -> node.imdb?.let { "https://images.metahub.space/$kind/medium/$it/img" }
}

internal fun tmdbImage(path: String, size: String): String =
    if (path.startsWith("http")) path else "https://image.tmdb.org/t/p/$size/${path.removePrefix("/")}"

// ───────────── recursos de la app (logos y emblemas) ─────────────

/** Un archivo de resources/aio/franquicias, copiado una vez a los datos de AIO para leerlo como cualquier imagen. */
internal suspend fun archivoRecurso(nombre: String): String? = withContext(Dispatchers.IO) {
    val f = File(Rutas.datos, "franquicias/recursos/$nombre")
    if (!f.isFile) runCatching {
        val bytes = CatalogoFranquicias::class.java.getResourceAsStream("/aio/franquicias/$nombre")?.use { it.readBytes() } ?: return@withContext null
        f.parentFile.mkdirs(); f.writeBytes(bytes)
    }
    f.takeIf { it.isFile }?.absolutePath
}

/** Las sagas de la app que traen su propio logo. */
internal val LogosPropios = setOf("mcu", "harry-potter", "middle-earth", "indiana-jones", "james-bond", "monsterverse", "dceu", "arrowverse", "dcau")

/** El título cuyo logo es el de la saga (Nuvio One). */
internal val LogosDeTitulo = mapOf(
    "alien-predator" to "tt0370263", "avatar-last-airbender" to "tt0417299", "battlestar-galactica" to "tt0407362",
    "blade-runner" to "tt0083658", "breaking-bad" to "tt0903747", "conjuring" to "tt1457767", "doctor-who" to "tt0436992",
    "evil-dead" to "tt0083907", "fast-and-furious" to "tt1013752", "final-destination" to "tt0195714",
    "hunger-games" to "tt1392170", "john-wick" to "tt2911666", "jurassic-park" to "tt0107290", "mad-max" to "tt0079501",
    "matrix" to "tt0133093", "mission-impossible" to "tt0117060", "rocky" to "tt0075148", "stargate" to "tt0111282",
    "startrek" to "tt0060028", "starwars" to "tt0076759", "the-boys" to "tt1190634", "transformers" to "tt0418279",
    "unbreakable" to "tt0217869", "xmen" to "tt0120903", "dexter" to "tt0773262", "game-of-thrones" to "tt0944947",
    "the-walking-dead" to "tt1520211",
)

/** El logo de la saga: el suyo, el de su título principal o (las de TMDB) ninguno. */
@Composable
internal fun logoDe(pack: FranchisePack): String? {
    if (pack.id in LogosPropios) {
        var f by remember(pack.id) { mutableStateOf<String?>(null) }
        LaunchedEffect(pack.id) { f = archivoRecurso("logos/${pack.id}.webp") }
        return f
    }
    return LogosDeTitulo[pack.id]?.let { "https://images.metahub.space/logo/medium/$it/img" }
}

private val emblemas = HashMap<String, Painter?>()

/** Un SVG dibujado con Skia al tamaño de su caja (los emblemas traen viewBox). */
private class PintorSvg(private val dom: org.jetbrains.skia.svg.SVGDOM) : Painter() {
    override val intrinsicSize: Size get() = Size.Unspecified
    override fun androidx.compose.ui.graphics.drawscope.DrawScope.onDraw() {
        drawIntoCanvas { c ->
            dom.setContainerSize(size.width, size.height)
            dom.render(c.nativeCanvas)
        }
    }
}

/** El emblema de la saga (SVG de game-icons.net, CC BY 3.0) pintado con [brush]. */
@Composable
internal fun Emblem(name: String, size: Float, brush: Brush, modifier: Modifier = Modifier) {
    val densidad = LocalDensity.current
    val pintor = remember(name) {
        synchronized(emblemas) {
            emblemas.getOrPut(name) {
                runCatching {
                    val s = CatalogoFranquicias::class.java.getResourceAsStream("/aio/franquicias/emblems/$name.svg")
                        ?: CatalogoFranquicias::class.java.getResourceAsStream("/aio/franquicias/emblems/${FranchisePackParser.DEFAULT_EMBLEM}.svg")
                    s?.use { PintorSvg(org.jetbrains.skia.svg.SVGDOM(org.jetbrains.skia.Data.makeFromBytes(it.readBytes()))) }
                }.getOrNull()
            }
        }
    } ?: return
    Box(
        modifier.size(size.u).graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithContent {
            drawContent()
            drawRect(brush, blendMode = BlendMode.SrcIn)
        },
    ) { Image(pintor, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
}

@Composable
internal fun RoadButton(text: String, focused: Boolean, modifier: Modifier = Modifier, fill: Color? = null, playIcon: Boolean = false) {
    val shape = RoundedCornerShape(4.u)
    val ink = if (fill != null) RoadColors.on(fill) else RoadColors.Text
    Row(
        modifier.height(52.u).focusRing(focused, 4f).background(fill ?: Color(0xCC18181A), shape).border(1.u, fill ?: RoadColors.LineStrong, shape).padding(horizontal = 26.u),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.u),
    ) {
        if (playIcon) Box(Modifier.size(15.u).drawBehind {
            drawPath(Path().apply { moveTo(size.width * .15f, 0f); lineTo(size.width, size.height / 2); lineTo(size.width * .15f, size.height); close() }, ink)
        })
        DisplayText(text, 20, color = ink, spacing = 0.08f)
    }
}

/** Una palomita del tamaño [size]. */
@Composable
internal fun Tick(size: Float, color: Color, stroke: Float) = Box(Modifier.size(size.u).drawBehind {
    val s = this.size.width
    drawPath(
        Path().apply { moveTo(s * .12f, s * .52f); lineTo(s * .40f, s * .80f); lineTo(s * .90f, s * .20f) }, color,
        style = Stroke(stroke.u.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round),
    )
})

/** Los puntitos de imprenta de un cómic. */
@Composable
internal fun rememberDots(color: Color, spacing: Float, radius: Float): Brush {
    val density = LocalDensity.current
    return remember(density, color, spacing, radius) {
        val side = with(density) { spacing.u.toPx() }.toInt().coerceAtLeast(3)
        val bmp = ImageBitmap(side, side)
        androidx.compose.ui.graphics.Canvas(bmp).drawCircle(Offset(side / 2f, side / 2f), with(density) { radius.u.toPx() }, Paint().apply { this.color = color; isAntiAlias = true })
        ShaderBrush(ImageShader(bmp, TileMode.Repeated, TileMode.Repeated))
    }
}

/** Las palabras de Doomsday que vienen en inglés, en español. */
internal fun enEspanol(nombre: String): String = when (nombre) {
    "Release order" -> "Orden de estreno"
    "Story order" -> "Orden de la historia"
    "Chronological" -> "Cronológico"
    "Timeline" -> "Línea de tiempo"
    "In-universe" -> "Dentro de la historia"
    "Broadcast order", "Air order" -> "Orden de emisión"
    "Main series only" -> "Solo la serie principal"
    "Just the crossovers" -> "Solo los crossovers"
    "The film saga" -> "Las películas"
    "The five films" -> "Las cinco películas"
    "Batman only" -> "Solo Batman"
    "Machete order" -> "Orden Machete"
    else -> nombre
}

internal val Dp.enPx: Float @Composable get() = with(LocalDensity.current) { this@enPx.toPx() }
