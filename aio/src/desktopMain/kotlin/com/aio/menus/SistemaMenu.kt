package com.aio.menus

import androidx.compose.ui.graphics.vector.ImageVector
import com.aio.juegos.motor.PowerAction
import com.aio.juegos.motor.ProcessRunner
import com.aio.juegos.motor.ProjectionMode
import com.aio.juegos.motor.SystemActions
import com.aio.juegos.motor.User32Extra
import com.aio.juegos.motor.WinControls
import com.aio.juegos.motor.WinEnv
import com.aio.ui.AioIconos
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef
import com.sun.jna.ptr.IntByReference

/*
 * Lo de Windows que usan el menú rápido y el menú principal: volumen y salida de audio (Core Audio), brillo (WMI),
 * Wi‑Fi y Bluetooth (radios de WinRT), la proyección (DisplaySwitch), CPU y memoria, los FPS de RivaTuner, la captura,
 * el teclado y la lupa de Windows, y la energía. Todo puede fallar (sin esa pieza, sin permiso): entonces se dice.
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

class SalidaAudio(val id: String, val nombre: String)
data class EstadoAudio(val volumen: Int, val silencio: Boolean, val salidas: List<SalidaAudio>, val actual: String?)
class Rendimiento(val cpu: Int?, val ramUsada: Double, val ramTotal: Double, val bateria: Int?, val cargando: Boolean?)

/** Las cuatro formas de usar otra pantalla (Windows + P). */
enum class ModoPantalla(val nombre: String) { Solo("Solo esta pantalla"), Duplicar("Duplicar"), Extender("Extender"), Segunda("Solo la segunda pantalla") }

/** Lo del sistema que usan los menús. [disponible]: false fuera de Windows (todo devuelve null/false). */
interface SistemaMenu {
    val disponible: Boolean get() = false
    fun audio(): EstadoAudio? = null
    fun ponerVolumen(v: Int): Boolean = false
    fun ponerSilencio(s: Boolean): Boolean = false
    fun elegirSalida(id: String): Boolean = false
    fun brillo(): Int? = null
    fun ponerBrillo(v: Int): Boolean = false
    /** «WiFi» y «Bluetooth» → encendido; sin la radio, no aparece. */
    fun radios(): Map<String, Boolean> = emptyMap()
    fun ponerRadio(tipo: String, encendida: Boolean): Boolean = false
    fun pantalla(m: ModoPantalla): Boolean = false
    /** El panel de Windows para conectarse a una pantalla inalámbrica. */
    fun proyectar(): Boolean = false
    fun rendimiento(): Rendimiento? = null
    /** «144 FPS · juego.exe»; null sin RivaTuner (o sin juego que mida). */
    fun fps(): String? = null
    fun captura(): java.io.File? = null
    fun teclado(): Boolean = false
    fun lupa(): Boolean = false
    /** Windows + Alt + G (la Barra de juegos guarda lo último que pasó). */
    fun grabar(): Boolean = false
    fun energia(a: AccionEnergia): Boolean = false
}

/** Sin sistema (pruebas y capturas). */
object SinSistema : SistemaMenu

/** Windows de verdad. */
internal object SistemaWindows : SistemaMenu {
    override val disponible: Boolean get() = WinEnv.isWindows

    override fun audio(): EstadoAudio? = WinControls.audio()?.let { a ->
        EstadoAudio(Math.round(a.volume * 100), a.muted, a.devices.map { SalidaAudio(it.id, it.name) }, a.currentId)
    }

    override fun ponerVolumen(v: Int) = WinControls.setVolume(v / 100f)
    override fun ponerSilencio(s: Boolean) = WinControls.setMute(s)
    override fun elegirSalida(id: String) = WinControls.setOutput(id)
    override fun brillo(): Int? = runCatching { WinControls.brightness() }.getOrNull()
    override fun ponerBrillo(v: Int) = WinControls.setBrightness(v)

    override fun radios(): Map<String, Boolean> =
        WinControls.radios().filter { it.kind == "WiFi" || it.kind == "Bluetooth" }.associate { it.kind to it.on }

    override fun ponerRadio(tipo: String, encendida: Boolean) = WinControls.setRadio(tipo, encendida)

    override fun pantalla(m: ModoPantalla) = WinControls.project(
        when (m) {
            ModoPantalla.Solo -> ProjectionMode.INTERNAL
            ModoPantalla.Duplicar -> ProjectionMode.CLONE
            ModoPantalla.Extender -> ProjectionMode.EXTEND
            ModoPantalla.Segunda -> ProjectionMode.EXTERNAL
        },
    )

    override fun proyectar() = WinEnv.isWindows && WinControls.openCastPanel()

    override fun rendimiento(): Rendimiento = SystemActions.stats().let { Rendimiento(it.cpuPercent, it.ramUsedGb, it.ramTotalGb, it.batteryPercent, it.charging) }

    override fun fps(): String? {
        val (estado, lectura) = com.aio.juegos.motor.RtssFps.read()
        if (estado != com.aio.juegos.motor.RtssFps.Status.OK || lectura == null) return null
        return "${Math.round(lectura.fps)} FPS · ${lectura.name}"
    }

    override fun captura(): java.io.File? =
        SystemActions.screenshot(java.nio.file.Paths.get(System.getProperty("user.home"), "Pictures", "AIO"))?.toFile()

    private fun system32(exe: String) = WinEnv.winDir.resolve("System32").resolve(exe).toString()

    override fun teclado() = WinEnv.isWindows && ProcessRunner.spawn(listOf(system32("osk.exe"))) != null
    override fun lupa() = WinEnv.isWindows && ProcessRunner.spawn(listOf(system32("magnify.exe"))) != null

    override fun grabar(): Boolean {
        val u = User32Extra.instance ?: return false
        val teclas = listOf(0x5B, 0x12, 0x47) // Windows, Alt, G
        teclas.forEach { u.keybd_event(it.toByte(), 0, 0, null) }
        teclas.asReversed().forEach { u.keybd_event(it.toByte(), 0, 2, null) }
        return true
    }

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

/**
 * Qué ventana está al frente: para saber si los botones del control son para AIO y para devolverle el foco al juego
 * al cerrar el menú rápido.
 */
internal object PrimerPlano {
    private val propio = ProcessHandle.current().pid()

    /** La ventana al frente (su HWND como número; null fuera de Windows). */
    fun actual(): Long? = if (!WinEnv.isWindows) null
    else runCatching { User32.INSTANCE.GetForegroundWindow()?.pointer?.let { Pointer.nativeValue(it) } }.getOrNull()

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

    /** Le devuelve el frente a la ventana [h] (la del juego). */
    fun volverA(h: Long?) {
        if (h == null || h == 0L || !WinEnv.isWindows) return
        runCatching { SystemActions.focusWindow(WinDef.HWND(Pointer(h))) }
    }
}
