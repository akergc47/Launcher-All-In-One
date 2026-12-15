package com.aio.sistema

import com.aio.juegos.motor.WinEnv

/**
 * La prioridad de AIO en Windows: «por debajo de lo normal» mientras hay un juego abierto, para que el sistema le dé el
 * procesador primero al juego. Solo Windows; en otro sistema no hace nada.
 */
object PrioridadProceso {
    private const val BAJA = 0x00004000 // BELOW_NORMAL_PRIORITY_CLASS
    private const val NORMAL = 0x00000020 // NORMAL_PRIORITY_CLASS

    /** [baja] true: por debajo de lo normal; false: la normal. Devuelve si Windows lo aceptó. */
    fun poner(baja: Boolean): Boolean {
        if (!WinEnv.isWindows) return false
        return runCatching {
            val k = com.sun.jna.platform.win32.Kernel32.INSTANCE
            k.SetPriorityClass(k.GetCurrentProcess(), com.sun.jna.platform.win32.WinDef.DWORD((if (baja) BAJA else NORMAL).toLong()))
        }.getOrDefault(false)
    }
}
