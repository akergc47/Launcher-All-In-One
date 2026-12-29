package com.aio.app

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** La escala de AIO sale de los píxeles reales de la ventana: no depende del escalado de Windows ni de la proporción. */
class EscalaDisenoTest {
    @Test fun elTamanoDeLaIlustracionEsEscalaUno() {
        assertEquals(1f, escalaDeDiseno(1440f, 810f))
    }

    @Test fun laLegionGoEn16por10EscalaPorElAncho() {
        // 2560x1600: el ancho manda (1.777) y el alto (1600 / 810 = 1.975) sobra: cabe entero
        assertEquals(2560f / 1440f, escalaDeDiseno(2560f, 1600f), 0.0001f)
    }

    @Test fun enPantallasMasAnchasQue16por9MandaElAlto() {
        // 3440x1440 (21:9): por el ancho (2.39) el contenido se saldría por abajo; manda el alto (1.777)
        assertEquals(1440f / 810f, escalaDeDiseno(3440f, 1440f), 0.0001f)
    }

    @Test fun enPantallasMasAltasMandaElAncho() {
        assertEquals(1280f / 1440f, escalaDeDiseno(1280f, 1024f), 0.0001f)
    }

    @Test fun nuncaSeReduceMasDeLaMitad() {
        assertTrue(escalaDeDiseno(100f, 100f) >= 0.5f)
        assertTrue(escalaDeDiseno(0f, 0f) >= 0.5f)
        assertEquals(0.5f, escalaDeDiseno(960f, 540f, 0.72f), "tampoco con la interfaz compacta")
    }

    @Test fun elTamanoDeLaInterfazMultiplicaLaEscala() {
        assertEquals(1920f / 1440f * 0.82f, escalaDeDiseno(1920f, 1080f, 0.82f), 0.0001f)
    }

    @Test fun enAutomaticoMandaElEscaladoDeWindows() {
        fun auto(e: Float) = factorDeInterfaz(TamanoInterfaz.Automatico, e)
        for (e in listOf(1.5f, 1.75f, 2f, 3f)) assertEquals(1f, auto(e), "$e: la Legion Go no cambia")
        for (e in listOf(1.11f, 1.25f, 1.49f)) assertEquals(0.92f, auto(e), "$e")
        for (e in listOf(1f, 1.1f)) assertEquals(0.82f, auto(e), "$e")
    }

    @Test fun losDemasTamanosNoDependenDelEscalado() {
        for (e in listOf(1f, 1.25f, 2f)) {
            assertEquals(1f, factorDeInterfaz(TamanoInterfaz.Normal, e))
            assertEquals(0.85f, factorDeInterfaz(TamanoInterfaz.Compacto, e))
            assertEquals(0.72f, factorDeInterfaz(TamanoInterfaz.MuyCompacto, e))
        }
    }

    @Test fun elTamanoSeGuardaYSinElEsAutomatico() {
        val p = java.util.Properties()
        AjustesGenerales().apply { tamanoInterfaz = TamanoInterfaz.MuyCompacto }.escribir(p)
        assertEquals(TamanoInterfaz.MuyCompacto, AjustesGenerales().apply { leer(p) }.tamanoInterfaz)
        p.setProperty("tamanoInterfaz", "Gigante")
        assertEquals(TamanoInterfaz.Automatico, AjustesGenerales().apply { leer(p) }.tamanoInterfaz)
        assertEquals(TamanoInterfaz.Automatico, AjustesGenerales().apply { leer(java.util.Properties()) }.tamanoInterfaz)
    }
}
