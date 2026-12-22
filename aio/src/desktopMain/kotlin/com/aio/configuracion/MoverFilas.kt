package com.aio.configuracion

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.aio.entrada.SostenerA
import com.aio.ui.SonidosNavegacion
import com.aio.ui.medida
import kotlinx.coroutines.delay
import kotlin.math.abs

/*
 * Mover las filas de una lista de Configuración: se arrastran con el mouse (con el dedo, tras dejarlo un momento) o se levantan
 * con A sostenido. Qué se levanta y dónde cae lo lleva [NavegacionAjustes]; aquí, los gestos y cómo se ve.
 */

/** El arrastre del mouse: dónde está el puntero en la lista y de qué parte de la fila se tomó. */
internal class Arrastre {
    var y by mutableFloatStateOf(0f)
    var agarre = 0f
    var alto = 0f
}

private fun LazyListState.filaEn(y: Float) = layoutInfo.visibleItemsInfo.firstOrNull { y >= it.offset - layoutInfo.viewportStartOffset && y < it.offset - layoutInfo.viewportStartOffset + it.size }

/** El movimiento que empieza el arrastre; null: se soltó antes. */
internal suspend fun AwaitPointerEventScope.moverse(abajo: PointerInputChange, margen: Float): Float? {
    while (true) {
        val c = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == abajo.id } ?: return null
        if (!c.pressed) return null
        if (abs(c.position.y - abajo.position.y) > margen) { if (abajo.type != PointerType.Touch) c.consume(); return c.position.y }
    }
}

/** Arrastrar una fila que se ordena. La rueda, los clics y lo que no se mueve siguen igual. */
internal fun Modifier.arrastrarFilas(nav: NavegacionAjustes, estado: LazyListState, a: Arrastre): Modifier = pointerInput(nav) {
    awaitEachGesture {
        val abajo = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val info = estado.filaEn(abajo.position.y) ?: return@awaitEachGesture
        val clave = info.key as? ClaveAjuste ?: return@awaitEachGesture
        val dedo = abajo.type == PointerType.Touch
        val margen = if (dedo) viewConfiguration.touchSlop else 6.dp.toPx()

        var y = abajo.position.y
        if (dedo) {
            var soltado = false
            withTimeoutOrNull(SostenerA.Levantar) { moverse(abajo, margen); soltado = true }
            if (soltado) return@awaitEachGesture
        } else y = moverse(abajo, margen) ?: return@awaitEachGesture
        a.agarre = abajo.position.y - (info.offset - estado.layoutInfo.viewportStartOffset)
        a.alto = info.size.toFloat()
        a.y = y
        val filas = nav.elementos.size
        if (!nav.levantar(clave, mouse = true)) return@awaitEachGesture
        // se cerraron carpetas de arriba: la fila se queda bajo el puntero
        if (nav.elementos.size != filas) estado.requestScrollToItem(nav.elementos.indexOfFirst { it.llave == clave }.coerceAtLeast(0), -(abajo.position.y - a.agarre).toInt())
        SonidosNavegacion.elegir()
        while (true) {
            val c = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == abajo.id }
            if (c == null) { nav.cancelarLlevado(); break }
            c.consume()
            // con Esc regresó a su lugar: lo que falta del gesto ya no hace nada
            if (!c.pressed) { if (nav.llevando?.mouse == true) { nav.soltarLlevado(); SonidosNavegacion.elegir() }; break }
            a.y = c.position.y
            ubicar(nav, estado, a)
        }
    }
}

/** La fila que se arrastra toma el lugar de la hermana que tiene más cerca. */
private fun ubicar(nav: NavegacionAjustes, estado: LazyListState, a: Arrastre) {
    val m = nav.llevando ?: return
    val orden = m.orden
    val centro = a.y - a.agarre + a.alto / 2
    val inicio = estado.layoutInfo.viewportStartOffset
    val cerca = estado.layoutInfo.visibleItemsInfo.filter { it.key in m.hermanas }.minByOrNull { abs(it.offset - inicio + it.size / 2f - centro) } ?: return
    if (!nav.llevarA(orden.indexOf(cerca.key))) return
    // la lista no sigue a la fila de arriba si es la que cambió de lugar
    estado.requestScrollToItem(estado.firstVisibleItemIndex, estado.firstVisibleItemScrollOffset)
    SonidosNavegacion.mover()
}

/** Cerca de la orilla de arriba o de abajo, la lista se recorre sola mientras se arrastra. */
@Composable
internal fun SeguirArrastre(nav: NavegacionAjustes, estado: LazyListState, a: Arrastre) {
    val m = nav.llevando
    LaunchedEffect(m) {
        if (m?.mouse != true) return@LaunchedEffect
        while (true) {
            withFrameNanos { }
            val alto = estado.layoutInfo.viewportSize.height.toFloat()
            val orilla = alto * 0.12f
            val paso = when { a.y < orilla -> a.y - orilla; a.y > alto - orilla -> a.y - (alto - orilla); else -> 0f }.coerceIn(-orilla, orilla)
            if (paso != 0f && estado.scrollBy(paso * 0.22f) != 0f) ubicar(nav, estado, a)
        }
    }
}

/** A sostenido: al pasar el tiempo, la fila se levanta. Y lo que se soltó se asienta aunque su apartado no cambie. */
@Composable
internal fun AlSostenerA(nav: NavegacionAjustes) {
    val espera = nav.sostenerA.esperando
    LaunchedEffect(espera) { if (espera != null) while (true) { delay(40); nav.levantarSiSigue() } }
    val m = nav.acomodando
    LaunchedEffect(m) { if (m != null) { delay(500); if (nav.acomodando === m) nav.acomodando = null } }
}

/**
 * La fila levantada: más clara, con sombra y borde blanco. Con el mouse ([a]) flota bajo el puntero y en la lista queda marcado
 * el hueco donde caería.
 */
@Composable
internal fun FilaLevantada(e: ElementoLista.Fila, lugar: Modifier, a: Arrastre?, estado: LazyListState) {
    val forma = RoundedCornerShape(16.n)
    val acento = ColoresAjustes.acento
    Box(lugar.zIndex(1f)) {
        if (a != null) Box(Modifier.matchParentSize().medida("caja", "hueco").clip(forma).background(acento.copy(alpha = 0.16f)).border(2.dp, acento, forma))
        FilaAjusteN(
            e.fila, enfocada = true,
            modifier = Modifier.graphicsLayer {
                if (a != null) {
                    val i = estado.layoutInfo.visibleItemsInfo.firstOrNull { it.key == e.clave }
                    if (i != null) translationY = a.y - a.agarre - (i.offset - estado.layoutInfo.viewportStartOffset)
                }
                scaleX = 1.015f; scaleY = 1.015f
            }.shadow(18.dp, forma).clip(forma).background(ColoresAjustes.Caja).border(2.dp, Color.White, forma),
        )
    }
}
