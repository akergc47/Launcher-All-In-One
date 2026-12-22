package com.aio.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.TipoEvento
import com.aio.shell.Seccion

/** Lo que tarda el Inicio en irse y la Biblioteca en llegar. */
internal const val DuracionDeslizarMs = 340

/**
 * El Inicio y Juegos, uno encima del otro: al bajar del Inicio (EstadoAio.bajarABiblioteca) sube él mientras la Biblioteca sube
 * a ocupar su lugar, y al revés al volver. Es ligero: las dos pantallas ya dibujadas solo se corren (graphicsLayer, sin volver a
 * componerlas) y nada más mientras dura; el resto del tiempo existe una sola. Al cambiar de sección de otra forma (el menú
 * lateral) no hay movimiento.
 */
@Composable
internal fun DeslizarInicioYBiblioteca(estado: EstadoAio, inicio: @Composable () -> Unit, juegos: @Composable () -> Unit) {
    val enJuegos = estado.seccion == Seccion.Juegos
    val moviendo = estado.deslizando
    // 0: el Inicio; 1: la Biblioteca
    val avance = remember { Animatable(if (enJuegos && !moviendo) 1f else 0f) }
    LaunchedEffect(enJuegos, moviendo) {
        val destino = if (enJuegos) 1f else 0f
        if (!moviendo) { avance.snapTo(destino); return@LaunchedEffect }
        // la pantalla que llega se compone en el primer cuadro (el más pesado): el movimiento empieza después
        withFrameNanos { }
        withFrameNanos { }
        avance.animateTo(destino, tween(DuracionDeslizarMs, easing = FastOutSlowInEasing))
        estado.deslizando = false
    }
    DisposableEffect(Unit) { onDispose { estado.deslizando = false } }
    Box(Modifier.fillMaxSize().clipToBounds()) {
        if (!enJuegos || moviendo) Box(Modifier.fillMaxSize().graphicsLayer { translationY = if (moviendo) -avance.value * size.height else 0f }) { inicio() }
        if (enJuegos || moviendo) Box(Modifier.fillMaxSize().graphicsLayer { translationY = if (moviendo) (1f - avance.value) * size.height else 0f }) { juegos() }
    }
    // mientras se deslizan, los botones no llegan a ninguna de las dos (soltar sí)
    ManejarEntrada(activo = moviendo, encima = true) { it.tipo != TipoEvento.Soltar }
}
