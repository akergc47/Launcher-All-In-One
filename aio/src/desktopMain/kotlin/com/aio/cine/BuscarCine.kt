package com.aio.cine

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aio.entrada.Boton
import com.aio.entrada.TipoEvento
import com.aio.juegos.CampoTexto
import com.aio.shell.Pista
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.SonidosNavegacion
import com.aio.ui.Texto

/** Las filas de Buscar en el enfoque. */
internal object FilasBuscar {
    const val Letras = "letras"
    const val Recientes = "recientes"
    const val Filtros = "filtros"
    const val Personas = "personas"
    const val Resultados = "resultados"
    const val DescubrirFiltros = "descubrir:filtros"
    const val Descubrir = "descubrir"
}

/** Una tecla del renglón de letras. */
internal sealed interface TeclaCine {
    data class Letra(val c: String) : TeclaCine
    data object Numeros : TeclaCine
    data object Espacio : TeclaCine
    data object Borrar : TeclaCine
}

internal val LetrasBuscar: List<TeclaCine> = listOf(TeclaCine.Numeros, TeclaCine.Espacio) + "abcdefghijklmnñopqrstuvwxyz".map { TeclaCine.Letra(it.toString()) } + TeclaCine.Borrar
internal val NumerosBuscar: List<TeclaCine> = listOf(TeclaCine.Numeros, TeclaCine.Espacio) + "1234567890áéíóúü:-'&.".map { TeclaCine.Letra(it.toString()) } + TeclaCine.Borrar

private enum class FiltroBuscar(val titulo: String) { Todo("Todo"), Peliculas("Películas"), Series("Series"), Personas("Personas") }

/**
 * Buscar, como en la app de Apple TV: lo escrito arriba, el teclado de letras en un solo renglón (← → lo recorren, LB y RB
 * saltan de cinco en cinco, X borra; Y, o un clic en la caja, pasa a escribir: con el teclado en pantalla de AIO o con el físico), tus búsquedas
 * recientes y, debajo, Descubrir: un catálogo con sus filtros. Al escribir, los resultados en la misma rejilla y las personas.
 */
@Composable
internal fun BuscarCine(c: ContextoCine, foco: EnfoqueFilas) {
    val estado = c.estado
    var numeros by remember { mutableStateOf(false) }
    val teclas = if (numeros) NumerosBuscar else LetrasBuscar
    var filtro by remember { mutableStateOf(FiltroBuscar.Todo) }
    var texto by remember { mutableStateOf(estado.busqueda) }
    // se busca al dejar de escribir
    LaunchedEffect(estado.busqueda) { if (texto != estado.busqueda) { kotlinx.coroutines.delay(350); texto = estado.busqueda } }
    val buscando = texto.trim().length >= 2
    val v = c.motor.vistaBuscar(if (buscando) texto.trim() else "")
    val d = c.motor.vistaDescubrir()
    val columnas = columnasQueCaben(LocalAnchoCine.current)
    var menu by remember { mutableStateOf<OpcionesMenu?>(null) }
    val pedir = remember { FocusRequester() }
    // Y desde los resultados: la caja vuelve a estar en pantalla en el cuadro que sigue, y entonces recibe el teclado
    var cajaPedida by remember { mutableIntStateOf(0) }
    LaunchedEffect(cajaPedida) { if (cajaPedida > 0) { androidx.compose.runtime.withFrameNanos { }; runCatching { pedir.requestFocus() } } }
    val focoRaiz = com.aio.app.LocalFocoRaiz.current
    // escribiendo en la caja (con el teclado en pantalla o el físico): al irse a otra fila, el teclado vuelve a la pantalla
    val despachador = com.aio.entrada.LocalDespachador.current
    fun soltarCaja() { runCatching { focoRaiz?.requestFocus() } }
    LaunchedEffect(foco.fila) { if (despachador?.escribiendo == true && foco.fila != FilasBuscar.Letras) soltarCaja() }
    val titulos = remember(v.filas) { v.filas.flatMap { it.titulos }.distinctBy { it.clave } }
    val resultados = remember(titulos, filtro) {
        when (filtro) { FiltroBuscar.Todo -> titulos; FiltroBuscar.Peliculas -> titulos.filter { !it.esSerie }; FiltroBuscar.Series -> titulos.filter { it.esSerie }; FiltroBuscar.Personas -> emptyList() }
    }
    val personas = if (filtro == FiltroBuscar.Todo || filtro == FiltroBuscar.Personas) v.personas else emptyList()
    val filtros = FiltroBuscar.entries.filter { it != FiltroBuscar.Personas || v.personas.isNotEmpty() }
    val chipsDescubrir = filtrosDescubrir(c.motor, d)
    PonerFilas(
        foco,
        buildList {
            add(filaPestanas(estado))
            add(FilaFoco(FilasBuscar.Letras, teclas.size, entrada = 2))
            if (buscando) {
                if (titulos.isNotEmpty() || v.personas.isNotEmpty()) add(FilaFoco(FilasBuscar.Filtros, filtros.size, entrada = filtros.indexOf(filtro).coerceAtLeast(0), siempreEntrada = true))
                add(FilaFoco(FilasBuscar.Personas, personas.size))
                add(FilaFoco(FilasBuscar.Resultados, resultados.size, columnas))
            } else {
                if (v.recientes.isNotEmpty()) add(FilaFoco(FilasBuscar.Recientes, v.recientes.size + 1))
                add(FilaFoco(FilasBuscar.DescubrirFiltros, chipsDescubrir.size))
                add(FilaFoco(FilasBuscar.Descubrir, d.titulos.size, columnas))
            }
        },
        inicial = FilasBuscar.Letras,
    )
    fun escribir(t: TeclaCine) {
        when (t) {
            is TeclaCine.Letra -> estado.busqueda += t.c
            TeclaCine.Espacio -> if (estado.busqueda.isNotEmpty() && !estado.busqueda.endsWith(' ')) estado.busqueda += " "
            TeclaCine.Borrar -> estado.busqueda = estado.busqueda.dropLast(1)
            TeclaCine.Numeros -> { numeros = !numeros; foco.recordar(FilasBuscar.Letras, 0) }
        }
    }
    fun abrir(t: TituloCine) { if (buscando) c.motor.guardarBusqueda(texto.trim()); estado.abrirFicha(t) }
    fun elegir(fila: String, i: Int) {
        when (fila) {
            FilaPestanas -> elegirPestana(c, foco, i)
            FilasBuscar.Letras -> teclas.getOrNull(i)?.let(::escribir)
            FilasBuscar.Recientes -> v.recientes.getOrNull(i)?.let { estado.busqueda = it; texto = it } ?: c.motor.borrarBusquedas()
            FilasBuscar.Filtros -> filtros.getOrNull(i)?.let { filtro = it }
            FilasBuscar.Personas -> personas.getOrNull(i)?.let { c.motor.guardarBusqueda(texto.trim()); estado.abrir(PantallaCine.Persona(it)) }
            FilasBuscar.Resultados -> resultados.getOrNull(i)?.let(::abrir)
            FilasBuscar.DescubrirFiltros -> menu = chipsDescubrir.getOrNull(i)?.menu?.invoke()
            FilasBuscar.Descubrir -> d.titulos.getOrNull(i)?.let { estado.abrirFicha(it) }
        }
    }
    ManejarFilas(foco, activa = menu == null, alElegir = ::elegir) { e ->
        if (e.tipo != TipoEvento.Pulsar && e.boton != Boton.X) return@ManejarFilas false
        val fila = foco.fila ?: ""
        val i = foco.indice(fila)
        when (e.boton) {
            Boton.X -> when (fila) {
                FilasBuscar.Letras -> { if (estado.busqueda.isNotEmpty()) { escribir(TeclaCine.Borrar); SonidosNavegacion.mover() }; true }
                FilasBuscar.Resultados, FilasBuscar.Descubrir -> {
                    (if (fila == FilasBuscar.Resultados) resultados else d.titulos).getOrNull(i)?.takeIf { e.tipo == TipoEvento.Pulsar }?.let { menu = menuDeTitulo(c, it); SonidosNavegacion.elegir() }
                    true
                }
                else -> false
            }
            // Y: el teclado en pantalla de AIO (o el cursor, con un teclado físico)
            Boton.Y -> { foco.enfocar(FilasBuscar.Letras, foco.indice(FilasBuscar.Letras)); cajaPedida++; true }
            Boton.B -> when {
                despachador?.escribiendo == true -> { soltarCaja(); true }
                fila == FilaPestanas -> false
                // B: de los resultados a las letras; en las letras, borra lo escrito; sin nada escrito, el menú lateral
                fila != FilasBuscar.Letras -> { foco.enfocar(FilasBuscar.Letras, foco.indice(FilasBuscar.Letras)); true }
                estado.busqueda.isNotEmpty() -> { estado.busqueda = ""; texto = ""; true }
                else -> false
            }
            else -> false
        }
    }
    // con los resultados o el catálogo enfocados, lo de arriba (letras y recientes) se va para dejar lugar a la rejilla
    val enRejilla = foco.fila == FilasBuscar.Resultados || foco.fila == FilasBuscar.Descubrir || foco.fila == FilasBuscar.Personas
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(top = 160.tv)) {
            if (!enRejilla) {
                Escrito(estado, pedir, alTocar = { foco.enfocar(FilasBuscar.Letras, foco.indice(FilasBuscar.Letras)); cajaPedida++ }, alListo = ::soltarCaja)
                RenglonLetras(teclas, numeros, foco) { i -> elegir(FilasBuscar.Letras, i) }
                Box(Modifier.padding(start = 100.tv, end = 100.tv, top = 10.tv).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.35f)))
                if (!buscando && v.recientes.isNotEmpty()) Recientes(v.recientes, foco) { elegir(FilasBuscar.Recientes, it) }
            }
            if (buscando) ResultadosBuscar(v, texto.trim(), filtros, filtro, titulos.size, personas, resultados, foco, columnas, ::elegir)
            else ParteDescubrir(c.motor, d, chipsDescubrir, foco, columnas, ::elegir)
        }
        PistasCine(
            when (foco.fila) {
                FilaPestanas -> listOf(Pista("A", "Entrar"), Pista("LT", "/ RT Pestañas"), Pista("B", "Menú"))
                FilasBuscar.Letras -> listOf(Pista("A", "Escribir"), Pista("X", "Borrar"), Pista("Y", "Teclado en pantalla"), Pista("LB", "/ RB Saltar letras"), Pista("LT", "/ RT Pestañas"), Pista("B", if (estado.busqueda.isEmpty()) "Menú" else "Limpiar"))
                FilasBuscar.Resultados, FilasBuscar.Descubrir -> listOf(Pista("A", "Abrir"), Pista("X", "Más opciones"), Pista("Y", "Escribir"), Pista("LT", "/ RT Pestañas"), Pista("B", "Atrás"))
                else -> listOf(Pista("A", "Elegir"), Pista("Y", "Escribir"), Pista("LT", "/ RT Pestañas"), Pista("B", "Atrás"))
            },
        )
        menu?.let { m -> MenuCine(m) { menu = null } }
    }
}

/** La lupa y lo escrito (con el cursor). Es una caja de texto de verdad: el teclado físico y el de pantalla escriben aquí. */
@Composable
private fun Escrito(estado: EstadoCine, pedir: FocusRequester, alTocar: () -> Unit, alListo: () -> Unit) {
    Row(Modifier.padding(start = 100.tv, end = 100.tv).fillMaxWidth().height(60.tv).clickable(remember { MutableInteractionSource() }, null, onClick = alTocar), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.tv)) {
        AioIcono(com.aio.ui.conGrosor(AioIconos.Buscar, 2.5f), Color.White, 38.tv)
        val vacio = estado.busqueda.isEmpty()
        CampoTexto(
            estado.busqueda, estado.busqueda.ifEmpty { "Buscar películas, series y personas" },
            letra(38, FontWeight.Medium, Color.White.copy(alpha = if (vacio) 0.55f else 1f)),
            alCambiar = { estado.busqueda = it }, pedir = pedir, alEnter = alListo, etiquetaListo = "Buscar",
        )
        if (!vacio) Box(Modifier.width(3.tv).height(40.tv).background(Color.White.copy(alpha = 0.8f)))
    }
}

/** El teclado de letras en un renglón: la enfocada, en un círculo blanco. */
@Composable
private fun RenglonLetras(teclas: List<TeclaCine>, numeros: Boolean, foco: EnfoqueFilas, alElegir: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 86.tv, end = 86.tv, top = 14.tv), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        teclas.forEachIndexed { i, t ->
            val aqui = foco.esta(FilasBuscar.Letras, i)
            val m = Modifier.controlRaton(foco, FilasBuscar.Letras, i) { alElegir(i) }
            when (t) {
                is TeclaCine.Letra -> Box(m.size(52.tv).clip(CircleShape).background(if (aqui) Color.White else Color.Transparent), contentAlignment = Alignment.Center) {
                    Texto(t.c, letra(32, FontWeight.Medium, if (aqui) Color.Black else Color.White), sinCorte = true)
                }
                TeclaCine.Numeros -> TeclaAncha(if (numeros) "abc" else "123", null, aqui, m)
                TeclaCine.Espacio -> TeclaAncha("espacio", null, aqui, m)
                TeclaCine.Borrar -> TeclaAncha(null, IconosCine.BorrarLetra, aqui, m)
            }
        }
    }
}

@Composable
private fun TeclaAncha(t: String?, icono: ImageVector?, enfocada: Boolean, m: Modifier) {
    Box(m.height(44.tv).clip(CircleShape).background(Color.White.copy(alpha = if (enfocada) 1f else 0.2f)).padding(horizontal = 18.tv), contentAlignment = Alignment.Center) {
        val tinta = if (enfocada) Color.Black else Color.White
        if (icono != null) AioIcono(icono, tinta, 28.tv) else Texto(t ?: "", letra(20, FontWeight.Bold, tinta), sinCorte = true)
    }
}

@Composable
private fun Recientes(lista: List<String>, foco: EnfoqueFilas, alElegir: (Int) -> Unit) {
    Column(Modifier.padding(start = MargenRejilla, top = 24.tv), verticalArrangement = Arrangement.spacedBy(14.tv)) {
        Texto("Búsquedas recientes", letra(24, FontWeight.SemiBold, Color.White.copy(alpha = 0.85f)), sinCorte = true)
        Row(horizontalArrangement = Arrangement.spacedBy(12.tv), verticalAlignment = Alignment.CenterVertically) {
            lista.take(8).forEachIndexed { i, t ->
                ChipVidrio(t, foco.esta(FilasBuscar.Recientes, i), Modifier.controlRaton(foco, FilasBuscar.Recientes, i) { alElegir(i) }.widthIn(max = 320.tv), icono = AioIconos.Reiniciar, alto = 56.tv, puntos = 22, relleno = 24.tv)
            }
            ChipVidrio("Borrar", foco.esta(FilasBuscar.Recientes, lista.size), Modifier.controlRaton(foco, FilasBuscar.Recientes, lista.size) { alElegir(lista.size) }, icono = AioIconos.Basura, alto = 50.tv, puntos = 20, relleno = 22.tv)
        }
    }
}

/** Lo que se encontró: los chips Todo, Películas, Series y Personas, cuántos son, las personas y la rejilla. */
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.ResultadosBuscar(
    v: VistaBuscarCine, texto: String, filtros: List<FiltroBuscar>, filtro: FiltroBuscar, cuantos: Int, personas: List<PersonaCine>, resultados: List<TituloCine>,
    foco: EnfoqueFilas, columnas: Int, elegir: (String, Int) -> Unit,
) {
    if (cuantos == 0 && v.personas.isEmpty()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (v.carga == EstadoCarga.Cargando) Cargando(Modifier.align(Alignment.Center), 60.tv) else AvisoVacio("Sin resultados para «$texto»", v.mensaje)
        }
        return
    }
    Row(Modifier.padding(start = MargenRejilla, top = 22.tv), horizontalArrangement = Arrangement.spacedBy(16.tv), verticalAlignment = Alignment.CenterVertically) {
        filtros.forEachIndexed { i, f -> ChipVidrio(f.titulo, foco.esta(FilasBuscar.Filtros, i), Modifier.controlRaton(foco, FilasBuscar.Filtros, i) { elegir(FilasBuscar.Filtros, i) }, elegido = f == filtro) }
        Texto(if (v.carga == EstadoCarga.Cargando) "Buscando…" else "${resultados.size} resultado${if (resultados.size == 1) "" else "s"}", letra(22, FontWeight.Medium, Color.White.copy(alpha = 0.55f)), sinCorte = true)
    }
    if (personas.isNotEmpty() && (foco.fila != FilasBuscar.Resultados)) {
        val i = foco.indice(FilasBuscar.Personas)
        val anchos = remember(personas.size) { List(personas.size) { 220.tv } }
        TiraCine(
            anchos, i, 272.tv, Modifier.padding(top = 4.tv), separacion = 40.tv, margen = MargenRejilla - 16.tv, aire = 20.tv,
            alTocar = { k -> if (foco.esta(FilasBuscar.Personas, k)) elegir(FilasBuscar.Personas, k) else { foco.enfocar(FilasBuscar.Personas, k); SonidosNavegacion.mover() } },
            alPasar = { d -> foco.enfocar(FilasBuscar.Personas, (i + d).coerceIn(0, personas.lastIndex)); SonidosNavegacion.mover() },
            alArrastrar = { k -> foco.llevar(FilasBuscar.Personas, k) },
        ) { k, _ -> PersonaTarjeta(personas[k], foco.fila == FilasBuscar.Personas && k == i) }
    }
    if (resultados.isNotEmpty()) RejillaTitulos(resultados, foco, FilasBuscar.Resultados, columnas, Modifier.weight(1f)) { elegir(FilasBuscar.Resultados, it) }
}

/** Descubrir: el tipo, el catálogo y el género, y sus títulos (al llegar al final se piden más). */
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.ParteDescubrir(motor: MotorCine, d: VistaDescubrirCine, chips: List<FiltroChip>, foco: EnfoqueFilas, columnas: Int, elegir: (String, Int) -> Unit) {
    if (chips.isNotEmpty()) FilaFiltrosCine(chips, foco, FilasBuscar.DescubrirFiltros, Modifier.padding(start = MargenRejilla, top = 24.tv)) { elegir(FilasBuscar.DescubrirFiltros, it) }
    Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
        when {
            d.titulos.isNotEmpty() -> RejillaTitulos(d.titulos, foco, FilasBuscar.Descubrir, columnas, Modifier.fillMaxSize(), alFinal = { if (d.hayMas) motor.masDeDescubrir() }) { elegir(FilasBuscar.Descubrir, it) }
            d.carga == EstadoCarga.Cargando -> Cargando(Modifier.align(Alignment.Center), 60.tv)
            else -> AvisoVacio("Nada que descubrir", d.mensaje)
        }
        if (d.titulos.isNotEmpty() && d.carga == EstadoCarga.Cargando) Cargando(Modifier.align(Alignment.TopEnd).padding(top = 24.tv, end = MargenRejilla).graphicsLayer { alpha = 0.7f }, 34.tv)
    }
}

private fun filtrosDescubrir(motor: MotorCine, d: VistaDescubrirCine): List<FiltroChip> = listOfNotNull(
    d.tipo?.takeIf { d.tipos.isNotEmpty() }?.let { t -> FiltroChip(nombreTipo(t)) { OpcionesMenu("Tipo", d.tipos.map { x -> OpcionMenu(nombreTipo(x), elegida = x == t) { motor.elegirTipoDescubrir(x) } }) } },
    d.catalogos.firstOrNull { it.first == d.catalogo }?.let { k -> FiltroChip(k.second) { OpcionesMenu("Catálogo", d.catalogos.map { (id, n) -> OpcionMenu(n, elegida = id == k.first) { motor.elegirCatalogoDescubrir(id) } }) } },
    if (d.generos.isEmpty()) null else FiltroChip(d.genero ?: "Todos los géneros") {
        OpcionesMenu("Género", (if (d.generoObligado) emptyList() else listOf(OpcionMenu("Todos los géneros", elegida = d.genero == null) { motor.elegirGeneroDescubrir(null) })) + d.generos.map { g -> OpcionMenu(g, elegida = g == d.genero) { motor.elegirGeneroDescubrir(g) } })
    },
)
