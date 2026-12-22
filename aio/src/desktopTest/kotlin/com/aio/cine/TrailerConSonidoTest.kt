package com.aio.cine

import com.aio.video.EstadoVideo
import com.aio.video.VideoMpv
import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** El sonido y los subtítulos del tráiler vienen aparte (así los da YouTube): con libmpv de verdad y direcciones http con puerto. */
class TrailerConSonidoTest {
    @Test fun elSonidoYLosSubtitulosQueVienenAparteSeOyenYSeVen() {
        val dir = Files.createTempDirectory("aio-trailer").toFile()
        fun ffmpeg(vararg a: String) = runCatching { ProcessBuilder(listOf("ffmpeg", "-y", "-v", "quiet") + a).start().waitFor() == 0 }.getOrDefault(false)
        val video = File(dir, "v.mp4"); val audio = File(dir, "a.m4a"); val sub = File(dir, "s.vtt"); val salida = File(dir, "salida.wav")
        if (!ffmpeg("-f", "lavfi", "-i", "color=c=black:size=640x360:rate=25", "-c:v", "libx264", "-pix_fmt", "yuv420p", "-t", "3", video.absolutePath)) return
        if (!ffmpeg("-f", "lavfi", "-i", "sine=frequency=440", "-t", "3", "-c:a", "aac", audio.absolutePath)) return
        sub.writeText("WEBVTT\n\n00:00:00.000 --> 00:00:03.000\nHola, mundo\n")
        val http = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/") { x ->
                val b = File(dir, x.requestURI.path.removePrefix("/")).readBytes()
                x.sendResponseHeaders(200, b.size.toLong()); x.responseBody.use { it.write(b) }
            }
            executor = java.util.concurrent.Executors.newCachedThreadPool(); start()
        }
        val base = "http://127.0.0.1:${http.address.port}"
        val v = VideoMpv({ null }, mapOf("ao" to "pcm", "ao-pcm-file" to salida.absolutePath, "sid" to "auto", "volume" to "100"))
        try {
            v.tamano(640, 360)
            assertTrue(v.abrir("$base/v.mp4?x=1,2", 100, audio = "$base/a.m4a?a=b:c;d,e", subtitulos = "$base/s.vtt"))
            val t0 = System.nanoTime()
            while (v.estado != EstadoVideo.Reproduciendo && v.estado != EstadoVideo.Fallo && System.nanoTime() - t0 < 10_000_000_000) Thread.sleep(20)
            while (!v.hayImagen && System.nanoTime() - t0 < 10_000_000_000) Thread.sleep(20)
            Thread.sleep(300)
            assertEquals("3", v.propiedad("track-list/count"), "video, sonido y subtítulos")
            assertEquals("Hola, mundo", v.propiedad("sub-text"))
            while (v.estado == EstadoVideo.Reproduciendo && System.nanoTime() - t0 < 15_000_000_000) Thread.sleep(20)
        } finally { v.cerrar(); http.stop(0) }
        val muestras = salida.readBytes().drop(44).chunked(2).filter { it.size == 2 }.maxOf { abs(((it[1].toInt() shl 8) or (it[0].toInt() and 0xff))) }
        assertTrue(muestras > 1000, "se oye: $muestras")
        dir.deleteRecursively()
    }
}
