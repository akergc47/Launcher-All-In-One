package com.aio.ui

import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Color
import org.jetbrains.skia.Image
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** El tamaño que se baja para cada lugar y que al reducir no se emborrone. */
class ImagenesNitidasTest {
    private fun t(tamano: String) = "https://image.tmdb.org/t/p/$tamano/abc.jpg"
    private fun m(clase: String, tamano: String) = "https://images.metahub.space/$clase/$tamano/tt1160419/img"

    @Test fun tmdbSegunLosPixeles() {
        assertEquals(t("w300"), direccionNitida(t("original"), 210, 315), "un póster en 1080p no necesita el original")
        assertEquals(t("w300"), direccionNitida(t("w185"), 280, 420), "en 1600p")
        assertEquals(t("w780"), direccionNitida(t("w500"), 613, 920), "el póster grande de la ficha")
        assertEquals(t("w780"), direccionNitida(t("w300"), 747, 420), "la tarjeta abierta")
        assertEquals(t("original"), direccionNitida(t("w780"), 1920, 1080), "el fondo a pantalla completa")
        assertEquals(t("w1280"), direccionNitida(t("w500"), 1280, 720))
        assertEquals("https://image.tmdb.org/t/p/w500/logo.png", direccionNitida("https://image.tmdb.org/t/p/w300/logo.svg", 480, 160))
    }

    @Test fun cinemetaSegunLosPixeles() {
        assertEquals(m("poster", "small"), direccionNitida(m("poster", "small"), 210, 315))
        assertEquals(m("poster", "medium"), direccionNitida(m("poster", "small"), 460, 690))
        assertEquals(m("poster", "large"), direccionNitida(m("poster", "small"), 613, 920))
        assertEquals(m("background", "medium"), direccionNitida(m("background", "small"), 1920, 1080))
    }

    @Test fun caratulasDeYouTubeMusicSegunLosPixeles() {
        val g = "https://lh3.googleusercontent.com/abc=w120-h120-l90-rj"
        assertEquals("https://lh3.googleusercontent.com/abc=w544-h544-l90-rj", direccionNitida(g, 340, 340), "la portada junto a la letra en 1080p")
        assertEquals("https://lh3.googleusercontent.com/abc=w720-h720-l90-rj", direccionNitida(g, 570, 570), "la grande en 1600p")
        assertEquals("https://lh3.googleusercontent.com/abc=w120-h120-l90-rj", direccionNitida("https://lh3.googleusercontent.com/abc=w544-h544-l90-rj", 60, 60), "en una fila, la chica")
        assertEquals("https://yt3.ggpht.com/xyz=s226-c-k-c0x00ffffff-no-rj", direccionNitida("https://yt3.ggpht.com/xyz=s88-c-k-c0x00ffffff-no-rj", 220, 220), "el artista")
        assertEquals("https://lh3.googleusercontent.com/abc=w120-h120-l90-rj", direccionMini(g, 340, 340), "la de las listas mientras baja")
        assertNull(direccionMini(g, 150, 150), "ya es chica")
    }

    @Test fun miniaturasDeVideoEnCuadroSinBarras() {
        val v = "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg?sqp=-oaymwEj&rs=AOn4CL"
        assertEquals("https://i.ytimg.com/vi/dQw4w9WgXcQ/hq720.jpg", direccionNitida(v, 340, 340))
        assertEquals("https://i.ytimg.com/vi/dQw4w9WgXcQ/mqdefault.jpg", direccionNitida(v, 60, 60))
        assertEquals(v, direccionNitida(v, 480, 270), "en cajas apaisadas (tráileres de Cine) no cambia")
        assertEquals("https://i.ytimg.com/vi/dQw4w9WgXcQ/mqdefault.jpg", direccionMini(v, 340, 340))
    }

    @Test fun lasDemasNoCambian() {
        val u = "https://ejemplo.com/poster.jpg"
        assertEquals(u, direccionNitida(u, 210, 315)); assertNull(direccionMini(u, 210, 315))
    }

    @Test fun laChicaMientrasBaja() {
        assertEquals(t("w780"), direccionMini(t("w1280"), 1920, 1080))
        assertEquals(t("w92"), direccionMini(t("w500"), 210, 315))
        assertEquals(m("background", "small"), direccionMini(m("background", "medium"), 1920, 1080))
        assertNull(direccionMini(m("poster", "small"), 210, 315), "ya es la chica")
    }

    /**
     * Ondas de varios tamaños reducidas como un póster (de 500 a 210) y como un fondo: lo que queda de su contraste. Se compara
     * con el filtro de antes, los mipmaps.
     */
    @Test fun reducirConservaElDetalle() {
        fun ondas(periodo: Double, w: Int): Image {
            val b = Bitmap().apply { allocPixels(org.jetbrains.skia.ImageInfo.makeN32Premul(w, 60)) }
            val px = ByteArray(w * 60 * 4)
            for (y in 0 until 60) for (x in 0 until w) {
                val v = (127.5 + 127.5 * kotlin.math.sin(2 * Math.PI * x / periodo)).toInt().toByte()
                val i = (y * w + x) * 4; px[i] = v; px[i + 1] = v; px[i + 2] = v; px[i + 3] = -1
            }
            b.installPixels(px)
            return Image.makeFromBitmap(b)
        }
        fun contraste(i: Image): Double {
            val b = Bitmap.makeFromImage(i)
            val v = (20 until i.width - 20).map { x -> Color.getR(b.getColor(x, i.height / 2)).toDouble() }
            val media = v.average()
            return kotlin.math.sqrt(v.sumOf { (it - media) * (it - media) } / v.size) / (127.5 / kotlin.math.sqrt(2.0))
        }
        val medidas = StringBuilder()
        var suma = 0.0; var sumaAntes = 0.0
        for ((de, a) in listOf(500 to 210, 780 to 460, 1280 to 747, 500 to 157)) for (enSalida in listOf(3.0, 4.0, 6.0)) {
            val original = ondas(enSalida * de / a, de)
            val nueva = contraste(reescalar(original, Rect.makeWH(de.toFloat(), 60f), a, 60 * a / de))
            val d = Surface.makeRasterN32Premul(a, 60 * a / de)
            d.canvas.drawImageRect(original, Rect.makeWH(de.toFloat(), 60f), Rect.makeWH(a.toFloat(), d.height.toFloat()), org.jetbrains.skia.FilterMipmap(org.jetbrains.skia.FilterMode.LINEAR, org.jetbrains.skia.MipmapMode.LINEAR), null, true)
            val antes = contraste(d.makeImageSnapshot())
            suma += nueva; sumaAntes += antes
            assertTrue(nueva > antes - 0.02, "$de → $a, $enSalida px: $nueva, antes $antes")
            medidas.append("$de → $a, ondas de $enSalida px: %.2f (antes %.2f)\n".format(nueva, antes))
        }
        java.io.File("build/aio-medidas/nitidez.txt").apply { parentFile.mkdirs() }.writeText(medidas.toString())
        assertTrue(suma > sumaAntes, medidas.toString())
    }

    @Test fun nuncaAgranda() {
        val i = Surface.makeRasterN32Premul(100, 150).makeImageSnapshot()
        val r = reescalar(i, Rect.makeWH(100f, 150f), 210, 315)
        assertEquals(100 to 150, r.width to r.height)
    }
}
