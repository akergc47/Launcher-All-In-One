package com.aio.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.accion
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.medida
import com.aio.ui.texto

/*
 * La navegación de toda AIO menos Cine (que conserva la suya): las pestañas de sección, los botones planos y la caja de búsqueda. La barra
 * de abajo es [BarraBotones].
 */

/** Una pestaña. [clave]: con la que se enfoca en el mapa de la pantalla (null: no se llega con la cruceta, solo con sus botones o un clic). [detalle]: un renglón chico debajo. [icono]: el suyo en [PestanasConIcono]. */
class PestanaNav(val titulo: String, val clave: String? = null, val detalle: String? = null, val icono: (() -> androidx.compose.ui.graphics.vector.ImageVector)? = null)

/** Alto de una fila de pestañas. */
val AltoPestanas: Dp = 38.dp

/** La línea y el borde de lo plano. */
internal val BordePlano = Color.White.copy(alpha = 0.14f)

/**
 * Las pestañas de una sección: su nombre y, en la que se ve, una línea del color principal debajo. A los lados, los botones que las
 * cambian ([antes] y [despues], con el nombre de Xbox; null: no los hay). [repartidas]: ocupan todo el ancho, por igual.
 */
@Composable
fun PestanasSeccion(
    pestanas: List<PestanaNav>,
    actual: Int,
    alElegir: (Int) -> Unit,
    modifier: Modifier = Modifier,
    antes: String? = "LB",
    despues: String? = "RB",
    tamano: TextUnit = 16.sp,
    alto: Dp = AltoPestanas,
    separacion: Dp = 26.dp,
    repartidas: Boolean = false,
    /** El color de la línea (el estilo de Música lleva el suyo). */
    acento: Color = LocalAioTema.current.acento,
) {
    Row(modifier.medida("caja", "pestanas").height(alto), horizontalArrangement = Arrangement.spacedBy(separacion), verticalAlignment = Alignment.CenterVertically) {
        antes?.let { GlifoBoton(it) }
        pestanas.forEachIndexed { i, p -> Pestana(p, i == actual, tamano, acento, if (repartidas) Modifier.weight(1f) else Modifier) { alElegir(i) } }
        despues?.let { GlifoBoton(it) }
    }
}

@Composable
private fun RowScope.Pestana(p: PestanaNav, si: Boolean, tamano: TextUnit, acento: Color, modifier: Modifier, alElegir: () -> Unit) {
    val toque = if (p.clave != null) Modifier.accion(p.clave, 8.dp, 5.dp, alElegir = alElegir) else Modifier.clickable(remember { MutableInteractionSource() }, null, onClick = alElegir)
    Column(
        modifier.fillMaxHeight().then(toque).medida("caja", "pestana").drawBehind {
            if (si) drawRoundRect(acento, Offset(0f, size.height - 3.dp.toPx()), Size(size.width, 3.dp.toPx()), CornerRadius(1.5.dp.toPx()))
        },
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Texto(p.titulo, texto(tamano, if (si) FontWeight.Bold else FontWeight.Medium, if (si) AioColores.Texto else AioColores.TextoSecundario), sinCorte = true)
        p.detalle?.let { Texto(it, texto(11.5.sp, color = AioColores.Apagado), Modifier.padding(top = 2.dp), lineas = 1) }
    }
}

/** Alto de la barra de [PestanasConIcono]. */
val AltoBarraIconos: Dp = 76.dp

/**
 * Las pestañas como íconos, al centro de una barra de [AltoBarraIconos]: la que se ve lleva una pastilla con contorno y, a los lados, los
 * botones que las cambian. Es la barra de Juegos que eligió el usuario (diseno/lienzos-usuario). [final]: lo del extremo derecho.
 */
@Composable
fun PestanasConIcono(
    pestanas: List<PestanaNav>,
    actual: Int,
    alElegir: (Int) -> Unit,
    modifier: Modifier = Modifier,
    antes: String? = "LB",
    despues: String? = "RB",
    final: (@Composable () -> Unit)? = null,
) {
    Box(modifier.fillMaxWidth().height(AltoBarraIconos).padding(horizontal = 32.dp)) {
        Row(Modifier.align(Alignment.Center).medida("caja", "pestanas"), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            antes?.let { GlifoBoton(it, lado = 28.dp) }
            pestanas.forEachIndexed { i, p ->
                val si = i == actual
                val forma = androidx.compose.foundation.shape.CircleShape
                Box(
                    Modifier.medida("caja", "pestana").semantics { contentDescription = p.titulo; selected = si }
                        .then(if (p.clave != null) Modifier.accion(p.clave, 26.dp, 3.dp) { alElegir(i) } else Modifier.clickable(remember { MutableInteractionSource() }, null) { alElegir(i) })
                        .size(if (si) 92.dp else 46.dp, if (si) 50.dp else 46.dp).clip(forma)
                        .then(if (si) Modifier.background(Color.Black.copy(alpha = 0.28f)).border(2.dp, AioColores.Texto, forma) else Modifier),
                    contentAlignment = Alignment.Center,
                ) { p.icono?.let { AioIcono(it(), if (si) AioColores.Texto else Color(0xFFC9C0C4), if (si) 29.dp else 24.dp) } }
            }
            despues?.let { GlifoBoton(it, lado = 28.dp) }
        }
        final?.let { Box(Modifier.align(Alignment.CenterEnd)) { it() } }
    }
}

/** Un botón plano: borde fino y sin relleno. [elegido]: el borde y un tinte del color principal. [glifo]: su botón del control. */
@Composable
fun BotonPlano(texto: String, modifier: Modifier = Modifier, elegido: Boolean = false, icono: androidx.compose.ui.graphics.vector.ImageVector? = null, glifo: String? = null, alto: Dp = 38.dp, tamano: TextUnit = 14.sp) {
    val acento = LocalAioTema.current.acento
    Row(
        modifier.medida("caja", "btn").height(alto).plano(elegido, acento).padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        glifo?.let { GlifoBoton(it, lado = 20.dp) }
        icono?.let { AioIcono(it, AioColores.Texto, 16.dp) }
        Texto(texto, texto(tamano, if (elegido) FontWeight.Bold else FontWeight.Medium, if (elegido) AioColores.Texto else AioColores.TextoSecundario), sinCorte = true)
    }
}

/** El fondo y el borde de lo plano. */
internal fun Modifier.plano(elegido: Boolean, acento: Color, radio: Dp = 8.dp): Modifier {
    val f = RoundedCornerShape(radio)
    return clip(f).background(if (elegido) acento.copy(alpha = 0.16f) else Color.Transparent).border(1.dp, if (elegido) acento else BordePlano, f)
}

/** La caja de búsqueda compacta: la lupa, el [campo] y, a la derecha, el botón que lleva a ella ([glifo]). */
@Composable
fun CajaBuscarPlana(modifier: Modifier = Modifier, enfocada: Boolean = false, glifo: String? = "Y", alto: Dp = 36.dp, campo: @Composable RowScope.() -> Unit) {
    val f = RoundedCornerShape(8.dp)
    Row(
        modifier.height(alto).clip(f).background(Color.White.copy(alpha = 0.05f)).border(1.dp, if (enfocada) LocalAioTema.current.acento else BordePlano, f).padding(start = 12.dp, end = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        AioIcono(AioIconos.Buscar, AioColores.Apagado, 16.dp)
        campo()
        glifo?.let { GlifoBoton(it, lado = 20.dp) }
    }
}
