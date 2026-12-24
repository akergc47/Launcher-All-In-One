@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.aio.juegos

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import com.aio.datos.Tienda
import com.aio.entrada.Boton
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.MapaEnfoque
import com.aio.prueba.enHiloUi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertTrue

/** La Biblioteca con 400 juegos y portadas de 600 × 900: cuánto tarda en abrir, en llenarse de portadas y en mover el enfoque. */
class RendimientoBibliotecaTest {
    private fun portadas(n: Int): List<File> {
        val dir = Files.createTempDirectory("aio-rendimiento").toFile()
        val azar = java.util.Random(7)
        return List(n) { i ->
            val s = org.jetbrains.skia.Surface.makeRasterN32Premul(600, 900)
            repeat(900) {
                val p = org.jetbrains.skia.Paint().apply { color = org.jetbrains.skia.Color.makeRGB(azar.nextInt(256), azar.nextInt(256), azar.nextInt(256)); isAntiAlias = true }
                s.canvas.drawCircle(azar.nextFloat() * 600, azar.nextFloat() * 900, 4f + azar.nextFloat() * 60, p)
            }
            File(dir, "$i.jpg").also { it.writeBytes(s.makeImageSnapshot().encodeToData(org.jetbrains.skia.EncodedImageFormat.JPEG, 88)!!.bytes); s.close() }
        }
    }

    @Test fun abrirLlenarYMover() {
        val archivos = portadas(120)
        val juegos = List(400) { i ->
            JuegoBiblioteca(id = "j$i", nombre = "Juego $i", tienda = Tienda.Steam, color = colorDe("j$i"), instalado = true, portada = archivos.getOrNull(i)?.path)
        }
        for (vuelta in listOf("la primera vez", "otra vez (AIO recién abierta)")) {
            com.aio.ui.olvidarImagenes()
            enHiloUi {
                val mapa = MapaEnfoque()
                var t = 0L
                val e = ImageComposeScene(1440, 810, Density(1.6f)) {
                    CompositionLocalProvider(LocalMapaEnfoque provides mapa) { Box(Modifier.fillMaxSize()) { BibliotecaJuegos(EstadoBiblioteca(), juegos, juegos.size) } }
                }
                try {
                    fun cuadro(): Long { t += 16_666_667L; val a = System.nanoTime(); e.render(t).close(); return System.nanoTime() - a }
                    val rt = Runtime.getRuntime()
                    val inicio = System.nanoTime()
                    val primero = cuadro() / 1_000_000
                    val segundos = List(12) { cuadro() / 1_000_000 }
                    // hasta que ya no llegan portadas: dos cuadros iguales separados
                    var quieto = 0; var antes = 0L; var lleno = 0L; var peor = 0L
                    while (quieto < 25 && System.nanoTime() - inicio < 60_000_000_000L) {
                        peor = maxOf(peor, cuadro())
                        val ahora = portadasVistas(e, t)
                        if (ahora == antes) quieto++ else { quieto = 0; antes = ahora; lleno = System.nanoTime() - inicio }
                        Thread.sleep(8)
                    }
                    mapa.enfocado = "juego:j0"; repeat(20) { cuadro() }
                    MedidorBiblioteca.celdas = 0
                    val movidas = List(40) { i -> mapa.mover(if (i % 8 < 7) Boton.Derecha else Boton.Abajo); val x = cuadro(); repeat(3) { cuadro() }; x }.sorted()
                    assertTrue(MedidorBiblioteca.celdas <= 40 * 3, "al mover el enfoque solo cambian la que lo deja y la que lo toma: ${MedidorBiblioteca.celdas} en 40 pasos")
                    System.gc()
                    println("REND $vuelta: primer cuadro $primero ms, siguientes $segundos ms, portadas a la vista en ${lleno / 1_000_000} ms (peor cuadro ${peor / 1_000_000} ms), mover: mediana ${movidas[20] / 100_000 / 10.0} ms, peor ${movidas.last() / 100_000 / 10.0} ms, nativa ${org.jetbrains.skia.impl.Stats.enabled} heap ${(rt.totalMemory() - rt.freeMemory()) / 1_048_576} MB, RSS ${rss()} MB")
                } finally { e.close() }
            }
        }
    }

    /** Solo cargar 60 portadas: enteras (como antes), reducidas la primera vez y reducidas con su copia en disco. */
    @Test fun cargarPortadas() {
        val archivos = portadas(60).map { it.path }
        fun medir(cargar: suspend (String) -> androidx.compose.ui.graphics.ImageBitmap?): Pair<Long, Long> {
            com.aio.ui.olvidarImagenes()
            val a = System.nanoTime()
            val l = kotlinx.coroutines.runBlocking { archivos.map { f -> async { cargar(f) } }.awaitAll() }
            return (System.nanoTime() - a) / 1_000_000 to l.sumOf { (it!!.width.toLong() * it.height * 4) } / 1_048_576
        }
        medir { com.aio.ui.cargarImagen(it) } // que la JVM caliente
        val antes = medir { com.aio.ui.cargarImagen(it) }
        val rapida = medir { com.aio.ui.cargarImagenRapida(it, 204, 289) }
        val primera = medir { com.aio.ui.cargarImagenEscalada(it, 204, 289) }
        val copia = medir { com.aio.ui.cargarImagenEscalada(it, 204, 289) }
        println("REND 60 portadas (ms, MB en memoria): enteras $antes, rápidas la primera vez $rapida, reducidas la primera vez $primera, con su copia en disco $copia")
        assertTrue(copia.first < primera.first && copia.second * 5 < antes.second)
    }

    private fun portadasVistas(e: ImageComposeScene, t: Long): Long {
        val img = e.render(t)
        val b = org.jetbrains.skia.Bitmap.makeFromImage(img)
        var h = 17L
        for (y in 100 until 800 step 23) for (x in 20 until 1430 step 23) h = h * 31 + b.getColor(x, y)
        b.close(); img.close()
        return h
    }

    private fun rss(): Long = runCatching { File("/proc/self/status").readLines().first { it.startsWith("VmRSS") }.filter { it.isDigit() }.toLong() / 1024 }.getOrDefault(0)
}
