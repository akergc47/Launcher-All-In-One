@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.aio.menus

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.unit.Density
import com.aio.app.AppAio
import com.aio.app.EstadoAio
import com.aio.avisos.AjustesAvisos
import com.aio.avisos.CategoriaAviso
import com.aio.avisos.EstiloCapa
import com.aio.avisos.ServicioAvisos
import com.aio.avisos.textoHace
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.EventoEntrada
import com.aio.entrada.LocalDespachador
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

/** Menú rápido, menú principal y avisos: lo que hacen los botones y lo que se guarda. */
class MenusTest {
    private fun ev(b: Boton, t: TipoEvento = TipoEvento.Pulsar) = EventoEntrada(b, t, Aparato.Control)

    @Test fun detrasDeUnJuegoSoloPasaElMenuRapido() {
        val d = Despachador()
        var usados = 0
        var fuera = 0
        d.agregar { usados++; true }
        d.paraAio = { false }
        d.menuRapidoFuera = { fuera++ }
        assertFalse(d.enviar(ev(Boton.A)), "A con un juego al frente no es para AIO")
        assertEquals(0, usados)
        assertTrue(d.enviar(ev(Boton.MenuRapido)))
        d.enviar(ev(Boton.MenuRapido, TipoEvento.Soltar))
        assertEquals(1, fuera, "Vista + Menú abre el menú una vez (al pulsar)")
        assertEquals(0, usados, "y no llega a las pantallas de AIO")
        d.paraAio = { true }
        assertTrue(d.enviar(ev(Boton.A)))
        assertEquals(1, usados, "con AIO al frente, todo llega como siempre")
    }

    @Test fun losAccesosSeGuardanYSeLeen() {
        assertEquals(AccesosDeFabrica, leerAccesos(null))
        assertEquals(AccesosDeFabrica, leerAccesos(""))
        val propios = listOf(FuncionMenu.Captura, FuncionMenu.Volumen, FuncionMenu.Lossless)
        assertEquals(propios, leerAccesos(escribirAccesos(propios)))
        assertEquals(listOf(FuncionMenu.Brillo), leerAccesos("Brillo,NoExiste,Brillo"), "sin repetidos ni nombres viejos")
        assertEquals(14, AccesosDeFabrica.size)
    }

    @Test fun edicionMueveQuitaYAgrega() {
        val e = EstadoMenuRapido()
        assertTrue(e.mover(FuncionMenu.Volumen, 1))
        assertEquals(FuncionMenu.SalidaAudio, e.accesos[0])
        assertTrue(e.mover(FuncionMenu.Volumen, 4))
        assertEquals(5, e.accesos.indexOf(FuncionMenu.Volumen))
        assertFalse(e.mover(FuncionMenu.SalidaAudio, -1), "al principio ya no se mueve")
        e.quitar(FuncionMenu.Brillo)
        assertFalse(FuncionMenu.Brillo in e.accesos)
        assertTrue(FuncionMenu.Brillo in e.disponibles)
        e.agregar(FuncionMenu.Brillo)
        assertEquals(FuncionMenu.Brillo, e.accesos.last())
        assertEquals(listOf(FuncionMenu.Grabar, FuncionMenu.Lupa, FuncionMenu.Lossless), e.disponibles)
    }

    /** El panel con sus botones, sin la app. */
    private fun conPanel(menu: EstadoMenuRapido, acciones: AccionesMenuRapido, bloque: (Despachador, ImageComposeScene) -> Unit) = enHiloUi {
        val d = Despachador()
        var cerrado = 0
        val escena = ImageComposeScene(1600, 900, Density(1f)) {
            CompositionLocalProvider(LocalDespachador provides d) {
                ManejarMenuRapido(menu, null, acciones) { cerrado++ }
                PanelMenuRapido(menu, CabeceraMenu("7:24", "domingo", null, false, null, null), null, EstiloCapa(), acciones = acciones)
            }
        }
        try {
            escena.render(0)
            bloque(d, escena)
        } finally { escena.close() }
    }

    @Test fun conElControlSeEditaElMenu() {
        val menu = EstadoMenuRapido().apply { edicion = true }
        var guardado = 0
        conPanel(menu, AccionesMenuRapido(alTerminarEdicion = { guardado++; menu.edicion = false })) { d, s ->
            menu.mapa.enfocado = "f:${FuncionMenu.Volumen.name}"
            d.enviar(ev(Boton.A)); s.render(0)
            assertEquals(FuncionMenu.Volumen, menu.levantado, "A levanta el acceso")
            d.enviar(ev(Boton.Derecha)); s.render(0)
            d.enviar(ev(Boton.Abajo)); s.render(0)
            assertEquals(5, menu.accesos.indexOf(FuncionMenu.Volumen), "la cruceta lo mueve (→ uno, ↓ una fila)")
            d.enviar(ev(Boton.A)); s.render(0)
            assertNull(menu.levantado, "A lo suelta")
            d.enviar(ev(Boton.X)); s.render(0)
            assertFalse(FuncionMenu.Volumen in menu.accesos, "X quita el enfocado")
            d.enviar(ev(Boton.B)); s.render(0)
            assertEquals(1, guardado, "B termina y guarda")
        }
    }

    @Test fun aSueltaEligeYMantenerlaEdita() {
        val menu = EstadoMenuRapido()
        val elegidos = mutableListOf<FuncionMenu>()
        var editar = 0
        conPanel(menu, AccionesMenuRapido(alElegir = { elegidos += it }, alEditar = { editar++ })) { d, s ->
            menu.mapa.enfocado = "f:${FuncionMenu.Brillo.name}"
            d.enviar(ev(Boton.A)); d.enviar(ev(Boton.A, TipoEvento.Soltar)); s.render(0)
            assertEquals(listOf(FuncionMenu.Brillo), elegidos, "A (al soltarla) elige")
            d.enviar(ev(Boton.A)); s.render(0)
            Thread.sleep(750)
            s.render(0)
            d.enviar(ev(Boton.A, TipoEvento.Soltar)); s.render(0)
            assertEquals(1, editar, "mantener A pasa a la edición")
            assertEquals(1, elegidos.size, "y al soltarla no elige")
        }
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
        detras.mandar(CategoriaAviso.Sistema, "Captura guardada")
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

    private fun tecla(escena: ImageComposeScene, tecla: Key, alt: Boolean = false) {
        escena.sendKeyEvent(KeyEvent(tecla, KeyEventType.KeyDown, isAltPressed = alt))
        escena.sendKeyEvent(KeyEvent(tecla, KeyEventType.KeyUp, isAltPressed = alt))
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
            tecla(e, Key.Q, alt = true)
            assertNotNull(estado.menuRapido, "Alt + Q abre el menú rápido")
            tecla(e, Key.E)
            assertEquals(Seccion.Inicio, estado.seccion, "con el menú abierto los botones se quedan en él")
            tecla(e, Key.Escape)
            assertNull(estado.menuRapido, "B lo cierra")
            tecla(e, Key.Q, alt = true)
            tecla(e, Key.Q, alt = true)
            assertNull(estado.menuRapido, "Alt + Q otra vez también")

            tecla(e, Key.MoveHome)
            assertTrue(estado.menuPrincipal, "Inicio (Guía) abre el menú principal")
            tecla(e, Key.DirectionDown)
            tecla(e, Key.Enter)
            assertFalse(estado.menuPrincipal)
            assertEquals(Seccion.Juegos, estado.seccion, "Biblioteca lleva a Juegos")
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
