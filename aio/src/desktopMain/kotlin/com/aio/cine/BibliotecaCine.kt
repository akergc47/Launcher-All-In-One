package com.aio.cine

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.Boton
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.MapaEnfoque
import com.aio.entrada.TipoEvento
import com.aio.entrada.accion
import com.aio.shell.Pista
import com.aio.ui.AioColores
import com.aio.ui.AlinearCss
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.pesoCss
import com.aio.ui.texto
import kotlin.math.max

/** Clave de la cuadrícula de la Biblioteca en el mapa de enfoque. */
internal const val FilaBiblioteca = "biblioteca"

/**
 * Biblioteca de Cine (CineBiblioteca.dc.html): de este equipo o una lista de Trakt; tipo, orden, cuadrícula o filas y
 * los estados (Viendo, Pendiente de ver…). A abre la ficha, X cambia el estado, Vista lleva a los filtros.
 */
@Composable
internal fun BibliotecaCine(motor: MotorCine, estado: EstadoCine, mapa: MapaEnfoque) {
    val v = motor.vistaBiblioteca()
    val f = estado.biblioteca
    val acento = LocalAioTema.current.acento
    val estadoDe = { t: TituloCine -> v.estados[t.clave] ?: EstadoBiblioteca.Pendiente }
    val tipos = v.titulos.map { it.tipo }.distinct()
    val lista = v.titulos
        .filter { f.tipo == null || it.tipo == f.tipo }
        .filter { f.estado == null || estadoDe(it) == f.estado }
        .let { l ->
            when (f.orden) {
                OrdenBibliotecaCine.Recientes -> l
                OrdenBibliotecaCine.Nombre -> l.sortedBy { it.nombre.lowercase() }
                OrdenBibliotecaCine.Anio -> l.sortedByDescending { it.anio?.take(4) ?: "" }
            }
        }
    val cuentas = v.cuentas ?: EstadoBiblioteca.entries.associateWith { e -> v.titulos.count { estadoDe(it) == e } }
    // cuántos hay con el filtro (puede ser más de los que trae la lista, si aún se cargan)
    val totalFiltro = if (f.tipo == null) (f.estado?.let { cuentas[it] } ?: v.total) else lista.size
    val enfocado = (mapa.enfocado as? EnFila)?.takeIf { it.fila == FilaBiblioteca }?.i
    ManejarEntrada { e ->
        if (e.tipo != TipoEvento.Pulsar) return@ManejarEntrada false
        when (e.boton) {
            Boton.X -> {
                val t = enfocado?.let { lista.getOrNull(it) } ?: return@ManejarEntrada false
                val nuevo = estadoDe(t).siguiente
                motor.cambiarEstadoBiblioteca(t, nuevo)
                estado.aviso = "«${t.nombre}»: ${nuevo.titulo}"
                true
            }
            Boton.Vista -> { mapa.enfocado = "bib:tipo"; true }
            else -> false
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        CajaCss(Modifier.fillMaxSize()) {
            // columnas de 116 con al menos 18 entre ellas (repeat(10,116px) a 1440)
            val ancho = maxWidth.value - 64f - 8f
            val columnas = max(1, ((ancho + 18f) / (116f + 18f)).toInt())
            ColumnaCss(Modifier.fillMaxSize().padding(start = 32.dp, end = 32.dp, top = 6.dp), separacion = 10.dp) {
                FilaCss(separacion = 10.dp, envolver = true) {
                    Segmentado {
                        ChipCine(AnnotatedString(OrigenBiblioteca.Local.titulo), v.origen == OrigenBiblioteca.Local, "bib:local") { motor.cambiarOrigenBiblioteca(OrigenBiblioteca.Local) }
                        ChipCine(
                            if (v.traktConectado) AnnotatedString(OrigenBiblioteca.Trakt.titulo) else buildAnnotatedString {
                                append(OrigenBiblioteca.Trakt.titulo + " ")
                                withStyle(SpanStyle(color = AioColores.Apagado)) { append("· opcional") }
                            },
                            v.origen == OrigenBiblioteca.Trakt, "bib:trakt",
                        ) {
                            if (v.traktConectado) motor.cambiarOrigenBiblioteca(OrigenBiblioteca.Trakt)
                            else estado.aviso = "Para ver tus listas de Trakt, conéctalo en Configuración › Cine."
                        }
                    }
                    BotonCine((f.tipo?.let { nombreTipo(it) } ?: "Todos los tipos") + " ▾", "bib:tipo") {
                        val opciones = listOf<String?>(null) + tipos
                        f.tipo = opciones[(opciones.indexOf(f.tipo) + 1) % opciones.size]
                    }
                    BotonCine("Ordenar: ${f.orden.titulo} ▾", "bib:orden") {
                        f.orden = OrdenBibliotecaCine.entries[(f.orden.ordinal + 1) % OrdenBibliotecaCine.entries.size]
                    }
                    Segmentado {
                        val r = PaddingValues(vertical = 6.dp, horizontal = 10.dp)
                        ChipCine(AnnotatedString("Cuadrícula"), !f.enFilas, "bib:cuadricula", r) { f.enFilas = false }
                        ChipCine(AnnotatedString("Filas"), f.enFilas, "bib:filas", r) { f.enFilas = true }
                    }
                }
                FilaCss(separacion = 6.dp, envolver = true) {
                    ChipCine(AnnotatedString("Todo · ${v.total}"), f.estado == null, "bib:todo", fondoElegido = acento, colorElegido = Color.White) { f.estado = null }
                    EstadoBiblioteca.entries.forEach { e ->
                        ChipCine(AnnotatedString("${e.titulo} · ${cuentas[e] ?: 0}"), f.estado == e, "bib:${e.name}", fondoElegido = acento, colorElegido = Color.White) { f.estado = e }
                    }
                }
                FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
                    val origen = if (v.origen == OrigenBiblioteca.Local) " · guardados en este equipo, sin cuenta" else " · de tu lista de Trakt"
                    Texto("$totalFiltro títulos$origen", texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
                    if (enfocado != null && !f.enFilas) Texto(
                        posicionDe(enfocado / columnas + 1, totalFiltro, "· título ${enfocado + 1} de $totalFiltro").let { a ->
                            buildAnnotatedString { append("Fila "); append(a) }
                        },
                        texto(12.sp, FontWeight.Bold), sinCorte = true,
                    )
                }
                if (lista.isEmpty()) MensajeCine(
                    when {
                        v.carga == EstadoCarga.Cargando -> "Cargando tu biblioteca…"
                        v.titulos.isEmpty() -> v.mensaje ?: "Tu biblioteca está vacía. Agrega títulos desde su ficha o con X en el Inicio."
                        else -> "No hay títulos con este filtro."
                    },
                )
                else if (f.enFilas) ColumnaCss(Modifier.fillMaxWidth().pesoCss(1f).verticalScroll(rememberScrollState())) {
                    lista.groupBy { it.tipo }.forEach { (tipo, titulos) ->
                        EncabezadoFila(nombreTipo(tipo), AnnotatedString("${titulos.size} títulos"))
                        FilaDesplazable {
                            titulos.forEach { t ->
                                val i = lista.indexOf(t)
                                PortadaBiblioteca(t, i, estadoDe(t), mapa) { estado.abrirFicha(t) }
                            }
                        }
                    }
                    Box(Modifier.height(60.dp))
                } else ColumnaCss(
                    Modifier.fillMaxWidth().pesoCss(1f).verticalScroll(rememberScrollState()).padding(vertical = 6.dp, horizontal = 4.dp),
                    separacion = 20.dp,
                ) {
                    lista.chunked(columnas).forEach { fila ->
                        FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre, alinear = AlinearCss.Inicio) {
                            fila.forEach { t -> PortadaBiblioteca(t, lista.indexOf(t), estadoDe(t), mapa) { estado.abrirFicha(t) } }
                            repeat(columnas - fila.size) { Box(Modifier.size(116.dp, 164.dp)) }
                        }
                    }
                    Box(Modifier.height(48.dp))
                }
            }
            val filas = (totalFiltro + columnas - 1) / columnas
            CapasCine(
                listOf(
                    Pista("A", "Abrir"), Pista("X", "Cambiar estado"), Pista("Y", "Buscar"), Pista("View", "Filtros y orden"),
                    Pista("LT", "/ RT Pestañas de Cine"), Pista("B", "Atrás"),
                ),
                listOfNotNull("Cine", "Biblioteca", f.estado?.titulo ?: "Todo", enfocado?.let { "${it + 1} de $totalFiltro" }),
                riel = if (!f.enFilas && filas > 1) ((enfocado ?: 0) / columnas + 1) to filas else null,
                rielArriba = 400.dp,
            )
        }
    }
}

@Composable
private fun PortadaBiblioteca(t: TituloCine, i: Int, e: EstadoBiblioteca, mapa: MapaEnfoque, alAbrir: () -> Unit) {
    PortadaTitulo(
        t, EnFila(FilaBiblioteca, i), mapa,
        detalle = if (t.esSerie) "Serie" else t.anio?.takeIf { it.isNotBlank() },
        insignia = if (e == EstadoBiblioteca.Viendo) "Viendo" else null,
        alAbrir = alAbrir,
    )
}

/** «Películas», «Series»… para el «type» de Stremio. */
internal fun nombreTipo(tipo: String): String = when (tipo) {
    "movie" -> "Películas"
    "series" -> "Series"
    "tv" -> "TV"
    "anime" -> "Anime"
    "channel" -> "Canales"
    else -> tipo.replaceFirstChar { it.uppercase() }
}

/** Grupo de chips sobre fondo #141821 (radio 12, relleno 4, separación 4): Biblioteca/Trakt, Cuadrícula/Filas. */
@Composable
internal fun Segmentado(contenido: @Composable () -> Unit) {
    FilaCss(Modifier.clip(RoundedCornerShape(12.dp)).background(AioColores.Tarjeta).padding(4.dp), separacion = 4.dp, contenido = contenido)
}

/** «.chip» que se elige con A o clic (texto con partes apagadas si hace falta). */
@Composable
internal fun ChipCine(
    t: AnnotatedString,
    elegido: Boolean,
    clave: Any,
    relleno: PaddingValues = PaddingValues(vertical = 7.dp, horizontal = 13.dp),
    fondoElegido: Color = AioColores.Texto,
    colorElegido: Color = AioColores.Fondo,
    alElegir: () -> Unit,
) {
    com.aio.ui.Boton(
        Modifier.accion(clave, 999.dp, alElegir = alElegir),
        clase = "chip",
        fondo = if (elegido) fondoElegido else AioColores.Boton,
        forma = RoundedCornerShape(999.dp),
        relleno = relleno,
    ) {
        Texto(t, texto(13.sp, if (elegido) FontWeight.Bold else FontWeight.Normal, if (elegido) colorElegido else AioColores.TextoSecundario), sinCorte = true)
    }
}
