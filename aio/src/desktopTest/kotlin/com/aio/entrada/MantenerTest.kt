@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.aio.entrada

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * «Mantener para activar»: lo que hacen L3, R3, B en el reproductor, M, P, Esc y Mantener Vista. Con un reloj de mentira
 * (sin esperar de verdad).
 */
class MantenerTest {
    private class Banco {
        var t = 0L
        val d = Despachador { t }
        var activadas = 0
        var toques = 0
        var pantalla = mutableListOf<EventoEntrada>()
        init { d.agregar { pantalla += it; true } }

        fun regla(b: Boton = Boton.L3, ms: Long = 600, conToque: Boolean = false, habilitada: () -> Boolean = { true }) =
            d.mantenedor.registrar(
                ReglaMantener(b, ms, { "algo" }, alActivar = { activadas++ }, alToque = if (conToque) ({ toques++ }) else null, habilitada = habilitada),
            )

        fun pulsar(b: Boton, a: Aparato = Aparato.Control) = d.enviar(EventoEntrada(b, TipoEvento.Pulsar, a))
        fun repetir(b: Boton, a: Aparato = Aparato.Control) = d.enviar(EventoEntrada(b, TipoEvento.Repetir, a))
        fun soltar(b: Boton, a: Aparato = Aparato.Control) = d.enviar(EventoEntrada(b, TipoEvento.Soltar, a))
        fun avanzar(ms: Long) { t += ms; d.mantenedor.paso() }
    }

    @Test fun mantenerLlenaElCirculoYAlLlegarAlTiempoActiva() {
        val b = Banco(); b.regla()
        assertNull(b.d.mantenedor.actual)
        assertTrue(b.pulsar(Boton.L3), "el botón lo toma el mantenedor")
        val m = assertNotNull(b.d.mantenedor.actual, "el círculo aparece al empezar")
        assertEquals(0f, m.progreso(b.t))
        b.avanzar(300)
        assertEquals(0, b.activadas)
        assertEquals(0.5f, m.progreso(b.t), 0.01f)
        b.avanzar(310)
        assertEquals(1, b.activadas, "a los 600 ms se activa")
        assertNull(b.d.mantenedor.actual, "y el círculo se va")
        b.avanzar(2000)
        assertEquals(1, b.activadas, "una sola vez aunque se siga mantenido")
        b.soltar(Boton.L3)
        assertEquals(1, b.activadas, "soltar después de activarlo no hace nada más")
        assertEquals(0, b.pantalla.size, "ninguna pantalla vio el botón")
    }

    @Test fun soltarAntesCancelaYElBotonNoHaceNada() {
        val b = Banco(); b.regla()
        b.pulsar(Boton.L3)
        b.avanzar(500)
        assertTrue(b.soltar(Boton.L3))
        assertNull(b.d.mantenedor.actual, "el círculo se cancela")
        b.avanzar(5000)
        assertEquals(0, b.activadas)
        assertEquals(0, b.pantalla.size, "ni siquiera como un toque a la pantalla")
    }

    @Test fun elToqueDeBSoloOcurreSiSeSoltoAntesDeTiempo() {
        val b = Banco(); b.regla(Boton.B, 800, conToque = true)
        // toque corto: solo el toque
        b.pulsar(Boton.B); b.avanzar(200); b.soltar(Boton.B)
        assertEquals(1, b.toques); assertEquals(0, b.activadas)
        // mantenido: solo salir, y al soltar no hay toque
        b.pulsar(Boton.B); b.avanzar(850)
        assertEquals(1, b.activadas, "salir")
        b.soltar(Boton.B)
        assertEquals(1, b.toques, "el toque no se suma al soltar un mantenido: nada de dobles acciones")
        assertEquals(1, b.activadas)
        // mientras se mantiene, B no llega a nadie más
        assertEquals(0, b.pantalla.size)
    }

    @Test fun lasRepeticionesDeUnBotonMantenidoSeConsumen() {
        val b = Banco(); b.regla(Boton.B, 800, conToque = true)
        b.pulsar(Boton.B)
        assertTrue(b.repetir(Boton.B, Aparato.Teclado), "el teclado repite el KeyDown")
        assertEquals(0, b.pantalla.size)
        b.soltar(Boton.B)
        assertEquals(1, b.toques)
    }

    @Test fun sinReglaOConReglaApagadaElBotonSigueSuCamino() {
        val b = Banco()
        assertFalse(b.d.mantenedor.maneja(Boton.L3))
        b.pulsar(Boton.L3); b.soltar(Boton.L3)
        assertEquals(listOf(TipoEvento.Pulsar, TipoEvento.Soltar), b.pantalla.map { it.tipo }, "sin regla L3 es un botón normal")
        b.pantalla.clear()
        var activa = false
        b.regla(Boton.R3, habilitada = { activa })
        b.pulsar(Boton.R3); b.soltar(Boton.R3)
        assertEquals(2, b.pantalla.size, "con la regla apagada (R3 sin película) no se come el botón")
        assertEquals(0, b.activadas)
    }

    @Test fun siLaReglaDejaDeValerMientrasSeMantieneSeCancela() {
        val b = Banco()
        var activa = true
        b.regla(habilitada = { activa })
        b.pulsar(Boton.L3); b.avanzar(300)
        activa = false
        b.avanzar(400)
        assertEquals(0, b.activadas)
        assertNull(b.d.mantenedor.actual)
    }

    @Test fun laVentanaQuePierdeElFrenteCancelaLoQueSeMantenia() {
        val b = Banco(); b.regla()
        var alFrente = true
        b.d.paraAio = { alFrente }
        b.pulsar(Boton.L3); b.avanzar(300)
        alFrente = false
        assertFalse(b.pulsar(Boton.Arriba), "con un juego al frente el control no es de AIO")
        assertNull(b.d.mantenedor.actual)
        alFrente = true
        b.avanzar(1000)
        assertEquals(0, b.activadas)
    }

    @Test fun laPruebaDeBotonesSuspendeElMantener() {
        val b = Banco(); b.regla()
        b.d.mantenedor.suspendido = true
        b.pulsar(Boton.L3); b.avanzar(900); b.soltar(Boton.L3)
        assertEquals(0, b.activadas)
        assertEquals(2, b.pantalla.size, "L3 llega como botón normal para verse en el dibujo")
        b.d.mantenedor.suspendido = false
        b.pantalla.clear()
        b.pulsar(Boton.L3); b.avanzar(700)
        assertEquals(1, b.activadas)
    }

    @Test fun elMantenerExternoDeMantenerVistaTambienSeDibuja() {
        val b = Banco()
        assertNull(b.d.mantenedor.visible)
        b.d.mantenedor.externo = Mantenido("menuRapido", "Menú rápido", 0, 800)
        assertEquals("Menú rápido", b.d.mantenedor.visible?.etiqueta)
        b.d.mantenedor.externo = null
        assertNull(b.d.mantenedor.visible)
    }

    // ───────────── el teclado: M, P, Esc, Retroceso, Inicio

    private fun tecla(b: Banco, k: Key, tipo: KeyEventType = KeyEventType.KeyDown) = b.d.tecla(KeyEvent(k, tipo))

    @Test fun mYPDelTecladoSonL3YR3MantenidosYSusRepeticionesNoReinician() {
        val b = Banco(); b.regla(Boton.L3); b.regla(Boton.R3, 600)
        assertTrue(tecla(b, Key.M))
        b.avanzar(300)
        assertTrue(tecla(b, Key.M), "el KeyDown repetido de mantener la tecla")
        b.avanzar(350)
        assertEquals(1, b.activadas, "M mantenida activa L3 una vez, sin que la repetición reinicie el tiempo")
        tecla(b, Key.M, KeyEventType.KeyUp)
        assertTrue(tecla(b, Key.P)); b.avanzar(700); tecla(b, Key.P, KeyEventType.KeyUp)
        assertEquals(2, b.activadas, "P es R3")
        // un toque corto de M no hace nada
        tecla(b, Key.M); b.avanzar(100); tecla(b, Key.M, KeyEventType.KeyUp)
        assertEquals(2, b.activadas)
        assertTrue(b.pantalla.isEmpty())
    }

    @Test fun conUnaCajaDeTextoEnfocadaInicioMYPSonDelTexto() {
        val b = Banco(); b.regla(Boton.L3); b.regla(Boton.R3)
        val campo = Any()
        b.d.campoConFoco(campo, true)
        assertTrue(b.d.escribiendo)
        assertFalse(tecla(b, Key.MoveHome), "Inicio mueve el cursor y no abre el menú lateral")
        assertFalse(tecla(b, Key.M), "M se escribe")
        assertFalse(tecla(b, Key.P), "P se escribe")
        assertFalse(tecla(b, Key.Q), "Q también")
        b.avanzar(2000)
        assertEquals(0, b.activadas)
        assertTrue(b.pantalla.isEmpty(), "ninguna pantalla vio nada")
        // al salir de la caja, vuelven a ser botones
        b.d.campoConFoco(campo, false)
        assertFalse(b.d.escribiendo)
        assertTrue(tecla(b, Key.MoveHome), "sin texto, Inicio es la Guía")
        assertEquals(Boton.Guia, b.pantalla.single().boton)
        assertTrue(tecla(b, Key.M))
    }

    @Test fun dosCajasDeTextoNoSeMarcanComoLibresHastaQueLasDosPierdenElFoco() {
        val d = Despachador()
        val a = Any(); val c = Any()
        d.campoConFoco(a, true); d.campoConFoco(c, true)
        d.campoConFoco(a, false)
        assertTrue(d.escribiendo)
        d.campoConFoco(c, false)
        assertFalse(d.escribiendo)
    }
}
