@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.aio.juegos

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.aio.datos.MuestraFicha
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.EventoEntrada
import com.aio.entrada.LocalDespachador
import com.aio.entrada.TipoEvento
import com.aio.prueba.enHiloUi
import com.aio.ui.ConEstiloBase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Pasar al juego anterior o siguiente desde la página de un juego (LB / RB), sin volver a la lista. */
class FichaAlLadoTest {
    @Test fun elJuegoDeAlLadoSigueLaListaDeDondeSeAbrio() {
        val e = EstadoJuegos()
        e.abrirFicha("b", listOf("a", "b", "c"), OrigenFicha.Biblioteca)
        assertEquals("b", e.ficha)
        assertEquals("a", e.juegoAlLado("b", -1))
        assertEquals("c", e.juegoAlLado("b", 1))
        assertNull(e.juegoAlLado("a", -1), "el primero no tiene anterior")
        assertNull(e.juegoAlLado("c", 1), "el último no tiene siguiente")
        assertNull(e.juegoAlLado("z", 1), "un juego que no está en la lista no tiene vecinos")
        e.abrirFicha("x", listOf("x", "y"), OrigenFicha.Carrusel)
        assertEquals(OrigenFicha.Carrusel, e.origenFicha)
        assertEquals("y", e.juegoAlLado("x", 1))
        e.abrirDescarga("m", listOf("l", "m", "n"))
        assertEquals(OrigenFicha.Descubrir, e.origenFicha)
        assertEquals("n", e.juegoAlLado("m", 1), "también en la página de descarga de Descubrir")
    }

    @Test fun lbYRbPasanAlJuegoDeAlLadoYNoSalenDeLaPagina() = enHiloUi {
        val d = Despachador()
        var anterior = 0
        var siguiente = 0
        var cerro = 0
        val s = ImageComposeScene(1440, 810, Density(1f)) {
            CompositionLocalProvider(LocalDespachador provides d) {
                ConEstiloBase {
                    FichaJuego(
                        MuestraFicha.ficha, EstadoFicha(calificacion = 4),
                        acciones = AccionesFicha(alAnterior = { anterior++ }, alSiguiente = { siguiente++ }, alCerrar = { cerro++ }),
                    )
                }
            }
        }
        try {
            repeat(3) { s.render(0) }
            fun toque(b: Boton) {
                d.enviar(EventoEntrada(b, TipoEvento.Pulsar, Aparato.Control)); d.enviar(EventoEntrada(b, TipoEvento.Soltar, Aparato.Control))
                repeat(2) { s.render(0) }
            }
            toque(Boton.RB)
            assertEquals(1, siguiente, "RB: juego siguiente")
            toque(Boton.LB)
            assertEquals(1, anterior, "LB: juego anterior")
            assertEquals(0, cerro, "ni LB ni RB cierran la página")
            toque(Boton.B)
            assertEquals(1, cerro, "B sí cierra")
        } finally { s.close() }
    }

    @Test fun sinVecinoLbYRbNoHacenNada() = enHiloUi {
        val d = Despachador()
        var cerro = 0
        val s = ImageComposeScene(1440, 810, Density(1f)) {
            CompositionLocalProvider(LocalDespachador provides d) {
                ConEstiloBase { FichaJuego(MuestraFicha.ficha, EstadoFicha(), acciones = AccionesFicha(alCerrar = { cerro++ })) }
            }
        }
        try {
            repeat(3) { s.render(0) }
            for (b in listOf(Boton.LB, Boton.RB)) {
                d.enviar(EventoEntrada(b, TipoEvento.Pulsar, Aparato.Control)); d.enviar(EventoEntrada(b, TipoEvento.Soltar, Aparato.Control)); s.render(0)
            }
            assertEquals(0, cerro)
            assertTrue(true)
        } finally { s.close() }
    }
}
