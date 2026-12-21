package com.aio.juegos

import androidx.compose.foundation.layout.Spacer
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.aio.entrada.Boton
import com.aio.entrada.LocalDespachador
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.ManejarMapa
import com.aio.entrada.TipoEvento
import com.aio.entrada.accion
import com.aio.entrada.rememberMapaEnfoque
import com.aio.shell.FilaPistas
import com.aio.shell.Pista
import com.aio.shell.Seccion
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.Avatar
import com.aio.ui.Boton
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.FilaTarjetasCss
import com.aio.ui.ImagenPortada
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.LocalSombraTexto
import com.aio.ui.PortadaBase
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.alinearCss
import com.aio.ui.bordeCss
import com.aio.ui.bordePunteadoCss
import com.aio.ui.cajaCss
import com.aio.ui.clavesCss
import com.aio.ui.conGrosor
import com.aio.ui.degradadoLinealCss
import com.aio.ui.filtroFondo
import com.aio.ui.flexCss
import com.aio.ui.fondoMovilCss
import com.aio.ui.medida
import com.aio.ui.pesoCss
import com.aio.ui.rellenar
import com.aio.ui.sombraTextoCss
import com.aio.ui.tarjeta
import com.aio.ui.texto
import kotlin.math.roundToInt

/** Lo que hacen los botones de la página del juego (los pone la app). */
class AccionesFicha(
    val alCerrar: () -> Unit = {},
    val alJugar: () -> Unit = {},
    val alCalificar: (Int) -> Unit = {},
    val alFavorito: (Boolean) -> Unit = {},
    val alAbrirCarpeta: () -> Unit = {},
    val alGuardarDatos: (DatosEditables) -> Unit = {},
    val alAbrirSimilar: (JuegoBiblioteca) -> Unit = {},
    /** Pasar al juego de al lado de la lista de donde se abrió (null: no hay uno de ese lado). */
    val alAnterior: (() -> Unit)? = null,
    val alSiguiente: (() -> Unit)? = null,
    /** Un clic en una pestaña de la barra de arriba: cierra la página y va a esa pestaña de Juegos. */
    val alIrAPestana: (PestanaJuegos) -> Unit = {},
)

/** Botones que siempre llegan a la app (los menús). */
private val BotonesGlobales = setOf(Boton.Menu, Boton.Guia, Boton.MenuRapido, Boton.Vista)

/** Pistas de la página del juego. */
private val PistasFicha = listOf(
    Pista("A", "Elegir"), Pista("B", "Atrás"), Pista("X", "Calificar"), Pista("Y", "Editar datos"), Pista("LB · RB", "Juego anterior / siguiente"),
    Pista("LT", "Similares"), Pista("RT", "Jugar"),
)

/**
 * Página de un juego. Ilustración: diseno/ilustraciones/JuegosFicha.dc.html (con sus paneles y animaciones: portada
 * que entra y se aprieta al jugar, estrellas, corazón con chispas, Editar datos, Portadas, Partidas guardadas, Banda
 * sonora que baja desde arriba, Similares, Archivos locales y la animación de inicio).
 */
@Composable
fun FichaJuego(
    d: FichaDatos,
    estado: EstadoFicha,
    modifier: Modifier = Modifier,
    acciones: AccionesFicha = AccionesFicha(),
    /** El mapa de enfoque de la página (la app lo guarda para pasar el enfoque al juego de al lado). */
    mapaPagina: com.aio.entrada.MapaEnfoque = rememberMapaEnfoque(),
    /** Hacia dónde se llegó: -1 vino del anterior (la página entra desde la izquierda), 1 del siguiente, 0 se abrió. */
    direccion: Int = 0,
) {
    // con el control: la cruceta recorre los botones de la página o, si hay un panel abierto, solo los del panel
    val mapaPanel = rememberMapaEnfoque()
    val hayPanel = estado.panel != PanelFicha.Ninguno
    // lo que no usa la página no pasa a la pantalla de atrás (salvo Menú, Guía y el menú rápido; RT, jugar, sin panel abierto)
    fun propio(e: com.aio.entrada.EventoEntrada) = e.boton !in BotonesGlobales
    ManejarMapa(mapaPagina, activa = !hayPanel && !estado.musica && !estado.iniciando) { e ->
        if (e.tipo != TipoEvento.Pulsar) return@ManejarMapa propio(e)
        when (e.boton) {
            Boton.B -> { acciones.alCerrar(); true }
            Boton.X -> {
                val r = if (estado.calificacion >= 5) 1 else estado.calificacion + 1
                estado.calificar(r); acciones.alCalificar(r); true
            }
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
        if (e.tipo == TipoEvento.Pulsar && e.boton == Boton.B) { estado.panel = PanelFicha.Ninguno; true } else propio(e)
    }
    ManejarEntrada(activo = estado.musica) { e ->
        if (e.tipo == TipoEvento.Pulsar && (e.boton == Boton.B || e.boton == Boton.A)) { estado.musicaSaliendo = true; true } else e.baja
    }
    ManejarEntrada(activo = estado.iniciando) { e ->
        if (e.tipo == TipoEvento.Pulsar && e.boton == Boton.B) estado.iniciando = false
        true
    }
    CajaCss(modifier.fillMaxSize().background(AioColores.Fondo)) {
        // la página (también es el fondo que se desenfoca detrás de los paneles)
        // sin control ni teclado (capturas de revisión) no hay enfoque
        val conEnfoque = LocalDespachador.current != null
        CompositionLocalProvider(LocalMapaEnfoque provides mapaPagina.takeIf { conEnfoque }) {
            // el cuerpo de la página entra desde el lado hacia donde se pasó; la barra de arriba no se mueve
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
            BarraFicha(acciones, Modifier.zIndex(6f))
        }
        CompositionLocalProvider(LocalMapaEnfoque provides mapaPanel.takeIf { conEnfoque }) {
            CapasFicha(d, estado, acciones)
        }
    }
}

/** La página sin paneles encima. */
@Composable
internal fun PaginaFicha(d: FichaDatos, estado: EstadoFicha, acciones: AccionesFicha, modifier: Modifier = Modifier) {
    CajaCss(modifier) {
        // banda de arriba (portada animada, 440 de alto, al 95 %) y su sombra hacia el fondo
        Box(
            Modifier.absolutoCss(arriba = 0.dp, derecha = 0.dp, izquierda = 0.dp, alto = 440.dp)
                .graphicsLayer { alpha = 0.95f }
                .fondoMovilCss(135f, *d.degradadoBanda.toTypedArray()),
        )
        Box(
            Modifier.absolutoCss(arriba = 0.dp, derecha = 0.dp, izquierda = 0.dp, alto = 440.dp)
                .background(Brush.verticalGradient(0.3f to AioColores.Fondo.copy(alpha = 0f), 1f to AioColores.Fondo)),
        )
        ColumnaCss(Modifier.fillMaxSize()) {
            // el sitio de la barra de arriba (la dibuja FichaJuego encima, igual a la de Biblioteca y Descubrir)
            Spacer(Modifier.height(AltoBarraPestanas))
            // fondo grande del juego (position:absolute, debajo de la barra, hasta donde llegaba antes): queda encima de lo que no está posicionado
            FondoGrande(d, Modifier.absolutoCss(izquierda = 0.dp, derecha = 0.dp, arriba = AltoBarraPestanas, alto = 376.dp - AltoBarraPestanas).zIndex(1f))
            // portada e información (position:relative; z-index 1: encima del fondo grande)
            FilaCss(
                Modifier.zIndex(2f).fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 6.dp),
                separacion = 26.dp,
                alinear = AlinearCss.Fin,
                envolver = true,
            ) {
                PortadaFicha(d, estado)
                ColumnaCss(Modifier.flexCss(crecer = 1f, base = 0.dp, minimo = 320.dp), separacion = 10.dp) {
                    Logo(d)
                    FilaTienda(d)
                    Calificacion(estado, acciones)
                    BotonesFicha(estado, acciones)
                }
            }
            // los cinco datos
            FilaCss(Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 18.dp), separacion = 10.dp, envolver = true) {
                d.datos.forEach { x ->
                    ColumnaCss(
                        Modifier.flexCss(crecer = 1f, base = 140.dp, minimo = 0.dp).tarjeta().padding(vertical = 12.dp, horizontal = 14.dp),
                        separacion = 3.dp,
                    ) {
                        Texto(x.titulo, texto(12.sp, color = AioColores.Apagado), sinCorte = true)
                        Texto(x.valor, texto(20.sp, FontWeight.Bold), sinCorte = true)
                        Texto(x.detalle, texto(12.sp, color = AioColores.Apagado), sinCorte = true)
                    }
                }
            }
            FilaTarjetasCss(Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 12.dp), separacion = 12.dp) {
                TarjetaAmigos(d, Modifier.flexCss(crecer = 1f, base = 700.dp))
                d.duracion?.let { TarjetaDuracion(it, Modifier.flexCss(crecer = 1f, base = 300.dp)) }
            }
            Box(Modifier.pesoCss(1f))
            FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
                FilaPistas(PistasFicha, llenar = false)
            }
        }
    }
}

/**
 * La barra de arriba de la página de un juego: la misma de Biblioteca, Descubrir y Descargas (mismo alto, letra y chips,
 * con su fondo liso), con «Biblioteca» marcada; a la derecha, pasar al juego anterior y al siguiente (LB y RB).
 */
@Composable
private fun BarraFicha(acciones: AccionesFicha, modifier: Modifier = Modifier) {
    BarraPestanasJuegos(
        PestanaJuegos.Biblioteca, modifier, alElegir = acciones.alIrAPestana, conGlifos = false,
        final = { JuegoDeAlLado(acciones.alAnterior, acciones.alSiguiente) },
    )
}

/**
 * «.hero»: el fondo del juego (o su degradado que se mueve) con la mitad izquierda desenfocada (blur 18, saturación
 * 115 %, se desvanece hacia la derecha), la sombra hacia abajo y la etiqueta de qué fondo es.
 */
@Composable
private fun FondoGrande(d: FichaDatos, modifier: Modifier) {
    val densidad = LocalDensity.current.density
    CajaCss(modifier.clip(RoundedCornerShape(0.dp))) {
        FondoHeroe(Modifier.absolutoCss(arriba = 0.dp, derecha = 0.dp, abajo = 0.dp, izquierda = 0.dp)) { m ->
            if (d.fondo != null) Box(m.background(d.degradadoFondo.first().second)) { ImagenPortada(d.fondo, Modifier.fillMaxSize()) }
            else Box(m.fondoMovilCss(120f, *d.degradadoFondo.toTypedArray(), duracionMs = 9000))
        }
        d.etiquetaFondo?.let { e ->
            CajaCss(
                Modifier.absolutoCss(derecha = 32.dp, arriba = 12.dp)
                    .clip(RoundedCornerShape(999.dp)).background(Color.Black.copy(alpha = 0.35f))
                    .padding(vertical = 4.dp, horizontal = 9.dp),
            ) { Texto(e, texto(11.sp, color = Color.White.copy(alpha = 0.7f)), sinCorte = true) }
        }
    }
}

/** Curva de la entrada de la portada y del corazón. */
private val CurvaEntrada = CubicBezierEasing(0.2f, 1.2f, 0.35f, 1f)

/**
 * La portada de 190×268 (con su degradado que se mueve si no hay imagen). Al abrir la página entra desde abajo,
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
            ancho = 190.dp,
            alto = 268.dp,
            insignia = d.tienda.insignia,
            colorInsignia = d.tienda.color,
            fondoMovil = if (d.portada == null) d.degradadoPortada else null,
        ) {
            if (d.portada != null) ImagenPortada(d.portada, Modifier.fillMaxSize(), estado.portadaAnimada)
            CajaCss(Modifier.fillMaxSize().padding(10.dp), alineacion = Alignment.BottomStart) {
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

/** El logo del juego (270×58) o, sin logo, el recuadro punteado de la ilustración o el nombre en grande. */
@Composable
private fun Logo(d: FichaDatos) {
    when {
        d.logo != null -> Box(Modifier.alinearCss(AlinearCss.Inicio).size(270.dp, 58.dp)) {
            com.aio.ui.ImagenAjustada(d.logo, Modifier.fillMaxSize())
        }
        d.recuadroLogo -> CajaCss(
            Modifier.alinearCss(AlinearCss.Inicio).size(270.dp, 58.dp).bordePunteadoCss(1.dp, Color.White.copy(alpha = 0.3f), 10.dp),
            alineacion = Alignment.Center,
        ) { Texto("Logo del juego (fondo transparente)", texto(12.sp, color = Color.White.copy(alpha = 0.6f)), sinCorte = true) }
        else -> CajaCss(Modifier.height(58.dp), alineacion = Alignment.CenterStart) {
            Texto(d.nombre, com.aio.ui.titulo(34.sp), lineas = 1)
        }
    }
}

/** Tienda y dónde está instalado. */
@Composable
private fun FilaTienda(d: FichaDatos) {
    FilaCss(separacion = 10.dp, envolver = true) {
        CajaCss(Modifier.clip(RoundedCornerShape(6.dp)).background(d.tienda.color).padding(vertical = 2.dp, horizontal = 7.dp)) {
            Texto(d.tienda.insignia, texto(11.sp, FontWeight.ExtraBold, AioColores.TextoSecundario), sinCorte = true)
        }
        Texto("${d.tienda.nombre} · ${d.ubicacion}", texto(14.sp, color = AioColores.TextoSecundario), sinCorte = true)
    }
}

/**
 * Cinco estrellas de 30 (botones con relleno 2; con 5 crecen a 1.12) y el nombre de la calificación (17, 800) que
 * aparece con un rebote cada vez que cambia.
 */
@Composable
private fun Calificacion(estado: EstadoFicha, acciones: AccionesFicha) {
    val r = estado.calificacion
    val color = colorCalificacion(r)
    FilaCss(separacion = 12.dp, envolver = true) {
        FilaCss(separacion = 1.dp) {
            for (n in 1..5) {
                val llena = n <= r
                val escala by animateFloatAsState(if (llena && r == 5) 1.12f else 1f, tween(250, easing = com.aio.ui.EaseCss))
                // botón: relleno 2 y la estrella en línea (el renglón deja 3 abajo: 34×37)
                Box(
                    Modifier.medida("caja", "estrella").size(34.dp, 37.dp).accion("estrella:$n", 8.dp) {
                        estado.calificar(n); acciones.alCalificar(n)
                    }.padding(2.dp),
                ) {
                    val icono = conGrosor(if (llena) rellenar(AioIconos.Estrella) else AioIconos.Estrella, 1.6f)
                    AioIcono(icono, if (llena) color else AioColores.EstrellaVacia, 30.dp, Modifier.graphicsLayer { scaleX = escala; scaleY = escala })
                }
            }
        }
        // pop: de .4 a 1 con opacidad, cubic-bezier(.2,1.6,.4,1), 0.55 s, cada vez que cambia
        val pop = remember { Animatable(1f) }
        // también al abrir la página (como en la ilustración)
        LaunchedEffect(estado.giro) {
            pop.snapTo(0f)
            pop.animateTo(1f, tween(550, easing = CubicBezierEasing(0.2f, 1.6f, 0.4f, 1f)))
        }
        Texto(
            nombreCalificacion(r),
            texto(17.sp, FontWeight.ExtraBold, color),
            Modifier.graphicsLayer {
                val v = pop.value
                val e = 0.4f + 0.6f * v
                scaleX = e; scaleY = e
                alpha = v.coerceIn(0f, 1f)
            },
            sinCorte = true,
        )
    }
}

/** Jugar, favorito y los demás botones de la página. */
@Composable
private fun BotonesFicha(estado: EstadoFicha, acciones: AccionesFicha) {
    val acento = LocalAioTema.current.acento
    FilaCss(separacion = 8.dp, envolver = true) {
        Boton(
            Modifier.accion("jugar", 12.dp) { estado.presionada++; acciones.alJugar() },
            fondo = acento,
            relleno = PaddingValues(vertical = 12.dp, horizontal = 26.dp),
        ) {
            AioIcono(AioIconos.Jugar, AioColores.Texto, 18.dp)
            Texto("Jugar", texto(15.sp, FontWeight.ExtraBold), sinCorte = true)
        }
        Favorito(estado, acciones)
        BotonFicha("editar", AioIconos.Editar, "Editar datos") { estado.panel = PanelFicha.Editar }
        BotonFicha("portadas", AioIconos.Imagen, "Portadas") { estado.panel = PanelFicha.Portadas }
        BotonFicha("partidas", AioIconos.Sincronizar, "Partidas guardadas") { estado.panel = PanelFicha.Partidas }
        BotonFicha("musica", AioIconos.Musica, "Banda sonora") { estado.musica = true; estado.musicaSaliendo = false }
        BotonFicha("similares", AioIconos.Capas, "Similares") { estado.panel = PanelFicha.Similares }
        BotonFicha("carpeta", AioIconos.Carpeta, "Archivos locales") { estado.avisoCarpeta = true; acciones.alAbrirCarpeta() }
    }
}

@Composable
private fun BotonFicha(clave: String, icono: androidx.compose.ui.graphics.vector.ImageVector, titulo: String, alElegir: () -> Unit) {
    Boton(Modifier.accion(clave, 12.dp, alElegir = alElegir)) {
        AioIcono(icono, AioColores.Texto, 17.dp)
        Texto(titulo, texto(14.sp), sinCorte = true)
    }
}

/** Colores de las chispas del corazón y hacia dónde salen. */
private val Chispas = listOf(
    Triple(Color(0xFFFF4D6D), 0f, -26f), Triple(Color(0xFFFFD34D), 22f, -14f), Triple(Color(0xFFFF4D6D), 24f, 10f),
    Triple(Color(0xFF7C5CFF), 0f, 26f), Triple(Color(0xFFFFD34D), -24f, 10f), Triple(Color(0xFFFF4D6D), -22f, -14f),
)

/** Favorito (44×44): al marcarlo el corazón se llena de rojo con un rebote y suelta seis chispas. */
@Composable
private fun Favorito(estado: EstadoFicha, acciones: AccionesFicha) {
    val golpe = remember { Animatable(1f) }
    LaunchedEffect(estado.golpesFavorito) {
        if (estado.golpesFavorito == 0) return@LaunchedEffect
        golpe.snapTo(0f)
        golpe.animateTo(1f, tween(600, easing = LinearEasing))
    }
    CajaCss(
        Modifier.medida("caja", "fav").size(44.dp).accion("favorito", 12.dp) { estado.alternarFavorito(); acciones.alFavorito(estado.favorito) }
            .clip(RoundedCornerShape(12.dp)).background(AioColores.Boton),
        alineacion = Alignment.Center,
    ) {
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
                        Modifier.absolutoCss(izquierda = 19.dp, arriba = 19.dp, ancho = 6.dp, alto = 6.dp)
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

/** «Amigos que lo tienen (n)»: cada amigo con su inicial, la tienda en la esquina y qué está haciendo. */
@Composable
private fun TarjetaAmigos(d: FichaDatos, modifier: Modifier) {
    ColumnaCss(modifier.tarjeta().padding(vertical = 14.dp, horizontal = 16.dp), separacion = 10.dp) {
        FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
            Texto("Amigos que lo tienen (${d.amigos.size})", texto(14.sp, FontWeight.Bold), sinCorte = true)
            Texto(d.notaAmigos, texto(12.sp, color = AioColores.Apagado), sinCorte = true)
        }
        if (d.amigos.isEmpty()) {
            Texto("Ninguno de tus amigos de Steam lo tiene, o falta tu clave de Steam en Configuración › General › Claves de servicios.", texto(12.sp, color = AioColores.Apagado))
        } else {
            FilaCss(Modifier.fillMaxWidth(), separacion = 10.dp, envolver = true) {
                d.amigos.forEach { a ->
                    FilaCss(
                        Modifier.flexCss(crecer = 1f, base = 140.dp, minimo = 0.dp).clip(RoundedCornerShape(12.dp)).background(AioColores.Tarjeta)
                            .padding(vertical = 8.dp, horizontal = 10.dp),
                        separacion = 10.dp,
                    ) {
                        CajaCss(Modifier.flexCss(encoger = 0f)) {
                            CajaCss(Modifier.size(38.dp).clip(CircleShape).background(a.color), alineacion = Alignment.Center) {
                                Texto(a.nombre.take(1).uppercase(), texto(14.sp, FontWeight.ExtraBold, Color.White), sinCorte = true)
                            }
                            val borde = bordeCss(1.5.dp)
                            CajaCss(
                                Modifier.absolutoCss(derecha = (-4).dp, abajo = (-3).dp)
                                    .cajaCss(a.tienda.color, 5.dp, borde, AioColores.Tarjeta)
                                    .padding(vertical = 1.dp, horizontal = 4.dp),
                            ) { Texto(a.tienda.insignia, texto(8.sp, FontWeight.ExtraBold), sinCorte = true) }
                        }
                        ColumnaCss(Modifier.flexCss(minimo = 0.dp)) {
                            Texto(a.nombre, texto(14.sp, FontWeight.Bold), lineas = 1)
                            Texto(a.estado, texto(12.sp, color = a.colorEstado), lineas = 1)
                        }
                    }
                }
            }
        }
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
    ColumnaCss(modifier.tarjeta().padding(vertical = 14.dp, horizontal = 16.dp), separacion = 10.dp) {
        FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
            Texto("¿Cuánto te falta?", texto(14.sp, FontWeight.Bold), sinCorte = true)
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
