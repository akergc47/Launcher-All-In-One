package com.aio.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Una pantalla completa encima de otra: los clics y la rueda que no usa no pasan a la de atrás (si no, la rueda sobre la
 * página de un juego movía, con su sonido, el carrusel del Inicio que está debajo).
 */
fun Modifier.tapaElRaton(): Modifier = this.pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
