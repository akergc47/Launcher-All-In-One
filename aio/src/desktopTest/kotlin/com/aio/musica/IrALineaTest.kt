package com.aio.musica

import com.aio.datos.MotorMusicaMuestra
import kotlin.test.Test
import kotlin.test.assertEquals

/** Elegir un renglón de la letra lleva la canción a donde empieza (con el ajuste de sincronía) y la hace sonar. */
class IrALineaTest {
    private fun letra(desfaseMs: Long = 0) = LetraMusica(
        "c",
        listOf(LineaLetra(1_000, "uno"), LineaLetra(12_500, "dos"), LineaLetra(40_000, "tres"), LineaLetra(null, "sin tiempo")),
        sincronizada = true, porPalabra = false, fuente = FuenteLetra.Guardada, desfaseMs = desfaseMs,
    )

    @Test
    fun llevaAlInicioDelRenglon() {
        val m = MotorMusicaMuestra()
        irALinea(m, letra(), 1)
        assertEquals(12_500, m.ahora.posicionMs)
        assertEquals(1, lineaEn(letra().lineas, m.ahora.posicionMs))
    }

    @Test
    fun cuentaElAjusteDeSincronia() {
        val m = MotorMusicaMuestra()
        val l = letra(desfaseMs = 1_500)
        irALinea(m, l, 2)
        assertEquals(41_500, m.ahora.posicionMs)
        assertEquals(2, lineaEn(l.lineas, m.ahora.posicionMs, l.desfaseMs))
    }

    @Test
    fun enPausaVuelveASonar() {
        val m = MotorMusicaMuestra()
        m.pausar()
        assertEquals(EstadoSonido.EnPausa, m.ahora.estado)
        irALinea(m, letra(), 0)
        assertEquals(1_000, m.ahora.posicionMs)
        assertEquals(EstadoSonido.Sonando, m.ahora.estado)
    }

    @Test
    fun sinTiempoNoHaceNada() {
        val m = MotorMusicaMuestra()
        val antes = m.ahora.posicionMs
        irALinea(m, letra(), 3)
        irALinea(m, letra(), 99)
        assertEquals(antes, m.ahora.posicionMs)
    }
}
