package com.aio.inicio

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.aio.ui.AnimacionesTapadas
import com.aio.ui.Boton
import com.aio.ui.CacheImagenes
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.Encuadre
import com.aio.ui.FilaCss
import com.aio.ui.LocalAnimacionesVivas
import com.aio.ui.LocalTapada
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.cargarImagenEscalada
import com.aio.ui.contornoCss
import com.aio.ui.idaYVuelta
import com.aio.ui.imagenDePantalla
import com.aio.ui.imagenEscaladaEnCache
import com.aio.ui.insistir
import com.aio.ui.medida
import com.aio.ui.texto
import com.aio.ui.velo
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/*
 * Inicio · Brasa («estilo consola», diseno/lienzos-usuario/InicioConsola.dc.html). El diseño está a 1280 × 720 y AIO dibuja a 1440 × 810:
 * [px] pasa de uno a otro. En pantallas más altas (16:10) todo queda pegado abajo y el fondo gana ese espacio.
 */

private val Int.px: Dp get() = (this * 1.125f).dp
private val FondoBrasa = Color(0xFF0D0B0E)
private val AroBrasa = Color(0xFFF2A477)
private val AroClaro = Color(0xFFFFC9A3)
private val TextoBrasa = Color(0xFFEADFE0)

/** La tarjeta enfocada, las demás y lo que las separa. */
private val AnchoGrande = 440.px
private val AltoGrande = 200.px
private val AnchoChica = 150.px
private val AltoChica = 137.px
private val JuntoAGrande = 18.px
private val EntreChicas = 14.px
private val Izquierda = 64.px

/** Cuántas tarjetas se componen después de la enfocada: las que caben en una pantalla ancha. */
private const val Despues = 8

/** Cuánto se queda el enfoque en un juego antes de cambiar el fondo: al recorrer la fila rápido no se prepara ninguno de paso. */
private const val ReposoFondoMs = 260L

/** Los dos últimos fondos: el que se ve y el que se va. */
private val fondos = CacheImagenes(2, 48L * 1024 * 1024)

/**
 * El Inicio con el arte del juego a pantalla completa, sus datos a la izquierda y la fila «Volver a jugar», con la tarjeta enfocada
 * grande al principio y las demás a su derecha. Los mismos [juegos], [filtros], [estado] y [acciones] del carrusel. [animar]: false en
 * las capturas.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun InicioConsola(
    juegos: List<JuegoCarrusel>,
    enfocado: Int,
    filtros: List<GrupoFiltro>,
    modifier: Modifier = Modifier,
    estado: EstadoCarrusel = remember { EstadoCarrusel() },
    acciones: AccionesCarrusel = AccionesCarrusel(),
    animar: Boolean = true,
    aviso: AvisoInicio? = null,
    barra: (@Composable () -> Unit)? = null,
    /** Para «Última vez hace…» (las capturas ponen el suyo). */
    ahora: Long = System.currentTimeMillis(),
) {
    val posicion = remember { Animatable(enfocado.toFloat()) }
    val dedo = remember { DedoCarrusel() }
    LaunchedEffect(enfocado, animar) {
        if (!animar) posicion.snapTo(enfocado.toFloat())
        else if (dedo.moviendo && dedo.puesto == enfocado) Unit
        else posicion.animateTo(enfocado.toFloat(), spring(dampingRatio = 0.92f, stiffness = 420f))
    }
    val j = juegos.getOrNull(enfocado)
    BoxWithConstraints(modifier.fillMaxSize().background(FondoBrasa)) {
        val dy = (maxHeight.value - 810f).coerceAtLeast(0f).dp
        val conAvisos = aviso != null && !estado.panelAbierto
        CajaCss(Modifier.fillMaxSize()) {
            if (j != null) FondoDelJuego(j, animar)
            Box(Modifier.fillMaxSize().velo(0f to FondoBrasa.copy(alpha = 0.85f), 0.4f to FondoBrasa.copy(alpha = 0.35f), 0.62f to FondoBrasa.copy(alpha = 0f), 1f to FondoBrasa.copy(alpha = 0f)))
            Box(Modifier.fillMaxSize().velo(0f to FondoBrasa.copy(alpha = 0f), 0.48f to FondoBrasa.copy(alpha = 0f), 0.74f to FondoBrasa.copy(alpha = 0.55f), 1f to FondoBrasa.copy(alpha = 0.95f), vertical = true))
            DatosDelJuego(j, estado, acciones, ahora, animar, Modifier.absolutoCss(izquierda = Izquierda, arriba = 150.px + dy))
            if (juegos.isEmpty()) CajaCss(Modifier.absolutoCss(izquierda = Izquierda, arriba = 540.px + dy)) { SinJuegos(estado) }
            else {
                Texto(tituloDeFila(estado.orden), texto(17.sp, FontWeight.Bold), Modifier.absolutoCss(izquierda = Izquierda, arriba = 424.px + dy), sinCorte = true)
                FilaDeTarjetas(
                    juegos, enfocado, maxWidth, posicion, estado.zona == ZonaCarrusel.Juegos, animar, acciones,
                    Modifier.absolutoCss(izquierda = 0.dp, derecha = 0.dp, arriba = 458.px + dy, alto = AltoGrande)
                        .arrastrable(arrastreCarrusel(dedo, posicion, juegos.lastIndex, (AnchoChica + EntreChicas).value, acciones.alEnfocar))
                        .onPointerEvent(PointerEventType.Scroll) { ev ->
                            if (Toque.reciente(150)) return@onPointerEvent
                            val d = ev.changes.firstOrNull()?.scrollDelta ?: return@onPointerEvent
                            val paso = if (abs(d.y) >= abs(d.x)) d.y else d.x
                            if (paso != 0f) acciones.alRueda(if (paso > 0) 1 else -1)
                        },
                )
            }
            if (aviso != null && conAvisos) AvisosEstreno(aviso, if (estado.zona == ZonaCarrusel.Aviso) estado.aviso else null, Modifier.absolutoCss(derecha = MargenAvisos, arriba = 96.dp), animacion = animar)
            barra?.let { Box(Modifier.absolutoCss(izquierda = 0.dp, derecha = 0.dp, arriba = 0.dp)) { it() } }
            BarraBotones(pistasDe(estado, arriba = true, conAviso = aviso != null), Modifier.absolutoCss(izquierda = 0.dp, derecha = 0.dp, abajo = 0.dp), linea = false)
            PanelFiltros(filtros, estado.panelAbierto, acciones, Modifier.absolutoCss(derecha = 32.dp, arriba = ArribaPanel, ancho = 340.dp), altoMaximo = maxHeight - ArribaPanel - AltoBarraBotones - 8.dp)
        }
    }
}

private fun tituloDeFila(o: OrdenCarrusel) = when (o) {
    OrdenCarrusel.Recientes -> "Volver a jugar"
    OrdenCarrusel.MasJugados -> "Los que más juegas"
    OrdenCarrusel.AZ -> "De la A a la Z"
    OrdenCarrusel.ZA -> "De la Z a la A"
}

// ───────────── El fondo

private class FondoListo(val clave: Any, val color: Color, val imagen: ImageBitmap?)

/**
 * El arte de [j] llenando la pantalla. Empieza en el último que jugaste (el primero de la fila) y sigue al enfocado cuando se queda
 * quieto. Sin arte a lo ancho, los colores de su portada; sin portada, un degradado de su color.
 */
@Composable
internal fun FondoDelJuego(j: JuegoCarrusel, animar: Boolean) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val densidad = LocalDensity.current
    // más de 2560 de ancho no se nota detrás de los velos
    val (w, h) = with(densidad) { val k = min(1f, 2560f / maxWidth.toPx()); (maxWidth.toPx() * k).roundToInt() to (maxHeight.toPx() * k).roundToInt() }
    val arte = j.fondo ?: j.portada
    val clave = j.id ?: j.nombre
    fun listo(i: ImageBitmap?) = FondoListo(clave, j.color, i)
    var vista by remember { mutableStateOf(listo(arte?.let { fondos.lista(it, "brasa@${w}x$h") })) }
    LaunchedEffect(clave, arte, w, h) {
        if (vista.clave == clave && (vista.imagen != null || arte == null)) return@LaunchedEffect
        if (vista.clave != clave) delay(ReposoFondoMs)
        if (arte == null) { vista = listo(null); return@LaunchedEffect }
        var primera = true
        insistir(arte) {
            val i = fondos.cargar(arte, "brasa@${w}x$h", w, h) { imagenDePantalla(it, w, h, Encuadre.Arriba) }
            // si no se pudo leer, mientras tanto el degradado de su color (no el arte del juego de antes)
            if (i != null || primera) vista = listo(i)
            primera = false
            i != null
        }
    }
    val quieto = !animar || !LocalAnimacionesVivas.current
    Crossfade(vista, Modifier.fillMaxSize(), tween(if (quieto) 0 else 420), "fondo") { v ->
        Box(
            Modifier.fillMaxSize().drawBehind {
                val i = v.imagen
                if (i != null) drawImage(i, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = FilterQuality.Low)
                else drawRect(Brush.radialGradient(0f to lerp(v.color, Color.White, 0.18f), 0.35f to v.color, 1f to FondoBrasa, center = Offset(size.width * 0.66f, size.height * 0.38f), radius = size.width * 0.62f))
            },
        )
    }
}

// ───────────── Los datos

/** «Ceniza: Cráter de Halcyon» → el nombre y, abajo y más chico, lo que va después de los dos puntos o del guion. */
internal fun partirNombre(n: String): Pair<String, String?> {
    for (corte in listOf(": ", " - ", " – ", " — ")) {
        val i = n.indexOf(corte)
        if (i > 0 && i + corte.length < n.length) return n.take(i).trim() to n.drop(i + corte.length).trim()
    }
    return n to null
}

/** «hace 9 horas», «hace 3 días». */
internal fun haceCuantoTiempo(ms: Long, ahora: Long): String {
    val min = ((ahora - ms) / 60_000).coerceAtLeast(0)
    fun de(n: Long, uno: String, varios: String) = "hace $n ${if (n == 1L) uno else varios}"
    return when {
        min < 2 -> "hace un momento"
        min < 60 -> de(min, "minuto", "minutos")
        min < 24 * 60 -> de(min / 60, "hora", "horas")
        min < 30L * 24 * 60 -> de(min / (24 * 60), "día", "días")
        min < 365L * 24 * 60 -> de(min / (30 * 24 * 60), "mes", "meses")
        else -> de(min / (365L * 24 * 60), "año", "años")
    }
}

/** «48.2 GB», «850 MB». */
internal fun pesoConDecimal(bytes: Long): String {
    val gb = bytes / 1_000_000_000.0
    return if (gb < 1) "${(bytes / 1_000_000.0).roundToInt()} MB" else String.format(java.util.Locale.US, "%.1f", gb).removeSuffix(".0") + " GB"
}

/** «Última vez hace 9 horas · 48.2 GB en el dispositivo», con lo que se sepa. */
internal fun lineaDeDatos(j: JuegoCarrusel, ahora: Long): String = listOfNotNull(
    j.ultimaVez?.takeIf { it > 0 }?.let { "Última vez ${haceCuantoTiempo(it, ahora)}" } ?: "Sin jugar todavía",
    if (!j.instalado) "No instalado" else j.tamanoBytes?.let { "${pesoConDecimal(it)} en el dispositivo" },
).joinToString(" · ")

@Composable
private fun DatosDelJuego(j: JuegoCarrusel?, estado: EstadoCarrusel, acciones: AccionesCarrusel, ahora: Long, animar: Boolean, modifier: Modifier) {
    // entra una vez, desde un poco abajo
    val entrada = remember { Animatable(if (animar) 0f else 1f) }
    val vivas = LocalAnimacionesVivas.current
    LaunchedEffect(Unit) { if (vivas) entrada.animateTo(1f, tween(480, easing = com.aio.ui.EaseOutCss)) else entrada.snapTo(1f) }
    val ancho = 560.px
    ColumnaCss(modifier.width(ancho).height(258.px).graphicsLayer { alpha = entrada.value; translationY = (1f - entrada.value) * 11.dp.toPx() }, alinear = AlinearCss.Inicio) {
        if (j != null) {
            val sombra = Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 4f), 24f)
            FilaCss(separacion = 10.dp) {
                Texto(j.tienda.nombre, texto(13.5.sp, FontWeight.Bold, Color(0xFFE9E4E6), espaciado = 0.5.sp), sinCorte = true)
                if (j.oculto) EtiquetaOculto()
            }
            val (nombre, resto) = remember(j.nombre) { partirNombre(j.nombre) }
            // el lugar del nombre no cambia: los botones se quedan quietos al pasar de un juego a otro
            Box(Modifier.padding(top = 8.dp).height(98.dp), contentAlignment = Alignment.BottomStart) {
                ColumnaCss(alinear = AlinearCss.Inicio) {
                    TextoQueCabe(nombre.uppercase(), texto(52.sp, FontWeight.ExtraBold, Color.White, espaciado = 1.sp).copy(shadow = sombra), ancho, minimo = 0.42f)
                    resto?.let { TextoQueCabe(it.uppercase(), texto(24.sp, FontWeight.SemiBold, Color.White, espaciado = 3.4.sp).copy(shadow = sombra), ancho, minimo = 0.5f) }
                }
            }
            Texto(lineaDeDatos(j, ahora), texto(15.75.sp, color = TextoBrasa), Modifier.padding(top = 22.dp), sinCorte = true)
        } else Box(Modifier.height(163.dp))
        val enFila = estado.zona == ZonaCarrusel.Acciones
        val forma = RoundedCornerShape(10.dp)
        fun boton(a: AccionCarrusel) = Modifier.then(if (enFila && estado.accion == a) Modifier.contornoCss(3.dp, Color.White, 10.dp, 3.dp) else Modifier)
        val vidrio = Color.White.copy(alpha = 0.18f)
        FilaCss(Modifier.padding(top = 18.dp), separacion = 12.dp) {
            if (j != null) {
                Boton(boton(AccionCarrusel.Jugar).alTocar(estado, AccionCarrusel.Jugar, acciones.alJugar).height(42.px).width(120.px), fondo = Color.White, forma = forma, relleno = PaddingValues(0.dp), justificar = com.aio.ui.Justificar.Centro) {
                    AioIcono(com.aio.ui.rellenar(AioIconos.Jugar), Color(0xFF111111), 16.dp)
                    Texto("Jugar", texto(17.sp, FontWeight.Bold, Color(0xFF111111)), sinCorte = true)
                }
                Boton(boton(AccionCarrusel.Detalles).alTocar(estado, AccionCarrusel.Detalles, acciones.alDetalles).height(42.px).width(112.px), fondo = vidrio, forma = forma, relleno = PaddingValues(0.dp), justificar = com.aio.ui.Justificar.Centro) {
                    AioIcono(AioIconos.Info, Color.White, 22.dp)
                }
            }
            BotonFiltro(estado, boton(AccionCarrusel.Filtro).alTocar(estado, AccionCarrusel.Filtro, acciones.alFiltro), if (estado.panelAbierto) Color.White.copy(alpha = 0.34f) else vidrio, forma, 42.px)
        }
    }
}

@Composable
private fun Modifier.alTocar(estado: EstadoCarrusel, a: AccionCarrusel, hacer: () -> Unit): Modifier {
    val ahora by rememberUpdatedState(hacer)
    return clickable(remember { MutableInteractionSource() }, null) { estado.accion = a; ahora() }
}

// ───────────── La fila

/** Entre 0 y 1: qué tan grande está la tarjeta que va a [d] lugares de la enfocada. */
private fun grandeza(d: Float) = (1f - abs(d)).coerceIn(0f, 1f)

private fun entre(a: Float, b: Float, t: Float) = a + (b - a) * t

/** Dónde empieza (dp, desde el margen) la tarjeta que va a [d] lugares de la enfocada. */
internal fun lugarDeTarjeta(d: Float): Float {
    val chica = (AnchoChica + EntreChicas).value
    val primera = (AnchoGrande + JuntoAGrande).value
    return when { d <= 0f -> d * chica; d <= 1f -> entre(0f, primera, d); else -> primera + (d - 1f) * chica }
}

/** La fila se desvanece hacia la derecha (la máscara del diseño) y las que ya pasaron, hacia la izquierda. [en]: parte del ancho donde empieza. */
private fun claridad(d: Float, en: Float): Float = when {
    d < 0f -> 1f + d
    en <= 0.72f -> 1f
    en <= 0.86f -> entre(1f, 0.6f, (en - 0.72f) / 0.14f)
    else -> entre(0.6f, 0.12f, ((en - 0.86f) / 0.14f).coerceAtMost(1f))
}.coerceIn(0f, 1f)

@Composable
private fun FilaDeTarjetas(
    juegos: List<JuegoCarrusel>, enfocado: Int, ancho: Dp, posicion: Animatable<Float, *>, conFoco: Boolean, animar: Boolean, acciones: AccionesCarrusel, modifier: Modifier,
) {
    val pos = posicion.asState()
    val indices = (enfocado - 2).coerceAtLeast(0)..(enfocado + Despues).coerceAtMost(juegos.lastIndex)
    val accionesAhora by rememberUpdatedState(acciones)
    val enfocadoAhora by rememberUpdatedState(enfocado)
    val latido = latidoDelAro(enfocado, animar && conFoco)
    Layout(
        content = {
            for (i in indices) key(juegos[i].id ?: juegos[i].nombre, i) {
                val clic = remember { Modifier.clickable(MutableInteractionSource(), null) { if (i == enfocadoAhora) accionesAhora.alDetalles() else accionesAhora.alEnfocar(i) } }
                TarjetaConsola(juegos[i], enfocada = i == enfocado, conFoco, latido, clic)
            }
        },
        modifier = modifier,
    ) { medibles, c ->
        val p = pos.value
        val puestas = medibles.mapIndexed { n, m ->
            val d = indices.first + n - p
            val g = grandeza(d)
            d to m.measure(Constraints.fixed(entre(AnchoChica.toPx(), AnchoGrande.toPx(), g).roundToInt(), entre(AltoChica.toPx(), AltoGrande.toPx(), g).roundToInt()))
        }
        layout(c.maxWidth, c.maxHeight) {
            puestas.forEach { (d, t) ->
                val x = Izquierda.value + lugarDeTarjeta(d)
                t.placeWithLayer(x.dp.roundToPx(), c.maxHeight - t.height, grandeza(d)) { alpha = claridad(d, x / ancho.value) }
            }
        }
    }
}

@Composable
private fun TarjetaConsola(j: JuegoCarrusel, enfocada: Boolean, conFoco: Boolean, latido: State<Float>, clic: Modifier) {
    val densidad = LocalDensity.current
    val (w, h) = with(densidad) { AnchoGrande.roundToPx() to AltoGrande.roundToPx() }
    val arte = j.fondo ?: j.portada
    var imagen by remember(arte, w, h) { mutableStateOf(arte?.let { imagenEscaladaEnCache(it, w, h) }) }
    LaunchedEffect(arte, w, h) { if (arte != null && imagen == null) insistir(arte) { cargarImagenEscalada(arte, w, h)?.let { imagen = it } != null } }
    val radio = 12.dp
    val forma = RoundedCornerShape(radio)
    CajaCss(
        Modifier.medida("caja", if (enfocada) "tarjetaGrande" else "tarjeta")
            .drawWithContent {
                drawContent()
                if (!enfocada) return@drawWithContent
                val t = latido.value
                if (conFoco) aro(radio.toPx(), t)
                else drawRoundRect(Color.White.copy(alpha = 0.35f), cornerRadius = CornerRadius(radio.toPx()), style = Stroke(1.5.dp.toPx()))
            }
            .clip(forma).then(clic)
            .drawBehind {
                val i = imagen
                if (i != null) recortada(i)
                else drawRect(Brush.linearGradient(0f to lerp(j.color, Color.White, 0.25f), 0.55f to j.color, 1f to lerp(j.color, Color.Black, 0.65f), start = Offset.Zero, end = Offset(size.width, size.height)))
                // para que el nombre se lea sobre cualquier arte
                if (enfocada) drawRect(Brush.horizontalGradient(0f to FondoBrasa.copy(alpha = 0.7f), 0.7f to FondoBrasa.copy(alpha = 0f)))
                drawRect(Brush.verticalGradient(0.45f to FondoBrasa.copy(alpha = 0f), 1f to FondoBrasa.copy(alpha = if (enfocada) 0.45f else 0.8f)))
            },
    ) {
        val sombra = Shadow(Color.Black.copy(alpha = 0.7f), Offset(0f, 3f), 14f)
        if (enfocada) {
            val (nombre, resto) = remember(j.nombre) { partirNombre(j.nombre) }
            CajaCss(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 20.dp), alineacion = Alignment.BottomStart) {
                ColumnaCss(alinear = AlinearCss.Inicio) {
                    TextoQueCabe(nombre.uppercase(), texto(31.sp, FontWeight.ExtraBold, Color.White, espaciado = 0.9.sp).copy(shadow = sombra), AnchoGrande - 48.dp, minimo = 0.5f)
                    resto?.let { TextoQueCabe(it.uppercase(), texto(13.5.sp, FontWeight.SemiBold, Color.White, espaciado = 1.9.sp).copy(shadow = sombra), AnchoGrande - 48.dp, minimo = 0.7f) }
                }
            }
        } else CajaCss(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 10.dp), alineacion = Alignment.BottomCenter) {
            Texto(j.nombre.uppercase(), texto(13.sp, FontWeight.ExtraBold, Color.White, espaciado = 0.8.sp, interlineado = 15.5.sp).copy(shadow = sombra, textAlign = TextAlign.Center), lineas = 2)
        }
        if (j.oculto) EtiquetaOculto(Modifier.absolutoCss(izquierda = 8.dp, arriba = 8.dp))
    }
}

/** [i] cubriendo la tarjeta sin deformarse (cambia de forma mientras crece). */
private fun DrawScope.recortada(i: ImageBitmap) {
    val e = max(size.width / i.width, size.height / i.height)
    val w = (size.width / e).roundToInt().coerceIn(1, i.width)
    val h = (size.height / e).roundToInt().coerceIn(1, i.height)
    drawImage(
        i, IntOffset((i.width - w) / 2, (i.height - h) / 2), IntSize(w, h), dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
        filterQuality = if (e > 1.01f) FilterQuality.High else if (e < 0.99f) FilterQuality.Medium else FilterQuality.Low,
    )
}

/** El aro de la enfocada y su resplandor (unos aros cada vez más tenues: nada se desenfoca en cada cuadro). [t]: 0 a 1, qué tan encendido. */
private fun DrawScope.aro(radio: Float, t: Float) {
    val g = 3.4.dp.toPx()
    val paso = 3.dp.toPx()
    for (n in 1..8) {
        val d = g + (n - 0.5f) * paso
        val a = (1f - (n - 1f) / 8f).let { it * it } * entre(0.2f, 0.36f, t)
        drawRoundRect(AroBrasa.copy(alpha = a), Offset(-d, -d), Size(size.width + 2 * d, size.height + 2 * d), CornerRadius(radio + d), style = Stroke(paso * 1.04f))
    }
    drawRoundRect(lerp(AroBrasa, AroClaro, t), Offset(-g / 2, -g / 2), Size(size.width + g, size.height + g), CornerRadius(radio + g / 2), style = Stroke(g))
}

/** Lo que dura un latido del aro y cuántos da después de moverse. */
private const val LatidoMs = 2_600
internal const val Latidos = 4

/**
 * El aro respira al llegar a un juego y, después de [Latidos], se queda quieto: el Inicio en reposo no pide ningún cuadro. Tampoco se
 * mueve con AIO detrás de otra ventana, con las animaciones reducidas ni con algo encima.
 */
@Composable
private fun latidoDelAro(clave: Any?, activo: Boolean): State<Float> {
    val vivas = LocalAnimacionesVivas.current
    val tapada = LocalTapada.current
    val valor = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(clave, activo, vivas) {
        valor.floatValue = 0f
        if (!activo || !vivas) return@LaunchedEffect
        delay(320)
        var inicio = -1L
        while (true) {
            if (AnimacionesTapadas.si || tapada()) snapshotFlow { AnimacionesTapadas.si || tapada() }.first { !it }
            val t = androidx.compose.runtime.withFrameNanos { it }
            if (inicio < 0) inicio = t
            val ms = (t - inicio) / 1_000_000L
            if (ms >= LatidoMs.toLong() * Latidos) break
            valor.floatValue = idaYVuelta((ms % LatidoMs) / LatidoMs.toFloat())
            // unos 30 por segundo
            delay(26)
        }
        valor.floatValue = 0f
    }
    return valor
}
