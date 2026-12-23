package com.aio.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.platform.LocalDensity
import com.aio.cine.TrailerCorto
import com.aio.cine.tv
import com.aio.entrada.Boton
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.ManejarMapa
import com.aio.entrada.TipoEvento
import com.aio.entrada.rememberMapaEnfoque
import com.aio.juegos.AccionesDescubrir
import com.aio.juegos.AccionesPaginaFuente
import com.aio.juegos.AccionesVerMas
import com.aio.juegos.AmigoJuego
import com.aio.juegos.DatoPagina
import com.aio.juegos.DatosPaginaFuente
import com.aio.juegos.DestacadoDescubrir
import com.aio.juegos.EstadoDescubrir
import com.aio.juegos.EstadoJuegos
import com.aio.juegos.EstadoPaginaFuente
import com.aio.juegos.FilasDescubrir
import com.aio.juegos.JuegoCatalogo
import com.aio.juegos.MedidasDescubrir
import com.aio.juegos.MiniTrailerPaginaMs
import com.aio.juegos.NombresCatalogo
import com.aio.juegos.PaginaFuente
import com.aio.juegos.PanelFuente
import com.aio.juegos.PantallaDescubrir
import com.aio.juegos.PortadaAbierta
import com.aio.juegos.RenglonPanel
import com.aio.juegos.SimilarFicha
import com.aio.juegos.Similares
import com.aio.juegos.TarjetaDescubrir
import com.aio.juegos.TrailerHallado
import com.aio.juegos.TrailerPortadaMs
import com.aio.juegos.TrailersDeJuegos
import com.aio.juegos.VecesMiniTrailer
import com.aio.juegos.VerMasDescubrir
import com.aio.juegos.VistaCatalogo
import com.aio.juegos.VistaDescubrir
import com.aio.juegos.opcionPuesta
import com.aio.juegos.textoPausado
import com.aio.juegos.estudioCorto
import com.aio.ui.SonidosNavegacion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Los tráileres de los juegos (uno para toda la app) y lo que está en pausa por ellos. Los pone AppAio. */
internal val LocalTrailersJuegos = staticCompositionLocalOf<TrailersDeJuegos?> { null }
internal val LocalPausadoPorTrailer = staticCompositionLocalOf<() -> Set<String>> { { emptySet() } }

/**
 * El tráiler de un juego: el que está hablado en tu idioma o, si no hay, en inglés con subtítulos (YouTube, como en Cine) si aparece
 * pronto; si no, el de Steam. Los dos se buscan a la vez, y desde antes de que se abra la portada, para que empiece enseguida.
 */
internal class BuscadorTrailerJuego(private val m: MotoresJuegos, private val alcance: CoroutineScope, private val enMiIdioma: suspend (String, Int?) -> TrailerHallado?, private val esperaMs: Long = 2_500L) {
    private val deSteam = java.util.concurrent.ConcurrentHashMap<String, TrailerHallado>()

    private val enCurso = java.util.concurrent.ConcurrentHashMap<String, kotlinx.coroutines.Deferred<TrailerHallado?>>()

    suspend fun buscar(clave: String): TrailerHallado? {
        if (!m.fichaEnLinea) return null
        val md = m.descubrir
        val nombre = md.datos[clave]?.nombre?.takeIf { it.isNotBlank() } ?: md.juego(clave)?.nombre ?: return null
        val anio = md.datos[clave]?.let { it.lanzamiento?.year ?: it.anio }
        // en el alcance de la app: lo que se pidió termina (y queda guardado) aunque ya se haya pasado a otra portada
        val steam = alcance.async(Dispatchers.IO) { deSteam[clave] ?: runCatching { md.trailerDe(clave) }.getOrNull()?.let { TrailerHallado(TrailerCorto(it.url)) }?.also { deSteam[clave] = it } }
        // si ya se está buscando (la portada aún no se abría), se espera esa misma búsqueda
        val mio = enCurso.compute(clave) { _, antes -> antes?.takeIf { it.isActive } ?: alcance.async(Dispatchers.IO) { runCatching { enMiIdioma(nombre, anio) }.getOrNull() } }!!
        return withTimeoutOrNull(esperaMs) { mio.await() } ?: steam.await() ?: mio.await()
    }
}

/** El catálogo de Descubrir ya armado: todo, y lo que pasa la búsqueda y los filtros de «Ver más». */
private class Catalogo(val todas: List<TarjetaDescubrir>, val visibles: List<TarjetaDescubrir>, val destacados: List<DestacadoDescubrir>)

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
                .mapNotNull { t -> nombres[t.amigo]?.let { AmigoJuego(it.name, com.aio.juegos.colorAmigo(it.id)) } }
            VistaCatalogo.tarjeta(j, info, md.precio(j.clave)).copy(amigos = amigos)
        }
    }
    val visibles = remember(tarjetas, d.firma()) { d.aplicar(tarjetas) }
    val destacados = remember(md.juegos, md.datos, md.precios, md.tipoCambio) { VistaCatalogo.destacados(md.juegos, md.datos) { md.precio(it) } }
    return Catalogo(tarjetas, visibles, destacados)
}

/** Descubrir con tus fuentes de verdad: la pantalla principal y «Ver más», con la misma animación del Inicio a la Biblioteca. */
@Composable
internal fun PestanaDescubrir(app: EstadoAio, m: MotoresJuegos, estado: EstadoJuegos, abrirEnlace: (String) -> Unit) {
    val md = m.descubrir
    val d = estado.descubrir
    val focoRaiz = LocalFocoRaiz.current
    val catalogo = rememberCatalogo(m, d)
    val libre = estado.ficha == null && estado.descarga == null && estado.fuentesDe == null && !estado.lossless && estado.iniciandoConStart == null
    val sinJuegos = when {
        !md.cargado -> "Leyendo tus fuentes…"
        md.fuentes.isEmpty() -> "Todavía no tienes fuentes. Agrégalas en Configuración › Juegos › Descargas de otras fuentes. AIO no trae fuentes propias."
        md.juegos.isEmpty() -> md.actualizando ?: "Tus fuentes no tienen juegos todavía."
        else -> null
    }
    // Buscar desde el menú lateral: a la caja de «Ver más»
    LaunchedEffect(estado.pedirBusqueda) { if (estado.pedirBusqueda) { estado.pedirBusqueda = false; d.abrirVerMas(buscar = true) } }
    // al pasar de juego en su página, la lista de atrás sigue al juego que se ve (al volver con B está ahí)
    LaunchedEffect(estado.descarga) { estado.descarga?.let { d.enfocarId = it } }

    val trailers = LocalTrailersJuegos.current
    DisposableEffect(trailers) { onDispose { trailers?.soltarSonido() } }
    var abierta by remember { mutableStateOf<PortadaAbierta?>(null) }
    var trailerDestacado by remember { mutableStateOf(false) }
    val destacado = catalogo.destacados.getOrNull(d.destacado % catalogo.destacados.size.coerceAtLeast(1))?.copy(actual = d.destacado % catalogo.destacados.size.coerceAtLeast(1))
    val enPrincipal = d.vista == VistaDescubrir.Principal && !d.deslizando
    // el tráiler: el de la portada abierta o el que se pidió del destacado; uno a la vez y solo con esta pantalla al frente
    val alFrente = libre && enPrincipal && !app.menuPrincipal
    val pedido = if (!alFrente) null else if (trailerDestacado) destacado?.id else abierta?.id
    val densidad = LocalDensity.current
    val grande = com.aio.cine.LocalTrailerGrande.current
    LaunchedEffect(trailers, pedido, trailerDestacado, grande?.intento) {
        if (trailers == null || pedido == null) return@LaunchedEffect
        val (w, h) = with(densidad) { if (trailerDestacado) 1920.tv.roundToPx() to 600.tv.roundToPx() else MedidasDescubrir.Abierta.roundToPx() to MedidasDescubrir.Alto.roundToPx() }
        // el destacado es ancho: a 1280 basta
        val e = minOf(1f, 1280f / w)
        trailers.ver(pedido, (w * e).toInt(), (h * e).toInt(), TrailerPortadaMs)
        if (trailerDestacado) trailerDestacado = false
    }
    // con el enfoque en una portada, el tráiler del destacado se quita
    LaunchedEffect(d.foco.fila) { if (d.foco.fila != com.aio.juegos.FilaDestacado) trailerDestacado = false }
    // el destacado cambia solo cada 8 s, menos mientras estás en sus botones o se ve su tráiler
    LaunchedEffect(catalogo.destacados.size, d.foco.fila, trailerDestacado, alFrente) {
        while (alFrente && catalogo.destacados.size > 1 && !trailerDestacado && d.foco.fila != com.aio.juegos.FilaDestacado) {
            delay(8000)
            d.destacado = (d.destacado + 1) % catalogo.destacados.size
        }
    }
    val filas = remember(catalogo.todas, d.categoria) {
        FilasDescubrir.sinSaltos(d.filasVistas, FilasDescubrir.de(d.categoria, catalogo.todas), d.foco.fila).also { d.filasVistas = it }
    }
    fun abrir(t: TarjetaDescubrir, lista: List<TarjetaDescubrir>) = estado.abrirDescarga(t.id, lista.map { it.id })
    // para «Populares», «En oferta» y los géneros hacen falta datos de Steam: además de lo que se ve, los más nuevos sin consultar
    fun pedirDatos(ids: List<String>, extra: Int) = md.pedir(ids, d.candidatasSinDatos(catalogo.todas, extra))
    val cambiarPestana = { x: Int -> estado.moverPestana(x) }

    DeslizarPantallas(
        d.vista == VistaDescubrir.VerMas, d.deslizando, { d.deslizando = false },
        primera = {
            PantallaDescubrir(
                d, filas, destacado, activa = libre && enPrincipal, trailers = trailers, trailerDestacado = trailerDestacado, aviso = sinJuegos, totalJuegos = catalogo.todas.size,
                pausado = textoPausado(LocalPausadoPorTrailer.current()), conAgregar = estado.agregar != null, alAbrirPortada = { abierta = it },
                acciones = AccionesDescubrir(
                    alPantallaCompleta = {
                        if (trailerDestacado) destacado?.let { x -> x.id?.let { trailers?.agrandar(it, x.titulo, x.fondo) } }
                        else abierta?.let { p -> filas.firstOrNull { it.clave == p.fila }?.juegos?.getOrNull(p.indice) }?.let { trailers?.agrandar(it.id, it.nombre, it.fondo) }
                    },
                    alIrAPestana = { estado.pestana = it },
                    alVer = { t -> abrir(t, filas.firstOrNull { it.clave == d.foco.fila }?.juegos ?: listOf(t)) },
                    alVerDestacado = { destacado?.id?.let { id -> estado.abrirDescarga(id, catalogo.destacados.mapNotNull { it.id }) } },
                    alMoverDestacado = { x -> val n = catalogo.destacados.size; if (n > 0) { trailerDestacado = false; d.destacado = (d.destacado + x + n) % n } },
                    alTrailerDestacado = { trailerDestacado = !trailerDestacado },
                    alSonido = { trailers?.let { it.silenciado = !it.silenciado } },
                    alVerMas = { buscar -> d.abrirVerMas(buscar) },
                    alAtras = { app.abrirMenuLateral() },
                    alCambiarPestana = cambiarPestana,
                    alPedirDatos = { ids -> pedirDatos(ids, 60) },
                ),
            )
        },
        segunda = {
            val mapaPanel = rememberMapaEnfoque()
            val encima = d.menu != null || d.panelFiltros
            ManejarMapa(mapaPanel, activa = libre && encima && !d.deslizando) { e ->
                if (e.tipo == TipoEvento.Pulsar && (e.boton == Boton.B || (e.boton == Boton.Y && d.panelFiltros))) {
                    d.menu = null; d.panelFiltros = false
                    runCatching { focoRaiz?.requestFocus() }
                    mapaPanel.enfocado = null
                    true
                } else e.boton in setOf(Boton.LB, Boton.RB, Boton.LT, Boton.RT, Boton.X, Boton.Y)
            }
            LaunchedEffect(d.menu) { opcionPuesta(d, catalogo.todas)?.let { mapaPanel.enfocado = it } }
            VerMasDescubrir(
                d, catalogo.visibles, comparar = { t -> md.preciosEnTiendas(t.id) }, activa = libre && d.vista == VistaDescubrir.VerMas && !d.deslizando,
                aviso = sinJuegos, catalogo = catalogo.todas, fuentesDisponibles = md.fuentes.filter { it.enabled }.map { it.name }, mapaPanel = mapaPanel, conAgregar = estado.agregar != null,
                acciones = AccionesVerMas(
                    alVer = { t -> abrir(t, catalogo.visibles) },
                    alTienda = { p -> abrirEnlace(p.enlace) },
                    alVolver = { d.volverAPrincipal() },
                    alCambiarPestana = cambiarPestana, alIrAPestana = { estado.pestana = it },
                    alSoltarTexto = { runCatching { focoRaiz?.requestFocus() } },
                    alPedirDatos = { ids -> pedirDatos(ids, if (d.usaSteam()) 120 else 0) },
                ),
            )
        },
    )
}

/** Horas como se leen: «22 h», «7.5 h»; «—» si no se sabe. */
private fun horas(h: Double?): String = when {
    h == null -> "—"
    h >= 10 || h % 1.0 < 0.05 -> "${Math.round(h)} h"
    else -> "%.1f h".format(java.util.Locale.US, h)
}

/** Lo que muestra la página de [j] con lo que se sabe hasta ahora. */
internal fun datosDePagina(m: MotoresJuegos, j: JuegoCatalogo, similares: List<SimilarFicha>?): DatosPaginaFuente {
    val md = m.descubrir
    val info = md.datos[j.clave]?.takeIf { !it.sinSteam }
    val f = md.fichas[j.clave]
    val t = VistaCatalogo.tarjeta(j, md.datos[j.clave], md.precio(j.clave))
    val tiendas = md.preciosEnTiendas(j.clave)
    val menor = tiendas.firstOrNull { it.menor }
    val buscando = m.fichaEnLinea && (f == null || f.steamMs == 0L) && md.datos[j.clave]?.sinSteam != true
    val sinDato = if (buscando) "Buscando…" else "—"
    val lanzamiento = info?.lanzamiento?.takeIf { it.isAfter(java.time.LocalDate.now()) }?.let { "${it.dayOfMonth}/${it.monthValue}/${it.year}" } ?: (info?.lanzamiento?.year ?: info?.anio)?.toString()
    return DatosPaginaFuente(
        id = j.clave, nombre = t.nombre,
        recuadros = listOfNotNull(f?.desarrollador?.let(::estudioCorto), "Steam".takeIf { info != null }, f?.clasificacion),
        // las categorías de la comunidad y, si no hay, los géneros de la tienda
        categorias = VistaCatalogo.descriptores(info, 4).ifEmpty { f?.generos.orEmpty() }.joinToString(" · "),
        descripcion = info?.descripcion ?: if (buscando) "Buscando de qué trata…" else "Steam no tiene la descripción de este juego.",
        acerca = f?.acerca, fuentes = j.fuentes.size,
        comprar = when { menor == null -> "Ver en Steam"; (menor.pesos ?: 0.0) <= 0.0 -> "Gratis en ${menor.tienda}"; else -> "Comprar · ${menor.texto} en ${menor.tienda}" },
        datos = listOf(
            DatoPagina("Editor", f?.editor ?: sinDato), DatoPagina("Desarrollador", f?.desarrollador ?: sinDato), DatoPagina("Lanzamiento", lanzamiento ?: sinDato),
            DatoPagina("Historia principal", if (f == null || f.horasMs == 0L) (if (m.fichaEnLinea) "Buscando…" else "—") else horas(f.horas?.historia)),
            DatoPagina("Completarlo al 100 %", if (f == null || f.horasMs == 0L) (if (m.fichaEnLinea) "Buscando…" else "—") else horas(f.horas?.todo)),
            DatoPagina("Reseñas en Steam", info?.porcentaje?.let { "$it % positivas" } ?: sinDato),
            DatoPagina("Precio más bajo", menor?.let { (if (it.aprox) "≈ " else "") + "${it.texto} · ${it.tienda}" } ?: sinDato),
            DatoPagina("Tamaño", NombresCatalogo.peso(j.bytes) ?: "—"),
            DatoPagina("Similares", when { similares == null -> "Buscando…"; similares.isEmpty() -> "—"; similares.size == 1 -> "1 juego"; else -> "${similares.size} juegos" }, "similares".takeIf { !similares.isNullOrEmpty() }),
        ),
        capturas = f?.capturas.orEmpty(), avisoCapturas = if (buscando) "Buscando capturas…" else "Steam no tiene capturas de este juego.",
        tiendas = tiendas, color = t.color, fondo = t.fondo, miniaturaTrailer = f?.trailer?.miniatura,
    )
}

/** La página de un juego de tus fuentes, encima de Descubrir (diseño V). */
@Composable
internal fun PantallaPaginaFuente(m: MotoresJuegos, estado: EstadoJuegos, j: JuegoCatalogo, abrirEnlace: (String) -> Unit) {
    val md = m.descubrir
    val e = remember(j.clave) { EstadoPaginaFuente() }
    val mapa = remember(j.clave) {
        com.aio.entrada.MapaEnfoque().apply {
            // de la descripción y los botones, → va al mini tráiler (y ← regresa), no a lo de abajo que cae en diagonal
            val arriba = setOf("acerca", "comprar", "fuentes")
            permite = { desde, b, hacia -> when { b == Boton.Derecha && desde in arriba -> hacia == "fuentes" || hacia == "trailer"; b == Boton.Izquierda && desde == "trailer" -> hacia in arriba; else -> true } }
        }
    }
    val mapaPanel = rememberMapaEnfoque()
    val desplazar = rememberScrollState()
    val alcance = rememberCoroutineScope()
    val trailers = LocalTrailersJuegos.current
    val alFrente = estado.ficha == null && estado.fuentesDe == null
    LaunchedEffect(j.clave) { mapa.enfocado = "comprar" }
    // al abrirla, sus datos: lo guardado al momento y lo demás según conteste cada servicio
    LaunchedEffect(j.clave) { md.completarFicha(j.clave, m.fichaEnLinea) }
    var similares by remember(j.clave) { mutableStateOf<List<SimilarFicha>?>(null) }
    LaunchedEffect(j.clave, md.juegos) {
        val base = withContext(Dispatchers.IO) { md.parecidosA(j.nombre, md.datos[j.clave]?.appId, m.fichaEnLinea) }
        similares = withContext(Dispatchers.Default) { Similares.elegir(j.nombre, base, md.juegos, md.datos, precio = md::precio) }
    }
    // el mini tráiler: solo al abrir, dos veces y quieto; con el cuadro (A) empieza otra vez
    var intento by remember(j.clave) { mutableIntStateOf(0) }
    val densidad = LocalDensity.current
    val grande = com.aio.cine.LocalTrailerGrande.current
    LaunchedEffect(trailers, j.clave, intento, alFrente, grande?.intento) {
        if (trailers == null || !alFrente) return@LaunchedEffect
        val (w, h) = with(densidad) { 656.tv.roundToPx() to 369.tv.roundToPx() }
        trailers.ver(j.clave, w, h, MiniTrailerPaginaMs, veces = VecesMiniTrailer, quedarse = true)
    }
    DisposableEffect(trailers) { onDispose { trailers?.soltarSonido() } }
    val datos = datosDePagina(m, j, similares)
    fun pasarA(d: Int) { estado.juegoAlLado(j.clave, d)?.takeIf { md.juego(it) != null }?.let { estado.descarga = it; SonidosNavegacion.mover() } }
    fun enGrande() { trailers?.agrandar(j.clave, datos.nombre, datos.fondo) }
    ManejarMapa(mapa, activa = alFrente && e.panel == PanelFuente.Ninguno && e.captura < 0) { ev ->
        if (ev.tipo != TipoEvento.Pulsar) return@ManejarMapa false
        when (ev.boton) {
            Boton.X -> { estado.fuentesDe = j.clave; SonidosNavegacion.elegir(); true }
            Boton.LB, Boton.RB -> { pasarA(if (ev.boton == Boton.LB) -1 else 1); true }
            Boton.LT, Boton.RT, Boton.Y -> true
            Boton.Vista -> if (trailers != null && trailers.sinTrailer != j.clave) { enGrande(); SonidosNavegacion.elegir(); true } else false
            Boton.B -> { estado.descarga = null; true }
            else -> false
        }
    }
    LaunchedEffect(e.panel) {
        if (e.panel == PanelFuente.Similares) { androidx.compose.runtime.withFrameNanos { }; mapaPanel.enfocarPrimero() } else mapaPanel.enfocado = null
        desplazar.scrollTo(0)
    }
    ManejarMapa(mapaPanel, activa = alFrente && e.panel != PanelFuente.Ninguno) { ev ->
        when (ev.boton) {
            Boton.Arriba, Boton.Abajo -> { if (ev.baja && e.panel == PanelFuente.Acerca) alcance.launch { desplazar.scrollTo(desplazar.value + (if (ev.boton == Boton.Abajo) 1 else -1) * with(densidad) { 120.tv.roundToPx() }) }; true }
            Boton.B -> { if (ev.tipo == TipoEvento.Pulsar) e.panel = PanelFuente.Ninguno; true }
            Boton.Guia, Boton.Menu -> false
            else -> true
        }
    }
    // la captura a pantalla completa: ← → y B
    fun irACaptura(n: Int) { if (n in datos.capturas.indices) { e.captura = n; SonidosNavegacion.mover() } }
    fun cerrarCaptura() { mapa.enfocado = "captura:${e.captura.coerceAtMost(com.aio.juegos.CapturasALaVista - 1)}"; e.captura = -1; SonidosNavegacion.atras() }
    com.aio.juegos.ManejarVisor(alFrente && e.captura >= 0, e.captura, ::irACaptura, ::cerrarCaptura)
    CompositionLocalProvider(LocalMapaEnfoque provides mapa, com.aio.juegos.LocalDesplazarAcerca provides desplazar.takeIf { e.panel == PanelFuente.Acerca }) {
        PaginaFuente(
            datos, e, trailers = trailers, mapaPanel = mapaPanel, pausado = textoPausado(LocalPausadoPorTrailer.current()),
            renglones = similares.orEmpty().map { RenglonPanel(it.id, it.nombre, listOf(it.detalle, it.motivo).filter { x -> x.isNotBlank() }.joinToString(" · "), it.precio) },
            acciones = AccionesPaginaFuente(
                alComprar = { (datos.tiendas.firstOrNull { it.menor } ?: datos.tiendas.firstOrNull())?.let { abrirEnlace(it.enlace) } },
                alFuentes = { estado.fuentesDe = j.clave },
                alElegirRenglon = { r -> estado.abrirDescarga(r.id, similares.orEmpty().map { it.id }) },
                alTienda = { abrirEnlace(it.enlace) },
                alTrailer = { intento++ }, alPantallaCompleta = ::enGrande,
                alIrACaptura = ::irACaptura, alCerrarCaptura = ::cerrarCaptura,
            ),
        )
    }
}
