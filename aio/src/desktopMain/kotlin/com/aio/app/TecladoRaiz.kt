package com.aio.app

import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalWindowInfo
import com.aio.entrada.Despachador
import com.aio.teclado.EstadoTeclado
import kotlinx.coroutines.delay

/**
 * El teclado de toda AIO: la raíz ve cada tecla antes que nadie ([Despachador.teclaAntes]) y nunca se queda sin el foco.
 *
 * En Compose solo recibe teclas lo que tiene el foco (y lo que lo contiene). Un clic se lo da a lo que se tocó, y si eso se
 * quita (la portada, al abrirse su ficha) no lo tiene nadie: ninguna tecla llegaba y AIO parecía trabada. Aquí, en cuanto
 * nadie de AIO lo tiene, la raíz lo toma otra vez. [cedido]: se ve una película (el foco es de la ventana del video).
 */
@Composable
internal fun Modifier.tecladoDeAio(d: Despachador, foco: FocusRequester, teclado: EstadoTeclado, cedido: Boolean): Modifier {
    var tiene by remember { mutableStateOf(false) }
    val alFrente = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(tiene, cedido, alFrente) { if (!tiene && !cedido && alFrente) runCatching { foco.requestFocus() } }
    LaunchedEffect(alFrente) { if (!alFrente) d.olvidarTeclas() }
    return this
        .onPreviewKeyEvent { d.teclaAntes(it, teclado.abierto) { runCatching { foco.requestFocus() } } }
        .onKeyEvent { d.teclaDespues(it) }
        .onFocusChanged { tiene = it.hasFocus }
        .focusRequester(foco).focusable()
}

/**
 * Al dejar de ver una película, el teclado de Windows se quedaba en la ventana del video (que ya no existe): se lo devuelve
 * al lienzo de AIO. Se insiste un par de veces porque esa ventana tarda un momento en irse.
 */
@Composable
internal fun DevolverTecladoAlSalirDelVideo(estado: EstadoAio, viendo: Boolean) {
    var veia by remember { mutableStateOf(false) }
    LaunchedEffect(viendo) {
        val antes = veia
        veia = viendo
        if (viendo || !antes || !estado.persistir) return@LaunchedEffect
        repeat(3) { delay(150); enfocarLienzo() }
    }
}

/** Da el foco de AWT a lo que lee el teclado de Compose dentro de la ventana de AIO (si la ventana es la que está al frente). */
private fun enfocarLienzo() {
    val v = ventanaAio()?.takeIf { it.isFocused || it.isActive } ?: return
    fun buscar(c: java.awt.Component): java.awt.Component? {
        if (c is java.awt.Container) for (h in c.components) buscar(h)?.let { return it }
        return c.takeIf { it !== v && it.isShowing && it.isFocusable && it.keyListeners.isNotEmpty() }
    }
    buscar(v)?.requestFocusInWindow()
}
