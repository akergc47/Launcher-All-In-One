package com.aio.entrada

import com.sun.jna.Library
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer

/**
 * XInput de Windows (Xbox, Legion Go y compatibles): leer botones y palancas, hacer vibrar y preguntar la batería. Solo
 * Windows; en otro sistema [disponible] es falso y no se hace nada. Lo lee [ControlesAio].
 */
internal object XInputWin {
    private interface XInput : Library {
        fun XInputGetState(indice: Int, estado: Pointer): Int
        fun XInputSetState(indice: Int, vibracion: Pointer): Int
        fun XInputGetBatteryInformation(indice: Int, tipo: Int, info: Pointer): Int
    }

    private val lib: XInput? = runCatching {
        if (!System.getProperty("os.name", "").contains("win", true)) null
        else listOf("xinput1_4", "xinput9_1_0", "xinput1_3").firstNotNullOfOrNull { n -> runCatching { Native.load(n, XInput::class.java) }.getOrNull() }
    }.getOrNull()

    /**
     * XInputGetStateEx (sin nombre, ordinal 100 de xinput1_4 / xinput1_3): lo mismo que XInputGetState más el botón
     * Guía (Xbox). Si no está, el botón Guía no se lee (la tecla Inicio hace lo mismo).
     */
    private val conGuia: com.sun.jna.Function? = runCatching {
        if (lib == null) null
        else {
            val k = com.sun.jna.platform.win32.Kernel32.INSTANCE
            listOf("xinput1_4.dll", "xinput1_3.dll").firstNotNullOfOrNull { n ->
                runCatching { k.GetModuleHandle(n)?.let { h -> k.GetProcAddress(h, 100) }?.let { com.sun.jna.Function.getFunction(it) } }.getOrNull()
            }
        }
    }.getOrNull()

    val disponible get() = lib != null

    /**
     * Los botones de la máscara `wButtons` de XINPUT_GAMEPAD (los gatillos van aparte): cruceta 0x0001 a 0x0008, Menú 0x0010,
     * Vista 0x0020, clic de la palanca izquierda (L3) 0x0040, clic de la derecha (R3) 0x0080, LB 0x0100, RB 0x0200,
     * Guía 0x0400 (solo con XInputGetStateEx) y A, B, X, Y 0x1000 a 0x8000.
     */
    internal fun botonesDe(b: Int): Set<Boton> {
        val botones = mutableSetOf<Boton>()
        fun si(mascara: Int, boton: Boton) { if (b and mascara != 0) botones += boton }
        si(0x0001, Boton.Arriba); si(0x0002, Boton.Abajo); si(0x0004, Boton.Izquierda); si(0x0008, Boton.Derecha)
        si(0x0010, Boton.Menu); si(0x0020, Boton.Vista)
        si(0x0040, Boton.L3); si(0x0080, Boton.R3)
        si(0x0100, Boton.LB); si(0x0200, Boton.RB); si(0x0400, Boton.Guia)
        si(0x1000, Boton.A); si(0x2000, Boton.B); si(0x4000, Boton.X); si(0x8000, Boton.Y)
        return botones
    }

    /** Lee el control [i] (0 a 3); null si no hay uno conectado ahí. */
    fun leer(i: Int, estado: Memory): LecturaPad? {
        val l = lib ?: return null
        val r = conGuia?.let { f -> runCatching { f.invokeInt(arrayOf<Any>(i, estado)) }.getOrNull() } ?: l.XInputGetState(i, estado)
        if (r != 0) return null
        val botones = botonesDe(estado.getShort(4).toInt() and 0xFFFF).toMutableSet()
        if ((estado.getByte(6).toInt() and 0xFF) > 127) botones += Boton.LT
        if ((estado.getByte(7).toInt() and 0xFF) > 127) botones += Boton.RT
        return LecturaPad(
            botones,
            palanca16(estado.getShort(8).toInt()), palanca16(estado.getShort(10).toInt()),
            palanca16(estado.getShort(12).toInt()), palanca16(estado.getShort(14).toInt()),
        )
    }

    /** Hace vibrar el control [i]: motor fuerte (izquierdo) y débil (derecho), de 0 a 255. true si el aparato lo aceptó. */
    fun vibrar(i: Int, fuerte: Int, debil: Int): Boolean {
        val l = lib ?: return false
        val m = Memory(4)
        m.setShort(0, (fuerte.coerceIn(0, 255) * 257).toShort())
        m.setShort(2, (debil.coerceIn(0, 255) * 257).toShort())
        return runCatching { l.XInputSetState(i, m) == 0 }.getOrDefault(false)
    }

    /** (tipo, nivel) de la batería: tipo 1 = con cable; nivel 0 vacía, 1 baja, 2 media, 3 llena. Solo XInput 1.4. */
    fun bateria(i: Int): Pair<Int, Int>? {
        val l = lib ?: return null
        val m = Memory(2).apply { clear() }
        val r = runCatching { l.XInputGetBatteryInformation(i, 0, m) }.getOrNull() ?: return null
        if (r != 0) return null
        return (m.getByte(0).toInt() and 0xFF) to (m.getByte(1).toInt() and 0xFF)
    }
}
