package com.aio.sistema

import com.aio.juegos.motor.WinEnv
import com.sun.jna.Function
import com.sun.jna.ptr.IntByReference

/** Lo que el usuario eligió en Windows › Accesibilidad › Efectos visuales. */
internal object EfectosWindows {
    private const val SPI_GETCLIENTAREAANIMATION = 0x1042
    private val funcion by lazy { runCatching { Function.getFunction("user32", "SystemParametersInfoW", Function.ALT_CONVENTION) }.getOrNull() }

    /** «Efectos de animación» encendido (fuera de Windows, o si no se puede leer, sí). */
    fun animaciones(): Boolean {
        if (!WinEnv.isWindows) return true
        return runCatching {
            val si = IntByReference(1)
            if (funcion!!.invokeInt(arrayOf<Any?>(SPI_GETCLIENTAREAANIMATION, 0, si, 0)) == 0) true else si.value != 0
        }.getOrDefault(true)
    }
}
