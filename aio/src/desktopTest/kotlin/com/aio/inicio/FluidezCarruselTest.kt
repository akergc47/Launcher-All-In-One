@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.aio.inicio

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.unit.Density
import com.aio.app.AppAio
import com.aio.app.EstadoAio
import com.aio.prueba.enHiloUi
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Mide qué tan fluido es el carrusel del Inicio, con la app entera sin ventana (cuadros de 16 ms):
 * - un toque a la derecha: en cuántos cuadros se mueven las portadas de los lados (1 = salto) y cuántas veces se
 *   volvieron a componer el carrusel y sus portadas;
 * - la flecha mantenida 1 s (repetición del teclado de Windows: cada 33 ms): cuántos pasos dio, en cuántos cuadros
 *   hubo movimiento y las composiciones.
 * El resultado queda en build/aio-medidas/fluidez-carrusel.txt (y en la consola).
 */
class FluidezCarruselTest {
    private val cuadroNs = 16_666_667L

    private class Medida(val cuadrosConMovimiento: Int, val cuadros: Int, val composiciones: Int, val portadas: Int, val pasos: Int)

    /** Huella de la franja de las portadas de la izquierda (lo que se mueve al cambiar de juego). */
    private fun franja(e: ImageComposeScene, t: Long): Long {
        val img = e.render(t)
        val px = img.toComposeImageBitmap().toPixelMap(startX = 60, startY = 300, width = 480, height = 240)
        var h = 1125899906842597L
        for (y in 0 until px.height step 3) for (x in 0 until px.width step 3) h = 31 * h + px[x, y].hashCode()
        return h
    }

    /** El tiempo de la escena (ns): también es el reloj del ritmo de repetición del carrusel. */
    private var tEscena = 0L

    private fun medir(estado: EstadoAio, e: ImageComposeScene, inicio: Long, cuadros: Int, enCuadro: (Int) -> Unit): Pair<Medida, Long> {
        var t = inicio
        var antes = franja(e, t)
        val enfocadoAntes = estado.enfocadoInicio
        MedidorCarrusel.reiniciar()
        var cambios = 0
        repeat(cuadros) { i ->
            tEscena = t
            enCuadro(i)
            t += cuadroNs
            val h = franja(e, t)
            if (h != antes) cambios++
            antes = h
        }
        return Medida(cambios, cuadros, MedidorCarrusel.composiciones, MedidorCarrusel.portadas, estado.enfocadoInicio - enfocadoAntes) to t
    }

    @Test fun fluidezDelCarrusel() = enHiloUi {
        val estado = EstadoAio(persistir = false)
        val e = ImageComposeScene(1440, 810, Density(1f)) {
            CompositionLocalProvider { AppAio(cine = com.aio.datos.MotorCineMuestra(), abrirEnlace = {}, estado = estado) }
        }
        com.aio.app.relojCarruselMs = { tEscena / 1_000_000L }
        try {
            var t = 0L
            e.render(t)
            // que todo se asiente (entradas, imágenes)
            repeat(60) { t += cuadroNs; e.render(t) }
            // un toque a la derecha
            val (toque, t2) = medir(estado, e, t, 40) { i ->
                if (i == 0) e.sendKeyEvent(KeyEvent(Key.DirectionRight, KeyEventType.KeyDown))
                if (i == 1) e.sendKeyEvent(KeyEvent(Key.DirectionRight, KeyEventType.KeyUp))
            }
            t = t2
            repeat(30) { t += cuadroNs; e.render(t) }
            // mantener 1 s (KeyDown cada 33 ms, como la repetición de Windows) y soltar; luego 30 cuadros más
            val (mantener, _) = medir(estado, e, t, 90) { i ->
                if (i < 60 && i % 2 == 0) e.sendKeyEvent(KeyEvent(Key.DirectionRight, KeyEventType.KeyDown))
                if (i == 60) e.sendKeyEvent(KeyEvent(Key.DirectionRight, KeyEventType.KeyUp))
            }
            val texto = buildString {
                appendLine("Carrusel del Inicio · cuadros de 16 ms")
                appendLine("Un toque →: movimiento en ${toque.cuadrosConMovimiento} de ${toque.cuadros} cuadros; " +
                    "composiciones del carrusel ${toque.composiciones}, de portadas ${toque.portadas}; pasos ${toque.pasos}")
                appendLine("Mantener → 1 s: ${mantener.pasos} pasos; movimiento en ${mantener.cuadrosConMovimiento} de ${mantener.cuadros} cuadros; " +
                    "composiciones del carrusel ${mantener.composiciones}, de portadas ${mantener.portadas}")
            }
            println(texto)
            File("build/aio-medidas").apply { mkdirs() }.resolve("fluidez-carrusel.txt").writeText(texto)
            ultimo = Resultado(toque.cuadrosConMovimiento, toque.composiciones, toque.portadas, mantener.pasos, mantener.cuadrosConMovimiento, mantener.composiciones)
            // un toque se anima (no salta) y solo se vuelven a componer el carrusel y las portadas que cambian
            assertTrue(toque.cuadrosConMovimiento >= 8, "un toque se mueve en varios cuadros: ${toque.cuadrosConMovimiento}")
            assertTrue(toque.composiciones <= 2, "composiciones del carrusel por toque: ${toque.composiciones}")
            assertTrue(toque.portadas <= 4, "portadas compuestas por toque (las dos que cambian de enfoque y la que entra): ${toque.portadas}")
            // mantener 1 s: un paso cada ~132 ms (la repetición medida) y movimiento continuo
            assertTrue(mantener.pasos in 6..10, "pasos al mantener 1 s: ${mantener.pasos}")
            assertTrue(mantener.cuadrosConMovimiento >= 55, "cuadros con movimiento al mantener: ${mantener.cuadrosConMovimiento}")
        } finally {
            e.close()
            com.aio.app.relojCarruselMs = { System.nanoTime() / 1_000_000L }
        }
    }

    companion object {
        /** Lo último medido (para revisarlo desde otras pruebas). */
        internal class Resultado(val cuadrosToque: Int, val composicionesToque: Int, val portadasToque: Int, val pasosMantener: Int, val cuadrosMantener: Int, val composicionesMantener: Int)
        internal var ultimo: Resultado? = null
    }
}
