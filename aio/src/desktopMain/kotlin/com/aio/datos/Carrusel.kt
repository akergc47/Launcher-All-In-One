package com.aio.datos

import androidx.compose.ui.graphics.Color

/** Un juego del Inicio Carrusel: portada, tienda y amigos que lo juegan (letras de su avatar). */
data class JuegoCarrusel(
    val nombre: String,
    val color: Color,
    val tienda: Tienda,
    val amigos: List<Pair<String, Color>> = emptyList(),
    val generos: String = "",
    val modos: String = "",
    /** Archivo o dirección de la portada (si no, se ve [color]). */
    val portada: String? = null,
    /** Id del juego en la biblioteca (null en los datos de ejemplo). */
    val id: String? = null,
    /** Lo marcaste como favorito (el corazón de los botones se ve lleno). */
    val favorito: Boolean = false,
    /** Su imagen a lo ancho (el fondo y las tarjetas del tema Brasa). */
    val fondo: String? = null,
    /** Cuándo se jugó por última vez (ms) y lo que ocupa. */
    val ultimaVez: Long? = null,
    val tamanoBytes: Long? = null,
    val instalado: Boolean = true,
    /** Está oculto del Inicio: solo se ve con el filtro «Ocultos», con su etiqueta. */
    val oculto: Boolean = false,
    /** Su logo con fondo transparente, si hay (el Inicio Galería lo pone sobre el fondo). */
    val logo: String? = null,
)

/** Cómo se ve lo elegido en un grupo de filtros: con el color principal, con ✓ o solo resaltado. */
enum class EstiloFiltro { Acento, Palomita, Resaltado }

/** Un grupo de filtros del panel del Carrusel. */
data class GrupoFiltro(val titulo: String, val opciones: List<String>, val elegidos: Set<String>, val estilo: EstiloFiltro = EstiloFiltro.Palomita)

private val Rojo = Color(0xFFE5484D)
private val Azul = Color(0xFF2F7BFF)
private val Naranja = Color(0xFFF5A524)
private val Verde = Color(0xFF3FCF8E)

object MuestraCarrusel {
    val juegos = listOf(
        JuegoCarrusel("Stardew Valley", Color(0xFF3D5A3D), Tienda.Steam),
        JuegoCarrusel("HELLDIVERS 2", Color(0xFF7A2E2E), Tienda.Steam, listOf("MA" to Rojo)),
        JuegoCarrusel("Red Dead Redemption 2", Color(0xFF2E4A7A), Tienda.Steam, listOf("LU" to Azul, "JR" to Naranja)),
        JuegoCarrusel("Bodycam", Color(0xFF3D2E7A), Tienda.Steam),
        JuegoCarrusel("Sea of Thieves", Color(0xFF2E5F7A), Tienda.Xbox, listOf("AN" to Verde, "MA" to Rojo)),
        JuegoCarrusel("Hades II", Color(0xFF7A5A2E), Tienda.Steam),
        JuegoCarrusel(
            "Forza Horizon 5", Color(0xFF2E6B5A), Tienda.Xbox, listOf("LU" to Azul, "JR" to Naranja, "AN" to Verde),
            generos = "Carreras · Mundo abierto", modos = "Un jugador · Multijugador en línea",
        ),
        JuegoCarrusel("The Witcher 3", Color(0xFF4A4F5C), Tienda.Gog, listOf("MA" to Rojo)),
        JuegoCarrusel("Fortnite", Color(0xFF2E5F7A), Tienda.Epic),
        JuegoCarrusel("Dead Space", Color(0xFF5A2E2E), Tienda.Ea, listOf("AN" to Verde)),
        JuegoCarrusel("Hollow Knight", Color(0xFF2A2F4A), Tienda.Steam),
        JuegoCarrusel("Cyberpunk 2077", Color(0xFF3A2A5A), Tienda.Gog),
        JuegoCarrusel("Resident Evil Village", Color(0xFF2E4A3A), Tienda.Steam),
    )
    const val enfocado = 6

    val filtros = listOf(
        GrupoFiltro("Mostrar", listOf("Todos", "Instalados", "Favoritos"), setOf("Todos"), EstiloFiltro.Acento),
        GrupoFiltro("Tienda o plataforma", listOf("Xbox", "Steam", "Epic", "EA", "GOG"), setOf("Xbox", "Steam")),
        GrupoFiltro("Género", listOf("Carreras", "Terror", "Acción", "RPG"), setOf("Carreras")),
        GrupoFiltro("Saga", listOf("Forza", "The Witcher", "Red Dead"), emptySet()),
        GrupoFiltro("Horas jugadas", listOf("Menos de 10 h", "10 a 50 h", "Más de 50 h"), emptySet()),
        GrupoFiltro("Ordenar por", listOf("A–Z", "Z–A", "Más jugados", "Recientes"), setOf("A–Z"), EstiloFiltro.Resaltado),
    )
}
