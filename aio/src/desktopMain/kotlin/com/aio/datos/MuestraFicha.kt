package com.aio.datos

import androidx.compose.ui.graphics.Color
import com.aio.juegos.BandaSonora
import com.aio.juegos.DatoPagina
import com.aio.juegos.DatosEditables
import com.aio.juegos.FichaDatos
import com.aio.juegos.EstadoBanda
import com.aio.juegos.OpcionArte
import com.aio.juegos.SimilarFicha
import com.aio.juegos.TipoImagen
import com.aio.juegos.motor.CapturaJuego
import com.aio.juegos.VistaArte
import com.aio.juegos.PartidaGuardada
import com.aio.juegos.PistaBanda

/** El juego de los diseños U (página), X (banda sonora) e Y (cambiar imagen), para las capturas de revisión. */
object MuestraFicha {
    private fun c(v: Long) = Color(v)

    private fun similar(nombre: String, detalle: String, motivo: String, color: Long, precio: String?, parecido: Boolean = true) =
        SimilarFicha(id = nombre.lowercase(), nombre = nombre, detalle = detalle, motivo = motivo, color = c(color), precio = precio, parecido = parecido)

    private fun opciones(vararg colores: Long, detalle: String) = VistaArte(
        colores.mapIndexed { i, x -> OpcionArte("op$i", null, if (i == 0) "Steam" else "SteamGridDB", detalle, enUso = i == 1, color = c(x)) },
    )

    val ficha = FichaDatos(
        id = null,
        nombre = "Hades II",
        tienda = Tienda.Steam,
        instalado = true,
        degradadoPortada = listOf(0f to c(0xFF6D4AFF), 0.55f to c(0xFF1B1140), 1f to c(0xFF6D4AFF)),
        degradadoInicio = listOf(0f to c(0xFF6D4AFF), 0.55f to c(0xFF9B4F7A), 1f to c(0xFF6D4AFF)),
        degradadoFondo = listOf(0f to c(0xFF9B4F7A), 0.55f to c(0xFF2A1648), 1f to c(0xFF10091F)),
        calificacion = 4,
        recuadros = listOf("Supergiant", "Steam", "PEGI 16"),
        categorias = "Acción · Roguelike",
        descripcion = "Melinoë, hija de Hécate, lucha por romper la maldición de Cronos y llegar a la cima del Olimpo. Cada intento mejora tu arsenal, tus aliados y tus bendiciones.",
        datos = listOf(
            DatoPagina("Editor", "Supergiant Games"), DatoPagina("Desarrollador", "Supergiant Games"), DatoPagina("Lanzamiento", "2025"),
            DatoPagina("Última vez", "Ayer, 22:14"), DatoPagina("Logros", "31 de 54"), DatoPagina("Tamaño", "18 GB"),
        ),
        extras = listOf(
            DatoPagina("Tiempo jugado", "2.6 h"), DatoPagina("Historia principal", "~50 h"), DatoPagina("Completarlo al 100 %", "~165 h"),
            DatoPagina("Comunidad", "Steam 92 % · Muy positivas"), DatoPagina("Amigos que lo tienen", "Carlos, Dani, Mafer y 1 más"),
        ),
        capturas = List(5) { CapturaJuego("", "") },
        editables = DatosEditables("Hades II", "Hades", "Acción · Roguelike", "2025", "D:\\SteamLibrary\\…\\Hades2.exe", ""),
        partidas = listOf(
            PartidaGuardada("Capítulo 2 · Horseshoe Overlook", "Hoy 9:14 p. m. · nube de Steam ✓"),
            PartidaGuardada("Respaldo automático", "Ayer 11:02 p. m. · AIO\\Respaldos"),
            PartidaGuardada("Antes de la misión final", "12 nov · AIO\\Respaldos"),
        ),
        arte = mapOf(
            TipoImagen.Portada to opciones(0xFF2E7BFF, 0xFF38C6A5, 0xFFFF6B5B, 0xFFF2A93B, detalle = "600×900 · Se adapta bien"),
            TipoImagen.Fondo to opciones(0xFF2E7BFF, 0xFF38C6A5, 0xFFFF6B5B, 0xFFF2A93B, detalle = "1920×620 · Se adapta bien"),
            TipoImagen.Logo to opciones(0xFF2E7BFF, 0xFF38C6A5, 0xFFFF6B5B, 0xFFF2A93B, detalle = "640×360 · Se adapta bien"),
        ),
        bandaSonora = BandaSonora(
            EstadoBanda.Lista, titulo = "Hades II (Original Soundtrack)",
            pistas = listOf(
                PistaBanda("Death and I", "3:12"), PistaBanda("Hecate's Theme", "2:48"), PistaBanda("Out of Tartarus", "4:05"), PistaBanda("Rift of Thessaly", "3:31"),
                PistaBanda("Chaos Prowls", "2:59"), PistaBanda("Olympus Rising", "3:44"), PistaBanda("The Ocean's Edge", "3:20"), PistaBanda("Moonlit Hunt", "4:12"),
            ),
            suena = 1, sonando = true,
        ),
        similares = listOf(
            similar("Red Dead Redemption", "Acción · Mundo abierto · 12 GB", "De la misma saga", 0xFF7A3D2E, "$ 899 · Steam"),
            similar("Desperados III", "Táctica por turnos · 28 GB", "En común: Western · Sigilo", 0xFF7A5A2E, "$ 159 · GOG"),
            similar("Ghost of Tsushima", "Acción · Mundo abierto · 75 GB", "En común: Mundo abierto · Sigilo", 0xFF3D2E7A, "$ 1,099 · Steam"),
            similar("The Witcher 3", "RPG · Mundo abierto · 50 GB", "En común: Mundo abierto · Acción", 0xFF2E6B5A, "$ 149 · GOG"),
            similar("Kingdom Come: Deliverance II", "RPG · Mundo abierto · 98 GB", "En común: Mundo abierto · Aventura", 0xFF7A5A2E, "$ 799 · Fanatical"),
            similar("Cyberpunk 2077", "RPG · Mundo abierto · 70 GB", "En común: Mundo abierto · Acción", 0xFF4A4F5C, "$ 499 · Fanatical"),
            similar("Days Gone", "Supervivencia · Mundo abierto · 67 GB", "En común: Mundo abierto · Aventura", 0xFF2E5F7A, "$ 599 · Humble"),
            similar("Mafia: The Old Country", "Acción · 55 GB", "En común: Shooter · Acción", 0xFF6B2E5A, "$ 899 · Steam"),
            similar("Mad Max", "Acción · Mundo abierto · 32 GB", "En común: Mundo abierto · Acción", 0xFF6B4F2E, "$ 89 · Fanatical"),
            similar("Balatro", "Cartas · 0.3 GB", "Reciente en tus fuentes", 0xFF5A6B2E, "$ 129 · Fanatical", parecido = false),
        ),
        temaSimilares = "Mundo abierto · Western · Historia larga",
        notaInicio = "Steam · la música se pausa sola",
    )
}
