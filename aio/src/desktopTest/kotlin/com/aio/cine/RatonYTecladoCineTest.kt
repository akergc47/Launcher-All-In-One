@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.aio.cine

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventType
import com.aio.cine.calendario.FilasCalendario
import com.aio.cine.calendario.FuentesFalsas
import com.aio.entrada.Boton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Cine con el ratón: pasar encima, clic y rueda (el teclado manda los mismos botones que el control: lo prueba CineTest). */
class RatonYTecladoCineTest {
    private fun EscenaCine.mover(x: Int, y: Int) { escena.sendPointerEvent(PointerEventType.Move, Offset(x.toFloat(), y.toFloat())); cuadros(2) }
    private fun EscenaCine.clic(x: Int, y: Int) {
        mover(x, y)
        escena.sendPointerEvent(PointerEventType.Press, Offset(x.toFloat(), y.toFloat()), button = PointerButton.Primary)
        escena.sendPointerEvent(PointerEventType.Release, Offset(x.toFloat(), y.toFloat()), button = PointerButton.Primary)
        cuadros(3)
    }
    private fun EscenaCine.rueda(y: Float) { escena.sendPointerEvent(PointerEventType.Scroll, Offset(700f, 600f), scrollDelta = Offset(0f, y)); cuadros(2) }

    @Test fun unClicEnUnaPestanaLaAbreYEnUnTituloLoEnfocaYLuegoLoAbre() = conCine {
        esperar(500)
        clic(655, 61)
        assertEquals(PestanaCine.Biblioteca, estado.pestana)
        clic(380, 61)
        assertEquals(PestanaCine.Inicio, estado.pestana)
        foco.enfocar(FilaSeguir, 0); esperar(500)
        clic(535, 550)
        assertNull(estado.arriba, "el primer clic lo enfoca")
        assertEquals("$FilaSeguir:2", donde)
        esperar(600)
        clic(175, 550)
        assertTrue(motor.pedidos.any { it.startsWith("fuentes:") }, "el segundo lo abre (está primero en su fila): ${motor.pedidos}")
        clic(1030, 61)
    }

    @Test fun laRuedaBajaYSubePorLasFilasDelInicio() = conCine {
        esperar(200)
        rueda(1f)
        assertEquals("cinemeta:movie:top", foco.fila)
        Thread.sleep(140)
        rueda(-1f)
        assertEquals(FilaSeguir, foco.fila)
    }

    @Test fun lasLetrasDeBuscarConElRaton() = conCine(preparar = { it.pestana = PestanaCine.Buscar }) {
        // la «d»
        clic(157, 317)
        assertEquals("d", estado.busqueda)
        // un clic en la caja pasa a escribir con el teclado físico; B (Esc) la suelta sin borrar
        clic(300, 150)
        assertEquals(FilasBuscar.Caja, foco.fila)
        assertTrue(d.escribiendo)
        boton(Boton.B)
        assertEquals("d", estado.busqueda, "Esc deja la caja y no borra")
        assertEquals(0, salidas)
    }

    @Test fun elCalendarioConElRaton() = conCine(calendario = calendarioDe(FuentesFalsas.ejemplo(), "2026-12-21T18:00:00Z"), preparar = { it.pestana = PestanaCine.Calendario }) {
        esperar(300)
        // pasar por el 25 lo elige; un clic va a sus estrenos, y uno en un estreno abre su ficha
        mover(715, 600)
        assertEquals("2026-12-25", "${estado.calendario.dia}")
        clic(715, 600)
        assertEquals(FilasCalendario.Panel, foco.fila)
        esperar(500)
        clic(1150, 250)
        assertTrue(estado.arriba is PantallaCine.Ficha)
        estado.volver(); cuadros(2)
        // la flecha del mes
        clic(378, 142)
        assertEquals("2027-01", "${estado.calendario.mes}")
        assertFalse(estado.pestana != PestanaCine.Calendario)
    }
}
