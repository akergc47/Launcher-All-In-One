package com.aio.datos

import androidx.compose.ui.graphics.Color
import com.aio.juegos.AmigoJuego
import com.aio.juegos.JuegoBiblioteca

/** Juegos de ejemplo de las ilustraciones de Juegos (mientras no hay biblioteca real, y para las capturas). */
object MuestraJuegos {
    private val ana = AmigoJuego("Ana", Color(0xFFE5484D))
    private val beto = AmigoJuego("Beto", Color(0xFF2F7BFF))
    private val caro = AmigoJuego("Caro", Color(0xFF3FCF8E))
    private val dani = AmigoJuego("Dani", Color(0xFFF5A524))

    private fun j(
        nombre: String,
        tienda: Tienda,
        color: Long,
        horas: Double = 0.0,
        app: Boolean = false,
        amigos: List<AmigoJuego> = emptyList(),
    ) = JuegoBiblioteca(
        id = nombre.lowercase().replace(Regex("[^a-z0-9]+"), "-"),
        nombre = nombre,
        tienda = tienda,
        color = Color(color),
        minutos = Math.round(horas * 60),
        esApp = app,
        amigos = amigos,
    )

    /** Las 18 portadas de JuegosBiblioteca.dc.html, en su orden. */
    val biblioteca: List<JuegoBiblioteca> = listOf(
        j("Red Dead Redemption 2", Tienda.Steam, 0xFF7A2E2E, 2.6),
        j("HELLDIVERS 2", Tienda.Steam, 0xFF2E4A7A, 315.0, amigos = listOf(ana, beto, caro)),
        j("Need for Speed Heat", Tienda.Steam, 0xFF3D2E7A, 58.0, amigos = listOf(ana)),
        j("Bodycam", Tienda.Steam, 0xFF2E6B5A, 10.0),
        j("ARC Raiders", Tienda.Steam, 0xFF7A5A2E, 2.3, amigos = listOf(ana, beto)),
        j("Assassin's Creed Unity", Tienda.Ubisoft, 0xFF4A4F5C, 12.0),
        j("Fortnite", Tienda.Epic, 0xFF2E5F7A, 6.0, amigos = listOf(ana, beto, caro, dani)),
        j("Roblox", Tienda.Xbox, 0xFF6B2E5A, 1.0),
        j("Bread and Fred", Tienda.Epic, 0xFF5A6B2E),
        j("Lossless Scaling", Tienda.Steam, 0xFF7A2E2E, app = true),
        j("Wallpaper Engine", Tienda.Steam, 0xFF2F6E3B, 3.6),
        j("Forza Horizon 5", Tienda.Xbox, 0xFF6B4F2E, 41.0, amigos = listOf(ana, beto)),
        j("The Witcher 3", Tienda.Gog, 0xFF7A2E2E, 96.0),
        j("Battlefield 2042", Tienda.Ea, 0xFF2E4A7A, 22.0, amigos = listOf(ana)),
        j("Diablo IV", Tienda.BattleNet, 0xFF3D2E7A, 30.0),
        j("Fallout 4", Tienda.Amazon, 0xFF2E6B5A, 14.0, amigos = listOf(ana)),
        j("Hades II", Tienda.Steam, 0xFF7A5A2E, 19.0),
        j("Mi emulador", Tienda.Aplicacion, 0xFF4A4F5C, app = true),
    )
}
