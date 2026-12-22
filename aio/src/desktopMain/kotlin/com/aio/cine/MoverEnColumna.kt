package com.aio.cine

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import com.aio.configuracion.moverse
import com.aio.entrada.SostenerA
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Arrastrar las filas de una columna corta (los complementos): dónde está cada una y dónde va el puntero. */
@Stable
internal class ArrastreColumna {
    internal class Lugar(val y: Float, val alto: Float)
    internal val lugares = mutableMapOf<Any, Lugar>()
    internal var columna: LayoutCoordinates? = null
    var clave by mutableStateOf<Any?>(null)
        internal set
    internal var y by mutableFloatStateOf(0f)
    internal var agarre = 0f
}

/**
 * En la columna: arrastrar una fila anotada con [filaArrastrable]. [alLevantar] dice si se puede; [alPasarSobre], la fila que
 * tiene más cerca (toma su lugar); [alSoltar], si se soltó (false: se perdió el gesto).
 */
internal fun Modifier.columnaArrastrable(a: ArrastreColumna, alLevantar: (Any) -> Boolean, alPasarSobre: (Any) -> Unit, alSoltar: (Boolean) -> Unit): Modifier = composed {
    val levantar by androidx.compose.runtime.rememberUpdatedState(alLevantar)
    val pasar by androidx.compose.runtime.rememberUpdatedState(alPasarSobre)
    val soltar by androidx.compose.runtime.rememberUpdatedState(alSoltar)
    onGloballyPositioned { a.columna = it }.pointerInput(a) {
        awaitEachGesture {
            val abajo = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val (clave, lugar) = a.lugares.entries.firstOrNull { abajo.position.y in it.value.y..(it.value.y + it.value.alto) } ?: return@awaitEachGesture
            if (abajo.type == PointerType.Touch) {
                var soltado = false
                withTimeoutOrNull(SostenerA.Levantar) { moverse(abajo, viewConfiguration.touchSlop); soltado = true }
                if (soltado) return@awaitEachGesture
            } else moverse(abajo, 6.dp.toPx()) ?: return@awaitEachGesture
            if (!levantar(clave)) return@awaitEachGesture
            a.agarre = abajo.position.y - lugar.y
            a.y = abajo.position.y
            a.clave = clave
            while (true) {
                val c = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == abajo.id }
                c?.consume()
                if (c == null || !c.pressed) { a.clave = null; soltar(c != null); break }
                a.y = c.position.y
                a.cercana()?.let(pasar)
            }
        }
    }
}

private fun ArrastreColumna.cercana(): Any? {
    val alto = lugares[clave ?: return null]?.alto ?: return null
    return lugares.entries.minByOrNull { abs(it.value.y + it.value.alto / 2 - (y - agarre + alto / 2)) }?.key
}

/** Una fila de esa columna: la que se arrastra sigue al puntero y las demás se deslizan a su lugar nuevo. */
internal fun Modifier.filaArrastrable(a: ArrastreColumna, clave: Any): Modifier = composed {
    val corre = remember { Animatable(0f) }
    val alcance = rememberCoroutineScope()
    var antes by remember { mutableFloatStateOf(Float.NaN) }
    androidx.compose.runtime.DisposableEffect(a, clave) { onDispose { a.lugares.remove(clave) } }
    onPlaced {
        val y = it.positionInParent().y
        a.lugares[clave] = ArrastreColumna.Lugar(y, it.size.height.toFloat())
        val d = antes - y
        antes = y
        if (!d.isNaN() && d != 0f && a.clave != clave) alcance.launch(start = CoroutineStart.UNDISPATCHED) { corre.snapTo(corre.value + d); corre.animateTo(0f, tween(150)) }
    }.graphicsLayer { translationY = if (a.clave == clave) a.y - a.agarre - (a.lugares[clave]?.y ?: 0f) else corre.value }
}

/** Cerca de la orilla de lo que se ve, la columna se recorre sola mientras se arrastra. */
@Composable
internal fun RecorrerAlArrastrar(a: ArrastreColumna, scroll: ScrollState, vista: () -> LayoutCoordinates?, alPasarSobre: (Any) -> Unit) {
    LaunchedEffect(a.clave) {
        if (a.clave == null) return@LaunchedEffect
        while (true) {
            withFrameNanos { }
            val v = vista()?.takeIf { it.isAttached }?.boundsInRoot() ?: continue
            val enVista = (a.columna?.takeIf { it.isAttached }?.positionInRoot()?.y ?: continue) + a.y - v.top
            val orilla = v.height * 0.12f
            val paso = when { enVista < orilla -> enVista - orilla; enVista > v.height - orilla -> enVista - (v.height - orilla); else -> 0f }.coerceIn(-orilla, orilla) * 0.22f
            // el puntero sigue quieto en la pantalla: dentro de la columna avanza lo que esta se recorre
            if (paso != 0f) { val r = scroll.scrollBy(paso); if (r != 0f) { a.y += r; a.cercana()?.let(alPasarSobre) } }
        }
    }
}
