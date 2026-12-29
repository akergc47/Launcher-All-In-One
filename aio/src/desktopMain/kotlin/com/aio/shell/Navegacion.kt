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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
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
 * cambian ([antes] y [despues], con el nombre de Xbox; null: no los hay). [repartidas]: ocupan todo el ancho, por igual. Al cambiar, la línea
 * se desliza a la nueva ([IndicadorPestanas]).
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
    val indicador = remember { IndicadorPestanas() }
    FilaDePestanas(
        indicador, pestanas.size, actual, separacion, modifier.medida("caja", "pestanas").height(alto),
        antes = antes?.let { { GlifoBoton(it) } }, despues = despues?.let { { GlifoBoton(it) } }, repartidas = repartidas,
        detras = { centro, ancho, alfa ->
            val grueso = 3.dp.toPx()
            drawRoundRect(acento, Offset(centro - ancho / 2, size.height - grueso), Size(ancho, grueso), CornerRadius(grueso / 2), alpha = alfa)
        },
    ) { i -> Pestana(indicador, pestanas[i], i, actual, tamano) { alElegir(i) } }
}

@Composable
private fun Pestana(indicador: IndicadorPestanas, p: PestanaNav, i: Int, actual: Int, tamano: TextUnit, alElegir: () -> Unit) {
    val toque = if (p.clave != null) Modifier.accion(p.clave, 8.dp, 5.dp, alElegir = alElegir) else Modifier.clickable(remember { MutableInteractionSource() }, null, onClick = alElegir)
    Column(
        with(indicador) { Modifier.deCamino(i) }.fillMaxHeight().then(toque).medida("caja", "pestana"),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TextoFundido(
            p.titulo, i == actual, texto(tamano, FontWeight.Bold, AioColores.Texto), texto(tamano, FontWeight.Medium, AioColores.TextoSecundario),
            { indicador.brillo(i, actual) }, sinCorte = true, centrado = true,
        )
        p.detalle?.let { Texto(it, texto(11.5.sp, color = AioColores.Apagado), Modifier.padding(top = 2.dp), lineas = 1) }
    }
}

/** Los íconos de las pestañas que no se ven. */
private val ColorPestanaIcono = Color(0xFFC9C0C4)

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
    /** El que comparten las barras de varias pantallas, para que el resaltado siga de una a otra. */
    indicador: IndicadorPestanas = remember { IndicadorPestanas() },
) {
    Box(modifier.fillMaxWidth().height(AltoBarraIconos).padding(horizontal = 32.dp)) {
        FilaDePestanas(
            indicador, pestanas.size, actual, 14.dp, Modifier.align(Alignment.Center).medida("caja", "pestanas"), ancla = 0.5f,
            antes = antes?.let { { GlifoBoton(it, lado = 28.dp) } }, despues = despues?.let { { GlifoBoton(it, lado = 28.dp) } },
            detras = { centro, ancho, alfa ->
                val alto = 50.dp.toPx(); val borde = 2.dp.toPx(); val arriba = arribaCentrado(alto)
                drawRoundRect(Color.Black.copy(alpha = 0.28f), Offset(centro - ancho / 2, arriba), Size(ancho, alto), CornerRadius(alto / 2), alpha = alfa)
                drawRoundRect(
                    AioColores.Texto, Offset(centro - ancho / 2 + borde / 2, arriba + borde / 2), Size(ancho - borde, alto - borde),
                    CornerRadius((alto - borde) / 2), androidx.compose.ui.graphics.drawscope.Stroke(borde), alfa,
                )
            },
        ) { i ->
            val p = pestanas[i]
            val si = i == actual
            Box(
                with(indicador) { Modifier.deCamino(i) }.medida("caja", "pestana").semantics { contentDescription = p.titulo; selected = si }
                    .then(if (p.clave != null) Modifier.accion(p.clave, 26.dp, 3.dp) { alElegir(i) } else Modifier.clickable(remember { MutableInteractionSource() }, null) { alElegir(i) })
                    .size(if (si) 92.dp else 46.dp, if (si) 50.dp else 46.dp),
                contentAlignment = Alignment.Center,
            ) {
                // el ícono crece y se aclara conforme queda elegido
                val lado = if (si) 29f else 24f
                p.icono?.let {
                    AioIcono(
                        it(), if (si) AioColores.Texto else ColorPestanaIcono, lado.dp,
                        Modifier.drawWithContent { val b = indicador.brillo(i, actual); scale((24f + 5f * b) / lado) { this@drawWithContent.drawContent() } }
                            .tintar { indicador.brillo(i, actual).takeIf { b -> b != if (si) 1f else 0f }?.let { b -> lerp(ColorPestanaIcono, AioColores.Texto, b) } },
                    )
                }
            }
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
