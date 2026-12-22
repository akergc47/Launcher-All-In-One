package com.aio.sistema

import com.aio.cine.reproductor.FrecuenciaParaVideo
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.platform.win32.WinUser
import com.sun.jna.win32.StdCallLibrary
import com.sun.jna.win32.W32APIOptions

/**
 * Cambia la frecuencia del monitor mientras se ve una película («Igualar la frecuencia del monitor», Configuración › Cine ›
 * Vídeo). Solo Windows. El cambio es temporal: no se guarda en el registro, y si AIO se cierra de golpe Windows lo deshace.
 */
object FrecuenciaPantalla {
    @Suppress("FunctionName")
    private interface Pantallas : StdCallLibrary {
        fun EnumDisplaySettingsW(dispositivo: String?, modo: Int, datos: Pointer): Boolean
        fun ChangeDisplaySettingsExW(dispositivo: String?, datos: Pointer?, hwnd: HWND?, banderas: Int, extra: Pointer?): Int
    }

    private val pantallas: Pantallas? by lazy {
        if (!System.getProperty("os.name").orEmpty().startsWith("Windows")) null
        else runCatching { Native.load("user32", Pantallas::class.java, W32APIOptions.UNICODE_OPTIONS) }.getOrNull()
    }

    val disponible: Boolean get() = pantallas != null

    /** El monitor que se cambió (para dejarlo como estaba). */
    private var cambiado: String? = null

    // DEVMODEW: 220 bytes; dmSize en 68, dmFields en 72, dmBitsPerPel en 168, ancho en 172, alto en 176, banderas en 180 y Hz en 184
    private const val Tamano = 220L
    private fun modo() = Memory(Tamano).apply { clear(); setShort(68, Tamano.toShort()) }
    private const val CamposModo = 0x40000 or 0x80000 or 0x100000 or 0x400000 // bits, ancho, alto y frecuencia

    /** Pone el monitor de [ventana] a la frecuencia que le queda a un video de [fps]. Devuelve los Hz nuevos, o null si no cambió. */
    @Synchronized
    fun igualar(ventana: Pointer, fps: Double): Int? {
        val u = pantallas ?: return null
        val dispositivo = monitorDe(ventana) ?: return null
        val actual = modo()
        if (!u.EnumDisplaySettingsW(dispositivo, -1, actual)) return null
        val (ancho, alto, bits) = Triple(actual.getInt(172), actual.getInt(176), actual.getInt(168))
        val todas = mutableListOf<Int>()
        var i = 0
        val m = modo()
        while (u.EnumDisplaySettingsW(dispositivo, i++, m)) {
            // dmDisplayFlags = 2 es entrelazado
            if (m.getInt(172) == ancho && m.getInt(176) == alto && m.getInt(168) == bits && m.getInt(180) and 2 == 0) todas += m.getInt(184)
        }
        val hz = FrecuenciaParaVideo.elegir(fps, todas.distinct(), actual.getInt(184)) ?: return null
        val nuevo = modo().apply { setInt(72, CamposModo); setInt(168, bits); setInt(172, ancho); setInt(176, alto); setInt(184, hz) }
        // CDS_TEST primero: si el monitor no lo admite, no se toca nada
        if (u.ChangeDisplaySettingsExW(dispositivo, nuevo, null, 2, null) != 0) return null
        if (u.ChangeDisplaySettingsExW(dispositivo, nuevo, null, 4, null) != 0) return null // CDS_FULLSCREEN: temporal
        cambiado = dispositivo
        return hz
    }

    /** Deja el monitor como estaba en Windows. */
    @Synchronized
    fun restaurar() {
        val d = cambiado ?: return
        cambiado = null
        runCatching { pantallas?.ChangeDisplaySettingsExW(d, null, null, 0, null) }
    }

    private fun monitorDe(ventana: Pointer): String? = runCatching {
        val monitor = User32.INSTANCE.MonitorFromWindow(HWND(ventana), WinUser.MONITOR_DEFAULTTONEAREST)
        val info = WinUser.MONITORINFOEX()
        if (!User32.INSTANCE.GetMonitorInfo(monitor, info).booleanValue()) null else String(info.szDevice).trimEnd('\u0000')
    }.getOrNull()
}
