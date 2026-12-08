package com.aio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.layout
import kotlin.math.max

/**
 * Fondo, borde y radio como una caja de CSS con box-sizing: border-box: el borde va dentro del tamaño y lo que
 * venga después en el Modifier (el relleno) empieza dentro del borde.
 */
fun Modifier.cajaCss(
    fondo: Color = Color.Transparent,
    radio: Dp = 0.dp,
    borde: Dp = 0.dp,
    colorBorde: Color = Color.Transparent,
    forma: Shape = RoundedCornerShape(radio),
): Modifier {
    var m = this.clip(forma)
    if (fondo != Color.Transparent) m = m.background(fondo)
    if (borde > 0.dp) m = m.border(borde, colorBorde, forma).padding(borde)
    return m
}

/** «.card»: fondo #141821, borde de 1 #232A39, radio 16. */
@Composable
fun Modifier.tarjeta(radio: Dp = 16.dp, fondo: Color = AioColores.Tarjeta): Modifier =
    medida("caja", "card").cajaCss(fondo = fondo, radio = radio, borde = 1.dp, colorBorde = AioColores.BordeTarjeta)

/** Barra de progreso: riel de [alto] con radio [alto]/2 y el avance con el color principal. */
@Composable
fun BarraProgreso(
    progreso: Float,
    modifier: Modifier = Modifier,
    alto: Dp = 4.dp,
    radio: Dp = alto / 2,
    riel: Color = AioColores.Circulo,
    color: Color = LocalAioTema.current.acento,
) {
    Box(modifier.fillMaxWidth().height(alto).clip(RoundedCornerShape(radio)).background(riel)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(progreso.coerceIn(0f, 1f)).clip(RoundedCornerShape(radio)).background(color))
    }
}

/**
 * Último mosaico de una fila de portadas («button.cov»): fondo #141821, borde punteado de 1.5 #3A4357,
 * ícono de biblioteca, título en negritas y detalle apagado, centrados. Lleva el text-shadow de «.cov».
 */
@Composable
fun MosaicoBiblioteca(
    titulo: String,
    detalle: String,
    modifier: Modifier = Modifier,
    ancho: Dp = 132.dp,
    alto: Dp = 186.dp,
    separacion: Dp = 10.dp,
    tamanoIcono: Dp = 30.dp,
) {
    CompositionLocalProvider(LocalSombraTexto provides sombraTextoCss(Color.Black.copy(alpha = 0.6f), 0f, 1f, 3f)) {
        ColumnaCss(
            modifier.medida("caja", "cov").size(ancho, alto).clip(RoundedCornerShape(12.dp)).background(AioColores.Tarjeta)
                .bordePunteadoCss(1.5.dp, AioColores.BordeTenue, 12.dp)
                .padding(10.dp),
            separacion = separacion,
            alinear = AlinearCss.Centro,
            justificar = Justificar.Centro,
        ) {
            AioIcono(AioIconos.Biblioteca, AioColores.Texto, tamanoIcono)
            Texto(titulo, texto(14.sp, FontWeight.Bold), sinCorte = true)
            Texto(detalle, texto(12.sp, color = AioColores.Apagado), sinCorte = true)
        }
    }
}

/** Punto de color (en línea, descargando…). */
@Composable
fun Punto(color: Color, tamano: Dp = 8.dp, modifier: Modifier = Modifier) {
    Box(modifier.size(tamano).clip(RoundedCornerShape(50)).background(color))
}

/** border-top de CSS: una línea de [grosor] arriba, dentro de la caja; lo que sigue empieza debajo de ella. */
fun Modifier.bordeArribaCss(grosor: Dp, color: Color): Modifier =
    this.drawBehind { drawRect(color, size = androidx.compose.ui.geometry.Size(size.width, grosor.toPx())) }.padding(top = grosor)

/** Miniatura de video (120×68, radio 10) con la barra de avance de 4 abajo (fondo negro al 45 %). */
@Composable
fun MiniaturaVideo(
    color: Color,
    progreso: Float,
    modifier: Modifier = Modifier,
    ancho: Dp = 120.dp,
    alto: Dp = 68.dp,
    colorAvance: Color = LocalAioTema.current.acento,
) {
    val acento = colorAvance
    Box(modifier.size(ancho, alto).clip(RoundedCornerShape(10.dp)).background(color)) {
        Box(Modifier.align(androidx.compose.ui.Alignment.BottomStart).fillMaxWidth().height(4.dp).background(Color.Black.copy(alpha = 0.45f))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(progreso).background(acento))
        }
    }
}

/**
 * «.av»: círculo con una letra (9 px ExtraBold, blanca). Con [borde] lleva un aro de 2 del color dado; con
 * [encimar] se corre 7 a la izquierda (margin-left:-7px) para encimarse con el anterior.
 */
@Composable
fun Avatar(
    letra: String,
    color: Color,
    modifier: Modifier = Modifier,
    tamano: Dp = 20.dp,
    borde: Color? = AioColores.Fondo,
    encimar: Boolean = true,
    /** En las ilustraciones que usan <i class="av"> la letra sale inclinada (cursiva hecha por el navegador). */
    cursiva: Boolean = false,
    /** Dentro de una portada («.cov», line-height 1.2) la letra va con interlineado de 10.8. */
    enPortada: Boolean = false,
) {
    CajaCss(
        modifier
            .let { if (encimar) it.margenIzquierdoCss((-7).dp) else it }
            .size(tamano)
            .cajaCss(fondo = color, radio = tamano / 2, borde = if (borde != null) 2.dp else 0.dp, colorBorde = borde ?: Color.Transparent),
        alineacion = androidx.compose.ui.Alignment.Center,
    ) {
        val estilo = texto(9.sp, FontWeight.ExtraBold, Color.White, interlineado = if (enPortada) 10.8.sp else androidx.compose.ui.unit.TextUnit.Unspecified)
        Texto(letra, if (cursiva) estilo.copy(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic) else estilo, sinCorte = true)
    }
}

/** margin-left (también negativo): corre el elemento y le quita (o le da) ese espacio en la fila. */
fun Modifier.margenIzquierdoCss(margen: Dp): Modifier = this.layout { m, c ->
    val d = margen.roundToPx()
    val p = m.measure(c)
    layout(max(0, p.width + d), p.height) { p.place(d, 0) }
}
