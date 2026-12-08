package com.aio.datos

import androidx.compose.ui.graphics.Color
import com.aio.juegos.AmigoFicha
import com.aio.juegos.BandaSonora
import com.aio.juegos.DatoFicha
import com.aio.juegos.DatosEditables
import com.aio.juegos.DuracionFicha
import com.aio.juegos.FichaDatos
import com.aio.juegos.JuegoBiblioteca
import com.aio.juegos.OpcionPortada
import com.aio.juegos.PartidaGuardada
import com.aio.juegos.PistaBanda
import com.aio.juegos.AmigoJuego
import com.aio.ui.AioColores

/** La página de juego de la ilustración (JuegosFicha.dc.html), para las capturas de revisión. */
object MuestraFicha {
    private fun c(v: Long) = Color(v)
    private val ana = AmigoJuego("Ana", c(0xFFE5484D))
    private val beto = AmigoJuego("Beto", c(0xFF2F7BFF))
    private val caro = AmigoJuego("Caro", c(0xFF3FCF8E))

    private fun similar(nombre: String, tienda: Tienda, color: Long, amigos: List<AmigoJuego> = emptyList()) =
        JuegoBiblioteca(id = nombre, nombre = nombre, tienda = tienda, color = c(color), amigos = amigos)

    val ficha = FichaDatos(
        id = null,
        nombre = "Red Dead Redemption 2",
        tienda = Tienda.Steam,
        ubicacion = "Instalado en D:\\SteamLibrary",
        instalado = true,
        degradadoPortada = listOf(0f to c(0xFF7A2E2E), 0.55f to c(0xFF2E6B5A), 1f to c(0xFF7A2E2E)),
        degradadoInicio = listOf(0f to c(0xFF7A2E2E), 0.55f to c(0xFF7A5A2E), 1f to c(0xFF7A2E2E)),
        degradadoBanda = listOf(0f to c(0xFF5A1A1A), 0.5f to c(0xFF3A2414), 1f to c(0xFF5A1A1A)),
        degradadoFondo = listOf(0f to c(0xFF7A2E2E), 0.55f to c(0xFF2E6B5A), 1f to c(0xFF2E4A7A)),
        recuadroLogo = true,
        etiquetaFondo = "Fondo: portada animada · Steam · 1.4 MB",
        musicaSonando = true,
        calificacion = 4,
        datos = listOf(
            DatoFicha("Tiempo jugado", "2.6 h", "tomado de Steam"),
            DatoFicha("Última vez", "Hace 3 días", "sesión de 48 min"),
            DatoFicha("Logros", "4 / 51", "8 %"),
            DatoFicha("Tamaño", "121 GB", "en D:"),
            DatoFicha("Comunidad", "Steam 92 %", "Muy positivas"),
        ),
        amigos = listOf(
            AmigoFicha("Carlos", c(0xFFE5484D), Tienda.Steam, "Jugando ahora", AioColores.Verde),
            AmigoFicha("Dani", c(0xFF2F7BFF), Tienda.Steam, "84 h jugadas"),
            AmigoFicha("Mafer", c(0xFF3FCF8E), Tienda.Epic, "En línea · lo jugó ayer"),
            AmigoFicha("Luis", c(0xFFF5A524), Tienda.Ea, "Lo tiene · 12 h"),
        ),
        duracion = DuracionFicha(tuyas = 2.6, historia = 50.4, extras = 80.0, completo = 165.0),
        editables = DatosEditables("Red Dead Redemption 2", "Red Dead", "Acción · Mundo abierto", "2019", "D:\\SteamLibrary\\…\\RDR2.exe", ""),
        partidas = listOf(
            PartidaGuardada("Capítulo 2 · Horseshoe Overlook", "Hoy 9:14 p. m. · nube de Steam ✓"),
            PartidaGuardada("Respaldo automático", "Ayer 11:02 p. m. · AIO\\Respaldos"),
            PartidaGuardada("Antes de la misión final", "12 nov · AIO\\Respaldos"),
        ),
        opcionesPortada = listOf(
            OpcionPortada("Animada ✓", c(0xFF7A2E2E), listOf(0f to c(0xFF7A2E2E), 0.55f to c(0xFF2E6B5A), 1f to c(0xFF7A2E2E)), elegida = true),
            OpcionPortada("Animada", c(0xFF2E4A7A), listOf(0f to c(0xFF2E4A7A), 0.55f to c(0xFF7A5A2E), 1f to c(0xFF2E4A7A))),
            OpcionPortada("Clásica", c(0xFF3D2E7A)),
            OpcionPortada("Arte 2", c(0xFF2E6B5A)),
            OpcionPortada("Arte 3", c(0xFF7A5A2E)),
        ),
        formatosPortada = listOf("Vertical ✓", "Horizontal ✓", "Cuadrada ✓", "Fondo grande ✓", "Logo ✓", "Ícono ✓"),
        bandaSonora = BandaSonora(
            detalle = "Encontrada en YouTube Music · 24 pistas · sigue sonando aunque vuelvas al juego",
            pistas = listOf(
                PistaBanda("Pista 1 · Tema principal", "3:41"),
                PistaBanda("Pista 2 · Cabalgata", "4:05"),
                PistaBanda("Pista 3 · Campamento", "2:58"),
                PistaBanda("Pista 4 · Persecución", "3:22"),
                PistaBanda("Pista 5 · Atardecer", "5:10"),
            ),
            degradado = listOf(0f to c(0xFF7A2E2E), 0.55f to c(0xFF7A5A2E), 1f to c(0xFF7A2E2E)),
        ),
        similares = listOf(
            similar("Ghost of Tsushima", Tienda.Steam, 0xFF3D2E7A, listOf(ana, beto)),
            similar("The Witcher 3", Tienda.Gog, 0xFF2E6B5A, listOf(ana)),
            similar("Kingdom Come II", Tienda.Steam, 0xFF7A5A2E),
            similar("Cyberpunk 2077", Tienda.Gog, 0xFF4A4F5C, listOf(ana, beto, caro)),
            similar("Days Gone", Tienda.Steam, 0xFF2E5F7A),
            similar("Mafia: The Old Country", Tienda.Steam, 0xFF6B2E5A),
        ),
        temaSimilares = "Mundo abierto · Western · Historia larga",
        carpeta = "D:\\SteamLibrary\\steamapps\\common\\Red Dead Redemption 2 · RDR2.exe",
        notaInicio = "Steam · la música se pausa sola · Vista + Menú abre el menú rápido",
    )
}
