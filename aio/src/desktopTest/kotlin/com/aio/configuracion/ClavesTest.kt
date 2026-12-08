package com.aio.configuracion

import kotlin.test.Test
import kotlin.test.assertEquals

class ClavesTest {
    @Test fun pegarIgdbPideIdYLuegoSecreto() {
        val s = ServicioClave.Igdb
        assertEquals("id1:", pegarEn(s, "", "id1"))
        assertEquals("id1:sec", pegarEn(s, "id1:", "sec"))
        // con los dos ya puestos, pegar empieza de nuevo
        assertEquals("id2:", pegarEn(s, "id1:sec", "id2"))
    }

    @Test fun pegarEnLosDemasReemplaza() {
        assertEquals("nueva", pegarEn(ServicioClave.SteamGridDB, "vieja", "nueva"))
    }

    @Test fun cadaServicioTienePasosYPagina() {
        for (s in ServicioClave.entries) {
            assertEquals(true, s.pasos.size >= 3, s.name)
            assertEquals(true, s.direccion.startsWith("https://"), s.name)
        }
    }
}
