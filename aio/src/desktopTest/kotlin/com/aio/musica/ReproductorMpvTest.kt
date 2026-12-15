package com.aio.musica

import com.aio.musica.motor.OyenteReproductor
import com.aio.musica.motor.ReproductorMpv
import java.io.File
import java.nio.file.Files
import javax.sound.sampled.AudioFileFormat
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import kotlin.math.PI
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * El audio de Música con libmpv de verdad (sin tarjeta de sonido: «ao=null»). Solo corre si hay libmpv en esta
 * máquina (en Linux, libmpv.so.2); si no, no hace nada. Prueba la carga por JNA, los eventos (avance, fin de la
 * canción), pausa e ir a un punto, con un WAV y, si hay ffmpeg, con un Opus/WebM como los de YouTube.
 */
class ReproductorMpvTest {
    private fun wav(seg: Double): File {
        val f = Files.createTempFile("aio-tono", ".wav").toFile()
        val tasa = 44_100f
        val n = (tasa * seg).toInt()
        val datos = ByteArray(n * 2)
        for (i in 0 until n) {
            val v = (sin(2 * PI * 440 * i / tasa) * 8000).toInt()
            datos[i * 2] = v.toByte(); datos[i * 2 + 1] = (v shr 8).toByte()
        }
        val formato = AudioFormat(tasa, 16, 1, true, false)
        AudioSystem.write(AudioInputStream(datos.inputStream(), formato, n.toLong()), AudioFileFormat.Type.WAVE, f)
        return f
    }

    @Test fun suenaPausaAdelantaYAvisaAlTerminar() {
        val rep = ReproductorMpv({ null }, mapOf("ao" to "null"))
        if (!rep.disponible) { println("sin libmpv: no se prueba"); return }
        val avances = java.util.concurrent.CopyOnWriteArrayList<Triple<Long, Long, Boolean>>()
        val fin = java.util.concurrent.CountDownLatch(1)
        rep.oyente = object : OyenteReproductor {
            override fun alAvanzar(posicionMs: Long, duracionMs: Long, enPausa: Boolean, cargando: Boolean) { avances += Triple(posicionMs, duracionMs, enPausa) }
            override fun alTerminar() { fin.countDown() }
            override fun alFallar(mensaje: String) { println("falló: $mensaje") }
        }
        try {
            val f = wav(3.0)
            rep.abrir(f.absolutePath, inicioMs = 500)
            val hasta = System.currentTimeMillis() + 5000
            while (avances.none { it.second in 2900..3100 } && System.currentTimeMillis() < hasta) Thread.sleep(50)
            assertTrue(avances.any { it.second in 2900..3100 }, "mpv dice la duración: $avances")
            assertTrue(avances.first().first >= 400, "empieza donde se pidió (500 ms): ${avances.first()}")
            rep.pausar(true)
            Thread.sleep(400)
            val enPausa = avances.last()
            Thread.sleep(500)
            assertTrue(avances.last().third && avances.last().first - enPausa.first < 100, "en pausa no avanza: $enPausa → ${avances.last()}")
            rep.irA(2700)
            rep.pausar(false)
            assertTrue(fin.await(5, java.util.concurrent.TimeUnit.SECONDS), "avisa cuando termina sola")
            // Opus en WebM (como las descargas de YouTube), si hay ffmpeg para hacer uno
            val opus = Files.createTempFile("aio-tono", ".webm").toFile()
            val hecho = runCatching {
                ProcessBuilder("ffmpeg", "-y", "-v", "quiet", "-i", f.absolutePath, "-c:a", "libopus", "-b:a", "64k", opus.absolutePath).start().waitFor() == 0
            }.getOrDefault(false)
            if (hecho && opus.length() > 0) {
                avances.clear()
                rep.abrir(opus.absolutePath)
                val h2 = System.currentTimeMillis() + 5000
                while (avances.none { it.second > 2500 } && System.currentTimeMillis() < h2) Thread.sleep(50)
                assertTrue(avances.any { it.second > 2500 }, "lee Opus/WebM: $avances")
                rep.detener()
            }
            f.delete(); opus.delete()
        } finally {
            rep.cerrar()
        }
    }
}
