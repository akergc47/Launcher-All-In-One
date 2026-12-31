package com.aio.cine.franquicias

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import com.aio.cine.ContextoCine
import com.aio.cine.EpisodioCine
import com.aio.cine.PantallaCine
import com.aio.cine.PedidoReproduccion
import com.aio.cine.PistasCine
import com.aio.cine.TituloCine
import com.aio.cine.ruedaCine
import com.aio.entrada.Arrastre
import com.aio.entrada.Boton
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.TipoEvento
import com.aio.entrada.Toque
import com.aio.entrada.arrastrable
import com.aio.shell.Pista
import com.aio.ui.SonidosNavegacion
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val roadEase = CubicBezierEasing(.16f, 1f, .3f, 1f)

/** La ficha de [n]: la misma que se abre desde cualquier fila de Cine (y de ahí, las fuentes de tus complementos). */
internal fun tituloDe(n: FranchiseNode) = TituloCine(
    id = n.contentId, tipo = n.contentType, nombre = n.title, poster = artOf(n, "poster"), fondo = artOf(n, "background"), anio = n.year.toString(),
)

/** Dónde estaba el mapa (la saga que se veía y lo enfocado) mientras hay algo abierto encima. */
internal class RecuerdoSaga(var mostrada: String, var foco: String? = null)

/**
 * El mapa de una saga, una ruta a la vez; las demás sagas son una fila de pestañas sobre él. [aqui]: abierto desde la ficha de
 * una película, sus ids; esa parada lleva «Esta película» y el mapa empieza enfocado en ella.
 */
@Composable
internal fun PantallaSaga(c: ContextoCine, packId: String, aqui: Set<String> = emptySet()) {
    val estado = rememberEstadoSagas(c.motor)
    // la saga y lo enfocado se guardan con esta pantalla de la pila: al abrir una película y regresar con B, sigue ahí
    val recuerdo = remember {
        (c.estado.arriba as? PantallaCine.Franquicia)?.let { k -> c.estado.enfocados.getOrPut(k) { RecuerdoSaga(packId) } as? RecuerdoSaga } ?: RecuerdoSaga(packId)
    }
    var mostrada by remember { mutableStateOf(recuerdo.mostrada) }
    var foco by remember { mutableStateOf(recuerdo.foco) }
    // (también se anota al momento al enfocar: con un clic se enfoca y se abre la película en el mismo cuadro)
    SideEffect { recuerdo.mostrada = mostrada; recuerdo.foco = foco }
    Box(Modifier.fillMaxSize().background(RoadColors.Ink)) {
        val s = estado
        val pack = s?.pack(mostrada)
        if (s == null || pack == null) {
            if (s != null) LaunchedEffect(Unit) { c.estado.volver() }
        } else {
            val ruta = s.ruta(pack)
            val paradas = remember(s, pack, ruta) { s.paradas(pack, ruta) }
            val pestanas = remember(s.packs, s.elecciones, s.visto) { s.portadas().map { it.pack } }
            // hasta que te muevas: en la parada de la película desde la que se abrió (en la ruta que se vea)
            val enLaPelicula = remember(paradas, aqui) { paradas.indexOfFirst { it.node.esDe(aqui) }.takeIf { it >= 0 }?.let { RoadFocus.Stop(it).encode() } }
            val enfocada = foco ?: enLaPelicula
            RoadStage {
                MapaSaga(
                    c, pack, ruta, paradas, pestanas, enfocada, aqui, alEnfocar = { foco = it; recuerdo.foco = it }, alCambiarSaga = { mostrada = it; foco = null; recuerdo.mostrada = it; recuerdo.foco = null },
                    alAbrir = { st -> c.estado.abrirFicha(tituloDe(st.node), st.season, st.episode) },
                    alSeguir = { st ->
                        val t = tituloDe(st.node)
                        val ep = if (st.node.tv && st.season != null && st.episode != null) EpisodioCine(st.videoId, st.season, st.episode, "") else null
                        c.reproducir(PedidoReproduccion(t, ep))
                    },
                )
            }
        }
        PistasCine(listOf(Pista("A", "Abrir"), Pista("LB", "/ RB Otra saga"), Pista("LT", "/ RT Otra ruta"), Pista("B", "Atrás")))
    }
}

@Composable
private fun MapaSaga(
    c: ContextoCine, pack: FranchisePack, route: FranchiseRoute, stops: List<FranchiseStop>, tabs: List<FranchisePack>, focusCode: String?, aqui: Set<String>,
    alEnfocar: (String) -> Unit, alCambiarSaga: (String) -> Unit, alAbrir: (FranchiseStop) -> Unit, alSeguir: (FranchiseStop) -> Unit,
) {
    val accent = Color(pack.accent)
    val next = remember(stops) { FranchiseProgress.nextUp(stops) }
    val page = remember(stops, pack) { RoadPage(Road.chapters(stops, "La saga", pack.finale), pack.finale, false) }
    val nav = RoadNavigator(
        hasContinue = next != null, packs = tabs.map { it.id }, routes = pack.routes.map { it.id }, pack = pack.id, route = route.id, stopCount = stops.size,
    )
    val focus = focusCode?.let { nav.valid(RoadFocus.decode(it)) } ?: nav.first()

    val scope = rememberCoroutineScope()
    val scroll = remember(pack.id) { Animatable(page.scrollFor(focus)) }
    fun glide(to: Float) = scope.launch { scroll.animateTo(to.coerceIn(0f, page.maxScroll), tween(420, easing = roadEase)) }
    LaunchedEffect(focus, page) { scroll.animateTo(page.scrollFor(focus), tween(420, easing = roadEase)) }

    fun ok(f: RoadFocus = focus) {
        when (f) {
            RoadFocus.Continue -> next?.let(alSeguir)
            RoadFocus.Details -> stops.lastOrNull()?.let { alAbrir(next ?: it) }
            is RoadFocus.Pack -> if (f.id != pack.id) { alEnfocar(f.encode()); alCambiarSaga(f.id) }
            is RoadFocus.Route -> if (f.id != route.id) { alEnfocar(f.encode()); CatalogoFranquicias.elegirRuta(pack.id, f.id) }
            is RoadFocus.Stop -> stops.getOrNull(f.index)?.let(alAbrir)
        }
    }
    fun flecha(dx: Int, dy: Int): Boolean {
        when (val m = nav.move(focus, dx, dy)) {
            is RoadNavigator.Move.To -> { alEnfocar(m.focus.encode()); SonidosNavegacion.mover() }
            RoadNavigator.Move.End -> glide(page.maxScroll)
            RoadNavigator.Move.Stay -> Unit
        }
        return true
    }
    /**
     * Clic izquierdo: elige al momento, como A (y deja el enfoque ahí, para volver a esa parada con B). Con el dedo, como en
     * las demás filas de Cine: lo que no estaba enfocado se enfoca y lo enfocado se elige.
     */
    fun tocar(f: RoadFocus) {
        val dedo = Toque.reciente()
        when {
            !dedo -> { if (f != focus) alEnfocar(f.encode()); SonidosNavegacion.elegir(); ok(f) }
            f == focus -> { SonidosNavegacion.elegir(); ok(f) }
            else -> { alEnfocar(f.encode()); SonidosNavegacion.mover() }
        }
    }

    ManejarEntrada { e ->
        if (!e.baja) return@ManejarEntrada false
        when (e.boton) {
            Boton.Arriba -> flecha(0, -1)
            Boton.Abajo -> flecha(0, 1)
            Boton.Izquierda -> flecha(-1, 0)
            Boton.Derecha -> flecha(1, 0)
            Boton.A -> { if (e.tipo == TipoEvento.Pulsar) { SonidosNavegacion.elegir(); ok() }; true }
            Boton.LB, Boton.RB -> {
                if (e.tipo == TipoEvento.Pulsar) tabs.getOrNull(tabs.indexOfFirst { it.id == pack.id } + if (e.boton == Boton.LB) -1 else 1)?.let {
                    SonidosNavegacion.mover(); alEnfocar(RoadFocus.Pack(it.id).encode()); alCambiarSaga(it.id)
                }
                true
            }
            Boton.LT, Boton.RT -> {
                if (e.tipo == TipoEvento.Pulsar) pack.routes.getOrNull(pack.routes.indexOfFirst { it.id == route.id } + if (e.boton == Boton.LT) -1 else 1)?.let {
                    SonidosNavegacion.mover(); CatalogoFranquicias.elegirRuta(pack.id, it.id)
                }
                true
            }
            else -> false
        }
    }

    // se vuelve a dibujar a saltos y no en cada cuadro de la corrida
    // atado a la corrida de esta saga: al cambiar de saga hay otra (con la de antes, lo de abajo no se dibujaba)
    val band by remember(scroll) { derivedStateOf { (scroll.value / 200f).toInt() * 200f } }
    fun visible(y: Float, h: Float) = y < band + PAGE_H + 500f && y + h > band - 300f
    val unidad = LocalDensity.current.density
    val tope by androidx.compose.runtime.rememberUpdatedState(page.maxScroll)
    val arrastre = remember(scroll, unidad) {
        Arrastre(Orientation.Vertical).apply {
            alEmpezar = { scope.launch { scroll.stop() } }
            alMover = { px -> scope.launch { scroll.snapTo((scroll.value - px / unidad).coerceIn(0f, tope)) } }
            alSoltar = { v -> scope.launch { scroll.animateTo((scroll.value - v / unidad * 0.3f).coerceIn(0f, tope), tween(600, easing = roadEase)) } }
        }
    }

    Box(
        Modifier.fillMaxSize().clipToBounds()
            .ruedaCine { b -> when (b) { Boton.Arriba -> flecha(0, -1); Boton.Abajo -> flecha(0, 1); Boton.Izquierda -> flecha(-1, 0); Boton.Derecha -> flecha(1, 0); else -> Unit } }
            .arrastrable(arrastre),
    ) {
        RoadPlane(Modifier.fillMaxSize(), desplazamiento = { scroll.value }) {
            if (visible(0f, RoadPage.HERO_H)) Hero(pack, route, stops, next, focus, accent, ::tocar)
            if (visible(page.packsY, 200f)) {
                PackTabs(tabs, pack, focus, ::tocar)
                RouteTabs(pack, route, focus, accent, ::tocar)
            }
            page.chapters.forEachIndexed { ci, chapter ->
                if (visible(page.cardY[ci], RoadPage.cardHeight(chapter))) key(route.id, "card", ci) {
                    if (chapter.finale != null) Finale(chapter.finale, page.cardY[ci], out = true)
                    else ChapterCard(c, ci, chapter, page.cardY[ci], accent)
                }
                val more = page.continues(ci)
                val top = page.roadY[ci]
                if (visible(top, Road.height(chapter.stops.size, more))) {
                    key(route.id, "road", ci) { RoadPiece(chapter, top, more, accent, band - top) }
                    chapter.stops.forEachIndexed { i, stop ->
                        val at = chapter.offset + i
                        val x = Road.LEFT + Road.x(at)
                        val y = top + Road.y(i)
                        if (visible(y - 160f, 320f)) key(pack.id, route.id, at) {
                            StopLabel(stop, x, y, isNext = stop === next, accent = accent) { tocar(RoadFocus.Stop(at)) }
                            StopTile(stop, x, y, at, isNext = stop === next, focused = focus == RoadFocus.Stop(at), accent = accent, esta = stop.node.esDe(aqui)) { tocar(RoadFocus.Stop(at)) }
                        }
                    }
                }
            }
            page.ending?.let { if (visible(page.finaleY, RoadPage.finaleHeight(it))) Finale(it, page.finaleY) }
        }
    }
}

private fun Modifier.alTocar(f: () -> Unit): Modifier = this.then(
    Modifier.clickable(MutableInteractionSource(), indication = null) { f() },
)

// ───────────── palabras ─────────────

private fun statusText(s: StopStatus): String? = when (s) {
    StopStatus.WATCHED -> "Visto"
    StopStatus.IN_PROGRESS -> "Viendo"
    StopStatus.NOT_STARTED -> null
}

private fun partText(n: FranchiseNode): String? = n.partLabel ?: if (n.tv) "Serie" else null

/** Nada para lo que no has empezado. */
private fun progressText(s: FranchiseStop): String? =
    if (s.status == StopStatus.IN_PROGRESS && s.totalEpisodes != null && s.watchedEpisodes > 0) "${s.watchedEpisodes} de ${s.totalEpisodes} vistos"
    else statusText(s.status)

private fun continueText(next: FranchiseStop?): String = next?.episodeLabel?.let { "Continuar ruta · $it" } ?: "Continuar ruta"

/** Aún no llegas: ni vista, ni empezada, ni la que sigue. Se ve con candado, pero se abre igual. */
private fun FranchiseStop.isLocked(isNext: Boolean) = status == StopStatus.NOT_STARTED && !isNext

private fun day(ms: Long): String = SimpleDateFormat("d 'de' MMMM 'de' yyyy", Locale("es", "MX")).format(Date(ms))

// ───────────── arriba ─────────────

@Composable
private fun Hero(pack: FranchisePack, route: FranchiseRoute, stops: List<FranchiseStop>, next: FranchiseStop?, focus: RoadFocus, accent: Color, tocar: (RoadFocus) -> Unit) {
    val at = next ?: stops.last()
    val n = at.node
    Box(Modifier.at(0f, 0f).size(PAGE_W.u, RoadPage.HERO_H.u).background(RoadColors.Ink2)) {
        RoadImage(artOf(n, "background"), Modifier.fillMaxSize(), alignment = BiasAlignment(0f, -.5f), fallback = pack.fondo)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Transparent, .45f to Color.Transparent, .74f to RoadColors.Ink.copy(alpha = .6f), 1f to RoadColors.Ink)))
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to RoadColors.Ink.copy(alpha = .95f), .38f to RoadColors.Ink.copy(alpha = .72f), .75f to RoadColors.Ink.copy(alpha = .1f))))
        Column(Modifier.fillMaxSize().padding(start = 58.u, end = 58.u, bottom = 24.u), verticalArrangement = Arrangement.Bottom) {
            Row {
                DisplayText(pack.name, 18, color = RoadColors.Muted, spacing = .18f)
                DisplayText("  /  ", 18, color = accent)
                DisplayText(enEspanol(route.name), 18, color = RoadColors.Muted, spacing = .18f)
            }
            Spacer(Modifier.height(14.u))
            val fill = if (next == null) RoadColors.Text else accent
            DisplayText(
                when { next == null -> "Completa"; next.status == StopStatus.IN_PROGRESS -> "Continúa"; else -> "A continuación" },
                18, Modifier.background(fill).padding(10.u, 4.u, 10.u, 3.u), RoadColors.on(fill), .16f,
            )
            Spacer(Modifier.height(14.u))
            var noLogo by remember(n.key) { mutableStateOf(n.imdb == null) }
            if (noLogo) {
                val long = n.title.length > 16
                DisplayText(n.title, if (long) 68 else 100, Modifier.width(720.u), line = if (long) .95f else .9f, maxLines = 2)
            } else RoadImage(artOf(n, "logo"), Modifier.size(540.u, 160.u), scale = ContentScale.Fit, alignment = Alignment.BottomStart, onMissing = { noLogo = true })
            Spacer(Modifier.height(14.u))
            DisplayText(listOfNotNull(n.year.toString(), n.group.ifBlank { null }, partText(n)).joinToString(" · "), 21, color = RoadColors.Soft, spacing = .1f)
            if (at.status == StopStatus.IN_PROGRESS && at.totalEpisodes != null) {
                Spacer(Modifier.height(12.u))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.u)) {
                    Box(Modifier.size(180.u, 5.u).background(Color.White.copy(alpha = .2f))) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(at.fraction.coerceIn(0f, 1f)).background(accent))
                    }
                    BodyText("${at.watchedEpisodes} de ${at.totalEpisodes} episodios", 17, color = RoadColors.Soft)
                }
            }
            Spacer(Modifier.height(18.u))
            Row(horizontalArrangement = Arrangement.spacedBy(16.u)) {
                if (next != null) RoadButton(continueText(next), focus == RoadFocus.Continue, Modifier.alTocar { tocar(RoadFocus.Continue) }, fill = accent, playIcon = true)
                RoadButton("Detalles", focus == RoadFocus.Details, Modifier.alTocar { tocar(RoadFocus.Details) })
            }
            Spacer(Modifier.height(30.u))
            RouteProgress(stops, next, accent)
        }
    }
}

@Composable
private fun RouteProgress(stops: List<FranchiseStop>, next: FranchiseStop?, accent: Color) {
    val done = stops.count { it.isWatched }
    val cast = stops.sumOf { it.node.introduces.size }
    val met = stops.filter { it.isWatched }.sumOf { it.node.introduces.size }
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(28.u)) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(14.u)) {
                DisplayText("${(100f * done / stops.size.coerceAtLeast(1)).roundToInt()}%", 48, line = .9f)
                BodyText("$done de ${stops.size} vistos", 17, color = RoadColors.Soft)
            }
            Spacer(Modifier.height(10.u))
            Box(Modifier.fillMaxWidth().height(13.u).drawBehind {
                val gap = 3.u.toPx()
                val w = (size.width - gap * (stops.size - 1)) / stops.size
                val r = CornerRadius(2.u.toPx())
                stops.forEachIndexed { i, s ->
                    val x = i * (w + gap)
                    val box = Size(w, size.height)
                    when (s.status) {
                        StopStatus.WATCHED -> drawRoundRect(RoadColors.Text, Offset(x, 0f), box, r)
                        StopStatus.IN_PROGRESS -> {
                            drawRoundRect(Color.White.copy(alpha = .32f), Offset(x, 0f), box, r)
                            drawRoundRect(accent, Offset(x, 0f), Size(w * s.fraction.coerceIn(.2f, .9f), size.height), r)
                        }
                        else -> drawRoundRect(Color.White.copy(alpha = .16f), Offset(x, 0f), box, r)
                    }
                    if (s === next) {
                        val o = 3.u.toPx()
                        drawRoundRect(accent, Offset(x - o, -o), Size(w + 2 * o, size.height + 2 * o), r, style = Stroke(2.u.toPx()))
                    }
                }
            })
        }
        if (cast > 0) Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.u)) {
            DisplayText("$met", 34, line = .9f)
            DisplayText("de $cast personajes conocidos", 21, color = RoadColors.Muted, spacing = .08f)
        }
    }
}

/** Mantiene a la vista la pestaña enfocada de una fila. */
@Composable
private fun FollowTab(scroll: ScrollState, x: Float?) {
    val lead = with(LocalDensity.current) { 400.u.toPx() }
    LaunchedEffect(x) { if (x != null) scroll.animateScrollTo((x - lead).roundToInt().coerceAtLeast(0), tween(300, easing = roadEase)) }
}

@Composable
private fun PackTabs(tabs: List<FranchisePack>, pack: FranchisePack, focus: RoadFocus, tocar: (RoadFocus) -> Unit) {
    val scroll = rememberScrollState()
    var x by remember { mutableStateOf<Float?>(null) }
    val target = (focus as? RoadFocus.Pack)?.id ?: pack.id
    FollowTab(scroll, x)
    Row(
        Modifier.at(Road.LEFT - 10f, RoadPage.HERO_H + 12f).width((Road.WIDTH + 20f).u).horizontalScroll(scroll).padding(10.u),
        horizontalArrangement = Arrangement.spacedBy(12.u),
    ) {
        tabs.forEach { p ->
            val active = p.id == pack.id
            val col = Color(p.accent)
            val shape = RoundedCornerShape(50)
            Row(
                Modifier.height(40.u).then(if (p.id == target) Modifier.onPlaced { x = it.positionInParent().x } else Modifier)
                    .focusRing(focus == RoadFocus.Pack(p.id), 20f)
                    .background(if (active) col.copy(alpha = .14f) else Color.Transparent, shape)
                    .border(1.u, if (active) col else RoadColors.LineStrong, shape).alTocar { tocar(RoadFocus.Pack(p.id)) }.padding(start = 12.u, end = 17.u),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.u),
            ) {
                Emblem(p.emblem, 22f, SolidColor(if (active) col else RoadColors.Muted))
                DisplayText(p.shortName, 19, color = if (active) RoadColors.Text else RoadColors.Muted, spacing = .06f)
            }
        }
    }
}

@Composable
private fun RouteTabs(pack: FranchisePack, route: FranchiseRoute, focus: RoadFocus, accent: Color, tocar: (RoadFocus) -> Unit) {
    val scroll = rememberScrollState()
    var x by remember { mutableStateOf<Float?>(null) }
    val target = (focus as? RoadFocus.Route)?.id ?: route.id
    FollowTab(scroll, x)
    val y = RoadPage.HERO_H + 22f + 56f
    Box(Modifier.at(Road.LEFT, y + 55f).size(Road.WIDTH.u, 1.u).background(RoadColors.Line))
    Row(
        Modifier.at(Road.LEFT - 8f, y - 8f).width((Road.WIDTH + 16f).u).horizontalScroll(scroll).padding(8.u),
        horizontalArrangement = Arrangement.spacedBy(14.u),
    ) {
        pack.routes.forEach { r ->
            val active = r.id == route.id
            val on = focus == RoadFocus.Route(r.id)
            Row(
                Modifier.height(56.u).then(if (r.id == target) Modifier.onPlaced { x = it.positionInParent().x } else Modifier)
                    .focusRing(on, 4f, gap = 0f)
                    .drawBehind { if (active) drawRect(accent, Offset(0f, size.height - 3.u.toPx()), Size(size.width, 3.u.toPx())) }
                    .alTocar { tocar(RoadFocus.Route(r.id)) }.padding(horizontal = 12.u),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.u),
            ) {
                DisplayText(enEspanol(r.name), 26, color = if (active || on) RoadColors.Text else RoadColors.Muted, spacing = .06f)
                BodyText("${remember(pack, r) { pack.nodesOf(r).size }}", 15, bold = true)
            }
        }
    }
}

// ───────────── capítulos ─────────────

@Composable
private fun ChapterCard(c: ContextoCine, index: Int, ch: RoadChapter, y: Float, accent: Color) {
    val shape = RoundedCornerShape(6.u)
    val scene = ch.stops.last().node
    val dots = rememberDots(Color.White.copy(alpha = .16f), 7f, 1.1f)
    Box(
        Modifier.at(Road.LEFT, y).size(Road.WIDTH.u, RoadPage.cardHeight(ch).u).clip(shape)
            .background(Brush.linearGradient(listOf(RoadColors.Ink3, RoadColors.Ink))).background(dots),
    ) {
        RoadImage(artOf(scene, "background"), Modifier.fillMaxSize(), alignment = BiasAlignment(0f, -.4f))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(.4f to Color.Transparent, 1f to RoadColors.Ink.copy(alpha = .92f))))
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to RoadColors.Ink.copy(alpha = .94f), .45f to RoadColors.Ink.copy(alpha = .7f), 1f to RoadColors.Ink.copy(alpha = .35f))))
        Box(Modifier.fillMaxSize().border(1.u, RoadColors.Line, shape))
        Column(Modifier.fillMaxSize().padding(start = 40.u, end = 40.u, top = 48.u)) {
            DisplayText("Capítulo %02d".format(Locale.US, index + 1), 18, color = accent, spacing = .24f)
            Spacer(Modifier.height(6.u))
            Box(Modifier.height(100.u), contentAlignment = Alignment.CenterStart) {
                val n = ch.title.length
                // puede ser más alto que su caja: si se le ajusta, las letras pierden los pies
                DisplayText(ch.title, if (n > 34) 56 else if (n > 20) 84 else 112, Modifier.wrapContentHeight(unbounded = true), line = 1f)
            }
            Spacer(Modifier.height(12.u))
            val years = ch.stops.map { it.node.year }
            val lo = years.min()
            val hi = years.max()
            Facts(listOf(if (lo == hi) "$lo" else "$lo – $hi", titulos(ch.stops.size), "${ch.stops.count { it.isWatched }} vistos"), accent)
            if (ch.cast.isNotEmpty()) {
                LaunchedEffect(ch.stops.first().node.key) { CatalogoFranquicias.pedirCaras(c.motor, ch.cast.map { it.second.node }.distinct()) }
                Spacer(Modifier.height(24.u))
                DisplayText("Presenta", 17, color = RoadColors.Muted, spacing = .22f)
                Spacer(Modifier.height(15.u))
                Row(horizontalArrangement = Arrangement.spacedBy(14.u)) {
                    ch.cast.forEach { (who, stop) ->
                        val path = who.image?.let { tmdbImage(it, "w185") } ?: CatalogoFranquicias.caras[CatalogoFranquicias.claveCara(who.actor)]?.ifEmpty { null }
                        Face(who, stop, path, accent)
                    }
                }
            }
        }
    }
}

@Composable
private fun Facts(facts: List<String>, accent: Color) = Row(verticalAlignment = Alignment.CenterVertically) {
    facts.forEachIndexed { i, f ->
        if (i > 0) Box(Modifier.padding(horizontal = 12.u).size(6.u).background(accent))
        DisplayText(f, 20, color = RoadColors.Soft, spacing = .1f)
    }
}

@Composable
private fun Face(who: FranchiseCharacter, stop: FranchiseStop, url: String?, accent: Color) {
    val met = stop.isWatched
    Column(Modifier.width(104.u), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(82.u).drawBehind {
                val w = (if (met) 3 else 2).u.toPx()
                drawCircle(if (met) accent else Color.White.copy(alpha = .14f), size.width / 2 + w / 2, style = Stroke(w))
            }.clip(CircleShape).background(RoadColors.Ink3),
            contentAlignment = Alignment.Center,
        ) {
            DisplayText(who.name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1) }, 26, color = Color(0xFF7B7B76))
            if (url != null) RoadImage(url, Modifier.fillMaxSize(), grey = !met, alignment = BiasAlignment(0f, -.6f))
        }
        Spacer(Modifier.height(9.u))
        DisplayText(who.name, 18, color = if (met) RoadColors.Text else RoadColors.Muted, spacing = .04f, line = 1f, align = TextAlign.Center, maxLines = 2)
        Spacer(Modifier.height(4.u))
        BodyText(stop.node.title, 14, align = TextAlign.Center)
    }
}

// ───────────── el camino ─────────────

/** El tramo de camino de un capítulo. Solo se dibujan las curvas cerca de la pantalla. */
@Composable
private fun RoadPiece(ch: RoadChapter, y: Float, more: Boolean, accent: Color, from: Float) {
    val unit = with(LocalDensity.current) { 1.u.toPx() }
    val count = ch.stops.size
    val segments = remember(ch.offset, count, more) { Road.segments(Road.points(ch.offset, count, more)) }
    val paths = remember(segments, unit) {
        segments.map { s ->
            Path().apply {
                moveTo(s.from.x * unit, s.from.y * unit)
                cubicTo(s.c1.x * unit, s.c1.y * unit, s.c2.x * unit, s.c2.y * unit, s.to.x * unit, s.to.y * unit)
            }
        }
    }
    val lit = Road.lit(ch.stops, segments.size)
    Box(Modifier.at(Road.LEFT, y).size(Road.WIDTH.u, Road.height(count, more).u).drawBehind {
        val near = segments.indices.filter { segments[it].to.y > from - 400f && segments[it].from.y < from + PAGE_H + 600f }
        fun stroke(color: Color, width: Float, effect: PathEffect? = null, cap: StrokeCap = StrokeCap.Round, until: Int = segments.size) {
            val st = Stroke(width * unit, cap = cap, pathEffect = effect)
            near.forEach { if (it < until) drawPath(paths[it], color, style = st) }
        }
        stroke(Color.Black, 40f)
        stroke(Color(0xFF1D1D20), 31f)
        stroke(Color.White.copy(alpha = .35f), 3f, PathEffect.dashPathEffect(floatArrayOf(14f * unit, 16f * unit)), StrokeCap.Butt)
        if (lit > 0) stroke(accent, 7f, until = lit)
    })
}

@Composable
private fun StopLabel(stop: FranchiseStop, x: Float, y: Float, isNext: Boolean, accent: Color, alTocar: () -> Unit = {}) {
    // el nombre va del lado con más lugar, hacia el centro de la página
    val left = x > PAGE_W / 2
    val edge = Road.TILE_W / 2 + 38f
    val room = (if (left) x - Road.LEFT else Road.LEFT + Road.WIDTH - x) - edge
    val bright = isNext || stop.status == StopStatus.IN_PROGRESS
    val locked = stop.isLocked(isNext)
    Box(
        Modifier.at(if (left) x - edge - room else x + edge, y - Road.TILE_H / 2).size(room.u, Road.TILE_H.u),
        contentAlignment = if (left) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        val align = if (left) TextAlign.End else TextAlign.Start
        Column(Modifier.alTocar(alTocar), horizontalAlignment = if (left) Alignment.End else Alignment.Start, verticalArrangement = Arrangement.spacedBy(3.u)) {
            DisplayText(stop.node.title, 29, color = if (locked) Color(0xFF8A8A86) else RoadColors.Text, spacing = .01f, line = 1.04f, align = align, maxLines = 3)
            DisplayText(
                listOfNotNull(stop.node.year.toString(), partText(stop.node), progressText(stop)).joinToString(" · "),
                18, color = if (bright) accent else RoadColors.Muted, spacing = .1f, line = 1.25f, align = align, maxLines = 3,
            )
        }
    }
}

@Composable
private fun StopTile(stop: FranchiseStop, x: Float, y: Float, index: Int, isNext: Boolean, focused: Boolean, accent: Color, esta: Boolean = false, alTocar: () -> Unit) {
    val n = stop.node
    val locked = stop.isLocked(isNext)
    val shape = RoundedCornerShape(6.u)
    val grow by animateFloatAsState((if (focused) 1.12f else 1f) * (if (isNext) 1.08f else 1f), tween(280, easing = roadEase), label = "parada")
    Box(
        Modifier.at(x - Road.TILE_W / 2, y - Road.TILE_H / 2, if (focused) 2f else 1f).size(Road.TILE_W.u, Road.TILE_H.u)
            .graphicsLayer { scaleX = grow; scaleY = grow; rotationZ = if (index % 2 == 0) -2.5f else 2.5f }
            .drawBehind {
                // una sombra suave sobre el camino, sin desenfoque que pagar
                for (i in 3 downTo 1) {
                    val o = (i * 5).u.toPx()
                    drawRoundRect(Color.Black.copy(alpha = .2f), Offset(-o, -o + 10.u.toPx()), Size(size.width + 2 * o, size.height + 2 * o), CornerRadius(o + 6.u.toPx()))
                }
            }
            .focusRing(focused, 6f, gap = 6f)
            .alTocar(alTocar),
    ) {
        Box(Modifier.fillMaxSize().clip(shape).background(Color(0xFF141416))) {
            RoadImage(artOf(n, "poster"), Modifier.fillMaxSize(), grey = locked, fallback = n.poster)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(.6f to Color.Transparent, 1f to Color.Black.copy(alpha = .6f))))
            if (n.episodeFrom != null) n.partLabel?.let { EpisodeChip(it, n.isCrossover) }
            if (stop.status == StopStatus.IN_PROGRESS) Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(6.u).background(Color.Black)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(stop.fraction.coerceIn(.04f, 1f)).background(accent))
            }
        }
        Box(Modifier.fillMaxSize().drawBehind {
            val (color, w) = when {
                esta -> Color.White to 4.5f
                stop.isWatched -> Color.White to 3.5f
                isNext || stop.status == StopStatus.IN_PROGRESS -> accent to 4f
                else -> Color.White.copy(alpha = .4f) to 1.7f
            }
            drawRoundRect(color, cornerRadius = CornerRadius(6.u.toPx()), style = Stroke(w.u.toPx(), pathEffect = if (locked) PathEffect.dashPathEffect(floatArrayOf(6.u.toPx(), 5.u.toPx())) else null))
        })
        if (locked) Lock()
        if (stop.isWatched) Box(
            Modifier.align(Alignment.TopEnd).offset(14.u, (-14).u).size(32.u).background(Color.White, CircleShape).border(2.5f.u, Color.Black, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Tick(17f, Color.Black, 3.4f) }
        if (isNext) Box(Modifier.align(Alignment.TopStart).offset(0.u, (-25).u).size(Road.TILE_W.u, 25.u).background(accent), contentAlignment = Alignment.Center) {
            DisplayText(if (stop.status == StopStatus.IN_PROGRESS) "Continúa" else "A continuación", 17, color = RoadColors.on(accent), spacing = .16f)
        }
        // la película desde cuya ficha se abrió el mapa: una cinta blanca debajo, con una flecha que apunta a la portada
        if (esta) Column(Modifier.align(Alignment.BottomCenter).offset(0.u, 40.u), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(16.u, 8.u).drawBehind {
                drawPath(Path().apply { moveTo(size.width / 2, 0f); lineTo(size.width, size.height); lineTo(0f, size.height); close() }, Color.White)
            })
            Box(Modifier.size(Road.TILE_W.u, 30.u).background(Color.White, RoundedCornerShape(4.u)), contentAlignment = Alignment.Center) {
                DisplayText("Esta película", 18, color = RoadColors.Ink, spacing = .12f)
            }
        }
    }
}

@Composable
private fun BoxScope.EpisodeChip(label: String, crossover: Boolean) {
    val ink = if (crossover) RoadColors.Ink else Color.White
    Column(
        Modifier.align(Alignment.BottomStart).fillMaxWidth().height((if (crossover) 52 else 32).u).background(if (crossover) Color.White else RoadColors.Ink.copy(alpha = .9f)),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (crossover) DisplayText("Crossover", 20, color = ink, spacing = .06f)
        DisplayText(label, 20, color = ink, spacing = .06f)
    }
}

@Composable
private fun BoxScope.Lock() = Box(
    Modifier.align(Alignment.Center).size(50.u).background(RoadColors.Ink.copy(alpha = .8f), CircleShape).border(1.5f.u, Color.White.copy(alpha = .35f), CircleShape).drawBehind {
        val k = 1.u.toPx()
        val s = Stroke(2.6f * k, cap = StrokeCap.Round)
        val c = center
        drawRoundRect(Color.White, c + Offset(-9 * k, -2 * k), Size(18 * k, 14 * k), CornerRadius(2.5f * k), style = s)
        drawPath(Path().apply {
            moveTo(c.x - 5.5f * k, c.y - 2 * k)
            lineTo(c.x - 5.5f * k, c.y - 7 * k)
            cubicTo(c.x - 5.5f * k, c.y - 14.5f * k, c.x + 5.5f * k, c.y - 14.5f * k, c.x + 5.5f * k, c.y - 7 * k)
            lineTo(c.x + 5.5f * k, c.y - 2 * k)
        }, Color.White, style = s)
    },
)

// ───────────── donde termina el camino ─────────────

@Composable
private fun Finale(f: FranchiseFinale, y: Float, out: Boolean = false) {
    val shape = RoundedCornerShape(6.u)
    val dark = Color(0xFF07130D)
    val dots = rememberDots(Color.White.copy(alpha = .16f), 7f, 1.1f)
    val date = remember(f.releaseDate) { runCatching { SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(f.releaseDate) }.getOrNull() }
    Box(Modifier.at(Road.LEFT, y).size(Road.WIDTH.u, RoadPage.finaleHeight(f).u).clip(shape).background(dark)) {
        f.backdrop?.let { RoadImage(tmdbImage(it, "w1280"), Modifier.fillMaxSize().graphicsLayer { alpha = .78f }, alignment = Alignment.TopCenter) }
        Box(Modifier.fillMaxSize().background(dots).background(Brush.verticalGradient(0f to dark.copy(alpha = .1f), .45f to dark.copy(alpha = .35f), 1f to dark.copy(alpha = .9f))))
        Box(Modifier.fillMaxSize().border(1.u, RoadColors.Doom.copy(alpha = .3f), shape))
        Column(Modifier.fillMaxSize().padding(start = 18.u, end = 18.u, top = RoadPage.finaleTop(f).u), horizontalAlignment = Alignment.CenterHorizontally) {
            DisplayText(if (out) "Ya se estrenó" else "Aquí termina el camino… por ahora", 18, color = RoadColors.Doom, spacing = .26f)
            Spacer(Modifier.height(8.u))
            val long = f.title.length > 24
            DisplayText(f.title, if (long) 80 else 124, line = .9f, align = TextAlign.Center, maxLines = if (long) 2 else 1)
            Spacer(Modifier.height(14.u))
            if (date != null) {
                val days = daysUntil(date)
                val cuando = (if (f.streaming) "En streaming el " else "En cines el ") + day(date.time)
                DisplayText(if (days > 0) (if (days == 1) "Falta 1 día" else "Faltan $days días") + " · " + cuando else cuando, 22, color = Color(0xFFC4C4C0), spacing = .1f)
            }
            f.character?.let { who ->
                who.image?.let {
                    Spacer(Modifier.height(24.u))
                    Box(Modifier.size(148.u).clip(CircleShape).border(3.u, RoadColors.Doom.copy(alpha = .6f), CircleShape)) {
                        RoadImage(tmdbImage(it, "w300"), Modifier.fillMaxSize(), alignment = BiasAlignment(0f, -.4f))
                    }
                }
                Spacer(Modifier.height(10.u))
                DisplayText(who.name, 30, color = RoadColors.Doom)
                BodyText(who.actor, 15)
            }
        }
    }
}

private fun daysUntil(date: Date): Int {
    val today = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    return ((date.time - today) / 86_400_000.0).roundToInt()
}
