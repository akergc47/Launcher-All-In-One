package com.aio.inicio

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.cine.calendario.AvisoEstreno
import com.aio.cine.calendario.TextosEstreno
import com.aio.ui.AioColores
import com.aio.ui.AlinearCss
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.ImagenPortadaEscalada
import com.aio.ui.LocalSombraTexto
import com.aio.ui.Sombra
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.contornoCss
import com.aio.ui.reflejoCss
import com.aio.ui.sombraTextoCss
import com.aio.ui.sombras
import com.aio.ui.texto

/** Lo que el Inicio muestra de la serie que está por estrenarse. */
class AvisoInicio(
    val aviso: AvisoEstreno,
    /** true la primera vez del día en que se ve el Inicio, el día del estreno: el borde naranja da la vuelta a la portada. */
    val animar: Boolean = false,
    /** La hora, de 0 a 24. */
    val en24: Boolean = false,
    val alAbrir: () -> Unit = {},
)

private val AnchoPortada = 126.dp
private val AltoPortada = 180.dp

/** Lo que tarda el borde naranja en darle la vuelta a la portada, y cuántas da. */
internal const val VueltaMs = 1900
private const val Vueltas = 2

/**
 * La serie que sigues y está por estrenar episodio (hoy, mañana o pasado mañana, en México), arriba a la derecha del Inicio:
 * su portada con el efecto de cristal del carrusel (reflejo, brillo que la cruza y sombra) y abajo cuántos días faltan. El
 * día del estreno, además, el borde naranja; la primera vez de ese día la línea naranja le da la vuelta a la portada.
 */
@Composable
internal fun TarjetaAvisoEstreno(a: AvisoInicio, enfocada: Boolean, modifier: Modifier = Modifier, animacion: Boolean = true) {
    val e = a.aviso.estreno
    val foco by animateFloatAsState(if (enfocada) 1f else 0f, tween(140), label = "aviso")
    ColumnaCss(modifier.width(246.dp).clickable(remember { MutableInteractionSource() }, null, onClick = a.alAbrir), separacion = 14.dp, alinear = AlinearCss.Centro) {
        // la vuelta del borde: se queda encendido completo al terminar
        val vuelta = remember(e.clave) { Animatable(if (a.animar && animacion) 0f else 1f) }
        // [animar] deja de ser true en cuanto se guarda que ya se vio: la vuelta sigue hasta terminar
        val conVuelta = remember(e.clave) { a.animar && animacion }
        LaunchedEffect(e.clave) { if (conVuelta) vuelta.animateTo(1f, tween(VueltaMs * Vueltas, delayMillis = 350, easing = LinearEasing)) }
        var m = Modifier.size(AnchoPortada, AltoPortada).graphicsLayer { val s = 1f + 0.05f * foco; scaleX = s; scaleY = s }
        if (enfocada) m = m.contornoCss(4.dp, Color.White, 14.dp, if (a.aviso.esHoy) 7.dp else 4.dp)
        m = m.sombras(14f, Sombra(Color.Black.copy(alpha = 0.55f), y = 16f, desenfoque = 34f))
        if (a.aviso.esHoy) m = m.bordeNaranja { vuelta.value }
        m = m.reflejoCss(6.dp, 0.86f, 0.16f).clip(RoundedCornerShape(14.dp)).background(com.aio.cine.colorDe(e.id))
        CompositionLocalProvider(LocalSombraTexto provides sombraTextoCss(Color.Black.copy(alpha = 0.6f), 0f, 1f, 3f)) {
            CajaCss(m) {
                CajaCss(Modifier.fillMaxSize().padding(10.dp), alineacion = Alignment.BottomStart) { Texto(e.nombre, texto(13.sp, FontWeight.Bold, interlineado = 15.6.sp)) }
                e.poster?.takeIf { it.isNotBlank() }?.let { ImagenPortadaEscalada(it, AnchoPortada, AltoPortada, Modifier.fillMaxSize()) }
                Brillo(Modifier.absolutoCss(arriba = 0.dp, derecha = 0.dp, abajo = 0.dp, izquierda = 0.dp))
                if (a.aviso.otras > 0) Box(Modifier.absolutoCss(derecha = 7.dp, arriba = 7.dp).clip(RoundedCornerShape(999.dp)).background(Color.Black.copy(alpha = 0.72f)).padding(horizontal = 8.dp, vertical = 3.dp)) {
                    Texto("+${a.aviso.otras}", texto(11.sp, FontWeight.ExtraBold), sinCorte = true)
                }
            }
        }
        ColumnaCss(separacion = 2.dp, alinear = AlinearCss.Centro) {
            val centro = TextAlign.Center
            if (a.aviso.esHoy) Texto(a.aviso.texto, texto(13.sp, FontWeight.Bold, interlineado = 17.sp).copy(textAlign = centro), Modifier.width(230.dp), lineas = 2)
            else {
                Texto(a.aviso.cuenta, texto(16.sp, FontWeight.ExtraBold, AioColores.Naranja), sinCorte = true)
                Texto(e.nombre, texto(13.sp, FontWeight.Bold).copy(textAlign = centro), lineas = 1)
            }
            // la hora solo si se sabe
            val linea = listOfNotNull(e.codigo, e.hora?.let { TextosEstreno.hora(it, a.en24) + " (México)" }).joinToString(" · ")
            if (linea.isNotEmpty()) Texto(linea, texto(11.5.sp, color = AioColores.TextoSecundario).copy(textAlign = centro), lineas = 1)
        }
    }
}

/**
 * El borde naranja: con [avance] de 0 a 1 una línea recorre el marco (en la segunda vuelta va dejando el borde encendido); en
 * 1, el borde completo. El avance se lee al dibujar.
 */
private fun Modifier.bordeNaranja(avance: () -> Float): Modifier = drawWithCache {
    val g = 3.5.dp.toPx()
    val o = 1.5.dp.toPx() + g / 2
    val r = 14.dp.toPx() + o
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
