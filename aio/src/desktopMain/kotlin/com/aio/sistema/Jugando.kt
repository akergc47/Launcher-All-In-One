package com.aio.sistema

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first

/**
 * Hay un juego abierto. Lo pone ModoJuego.
 *  · [si]: AIO mira menos seguido lo suyo (controles nuevos, procesos) para no quitarle procesador.
 *  · [pausa]: además, AIO está en la bandeja: nada trabaja. Todo lo que se repite solo (un `while` con `delay`, una lista que se baja de una
 *    en una) debe llamar a [esperar] en cada vuelta: se queda dormido, sin temporizador, hasta que AIO vuelve.
 */
object Jugando {
    @Volatile var si = false
        internal set

    private val _pausa = MutableStateFlow(false)
    val pausa: StateFlow<Boolean> = _pausa

    internal fun pausar(v: Boolean) { _pausa.value = v }

    /** Sigue de largo; con AIO en la bandeja por un juego, espera a que vuelva. */
    suspend fun esperar() { if (_pausa.value) _pausa.first { !it } }
}
