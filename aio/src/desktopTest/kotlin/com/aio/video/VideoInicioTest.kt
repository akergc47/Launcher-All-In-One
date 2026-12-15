@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.aio.video

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.unit.Density
import com.aio.entrada.Despachador
import com.aio.entrada.LocalDespachador
import com.aio.prueba.enHiloUi
import com.aio.ui.AioTema
import com.aio.ui.AioColores
import com.aio.ui.ConEstiloBase
import com.aio.ui.LocalAioTema
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** La pantalla del video de inicio con libmpv de verdad: termina sola, se salta manteniendo A y sigue si falla. */
class VideoInicioTest {
    private fun hacerVideo(segundos: Int): File? {
        val f = Files.createTempFile("aio-video-inicio", ".mp4").toFile()
        val ok = runCatching {
            ProcessBuilder(
                listOf("ffmpeg", "-y", "-v", "quiet", "-f", "lavfi", "-i", "testsrc=size=640x360:rate=25", "-c:v", "libx264", "-pix_fmt", "yuv420p", "-t", segundos.toString(), f.absolutePath),
            ).start().waitFor() == 0
        }.getOrDefault(false)
        return f.takeIf { ok && it.length() > 0 }
    }

    /** Corre la escena hasta que [hecho] o se acaba [limiteMs]; [cadaCuadro] recibe los ms transcurridos. Devuelve los ms. */
    private fun correr(archivo: File, limiteMs: Long, cadaCuadro: (ImageComposeScene, Long, Despachador) -> Unit): Pair<Long, Boolean> = enHiloUi {
        val d = Despachador()
        val foco = FocusRequester()
        var terminado = false
        val video = VideoMpv({ null }, mapOf("ao" to "null"))
        val escena = ImageComposeScene(1280, 720, Density(1f)) {
            CompositionLocalProvider(LocalDespachador provides d, LocalAioTema provides AioTema(AioColores.AcentoDeFabrica)) {
                ConEstiloBase {
                    Box(Modifier.fillMaxSize().onKeyEvent { d.tecla(it) }.focusRequester(foco).focusable()) {
                        VideoInicioVivo(video, archivo, 0, mensaje = { MensajeVideo("¡Hola, jugador!", "Todo listo para jugar", false) }, alTerminar = { terminado = true })
                    }
                }
            }
        }
        val t0 = System.nanoTime()
        var ms = 0L
        try {
            escena.render(0)
            runCatching { foco.requestFocus() }
            while (!terminado && ms < limiteMs) {
                ms = (System.nanoTime() - t0) / 1_000_000
                escena.render(ms * 1_000_000)
                cadaCuadro(escena, ms, d)
                Thread.sleep(30)
            }
        } finally { escena.close() }
        ms to terminado
    }

    @Test fun terminaSoloAlAcabar() {
        val v = hacerVideo(2) ?: return println("sin ffmpeg: no se prueba")
        if (!VideoMpv({ null }).disponible) return println("sin libmpv: no se prueba")
        val (ms, terminado) = correr(v, 12_000) { _, _, _ -> }
        assertTrue(terminado, "el video de 2 s termina y AIO sigue")
        assertTrue(ms in 1500..9000, "terminó a los $ms ms")
        v.delete()
    }

    @Test fun mantenerASalta() {
        val v = hacerVideo(20) ?: return println("sin ffmpeg: no se prueba")
        if (!VideoMpv({ null }).disponible) return println("sin libmpv: no se prueba")
        var apretadoEn = -1L
        val (ms, terminado) = correr(v, 15_000) { e, t, _ ->
            if (apretadoEn < 0 && t > 1500) {
                apretadoEn = t
                e.sendKeyEvent(KeyEvent(Key.Enter, KeyEventType.KeyDown))
            }
        }
        assertTrue(terminado, "mantener A salta el video de 20 s")
        assertTrue(apretadoEn > 0 && ms - apretadoEn in 1000..3500, "tardó ${ms - apretadoEn} ms desde que se apretó (1.2 s de anillo)")
        v.delete()
    }

    @Test fun soltarAntesNoSalta() {
        val v = hacerVideo(6) ?: return println("sin ffmpeg: no se prueba")
        if (!VideoMpv({ null }).disponible) return println("sin libmpv: no se prueba")
        var estado = 0
        val (_, terminado) = correr(v, 3_500) { e, t, _ ->
            if (estado == 0 && t > 1200) { estado = 1; e.sendKeyEvent(KeyEvent(Key.Enter, KeyEventType.KeyDown)) }
            if (estado == 1 && t > 1800) { estado = 2; e.sendKeyEvent(KeyEvent(Key.Enter, KeyEventType.KeyUp)) }
        }
        assertEquals(2, estado)
        assertTrue(!terminado, "soltar A a los 0.6 s no salta")
        v.delete()
    }

    @Test fun siElArchivoNoSirveSigueAio() {
        val malo = Files.createTempFile("aio-video-malo", ".mp4").toFile().apply { writeText("no es un video") }
        if (!VideoMpv({ null }).disponible) return println("sin libmpv: no se prueba")
        val (ms, terminado) = correr(malo, 12_000) { _, _, _ -> }
        assertTrue(terminado, "un archivo que no abre no deja a AIO esperando")
        assertTrue(ms < 10_000, "$ms ms")
        malo.delete()
    }

    @Test fun miniaturaYDuracionSeGuardan() {
        val v = hacerVideo(4) ?: return println("sin ffmpeg: no se prueba")
        if (!VideoMpv({ null }).disponible) return println("sin libmpv: no se prueba")
        val cache = Files.createTempDirectory("aio-miniaturas").toFile()
        val m = MiniaturasVideo({ null }, cache)
        assertEquals(null, m.guardada(v))
        val a = m.sacar(v)
        assertTrue(a.duracionMs in 3000..5000, "duración ${a.duracionMs}")
        assertTrue(a.miniatura != null, "se sacó un cuadro")
        val b = m.guardada(v)
        assertTrue(b != null && b.duracionMs == a.duracionMs && b.miniatura != null, "la segunda vez sale de lo guardado")
        v.delete()
    }
}
