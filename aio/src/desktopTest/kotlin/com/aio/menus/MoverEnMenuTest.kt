package com.aio.menus

import kotlin.test.Test
import kotlin.test.assertEquals

class MoverEnMenuTest {
    @Test
    fun daLaVueltaConUnToqueNuevo() {
        assertEquals(0, moverEnMenu(4, 1, 5, vuelta = true, pulsar = true))
        assertEquals(4, moverEnMenu(0, -1, 5, vuelta = true, pulsar = true))
        assertEquals(3, moverEnMenu(2, 1, 5, vuelta = true, pulsar = true))
    }

    @Test
    fun mantenidaSeDetieneEnLaOrilla() {
        assertEquals(4, moverEnMenu(4, 1, 5, vuelta = true, pulsar = false))
        assertEquals(0, moverEnMenu(0, -1, 5, vuelta = true, pulsar = false))
        assertEquals(1, moverEnMenu(0, 1, 5, vuelta = true, pulsar = false))
    }

    @Test
    fun apagadaNoDaLaVuelta() {
        assertEquals(4, moverEnMenu(4, 1, 5, vuelta = false, pulsar = true))
        assertEquals(0, moverEnMenu(0, -1, 5, vuelta = false, pulsar = true))
    }

    @Test
    fun listasDeUnoOVacias() {
        assertEquals(0, moverEnMenu(0, 1, 1, vuelta = true, pulsar = true))
        assertEquals(0, moverEnMenu(0, -1, 0, vuelta = true, pulsar = true))
    }
}
