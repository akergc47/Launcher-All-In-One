package com.aio.inicio

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.cine.TextoQueCabe
import com.aio.datos.GrupoFiltro
import com.aio.datos.JuegoCarrusel
import com.aio.entrada.Toque
import com.aio.entrada.arrastrable
import com.aio.shell.AltoBarraBotones
import com.aio.shell.BarraBotones
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.Boton
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.LocalAnimacionesVivas
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.cargarImagen
import com.aio.ui.cargarImagenEscalada
import com.aio.ui.contornoCss
import com.aio.ui.imagenEscaladaEnCache
import com.aio.ui.insistir
import com.aio.ui.medida
import com.aio.ui.texto
import com.aio.ui.velo
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/*
 * Inicio · Galería: una fila de portadas cuadradas arriba (la enfocada más grande, con el margen blanco), el nombre a su lado, el arte
 * del juego a pantalla completa y, abajo a la izquierda, su logo con Jugar, Detalles («…») y Filtrar. Medidas en dp de AIO (1440 × 810);
 * en pantallas más altas la fila se queda arriba y el logo con los botones, abajo.
 */

private val FondoGaleria = Color(0xFF0B0B0E)

/** La portada enfocada, las demás y lo que las separa. */
private val LadoGrande = 167.dp
private val LadoChica = 101.dp
private val EntreChicas = 7.dp
private val JuntoAGrande = 7.dp
/** Dónde empieza la enfocada: a su izquierda se asoman las que ya pasaron. */
private val IzquierdaGaleria = 188.dp
/** La fila empieza debajo de la barra de pestañas. */
private val ArribaFila = 92.dp
private val RadioPortada = 12.dp

/** Cuántas de las que ya pasaron se componen (las que se asoman a la izquierda). */
private const val Antes = 2

/** Cuánto se queda el enfoque en un juego antes de cambiar su logo (va con el fondo, que espera lo mismo). */
private const val ReposoLogoMs = 260L

/**
 * El Inicio estilo consola con las portadas en fila. Los mismos [juegos], [filtros], [estado] y [acciones] de los otros temas.
 * [animar]: false en las capturas.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun InicioGaleria(
    juegos: List<JuegoCarrusel>,
    enfocado: Int,
    filtros: List<GrupoFiltro>,
    modifier: Modifier = Modifier,
    estado: EstadoCarrusel = remember { EstadoCarrusel() },
    acciones: AccionesCarrusel = AccionesCarrusel(),
    animar: Boolean = true,
    aviso: AvisoInicio? = null,
    barra: (@Composable () -> Unit)? = null,
) {
    // la fila sigue al enfocado con un resorte: moverse solo vuelve a acomodar y dibujar, no a componer
    val posicion = remember { Animatable(enfocado.toFloat()) }
    val dedo = remember { DedoCarrusel() }
    LaunchedEffect(enfocado, animar) {
        if (!animar) posicion.snapTo(enfocado.toFloat())
        else if (dedo.moviendo && dedo.puesto == enfocado) Unit
        else posicion.animateTo(enfocado.toFloat(), spring(dampingRatio = 0.9f, stiffness = 460f))
    }
    val j = juegos.getOrNull(enfocado)
    BoxWithConstraints(modifier.fillMaxSize().background(FondoGaleria)) {
        val conAvisos = aviso != null && !estado.panelAbierto
        CajaCss(Modifier.fillMaxSize()) {
            if (j != null) FondoDelJuego(j, animar)
            // arriba para la barra y la fila, a la izquierda para el logo y los botones, abajo para las leyendas
            Box(Modifier.fillMaxSize().velo(0f to FondoGaleria.copy(alpha = 0.78f), 0.32f to FondoGaleria.copy(alpha = 0.3f), 0.6f to FondoGaleria.copy(alpha = 0f), 1f to FondoGaleria.copy(alpha = 0f)))
            Box(Modifier.fillMaxSize().velo(0f to FondoGaleria.copy(alpha = 0.7f), 0.2f to FondoGaleria.copy(alpha = 0.15f), 0.34f to FondoGaleria.copy(alpha = 0f), 0.7f to FondoGaleria.copy(alpha = 0f), 1f to FondoGaleria.copy(alpha = 0.85f), vertical = true))
            if (juegos.isEmpty()) CajaCss(Modifier.absolutoCss(izquierda = IzquierdaGaleria, arriba = ArribaFila + 60.dp)) { SinJuegos(estado) }
            else {
                FilaGaleria(
                    juegos, enfocado, maxWidth, posicion, estado.zona == ZonaCarrusel.Juegos, acciones,
                    Modifier.absolutoCss(izquierda = 0.dp, derecha = 0.dp, arriba = ArribaFila, alto = LadoGrande)
                        .arrastrable(arrastreCarrusel(dedo, posicion, juegos.lastIndex, (LadoChica + EntreChicas).value, acciones.alEnfocar))
                        .onPointerEvent(PointerEventType.Scroll) { ev ->
                            if (Toque.reciente(150)) return@onPointerEvent
                            val d = ev.changes.firstOrNull()?.scrollDelta ?: return@onPointerEvent
                            val paso = if (abs(d.y) >= abs(d.x)) d.y else d.x
                            if (paso != 0f) acciones.alRueda(if (paso > 0) 1 else -1)
                        },
                )
                // el nombre, a la derecha de la enfocada y debajo de las demás
                if (j != null) NombreJunto(j, Modifier.absolutoCss(izquierda = IzquierdaGaleria + LadoGrande + 18.dp, derecha = 48.dp, arriba = ArribaFila + LadoChica + 14.dp, alto = LadoGrande - LadoChica - 14.dp))
            }
            LogoYBotones(j, estado, acciones, animar, Modifier.absolutoCss(izquierda = IzquierdaGaleria, abajo = AltoBarraBotones + 70.dp))
            if (aviso != null && conAvisos) AvisosEstreno(aviso, if (estado.zona == ZonaCarrusel.Aviso) estado.aviso else null, Modifier.absolutoCss(derecha = MargenAvisos, abajo = AbajoAvisos), animacion = animar)
            barra?.let { Box(Modifier.absolutoCss(izquierda = 0.dp, derecha = 0.dp, arriba = 0.dp)) { it() } }
            BarraBotones(pistasDe(estado, arriba = false, conAviso = aviso != null, seriesDerecha = true), Modifier.absolutoCss(izquierda = 0.dp, derecha = 0.dp, abajo = 0.dp), linea = false)
            PanelFiltros(filtros, estado.panelAbierto, acciones, Modifier.absolutoCss(derecha = 32.dp, arriba = ArribaPanel, ancho = 340.dp), altoMaximo = maxHeight - ArribaPanel - AltoBarraBotones - 8.dp)
        }
    }
}

// ───────────── El nombre junto a la portada

@Composable
private fun NombreJunto(j: JuegoCarrusel, modifier: Modifier) {
    val sombra = Shadow(Color.Black.copy(alpha = 0.65f), Offset(0f, 2f), 12f)
    CajaCss(modifier, alineacion = Alignment.CenterStart) {
        FilaCss(separacion = 12.dp) {
            Box(Modifier.clip(RoundedCornerShape(5.dp)).background(Color.White).padding(horizontal = 8.dp, vertical = 3.dp)) {
                Texto(j.tienda.nombre, texto(12.sp, FontWeight.Bold, Color(0xFF111111)), sinCorte = true)
            }
            if (j.oculto) EtiquetaOculto()
            Texto(j.nombre, texto(24.sp, FontWeight.Medium, Color.White).copy(shadow = sombra), lineas = 1)
        }
    }
}

// ───────────── La fila

private fun entre(a: Float, b: Float, t: Float) = a + (b - a) * t

/** Entre 0 y 1: qué tan grande está la portada que va a [d] lugares de la enfocada. */
private fun grandeza(d: Float) = (1f - abs(d)).coerceIn(0f, 1f)

/** Dónde empieza (dp, desde el margen) la portada que va a [d] lugares de la enfocada. */
internal fun lugarEnGaleria(d: Float): Float {
    val chica = (LadoChica + EntreChicas).value
    val primera = (LadoGrande + JuntoAGrande).value
    return when { d <= 0f -> d * chica; d <= 1f -> entre(0f, primera, d); else -> primera + (d - 1f) * chica }
}

/** Cuántas portadas caben después de la enfocada en [ancho] dp (más una que va entrando). */
internal fun despuesEnGaleria(ancho: Float): Int =
    (ceil(((ancho - IzquierdaGaleria.value - LadoGrande.value - JuntoAGrande.value) / (LadoChica + EntreChicas).value).coerceAtLeast(0f)).toInt() + 1)

@Composable
private fun FilaGaleria(
    juegos: List<JuegoCarrusel>, enfocado: Int, ancho: Dp, posicion: Animatable<Float, *>, conFoco: Boolean, acciones: AccionesCarrusel, modifier: Modifier,
) {
    val pos = posicion.asState()
    val despues = remember(ancho) { despuesEnGaleria(ancho.value) }
    val indices = (enfocado - Antes).coerceAtLeast(0)..(enfocado + despues).coerceAtMost(juegos.lastIndex)
    PrecargarGaleria(juegos, enfocado, despues)
    val accionesAhora by rememberUpdatedState(acciones)
    val enfocadoAhora by rememberUpdatedState(enfocado)
    Layout(
        content = {
            for (i in indices) key(juegos[i].id ?: juegos[i].nombre, i) {
                val clic = remember { Modifier.clickable(MutableInteractionSource(), null) { if (i == enfocadoAhora) accionesAhora.alDetalles() else accionesAhora.alEnfocar(i) } }
                PortadaGaleria(juegos[i], enfocada = i == enfocado, conFoco, clic)
            }
        },
        modifier = modifier,
    ) { medibles, c ->
        // la posición se lee aquí: al animarse solo se vuelven a colocar
        val p = pos.value
        val puestas = medibles.mapIndexed { n, m ->
            val d = indices.first + n - p
            val lado = entre(LadoChica.toPx(), LadoGrande.toPx(), grandeza(d)).roundToInt()
            d to m.measure(Constraints.fixed(lado, lado))
        }
        layout(c.maxWidth, c.maxHeight) {
            puestas.forEach { (d, t) ->
                val x = IzquierdaGaleria.value + lugarEnGaleria(d)
                // las de la izquierda se apagan al salir de la pantalla
                t.placeWithLayer(x.dp.roundToPx(), 0, grandeza(d)) { alpha = if (d < -Antes + 0.5f) (d + Antes + 0.5f).coerceIn(0f, 1f) else 1f }
            }
        }
    }
}

/** Las portadas se decodifican una vez, cuadradas y al tamaño de la enfocada (las chicas se dibujan con esa misma). */
@Composable
private fun ladoImagen(): Int = with(LocalDensity.current) { LadoGrande.roundToPx() }

/** Decodifica antes de tiempo las que siguen y las de atrás, para que al recorrer la fila ya estén. */
@Composable
private fun PrecargarGaleria(juegos: List<JuegoCarrusel>, enfocado: Int, despues: Int) {
    val lado = ladoImagen()
    LaunchedEffect(juegos, enfocado, lado) {
        // al mantener una dirección no se prepara nada de paso
        delay(120)
        val cerca = ((enfocado - Antes - 2).coerceAtLeast(0)..(enfocado + despues + 4).coerceAtMost(juegos.lastIndex)).sortedBy { abs(it - enfocado) }
        for (i in cerca) (juegos[i].portada ?: juegos[i].fondo)?.let { cargarImagenEscalada(it, lado, lado) }
    }
}

@Composable
private fun PortadaGaleria(j: JuegoCarrusel, enfocada: Boolean, conFoco: Boolean, clic: Modifier) {
    val lado = ladoImagen()
    val arte = j.portada ?: j.fondo
    var imagen by remember(arte, lado) { mutableStateOf(arte?.let { imagenEscaladaEnCache(it, lado, lado) }) }
    LaunchedEffect(arte, lado) { if (arte != null && imagen == null) insistir(arte) { cargarImagenEscalada(arte, lado, lado)?.let { imagen = it } != null } }
    val forma = RoundedCornerShape(RadioPortada)
    CajaCss(
        Modifier.medida("caja", if (enfocada) "portadaGrande" else "portada")
            .drawWithContent {
                drawContent()
                if (!enfocada) return@drawWithContent
                // el margen blanco: separado de la portada; con el enfoque en los botones se queda tenue
                val g = 4.dp.toPx()
                val w = 3.dp.toPx()
                val o = g + w / 2
                drawRoundRect(
                    Color.White.copy(alpha = if (conFoco) 1f else 0.35f), Offset(-o, -o), Size(size.width + 2 * o, size.height + 2 * o),
                    CornerRadius(RadioPortada.toPx() + o), style = Stroke(if (conFoco) w else 1.5.dp.toPx()),
                )
            }
            .clip(forma).then(clic)
            .drawBehind {
                val i = imagen
                if (i != null) cubrir(i)
                else drawRect(Brush.linearGradient(0f to lerp(j.color, Color.White, 0.25f), 0.55f to j.color, 1f to lerp(j.color, Color.Black, 0.6f), start = Offset.Zero, end = Offset(size.width, size.height)))
                // las que no están enfocadas, un poco más apagadas
                if (!enfocada) drawRect(Color.Black.copy(alpha = 0.12f))
            },
    ) {
        if (imagen == null) CajaCss(Modifier.fillMaxSize().padding(8.dp), alineacion = Alignment.BottomStart) {
            Texto(j.nombre, texto(12.sp, FontWeight.Bold, Color.White), lineas = 3)
        }
        if (j.oculto && !enfocada) EtiquetaOculto(Modifier.absolutoCss(izquierda = 6.dp, arriba = 6.dp))
    }
}

/** [i] cubriendo la portada sin deformarse. */
private fun DrawScope.cubrir(i: ImageBitmap) {
    val e = max(size.width / i.width, size.height / i.height)
    val w = (size.width / e).roundToInt().coerceIn(1, i.width)
    val h = (size.height / e).roundToInt().coerceIn(1, i.height)
    drawImage(
        i, IntOffset((i.width - w) / 2, (i.height - h) / 2), IntSize(w, h), dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
        filterQuality = if (e < 0.99f) FilterQuality.Medium else FilterQuality.Low,
    )
}

// ───────────── El logo y los botones

/** El logo (o el nombre escrito) y los botones, abajo a la izquierda. */
@Composable
private fun LogoYBotones(j: JuegoCarrusel?, estado: EstadoCarrusel, acciones: AccionesCarrusel, animar: Boolean, modifier: Modifier) {
    val vivas = LocalAnimacionesVivas.current
    // el logo cambia cuando el enfoque se queda quieto (junto con el fondo): al recorrer la fila no se lee ninguno de paso
    var quieto by remember { mutableStateOf(j) }
    LaunchedEffect(j?.id ?: j?.nombre) {
        if (j != null && quieto != null && (quieto?.id ?: quieto?.nombre) != (j.id ?: j.nombre)) delay(ReposoLogoMs)
        quieto = j
    }
    ColumnaCss(modifier.width(520.dp), alinear = AlinearCss.Inicio) {
        Box(Modifier.height(150.dp).width(460.dp), contentAlignment = Alignment.BottomStart) {
            Crossfade(quieto, Modifier.fillMaxSize(), tween(if (!animar || !vivas) 0 else 260), "logo") { q ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomStart) { if (q != null) LogoONombre(q) }
            }
        }
        val enFila = estado.zona == ZonaCarrusel.Acciones
        fun boton(a: AccionCarrusel) = Modifier.then(if (enFila && estado.accion == a) Modifier.contornoCss(3.dp, Color.White, 27.dp, 3.dp) else Modifier)
        val redondo = RoundedCornerShape(50)
        val vidrio = Color(0xFF202024).copy(alpha = 0.62f)
        FilaCss(Modifier.padding(top = 26.dp), separacion = 14.dp) {
            if (j != null) {
                Boton(boton(AccionCarrusel.Jugar).alTocarGaleria(estado, AccionCarrusel.Jugar, acciones.alJugar).height(52.dp).width(246.dp), fondo = Color(0xFF6E6E74).copy(alpha = 0.72f), forma = redondo, relleno = PaddingValues(0.dp), justificar = com.aio.ui.Justificar.Centro) {
                    Texto("Jugar", texto(20.sp, FontWeight.Bold, Color.White), sinCorte = true)
                }
                Box(boton(AccionCarrusel.Detalles).alTocarGaleria(estado, AccionCarrusel.Detalles, acciones.alDetalles).size(52.dp).clip(redondo).background(vidrio), contentAlignment = Alignment.Center) {
                    AioIcono(AioIconos.MasOpciones, Color.White, 26.dp)
                }
            }
            BotonFiltro(estado, boton(AccionCarrusel.Filtro).alTocarGaleria(estado, AccionCarrusel.Filtro, acciones.alFiltro), if (estado.panelAbierto) Color.White.copy(alpha = 0.34f) else vidrio, redondo, 52.dp)
        }
    }
}

@Composable
private fun Modifier.alTocarGaleria(estado: EstadoCarrusel, a: AccionCarrusel, hacer: () -> Unit): Modifier {
    val ahora by rememberUpdatedState(hacer)
    return clickable(remember { MutableInteractionSource() }, null) { estado.accion = a; ahora() }
}

/** El logo del juego si tiene (con fondo transparente); si no o no se puede leer, el nombre escrito en grande. */
@Composable
private fun LogoONombre(j: JuegoCarrusel) {
    val logo = j.logo
    // mientras se lee no se ve nada (es un momento); sin logo, el nombre
    var imagen by remember(logo) { mutableStateOf<ImageBitmap?>(null) }
    var sinLogo by remember(logo) { mutableStateOf(logo == null) }
    LaunchedEffect(logo) {
        if (logo == null) return@LaunchedEffect
        val i = cargarImagen(logo)
        if (i != null) imagen = i else sinLogo = true
    }
    val i = imagen
    if (i != null) Image(i, null, Modifier.fillMaxSize(), alignment = Alignment.BottomStart, contentScale = ContentScale.Fit, filterQuality = FilterQuality.Medium)
    else if (sinLogo) {
        val sombra = Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 4f), 24f)
        val (nombre, resto) = remember(j.nombre) { partirNombre(j.nombre) }
        ColumnaCss(alinear = AlinearCss.Inicio) {
            TextoQueCabe(nombre.uppercase(), texto(50.sp, FontWeight.ExtraBold, Color.White, espaciado = 1.sp).copy(shadow = sombra), 460.dp, minimo = 0.42f)
            resto?.let { TextoQueCabe(it.uppercase(), texto(22.sp, FontWeight.SemiBold, Color.White, espaciado = 3.sp).copy(shadow = sombra), 460.dp, minimo = 0.5f) }
        }
    }
}
