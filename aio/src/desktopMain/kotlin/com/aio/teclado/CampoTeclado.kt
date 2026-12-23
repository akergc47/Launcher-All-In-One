package com.aio.teclado

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

/**
 * Lo que un campo de texto de AIO necesita para trabajar con el teclado en pantalla: su valor con el cursor (para
 * pasárselo a BasicTextField), el [modificador] que abre el teclado al recibir el foco con el control o al tocarlo con el dedo, y lo que le hace
 * el teclado ([ObjetivoTexto]). El teclado físico no cambia: el campo sigue siendo un BasicTextField normal.
 */
class CampoTeclado internal constructor() : ObjetivoTexto {
    internal var valor: String = ""
    internal var cambiar: (String) -> Unit = {}
    internal var teclado: EstadoTeclado? = null
    internal var listo: (() -> Unit)? = null
    internal var etiqueta: String = "Listo"
    internal var ocultoPuesto: Boolean = false
    private var seleccion by mutableStateOf(TextRange.Zero)
    private var zonaAhora: Rect? = null

    /** El valor que lleva BasicTextField(value = …). */
    val valorCampo: TextFieldValue
        get() {
            val n = valor.length
            return TextFieldValue(valor, TextRange(seleccion.start.coerceIn(0, n), seleccion.end.coerceIn(0, n)))
        }

    /** BasicTextField(onValueChange = …): lo que escribe el teclado físico. */
    fun alCambiarCampo(v: TextFieldValue) {
        seleccion = v.selection
        if (v.text != valor) cambiar(v.text)
    }

    /** Se pone en el BasicTextField: abre el teclado cuando el campo recibe el foco con el control o se toca con el dedo. */
    val modificador: Modifier
        get() = Modifier
            .onFocusChanged { if (it.isFocused) teclado?.alEnfocar(this) }
            .onGloballyPositioned { zonaAhora = it.boundsInWindow() }
            .pointerInput(this) {
                awaitPointerEventScope {
                    // al levantar el dedo en el campo (no al arrastrar la lista de atrás)
                    var abajo: androidx.compose.ui.geometry.Offset? = null
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        val donde = ev.changes.firstOrNull()?.position ?: continue
                        if (ev.type == PointerEventType.Press) abajo = donde
                        if (ev.type == PointerEventType.Release) { if (abajo?.let { (it - donde).getDistance() < viewConfiguration.touchSlop } == true) teclado?.alTocarCampo(this@CampoTeclado); abajo = null }
                    }
                }
            }

    override val texto get() = valor
    override val cursor get() = seleccion.end.coerceIn(0, valor.length)
    override fun poner(texto: String, cursor: Int) {
        seleccion = TextRange(cursor.coerceIn(0, texto.length))
        if (texto != valor) cambiar(texto)
    }
    override val etiquetaListo get() = etiqueta
    override val oculto get() = ocultoPuesto
    override fun alListo() { listo?.invoke() }
    override val zona get() = zonaAhora
}

/**
 * Un [CampoTeclado] para este campo. [valor] y [alCambiar] son los del campo; [etiquetaListo] es lo que dice la tecla de
 * confirmar; [oculto]: es una clave; [alListo]: lo que pasa al confirmar (por omisión, nada: los campos se aplican al escribir).
 */
@Composable
fun rememberCampoTeclado(
    valor: String,
    alCambiar: (String) -> Unit,
    etiquetaListo: String = "Listo",
    oculto: Boolean = false,
    alListo: (() -> Unit)? = null,
): CampoTeclado {
    val teclado = LocalTeclado.current
    val c = remember { CampoTeclado() }
    c.valor = valor; c.cambiar = alCambiar; c.teclado = teclado
    c.etiqueta = etiquetaListo; c.ocultoPuesto = oculto; c.listo = alListo
    DisposableEffect(c, teclado) { onDispose { teclado?.soltar(c) } }
    return c
}
