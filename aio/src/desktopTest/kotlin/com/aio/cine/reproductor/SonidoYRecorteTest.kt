package com.aio.cine.reproductor

import java.awt.Color
import java.awt.image.BufferedImage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SonidoYRecorteTest {
    /** Un cuadro de 480 × 270 con imagen solo en el rectángulo dado. */
    private fun cuadro(x: Int, y: Int, w: Int, h: Int, tono: Int = 120) = BufferedImage(480, 270, BufferedImage.TYPE_INT_RGB).apply {
        createGraphics().run { color = Color(12, 12, 12); fillRect(0, 0, 480, 270); color = Color(tono, tono, tono); fillRect(x, y, w, h); dispose() }
    }

    @Test fun losFiltrosDeSonido() {
        assertEquals("", FiltrosSonido.cadena(false, 0, 0), "apagado, el sonido pasa directo (sirve el passthrough)")
        val c = FiltrosSonido.cadena(true, 2, 25)
        assertTrue(c.startsWith("lavfi=[") && c.endsWith("alimiter=limit=0.97]"), c)
        assertTrue("acompressor" in c && "volume=10dB" in c, "la ganancia no pasa de 10 dB: $c")
        assertTrue("equalizer" !in FiltrosSonido.cadena(false, 0, 3))
    }

    @Test fun quitaLasFranjasDibujadasEnElVideo() {
        // 2.39:1 dentro de 16:9 (34 de 270 arriba y abajo)
        val r = RecorteAutomatico.calcular(List(4) { cuadro(0, 34, 480, 202) }, 1920, 1080)!!
        assertEquals(1920, r.ancho); assertEquals(0, r.x)
        assertTrue(r.y in 134..140 && r.alto == 1080 - 2 * r.y, "$r")
        assertEquals("1920x${r.alto}+0+${r.y}", r.mpv)
    }

    @Test fun unaEscenaOscuraNoRecortaDeMasYSinFranjasNoHaceNada() {
        val conFranjas = cuadro(0, 34, 480, 202)
        val oscura = cuadro(200, 120, 40, 30)
        val r = RecorteAutomatico.calcular(listOf(conFranjas, oscura, cuadro(0, 0, 0, 0)), 1920, 1080)!!
        assertTrue(r.y in 134..140, "$r")
        assertNull(RecorteAutomatico.calcular(listOf(cuadro(0, 0, 480, 270), oscura), 1920, 1080), "ya llena la pantalla")
        assertNull(RecorteAutomatico.calcular(listOf(oscura, oscura), 1920, 1080), "quedaría muy poco: algo salió mal")
        assertNull(RecorteAutomatico.calcular(listOf(conFranjas), 1920, 1080), "con un cuadro no se sabe")
    }

    @Test fun laFrecuenciaDelMonitorQueLeQuedaAlVideo() {
        val tv = listOf(24, 30, 50, 60, 120)
        assertEquals(120, FrecuenciaParaVideo.elegir(23.976, tv, 60))
        assertEquals(24, FrecuenciaParaVideo.elegir(24.0, listOf(23, 24, 30, 60), 60))
        assertEquals(50, FrecuenciaParaVideo.elegir(25.0, tv, 60))
        assertNull(FrecuenciaParaVideo.elegir(29.97, tv, 60), "60 Hz ya le queda")
        assertNull(FrecuenciaParaVideo.elegir(24.0, tv, 120), "120 Hz ya le queda")
        assertNull(FrecuenciaParaVideo.elegir(25.0, listOf(60, 144), 60), "ninguna es mejor")
        assertNull(FrecuenciaParaVideo.elegir(0.0, tv, 60))
    }
}
