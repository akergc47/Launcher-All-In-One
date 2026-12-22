package com.aio.menus

import androidx.compose.ui.graphics.vector.ImageVector
import com.aio.juegos.motor.PowerAction
import com.aio.juegos.motor.SystemActions
import com.aio.juegos.motor.WinEnv
import com.aio.ui.AioIconos
import com.sun.jna.platform.win32.User32
import com.sun.jna.ptr.IntByReference

/*
 * Lo de Windows que usa AIO entero: la energía (menú lateral › Energía) y saber si una ventana de AIO está al frente.
 * Se llama fuera del hilo de la interfaz.
 */

/** Suspender, bloquear, reiniciar, apagar y cerrar sesión (siempre se confirma). */
enum class AccionEnergia(val nombre: String, val confirmar: String, val icono: () -> ImageVector) {
    Suspender("Suspender", "¿Suspender el equipo ahora?", { AioIconos.Luna }),
    Bloquear("Bloquear", "¿Bloquear la sesión?", { AioIconos.Candado }),
    Reiniciar("Reiniciar", "¿Reiniciar el equipo ahora?", { AioIconos.Sincronizar }),
    Apagar("Apagar", "¿Apagar el equipo ahora?", { AioIconos.Apagar }),
    CerrarSesion("Cerrar sesión de Windows", "¿Cerrar la sesión de Windows?", { AioIconos.Usuario }),
}

/** Lo del sistema que usa el menú lateral. */
interface SistemaMenu {
    fun energia(a: AccionEnergia): Boolean = false
}

/** Sin sistema (pruebas y capturas). */
object SinSistema : SistemaMenu

/** Windows de verdad. */
internal object SistemaWindows : SistemaMenu {
    override fun energia(a: AccionEnergia) = SystemActions.power(
        when (a) {
            AccionEnergia.Suspender -> PowerAction.SLEEP
            AccionEnergia.Bloquear -> PowerAction.LOCK
            AccionEnergia.Reiniciar -> PowerAction.RESTART
            AccionEnergia.Apagar -> PowerAction.SHUTDOWN
            AccionEnergia.CerrarSesion -> PowerAction.SIGN_OUT
        },
    )
}

/** Qué ventana está al frente: para saber si los botones del control son para AIO. */
internal object PrimerPlano {
    private val propio = ProcessHandle.current().pid()

    /** Una ventana de AIO (también la del reproductor de Cine, que es nativa) está al frente. */
    fun esDeAio(): Boolean {
        if (!WinEnv.isWindows) return runCatching { java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow != null }.getOrDefault(true)
        return runCatching {
            val h = User32.INSTANCE.GetForegroundWindow() ?: return false
            val pid = IntByReference()
            User32.INSTANCE.GetWindowThreadProcessId(h, pid)
            pid.value.toLong() == propio
        }.getOrDefault(true)
    }
}
