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
    }
}
