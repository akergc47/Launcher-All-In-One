package com.aio.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.aio.datos.MuestraCarrusel
import com.aio.entrada.Boton
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.ManejarMapa
import com.aio.entrada.TipoEvento
import com.aio.entrada.rememberMapaEnfoque
import com.aio.inicio.AccionCarrusel
import com.aio.inicio.AccionesCarrusel
import com.aio.inicio.InicioCarrusel
import com.aio.inicio.InicioConsola
import com.aio.inicio.TemaInicio
import com.aio.inicio.VerMasAvisos
import com.aio.inicio.ZonaCarrusel
import com.aio.juegos.EstadoJuegos
import com.aio.juegos.OrigenFicha
import com.aio.juegos.aBiblioteca
import com.aio.juegos.tiendaVisible
import com.aio.ui.SonidosNavegacion

/**
 * Lo más rápido que se repite un paso del carrusel al mantener una dirección (el teclado de Windows repite cada ~33 ms;
 * el control, cada 120 ms después de 400 ms). Así el carrusel avanza parejo, unas 8 portadas por segundo, y la
 * animación alcanza a verse.
 */
internal const val PasoMinimoCarruselMs = 110L

/** Lo mismo con la rueda del mouse (un panel táctil manda muchas vueltas seguidas). */
private const val PasoMinimoRuedaMs = 70L

/** El reloj del ritmo de repetición, en ms (las pruebas lo cambian por el de sus cuadros). */
internal var relojCarruselMs: () -> Long = { System.nanoTime() / 1_000_000L }

/**
 * El Inicio con lo de verdad, en el tema elegido ([TemaInicio]): los dos comparten los juegos, los filtros, el enfoque y los botones, y solo cambia
 * cómo se dibujan. Con el control o el teclado: ←→ mueven el enfoque entre los juegos (con su sonido); en Órbita ↓ baja a los botones del
 * juego enfocado (filtro, Jugar, Detalles, favorito) y ↑ regresa (igual en Galería), y en Brasa, que los tiene arriba, al revés; LB/RB pasan a las otras
 * pestañas de Juegos; A ve el juego o usa el botón; X abre su página con sus opciones; Y abre el panel de filtros; B en los botones regresa al carrusel y en el carrusel abre el menú lateral (lo
 * hace la app). Si una serie de tu calendario estrena en dos días o menos, desde la orilla de los botones se va a ella (← en Órbita, → en Brasa y Galería): A abre su ficha en Cine; ↑ ↓ pasan de una a otra y, con más de dos, a «Ver más» (el Calendario). Con el panel abierto, la cruceta y A recorren sus chips, y B, Y o «Aplicar» lo cierran.
 */
@Composable
internal fun InicioVivo(
    estado: EstadoAio, motores: MotoresJuegos, juegos: EstadoJuegos,
    calendario: com.aio.cine.calendario.CalendarioCine? = null, alVerCalendario: () -> Unit = {}, alAbrirEstreno: (com.aio.cine.calendario.Estreno) -> Unit = {},
) {
    val motor = motores.biblioteca
    val c = estado.carrusel
    val tema = estado.generales.temaInicio
    // como en la Biblioteca: sin juegos de tiendas apagadas, con las horas de Configuración › Juegos. Los ocultos los quita el filtro
    val p = motor.preferencias
    val todos = remember(motor.juegos, p?.tiendasApagadas, p?.appsComoJuegos, p?.horas) {
        motor.juegos.filter { p?.tiendaVisible(it) ?: true }.map { it.aBiblioteca(p?.horas ?: com.aio.juegos.HorasJugadas.Combinar) }
    }
    val reales = todos.isNotEmpty()
    val visibles = remember(todos, c.clave) { c.aplicar(todos) }
    // sin juegos todavía, los de muestra (como en la ilustración); los filtros solo cambian tu biblioteca
    val carrusel = remember(visibles, reales) { if (reales) carruselReal(visibles) else MuestraCarrusel.juegos }
    val grupos = remember(todos, c.clave) { c.grupos(todos) }
    val total = carrusel.size
    val f = estado.enfocadoInicio.coerceIn(0, (total - 1).coerceAtLeast(0))
    // al cambiar la lista (filtros, orden o un juego que abriste) el enfoque se queda en el mismo juego si sigue ahí
    var idFoco by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(carrusel) {
        val id = idFoco ?: return@LaunchedEffect
        val i = carrusel.indexOfFirst { it.id == id }
        estado.enfocadoInicio = if (i >= 0) i else estado.enfocadoInicio.coerceIn(0, (carrusel.size - 1).coerceAtLeast(0))
    }
    var ultimoPaso by remember { mutableLongStateOf(0L) }
    fun enfocar(i: Int) {
        val n = i.coerceIn(0, (total - 1).coerceAtLeast(0))
        if (n == estado.enfocadoInicio) return
        estado.enfocadoInicio = n
        idFoco = carrusel.getOrNull(n)?.id
        SonidosNavegacion.mover()
    }
    /** Un paso a la izquierda o a la derecha; [repetir]: la dirección se mantiene (con su ritmo medido). */
    fun mover(d: Int, repetir: Boolean, minimoMs: Long = PasoMinimoCarruselMs) {
        val ahora = relojCarruselMs()
        if (repetir && ahora - ultimoPaso < minimoMs) return
        ultimoPaso = ahora
        enfocar(estado.enfocadoInicio.coerceIn(0, (total - 1).coerceAtLeast(0)) + d)
    }
    val enfocadoJuego = carrusel.getOrNull(f)
    fun detalles(opciones: Boolean = false) { enfocadoJuego?.id?.let { juegos.abrirFicha(it, carrusel.mapNotNull { j -> j.id }, OrigenFicha.Carrusel, opciones) } }
    // al pasar de juego en su página (LB / RB), el carrusel de atrás sigue al juego que se ve
    LaunchedEffect(juegos.ficha) {
        val id = juegos.ficha ?: return@LaunchedEffect
        if (juegos.origenFicha != OrigenFicha.Carrusel) return@LaunchedEffect
        val i = carrusel.indexOfFirst { it.id == id }
        if (i >= 0) { estado.enfocadoInicio = i; idFoco = id }
    }
    fun jugar() { enfocadoJuego?.id?.let { iniciarConStart(motores, juegos, it) } }
    fun favorito() { enfocadoJuego?.id?.let { id -> motor.ponerFavorito(id, !enfocadoJuego.favorito) } }
    val aviso = calendario?.takeIf { estado.generales.cineAvisoEstreno }?.let { avisoDelInicio(it, alAbrirEstreno, alVerCalendario) }
    LaunchedEffect(aviso) {
        if (aviso == null) { if (c.zona == ZonaCarrusel.Aviso) c.zona = ZonaCarrusel.Juegos }
        else if (c.aviso == VerMasAvisos && !aviso.hayMas || c.aviso < VerMasAvisos && c.aviso > aviso.avisos.lastIndex) c.aviso = 0
    }
    val mapaPanel = rememberMapaEnfoque()
    fun abrirPanel() {
        c.panelAbierto = true
        mapaPanel.enfocado = "filtro:${grupos.first().titulo}:${grupos.first().opciones.first()}"
    }
    fun cerrarPanel() {
        c.panelAbierto = false
        mapaPanel.enfocado = null
    }
    fun usar(a: AccionCarrusel) = when (a) {
        AccionCarrusel.Filtro -> if (c.panelAbierto) cerrarPanel() else abrirPanel()
        AccionCarrusel.Jugar -> jugar()
        AccionCarrusel.Detalles -> detalles()
        AccionCarrusel.Favorito -> favorito()
    }
    // el panel de filtros: su mapa de enfoque (A elige un chip; B o Y lo cierran)
    ManejarMapa(mapaPanel, activa = c.panelAbierto) { e ->
        if (e.tipo == TipoEvento.Pulsar && (e.boton == Boton.B || e.boton == Boton.Y)) { cerrarPanel(); true } else false
    }
    ManejarEntrada(activo = !c.panelAbierto) { e ->
        if (!e.baja) return@ManejarEntrada false
        val pulsar = e.tipo == TipoEvento.Pulsar
        val acciones = tema.acciones
        // hacia dónde quedan los botones desde los juegos, y las series por estrenarse desde los botones
        val aBotones = if (tema.botonesArriba) Boton.Arriba else Boton.Abajo
        val aSeries = if (tema.seriesDerecha) 1 else -1
        // sin juegos a la vista solo queda el filtro
        fun aLosBotones() { c.zona = ZonaCarrusel.Acciones; c.accion = if (total > 0) AccionCarrusel.Jugar else AccionCarrusel.Filtro; SonidosNavegacion.mover() }
        fun aJuegos() { c.zona = ZonaCarrusel.Juegos; SonidosNavegacion.mover() }
        when (e.boton) {
            Boton.Izquierda, Boton.Derecha -> {
                val d = if (e.boton == Boton.Izquierda) -1 else 1
                if (c.zona == ZonaCarrusel.Juegos) mover(d, !pulsar)
                else if (c.zona == ZonaCarrusel.Acciones) {
                    val i = (acciones.indexOf(c.accion).coerceAtLeast(0) + d).coerceIn(0, acciones.lastIndex)
                    if (acciones[i] != c.accion) { c.accion = acciones[i]; SonidosNavegacion.mover() }
                    // más allá de la orilla de los botones están las series por estrenarse
                    else if (d == aSeries && aviso != null) { c.zona = ZonaCarrusel.Aviso; c.aviso = aviso.avisos.lastIndex; SonidosNavegacion.mover() }
                } else if (aviso != null) {
                    if (d != aSeries) { c.zona = ZonaCarrusel.Acciones; c.accion = AccionCarrusel.Filtro; SonidosNavegacion.mover() }
                }
                true
            }
            Boton.Abajo -> {
                // las series van una debajo de otra y, al final, «Ver más»
                val siguiente = if (c.zona != ZonaCarrusel.Aviso || aviso == null || c.aviso == VerMasAvisos) null else if (c.aviso < aviso.avisos.lastIndex) c.aviso + 1 else VerMasAvisos.takeIf { aviso.hayMas }
                if (siguiente != null) { c.aviso = siguiente; SonidosNavegacion.mover() }
                else if (c.zona == ZonaCarrusel.Juegos) { if (aBotones == Boton.Abajo) aLosBotones() }
                else if (tema.botonesArriba) aJuegos()
                true
            }
            Boton.Arriba -> {
                if (c.zona == ZonaCarrusel.Aviso && c.aviso > 0) { c.aviso = if (c.aviso == VerMasAvisos) aviso?.avisos?.lastIndex ?: 0 else c.aviso - 1; SonidosNavegacion.mover() }
                else if (c.zona == ZonaCarrusel.Juegos) { if (aBotones == Boton.Arriba) aLosBotones() }
                else if (!tema.botonesArriba) aJuegos()
                true
            }
            Boton.A -> {
                if (pulsar) {
                    SonidosNavegacion.elegir()
                    when (c.zona) { ZonaCarrusel.Juegos -> detalles(); ZonaCarrusel.Acciones -> usar(c.accion); ZonaCarrusel.Aviso -> aviso?.let { a -> if (c.aviso == VerMasAvisos) a.alVerMas() else a.avisos.getOrNull(c.aviso)?.let(a.alAbrir) } }
                }
                true
            }
            Boton.X -> { if (pulsar && enfocadoJuego?.id != null) { SonidosNavegacion.elegir(); detalles(opciones = true) }; true }
            Boton.Y -> { if (pulsar) abrirPanel(); true }
            Boton.LB, Boton.RB, Boton.LT, Boton.RT -> {
                val d = if (e.boton == Boton.LB || e.boton == Boton.LT) -1 else 1
                if (pulsar && estado.moverPestana(d, juegos, saltar = e.boton == Boton.LB || e.boton == Boton.RB)) SonidosNavegacion.mover()
                true
            }
            Boton.B -> {
                // en los botones y en el estreno, B regresa al carrusel; en el carrusel pasa a la app (abre el menú lateral)
                if (c.zona == ZonaCarrusel.Juegos) return@ManejarEntrada false
                if (pulsar) { c.zona = ZonaCarrusel.Juegos; SonidosNavegacion.atras() }
                true
            }
            else -> false
        }
    }
    // si el tema no tiene el botón donde estaba el enfoque (el corazón, en Brasa)
    LaunchedEffect(tema) { if (c.accion !in tema.acciones) c.accion = AccionCarrusel.Jugar }
    val acciones = remember(carrusel, f, total, grupos) {
        AccionesCarrusel(
            alEnfocar = { i -> c.zona = ZonaCarrusel.Juegos; enfocar(i) },
            alDetalles = { detalles() },
            alJugar = ::jugar,
            alFavorito = ::favorito,
            alFiltro = { usar(AccionCarrusel.Filtro) },
            alAlternar = { g, o -> c.alternar(g, o); SonidosNavegacion.elegir() },
            alQuitarFiltros = { c.quitarFiltros() },
            alAplicar = { cerrarPanel() },
            alRueda = { d -> mover(d, repetir = true, minimoMs = PasoMinimoRuedaMs) },
        )
    }
    CompositionLocalProvider(LocalMapaEnfoque provides mapaPanel) {
        val barra: @Composable () -> Unit = {
            com.aio.juegos.BarraPestanasJuegos(null, alElegir = { estado.irAPestana(it, juegos) }, conAgregar = juegos.agregar != null)
        }
        when (tema) {
            TemaInicio.Orbita -> InicioCarrusel(carrusel, f, grupos, estado = c, acciones = acciones, animar = true, aviso = aviso, barra = barra)
            TemaInicio.Brasa -> InicioConsola(carrusel, f, grupos, estado = c, acciones = acciones, animar = true, aviso = aviso, barra = barra)
            TemaInicio.Galeria -> com.aio.inicio.InicioGaleria(carrusel, f, grupos, estado = c, acciones = acciones, animar = true, aviso = aviso, barra = barra)
        }
    }
    com.aio.guias.PedirGuia(remember { com.aio.guias.Guias.inicioJuegos() }, lista = !juegos.conPagina && !estado.menuPrincipal && !estado.novedades.ventana && !c.panelAbierto)
}

/**
 * Las series de tu calendario que estrenan hoy, mañana o pasado mañana (hora de México), o null. Se revisa cada medio minuto: al
 * cambiar el día cambia la cuenta.
 */
@Composable
private fun avisoDelInicio(calendario: com.aio.cine.calendario.CalendarioCine, alAbrir: (com.aio.cine.calendario.Estreno) -> Unit, alVerMas: () -> Unit): com.aio.inicio.AvisoInicio? {
    var ahora by remember(calendario) { mutableStateOf(calendario.ahora()) }
    LaunchedEffect(calendario) { while (true) { kotlinx.coroutines.delay(30_000); val t = calendario.ahora(); if (com.aio.cine.calendario.diaEnMexico(t) != com.aio.cine.calendario.diaEnMexico(ahora)) ahora = t } }
    val hoy = com.aio.cine.calendario.diaEnMexico(ahora)
    val estrenos = calendario.datos.estrenos
    val avisos = remember(estrenos, hoy) { com.aio.cine.calendario.avisosDeEstreno(estrenos, ahora) }
    if (avisos.isEmpty()) return null
    val en24 = com.aio.cine.calendario.LocalHora24.current
    return remember(avisos, en24) { com.aio.inicio.AvisoInicio(avisos.take(com.aio.inicio.AvisosEnInicio), avisos.size > com.aio.inicio.AvisosEnInicio, en24, { alAbrir(it.estreno) }, alVerMas) }
}
