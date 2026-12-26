package com.aio.cine

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aio.entrada.Boton
import com.aio.entrada.TipoEvento
import com.aio.shell.Pista
import com.aio.ui.AioIconos
import com.aio.ui.SonidosNavegacion
import com.aio.ui.Texto

private const val FilaSecciones = "secciones"
private const val FilaFiltros = "filtros"
internal const val FilaBiblioteca = "biblioteca"

/** Un filtro de la fila de chips: lo que dice y el menú que abre. */
internal class FiltroChip(val texto: String, val menu: () -> OpcionesMenu)

/**
 * La Biblioteca, como en la app de Apple TV: «Guardado» y los chips Ordenar, Grupo, Contenido, Género y Estado sobre la
 * rejilla de 7 pósteres. Donde allá está «Nube», aquí están la lista de Trakt (si está conectada) y las páginas de tus
 * colecciones y tus descargas. A abre la ficha y X, más opciones (y cambiar en qué va el título).
 */
@Composable
internal fun BibliotecaCine(c: ContextoCine, foco: EnfoqueFilas) {
    val v = c.motor.vistaBiblioteca()
    val f = c.estado.biblioteca
    val grupos = remember(v, f.tipo, f.genero, f.estado, f.orden, f.descendente, f.grupo) { f.aplicar(v) }
    val filtros = filtrosBiblioteca(v, f)
    val columnas = columnasQueCaben(LocalAnchoCine.current)
    var menu by remember { mutableStateOf<OpcionesMenu?>(null) }
    // de dónde sale lo guardado (se queda elegido) y las otras dos páginas (se abren)
    val secciones = listOfNotNull(
        SeccionChip("Guardado", v.origen == OrigenBiblioteca.Local) { c.motor.cambiarOrigenBiblioteca(OrigenBiblioteca.Local) },
        SeccionChip("Trakt", v.origen == OrigenBiblioteca.Trakt) { c.motor.cambiarOrigenBiblioteca(OrigenBiblioteca.Trakt) }.takeIf { v.traktConectado },
        SeccionChip("Colecciones", false) { c.estado.abrir(PantallaCine.Colecciones) },
        SeccionChip("Descargas", false) { c.estado.abrir(PantallaCine.Descargas) },
    )
    PonerFilas(
        foco,
        buildList {
            add(filaPestanas(c.estado))
            add(FilaFoco(FilaSecciones, secciones.size))
            if (v.titulos.isNotEmpty()) add(FilaFoco(FilaFiltros, filtros.size))
            grupos.forEachIndexed { n, g -> add(FilaFoco("$FilaBiblioteca$n", g.second.size, columnas)) }
        },
        inicial = if (v.titulos.isEmpty()) FilaSecciones else "${FilaBiblioteca}0",
    )
    fun titulo(fila: String?, i: Int) = fila?.takeIf { it.startsWith(FilaBiblioteca) }?.removePrefix(FilaBiblioteca)?.toIntOrNull()?.let { grupos.getOrNull(it)?.second?.getOrNull(i) }
    fun elegir(fila: String, i: Int) {
        when (fila) {
            FilaPestanas -> elegirPestana(c, foco, i)
            FilaSecciones -> secciones.getOrNull(i)?.hacer?.invoke()
            FilaFiltros -> menu = filtros.getOrNull(i)?.menu?.invoke()
            else -> titulo(fila, i)?.let { c.estado.abrirFicha(it) }
        }
    }
    ManejarFilas(foco, activa = menu == null, alElegir = ::elegir) { e ->
        if (e.tipo != TipoEvento.Pulsar) return@ManejarFilas false
        val fila = foco.fila ?: ""
        when (e.boton) {
            Boton.X -> titulo(fila, foco.indice(fila))?.let { t -> menu = menuDeBiblioteca(c, t, v); SonidosNavegacion.elegir(); true } ?: false
            // más abajo en la rejilla, B vuelve a la primera fila; ahí, el menú lateral
            Boton.B -> if (fila.startsWith(FilaBiblioteca) && (foco.indice(fila) >= columnas || fila != "${FilaBiblioteca}0")) { foco.enfocar("${FilaBiblioteca}0", 0); true } else false
            else -> false
        }
    }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(top = ArribaContenido)) {
            Texto("Biblioteca", letra(46, FontWeight.Bold), Modifier.padding(start = MargenRejilla), sinCorte = true)
            Row(Modifier.padding(start = MargenRejilla, top = 22.tv), horizontalArrangement = Arrangement.spacedBy(16.tv)) {
                secciones.forEachIndexed { i, s -> ChipVidrio(s.texto, foco.esta(FilaSecciones, i), Modifier.controlRaton(foco, FilaSecciones, i) { s.hacer() }, elegido = s.elegido, relleno = 32.tv) }
            }
            Guardados(v, grupos, filtros, foco, columnas, ::elegir)
        }
        PistasCine(
            when {
                foco.fila == FilaPestanas -> listOf(Pista("A", "Entrar"), Pista("LT", "/ RT Pestañas"), Pista("B", "Menú"))
                foco.fila == FilaSecciones || foco.fila == FilaFiltros -> listOf(Pista("A", "Elegir"), Pista("Y", "Buscar"), Pista("LT", "/ RT Pestañas"), Pista("B", "Menú"))
                else -> listOf(Pista("A", "Abrir"), Pista("X", "Más opciones"), Pista("Y", "Buscar"), Pista("LT", "/ RT Pestañas"), Pista("B", "Atrás"))
            },
        )
        menu?.let { m -> MenuCine(m) { menu = null } }
    }
}

/** Un chip de arriba de la Biblioteca. */
private class SeccionChip(val texto: String, val elegido: Boolean, val hacer: () -> Unit)

/** Los filtros y la rejilla (una por grupo, con su nombre). */
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.Guardados(
    v: VistaBibliotecaCine, grupos: List<Pair<String, List<TituloCine>>>, filtros: List<FiltroChip>, foco: EnfoqueFilas, columnas: Int, elegir: (String, Int) -> Unit,
) {
    if (v.titulos.isEmpty()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (v.carga == EstadoCarga.Cargando) Cargando(Modifier.align(Alignment.Center), 60.tv)
            else AvisoVacio(if (v.origen == OrigenBiblioteca.Trakt) "Tu lista de Trakt está vacía" else "Tu biblioteca está vacía", v.mensaje ?: "Aquí aparecen los títulos que agregas a tu biblioteca desde su ficha.")
        }
        return
    }
    FilaFiltrosCine(filtros, foco, FilaFiltros, Modifier.padding(start = MargenRejilla, top = 20.tv)) { elegir(FilaFiltros, it) }
    if (grupos.isEmpty()) { Box(Modifier.weight(1f).fillMaxWidth()) { AvisoVacio("Ningún título coincide", "Cambia los filtros o quítalos.") }; return }
    if (grupos.size == 1 && grupos[0].first.isEmpty()) {
        val lista = grupos[0].second
        RejillaTitulos(lista, foco, "${FilaBiblioteca}0", columnas, Modifier.weight(1f), v.estados) { elegir("${FilaBiblioteca}0", it) }
    } else {
        // agrupada: cada grupo es una sección con su propia rejilla
        val secciones = grupos.mapIndexed { n, (nombre, lista) ->
            val clave = "$FilaBiblioteca$n"
            SeccionPagina(clave, if (n == 0) 16.tv else 34.tv) {
                Column {
                    Texto(nombre, letra(28, FontWeight.SemiBold), Modifier.padding(start = MargenRejilla), sinCorte = true)
                    val filas = (lista.size + columnas - 1) / columnas
                    RejillaTitulos(lista, foco, clave, columnas, Modifier.height(18.dp + (MedidasCine.AltoPoster + MedidasCine.Separacion) * filas), v.estados, aireAbajo = 0.dp) { elegir(clave, it) }
                }
            }
        }
        Box(Modifier.weight(1f)) {
            val fila = foco.fila?.takeIf { it.startsWith(FilaBiblioteca) }
            // dentro de un grupo largo, la página sigue a la fila enfocada
            val extra = fila?.let { (foco.indice(it) / columnas) * (MedidasCine.AltoPoster.value + MedidasCine.Separacion.value) } ?: 0f
            PaginaSecciones(secciones, fila.takeIf { it != "${FilaBiblioteca}0" || extra > 0f }, margen = 20.tv - extra.dp, seguir = !foco.porRaton, alArrastrar = foco::soltarVista)
        }
    }
}

/** Una fila de chips que abren cada uno su menú. */
@Composable
internal fun FilaFiltrosCine(filtros: List<FiltroChip>, foco: EnfoqueFilas, fila: String, modifier: Modifier = Modifier, alElegir: (Int) -> Unit) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(16.tv)) {
        filtros.forEachIndexed { i, x -> ChipVidrio(x.texto, foco.esta(fila, i), Modifier.controlRaton(foco, fila, i) { alElegir(i) }, flecha = true) }
    }
}

/** La rejilla de pósteres de Biblioteca, Buscar y Descubrir: la enfocada crece y lleva el contorno. */
@Composable
internal fun RejillaTitulos(
    lista: List<TituloCine>, foco: EnfoqueFilas, fila: String, columnas: Int, modifier: Modifier, estados: Map<String, EstadoBiblioteca> = emptyMap(),
    aireAbajo: androidx.compose.ui.unit.Dp = 60.dp, alFinal: () -> Unit = {}, alElegir: (Int) -> Unit,
) {
    val i = foco.indice(fila).coerceIn(0, (lista.size - 1).coerceAtLeast(0))
    val enfocada = foco.fila == fila
    RejillaCine(
        lista.size, columnas, i, enfocada, MedidasCine.AnchoPoster, MedidasCine.AltoPoster, modifier, aireAbajo = aireAbajo,
        seguir = !foco.porRaton, alArrastrar = foco::soltarVista, clave = { lista[it].clave }, alFinal = alFinal,
    ) { k ->
        val t = lista[k]
        Box(Modifier.controlRaton(foco, fila, k) { alElegir(k) }, propagateMinConstraints = true) {
            TarjetaTitulo(
                t.copy(apaisado = false), enfocada && k == i, escala = 1.06f, visto = estados[t.clave] == EstadoBiblioteca.Completado,
                insignia = when (estados[t.clave]) { EstadoBiblioteca.Viendo -> "Viendo"; EstadoBiblioteca.EnPausa -> "En pausa"; else -> null },
            )
        }
    }
}

/** Los chips de la Biblioteca. Elegir otra vez el mismo orden le da la vuelta. */
private fun filtrosBiblioteca(v: VistaBibliotecaCine, f: FiltrosBiblioteca): List<FiltroChip> {
    fun <T> menu(titulo: String, opciones: List<Pair<T, String>>, elegida: T, poner: (T) -> Unit) =
        OpcionesMenu(titulo, opciones.map { (x, t) -> OpcionMenu(t, elegida = x == elegida) { poner(x) } })
    val generos = v.titulos.flatMap { it.generos }.distinct().sorted()
    val tipos = v.titulos.map { it.tipo }.distinct()
    val hay = v.titulos.map { v.estados[it.clave] ?: EstadoBiblioteca.Pendiente }.toSet()
    return listOfNotNull(
        FiltroChip("Ordenar: ${f.orden.titulo} ${if (f.descendente) "↓" else "↑"}") {
            menu("Ordenar por", OrdenBibliotecaCine.entries.map { it to it.titulo + if (it == f.orden) (if (f.descendente) "  ↓" else "  ↑") else "" }, f.orden) { o ->
                if (o == f.orden) f.descendente = !f.descendente else { f.orden = o; f.descendente = o != OrdenBibliotecaCine.Nombre }
            }
        },
        FiltroChip("Grupo: ${f.grupo.titulo}") { menu("Agrupar por", GrupoBibliotecaCine.entries.map { it to it.titulo }, f.grupo) { f.grupo = it } },
        FiltroChip("Contenido: ${f.tipo?.let(::nombreTipo) ?: "Todo"}") { menu("Contenido", listOf<Pair<String?, String>>(null to "Todo") + tipos.map { it to nombreTipo(it) }, f.tipo) { f.tipo = it } },
        if (generos.isEmpty()) null else FiltroChip("Género: ${f.genero ?: "Todo"}") { menu("Género", listOf<Pair<String?, String>>(null to "Todo") + generos.map { it to it }, f.genero) { f.genero = it } },
        if (hay.size < 2 && f.estado == null) null else FiltroChip("Estado: ${f.estado?.titulo ?: "Todo"}") {
            menu("Estado", listOf<Pair<EstadoBiblioteca?, String>>(null to "Todo") + EstadoBiblioteca.entries.map { it to it.titulo }, f.estado) { f.estado = it }
        },
    )
}

/** «Más opciones» en la Biblioteca: lo de siempre y en qué va el título. */
private fun menuDeBiblioteca(c: ContextoCine, t: TituloCine, v: VistaBibliotecaCine): OpcionesMenu {
    val m = menuDeTitulo(c, t)
    val actual = v.estados[t.clave] ?: EstadoBiblioteca.Pendiente
    return OpcionesMenu(m.titulo, m.opciones + EstadoBiblioteca.entries.map { e -> OpcionMenu(e.titulo, AioIconos.Etiqueta, elegida = e == actual) { c.motor.cambiarEstadoBiblioteca(t, e) } }, detalle = "Va en: ${actual.titulo}")
}
