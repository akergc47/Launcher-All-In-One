package com.aio.juegos

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.aio.cine.tv
import com.aio.cine.tvsp
import com.aio.shell.GlifoBoton
import com.aio.shell.Pista
import com.aio.ui.AioColores
import com.aio.ui.Texto
import com.aio.ui.texto

/*
 * Lo que comparten las pantallas nuevas de Descubrir y la página del juego (diseños Q, R y V, de
 * 1920 × 1080: [tv] las pasa a los 1440 × 810 de AIO).
 */

internal val FondoDescubrir: Color get() = if (AioColores.negroPuro) Color.Black else Color(0xFF0C0E14)
internal val TarjetaOscura = Color(0xFF171B27)
internal val PastillaOscura = Color(0xFF1B2030)
internal val EtiquetaOscura = Color(0xFF232839)
internal val TextoTenue = Color(0xFFA9B2C4)
internal val TextoPastilla = Color(0xFFD4DAE6)
internal val VerdeDescargar = Color(0xFF8BD13F)
internal val TintaVerde = Color(0xFF10200A)
internal val Lila = Color(0xFF8F74FF)

/** El alto de la barra de botones de Descubrir y «Ver más» (88 en el diseño) y de las páginas con los botones a la derecha. */
internal val AltoBarraPagina: Dp = 108.tv

/** La cruceta con lo que se puede mover y «Moverse», la primera de todas estas barras. */
internal val PistaMoverse = Pista("↑ ↓ ← →", "Moverse")

/** El anillo blanco de lo enfocado: 3 de grueso a 4 del borde. */
internal fun Modifier.anilloFoco(si: Boolean, radio: Dp, separacion: Dp = 4.tv, grosor: Dp = 3.tv, color: Color = Color.White): Modifier = if (!si) this else drawBehind {
    val s = separacion.toPx() + grosor.toPx() / 2
    drawRoundRect(color, Offset(-s, -s), Size(size.width + 2 * s, size.height + 2 * s), CornerRadius(radio.toPx() + s), style = Stroke(grosor.toPx()))
}

/** El degradado de un juego sin imagen (120 % × 90 % en la esquina de arriba). */
internal fun Modifier.arteDeColor(c: Color): Modifier = drawBehind { arteDeColor(c) }

internal fun androidx.compose.ui.graphics.drawscope.DrawScope.arteDeColor(c: Color) {
    val claro = androidx.compose.ui.graphics.lerp(c, Color.White, 0.18f)
    val oscuro = androidx.compose.ui.graphics.lerp(c, Color(0xFF07080C), 0.72f)
    drawRect(oscuro)
    drawRect(Brush.radialGradient(0f to claro, 0.75f to oscuro, center = Offset(size.width * 0.85f, size.height * 0.1f), radius = maxOf(size.width, size.height) * 1.05f))
}

/** Pastilla de 48 de alto (categorías, géneros y pestañas): blanca la elegida. */
@Composable
internal fun PastillaCategoria(t: String, elegida: Boolean, enfocada: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier.anilloFoco(enfocada, 24.tv).height(48.tv).clip(CircleShape).background(if (elegida) Color.White else PastillaOscura).padding(horizontal = 24.tv),
        contentAlignment = Alignment.Center,
    ) { Texto(t, texto(19.tvsp, FontWeight.SemiBold, if (elegida) Color(0xFF0C0E14) else TextoPastilla), sinCorte = true) }
}

/** La etiqueta chica gris («3 fuentes», «18 GB»). */
@Composable
internal fun EtiquetaDato(t: String, modifier: Modifier = Modifier, color: Color = Color(0xFFC9D0DD)) {
    Box(modifier.height(28.tv).clip(RoundedCornerShape(8.tv)).background(EtiquetaOscura).padding(horizontal = 10.tv), contentAlignment = Alignment.Center) {
        Texto(t, texto(15.tvsp, color = color), sinCorte = true)
    }
}

/** Cómo se ve un botón grande de estas pantallas. */
internal enum class TonoBoton(val fondo: Color, val tinta: Color) {
    Blanco(Color.White, Color(0xFF0C0E14)), Verde(VerdeDescargar, TintaVerde), Vidrio(Color.White.copy(alpha = 0.16f), Color.White)
}

/** Botón grande redondo, con el glifo de su botón si lo lleva. [apagado]: no se puede usar. */
@Composable
internal fun BotonGrande(
    t: String, tono: TonoBoton, enfocado: Boolean, modifier: Modifier = Modifier, glifo: String? = null, alto: Int = 60, relleno: Int = 44, puntos: Int = 22, apagado: Boolean = false,
) {
    Box(modifier.anilloFoco(enfocado, (alto / 2).tv).height(alto.tv).clip(CircleShape).background(if (apagado) tono.fondo.copy(alpha = tono.fondo.alpha * 0.35f) else tono.fondo).padding(horizontal = relleno.tv), contentAlignment = Alignment.Center) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.tv), verticalAlignment = Alignment.CenterVertically) {
            glifo?.let { GlifoBoton(it) }
            Texto(t, texto(puntos.tvsp, FontWeight.Bold, tono.tinta), sinCorte = true)
        }
    }
}

/** Lo que LB y RB cambian (la categoría): «LB ‹valor› RB». Con el ratón o el dedo, cada botón va hacia su lado. [alMover]: −1 o 1. */
@Composable
internal fun SelectorConBotones(valor: String, enfocado: Boolean, modifier: Modifier = Modifier, alMover: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.tv)) {
        Box(Modifier.clicFicha { alMover(-1) }) { GlifoBoton("LB") }
        Box(
            modifier.anilloFoco(enfocado, 24.tv).height(48.tv).widthIn(min = 190.tv).clip(CircleShape).background(Color.White).padding(horizontal = 24.tv),
            contentAlignment = Alignment.Center,
        ) { Texto(valor, texto(19.tvsp, FontWeight.SemiBold, Color(0xFF0C0E14)), sinCorte = true) }
        Box(Modifier.clicFicha { alMover(1) }) { GlifoBoton("RB") }
    }
}
