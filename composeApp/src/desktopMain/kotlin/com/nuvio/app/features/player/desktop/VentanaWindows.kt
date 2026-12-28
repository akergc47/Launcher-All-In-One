package com.nuvio.app.features.player.desktop

import com.sun.jna.Library
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.win32.W32APIOptions

/**
 * AIO: la pantalla completa sin bordes y los colores de la ventana en Windows, llamando a Windows directamente. Es lo mismo que hacen
 * setBorderlessFullscreen y applyDwmWindowChrome de player_bridge.cpp, paso por paso, pero sin cargar ese puente (ni sacar del paquete
 * los 115 MB de libmpv que van con él) para poder enseñar la ventana. El puente se carga después, al usar Cine o Música.
 *
 * Todo devuelve false si no se pudo: el que llama usa entonces el puente, como antes.
 */
internal object VentanaWindows {
    @Suppress("FunctionName")
    internal interface Usuario : Library {
        fun IsWindow(hwnd: Pointer): Boolean
        fun IsIconic(hwnd: Pointer): Boolean
        fun IsZoomed(hwnd: Pointer): Boolean
        fun ShowWindow(hwnd: Pointer, orden: Int): Boolean
        fun SendMessage(hwnd: Pointer, mensaje: Int, w: Pointer?, l: Pointer?): Pointer?
        fun GetWindowLongPtr(hwnd: Pointer, cual: Int): Pointer?
        fun SetWindowLongPtr(hwnd: Pointer, cual: Int, valor: Pointer?): Pointer?
        fun SetWindowPos(hwnd: Pointer, despuesDe: Pointer?, x: Int, y: Int, ancho: Int, alto: Int, banderas: Int): Boolean
        fun MonitorFromWindow(hwnd: Pointer, banderas: Int): Pointer?
        fun GetMonitorInfo(monitor: Pointer, info: Pointer): Boolean
        fun RedrawWindow(hwnd: Pointer, zona: Pointer?, region: Pointer?, banderas: Int): Boolean
    }

    @Suppress("FunctionName")
    internal interface Dwm : Library {
        fun DwmSetWindowAttribute(hwnd: Pointer, atributo: Int, valor: Pointer, bytes: Int): Int
    }

    private val usuario by lazy { Native.load("user32", Usuario::class.java, W32APIOptions.UNICODE_OPTIONS) }
    private val dwm by lazy { Native.load("dwmapi", Dwm::class.java) }

    private class Antes(val estilo: Long, val estiloExtra: Long)
    private class Colores(val oscuro: Boolean, val barra: Int, val borde: Int, val texto: Int)

    private val antes = HashMap<Long, Antes>()
    private val colores = HashMap<Long, Colores>()

    private const val Estilo = -16
    private const val EstiloExtra = -20
    private const val ConTituloYMarco = 0x00C00000L or 0x00040000L // WS_CAPTION | WS_THICKFRAME
    private const val BordesExtra = 0x1L or 0x100L or 0x200L or 0x20000L // DLGMODALFRAME | WINDOWEDGE | CLIENTEDGE | STATICEDGE
    private const val Restaurar = 9
    private const val PonerDibujo = 0x000B // WM_SETREDRAW
    private const val SinTamano = 0x1
    private const val SinMover = 0x2
    private const val SinOrden = 0x4
    private const val SinDibujar = 0x8
    private const val SinActivar = 0x10
    private const val MarcoCambio = 0x20
    private const val SinOrdenDeDuenos = 0x200
    private const val DibujarYa = 0x1 or 0x100 or 0x400 // INVALIDATE | UPDATENOW | FRAME

    private fun largo(hwnd: Pointer, cual: Int) = Pointer.nativeValue(usuario.GetWindowLongPtr(hwnd, cual))
    private fun ponerLargo(hwnd: Pointer, cual: Int, v: Long) { usuario.SetWindowLongPtr(hwnd, cual, Pointer.createConstant(v)) }
    private fun dibujar(hwnd: Pointer, si: Boolean) { usuario.SendMessage(hwnd, PonerDibujo, Pointer.createConstant(if (si) 1L else 0L), null) }

    /** El monitor donde está la ventana (en píxeles), o null. */
    private fun monitor(hwnd: Pointer): IntArray? {
        val m = usuario.MonitorFromWindow(hwnd, 2) ?: return null // MONITOR_DEFAULTTONEAREST
        val info = Memory(40).apply { clear(); setInt(0, 40) } // MONITORINFO: cbSize, rcMonitor, rcWork, dwFlags
        if (!usuario.GetMonitorInfo(m, info)) return null
        val r = info.getIntArray(4, 4)
        return r.takeIf { it[2] > it[0] && it[3] > it[1] }
    }

    fun entrar(ventana: Long, x: Int, y: Int, ancho: Int, alto: Int): Boolean = runCatching {
        val h = Pointer(ventana)
        if (ventana == 0L || !usuario.IsWindow(h)) return false
        antes.getOrPut(ventana) { Antes(largo(h, Estilo), largo(h, EstiloExtra)) }
        val r = monitor(h) ?: intArrayOf(x, y, x + maxOf(1, ancho), y + maxOf(1, alto))
        if (usuario.IsIconic(h) || usuario.IsZoomed(h)) usuario.ShowWindow(h, Restaurar)
        val w = r[2] - r[0]
        val a = r[3] - r[1]
        // sin dibujar los pasos de en medio (se verían como un parpadeo)
        dibujar(h, false)
        try {
            ponerLargo(h, Estilo, largo(h, Estilo) and ConTituloYMarco.inv())
            ponerLargo(h, EstiloExtra, largo(h, EstiloExtra) and BordesExtra.inv())
            usuario.SetWindowPos(h, null, r[0], r[1], w, a, MarcoCambio or SinOrdenDeDuenos or SinActivar or SinDibujar)
            // AWT solo vuelve a medir sus márgenes si el tamaño cambia: un píxel menos y de regreso
            val quieta = SinMover or SinOrden or SinActivar or SinOrdenDeDuenos or MarcoCambio or SinDibujar
            usuario.SetWindowPos(h, null, 0, 0, w, a - 1, quieta)
            usuario.SetWindowPos(h, null, 0, 0, w, a, quieta)
        } finally { dibujar(h, true) }
        ponerColores(ventana)
        usuario.RedrawWindow(h, null, null, DibujarYa or 0x4 or 0x80) // + ERASE | ALLCHILDREN
        true
    }.getOrDefault(false)

    /** false: no fue esta clase la que la puso en pantalla completa. */
    fun salir(ventana: Long): Boolean = runCatching {
        val a = antes.remove(ventana) ?: return false
        val h = Pointer(ventana)
        if (!usuario.IsWindow(h)) return true
        ponerLargo(h, Estilo, a.estilo)
        ponerLargo(h, EstiloExtra, a.estiloExtra)
        usuario.SetWindowPos(h, null, 0, 0, 0, 0, MarcoCambio or SinMover or SinTamano or SinOrden or SinOrdenDeDuenos or SinActivar)
        // la barra de título vuelve con su color (si no, asoma blanca)
        ponerColores(ventana)
        usuario.RedrawWindow(h, null, null, DibujarYa)
        true
    }.getOrDefault(false)

    /** Los colores van como 0xRRGGBB. */
    fun colores(ventana: Long, oscuro: Boolean, barra: Int, borde: Int, texto: Int): Boolean = runCatching {
        if (ventana == 0L || !usuario.IsWindow(Pointer(ventana))) return false
        colores[ventana] = Colores(oscuro, alReves(barra), alReves(borde), alReves(texto))
        ponerColores(ventana)
        true
    }.getOrDefault(false)

    /** COLORREF de Windows: 0x00BBGGRR. */
    private fun alReves(rgb: Int) = ((rgb and 0xFF) shl 16) or (rgb and 0xFF00) or ((rgb shr 16) and 0xFF)

    private fun ponerColores(ventana: Long) {
        val c = colores[ventana] ?: return
        val h = Pointer(ventana)
        fun poner(atributo: Int, v: Int): Int = dwm.DwmSetWindowAttribute(h, atributo, Memory(4).apply { setInt(0, v) }, 4)
        // Windows 11 tiene colores propios; en Windows 10 solo existe el modo oscuro (y antes de la 2004, con otro número)
        runCatching { if (poner(20, if (c.oscuro) 1 else 0) < 0) poner(19, if (c.oscuro) 1 else 0) }
        runCatching { poner(35, c.barra); poner(34, c.borde); poner(36, c.texto) }
    }
}
