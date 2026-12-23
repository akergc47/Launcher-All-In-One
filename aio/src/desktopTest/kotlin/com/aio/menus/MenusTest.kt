@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.aio.menus

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.unit.Density
import com.aio.app.AppAio
import com.aio.app.EstadoAio
import com.aio.avisos.DestinoAviso
import com.aio.avisos.IconoAviso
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
        val s = ServicioAvisos(reloj = { hora })
        s.mandar("Bodycam está listo", "Descarga completa")
        s.mandar("Algo falló", alerta = true)
        assertEquals(2, s.sinLeer)
        assertEquals("Algo falló", s.historial.first().titulo, "la más nueva arriba")
        hora += 12 * 60_000
        assertEquals("hace 12 min", s.hace(s.historial.first()))
        assertEquals("ahora", textoHace(10_000))
        assertEquals("hace 2 h", textoHace(2 * 3_600_000L + 5))
        s.marcarLeidos()
        assertEquals(0, s.sinLeer); assertEquals(2, s.historial.size, "leídas, siguen en la lista")
        repeat(80) { s.mandar("n$it") }
        assertEquals(50, s.historial.size, "no crece sin fin")
        s.vaciar()
        assertTrue(s.historial.isEmpty() && s.sinLeer == 0)
    }

    /** Las notificaciones viven en el menú lateral: se despliegan ahí, quedan leídas, A lleva a donde pasó y X las borra. */
    @Test fun lasNotificacionesSeLeenEnElMenuLateral() = enHiloUi {
        val estado = EstadoAio(persistir = false)
        val juegos = EstadoJuegos()
        val d = Despachador()
        val avisos = ServicioAvisos()
        val e = ImageComposeScene(1440, 810, Density(1f)) {
            AppAio(cine = com.aio.datos.MotorCineMuestra(), abrirEnlace = {}, estado = estado, juegos = juegos, despachador = d, avisos = avisos)
        }
        fun pintar() { repeat(3) { e.render(0).close() } }
        fun boton(b: Boton) { d.enviar(ev(b)); d.enviar(ev(b, TipoEvento.Soltar)); pintar() }
        fun foto() = e.render(0).use { org.jetbrains.skia.Bitmap.makeFromImage(it).use { b -> (0 until 1440 step 7).flatMap { x -> (0 until 760 step 7).map { y -> b.getColor(x, y) } } } }
        try {
            pintar()
            val antes = foto()
            avisos.mandar("Celeste está listo", "Descarga completa", IconoAviso.Descarga, abrir = DestinoAviso.DescargasJuegos)
            repeat(40) { avisos.mandar("Control conectado", "Xbox o compatible", IconoAviso.Control) }
            pintar()
            assertEquals(antes, foto(), "nada sale encima de la pantalla: solo el punto en el acceso al menú")
            fun abrirLista() { boton(Boton.Menu); repeat(4) { boton(Boton.Abajo) }; boton(Boton.A) }
            abrirLista()
            assertTrue(estado.menuPrincipal)
            assertEquals(0, avisos.sinLeer, "al desplegarlas quedan leídas")
            // la primera que se mandó es la última de la lista
            repeat(40) { boton(Boton.Abajo) }
            boton(Boton.A)
            assertFalse(estado.menuPrincipal)
            assertEquals(Seccion.Juegos, estado.seccion); assertEquals(PestanaJuegos.Descargas, juegos.pestana, "A lleva a donde pasó")
            // X las borra sin salir del menú; se está en Juegos: Notificaciones queda tres abajo
            boton(Boton.Menu); repeat(3) { boton(Boton.Abajo) }; boton(Boton.A); boton(Boton.X)
            assertTrue(avisos.historial.isEmpty() && estado.menuPrincipal)
            boton(Boton.A)
            assertTrue(estado.menuPrincipal, "«No hay notificaciones» no hace nada")
        } finally { e.close() }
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
        } finally { e.close() }
    }
}
