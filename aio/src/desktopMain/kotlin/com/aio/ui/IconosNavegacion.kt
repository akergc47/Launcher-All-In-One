package com.aio.ui

import androidx.compose.ui.graphics.vector.ImageVector

/** Los íconos de la barra de pestañas de Juegos (los del lienzo «Inicio · E: Carrusel 3D» que editó el usuario). */
internal object IconosNavegacion {
    /** Una casa. */
    val Inicio: ImageVector by lazy { icono("nav-inicio") { trazo("M3 11l9-8 9 8", relleno = false, linea = true); trazo("M5 10v10h14V10", relleno = false, linea = true) } }

    /** Un estante con libros. */
    val Biblioteca: ImageVector by lazy { icono("nav-biblioteca") { trazo("M4 4v16M9 4v16", relleno = false, linea = true); trazo("M14 5.5l4-1.5 3 14.5-4 1.5z", relleno = false, linea = true) } }

    /** Una brújula. */
    val Descubrir: ImageVector by lazy {
        icono("nav-descubrir") { trazo("M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z", relleno = false, linea = true); trazo("M16.2 7.8l-2.1 6.3-6.3 2.1 2.1-6.3z", relleno = false, linea = true) }
    }

    /** Una flecha que baja a una línea. */
    val Descargas: ImageVector by lazy { icono("nav-descargas") { trazo("M12 3v13M6 11l6 6 6-6M4 21h16", relleno = false, linea = true) } }

    /** Barras. */
    val Estadisticas: ImageVector by lazy { icono("nav-estadisticas") { trazo("M5 21V10M10 21V4M15 21V13M20 21V8", relleno = false, linea = true) } }
}
