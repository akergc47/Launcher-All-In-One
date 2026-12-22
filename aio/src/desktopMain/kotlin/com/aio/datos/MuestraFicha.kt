package com.aio.datos

import androidx.compose.ui.graphics.Color
import com.aio.juegos.AmigoFicha
import com.aio.juegos.BandaSonora
import com.aio.juegos.DatoFicha
import com.aio.juegos.DatosEditables
import com.aio.juegos.DuracionFicha
import com.aio.juegos.FichaDatos
import com.aio.juegos.EstadoBanda
import com.aio.juegos.OpcionArte
import com.aio.juegos.SimilarFicha
import com.aio.juegos.TipoImagen
import com.aio.juegos.VistaArte
import com.aio.juegos.PartidaGuardada
import com.aio.juegos.PistaBanda
import com.aio.ui.AioColores

/** La página de juego de la ilustración (JuegosFicha.dc.html), para las capturas de revisión. */
object MuestraFicha {
    private fun c(v: Long) = Color(v)

    private fun similar(nombre: String, detalle: String, motivo: String, color: Long, precio: String?, parecido: Boolean = true) =
        SimilarFicha(id = nombre.lowercase(), nombre = nombre, detalle = detalle, motivo = motivo, color = c(color), precio = precio, parecido = parecido)

    private fun opciones(vararg colores: Long, detalle: String) = VistaArte(
        colores.mapIndexed { i, x -> OpcionArte("op$i", null, if (i == 0) "Steam" else "SteamGridDB", detalle, enUso = i == 0, color = c(x)) },
    )

    val ficha = FichaDatos(
        id = null,
        nombre = "Red Dead Redemption 2",
        tienda = Tienda.Steam,
        ubicacion = "Instalado en D:\\SteamLibrary",
        instalado = true,
        degradadoPortada = listOf(0f to c(0xFF7A2E2E), 0.55f to c(0xFF2E6B5A), 1f to c(0xFF7A2E2E)),
        degradadoInicio = listOf(0f to c(0xFF7A2E2E), 0.55f to c(0xFF7A5A2E), 1f to c(0xFF7A2E2E)),
        degradadoFondo = listOf(0f to c(0xFF7A2E2E), 0.55f to c(0xFF2E6B5A), 1f to c(0xFF2E4A7A)),
        etiquetaFondo = "Fondo: imagen del juego · Steam",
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
        arte = mapOf(
            TipoImagen.Portada to opciones(0xFF7A2E2E, 0xFF2E4A7A, 0xFF3D2E7A, 0xFF2E6B5A, detalle = "600×900 · Se adapta bien"),
            TipoImagen.Fondo to opciones(0xFF7A2E2E, 0xFF2E4A7A, 0xFF3D2E7A, 0xFF2E6B5A, detalle = "1920×620 · Se adapta bien"),
            TipoImagen.Logo to opciones(0xFF7A2E2E, 0xFF2E4A7A, 0xFF3D2E7A, 0xFF2E6B5A, detalle = "640×360 · Se adapta bien"),
        ),
        bandaSonora = BandaSonora(
            EstadoBanda.Lista, titulo = "Red Dead Redemption 2 (Original Score)", detalle = "Compositor de ejemplo · 5 canciones · 19 min",
            pistas = listOf(
                PistaBanda("Tema principal", "3:41"), PistaBanda("Cabalgata", "4:05"), PistaBanda("Campamento", "2:58"),
                PistaBanda("Persecución", "3:22"), PistaBanda("Atardecer", "5:10"),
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
        carpeta = "D:\\SteamLibrary\\steamapps\\common\\Red Dead Redemption 2 · RDR2.exe",
        notaInicio = "Steam · la música se pausa sola",
    )
}
