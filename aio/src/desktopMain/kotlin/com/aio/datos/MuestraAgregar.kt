package com.aio.datos

import androidx.compose.ui.graphics.Color
import com.aio.juegos.DatosAgregar
import com.aio.juegos.OpcionArte
import com.aio.juegos.ProgramaAgregar
import com.aio.juegos.VistaArte

/** «Agregar juegos» con un juego elegido y sus portadas. */
object MuestraAgregar {
    private val colores = listOf(0xFF2E4A7A, 0xFF3D2E7A, 0xFF7A2E2E, 0xFF2E6B5A, 0xFF7A5A2E, 0xFF4A4F5C, 0xFF2E6B7A, 0xFF6B2E5A, 0xFF4A6B2E, 0xFF5C3D2E)

    val datos = DatosAgregar(
        programas = listOf(
            ProgramaAgregar("D:\\Juegos\\Emuladores\\emu.exe", "Mi emulador", "emu.exe", "--fullscreen"),
            ProgramaAgregar("D:\\Juegos\\Emuladores\\RetroArch\\retroarch.exe", "RetroArch", "retroarch.exe"),
            ProgramaAgregar("D:\\Juegos\\Emuladores\\setup.exe", "Setup", "setup.exe", marcado = false, noEsJuego = true),
        ),
        carpeta = "D:\\Juegos\\Emuladores",
        arte = VistaArte(colores.mapIndexed { i, c -> OpcionArte("op$i", null, listOf("Steam", "GOG", "Epic", "Xbox", "SteamGridDB")[i % 5], "600×900 · Se adapta bien", enUso = i == 0, color = Color(c)) }),
    )
}
