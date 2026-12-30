package com.aio.entrada

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.abs

/*
 * Abrir el menú de inicio con el dedo: se apoya junto a la orilla izquierda de la pantalla y se desliza hacia la derecha, como el
 * menú, que sale de ese lado.
 *
 * Solo con el dedo (el ratón no cambia). El gesto empieza un poco adentro de la pantalla: el que empieza afuera, en el marco, es
 * de Windows (abre sus widgets) y AIO ni lo ve. Junto a la orilla manda este gesto: si la fila o el carrusel que está debajo ya se
 * empezaba a mover, se detiene, y el toque no elige nada. Lejos de la orilla, o si el dedo va hacia arriba, abajo o a la izquierda,
 * todo sigue como antes.
 */

/** Medidas en dp del diseño (AIO mide 1440 de ancho): hasta dónde cuenta como orilla, cuánto moverse para saber hacia dónde va y cuánto para abrir. */
internal const val OrillaGesto = 48f
private const val DecidirGesto = 6f
private const val AbrirGesto = 48f

/**
 * El gesto en toda la ventana: va en la raíz y mira antes que lo de adentro. [anchoDiseno]: el ancho del diseño, para medir en
 * proporción a la ventana. [puede]: si ahora se puede abrir el menú (no se puede en el asistente, viendo una película, con el menú
 * ya abierto…); si no, el gesto es de lo de adentro. [abrir]: lo abre.
 */
internal fun Modifier.deslizarDesdeLaOrilla(anchoDiseno: Float, puede: () -> Boolean, abrir: () -> Unit): Modifier = pointerInput(anchoDiseno) {
    awaitEachGesture {
        // lo que ya usó otro (el salvapantallas al despertar) no cuenta
        val abajo = awaitFirstDown(requireUnconsumed = true, pass = PointerEventPass.Initial)
        if (!Toque.es(currentEvent)) return@awaitEachGesture
        val dp = size.width / anchoDiseno
        if (dp <= 0f || abajo.position.x > OrillaGesto * dp || !puede()) return@awaitEachGesture
        var nuestro = false
        var abierto = false
        while (true) {
            val e = awaitPointerEvent(PointerEventPass.Initial)
            val c = e.changes.firstOrNull { it.id == abajo.id } ?: break
            if (!c.pressed) {
                if (nuestro) c.consume()
                break
            }
            // un segundo dedo: no es este gesto
            if (!nuestro && e.changes.count { it.pressed } > 1) break
            val dx = c.position.x - abajo.position.x
            val dy = c.position.y - abajo.position.y
            if (!nuestro) {
                if (maxOf(abs(dx), abs(dy)) < DecidirGesto * dp) continue
                // hacia la derecha, más de lado que hacia arriba o abajo: es el gesto; si no, es de lo de adentro
                if (dx <= 0f || abs(dx) < abs(dy) || !puede()) break
                nuestro = true
            }
            // de aquí en adelante lo de adentro ya no lo usa: ni se arrastra ni se toca
            c.consume()
            if (!abierto && dx >= AbrirGesto * dp) {
                abierto = true
                if (puede()) abrir()
            }
        }
    }
}
