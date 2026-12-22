package com.aio.cine.nuvio

import androidx.compose.ui.graphics.asSkiaBitmap
import com.aio.cine.VideoTarjetaMpv
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * El tráiler de la tarjeta con internet de verdad. Solo con AIO_RED=true en el entorno. YouTube puede contestar 429 a una
 * máquina de un centro de datos: por eso el video se prueba aparte, con el de muestra de Cine.
 */
class TrailerRedTest {
    private val conRed = System.getenv("AIO_RED") == "true"
    /** ffmpeg solo lee http_proxy: donde se sale por un proxy hay que decírselo a mpv. */
    private val proxy = System.getenv("HTTPS_PROXY")?.let { mapOf("http-proxy" to it) }.orEmpty()

    @Test fun unTrailerDeYouTube() {
        if (!conRed) return
        val meta = java.net.URI("https://v3-cinemeta.strem.io/meta/movie/tt1160419.json").toURL().readText()
        val id = assertNotNull(Regex("\"trailers\":\\[\\{\"source\":\"([^\"]+)\"").find(meta)?.groupValues?.get(1))
        val t0 = System.nanoTime()
        val url = runBlocking { com.nuvio.app.features.trailer.InAppYouTubeExtractor().extractPreview("https://www.youtube.com/watch?v=$id", 720, listOf("es-419", "es")) }
        println("TRAILER dirección en ${(System.nanoTime() - t0) / 1_000_000} ms: ${url?.videoUrl?.take(60)} audio=${url?.audioUrl != null} ${url?.audioLanguage} subs=${url?.subtitlesUrl != null}")
        ver(assertNotNull(url).let { com.aio.cine.TrailerCorto(it.videoUrl, it.audioUrl, it.subtitlesUrl) }, com.nuvio.app.features.trailer.agenteDeTrailers()?.let { mapOf("user-agent" to it) }.orEmpty(), "Red_TrailerYouTube")
    }

    @Test fun elVideoDeMuestra() { if (conRed) ver(com.aio.cine.TrailerCorto("https://media.w3.org/2010/05/sintel/trailer.mp4"), emptyMap(), "Red_TrailerMuestra") }

    /** Se abre en pausa, espera y corre. */
    private fun ver(t: com.aio.cine.TrailerCorto, opciones: Map<String, String>, foto: String) {
        val t0 = System.nanoTime()
        fun ms() = (System.nanoTime() - t0) / 1_000_000
        val v = VideoTarjetaMpv({ null }, opciones + proxy)
        try {
            assertTrue(v.abrir(t, 747, 420, true))
            while (!v.listo && !v.acabado && ms() < 40_000) Thread.sleep(20)
            println("TRAILER $foto: primer cuadro en ${ms()} ms, listo=${v.listo}")
            assertTrue(v.listo)
            Thread.sleep(500)
            assertTrue(v.posicionMs < 200, "en pausa hasta que se le dice")
            v.correr(); Thread.sleep(14_000)
            println("TRAILER $foto: va en ${v.posicionMs} ms")
            assertTrue(v.posicionMs > 5_000)
            val c = assertNotNull(v.cuadro)
            File("build/aio-capturas/$foto.png").apply { parentFile.mkdirs() }.writeBytes(
                org.jetbrains.skia.Image.makeFromBitmap(c.asSkiaBitmap()).encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG)!!.bytes,
            )
        } finally { v.cerrar() }
    }
}
