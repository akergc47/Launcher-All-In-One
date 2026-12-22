package com.aio.cine

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.aio.datos.MotorCineMuestra
import com.aio.entrada.Boton
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Surface
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** El tráiler dentro del póster que se abre: empieza con la tarjeta, nunca antes, y uno a la vez. */
class TrailerTarjetaTest {
    private val abiertos = AtomicInteger()
    private val maximo = AtomicInteger()

    private inner class Falso(private val tardaMs: Long = 0) : VideoTarjeta {
        var corrioEn = 0L; var cerrado = false; var abierto: String? = null; var medida: Pair<Int, Int>? = null
        private var desde = 0L
        override fun abrir(url: String, ancho: Int, alto: Int): Boolean {
            abierto = url; medida = ancho to alto; desde = System.nanoTime()
            maximo.accumulateAndGet(abiertos.incrementAndGet(), ::maxOf)
            return true
        }
        override val listo get() = (System.nanoTime() - desde) / 1_000_000 >= tardaMs
        override val acabado get() = false
        override val posicionMs get() = if (corrioEn == 0L) 0L else (System.nanoTime() - corrioEn) / 1_000_000
        override val cuadro: ImageBitmap = Surface.makeRasterN32Premul(560, 315).let { s ->
            s.canvas.clear(0xFF104C7A.toInt()); s.canvas.drawRect(Rect.makeXYWH(200f, 60f, 160f, 160f), Paint().apply { color = 0xFFFFC857.toInt() })
            s.makeImageSnapshot().toComposeImageBitmap()
        }
        override fun correr() { corrioEn = System.nanoTime() }
        override fun cerrar() { cerrado = true; abiertos.decrementAndGet() }
    }

    /** Un Inicio con pósteres (la muestra puede empezar con otra fila): baja a la primera fila de títulos. */
    private fun EscenaCine.aUnPoster() { boton(Boton.Abajo); esperar(60) }

    @Test fun empiezaConLaTarjetaYSeDetieneAlIrse() {
        val videos = mutableListOf<Falso>()
        val motor = MotorCineMuestra().apply { trailer = { "video:${it.id}" }; video = { Falso().also(videos::add) } }
        conCine(motor) {
            aUnPoster()
            esperar(2_000)
            assertEquals(1, videos.size, "se prepara mientras el póster sigue cerrado")
            assertNotNull(videos[0].abierto)
            assertEquals(0L, videos[0].corrioEn, "pero no corre hasta que la tarjeta se abre")
            esperar(2_600)
            assertTrue(videos[0].corrioEn > 0, "corre al abrirse")
            guardar(File("build/aio-capturas/CineTarjetaTrailer.png"))
            boton(Boton.Derecha); esperar(300)
            assertTrue(videos[0].cerrado, "al perder el enfoque se cierra")
        }
        assertEquals(1, maximo.get())
    }

    @Test fun siTardaEntraDespuesYPasarRapidoNoBuscaNada() {
        val videos = mutableListOf<Falso>(); val pedidos = mutableListOf<String>()
        val motor = MotorCineMuestra().apply { trailer = { synchronized(pedidos) { pedidos += it.id }; "v" }; video = { Falso(tardaMs = 5_500).also(videos::add) } }
        conCine(motor) {
            aUnPoster()
            repeat(4) { boton(Boton.Derecha); esperar(120) }
            esperar(3_600)
            assertEquals(1, pedidos.size, "solo el título en que te quedas")
            assertTrue(videos.single().corrioEn > 0); assertFalse(videos.single().listo)
            guardar(File("build/aio-capturas/CineTarjetaImagen.png"))
            esperar(3_000)
            assertTrue(videos.single().listo)
        }
    }

    @Test fun sinVistaPreviaNoHayTrailer() {
        var buscado = false
        conCine(MotorCineMuestra().apply { trailer = { buscado = true; "v" }; video = { Falso() } }, vistaPrevia = false) { aUnPoster(); esperar(1_500) }
        assertFalse(buscado)
    }

    @Test fun sinTrailerSeQuedaLaImagen() {
        var creado: VideoTarjeta? = null
        conCine(MotorCineMuestra().apply { trailer = { null }; video = { Falso().also { creado = it } } }) { aUnPoster(); esperar(1_500) }
        assertNull(creado)
    }
}
