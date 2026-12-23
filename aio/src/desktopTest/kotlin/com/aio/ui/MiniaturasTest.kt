package com.aio.ui

import com.aio.juegos.motor.HttpException
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Las portadas chicas de Descubrir: cuánto pesan, qué pasa si la red falla y que lo que ya no se ve no se baja. */
class MiniaturasTest {
    private val deFabrica = Miniaturas.descargador
    private val carpeta = Miniaturas.carpeta
    private val temporal = Files.createTempDirectory("aio-minis").toFile()

    @BeforeTest fun preparar() { Miniaturas.carpeta = temporal; Miniaturas.vaciarMemoria(); Miniaturas.reiniciarContadores() }
    @AfterTest fun regresar() { Miniaturas.descargador = deFabrica; Miniaturas.carpeta = carpeta; Miniaturas.alLlenarse = {}; Miniaturas.vaciarMemoria(); temporal.deleteRecursively() }

    private fun imagen(w: Int, h: Int): ByteArray = org.jetbrains.skia.Surface.makeRasterN32Premul(w, h).let { s ->
        for (i in 0 until h step 6) s.canvas.drawRect(org.jetbrains.skia.Rect.makeXYWH(0f, i.toFloat(), w.toFloat(), 3f), org.jetbrains.skia.Paint().apply { color = 0xFF000000.toInt() or (i * 7919) })
        s.makeImageSnapshot().encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG)!!.bytes
    }

    @Test fun seGuardanChicasYNoSeVuelvenABajar() = runBlocking {
        val veces = AtomicInteger()
        Miniaturas.descargador = { _, _ -> veces.incrementAndGet(); imagen(1200, 1800) }
        val m = assertNotNull(Miniaturas.cargar("https://x.test/a.jpg"))
        assertEquals(300 to 450, m.width to m.height, "a lo más 300 px de ancho")
        assertTrue(temporal.listFiles()!!.single().length() < 80_000)
        Miniaturas.vaciarMemoria()
        assertNotNull(Miniaturas.cargar("https://x.test/a.jpg"))
        assertEquals(1, veces.get(), "la segunda vez sale del disco")
    }

    @Test fun siLaRedSeCortaUnMomentoSeReintenta() = runBlocking {
        val veces = AtomicInteger()
        Miniaturas.descargador = { _, _ -> if (veces.incrementAndGet() < 3) throw IOException("se cortó") else imagen(600, 900) }
        assertNotNull(Miniaturas.cargar("https://x.test/b.jpg"))
        assertEquals(3, veces.get())
    }

    @Test fun siAhiNoEstaPruebaLaOtraDireccionYNoInsiste() = runBlocking {
        val pedidas = mutableListOf<String>()
        val r = bajarConPaciencia("https://x.test/vieja.jpg", otra = { "https://x.test/nueva.jpg".takeIf { n -> n != it } }) { u -> pedidas += u; if ("vieja" in u) throw HttpException(404, "no") else 7 }
        assertEquals(7, r)
        assertEquals(listOf("https://x.test/vieja.jpg", "https://x.test/nueva.jpg"), pedidas)
        val veces = AtomicInteger()
        assertFailsWith<HttpException> { bajarConPaciencia("https://x.test/z.jpg", otra = { null }) { veces.incrementAndGet(); throw HttpException(404, "no") } }
        assertEquals(1, veces.get(), "lo que no existe no se reintenta")
    }

    @Test fun unaFallaDeRedSeOlvidaYUn404TardaMas() {
        var ahora = 0L
        val f = FallosImagen { ahora }
        f.anotar("red", noExiste = false); f.anotar("404", noExiste = true)
        assertTrue(f.esperando("red") && f.esperando("404"))
        ahora = 21_000
        assertTrue(!f.esperando("red") && f.esperando("404"))
        assertTrue(FallosImagen.noExiste(HttpException(404, "")))
        assertTrue(!FallosImagen.noExiste(HttpException(429, "")) && !FallosImagen.noExiste(HttpException(503, "")) && !FallosImagen.noExiste(IOException()), "ocupado o sin red: vale la pena volver")
    }

    @Test fun loQueSaleDeLaPantallaDejaDeBajarseYNoQuedaComoFallida() = runBlocking {
        Miniaturas.descargador = { _, cancelado -> val fin = System.currentTimeMillis() + 5_000; while (System.currentTimeMillis() < fin) { if (cancelado()) throw IOException("Descarga cancelada"); Thread.sleep(5) }; imagen(10, 10) }
        val antes = System.currentTimeMillis()
        val j = launch { Miniaturas.cargar("https://x.test/c.jpg") }
        delay(120); j.cancelAndJoin()
        assertTrue(System.currentTimeMillis() - antes < 2_000)
        assertEquals(1, Miniaturas.canceladas.get())
        Miniaturas.descargador = { _, _ -> imagen(600, 900) }
        assertNotNull(Miniaturas.cargar("https://x.test/c.jpg"), "al volver a verse, se baja")
        Unit
    }

    @Test fun cadaTantasSeRevisaElLimiteDeLaCarpeta() = runBlocking {
        val avisos = AtomicInteger()
        Miniaturas.alLlenarse = { avisos.incrementAndGet() }
        repeat(60) { Miniaturas.bajoUna() }
        assertEquals(1, avisos.get())
        Miniaturas.descargador = { _, _ -> byteArrayOf(1, 2, 3) }
        assertNull(Miniaturas.cargar("https://x.test/rota.jpg"), "lo que no es una imagen no tumba nada")
        Unit
    }
}
