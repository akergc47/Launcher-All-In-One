package com.aio.cine

import kotlin.test.Test
import kotlin.test.assertEquals

/** Al llegar fuentes nuevas, la lista no se mueve bajo el enfoque. */
class FuentesSinSaltosTest {
    private fun lista(vararg claves: String) = claves.mapIndexed { i, k -> FuenteCine(i, "x", k, clave = k) }
    private fun probar(antes: List<String>, enfocada: Int, vararg nuevas: String): Triple<String, Int, Int> =
        fuentesSinSaltos(antes, enfocada, lista(*nuevas)).let { Triple(it.fuentes.joinToString("") { f -> f.clave }, it.arriba, it.enfocada) }

    @Test fun loNuevoDeAbajoEntraYLoDeArribaSoloSeCuenta() {
        assertEquals(Triple("abcdz", 0, 1), probar(listOf("a", "b", "c"), 1, "a", "b", "c", "d", "z"))
        assertEquals(Triple("abc", 2, 1), probar(listOf("a", "b", "c"), 1, "1", "2", "a", "b", "c"))
        // llegan más mientras esperan: la cuenta sigue
        assertEquals(Triple("abxc", 3, 1), probar(listOf("a", "b", "c"), 1, "1", "2", "a", "3", "b", "x", "c"))
    }

    @Test fun siSeFueUnaDeArribaLaEnfocadaSigueSiendoLaMisma() {
        assertEquals(Triple("bc", 0, 0), probar(listOf("a", "b", "c"), 1, "b", "c"))
    }

    @Test fun siSeFueLaEnfocadaONoHabiaNadaEntraTodo() {
        assertEquals(Triple("xy", 0, 1), probar(listOf("a", "b", "c"), 2, "x", "y"))
        assertEquals(Triple("xy", 0, 0), probar(emptyList(), 0, "x", "y"))
        assertEquals(Triple("", 0, 0), probar(listOf("a"), 0))
    }

    @Test fun losDatosNuevosDeUnaFuenteSiSeVen() {
        val nuevas = listOf(FuenteCine(0, "x", "n", clave = "n"), FuenteCine(1, "x", "a", tamano = "2 GB", clave = "a"))
        val q = fuentesSinSaltos(listOf("a"), 0, nuevas)
        assertEquals(1, q.fuentes.single().id, "se reproduce la correcta aunque haya cambiado de lugar")
        assertEquals("2 GB", q.fuentes.single().tamano)
        assertEquals(1, q.arriba)
    }
}
