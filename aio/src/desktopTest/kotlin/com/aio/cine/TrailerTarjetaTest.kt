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
        var grande = false; var audioPuesto = false
        override fun agrandar(ancho: Int, alto: Int) { grande = true }
        override fun achicar() { grande = false }
        override fun ponerAudio(t: TrailerCorto) { audioPuesto = true }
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

    /** El mismo video: al volver, la tarjeta sigue abierta y enfocada, y él, donde iba. Cine sigue abriendo a los 3 s. */
    @Test fun aPantallaCompletaYDeVuelta() {
        val videos = mutableListOf<Falso>(); val pasos = mutableListOf<String>()
        var musica = true
        val motor = MotorCineMuestra().apply { trailer = { "v:${it.id}" }; video = { Falso().also(videos::add) } }
        val g = TrailerGrande({ 70 }, alEmpezar = { pasos += "empieza"; musica = false }, alTerminar = { pasos += "termina"; musica = true }, pausoAlgo = { true })
        // suena música: el de la tarjeta va callado y ni se pide su sonido
        conCine(motor, volumenTrailer = { if (musica) 0 else 50 }, grande = g) {
            aUnPoster(); esperar(4_600)
            val v = videos.single(); val donde = this.donde
            assertFalse(v.conAudio); assertTrue(v.corrioEn > 0)
            guardar(File("build/aio-capturas/CineTarjetaBotonTrailer.png"))
            val corrio = v.corrioEn
            boton(Boton.Vista); esperar(1_200)
            assertTrue(v.grande); assertTrue(v.audioPuesto, "ya se pide su sonido"); assertEquals(70, v.volumenes.last()); assertEquals(listOf("empieza"), pasos)
            guardar(File("build/aio-capturas/CineTrailerGrande.png"))
            boton(Boton.Derecha, Boton.LB, Boton.RT); assertEquals(donde, this.donde, "lo de atrás no se mueve")
            boton(Boton.B); esperar(300)
            assertFalse(v.grande); assertFalse(v.cerrado); assertEquals(1, videos.size); assertEquals(corrio, v.corrioEn, "no se detuvo ni empezó otra vez")
            assertEquals(listOf("empieza", "termina"), pasos); assertEquals(0, v.volumenes.last(), "la música vuelve y él se calla")
            assertEquals(donde, this.donde); assertEquals(0, salidas)
            boton(Boton.Derecha); esperar(400); assertTrue(v.cerrado); assertEquals(2, pasos.size)
        }
    }

    /** Una película corriendo en la ventanita: ningún tráiler. Al pausarla, sí, y con sonido; al seguirla, se detiene. */
    @Test fun conUnaPeliculaEnLaVentanitaNoHayTrailers() {
        val videos = java.util.Collections.synchronizedList(mutableListOf<Falso>())
        val motor = MotorCineMuestra().apply { trailer = { "v:${it.id}" }; video = { Falso().also(videos::add) } }
        val g = TrailerGrande({ 70 })
        conCine(motor, volumenTrailer = { 50 }, grande = g) {
            motor.enPip = true; esperar(300)
            assertTrue(motor.corriendoEnVentanita)
            aUnPoster(); esperar(4_600)
            assertEquals(0, videos.size, "ni se abre")
            boton(Boton.Vista); assertFalse(g.abierto, "tampoco a pantalla completa")
            guardar(File("build/aio-capturas/CineTarjetaConVentanita.png"))
            // la pausas para navegar: empieza el de la tarjeta que ya estaba abierta
            motor.ventanitaEnPausa = true; esperar(2_600)
            assertEquals(1, videos.size); assertTrue(videos[0].corrioEn > 0); assertEquals(50, videos[0].volumenes.last(), "con sonido")
            boton(Boton.Derecha); esperar(4_600)
            assertEquals(2, videos.size); assertTrue(videos[1].corrioEn > 0, "y los que siguen")
            // sigue la película: se detiene, también a pantalla completa
            boton(Boton.Vista); assertTrue(g.abierto)
            motor.ventanitaEnPausa = false; esperar(1_000)
            assertTrue(videos[1].cerrado); assertEquals(0, videos[1].volumenes.last()); assertFalse(g.abierto)
            esperar(1_500); assertEquals(2, videos.size)
        }
        assertEquals(1, maximo.get())
    }

    /** L3 (o el botón de la tarjeta) quita y pone el sonido, y lo recuerda para los que siguen. */
    @Test fun quitarYPonerElSonido() {
        val videos = java.util.Collections.synchronizedList(mutableListOf<Falso>()); val pasos = mutableListOf<String>()
        var fabrica = 50
        val motor = MotorCineMuestra().apply { trailer = { "v:${it.id}" }; video = { Falso().also(videos::add) } }
        val g = TrailerGrande({ 70 }, alEmpezar = { pasos += "empieza" }, alTerminar = { pasos += "termina" }, pausoAlgo = { true })
        conCine(motor, volumenTrailer = { fabrica }, grande = g) {
            aUnPoster(); esperar(4_600)
            assertEquals(50, videos[0].volumenes.last())
            guardar(File("build/aio-capturas/CineTarjetaSonido.png"))
            boton(Boton.L3); esperar(700)
            assertEquals(0, videos[0].volumenes.last(), "callado")
            assertFalse(videos[0].cerrado, "pero sigue")
            guardar(File("build/aio-capturas/CineTarjetaSinSonido.png"))
            // a pantalla completa empieza igual; ahí X lo pone y vale también al volver
            boton(Boton.Vista); esperar(500); assertTrue(g.callado); assertEquals(0, videos[0].volumenes.last())
            boton(Boton.B); esperar(200)
            boton(Boton.Derecha); esperar(4_800)
            assertFalse(videos[1].conAudio, "el siguiente también, y ni se pide su sonido")
            boton(Boton.L3); esperar(900)
            assertTrue(videos[1].audioPuesto); assertEquals(50, videos[1].volumenes.last())
            assertNull(sonido.elegido, "otra vez como en Configuración"); assertEquals(listOf("empieza", "termina"), pasos)
            // con tu música puesta va callado; si lo pides, la música se pausa mientras se oye
            fabrica = 0; esperar(700); assertEquals(0, videos[1].volumenes.last())
            boton(Boton.L3); esperar(900)
            assertEquals(50, videos[1].volumenes.last()); assertEquals(listOf("empieza", "termina", "empieza"), pasos)
            boton(Boton.Derecha); esperar(400)
            assertEquals("termina", pasos.last(), "al irse, sigue la música")
        }
    }

    @Test fun sinTrailerNoSeOfreceLaPantallaCompleta() {
        val g = TrailerGrande()
        conCine(MotorCineMuestra().apply { trailer = { null }; video = { Falso() } }, grande = g) {
            aUnPoster(); boton(Boton.Vista); assertFalse(g.abierto, "todavía cerrada"); esperar(4_600)
            boton(Boton.Vista); assertFalse(g.abierto)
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
