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
        val volumenes = java.util.Collections.synchronizedList(mutableListOf<Int>()); var conAudio = false
        override fun volumen(v: Int) { volumenes += v }
        override fun abrir(t: TrailerCorto, ancho: Int, alto: Int, conSonido: Boolean): Boolean {
            abierto = t.video; conAudio = conSonido; medida = ancho to alto; desde = System.nanoTime()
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

    @Test fun seOyeSubeYBajaConFundidoYCedeALaMusica() {
        val videos = java.util.Collections.synchronizedList(mutableListOf<Falso>())
        var nivel = 50
        val motor = MotorCineMuestra().apply { trailer = { "v:${it.id}" }; video = { Falso().also(videos::add) } }
        conCine(motor, volumenTrailer = { nivel }) {
            aUnPoster(); esperar(4_600)
            val a = videos.single()
            assertTrue(a.conAudio)
            assertEquals(50, a.volumenes.last(), "sube hasta el volumen elegido: ${a.volumenes}")
            assertTrue(a.volumenes.size >= 5 && a.volumenes == a.volumenes.sorted(), "poco a poco")
            // pones música: el tráiler se calla
            nivel = 0; esperar(800)
            assertEquals(0, a.volumenes.last())
            nivel = 50; esperar(800)
            boton(Boton.Derecha); esperar(600)
            assertTrue(a.cerrado); assertEquals(0, a.volumenes.last(), "al irse, el sonido se apaga antes de cerrar")
            val bajada = a.volumenes.takeLast(6)
            assertEquals(bajada.sortedDescending(), bajada, "con un fundido")
            // con música sonando ni se pide el audio
            nivel = 0; boton(Boton.Derecha); esperar(5_400)
            assertFalse(videos.last().conAudio); assertTrue(videos.last().volumenes.isEmpty())
        }
        assertEquals(1, maximo.get(), "nunca dos a la vez")
    }
}
