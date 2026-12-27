package com.aio.cine.nuvio

import com.aio.cine.reproductor.LugarImagenEnImagen
import com.nuvio.app.features.player.desktop.LugarPip
import com.nuvio.app.features.player.desktop.PipDentroDeAio
import com.nuvio.app.features.player.desktop.pipFueraDeLugar
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import javax.swing.JFrame
import javax.swing.SwingUtilities
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** La imagen en imagen dentro de la ventana de AIO (modo Xbox): dónde queda, cuándo se usa y que la ventana la lleve encima. */
class PipDentroTest {
    private val forma = 16f / 9f

    @Test fun enAutomaticoSoloVaDentroEnModoXbox() {
        assertTrue(LugarImagenEnImagen.Automatico.dentro { true }); assertFalse(LugarImagenEnImagen.Automatico.dentro { false })
        assertTrue(LugarImagenEnImagen.Dentro.dentro { false }); assertFalse(LugarImagenEnImagen.Ventana.dentro { true })
    }

    @Test fun cadaEsquinaYTamanoCabeEnteroYConLaFormaDelVideo() {
        for ((w, h) in listOf(1920 to 1080, 1707 to 1067, 1280 to 800, 960 to 540)) for (f in listOf(forma, 2.39f, 4f / 3, 9f / 16)) for (e in 0..3) for (t in LugarPip.Anchos.indices) {
            val r = LugarPip(e, t).en(w, h, f, 50)
            assertTrue(Rectangle(0, 0, w, h).contains(r), "$w x $h, $f, esquina $e: $r")
            assertTrue(abs(r.width.toFloat() / r.height / f - 1) < 0.03, "$r y $f")
            assertEquals(e % 2 == 1, r.centerX > w / 2, "$r"); assertEquals(e >= 2, r.centerY > h / 2, "$r")
        }
        assertTrue(LugarPip(3).en(1920, 1080, forma, 60).maxY <= 1080 - 60, "deja ver las indicaciones de abajo")
    }

    @Test fun elTamanoTieneTopeYUnaEsquinaOlvidaElArrastre() {
        assertEquals(LugarPip.Anchos.lastIndex, (0..9).fold(LugarPip()) { l, _ -> l.conTamano(1) }.tamano)
        assertEquals(0, (0..9).fold(LugarPip()) { l, _ -> l.conTamano(-1) }.tamano)
        val suelta = LugarPip(suelta = 0.5f to 0.5f)
        val r = suelta.en(1920, 1080, forma, 50)
        assertEquals(960.0, r.centerX, 2.0); assertEquals(540.0, r.centerY, 2.0)
        assertEquals(null, suelta.enEsquina(0).suelta)
        assertTrue(Rectangle(0, 0, 1920, 1080).contains(LugarPip(suelta = 1f to 1f).en(1920, 1080, forma, 50)))
    }

    @Test fun seDaCuentaSiWindowsNoDejoLaVentanaEnSuLugar() {
        val pantalla = Rectangle(0, 0, 1920, 1200); val pedido = Rectangle(1416, 800, 480, 270)
        assertFalse(pipFueraDeLugar(pedido, pedido, pantalla, visible = true, oculta = false))
        assertTrue(pipFueraDeLugar(pedido, pantalla, pantalla, visible = true, oculta = false), "la agrandó")
        assertTrue(pipFueraDeLugar(pedido, pedido, pantalla, visible = true, oculta = true), "la escondió")
        assertTrue(pipFueraDeLugar(pedido, pedido, pantalla, visible = false, oculta = false))
        assertTrue(pipFueraDeLugar(pedido, Rectangle(5000, 0, 480, 270), pantalla, visible = true, oculta = false))
    }

    @Test fun laVentanaDeAioLaLlevaEncimaYLaSigueAlCambiarDeTamano() {
        if (GraphicsEnvironment.isHeadless()) return println("sin pantalla: no se abrió una ventana")
        lateinit var v: JFrame; lateinit var p: PipDentroDeAio
        var cambios = 0
        SwingUtilities.invokeAndWait {
            v = JFrame("AIO").apply { isUndecorated = true; setSize(1000, 600); isVisible = true }
            p = PipDentroDeAio(v, { forma }, { 40 }) { cambios++ }
            assertTrue(p.mostrar(), "tiene su propia ventana nativa, de donde cuelga el video")
            p.poner(LugarPip(3, 1))
        }
        try {
            SwingUtilities.invokeAndWait {
                assertTrue(p.panel.isShowing); assertEquals(0, v.layeredPane.getComponentZOrder(p.panel), "encima de todo lo de AIO")
                assertEquals(LugarPip(3, 1).en(v.layeredPane.width, v.layeredPane.height, forma, 40), p.panel.bounds)
                val x = p.panel.x; p.arrastrar(-50, -20); assertTrue(abs(x - 50 - p.panel.x) <= 1, "${p.panel.bounds}")
                p.arrastrar(-5000, -5000); assertEquals(0, p.panel.x); assertEquals(0, p.panel.y)
                p.poner(LugarPip(3, 1)); v.setSize(800, 500); v.validate()
            }
            Thread.sleep(300)
            SwingUtilities.invokeAndWait { assertEquals(LugarPip(3, 1).en(v.layeredPane.width, v.layeredPane.height, forma, 40), p.panel.bounds); assertTrue(cambios >= 3); p.quitar(); assertFalse(p.panel.isShowing) }
        } finally { SwingUtilities.invokeAndWait { v.dispose() } }
    }
}
