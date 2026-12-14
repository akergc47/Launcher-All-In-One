package com.aio.ui

import java.io.File
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SonidosTest {
    @Test fun losSonidosDeLosTemas() {
        for (n in listOf("Cristal", "Clic", "Burbuja", "Retro 8-bit", "Campanita")) {
            val pcm = assertNotNull(SonidosNavegacion.sintetizar(n, 1.0, 50), n)
            assertTrue(pcm.size in 2_000..30_000, "$n: ${pcm.size}")
            assertTrue(pcm.any { it != 0.toByte() }, n)
        }
        assertNull(SonidosNavegacion.sintetizar("Ninguno", 1.0, 50))
        // sin volumen no suena
        assertTrue(SonidosNavegacion.sintetizar("Cristal", 1.0, 0)!!.all { it == 0.toByte() })
    }

    private fun recurso(n: String) = File(SonidosTest::class.java.getResource("/sonidos/$n")!!.toURI())

    private fun cerca(esperado: Int, real: Int, margen: Int) = assertTrue(kotlin.math.abs(esperado - real) <= margen, "esperaba ~$esperado, fue $real")

    @Test fun misSonidosEnWavYOgg() {
        // 0.1 s a 48 kHz estéreo, 16 bits
        val wav = SonidosNavegacion.leerArchivo(recurso("prueba.wav"), 100)
        cerca(4800 * 4, wav.pcm.size, 400)
        assertTrue(wav.formato.channels == 2 && wav.formato.sampleRate == 48_000f)
        // .ogg (Vorbis): 0.2 s a 22.05 kHz mono → PCM de 16 bits
        val ogg = SonidosNavegacion.leerArchivo(recurso("prueba.ogg"), 100)
        cerca(4410 * 2, ogg.pcm.size, 600)
        assertTrue(ogg.pcm.any { it != 0.toByte() })
        // uno más largo, estéreo (varias páginas): 1 s a 44.1 kHz
        val largo = SonidosNavegacion.leerArchivo(recurso("prueba-larga.ogg"), 100)
        cerca(44100 * 4, largo.pcm.size, 3000)
        assertTrue(largo.formato.channels == 2)
        // con volumen 0, en silencio
        assertTrue(SonidosNavegacion.leerArchivo(recurso("prueba.ogg"), 0).pcm.all { it == 0.toByte() })
    }
}
