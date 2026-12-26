package com.aio.ui

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

class SonidosTest {
    @Test fun elClicDeAio() {
        val a = SonidosNavegacion.deFabrica(100)
        assertTrue(a.formato.sampleRate == 44_100f && a.formato.channels == 2)
        val ms = a.pcm.size / a.formato.frameSize / 44.1
        assertTrue(ms in 30.0..120.0, "$ms ms")
        fun pico(pcm: ByteArray, desde: Int = 0, hasta: Int = pcm.size) =
            (desde until hasta - 1 step 2).maxOf { kotlin.math.abs(((pcm[it].toInt() and 0xFF) or (pcm[it + 1].toInt() shl 8)).toShort().toInt()) }
        // se oye, y desde el principio (nada de silencio antes del clic)
        assertTrue(pico(a.pcm) > 10_000, "${pico(a.pcm)}")
        assertTrue(pico(a.pcm, 0, a.formato.frameSize * 220) > 5_000, "empieza antes de 5 ms")
        assertTrue(pico(SonidosNavegacion.deFabrica(45).pcm) in 1..(pico(a.pcm) / 2))
        assertTrue(SonidosNavegacion.deFabrica(0).pcm.all { it == 0.toByte() })
    }

    @Test fun alMoverseRapidoNoSeAmontonan() {
        val r = SonidosNavegacion.Ritmo()
        // una repetición cada 10 ms durante un segundo: 25 clics, no 100
        kotlin.test.assertEquals(25, (0L until 1000L step 10).count { r.toca(it) })
        assertTrue(r.toca(5_000)); assertTrue(!r.toca(5_039)); assertTrue(r.toca(5_040))
    }

    /** Todo suena igual y no queda nada del sonido de antes, ni archivos ni código que lo haga. */
    @Test fun noQuedaNingunSonidoViejo() {
        val raiz = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").isFile }
        val recursos = listOf("aio/src/desktopMain/resources", "composeApp/src/desktopMain/resources", "composeApp/src/commonMain/composeResources")
            .flatMap { File(raiz, it).walk() }.filter { it.extension.lowercase() in setOf("wav", "ogg", "mp3") }.map { it.name }
        // los demás son los de las animaciones al abrir un juego y el de la descarga lista
        kotlin.test.assertEquals(listOf("descarga-lista.wav", "navegar.wav"), recursos.filterNot { it.startsWith("inicio-juego-") }.sorted())
        val viejo = Regex("""navigate\.wav|select\.wav|back\.wav|synthesize(Navigate|Select|Back)|fun cristal|fun suave|sintetizar\(""")
        val conRastro = listOf("aio/src/desktopMain", "composeApp/src/desktopMain", "composeApp/src/commonMain")
            .flatMap { File(raiz, it).walk() }.filter { it.extension in setOf("kt", "js", "html") && viejo.containsMatchIn(it.readText()) }.map { it.name }
        kotlin.test.assertEquals(emptyList(), conRastro)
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
