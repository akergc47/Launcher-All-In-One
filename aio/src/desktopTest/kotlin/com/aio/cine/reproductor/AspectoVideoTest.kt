package com.aio.cine.reproductor

import com.aio.video.LibMpvVideo
import com.sun.jna.Native
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Cada opción de «Relación de aspecto» cambia de verdad el cuadro: se mide con mpv en una ventana (si hay pantalla y ffmpeg). */
class AspectoVideoTest {
    @Test fun todasPonenLasMismasPropiedadesParaNoDejarRestosDeLaAnterior() {
        val claves = AspectoVideo.Automatica.propiedades().keys
        AspectoVideo.entries.forEach { assertEquals(claves, it.propiedades().keys, it.nombre) }
        AspectoVideo.entries.forEach { assertEquals(AspectoVideo.Automatica.propiedades(), it.propiedades(enVentanita = true), "en la ventanita, entero") }
        // «Quitar franjas» lo hace video-crop; las demás se distinguen por sus propiedades
        val distintas = AspectoVideo.entries - AspectoVideo.QuitarFranjas
        assertEquals(distintas.size, distintas.map { it.propiedades() }.toSet().size)
    }

    @Test fun avisaCuandoConEseVideoNoPuedeCambiarNada() {
        assertEquals("Relación de aspecto: 4:3", AspectoVideo.A4x3.aviso(16 / 9.0, 1.6))
        assertTrue("ya llena la pantalla" in AspectoVideo.Rellenar.aviso(16 / 9.0, 1920 / 1080.0))
        assertEquals("Relación de aspecto: Rellenar", AspectoVideo.Rellenar.aviso(2.39, 16 / 9.0))
        assertTrue("forma original" in AspectoVideo.A16x9.aviso(16 / 9.0, 1.6))
        assertEquals("Relación de aspecto: Zoom", AspectoVideo.Zoom.aviso(null, null))
    }

    @Test fun seRecuerdaYLoDeAntesSeTraduce() {
        val d = DatosReproductor(aspecto = AspectoVideo.A21x9)
        assertEquals(AspectoVideo.A21x9, PreferenciasReproductor.leer(PreferenciasReproductor.escribir(d)).aspecto)
        assertEquals(AspectoVideo.QuitarFranjas, PreferenciasReproductor.leer(JSONObject("""{"recorteAutomatico":true}""")).aspecto)
        assertEquals(AspectoVideo.Automatica, PreferenciasReproductor.leer(JSONObject("{}")).aspecto)
    }

    @Test fun enMpvElCuadroCambiaDeVerdad() {
        val lib = runCatching { Native.load("mpv", LibMpvVideo::class.java) }.getOrNull() ?: return println("sin libmpv: no se midió")
        val pantalla = System.getenv("DISPLAY")
        if (pantalla.isNullOrBlank()) return println("sin pantalla: no se midió")
        val video = File.createTempFile("aspecto", ".mkv")
        val hecho = runCatching {
            ProcessBuilder("ffmpeg", "-y", "-loglevel", "error", "-f", "lavfi", "-i", "testsrc=s=956x400:d=20:r=5", "-c:v", "mpeg4", video.path).inheritIO().start().let { it.waitFor(60, TimeUnit.SECONDS) && it.exitValue() == 0 }
        }.getOrDefault(false)
        if (!hecho) return println("sin ffmpeg: no se midió")
        val m = lib.mpv_create()!!
        try {
            // una pantalla 16:9 con una película 2.39:1
            mapOf("vo" to "x11", "ao" to "null", "geometry" to "640x360", "pause" to "yes", "keep-open" to "yes", "force-window" to "yes", "osc" to "no").forEach { (k, v) -> lib.mpv_set_option_string(m, k, v) }
            assertEquals(0, lib.mpv_initialize(m))
            lib.mpv_command(m, arrayOf("loadfile", video.path, null))
            fun n(p: String): Double = lib.mpv_get_property_string(m, p)?.let { x -> x.getString(0).also { _ -> lib.mpv_free(x) } }?.toDoubleOrNull() ?: 0.0
            esperar("la ventana") { n("osd-width") > 0 && n("osd-dimensions/mt") > 0 }
            /** Ancho y alto con que se ve el video (los márgenes negativos es lo que se sale de la pantalla). */
            fun cuadro() = (n("osd-width") - n("osd-dimensions/ml") - n("osd-dimensions/mr")) to (n("osd-height") - n("osd-dimensions/mt") - n("osd-dimensions/mb"))
            val vistos = LinkedHashMap<AspectoVideo, Pair<Double, Double>>()
            for (a in AspectoVideo.entries - AspectoVideo.QuitarFranjas) {
                a.propiedades().forEach { (k, v) -> assertTrue(lib.mpv_set_property_string(m, k, v) >= 0, "$k=$v") }
                Thread.sleep(400)
                val c = cuadro(); vistos[a] = c
                println("${a.nombre}: ${c.first} x ${c.second}")
                val forma = c.first / c.second
                fun casi(b: Double) = assertTrue(abs(forma / b - 1) < 0.02, "${a.nombre}: $forma, y debía ser $b")
                when (a) {
                    AspectoVideo.Automatica -> { casi(2.39); assertEquals(640.0, c.first, 1.0) }
                    AspectoVideo.Rellenar -> { casi(2.39); assertEquals(360.0, c.second, 1.5) }
                    AspectoVideo.Zoom -> { casi(2.39); assertTrue(c.first > 720) }
                    AspectoVideo.Estirar -> { assertEquals(640.0, c.first, 1.0); assertEquals(360.0, c.second, 1.0) }
                    else -> casi(a.forma!!)
                }
            }
            assertEquals(vistos.size, vistos.values.map { (x, y) -> (x * 10).toInt() to (y * 10).toInt() }.toSet().size + 1, "solo 16:9 y Estirar coinciden en una pantalla 16:9: $vistos")
            assertNotEquals(vistos[AspectoVideo.Automatica], vistos[AspectoVideo.A21x9])
        } finally { lib.mpv_terminate_destroy(m); video.delete() }
    }

    private fun esperar(que: String, listo: () -> Boolean) {
        val limite = System.currentTimeMillis() + 15_000
        while (!listo()) { check(System.currentTimeMillis() < limite) { "no llegó: $que" }; Thread.sleep(50) }
    }
}
