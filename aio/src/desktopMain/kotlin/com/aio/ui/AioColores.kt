package com.aio.ui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Colores de las ilustraciones (diseno/tokens.json y diseno/estilos-base.css). */
object AioColores {
    /** «Fondo» del primer inicio y de Apariencia: Oscuro (gris muy oscuro) o Negro puro (para pantallas OLED). */
    var negroPuro by mutableStateOf(false)
    val FondoOscuro = Color(0xFF0B0D12)
    val Fondo: Color get() = if (negroPuro) Color.Black else FondoOscuro
    val FondoVentana = Color(0xFF07090D)
    val Texto = Color(0xFFF2F4F8)
    val TextoSecundario = Color(0xFFC9D0DD)
    val TextoVidrio = Color(0xFFE6E9F0)
    val Apagado = Color(0xFF9AA3B5)
    val Tarjeta = Color(0xFF141821)
    val BordeTarjeta = Color(0xFF232A39)
    val Boton = Color(0xFF1C2130)
    val Separador = Color(0xFF1F2533)
    val Circulo = Color(0xFF2A3142)
    val BordeTenue = Color(0xFF3A4357)
    val EstrellaVacia = Color(0xFF5B6478)
    val Verde = Color(0xFF3FCF8E)
    val Amarillo = Color(0xFFF5C518)
    val Rojo = Color(0xFFE5484D)
    val Naranja = Color(0xFFF5A524)
    /** El de lo que hay que mirar: la serie que se estrena, las guías y las novedades. */
    val NaranjaVivo = Color(0xFFFF9A3D)
    val NaranjaClaro = Color(0xFFFFE2BD)

    /** Colores principales que se pueden elegir (Apariencia y primer inicio). */
    val Acentos = listOf(Color(0xFF7C5CFF), Color(0xFF2F7BFF), Color(0xFFE5484D), Color(0xFFF5A524))
    val AcentoDeFabrica = Color(0xFF7C5CFF)

    /** Colores de las insignias de tienda. */
    val Steam = Color(0xFF1B2838)
    val Ubisoft = Color(0xFF1E5BD8)
    val Epic = Color(0xFF2A2A2A)
    val Xbox = Color(0xFF107C10)
    val Gog = Color(0xFF5C2D91)
    val Ea = Color(0xFFD93A3A)
    val BattleNet = Color(0xFF0E86D4)
    val Amazon = Color(0xFFE07A00)
    /** Juegos agregados a mano (APP). */
    val Aplicacion = Color(0xFF475569)
}

@Immutable
data class AioTema(
    val acento: Color = AioColores.AcentoDeFabrica,
)

val LocalAioTema = staticCompositionLocalOf { AioTema() }
