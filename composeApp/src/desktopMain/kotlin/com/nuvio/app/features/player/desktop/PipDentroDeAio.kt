package com.nuvio.app.features.player.desktop

import com.sun.jna.Pointer
import java.awt.BorderLayout
import java.awt.Color
import java.awt.Component
import java.awt.Panel
import java.awt.Rectangle
import java.awt.Window
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import javax.swing.JLayeredPane
import javax.swing.RootPaneContainer
import kotlin.math.roundToInt

/**
 * AIO: dónde va la imagen en imagen dentro de la ventana de AIO. [esquina]: 0 arriba a la izquierda, 1 arriba a la derecha,
 * 2 abajo a la izquierda, 3 abajo a la derecha. [tamano]: el lugar en [Anchos]. Si se arrastró, [suelta] es su centro (de 0
 * a 1 del ancho y del alto) y manda sobre la esquina.
 */
internal data class LugarPip(val esquina: Int = 3, val tamano: Int = 1, val suelta: Pair<Float, Float>? = null) {
    fun conTamano(paso: Int) = copy(tamano = (tamano + paso).coerceIn(0, Anchos.lastIndex))
    fun enEsquina(e: Int) = copy(esquina = e.coerceIn(0, 3), suelta = null)

    /** Su lugar en un área de [ancho] × [alto] con un video de forma [forma]; [abajo]: lo que ocupan las indicaciones de botones. */
    fun en(ancho: Int, alto: Int, forma: Float, abajo: Int): Rectangle {
        val f = if (forma.isFinite() && forma > 0f) forma else 16f / 9f
        val lado = minOf(Orilla, ancho / 20)
        // nunca más alta que media ventana, aunque el video sea vertical
        val w = minOf(maxOf(ancho * Anchos[tamano], 200f), alto * 0.5f * f, (ancho - 2 * lado).toFloat()).coerceAtLeast(1f)
        val h = (w / f).roundToInt().coerceAtLeast(1)
        val wi = w.roundToInt()
        val maxX = (ancho - wi).coerceAtLeast(0)
        val maxY = (alto - h).coerceAtLeast(0)
        suelta?.let { (cx, cy) ->
            return Rectangle((cx * ancho - w / 2).roundToInt().coerceIn(0, maxX), (cy * alto - h / 2f).roundToInt().coerceIn(0, maxY), wi, h)
        }
        val x = if (esquina % 2 == 0) lado else ancho - wi - lado
        val y = if (esquina < 2) lado else alto - h - abajo
        return Rectangle(x.coerceIn(0, maxX), y.coerceIn(0, maxY), wi, h)
    }

    companion object {
        /** Los tamaños, en parte del ancho de la ventana. */
        val Anchos = listOf(0.22f, 0.30f, 0.38f, 0.46f)
        const val Orilla = 24
    }
}

/**
 * AIO: ¿el sistema dejó la ventana pequeña como se pidió? En pantalla completa de Xbox la agranda, la esconde o la manda atrás:
 * entonces no sirve y la película pasa a la ventana de AIO.
 */
internal fun pipFueraDeLugar(pedido: Rectangle, real: Rectangle, pantalla: Rectangle, visible: Boolean, oculta: Boolean): Boolean =
    !visible || oculta || !pantalla.intersects(real) ||
        real.width > pedido.width * 1.5 || real.height > pedido.height * 1.5 ||
        real.width >= pantalla.width * 0.9 || real.height >= pantalla.height * 0.9

/** AIO: la imagen en imagen como una capa de la ventana de AIO (sin abrir otra ventana). */
internal class PipDentroDeAio(private val duena: Window, private val forma: () -> Float, private val abajo: () -> Int, private val alCambiar: () -> Unit) {
    private val capas: JLayeredPane = (duena as RootPaneContainer).layeredPane
    /** Con ventana nativa propia: el video de mpv se cuelga de aquí, como hace a pantalla completa. */
    val panel: Component = Panel(BorderLayout()).apply { background = Color.BLACK; isFocusable = false }
    private val alRedimensionar = object : ComponentAdapter() { override fun componentResized(e: ComponentEvent) = acomodar() }

    var lugar = ultimo
        private set

    fun mostrar(): Boolean {
        capas.add(panel, JLayeredPane.DRAG_LAYER, 0)
        capas.addComponentListener(alRedimensionar)
        acomodar()
        if (panel.isDisplayable) sinFoco(panel)
        return panel.isDisplayable
    }

    fun poner(l: LugarPip) { lugar = l; ultimo = l; acomodar() }

    fun acomodar() {
        val b = lugar.en(capas.width, capas.height, forma(), abajo())
        if (panel.bounds == b) return
        panel.bounds = b
        panel.validate()
        alCambiar()
    }

    /** La lleva con el dedo o el mouse: [dx] y [dy] en píxeles de la ventana. */
    fun arrastrar(dx: Int, dy: Int) {
        if (capas.width <= 0 || capas.height <= 0) return
        val b = panel.bounds
        val cx = (b.centerX + dx).coerceIn(b.width / 2.0, maxOf(b.width / 2.0, capas.width - b.width / 2.0))
        val cy = (b.centerY + dy).coerceIn(b.height / 2.0, maxOf(b.height / 2.0, capas.height - b.height / 2.0))
        poner(lugar.copy(suelta = (cx / capas.width).toFloat() to (cy / capas.height).toFloat()))
    }

    fun quitar() {
        capas.removeComponentListener(alRedimensionar)
        val b = panel.bounds
        capas.remove(panel)
        capas.repaint(b.x, b.y, b.width, b.height)
    }

    companion object {
        /** La próxima sale donde la dejaste. */
        private var ultimo = LugarPip()

        /** El puente nativo le da el foco del teclado al video al moverlo: aquí no, el teclado sigue siendo de AIO. */
        private fun sinFoco(c: Component) {
            if (DesktopHostOs.current != DesktopHostOs.WINDOWS) return
            runCatching {
                val ventana = Pointer(AwtNativeViewResolver.resolveNativeViewPointer(c))
                com.sun.jna.NativeLibrary.getInstance("user32").getFunction("SetPropW").invokeInt(arrayOf(ventana, com.sun.jna.WString("AioSinFoco"), Pointer(1)))
            }
        }

        /** Windows escondió la ventana sin decirlo («cloaked»): sigue «visible» pero no se ve. */
        fun ocultaPorWindows(v: Window): Boolean {
            if (DesktopHostOs.current != DesktopHostOs.WINDOWS) return false
            return runCatching {
                val r = com.sun.jna.ptr.IntByReference()
                val ventana = Pointer(AwtNativeViewResolver.resolveNativeViewPointer(v))
                com.sun.jna.NativeLibrary.getInstance("dwmapi").getFunction("DwmGetWindowAttribute").invokeInt(arrayOf(ventana, 14, r, 4)) == 0 && r.value != 0
            }.getOrDefault(false)
        }
    }
}
