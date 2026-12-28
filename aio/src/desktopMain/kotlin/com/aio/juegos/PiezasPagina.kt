package com.aio.juegos

import com.aio.ui.velo
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aio.cine.tv
import com.aio.cine.tvsp
import com.aio.entrada.Boton
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.TipoEvento
import com.aio.entrada.accion
import com.aio.juegos.motor.CapturaJuego
import com.aio.shell.BarraBotones
import com.aio.shell.Pista
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.ImagenPortadaEscalada
import com.aio.ui.Texto
import com.aio.ui.tapaElRaton
import com.aio.ui.texto
import com.aio.ui.titulo

/* Las piezas de la página de un juego: fondo, cuadrícula de datos, recuadros, visor de capturas y lo del mini tráiler. */

/** Un dato de la cuadrícula. [clave]: si se puede elegir. */
data class DatoPagina(val titulo: String, val valor: String, val clave: String? = null)

internal const val CapturasALaVista = 5

/** Los botones abajo a la derecha, como en el diseño V. */
@Composable
internal fun BarraPagina(pistas: List<Pista>, modifier: Modifier = Modifier) =
    BarraBotones(pistas, modifier, alto = AltoBarraPagina, conRaton = true)

/** El arte del juego de lado a lado, oscurecido hacia la izquierda y hacia abajo. [medio] y [derecha]: cuánto queda al 66 % y al final. */
@Composable
internal fun FondoPagina(color: Color, fondo: String?, medio: Float = 0.45f, derecha: Float = 0.25f) {
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().arteDeColor(color))
        fondo?.let { androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) { ImagenPortadaEscalada(it, maxWidth, maxHeight, Modifier.fillMaxSize()) } }
        Box(
            Modifier.fillMaxSize().drawBehind {
                val f = Color(0xFF08090E)
                drawRect(Brush.verticalGradient(0.62f to f.copy(alpha = 0f), 1f to f.copy(alpha = 0.9f)))
                drawRect(Brush.horizontalGradient(0f to f.copy(alpha = 0.96f), 0.34f to f.copy(alpha = 0.88f), 0.66f to f.copy(alpha = medio), 1f to f.copy(alpha = derecha)))
            },
        )
    }
}

@Composable
internal fun Recuadro(t: String) {
    Box(Modifier.height(34.tv).border(1.5f.dp * 0.75f, Color.White.copy(alpha = 0.7f), RoundedCornerShape(10.tv)).padding(horizontal = 14.tv), contentAlignment = Alignment.Center) {
        Texto(t, texto(17.tvsp, FontWeight.SemiBold), sinCorte = true)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Cuadricula(datos: List<DatoPagina>, arriba: Int = 30, entre: Int = 14, alElegir: (String) -> Unit) {
    FlowRow(Modifier.padding(top = arriba.tv).width(1000.tv), maxItemsInEachRow = 3, verticalArrangement = Arrangement.spacedBy(entre.tv)) {
        datos.forEach { x ->
            Column(Modifier.width(330.tv)) {
                Column(if (x.clave != null) Modifier.accion(x.clave, 8.dp, 5.dp) { alElegir(x.clave) } else Modifier) {
                    Texto(x.titulo, texto(17.tvsp, color = TextoTenue), sinCorte = true)
                    Texto(x.valor, texto(21.tvsp, FontWeight.SemiBold), Modifier.padding(top = 2.tv).widthIn(max = 310.tv), lineas = 1)
                }
            }
        }
    }
}

/** Los botones del visor: ← → van a la de al lado; B (o A) lo cierra. */
@Composable
internal fun ManejarVisor(activo: Boolean, actual: Int, alIr: (Int) -> Unit, alCerrar: () -> Unit) = ManejarEntrada(activo) { ev ->
    when (ev.boton) {
        Boton.Izquierda, Boton.Derecha -> { if (ev.baja) alIr(actual + if (ev.boton == Boton.Derecha) 1 else -1); true }
        Boton.B, Boton.A -> { if (ev.tipo == TipoEvento.Pulsar) alCerrar(); true }
        Boton.Guia, Boton.Menu, Boton.Vista, Boton.L3, Boton.R3 -> false
        else -> true
    }
}

/**
 * Una captura a pantalla completa (diseño W): ← → pasan a la de al lado y B regresa. Con el mouse, un clic a los lados pasa a la
 * de al lado y en medio la cierra.
 */
@Composable
internal fun VisorCapturas(capturas: List<CapturaJuego>, i: Int, color: Color, alIr: (Int) -> Unit = {}, alCerrar: () -> Unit = {}, animar: Boolean = true) {
    Box(Modifier.fillMaxSize().background(Color.Black).tapaElRaton()) {
        AnimatedContent(
            i,
            transitionSpec = {
                val lado = if (targetState > initialState) 1 else -1
                if (!animar) EnterTransition.None togetherWith ExitTransition.None
                else (slideInHorizontally(tween(260, easing = com.aio.ui.EaseOutCss)) { lado * it / 6 } + fadeIn(tween(220))) togetherWith (slideOutHorizontally(tween(220)) { -lado * it / 6 } + fadeOut(tween(200)))
            },
        ) { n ->
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().arteDeColor(color)) {
                capturas.getOrNull(n)?.let { c ->
                    ImagenPortadaEscalada(c.mini, maxWidth, maxHeight, Modifier.fillMaxSize())
                    ImagenPortadaEscalada(c.grande, maxWidth, maxHeight, Modifier.fillMaxSize())
                }
            }
        }
        Box(Modifier.fillMaxSize().velo(0.8f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.75f), vertical = true))
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxHeight().clicFicha { alIr(i - 1) })
            Box(Modifier.weight(2f).fillMaxHeight().clicFicha(alCerrar))
            Box(Modifier.weight(1f).fillMaxHeight().clicFicha { alIr(i + 1) })
        }
        Box(Modifier.align(Alignment.TopEnd).padding(top = 48.tv, end = 64.tv).height(48.tv).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 22.tv), contentAlignment = Alignment.Center) {
            Texto("${i + 1} de ${capturas.size}", texto(20.tvsp, FontWeight.SemiBold), sinCorte = true)
        }
        BarraBotones(
            listOf(Pista("← →", "Anterior / siguiente"), Pista("B", "Regresar a la página del juego")), Modifier.align(Alignment.BottomStart), conRaton = true,
        )
    }
}

/** El idioma en que se oye el tráiler, o que va sin sonido. */
@Composable
internal fun EtiquetaSonido(t: TrailersDeJuegos, modifier: Modifier = Modifier) {
    val que = when { !t.conSonido -> "Sin sonido"; else -> t.idioma ?: "Tráiler de Steam" }
    Row(
        modifier.graphicsLayer { alpha = t.alfa.value }.height(34.tv).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 14.tv),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.tv),
    ) {
        AioIcono(if (t.conSonido) AioIconos.Volumen else AioIconos.VolumenBajo, Color.White, 18.tv)
        Texto(que, texto(16.tvsp), sinCorte = true)
    }
}

/** Por dónde va el tráiler: 6 de alto, abajo del todo. Solo se vuelve a dibujar esta línea. */
@Composable
internal fun BarraTrailer(t: TrailersDeJuegos, modifier: Modifier = Modifier) {
    Box(
        modifier.fillMaxWidth().height(6.tv).drawBehind {
            drawRect(Color.White.copy(alpha = 0.25f * t.alfa.value))
            drawRect(Color.White.copy(alpha = t.alfa.value), size = size.copy(width = size.width * t.avance))
        },
    )
}
