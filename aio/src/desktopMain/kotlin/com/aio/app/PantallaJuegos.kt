package com.aio.app

import com.aio.juegos.enFicha
import com.aio.juegos.enPortada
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.datos.JuegoReciente
import com.aio.entrada.Boton
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.ManejarMapa
import com.aio.entrada.TipoEvento
import com.aio.entrada.rememberMapaEnfoque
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
import com.aio.juegos.TarjetaDescubrir
import com.aio.juegos.PanelFiltrosDescubrir
import com.aio.juegos.OpcionDescarga
import com.aio.juegos.NombresCatalogo
import com.aio.juegos.JuegoCatalogo
import com.aio.juegos.EstadoDescubrir
import com.aio.juegos.EstadoDescarga
import com.aio.juegos.EnColaResumen
import com.aio.juegos.DestacadoDescubrir
import com.aio.juegos.DescubrirJuegos
import com.aio.juegos.DescargaEnCurso
import com.aio.juegos.AccionesDescarga
import com.aio.juegos.AccionesDescubrir
import com.aio.juegos.EstadoJuegos
import com.aio.juegos.JuegoBiblioteca
import com.aio.juegos.MotorJuegos
import com.aio.juegos.PaginaJuegos
import com.aio.juegos.PestanaJuegos
import com.aio.juegos.aBiblioteca
import com.aio.juegos.textoHoras
import com.aio.shell.Seccion
import com.aio.ui.AioColores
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
    LaunchedEffect(p.tamano) { b.tamano = p.tamano }
    LaunchedEffect(b.tamano) { p.tamano = b.tamano }
    PestanasDeJuegos(app, m, estado, todos, abrirEnlace)
}

/** Start sobre un juego: lo abre y encima se ve la animación de inicio elegida, con su sonido. */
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
internal fun CapasDeJuegos(m: MotoresJuegos, estado: EstadoJuegos, abrirEnlace: (String) -> Unit) {
    m.descubrir.juego(estado.descarga)?.let { j -> PantallaDescarga(m, estado, j, abrirEnlace) }
    m.biblioteca.juego(estado.ficha)?.let { g -> PantallaFicha(m, estado, g) }
    estado.agregar?.takeIf { estado.lossless }?.let { e -> PantallaLossless(m, estado, e) }
    m.biblioteca.juego(estado.iniciandoConStart)?.let { g ->
        // «Reducir animaciones sin cargador»: sin cargador, se abre sin animación
        val reducir = remember(g.id) { m.reducirAnimaciones() }
        if (reducir) androidx.compose.runtime.SideEffect { estado.iniciandoConStart = null }
        else com.aio.juegos.AnimacionAlIniciar(m.preferencias.animacionInicio, g.title, m.preferencias.sonidosVolumen / 100f) { estado.iniciandoConStart = null }
    }
    estado.aviso?.let { Aviso(it, AioColores.Verde) { estado.aviso = null } }
    m.biblioteca.error?.let { Aviso(it, AioColores.Naranja) { m.biblioteca.error = null } }
}

/** La página de un juego con sus acciones de verdad. */
@Composable
private fun PantallaFicha(m: MotoresJuegos, estado: EstadoJuegos, g: Game) {
    val motor = m.biblioteca
    val p = m.preferencias
    val ficha = remember(g.id) {
        val reducir = m.reducirAnimaciones()
        EstadoFicha(g.userRating ?: 0, g.favorite).apply {
            animarEntrada = p.portadaAlAbrir && !reducir
            chispas = p.favoritoChispas && !reducir
            portadaAnimada = p.portadasAnimadas && p.animadasEnFicha && !reducir
            transiciones = if (reducir) com.aio.juegos.Transiciones.Ninguna else p.transiciones
        }
    }
    // Start: abrir el juego con la animación de inicio (la página no usa Start)
    ManejarEntrada { e ->
        if (e.tipo == TipoEvento.Pulsar && e.boton == Boton.Menu) { iniciarConStart(m, estado, g.id); true } else false
    }
    // calificaciones (con OpenCritic si tienes su clave) y cuánto dura, si aún no se saben
    LaunchedEffect(g.id) { if (m.enLinea) motor.completarFicha(g.id) }
    val datos = remember(g, motor.juegos, motor.sesiones, motor.amigos.amigos, motor.amigos.porJuego) {
        fichaDe(g, motor.juegos, motor.sesiones, motor.amigos.enFicha(g))
    }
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
                // «Te faltan ~48 h para la historia» (HowLongToBeat), solo si ya lo empezaste
                faltan = j.faltanHoras?.takeIf { j.minutos > 0 }?.let { "Te faltan ~${Math.round(it)} h para la historia" },
                faltanCorto = j.faltanHoras?.takeIf { j.minutos > 0 }?.let { "te faltan ~${Math.round(it)} h" },
            )
        }

/**
 * Las pestañas de Juegos con su mapa de enfoque: LT/RT cambian de pestaña (en Descubrir cambian el orden, como dicen
 * sus pistas); B sale de la caja de búsqueda, cierra el panel abierto y, si no hay nada abierto, regresa al Inicio.
 */
@Composable
private fun PestanasDeJuegos(app: EstadoAio, m: MotoresJuegos, estado: EstadoJuegos, todos: List<JuegoBiblioteca>, abrirEnlace: (String) -> Unit) {
    val mapa = rememberMapaEnfoque()
    val mapaPanel = rememberMapaEnfoque()
    val focoRaiz = LocalFocoRaiz.current
    val b = estado.biblioteca
    val d = estado.descubrir
    val enDescubrir = estado.pestana == PestanaJuegos.Descubrir
    val panelDescubrir = enDescubrir && d.panelFiltros
    // con la página de un juego o de descarga encima, las pestañas no reciben botones
    val libre = estado.ficha == null && estado.descarga == null && !estado.lossless && estado.iniciandoConStart == null
    val enAgregar = estado.pestana == PestanaJuegos.Agregar
    val catalogo = rememberCatalogo(m, d)
    ManejarMapa(mapa, activa = libre && !panelDescubrir) { e ->
        if (e.tipo != TipoEvento.Pulsar) return@ManejarMapa false
        when (e.boton) {
            Boton.LT -> { if (enDescubrir) d.moverOrden(-1) else estado.moverPestana(-1); true }
            Boton.RT -> { if (enDescubrir) d.moverOrden(1) else estado.moverPestana(1); true }
            Boton.Y -> {
                when (estado.pestana) {
                    PestanaJuegos.Biblioteca -> b.panelAbierto = !b.panelAbierto
                    PestanaJuegos.Descubrir -> d.panelFiltros = true
                    // Descargas: Y va a la búsqueda
                    PestanaJuegos.Descargas -> {
                        estado.descargas.modo = ModoDescargas.Buscar
                        mapa.enfocado = "buscarDescargas"
                        runCatching { estado.descargas.pedirBusqueda.requestFocus() }
                    }
                    // Agregar: Y cambia la vista de las imágenes (lista, cuadrícula, mosaico)
                    PestanaJuegos.Agregar -> estado.agregar?.ui?.moverVista()
                    else -> {}
                }
                true
            }
            // Start sobre una portada de la Biblioteca: abrir el juego con la animación de inicio (si no, Configuración)
            Boton.Menu -> {
                val k = mapa.enfocado as? String
                if (estado.pestana != PestanaJuegos.Biblioteca || k == null || !k.startsWith("juego:")) return@ManejarMapa false
                iniciarConStart(m, estado, k.removePrefix("juego:"))
                true
            }
            Boton.X -> {
                val k = mapa.enfocado as? String
                when (estado.pestana) {
                    // Descubrir: X descarga el juego enfocado desde su mejor fuente
                    PestanaJuegos.Descubrir ->
                        if (k != null && k.startsWith("catalogo:")) descargarMejor(m, estado, k.removePrefix("catalogo:").substringBefore(':'))
                    // Descargas: X abre o cierra los detalles del archivo enfocado
                    PestanaJuegos.Descargas -> if (k != null && k.startsWith("resultado:")) {
                        val id = k.removePrefix("resultado:").substringBefore(':')
                        estado.descargas.detalle = if (estado.descargas.detalle == id) null else id
                    }
                    // Agregar: X omite las imágenes del programa en curso
                    PestanaJuegos.Agregar -> estado.agregar?.takeIf { it.enCurso != null }?.omitir() ?: return@ManejarMapa false
                    else -> return@ManejarMapa false
                }
                true
            }
            Boton.B -> {
                runCatching { focoRaiz?.requestFocus() }
                when {
                    estado.pestana == PestanaJuegos.Biblioteca && b.panelAbierto -> b.panelAbierto = false
                    // la edición sigue abierta: B solo regresa a la Biblioteca
                    enAgregar -> estado.pestana = PestanaJuegos.Biblioteca
                    else -> app.seccion = Seccion.Inicio
                }
                true
            }
            else -> false
        }
    }
    // el panel «Filtrar y ordenar» de Descubrir tiene su propio mapa (A elige, B cierra)
    ManejarMapa(mapaPanel, activa = libre && panelDescubrir) { e ->
        if (e.tipo == TipoEvento.Pulsar && (e.boton == Boton.B || e.boton == Boton.Y)) {
            runCatching { focoRaiz?.requestFocus() }
            d.panelFiltros = false
            true
        } else false
    }
    val encima: (@Composable () -> Unit)? = if (panelDescubrir) {
        {
            CompositionLocalProvider(LocalMapaEnfoque provides mapaPanel) {
                PanelFiltrosDescubrir(d, m.descubrir.fuentes.filter { it.enabled }.map { it.name }, catalogo.visibles.size, { d.panelFiltros = false })
            }
        }
    } else null
    CompositionLocalProvider(LocalMapaEnfoque provides mapa) {
        PaginaJuegos(estado.pestana, alElegirPestana = { estado.pestana = it }, encima = encima, conAgregar = estado.agregar != null) { mod ->
            when (estado.pestana) {
                PestanaJuegos.Biblioteca -> {
                    val visibles = remember(todos, b.busqueda, b.mostrar, b.tiendas, b.categorias, b.tiempos, b.calificaciones, b.orden) { b.aplicar(todos) }
                    val motor = m.biblioteca
                    val aviso = when {
                        !motor.cargado -> "Leyendo tu biblioteca…"
                        todos.isEmpty() && motor.buscando -> motor.estadoBusqueda ?: "Buscando tus juegos…"
                        todos.isEmpty() -> "No encontramos juegos en esta PC. Abre Steam, Epic u otra tienda e inicia sesión, o usa «Agregar app»."
                        visibles.isEmpty() -> "Ningún juego coincide con estos filtros."
                        else -> null
                    }
                    BibliotecaJuegos(
                        b, visibles, visibles.size, mod,
                        acciones = AccionesBiblioteca(alAbrir = { estado.ficha = it.id }, alAgregarApp = { abrirAgregar(m, estado) }),
                        aviso = aviso,
                    )
                }
                PestanaJuegos.Descubrir -> {
                    val md = m.descubrir
                    val aviso = when {
                        !md.cargado -> "Leyendo tus fuentes…"
                        md.fuentes.isEmpty() ->
                            "Todavía no tienes fuentes. Agrégalas en Configuración › Juegos › Descarga de juegos de otras fuentes " +
                                "(son archivos JSON, como los de Hydra). AIO no trae fuentes propias."
                        md.juegos.isEmpty() -> md.actualizando ?: "Tus fuentes no tienen juegos todavía."
                        catalogo.visibles.isEmpty() -> "Ningún juego coincide con estos filtros."
                        else -> null
                    }
                    // los que se ven primero piden sus datos (géneros, reseñas, precio) antes que los demás
                    LaunchedEffect(catalogo.visibles) { md.pedir(catalogo.visibles.take(48).map { it.id }) }
                    val destacados = catalogo.destacados
                    LaunchedEffect(destacados.size) {
                        while (destacados.size > 1) {
                            kotlinx.coroutines.delay(8000)
                            d.destacado = (d.destacado + 1) % destacados.size
                        }
                    }
                    DescubrirJuegos(
                        d, catalogo.visibles, destacados.getOrNull(d.destacado % destacados.size.coerceAtLeast(1)), mod,
                        acciones = AccionesDescubrir(
                            alVer = { estado.descarga = it.id },
                            alDescargar = { descargarMejor(m, estado, it.id) },
                            alComprar = { t -> md.precio(t.id)?.let { abrirEnlace(it.enlace) } ?: run { estado.aviso = "Todavía no sabemos dónde se vende ${t.nombre}." } },
                            alVerDestacado = { destacados.getOrNull(d.destacado % destacados.size.coerceAtLeast(1))?.id?.let { estado.descarga = it } },
                            alDescargarDestacado = { destacados.getOrNull(d.destacado % destacados.size.coerceAtLeast(1))?.id?.let { descargarMejor(m, estado, it) } },
                            alComprarDestacado = {
                                destacados.getOrNull(d.destacado % destacados.size.coerceAtLeast(1))?.id?.let { id -> md.precio(id)?.let { abrirEnlace(it.enlace) } }
                            },
                        ),
                        aviso = aviso,
                    )
                }
                PestanaJuegos.Descargas -> PestanaDescargas(app, m, estado, mod)
                PestanaJuegos.Estadisticas -> PestanaEstadisticas(m, estado.estadisticas, mod)
                PestanaJuegos.Agregar -> estado.agregar?.let { PestanaAgregar(app, m, estado, it, mod) }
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

/** El catálogo de Descubrir ya armado: tarjetas con lo que se sabe, las que se ven y los destacados. */
private class Catalogo(val visibles: List<TarjetaDescubrir>, val destacados: List<DestacadoDescubrir>)

@Composable
private fun rememberCatalogo(m: MotoresJuegos, d: EstadoDescubrir): Catalogo {
    val md = m.descubrir
    val am = m.biblioteca.amigos
    val tarjetas = remember(md.juegos, md.datos, md.precios, md.tipoCambio, am.amigos, am.porJuego) {
        val nombres = am.amigos.associateBy { it.id }
        md.juegos.map { j ->
            val info = md.datos[j.clave]
            // los amigos de Steam que ya lo tienen (por su app de Steam)
            val amigos = info?.takeIf { !it.sinSteam && it.appId.isNotBlank() }?.let { i -> am.porJuego[i.appId] }.orEmpty()
                .mapNotNull { t -> nombres[t.amigo]?.let { com.aio.juegos.AmigoJuego(it.name, com.aio.juegos.colorAmigo(it.id)) } }
            VistaCatalogo.tarjeta(j, info, md.precio(j.clave)).copy(amigos = amigos)
        }
    }
    val visibles = remember(
        tarjetas, d.busqueda, d.orden, d.fuentes, d.soloTiendas, d.tipos, d.generos, d.pesos, d.calificaciones, d.lanzamientos, d.precios, d.sagas, d.sagaEscrita,
    ) { d.aplicar(tarjetas) }
    val destacados = remember(md.juegos, md.datos, md.precios, md.tipoCambio) { VistaCatalogo.destacados(md.juegos, md.datos) { md.precio(it) } }
    return Catalogo(visibles, destacados)
}

/** Descarga un juego del catálogo desde su mejor fuente (la favorita o la más confiable), al principio de la cola. */
private fun descargarMejor(m: MotoresJuegos, estado: EstadoJuegos, clave: String) {
    val j = m.descubrir.juego(clave) ?: return
    val vista = VistaCatalogo.descarga(j, m.descubrir.datos[clave], m.descargas.carpetaJuegos)
    val o = vista.opciones.firstOrNull { it.enlaces.isNotEmpty() } ?: run { estado.aviso = "Ninguna de tus fuentes tiene un enlace para ${vista.nombre}."; return }
    m.descargas.agregar("${vista.nombre} · ${o.fuente}", clave, o.id.substringBeforeLast(':'), o.enlaces.first(), primero = true)
    estado.aviso = "Descargando ${vista.nombre} desde ${o.fuente}."
}

/** La página de descarga de un juego de Descubrir, con la cola de verdad. */
@Composable
private fun PantallaDescarga(m: MotoresJuegos, estado: EstadoJuegos, j: JuegoCatalogo, abrirEnlace: (String) -> Unit) {
    val md = m.descubrir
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
        alVolver = { estado.descarga = null },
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
            estado.descarga = null
            estado.abrirPestana(PestanaJuegos.Descubrir)
        },
        alFavorito = { md.alternarFavorito(j.clave) },
        alPausar = { actual?.let { if (it.state == DownloadState.PAUSED) dl.reanudar(it.id) else dl.pausar(it.id) } },
        alCancelar = { actual?.let { dl.cancelar(it.id) } },
        alVerCola = { estado.descarga = null; estado.abrirPestana(PestanaJuegos.Descargas) },
    )
    ManejarMapa(mapa, activa = estado.ficha == null && !e.panelFiltro) { ev ->
        if (ev.tipo != TipoEvento.Pulsar) return@ManejarMapa false
        when (ev.boton) {
            Boton.X -> { enfocada()?.let { descargar(it, false) }; true }
            Boton.Y -> { enfocada()?.let { acciones.alDespues(it) }; true }
            Boton.B -> { runCatching { focoRaiz?.requestFocus() }; estado.descarga = null; true }
            else -> false
        }
    }
    ManejarMapa(mapaFiltro, activa = estado.ficha == null && e.panelFiltro) { ev ->
        if (ev.tipo == TipoEvento.Pulsar && ev.boton == Boton.B) { e.panelFiltro = false; true } else false
    }
    CompositionLocalProvider(LocalMapaEnfoque provides mapa) {
        DescargaDescubrir(datos, e, Modifier.fillMaxSize(), acciones, favorito = favorito, mapaFiltro = mapaFiltro)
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
    val filas = dl.trabajos.map { filaDe(it, dl) }
    val activas = filas.filter { it.estado in setOf(EstadoFila.Descargando, EstadoFila.Pausada, EstadoFila.EnCola) }
    val hechas = dl.trabajos.filter { it.state.finished && (ahora - (it.finishedMs ?: 0L)) < 86_400_000L }
        .sortedByDescending { it.finishedMs ?: 0L }.map { filaDe(it, dl) }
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
        app.seccionAjustes = com.aio.configuracion.SeccionAjustes.Juegos
        app.entradaAjustes = 4
        app.encima = Encima.Configuracion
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
            alInstalar = { if (!dl.instalar(it.id)) estado.aviso = "No se encontró el instalador." },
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

/** Cómo se ve una descarga en la tarjeta y en «Mis descargas». */
private fun filaDe(j: DownloadJob, dl: MotorDescargas): FilaDescarga {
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
    return FilaDescarga(j.id, dl.nombreJuego(j.title), pct, j.progress, detalle, estado, instalable = j.state == DownloadState.DONE && j.installer != null)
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
