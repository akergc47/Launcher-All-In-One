package com.aio.datos

import androidx.compose.ui.graphics.Color
import com.aio.ui.AioColores

/** Tienda de un juego y su insignia. */
enum class Tienda(val insignia: String, val color: Color, val nombre: String) {
    Steam("ST", AioColores.Steam, "Steam"),
    Ubisoft("UBI", AioColores.Ubisoft, "Ubisoft"),
    Epic("EP", AioColores.Epic, "Epic"),
    Xbox("XB", AioColores.Xbox, "Xbox"),
    Gog("GOG", AioColores.Gog, "GOG"),
    Ea("EA", AioColores.Ea, "EA"),
    BattleNet("BN", AioColores.BattleNet, "Battle.net"),
    Amazon("AMZ", AioColores.Amazon, "Amazon"),
    Aplicacion("APP", AioColores.Aplicacion, "Agregado a mano"),
}

data class SeguirViendo(
    val titulo: String,
    val episodio: String,
    val falta: String,
    val progreso: Float,
    val color: Color,
    val capitulo: String? = null,
)

data class UltimaCancion(
    val titulo: String,
    val artista: String,
    val posicion: String,
    val color: Color,
    /** Avance de la canción (0–1). */
    val progreso: Float = 0f,
    /** Está sonando (el botón de la tarjeta pausa); si no, la sigue. */
    val sonando: Boolean = false,
)

/** Lo que muestra el Inicio junto a los juegos. Mientras no hay datos reales se usan los de las ilustraciones. */
data class DatosInicio(
    val seguirViendo: SeguirViendo?,
    val ultimaCancion: UltimaCancion?,
)

/** Datos de ejemplo de las ilustraciones (portadas, horas y nombres de muestra). */
object Muestra {
    val inicio = DatosInicio(
        seguirViendo = SeguirViendo("The Last of Us", "T1 E3", "faltan 24 min", 0.6f, Color(0xFF2E4A3A), capitulo = "El camino"),
        ultimaCancion = UltimaCancion("Luces de neón", "Los Satélites", "1:42 de 3:58", Color(0xFF3D2E7A), progreso = 0.42f),
    )
}
