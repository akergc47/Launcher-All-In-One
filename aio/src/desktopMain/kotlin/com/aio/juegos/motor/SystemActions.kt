package com.aio.juegos.motor

import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.Structure
import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef
import com.sun.jna.platform.win32.WinUser
import com.sun.jna.ptr.IntByReference
import com.sun.jna.win32.StdCallLibrary
import com.sun.jna.win32.W32APIOptions
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.awt.Robot
import java.lang.management.ManagementFactory
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import javax.imageio.ImageIO

/** user32 functions the JNA platform interface doesn't declare. */
internal interface User32Extra : StdCallLibrary {
    fun keybd_event(bVk: Byte, bScan: Byte, dwFlags: Int, dwExtraInfo: Pointer?)
    fun IsIconic(hWnd: WinDef.HWND): Boolean
    fun AllowSetForegroundWindow(dwProcessId: Int): Boolean

    companion object {
        val instance: User32Extra? by lazy {
            if (!WinEnv.isWindows) null else runCatching {
                Native.load("user32", User32Extra::class.java, W32APIOptions.DEFAULT_OPTIONS)
            }.getOrNull()
        }
    }
}

@Structure.FieldOrder("ACLineStatus", "BatteryFlag", "BatteryLifePercent", "SystemStatusFlag", "BatteryLifeTime", "BatteryFullLifeTime")
internal class SystemPowerStatus : Structure() {
    @JvmField var ACLineStatus: Byte = 0
    @JvmField var BatteryFlag: Byte = 0
    @JvmField var BatteryLifePercent: Byte = 0
    @JvmField var SystemStatusFlag: Byte = 0
    @JvmField var BatteryLifeTime: Int = 0
    @JvmField var BatteryFullLifeTime: Int = 0
}

internal interface Kernel32Extra : StdCallLibrary {
    fun GetSystemPowerStatus(status: SystemPowerStatus): Boolean

    companion object {
        val instance: Kernel32Extra? by lazy {
            if (!WinEnv.isWindows) null else runCatching { Native.load("kernel32", Kernel32Extra::class.java) }.getOrNull()
        }
    }
}

internal enum class PowerAction(val label: String, val confirm: String) {
    SHUTDOWN("Apagar", "¿Apagar el equipo ahora?"),
    RESTART("Reiniciar", "¿Reiniciar el equipo ahora?"),
    HIBERNATE("Hibernar", "¿Hibernar el equipo ahora?"),
    SLEEP("Suspender", "¿Suspender el equipo ahora?"),
    LOCK("Bloquear", "¿Bloquear la sesión?"),
    SIGN_OUT("Cerrar sesión", "¿Cerrar la sesión de Windows?"),
}

internal data class SystemStats(
    val cpuPercent: Int?,
    val ramUsedGb: Double,
    val ramTotalGb: Double,
    val batteryPercent: Int?,
    val charging: Boolean?,
)

/** Power, windows, keys and other Windows actions used by the quick menu and the launcher. */
internal object SystemActions {
    private const val KEYEVENTF_KEYUP = 0x0002
    private const val VK_LWIN = 0x5B
    private const val VK_F11 = 0x7A
    private const val VK_MENU = 0x12
    const val VK_VOLUME_MUTE = 0xAD
    const val VK_VOLUME_DOWN = 0xAE
    const val VK_VOLUME_UP = 0xAF
    const val VK_MEDIA_NEXT = 0xB0
    const val VK_MEDIA_PREV = 0xB1
    const val VK_MEDIA_PLAY_PAUSE = 0xB3

    fun power(action: PowerAction): Boolean {
        if (!WinEnv.isWindows) return false
        val command = when (action) {
            PowerAction.SHUTDOWN -> listOf("shutdown.exe", "/s", "/t", "0")
            PowerAction.RESTART -> listOf("shutdown.exe", "/r", "/t", "0")
            PowerAction.HIBERNATE -> listOf("shutdown.exe", "/h")
            PowerAction.SIGN_OUT -> listOf("shutdown.exe", "/l")
            PowerAction.LOCK -> listOf("rundll32.exe", "user32.dll,LockWorkStation")
            PowerAction.SLEEP -> listOf(
                "powershell.exe", "-NoProfile", "-Command",
                "Add-Type -AssemblyName System.Windows.Forms; [System.Windows.Forms.Application]::SetSuspendState('Suspend', \$false, \$false)",
            )
        }
        return ProcessRunner.spawn(command) != null
    }

    fun tapKey(vk: Int) {
        val u = User32Extra.instance ?: return
        u.keybd_event(vk.toByte(), 0, 0, null)
        u.keybd_event(vk.toByte(), 0, KEYEVENTF_KEYUP, null)
    }

    /** Windows 11's Xbox mode (full screen experience) is entered and left with Win + F11. */
    fun toggleXboxMode(): Boolean {
        val u = User32Extra.instance ?: return false
        u.keybd_event(VK_LWIN.toByte(), 0, 0, null)
        u.keybd_event(VK_F11.toByte(), 0, 0, null)
        u.keybd_event(VK_F11.toByte(), 0, KEYEVENTF_KEYUP, null)
        u.keybd_event(VK_LWIN.toByte(), 0, KEYEVENTF_KEYUP, null)
        return true
    }

    /** Settings → Gaming, where "Full screen experience" (Xbox mode) is turned on and configured. */
    fun openXboxModeSettings() = ProcessRunner.openUri("ms-settings:gaming-gamemode")

    fun openGameBar() = ProcessRunner.openUri("ms-gamebar:")

    /** Top-level visible windows owned by the given processes. */
    fun windowsOf(pids: Set<Long>): List<WinDef.HWND> {
        if (!WinEnv.isWindows || pids.isEmpty()) return emptyList()
        val user32 = runCatching { User32.INSTANCE }.getOrNull() ?: return emptyList()
        val out = ArrayList<WinDef.HWND>()
        runCatching {
            user32.EnumWindows({ hwnd, _ ->
                val pid = IntByReference()
                user32.GetWindowThreadProcessId(hwnd, pid)
                if (pid.value.toLong() in pids && user32.IsWindowVisible(hwnd) &&
                    user32.GetWindow(hwnd, WinDef.DWORD(WinUser.GW_OWNER.toLong())) == null &&
                    user32.GetWindowTextLength(hwnd) > 0
                ) {
                    out += hwnd
                }
                true
            }, null)
        }
        return out
    }

    /** Brings a game's window to the front (restoring it if it was minimized). */
    fun focusProcessWindow(pids: Set<Long>): Boolean {
        val hwnd = windowsOf(pids).firstOrNull() ?: return false
        return focusWindow(hwnd)
    }

    fun focusWindow(hwnd: WinDef.HWND): Boolean {
        val user32 = runCatching { User32.INSTANCE }.getOrNull() ?: return false
        val extra = User32Extra.instance
        return runCatching {
            if (extra?.IsIconic(hwnd) == true) user32.ShowWindow(hwnd, WinUser.SW_RESTORE)
            // Windows only lets the foreground app hand the foreground over: a short Alt press counts as input.
            extra?.keybd_event(VK_MENU.toByte(), 0, 0, null)
            extra?.keybd_event(VK_MENU.toByte(), 0, KEYEVENTF_KEYUP, null)
            user32.BringWindowToTop(hwnd)
            user32.SetForegroundWindow(hwnd)
        }.getOrDefault(false)
    }

    /**
     * Gives the foreground to one of Aio's own windows. Java's toFront() is refused by Windows
     * while a game has the focus, and the controller only drives the window that has it.
     */
    fun focusAwtWindow(window: java.awt.Window): Boolean {
        if (!WinEnv.isWindows || !window.isDisplayable) return false
        val pointer = runCatching { Native.getWindowPointer(window) }.getOrNull() ?: return false
        return focusWindow(WinDef.HWND(pointer))
    }

    fun minimizeProcessWindows(pids: Set<Long>) {
        val user32 = runCatching { User32.INSTANCE }.getOrNull() ?: return
        windowsOf(pids).forEach { runCatching { user32.ShowWindow(it, WinUser.SW_MINIMIZE) } }
    }

    /** Saves a picture of every screen into [folder] and returns the file. */
    fun screenshot(folder: Path): Path? = runCatching {
        val env = GraphicsEnvironment.getLocalGraphicsEnvironment()
        var bounds = Rectangle()
        env.screenDevices.forEach { bounds = bounds.union(it.defaultConfiguration.bounds) }
        val image = Robot().createScreenCapture(bounds)
        Files.createDirectories(folder)
        val file = folder.resolve("Captura_${LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"))}.png")
        ImageIO.write(image, "png", file.toFile())
        file
    }.getOrNull()

    /** CPU, memory and battery. Never throws (some runtimes lack the com.sun.management bean). */
    fun stats(): SystemStats = runCatching { readStats() }.getOrElse { SystemStats(null, 0.0, 0.0, null, null) }

    private fun readStats(): SystemStats {
        val os = ManagementFactory.getOperatingSystemMXBean()
        val sun = os as? com.sun.management.OperatingSystemMXBean
        val cpu = sun?.cpuLoad?.takeIf { it >= 0 }?.let { (it * 100).toInt() }
        val total = sun?.totalMemorySize ?: 0L
        val free = sun?.freeMemorySize ?: 0L
        var battery: Int? = null
        var charging: Boolean? = null
        Kernel32Extra.instance?.let { k ->
            val status = SystemPowerStatus()
            if (runCatching { k.GetSystemPowerStatus(status) }.getOrDefault(false)) {
                val pct = status.BatteryLifePercent.toInt() and 0xFF
                val noBattery = (status.BatteryFlag.toInt() and 0x80) != 0
                if (!noBattery && pct in 0..100) {
                    battery = pct
                    charging = (status.ACLineStatus.toInt() and 0xFF) == 1
                }
            }
        }
        return SystemStats(
            cpuPercent = cpu,
            ramUsedGb = (total - free) / 1_073_741_824.0,
            ramTotalGb = total / 1_073_741_824.0,
            batteryPercent = battery,
            charging = charging,
        )
    }
}

/** Starting Aio together with Windows (HKCU Run key, no administrator rights needed). */
internal object WindowsStartup {
    private const val RunKey = "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run"
    private const val ValueName = "AIO"

    /** The launcher .exe of the packaged app (jpackage sets jpackage.app-path). */
    fun appExecutable(): String? = System.getProperty("jpackage.app-path")?.takeIf { it.isNotBlank() }

    fun isEnabled(): Boolean = WinRegistry.queryValue(RunKey, ValueName) != null

    fun setEnabled(enabled: Boolean, minimized: Boolean): Boolean {
        if (!enabled) return WinRegistry.deleteValue(RunKey, ValueName)
        val exe = appExecutable() ?: return false
        val args = if (minimized) " --minimized" else ""
        return WinRegistry.setString(RunKey, ValueName, "\"$exe\"$args")
    }
}

/**
 * A system-wide keyboard shortcut (Ctrl + Alt + G by default) that opens the quick menu even while
 * a game has the focus. Runs its own message loop thread.
 */
internal class GlobalHotkey(private val modifiers: Int, private val vk: Int, private val onPressed: () -> Unit) {
    @Volatile private var threadId = 0
    private var thread: Thread? = null

    fun start() {
        if (!WinEnv.isWindows || thread != null) return
        thread = Thread({
            val user32 = runCatching { User32.INSTANCE }.getOrNull() ?: return@Thread
            threadId = Kernel32.INSTANCE.GetCurrentThreadId()
            if (!user32.RegisterHotKey(null, 0x4E55, modifiers or WinUser.MOD_NOREPEAT, vk)) return@Thread
            try {
                val msg = WinUser.MSG()
                while (user32.GetMessage(msg, null, 0, 0) > 0) {
                    if (msg.message == WinUser.WM_HOTKEY) runCatching(onPressed)
                }
            } finally {
                user32.UnregisterHotKey(null, 0x4E55)
            }
        }, "aio-global-hotkey").apply {
            isDaemon = true
            start()
        }
    }

    fun stop() {
        val id = threadId
        if (id != 0) runCatching { User32.INSTANCE.PostThreadMessage(id, WinUser.WM_QUIT, WinDef.WPARAM(0), WinDef.LPARAM(0)) }
        thread = null
        threadId = 0
    }

    companion object {
        fun ctrlAlt(vk: Int, onPressed: () -> Unit) = GlobalHotkey(WinUser.MOD_CONTROL or WinUser.MOD_ALT, vk, onPressed)
    }
}
