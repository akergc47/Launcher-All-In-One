@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.aio.menus

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.unit.Density
import com.aio.app.AppAio
import com.aio.app.EstadoAio
import com.aio.avisos.AjustesAvisos
import com.aio.avisos.CategoriaAviso
import com.aio.avisos.ServicioAvisos
import com.aio.avisos.textoHace
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.EventoEntrada
import com.aio.entrada.TipoEvento
import com.aio.juegos.EstadoJuegos
import com.aio.juegos.PestanaJuegos
import com.aio.prueba.enHiloUi
import com.aio.shell.Seccion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Menú lateral y avisos: lo que hacen los botones y lo que se guarda. */
class MenusTest {
    private fun ev(b: Boton, t: TipoEvento = TipoEvento.Pulsar) = EventoEntrada(b, t, Aparato.Control)

    @Test fun detrasDeUnJuegoNoPasaNingunBoton() {
        val d = Despachador()
        var usados = 0
        d.agregar { usados++; true }
        d.paraAio = { false }
        for (b in listOf(Boton.A, Boton.Vista, Boton.Menu, Boton.Guia)) assertFalse(d.enviar(ev(b)), "$b con un juego al frente no es para AIO")
        assertEquals(0, usados)
        d.paraAio = { true }
        assertTrue(d.enviar(ev(Boton.A)))
        assertEquals(1, usados, "con AIO al frente, todo llega como siempre")
    }

    @Test fun avisos() {
        var hora = 1_000_000L
        val ajustes = AjustesAvisos()
        val s = ServicioAvisos(ajustes, reloj = { hora })
        s.mandar(CategoriaAviso.Descargas, "Bodycam está listo", "Descarga completa")
        assertEquals(1, s.historial.size)
        assertEquals(1, s.enPantalla.size)
        assertEquals(1, s.sinLeer)
        ajustes.apagadas = setOf(CategoriaAviso.Descargas)
        assertNull(s.mandar(CategoriaAviso.Descargas, "Otro juego está listo"), "una categoría apagada no avisa")
        ajustes.emergentes = false
        assertNotNull(s.mandar(CategoriaAviso.Juegos, "Algo falló"))
        assertEquals(1, s.enPantalla.size, "sin avisos emergentes solo queda en el centro")
        assertEquals("Algo falló", s.historial.first().titulo, "el más nuevo arriba")
        hora += 12 * 60_000
        assertEquals("hace 12 min", s.hace(s.historial.first()))
        assertEquals("ahora", textoHace(10_000))
        assertEquals("hace 2 h", textoHace(2 * 3_600_000L + 5))
        s.vaciar()
        assertTrue(s.historial.isEmpty() && s.enPantalla.isEmpty() && s.sinLeer == 0)
        // detrás de un juego no sale abajo
        val detras = ServicioAvisos(AjustesAvisos(), alFrente = { false })
        detras.mandar(CategoriaAviso.Sistema, "Música no tiene nada cargado")
        assertEquals(0, detras.enPantalla.size)
        assertEquals(1, detras.historial.size)
        // se guardan
        val p = java.util.Properties()
        val a = AjustesAvisos().apply { emergentes = false; duracion = 10; apagadas = setOf(CategoriaAviso.Sistema) }
        a.escribir(p)
        val b = AjustesAvisos().apply { leer(p) }
        assertEquals(false, b.emergentes)
        assertEquals(10, b.duracion)
        assertEquals(setOf(CategoriaAviso.Sistema), b.apagadas)
    }

    private fun tecla(escena: ImageComposeScene, tecla: Key) {
        escena.sendKeyEvent(KeyEvent(tecla, KeyEventType.KeyDown))
        escena.sendKeyEvent(KeyEvent(tecla, KeyEventType.KeyUp))
        escena.render(0)
    }

    @Test fun enLaAppConElTeclado() = enHiloUi {
        val estado = EstadoAio(persistir = false)
        val juegos = EstadoJuegos()
        val e = ImageComposeScene(1440, 810, Density(1f)) {
            AppAio(cine = com.aio.datos.MotorCineMuestra(), abrirEnlace = {}, estado = estado, juegos = juegos)
        }
        try {
            e.render(0)
            tecla(e, Key.MoveHome)
            assertTrue(estado.menuPrincipal, "Inicio (Guía) abre el menú principal")
            tecla(e, Key.DirectionDown)
            tecla(e, Key.Enter)
            assertTrue(estado.menuPrincipal, "Juegos abre su lista: Biblioteca, Descubrir y Descargas")
            tecla(e, Key.Enter)
            assertFalse(estado.menuPrincipal)
            assertEquals(Seccion.Juegos, estado.seccion, "Juegos › Biblioteca")
            assertEquals(PestanaJuegos.Biblioteca, juegos.pestana)
            // Energía › Suspender pide confirmación; B la cancela sin cerrar el menú
            tecla(e, Key.MoveHome)
            repeat(10) { tecla(e, Key.DirectionDown) }
            tecla(e, Key.DirectionRight)
            tecla(e, Key.DirectionDown)
            tecla(e, Key.Enter)
            tecla(e, Key.Escape)
            assertTrue(estado.menuPrincipal, "B quita la confirmación y el menú sigue abierto")
            tecla(e, Key.Escape)
            tecla(e, Key.Escape)
            assertFalse(estado.menuPrincipal)

            estado.centroAvisos = true
            e.render(0)
            tecla(e, Key.Escape)
            assertFalse(estado.centroAvisos, "B cierra el centro de notificaciones")
        } finally { e.close() }
    }
}
