package com.aio.cine

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.Boton
import com.aio.entrada.TipoEvento
import com.aio.entrada.verticalConDedo
import com.aio.guias.Guias
import com.aio.guias.PedirGuia
import com.aio.guias.anclaGuia
import com.aio.juegos.CampoTexto
import com.aio.shell.Pista
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.ImagenPortadaEscalada
import com.aio.ui.SonidosNavegacion
import com.aio.ui.Texto
import com.aio.ui.texto
import kotlinx.coroutines.flow.collectLatest

/** Las filas de Buscar en el enfoque. A la izquierda: la caja, las teclas, las recientes y los filtros; a la derecha, lo encontrado. */
internal object FilasBuscar {
    const val Caja = "caja"
    const val Letras = "letras"
    const val Recientes = "recientes"
    const val Filtros = "filtros"
    const val Tipos = "tipos"
    const val Mejor = "mejor"
    const val Personas = "personas"
    const val Peliculas = "peliculas"
    const val Series = "series"
    /** Las sagas que coinciden: abren su mapa. */
    const val Sagas = "sagas"
    /** Lo encontrado en rejilla: solo películas o solo series. */
    const val Resultados = "resultados"
    const val Descubrir = "descubrir"

    /** Las teclas, las recientes y los filtros van en varios renglones: el [n]. */
    fun renglon(fila: String, n: Int) = "$fila:$n"
    fun de(fila: String?) = fila?.substringBefore(':')
}

/** Las dos columnas. */
private const val ZonaTeclado = 1
private const val ZonaResultados = 2
private val FilasDeResultados = with(FilasBuscar) { listOf(Tipos, Mejor, Personas, Sagas, Peliculas, Series, Resultados) }

/** Las teclas, renglón por renglón. */
internal const val TeclaEspacio = "espacio"
internal const val TeclaBorrar = "borrar"
internal const val TeclaBuscar = "Buscar"
internal val TeclasBuscar: List<List<String>> = listOf("1234567890", "qwertyuiop", "asdfghjklñ", "zxcvbnm").map { r -> r.map(Char::toString) } + listOf(listOf(TeclaEspacio, TeclaBorrar, TeclaBuscar))

/** Lo que ocupa cada tecla de un renglón (en partes) y lo que ese renglón deja libre a cada lado. */
private fun pesos(r: List<String>): List<Float> = if (r.size == 3) listOf(1.5f, 1f, 1f) else r.map { 1f }
private val CentrosTeclas: List<List<Float>> = TeclasBuscar.map { r -> val p = pesos(r); var x = 0f; p.map { w -> (x + w / 2).also { x += w } / p.sum() } }

private object MedidasBuscar {
    val Arriba = 122.dp
    val Izquierda = 56.dp
    val AnchoTeclado = 386.dp
    /** Dónde empieza lo encontrado. Sus filas se recortan [Aire] más afuera, para que quepa el contorno de la enfocada. */
    val Derecha = 482.dp
    val Aire = 12.dp
    val AnchoPoster = 100.dp
    val AltoPoster = 148.dp
    val Separacion = 14.dp
    val AltoFila = 26.dp + AltoPoster + 16.dp
}

private val FondoPanel = Color(0xFF141414)
private val BordePanel = Color(0xFF2A2A2A)
private val FondoTecla = Color(0xFF2A2A2A)

/** Lo encontrado, ya repartido como se dibuja. */
private class Encontrado(
    /** Todo lo que trajo la búsqueda, sin los filtros. */
    val hay: Boolean,
    val leyendo: Boolean,
    val titulos: List<TituloCine>,
    val mejor: TituloCine?,
    val peliculas: List<TituloCine>,
    val series: List<TituloCine>,
    val rejilla: List<TituloCine>,
    /** Las del panel de al lado del mejor resultado (hasta 4) o, en su pestaña, todas. */
    val personas: List<PersonaCine>,
    val cuantos: Int,
)

/**
 * Buscar: a la izquierda la caja, el teclado, las búsquedas recientes y los filtros; a la derecha, siempre a la vista, lo encontrado
 * (el mejor resultado, las personas y las filas de películas y de series) o, sin nada escrito, Descubrir. X pasa de un lado al otro,
 * igual que ← → en la orilla, e Y lleva a los filtros.
 *
 * Aquí no se lee lo escrito en cada tecla: solo la caja lo lee; lo demás cambia al dejar de escribir.
 */
@Composable
internal fun BuscarCine(c: ContextoCine, foco: EnfoqueFilas) {
    val estado = c.estado
    val f = estado.buscar
    var texto by remember { mutableStateOf(estado.busqueda) }
    // se busca al dejar de escribir; al vaciarla, enseguida
    LaunchedEffect(estado) { snapshotFlow { estado.busqueda }.collectLatest { b -> if (b != texto) { if (b.isNotEmpty()) kotlinx.coroutines.delay(350); texto = b } } }
    val buscando = texto.trim().length >= 2
    val consulta = if (buscando) texto.trim() else ""
    val v = c.motor.vistaBuscar(consulta)
    val d = c.motor.vistaDescubrir()

    val enFiltros by remember(foco) { derivedStateOf { FilasBuscar.de(foco.fila) == FilasBuscar.Filtros } }
    // los géneros y las calificaciones se leen hasta que se van a usar
    var leer by remember(consulta) { mutableStateOf(false) }
    LaunchedEffect(consulta, enFiltros) { if (enFiltros && buscando) leer = true }
    val todos = remember(v.filas) { v.filas.flatMap { it.titulos }.distinctBy { it.clave } }
    val datos = c.motor.conDatos(todos, leer || (buscando && f.piden))
    val e = remember(datos, v.personas, consulta, f.tipo, f.anio, f.genero, f.minimo) { encontrar(consulta, datos, v.personas, f) }
    // las sagas de lo buscado (las de AIO y, con clave de TMDB, su colección de películas)
    val estadoSagas = com.aio.cine.franquicias.rememberEstadoSagas(c.motor)
    LaunchedEffect(consulta) { if (buscando) { kotlinx.coroutines.delay(400); com.aio.cine.franquicias.CatalogoFranquicias.buscarEnTmdb(c.motor, consulta) } }
    val sagas = remember(estadoSagas, consulta, f.tipo) {
        if (!buscando || f.tipo != FiltroBuscar.Todo || estadoSagas == null) emptyList() else com.aio.cine.franquicias.CatalogoFranquicias.coinciden(estadoSagas, consulta)
    }
    var vistaAntes by remember { mutableStateOf(consulta) }
    LaunchedEffect(consulta) { if (vistaAntes != consulta) { vistaAntes = consulta; foco.olvidarZona(ZonaResultados, FilasDeResultados) } }

    val recientes = rememberRecientes(v.recientes)
    val chips = if (buscando) filtrosDeResultados(f, datos) else filtrosDescubrir(c.motor, d)
    val renglonesFiltros = rememberRenglones(chips.map { it.texto })
    val anchoDerecha = LocalAnchoCine.current - MedidasBuscar.Derecha - MedidasBuscar.Izquierda
    val rejilla = remember(anchoDerecha) { MedidaRejilla.de(anchoDerecha, 134.dp, 18.dp) { it * 1.5f } }
    val rejillaPersonas = remember(anchoDerecha) { MedidaRejilla.de(anchoDerecha, 158.dp, 18.dp) { 214.dp } }

    var menu by remember { mutableStateOf<OpcionesMenu?>(null) }
    /** El filtro con su menú abierto: se arma cada vez, por si llegan más géneros. */
    var menuFiltro by remember { mutableIntStateOf(-1) }
    val conMenu = menu != null || menuFiltro >= 0

    val pedir = remember { FocusRequester() }
    var cajaPedida by remember { mutableIntStateOf(0) }
    LaunchedEffect(cajaPedida) { if (cajaPedida > 0) { androidx.compose.runtime.withFrameNanos { }; runCatching { pedir.requestFocus() } } }
    val focoRaiz = com.aio.app.LocalFocoRaiz.current
    val despachador = com.aio.entrada.LocalDespachador.current
    fun soltarCaja() { runCatching { focoRaiz?.requestFocus() } }
    // escribiendo en la caja (con el teclado en pantalla o el físico): al irse a otra fila, el teclado vuelve a la pantalla
    LaunchedEffect(foco.fila) {
        if (despachador?.escribiendo == true && foco.fila != FilasBuscar.Caja) soltarCaja()
        foco.fila?.takeIf { FilasBuscar.de(it) == FilasBuscar.Letras }?.let { f.renglonTeclas = it }
    }
    // «Buscar» antes de que lleguen los resultados: se pasa a ellos en cuanto estén
    var alLlegar by remember { mutableStateOf(false) }

    PonerFilas(
        foco,
        buildList {
            add(filaPestanas(estado))
            add(FilaFoco(FilasBuscar.Caja, 1, zona = ZonaTeclado))
            TeclasBuscar.forEachIndexed { n, r -> add(FilaFoco(FilasBuscar.renglon(FilasBuscar.Letras, n), r.size, zona = ZonaTeclado, centros = CentrosTeclas[n])) }
            recientes.renglones.forEachIndexed { n, r -> add(FilaFoco(FilasBuscar.renglon(FilasBuscar.Recientes, n), r.centros.size, zona = ZonaTeclado, centros = r.centros)) }
            renglonesFiltros.forEachIndexed { n, r -> add(FilaFoco(FilasBuscar.renglon(FilasBuscar.Filtros, n), r.centros.size, zona = ZonaTeclado, centros = r.centros)) }
            if (!buscando) add(FilaFoco(FilasBuscar.Descubrir, d.titulos.size, rejilla.columnas, zona = ZonaResultados))
            else if (e.hay) {
                add(FilaFoco(FilasBuscar.Tipos, FiltroBuscar.entries.size, entrada = f.tipo.ordinal, siempreEntrada = true, zona = ZonaResultados))
                when (f.tipo) {
                    FiltroBuscar.Todo -> {
                        add(FilaFoco(FilasBuscar.Mejor, if (e.mejor == null) 0 else 2, zona = ZonaResultados, par = "mejor"))
                        add(FilaFoco(FilasBuscar.Personas, e.personas.size, columnas = 1, zona = ZonaResultados, par = "mejor"))
                        add(FilaFoco(FilasBuscar.Sagas, sagas.size, zona = ZonaResultados))
                        add(FilaFoco(FilasBuscar.Peliculas, e.peliculas.size, zona = ZonaResultados))
                        add(FilaFoco(FilasBuscar.Series, e.series.size, zona = ZonaResultados))
                    }
                    FiltroBuscar.Personas -> add(FilaFoco(FilasBuscar.Personas, e.personas.size, rejillaPersonas.columnas, zona = ZonaResultados))
                    else -> add(FilaFoco(FilasBuscar.Resultados, e.rejilla.size, rejilla.columnas, zona = ZonaResultados))
                }
            }
        },
        inicial = FilasBuscar.renglon(FilasBuscar.Letras, 1),
    )
    fun aResultados(): Boolean = foco.cruzar(ZonaResultados, if (e.mejor != null && f.tipo == FiltroBuscar.Todo) FilasBuscar.Mejor else if (f.tipo == FiltroBuscar.Personas) FilasBuscar.Personas else FilasBuscar.Resultados)
    fun alTeclado() = foco.enfocar(f.renglonTeclas, foco.indice(f.renglonTeclas))
    LaunchedEffect(alLlegar, consulta, e) {
        if (!alLlegar || consulta != estado.busqueda.trim()) return@LaunchedEffect
        // solo si no te fuiste a otra parte mientras tanto
        if (FilasBuscar.de(foco.fila) !in listOf(FilasBuscar.Letras, FilasBuscar.Caja)) alLlegar = false
        else if (e.mejor != null || e.rejilla.isNotEmpty() || e.personas.isNotEmpty()) { androidx.compose.runtime.withFrameNanos { }; aResultados(); alLlegar = false }
    }
    /** «Buscar» o Enter: busca ya y pasa a los resultados. */
    fun confirmar() {
        val b = estado.busqueda.trim()
        if (b.length < 2) return
        texto = estado.busqueda
        c.motor.guardarBusqueda(b)
        alLlegar = true
    }
    fun escribir(t: String) {
        alLlegar = false
        when (t) {
            TeclaEspacio -> if (estado.busqueda.isNotEmpty() && !estado.busqueda.endsWith(' ')) estado.busqueda += " "
            TeclaBorrar -> estado.busqueda = estado.busqueda.dropLast(1)
            TeclaBuscar -> confirmar()
            else -> estado.busqueda += t
        }
    }
    fun abrir(t: TituloCine) { if (buscando) c.motor.guardarBusqueda(consulta); estado.abrirFicha(t) }
    /** Lo de la fila [fila]: para abrirlo y para sus opciones. */
    fun titulo(fila: String, i: Int): TituloCine? = when (fila) {
        FilasBuscar.Mejor -> e.mejor
        FilasBuscar.Peliculas -> e.peliculas.getOrNull(i)
        FilasBuscar.Series -> e.series.getOrNull(i)
        FilasBuscar.Resultados -> e.rejilla.getOrNull(i)
        FilasBuscar.Descubrir -> d.titulos.getOrNull(i)
        else -> null
    }
    var guardados by remember { mutableIntStateOf(0) }
    fun elegir(fila: String, i: Int) {
        val n = fila.substringAfter(':', "0").toIntOrNull() ?: 0
        when (FilasBuscar.de(fila)) {
            FilaPestanas -> elegirPestana(c, foco, i)
            FilasBuscar.Caja -> cajaPedida++
            FilasBuscar.Letras -> TeclasBuscar[n].getOrNull(i)?.let(::escribir)
            FilasBuscar.Recientes -> recientes.renglones.getOrNull(n)?.let { r -> recientes.lista.getOrNull(r.desde + i)?.let { estado.busqueda = it; texto = it } ?: c.motor.borrarBusquedas() }
            FilasBuscar.Filtros -> renglonesFiltros.getOrNull(n)?.let { r -> chips.getOrNull(r.desde + i)?.let { x -> if (x.usar != null) x.usar.invoke() else menuFiltro = r.desde + i } }
            FilasBuscar.Tipos -> FiltroBuscar.entries.getOrNull(i)?.let { f.tipo = it }
            FilasBuscar.Personas -> e.personas.getOrNull(i)?.let { c.motor.guardarBusqueda(consulta); estado.abrir(PantallaCine.Persona(it)) }
            FilasBuscar.Sagas -> sagas.getOrNull(i)?.let { c.motor.guardarBusqueda(consulta); estado.abrir(PantallaCine.Franquicia(it.pack.id)) }
            FilasBuscar.Mejor -> e.mejor?.let { if (i == 0) abrir(it) else { c.motor.alternarBiblioteca(it); guardados++ } }
            else -> titulo(fila, i)?.let(::abrir)
        }
    }
    ManejarFilas(foco, activa = !conMenu, alElegir = ::elegir) { ev ->
        val pulsar = ev.tipo == TipoEvento.Pulsar
        val fila = foco.fila ?: ""
        when (ev.boton) {
            // en la orilla se pasa a la otra columna (mantenida, se queda en la orilla)
            Boton.Derecha -> (foco.zonaDeAhora == ZonaTeclado && pulsar && aResultados()).also { if (it) SonidosNavegacion.mover() }
            Boton.Izquierda -> (foco.zonaDeAhora == ZonaResultados && pulsar && foco.cruzar(ZonaTeclado, f.renglonTeclas)).also { if (it) SonidosNavegacion.mover() }
            Boton.X -> { if (pulsar && if (foco.zonaDeAhora == ZonaTeclado) aResultados() else { alTeclado(); true }) SonidosNavegacion.mover(); true }
            Boton.Y -> { if (pulsar && renglonesFiltros.isNotEmpty() && !enFiltros) { foco.enfocar(FilasBuscar.renglon(FilasBuscar.Filtros, 0), 0); SonidosNavegacion.mover() }; true }
            Boton.Vista -> titulo(fila, foco.indice(fila))?.takeIf { pulsar }?.let { menu = menuDeTitulo(c, it); SonidosNavegacion.elegir(); true } ?: false
            Boton.B -> when {
                !pulsar -> false
                despachador?.escribiendo == true -> { soltarCaja(); true }
                fila == FilaPestanas -> false
                // de los resultados, las recientes y los filtros, al teclado; ahí borra lo escrito y, sin nada escrito, el menú lateral
                foco.zonaDeAhora == ZonaResultados -> { alTeclado(); true }
                FilasBuscar.de(fila) !in listOf(FilasBuscar.Letras, FilasBuscar.Caja) -> { alTeclado(); true }
                estado.busqueda.isNotEmpty() -> { alLlegar = false; estado.busqueda = ""; texto = ""; true }
                else -> false
            }
            else -> false
        }
    }
    PedirGuia(remember { Guias.buscarCine() }, lista = !conMenu && foco.fila != FilaPestanas)

    Box(Modifier.fillMaxSize()) {
        ColumnaTeclado(estado, foco, pedir, recientes, chips, renglonesFiltros, if (buscando) "Filtrar" else "Descubrir", alListo = { soltarCaja(); confirmar() }, elegir = ::elegir)
        BoxWithConstraints(
            Modifier.fillMaxSize().padding(start = MedidasBuscar.Derecha - MedidasBuscar.Aire, end = MedidasBuscar.Izquierda - MedidasBuscar.Aire, top = MedidasBuscar.Arriba)
                .ruedaCine { b -> if (!conMenu && foco.zonaDeAhora == ZonaResultados && foco.mover(b)) SonidosNavegacion.mover() },
        ) {
            val alto = maxHeight
            CompositionLocalProvider(LocalAnchoCine provides maxWidth) {
                Column(Modifier.fillMaxSize()) {
                    if (!buscando) ParteDescubrir(c.motor, d, foco, rejilla) { elegir(FilasBuscar.Descubrir, it) }
                    else ParteResultados(c.motor, v, e, f, consulta, foco, alto, rejilla, rejillaPersonas, guardados, ::elegir, sagas)
                }
            }
        }
        PistasBuscar(estado, foco)
        val abierto = menuFiltro.takeIf { it >= 0 }?.let { chips.getOrNull(it)?.menu?.invoke() }
        (abierto ?: menu)?.let { m -> MenuCine(m) { menu = null; menuFiltro = -1 } }
    }
}

private fun encontrar(consulta: String, datos: DatosResultados, personas: List<PersonaCine>, f: FiltrosBuscar): Encontrado {
    val titulos = f.aplicar(datos.titulos)
    val mejor = mejorResultado(consulta, titulos)
    val (series, peliculas) = titulos.partition { it.esSerie }
    return Encontrado(
        hay = datos.titulos.isNotEmpty() || personas.isNotEmpty(), leyendo = datos.leyendo, titulos = titulos, mejor = mejor,
        // el mejor resultado ya está arriba
        peliculas = peliculas.filter { it.clave != mejor?.clave }, series = series.filter { it.clave != mejor?.clave },
        rejilla = when (f.tipo) { FiltroBuscar.Peliculas -> peliculas; FiltroBuscar.Series -> series; else -> emptyList() },
        personas = when (f.tipo) { FiltroBuscar.Todo -> personas.take(4); FiltroBuscar.Personas -> personas; else -> emptyList() },
        cuantos = when (f.tipo) { FiltroBuscar.Todo -> titulos.size; FiltroBuscar.Peliculas -> peliculas.size; FiltroBuscar.Series -> series.size; FiltroBuscar.Personas -> personas.size },
    )
}

/** Cuántas columnas caben y de qué tamaño: llenan todo el ancho. */
private class MedidaRejilla(val columnas: Int, val ancho: Dp, val alto: Dp, val separacion: Dp) {
    companion object {
        fun de(total: Dp, minimo: Dp, separacion: Dp, alto: (Dp) -> Dp): MedidaRejilla {
            val n = ((total + separacion).value / (minimo + separacion).value).toInt().coerceAtLeast(2)
            val ancho = (total - separacion * (n - 1)) / n
            return MedidaRejilla(n, ancho, alto(ancho), separacion)
        }
    }
}

// ───────────── La columna del teclado ─────────────

/** Un filtro de la izquierda: abre su menú o, con [usar], hace algo ahí mismo. [activo]: está filtrando. */
private class ChipBuscar(val texto: String, val activo: Boolean = false, val usar: (() -> Unit)? = null, val menu: (() -> OpcionesMenu)? = null)

private class RecientesBuscar(val lista: List<String>, val textos: List<String>, val renglones: List<RenglonChips>)

private const val PuntosChip = 20
private val RellenoChip = 14.dp
private val SeparacionChips = 8.dp

@Composable
private fun rememberAnchos(textos: List<String>, conIcono: Boolean): List<Float> {
    val medidor = rememberTextMeasurer()
    val densidad = LocalDensity.current
    return remember(textos, conIcono, densidad) {
        val extra = RellenoChip.value * 2 + if (conIcono) 21.75f else 0f
        textos.map { with(densidad) { medidor.measure(it, letra(PuntosChip, FontWeight.SemiBold), maxLines = 1).size.width.toDp().value } + extra + 1f }
    }
}

@Composable
private fun rememberRenglones(textos: List<String>): List<RenglonChips> {
    val anchos = rememberAnchos(textos, conIcono = false)
    return remember(anchos) { enRenglones(anchos, MedidasBuscar.AnchoTeclado.value, SeparacionChips.value) }
}

/** Las recientes que caben en dos renglones, con «Borrar» al final. */
@Composable
private fun rememberRecientes(todas: List<String>): RecientesBuscar {
    val textos = remember(todas) { todas.take(8).map { if (it.length > 24) it.take(23).trim() + "…" else it } + "Borrar" }
    val anchos = rememberAnchos(textos, conIcono = true)
    return remember(todas, textos, anchos) {
        if (todas.isEmpty()) return@remember RecientesBuscar(emptyList(), emptyList(), emptyList())
        var n = textos.size - 1
        fun con(k: Int) = enRenglones(anchos.take(k) + anchos.last(), MedidasBuscar.AnchoTeclado.value, SeparacionChips.value)
        while (n > 1 && con(n).size > 2) n--
        RecientesBuscar(todas.take(n), textos.take(n) + "Borrar", con(n))
    }
}

@Composable
private fun ColumnaTeclado(
    estado: EstadoCine, foco: EnfoqueFilas, pedir: FocusRequester, recientes: RecientesBuscar, chips: List<ChipBuscar>, renglonesFiltros: List<RenglonChips>, tituloFiltros: String,
    alListo: () -> Unit, elegir: (String, Int) -> Unit,
) {
    // en una pantalla baja (o con la letra grande) no cabe entera: sigue al enfoque
    val lista = rememberScrollState()
    val abajo by remember(foco) { derivedStateOf { if (foco.porRaton) null else when (FilasBuscar.de(foco.fila)) { FilasBuscar.Recientes, FilasBuscar.Filtros -> true; FilasBuscar.Caja, FilasBuscar.Letras -> false; else -> null } } }
    LaunchedEffect(abajo, lista.maxValue) { abajo?.let { lista.animateScrollTo(if (it) lista.maxValue else 0) } }
    Box(Modifier.fillMaxHeight().padding(top = MedidasBuscar.Arriba - MedidasBuscar.Aire, bottom = 50.dp)) {
        Column(Modifier.verticalConDedo(lista).padding(start = MedidasBuscar.Izquierda, end = 8.dp, top = MedidasBuscar.Aire, bottom = 6.dp).width(MedidasBuscar.AnchoTeclado)) {
            Column(Modifier.anclaGuia(Guias.AnclaTeclado)) {
                CajaBuscar(estado, foco, pedir, alListo) { elegir(FilasBuscar.Caja, 0) }
                Teclas(foco, elegir)
            }
            if (recientes.renglones.isNotEmpty()) {
                TituloColumna("Búsquedas recientes")
                RenglonesChips(recientes.renglones, FilasBuscar.Recientes, elegir) { k, fila, i, m ->
                    val borrar = k == recientes.lista.size
                    ChipColumna(recientes.textos[k], foco, fila, i, m, if (borrar) AioIconos.Basura else AioIconos.Reiniciar, apagado = borrar)
                }
            }
            if (renglonesFiltros.isNotEmpty()) {
                TituloColumna(tituloFiltros)
                Box(Modifier.anclaGuia(Guias.AnclaFiltrosCine)) {
                    RenglonesChips(renglonesFiltros, FilasBuscar.Filtros, elegir) { k, fila, i, m -> chips.getOrNull(k)?.let { ChipColumna(it.texto, foco, fila, i, m, elegido = it.activo, apagado = it.usar != null) } }
                }
            }
        }
    }
}

@Composable
private fun TituloColumna(t: String) = Texto(t.uppercase(), texto(14.sp, FontWeight.Bold, Color(0xFFAAAAAA), espaciado = 0.8.sp), Modifier.padding(top = 18.dp, bottom = 8.dp), sinCorte = true)

/** La caja: es de texto de verdad (el teclado físico y el de pantalla de AIO escriben aquí). Es lo único que lee cada letra. */
@Composable
private fun CajaBuscar(estado: EstadoCine, foco: EnfoqueFilas, pedir: FocusRequester, alListo: () -> Unit, alTocar: () -> Unit) {
    val aqui by remember(foco) { derivedStateOf { foco.fila == FilasBuscar.Caja } }
    val forma = RoundedCornerShape(14.dp)
    Row(
        Modifier.controlRaton(foco, FilasBuscar.Caja, 0, alTocar).fillMaxWidth().height(56.dp).clip(forma).background(Color(0xFF1B1B1B))
            .border(2.dp, if (aqui) Color.White else Color.White.copy(alpha = 0.28f), forma).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AioIcono(com.aio.ui.conGrosor(AioIconos.Buscar, 2.4f), Color.White, 22.dp)
        val b = estado.busqueda
        // lo más largo que la caja enseña su final, que es lo que se está escribiendo
        val visible = when { b.isEmpty() -> "Películas, series y personas"; b.length > 24 -> "…" + b.takeLast(23); else -> b }
        CampoTexto(visible = visible, valor = b, estilo = letra(if (b.isEmpty()) 25 else 31, FontWeight.SemiBold, Color.White.copy(alpha = if (b.isEmpty()) 0.5f else 1f)), alCambiar = { estado.busqueda = it }, pedir = pedir, alEnter = alListo, etiquetaListo = TeclaBuscar)
        if (b.isNotEmpty()) Box(Modifier.width(2.dp).height(28.dp).background(Color.White))
    }
}

@Composable
private fun Teclas(foco: EnfoqueFilas, elegir: (String, Int) -> Unit) {
    val forma = RoundedCornerShape(16.dp)
    Column(
        Modifier.padding(top = 14.dp).fillMaxWidth().clip(forma).background(FondoPanel).border(1.dp, Color(0xFF262626), forma).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        TeclasBuscar.forEachIndexed { n, r ->
            val fila = FilasBuscar.renglon(FilasBuscar.Letras, n)
            val p = remember(r) { pesos(r) }
            Row(Modifier.fillMaxWidth().padding(horizontal = if (r.size == 7) 8.dp else 0.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                r.forEachIndexed { i, t -> Tecla(t, foco, fila, i, p[i]) { elegir(fila, i) } }
            }
        }
    }
}

@Composable
private fun RowScope.Tecla(t: String, foco: EnfoqueFilas, fila: String, i: Int, peso: Float, alElegir: () -> Unit) {
    // al moverse solo cambian las dos teclas que pierden y toman el enfoque
    val aqui by remember(foco, fila, i) { derivedStateOf { foco.esta(fila, i) } }
    val ancha = t.length > 1
    Box(
        Modifier.weight(peso).controlRaton(foco, fila, i, alElegir).height(40.dp).clip(RoundedCornerShape(10.dp))
            .background(if (aqui) Color.White else if (t == TeclaBuscar) Color(0xFF4A4A4A) else FondoTecla),
        contentAlignment = Alignment.Center,
    ) { Texto(t, letra(24, FontWeight.Bold, if (aqui) Color(0xFF0D0D0D) else Color.White.copy(alpha = if (ancha) 0.92f else 1f)), sinCorte = true) }
}

/** Chips en los renglones que ya se calcularon: el enfoque sabe cuál queda arriba y abajo de cuál. */
@Composable
private fun RenglonesChips(renglones: List<RenglonChips>, clave: String, elegir: (String, Int) -> Unit, chip: @Composable (Int, String, Int, () -> Unit) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(SeparacionChips)) {
        renglones.forEachIndexed { n, r ->
            val fila = FilasBuscar.renglon(clave, n)
            Row(horizontalArrangement = Arrangement.spacedBy(SeparacionChips)) { r.centros.indices.forEach { i -> chip(r.desde + i, fila, i) { elegir(fila, i) } } }
        }
    }
}

@Composable
private fun ChipColumna(t: String, foco: EnfoqueFilas, fila: String, i: Int, alElegir: () -> Unit, icono: ImageVector? = null, elegido: Boolean = false, apagado: Boolean = false) {
    val aqui by remember(foco, fila, i) { derivedStateOf { foco.esta(fila, i) } }
    ChipBuscarDibujo(t, aqui, Modifier.controlRaton(foco, fila, i, alElegir), icono, elegido, apagado, 34.dp, PuntosChip, RellenoChip)
}

/** Un chip de Buscar: el elegido, blanco; el enfocado, con su contorno separado (así también se ve en el blanco). */
@Composable
private fun ChipBuscarDibujo(t: String, enfocado: Boolean, modifier: Modifier, icono: ImageVector? = null, elegido: Boolean = false, apagado: Boolean = false, alto: Dp, puntos: Int, relleno: Dp) {
    val a by animateFloatAsState(if (enfocado) 1f else 0f, MovimientoCine.foco(), label = "chip")
    val tinta = if (elegido) Color(0xFF0D0D0D) else Color.White.copy(alpha = if (apagado && !enfocado) 0.62f else 0.94f)
    Row(
        modifier.contornoAfuera { a }.height(alto).clip(CircleShape).background(if (elegido) Color.White else if (enfocado) Color(0xFF4A4A4A) else FondoTecla).padding(horizontal = relleno),
        horizontalArrangement = Arrangement.spacedBy(7.5.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icono != null) AioIcono(icono, tinta, 14.dp)
        Texto(t, letra(puntos, FontWeight.SemiBold, tinta), sinCorte = true)
    }
}

/** El contorno blanco de lo enfocado, a 2 puntos de su orilla. */
private fun Modifier.contornoAfuera(radio: Dp? = null, a: () -> Float): Modifier = drawBehind {
    val f = a()
    if (f <= 0f) return@drawBehind
    val g = 2.5.dp.toPx(); val d = 2.dp.toPx() + g / 2
    drawRoundRect(
        Color.White.copy(alpha = f), Offset(-d, -d), Size(size.width + 2 * d, size.height + 2 * d),
        CornerRadius(if (radio == null) size.height / 2 + d else radio.toPx() + d), style = Stroke(g),
    )
}

/** Los filtros de lo encontrado. Los años salen de los resultados; los géneros y las calificaciones, de los datos de cada título. */
private fun filtrosDeResultados(f: FiltrosBuscar, datos: DatosResultados): List<ChipBuscar> = buildList {
    add(ChipBuscar(f.anio?.toString() ?: "Todos los años", f.anio != null) {
        val anios = (datos.titulos.mapNotNull { it.anioInicial } + listOfNotNull(f.anio)).distinct().sortedDescending()
        OpcionesMenu("Año", listOf(OpcionMenu("Todos los años", elegida = f.anio == null) { f.anio = null }) + anios.map { a -> OpcionMenu("$a", elegida = a == f.anio) { f.anio = a } }, clave = "anio")
    })
    add(ChipBuscar(f.genero ?: "Todos los géneros", f.genero != null) {
        val generos = (datos.titulos.flatMap { it.generos } + listOfNotNull(f.genero)).distinct().sorted()
        OpcionesMenu(
            "Género", listOf(OpcionMenu("Todos los géneros", elegida = f.genero == null) { f.genero = null }) + generos.map { g -> OpcionMenu(g, elegida = g == f.genero) { f.genero = g } },
            detalle = if (datos.leyendo) "Leyendo los géneros de los resultados…" else if (generos.isEmpty()) "Tus complementos no dicen el género de estos resultados." else null, clave = "genero",
        )
    })
    add(ChipBuscar(f.minimo?.let { "Calificación $it+" } ?: "Calificación", f.minimo != null) {
        OpcionesMenu("Calificación", listOf(OpcionMenu("Cualquiera", elegida = f.minimo == null) { f.minimo = null }) + (9 downTo 5).map { n -> OpcionMenu("$n o más", elegida = n == f.minimo) { f.minimo = n } }, clave = "minimo")
    })
    if (f.hayFiltros) add(ChipBuscar("Quitar filtros", usar = f::quitar))
}

private fun filtrosDescubrir(motor: MotorCine, d: VistaDescubrirCine): List<ChipBuscar> = listOfNotNull(
    d.tipo?.takeIf { d.tipos.isNotEmpty() }?.let { t -> ChipBuscar(nombreTipo(t)) { OpcionesMenu("Tipo", d.tipos.map { x -> OpcionMenu(nombreTipo(x), elegida = x == t) { motor.elegirTipoDescubrir(x) } }, clave = "tipo") } },
    d.catalogos.firstOrNull { it.first == d.catalogo }?.let { k -> ChipBuscar(k.second) { OpcionesMenu("Catálogo", d.catalogos.map { (id, n) -> OpcionMenu(n, elegida = id == k.first) { motor.elegirCatalogoDescubrir(id) } }, clave = "catalogo") } },
    if (d.generos.isEmpty()) null else ChipBuscar(d.genero ?: "Todos los géneros", d.genero != null) {
        OpcionesMenu(
            "Género", (if (d.generoObligado) emptyList() else listOf(OpcionMenu("Todos los géneros", elegida = d.genero == null) { motor.elegirGeneroDescubrir(null) })) +
                d.generos.map { g -> OpcionMenu(g, elegida = g == d.genero) { motor.elegirGeneroDescubrir(g) } }, clave = "generoDescubrir",
        )
    },
)

// ───────────── La columna de lo encontrado ─────────────

/** Descubrir (sin nada escrito): el catálogo elegido a la izquierda, en rejilla; al llegar al final se piden más. */
@Composable
private fun ColumnScope.ParteDescubrir(motor: MotorCine, d: VistaDescubrirCine, foco: EnfoqueFilas, m: MedidaRejilla, elegir: (Int) -> Unit) {
    Row(Modifier.padding(start = MedidasBuscar.Aire).height(40.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Texto(d.catalogos.firstOrNull { it.first == d.catalogo }?.second ?: "Descubrir", letra(32, FontWeight.ExtraBold), sinCorte = true)
        d.tipo?.let { Texto(listOfNotNull(nombreTipo(it), d.genero).joinToString(" · "), letra(20, FontWeight.SemiBold, Color(0xFF8A8A8A)), sinCorte = true) }
        if (d.titulos.isNotEmpty() && d.carga == EstadoCarga.Cargando) Cargando(Modifier.graphicsLayer { alpha = 0.7f }, 22.dp)
    }
    Box(Modifier.weight(1f).fillMaxWidth()) {
        when {
            d.titulos.isNotEmpty() -> RejillaBuscar(d.titulos, foco, FilasBuscar.Descubrir, m, Modifier.fillMaxSize(), alFinal = { if (d.hayMas) motor.masDeDescubrir() }, elegir)
            d.carga == EstadoCarga.Cargando -> Cargando(Modifier.align(Alignment.Center), 60.tv)
            else -> AvisoVacio("Nada que descubrir", d.mensaje)
        }
    }
}

@Composable
private fun RejillaBuscar(lista: List<TituloCine>, foco: EnfoqueFilas, fila: String, m: MedidaRejilla, modifier: Modifier, alFinal: () -> Unit = {}, elegir: (Int) -> Unit) {
    val i = foco.indice(fila).coerceIn(0, (lista.size - 1).coerceAtLeast(0))
    val enfocada = foco.fila == fila
    RejillaCine(
        lista.size, m.columnas, i, enfocada, m.ancho, m.alto, modifier, margen = MedidasBuscar.Aire, separacion = m.separacion, aireArriba = 14.dp, aireAbajo = 64.dp,
        seguir = !foco.porRaton, alArrastrar = foco::soltarVista, clave = { lista[it].clave }, alFinal = alFinal,
    ) { k ->
        Box(Modifier.controlRaton(foco, fila, k) { elegir(k) }, propagateMinConstraints = true) {
            TarjetaTitulo(lista[k].copy(apaisado = false), enfocada && k == i, ancho = m.ancho, alto = m.alto, escala = 1.05f)
        }
    }
}

@Composable
private fun ColumnScope.ParteResultados(
    motor: MotorCine, v: VistaBuscarCine, e: Encontrado, f: FiltrosBuscar, consulta: String, foco: EnfoqueFilas, alto: Dp, rejilla: MedidaRejilla, rejillaPersonas: MedidaRejilla, guardados: Int,
    elegir: (String, Int) -> Unit,
    sagas: List<com.aio.cine.franquicias.PortadaSaga> = emptyList(),
) {
    if (!e.hay) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (v.carga == EstadoCarga.Cargando) Cargando(Modifier.align(Alignment.Center), 60.tv) else AvisoVacio("Sin resultados para «$consulta»", v.mensaje)
        }
        return
    }
    Row(Modifier.padding(start = MedidasBuscar.Aire).height(40.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        FiltroBuscar.entries.forEachIndexed { i, x ->
            val aqui by remember(foco, i) { derivedStateOf { foco.esta(FilasBuscar.Tipos, i) } }
            ChipBuscarDibujo(x.titulo, aqui, Modifier.controlRaton(foco, FilasBuscar.Tipos, i) { elegir(FilasBuscar.Tipos, i) }, elegido = x == f.tipo, alto = 40.dp, puntos = 23, relleno = 20.dp)
        }
        Texto(
            when { v.carga == EstadoCarga.Cargando -> "Buscando…"; e.leyendo && f.piden -> "${cuantos(e.cuantos)} · leyendo datos…"; else -> cuantos(e.cuantos) },
            letra(20, FontWeight.SemiBold, Color(0xFF8A8A8A)), sinCorte = true,
        )
    }
    // el aire hace que lo que sube no quede pegado a las pestañas
    Box(Modifier.weight(1f).fillMaxWidth().padding(top = 6.dp)) {
        when {
            f.tipo == FiltroBuscar.Personas -> if (e.personas.isEmpty()) AvisoVacio("Ninguna persona se llama así", "Las personas se buscan en TMDB: necesita su clave en Configuración › Cuentas › Claves de servicios.") else RejillaPersonas(e.personas, foco, rejillaPersonas) { elegir(FilasBuscar.Personas, it) }
            f.tipo != FiltroBuscar.Todo -> if (e.rejilla.isEmpty()) SinCoincidencias(f, e) else RejillaBuscar(e.rejilla, foco, FilasBuscar.Resultados, rejilla, Modifier.fillMaxSize()) { elegir(FilasBuscar.Resultados, it) }
            e.titulos.isEmpty() && f.hayFiltros && e.personas.isEmpty() -> SinCoincidencias(f, e)
            else -> TodoLoEncontrado(motor, e, f, foco, alto - 46.dp, guardados, elegir, sagas)
        }
    }
}

private fun cuantos(n: Int) = "$n resultado${if (n == 1) "" else "s"}"

@Composable
private fun BoxScope.SinCoincidencias(f: FiltrosBuscar, e: Encontrado) {
    if (e.leyendo && f.piden) Cargando(Modifier.align(Alignment.Center), 60.tv)
    else if (f.hayFiltros) AvisoVacio("Ningún resultado pasa los filtros", "Cámbialos o quítalos con Y. Los títulos sin ese dato tampoco salen.")
    else AvisoVacio(if (f.tipo == FiltroBuscar.Series) "Ninguna serie" else "Ninguna película")
}

/** Todo: el mejor resultado con las personas al lado y, debajo, una fila de películas y otra de series. */
@Composable
private fun TodoLoEncontrado(
    motor: MotorCine, e: Encontrado, f: FiltrosBuscar, foco: EnfoqueFilas, alto: Dp, guardados: Int, elegir: (String, Int) -> Unit,
    sagas: List<com.aio.cine.franquicias.PortadaSaga> = emptyList(),
) {
    val secciones = buildList {
        add(SeccionPagina(FilasBuscar.Mejor, 8.dp) {
            Row(Modifier.padding(horizontal = MedidasBuscar.Aire).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                val altoPanel = if (e.personas.isEmpty()) 218.dp else 50.dp + 60.dp * e.personas.size.coerceAtLeast(3)
                if (e.mejor != null) TarjetaMejor(motor, e.mejor, foco, guardados, Modifier.weight(1f).height(altoPanel), elegir)
                else Box(Modifier.weight(1f).height(altoPanel)) { SinCoincidencias(f, e) }
                if (e.personas.isNotEmpty()) PanelPersonas(e.personas, foco, Modifier.width(280.dp).height(altoPanel)) { elegir(FilasBuscar.Personas, it) }
            }
        })
        if (sagas.isNotEmpty()) add(SeccionPagina(FilasBuscar.Sagas, 14.dp) { FilaSagasEncontradas(sagas, foco) { elegir(FilasBuscar.Sagas, it) } })
        if (e.peliculas.isNotEmpty()) add(SeccionPagina(FilasBuscar.Peliculas, 14.dp) { FilaEncontrada("Películas", e.peliculas, foco, FilasBuscar.Peliculas) { elegir(FilasBuscar.Peliculas, it) } })
        if (e.series.isNotEmpty()) add(SeccionPagina(FilasBuscar.Series, 14.dp) { FilaEncontrada("Series", e.series, foco, FilasBuscar.Series) { elegir(FilasBuscar.Series, it) } })
    }
    // baja solo lo necesario para que la fila enfocada se vea entera arriba de las pistas
    val margen = (alto - MedidasBuscar.AltoFila - 64.dp).coerceAtLeast(0.dp)
    PaginaSecciones(secciones, foco.fila.takeIf { it == FilasBuscar.Sagas || it == FilasBuscar.Peliculas || it == FilasBuscar.Series }, margen = margen, abajo = 64.dp, seguir = !foco.porRaton && foco.zonaDeAhora == ZonaResultados, alArrastrar = foco::soltarVista)
}

private fun Modifier.panelBuscar(fondo: Brush): Modifier = clip(RoundedCornerShape(18.dp)).background(fondo).border(1.dp, BordePanel, RoundedCornerShape(18.dp))

@Composable
private fun Rotulo(t: String) = Texto(t.uppercase(), texto(12.sp, FontWeight.ExtraBold, Color(0xFF99AAAA), espaciado = 0.96.sp), sinCorte = true)

/** El mejor resultado. Lo que falte (duración, calificación, sinopsis) se lee aparte y, si no hay, no se pone. */
@Composable
private fun TarjetaMejor(motor: MotorCine, encontrado: TituloCine, foco: EnfoqueFilas, guardados: Int, modifier: Modifier, elegir: (String, Int) -> Unit) {
    val t = androidx.compose.runtime.key(encontrado.clave) { motor.detalle(encontrado) }
    val verAqui by remember(foco) { derivedStateOf { foco.esta(FilasBuscar.Mejor, 0) } }
    val bibliotecaAqui by remember(foco) { derivedStateOf { foco.esta(FilasBuscar.Mejor, 1) } }
    val guardado = remember(t.id, guardados) { motor.enBiblioteca(t) }
    val fondo = remember(t.colorFondo) { Brush.horizontalGradient(listOf(androidx.compose.ui.graphics.lerp(FondoPanel, t.colorFondo, 0.14f), FondoPanel)) }
    Row(modifier.panelBuscar(fondo).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        Box(Modifier.size(124.dp, 184.dp).clickable(remember { MutableInteractionSource() }, null) { foco.enfocar(FilasBuscar.Mejor, 0, raton = true); elegir(FilasBuscar.Mejor, 0) }, propagateMinConstraints = true) {
            TarjetaTitulo(t.copy(apaisado = false), verAqui, ancho = 124.dp, alto = 184.dp, escala = 1.04f)
        }
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Rotulo("Mejor resultado")
            Texto(t.nombre, letra(37, FontWeight.ExtraBold), lineas = 2)
            val linea = listOfNotNull(
                if (t.esSerie) "Serie" else null, t.anio?.takeIf { it.isNotBlank() }, t.generos.take(2).joinToString(", ").ifBlank { null }, duracionCorta(t.duracion), t.nota?.takeIf { it > 0f }?.let { "★ ${t.calificacion}" },
            )
            if (linea.isNotEmpty()) Texto(linea.joinToString(" · "), letra(19, FontWeight.Medium, Color(0xFFBBBBBB)), lineas = 1)
            t.descripcion?.takeIf { it.isNotBlank() }?.let { Texto(it, letra(19, color = Color(0xFFCCCCCC), interlineado = 25), Modifier.widthIn(max = 440.dp), lineas = 3) }
            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BotonMejor("Ver ahora", AioIconos.Reproducir, verAqui, Modifier.controlRaton(foco, FilasBuscar.Mejor, 0) { elegir(FilasBuscar.Mejor, 0) })
                BotonMejor(if (guardado) "En tu biblioteca" else "Biblioteca", if (guardado) AioIconos.Palomita else AioIconos.Mas, bibliotecaAqui, Modifier.controlRaton(foco, FilasBuscar.Mejor, 1) { elegir(FilasBuscar.Mejor, 1) })
            }
        }
    }
}

@Composable
private fun BotonMejor(t: String, icono: ImageVector, enfocado: Boolean, modifier: Modifier) {
    val a by animateFloatAsState(if (enfocado) 1f else 0f, MovimientoCine.foco(), label = "boton")
    val tinta = androidx.compose.ui.graphics.lerp(Color.White, Color(0xFF0D0D0D), a)
    Row(
        modifier.height(40.dp).clip(CircleShape).drawBehind { drawRect(androidx.compose.ui.graphics.lerp(Color(0xFF333333), Color.White, a)) }.padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) { AioIcono(icono, tinta, 15.dp); Texto(t, letra(21, FontWeight.Bold, tinta), sinCorte = true) }
}

/** Las personas, al lado del mejor resultado. */
@Composable
private fun PanelPersonas(personas: List<PersonaCine>, foco: EnfoqueFilas, modifier: Modifier, elegir: (Int) -> Unit) {
    Column(modifier.panelBuscar(Brush.horizontalGradient(listOf(FondoPanel, FondoPanel))).padding(top = 16.dp)) {
        Box(Modifier.padding(start = 16.dp, bottom = 6.dp)) { Rotulo("Personas") }
        personas.forEachIndexed { i, p ->
            val aqui by remember(foco, i) { derivedStateOf { foco.esta(FilasBuscar.Personas, i) } }
            val tinta = if (aqui) Color(0xFF0D0D0D) else Color.White
            Row(
                Modifier.controlRaton(foco, FilasBuscar.Personas, i) { elegir(i) }.padding(horizontal = 8.dp).fillMaxWidth().height(60.dp).clip(RoundedCornerShape(14.dp))
                    .background(if (aqui) Color.White else Color.Transparent).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Retrato(p, 48.dp, 17)
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Texto(p.nombre, letra(21, FontWeight.Bold, tinta), lineas = 1)
                    p.papel?.takeIf { it.isNotBlank() }?.let { Texto(it, letra(17, FontWeight.Medium, if (aqui) Color(0xFF444444) else Color(0xFFAAAAAA)), lineas = 1) }
                }
            }
        }
    }
}

/** La foto en un círculo (o sus iniciales). La foto es un retrato: se ve la cara, no el centro. */
@Composable
private fun Retrato(p: PersonaCine, lado: Dp, puntos: Int) {
    Box(Modifier.size(lado).clip(CircleShape).background(colorDe(p.nombre, p.color)), contentAlignment = Alignment.Center) {
        Texto(p.nombre.split(' ').mapNotNull { it.firstOrNull() }.take(2).joinToString("").uppercase(), letra(puntos, FontWeight.Bold), sinCorte = true)
        p.foto?.takeIf { it.isNotBlank() }?.let { ImagenPortadaEscalada(it, lado, lado, Modifier.fillMaxSize()) }
    }
}

/** La pestaña Personas: todas, en rejilla. */
@Composable
private fun RejillaPersonas(personas: List<PersonaCine>, foco: EnfoqueFilas, m: MedidaRejilla, elegir: (Int) -> Unit) {
    val i = foco.indice(FilasBuscar.Personas).coerceIn(0, personas.lastIndex)
    val enfocada = foco.fila == FilasBuscar.Personas
    RejillaCine(
        personas.size, m.columnas, i, enfocada, m.ancho, m.alto, Modifier.fillMaxSize(), margen = MedidasBuscar.Aire, separacion = m.separacion, aireArriba = 18.dp, aireAbajo = 64.dp,
        seguir = !foco.porRaton, alArrastrar = foco::soltarVista,
    ) { k -> Box(Modifier.controlRaton(foco, FilasBuscar.Personas, k) { elegir(k) }, contentAlignment = Alignment.TopCenter) { PersonaTarjeta(personas[k], enfocada && k == i) } }
}

/** Una fila de lo encontrado: su nombre, el título enfocado, en cuál vas y sus pósteres (solo se componen los que se ven). */
@Composable
private fun FilaEncontrada(nombre: String, lista: List<TituloCine>, foco: EnfoqueFilas, fila: String, elegir: (Int) -> Unit) {
    val i = foco.indice(fila).coerceIn(0, lista.lastIndex)
    val enfocada = foco.fila == fila
    val anchos = remember(lista.size) { List(lista.size) { MedidasBuscar.AnchoPoster } }
    Column {
        Row(Modifier.padding(horizontal = MedidasBuscar.Aire).fillMaxWidth().height(26.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Texto(nombre, letra(27, FontWeight.ExtraBold), sinCorte = true)
            Box(Modifier.weight(1f)) {
                if (enfocada) lista[i].let { t -> Texto(listOfNotNull(t.nombre, t.anio?.takeIf { it.isNotBlank() }).joinToString(" · "), letra(20, FontWeight.Medium, Color(0xFFCCCCCC)), lineas = 1) }
            }
            Texto(if (enfocada) "${i + 1} de ${lista.size}" else cuantos(lista.size), letra(19, FontWeight.Medium, Color(0xFF8A8A8A)), sinCorte = true)
        }
        TiraCine(
            anchos, i, MedidasBuscar.AltoPoster, separacion = MedidasBuscar.Separacion, margen = MedidasBuscar.Aire, aire = 8.dp,
            alTocar = { k -> if (foco.esta(fila, k)) elegir(k) else { foco.enfocar(fila, k); SonidosNavegacion.mover() } },
            alPasar = { d -> foco.enfocar(fila, (i + d).coerceIn(0, lista.lastIndex)); SonidosNavegacion.mover() },
            alArrastrar = { k -> foco.llevar(fila, k) }, clave = { lista[it].clave }, anchoVisto = LocalAnchoCine.current - MedidasBuscar.Aire * 2,
        ) { k, _ -> TarjetaTitulo(lista[k].copy(apaisado = false), enfocada && k == i, ancho = MedidasBuscar.AnchoPoster, alto = MedidasBuscar.AltoPoster, escala = 1.05f) }
    }
}

/** Las sagas de lo buscado: la saga completa en una portada con su nombre; al elegirla se abre su mapa. */
@Composable
private fun FilaSagasEncontradas(lista: List<com.aio.cine.franquicias.PortadaSaga>, foco: EnfoqueFilas, elegir: (Int) -> Unit) {
    val fila = FilasBuscar.Sagas
    val i = foco.indice(fila).coerceIn(0, lista.lastIndex)
    val enfocada = foco.fila == fila
    val anchos = remember(lista.size) { List(lista.size) { MedidasBuscar.AnchoPoster } }
    Column {
        Row(Modifier.padding(horizontal = MedidasBuscar.Aire).fillMaxWidth().height(26.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Texto("Sagas", letra(27, FontWeight.ExtraBold), sinCorte = true)
            Box(Modifier.weight(1f)) {
                if (enfocada) lista[i].let { s -> Texto(listOf(s.pack.name, com.aio.cine.franquicias.lineaProgreso(s)).joinToString(" · "), letra(20, FontWeight.Medium, Color(0xFFCCCCCC)), lineas = 1) }
            }
            Texto(if (enfocada) "${i + 1} de ${lista.size}" else if (lista.size == 1) "1 saga" else "${lista.size} sagas", letra(19, FontWeight.Medium, Color(0xFF8A8A8A)), sinCorte = true)
        }
        TiraCine(
            anchos, i, MedidasBuscar.AltoPoster, separacion = MedidasBuscar.Separacion, margen = MedidasBuscar.Aire, aire = 8.dp,
            // un clic izquierdo abre el mapa al momento, como A; con el dedo, como en las demás filas
            alTocar = { k -> if (foco.esta(fila, k) || !com.aio.entrada.Toque.reciente()) { foco.enfocar(fila, k); elegir(k) } else { foco.enfocar(fila, k); SonidosNavegacion.mover() } },
            alPasar = { d -> foco.enfocar(fila, (i + d).coerceIn(0, lista.lastIndex)); SonidosNavegacion.mover() },
            alArrastrar = { k -> foco.llevar(fila, k) }, clave = { lista[it].pack.id }, anchoVisto = LocalAnchoCine.current - MedidasBuscar.Aire * 2,
        ) { k, _ -> com.aio.cine.franquicias.TarjetaSaga(lista[k], enfocada && k == i) }
    }
}

/** Las pistas: aparte, para que moverse por las teclas no vuelva a componer la pantalla. */
@Composable
private fun BoxScope.PistasBuscar(estado: EstadoCine, foco: EnfoqueFilas) {
    val fila by remember(foco) { derivedStateOf { FilasBuscar.de(foco.fila) } }
    val vacia by remember(estado) { derivedStateOf { estado.busqueda.isEmpty() } }
    val a = when (fila) {
        FilaPestanas -> "Entrar"
        FilasBuscar.Letras -> "Escribir"
        FilasBuscar.Caja -> "Usar tu teclado"
        FilasBuscar.Personas, FilasBuscar.Mejor, FilasBuscar.Peliculas, FilasBuscar.Series, FilasBuscar.Resultados, FilasBuscar.Descubrir -> "Abrir"
        FilasBuscar.Sagas -> "Ver el mapa"
        else -> "Elegir"
    }
    val conOpciones = fila in listOf(FilasBuscar.Mejor, FilasBuscar.Peliculas, FilasBuscar.Series, FilasBuscar.Resultados, FilasBuscar.Descubrir)
    val enTeclas = fila == FilasBuscar.Letras || fila == FilasBuscar.Caja
    PistasCine(
        remember(a, conOpciones, enTeclas, vacia) {
            listOfNotNull(
                Pista("A", a), Pista("X", "Teclado ↔ resultados"), Pista("Y", "Filtros"), if (conOpciones) Pista("Vista", "Más opciones") else null, Pista("LT", "/ RT Pestañas"),
                Pista("B", if (fila == FilaPestanas || (enTeclas && vacia)) "Menú" else if (enTeclas) "Limpiar" else "Atrás"),
            )
        },
    )
}
