package com.aio.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import com.aio.configuracion.AlmacenClaves
import com.aio.configuracion.PaginaAjustes
import com.aio.configuracion.ServicioClave
import com.aio.entrada.Boton
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.MapaEnfoque
import com.aio.entrada.TipoEvento
import com.aio.juegos.AccionesFicha
import com.aio.juegos.AvisoDeCarpeta
import com.aio.juegos.BandaSonora
import com.aio.juegos.BaseSimilares
import com.aio.juegos.BuscadorBanda
import com.aio.juegos.BusquedaTienda
import com.aio.juegos.EstadoBanda
import com.aio.juegos.EstadoFicha
import com.aio.juegos.EstadoJuegos
import com.aio.juegos.FaseTrailer
import com.aio.juegos.FichaJuego
import com.aio.juegos.NombresCatalogo
import com.aio.juegos.OpcionPista
import com.aio.juegos.OrigenFicha
import com.aio.juegos.PanelFicha
import com.aio.juegos.PestanaJuegos
import com.aio.juegos.PistaBanda
import com.aio.juegos.SelectorArte
import com.aio.juegos.imagenMia
import com.aio.juegos.SimilarFicha
import com.aio.juegos.Similares
import com.aio.juegos.TipoImagen
import com.aio.juegos.TrailerFicha
import com.aio.juegos.Transiciones
import com.aio.juegos.appSteam
import com.aio.juegos.categoriasDe
import com.aio.juegos.enPortada
import com.aio.juegos.fichaDe
import com.aio.juegos.motor.Game
import com.aio.musica.MotorMusica
import com.aio.musica.TipoColeccion
import com.aio.shell.Seccion
import com.aio.ui.SonidosNavegacion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * La página de un juego con sus acciones de verdad. LB y RB pasan al juego de al lado de la lista de donde se abrió
 * (Biblioteca, Carrusel o Descubrir) con su orden y sus filtros; la página se reconstruye con una entrada corta que viene
 * del lado hacia donde se va, y el enfoque se queda en el mismo botón.
 */
@Composable
internal fun PantallaFicha(app: EstadoAio, m: MotoresJuegos, estado: EstadoJuegos, g: Game, musica: MotorMusica?, estadoMusica: com.aio.musica.EstadoMusica? = null) {
    val motor = m.biblioteca
    val p = m.preferencias
    val mapaPagina = remember { MapaEnfoque() }
    // hacia dónde se va (-1: el anterior, 1: el siguiente, 0: se abrió) y dónde estaba el enfoque, para ponerlo igual en la página nueva
    var direccion by remember { mutableIntStateOf(0) }
    var enfoqueGuardado by remember { mutableStateOf<Any?>(null) }
    val anterior = estado.juegoAlLado(g.id, -1)?.takeIf { motor.juego(it) != null }
    val siguiente = estado.juegoAlLado(g.id, 1)?.takeIf { motor.juego(it) != null }
    fun pasarA(id: String?, d: Int) {
        if (id == null) return
        // las capturas del otro todavía no están: de una captura se pasa a Jugar
        enfoqueGuardado = mapaPagina.enfocado.takeUnless { it is String && it.startsWith("captura:") } ?: "jugar"
        direccion = d
        estado.ficha = id
        SonidosNavegacion.mover()
    }
    // al pasar a otro juego, el enfoque vuelve al mismo botón cuando la página nueva ya los tiene
    LaunchedEffect(g.id) {
        val k = enfoqueGuardado ?: return@LaunchedEffect
        withFrameNanos { }
        withFrameNanos { }
        mapaPagina.enfocado = k
        enfoqueGuardado = null
    }
    key(g.id) {
        val ficha = remember(g.id) {
            val reducir = m.reducirAnimaciones()
            EstadoFicha(g.userRating ?: 0, g.favorite).apply {
                animarEntrada = p.transiciones != Transiciones.Ninguna && !reducir
                chispas = p.transiciones == Transiciones.Completas && !reducir
                portadaAnimada = p.portadasAnimadas && !reducir
                transicionesBanda = p.transiciones
                transiciones = if (reducir) Transiciones.Ninguna else p.transiciones
                // se regresa de ver el álbum de una de sus canciones: la banda sonora sigue abierta
                if (estado.volverABanda == g.id) this.musica = true
                estado.volverABanda = null
            }
        }
        // RT: abrir el juego con la animación de inicio (antes era Start; Menú ahora abre el menú lateral)
        ManejarEntrada { e ->
            if (e.tipo == TipoEvento.Pulsar && e.boton == Boton.RT) { iniciarConStart(m, estado, g.id); true } else false
        }
        // calificaciones (con OpenCritic si tienes su clave) y cuánto dura, si aún no se saben
        LaunchedEffect(g.id) { if (m.enLinea) motor.completarFicha(g.id) }
        // de qué trata, su estudio y sus capturas (de Steam, se guarda) y tus logros: la página ya se ve mientras llegan
        val md = m.descubrir
        val appSteam = g.appSteam
        var busqueda by remember(g.title, appSteam) { mutableStateOf(BusquedaTienda.Buscando) }
        LaunchedEffect(g.title, appSteam, m.fichaEnLinea) {
            busqueda = if (md.completarMio(g.title, appSteam, m.fichaEnLinea)) BusquedaTienda.Lista else BusquedaTienda.SinRed
        }
        LaunchedEffect(g.id, appSteam) {
            if (m.fichaEnLinea) withContext(Dispatchers.IO) { m.fuenteLogros(g) }?.let { m.logros[g.id] = it }
        }
        val regresaA = if (estado.origenFicha == OrigenFicha.Carrusel) "Inicio" else "Biblioteca"
        val base = remember(g, md.fichas, busqueda, m.logros[g.id], motor.amigos.amigos, motor.amigos.porJuego, regresaA) {
            fichaDe(g, md.fichas[md.claveMia(g.title, appSteam)], busqueda, m.logros[g.id], motor.amigos.enPortada(g).map { it.nombre }, regresaA)
        }
        val similares = rememberSimilares(m, g, ficha)
        val trailer = rememberTrailerSimilar(m, ficha, similares.lista, alFrente = !app.menuPrincipal && app.encima == Encima.Nada)
        val trailersJuegos = LocalTrailersJuegos.current
        val banda = rememberBanda(m, g, ficha, musica)
        val alcance = rememberCoroutineScope()
        val arte = remember(g.id) {
            SelectorArte(
                juego = { motor.juego(g.id) }, clave = { AlmacenClaves.cargar()[ServicioClave.SteamGridDB]?.valor.orEmpty() },
                proveedor = m.proveedorArte, alcance = alcance, guardar = { c -> motor.ponerImagen(g.id, c) }, enLinea = m.fichaEnLinea,
            )
        }
        // cambió de nombre en Editar datos: las que se encontraron con el de antes eran de otro
        LaunchedEffect(g.title) { arte.olvidar() }
        var explorador by remember { mutableStateOf<com.aio.juegos.EstadoExplorador?>(null) }
        LaunchedEffect(ficha.panel, ficha.tipoArte) { if (ficha.panel == PanelFicha.Portadas) arte.abrir(ficha.tipoArte) }
        val datos = base.copy(
            similares = similares.lista, avisoSimilares = similares.aviso, sinFuentes = similares.sinFuentes, temaSimilares = similares.tema,
            trailer = trailer, bandaSonora = banda.vista, arte = TipoImagen.entries.associateWith { arte.vista(it) },
        )
        FichaJuego(
            datos, ficha, Modifier.fillMaxSize(),
            AccionesFicha(
                alCerrar = { estado.ficha = null },
                alJugar = { ficha.iniciando = true; motor.jugar(g.id) },
                alCalificar = { motor.calificar(g.id, it) },
                alFavorito = { motor.ponerFavorito(g.id, it) },
                alAbrirCarpeta = { motor.abrirCarpeta(g.id) { ficha.avisoCarpeta = AvisoDeCarpeta(it?.path) } },
                alGuardarDatos = { motor.editar(g.id, it) },
                alAnterior = if (anterior != null) ({ pasarA(anterior, -1) }) else null,
                alSiguiente = if (siguiente != null) ({ pasarA(siguiente, 1) }) else null,
                alSonidoTrailer = { trailersJuegos?.let { it.silenciado = !it.silenciado } },
                alAbrirEnDescubrir = { s -> abrirEnDescubrir(app, estado, s, similares.lista) },
                alAgregarFuentes = { app.abrirConfiguracion(PaginaAjustes.Fuentes) },
                alReproducirPista = { i -> banda.tocar(i) },
                alBuscarBanda = { banda.buscarOtraVez() },
                opcionesDePista = { i -> opcionesDePista(m.bandas[g.id], i, musica) },
                alOpcionPista = { i, o ->
                    val b = m.bandas[g.id]
                    val seccion = app.seccion
                    val encima = app.encima
                    val regresar = { app.seccion = seccion; app.encima = encima; estado.volverABanda = g.id; estado.ficha = g.id }
                    if (b != null && musica != null && estadoMusica != null) hacerConPista(o, b, i, musica, estadoMusica, aviso = { estado.aviso = it }, alRegresar = regresar) {
                        // se va a Música: la página se cierra (lo que suena sigue)
                        ficha.musica = false
                        estado.ficha = null
                        app.encima = Encima.Nada
                        app.seccion = Seccion.Musica
                    }
                },
                alOtrasImagenes = { t -> arte.otras(t) },
                alElegirImagen = { t, id -> arte.elegir(t, id) },
                alBuscarImagen = { t, texto -> arte.buscar(texto, t) },
                alSubirImagen = { t ->
                    explorador = com.aio.juegos.EstadoExplorador(com.aio.juegos.QueElegir.Imagen, null) { f ->
                        explorador = null
                        alcance.launch { ficha.avisoArte = motor.ponerImagen(g.id, imagenMia(f.toPath(), t)) ?: "Listo: ya es ${if (t == TipoImagen.Portada) "la portada" else if (t == TipoImagen.Fondo) "el fondo" else "el logo"} de ${g.title}." }
                    }
                },
                alPonerClave = { arte.olvidar(); ficha.panel = PanelFicha.Ninguno; app.abrirConfiguracion(PaginaAjustes.Claves, ajuste = "clave:SteamGridDB") },
            ),
            mapaPagina = mapaPagina,
            direccion = direccion,
            trailers = trailersJuegos,
        )
        explorador?.let { x ->
            com.aio.juegos.ExploradorArchivos(x, alCerrar = { explorador = null }, alVentana = { elegirArchivo(x.que.titulo, x.que.extensiones)?.let { x.alElegir(it.toFile()) } })
        }
    }
}

/** Cierra la página del juego y abre [s] en Descubrir (su página, con los demás parecidos con LB y RB); B queda en Descubrir. */
internal fun abrirEnDescubrir(app: EstadoAio, estado: EstadoJuegos, s: SimilarFicha, lista: List<SimilarFicha>) {
    estado.ficha = null
    estado.fuentesDe = null
    estado.abrirPestana(PestanaJuegos.Descubrir)
    app.seccion = Seccion.Juegos
    estado.abrirDescarga(s.id, lista.map { it.id })
}

// ───────────── Los parecidos

internal class SimilaresVivos(val lista: List<SimilarFicha>, val aviso: String?, val sinFuentes: Boolean, val tema: String)

/** Desde que se abre la página hasta que se empiezan a buscar sus parecidos: primero va lo que se ve. */
private const val EsperaSimilaresMs = 1_200L

/**
 * Los 10 parecidos de Descubrir. Se empiezan a buscar poco después de abrir la página (así ya están al abrir el panel) y la lista
 * sale con lo que se tenga y mejora sola; con el panel abierto se completan sus datos.
 */
@Composable
private fun rememberSimilares(m: MotoresJuegos, g: Game, ficha: EstadoFicha): SimilaresVivos {
    val md = m.descubrir
    val abierto = ficha.panel == PanelFicha.Similares
    var base by remember { mutableStateOf<BaseSimilares?>(null) }
    var lista by remember { mutableStateOf<List<SimilarFicha>>(emptyList()) }
    var intento by remember { mutableIntStateOf(0) }
    LaunchedEffect(abierto) { if (abierto && base?.sinRed == true) intento++ }
    LaunchedEffect(g.id, intento, md.cargado) {
        if (!md.cargado || md.juegos.isEmpty()) return@LaunchedEffect
        // con el panel ya abierto no se espera
        if (!ficha.similaresPedidos) kotlinx.coroutines.withTimeoutOrNull(EsperaSimilaresMs) { androidx.compose.runtime.snapshotFlow { ficha.panel }.first { it == PanelFicha.Similares } }
        ficha.similaresPedidos = true
        md.parecidosPorPartes(g.title, g.steamAppId, m.fichaEnLinea).collect { base = it }
    }
    val mios = remember(m.biblioteca.juegos) { m.biblioteca.juegos.filter { !it.hidden }.map { NombresCatalogo.clave(it.title) }.toSet() }
    LaunchedEffect(abierto, base, md.juegos, md.datos, md.precios) {
        val b = base
        if (!abierto || b == null) return@LaunchedEffect
        val previos = lista.map { it.id }
        lista = withContext(Dispatchers.Default) {
            Similares.elegir(g.title, b, md.juegos, md.datos, Similares.generosDe(categoriasDe(g)), mios, md::precio, previos, ficha.similarActual)
        }
    }
    val ids = lista.map { it.id }
    // sus portadas, precios y datos se piden a Steam a su ritmo (como en Descubrir)
    LaunchedEffect(abierto, ids) { if (m.fichaEnLinea && abierto && ids.isNotEmpty()) md.pedir(ids) }
    DisposableEffect(abierto) { onDispose { if (abierto && m.fichaEnLinea) md.pedir(emptyList()) } }
    val aviso = when {
        lista.isNotEmpty() -> if (base?.sinRed == true) "Sin conexión: se eligieron con lo que ya se sabía." else null
        !md.cargado -> "Leyendo tus fuentes…"
        md.fuentes.isEmpty() || md.juegos.isEmpty() -> "Los parecidos salen de Descubrir, y todavía no tienes juegos ahí. Agrega una fuente y aquí verás 10."
        base == null -> "Buscando juegos parecidos…"
        else -> "No hay otros juegos en Descubrir."
    }
    val tema = Similares.propias(base?.info?.etiquetas.orEmpty()).mapNotNull(Similares::enEspanol).distinct().take(3).joinToString(" · ")
        .ifEmpty { categoriasDe(g).joinToString(" · ") { it.titulo } }
    return SimilaresVivos(lista, aviso, lista.isEmpty() && md.cargado && md.juegos.isEmpty(), tema)
}

// ───────────── El mini tráiler

/** Lo que hay que quedarse en un juego parecido para que empiece su tráiler, y desde cuándo se busca. */
internal const val EsperaTrailerSimilarMs = 1_500L
private const val BuscarTrailerSimilarMs = 400L

/**
 * El mini tráiler del juego parecido que tiene el enfoque: empieza solo, con las reglas de Descubrir (el mismo reproductor, su
 * ajuste de sonido, y la música y la película en la ventanita en pausa mientras se oye). null: todavía no.
 */
@Composable
private fun rememberTrailerSimilar(m: MotoresJuegos, ficha: EstadoFicha, lista: List<SimilarFicha>, alFrente: Boolean): TrailerFicha? {
    val trailers = LocalTrailersJuegos.current ?: return null
    val id = ficha.similarActual?.takeIf { x -> alFrente && ficha.panel == PanelFicha.Similares && lista.any { it.id == x } }
    var vista by remember { mutableStateOf<TrailerFicha?>(null) }
    LaunchedEffect(trailers, id) {
        vista = null
        if (id == null || !m.fichaEnLinea) return@LaunchedEffect
        launch { delay(BuscarTrailerSimilarMs); trailers.preparar(id) }
        delay(EsperaTrailerSimilarMs)
        vista = TrailerFicha(id, FaseTrailer.Buscando)
        vista = if (trailers.ver(id, 640, 360, com.aio.juegos.MiniTrailerPaginaMs)) null else TrailerFicha(id, FaseTrailer.NoHay, "Este juego no tiene un tráiler que se pueda ver.")
    }
    DisposableEffect(ficha.panel) { onDispose { trailers.soltarSonido() } }
    return if (trailers.clave != null && trailers.clave == id) TrailerFicha(id!!, FaseTrailer.Sonando) else vista
}

// ───────────── La banda sonora

internal class BandaViva(val vista: BandaSonora, val tocar: (Int) -> Unit, val buscarOtraVez: () -> Unit)

/** Lo que se puede hacer con la canción [i] de la banda [b]. */
internal fun opcionesDePista(b: com.aio.juegos.BandaHallada?, i: Int, musica: MotorMusica?): List<OpcionPista> {
    val c = b?.canciones?.getOrNull(i) ?: return emptyList()
    musica ?: return emptyList()
    return listOfNotNull(
        OpcionPista.Siguiente, OpcionPista.Cola,
        if (musica.esMeGusta(c.id)) OpcionPista.QuitarBiblioteca else OpcionPista.Biblioteca,
        when { c.origen != com.aio.musica.OrigenCancion.YouTube -> null; c.descargada -> OpcionPista.QuitarDescarga; else -> OpcionPista.Descargar },
        OpcionPista.VerEnMusica, OpcionPista.Artista.takeIf { c.artistas.isNotEmpty() || b.autor.isNotBlank() }, OpcionPista.Album,
        OpcionPista.Enlace.takeIf { musica.enlace(c) != null },
    )
}

/** Hace [o] con la canción [i] de [b], con la cola, la biblioteca y las descargas de Música. [irAMusica]: abre la pestaña Música; [alRegresar]: vuelve a esta banda (B en el álbum). */
internal fun hacerConPista(o: OpcionPista, b: com.aio.juegos.BandaHallada, i: Int, musica: MotorMusica, estado: com.aio.musica.EstadoMusica, aviso: (String) -> Unit, alRegresar: (() -> Unit)? = null, irAMusica: () -> Unit) {
    val c = b.canciones.getOrNull(i) ?: return
    fun buscarEnMusica(texto: String) { estado.irA(com.aio.musica.DestinoMusica.Buscar); estado.busqueda = texto; irAMusica() }
    when (o) {
        OpcionPista.Siguiente -> { musica.agregarACola(listOf(c), siguiente = true); aviso("«${c.titulo}» sigue después de esta canción.") }
        OpcionPista.Cola -> { musica.agregarACola(listOf(c)); aviso("«${c.titulo}» se agregó a la cola.") }
        OpcionPista.Biblioteca -> { musica.alternarMeGusta(c); aviso("«${c.titulo}» está en tu biblioteca de Música, en Me gusta.") }
        OpcionPista.QuitarBiblioteca -> { musica.alternarMeGusta(c); aviso("«${c.titulo}» ya no está en tu biblioteca.") }
        OpcionPista.Descargar -> { musica.descargar(listOf(c)); aviso("Se descarga «${c.titulo}».") }
        OpcionPista.QuitarDescarga -> { musica.quitarDescarga(c); aviso("Se borró la descarga de «${c.titulo}».") }
        OpcionPista.VerEnMusica -> b.ref?.let { estado.abrirColeccion(it); irAMusica() } ?: buscarEnMusica(listOf(c.titulo, c.artista).filter { it.isNotBlank() }.joinToString(" "))
        OpcionPista.Artista -> {
            val a = c.artistas.firstOrNull()
            if (a?.id != null) { estado.abrirArtista(a.id, a.nombre); irAMusica() } else buscarEnMusica(a?.nombre ?: b.autor)
        }
        OpcionPista.Album -> {
            estado.irAAlbum(c, conocido = b.ref?.takeIf { it.tipo == TipoColeccion.Album }, afuera = alRegresar)
            irAMusica()
        }
        OpcionPista.Enlace -> musica.enlace(c)?.let { l ->
            val bien = runCatching { java.awt.Toolkit.getDefaultToolkit().systemClipboard.setContents(java.awt.datatransfer.StringSelection(l), null) }.isSuccess
            aviso(if (bien) "Enlace copiado." else l)
        }
    }
}

/** La banda sonora: se busca la primera vez que se abre y se recuerda mientras AIO esté abierto. */
@Composable
private fun rememberBanda(m: MotoresJuegos, g: Game, ficha: EstadoFicha, musica: MotorMusica?): BandaViva {
    var intento by remember { mutableIntStateOf(0) }
    var sinRed by remember { mutableStateOf(false) }
    LaunchedEffect(ficha.musica, intento) {
        if (!ficha.musica || musica == null || g.id in m.bandas) return@LaunchedEffect
        sinRed = false
        if (!m.fichaEnLinea) { sinRed = true; return@LaunchedEffect }
        try { m.bandas[g.id] = withContext(Dispatchers.IO) { BuscadorBanda.buscar(g.title, m.fuenteBanda) } }
        catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) { sinRed = true }
    }
    val b = m.bandas[g.id]
    val ahora = musica?.let { com.aio.musica.reproduccionQuieta(it) }
    val vista = when {
        musica == null -> BandaSonora(EstadoBanda.SinMusica)
        b != null -> BandaSonora(
            EstadoBanda.Lista, b.titulo, listOf(b.autor, BuscadorBanda.resumen(b.canciones)).filter { it.isNotBlank() }.joinToString(" · "),
            b.canciones.map { c -> PistaBanda(c.titulo, c.duracion, c.id) }, b.portada ?: g.artwork.cover?.location,
            esAlbum = b.ref?.tipo == TipoColeccion.Album,
            suena = ahora?.actual?.let { a -> b.canciones.indexOfFirst { it.id == a.id }.takeIf { it >= 0 } }, sonando = ahora?.sonando == true,
        )
        g.id in m.bandas -> BandaSonora(EstadoBanda.NoEncontrada, portada = g.artwork.cover?.location)
        sinRed -> BandaSonora(EstadoBanda.SinRed, portada = g.artwork.cover?.location)
        else -> BandaSonora(EstadoBanda.Buscando, portada = g.artwork.cover?.location)
    }
    return BandaViva(
        vista,
        // la que ya está puesta se pausa o sigue; otra empieza la lista desde ahí
        tocar = { i -> if (b != null && musica != null) { if (vista.suena == i) musica.alternarPausa() else musica.reproducir(b.canciones, i, origen = b.ref) } },
        buscarOtraVez = { m.bandas.remove(g.id); intento++ },
    )
}
