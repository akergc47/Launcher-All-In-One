package com.aio.menus

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Escribe un valor que cambia muy seguido (el volumen o el brillo con ←/→ mantenidos) sin amontonar escrituras lentas en
 * Windows: mientras una escritura sigue en curso solo se guarda el último valor pedido, y al terminar se escribe ese.
 * Así el valor final de Windows es siempre el último que se pidió y nunca llegan escrituras fuera de orden.
 *
 * Se usa desde un solo hilo (el de la interfaz): [poner] y el [alcance] van ahí; [escribir] hace su propio trabajo lento.
 */
class UltimoValor<T : Any>(private val alcance: CoroutineScope, private val escribir: suspend (T) -> Unit) {
    private var pendiente: T? = null
    private var escribiendo = false

    fun poner(valor: T) {
        pendiente = valor
        if (escribiendo) return
        escribiendo = true
        alcance.launch {
            try {
                while (true) {
                    val v = pendiente ?: break
                    pendiente = null
                    escribir(v)
                }
            } finally {
                escribiendo = false
            }
        }
    }
}
