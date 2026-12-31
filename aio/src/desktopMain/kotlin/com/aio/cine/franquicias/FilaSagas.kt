package com.aio.cine.franquicias

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import com.aio.cine.marcoCine

/** Medidas de la portada de una saga en su diseño (se dibuja escalada al tamaño de las de Cine). */
internal const val COVER_W = 188f
internal const val COVER_H = 282f

/** «13 títulos» o, ya empezada, «3 de 13 vistos». */
internal fun lineaProgreso(c: PortadaSaga): String =
    if (c.vistas > 0) "${c.vistas} de ${c.paradas.size} vistos" else titulos(c.paradas.size)

internal fun titulos(n: Int) = if (n == 1) "1 título" else "$n títulos"
internal fun rutas(n: Int) = if (n == 1) "1 ruta" else "$n rutas"

/** Lo que enseña el encabezado del Inicio con una saga enfocada. */
@Immutable
data class HeroeSagaDatos(val nombre: String, val pack: FranchisePack, val meta: String, val linea: String, val fondo: String?)

internal fun heroeDe(c: PortadaSaga): HeroeSagaDatos {
    val up = c.siguiente
    val titulo = up?.let { listOfNotNull(it.node.title, it.episodeLabel).joinToString(" ") }
    return HeroeSagaDatos(
        nombre = c.pack.name, pack = c.pack,
        meta = listOf(lineaProgreso(c), rutas(c.pack.routes.size), enEspanol(c.ruta.name)).joinToString(" · "),
        linea = when {
            up == null -> "Ya la viste completa"
            up.status == StopStatus.IN_PROGRESS -> "Sigue con: $titulo"
            c.vistas > 0 -> "Lo que sigue: $titulo"
            else -> "Empieza con: $titulo"
        },
        fondo = (up ?: c.paradas.lastOrNull())?.node?.let { artOf(it, "background") } ?: c.pack.fondo,
    )
}

/** La portada de una saga en la fila del Inicio: su emblema con la luz de su color, su nombre o logo y su camino, encendido hasta donde vas. */
@Composable
internal fun TarjetaSaga(c: PortadaSaga, enfocada: Boolean) {
    BoxWithConstraints(Modifier.fillMaxSize().marcoCine(enfocada).background(RoadColors.Ink3)) {
        val escala = constraints.maxWidth / COVER_W
        CompositionLocalProvider(LocalDensity provides Density(escala, 1f)) {
            Box(Modifier.size(COVER_W.u, COVER_H.u)) { PortadaDibujada(c.pack, lineaProgreso(c), logoDe(c.pack), c.parte) }
        }
    }
}

/** Lo de adentro de la portada, en unidades del diseño (188 × 282). */
@Composable
internal fun PortadaDibujada(pack: FranchisePack, linea: String, logo: String?, parte: Float) {
    val accent = Color(pack.accent)
    Box(
        Modifier.fillMaxSize().drawWithCache {
            val glow = Brush.radialGradient(listOf(accent.copy(alpha = 0.44f), Color.Transparent), Offset(size.width / 2, size.height * .25f), size.height * .48f)
            val k = size.width / COVER_W
            val road = Path().apply {
                moveTo(0f, 262f * k)
                cubicTo(30f * k, 254f * k, 48f * k, 270f * k, 78f * k, 266f * k)
                cubicTo(108f * k, 262f * k, 112f * k, 250f * k, 134f * k, 253f * k)
                cubicTo(156f * k, 256f * k, 166f * k, 276f * k, 188f * k, 270f * k)
            }
            val lit = Path()
            if (parte > 0f) PathMeasure().apply { setPath(road, false) }.let { it.getSegment(0f, it.length * parte, lit, true) }
            onDrawBehind {
                drawRect(lerp(RoadColors.Ink, accent, 0.09f))
                drawRect(glow)
                drawPath(road, Color(0xFF1C2322), style = Stroke(10f * k))
                drawPath(road, Color.White.copy(alpha = .3f), style = Stroke(k, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f * k, 5f * k))))
                if (parte > 0f) drawPath(lit, accent, style = Stroke(4f * k, cap = StrokeCap.Round))
            }
        },
    )
    var escrito by remember(logo) { mutableStateOf(logo == null) }
    Column(Modifier.fillMaxSize().padding(start = 4.u, end = 4.u, top = 18.u), horizontalAlignment = Alignment.CenterHorizontally) {
        Emblem(pack.emblem, 84f, Brush.linearGradient(listOf(Color(0xFFB9CAC6), Color(0xFF4A5F5B))))
        val tam = if (pack.name.length > 18) 24 else 30
        Box(Modifier.padding(top = 6.u).height(94.u).fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (escrito) DisplayText(pack.name, tam, Modifier.padding(horizontal = 8.u), line = 1f, align = TextAlign.Center, maxLines = 3)
            // la marca de DC sola podría ser cualquiera de sus mundos: se escribe también
            else if (pack.id == "dceu") Column(horizontalAlignment = Alignment.CenterHorizontally) {
                RoadImage(logo, Modifier.size(62.u), scale = ContentScale.Fit, onMissing = { escrito = true })
                DisplayText("Extended Universe", 23, Modifier.padding(top = 5.u))
            } else RoadImage(logo, Modifier.fillMaxSize(), scale = ContentScale.Fit, onMissing = { escrito = true })
        }
        Spacer(Modifier.height(6.u))
        Box(Modifier.size(38.u, 3.u).background(accent))
        Spacer(Modifier.height(7.u))
        DisplayText(linea, 17, color = Color(0xFFC4C9C6), spacing = .07f, align = TextAlign.Center)
    }
}
