package com.aio.cine

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.Boton
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.MapaEnfoque
import com.aio.entrada.TipoEvento
import com.aio.entrada.accion
import com.aio.juegos.CampoTexto
import com.aio.shell.Pista
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.pesoCss
import com.aio.ui.tarjeta
import com.aio.ui.texto

/** Una tecla del teclado de Buscar en el mapa de enfoque. */
internal data class EnTecla(val t: String)

/** Una persona de los resultados en el mapa de enfoque. */
internal data class EnPersona(val i: Int)

/** Filtro de Buscar con Personas (si el motor las busca). */
private enum class FiltroBuscar(val titulo: String) { Todo("Todo"), Peliculas("Películas"), Series("Series"), Personas("Personas") }


/**
 * Buscar de Cine (CineBuscar.dc.html): la caja, el teclado de AIO y las búsquedas recientes a la izquierda; los
 * resultados por catálogo (y las personas) a la derecha. Y lleva al teclado; también sirve un teclado físico.
 */
@Composable
internal fun BuscarCine(motor: MotorCine, estado: EstadoCine, mapa: MapaEnfoque) {
    var filtro by remember { mutableStateOf(FiltroBuscar.Todo) }
    var persona by remember { mutableStateOf<PersonaCine?>(null) }
    // se busca al dejar de escribir
    var texto by remember { mutableStateOf(estado.busqueda) }
    LaunchedEffect(estado.busqueda) { kotlinx.coroutines.delay(350); texto = estado.busqueda; persona = null }
    val v = motor.vistaBuscar(texto, persona)
    val pedir = remember { FocusRequester() }
    val acento = LocalAioTema.current.acento
    var menu by remember { mutableStateOf<TituloCine?>(null) }
    // los catálogos según el filtro (una fila «Películas» puede traer alguna serie, como en los complementos)
    val filas = buildList {
        v.dePersona?.takeIf { it.titulos.isNotEmpty() }?.let { add(it) }
        v.filas.filter { f ->
            when (filtro) {
                FiltroBuscar.Todo -> true
                FiltroBuscar.Peliculas -> f.titulos.any { !it.esSerie }
                FiltroBuscar.Series -> f.titulos.any { it.esSerie }
                FiltroBuscar.Personas -> false
            }
        }.forEach { add(it) }
    }
    val enfocada = mapa.enfocado as? EnFila
    fun abrir(t: TituloCine) {
        if (texto.isNotBlank()) motor.guardarBusqueda(texto)
        estado.abrirFicha(t, "Buscar «$texto»")
    }
    fun escribir(t: String) {
        estado.busqueda = when (t) {
            "Borrar" -> estado.busqueda.dropLast(1)
            "Espacio" -> estado.busqueda + " "
            else -> estado.busqueda + t
        }
    }
    ManejarEntrada(menu == null) { e ->
        if (e.tipo != TipoEvento.Pulsar) return@ManejarEntrada false
        when (e.boton) {
            Boton.Y -> { mapa.enfocado = EnTecla("q"); true }
            Boton.X -> {
                val f = enfocada ?: return@ManejarEntrada false
                menu = filas.firstOrNull { it.clave == f.fila }?.titulos?.getOrNull(f.i)
                menu != null
            }
            else -> false
        }
    }
    CajaCss(Modifier.fillMaxSize()) {
        FilaCss(Modifier.fillMaxSize().padding(start = 32.dp, end = 32.dp, top = 6.dp), separacion = 24.dp, alinear = AlinearCss.Inicio) {
            ColumnaCss(Modifier.width(400.dp), separacion = 12.dp) {
                // la caja: con el color principal mientras se busca, el ícono, lo escrito y el cursor
                FilaCss(
                    Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF0F131A))
                        .border(1.dp, acento, RoundedCornerShape(12.dp))
                        .accion(ClaveCampo, 12.dp) { runCatching { pedir.requestFocus() } }.padding(horizontal = 15.dp),
                    separacion = 8.dp,
                ) {
                    AioIcono(AioIconos.Buscar, AioColores.TextoSecundario, 18.dp)
                    CampoTexto(
                        estado.busqueda, estado.busqueda.ifEmpty { "Busca películas, series y personas" },
                        texto(16.sp, color = if (estado.busqueda.isEmpty()) AioColores.Apagado else Color.White),
                        alCambiar = { estado.busqueda = it }, pedir = pedir, tecladoEnPantalla = false,
                    )
                    Box(Modifier.size(2.dp, 20.dp).background(Color.White))
                }
                TecladoAio(
                    alEscribir = { escribir(it) },
                    alListo = {
                        texto = estado.busqueda
                        if (texto.isNotBlank()) motor.guardarBusqueda(texto)
                        filas.firstOrNull()?.titulos?.firstOrNull()?.let { mapa.enfocado = EnFila(filas.first().clave, 0) }
                    },
                )
                Texto("Teclado de AIO: el mismo de toda la app. También puedes escribir con un teclado físico.", texto(12.sp, color = AioColores.Apagado))
                if (v.recientes.isNotEmpty()) {
                    SeccionTitulo("Búsquedas recientes")
                    FilaCss(separacion = 6.dp, envolver = true) {
                        v.recientes.forEach { r -> ChipCine(AnnotatedString(r), false, "reciente:$r") { estado.busqueda = r } }
                    }
                }
            }
            ColumnaCss(Modifier.pesoCss(1f).fillMaxSize().verticalScroll(rememberScrollState()), separacion = 4.dp) {
                FilaCss(separacion = 6.dp) {
                    FiltroBuscar.entries.filter { it != FiltroBuscar.Personas || v.personas.isNotEmpty() }.forEach { f ->
                        ChipCine(AnnotatedString(f.titulo), f == filtro, "filtro:${f.name}") { filtro = f }
                    }
                }
                filas.forEachIndexed { n, f ->
                    val pos = enfocada?.takeIf { it.fila == f.clave }
                    EncabezadoFila(
                        f.titulo,
                        pos?.let { posicionDe(it.i + 1, f.total) } ?: AnnotatedString("${f.total} resultado${if (f.total == 1) "" else "s"}"),
                        Modifier.padding(top = if (n == 0) 6.dp else 0.dp), derechaFuerte = pos != null,
                    )
                    val deSeries = f.titulos.all { it.esSerie }
                    FilaDesplazable {
                        f.titulos.forEachIndexed { i, t ->
                            val detalle = listOfNotNull(if (t.esSerie && !deSeries) "Serie" else null, t.anio?.takeIf { it.isNotBlank() }).joinToString(" · ").ifEmpty { null }
                            PortadaTitulo(t, EnFila(f.clave, i), mapa, detalle = detalle, insignia = null) { abrir(t) }
                        }
                    }
                }
                if ((filtro == FiltroBuscar.Todo || filtro == FiltroBuscar.Personas) && v.personas.isNotEmpty()) {
                    val pos = (mapa.enfocado as? EnPersona)?.i
                    EncabezadoFila(
                        "Personas",
                        pos?.let { posicionDe(it + 1, v.personas.size) } ?: AnnotatedString("${v.personas.size} resultado${if (v.personas.size == 1) "" else "s"}"),
                        derechaFuerte = pos != null,
                    )
                    FilaCss(Modifier.padding(vertical = 8.dp), separacion = 16.dp) {
                        v.personas.forEachIndexed { i, p -> PersonaCirculo(p, EnPersona(i)) { persona = p; filtro = FiltroBuscar.Todo } }
                    }
                }
                when {
                    texto.isBlank() -> MensajeCine("Escribe lo que buscas con el teclado de AIO (Y) o uno físico.")
                    v.carga == EstadoCarga.Cargando && filas.isEmpty() -> MensajeCine("Buscando «$texto»…")
                    filas.isEmpty() && v.personas.isEmpty() -> MensajeCine(v.mensaje ?: "No se encontró «$texto».")
                }
                Box(Modifier.height(60.dp))
            }
        }
        val ubicacion = buildList {
            add("Cine"); add(if (texto.isBlank()) "Buscar" else "Buscar «$texto»")
            enfocada?.let { e -> filas.firstOrNull { it.clave == e.fila }?.let { f -> add(f.titulo); add("${e.i + 1} de ${f.total}") } }
            (mapa.enfocado as? EnPersona)?.let { add("Personas"); add("${it.i + 1} de ${v.personas.size}") }
        }
        CapasCine(
            listOf(Pista("A", "Abrir"), Pista("X", "Más acciones"), Pista("Y", "Ir al teclado"), Pista("LT", "/ RT Pestañas de Cine"), Pista("B", "Atrás")),
            ubicacion,
        )
        menu?.let { t -> MenuAccionesTitulo(t, motor, estado, alCerrar = { menu = null }) }
    }
}

