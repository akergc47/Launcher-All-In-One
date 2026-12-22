package com.aio.juegos

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.configuracion.ColoresAjustes
import com.aio.configuracion.n
import com.aio.configuracion.ns
import com.aio.entrada.Boton
import com.aio.entrada.LocalDespachador
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.ManejarMapa
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.MapaEnfoque
import com.aio.entrada.TipoEvento
import com.aio.entrada.accion
import com.aio.entrada.rememberMapaEnfoque
import com.aio.shell.BarraBotones
import com.aio.shell.GlifoBoton
import com.aio.shell.Pista
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.ImagenPortada
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.PortadaBase
import com.aio.ui.SonidosNavegacion
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.clavesCss
import com.aio.ui.conGrosor
import com.aio.ui.fondoMovilCss
import com.aio.ui.medida
import com.aio.ui.pesoCss
import com.aio.ui.rellenar
import com.aio.ui.tapaElRaton
import com.aio.ui.texto
import com.aio.ui.titulo
import kotlin.math.roundToInt

/** Lo que hacen los botones de la página del juego (los pone la app). */
class AccionesFicha(
    val alCerrar: () -> Unit = {},
    val alJugar: () -> Unit = {},
    val alCalificar: (Int) -> Unit = {},
    val alFavorito: (Boolean) -> Unit = {},
    val alAbrirCarpeta: () -> Unit = {},
    val alGuardarDatos: (DatosEditables) -> Unit = {},
    /** Pasar al juego de al lado de la lista de donde se abrió (null: no hay uno de ese lado). */
    val alAnterior: (() -> Unit)? = null,
    val alSiguiente: (() -> Unit)? = null,
    /** Similares: el mini tráiler de uno (otra vez: lo detiene), abrirlo en Descubrir y, sin juegos ahí, agregar una fuente. */
    val alTrailer: (SimilarFicha) -> Unit = {},
    val alDetenerTrailer: () -> Unit = {},
    val alAbrirEnDescubrir: (SimilarFicha) -> Unit = {},
    val alAgregarFuentes: () -> Unit = {},
    /** Banda sonora: tocar desde una pista (la que suena: pausa o sigue), bajarla y buscarla otra vez. */
    val alReproducirPista: (Int) -> Unit = {},
    val alDescargarBanda: () -> Unit = {},
    val alBuscarBanda: () -> Unit = {},
    /** Portada, fondo y logo: otras 4, poner una y agregar la clave de SteamGridDB. */
    val alOtrasImagenes: (TipoImagen) -> Unit = {},
    val alElegirImagen: (TipoImagen, String) -> Unit = { _, _ -> },
    val alPonerClave: () -> Unit = {},
)

/** Botones que siempre llegan a la app (los menús). */
private val BotonesGlobales = setOf(Boton.Menu, Boton.Guia, Boton.Vista)

/** Las filas de la página, en su orden: qué son, su explicación (a la derecha) y lo que hace A. */
internal enum class FilaFicha(val clave: String, val titulo: String, val ayuda: String, val conA: String) {
    Jugar("jugar", "Jugar", "Abre el juego con su animación de inicio. AIO cuenta las horas que juegas.", "Jugar"),
    Favorito("favorito", "Favorito", "Los favoritos tienen su propio filtro en la Biblioteca y en el Inicio.", "Marcar o quitar"),
    Calificar("calificar", "Tu calificación", "De una a cinco estrellas. Es tuya: aparte de la de la comunidad.", "Una estrella más"),
    Similares("similares", "Juegos similares", "Diez juegos de Descubrir que se parecen a este, cada uno con su mini tráiler.", "Ver"),
    Musica("musica", "Banda sonora", "La busca en YouTube Music y la toca con tu reproductor de Música. Sigue sonando aunque salgas de aquí.", "Abrir"),
    Portadas("portadas", "Portada, fondo y logo", "Elige entre cuatro opciones de cada una y busca otras cuatro las veces que quieras. Se usan en toda AIO.", "Cambiar"),
    Partidas("partidas", "Partidas guardadas", "Los respaldos de tus partidas de este juego.", "Abrir"),
    Editar("editar", "Editar datos", "Nombre, saga, género, lanzamiento, ejecutable y argumentos.", "Editar"),
    Carpeta("carpeta", "Archivos locales", "Abre la carpeta del juego en el Explorador de Windows.", "Abrir carpeta");

    companion object { fun de(clave: Any?) = entries.firstOrNull { it.clave == clave } }
}

/** Lo que dice la barra de abajo según lo que está abierto y lo enfocado. */
internal fun pistasFicha(estado: EstadoFicha, acciones: AccionesFicha, enfocada: Any?, d: FichaDatos): List<Pista> {
    val mover = Pista("↑ ↓", "Subir y bajar")
    val k = enfocada as? String
    val regresar = Pista("B", "Regresar")
    if (estado.iniciando) return listOf(Pista("B", "Cerrar la animación"))
    if (estado.musica) return listOfNotNull(mover, Pista("A", when {
        k?.startsWith("pista:") == true -> if (d.bandaSonora?.suena == k.removePrefix("pista:").toIntOrNull() && d.bandaSonora?.sonando == true) "Pausar" else "Tocar"
        else -> "Elegir"
    }, destacada = true), Pista("B", "Volver al juego"))
    return when (estado.panel) {
        PanelFicha.Ninguno -> listOfNotNull(
            mover,
            Pista("← →", "Cambiar estrellas", destacada = true).takeIf { k == FilaFicha.Calificar.clave },
            Pista("A", FilaFicha.de(k)?.conA ?: "Elegir", destacada = k != FilaFicha.Calificar.clave),
            Pista("LB · RB", "Juego anterior / siguiente").takeIf { acciones.alAnterior != null || acciones.alSiguiente != null },
            Pista("B", "Atrás"),
        )
        PanelFicha.Similares -> listOfNotNull(
            mover, Pista("← →", "Tráiler o Descubrir").takeIf { d.similares.isNotEmpty() },
            Pista("A", when {
                k?.startsWith("trailer:") == true -> if (d.trailer?.id == k.removePrefix("trailer:") && d.trailer.fase in setOf(FaseTrailer.Buscando, FaseTrailer.Sonando)) "Detener el tráiler" else "Ver mini tráiler"
                k?.startsWith("descubrir:") == true -> "Abrir en Descubrir"
                else -> "Elegir"
            }, destacada = true), if (d.trailer != null) Pista("B", "Quitar el tráiler") else regresar,
        )
        PanelFicha.Portadas -> listOf(Pista("← →", "Elegir imagen"), Pista("A", if (k?.startsWith("arte:") == true) "Usar esta" else "Elegir", destacada = true), Pista("Y", "Buscar otras 4"), Pista("LB · RB", "Portada, fondo o logo"), regresar)
        PanelFicha.Editar -> listOf(Pista("↑ ↓ ← →", "Moverse"), Pista("A", if (k?.startsWith("campo:") == true) "Escribir" else "Elegir", destacada = true), Pista("B", "Cancelar"))
        PanelFicha.Partidas -> listOf(mover, Pista("A", "Elegir", destacada = true), regresar)
    }
}

/**
 * Página de un juego, a pantalla completa (sin la barra de pestañas), con la misma idea que Configuración: a la izquierda la
 * portada y sus datos; en medio, una sola lista de filas grandes, con Jugar aparte y lo enfocado bien claro; a la derecha, lo
 * que hace la fila enfocada, tus amigos y cuánto te falta; abajo, la barra de botones, que cambia con lo enfocado. Lo que
 * lleva más pasos se abre encima (FichaCapas.kt). No usa desenfoques: es ligera para la Legion Go.
 */
@Composable
fun FichaJuego(
    d: FichaDatos,
    estado: EstadoFicha,
    modifier: Modifier = Modifier,
    acciones: AccionesFicha = AccionesFicha(),
    /** El mapa de enfoque de la página (la app lo guarda para pasar el enfoque al juego de al lado). */
    mapaPagina: MapaEnfoque = rememberMapaEnfoque(),
    /** Hacia dónde se llegó: -1 vino del anterior (la página entra desde la izquierda), 1 del siguiente, 0 se abrió. */
    direccion: Int = 0,
    /** El cuadro de ahora del mini tráiler (se lee solo al dibujarlo). */
    cuadroTrailer: () -> ImageBitmap? = { null },
) {
    // con el control: la cruceta recorre las filas de la página o, si hay algo abierto encima, solo lo suyo
    val mapaPanel = rememberMapaEnfoque()
    val mapaMusica = rememberMapaEnfoque()
    val hayPanel = estado.panel != PanelFicha.Ninguno
    // ← → en la calificación la cambian: no saltan a otro control
    remember(mapaPagina) { mapaPagina.permite = { desde, b, _ -> desde != FilaFicha.Calificar.clave || (b != Boton.Izquierda && b != Boton.Derecha) } }
    // lo que no usa la página no pasa a la pantalla de atrás (salvo Menú y Guía; RT, jugar, sin panel abierto)
    fun propio(e: com.aio.entrada.EventoEntrada) = e.boton !in BotonesGlobales
    fun calificar(r: Int) { estado.calificar(r); acciones.alCalificar(r) }
    fun cerrarPanel() { acciones.alDetenerTrailer(); estado.panel = PanelFicha.Ninguno }
    ManejarMapa(mapaPagina, activa = !hayPanel && !estado.musica && !estado.iniciando) { e ->
        if (e.baja && mapaPagina.enfocado == FilaFicha.Calificar.clave && (e.boton == Boton.Izquierda || e.boton == Boton.Derecha)) {
            val r = (estado.calificacion + if (e.boton == Boton.Derecha) 1 else -1).coerceIn(0, 5)
            if (r != estado.calificacion) { SonidosNavegacion.mover(); calificar(r) }
            return@ManejarMapa true
        }
        if (e.tipo != TipoEvento.Pulsar) return@ManejarMapa propio(e)
        when (e.boton) {
            Boton.B -> { acciones.alCerrar(); true }
            Boton.X -> { calificar(if (estado.calificacion >= 5) 1 else estado.calificacion + 1); true }
            Boton.Y -> { estado.panel = PanelFicha.Editar; true }
            Boton.LB -> { acciones.alAnterior?.invoke(); true }
            Boton.RB -> { acciones.alSiguiente?.invoke(); true }
            Boton.LT -> { estado.panel = PanelFicha.Similares; true }
            // RT: jugar (lo hace la app, con la animación de inicio)
            Boton.RT -> false
            else -> propio(e)
        }
    }
    ManejarMapa(mapaPanel, activa = hayPanel) { e ->
        if (e.tipo != TipoEvento.Pulsar) return@ManejarMapa propio(e)
        when {
            // con un tráiler puesto, B primero lo quita
            e.boton == Boton.B && estado.panel == PanelFicha.Similares && d.trailer != null -> { acciones.alDetenerTrailer(); true }
            e.boton == Boton.B -> { cerrarPanel(); true }
            estado.panel == PanelFicha.Portadas && (e.boton == Boton.LB || e.boton == Boton.RB) -> {
                val t = TipoImagen.entries
                estado.tipoArte = t[(estado.tipoArte.ordinal + (if (e.boton == Boton.LB) -1 else 1) + t.size) % t.size]
                mapaPanel.enfocado = null
                SonidosNavegacion.mover(); true
            }
            estado.panel == PanelFicha.Portadas && e.boton == Boton.Y -> { SonidosNavegacion.elegir(); acciones.alOtrasImagenes(estado.tipoArte); true }
            else -> propio(e)
        }
    }
    ManejarMapa(mapaMusica, activa = estado.musica) { e ->
        if (e.tipo == TipoEvento.Pulsar && e.boton == Boton.B) { estado.musicaSaliendo = true; true } else propio(e)
    }
    ManejarEntrada(activo = estado.iniciando) { e ->
        if (e.tipo == TipoEvento.Pulsar && e.boton == Boton.B) estado.iniciando = false
        true
    }
    // al abrir, el enfoque ya está en Jugar (o donde lo deje la app al pasar de juego)
    LaunchedEffect(mapaPagina) { withFrameNanos { }; withFrameNanos { }; withFrameNanos { }; if (mapaPagina.enfocado == null) mapaPagina.enfocado = FilaFicha.Jugar.clave }
    // sin control ni teclado (capturas de revisión) no hay enfoque
    val conEnfoque = LocalDespachador.current != null
    Column(modifier.fillMaxSize().tapaElRaton().background(AioColores.Fondo)) {
        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
            CompositionLocalProvider(LocalMapaEnfoque provides mapaPagina.takeIf { conEnfoque }) {
                // la página entra desde el lado hacia donde se pasó
                val entrada = remember { Animatable(if (direccion == 0) 1f else 0f) }
                LaunchedEffect(Unit) { if (direccion != 0) entrada.animateTo(1f, tween(240, easing = com.aio.ui.EaseOutCss)) }
                PaginaFicha(
                    d, estado, acciones,
                    Modifier.fillMaxSize().graphicsLayer {
                        val v = entrada.value
                        alpha = v
                        translationX = (1f - v) * direccion * 36.dp.toPx()
                    },
                )
            }
            CompositionLocalProvider(LocalMapaEnfoque provides mapaPanel.takeIf { conEnfoque }) { PanelesFicha(d, estado, acciones, cuadroTrailer, ::cerrarPanel) }
            CompositionLocalProvider(LocalMapaEnfoque provides mapaMusica.takeIf { conEnfoque }) { if (estado.musica) BandaSonoraFicha(d, estado, acciones) }
            if (estado.avisoCarpeta) AvisoCarpeta(d, estado)
            if (estado.iniciando) AnimacionInicio(d, estado)
        }
        BarraFicha(estado, acciones, d, mapaPagina, mapaPanel, mapaMusica)
    }
}

/** La barra de abajo (aparte: cambia con cada movimiento y lo demás no). */
@Composable
private fun BarraFicha(estado: EstadoFicha, acciones: AccionesFicha, d: FichaDatos, pagina: MapaEnfoque, panel: MapaEnfoque, musica: MapaEnfoque) {
    val enfocada = when { estado.musica -> musica.enfocado; estado.panel != PanelFicha.Ninguno -> panel.enfocado; else -> pagina.enfocado ?: FilaFicha.Jugar.clave }
    BarraBotones(pistasFicha(estado, acciones, enfocada, d), linea = true)
}

/** La página sin nada encima. */
@Composable
private fun PaginaFicha(d: FichaDatos, estado: EstadoFicha, acciones: AccionesFicha, modifier: Modifier = Modifier) {
    Box(modifier) {
        FondoFicha(d, Modifier.fillMaxWidth().height(AltoFondoFicha))
        Row(Modifier.fillMaxSize().padding(start = 48.dp, end = 48.dp, top = 36.dp), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
            Column(Modifier.width(230.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                PortadaFicha(d, estado)
                DatosFicha(d)
            }
            Column(Modifier.width(620.dp).fillMaxHeight()) {
                LogoFicha(d)
                Spacer(Modifier.height(10.dp))
                FilaTienda(d)
                Spacer(Modifier.height(16.dp))
                Filas(estado, acciones, Modifier.weight(1f))
            }
            Column(Modifier.weight(1f).fillMaxHeight()) {
                Box(Modifier.fillMaxWidth().height(230.dp), contentAlignment = Alignment.TopEnd) { JuegoDeAlLado(acciones.alAnterior, acciones.alSiguiente) }
                Column(Modifier.fillMaxWidth().weight(1f).clipToBounds(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AyudaFicha(estado)
                    d.duracion?.let { TarjetaDuracion(it, Modifier.fillMaxWidth()) }
                    TarjetaAmigos(d, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

/** Hasta dónde llega el fondo del juego. */
private val AltoFondoFicha = 465.dp

/**
 * El fondo del juego (o su degradado que se mueve) y encima, detrás de la portada, negro que pierde fuerza hacia la
 * derecha: lleno hasta el 28 %, a la mitad en el 60 % y nada al final (lo mismo que cubría el desenfoque de antes). Abajo se
 * funde con la página. Son dos degradados fijos: sin capas aparte ni desenfoque.
 */
@Composable
private fun FondoFicha(d: FichaDatos, modifier: Modifier) {
    val pagina = AioColores.Fondo
    Box(modifier.clipToBounds().drawWithContent {
        drawContent()
        drawRect(Brush.horizontalGradient(0f to Color.Black, 0.28f to Color.Black, 0.6f to Color.Black.copy(alpha = 0.55f), 1f to Color.Transparent))
        drawRect(Brush.verticalGradient(0.38f to pagina.copy(alpha = 0f), 1f to pagina))
    }) {
        if (d.fondo != null) Box(Modifier.fillMaxSize().background(d.degradadoFondo.first().second)) { ImagenPortada(d.fondo, Modifier.fillMaxSize()) }
        else Box(Modifier.fillMaxSize().fondoMovilCss(120f, *d.degradadoFondo.toTypedArray(), duracionMs = 9000))
    }
}

/** Curva de la entrada de la portada y del corazón. */
private val CurvaEntrada = CubicBezierEasing(0.2f, 1.2f, 0.35f, 1f)

/**
 * La portada de 230×330 (con su degradado que se mueve si no hay imagen). Al abrir la página entra desde abajo,
 * creciendo y con brillo (0.7 s); al pulsar Jugar se aprieta y rebota (0.6 s).
 */
@Composable
private fun PortadaFicha(d: FichaDatos, estado: EstadoFicha) {
    val entrada = remember { Animatable(0f) }
    LaunchedEffect(Unit) { if (estado.animarEntrada) entrada.animateTo(1f, tween(700, easing = LinearEasing)) else entrada.snapTo(1f) }
    val apriete = remember { Animatable(1f) }
    LaunchedEffect(estado.presionada) {
        if (estado.presionada == 0) return@LaunchedEffect
        apriete.snapTo(0f)
        apriete.animateTo(1f, tween(600, easing = LinearEasing))
    }
    val curvaApriete = CubicBezierEasing(0.3f, 1.6f, 0.4f, 1f)
    Box(
        Modifier.graphicsLayer {
            val t = entrada.value
            // covIn: translateY(24) scale(.86) brillo 1.6 → nada; opacidad 0 → 1 al 60 %
            val sube = clavesCss(t, CurvaEntrada, 0f to 24f, 1f to 0f)
            val escala = clavesCss(t, CurvaEntrada, 0f to 0.86f, 1f to 1f) *
                clavesCss(apriete.value, curvaApriete, 0f to 1f, 0.3f to 0.93f, 0.7f to 1.06f, 1f to 1f)
            translationY = sube * density
            scaleX = escala; scaleY = escala
            alpha = clavesCss(t, CurvaEntrada, 0f to 0f, 0.6f to 1f, 1f to 1f).coerceIn(0f, 1f)
        }.drawWithContent {
            val b = clavesCss(entrada.value, CurvaEntrada, 0f to 1.6f, 1f to 1f)
            if (b > 1.001f) {
                drawIntoCanvasBrillo(b) { drawContent() }
            } else drawContent()
        },
    ) {
        PortadaBase(
            color = d.degradadoPortada.first().second,
            enfocada = false,
            ancho = 230.dp,
            alto = 330.dp,
            insignia = d.tienda.insignia,
            colorInsignia = d.tienda.color,
            fondoMovil = if (d.portada == null) d.degradadoPortada else null,
        ) {
            if (d.portada != null) ImagenPortada(d.portada, Modifier.fillMaxSize(), estado.portadaAnimada)
            else CajaCss(Modifier.fillMaxSize().padding(10.dp), alineacion = Alignment.BottomStart) {
                Texto(d.nombre, texto(13.sp, FontWeight.Bold, Color.White, interlineado = 15.6.sp))
            }
        }
    }
}

/** filter: brightness(b) sobre lo que dibuje [bloque]. */
private fun androidx.compose.ui.graphics.drawscope.ContentDrawScope.drawIntoCanvasBrillo(b: Float, bloque: () -> Unit) {
    val pintura = androidx.compose.ui.graphics.Paint().apply {
        colorFilter = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(b, 0f, 0f, 0f, 0f, 0f, b, 0f, 0f, 0f, 0f, 0f, b, 0f, 0f, 0f, 0f, 0f, 1f, 0f)))
    }
    drawContext.canvas.saveLayer(androidx.compose.ui.geometry.Rect(Offset.Zero, size), pintura)
    bloque()
    drawContext.canvas.restore()
}

/** El logo del juego o, sin logo, su nombre en grande. */
@Composable
private fun LogoFicha(d: FichaDatos) {
    Box(Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.BottomStart) {
        if (d.logo != null) com.aio.ui.ImagenAjustada(d.logo, Modifier.width(330.dp).height(80.dp), Alignment.BottomStart)
        else Texto(d.nombre, titulo(if (d.nombre.length > 26) 30.sp else 40.sp), lineas = 2)
    }
}

/** Tienda y dónde está instalado. */
@Composable
private fun FilaTienda(d: FichaDatos) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        CajaCss(Modifier.clip(RoundedCornerShape(6.dp)).background(d.tienda.color).padding(vertical = 2.dp, horizontal = 7.dp)) {
            Texto(d.tienda.insignia, texto(11.sp, FontWeight.ExtraBold, AioColores.TextoSecundario), sinCorte = true)
        }
        // con el logo a la vista, el nombre va aquí
        Texto(listOfNotNull(d.nombre.takeIf { d.logo != null }, d.tienda.nombre, d.ubicacion).joinToString(" · "), texto(14.sp, color = AioColores.TextoSecundario), lineas = 1)
    }
}

/** Los cinco datos, uno por renglón. */
@Composable
private fun DatosFicha(d: FichaDatos) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        d.datos.forEach { x ->
            Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Texto(x.titulo, texto(12.5.sp, color = ColoresAjustes.Detalle), sinCorte = true)
                    Texto(x.valor, texto(15.sp, FontWeight.Bold), sinCorte = true)
                }
                Texto(x.detalle, texto(11.sp, color = ColoresAjustes.Tenue), lineas = 1)
            }
        }
    }
}

// ───────────── La lista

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

@Composable
private fun Filas(estado: EstadoFicha, acciones: AccionesFicha, modifier: Modifier) {
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 12.dp)) {
        BotonJugar { estado.presionada++; acciones.alJugar() }
        Spacer(Modifier.height(8.dp))
        FilaDe(FilaFicha.Favorito, AioIconos.Corazon, alElegir = { estado.alternarFavorito(); acciones.alFavorito(estado.favorito) }) {
            Valor(if (estado.favorito) "Sí" else "No")
            CorazonFavorito(estado)
        }
        FilaDe(FilaFicha.Calificar, AioIconos.Estrella, "X", alElegir = {
            val r = if (estado.calificacion >= 5) 1 else estado.calificacion + 1
            estado.calificar(r); acciones.alCalificar(r)
        }) { Estrellas(estado, acciones) }
        FilaDe(FilaFicha.Similares, AioIconos.Capas, "LT", alElegir = { estado.panel = PanelFicha.Similares }) { Flecha() }
        FilaDe(FilaFicha.Musica, AioIconos.Musica, alElegir = { estado.musica = true; estado.musicaSaliendo = false }) { Flecha() }
        FilaDe(FilaFicha.Portadas, AioIconos.Imagen, alElegir = { estado.panel = PanelFicha.Portadas }) { Flecha() }
        FilaDe(FilaFicha.Partidas, AioIconos.Sincronizar, alElegir = { estado.panel = PanelFicha.Partidas }) { Flecha() }
        FilaDe(FilaFicha.Editar, AioIconos.Editar, "Y", alElegir = { estado.panel = PanelFicha.Editar }) { Flecha() }
        FilaDe(FilaFicha.Carpeta, AioIconos.Carpeta, alElegir = { estado.avisoCarpeta = true; acciones.alAbrirCarpeta() }) { Flecha() }
    }
}

/** Jugar: la única fila llena del color principal; enfocada, con el borde blanco. */
@Composable
private fun BotonJugar(alElegir: () -> Unit) {
    val si = enfocada(FilaFicha.Jugar.clave)
    val acento = LocalAioTema.current.acento
    val forma = RoundedCornerShape(16.n)
    Row(
        Modifier.medida("caja", "jugar").fillMaxWidth().heightIn(min = 64.dp).accionFicha(FilaFicha.Jugar.clave, 16.n, alElegir = alElegir)
            .clip(forma).background(if (si) lerp(acento, Color.White, 0.1f) else acento).let { if (si) it.border(3.dp, Color.White, forma) else it }.padding(horizontal = 24.n),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        AioIcono(rellenar(AioIconos.Jugar), Color.White, 24.dp)
        Texto("Jugar", texto(21.sp, FontWeight.ExtraBold, Color.White), Modifier.weight(1f), sinCorte = true)
        GlifoBoton("RT")
    }
}

/** Una fila como las de Configuración: ícono y nombre a la izquierda; su atajo y su valor a la derecha. */
@Composable
private fun FilaDe(f: FilaFicha, icono: ImageVector, atajo: String? = null, alElegir: () -> Unit, valor: @Composable () -> Unit) {
    val si = enfocada(f.clave)
    val acento = ColoresAjustes.acento
    val forma = RoundedCornerShape(16.n)
    Row(
        Modifier.medida("caja", "fila").fillMaxWidth().heightIn(min = 74.n).accionFicha(f.clave, 16.n, alElegir = alElegir)
            .clip(forma).background(if (si) ColoresAjustes.foco else Color.Transparent).let { if (si) it.border(1.5.dp, acento, forma) else it }.padding(horizontal = 24.n),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        AioIcono(icono, if (si) Color.White else ColoresAjustes.Detalle, 20.dp)
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Texto(f.titulo, texto(22.ns), sinCorte = true)
            if (atajo != null) GlifoBoton(atajo, lado = 19.dp)
        }
        valor()
    }
}

@Composable
private fun Valor(t: String) = Texto(t, texto(20.ns, FontWeight.SemiBold, ColoresAjustes.Valor), sinCorte = true)

@Composable
private fun Flecha() = Texto("›", texto(24.ns, FontWeight.SemiBold, ColoresAjustes.Valor.copy(alpha = 0.7f)), sinCorte = true)

/** Cinco estrellas (un clic pone esa calificación) con su nombre, que rebota cada vez que cambia. */
@Composable
private fun Estrellas(estado: EstadoFicha, acciones: AccionesFicha) {
    val r = estado.calificacion
    val color = colorCalificacion(r)
    val pop = remember { Animatable(1f) }
    LaunchedEffect(estado.giro) {
        if (estado.giro == 0) return@LaunchedEffect
        pop.snapTo(0f)
        pop.animateTo(1f, tween(400, easing = CubicBezierEasing(0.2f, 1.6f, 0.4f, 1f)))
    }
    val mapa = LocalMapaEnfoque.current
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Texto(
            nombreCalificacion(r), texto(20.ns, FontWeight.SemiBold, if (r == 0) ColoresAjustes.Tenue else color),
            Modifier.graphicsLayer { val e = 0.7f + 0.3f * pop.value; scaleX = e; scaleY = e; alpha = pop.value.coerceIn(0f, 1f) }, sinCorte = true,
        )
        Row {
            for (n in 1..5) {
                val llena = n <= r
                Box(Modifier.medida("caja", "estrella").clicFicha { mapa?.enfocado = FilaFicha.Calificar.clave; estado.calificar(n); acciones.alCalificar(n) }.padding(horizontal = 2.dp, vertical = 6.dp)) {
                    AioIcono(conGrosor(if (llena) rellenar(AioIconos.Estrella) else AioIconos.Estrella, 1.6f), if (llena) color else AioColores.EstrellaVacia, 22.dp)
                }
            }
        }
    }
}

/** Colores de las chispas del corazón y hacia dónde salen. */
private val Chispas = listOf(
    Triple(Color(0xFFFF4D6D), 0f, -26f), Triple(Color(0xFFFFD34D), 22f, -14f), Triple(Color(0xFFFF4D6D), 24f, 10f),
    Triple(Color(0xFF7C5CFF), 0f, 26f), Triple(Color(0xFFFFD34D), -24f, 10f), Triple(Color(0xFFFF4D6D), -22f, -14f),
)

/** El corazón de Favorito: al marcarlo se llena de rojo con un rebote y suelta seis chispas. */
@Composable
private fun CorazonFavorito(estado: EstadoFicha) {
    val golpe = remember { Animatable(1f) }
    LaunchedEffect(estado.golpesFavorito) {
        if (estado.golpesFavorito == 0) return@LaunchedEffect
        golpe.snapTo(0f)
        golpe.animateTo(1f, tween(600, easing = LinearEasing))
    }
    CajaCss(Modifier.medida("caja", "fav").size(26.dp), alineacion = Alignment.Center) {
        if (estado.favorito) {
            val rojo = Color(0xFFFF4D6D)
            // heartPop: .3 → 1.35 (55 %) → 1 en 0.55 s
            val t = (golpe.value * 600f / 550f).coerceAtMost(1f)
            val e = clavesCss(t, CubicBezierEasing(0.2f, 1.8f, 0.4f, 1f), 0f to 0.3f, 0.55f to 1.35f, 1f to 1f)
            AioIcono(rellenar(AioIconos.Corazon), rojo, 22.dp, Modifier.graphicsLayer { scaleX = e; scaleY = e })
            if (golpe.value < 1f && estado.chispas) {
                // burst: cada chispa de 6 se va a su lugar, se encoge a .2 y se apaga (0.6 s, ease-out)
                val c = com.aio.ui.EaseOutCss.transform(golpe.value)
                Chispas.forEach { (color, dx, dy) ->
                    Box(
                        Modifier.absolutoCss(izquierda = 10.dp, arriba = 10.dp, ancho = 6.dp, alto = 6.dp)
                            .graphicsLayer {
                                translationX = dx * c * density; translationY = dy * c * density
                                val s = 1f - 0.8f * c
                                scaleX = s; scaleY = s
                                alpha = 1f - c
                            }
                            .clip(CircleShape).background(color),
                    )
                }
            }
        } else {
            AioIcono(AioIconos.Corazon, AioColores.TextoSecundario, 22.dp)
        }
    }
}

// ───────────── A la derecha

private fun etiquetaPanel() = texto(15.ns, color = ColoresAjustes.Tenue, espaciado = (15 * 0.75f * 0.12f).sp)

@Composable
private fun Modifier.panelFicha(): Modifier = this.medida("caja", "card").clip(RoundedCornerShape(16.dp)).background(ColoresAjustes.Panel.copy(alpha = 0.92f)).padding(horizontal = 20.dp, vertical = 16.dp)

/** Lo que hace la fila enfocada. */
@Composable
private fun AyudaFicha(estado: EstadoFicha) {
    val mapa = LocalMapaEnfoque.current
    val f by remember(mapa) { derivedStateOf { FilaFicha.de(mapa?.enfocado) ?: FilaFicha.Jugar } }
    Column(Modifier.fillMaxWidth().panelFicha().heightIn(min = 92.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Texto(f.titulo, titulo(20.sp), lineas = 1)
        Texto(if (f == FilaFicha.Favorito && estado.favorito) "Está en tus favoritos. ${f.ayuda}" else f.ayuda, texto(14.sp, color = ColoresAjustes.Ayuda, interlineado = 20.sp))
    }
}

/** «Amigos que lo tienen (n)»: hasta cuatro, cada uno con su inicial, la tienda y qué está haciendo. */
@Composable
private fun TarjetaAmigos(d: FichaDatos, modifier: Modifier) {
    Column(modifier.panelFicha(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Texto(if (d.amigos.isEmpty()) "AMIGOS QUE LO TIENEN" else "AMIGOS QUE LO TIENEN (${d.amigos.size})", etiquetaPanel(), sinCorte = true)
        if (d.amigos.isEmpty()) Texto("Ninguno de tus amigos de Steam lo tiene, o falta tu clave de Steam en Configuración › Cuentas.", texto(12.5.sp, color = ColoresAjustes.Detalle))
        d.amigos.take(4).chunked(2).forEach { par ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                par.forEach { a ->
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        CajaCss(Modifier.size(32.dp).clip(CircleShape).background(a.color), alineacion = Alignment.Center) {
                            Texto(a.nombre.take(1).uppercase(), texto(13.sp, FontWeight.ExtraBold, Color.White), sinCorte = true)
                        }
                        Column(Modifier.weight(1f)) {
                            Texto(a.nombre, texto(13.5.sp, FontWeight.Bold), lineas = 1)
                            Texto("${a.tienda.nombre} · ${a.estado}", texto(11.5.sp, color = a.colorEstado), lineas = 1)
                        }
                    }
                }
                if (par.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        if (d.amigos.size > 4) Texto("y ${d.amigos.size - 4} más", texto(12.sp, color = ColoresAjustes.Tenue), sinCorte = true)
    }
}

/**
 * «¿Cuánto te falta?»: barra de 12 con historia, extras y 100 % (separados por rayas de 2) y lo que llevas encima
 * con el color principal.
 */
@Composable
private fun TarjetaDuracion(x: DuracionFicha, modifier: Modifier) {
    val acento = LocalAioTema.current.acento
    val violeta = Color(0xFF7C5CFF)
    val h = x.historia.roundToInt()
    val e = x.extras.roundToInt()
    val c = x.completo.roundToInt()
    ColumnaCss(modifier.panelFicha(), separacion = 10.dp) {
        FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
            Texto("¿CUÁNTO TE FALTA?", etiquetaPanel(), sinCorte = true)
            val falta = x.historia - x.tuyas
            Texto(
                if (falta > 0) "${horasAprox(falta)} para la historia" else "Ya pasaste la historia",
                texto(12.sp, color = AioColores.Apagado),
                sinCorte = true,
            )
        }
        ColumnaCss(separacion = 8.dp) {
            CajaCss(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)).background(AioColores.BordeTarjeta)) {
                FilaCss(Modifier.fillMaxWidth().height(12.dp), alinear = AlinearCss.Estirar) {
                    Box(Modifier.pesoCss(h.coerceAtLeast(1).toFloat()).background(violeta.copy(alpha = 0.38f)))
                    Box(Modifier.width(2.dp).background(AioColores.Apagado))
                    Box(Modifier.pesoCss((e - h).coerceAtLeast(1).toFloat()).background(violeta.copy(alpha = 0.24f)))
                    Box(Modifier.width(2.dp).background(AioColores.Apagado))
                    Box(Modifier.pesoCss((c - e).coerceAtLeast(1).toFloat()).background(violeta.copy(alpha = 0.13f)))
                }
                val pct = (x.tuyas / x.completo * 100).roundToInt().coerceIn(0, 100) / 100f
                Box(
                    Modifier.absolutoCss(izquierda = 0.dp, arriba = 0.dp, abajo = 0.dp, anchoPct = pct)
                        .clip(RoundedCornerShape(6.dp)).background(acento),
                )
            }
            FilaCss(separacion = 14.dp, envolver = true) {
                val est = texto(12.sp, color = AioColores.TextoSecundario)
                Texto("Tú: ${textoHoras((x.tuyas * 60).toLong())}", est, sinCorte = true)
                Texto("Historia ${horasAprox(x.historia)}", est, sinCorte = true)
                Texto("+ Extras ${horasAprox(x.extras)}", est, sinCorte = true)
                Texto("100 % ${horasAprox(x.completo)}", est, sinCorte = true)
            }
        }
    }
}
