package com.aio.cine

import com.aio.datos.MotorCineMuestra
import java.awt.Color
import java.awt.Font
import java.awt.GradientPaint
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.geom.Ellipse2D
import java.awt.geom.Path2D
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.random.Random

/** Le pone a lo de muestra pósteres, fondos y fotos dibujados aquí (paisajes de su color), para las capturas. */
internal class ImagenesMuestra(private val carpeta: File) : MotorCineMuestra.Vestir() {
    init { carpeta.mkdirs() }

    private fun archivo(nombre: String, ancho: Int, alto: Int, dibujar: (Graphics2D) -> Unit): String {
        val f = carpeta.resolve(nombre.replace(Regex("[^A-Za-z0-9_-]"), "_") + ".png")
        if (!f.isFile) {
            val b = BufferedImage(ancho, alto, BufferedImage.TYPE_INT_RGB)
            val g = b.createGraphics()
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
            dibujar(g)
            g.dispose()
            ImageIO.write(b, "png", f)
        }
        return f.absolutePath
    }

    private fun mezcla(c: Int, con: Int, a: Float): Color {
        fun k(d: Int) = (((c shr d) and 255) * (1 - a) + ((con shr d) and 255) * a).toInt()
        return Color(k(16), k(8), k(0))
    }

    private fun Graphics2D.cielo(w: Float, h: Float, arriba: Color, abajo: Color) { paint = GradientPaint(0f, 0f, arriba, 0f, h, abajo); fillRect(0, 0, w.toInt(), h.toInt()) }

    /** Un cielo con su sol y tres filas de cerros. */
    private fun paisaje(g: Graphics2D, color: Int, w: Float, h: Float, semilla: Int) {
        val r = Random(semilla)
        g.cielo(w, h, mezcla(color, -1, 0.35f), mezcla(color, 0, 0.5f))
        val d = minOf(w, h) * 0.26f
        g.color = mezcla(color, 0xFFE9C0, 0.75f)
        g.fill(Ellipse2D.Float(w * (0.45f + r.nextFloat() * 0.3f), h * 0.18f, d, d))
        for (n in 1..3) {
            val p = Path2D.Float().apply { moveTo(0f, h) }
            var x = 0f
            while (x <= w * 1.1f) { p.lineTo(x, h * (0.42f + n * 0.13f) - r.nextFloat() * h * 0.12f); x += w / 7 }
            p.lineTo(w, h); p.closePath()
            g.color = mezcla(color, 0x05060A, 0.25f + n * 0.2f)
            g.fill(p)
        }
    }

    private fun nombre(g: Graphics2D, t: String, w: Float, y: Float, tam: Int) {
        g.font = Font(Font.SANS_SERIF, Font.BOLD, tam)
        val m = g.fontMetrics
        val lineas = mutableListOf("")
        t.uppercase().split(' ').forEach { p -> val j = (lineas.last() + " " + p).trim(); if (m.stringWidth(j) > w * 0.86f && lineas.last().isNotEmpty()) lineas += p else lineas[lineas.lastIndex] = j }
        g.color = Color.WHITE
        lineas.forEachIndexed { i, l -> g.drawString(l, (w - m.stringWidth(l)) / 2, y - (lineas.size - 1 - i) * tam * 1.05f) }
    }

    fun poster(id: String, titulo: String, color: Int) = archivo("p_$id", 420, 630) { c -> paisaje(c, color, 420f, 630f, id.hashCode()); nombre(c, titulo, 420f, 570f, 46) }
    fun fondo(id: String, color: Int) = archivo("f_$id", 1280, 720) { c -> paisaje(c, color, 1280f, 720f, id.hashCode() + 1) }

    override fun titulo(t: TituloCine): TituloCine {
        val c = (t.color ?: 0xFF2E3F6B).toInt()
        return t.copy(poster = poster(t.id, t.nombre, c), fondo = fondo(t.id, c))
    }

    override fun carpeta(c: CarpetaCine): CarpetaCine {
        val k = (c.color ?: 0xFF2E3F6B).toInt()
        return c.copy(portada = archivo("c_${c.id}", 640, 360) { g -> g.cielo(640f, 360f, mezcla(k, -1, 0.15f), mezcla(k, 0, 0.5f)); nombre(g, c.titulo, 640f, 200f, 64) })
    }

    override fun persona(p: PersonaCine): PersonaCine {
        val k = (p.color ?: 0xFF4A3A2E).toInt()
        return p.copy(foto = archivo("x_${p.nombre}", 360, 480) { g ->
            g.cielo(360f, 480f, mezcla(k, -1, 0.4f), mezcla(k, 0, 0f))
            g.color = mezcla(k, 0, 0.5f)
            g.fill(Ellipse2D.Float(20f, 290f, 320f, 320f))
            g.color = mezcla(0xD9A47A, k, 0.25f)
            g.fill(Ellipse2D.Float(96f, 106f, 168f, 190f))
        })
    }

    override fun episodio(e: EpisodioCine): EpisodioCine = e.copy(miniatura = fondo("e_${e.videoId}", (e.color ?: 0xFF2E4A3A).toInt()))
}
