@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.aio.cine

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.unit.Density
import com.aio.app.AppAio
import com.aio.app.EstadoAio
import com.aio.datos.MotorCineMuestra
import com.aio.datos.MuestraCine
import com.aio.prueba.enHiloUi
import com.aio.reproduccion.ControlCine
import com.aio.reproduccion.ControlMusica
import com.aio.reproduccion.LosslessCine
import com.aio.reproduccion.ReglasReproduccion
import com.aio.shell.Seccion
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Cine: navegación (pestañas, pila, reproductor), reglas de reproducción y 60 FPS con Lossless Scaling. */
class CineTest {
    @Test fun lasPestanasDanLaVueltaYNoCambianConAlgoEncima() {
        val e = EstadoCine()
        e.moverPestana(-1)
        assertEquals(PestanaCine.Calendario, e.pestana)
        e.moverPestana(1)
        assertEquals(PestanaCine.Inicio, e.pestana)
        e.abrirFicha(MuestraCine.tlou)
        e.moverPestana(1)
        assertEquals(PestanaCine.Inicio, e.pestana, "con la ficha abierta LT/RT no cambian de pestaña")
    }

    @Test fun laPilaSueltaLoQueQuitaYCerrarReproduccionDejaLaFicha() {
        val e = EstadoCine()
        val sueltas = mutableListOf<PantallaCine>()
        e.alSoltar = { sueltas += it }
        e.abrirFicha(MuestraCine.tlou)
        val fuentes = PantallaCine.Fuentes(1)
        e.abrir(fuentes)
        // reproducción automática: Fuentes se cambia por el reproductor
        e.navegacion(fuentes).reemplazarPorReproductor(7)
        assertEquals(PantallaCine.Reproductor(7), e.arriba)
        assertEquals(listOf<PantallaCine>(fuentes), sueltas)
        assertTrue(e.reproduciendo)
        e.cerrarReproduccion()
        assertTrue(e.arriba is PantallaCine.Ficha, "al abrir un juego se cierra el reproductor; la ficha se queda")
        assertFalse(e.reproduciendo)
        e.irA(PestanaCine.Biblioteca)
        assertNull(e.arriba)
        assertEquals(PestanaCine.Biblioteca, e.pestana)
    }

    @Test fun reglasAlAbrirUnJuegoSeCierraCineYAlVerCineSePausaLaMusica() {
        val r = ReglasReproduccion()
        var cerrado = false
        var pausada = false
        r.cine = object : ControlCine {
            override val reproduciendo = true
            override fun cerrarReproduccion() { cerrado = true }
        }
        r.musica = object : ControlMusica {
            override val sonando = true
            override fun pausarGuardando() { pausada = true }
        }
        r.alAbrirJuego()
        assertTrue(cerrado)
        assertFalse(pausada, "al abrir un juego la música sigue")
        r.alEmpezarCine()
        assertTrue(pausada)
    }

    @Test fun losslessSePausaConElMenuYSeApagaAlSalir() = runBlocking {
        val enviados = mutableListOf<String>()
        val ls = LosslessCine(asegurar = { null }, enviar = { enviados += it; true })
        // se prende desde el menú abierto: queda en pausa hasta cerrarlo
        assertNull(ls.alternar("ctrl+alt+s", menuAbierto = true))
        assertTrue(ls.activo && ls.enPausa)
        assertTrue(enviados.isEmpty())
        ls.alCerrarMenu("ctrl+alt+s")
        assertTrue(ls.corriendo)
        assertEquals(1, enviados.size)
        ls.alAbrirMenu("ctrl+alt+s")
        assertTrue(ls.enPausa)
        ls.alCerrarMenu("ctrl+alt+s")
        assertEquals(3, enviados.size)
        ls.alSalir("ctrl+alt+s")
        assertFalse(ls.activo)
        assertEquals(4, enviados.size, "al salir del reproductor se apaga")
        // sin Lossless Scaling instalado, se avisa y no se prende
        val sin = LosslessCine(asegurar = { "no instalado" }, enviar = { true })
        assertEquals("no instalado", sin.alternar("ctrl+alt+s", false))
        assertFalse(sin.activo)
    }

    private fun tecla(escena: ImageComposeScene, tecla: Key, alt: Boolean = false) {
        escena.sendKeyEvent(KeyEvent(tecla, KeyEventType.KeyDown, isAltPressed = alt))
        escena.sendKeyEvent(KeyEvent(tecla, KeyEventType.KeyUp, isAltPressed = alt))
        escena.render(0)
    }

    @Test fun seNavegaCineConElTecladoHastaElReproductor() = enHiloUi {
        val estado = EstadoAio(persistir = false).apply { seccion = Seccion.Cine }
        val cine = EstadoCine()
        val motor = MotorCineMuestra()
        var reloj = 0L
        val d = com.aio.entrada.Despachador { reloj }
        val e = ImageComposeScene(1440, 810, Density(1f)) {
            AppAio(cine = motor, abrirEnlace = {}, estado = estado, estadoCine = cine, despachador = d)
        }
        try {
            e.render(0)
            tecla(e, Key.PageDown)
            assertEquals(PestanaCine.Buscar, cine.pestana, "RT: pestaña siguiente")
            tecla(e, Key.PageUp)
            assertEquals(PestanaCine.Inicio, cine.pestana)
            // abre una ficha y desde ella las fuentes de un episodio
            cine.abrirFicha(MuestraCine.tlou)
            e.render(0)
            tecla(e, Key.E)
            assertEquals(Seccion.Cine, estado.seccion, "en la ficha, RB cambia de temporada y no de sección")
            cine.abrir(PantallaCine.Fuentes(motor.pedirFuentes(PedidoReproduccion(MuestraCine.tlou, MuestraCine.episodios[2]))))
            e.render(0)
            // la cruceta llega a una fuente y A la reproduce
            tecla(e, Key.DirectionDown)
            repeat(12) { if (cine.arriba !is PantallaCine.Reproductor) { tecla(e, Key.DirectionDown); tecla(e, Key.Enter) } }
            assertTrue(cine.arriba is PantallaCine.Reproductor, "A en una fuente abre el reproductor: ${motor.pedidos}")
            // en el reproductor: LB no cambia de sección; Alt+Q abre el menú rápido y B lo cierra
            tecla(e, Key.Q)
            assertEquals(Seccion.Cine, estado.seccion)
            tecla(e, Key.Q, alt = true)
            assertTrue(motor.menuAbierto)
            tecla(e, Key.Escape)
            assertFalse(motor.menuAbierto)
            assertTrue(cine.arriba is PantallaCine.Reproductor)
            // un toque de B (Esc) ya no saca de la película: solo B mantenido (el motor de muestra no tiene reproductor que lo haga: lo hace Cine)
            tecla(e, Key.Escape)
            assertTrue(cine.arriba is PantallaCine.Reproductor, "un toque de B no sale de la película")
            e.sendKeyEvent(KeyEvent(Key.Escape, KeyEventType.KeyDown))
            reloj += 900
            d.mantenedor.paso()
            e.sendKeyEvent(KeyEvent(Key.Escape, KeyEventType.KeyUp))
            e.render(0)
            assertTrue(cine.arriba is PantallaCine.Fuentes, "B mantenida sale")
            tecla(e, Key.Escape)
            tecla(e, Key.Escape)
            assertNull(cine.arriba)
            tecla(e, Key.Escape)
            assertEquals(Seccion.Cine, estado.seccion, "B sin nada abierto no se sale de Cine…")
            assertTrue(estado.menuPrincipal, "…abre el menú lateral de AIO")
        } finally { e.close() }
    }

    @Test fun enBuscarElTecladoFisicoEscribeEnLaCajaYEscLaSuelta() = enHiloUi {
        val estado = EstadoAio(persistir = false).apply { seccion = Seccion.Cine }
        val cine = EstadoCine().apply { pestana = PestanaCine.Buscar; busqueda = "dune" }
        val d = com.aio.entrada.Despachador()
        val e = ImageComposeScene(1440, 810, Density(1f)) { AppAio(cine = MotorCineMuestra(), abrirEnlace = {}, estado = estado, estadoCine = cine, despachador = d) }
        try {
            repeat(3) { e.render(0) }
            tecla(e, Key.F); repeat(3) { e.render(0) }
            assertTrue(d.escribiendo, "F (Y) pasa a la caja")
            val letra = cine.enfoque(PestanaCine.Buscar).indice(FilasBuscar.Letras)
            tecla(e, Key.E); tecla(e, Key.Q); tecla(e, Key.X)
            assertEquals(letra, cine.enfoque(PestanaCine.Buscar).indice(FilasBuscar.Letras), "ahí la E y la Q son letras")
            assertEquals("dune", cine.busqueda, "y la X no borra")
            tecla(e, Key.Escape); repeat(2) { e.render(0) }
            assertFalse(d.escribiendo)
            assertEquals("dune", cine.busqueda, "Esc deja la caja sin borrar")
            tecla(e, Key.DirectionRight); tecla(e, Key.Enter)
            assertEquals("duneb", cine.busqueda, "y las flechas vuelven al renglón de letras")
            assertFalse(estado.menuPrincipal)
        } finally { e.close() }
    }
}
