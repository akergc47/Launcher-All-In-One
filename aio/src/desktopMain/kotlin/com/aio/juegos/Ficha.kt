package com.aio.juegos

import com.aio.ui.velo
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import com.aio.cine.tv
import com.aio.cine.tvsp
import com.aio.entrada.Boton
import com.aio.entrada.EventoEntrada
import com.aio.entrada.LocalDespachador
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.ManejarMapa
import com.aio.entrada.MapaEnfoque
import com.aio.entrada.TipoEvento
import com.aio.entrada.accion
import com.aio.entrada.rememberMapaEnfoque
import com.aio.shell.Pista
import com.aio.ui.ImagenAjustada
import com.aio.ui.ImagenPortadaEscalada
import com.aio.ui.SonidosNavegacion
import com.aio.ui.Texto
import com.aio.ui.medida
import com.aio.ui.tapaElRaton
import com.aio.ui.texto
import com.aio.ui.titulo

/*
 * La página de un juego de tu biblioteca (diseño U) y lo que se abre encima: una captura a pantalla completa (W), la banda
 * sonora que baja desde arriba (X), «Cambiar imagen» (Y) y el panel «Opciones» (OpcionesFicha.kt). Las capas están en
 * FichaCapas.kt. Medidas de 1920 × 1080 ([tv]).
 */

/** Lo que hacen los botones de la página del juego (los pone la app). */
class AccionesFicha(
    val alCerrar: () -> Unit = {},
    val alJugar: () -> Unit = {},
    /** De un juego que no está en tu biblioteca: su página en la tienda y su tráiler a pantalla completa. */
    val alVerEnTienda: () -> Unit = {},
    val alVerTrailer: () -> Unit = {},
    val alCalificar: (Int) -> Unit = {},
    val alFavorito: (Boolean) -> Unit = {},
    /** «Ocultar del inicio». */
    val alOcultar: (Boolean) -> Unit = {},
    /** «Archivos locales»: abre la carpeta del juego (y avisa con [EstadoFicha.avisoCarpeta]). */
    val alAbrirCarpeta: () -> Unit = {},
    val alGuardarDatos: (DatosEditables) -> Unit = {},
    /** Pasar al juego de al lado de la lista de donde se abrió (null: no hay uno de ese lado). */
    val alAnterior: (() -> Unit)? = null,
    val alSiguiente: (() -> Unit)? = null,
    /** Similares: callar o volver a oír su mini tráiler (empieza solo), ver su página en Steam y, sin juegos en tus fuentes, agregar una fuente. */
    val alSonidoTrailer: () -> Unit = {},
    val alAbrirEnTienda: (SimilarFicha) -> Unit = {},
    val alAgregarFuentes: () -> Unit = {},
    /** Banda sonora: tocar desde una pista (la que suena: pausa o sigue) y buscarla otra vez. */
    val alReproducirPista: (Int) -> Unit = {},
    val alBuscarBanda: () -> Unit = {},
    /** Las opciones de una canción de la banda sonora, y hacer una. */
    val opcionesDePista: (Int) -> List<OpcionPista> = { emptyList() },
    val alOpcionPista: (Int, OpcionPista) -> Unit = { _, _ -> },
    /** Portada, fondo y logo: otras 10, poner una y agregar la clave de SteamGridDB. */
    val alOtrasImagenes: (TipoImagen) -> Unit = {},
    val alElegirImagen: (TipoImagen, String) -> Unit = { _, _ -> },
    val alPonerClave: () -> Unit = {},
    /** Buscar imágenes con otro nombre (vacío: el del juego) y poner una de tu PC. */
    val alBuscarImagen: (TipoImagen, String) -> Unit = { _, _ -> },
    val alSubirImagen: (TipoImagen) -> Unit = {},
)

/** Botones que siempre llegan a la app (los menús). */
private val BotonesGlobales = setOf(Boton.Menu, Boton.Guia, Boton.Vista, Boton.L3, Boton.R3)

/** Los botones de la página, en su orden (el primero, Jugar, es el verde). */
enum class BotonFicha(val clave: String, val titulo: String) {
    Jugar("jugar", "Jugar"), Musica("musica", "Banda sonora"), Carpeta("carpeta", "Archivos locales"), Portada("portada", "Cambiar portada"), Opciones("opciones", "Opciones"),
    Tienda("tienda", "Ver en Steam"), Trailer("trailer", "Ver tráiler");

    companion object { val DeBiblioteca = listOf(Jugar, Musica, Carpeta, Portada, Opciones) }
}

internal val FocoLila = Color(0xFF2A3150)
internal fun Modifier.bordeLila(forma: Shape): Modifier = border(2.tv, Lila, forma)

/** Lo que dice la barra de abajo según lo que está abierto y lo enfocado. */
internal fun pistasFicha(estado: EstadoFicha, enfocada: Any?, d: FichaDatos): List<Pista> {
    val k = enfocada as? String
    val menu = Pista("≡", "Menú inicio")
    if (estado.iniciando) return listOf(Pista("B", "Cerrar la animación"))
    if (estado.captura >= 0) return emptyList() // el visor lleva la suya
    if (estado.musica && !estado.musicaSaliendo) {
        if (estado.opcionesPista >= 0) return listOf(Pista("↑ ↓", "Moverse"), Pista("A", "Elegir"), Pista("B", "Cerrar opciones"))
        val suena = d.bandaSonora?.suena?.let { k == "pista:$it" } == true
        return listOfNotNull(Pista("↑ ↓", "Moverse"), Pista("A", if (k == "buscarBanda") "Buscar" else if (suena && d.bandaSonora.sonando) "Pausar" else if (suena) "Seguir" else "Reproducir"), Pista("X", "Opciones").takeIf { k?.startsWith("pista:") == true }, Pista("B", "Cerrar (sube)"))
    }
    return when (estado.panel) {
        PanelFicha.Portadas -> listOf(
            Pista("↑ ↓ ← →", "Moverse"), Pista("A", when (k) { "otras" -> "Buscar"; "ponerClave" -> "Poner mi clave"; "textoArte" -> "Escribir"; "subirArte" -> "Abrir"; else -> "Elegir esta" }), Pista("X", "Buscar otras 10"), Pista("Y", "Otro nombre"),
            Pista("LB · RB", "Portada / Fondo / Logo"), Pista("B", "Regresar"),
        )
        PanelFicha.Similares -> listOfNotNull(
            Pista("↑ ↓", "Moverse"), Pista("A", if (k?.startsWith("similar:") == true) "Ver en Steam" else "Elegir"),
            Pista("X", "Sonido del tráiler").takeIf { d.trailer?.fase == FaseTrailer.Sonando }, Pista("B", "Regresar"),
        )
        PanelFicha.Editar -> listOf(PistaMoverse, Pista("A", if (k?.startsWith("campo:") == true) "Escribir" else "Elegir"), Pista("B", "Cancelar"))
        PanelFicha.Partidas -> listOf(Pista("↑ ↓", "Moverse"), Pista("A", "Elegir"), Pista("B", "Regresar"))
        PanelFicha.Ninguno ->
            if (estado.opciones) listOfNotNull(
                Pista("↑ ↓", "Moverse"), Pista("← →", "Estrellas").takeIf { k == OpcionFicha.Calificar.clave }, Pista("A", OpcionFicha.de(k)?.conA ?: "Elegir"), Pista("B", "Cerrar"),
            )
            else listOfNotNull(PistaMoverse, Pista("A", if (BotonFicha.Jugar in d.botones) "Jugar / abrir" else "Elegir"), Pista("X", "Opciones").takeIf { BotonFicha.Opciones in d.botones }, menu, Pista("B", d.regresaA))
    }
}

/** La página y sus capas. */
@Composable
internal fun FichaJuego(
    d: FichaDatos,
    estado: EstadoFicha,
    modifier: Modifier = Modifier,
    acciones: AccionesFicha = AccionesFicha(),
    /** El mapa de enfoque de la página (la app lo guarda para pasar el enfoque al juego de al lado). */
    mapaPagina: MapaEnfoque = rememberMapaEnfoque(),
    /** Hacia dónde se llegó: -1 vino del anterior (la página entra desde la izquierda), 1 del siguiente, 0 se abrió. */
    direccion: Int = 0,
    /** El mini tráiler de los juegos similares. */
    trailers: TrailersDeJuegos? = null,
) {
    // con el control: la cruceta recorre la página o, si hay algo abierto encima, solo lo suyo. Cada capa tiene su mapa: la
    // que se está yendo no se queda con el enfoque de la que llega
    val mapaOpciones = rememberMapaEnfoque()
    val mapaArte = rememberMapaEnfoque()
    val mapaPanel = rememberMapaEnfoque()
    val mapaMusica = rememberMapaEnfoque()
    val mapaPista = rememberMapaEnfoque()
    val arte = estado.panel == PanelFicha.Portadas
    val panel = estado.panel != PanelFicha.Ninguno && !arte
    val captura = estado.captura in d.capturas.indices
    // mientras la banda sonora sube, los botones ya son de la página
    val musica = estado.musica && !estado.musicaSaliendo
    val libre = !estado.iniciando && !musica && !captura
    // lo que no usa la página no pasa a la pantalla de atrás (salvo los menús)
    fun propio(e: EventoEntrada) = e.boton !in BotonesGlobales
    fun calificar(r: Int) { estado.calificar(r); acciones.alCalificar(r) }
    fun cerrarPanel() { if (estado.panel == PanelFicha.Editar) BorradoresFicha.olvidar(d.editables); estado.panel = PanelFicha.Ninguno }
    fun abrirOpciones() { mapaOpciones.enfocado = OpcionFicha.Favorito.clave; estado.opciones = true }
    fun cambiarArte(t: TipoImagen) { if (t != estado.tipoArte) { estado.tipoArte = t; mapaArte.enfocado = null; SonidosNavegacion.mover() } }

    ManejarMapa(mapaPagina, activa = libre && estado.panel == PanelFicha.Ninguno && !estado.opciones) { e ->
        if (e.tipo != TipoEvento.Pulsar) return@ManejarMapa propio(e)
        when (e.boton) {
            Boton.B -> { acciones.alCerrar(); true }
            Boton.X -> { if (BotonFicha.Opciones in d.botones) { SonidosNavegacion.elegir(); abrirOpciones() }; true }
            Boton.LB -> { acciones.alAnterior?.invoke(); true }
            Boton.RB -> { acciones.alSiguiente?.invoke(); true }
            // RT: jugar (lo hace la app, con la animación de inicio)
            Boton.RT -> false
            else -> propio(e)
        }
    }
    // se abrió ya con «Opciones» (X en el Inicio)
    remember(mapaOpciones) { if (estado.opciones && mapaOpciones.enfocado == null) mapaOpciones.enfocado = OpcionFicha.Favorito.clave }
    // ← → en la calificación la cambian: no saltan a otro control
    remember(mapaOpciones) { mapaOpciones.permite = { _, b, _ -> b != Boton.Izquierda && b != Boton.Derecha } }
    ManejarMapa(mapaOpciones, activa = libre && estado.opciones && estado.panel == PanelFicha.Ninguno) { e ->
        when {
            e.baja && mapaOpciones.enfocado == OpcionFicha.Calificar.clave && (e.boton == Boton.Izquierda || e.boton == Boton.Derecha) -> {
                val r = (estado.calificacion + if (e.boton == Boton.Derecha) 1 else -1).coerceIn(0, 5)
                if (r != estado.calificacion) { SonidosNavegacion.mover(); calificar(r) }
                true
            }
            e.tipo == TipoEvento.Pulsar && (e.boton == Boton.B || e.boton == Boton.X) -> { estado.opciones = false; true }
            else -> propio(e)
        }
    }
    ManejarMapa(mapaPanel, activa = libre && panel) { e ->
        if (e.tipo == TipoEvento.Pulsar && e.boton == Boton.X && estado.panel == PanelFicha.Similares) { acciones.alSonidoTrailer(); SonidosNavegacion.elegir(); return@ManejarMapa true }
        if (e.tipo != TipoEvento.Pulsar || e.boton != Boton.B) return@ManejarMapa propio(e)
        cerrarPanel()
        true
    }
    ManejarMapa(mapaArte, activa = libre && arte) { e ->
        if (e.tipo != TipoEvento.Pulsar) return@ManejarMapa propio(e)
        when (e.boton) {
            Boton.B -> { cerrarPanel(); true }
            Boton.LB, Boton.RB -> { val t = TipoImagen.entries; cambiarArte(t[(estado.tipoArte.ordinal + (if (e.boton == Boton.LB) -1 else 1) + t.size) % t.size]); true }
            Boton.X -> { SonidosNavegacion.elegir(); acciones.alOtrasImagenes(estado.tipoArte); true }
            Boton.Y -> { SonidosNavegacion.elegir(); mapaArte.enfocado = "textoArte"; estado.pedirTextoArte++; true }
            else -> propio(e)
        }
    }
    val conOpcionesPista = musica && estado.opcionesPista >= 0
    ManejarMapa(mapaMusica, activa = musica && !conOpcionesPista && !estado.iniciando) { e ->
        val pista = (mapaMusica.enfocado as? String)?.takeIf { it.startsWith("pista:") }?.removePrefix("pista:")?.toIntOrNull()
        when {
            e.tipo != TipoEvento.Pulsar -> propio(e)
            e.boton == Boton.B -> { estado.musicaSaliendo = true; true }
            e.boton == Boton.X && pista != null -> { SonidosNavegacion.elegir(); estado.opcionesPista = pista; true }
            else -> propio(e)
        }
    }
    ManejarMapa(mapaPista, activa = conOpcionesPista && !estado.iniciando) { e ->
        if (e.tipo == TipoEvento.Pulsar && (e.boton == Boton.B || e.boton == Boton.X)) { estado.opcionesPista = -1; true } else propio(e)
    }
    fun cerrarCaptura() { mapaPagina.enfocado = "captura:${estado.captura}"; estado.captura = -1; SonidosNavegacion.atras() }
    fun irACaptura(i: Int) { if (i in d.capturas.indices) { estado.captura = i; SonidosNavegacion.mover() } }
    ManejarVisor(captura && !estado.iniciando, estado.captura, ::irACaptura, ::cerrarCaptura)
    ManejarEntrada(activo = estado.iniciando) { e ->
        if (e.tipo == TipoEvento.Pulsar && e.boton == Boton.B) estado.iniciando = false
        true
    }
    // al abrir, el enfoque ya está en Jugar (o donde lo deje la app al pasar de juego)
    LaunchedEffect(mapaPagina) { withFrameNanos { }; withFrameNanos { }; withFrameNanos { }; if (mapaPagina.enfocado == null) mapaPagina.enfocado = d.botones.first().clave }
    // sin control ni teclado (capturas de revisión) no hay enfoque
    val conEnfoque = LocalDespachador.current != null
    val quieto = estado.transiciones == Transiciones.Ninguna
    fun entra(t: EnterTransition) = if (quieto) EnterTransition.None else t
    fun sale(t: ExitTransition) = if (quieto) ExitTransition.None else t

    Box(modifier.fillMaxSize().background(FondoDescubrir).clipToBounds().tapaElRaton()) {
        FondoPagina(d.degradadoFondo.first().second, d.fondo, derecha = 0f, medio = 0.25f)
        CompositionLocalProvider(LocalMapaEnfoque provides mapaPagina.takeIf { conEnfoque }) {
            // la página entra desde abajo al abrirse, o desde el lado hacia donde se pasó
            val entrada = remember { Animatable(if (direccion == 0 && !estado.animarEntrada) 1f else 0f) }
            // «Cambiar imagen» deja solo el fondo del juego: la página se desvanece mientras está
            val oculta by animateFloatAsState(if (arte) 0f else 1f, tween(if (quieto) 0 else 200))
            LaunchedEffect(Unit) { entrada.animateTo(1f, tween(if (direccion == 0) 320 else 240, easing = com.aio.ui.EaseOutCss)) }
            PaginaU(
                d, estado, acciones, ::abrirOpciones,
                Modifier.graphicsLayer {
                    val v = entrada.value
                    alpha = v * oculta
                    if (direccion == 0) translationY = (1f - v) * 24.tv.toPx() else translationX = (1f - v) * direccion * 48.tv.toPx()
                },
            )
        }
        // los velos van aparte de lo que entra: se oscurecen en su lugar
        AnimatedVisibility(estado.opciones, enter = entra(fadeIn(tween(200))), exit = sale(fadeOut(tween(180)))) { Box(Modifier.fillMaxSize().background(Color(0xFF08090E).copy(alpha = 0.72f))) }
        AnimatedVisibility(estado.opciones, enter = entra(slideInHorizontally(tween(260, easing = com.aio.ui.EaseOutCss)) { it / 3 } + fadeIn(tween(200))), exit = sale(slideOutHorizontally(tween(180)) { it / 3 } + fadeOut(tween(160)))) {
            CompositionLocalProvider(LocalMapaEnfoque provides mapaOpciones.takeIf { conEnfoque }) { OpcionesFicha(d, estado, acciones) { estado.opciones = false } }
        }
        CompositionLocalProvider(LocalMapaEnfoque provides mapaPanel.takeIf { conEnfoque }) { if (panel) PanelesFicha(d, estado, acciones, trailers, ::cerrarPanel) }
        AnimatedVisibility(arte, enter = entra(fadeIn(tween(220))), exit = sale(fadeOut(tween(180)))) {
            CompositionLocalProvider(LocalMapaEnfoque provides mapaArte.takeIf { conEnfoque }) { CambiarImagen(d, estado, acciones, ::cambiarArte) }
        }
        CompositionLocalProvider(LocalMapaEnfoque provides mapaMusica.takeIf { conEnfoque }) { if (estado.musica) BandaSonoraFicha(d, estado, acciones) }
        AnimatedVisibility(conOpcionesPista, enter = entra(fadeIn(tween(160)) + slideInHorizontally(tween(220, easing = com.aio.ui.EaseOutCss)) { it / 12 }), exit = sale(fadeOut(tween(140)))) {
            CompositionLocalProvider(LocalMapaEnfoque provides mapaPista.takeIf { conEnfoque }) { OpcionesDePista(d, estado, acciones) }
        }
        BarraFicha(estado, d, mapaPagina, mapaOpciones, mapaPanel, mapaArte, mapaMusica, Modifier.align(Alignment.BottomEnd))
        // la última que se vio se queda mientras se desvanece
        var vista by remember { mutableIntStateOf(0) }
        if (captura) vista = estado.captura
        AnimatedVisibility(captura, enter = entra(fadeIn(tween(220)) + scaleIn(tween(260, easing = com.aio.ui.EaseOutCss), 0.94f)), exit = sale(fadeOut(tween(180)))) {
            if (vista in d.capturas.indices) VisorCapturas(d.capturas, vista, d.degradadoFondo.first().second, ::irACaptura, ::cerrarCaptura, animar = !quieto)
        }
        estado.avisoCarpeta?.let { AvisoCarpeta(it, estado) }
        if (estado.iniciando) AnimacionInicio(d, estado)
    }
}

/** La barra de abajo (aparte: cambia con cada movimiento y lo demás no). */
@Composable
private fun BarraFicha(estado: EstadoFicha, d: FichaDatos, pagina: MapaEnfoque, opciones: MapaEnfoque, panel: MapaEnfoque, arte: MapaEnfoque, musica: MapaEnfoque, modifier: Modifier) {
    val mapa = when { estado.musica && !estado.musicaSaliendo -> musica; estado.panel == PanelFicha.Portadas -> arte; estado.panel != PanelFicha.Ninguno -> panel; estado.opciones -> opciones; else -> pagina }
    BarraPagina(pistasFicha(estado, mapa.enfocado, d), modifier)
}

/** La página sin nada encima. */
@Composable
private fun PaginaU(d: FichaDatos, estado: EstadoFicha, acciones: AccionesFicha, abrirOpciones: () -> Unit, modifier: Modifier) {
    Column(modifier.padding(start = 84.tv, top = 110.tv)) {
        // el nombre o, si elegiste uno, el logo del juego (el renglón mide lo mismo)
        Box(Modifier.height(76.tv), contentAlignment = Alignment.CenterStart) {
            if (d.logo != null) ImagenAjustada(d.logo, Modifier.wrapContentHeight(unbounded = true).size(620.tv, 104.tv), Alignment.CenterStart)
            else {
                val puntos = when { d.nombre.length > 40 -> 48; d.nombre.length > 24 -> 58; else -> 76 }
                Texto(d.nombre, titulo(puntos.tvsp).copy(lineHeight = puntos.tvsp), Modifier.wrapContentHeight(unbounded = true).widthIn(max = 1500.tv), lineas = 1)
            }
        }
        Row(Modifier.padding(top = 22.tv).height(34.tv), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.tv)) {
            d.recuadros.forEach { Recuadro(it) }
            if (d.categorias.isNotEmpty()) Texto(d.categorias, texto(20.tvsp, color = Color(0xFFC9D0DD)), Modifier.padding(start = 6.tv).widthIn(max = 700.tv), lineas = 1)
        }
        // en Steam son una o dos frases: casi siempre caben en dos renglones (su lugar se aparta: lo de abajo no salta al llegar)
        d.descripcion?.let { Texto(it, texto(23.tvsp, color = Color(0xFFE6E9F0), interlineado = 34.tvsp), Modifier.padding(top = 24.tv).heightIn(min = 69.tv).widthIn(max = 900.tv), lineas = 4) }
        Row(Modifier.padding(top = 28.tv), horizontalArrangement = Arrangement.spacedBy(14.tv)) {
            d.botones.forEach { b ->
                val jugar = b == d.botones.first()
                BotonGrande(
                    b.titulo, if (jugar) TonoBoton.Verde else TonoBoton.Vidrio, false,
                    Modifier.medida("caja", b.clave).accionConFoco(b.clave, 30) {
                        when (b) {
                            BotonFicha.Jugar -> acciones.alJugar()
                            BotonFicha.Musica -> { estado.musicaSaliendo = false; estado.musica = true }
                            BotonFicha.Carpeta -> acciones.alAbrirCarpeta()
                            BotonFicha.Portada -> { estado.tipoArte = TipoImagen.Portada; estado.panel = PanelFicha.Portadas }
                            BotonFicha.Opciones -> abrirOpciones()
                            BotonFicha.Tienda -> acciones.alVerEnTienda()
                            BotonFicha.Trailer -> acciones.alVerTrailer()
                        }
                    },
                    relleno = if (jugar) 44 else 26, puntos = if (jugar) 22 else 20,
                )
            }
        }
        Cuadricula(d.datos, arriba = 36, entre = 16) {}
        Texto("Capturas", texto(17.tvsp, color = TextoTenue), Modifier.padding(top = 24.tv, bottom = 10.tv), sinCorte = true)
        Row(Modifier.height(152.tv), horizontalArrangement = Arrangement.spacedBy(16.tv), verticalAlignment = Alignment.CenterVertically) {
            if (d.capturas.isEmpty()) Texto(d.avisoCapturas.orEmpty(), texto(18.tvsp, color = TextoTenue), sinCorte = true)
            d.capturas.forEachIndexed { i, c ->
                Box(Modifier.medida("caja", "captura").accionConFoco("captura:$i", 12) { estado.captura = i }.size(270.tv, 152.tv).clip(RoundedCornerShape(12.tv)).arteDeColor(d.degradadoFondo.first().second)) {
                    ImagenPortadaEscalada(c.mini, 270.tv, 152.tv, Modifier.fillMaxSize())
                    Box(Modifier.fillMaxSize().velo(0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.5f), vertical = true))
                }
            }
        }
    }
}

/** Como [accion] con el anillo de estas páginas, y un clic además le da el enfoque. */
@Composable
private fun Modifier.accionConFoco(clave: String, radio: Int, alElegir: () -> Unit): Modifier {
    val mapa = LocalMapaEnfoque.current
    return this.accion(clave, radio.tv, 4.tv) { mapa?.enfocado = clave; alElegir() }
}

/** ¿Está enfocada la acción [clave]? (solo se vuelve a componer cuando cambia para ella). */
@Composable
internal fun enfocada(clave: Any): Boolean {
    val mapa = LocalMapaEnfoque.current
    val si by remember(mapa, clave) { derivedStateOf { mapa?.enfocado == clave } }
    return si
}

/** Como [accion], y un clic además le da el enfoque (el mouse y el control ven lo mismo enfocado). */
@Composable
internal fun Modifier.accionFicha(clave: Any, radio: androidx.compose.ui.unit.Dp, anillo: Boolean = false, alElegir: () -> Unit): Modifier {
    val mapa = LocalMapaEnfoque.current
    return this.accion(clave, radio, anillo = anillo) { mapa?.enfocado = clave; alElegir() }
}
