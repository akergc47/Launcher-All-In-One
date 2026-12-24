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
 * El Inicio (el Carrusel) con lo de verdad. Con el control o el teclado: ←→ mueven el enfoque entre los juegos (con su
 * sonido); ↓ baja a los botones del juego enfocado (filtro, Jugar, Detalles, favorito), otro ↓ a la Biblioteca
 * (DeslizarInicioYBiblioteca) y ↑ regresa; A ve el juego o usa
 * el botón; Y abre el panel de filtros; B en los botones regresa al carrusel y en el carrusel abre el menú lateral (lo
 * hace la app). Si una serie de tu calendario estrena en dos días o menos, ← desde los botones va a ella: A abre su ficha en Cine y, con más de dos, ↑ va a «Ver más» (el Calendario). Con el panel abierto, la cruceta y A recorren sus chips, y B, Y o «Aplicar» lo cierran.
 */
@Composable
internal fun InicioVivo(
    estado: EstadoAio, motores: MotoresJuegos, juegos: EstadoJuegos,
    calendario: com.aio.cine.calendario.CalendarioCine? = null, alVerCalendario: () -> Unit = {}, alAbrirEstreno: (com.aio.cine.calendario.Estreno) -> Unit = {},
) {
    val motor = motores.biblioteca
    val c = estado.carrusel
    // como en la Biblioteca: sin ocultos ni juegos de tiendas apagadas, con las horas de Configuración › Juegos
    val p = motor.preferencias
    val todos = remember(motor.juegos, p?.tiendasApagadas, p?.appsComoJuegos, p?.horas) {
        motor.juegos.filter { !it.hidden && (p?.tiendaVisible(it) ?: true) }.map { it.aBiblioteca(p?.horas ?: com.aio.juegos.HorasJugadas.Combinar) }
    }
    val reales = todos.isNotEmpty()
    val visibles = remember(todos, c.mostrar, c.tiendas, c.generos, c.horas, c.orden) { c.aplicar(todos) }
    // sin juegos todavía, los de muestra (como en la ilustración); los filtros solo cambian tu biblioteca
    val carrusel = remember(visibles, reales) { if (reales) carruselReal(visibles) else MuestraCarrusel.juegos }
    val grupos = remember(todos, c.mostrar, c.tiendas, c.generos, c.horas, c.orden) { c.grupos(todos) }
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
    fun detalles() { enfocadoJuego?.id?.let { juegos.abrirFicha(it, carrusel.mapNotNull { j -> j.id }, OrigenFicha.Carrusel) } }
    // al pasar de juego en su página (LB / RB), el carrusel de atrás sigue al juego que se ve
    LaunchedEffect(juegos.ficha) {
        val id = juegos.ficha ?: return@LaunchedEffect
        if (juegos.origenFicha != OrigenFicha.Carrusel) return@LaunchedEffect
        val i = carrusel.indexOfFirst { it.id == id }
        if (i >= 0) { estado.enfocadoInicio = i; idFoco = id }
    }
    fun jugar() { enfocadoJuego?.id?.let { iniciarConStart(motores, juegos, it) } }
    fun favorito() { enfocadoJuego?.id?.let { id -> motor.ponerFavorito(id, !enfocadoJuego.favorito) } }
    val aviso = calendario?.takeIf { estado.generales.cineAvisoEstreno }?.let { avisoDelInicio(estado, it, alAbrirEstreno, alVerCalendario) }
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
        val acciones = AccionCarrusel.entries
        when (e.boton) {
            Boton.Izquierda, Boton.Derecha -> {
                val d = if (e.boton == Boton.Izquierda) -1 else 1
                if (c.zona == ZonaCarrusel.Juegos) mover(d, !pulsar)
                else if (c.zona == ZonaCarrusel.Acciones) {
                    val i = (c.accion.ordinal + d).coerceIn(0, acciones.lastIndex)
                    if (acciones[i] != c.accion) { c.accion = acciones[i]; SonidosNavegacion.mover() }
                    // a la izquierda del primer botón están las series por estrenarse
                    else if (d < 0 && aviso != null) { c.zona = ZonaCarrusel.Aviso; c.aviso = aviso.avisos.lastIndex; SonidosNavegacion.mover() }
                } else if (aviso != null) {
                    val i = c.aviso + d
                    if (c.aviso != VerMasAvisos && i in aviso.avisos.indices) { c.aviso = i; SonidosNavegacion.mover() }
                    else if (d > 0) { c.zona = ZonaCarrusel.Acciones; c.accion = AccionCarrusel.Filtro; SonidosNavegacion.mover() }
                }
                true
            }
            Boton.Abajo -> {
                if (c.zona == ZonaCarrusel.Aviso && c.aviso == VerMasAvisos) { c.aviso = 0; SonidosNavegacion.mover() }
                // más abajo de los botones está la Biblioteca (solo con un toque nuevo: mantener ↓ se detiene en Jugar)
                else if (c.zona != ZonaCarrusel.Juegos && pulsar) { SonidosNavegacion.mover(); estado.bajarABiblioteca(juegos) }
                else if (c.zona == ZonaCarrusel.Juegos && total > 0) { c.zona = ZonaCarrusel.Acciones; c.accion = AccionCarrusel.Jugar; SonidosNavegacion.mover() }
                true
            }
            Boton.Arriba -> {
                if (c.zona == ZonaCarrusel.Aviso && c.aviso != VerMasAvisos && aviso?.hayMas == true) { c.aviso = VerMasAvisos; SonidosNavegacion.mover() }
                else if (c.zona != ZonaCarrusel.Juegos) { c.zona = ZonaCarrusel.Juegos; SonidosNavegacion.mover() }
                true
            }
            Boton.A -> {
                if (pulsar) {
                    SonidosNavegacion.elegir()
                    when (c.zona) { ZonaCarrusel.Juegos -> detalles(); ZonaCarrusel.Acciones -> usar(c.accion); ZonaCarrusel.Aviso -> aviso?.let { a -> if (c.aviso == VerMasAvisos) a.alVerMas() else a.avisos.getOrNull(c.aviso)?.let(a.alAbrir) } }
                }
                true
            }
            Boton.Y -> { if (pulsar) abrirPanel(); true }
            Boton.B -> {
                // en los botones y en el estreno, B regresa al carrusel; en el carrusel pasa a la app (abre el menú lateral)
                if (c.zona == ZonaCarrusel.Juegos) return@ManejarEntrada false
                if (pulsar) { c.zona = ZonaCarrusel.Juegos; SonidosNavegacion.atras() }
                true
            }
            else -> false
        }
    }
    val acciones = remember(carrusel, f, total, grupos) {
        AccionesCarrusel(
            alEnfocar = { i -> c.zona = ZonaCarrusel.Juegos; enfocar(i) },
            alDetalles = ::detalles,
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
        InicioCarrusel(carrusel, f, grupos, estado = c, acciones = acciones, animar = true, aviso = aviso)
    }
}

/**
 * Las series de tu calendario que estrenan hoy, mañana o pasado mañana (hora de México), o null. Se revisa cada medio minuto: al
 * cambiar el día cambia la cuenta. La animación del día del estreno sale la primera vez que se ve el Inicio ese día; el día
 * se guarda en cuanto empieza.
 */
@Composable
private fun avisoDelInicio(estado: EstadoAio, calendario: com.aio.cine.calendario.CalendarioCine, alAbrir: (com.aio.cine.calendario.Estreno) -> Unit, alVerMas: () -> Unit): com.aio.inicio.AvisoInicio? {
    var ahora by remember(calendario) { mutableStateOf(calendario.ahora()) }
    LaunchedEffect(calendario) { while (true) { kotlinx.coroutines.delay(30_000); ahora = calendario.ahora() } }
    val hoy = com.aio.cine.calendario.diaEnMexico(ahora)
    val estrenos = calendario.datos.estrenos
    val avisos = remember(estrenos, hoy) { com.aio.cine.calendario.avisosDeEstreno(estrenos, ahora) }
    val a = avisos.firstOrNull() ?: return null
    val animar = remember(a.estreno.clave, hoy) { com.aio.cine.calendario.tocaAnimar(a, estado.generales.estrenoAnimado, ahora) }
    LaunchedEffect(a.estreno.clave, hoy) { if (animar) { estado.generales.estrenoAnimado = hoy; estado.guardar() } }
    val en24 = com.aio.cine.calendario.LocalHora24.current
    return remember(avisos, animar, en24) { com.aio.inicio.AvisoInicio(avisos.take(com.aio.inicio.AvisosEnInicio), avisos.size > com.aio.inicio.AvisosEnInicio, animar, en24, { alAbrir(it.estreno) }, alVerMas) }
}
