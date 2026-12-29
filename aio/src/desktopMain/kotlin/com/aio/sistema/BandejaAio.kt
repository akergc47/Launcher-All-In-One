package com.aio.sistema

import com.aio.juegos.motor.WinEnv
import com.sun.jna.Native
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef
import java.awt.Color
import java.awt.Frame
import java.awt.Image
import java.awt.MenuItem
import java.awt.PopupMenu
import java.awt.RenderingHints
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.image.BufferedImage
import javax.imageio.ImageIO

/**
 * AIO en la bandeja del sistema mientras juegas. La ventana se minimiza como siempre y, si el ícono quedó puesto, además se quita de la barra
 * de tareas (SW_HIDE); Java sigue creyendo que solo está minimizada, y así regresa por el mismo camino de siempre, con su tamaño y su
 * pantalla completa. Sin bandeja (el modo Xbox de las portátiles, un Linux sin ella) se queda minimizada: nunca sin forma de volver.
 *
 * El ícono solo existe mientras AIO está escondido. Todo en el hilo de la interfaz.
 */
internal class BandejaAio(private val ventana: () -> Frame?, private val alSalir: () -> Unit) {
    private var icono: TrayIcon? = null
    private var escondida: Frame? = null

    val enBandeja: Boolean get() = icono != null

    fun esconder(alAbrir: () -> Unit) {
        val v = escondida ?: ventana() ?: return
        escondida = v
        val puesto = icono != null || poner(alAbrir)
        v.extendedState = v.extendedState or Frame.ICONIFIED
        if (puesto) mostrarEnWindows(v, SinMostrar)
    }

    fun mostrar() {
        val v = escondida ?: return
        escondida = null
        mostrarEnWindows(v, MinimizadaSinActivar)
        v.extendedState = v.extendedState and Frame.ICONIFIED.inv()
        v.toFront()
        runCatching { com.aio.juegos.motor.SystemActions.focusAwtWindow(v) }
        quitar()
    }

    fun quitar() {
        val i = icono ?: return
        icono = null
        runCatching { SystemTray.getSystemTray().remove(i) }
    }

    private fun poner(alAbrir: () -> Unit): Boolean = runCatching {
        if (!hayBandeja()) return false
        val menu = PopupMenu().apply {
            add(MenuItem("Abrir AIO").apply { addActionListener { alAbrir() } })
            add(MenuItem("Salir").apply { addActionListener { alSalir() } })
        }
        val i = TrayIcon(imagen(), "AIO · en pausa mientras juegas", menu).apply {
            isImageAutoSize = true
            addMouseListener(object : MouseAdapter() { override fun mouseClicked(e: MouseEvent) { if (e.button == MouseEvent.BUTTON1) alAbrir() } })
        }
        SystemTray.getSystemTray().add(i)
        icono = i
        true
    }.getOrDefault(false)

    private fun hayBandeja(): Boolean {
        if (!SystemTray.isSupported()) return false
        if (!WinEnv.isWindows) return true
        // Java en Windows dice siempre que sí: sin la barra de tareas no hay dónde ponerlo
        return !ModoXbox.activo() && runCatching { User32.INSTANCE.FindWindow("Shell_TrayWnd", null) != null }.getOrDefault(false)
    }

    private fun mostrarEnWindows(v: Frame, como: Int) {
        if (!WinEnv.isWindows || !v.isDisplayable) return
        runCatching { User32.INSTANCE.ShowWindow(WinDef.HWND(Native.getWindowPointer(v)), como) }
    }

    private fun imagen(): Image =
        runCatching { Thread.currentThread().contextClassLoader.getResourceAsStream("icons/aio-app-icon-32.png")?.use { ImageIO.read(it) } }.getOrNull()
            ?: BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB).also { b ->
                b.createGraphics().apply {
                    setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
                    color = Color(0x7C, 0x5C, 0xFF); fillRoundRect(4, 4, 24, 24, 8, 8); dispose()
                }
            }

    private companion object {
        const val SinMostrar = 0 // SW_HIDE
        const val MinimizadaSinActivar = 7 // SW_SHOWMINNOACTIVE
    }
}
