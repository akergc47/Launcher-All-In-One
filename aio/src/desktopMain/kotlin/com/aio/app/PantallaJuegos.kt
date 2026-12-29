package com.aio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.Boton
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.ManejarMapa
import com.aio.entrada.TipoEvento
import com.aio.entrada.rememberMapaEnfoque
import com.aio.juegos.CampoBusqueda
import com.aio.juegos.EstadisticasJuegos
import com.aio.juegos.EstadoEstadisticas
import com.aio.juegos.EstadoJuegos
import com.aio.juegos.BibliotecaJuegos
import com.aio.juegos.JuegoBiblioteca
import com.aio.juegos.OrigenFicha
import com.aio.juegos.PaginaJuegos
import com.aio.juegos.PestanaJuegos
import com.aio.juegos.aBiblioteca
import com.aio.juegos.enPortada
import com.aio.juegos.esApp
import com.aio.juegos.estadisticasDe
import com.aio.juegos.ordenDeBiblioteca
import com.aio.juegos.tiendaDe
import com.aio.juegos.tiendaVisible
import com.aio.shell.BarraBotones
import com.aio.shell.Seccion
import com.aio.ui.AioColores
import com.aio.ui.CajaCss
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.pesoCss
import com.aio.ui.texto

/** El foco de teclado de la ventana (para quitárselo a una caja de texto con B). */
val LocalFocoRaiz = staticCompositionLocalOf<FocusRequester?> { null }

/**
 * Juegos: Biblioteca (todos tus juegos, lo que se está jugando y lo último que jugaste primero, con su búsqueda), Descubrir (la tienda, por categorías),
 * Descargas (lo que bajaste y cuánto ocupa) y Estadísticas.
 */
@Composable
internal fun PantallaJuegos(app: EstadoAio, m: MotoresJuegos, estado: EstadoJuegos) {
    val p = m.preferencias
    val amigos = m.biblioteca.amigos
    val todos = remember(m.biblioteca.juegos, p.mostrarOcultos, p.horas, p.tiendasApagadas, p.appsComoJuegos, amigos.amigos, amigos.porJuego) {
        m.biblioteca.juegos.filter { (p.mostrarOcultos || !it.hidden) && p.tiendaVisible(it) }.map { it.aBiblioteca(p.horas, amigos.enPortada(it)) }
    }
    PestanasDeJuegos(app, m, estado, todos)
}

/** Jugar rápido sobre un juego (X en Juegos, RT en su página, Jugar en el Inicio): lo abre y encima se ve la animación de inicio elegida, con su sonido. */
internal fun iniciarConStart(m: MotoresJuegos, estado: EstadoJuegos, id: String) {
    if (m.biblioteca.juego(id) == null) return
    estado.iniciandoConStart = id
    m.biblioteca.jugar(id)
}

/** Encima de cualquier sección: la página del juego abierto (lo de atrás sigue ahí para volver con B al mismo lugar) y los avisos. */
@Composable
internal fun CapasDeJuegos(
    app: EstadoAio, m: MotoresJuegos, estado: EstadoJuegos, abrirEnlace: (String) -> Unit,
    /** Para la banda sonora de un juego (null: Música no está disponible). */
    musica: com.aio.musica.MotorMusica? = null,
    estadoMusica: com.aio.musica.EstadoMusica? = null,
) {
    // la página de un juego es del Inicio y de Juegos. Al ir a Música o a Cine por donde sea (el menú, el mini, la imagen en imagen) se
    // cierra: si no, las taparía y sus botones seguirían siendo de ella. También si el juego ya no está en la biblioteca
    val afuera = app.seccion == Seccion.Musica || app.seccion == Seccion.Cine
    val perdida = m.biblioteca.cargado && ((estado.ficha != null && m.biblioteca.juego(estado.ficha) == null) || (estado.iniciandoConStart != null && m.biblioteca.juego(estado.iniciandoConStart) == null))
    if (afuera || perdida) androidx.compose.runtime.SideEffect { estado.cerrarPaginas() }
    if (!afuera) m.biblioteca.juego(estado.ficha)?.let { g -> PantallaFicha(app, m, estado, g, musica, estadoMusica, abrirEnlace) }
    if (!afuera) estado.tienda?.takeIf { estado.ficha == null }?.let { j -> PantallaFichaTienda(app, m, estado, j, musica, estadoMusica, abrirEnlace) }
    if (app.seccion == Seccion.Juegos && estado.pestana == PestanaJuegos.Descargas) PreguntaBorrarViva(m, estado)
    estado.agregar?.takeIf { estado.lossless && !afuera }?.let { e -> PantallaLossless(m, estado, e) }
    if (app.seccion == Seccion.Juegos && estado.pestana == PestanaJuegos.Agregar) estado.agregar?.let { ExploradorDeAgregar(it) }
    if (!afuera) m.biblioteca.juego(estado.iniciandoConStart)?.let { g ->
        // «Reducir animaciones sin cargador»: sin cargador, se abre sin animación
        val reducir = remember(g.id) { m.reducirAnimaciones() }
        if (reducir) androidx.compose.runtime.SideEffect { estado.iniciandoConStart = null }
        else com.aio.juegos.AnimacionAlIniciar(m.preferencias.animacionInicio, g.title, m.preferencias.sonidosVolumen / 100f) { estado.iniciandoConStart = null }
    }
    estado.aviso?.let { Aviso(it, AioColores.Verde) { estado.aviso = null } }
    m.biblioteca.error?.let { Aviso(it, AioColores.Naranja) { m.biblioteca.error = null } }
}

/** Un aviso abajo al centro (5 s): verde lo que salió bien, naranja lo que falló. */
@Composable
private fun Aviso(texto: String, color: androidx.compose.ui.graphics.Color, alCerrar: () -> Unit) {
    LaunchedEffect(texto) { kotlinx.coroutines.delay(5000); alCerrar() }
    CajaCss(Modifier.absolutoCss(izquierda = 0.dp, derecha = 0.dp, abajo = 58.dp), alineacion = Alignment.BottomCenter) {
        com.aio.ui.Vidrio(radio = 18.dp) {
            com.aio.ui.FilaCss(Modifier.padding(vertical = 12.dp, horizontal = 18.dp), separacion = 12.dp) {
                com.aio.ui.AioIcono(com.aio.ui.AioIconos.Info, color, 20.dp)
                Texto(texto, texto(14.sp, FontWeight.Bold))
            }
        }
    }
}

/**
 * Las pestañas de Juegos con su mapa de enfoque: LB/RB cambian de pestaña, del Inicio a Estadísticas, y siguen a la sección de al lado (ver PestanasDeAio.kt); LT/RT también cambian,
 * sin salir de Juegos (en Agregar juegos, la imagen); X sobre una portada la abre con la animación de inicio; B sale de la caja de búsqueda o abre el menú lateral (de ahí se va a otra sección).
 */
@Composable
private fun PestanasDeJuegos(app: EstadoAio, m: MotoresJuegos, estado: EstadoJuegos, todos: List<JuegoBiblioteca>) {
    val mapa = rememberMapaEnfoque()
    val focoRaiz = LocalFocoRaiz.current
    val enBiblioteca = estado.pestana == PestanaJuegos.Biblioteca
    val enAgregar = estado.pestana == PestanaJuegos.Agregar
    // con la página de un juego encima, las pestañas no reciben botones
    val enDescubrir = estado.pestana == PestanaJuegos.Descubrir
    val enDescargas = estado.pestana == PestanaJuegos.Descargas
    val preguntando = enDescargas && estado.descargas.porBorrar != null
    val libre = !estado.conPagina && !preguntando && !estado.lossless && estado.iniciandoConStart == null
    // Buscar desde el menú lateral: el enfoque va a la caja de búsqueda (A escribe)
    LaunchedEffect(estado.pedirBusqueda, estado.pestana) {
        if (estado.pedirBusqueda && libre) { mapa.enfocado = "buscar"; estado.pedirBusqueda = false }
    }
    // al llegar a Biblioteca con LB o RB el enfoque va al primer juego; mientras carga se espera un poco
    LaunchedEffect(estado.enfocarPrimero, estado.pestana) {
        if (!estado.enfocarPrimero) return@LaunchedEffect
        if (!enBiblioteca) { estado.enfocarPrimero = false; return@LaunchedEffect }
        var listo = false
        repeat(60) { if (!listo && mapa.enfocado == null) { androidx.compose.runtime.withFrameNanos { }; listo = mapa.enfocarPrimero { it is String && it.startsWith("juego:") } } }
        if (!listo && mapa.enfocado == null) mapa.enfocarPrimero()
        estado.enfocarPrimero = false
    }
    // al pasar de juego en su página, la lista de atrás sigue al juego que se ve (al volver con B está ahí)
    LaunchedEffect(estado.ficha) { estado.ficha?.let { if (estado.origenFicha == OrigenFicha.Biblioteca) mapa.enfocado = "juego:$it" } }
    val pedirNombre = remember { FocusRequester() }
    val explorando = enAgregar && estado.agregar?.explorador != null
    // Agregar juegos: el enfoque empieza en «Elegir ejecutable» y, al elegir uno, sigue donde estaba
    LaunchedEffect(estado.pestana, estado.agregar?.actual?.ruta) {
        if (!enAgregar) return@LaunchedEffect
        repeat(3) { androidx.compose.runtime.withFrameNanos { } }
        if (mapa.enfocado == null) mapa.enfocado = "elegirExe"
    }
    ManejarMapa(mapa, activa = libre && !explorando) { e ->
        if (e.tipo != TipoEvento.Pulsar) return@ManejarMapa false
        when (e.boton) {
            Boton.LB, Boton.RB -> { if (app.moverPestana(if (e.boton == Boton.LB) -1 else 1, estado, saltar = true)) com.aio.ui.SonidosNavegacion.mover(); true }
            Boton.LT, Boton.RT -> {
                val d = if (e.boton == Boton.LT) -1 else 1
                // Agregar juegos: portada, fondo o logo
                if (enAgregar) { com.aio.ui.SonidosNavegacion.mover(); estado.agregar?.ui?.moverTipo(d) }
                else if (app.moverPestana(d, estado, saltar = false)) com.aio.ui.SonidosNavegacion.mover()
                true
            }
            Boton.Y -> {
                when {
                    enBiblioteca || enDescubrir || enDescargas -> mapa.enfocado = "buscar"
                    // Agregar juegos: Y escribe el nombre del que se ve
                    enAgregar && estado.agregar?.actual != null -> { mapa.enfocado = "nombre"; runCatching { pedirNombre.requestFocus() } }
                }
                true
            }
            Boton.X -> {
                val k = mapa.enfocado as? String
                when {
                    enBiblioteca && k != null && k.startsWith("juego:") -> iniciarConStart(m, estado, k.removePrefix("juego:"))
                    enDescubrir -> { com.aio.ui.SonidosNavegacion.mover(); irACategorias(estado, mapa) }
                    enDescargas -> {
                        val id = k?.takeIf { it.startsWith("descarga:") || it.startsWith("eliminar:") }?.substringAfter(':')
                        val d = estado.descargas.visibles().firstOrNull { it.id == id } ?: return@ManejarMapa false
                        com.aio.ui.SonidosNavegacion.elegir()
                        estado.descargas.preguntar(d)
                    }
                    // Agregar juegos: X busca otras 10 imágenes
                    enAgregar -> { com.aio.ui.SonidosNavegacion.elegir(); estado.agregar?.otrasImagenes() }
                    else -> return@ManejarMapa false
                }
                true
            }
            Boton.B -> {
                runCatching { focoRaiz?.requestFocus() }
                when {
                    // la edición sigue abierta: B solo regresa a la Biblioteca
                    enAgregar -> estado.pestana = PestanaJuegos.Biblioteca
                    enBiblioteca && estado.busqueda.isNotEmpty() -> { estado.busqueda = ""; mapa.enfocado = "buscar" }
                    enDescubrir && atrasEnDescubrir(estado, mapa) -> {}
                    enDescargas && estado.descargas.busqueda.isNotEmpty() -> { estado.descargas.busqueda = ""; mapa.enfocado = "buscar" }
                    else -> app.abrirMenuLateral()
                }
                true
            }
            else -> false
        }
    }
    CompositionLocalProvider(LocalMapaEnfoque provides mapa) {
        PaginaJuegos(estado.pestana, alElegirPestana = { app.irAPestana(it, estado) }, conAgregar = estado.agregar != null, final = when {
            enDescubrir -> ({ CampoBusqueda(estado.descubrir.busqueda, "Buscar juegos", { estado.descubrir.busqueda = it }, CajaDeArriba, alto = 32.dp) })
            enDescargas -> ({ CampoBusqueda(estado.descargas.busqueda, "Buscar descarga", { estado.descargas.busqueda = it }, CajaDeArriba, alto = 32.dp) })
            else -> null
        }) { mod ->
            when (estado.pestana) {
                PestanaJuegos.Biblioteca -> {
                    val motor = m.biblioteca
                    val ordenados = remember(todos, estado.busqueda, motor.abiertos) { ordenDeBiblioteca(todos, estado.busqueda, motor.abiertos) }
                    LaunchedEffect(estado.busqueda) { estado.puestas = com.aio.juegos.JuegosPorTanda }
                    val visibles = remember(ordenados, estado.puestas) { ordenados.take(estado.puestas) }
                    // las que se ven sin portada se buscan antes que las demás
                    val sinPortada = visibles.take(com.aio.juegos.JuegosPorTanda).filter { it.portada == null }.map { it.id }
                    LaunchedEffect(sinPortada) { if (sinPortada.isNotEmpty()) motor.priorizarPortadas(sinPortada) }
                    val aviso = when {
                        visibles.isNotEmpty() -> null
                        !motor.cargado -> "Leyendo tu biblioteca…"
                        estado.busqueda.isNotBlank() -> "Ninguno de tus juegos se llama así."
                        motor.buscando -> motor.estadoBusqueda ?: "Buscando tus juegos…"
                        else -> "No encontramos juegos en esta PC. Abre Steam, Epic u otra tienda e inicia sesión, o usa «Agregar juegos»."
                    }
                    com.aio.ui.ColumnaCss(mod) {
                        BibliotecaJuegos(
                            visibles, estado.busqueda, { estado.busqueda = it }, total = todos.size, hallados = ordenados.size, abiertos = motor.abiertos, modifier = Modifier.pesoCss(1f),
                            conTienda = m.preferencias.iconoTienda, conAmigos = m.preferencias.amigosEnPortada, aviso = aviso,
                            alAbrir = { estado.abrirFicha(it.id, ordenados.map { j -> j.id }, OrigenFicha.Biblioteca) },
                            alAgregar = { abrirAgregar(m, estado) }, alPonerMas = { if (estado.puestas < ordenados.size) estado.puestas += com.aio.juegos.JuegosPorTanda },
                        )
                        BarraBotones(com.aio.shell.PistasBiblioteca)
                    }
                }
                PestanaJuegos.Descubrir -> PestanaDescubrir(m, estado, mapa, libre && !app.menuPrincipal, mod)
                PestanaJuegos.Descargas -> PestanaDescargas(m, estado, mapa, libre && !app.menuPrincipal, mod)
                PestanaJuegos.Estadisticas -> com.aio.ui.ColumnaCss(mod) {
                    PestanaEstadisticas(m, estado.estadisticas, Modifier.pesoCss(1f))
                    BarraBotones(com.aio.shell.PistasEstadisticas)
                }
                PestanaJuegos.Agregar -> estado.agregar?.let { PestanaAgregar(app, m, estado, it, mod, pedirNombre) }
                    ?: androidx.compose.runtime.SideEffect { estado.pestana = PestanaJuegos.Biblioteca }
            }
        }
    }
}

/** Dónde va la caja de búsqueda de Descubrir y de Descargas: un poco abajo del centro de la barra, para no quedar detrás de la canción que se asoma en esa esquina. */
private val CajaDeArriba = Modifier.offset(y = 6.dp).width(230.dp)

/** Estadísticas con tu biblioteca y lo que AIO midió al jugar (se recalcula al cambiar algo). */
@Composable
private fun PestanaEstadisticas(m: MotoresJuegos, e: EstadoEstadisticas, mod: Modifier) {
    val mb = m.biblioteca
    if (!mb.cargado) {
        Box(mod.padding(48.dp), contentAlignment = Alignment.Center) {
            Texto("Leyendo tu biblioteca…", texto(16.sp, color = AioColores.Apagado))
        }
        return
    }
    val datos = remember(mb.juegos, mb.sesiones, e.periodo, e.tienda, e.orden, e.sesiones, e.menosJugados, e.masFalta, e.comunidad, e.peorTuyos, e.porJuego) {
        estadisticasDe(mb.juegos, mb.sesiones, e)
    }
    // las tiendas de tus juegos, en el orden de siempre (el chip pasa por cada una)
    val tiendas = remember(mb.juegos) {
        mb.juegos.filter { !it.hidden && !it.esApp }.map { tiendaDe(it.source) }.distinct().sortedBy { it.ordinal }.map { it.nombre }
    }
    EstadisticasJuegos(datos, e, mod, tiendas)
}
