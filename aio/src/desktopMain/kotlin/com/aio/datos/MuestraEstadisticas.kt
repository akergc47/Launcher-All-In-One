package com.aio.datos

import com.aio.juegos.BarraSemana
import com.aio.juegos.CifraStats
import com.aio.juegos.DatosEstadisticas
import com.aio.juegos.FilaEstrellas
import com.aio.juegos.FilaStats
import com.aio.juegos.ParteEspacio

/** Los datos de la ilustración JuegosEstadisticas.dc.html. */
object MuestraEstadisticas {
    val datos = DatosEstadisticas(
        cifras = listOf(
            CifraStats("Tiempo total", "1 248 h", "de Steam, Xbox, Epic y AIO"),
            CifraStats("Juegos", "124", "37 instalados"),
            CifraStats("Terminados", "18", "15 %"),
            CifraStats("Para terminar los que juegas", "~75 h", "4 juegos activos"),
            CifraStats("Espacio usado", "1.4 TB", "D: y E:"),
        ),
        semanas = listOf(48, 72, 32, 96, 120, 64, 88, 144, 112, 56, 80, 128).mapIndexed { i, px -> BarraSemana("S${i + 1}", px / 144f) },
        masJugados = listOf(
            FilaStats("HELLDIVERS 2", "315 h", 1f),
            FilaStats("The Witcher 3", "96 h", .30f),
            FilaStats("Need for Speed Heat", "58 h", .18f),
            FilaStats("Forza Horizon 5", "41 h", .13f),
            FilaStats("Diablo IV", "30 h", .10f),
        ),
        falta = listOf(
            FilaStats("Red Dead Redemption 2", "faltan ~48 h", .05f),
            FilaStats("ARC Raiders", "faltan ~22 h", .09f),
            FilaStats("Hades II", "faltan ~3 h", .86f),
            FilaStats("Bodycam", "faltan ~2 h", .83f),
        ),
        comunidad = listOf(
            FilaStats("Hades II", "Steam 98 %", .98f),
            FilaStats("The Witcher 3", "GOG 4.8 ★", .96f),
            FilaStats("HELLDIVERS 2", "Steam 92 %", .92f),
            FilaStats("Forza Horizon 5", "OpenCritic 92", .92f),
        ),
        tuyos = listOf(
            FilaEstrellas("The Witcher 3", 5),
            FilaEstrellas("HELLDIVERS 2", 5),
            FilaEstrellas("Hades II", 4),
            FilaEstrellas("Bodycam", 3),
            FilaEstrellas("Fortnite", 2),
        ),
        espacio = listOf(
            ParteEspacio("Steam", .46f), ParteEspacio("Xbox", .20f), ParteEspacio("Epic", .14f), ParteEspacio("EA", .12f), ParteEspacio("Otros", .08f),
        ),
        espacioTotal = "1.4 TB",
    )
}
