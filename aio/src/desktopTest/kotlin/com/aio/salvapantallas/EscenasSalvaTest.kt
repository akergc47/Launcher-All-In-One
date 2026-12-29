@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.aio.salvapantallas

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.aio.app.escalaDeDiseno
import com.aio.cine.ImagenesMuestra
import com.aio.cine.TituloCine
import com.aio.cine.calendario.Estreno
import com.aio.cine.calendario.TipoEstreno
import com.aio.prueba.enHiloUi
import com.aio.ui.ConEstiloBase
import com.aio.ui.LocalAioTema
import com.aio.ui.AioTema
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import java.nio.file.Files
import java.time.Instant
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Los cuatro diseños dibujados (Salvapantallas_*.png), con imágenes de ejemplo hechas aquí. */
class EscenasSalvaTest {
    private val dir = Files.createTempDirectory("aio-salva").toFile()
    private val muestra = ImagenesMuestra(dir)
    private val salida = File(System.getProperty("aio.capturas") ?: "build/aio-capturas").apply { mkdirs() }
    private val colores = listOf(0xFF6D4AFF, 0xFF2E7BFF, 0xFF38C6A5, 0xFFFF6B5B, 0xFFF2A93B, 0xFFFF4FA3, 0xFFB6D84B, 0xFF4FD1FF, 0xFFC97BFF, 0xFF2BD4C0).map { it.toInt() }
    private val nombres = listOf("Dune", "Heat", "Wicked", "Furiosa", "Twisters", "Civil War", "Alien", "Gladiator", "Arrival", "Her", "Tenet", "Blade Runner")

    private val pelis = nombres.mapIndexed { i, n -> muestra.titulo(TituloCine("s$n", "movie", n, color = colores[i % 10].toLong())).let { PeliculaSalva(it.clave, n, "SEGUIR VIENDO", "Acción · Fantasía · 2025 · 2 h 14 min · Te quedan 48 min", it.fondo, it.poster) } }
    private val hora = HoraSalva("21:45", "miércoles 23 de diciembre", Instant.parse("2026-12-24T23:46:00Z"), true)

    /** Dibuja [e] a los [ms] de empezar; devuelve los píxeles (y lo guarda en [nombre]). */
    private fun dibujar(e: EscenaSalva, nombre: String?, ms: Long = 5_000, ancho: Int = 1920, alto: Int = 1080, h: HoraSalva = hora): ByteArray = enHiloUi {
        val escala = escalaDeDiseno(ancho.toFloat(), alto.toFloat())
        val medidas = MedidasSalva(ancho, alto, escala); val imagenes = ImagenesSalva()
        var listas = false
        val escena = ImageComposeScene(ancho, alto, Density(escala)) {
            CompositionLocalProvider(LocalAioTema provides AioTema(com.aio.ui.AioColores.AcentoDeFabrica)) {
                ConEstiloBase {
                    LaunchedEffect(Unit) { imagenes.cargar(medidas.de(e), conRed = false); listas = true }
                    DibujoSalvapantallas(e, imagenes, medidas, RelojSalva(ms), h, vivas = false, conControl = true)
                }
            }
        }
        try {
            var n = 0L
            while (!listas && n < 1500) { escena.render(n++ * 16_000_000L).close(); Thread.sleep(10) }
            assertTrue(listas, "se leyeron las imágenes")
            repeat(4) { escena.render(n++ * 16_000_000L).close() }
            val png = escena.render(n * 16_000_000L).encodeToData(EncodedImageFormat.PNG)!!.bytes
            if (nombre != null) File(salida, "$nombre.png").writeBytes(png)
            png
        } finally { escena.close() }
    }

    private val juego = "Hades II".let { n -> JuegoSalva("j", n, (0..3).map { muestra.fondo("j-$it", colores[(it * 3) % 10]) }) }
    private val andor = SerieSalva("Andor", "T2 · E5 — «Cenizas»", muestra.fondo("andor", 0xFFFF6B5B.toInt()), Estreno("andor", "series", "Andor", TipoEstreno.Serie, LocalDate.parse("2026-12-24"), Instant.parse("2026-12-25T02:00:00Z")))

    private val cancion = CancionSalva("c", "Luces de neón", "Los Satélites", "Avenida Norte · 2024", "TE GUSTA", muestra.fondo("caratula", 0xFFFF4FA3.toInt()))

    /** Una imagen de [w] × [h] con rayas finas (se nota si se agranda). */
    private fun imagen(n: String, w: Int, h: Int): String {
        val b = java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_RGB)
        for (y in 0 until h) for (x in 0 until w) b.setRGB(x, y, if ((x / 2 + y / 2) % 2 == 0) 0xE8703A else 0x3A2050)
        return dir.resolve("$n.png").also { javax.imageio.ImageIO.write(b, "png", it) }.path
    }

    /** Una chica no se agranda: va a su tamaño sobre sus colores; una que casi alcanza sí llena la pantalla. */
    @Test fun lasChicasNoSeEstiran() {
        fun preparada(w: Int, h: Int, encuadre: com.aio.ui.Encuadre) = org.jetbrains.skia.Image.makeFromEncoded(File(imagen("p$w", w, h)).readBytes()).let { o -> com.aio.ui.imagenDePantalla(o, 1920, 1080, encuadre) }
        /** Cuánto cambian los puntos vecinos cerca de ([x], [y]): nada en lo desenfocado, mucho donde la imagen va nítida. */
        fun detalle(i: org.jetbrains.skia.Image, x: Int, y: Int): Int { val b = org.jetbrains.skia.Bitmap.makeFromImage(i); return (0 until 12).sumOf { k -> kotlin.math.abs(((b.getColor(x + k, y) shr 16) and 255) - ((b.getColor(x + k + 1, y) shr 16) and 255)) } }
        val chica = preparada(640, 360, com.aio.ui.Encuadre.Centrada)
        assertEquals(1920 to 1080, chica.width to chica.height)
        assertTrue(detalle(chica, 960, 540) > 200, "la imagen, nítida: ${detalle(chica, 960, 540)}"); assertTrue(detalle(chica, 100, 540) < 20, "alrededor, sus colores: ${detalle(chica, 100, 540)}")
        val portada = preparada(300, 450, com.aio.ui.Encuadre.Centrada)
        assertTrue(detalle(portada, 1228, 540) > 200 && detalle(portada, 500, 540) < 20, "la vertical va a la derecha")
        assertTrue(preparada(1600, 900, com.aio.ui.Encuadre.Centrada).let { detalle(it, 20, 20) > 100 }, "una que casi alcanza llena la pantalla")
        val ancha = preparada(1920, 620, com.aio.ui.Encuadre.Arriba)
        assertTrue(detalle(ancha, 960, 200) > 200 && detalle(ancha, 960, 900) < 20, "en Brasa, el arte a lo ancho va arriba y se desvanece")
        val caratula = org.jetbrains.skia.Image.makeFromEncoded(File(imagen("c", 120, 120)).readBytes()).let { com.aio.ui.caratula(it, 465, 10f) }
        assertEquals(156, caratula.width, "a lo más, un poco más grande")
    }

    @Test fun lasDeMusicaYLasSinArteALoAncho() {
        dibujar(EscenaSalva.Cancion(cancion), "Salvapantallas_Cancion")
        dibujar(EscenaSalva.Cancion(cancion), "Salvapantallas_Cancion_1610", ancho = 1280, alto = 800)
        dibujar(EscenaSalva.Cancion(cancion.copy(titulo = "Una canción con el nombre bastante más largo que las demás", portada = imagen("mini", 120, 120))), "Salvapantallas_Cancion_chica")
        dibujar(EscenaSalva.Pelicula1(PeliculaSalva("j", "Hades II", "DE TU BIBLIOTECA", "Última vez hace 3 días", null, pelis[1].poster)), "Salvapantallas_Juego_portada")
    }

    /** Al conservar lo que se ve, lo de antes se suelta. */
    @Test fun soloQuedanLasDeLoQueSeVe() = kotlinx.coroutines.runBlocking {
        val m = MedidasSalva(960, 540, 0.667f); val i = ImagenesSalva()
        val uno = m.de(EscenaSalva.Pelicula1(pelis[0])); val dos = m.de(EscenaSalva.Cancion(cancion))
        assertTrue(i.cargar(uno, false) && i.cargar(dos, false)); assertEquals(3, i.cuantas)
        i.conservar(dos); assertEquals(2, i.cuantas); assertTrue(i[uno.first()] == null && i[dos.first()] != null)
        assertTrue(!i.cargar(m.de(EscenaSalva.Pelicula1(pelis[0].copy(fondo = "/no/existe.jpg"))), false), "avisa que no se pudo")
    }

    @Test fun losCuatroYElNeutro() {
        dibujar(EscenaSalva.Pelicula1(pelis[0]), "Salvapantallas_Pelicula1")
        dibujar(EscenaSalva.Pelicula2(pelis.mapNotNull { it.poster }), "Salvapantallas_Pelicula2")
        dibujar(EscenaSalva.ProximoEpisodio(andor), "Salvapantallas_Serie1")
        dibujar(EscenaSalva.Videojuegos(juego), "Salvapantallas_Videojuegos3")
        dibujar(EscenaSalva.Neutra, "Salvapantallas_Neutro")
    }

    @Test fun enLaLegionGoYConHoraDeDoce() {
        val h = hora.copy(hora = "9:45 p. m.", en24 = false)
        dibujar(EscenaSalva.Pelicula1(pelis[0].copy(titulo = "El Señor de los Anillos: El retorno del Rey, versión extendida")), "Salvapantallas_Pelicula1_1610", ancho = 1280, alto = 800, h = h)
        dibujar(EscenaSalva.Pelicula2(pelis.mapNotNull { it.poster }), "Salvapantallas_Pelicula2_1610", ancho = 1280, alto = 800, h = h)
        dibujar(EscenaSalva.ProximoEpisodio(andor), "Salvapantallas_Serie1_1610", ancho = 1280, alto = 800, h = h)
        dibujar(EscenaSalva.Videojuegos(juego), "Salvapantallas_Videojuegos3_1610", ancho = 1280, alto = 800, h = h)
    }

    @Test fun seMuevenYLaVueltaNoSeNota() {
        val muro = EscenaSalva.Pelicula2(pelis.mapNotNull { it.poster })
        fun d(ms: Long) = dibujar(muro, null, ms, 960, 540)
        assertTrue(!d(5_000).contentEquals(d(9_000)), "se mueve")
        // los textos se corren poco, pero se corren
        fun n(ms: Long) = dibujar(EscenaSalva.Neutra, null, ms, 960, 540)
        assertTrue(!n(0).contentEquals(n(20_000)))
    }

    @Test fun sinImagenesNoFalla() {
        dibujar(EscenaSalva.Pelicula1(pelis[0].copy(fondo = "/no/existe.jpg")), "Salvapantallas_Pelicula1_SinImagen", ancho = 960, alto = 540)
        dibujar(EscenaSalva.Videojuegos(JuegoSalva("x", "Hades II", listOf("/no/existe.jpg"))), null, ancho = 960, alto = 540)
        dibujar(EscenaSalva.ProximoEpisodio(SerieSalva("Andor", null, null)), null, ancho = 960, alto = 540)
        dibujar(EscenaSalva.Pelicula2(List(4) { "/no/$it.jpg" }), null, ancho = 960, alto = 540)
        dibujar(EscenaSalva.Cancion(cancion.copy(portada = "/no/existe.jpg")), null, ancho = 960, alto = 540)
    }

    /** Un cuadro que solo mueve capas no vuelve a componer: se mide cuánto cuesta (solo informa). */
    @Test fun cuantoCuestaUnCuadro() = enHiloUi {
        for ((n, e) in listOf("Película 1" to EscenaSalva.Pelicula1(pelis[0]), "Película 2" to EscenaSalva.Pelicula2(pelis.mapNotNull { it.poster }), "Serie 1" to EscenaSalva.ProximoEpisodio(andor), "Videojuegos 3" to EscenaSalva.Videojuegos(juego), "Canción" to EscenaSalva.Cancion(cancion))) {
            val medidas = MedidasSalva(1920, 1200, 1.333f); val imagenes = ImagenesSalva(); val reloj = RelojSalva(); var listas = false; var compuesto = 0
            val s = ImageComposeScene(1920, 1200, Density(1.333f)) {
                ConEstiloBase {
                    LaunchedEffect(Unit) { imagenes.cargar(medidas.de(e), false); listas = true }
                    androidx.compose.runtime.SideEffect { compuesto++ }
                    DibujoSalvapantallas(e, imagenes, medidas, reloj, hora, true, true)
                }
            }
            try {
                var c = 0L
                while (!listas && c < 1500) { s.render(c++ * 16_000_000L).close(); Thread.sleep(5) }
                repeat(5) { s.render(c++ * 16_000_000L).close() }
                val antes = compuesto
                val t = LongArray(20) { reloj.mov.longValue += 33; reloj.lento.longValue += 33; val a = System.nanoTime(); s.render(c++ * 16_000_000L).close(); System.nanoTime() - a }.sorted()
                assertEquals(antes, compuesto, "$n no vuelve a componer al moverse")
                println("SALVA $n: ${t[10] / 1_000_000.0} ms por cuadro a 1920×1200, sin GPU")
            } finally { s.close() }
        }
    }
}
