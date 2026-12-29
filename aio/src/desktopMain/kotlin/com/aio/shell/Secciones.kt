package com.aio.shell

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aio.ui.AioIconos

/**
 * Secciones de AIO. Se va de una a otra con el menú lateral (menus/MenuPrincipal.kt), que se abre con Guía, Menú (≡), la tecla
 * Inicio o su indicación, abajo a la derecha. Inicio y Juegos se recorren además con LB y RB, como pestañas (app/PestanasDeAio.kt).
 */
enum class Seccion(val titulo: String, val icono: () -> ImageVector) {
    Inicio("Inicio", { AioIconos.Inicio }),
    Juegos("Juegos", { AioIconos.Juegos }),
    Musica("Música", { AioIconos.Musica }),
    Cine("Cine", { AioIconos.Cine }),
}

/**
 * Lo que ocupaba la barra de arriba: el margen de arriba de las páginas que empezaban debajo de ella (la barra medía 70;
 * las pestañas o el título quedan a 20 del borde). Las medidas que antes contaban la barra restan [AltoQuitado].
 */
val MargenSuperior: Dp = 20.dp

/** Cuánto bajaba la barra de arriba lo que estaba debajo (70) menos el margen que queda: lo que todo sube. */
val AltoQuitado: Dp = 50.dp

/**
 * El menú de inicio (el lateral) para las indicaciones de abajo: su botón (≡ en Xbox y PlayStation, + en Nintendo, Inicio con el
 * teclado) va en todas las pantallas y un clic en él también lo abre. [sinLeer]: un punto rojo si hay avisos sin ver.
 */
class MenuInicio(val sinLeer: Boolean = false, val alAbrir: () -> Unit = {})

/** null: no se puede abrir desde aquí (el asistente, las capturas sueltas) y las indicaciones no lo ponen. */
val LocalMenuInicio = compositionLocalOf<MenuInicio?> { null }
