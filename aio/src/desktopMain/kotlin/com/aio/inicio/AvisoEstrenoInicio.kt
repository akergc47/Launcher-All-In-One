package com.aio.inicio

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.cine.calendario.AvisoEstreno
import com.aio.cine.calendario.TextosEstreno
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.FilaCss
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.ImagenPortadaEscalada
import com.aio.ui.LocalSombraTexto
import com.aio.ui.Sombra
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.contornoCss
import com.aio.ui.sombraTextoCss
import com.aio.ui.sombras
import com.aio.ui.texto

/** Lo que el Inicio muestra de las series que están por estrenarse. */
class AvisoInicio(
    /** A lo más [AvisosEnInicio], la más cercana primero. */
    val avisos: List<AvisoEstreno>,
    /** Hay más de las que caben: sale «Ver más». */
    val hayMas: Boolean = false,
    /** true la primera vez del día en que se ve el Inicio, el día del estreno: el borde naranja da la vuelta a la imagen. */
    val animar: Boolean = false,
    /** La hora, de 0 a 24. */
    val en24: Boolean = false,
    val alAbrir: (AvisoEstreno) -> Unit = {},
    /** «Ver más»: el Calendario de Cine. */
    val alVerMas: () -> Unit = {},
)

// la portada medía 126 × 180: 40 % menos y acostada
private val AnchoImagenAviso = 108.dp
internal val AltoImagenAviso = 76.dp
private val AnchoAviso = 216.dp
private val AltoEncabezado = 34.dp
internal val AltoAvisos = AltoEncabezado + AltoImagenAviso
internal val MargenAvisos = 24.dp

/** Lo que tarda el borde naranja en darle la vuelta a la imagen, y cuántas da. */
internal const val VueltaMs = 1900
private const val Vueltas = 2

/**
 * Las series que sigues y están por estrenar episodio (hoy, mañana o pasado mañana, en México), abajo a la izquierda del
 * Inicio, a la altura de los botones: dos a lo más, en horizontal y en chico; si hay otras, «Ver más» lleva al Calendario.
 * [foco]: cuál tiene el enfoque (o [VerMasAvisos]); null: ninguna.
 */
@Composable
internal fun AvisosEstreno(a: AvisoInicio, foco: Int?, modifier: Modifier = Modifier, animacion: Boolean = true) {
    // entran desde abajo, una sola vez
    val entrada = remember { Animatable(if (animacion) 0f else 1f) }
    LaunchedEffect(Unit) { entrada.animateTo(1f, tween(320, easing = FastOutSlowInEasing)) }
    ColumnaCss(modifier.graphicsLayer { alpha = entrada.value; translationY = (1f - entrada.value) * 18.dp.toPx() }) {
        FilaCss(Modifier.height(AltoEncabezado).padding(bottom = 8.dp), separacion = 12.dp) {
            Texto("Próximos estrenos", texto(12.sp, FontWeight.Bold, AioColores.TextoSecundario), sinCorte = true)
            if (a.hayMas) {
                val si = foco == VerMasAvisos
                FilaCss(
                    Modifier.clip(RoundedCornerShape(999.dp)).background(if (si) Color.White else Color.White.copy(alpha = 0.12f))
                        .clickable(remember { MutableInteractionSource() }, null, onClick = a.alVerMas).padding(start = 12.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                    separacion = 4.dp,
                ) {
                    val tinta = if (si) AioColores.FondoOscuro else AioColores.Texto
                    Texto("Ver más", texto(12.sp, FontWeight.Bold, tinta), sinCorte = true)
                    AioIcono(AioIconos.FlechaDerecha, tinta, 12.dp)
                }
            }
        }
        FilaCss(separacion = 12.dp) {
            a.avisos.forEachIndexed { i, x -> androidx.compose.runtime.key(x.estreno.clave) { TarjetaAvisoEstreno(a, x, foco == i, animacion) } }
        }
    }
}

/** Una serie: su imagen apaisada con el borde naranja si es hoy y, a su derecha, cuándo, cuál y a qué hora. */
@Composable
private fun TarjetaAvisoEstreno(a: AvisoInicio, aviso: AvisoEstreno, enfocada: Boolean, animacion: Boolean) {
    val e = aviso.estreno
    val foco by animateFloatAsState(if (enfocada) 1f else 0f, tween(140), label = "aviso")
    FilaCss(Modifier.width(AnchoAviso).clickable(remember { MutableInteractionSource() }, null) { a.alAbrir(aviso) }, separacion = 12.dp) {
        // la vuelta del borde: se queda encendido completo al terminar
        val vuelta = remember(e.clave) { Animatable(if (a.animar && animacion && aviso.esHoy) 0f else 1f) }
        // [animar] deja de ser true en cuanto se guarda que ya se vio: la vuelta sigue hasta terminar
        val conVuelta = remember(e.clave) { a.animar && animacion && aviso.esHoy }
        LaunchedEffect(e.clave) { if (conVuelta) vuelta.animateTo(1f, tween(VueltaMs * Vueltas, delayMillis = 350, easing = LinearEasing)) }
        var m = Modifier.size(AnchoImagenAviso, AltoImagenAviso).graphicsLayer { val s = 1f + 0.05f * foco; scaleX = s; scaleY = s }
        if (enfocada) m = m.contornoCss(3.dp, Color.White, 12.dp, if (aviso.esHoy) 6.dp else 3.dp)
        m = m.sombras(12f, Sombra(Color.Black.copy(alpha = 0.55f), y = 8f, desenfoque = 20f))
        if (aviso.esHoy) m = m.bordeNaranja { vuelta.value }
        CompositionLocalProvider(LocalSombraTexto provides sombraTextoCss(Color.Black.copy(alpha = 0.6f), 0f, 1f, 3f)) {
            CajaCss(m.clip(RoundedCornerShape(12.dp)).background(com.aio.cine.colorDe(e.id))) {
                (e.fondo ?: e.imagen ?: e.poster)?.takeIf { it.isNotBlank() }?.let { ImagenPortadaEscalada(it, AnchoImagenAviso, AltoImagenAviso, Modifier.fillMaxSize()) }
                if (enfocada) Brillo(Modifier.absolutoCss(arriba = 0.dp, derecha = 0.dp, abajo = 0.dp, izquierda = 0.dp))
            }
        }
        ColumnaCss(Modifier.width(AnchoAviso - AnchoImagenAviso - 12.dp), separacion = 2.dp) {
            Texto(aviso.cuenta, texto(12.sp, FontWeight.ExtraBold, AioColores.Naranja), sinCorte = true)
            Texto(e.nombre, texto(13.sp, FontWeight.Bold, interlineado = 16.sp), lineas = 2)
            // la hora solo si se sabe
            val linea = listOfNotNull(e.codigo, e.hora?.let { TextosEstreno.hora(it, a.en24) }).joinToString(" · ")
            if (linea.isNotEmpty()) Texto(linea, texto(11.sp, color = AioColores.TextoSecundario), lineas = 1)
        }
    }
}

/**
 * El borde naranja: con [avance] de 0 a 1 una línea recorre el marco (en la segunda vuelta va dejando el borde encendido); en
 * 1, el borde completo. El avance se lee al dibujar.
 */
private fun Modifier.bordeNaranja(avance: () -> Float): Modifier = drawWithCache {
    val g = 3.dp.toPx()
    val o = 1.5.dp.toPx() + g / 2
    val r = 12.dp.toPx() + o
    val caja = Rect(-o, -o, size.width + o, size.height + o)
    val marco = Path().apply { addRoundRect(RoundRect(caja, CornerRadius(r)), Path.Direction.Clockwise) }
    val medida = PathMeasure().apply { setPath(marco, true) }
    val largo = medida.length
    val tramo = Path()
    fun recorte(desde: Float, hasta: Float): Path = tramo.apply { reset(); medida.getSegment(desde.coerceAtLeast(0f), hasta.coerceAtMost(largo), this, true) }
    onDrawWithContent {
        drawContent()
        val v = avance()
        if (v >= 1f) { drawPath(marco, AioColores.Naranja, style = Stroke(g)); return@onDrawWithContent }
        if (v <= 0f) return@onDrawWithContent
        val vueltas = v * Vueltas
        val en = (vueltas % 1f) * largo
        // la última vuelta deja el borde encendido detrás de la línea
        if (vueltas >= Vueltas - 1f) drawPath(recorte(0f, en), AioColores.Naranja.copy(alpha = 0.85f), style = Stroke(g))
        val cola = largo * 0.30f
        val punta = Stroke(g * 1.35f, cap = StrokeCap.Round)
        val desde = en - cola
        if (desde < 0f) {
            // en la primera vuelta la línea apenas sale; en las otras viene de la anterior
            if (vueltas > 1f) drawPath(recorte(largo + desde, largo), AioColores.Naranja, style = punta)
            drawPath(recorte(0f, en), AioColores.Naranja, style = punta)
        } else drawPath(recorte(desde, en), AioColores.Naranja, style = punta)
        // la punta brilla
        drawPath(recorte((en - cola * 0.18f).coerceAtLeast(0f), en), Color(0xFFFFE0A3), style = Stroke(g * 0.9f, cap = StrokeCap.Round))
    }
}
