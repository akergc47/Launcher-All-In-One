package com.aio.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import kotlin.math.floor
import kotlin.math.roundToInt

/** Inter (texto) y Space Grotesk (títulos «.h»), incluidas en la app. Licencia OFL en resources/aio/fuentes. */
object AioLetras {
    val Inter: FontFamily = FontFamily(
        Font("aio/fuentes/Inter-Light.ttf", FontWeight.Light),
        Font("aio/fuentes/Inter-Regular.ttf", FontWeight.Normal),
        Font("aio/fuentes/Inter-Medium.ttf", FontWeight.Medium),
        Font("aio/fuentes/Inter-SemiBold.ttf", FontWeight.SemiBold),
        Font("aio/fuentes/Inter-Bold.ttf", FontWeight.Bold),
        Font("aio/fuentes/Inter-ExtraBold.ttf", FontWeight.ExtraBold),
    )
    val SpaceGrotesk: FontFamily = FontFamily(
        Font("aio/fuentes/SpaceGrotesk-Regular.ttf", FontWeight.Normal),
        Font("aio/fuentes/SpaceGrotesk-Medium.ttf", FontWeight.Medium),
        Font("aio/fuentes/SpaceGrotesk-Bold.ttf", FontWeight.Bold),
    )
}


/**
 * Interlineado como lo calcula el navegador de las ilustraciones: con «normal» es el ascendente más el descendente
 * de la fuente, cada uno redondeado (Inter 1984/494 de 2048; Space Grotesk 984/292 de 1000); con un valor, el
 * espacio sobrante se reparte mitad arriba y mitad abajo y no se recorta en la primera ni en la última línea.
 */
private val InterlineadoCss = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

/** Ascendente y descendente de la monoespaciada del sistema (la que usa FontFamily.Monospace en esta PC). */
private val metricasMono: Pair<Float, Float> by lazy {
    runCatching {
        val fm = org.jetbrains.skia.FontMgr.default
        val nombres = listOf("Consolas", "DejaVu Sans Mono", "Liberation Mono", "Noto Sans Mono", "Menlo", "Courier New", "monospace")
        val tf = nombres.firstNotNullOfOrNull { n -> fm.matchFamilyStyle(n, org.jetbrains.skia.FontStyle.NORMAL)?.takeIf { it.familyName.equals(n, true) || n == "monospace" } }
        val m = org.jetbrains.skia.Font(tf, 1f).metrics
        -m.ascent to m.descent
    }.getOrDefault(0.928f to 0.236f)
}

/** Ascendente y descendente (proporción del tamaño) de la fuente. */
private fun metricas(familia: FontFamily?): Pair<Float, Float> = when (familia) {
    AioLetras.SpaceGrotesk -> 0.984f to 0.292f
    FontFamily.Monospace -> metricasMono
    else -> (1984f / 2048f) to (494f / 2048f)
}

fun interlineadoNormal(tamano: TextUnit, familia: FontFamily): TextUnit {
    val (asc, desc) = metricas(familia)
    return ((tamano.value * asc).roundToInt() + (tamano.value * desc).roundToInt()).sp
}

/**
 * Dónde pone el navegador la línea base dentro de cada línea (en px desde arriba de la línea): el ascendente
 * redondeado más la mitad del interlineado sobrante redondeada hacia abajo. Ej.: Inter 13 px con 15.6 de
 * interlineado → 13 + floor((15.6 − 16) / 2) = 12.
 */
fun lineaBaseCss(tamanoPx: Float, familia: FontFamily?, interlineadoPx: Float): Float {
    val (asc, desc) = metricas(familia)
    val a = (tamanoPx * asc).roundToInt()
    val d = (tamanoPx * desc).roundToInt()
    return a + floor((interlineadoPx - a - d) / 2f)
}

fun texto(
    tamano: TextUnit = 14.sp,
    peso: FontWeight = FontWeight.Normal,
    color: Color = AioColores.Texto,
    espaciado: TextUnit = TextUnit.Unspecified,
    familia: FontFamily = AioLetras.Inter,
    interlineado: TextUnit = TextUnit.Unspecified,
): TextStyle = TextStyle(
    fontFamily = familia,
    fontSize = tamano,
    fontWeight = peso,
    color = color,
    letterSpacing = espaciado,
    lineHeight = if (interlineado.isSpecified) interlineado else interlineadoNormal(tamano, familia),
    lineHeightStyle = InterlineadoCss,
)

/** Título «.h» (Space Grotesk). */
fun titulo(tamano: TextUnit, peso: FontWeight = FontWeight.Bold, espaciado: TextUnit = TextUnit.Unspecified, color: Color = AioColores.Texto) =
    texto(tamano = tamano, peso = peso, color = color, espaciado = espaciado, familia = AioLetras.SpaceGrotesk)

/** Estilo base de «.r»: Inter 14 px, color #F2F4F8. */
// Va después de texto(): las propiedades de arriba ya deben existir.
val EstiloBase = texto()

val LocalEstiloTexto = staticCompositionLocalOf { EstiloBase }

@Composable
fun ConEstiloBase(contenido: @Composable () -> Unit) {
    CompositionLocalProvider(LocalEstiloTexto provides EstiloBase, content = contenido)
}
