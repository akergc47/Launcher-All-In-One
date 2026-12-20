package com.nuvio.app

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AioPantallaPrincipalTest {
    @Test fun elRectanguloInteriorQuedaDentroDeLaPantalla() {
        val p = PantallaPrincipal(x = 0, y = 0, ancho = 1707, alto = 1067, escala = 1.5)
        val r = p.rectanguloInterior()
        assertEquals(40, r.x); assertEquals(40, r.y)
        assertEquals(1707 - 80, r.width); assertEquals(1067 - 80, r.height)
    }

    @Test fun conUnaPrincipalFueraDelOrigenSigueEnEsaPantalla() {
        // el monitor principal puede estar a la izquierda (coordenadas negativas) de otro
        val p = PantallaPrincipal(x = -2560, y = 0, ancho = 2560, alto = 1600, escala = 1.0)
        val r = p.rectanguloInterior()
        assertTrue(r.x >= p.x && r.x + r.width <= p.x + p.ancho)
        assertTrue(r.y >= p.y && r.y + r.height <= p.y + p.alto)
    }

    @Test fun elMargenNuncaAplastaUnaPantallaPequena() {
        val r = PantallaPrincipal(0, 0, 200, 100, 1.0).rectanguloInterior(margen = 500)
        assertTrue(r.width > 0 && r.height > 0)
    }
}
