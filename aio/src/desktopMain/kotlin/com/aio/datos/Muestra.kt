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
}

data class JuegoReciente(
    val nombre: String,
    val horas: String,
    val color: Color,
    val tienda: Tienda,
    val estado: String = "Instalado",
    val horasJugadas: String = horas,
    val faltan: String? = null,
    val estrellas: Int = 4,
)

data class SeguirViendo(val titulo: String, val episodio: String, val falta: String, val progreso: Float, val color: Color)
data class UltimaCancion(val titulo: String, val artista: String, val posicion: String, val color: Color)

/** Lo que muestra el Inicio. Mientras no hay datos reales (primer arranque) se usan los de las ilustraciones. */
data class DatosInicio(
    val recientes: List<JuegoReciente>,
    val totalBiblioteca: Int,
    val seguirViendo: SeguirViendo?,
    val ultimaCancion: UltimaCancion?,
)

/** Datos de ejemplo de las ilustraciones (portadas, horas y nombres de muestra). */
object Muestra {
    val inicio = DatosInicio(
        recientes = listOf(
            JuegoReciente("Red Dead Redemption 2", "2.6 h", Color(0xFF7A2E2E), Tienda.Steam, horasJugadas = "2.6 h jugadas", faltan = "Te faltan ~48 h para la historia", estrellas = 4),
            JuegoReciente("HELLDIVERS 2", "315 h", Color(0xFF2E4A7A), Tienda.Steam),
            JuegoReciente("Need for Speed Heat", "58 h", Color(0xFF3D2E7A), Tienda.Steam),
            JuegoReciente("Bodycam", "10 h", Color(0xFF2E6B5A), Tienda.Steam),
            JuegoReciente("ARC Raiders", "2.3 h", Color(0xFF7A5A2E), Tienda.Steam),
            JuegoReciente("Assassin's Creed Unity", "12 h", Color(0xFF4A4F5C), Tienda.Ubisoft),
            JuegoReciente("Fortnite", "6 h", Color(0xFF2E5F7A), Tienda.Epic),
            JuegoReciente("Roblox", "1 h", Color(0xFF6B2E5A), Tienda.Xbox),
        ),
        totalBiblioteca = 124,
        seguirViendo = SeguirViendo("The Last of Us", "T1 E3", "faltan 24 min", 0.6f, Color(0xFF2E4A3A)),
        ultimaCancion = UltimaCancion("Luces de neón", "Los Satélites", "1:42 de 3:58", Color(0xFF3D2E7A)),
    )
}
