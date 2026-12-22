package com.aio.video

import com.aio.cine.reproductor.RecorteAutomatico
import java.io.File
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import javax.imageio.ImageIO
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Las miniaturas del reproductor de Cine con libmpv y ffmpeg de verdad (si esta máquina no los tiene, no hace nada): un video
 * con franjas negras dibujadas cuyo color cambia a la mitad.
 */
class CuadrosVideoTest {
    private val carpeta: File = createTempDirectory("aio-cuadros").toFile()

    @AfterTest fun limpiar() { carpeta.deleteRecursively() }

    private fun video(): File? {
        val f = File(carpeta, "peli, con coma.mp4")
        val filtro = "color=red:640x270:d=10:r=25[a];color=blue:640x270:d=10:r=25[b];[a][b]concat,pad=640:360:0:45:black"
        val ok = runCatching {
            ProcessBuilder("ffmpeg", "-y", "-v", "quiet", "-f", "lavfi", "-i", filtro, "-c:v", "libx264", "-g", "25", "-pix_fmt", "yuv420p", f.absolutePath).start().waitFor() == 0
        }.getOrDefault(false)
        return f.takeIf { ok && it.length() > 0 }
    }

    private fun hayLibreria() = VideoMpv({ null }, mapOf("ao" to "null")).run { disponible.also { cerrar() } }

    @Test fun sacaElCuadroPedidoYLasFranjasSeEncuentran() {
        if (!hayLibreria()) return println("sin libmpv: no se prueba")
        val f = video() ?: return println("sin ffmpeg: no se prueba")
        val c = CuadrosVideo({ null }, File(carpeta, "salida"))
        try {
            c.poner(f.absolutePath, emptyList())
            val llegan = LinkedBlockingQueue<Pair<String, File?>>()
            c.pedir("a", 3_000) { llegan += "a" to it }
            val (_, a) = assertNotNull(llegan.poll(25, TimeUnit.SECONDS), "llega la miniatura")
            val roja = ImageIO.read(assertNotNull(a))
            assertEquals(CuadrosVideo.Ancho, roja.width)
            val rgb = roja.getRGB(240, 135)
            assertTrue((rgb shr 16 and 255) > 150 && (rgb and 255) < 90, "a los 3 s es rojo: ${rgb.toString(16)}")
            c.pedir("b", 15_000) { llegan += "b" to it }
            val azul = ImageIO.read(assertNotNull(assertNotNull(llegan.poll(10, TimeUnit.SECONDS)).second))
            assertTrue((azul.getRGB(240, 135) and 255) > 150, "a los 15 s es azul")
            val r = assertNotNull(RecorteAutomatico.calcular(listOf(roja, azul), 640, 360))
            // los colores puros se corren un poco al reducir y comprimir la miniatura
            assertTrue(r.y in 40..50, "las franjas de 45 puntos: $r")
        } finally { c.cerrar() }
    }

    @Test fun soloCuentaLoUltimoPedidoConLaMismaClaveYUnaFuenteQueNoAbreContestaQueNo() {
        if (!hayLibreria()) return println("sin libmpv: no se prueba")
        val c = CuadrosVideo({ null }, File(carpeta, "salida"))
        try {
            c.pedir("nada", 0) { error("sin fuente no se pide nada") }
            c.poner(File(carpeta, "no-existe.mkv").absolutePath, emptyList())
            val llegan = LinkedBlockingQueue<Pair<Int, File?>>()
            repeat(4) { i -> c.pedir("vista", i * 1000L) { llegan += i to it } }
            val vistos = buildList<Pair<Int, File?>> { while (lastOrNull()?.first != 3) add(llegan.poll(25, TimeUnit.SECONDS) ?: break) }
            assertTrue(vistos.all { it.second == null }, "$vistos")
            assertEquals(3, vistos.last().first)
            assertTrue(vistos.size <= 2, "los de en medio se olvidan: $vistos")
        } finally { c.cerrar() }
    }
}
