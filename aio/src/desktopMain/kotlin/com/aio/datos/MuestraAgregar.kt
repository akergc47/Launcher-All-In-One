package com.aio.datos

import androidx.compose.ui.graphics.Color
import com.aio.juegos.DatosAgregar
import com.aio.juegos.EstadoPrograma
import com.aio.juegos.OpcionImagen
import com.aio.juegos.ProgramaAgregar

/** Los datos de la ilustración JuegosAgregarEditar.dc.html. */
object MuestraAgregar {
    private fun opcion(n: Int, insignia: String, fondoInsignia: Long, detalle: String, color: Long) =
        OpcionImagen("op$n", insignia, Color(fondoInsignia), detalle, Color(color))

    val datos = DatosAgregar(
        programas = listOf(
            ProgramaAgregar("D:\\Juegos\\Emuladores\\emu.exe", "Mi emulador", "emu.exe", "--fullscreen", estado = EstadoPrograma.Lista),
            ProgramaAgregar("D:\\Juegos\\Emuladores\\RetroArch\\retroarch.exe", "RetroArch", "retroarch.exe", estado = EstadoPrograma.Pendiente),
            ProgramaAgregar("D:\\Juegos\\Emuladores\\setup.exe", "Setup", "setup.exe", marcado = false, noEsJuego = true),
        ),
        carpeta = "D:\\Juegos\\Emuladores",
        enCola = "Mi emulador · 1 de 2 en cola",
        opciones = listOf(
            opcion(1, "Auto", 0xFF475569, "600×900 · Se adapta bien", 0xFF2E4A7A),
            opcion(2, "SGDB", 0xFF1B2838, "600×900 · Se adapta bien", 0xFF3D2E7A),
            opcion(3, "GIF", 0xFF2A2A2A, "GIF · Recortado a 2:3 automáticamente", 0xFF7A2E2E),
            opcion(4, "HD", 0xFF2E6B5A, "1200×1800 · Se adapta bien", 0xFF2E6B5A),
        ) + (5..12).map { opcion(it, "SGDB", 0xFF1B2838, "600×900 · Se adapta bien", 0xFF4A4F5C) },
        cache = "48 MB de 200 MB",
    )
}
