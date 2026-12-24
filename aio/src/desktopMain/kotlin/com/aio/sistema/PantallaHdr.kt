package com.aio.sistema

import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.ptr.IntByReference
import com.sun.jna.win32.StdCallLibrary

/**
 * ¿Hay una pantalla con HDR encendido en Windows? Con él se prefieren las fuentes en HDR; sin él se ven mejor las normales. Fuera
 * de Windows, o si no se puede saber, no. Se vuelve a mirar cada minuto: se enciende y se apaga desde la barra de Windows.
 */
object PantallaHdr {
    @Suppress("FunctionName")
    private interface Pantallas : StdCallLibrary {
        fun GetDisplayConfigBufferSizes(banderas: Int, rutas: IntByReference, modos: IntByReference): Int
        fun QueryDisplayConfig(banderas: Int, rutas: IntByReference, datosRutas: Pointer, modos: IntByReference, datosModos: Pointer, topologia: Pointer?): Int
        fun DisplayConfigGetDeviceInfo(datos: Pointer): Int
    }

    private val pantallas: Pantallas? by lazy {
        if (!System.getProperty("os.name").orEmpty().startsWith("Windows")) null
        else runCatching { Native.load("user32", Pantallas::class.java) }.getOrNull()
    }

    @Volatile private var visto = 0L
    @Volatile private var encendido = false

    val activo: Boolean get() {
        val ahora = System.nanoTime()
        if (visto == 0L || ahora - visto > 60_000_000_000L) { visto = ahora; encendido = runCatching { mirar() }.getOrDefault(false) }
        return encendido
    }

    // DISPLAYCONFIG_PATH_INFO: 72 bytes (el destino: adaptador en 20, id en 28). DISPLAYCONFIG_MODE_INFO: 64.
    private const val Ruta = 72L
    private const val Modo = 64L

    private fun mirar(): Boolean {
        val p = pantallas ?: return false
        val rutas = IntByReference(); val modos = IntByReference()
        if (p.GetDisplayConfigBufferSizes(SoloActivas, rutas, modos) != 0 || rutas.value <= 0) return false
        val r = Memory(Ruta * rutas.value).apply { clear() }
        val m = Memory(Modo * modos.value.coerceAtLeast(1)).apply { clear() }
        if (p.QueryDisplayConfig(SoloActivas, rutas, r, modos, m, null) != 0) return false
        return (0 until rutas.value).any { i ->
            // DISPLAYCONFIG_GET_ADVANCED_COLOR_INFO: tipo 9, 32 bytes; el bit 1 de «value» (en 20) es «encendido»
            val c = Memory(32).apply {
                clear(); setInt(0, 9); setInt(4, 32)
                setLong(8, r.getLong(i * Ruta + 20)); setInt(16, r.getInt(i * Ruta + 28))
            }
            p.DisplayConfigGetDeviceInfo(c) == 0 && c.getInt(20) and 2 != 0
        }
    }

    private const val SoloActivas = 2
}
