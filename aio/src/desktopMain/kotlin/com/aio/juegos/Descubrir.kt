package com.aio.juegos

import com.aio.ui.fondoHorneado
import com.aio.ui.velo
import com.aio.entrada.arrastrable
import com.aio.entrada.Arrastre
import androidx.compose.foundation.gestures.Orientation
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
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/*
 * Descubrir (diseño Q): el juego destacado arriba y, debajo, las filas de portadas de tus fuentes. Se maneja como Cine: lo
 * enfocado se queda a la izquierda y es la fila la que se corre; al quedarse en una portada pasa de vertical a horizontal y ahí
 * corre su tráiler con sonido. Al final, «Ver más» (diseño R).
 */

/** Las filas del enfoque que no son de juegos. La de pestañas es la barra de toda la sección (Biblioteca, Descubrir…). */
internal const val FilaPestanasJuegos = "pestanas"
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
    val PrimeraFila = 572.tv
    val FilaArriba = 100.tv
    /** El destacado: el alto de su arte y dónde empieza su texto. */
    val Destacado = 524.tv
    val TextoDestacado = 104.tv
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
    /** Vista: el tráiler que se ve (el de la portada abierta o el del destacado), a pantalla completa. */
    val alPantallaCompleta: () -> Unit = {},
    /** Baja a «Ver más»; true: a su caja de búsqueda. */
    val alVerMas: (Boolean) -> Unit = {},
    val alAtras: () -> Unit = {},
    val alCambiarPestana: (Int) -> Unit = {},
    val alIrAPestana: (PestanaJuegos) -> Unit = {},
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
    /** Hay una edición abierta: la barra lleva también «Agregar juegos». */
    conAgregar: Boolean = false,
    alAbrirPortada: (PortadaAbierta?) -> Unit = {},
) {
    val foco = estado.foco
    val pestanas = PestanaJuegos.visibles(conAgregar)
    val lista = remember(filas, destacado != null, pestanas) {
        buildList {
            add(FilaFoco(FilaPestanasJuegos, pestanas.size, entrada = pestanas.indexOf(PestanaJuegos.Descubrir), siempreEntrada = true))
            add(FilaFoco(FilaCategorias, 2))
            add(FilaFoco(FilaDestacado, if (destacado != null) 2 else 0))
            filas.forEach { add(FilaFoco(it.clave, it.juegos.size)) }
            add(FilaFoco(FilaVerMas, if (filas.isNotEmpty()) 1 else 0))
        }
    }
    PonerFilas(foco, lista, inicial = filas.firstOrNull()?.clave ?: FilaCategorias)
    var abiertaAhora by remember { mutableStateOf<PortadaAbierta?>(null) }
    fun enfocada(): TarjetaDescubrir? = filas.firstOrNull { it.clave == foco.fila }?.let { it.juegos.getOrNull(foco.indice(it.clave)) }
    fun elegir(fila: String, i: Int) {
        when (fila) {
            FilaPestanasJuegos -> pestanas.getOrNull(i)?.let { if (it == PestanaJuegos.Descubrir) foco.mover(Boton.Abajo) else acciones.alIrAPestana(it) }
            // A en la categoría pasa a la siguiente (LB y RB, desde cualquier lugar)
            FilaCategorias -> if (i == 0) estado.moverCategoria(1) else acciones.alVerMas(true)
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
            Boton.Vista -> if (abiertaAhora != null || trailerDestacado) { acciones.alPantallaCompleta(); SonidosNavegacion.elegir(); true } else false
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
    val espera = remember { Animatable(0f) }
    val abierta = portadaAbierta(filas, foco, activa, espera) { trailers?.preparar(it) }
    SideEffect { abiertaAhora = abierta?.takeIf { trailers?.sinTrailer != it.id } }
    val avisar by rememberUpdatedState(alAbrirPortada)
    LaunchedEffect(abierta) { avisar(abierta) }
    // los datos de Steam, solo de lo que se ve: la fila enfocada desde donde está y el principio de las de al lado
    val pedir by rememberUpdatedState(acciones.alPedirDatos)
    LaunchedEffect(filas, foco.fila, foco.fila?.let { foco.indice(it) }) {
        val n = filas.indexOfFirst { it.clave == foco.fila }.coerceAtLeast(0)
        pedir((n..n + 2).mapNotNull(filas::getOrNull).flatMap { f -> f.juegos.drop((foco.indice(f.clave) - 1).coerceAtLeast(0)).take(10) }.map { it.id }.distinct())
    }

    val vertical = remember { Arrastre(Orientation.Vertical) }
    Column(Modifier.fillMaxSize().background(FondoDescubrir)) {
        // la misma barra de Biblioteca, Descargas y Estadísticas
        BarraPestanasJuegos(
            PestanaJuegos.Descubrir, alElegir = { if (it != PestanaJuegos.Descubrir) acciones.alIrAPestana(it) }, conAgregar = conAgregar,
            enfocada = if (foco.fila == FilaPestanasJuegos) foco.indice(FilaPestanasJuegos) else -1,
        )
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().clipToBounds().ruedaCine { if (activa && foco.mover(it)) SonidosNavegacion.mover() }.arrastrable(vertical)) {
            val n = filas.indexOfFirst { it.clave == foco.fila }
            // 0: arriba, con el destacado; al bajar de la primera fila, la enfocada queda debajo de las categorías
            val destino = when {
                foco.fila == FilaVerMas -> (MedidasDescubrir.PrimeraFila + MedidasDescubrir.Fila * filas.size + 150.tv - maxHeight).value.coerceAtLeast(0f)
                n <= 0 -> 0f
                else -> (MedidasDescubrir.PrimeraFila + MedidasDescubrir.Fila * n - MedidasDescubrir.FilaArriba).value
            }
            val corrida = remember { Animatable(destino) }
            LaunchedEffect(destino, foco.porRaton) { if (!foco.porRaton && corrida.targetValue != destino) corrida.animateTo(destino, MovimientoCine.Vertical) }
            // con el dedo se recorre libre; el enfoque se queda donde estaba hasta que se use el control
            val libre = com.aio.cine.rememberDesplazamiento(corrida, { (MedidasDescubrir.PrimeraFila + MedidasDescubrir.Fila * filas.size + 150.tv - maxHeight).value.coerceAtLeast(0f) }, foco::soltarVista)
            SideEffect { vertical.alTocar = libre.alTocar; vertical.alEmpezar = libre.alEmpezar; vertical.alMover = libre.alMover; vertical.alSoltar = libre.alSoltar }
            val d = LocalDensity.current.density
            androidx.compose.runtime.CompositionLocalProvider(LocalAnchoCine provides maxWidth) {
                Box(Modifier.fillMaxWidth().height(MedidasDescubrir.PrimeraFila - 10.tv).graphicsLayer { translationY = -corrida.value * d; alpha = (1f - corrida.value / 420f).coerceIn(0f, 1f) }) {
                    Destacado(destacado, foco, trailers, trailerDestacado, acciones.alPantallaCompleta, ::elegir)
                }
                if (aviso != null) Texto(aviso, texto(22.tvsp, color = TextoTenue, interlineado = 32.tvsp), Modifier.padding(start = 72.tv, top = if (destacado == null) 140.tv else MedidasDescubrir.PrimeraFila + 10.tv).widthIn(max = 1100.tv))
                else FilasDePortadas(filas, foco, abierta, trailers, espera.asState(), { corrida.value }, totalJuegos, acciones.alPantallaCompleta, ::elegir)
            }
            Encabezado(estado, foco, { (corrida.value / 160f).coerceIn(0f, 1f) }, ::elegir)
            pausado?.let { AvisoPausado(it, Modifier.align(Alignment.TopEnd).padding(top = 22.tv, end = 64.tv)) }
        }
        BarraBotones(
            pistasDescubrir(foco.fila, trailers, conTrailer = abiertaAhora != null || trailerDestacado), linea = true,
        )
    }
}

private fun pistasDescubrir(fila: String?, t: TrailersDeJuegos?, conTrailer: Boolean): List<Pista> {
    val enPortada = fila != null && fila !in setOf(FilaPestanasJuegos, FilaCategorias, FilaDestacado, FilaVerMas)
    return listOfNotNull(
        PistaMoverse,
        Pista("A", when (fila) { FilaPestanasJuegos, FilaCategorias -> "Elegir"; FilaVerMas -> "Ver más"; else -> "Ver juego" }),
        Pista("Vista", "Pantalla completa").takeIf { conTrailer },
        if (enPortada) Pista("X", if (t?.silenciado == true) "Activar sonido" else "Quitar sonido") else Pista("X", "Mini tráiler"),
        Pista("Y", "Buscar"), Pista("LB · RB", "Categoría"), Pista("LT · RT", "Pestañas"), Pista("B", "Atrás"),
    )
}

/**
 * La portada enfocada, tras quedarse [EsperaPortadaMs] en ella; pasar a otra empieza la cuenta de nuevo. [espera], de 0 a 1:
 * cuánto lleva (la rayita de abajo). [preparar]: su tráiler se busca desde antes, para que empiece justo al abrirse.
 */
@Composable
private fun portadaAbierta(filas: List<FilaDescubrir>, foco: EnfoqueFilas, activa: Boolean, espera: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>, preparar: suspend (String) -> Unit): PortadaAbierta? {
    val fila = foco.fila
    val i = fila?.let { foco.indice(it) } ?: 0
    val id = filas.firstOrNull { it.clave == fila }?.juegos?.getOrNull(i)?.id
    var abierta by remember { mutableStateOf<PortadaAbierta?>(null) }
    val buscar by rememberUpdatedState(preparar)
    LaunchedEffect(fila, i, id, activa) {
        abierta = null
        espera.snapTo(0f)
        if (!activa || id == null) return@LaunchedEffect
        launch { espera.animateTo(1f, tween(EsperaPortadaMs.toInt(), easing = androidx.compose.animation.core.LinearEasing)) }
        launch { delay(BuscarTrailerPortadaMs); buscar(id) }
        delay(EsperaPortadaMs)
        abierta = PortadaAbierta(fila!!, i, id)
    }
    return abierta?.takeIf { it.id == id && it.fila == fila }
}

/** La categoría que se ve (LB y RB la cambian) y Buscar. Al bajar por las filas se queda, con fondo liso. */
@Composable
private fun BoxScope.Encabezado(estado: EstadoDescubrir, foco: EnfoqueFilas, solido: () -> Float, alElegir: (String, Int) -> Unit) {
    Row(
        Modifier.align(Alignment.TopStart).fillMaxWidth().height(88.tv).drawBehind { drawRect(FondoDescubrir.copy(alpha = solido())) }.padding(horizontal = 64.tv),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.tv),
    ) {
        SelectorConBotones(estado.categoria.titulo, foco.esta(FilaCategorias, 0), Modifier.controlRaton(foco, FilaCategorias, 0) { alElegir(FilaCategorias, 0) }) { estado.moverCategoria(it); SonidosNavegacion.mover() }
        Row(
            Modifier.controlRaton(foco, FilaCategorias, 1) { alElegir(FilaCategorias, 1) }.anilloFoco(foco.esta(FilaCategorias, 1), 24.tv)
                .height(48.tv).clip(CircleShape).background(Color.Black.copy(alpha = 0.42f)).padding(horizontal = 20.tv),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.tv),
        ) {
            GlifoBoton("Y")
            Texto("Buscar", texto(19.tvsp), sinCorte = true)
        }
    }
}

/** El destacado: su arte de lado a lado, título grande, de qué trata y sus dos botones. */
@Composable
private fun Destacado(d: DestacadoDescubrir?, foco: EnfoqueFilas, trailers: TrailersDeJuegos?, conTrailer: Boolean, alPantallaCompleta: () -> Unit, alElegir: (String, Int) -> Unit) {
    Crossfade(d?.id, animationSpec = tween(500), label = "destacado") { id ->
        // el que se va conserva sus datos mientras se desvanece
        var ultimo by remember { mutableStateOf(d) }
        SideEffect { if (id == d?.id) ultimo = d }
        val x = if (id == d?.id) d else ultimo
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().height(MedidasDescubrir.Destacado).clipToBounds()) {
                if (x != null) {
                    Box(Modifier.fillMaxSize().fondoHorneado(x.degradado.first().second) { arteDeColor(x.degradado.first().second) })
                    x.fondo?.let { ImagenPortadaEscalada(it, LocalAnchoCine.current, MedidasDescubrir.Destacado, Modifier.fillMaxSize()) }
                    if (conTrailer && x.id != null) CuadroTrailerJuego(trailers, x.id)
                }
                Box(
                    Modifier.fillMaxSize()
                        .velo(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.55f), vertical = true)
                        .velo(0.08f to FondoDescubrir.copy(alpha = 0.92f), 0.65f to FondoDescubrir.copy(alpha = 0.2f), 1f to FondoDescubrir.copy(alpha = 0.2f))
                        .velo(0.55f to FondoDescubrir.copy(alpha = 0f), 1f to FondoDescubrir, vertical = true),
                )
            }
            if (x != null) Column(Modifier.padding(start = 64.tv, top = MedidasDescubrir.TextoDestacado)) {
                Texto(x.etiqueta.uppercase(), texto(17.tvsp, FontWeight.Bold, Color(0xFFC9B8FF), espaciado = 2.38f.tvsp()), sinCorte = true)
                // los nombres largos, más chicos: caben en dos líneas
                val puntos = when { x.titulo.length > 34 -> 50; x.titulo.length > 24 -> 60; else -> 76 }
                Texto(x.titulo, titulo(puntos.tvsp).copy(lineHeight = (puntos * 0.98f).roundToInt().tvsp), Modifier.padding(vertical = 14.tv).widthIn(max = 760.tv), lineas = 2)
                x.descripcion?.let { Texto(it, texto(23.tvsp, color = Color(0xFFE6E9F0), interlineado = 33.tvsp), Modifier.widthIn(max = 620.tv), lineas = 2) }
                Row(Modifier.padding(top = 24.tv), horizontalArrangement = Arrangement.spacedBy(16.tv)) {
                    BotonGrande("Ver juego", TonoBoton.Blanco, foco.esta(FilaDestacado, 0), Modifier.controlRaton(foco, FilaDestacado, 0) { alElegir(FilaDestacado, 0) }, "A", alto = 64, relleno = 36)
                    BotonGrande("Mini tráiler", TonoBoton.Vidrio, foco.esta(FilaDestacado, 1), Modifier.controlRaton(foco, FilaDestacado, 1) { alElegir(FilaDestacado, 1) }, "X", alto = 64, relleno = 30)
                    if (conTrailer && trailers?.clave == x.id) com.aio.cine.BotonPantallaCompleta(comoCine = false, Modifier.align(Alignment.CenterVertically), alPantallaCompleta)
                }
            }
        }
    }
    if (d != null && d.total > 1) Row(Modifier.padding(start = 64.tv, top = MedidasDescubrir.Destacado + 12.tv), horizontalArrangement = Arrangement.spacedBy(10.tv)) {
        repeat(d.total) { i -> Box(Modifier.size(if (i == d.actual) 44.tv else 22.tv, 6.tv).clip(CircleShape).background(if (i == d.actual) Color.White else Color(0xFF5A6380))) }
    }
}

private fun Float.tvsp() = androidx.compose.ui.unit.TextUnit(this * 0.75f, androidx.compose.ui.unit.TextUnitType.Sp)

/** Las filas, una debajo de otra; solo se componen las que caben. */
@Composable
private fun FilasDePortadas(
    filas: List<FilaDescubrir>, foco: EnfoqueFilas, abierta: PortadaAbierta?, trailers: TrailersDeJuegos?, espera: State<Float>, corrida: () -> Float, total: Int,
    alPantallaCompleta: () -> Unit, alElegir: (String, Int) -> Unit,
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
                        alArrastrar = { k -> foco.llevar(f.clave, k) },
                        clave = { i -> f.juegos[i].id },
                    ) { i, progreso -> PortadaDescubrir(f.juegos[i], enfocada && i == foco.indice(f.clave), progreso, trailers, espera, alPantallaCompleta) }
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
internal fun PortadaDescubrir(t: TarjetaDescubrir, enfocada: Boolean, progreso: State<Float>, trailers: TrailersDeJuegos?, espera: State<Float>? = null, alPantallaCompleta: () -> Unit = {}) {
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
                    Box(Modifier.fillMaxSize().velo(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.72f), vertical = true))
                    Texto(t.nombre, titulo(28.tvsp).copy(lineHeight = 30.tvsp), Modifier.align(Alignment.BottomStart).padding(start = 22.tv, end = 22.tv, bottom = 20.tv), lineas = 2)
                    if (trailers?.clave == t.id) {
                        // debajo del botón: «Inglés · subtítulos en español» no cabe a su lado
                        EtiquetaSonido(trailers, Modifier.align(Alignment.TopStart).padding(start = 12.tv, top = 58.tv))
                        BarraTrailer(trailers, Modifier.align(Alignment.BottomStart))
                    }
                    // cuando no hay tráiler no se ofrece
                    if (enfocada && trailers != null && trailers.sinTrailer != t.id) com.aio.cine.BotonPantallaCompleta(comoCine = false, Modifier.align(Alignment.TopStart).padding(12.tv), alPantallaCompleta)
                }
                // cuánto falta para que se abra: una rayita, y solo si de verdad te quedaste
                if (enfocada && espera != null) Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.tv).drawBehind {
                    val x = espera.value
                    if (x > 0.12f && progreso.value == 0f) drawRect(Color.White.copy(alpha = ((x - 0.12f) / 0.1f).coerceIn(0f, 0.7f)), size = size.copy(width = size.width * x))
                })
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
