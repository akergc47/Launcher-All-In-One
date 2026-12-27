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
    private fun dibujar(e: EscenaSalva, nombre: String?, ms: Long = 5_000, ancho: Int = 1920, alto: Int = 1080, h: HoraSalva = hora, turno: Int = 0): ByteArray = enHiloUi {
        val escala = escalaDeDiseno(ancho.toFloat(), alto.toFloat())
        val medidas = MedidasSalva(ancho, alto, escala); val imagenes = ImagenesSalva()
        var listas = false
        val escena = ImageComposeScene(ancho, alto, Density(escala)) {
            CompositionLocalProvider(LocalAioTema provides AioTema(com.aio.ui.AioColores.AcentoDeFabrica)) {
                ConEstiloBase {
                    LaunchedEffect(Unit) { imagenes.cargar(medidas.de(e), conRed = false); listas = true }
                    DibujoSalvapantallas(e, imagenes, medidas, RelojSalva(ms), h, turno, vivas = false, conControl = true)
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

    private val juegos = listOf("Hades II", "Balatro", "Celeste", "Forza Horizon 5", "Hollow Knight", "Pyre").mapIndexed { i, n -> JuegoSalva("j$i", n, (0..2).map { muestra.fondo("j$i-$it", colores[(i + it * 3) % 10]) }) }
    private val andor = SerieSalva("Andor", "T2 · E5 — «Cenizas»", muestra.fondo("andor", 0xFFFF6B5B.toInt()), Estreno("andor", "series", "Andor", TipoEstreno.Serie, LocalDate.parse("2026-12-24"), Instant.parse("2026-12-25T02:00:00Z")))

    @Test fun losCuatroYElNeutro() {
        dibujar(EscenaSalva.Pelicula1(pelis.take(5)), "Salvapantallas_Pelicula1")
        dibujar(EscenaSalva.Pelicula2(pelis.mapNotNull { it.poster }), "Salvapantallas_Pelicula2")
        dibujar(EscenaSalva.ProximoEpisodio(andor), "Salvapantallas_Serie1")
        dibujar(EscenaSalva.Videojuegos(juegos), "Salvapantallas_Videojuegos3")
        dibujar(EscenaSalva.Neutra, "Salvapantallas_Neutro")
    }

    @Test fun enLaLegionGoYConHoraDeDoce() {
        val h = hora.copy(hora = "9:45 p. m.", en24 = false)
        dibujar(EscenaSalva.Pelicula1(listOf(pelis[0].copy(titulo = "El Señor de los Anillos: El retorno del Rey, versión extendida"))), "Salvapantallas_Pelicula1_1610", ancho = 1280, alto = 800, h = h)
        dibujar(EscenaSalva.Pelicula2(pelis.mapNotNull { it.poster }), "Salvapantallas_Pelicula2_1610", ancho = 1280, alto = 800, h = h)
        dibujar(EscenaSalva.ProximoEpisodio(andor), "Salvapantallas_Serie1_1610", ancho = 1280, alto = 800, h = h)
        dibujar(EscenaSalva.Videojuegos(juegos), "Salvapantallas_Videojuegos3_1610", ancho = 1280, alto = 800, h = h)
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
        dibujar(EscenaSalva.Pelicula1(listOf(pelis[0].copy(fondo = "/no/existe.jpg"))), "Salvapantallas_Pelicula1_SinImagen", ancho = 960, alto = 540)
        dibujar(EscenaSalva.Videojuegos(listOf(JuegoSalva("x", "Hades II", listOf("/no/existe.jpg")))), null, ancho = 960, alto = 540)
        dibujar(EscenaSalva.ProximoEpisodio(SerieSalva("Andor", null, null)), null, ancho = 960, alto = 540)
        dibujar(EscenaSalva.Pelicula2(List(4) { "/no/$it.jpg" }), null, ancho = 960, alto = 540)
    }

    /** Un cuadro que solo mueve capas no vuelve a componer: se mide cuánto cuesta (solo informa). */
    @Test fun cuantoCuestaUnCuadro() = enHiloUi {
        for ((n, e) in listOf("Película 1" to EscenaSalva.Pelicula1(pelis.take(5)), "Película 2" to EscenaSalva.Pelicula2(pelis.mapNotNull { it.poster }), "Serie 1" to EscenaSalva.ProximoEpisodio(andor), "Videojuegos 3" to EscenaSalva.Videojuegos(juegos))) {
            val medidas = MedidasSalva(1920, 1200, 1.333f); val imagenes = ImagenesSalva(); val reloj = RelojSalva(); var listas = false; var compuesto = 0
            val s = ImageComposeScene(1920, 1200, Density(1.333f)) {
                ConEstiloBase {
                    LaunchedEffect(Unit) { imagenes.cargar(medidas.de(e), false); listas = true }
                    androidx.compose.runtime.SideEffect { compuesto++ }
                    DibujoSalvapantallas(e, imagenes, medidas, reloj, hora, 0, true, true)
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
