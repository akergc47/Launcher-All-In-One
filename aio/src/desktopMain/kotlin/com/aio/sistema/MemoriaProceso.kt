package com.aio.sistema

import com.aio.juegos.motor.WinEnv
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.win32.StdCallLibrary

/** Devolverle memoria al sistema al irse AIO a la bandeja por un juego, y dejar quieto al recolector de Java mientras tanto. */
internal object MemoriaProceso {
    @Suppress("FunctionName")
    private interface Nucleo : StdCallLibrary {
        fun GetCurrentProcess(): Pointer
        fun K32EmptyWorkingSet(proceso: Pointer): Boolean
    }

    private val nucleo by lazy { if (!WinEnv.isWindows) null else runCatching { Native.load("kernel32", Nucleo::class.java) }.getOrNull() }

    /** La recolección que Java hace sola cuando está quieto ([JvmPeriodica] en milisegundos): sin nada que hacer, es trabajo de balde. */
    fun recoleccionPeriodica(si: Boolean) {
        val valor = if (si) valorPeriodica else { valorPeriodica; "0" }
        runCatching { bean()?.setVMOption(JvmPeriodica, valor) }
    }

    private const val JvmPeriodica = "G1PeriodicGCInterval"
    private val valorPeriodica: String by lazy { bean()?.let { runCatching { it.getVMOption(JvmPeriodica).value }.getOrNull() } ?: "15000" }

    private fun bean() = runCatching {
        java.lang.management.ManagementFactory.getPlatformMXBean(com.sun.management.HotSpotDiagnosticMXBean::class.java)
    }.getOrNull()


    /**
     * Las páginas que AIO no está usando dejan de ocupar la memoria física (Windows): quedan a disposición del juego y se vuelven a traer
     * solas al regresar. Fuera de Windows no hace nada. Devuelve si Windows lo aceptó.
     */
    fun recortar(): Boolean = nucleo?.let { n -> runCatching { n.K32EmptyWorkingSet(n.GetCurrentProcess()) }.getOrDefault(false) } ?: false
}
