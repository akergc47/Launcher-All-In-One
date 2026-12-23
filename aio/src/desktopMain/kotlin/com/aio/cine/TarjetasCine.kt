package com.aio.cine

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.ImagenPortada
import com.aio.ui.ImagenPortadaEscalada
import com.aio.ui.Texto
import com.aio.ui.conGrosor
import kotlin.math.roundToInt

/** Un color estable por título para cuando no hay imagen (o el de la muestra). */
internal fun colorDe(id: String, propio: Long? = null): Color {
    if (propio != null) return Color(propio)
    val colores = listOf(0xFF7A2E2E, 0xFF2E4A7A, 0xFF3D2E7A, 0xFF2E6A4E, 0xFF7A5A2E, 0xFF4A4F5A, 0xFF2E5A7A, 0xFF5A2E6A)
    return Color(colores[(id.hashCode() and 0x7fffffff) % colores.size])
}

internal val TituloCine.colorFondo: Color get() = colorDe(id, color)

/** «45m», «2h», «2h 45m». */
internal fun duracionCorta(min: Int): String = when {
    min < 60 -> "${min}m"
    min % 60 == 0 -> "${min / 60}h"
    else -> "${min / 60}h ${min % 60}m"
}

/** La duración como la dan los catálogos («166 min», «2h46min», «2 h 46 min») en corto; si no se entiende, igual. */
internal fun duracionCorta(t: String?): String? {
    val s = t?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val h = Regex("(\\d+)\\s*h").find(s)?.groupValues?.get(1)?.toIntOrNull()
    val m = Regex("(\\d+)\\s*m").find(s)?.groupValues?.get(1)?.toIntOrNull()
    val total = when {
        h != null -> h * 60 + (m ?: 0)
        m != null -> m
        else -> s.toIntOrNull()
    } ?: return s
    return if (total <= 0) null else duracionCorta(total)
}

/** Lo que dice la etiqueta de una tarjeta de «Continuar viendo»: «T1 E3 • Quedan 40m», «1h 28m queda», «SIGUIENTE». */
internal fun etiquetaSeguir(s: SeguirViendoCine): String {
    if (s.sinEstrenar) return "POR ESTRENARSE"
    if (s.progreso <= 0f && s.posicionMs <= 0L) return "SIGUIENTE"
    val ep = s.temporada?.let { "T$it E${s.episodio ?: 0}" }
    val falta = quedaTexto(s) ?: return s.detalle
    return if (ep != null) "$ep • $falta" else falta
}

/** «Quedan 40m» o «1h 28m queda»; null si no se sabe cuánto dura. */
internal fun quedaTexto(s: SeguirViendoCine): String? {
    val min = ((s.duracionMs - s.posicionMs) / 60_000.0).roundToInt()
    if (s.duracionMs <= 0 || min <= 0) return null
    return if (min >= 60) "${duracionCorta(min)} queda" else if (min == 1) "Queda 1m" else "Quedan ${duracionCorta(min)}"
}

/** Un texto de una línea que se hace más chico (hasta [minimo] de su tamaño) para caber en [ancho]. */
@Composable
internal fun TextoQueCabe(t: String, estilo: TextStyle, ancho: Dp, modifier: Modifier = Modifier, minimo: Float = 0.65f) {
    val medidor = rememberTextMeasurer()
    val d = androidx.compose.ui.platform.LocalDensity.current
    val escala = remember(t, estilo, ancho, d) {
        val w = medidor.measure(t, estilo, maxLines = 1).size.width
        val max = with(d) { ancho.toPx() }
        if (w <= max) 1f else (max / w).coerceAtLeast(minimo)
    }
    val e = if (escala == 1f) estilo else estilo.copy(fontSize = estilo.fontSize * escala)
    Texto(t, e, modifier.widthIn(max = ancho), lineas = 1)
}

/**
 * La tarjeta de un título: su póster y, al abrirse ([progreso] 0 a 1), su fondo a lo ancho con el logo (o el nombre) abajo.
 * [seguir]: es de «Continuar viendo» (lleva su etiqueta y la barra de avance).
 */
@Composable
internal fun TarjetaTitulo(
    t: TituloCine,
    enfocada: Boolean,
    modifier: Modifier = Modifier,
    progreso: State<Float>? = null,
    seguir: SeguirViendoCine? = null,
    ancho: Dp = if (t.apaisado) MedidasCine.AnchoFondo else MedidasCine.AnchoPoster,
    alto: Dp = MedidasCine.AltoPoster,
    escala: Float = 1f,
    visto: Boolean = false,
    insignia: String? = null,
) {
    SideEffect { MedidorCine.tarjetas++ }
    // ¿se está abriendo? (solo cambia al empezar y al terminar: el avance se lee al dibujar)
    val abierta = progreso != null && remember(progreso) { androidx.compose.runtime.derivedStateOf { progreso.value > 0f } }.value
    Box(modifier.fillMaxSize().marcoCine(enfocada, escala = escala).background(t.colorFondo)) {
        Box(Modifier.wrapContentSize(Alignment.TopStart, unbounded = true).requiredSize(ancho, alto).graphicsLayer { alpha = 1f - (progreso?.value ?: 0f) }) {
            val imagen = if (t.apaisado) t.fondo ?: t.poster else t.poster ?: t.fondo
            // el nombre va debajo: si el póster carga, lo tapa
            Texto(
                t.nombre, letra(22, FontWeight.Bold), Modifier.align(Alignment.BottomStart).padding(14.tv), lineas = 4,
            )
            if (!imagen.isNullOrBlank()) ImagenPortadaEscalada(imagen, ancho, alto, Modifier.fillMaxSize())
        }
        if (abierta) TarjetaAbierta(t, seguir, progreso!!, alto)
        if (seguir != null) {
            if (seguir.progreso > 0f) BarraAvance(seguir.progreso, Modifier.align(Alignment.BottomStart).padding(start = 22.tv, end = 22.tv, bottom = 16.tv))
            EtiquetaTarjeta(etiquetaSeguir(seguir), Modifier.align(if (abierta) Alignment.TopEnd else Alignment.TopCenter).padding(top = 16.tv, start = 8.tv, end = if (abierta) 16.tv else 8.tv))
        }
        if (insignia != null) EtiquetaTarjeta(insignia, Modifier.align(Alignment.TopCenter).padding(top = 16.tv))
        if (visto) MarcaVisto(Modifier.align(Alignment.TopEnd).padding(12.tv))
    }
}

/** El fondo a lo ancho de la tarjeta abierta, con el logo o el nombre abajo. */
@Composable
private fun BoxScope.TarjetaAbierta(t: TituloCine, seguir: SeguirViendoCine?, progreso: State<Float>, alto: Dp) {
    val fondo = (seguir?.imagen?.takeIf { seguir.temporada != null } ?: t.fondo ?: seguir?.imagen)?.takeIf { it.isNotBlank() }
    Box(
        Modifier.wrapContentSize(Alignment.TopStart, unbounded = true).requiredSize(MedidasCine.AnchoFondo, alto).graphicsLayer { alpha = progreso.value },
    ) {
        Box(Modifier.fillMaxSize().background(t.colorFondo))
        if (fondo != null) ImagenPortadaEscalada(fondo, MedidasCine.AnchoFondo, alto, Modifier.fillMaxSize().sinAdelantos(seguir?.desenfocar == true))
        // el tráiler corto, cuando está listo
        CuadroTrailer(t.clave)
        Box(
            Modifier.fillMaxSize().drawBehind {
                drawRect(
                    Brush.verticalGradient(
                        0f to Color.Transparent, 0.35f to Color.Black.copy(alpha = 0.38f), 0.85f to Color.Black.copy(alpha = 0.85f), 1f to Color.Black.copy(alpha = 0.95f),
                        startY = size.height / 2, endY = size.height,
                    ),
                )
            },
        )
        val abajo = Modifier.align(Alignment.BottomStart)
        if (seguir != null) Column(abajo.padding(start = 22.tv, end = 22.tv, bottom = 54.tv).widthIn(max = MedidasCine.AnchoFondo * 0.7f), verticalArrangement = Arrangement.spacedBy(3.tv)) {
            seguir.temporada?.let { Texto("T$it E${seguir.episodio ?: 0}", letra(25, FontWeight.Medium), lineas = 1) }
            Texto(t.nombre, letra(28, FontWeight.SemiBold), lineas = 1)
            seguir.tituloEpisodio?.takeIf { it.isNotBlank() }?.let { Texto(it, letra(23, FontWeight.Medium, Color.White.copy(alpha = 0.66f)), lineas = 1) }
        } else LogoTitulo(t.logo, t.nombre, 275.tv, 84.tv, 34, abajo.padding(22.tv))
        val trailer = LocalTrailerTarjeta.current
        if (trailer != null && !trailer.detenido && trailer.sinTrailer != t.clave) Row(Modifier.align(Alignment.TopStart).padding(16.tv), horizontalArrangement = Arrangement.spacedBy(10.tv)) {
            if (LocalTrailerGrande.current != null) BotonPantallaCompleta(comoCine = true) { trailer.alAgrandar(t) }
            BotonSonidoTrailer(trailer.suena) { trailer.alCambiarSonido(); com.aio.ui.SonidosNavegacion.elegir() }
        }
    }
}

/** Borrosa, para no ver adelantos (Configuración › Cine: el siguiente episodio y los no vistos). */
internal fun Modifier.sinAdelantos(si: Boolean): Modifier =
    if (!si) this else graphicsLayer { scaleX = 1.08f; scaleY = 1.08f; renderEffect = androidx.compose.ui.graphics.BlurEffect(18.tv.toPx(), 18.tv.toPx()) }

/** La etiqueta de vidrio oscuro de arriba de una tarjeta. */
@Composable
internal fun EtiquetaTarjeta(t: String, modifier: Modifier = Modifier, color: Color = Color.Black) {
    Box(
        modifier.clip(RoundedCornerShape(10.tv)).background(color.copy(alpha = 0.62f))
            .drawBehind { drawRoundRect(Color.White.copy(alpha = 0.22f), cornerRadius = CornerRadius(10.tv.toPx()), style = Stroke(1.dp.toPx())) }
            .padding(horizontal = 12.tv, vertical = 7.tv),
        contentAlignment = Alignment.Center,
    ) { TextoQueCabe(t, letra(22, FontWeight.SemiBold), 168.tv) }
}

/** La barra de lo visto: 8 puntos de alto, blanca. */
@Composable
internal fun BarraAvance(progreso: Float, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(8.tv).clip(CircleShape).background(Color.White.copy(alpha = 0.38f))) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(progreso.coerceIn(0.02f, 1f)).clip(CircleShape).background(Color.White))
    }
}

/** Ya se vio: el círculo verde con la palomita, arriba a la derecha. */
@Composable
internal fun MarcaVisto(modifier: Modifier = Modifier) {
    Box(modifier.size(36.tv).clip(CircleShape).background(Color(0xFF1AAE57)), contentAlignment = Alignment.Center) {
        AioIcono(conGrosor(AioIconos.Palomita, 3f), Color.White, 20.tv)
    }
}

/** La tarjeta de una carpeta de una colección: su portada (o su emoji) y, enfocada, su GIF si lo tiene. */
@Composable
internal fun TarjetaCarpeta(c: CarpetaCine, enfocada: Boolean, ancho: Dp, alto: Dp = MedidasCine.AltoPoster, escala: Float = 1f) {
    SideEffect { MedidorCine.tarjetas++ }
    Box(Modifier.fillMaxSize().marcoCine(enfocada, escala = escala).background(colorDe(c.id, c.color)), contentAlignment = Alignment.Center) {
        val conPortada = !c.portada.isNullOrBlank()
        if (!conPortada) Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.tv)) {
            c.emoji?.let { Texto(it, letra(72), sinCorte = true) }
            if (!c.sinTitulo || c.emoji == null) Texto(c.titulo, letra(30, FontWeight.Bold).copy(textAlign = TextAlign.Center), Modifier.padding(horizontal = 16.tv), lineas = 2)
        }
        if (conPortada) ImagenPortadaEscalada(c.portada!!, ancho, alto, Modifier.fillMaxSize())
        if (enfocada && !c.gif.isNullOrBlank()) ImagenPortada(c.gif, Modifier.fillMaxSize(), animada = true)
    }
}

/** El anillo de un chip o una píldora enfocada. */
internal fun Modifier.anilloPildora(a: Float, grosor: Dp = MedidasCine.Contorno): Modifier = drawBehind {
    if (a > 0f) drawRoundRect(Color.White.copy(alpha = a), cornerRadius = CornerRadius(size.height / 2), style = Stroke(grosor.toPx()))
}

/**
 * Un chip de vidrio (60 puntos de alto): blanco si está elegido o, con [llenaConFoco], al enfocarlo; si no, enfocado lleva
 * el anillo blanco. [flecha]: abre un menú.
 */
@Composable
internal fun ChipVidrio(
    t: String, enfocado: Boolean, modifier: Modifier = Modifier, elegido: Boolean = false, llenaConFoco: Boolean = false,
    flecha: Boolean = false, icono: ImageVector? = null, alto: Dp = 60.tv, puntos: Int = 24, relleno: Dp = 28.tv,
) {
    val a by animateFloatAsState(if (enfocado) 1f else 0f, MovimientoCine.foco(), label = "chip")
    val lleno = elegido || (llenaConFoco && enfocado)
    val tinta = if (lleno) Color.Black else Color.White.copy(alpha = if (enfocado) 1f else 0.9f)
    Row(
        modifier.graphicsLayer { val e = 1f + 0.05f * a; scaleX = e; scaleY = e }
            .height(alto).clip(CircleShape).background(if (lleno) Color.White else Color.White.copy(alpha = 0.16f))
            .drawBehind { if (!lleno) drawRoundRect(Color.White.copy(alpha = 0.16f), cornerRadius = CornerRadius(size.height / 2), style = Stroke(1.dp.toPx())) }
            .anilloPildora(if (lleno && !elegido) 0f else a)
            .padding(horizontal = relleno),
        horizontalArrangement = Arrangement.spacedBy(10.tv), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icono != null) AioIcono(icono, tinta, (puntos * 0.95f).roundToInt().tv)
        Texto(t, letra(puntos, FontWeight.SemiBold, tinta), sinCorte = true)
        if (flecha) AioIcono(conGrosor(IconosCine.Desplegar, 3f), tinta, 18.tv)
    }
}

/**
 * Un botón de la ficha: un círculo de vidrio con su ícono que, enfocado, se ensancha en una cápsula blanca con su nombre
 * (0.2 s). El principal enseña su nombre también cuando el enfoque está en otra parte de la página ([siempreNombre]).
 */
@Composable
internal fun BotonFicha(t: String, icono: ImageVector, enfocado: Boolean, modifier: Modifier = Modifier, principal: Boolean = false, siempreNombre: Boolean = false) {
    val medidor = rememberTextMeasurer()
    val d = androidx.compose.ui.platform.LocalDensity.current
    val conNombre = enfocado || siempreNombre
    val estilo = letra(32, FontWeight.Medium, Color.Black)
    val anchoTexto = remember(t, d) { with(d) { medidor.measure(t, estilo, maxLines = 1).size.width.toDp() } }
    val relleno = if (principal) 44.tv else 32.tv
    val tamIcono = if (principal) 30.tv else 36.tv
    val abierto = maxOf(anchoTexto + tamIcono + 16.tv + relleno * 2, if (principal) 228.tv else 0.dp)
    val ancho by animateDpAsState(if (conNombre) abierto else 98.tv, tween(200, easing = MovimientoCine.EaseOut), label = "ancho")
    val a by animateFloatAsState(if (enfocado) 1f else 0f, tween(200, easing = MovimientoCine.EaseOut), label = "foco")
    Box(
        modifier.graphicsLayer { val e = 1f + 0.08f * a; scaleX = e; scaleY = e }
            .width(ancho).height(98.tv).clip(CircleShape)
            .drawBehind {
                // vidrio oscuro que se vuelve blanco: así se ve siempre dónde está el enfoque
                drawRect(Color.Black.copy(alpha = 0.30f * (1f - a)))
                drawRect(Color.White.copy(alpha = 0.14f + 0.86f * a))
                if (a < 1f) drawRoundRect(Color.White.copy(alpha = 0.18f * (1f - a)), cornerRadius = CornerRadius(size.height / 2), style = Stroke(1.dp.toPx()))
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        val tinta = androidx.compose.ui.graphics.lerp(Color.White, Color.Black, a)
        Row(
            Modifier.wrapContentSize(Alignment.CenterStart, unbounded = true).padding(start = if (conNombre) relleno else (98.tv - tamIcono) / 2),
            horizontalArrangement = Arrangement.spacedBy(16.tv), verticalAlignment = Alignment.CenterVertically,
        ) {
            AioIcono(icono, tinta, tamIcono)
            Texto(t, estilo.copy(color = tinta), Modifier.graphicsLayer { alpha = if (conNombre) 1f else 0f }, sinCorte = true)
        }
    }
}

/** El recuadro de un dato (clasificación, «EN EMISIÓN»): solo su contorno. */
@Composable
internal fun RecuadroDato(t: String, puntos: Int = 17, relleno: Pair<Int, Int> = 10 to 4) {
    Box(
        Modifier.drawBehind { drawRoundRect(Color.White.copy(alpha = 0.45f), cornerRadius = CornerRadius(8.tv.toPx()), style = Stroke(1.5f.dp.toPx())) }
            .padding(horizontal = relleno.first.tv, vertical = relleno.second.tv),
    ) { Texto(t, letra(puntos, FontWeight.SemiBold, Color.White.copy(alpha = 0.88f)), sinCorte = true) }
}

/** Las calificaciones: la insignia de cada servicio y su valor. */
@Composable
internal fun Calificaciones(lista: List<Pair<String, String>>, puntos: Int = 22, separacion: Dp = 14.tv) {
    Row(horizontalArrangement = Arrangement.spacedBy(separacion), verticalAlignment = Alignment.CenterVertically) {
        lista.forEach { (fuente, valor) ->
            val (fondo, tinta) = coloresCalificacion(fuente)
            Row(horizontalArrangement = Arrangement.spacedBy(7.tv), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.clip(RoundedCornerShape(5.tv)).background(fondo).padding(horizontal = 6.tv, vertical = 3.tv)) {
                    Texto(nombreCalificacion(fuente), letra((puntos * 0.72f).roundToInt(), FontWeight.ExtraBold, tinta), sinCorte = true)
                }
                Texto(valor, letra(puntos, FontWeight.SemiBold, Color.White.copy(alpha = 0.72f)), sinCorte = true)
            }
        }
    }
}

private fun nombreCalificacion(f: String): String = when (f.lowercase()) {
    "imdb" -> "IMDb"; "tomatoes", "rottentomatoes" -> "RT"; "metacritic" -> "MC"; "letterboxd" -> "LB"; "trakt" -> "Trakt"; "audience" -> "Público"
    else -> f.uppercase()
}

/** Etiquetas de calificación con los colores de cada servicio (IMDb, TMDB, RT…). */
internal fun coloresCalificacion(fuente: String): Pair<Color, Color> = when (fuente.lowercase()) {
    "imdb" -> Color(0xFFF5C518) to Color.Black
    "tmdb" -> Color(0xFF01B4E4) to Color(0xFF04121A)
    "rt", "tomatoes", "rottentomatoes" -> Color(0xFFFA320A) to Color.White
    "metacritic", "mc" -> Color(0xFF66CC33) to Color(0xFF0B0D12)
    "trakt" -> Color(0xFFED1C24) to Color.White
    else -> Color.White.copy(alpha = 0.22f) to Color.White
}

/** El estado de una película o serie, en una palabra («EN EMISIÓN»); null si no se sabe. */
internal fun insigniaEstado(estado: String?): String? = when (val s = estado?.trim()?.lowercase()) {
    null, "" -> null
    "continuing", "returning series", "ongoing" -> "EN EMISIÓN"
    "ended" -> "FINALIZADA"
    "canceled", "cancelled" -> "CANCELADA"
    "in production", "post production" -> "EN PRODUCCIÓN"
    "planned" -> "PLANEADA"
    "pilot" -> "PILOTO"
    "rumored" -> "RUMOR"
    "released" -> "ESTRENADA"
    else -> s.uppercase()
}

/** El círculo de una persona del reparto con su nombre y su papel; enfocada crece y lleva el anillo. */
@Composable
internal fun PersonaTarjeta(p: PersonaCine, enfocada: Boolean) {
    val a by animateFloatAsState(if (enfocada) 1f else 0f, MovimientoCine.foco(), label = "persona")
    Column(
        Modifier.graphicsLayer { val e = 1f + 0.08f * a; scaleX = e; scaleY = e; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.35f) },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(188.tv).marcoCine(enfocada, forma = CircleShape).background(colorDe(p.nombre, p.color)), contentAlignment = Alignment.Center) {
            Texto(p.nombre.split(' ').mapNotNull { it.firstOrNull() }.take(2).joinToString("").uppercase(), letra(44, FontWeight.Medium), sinCorte = true)
            p.foto?.takeIf { it.isNotBlank() }?.let { ImagenPortadaEscalada(it, 188.tv, 188.tv, Modifier.fillMaxSize()) }
        }
        Box(Modifier.height(18.tv))
        Texto(p.nombre, letra(24, FontWeight.Medium, Color.White.copy(alpha = if (enfocada) 1f else 0.74f)).copy(textAlign = TextAlign.Center), Modifier.width(210.tv), lineas = 1)
        p.papel?.takeIf { it.isNotBlank() }?.let {
            Texto(it, letra(20, color = Color.White.copy(alpha = if (enfocada) 0.82f else 0.55f)).copy(textAlign = TextAlign.Center), Modifier.padding(top = 10.tv).width(210.tv), lineas = 1)
        }
    }
}
