package com.aio.cine

import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import com.aio.datos.MotorCineMuestra
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.EventoEntrada
import com.aio.entrada.TipoEvento
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Mide qué tan fluido es Cine con cuadros de 16 ms, como FluidezCarruselTest con el Inicio: en cuántos cuadros se mueve lo que
 * se ve al cambiar de título y de fila (1 = salto) y cuántas veces se vuelven a componer las filas y las tarjetas; y con la
 * flecha mantenida, cuántos pasos da y si el movimiento es continuo. Queda en build/aio-medidas/fluidez-cine.txt.
 */
class FluidezCineTest {
    private val cuadroNs = 16_666_667L

    @AfterTest fun reloj() { relojCineMs = { System.nanoTime() / 1_000_000L } }

    private class Medida(val conMovimiento: Int, val cuadros: Int, val filas: Int, val tarjetas: Int, val peorMs: Double, val mediaMs: Double) {
        override fun toString() = "movimiento en $conMovimiento de $cuadros cuadros; composiciones de filas $filas, de tarjetas $tarjetas; dibujar un cuadro sin tarjeta de video: media %.1f ms, el peor %.1f ms".format(mediaMs, peorMs)
    }

    private fun EscenaCine.medir(cuadros: Int, enCuadro: (Int) -> Unit): Medida {
        fun huella(): Long {
            val px = escena.render(t).toComposeImageBitmap().toPixelMap(startX = 40, startY = 430, width = 900, height = 360)
            var h = 1125899906842597L
            for (y in 0 until px.height step 6) for (x in 0 until px.width step 5) h = 31 * h + px[x, y].hashCode()
            return h
        }
        var antes = huella()
        MedidorCine.reiniciar()
        var cambios = 0
        val tiempos = mutableListOf<Double>()
        repeat(cuadros) { i ->
            enCuadro(i)
            t += cuadroNs
            val a = System.nanoTime()
            escena.render(t)
            tiempos += (System.nanoTime() - a) / 1e6
            val h = huella()
            if (h != antes) cambios++
            antes = h
        }
        return Medida(cambios, cuadros, MedidorCine.filas, MedidorCine.tarjetas, tiempos.max(), tiempos.average())
    }

    private fun EscenaCine.bajar(b: Boton, tipo: TipoEvento) = d.enviar(EventoEntrada(b, tipo, Aparato.Control))

    @Test fun fluidezDeCine() {
        val imagenes = ImagenesMuestra(File(System.getProperty("aio.capturas") ?: "build/aio-capturas").resolve("muestra"))
        conCine(MotorCineMuestra(imagenes), vistaPrevia = false) {
            relojCineMs = { t / 1_000_000L }
            // que carguen las imágenes y se asiente todo
            repeat(60) { t += cuadroNs; escena.render(t); Thread.sleep(8) }
            boton(Boton.Abajo)
            t += 500_000_000L
            repeat(60) { t += cuadroNs; escena.render(t); Thread.sleep(8) }

            val toque = medir(36) { i -> if (i == 0) bajar(Boton.Derecha, TipoEvento.Pulsar); if (i == 1) bajar(Boton.Derecha, TipoEvento.Soltar) }
            t += 400_000_000L; repeat(10) { t += cuadroNs; escena.render(t) }
            val antes = foco.indice(foco.fila!!)
            // mantenida 1 s: el control repite cada 33 ms y Cine da un paso cada 110 ms o más
            val mantener = medir(80) { i ->
                if (i == 0) bajar(Boton.Derecha, TipoEvento.Pulsar)
                if (i in 1..59 && i % 2 == 0) bajar(Boton.Derecha, TipoEvento.Repetir)
                if (i == 60) bajar(Boton.Derecha, TipoEvento.Soltar)
            }
            val pasos = foco.indice(foco.fila!!) - antes
            t += 400_000_000L; repeat(10) { t += cuadroNs; escena.render(t) }
            val fila = medir(40) { i -> if (i == 0) bajar(Boton.Abajo, TipoEvento.Pulsar); if (i == 1) bajar(Boton.Abajo, TipoEvento.Soltar) }

            // la rejilla de Descubrir: una fila abajo
            estado.pestana = PestanaCine.Buscar
            repeat(30) { t += cuadroNs; escena.render(t); Thread.sleep(8) }
            foco.enfocar(FilasBuscar.Descubrir, 2)
            t += 500_000_000L
            repeat(40) { t += cuadroNs; escena.render(t); Thread.sleep(8) }
            val rejilla = medir(40) { i -> if (i == 0) bajar(Boton.Abajo, TipoEvento.Pulsar); if (i == 1) bajar(Boton.Abajo, TipoEvento.Soltar) }

            val texto = "Cine · cuadros de 16 ms\nUn toque →: $toque\nMantener → 1 s: $pasos pasos; $mantener\nBajar una fila: $fila\nBajar una fila en la rejilla de Descubrir: $rejilla\n"
            println(texto)
            File("build/aio-medidas").apply { mkdirs() }.resolve("fluidez-cine.txt").writeText(texto)
            assertTrue(toque.conMovimiento >= 8, "un toque se anima: $toque")
            assertTrue(toque.tarjetas <= 6, "solo se componen las tarjetas que cambian de enfoque y la que entra: $toque")
            assertTrue(toque.filas <= 4, "$toque")
            assertTrue(pasos in 6..10, "pasos al mantener 1 s: $pasos")
            assertTrue(mantener.conMovimiento >= 50, "el movimiento es continuo: $mantener")
            assertTrue(fila.conMovimiento >= 10, "bajar de fila se anima: $fila")
            assertTrue(rejilla.conMovimiento >= 8, "la rejilla se desplaza, no salta: $rejilla")
        }
    }
}
