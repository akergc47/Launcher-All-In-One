package com.aio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.datos.DatosInicio
import com.aio.datos.JuegoReciente
import com.aio.entrada.Boton
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.ManejarMapa
import com.aio.entrada.TipoEvento
import com.aio.entrada.rememberMapaEnfoque
import com.aio.inicio.InicioTema
import com.aio.juegos.AccionesBiblioteca
import com.aio.juegos.AccionesFicha
import com.aio.juegos.EstadoFicha
import com.aio.juegos.FichaJuego
import com.aio.juegos.fichaDe
import com.aio.juegos.motor.Game
import com.aio.ui.CajaCss
import com.aio.ui.absolutoCss
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.font.FontWeight
import com.aio.juegos.BibliotecaJuegos
import com.aio.juegos.EstadoJuegos
import com.aio.juegos.JuegoBiblioteca
import com.aio.juegos.MotorJuegos
import com.aio.juegos.PaginaJuegos
import com.aio.juegos.PestanaJuegos
import com.aio.juegos.VistaJuegos
import com.aio.juegos.aBiblioteca
import com.aio.juegos.textoHoras
import com.aio.shell.Seccion
import com.aio.temas.IdTema
import com.aio.temas.InicioMiniEnPantalla
import com.aio.ui.AioColores
import com.aio.ui.Texto
import com.aio.ui.texto

/** El foco de teclado de la ventana (para quitárselo a una caja de texto con B). */
val LocalFocoRaiz = staticCompositionLocalOf<FocusRequester?> { null }

/** Juegos: el inicio de Juegos con su tema o las pestañas (Biblioteca, Descubrir, Descargas, Estadísticas). */
@Composable
internal fun PantallaJuegos(app: EstadoAio, motor: MotorJuegos, estado: EstadoJuegos) {
    val todos = remember(motor.juegos) { motor.juegos.filter { !it.hidden }.map { it.aBiblioteca() } }
    when (estado.vista) {
        VistaJuegos.Inicio -> InicioDeJuegos(app, motor, estado, todos)
        VistaJuegos.Pestanas -> PestanasDeJuegos(motor, estado, todos)
    }
}

/**
 * Encima de cualquier sección: la página del juego abierto (lo de atrás sigue ahí para volver con B al mismo lugar) y
 * el aviso de algo que falló.
 */
@Composable
internal fun CapasDeJuegos(motor: MotorJuegos, estado: EstadoJuegos) {
    motor.juego(estado.ficha)?.let { g -> PantallaFicha(motor, estado, g) }
    motor.error?.let { AvisoError(it) { motor.error = null } }
}

/** La página de un juego con sus acciones de verdad. */
@Composable
private fun PantallaFicha(motor: MotorJuegos, estado: EstadoJuegos, g: Game) {
    val ficha = remember(g.id) { EstadoFicha(g.userRating ?: 0, g.favorite) }
    val datos = remember(g, motor.juegos, motor.sesiones) { fichaDe(g, motor.juegos, motor.sesiones) }
    FichaJuego(
        datos, ficha, Modifier.fillMaxSize(),
        AccionesFicha(
            alCerrar = { estado.ficha = null },
            alJugar = { ficha.iniciando = true; motor.jugar(g.id) },
            alCalificar = { motor.calificar(g.id, it) },
            alFavorito = { motor.ponerFavorito(g.id, it) },
            alAbrirCarpeta = { motor.abrirCarpeta(g.id) },
            alGuardarDatos = { motor.editar(g.id, it) },
            alAbrirSimilar = { estado.ficha = it.id },
        ),
    )
}

/** Aviso de algo que falló (abajo al centro, 5 s). */
@Composable
private fun AvisoError(texto: String, alCerrar: () -> Unit) {
    LaunchedEffect(texto) { kotlinx.coroutines.delay(5000); alCerrar() }
    CajaCss(Modifier.absolutoCss(izquierda = 0.dp, derecha = 0.dp, abajo = 58.dp), alineacion = Alignment.BottomCenter) {
        com.aio.ui.Vidrio(radio = 18.dp) {
            com.aio.ui.FilaCss(Modifier.padding(vertical = 12.dp, horizontal = 18.dp), separacion = 12.dp) {
                com.aio.ui.AioIcono(com.aio.ui.AioIconos.Info, AioColores.Naranja, 20.dp)
                Texto(texto, texto(14.sp, FontWeight.Bold))
            }
        }
    }
}

/** Los últimos juegos (los más recientes primero) como los dibujan los Inicios. */
internal fun recientesDe(todos: List<JuegoBiblioteca>, cuantos: Int = 8): List<JuegoReciente> =
    todos.sortedWith(compareByDescending<JuegoBiblioteca> { it.ultimaVez ?: 0L }.thenByDescending { it.minutos })
        .take(cuantos)
        .map { j ->
            JuegoReciente(
                nombre = j.nombre,
                horas = j.detalle,
                color = j.color,
                tienda = j.tienda,
                estado = if (j.instalado) "Instalado" else "No instalado",
                horasJugadas = if (j.esApp || j.minutos <= 0) j.detalle else "${textoHoras(j.minutos)} jugadas",
                estrellas = j.miCalificacion ?: 0,
                portada = j.portada,
                id = j.id,
            )
        }

/**
 * El inicio de Juegos: el tema de Juegos (de fábrica Aurora) con los últimos juegos y, al final, el cuadro de la
 * biblioteca. Izquierda/derecha mueven el enfoque; A juega (o abre la biblioteca); Y abre la biblioteca.
 */
@Composable
private fun InicioDeJuegos(app: EstadoAio, motor: MotorJuegos, estado: EstadoJuegos, todos: List<JuegoBiblioteca>) {
    val recientes = remember(todos) { recientesDe(todos) }
    val tope = recientes.size // el cuadro de la biblioteca
    val f = estado.enfocadoInicio.coerceIn(0, tope)
    ManejarEntrada { e ->
        if (!e.baja) return@ManejarEntrada false
        when (e.boton) {
            Boton.Izquierda -> { estado.enfocadoInicio = (f - 1).coerceAtLeast(0); true }
            Boton.Derecha -> { estado.enfocadoInicio = (f + 1).coerceAtMost(tope); true }
            Boton.A -> {
                if (e.tipo != TipoEvento.Pulsar) return@ManejarEntrada true
                val j = recientes.getOrNull(f)
                if (j?.id != null) estado.ficha = j.id else estado.abrirPestana(PestanaJuegos.Biblioteca)
                true
            }
            Boton.Y -> { if (e.tipo == TipoEvento.Pulsar) estado.abrirPestana(PestanaJuegos.Biblioteca); true }
            else -> false
        }
    }
    val tema = app.temaJuegos
    if (tema == IdTema.Aurora) {
        val datos = DatosInicio(
            recientes = recientes,
            totalBiblioteca = todos.size,
            seguirViendo = null,
            ultimaCancion = null,
            instalados = todos.count { it.instalado },
        )
        InicioTema(datos, enfocado = f, nombreTema = tema.nombre, seccion = Seccion.Juegos, conMultimedia = false)
    } else {
        InicioMiniEnPantalla(tema)
    }
}

/** Las pestañas de Juegos con su mapa de enfoque: LT/RT cambian de pestaña; B regresa al inicio de Juegos. */
@Composable
private fun PestanasDeJuegos(motor: MotorJuegos, estado: EstadoJuegos, todos: List<JuegoBiblioteca>) {
    val mapa = rememberMapaEnfoque()
    val focoRaiz = LocalFocoRaiz.current
    val b = estado.biblioteca
    ManejarMapa(mapa) { e ->
        if (e.tipo != TipoEvento.Pulsar) return@ManejarMapa false
        when (e.boton) {
            Boton.LT -> { estado.moverPestana(-1); true }
            Boton.RT -> { estado.moverPestana(1); true }
            Boton.Y -> { if (estado.pestana == PestanaJuegos.Biblioteca) b.panelAbierto = !b.panelAbierto; true }
            Boton.B -> {
                // primero sale de la caja de búsqueda; luego cierra el panel; luego regresa al inicio de Juegos
                runCatching { focoRaiz?.requestFocus() }
                when {
                    estado.pestana == PestanaJuegos.Biblioteca && b.panelAbierto -> b.panelAbierto = false
                    else -> estado.vista = VistaJuegos.Inicio
                }
                true
            }
            else -> false
        }
    }
    CompositionLocalProvider(LocalMapaEnfoque provides mapa) {
        PaginaJuegos(estado.pestana, alElegirPestana = { estado.pestana = it }) { m ->
            when (estado.pestana) {
                PestanaJuegos.Biblioteca -> {
                    val visibles = remember(todos, b.busqueda, b.mostrar, b.tiendas, b.categorias, b.tiempos, b.calificaciones, b.orden) { b.aplicar(todos) }
                    val aviso = when {
                        !motor.cargado -> "Leyendo tu biblioteca…"
                        todos.isEmpty() && motor.buscando -> motor.estadoBusqueda ?: "Buscando tus juegos…"
                        todos.isEmpty() -> "No encontramos juegos en esta PC. Abre Steam, Epic u otra tienda e inicia sesión, o usa «Agregar app»."
                        visibles.isEmpty() -> "Ningún juego coincide con estos filtros."
                        else -> null
                    }
                    BibliotecaJuegos(
                        b, visibles, visibles.size, m,
                        acciones = AccionesBiblioteca(alAbrir = { estado.ficha = it.id }),
                        aviso = aviso,
                    )
                }
                else -> Box(m.padding(48.dp), contentAlignment = Alignment.Center) {
                    Texto("${estado.pestana.titulo} llega en este mismo bloque (Juegos).", texto(16.sp, color = AioColores.Apagado))
                }
            }
        }
    }
}
