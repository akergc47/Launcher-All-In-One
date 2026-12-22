package com.aio.entrada

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * A sostenido sobre algo que se puede mover: soltarlo pronto es un toque (lo elige); mantenerlo, lo levanta. Por eso el toque
 * cuenta al soltar. Quien lo usa revisa [cumplido] cuando pasa [Levantar] (con el control no llegan repeticiones de A).
 */
class SostenerA(private val reloj: () -> Long = System::currentTimeMillis) {
    /** Lo que se está sosteniendo sin haberse levantado aún (null: nada). */
    var esperando by mutableStateOf<Any?>(null)
        private set
    private var desde = 0L

    fun pulsar(que: Any) { esperando = que; desde = reloj() }
    fun cumplido(): Boolean = esperando != null && reloj() - desde >= Levantar
    fun olvidar() { esperando = null }

    /** Se soltó A: lo que se tocó, si no se había levantado. */
    fun soltar(): Any? = esperando.also { esperando = null }

    companion object { const val Levantar = 320L }
}
