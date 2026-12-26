package com.aio.ui

import androidx.compose.ui.graphics.vector.ImageVector

/** Los íconos de Novedades y Ayuda (mismo trazo que los de las ilustraciones: 24 × 24, líneas de 2). */
internal object IconosAyuda {
    /** Un regalo. */
    val Novedades: ImageVector by lazy {
        icono("ayuda-novedades") {
            trazo("M4 11h16v9a1.5 1.5 0 0 1-1.5 1.5h-13A1.5 1.5 0 0 1 4 20z", relleno = false, linea = true)
            trazo("M2.5 7h19v4h-19zM12 7v14.5", relleno = false, linea = true)
            trazo("M12 7C10.5 3 7 2 6.3 4.2 5.8 6 8.5 7 12 7zM12 7c1.5-4 5-5 5.7-2.8C18.2 6 15.5 7 12 7z", relleno = false, linea = true)
        }
    }

    /** Un signo de interrogación en un círculo. */
    val Ayuda: ImageVector by lazy {
        icono("ayuda-ayuda") {
            trazo("M2.5 12a9.5 9.5 0 1 0 19 0a9.5 9.5 0 1 0 -19 0z", relleno = false, linea = true)
            trazo("M9.2 9.3a2.9 2.9 0 0 1 5.6 .9c0 1.9-2.8 2.5-2.8 4", relleno = false, linea = true)
            trazo("M12 17.4v.1", relleno = false, linea = true)
        }
    }
}
