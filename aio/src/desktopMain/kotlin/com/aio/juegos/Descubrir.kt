package com.aio.juegos

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import com.aio.cine.EnfoqueFilas
import com.aio.cine.FilaFoco
import com.aio.cine.LocalAnchoCine
import com.aio.cine.ManejarFilas
import com.aio.cine.MovimientoCine
import com.aio.cine.PonerFilas
import com.aio.cine.TiraCine
import com.aio.cine.controlRaton
import com.aio.cine.marcoCine
import com.aio.cine.ruedaCine
import com.aio.cine.tv
import com.aio.cine.tvsp
import com.aio.entrada.Boton
import com.aio.entrada.TipoEvento
import com.aio.shell.BarraBotones
import com.aio.shell.GlifoBoton
import com.aio.shell.Pista
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.ImagenMiniatura
import com.aio.ui.ImagenPortadaEscalada
import com.aio.ui.SonidosNavegacion
import com.aio.ui.Texto
import com.aio.ui.texto
import com.aio.ui.titulo
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/*
 * Descubrir (diseño Q): el juego destacado arriba y, debajo, las filas de portadas de tus fuentes. Se maneja como Cine: lo
 * enfocado se queda a la izquierda y es la fila la que se corre; al quedarse en una portada pasa de vertical a horizontal y ahí
 * corre su tráiler con sonido. Al final, «Ver más» (diseño R).
 */

/** Las filas del enfoque que no son de juegos. */
internal const val FilaCategorias = "categorias"
internal const val FilaDestacado = "destacado"
internal const val FilaVerMas = "vermas"

/** Las portadas: 248 de alto; al abrirse, 16:9. */
internal object MedidasDescubrir {
    val Alto = 248.tv
    val Ancho = 165.tv
    val Abierta = 441.tv
    val Radio = 22.tv
    val AltoMeta = 30.tv
    /** Alto de una fila con su título. */
    val Fila = 44.tv + Alto + AltoMeta + 34.tv
    /** Dónde empieza la primera fila y dónde queda la enfocada al bajar (debajo de las categorías). */
    val PrimeraFila = 650.tv
    val FilaArriba = 128.tv
}

/** Lo que hacen los controles de Descubrir. */
class AccionesDescubrir(
    val alVer: (TarjetaDescubrir) -> Unit = {},
    val alVerDestacado: () -> Unit = {},
    /** Pasa al destacado anterior o siguiente. */
    val alMoverDestacado: (Int) -> Unit = {},
    /** X en el destacado: su mini tráiler (otra vez X lo quita). */
    val alTrailerDestacado: () -> Unit = {},
    /** X en una portada: el sonido de los tráileres. */
    val alSonido: () -> Unit = {},
    /** Baja a «Ver más»; true: a su caja de búsqueda. */
    val alVerMas: (Boolean) -> Unit = {},
    val alAtras: () -> Unit = {},
    val alCambiarPestana: (Int) -> Unit = {},
    /** Los juegos que se ven (y un margen): hay que pedir sus datos a Steam, y a nadie más. */
    val alPedirDatos: (List<String>) -> Unit = {},
)

/** La portada en la que te quedaste (se abre y corre su tráiler). null: ninguna. */
internal data class PortadaAbierta(val fila: String, val indice: Int, val id: String)

@Composable
internal fun PantallaDescubrir(
    estado: EstadoDescubrir,
    filas: List<FilaDescubrir>,
    destacado: DestacadoDescubrir?,
    acciones: AccionesDescubrir,
    activa: Boolean = true,
    trailers: TrailersDeJuegos? = null,
    /** El destacado que tiene su mini tráiler pedido. */
    trailerDestacado: Boolean = false,
    /** En lugar de las filas (sin fuentes, cargando…). */
    aviso: String? = null,
    totalJuegos: Int = 0,
    /** «Música en pausa…» mientras suena un tráiler. */
    pausado: String? = null,
    alAbrirPortada: (PortadaAbierta?) -> Unit = {},
) {
    val foco = estado.foco
    val categorias = CategoriaDescubrir.entries
    val lista = remember(filas, estado.categoria, destacado != null) {
        buildList {
            add(FilaFoco(FilaCategorias, categorias.size + 1, entrada = estado.categoria.ordinal, siempreEntrada = true))
            add(FilaFoco(FilaDestacado, if (destacado != null) 2 else 0))
            filas.forEach { add(FilaFoco(it.clave, it.juegos.size)) }
            add(FilaFoco(FilaVerMas, if (filas.isNotEmpty()) 1 else 0))
        }
    }
    PonerFilas(foco, lista, inicial = filas.firstOrNull()?.clave ?: FilaCategorias)
    fun enfocada(): TarjetaDescubrir? = filas.firstOrNull { it.clave == foco.fila }?.let { it.juegos.getOrNull(foco.indice(it.clave)) }
    fun elegir(fila: String, i: Int) {
        when (fila) {
            FilaCategorias -> categorias.getOrNull(i)?.let { estado.categoria = it } ?: acciones.alVerMas(true)
            FilaDestacado -> if (i == 0) acciones.alVerDestacado() else acciones.alTrailerDestacado()
            FilaVerMas -> acciones.alVerMas(false)
            else -> filas.firstOrNull { it.clave == fila }?.juegos?.getOrNull(i)?.let(acciones.alVer)
        }
    }
    ManejarFilas(foco, activa, ::elegir) { e ->
        if (e.tipo != TipoEvento.Pulsar) return@ManejarFilas false
        when (e.boton) {
            // en las orillas de los botones del destacado: el destacado de al lado
            Boton.Izquierda, Boton.Derecha -> if (foco.fila == FilaDestacado) { acciones.alMoverDestacado(if (e.boton == Boton.Izquierda) -1 else 1); SonidosNavegacion.mover(); true } else false
            Boton.LB, Boton.RB -> { estado.moverCategoria(if (e.boton == Boton.LB) -1 else 1); SonidosNavegacion.mover(); true }
            Boton.LT, Boton.RT -> { acciones.alCambiarPestana(if (e.boton == Boton.LT) -1 else 1); true }
            Boton.X -> { if (enfocada() != null) acciones.alSonido() else acciones.alTrailerDestacado(); SonidosNavegacion.elegir(); true }
            Boton.Y -> { acciones.alVerMas(true); true }
            // B: de una fila de abajo, a la primera; ahí, a donde estabas
            Boton.B -> { filas.firstOrNull()?.takeIf { p -> foco.fila != p.clave && (filas.any { it.clave == foco.fila } || foco.fila == FilaVerMas) }?.let { foco.enfocar(it.clave, foco.indice(it.clave)) } ?: acciones.alAtras(); true }
            else -> false
        }
    }
    // al volver de una página (o al pasar ahí de juego con LB y RB), el enfoque va a ese juego
    LaunchedEffect(estado.enfocarId, filas) {
        val id = estado.enfocarId ?: return@LaunchedEffect
        val f = filas.firstOrNull { it.clave == foco.fila && it.juegos.any { j -> j.id == id } } ?: filas.firstOrNull { it.juegos.any { j -> j.id == id } }
        if (f != null) foco.enfocar(f.clave, f.juegos.indexOfFirst { it.id == id })
        estado.enfocarId = null
    }
    val abierta = portadaAbierta(filas, foco, activa)
    val avisar by rememberUpdatedState(alAbrirPortada)
    LaunchedEffect(abierta) { avisar(abierta) }
    // los datos de Steam, solo de lo que se ve: la fila enfocada desde donde está y el principio de las de al lado
    val pedir by rememberUpdatedState(acciones.alPedirDatos)
    LaunchedEffect(filas, foco.fila, foco.fila?.let { foco.indice(it) }) {
        val n = filas.indexOfFirst { it.clave == foco.fila }.coerceAtLeast(0)
        pedir((n..n + 2).mapNotNull(filas::getOrNull).flatMap { f -> f.juegos.drop((foco.indice(f.clave) - 1).coerceAtLeast(0)).take(10) }.map { it.id }.distinct())
    }

    Column(Modifier.fillMaxSize().background(FondoDescubrir)) {
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().clipToBounds().ruedaCine { if (activa && foco.mover(it)) SonidosNavegacion.mover() }) {
            val n = filas.indexOfFirst { it.clave == foco.fila }
            // 0: arriba, con el destacado; al bajar de la primera fila, la enfocada queda debajo de las categorías
            val destino = when {
                foco.fila == FilaVerMas -> (MedidasDescubrir.PrimeraFila + MedidasDescubrir.Fila * filas.size + 150.tv - maxHeight).value.coerceAtLeast(0f)
                n <= 0 -> 0f
                else -> (MedidasDescubrir.PrimeraFila + MedidasDescubrir.Fila * n - MedidasDescubrir.FilaArriba).value
            }
            val corrida = remember { Animatable(destino) }
            LaunchedEffect(destino) { if (corrida.targetValue != destino) corrida.animateTo(destino, MovimientoCine.Vertical) }
            val d = LocalDensity.current.density
            androidx.compose.runtime.CompositionLocalProvider(LocalAnchoCine provides maxWidth) {
                Box(Modifier.fillMaxWidth().height(640.tv).graphicsLayer { translationY = -corrida.value * d; alpha = (1f - corrida.value / 420f).coerceIn(0f, 1f) }) {
                    Destacado(destacado, foco, trailers, trailerDestacado, ::elegir)
                }
                if (aviso != null) Texto(aviso, texto(22.tvsp, color = TextoTenue, interlineado = 32.tvsp), Modifier.padding(start = 72.tv, top = if (destacado == null) 220.tv else 660.tv).widthIn(max = 1100.tv))
                else FilasDePortadas(filas, foco, abierta, trailers, { corrida.value }, totalJuegos, ::elegir)
            }
            Encabezado(estado, foco, { (corrida.value / 200f).coerceIn(0f, 1f) }, ::elegir)
            pausado?.let { AvisoPausado(it, Modifier.align(Alignment.TopEnd).padding(top = 110.tv, end = 64.tv)) }
        }
        BarraBotones(
            pistasDescubrir(foco.fila, trailers), alto = AltoBarraDescubrir, linea = true, separacion = 40.tv,
            relleno = androidx.compose.foundation.layout.PaddingValues(horizontal = 64.tv),
        )
    }
}

private fun pistasDescubrir(fila: String?, t: TrailersDeJuegos?): List<Pista> {
    val enPortada = fila != null && fila !in setOf(FilaCategorias, FilaDestacado, FilaVerMas)
    return listOf(
        PistaMoverse,
        Pista("A", when (fila) { FilaCategorias -> "Elegir"; FilaVerMas -> "Ver más"; else -> "Ver juego" }),
        if (enPortada) Pista("X", if (t?.silenciado == true) "Activar sonido" else "Quitar sonido") else Pista("X", "Mini tráiler"),
        Pista("Y", "Buscar"), Pista("LB · RB", "Categoría"), Pista("LT · RT", "Pestañas"), Pista("B", "Atrás"),
    )
}

/** La portada enfocada, tras quedarse un momento en ella (al pasar rápido no se abre ninguna). */
@Composable
private fun portadaAbierta(filas: List<FilaDescubrir>, foco: EnfoqueFilas, activa: Boolean): PortadaAbierta? {
    val fila = foco.fila
    val i = fila?.let { foco.indice(it) } ?: 0
    val id = filas.firstOrNull { it.clave == fila }?.juegos?.getOrNull(i)?.id
    var abierta by remember { mutableStateOf<PortadaAbierta?>(null) }
    LaunchedEffect(fila, i, id, activa) {
        abierta = null
        if (!activa || id == null) return@LaunchedEffect
        delay(EsperaTrailerMs)
        abierta = PortadaAbierta(fila!!, i, id)
    }
    return abierta?.takeIf { it.id == id && it.fila == fila }
}

/** «Descubrir», las categorías y Buscar. Al bajar por las filas se queda, con fondo liso. */
@Composable
private fun BoxScope.Encabezado(estado: EstadoDescubrir, foco: EnfoqueFilas, solido: () -> Float, alElegir: (String, Int) -> Unit) {
    Row(
        Modifier.align(Alignment.TopStart).fillMaxWidth().height(116.tv).drawBehind { drawRect(FondoDescubrir.copy(alpha = solido())) }.padding(horizontal = 64.tv),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(28.tv),
    ) {
        Texto("Descubrir", titulo(36.tvsp), sinCorte = true)
        CategoriaDescubrir.entries.forEachIndexed { i, c ->
            PastillaCategoria(c.titulo, estado.categoria == c, foco.esta(FilaCategorias, i), Modifier.controlRaton(foco, FilaCategorias, i) { alElegir(FilaCategorias, i) })
        }
        Spacer(Modifier.weight(1f))
        val i = CategoriaDescubrir.entries.size
        Row(
            Modifier.controlRaton(foco, FilaCategorias, i) { alElegir(FilaCategorias, i) }.anilloFoco(foco.esta(FilaCategorias, i), 24.tv)
                .width(300.tv).height(48.tv).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)).padding(horizontal = 20.tv),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.tv),
        ) {
            Texto("Buscar", texto(19.tvsp), sinCorte = true)
            GlifoBoton("Y")
        }
    }
}

/** El destacado: su arte de lado a lado, título grande, de qué trata y sus dos botones. */
@Composable
private fun Destacado(d: DestacadoDescubrir?, foco: EnfoqueFilas, trailers: TrailersDeJuegos?, conTrailer: Boolean, alElegir: (String, Int) -> Unit) {
    Crossfade(d?.id, animationSpec = tween(500), label = "destacado") { id ->
        // el que se va conserva sus datos mientras se desvanece
        var ultimo by remember { mutableStateOf(d) }
        SideEffect { if (id == d?.id) ultimo = d }
        val x = if (id == d?.id) d else ultimo
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().height(600.tv).clipToBounds()) {
                if (x != null) {
                    Box(Modifier.fillMaxSize().arteDeColor(x.degradado.first().second))
                    x.fondo?.let { ImagenPortadaEscalada(it, LocalAnchoCine.current, 600.tv, Modifier.fillMaxSize()) }
                    if (conTrailer && x.id != null) CuadroTrailerJuego(trailers, x.id)
                }
                Box(
                    Modifier.fillMaxSize().drawBehind {
                        val f = FondoDescubrir
                        drawRect(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.55f)))
                        drawRect(Brush.horizontalGradient(0.08f to f.copy(alpha = 0.92f), 0.65f to f.copy(alpha = 0.2f), 1f to f.copy(alpha = 0.2f)))
                        drawRect(Brush.verticalGradient(0.55f to f.copy(alpha = 0f), 1f to f))
                    },
                )
            }
            if (x != null) Column(Modifier.padding(start = 64.tv, top = 196.tv)) {
                Texto(x.etiqueta.uppercase(), texto(17.tvsp, FontWeight.Bold, Color(0xFFC9B8FF), espaciado = 2.38f.tvsp()), sinCorte = true)
                // los nombres largos, más chicos: caben en dos líneas
                val puntos = when { x.titulo.length > 34 -> 54; x.titulo.length > 24 -> 66; else -> 84 }
                Texto(x.titulo, titulo(puntos.tvsp).copy(lineHeight = (puntos * 0.98f).roundToInt().tvsp), Modifier.padding(vertical = 14.tv).widthIn(max = 760.tv), lineas = 2)
                x.descripcion?.let { Texto(it, texto(23.tvsp, color = Color(0xFFE6E9F0), interlineado = 33.tvsp), Modifier.widthIn(max = 620.tv), lineas = 2) }
                Row(Modifier.padding(top = 30.tv), horizontalArrangement = Arrangement.spacedBy(16.tv)) {
                    BotonGrande("Ver juego", TonoBoton.Blanco, foco.esta(FilaDestacado, 0), Modifier.controlRaton(foco, FilaDestacado, 0) { alElegir(FilaDestacado, 0) }, "A", alto = 64, relleno = 36)
                    BotonGrande("Mini tráiler", TonoBoton.Vidrio, foco.esta(FilaDestacado, 1), Modifier.controlRaton(foco, FilaDestacado, 1) { alElegir(FilaDestacado, 1) }, "X", alto = 64, relleno = 30)
                }
            }
        }
    }
    if (d != null && d.total > 1) Row(Modifier.padding(start = 64.tv, top = 612.tv), horizontalArrangement = Arrangement.spacedBy(10.tv)) {
        repeat(d.total) { i -> Box(Modifier.size(if (i == d.actual) 44.tv else 22.tv, 6.tv).clip(CircleShape).background(if (i == d.actual) Color.White else Color(0xFF5A6380))) }
    }
}

private fun Float.tvsp() = androidx.compose.ui.unit.TextUnit(this * 0.75f, androidx.compose.ui.unit.TextUnitType.Sp)

/** Las filas, una debajo de otra; solo se componen las que caben. */
@Composable
private fun FilasDePortadas(
    filas: List<FilaDescubrir>, foco: EnfoqueFilas, abierta: PortadaAbierta?, trailers: TrailersDeJuegos?, corrida: () -> Float, total: Int, alElegir: (String, Int) -> Unit,
) {
    val m = MedidasDescubrir
    val elegir by rememberUpdatedState(alElegir)
    // la fila que se ve arriba (por pasos enteros, para no componer en cada cuadro)
    val primera by remember { derivedStateOf { ((corrida() - (m.PrimeraFila - m.FilaArriba).value) / m.Fila.value).toInt().coerceAtLeast(0) } }
    val desde = (primera - 1).coerceAtLeast(0)
    val hasta = (primera + 3).coerceAtMost(filas.lastIndex)
    val densidad = LocalDensity.current.density
    Layout(
        content = {
            for (k in desde..hasta) key(filas[k].clave) {
                val f = filas[k]
                val enfocada = foco.fila == f.clave
                Column(Modifier.fillMaxWidth()) {
                    Texto(f.titulo, titulo(26.tvsp), Modifier.padding(start = 72.tv).height(44.tv - 8.tv), sinCorte = true)
                    TiraCine(
                        remember(f.juegos.size) { List(f.juegos.size) { m.Ancho } }, foco.indice(f.clave), m.Alto + m.AltoMeta, separacion = 28.tv, margen = 72.tv, aire = 8.tv,
                        abierta = if (abierta?.fila == f.clave) abierta.indice else -1, anchoAbierta = m.Abierta,
                        alTocar = { i -> if (foco.esta(f.clave, i)) elegir(f.clave, i) else { foco.enfocar(f.clave, i); SonidosNavegacion.mover() } },
                        alPasar = { d -> val j = foco.indice(f.clave) + d; if (j in f.juegos.indices) { foco.enfocar(f.clave, j); SonidosNavegacion.mover() } },
                        clave = { i -> f.juegos[i].id },
                    ) { i, progreso -> PortadaDescubrir(f.juegos[i], enfocada && i == foco.indice(f.clave), progreso, trailers) }
                }
            }
            Box(Modifier.fillMaxWidth().padding(start = 72.tv, end = 72.tv), contentAlignment = Alignment.CenterStart) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.tv)) {
                    BotonGrande("Ver más", TonoBoton.Blanco, foco.esta(FilaVerMas, 0), Modifier.controlRaton(foco, FilaVerMas, 0) { elegir(FilaVerMas, 0) }, "A", alto = 64, relleno = 40)
                    if (total > 0) Texto("${numeroConEspacios(total)} juegos en tus fuentes, para buscar, filtrar y comparar", texto(19.tvsp, color = TextoTenue), sinCorte = true)
                }
            }
        },
        modifier = Modifier.fillMaxSize(),
    ) { medibles, c ->
        val colocadas = medibles.map { it.measure(c.copy(minWidth = c.maxWidth, minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity)) }
        layout(c.maxWidth, c.maxHeight) {
            val y0 = corrida()
            colocadas.forEachIndexed { n, p ->
                val k = if (n == colocadas.lastIndex) filas.size else desde + n
                p.place(0, ((m.PrimeraFila.value + m.Fila.value * k - y0) * densidad).roundToInt())
            }
        }
    }
}

/** Una portada: vertical y, al abrirse ([progreso] 0 a 1), horizontal con su tráiler, su nombre y sus datos. */
@Composable
internal fun PortadaDescubrir(t: TarjetaDescubrir, enfocada: Boolean, progreso: State<Float>, trailers: TrailersDeJuegos?) {
    val m = MedidasDescubrir
    val abierta = remember(progreso) { derivedStateOf { progreso.value > 0f } }.value
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().height(m.Alto).anilloFoco(enfocada, m.Radio)) {
            Box(Modifier.fillMaxSize().marcoCine(false, radio = m.Radio, sombra = false).arteDeColor(t.color)) {
                Box(Modifier.wrapContentSize(Alignment.TopStart, unbounded = true).requiredSize(m.Ancho, m.Alto).graphicsLayer { alpha = 1f - progreso.value }) {
                    // el nombre va debajo: si la portada carga, lo tapa
                    Texto(t.nombre, titulo(24.tvsp).copy(lineHeight = 26.tvsp), Modifier.align(Alignment.BottomStart).padding(16.tv), lineas = 5)
                    t.portada?.let { ImagenMiniatura(it, cargar = true, Modifier.fillMaxSize()) }
                }
                if (abierta) Box(Modifier.wrapContentSize(Alignment.TopStart, unbounded = true).requiredSize(m.Abierta, m.Alto).graphicsLayer { alpha = progreso.value }) {
                    Box(Modifier.fillMaxSize().arteDeColor(t.color))
                    t.fondo?.let { ImagenPortadaEscalada(it, m.Abierta, m.Alto, Modifier.fillMaxSize()) }
                    CuadroTrailerJuego(trailers, t.id)
                    Box(Modifier.fillMaxSize().drawBehind { drawRect(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.72f))) })
                    Texto(t.nombre, titulo(28.tvsp).copy(lineHeight = 30.tvsp), Modifier.align(Alignment.BottomStart).padding(start = 22.tv, end = 22.tv, bottom = 20.tv), lineas = 2)
                    if (trailers?.clave == t.id) {
                        EtiquetaSonido(trailers, Modifier.align(Alignment.TopEnd).padding(12.tv))
                        BarraTrailer(trailers, Modifier.align(Alignment.BottomStart))
                    }
                }
            }
        }
        // cerrada, lo que cabe; abierta, también el año y el precio
        val corto = listOfNotNull(t.generoCorto.substringBefore(" · ").ifEmpty { null }, t.pesoTexto).joinToString(" · ").ifEmpty { t.detalle }
        val largo = listOfNotNull(t.generoCorto.substringBefore(" · ").ifEmpty { null }, t.lanzamiento?.year?.toString(), t.precio?.let { "desde ${it.replace(" · ", " en ")}" }, t.pesoTexto).joinToString(" · ").ifEmpty { t.detalle }
        Texto(if (abierta) largo else corto, texto(17.tvsp, color = TextoTenue), Modifier.padding(start = 6.tv, top = 8.tv), lineas = 1)
    }
}

/** El idioma en que se oye el tráiler, o que va sin sonido. */
@Composable
internal fun EtiquetaSonido(t: TrailersDeJuegos, modifier: Modifier = Modifier) {
    val que = when { !t.conSonido -> "Sin sonido"; else -> t.idioma ?: "Tráiler de Steam" }
    Row(
        modifier.graphicsLayer { alpha = t.alfa.value }.height(34.tv).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 14.tv),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.tv),
    ) {
        AioIcono(if (t.conSonido) AioIconos.Volumen else AioIconos.VolumenBajo, Color.White, 18.tv)
        Texto(que, texto(16.tvsp), sinCorte = true)
    }
}

/** Por dónde va el tráiler: 6 de alto, abajo del todo. Solo se vuelve a dibujar esta línea. */
@Composable
internal fun BarraTrailer(t: TrailersDeJuegos, modifier: Modifier = Modifier) {
    Box(
        modifier.fillMaxWidth().height(6.tv).drawBehind {
            drawRect(Color.White.copy(alpha = 0.25f * t.alfa.value))
            drawRect(Color.White.copy(alpha = t.alfa.value), size = size.copy(width = size.width * t.avance))
        },
    )
}

/** El aviso discreto de que la música (o la película en la ventanita) espera. */
@Composable
internal fun AvisoPausado(t: String, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(16.tv)).background(Color(0xFF2A3150)).padding(horizontal = 22.tv, vertical = 14.tv),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.tv),
    ) {
        AioIcono(AioIconos.Pausa, Color.White, 16.tv)
        Texto(t, texto(19.tvsp), sinCorte = true)
    }
}
