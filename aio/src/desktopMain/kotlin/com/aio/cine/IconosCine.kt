package com.aio.cine

import androidx.compose.ui.graphics.vector.ImageVector
import com.aio.ui.icono

/** Íconos de Cine que no están en las ilustraciones de AIO (mismo trazo: 24 × 24, líneas de 2). */
internal object IconosCine {
    /** La casa de la pestaña Inicio, con su puerta. */
    val Casa: ImageVector by lazy {
        icono("cine-casa") {
            trazo("M3 11.5L12 4l9 7.5", relleno = false, linea = true)
            trazo("M5.5 10v10h13V10", relleno = false, linea = true)
            trazo("M10 20v-5.5h4V20", relleno = false, linea = true)
        }
    }

    /** Un montón de tarjetas (Biblioteca). */
    val Monton: ImageVector by lazy {
        icono("cine-monton") {
            trazo("M5 9h14a1.5 1.5 0 0 1 1.5 1.5v8a1.5 1.5 0 0 1-1.5 1.5H5a1.5 1.5 0 0 1-1.5-1.5v-8A1.5 1.5 0 0 1 5 9z", relleno = false, linea = true)
            trazo("M6 6h12M8 3h8", relleno = false, linea = true)
        }
    }

    val Calendario: ImageVector by lazy {
        icono("cine-calendario") {
            trazo("M5 5h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z", relleno = false, linea = true)
            trazo("M3 10h18M8 3v4M16 3v4", relleno = false, linea = true)
        }
    }

    /** El calendario con un más (agregar) y con una palomita (ya está). */
    val CalendarioMas: ImageVector by lazy {
        icono("cine-calendario-mas") {
            trazo("M5 5h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z", relleno = false, linea = true)
            trazo("M3 9.5h18M8 3v4M16 3v4M12 12.5v5M9.5 15h5", relleno = false, linea = true)
        }
    }
    val CalendarioListo: ImageVector by lazy {
        icono("cine-calendario-listo") {
            trazo("M5 5h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z", relleno = false, linea = true)
            trazo("M3 9.5h18M8 3v4M16 3v4M9 15.2l2.2 2.2 4-4.2", relleno = false, linea = true)
        }
    }

    /** Un ojo tachado (sin ver). */
    val SinVer: ImageVector by lazy {
        icono("cine-sin-ver") {
            trazo("M2 12s3.5-6.5 10-6.5S22 12 22 12s-3.5 6.5-10 6.5S2 12 2 12z", relleno = false, linea = true)
            trazo("M12 9a3 3 0 1 0 0 6a3 3 0 1 0 0-6zM4 4l16 16", relleno = false, linea = true)
        }
    }

    /** El tráiler: una pantalla con el triángulo. */
    val Trailer: ImageVector by lazy {
        icono("cine-trailer") {
            trazo("M5 4h14a3 3 0 0 1 3 3v10a3 3 0 0 1-3 3H5a3 3 0 0 1-3-3V7a3 3 0 0 1 3-3z", relleno = false, linea = true)
            trazo("M10 8.5l5.5 3.5L10 15.5z", relleno = true, linea = true)
        }
    }

    /** La bocina tachada. */
    val SinSonido: ImageVector by lazy {
        icono("cine-sin-sonido") {
            trazo("M11 5L6 9H2v6h4l5 4V5z", relleno = false, linea = true)
            trazo("M16 9.5l5 5M21 9.5l-5 5", relleno = false, linea = true)
        }
    }

    /** La flecha hacia abajo de los menús. */
    val Desplegar: ImageVector by lazy { icono("cine-desplegar") { trazo("M6 9l6 6 6-6", relleno = false, linea = true) } }

    /** Borrar una letra. */
    val BorrarLetra: ImageVector by lazy {
        icono("cine-borrar-letra") {
            trazo("M9 5h10a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H9l-6-7z", relleno = false, linea = true)
            trazo("M11.5 9.5l5 5M16.5 9.5l-5 5", relleno = false, linea = true)
        }
    }
}
