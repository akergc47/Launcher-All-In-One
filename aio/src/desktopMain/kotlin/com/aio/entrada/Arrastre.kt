package com.aio.entrada

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.DecayAnimationSpec
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

/*
 * Arrastrar con el dedo, igual en toda AIO: el carrusel del Inicio, las filas y rejillas de Cine y Descubrir y las listas de Música,
 * Juegos y Configuración.
 *
 * En Windows el dedo llega como un ratón con el botón apretado, y las listas de Compose no se arrastran con el ratón. Antes ese
 * arrastre se convertía en vueltas de la rueda, y donde la rueda cambia el enfoque de uno en uno (Cine, el carrusel) la fila daba
 * saltos. Aquí lo de adentro sigue al dedo punto por punto y, al soltarlo, continúa con su inercia.
 */

/** Cuánto hay que moverse para que sea arrastrar y no tocar (el dedo tiembla más que el ratón). */
private val UmbralDedo = 14.dp
private val UmbralRaton = 6.dp
private const val QuietoMs = 60L

/** Qué hace una lista con el gesto. Las distancias van en píxeles y las velocidades en píxeles por segundo: positivas a la derecha o abajo. */
@Stable
internal class Arrastre(val orientacion: Orientation, /** También con el ratón, con el botón izquierdo apretado. */ val conRaton: Boolean = true) {
    /** Se puso el dedo. true: la lista venía moviéndose y se detuvo; ese toque ya no elige nada. */
    var alTocar: () -> Boolean = { false }
    /** Ya es un arrastre (pasó el umbral en esta dirección). */
    var alEmpezar: () -> Unit = {}
    var alMover: (Float) -> Unit = {}
    /** Se levantó el dedo después de arrastrar o de detenerla, con esta velocidad (0 si se perdió el gesto o solo la detuvo). */
    var alSoltar: (Float) -> Unit = {}
}

/**
 * Lo de adentro se arrastra. Un toque sin moverse sigue siendo un clic de lo que haya debajo; en cuanto es un arrastre, el clic se
 * cancela. Si el dedo va más en la otra dirección, el gesto es de quien lo contenga.
 */
internal fun Modifier.arrastrable(a: Arrastre): Modifier = pointerInput(a) {
    val horizontal = a.orientacion == Orientation.Horizontal
    awaitEachGesture {
        val abajo = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        Toque.anotar(currentEvent)
        val dedo = Toque.es(currentEvent)
        if (!dedo && (abajo.type != PointerType.Mouse || !currentEvent.buttons.isPrimaryPressed)) return@awaitEachGesture
        val atrapada = a.alTocar()
        // detenerla no elige lo que quedó debajo del dedo
        if (atrapada) abajo.consume()
        if (!dedo && !a.conRaton && !atrapada) return@awaitEachGesture
        val umbral = if (dedo) minOf(UmbralDedo.toPx(), viewConfiguration.touchSlop * 0.9f) else UmbralRaton.toPx()
        val rapidez = VelocityTracker().apply { addPosition(abajo.uptimeMillis, abajo.position) }
        var ultimo = abajo.uptimeMillis
        var arrastrando = false
        var soltado = false
        try {
            while (true) {
                val e = awaitPointerEvent(PointerEventPass.Main)
                Toque.anotar(e)
                val c = e.changes.firstOrNull { it.id == abajo.id } ?: break
                if (!c.pressed) {
                    if (arrastrando || atrapada) {
                        c.consume()
                        soltado = true
                        // si el dedo se quedó quieto antes de levantarse, no lleva impulso
                        a.alSoltar(if (!arrastrando || c.uptimeMillis - ultimo > QuietoMs) 0f else rapidez.calculateVelocity().let { if (horizontal) it.x else it.y })
                    }
                    break
                }
                // otro control ya usó este movimiento (una barra de volumen, una fila que se está moviendo de lugar…)
                // (el toque en sí lo usa el control de abajo, para su clic: no cuenta)
                if (c.isConsumed && c.previousPressed) break
                rapidez.addPosition(c.uptimeMillis, c.position)
                if (c.position != c.previousPosition) ultimo = c.uptimeMillis
                val paso = c.position - c.previousPosition
                if (arrastrando) {
                    c.consume()
                    (if (horizontal) paso.x else paso.y).let { if (it != 0f) a.alMover(it) }
                    continue
                }
                val total = c.position - abajo.position
                val (va, otro) = if (horizontal) total.x to total.y else total.y to total.x
                if (maxOf(abs(va), abs(otro)) < umbral) continue
                if (abs(va) <= abs(otro)) break
                arrastrando = true
                c.consume()
                a.alEmpezar()
                // el umbral no se cobra: si no, la lista daría un brinco al empezar
                (va - sign(va) * umbral).let { if (it != 0f) a.alMover(it) }
            }
        } finally { if ((arrastrando || atrapada) && !soltado) a.alSoltar(0f) }
    }
}

/** Cómo se frena lo que se suelta con impulso. */
internal val Inercia: DecayAnimationSpec<Float> = exponentialDecay(frictionMultiplier = 0.9f, absVelocityThreshold = 8f)

/**
 * Una lista de Compose ([estado]: verticalScroll, LazyColumn, LazyRow…) que también se arrastra con el dedo, con inercia. Va antes que
 * el desplazamiento en la cadena. [alArrastrar]: empezó a moverse a mano.
 */
internal fun Modifier.arrastrarConDedo(estado: ScrollableState, orientacion: Orientation, conRaton: Boolean = false, alArrastrar: () -> Unit = {}): Modifier = composed {
    val alcance = rememberCoroutineScope()
    val empezar by rememberUpdatedState(alArrastrar)
    val a = remember(estado, orientacion) {
        var inercia: Job? = null
        Arrastre(orientacion, conRaton).apply {
            alTocar = { (inercia?.isActive == true).also { inercia?.cancel() } }
            alEmpezar = { empezar() }
            alMover = { estado.dispatchRawDelta(-it) }
            alSoltar = { v -> inercia = alcance.launch(start = CoroutineStart.UNDISPATCHED) { estado.seguirConInercia(-v) } }
        }
    }
    arrastrable(a)
}

private suspend fun ScrollableState.seguirConInercia(velocidad: Float) = scroll {
    var antes = 0f
    AnimationState(0f, velocidad).animateDecay(Inercia) {
        val d = value - antes
        antes = value
        // en la orilla se detiene
        if (abs(scrollBy(d) - d) > 0.5f) cancelAnimation()
    }
}

/** verticalScroll que además se arrastra con el dedo, con inercia. */
internal fun Modifier.verticalConDedo(estado: ScrollState): Modifier = arrastrarConDedo(estado, Orientation.Vertical).verticalScroll(estado)

/** horizontalScroll que además se arrastra con el dedo o con el ratón apretado, con inercia. */
internal fun Modifier.horizontalConDedo(estado: ScrollState): Modifier = arrastrarConDedo(estado, Orientation.Horizontal, conRaton = true).horizontalScroll(estado)
