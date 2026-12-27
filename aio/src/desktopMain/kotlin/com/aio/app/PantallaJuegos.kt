package com.aio.app

import com.aio.juegos.ResultadoInstalar
import com.aio.juegos.enPortada
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.aio.juegos.tiendaVisible
import com.aio.juegos.tiendaDe
import com.aio.juegos.esApp
import com.aio.juegos.estadisticasDe
import com.aio.juegos.EstadoEstadisticas
import com.aio.juegos.EstadisticasJuegos
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.Boton
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.ManejarMapa
import com.aio.entrada.TipoEvento
import com.aio.entrada.rememberMapaEnfoque
import com.aio.juegos.AccionesBiblioteca
import com.aio.shell.BarraBotones
import com.aio.ui.CajaCss
import com.aio.ui.absolutoCss
import com.aio.ui.pesoCss
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.font.FontWeight
import com.aio.juegos.BibliotecaJuegos
import com.aio.juegos.motor.SourceTrust
import com.aio.juegos.motor.EntryTag
import com.aio.juegos.motor.DownloadSourceParser
import com.aio.juegos.ResultadoBusqueda
import com.aio.juegos.MotorDescargas
import com.aio.juegos.ModoDescargas
import com.aio.juegos.FiltroBusqueda
import com.aio.juegos.FilaFuente
import com.aio.juegos.FilaDespues
import com.aio.juegos.FilaDescarga
import com.aio.juegos.EstadoFila
import com.aio.juegos.DescargasJuegos
import com.aio.juegos.AccionesDescargas
import com.aio.juegos.motor.DownloadState
import com.aio.juegos.motor.DownloadJob
import com.aio.juegos.DescargaDescubrir
import com.aio.juegos.claveOpcion
import com.aio.juegos.VistaCatalogo
import com.aio.juegos.OrigenFicha
import com.aio.juegos.claveOpcionMenu
import com.aio.juegos.OpcionDescarga
import com.aio.juegos.NombresCatalogo
import com.aio.juegos.JuegoCatalogo
import com.aio.juegos.EstadoDescarga
import com.aio.juegos.EnColaResumen
import com.aio.juegos.DescargaEnCurso
import com.aio.juegos.AccionesDescarga
import com.aio.juegos.EstadoJuegos
import com.aio.juegos.JuegoBiblioteca
import com.aio.juegos.PaginaJuegos
import com.aio.juegos.PestanaJuegos
import com.aio.juegos.aBiblioteca
import com.aio.shell.Seccion
import com.aio.ui.AioColores
import com.aio.ui.tapaElRaton
import com.aio.ui.Texto
import com.aio.ui.texto

/** El foco de teclado de la ventana (para quitárselo a una caja de texto con B). */
val LocalFocoRaiz = staticCompositionLocalOf<FocusRequester?> { null }

/** Juegos: abre directo en sus pestañas (Biblioteca, Descubrir, Descargas, Estadísticas). */
@Composable
internal fun PantallaJuegos(app: EstadoAio, m: MotoresJuegos, estado: EstadoJuegos, abrirEnlace: (String) -> Unit) {
    val p = m.preferencias
    val amigos = m.biblioteca.amigos
    val todos = remember(m.biblioteca.juegos, p.mostrarOcultos, p.horas, p.tiendasApagadas, p.appsComoJuegos, amigos.amigos, amigos.porJuego) {
        m.biblioteca.juegos.filter { (p.mostrarOcultos || !it.hidden) && p.tiendaVisible(it) }.map { it.aBiblioteca(p.horas, amigos.enPortada(it)) }
    }
    // lo de Configuración › Juegos que se ve en la Biblioteca; el tamaño se guarda al cambiarlo en cualquiera de los dos
    val b = estado.biblioteca
    b.conTienda = p.iconoTienda
    b.conAmigos = p.amigosEnPortada
    b.animadas = p.portadasAnimadas
    // las que se ven sin portada se buscan antes que las demás
    val sinPortada = remember(m) { LinkedHashSet<String>() }
    b.alVerSinPortada = { j -> if (sinPortada.add(j.id)) { while (sinPortada.size > 60) sinPortada.remove(sinPortada.first()); m.biblioteca.priorizarPortadas(sinPortada.toList().asReversed()) } }
    LaunchedEffect(p.tamano) { b.tamano = p.tamano }
    LaunchedEffect(b.tamano) { p.tamano = b.tamano }
    PestanasDeJuegos(app, m, estado, todos, abrirEnlace)
}

/** Jugar rápido sobre un juego (X en la Biblioteca, RT en su página, Jugar en el Inicio): lo abre y encima se ve la animación de inicio elegida, con su sonido. */
internal fun iniciarConStart(m: MotoresJuegos, estado: EstadoJuegos, id: String) {
    if (m.biblioteca.juego(id) == null) return
    estado.iniciandoConStart = id
    m.biblioteca.jugar(id)
}

/**
 * Encima de cualquier sección: la página del juego abierto (lo de atrás sigue ahí para volver con B al mismo lugar),
 * la página de descarga de un juego de Descubrir y los avisos.
 */
@Composable
internal fun CapasDeJuegos(
    app: EstadoAio, m: MotoresJuegos, estado: EstadoJuegos, abrirEnlace: (String) -> Unit,
    /** Para la banda sonora de un juego (null: Música no está disponible). */
    musica: com.aio.musica.MotorMusica? = null,
    estadoMusica: com.aio.musica.EstadoMusica? = null,
) {
    m.descubrir.juego(estado.descarga)?.let { j -> PantallaPaginaFuente(m, estado, j, abrirEnlace) }
    m.descubrir.juego(estado.fuentesDe)?.let { j -> PantallaDescarga(app, m, estado, j, abrirEnlace) }
    m.biblioteca.juego(estado.ficha)?.let { g -> PantallaFicha(app, m, estado, g, musica, estadoMusica) }
    estado.agregar?.takeIf { estado.lossless }?.let { e -> PantallaLossless(m, estado, e) }
    if (app.seccion == Seccion.Juegos && estado.pestana == PestanaJuegos.Agregar) estado.agregar?.let { ExploradorDeAgregar(it) }
    m.biblioteca.juego(estado.iniciandoConStart)?.let { g ->
        // «Reducir animaciones sin cargador»: sin cargador, se abre sin animación
        val reducir = remember(g.id) { m.reducirAnimaciones() }
        if (reducir) androidx.compose.runtime.SideEffect { estado.iniciandoConStart = null }
        else com.aio.juegos.AnimacionAlIniciar(m.preferencias.animacionInicio, g.title, m.preferencias.sonidosVolumen / 100f) { estado.iniciandoConStart = null }
    }
    estado.aviso?.let { Aviso(it, AioColores.Verde) { estado.aviso = null } }
    m.biblioteca.error?.let { Aviso(it, AioColores.Naranja) { m.biblioteca.error = null } }
}

/** Abre Juegos en una de sus pestañas (la barra de arriba de la página de descarga): cierra la página y va a esa pestaña. */
internal fun irAPestanaDeJuegos(app: EstadoAio, estado: EstadoJuegos, p: PestanaJuegos) {
    estado.ficha = null
    estado.descarga = null
    estado.fuentesDe = null
    estado.abrirPestana(p)
    app.seccion = Seccion.Juegos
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
 * Las pestañas de Juegos con su mapa de enfoque (menos Descubrir): LT/RT cambian de pestaña; LB/RB cambian el orden en la
 * Biblioteca; B sale de la caja de búsqueda, cierra el panel o el menú abierto y, si no hay nada
 * abierto, abre el menú lateral (de ahí se va a otra sección). X sobre una portada de la Biblioteca la abre con la
 * animación de inicio. El menú de orden se abre aparte: tiene su propio mapa (A elige, B cierra).
 */
@Composable
private fun PestanasDeJuegos(app: EstadoAio, m: MotoresJuegos, estado: EstadoJuegos, todos: List<JuegoBiblioteca>, abrirEnlace: (String) -> Unit) {
    // Descubrir tiene su propia pantalla completa (y su propio enfoque)
    if (estado.pestana == PestanaJuegos.Descubrir) { PestanaDescubrir(app, m, estado, abrirEnlace); return }
    val mapa = rememberMapaEnfoque()
    val mapaPanel = rememberMapaEnfoque()
    val focoRaiz = LocalFocoRaiz.current
    val b = estado.biblioteca
    val enBiblioteca = estado.pestana == PestanaJuegos.Biblioteca
    val menuBiblioteca = enBiblioteca && b.menuOrden
    // con la página de un juego o de descarga encima, las pestañas no reciben botones
    val libre = estado.ficha == null && estado.descarga == null && estado.fuentesDe == null && !estado.lossless && estado.iniciandoConStart == null
    val enAgregar = estado.pestana == PestanaJuegos.Agregar
    // Buscar desde el menú lateral: el enfoque va a la caja de búsqueda (A escribe)
    LaunchedEffect(estado.pedirBusqueda, estado.pestana) {
        if (estado.pedirBusqueda && libre) { mapa.enfocado = "buscar"; estado.pedirBusqueda = false }
    }
    // desde el Inicio (↓ más allá de Jugar): el enfoque va al primer juego; mientras carga la biblioteca se espera un poco
    LaunchedEffect(estado.enfocarPrimero) {
        if (!estado.enfocarPrimero) return@LaunchedEffect
        var listo = false
        repeat(60) { if (!listo && mapa.enfocado == null) { androidx.compose.runtime.withFrameNanos { }; listo = mapa.enfocarPrimero { it is String && it.startsWith("juego:") } } }
        if (!listo && mapa.enfocado == null) mapa.enfocarPrimero()
        estado.enfocarPrimero = false
    }
    // al pasar de juego en su página, la lista de atrás sigue al juego que se ve (al volver con B está ahí)
    LaunchedEffect(estado.ficha) { estado.ficha?.let { if (estado.origenFicha == OrigenFicha.Biblioteca) mapa.enfocado = "juego:$it" } }
    fun cerrarMenusDeOrden() {
        b.menuOrden = false
        runCatching { focoRaiz?.requestFocus() }
    }
    val pedirNombre = remember { FocusRequester() }
    val explorando = enAgregar && estado.agregar?.explorador != null
    // Agregar juegos: el enfoque empieza en «Elegir ejecutable» y, al elegir uno, sigue donde estaba
    LaunchedEffect(estado.pestana, estado.agregar?.actual?.ruta) {
        if (!enAgregar) return@LaunchedEffect
        repeat(3) { androidx.compose.runtime.withFrameNanos { } }
        if (mapa.enfocado == null) mapa.enfocado = "elegirExe"
    }
    ManejarMapa(mapa, activa = libre && !menuBiblioteca && !explorando) { e ->
        if (e.tipo != TipoEvento.Pulsar) return@ManejarMapa false
        when (e.boton) {
            // ↑ en lo más alto de la Biblioteca: el Inicio baja otra vez (con un toque nuevo: mantener ↑ se detiene aquí)
            Boton.Arriba -> if (enBiblioteca && mapa.enfocado != null) { com.aio.ui.SonidosNavegacion.mover(); app.subirAInicio(); true } else false
            Boton.LT -> { estado.moverPestana(-1); true }
            Boton.RT -> { estado.moverPestana(1); true }
            Boton.LB, Boton.RB -> {
                val dir = if (e.boton == Boton.LB) -1 else 1
                when {
                    enBiblioteca -> b.moverOrden(dir)
                    // Agregar juegos: portada, fondo o logo
                    enAgregar -> { estado.agregar?.ui?.moverTipo(dir); com.aio.ui.SonidosNavegacion.mover() }
                    else -> return@ManejarMapa false
                }
                true
            }
            Boton.Y -> {
                when (estado.pestana) {
                    PestanaJuegos.Biblioteca -> { b.menuOrden = false; b.panelAbierto = !b.panelAbierto }
                    // Descargas: Y va a la búsqueda
                    PestanaJuegos.Descargas -> {
                        estado.descargas.abierta = null
                        estado.descargas.instaladores = emptyList()
                        estado.descargas.modo = ModoDescargas.Buscar
                        mapa.enfocado = "buscarDescargas"
                        runCatching { estado.descargas.pedirBusqueda.requestFocus() }
                    }
                    // Agregar juegos: Y escribe el nombre del que se ve
                    PestanaJuegos.Agregar -> if (estado.agregar?.actual != null) { mapa.enfocado = "nombre"; runCatching { pedirNombre.requestFocus() } }
                    else -> {}
                }
                true
            }
            Boton.X -> {
                val k = mapa.enfocado as? String
                when (estado.pestana) {
                    // Biblioteca: X abre el juego enfocado con la animación de inicio (antes era Start)
                    PestanaJuegos.Biblioteca ->
                        if (k != null && k.startsWith("juego:")) iniciarConStart(m, estado, k.removePrefix("juego:")) else return@ManejarMapa false
                    // Descargas: X abre o cierra los detalles del archivo enfocado
                    PestanaJuegos.Descargas -> if (k != null && k.startsWith("resultado:")) {
                        val id = k.removePrefix("resultado:").substringBefore(':')
                        estado.descargas.detalle = if (estado.descargas.detalle == id) null else id
                    }
                    // Agregar juegos: X busca otras 10 imágenes
                    PestanaJuegos.Agregar -> { com.aio.ui.SonidosNavegacion.elegir(); estado.agregar?.otrasImagenes() }
                    else -> return@ManejarMapa false
                }
                true
            }
            Boton.B -> {
                runCatching { focoRaiz?.requestFocus() }
                // Descargas: B regresa de las acciones a la fila
                if (estado.pestana == PestanaJuegos.Descargas) estado.descargas.regresar()?.let { k -> mapa.permite = null; mapa.enfocado = k; return@ManejarMapa true }
                when {
                    estado.pestana == PestanaJuegos.Biblioteca && b.panelAbierto -> b.panelAbierto = false
                    // la edición sigue abierta: B solo regresa a la Biblioteca
                    enAgregar -> estado.pestana = PestanaJuegos.Biblioteca
                    else -> app.abrirMenuLateral()
                }
                true
            }
            else -> false
        }
    }
    // el menú de orden de la Biblioteca: su mapa (A elige, B cierra)
    ManejarMapa(mapaPanel, activa = libre && menuBiblioteca) { e ->
        if (e.tipo == TipoEvento.Pulsar && e.boton == Boton.B) {
            cerrarMenusDeOrden()
            mapaPanel.enfocado = null
            mapa.enfocado = "orden"
            true
        } else false
    }
    // al abrir el menú de orden el enfoque queda en el orden que está puesto
    LaunchedEffect(b.menuOrden) { if (b.menuOrden) mapaPanel.enfocado = claveOpcionMenu(b.orden.name) }
    CompositionLocalProvider(LocalMapaEnfoque provides mapa) {
        PaginaJuegos(estado.pestana, alElegirPestana = { estado.pestana = it }, conAgregar = estado.agregar != null) { mod ->
            when (estado.pestana) {
                PestanaJuegos.Biblioteca -> {
                    val visibles = remember(todos, b.busqueda, b.mostrar, b.tiendas, b.categorias, b.tiempos, b.calificaciones, b.orden) { b.aplicar(todos) }
                    val motor = m.biblioteca
                    val aviso = when {
                        !motor.cargado -> "Leyendo tu biblioteca…"
                        todos.isEmpty() && motor.buscando -> motor.estadoBusqueda ?: "Buscando tus juegos…"
                        todos.isEmpty() -> "No encontramos juegos en esta PC. Abre Steam, Epic u otra tienda e inicia sesión, o usa «Agregar juegos»."
                        visibles.isEmpty() -> "Ningún juego coincide con estos filtros."
                        else -> null
                    }
                    com.aio.ui.ColumnaCss(mod) {
                        BibliotecaJuegos(
                            b, visibles, visibles.size, Modifier.pesoCss(1f),
                            acciones = AccionesBiblioteca(
                                alAbrir = { estado.abrirFicha(it.id, visibles.map { j -> j.id }, OrigenFicha.Biblioteca) },
                                alAgregarApp = { abrirAgregar(m, estado) },
                            ),
                            aviso = aviso,
                            mapaMenu = mapaPanel,
                        )
                        BarraBotones(com.aio.shell.PistasBiblioteca)
                    }
                }
                PestanaJuegos.Descubrir -> {}
                PestanaJuegos.Descargas -> PestanaDescargas(app, m, estado, mod)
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

/** La página de descarga de un juego de Descubrir, con la cola de verdad. */
@Composable
private fun PantallaDescarga(app: EstadoAio, m: MotoresJuegos, estado: EstadoJuegos, j: JuegoCatalogo, abrirEnlace: (String) -> Unit) {
    val md = m.descubrir
    // LB / RB: el juego de al lado de la lista de Descubrir (con su orden y filtros); la página entra desde ese lado
    var direccion by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val anterior = estado.juegoAlLado(j.clave, -1)?.takeIf { md.juego(it) != null }
    val siguiente = estado.juegoAlLado(j.clave, 1)?.takeIf { md.juego(it) != null }
    fun pasarA(id: String?, d: Int) {
        if (id == null) return
        direccion = d
        estado.fuentesDe = id
        estado.descarga = id
        com.aio.ui.SonidosNavegacion.mover()
    }
    val dl = m.descargas
    val e = remember(j.clave) { EstadoDescarga() }
    val mapa = rememberMapaEnfoque()
    val mapaFiltro = rememberMapaEnfoque()
    val focoRaiz = LocalFocoRaiz.current
    val base = remember(j, md.datos[j.clave], dl.carpetaJuegos) { VistaCatalogo.descarga(j, md.datos[j.clave], dl.carpetaJuegos) }
    val favorito = j.clave in md.favoritos
    val actual = dl.actual
    val datos = base.copy(
        descargando = actual?.let { DescargaEnCurso(it.title, it.progress, textoAvance(it), pausada = it.state == DownloadState.PAUSED) },
        cola = dl.enCola.map { EnColaResumen(it.title, it.bytesTotal?.let { b -> NombresCatalogo.peso(b) } ?: "—") },
    )
    val vistas = e.aplicar(datos.opciones)
    LaunchedEffect(j.clave) { vistas.firstOrNull()?.let { mapa.enfocado = claveOpcion(it) } }
    fun enfocada(): OpcionDescarga? {
        val k = mapa.enfocado as? String ?: return null
        return vistas.firstOrNull { o -> val c = claveOpcion(o); k == c || k.startsWith("$c:") }
    }
    fun descargar(o: OpcionDescarga, primero: Boolean) {
        val uri = o.enlaces.firstOrNull() ?: run { estado.aviso = "Esa fuente no trae un enlace."; return }
        dl.agregar("${datos.nombre} · ${o.fuente}", j.clave, o.id.substringBeforeLast(':'), uri, primero)
        estado.aviso = if (primero) "Descargando ${datos.nombre} desde ${o.fuente}." else "${datos.nombre} quedó en la cola."
    }
    val acciones = AccionesDescarga(
        alVolver = { estado.fuentesDe = null },
        alDescargar = { descargar(it, true) },
        alEnCola = { descargar(it, false) },
        alDespues = { o ->
            o.enlaces.firstOrNull()?.let { dl.guardarParaDespues("${datos.nombre} · ${o.fuente}", j.clave, o.id.substringBeforeLast(':'), it, null) }
            estado.aviso = "${datos.nombre} quedó en «Descargar después»."
        },
        alDetalles = {
            md.datos[j.clave]?.takeIf { !it.sinSteam && it.appId.isNotBlank() }?.let { abrirEnlace("https://store.steampowered.com/app/${it.appId}/") }
                ?: run { estado.aviso = "${datos.nombre} no tiene página en Steam." }
        },
        alSimilares = {
            val t = VistaCatalogo.tarjeta(j, md.datos[j.clave], null)
            estado.descubrir.quitarFiltros()
            estado.descubrir.generos = t.generos
            estado.fuentesDe = null; estado.descarga = null
            estado.descubrir.abrirVerMas()
            estado.abrirPestana(PestanaJuegos.Descubrir)
        },
        alFavorito = { md.alternarFavorito(j.clave) },
        alPausar = { actual?.let { if (it.state == DownloadState.PAUSED) dl.reanudar(it.id) else dl.pausar(it.id) } },
        alCancelar = { actual?.let { dl.cancelar(it.id) } },
        alVerCola = { estado.fuentesDe = null; estado.descarga = null; estado.abrirPestana(PestanaJuegos.Descargas) },
        alAnterior = if (anterior != null) ({ pasarA(anterior, -1) }) else null,
        alSiguiente = if (siguiente != null) ({ pasarA(siguiente, 1) }) else null,
        alIrAPestana = { irAPestanaDeJuegos(app, estado, it) },
    )
    ManejarMapa(mapa, activa = estado.ficha == null && !e.panelFiltro) { ev ->
        if (ev.tipo != TipoEvento.Pulsar) return@ManejarMapa false
        when (ev.boton) {
            Boton.X -> { enfocada()?.let { descargar(it, false) }; true }
            Boton.Y -> { enfocada()?.let { acciones.alDespues(it) }; true }
            Boton.LB -> { acciones.alAnterior?.invoke(); true }
            Boton.RB -> { acciones.alSiguiente?.invoke(); true }
            Boton.LT -> { irAPestanaDeJuegos(app, estado, PestanaJuegos.Biblioteca); true }
            Boton.RT -> { irAPestanaDeJuegos(app, estado, PestanaJuegos.Descargas); true }
            Boton.B -> { runCatching { focoRaiz?.requestFocus() }; estado.fuentesDe = null; true }
            else -> false
        }
    }
    ManejarMapa(mapaFiltro, activa = estado.ficha == null && e.panelFiltro) { ev ->
        if (ev.tipo == TipoEvento.Pulsar && ev.boton == Boton.B) { e.panelFiltro = false; true } else false
    }
    CompositionLocalProvider(LocalMapaEnfoque provides mapa) {
        DescargaDescubrir(datos, e, Modifier.fillMaxSize().tapaElRaton(), acciones, favorito = favorito, mapaFiltro = mapaFiltro, direccion = direccion)
    }
}

/** «38 % · 12.4 MB/s · 28 min» (o lo que esté haciendo: En el servicio, Extrayendo…). */
private fun textoAvance(j: DownloadJob): String {
    val pct = "${(j.progress * 100).toInt()} %"
    return when (j.state) {
        DownloadState.DOWNLOADING -> listOfNotNull(
            pct,
            j.speedBps.takeIf { it > 0 }?.let { "%.1f MB/s".format(java.util.Locale.US, it / (1024.0 * 1024)) },
            j.etaSeconds?.let { s -> if (s >= 3600) "${s / 3600} h ${(s % 3600) / 60} min" else "${(s + 59) / 60} min" },
        ).joinToString(" · ")
        DownloadState.IN_SERVICE -> j.message ?: "En el servicio · $pct"
        else -> j.message ?: "${j.state.label} · $pct"
    }
}

/** La pestaña Descargas con la búsqueda en tus fuentes, la cola y tus fuentes de verdad. */
@Composable
private fun PestanaDescargas(app: EstadoAio, m: MotoresJuegos, estado: EstadoJuegos, mod: Modifier) {
    val md = m.descubrir
    val dl = m.descargas
    val e = estado.descargas
    val ahora = System.currentTimeMillis()
    val porId = md.fuentes.associateBy { it.id }
    val encontradas = remember(md.indice, md.fuentes, e.busqueda, e.filtros) {
        if (e.busqueda.isBlank()) emptyList()
        else md.buscar(
            e.busqueda,
            buildSet {
                if (FiltroBusqueda.Portable in e.filtros) add(EntryTag.PORTABLE)
                if (FiltroBusqueda.Preinstalado in e.filtros) add(EntryTag.PREINSTALLED)
                if (FiltroBusqueda.Espanol in e.filtros) add(EntryTag.SPANISH)
            },
            masReciente = FiltroBusqueda.MasReciente in e.filtros,
            soloConfianza = FiltroBusqueda.SoloConfianza in e.filtros,
        )
    }
    val resultados = encontradas.mapIndexed { i, x ->
        val f = porId[x.sourceId]
        val riesgo = DownloadSourceParser.risk(x, f)
        ResultadoBusqueda(
            id = "$i",
            titulo = x.title,
            datos = listOfNotNull(f?.name, x.sizeBytes?.let { pesoConDecimal(it) } ?: x.fileSizeText, x.uploadMs?.let { VistaCatalogo.haceCuanto(ahora - it) }),
            etiquetas = x.tags.sortedBy { it.ordinal }.map { it.label },
            detalles = listOfNotNull(
                "Enlaces: ${x.uris.size} · " + x.uris.map { DownloadSourceParser.kindOf(it).label }.distinct().joinToString(", "),
                x.uploadDate?.let { "Subido: $it" },
                riesgo.level.label + (if (riesgo.reasons.isEmpty()) "" else ": " + riesgo.reasons.joinToString("; ")),
            ),
        )
    }
    val aviso = when {
        md.fuentes.isEmpty() -> "Todavía no tienes fuentes. Agrégalas con «Agregar fuente» (a la derecha)."
        e.busqueda.isBlank() -> "Escribe el nombre de un juego para buscarlo en tus fuentes."
        resultados.isEmpty() -> "Nada coincide con «${e.busqueda.trim()}» en tus fuentes."
        else -> null
    }
    val enBiblioteca = remember(m.biblioteca.juegos) { m.biblioteca.juegos.mapNotNull { it.exePath?.lowercase() } }
    val filas = dl.trabajos.map { filaDe(it, dl, enBiblioteca) }
    val activas = filas.filter { it.estado in setOf(EstadoFila.Descargando, EstadoFila.Pausada, EstadoFila.EnCola) }
    val hechas = dl.trabajos.filter { it.state.finished && (ahora - (it.finishedMs ?: 0L)) < 86_400_000L }
        .sortedByDescending { it.finishedMs ?: 0L }.map { filaDe(it, dl, enBiblioteca) }
    val enCurso = activas.take(3) + hechas.take((3 - activas.size).coerceAtLeast(0).coerceAtMost(1))
    val corriendo = dl.trabajos.filter { it.state == DownloadState.DOWNLOADING || it.state == DownloadState.IN_SERVICE }
    val resumen = corriendo.firstOrNull()?.let { j ->
        val velocidad = corriendo.sumOf { it.speedBps }
        (j.service?.label ?: "Descarga directa") + (if (velocidad > 0) " · ${velocidadLegible(velocidad)}" else "")
    }
    val fuentes = md.fuentes.map { f ->
        FilaFuente(f.id, f.name, f.url.orEmpty(), detalleFuente(f, ahora), error = f.error != null, confianza = f.trust.ordinal, favorita = f.favorite, activa = f.enabled)
    }
    val abrirFuentes = {
        app.abrirConfiguracion(com.aio.configuracion.PaginaAjustes.Fuentes)
    }
    val alcance = rememberCoroutineScope()
    fun instalar(f: FilaDescarga, cual: java.nio.file.Path?) {
        alcance.launch {
            // buscar el instalador lee la carpeta y la pregunta de Windows espera: nunca en el hilo de la interfaz
            val r = withContext(Dispatchers.IO) { dl.instalar(f.id, cual) }
            when (r) {
                is ResultadoInstalar.Elegir -> { e.abierta = "trabajo:${f.id}"; e.instaladores = r.opciones; return@launch }
                is ResultadoInstalar.SinExtraer -> dl.extraer(f.id)
                else -> {}
            }
            e.instaladores = emptyList()
            estado.aviso = avisoDeInstalar(r, f.titulo)
        }
    }
    DescargasJuegos(
        e, resultados, enCurso, resumen, fuentes, mod,
        todas = filas.sortedBy { if (it.estado in setOf(EstadoFila.Descargando, EstadoFila.Pausada, EstadoFila.EnCola)) 0 else 1 },
        despues = dl.despues.map { FilaDespues(it.id, it.titulo) },
        acciones = AccionesDescargas(
            alDescargar = { r ->
                val x = encontradas.getOrNull(r.id.toInt()) ?: return@AccionesDescargas
                val f = porId[x.sourceId]
                dl.agregar("${x.title} · ${f?.name ?: "Fuente"}", null, x.sourceId, x.uris.first(), primero = true)
                estado.aviso = "Descargando ${dl.nombreJuego(x.title)}."
            },
            alPausar = { dl.pausar(it.id) },
            alReanudar = { dl.reanudar(it.id) },
            alCancelar = { dl.cancelar(it.id) },
            alQuitar = { dl.quitar(it.id) },
            alInstalar = { instalar(it, null) },
            alInstalarEste = { f, i -> instalar(f, i.ruta) },
            alAgregarABiblioteca = { f ->
                alcance.launch {
                    val nombre = withContext(Dispatchers.IO) { m.hallarJuego(f.id) }?.let { m.agregarDescarga(f.id, it) }
                    estado.aviso = if (nombre != null) "$nombre está en tu biblioteca." else "No se reconoció el juego en su carpeta. Agrégalo desde Agregar juegos eligiendo su .exe."
                }
            },
            alAbrirCarpeta = { dl.abrirCarpeta(it.id) },
            alDescargarDespues = { x ->
                dl.despues.firstOrNull { it.id == x.id }?.let { g -> dl.agregar(g.titulo, g.gameId, g.sourceId, g.uri, primero = true) }
            },
            alQuitarDespues = { dl.quitarDeDespues(it.id) },
            alAgregarFuente = abrirFuentes,
            alActualizarFuente = { md.sincronizar(solo = it.id) },
            alConfianza = { f, n -> md.cambiarConfianza(f.id, SourceTrust.entries[n]) },
            alFavorita = { md.alternarFavorita(it.id) },
        ),
        aviso = aviso,
    )
}

/** Lo que se le dice al usuario después de «Instalar». */
internal fun avisoDeInstalar(r: ResultadoInstalar, juego: String): String = when (r) {
    is ResultadoInstalar.Abierto -> "Se abrió ${r.nombre}. Cuando termine de instalar, $juego sale en tu biblioteca al buscar juegos."
    ResultadoInstalar.Cancelado -> "No se instaló: se necesita tu permiso en la pregunta de Windows."
    is ResultadoInstalar.SinInstalador -> if (r.juego != null) "$juego no necesita instalarse. Usa «Agregar a la biblioteca» para jugarlo." else "No hay instalador en la carpeta de $juego. Ábrela para revisar qué se descargó."
    is ResultadoInstalar.SinExtraer -> "Faltaba extraer ${r.archivo}. Se está extrayendo; al terminar presiona Instalar otra vez."
    is ResultadoInstalar.Fallo -> r.motivo + "."
    is ResultadoInstalar.Elegir -> "Elige qué instalador abrir."
}

/** Cómo se ve una descarga en la tarjeta y en «Mis descargas». */
private fun filaDe(j: DownloadJob, dl: MotorDescargas, enBiblioteca: List<String>): FilaDescarga {
    val dentro = j.state == DownloadState.DONE && (j.folder.lowercase() + java.io.File.separator).let { c -> enBiblioteca.any { it.startsWith(c) } }
    val pct = "${(j.progress * 100).toInt()}%"
    val estado = when (j.state) {
        DownloadState.QUEUED -> EstadoFila.EnCola
        DownloadState.PAUSED -> EstadoFila.Pausada
        DownloadState.DONE -> EstadoFila.Lista
        DownloadState.HANDED_OFF -> EstadoFila.Enviada
        DownloadState.FAILED -> EstadoFila.Error
        DownloadState.CANCELED -> EstadoFila.Cancelada
        else -> EstadoFila.Descargando
    }
    val despues = when {
        !dl.ajustes.autoExtract -> null
        dl.ajustes.addToLibrary -> "se descomprime y se agrega a tu biblioteca"
        else -> "se descomprime al terminar"
    }
    val detalle = when (j.state) {
        DownloadState.DOWNLOADING -> listOfNotNull(
            j.bytesTotal?.let { "${gbCorto(j.bytesDone)} de ${pesoConDecimal(it)}" } ?: pesoConDecimal(j.bytesDone),
            j.etaSeconds?.let { "faltan ${duracionCorta(it)}" },
            despues,
        ).joinToString(" · ")
        DownloadState.QUEUED -> "En cola"
        DownloadState.PAUSED -> "En pausa" + (j.bytesTotal?.let { " · ${gbCorto(j.bytesDone)} de ${pesoConDecimal(it)}" } ?: "")
        DownloadState.DONE -> j.message?.takeIf { it.startsWith("Listo") } ?: ("Listo · en ${carpetaCorta(j.folder)}" + (j.message?.let { " · $it" } ?: ""))
        else -> j.message ?: j.state.label
    }
    return FilaDescarga(j.id, dl.nombreJuego(j.title), pct, j.progress, detalle, estado, instalable = j.state == DownloadState.DONE && !dentro, enBiblioteca = dentro)
}

/** «18.2 GB», «850 MB». */
private fun pesoConDecimal(bytes: Long): String {
    val gb = bytes / (1024.0 * 1024 * 1024)
    return if (gb >= 1) "%.1f GB".format(java.util.Locale.US, gb) else "${Math.round(bytes / (1024.0 * 1024))} MB"
}

/** «11.3» (en GB, sin la unidad, para «11.3 de 18.2 GB»). */
private fun gbCorto(bytes: Long): String = "%.1f".format(java.util.Locale.US, bytes / (1024.0 * 1024 * 1024))

/** «48 MB/s», «4.5 MB/s». */
private fun velocidadLegible(bps: Long): String {
    val mb = bps / (1024.0 * 1024)
    return if (mb >= 10) "${Math.round(mb)} MB/s" else "%.1f MB/s".format(java.util.Locale.US, mb)
}

/** «3 min», «1 h 20 min». */
private fun duracionCorta(s: Long): String = if (s >= 3600) "${s / 3600} h ${(s % 3600) / 60} min" else "${((s + 59) / 60).coerceAtLeast(1)} min"
