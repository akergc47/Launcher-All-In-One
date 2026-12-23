package com.aio.entrada

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.ui.AioColores
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.texto

/**
 * Medidas del círculo de «mantener para activar»: el mismo para L3, R3, B en el reproductor, M, P y Esc. Va abajo a la
 * derecha, en el mismo lugar que «Mantén para saltar» del video de inicio (PantallaVideoInicio), para no tapar lo que se ve.
 * La interfaz HTML del reproductor de Cine (player-ui/reproductor.css, `.mantener`) lo dibuja con estas mismas
 * medidas encima del video (la ventana nativa del video tapa lo que dibuja Compose).
 */
object MedidasCirculo {
    /** Distancia al borde de la derecha, en dp (la misma del video de inicio). Abajo quedan las indicaciones de botones. */
    const val Borde = 20
    /** Diámetro del círculo, en dp. */
    const val Diametro = 44
    /** Grosor del arco, en dp. */
    const val Grosor = 4
    /** Opacidad del riel (la parte del círculo que todavía no se llenó) y del fondo del círculo y de su etiqueta. */
    const val RielAlfa = 0.35f
    const val FondoAlfa = 0.62f
}

/**
 * El círculo que se llena mientras se mantiene un botón ([m]), abajo a la derecha, con lo que va a pasar escrito abajo.
 * [progreso] de 0 a 1. [margenDerecho]: lo que hay que correrlo a la izquierda (la película en imagen en imagen lo taparía).
 */
@Composable
fun CirculoMantener(m: Mantenido, progreso: Float, modifier: Modifier = Modifier, margenDerecho: Dp = 0.dp) {
    val acento = LocalAioTema.current.acento
    Box(modifier.fillMaxSize().padding(end = MedidasCirculo.Borde.dp + margenDerecho, bottom = com.aio.shell.AltoBarraBotones + 8.dp), contentAlignment = Alignment.BottomEnd) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(MedidasCirculo.Diametro.dp).clip(CircleShape).background(Color.Black.copy(alpha = MedidasCirculo.FondoAlfa)), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size((MedidasCirculo.Diametro - 2 * 5).dp)) {
                    val g = MedidasCirculo.Grosor.dp.toPx()
                    val lado = size.minDimension - g
                    val esquina = Offset(g / 2, g / 2)
                    val area = Size(lado, lado)
                    drawArc(Color.White.copy(alpha = MedidasCirculo.RielAlfa), 0f, 360f, false, esquina, area, style = Stroke(g))
                    drawArc(acento, -90f, 360f * progreso.coerceIn(0f, 1f), false, esquina, area, style = Stroke(g, cap = StrokeCap.Round))
                }
            }
            Texto(
                m.etiqueta, texto(11.sp, FontWeight.Bold, AioColores.Texto, espaciado = 0.3.sp),
                Modifier.padding(top = 4.dp).clip(RoundedCornerShape(999.dp)).background(Color.Black.copy(alpha = MedidasCirculo.FondoAlfa)).padding(vertical = 3.dp, horizontal = 9.dp),
                sinCorte = true,
            )
        }
    }
}

/**
 * Lo que se dibuja encima de todo mientras se mantiene un botón: el círculo con su progreso. También es quien hace pasar
 * el tiempo: en cada cuadro le dice al [mantenedor] qué hora es (así se activa justo al llenarse). Sin nada que mantener
 * no dibuja ni pide cuadros. [margenDerecho] se lee una vez por cada mantener.
 */
@Composable
fun CapaMantener(mantenedor: MantenedorBotones, modifier: Modifier = Modifier, margenDerecho: () -> Dp = { 0.dp }) {
    val m = mantenedor.actual ?: return
    val margen = remember(m) { margenDerecho() }
    var ahora by remember(m) { mutableStateOf(mantenedor.ahora()) }
    LaunchedEffect(m) {
        while (true) {
            androidx.compose.runtime.withFrameNanos { }
            ahora = mantenedor.ahora()
            mantenedor.paso(ahora)
        }
    }
    CirculoMantener(m, m.progreso(ahora), modifier, margen)
}
