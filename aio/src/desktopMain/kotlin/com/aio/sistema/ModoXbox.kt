package com.aio.sistema

import com.aio.juegos.motor.WinEnv
import com.sun.jna.Function

/**
 * La experiencia de pantalla completa de Xbox en Windows (el «modo Xbox» de las consolas portátiles). En ese modo Windows
 * trata cada ventana como una app a pantalla completa: una ventana pequeña siempre encima no se queda donde se pone.
 */
object ModoXbox {
    /** La que da Windows desde la 24H2; en las anteriores no existe (y el modo tampoco). */
    private val funcion: Function? by lazy {
        if (!WinEnv.isWindows) null else Bibliotecas.firstNotNullOfOrNull { b ->
            runCatching { Function.getFunction(b, "IsGamingFullScreenExperienceActive", Function.ALT_CONVENTION) }.getOrNull()
        }
    }

    private val Bibliotecas = listOf("api-ms-win-gaming-experience-l1-1-0", "gamingexperience", "kernelbase", "user32")

    /** ¿Está puesto ahora? Se pregunta cada vez: se entra y se sale sin cerrar AIO. */
    fun activo(): Boolean = funcion?.let { f -> runCatching { f.invokeInt(emptyArray()) != 0 }.getOrDefault(false) } ?: false
}
