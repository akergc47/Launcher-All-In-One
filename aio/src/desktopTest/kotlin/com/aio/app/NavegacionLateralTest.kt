@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.aio.app

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import com.aio.cine.EstadoCine
import com.aio.cine.PestanaCine
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.EventoEntrada
import com.aio.entrada.LecturaPad
import com.aio.entrada.MezcladorControles
import com.aio.entrada.TipoEvento
import com.aio.juegos.EstadoJuegos
import com.aio.juegos.PestanaJuegos
import com.aio.musica.EstadoMusica
import com.aio.prueba.enHiloUi
import com.aio.shell.Seccion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * El menú lateral (sin barra arriba): Guía, Menú solo y la tecla Inicio lo abren; Vista + Menú abre el menú rápido y no
 * el lateral; LB/RB ya no cambian de sección (ni de pestaña en Cine y Música); B en la raíz de una sección abre el menú;
 * desde el menú se va a cada parte; y el acceso de abajo a la izquierda lo abre con un clic.
 */
class NavegacionLateralTest {
    private class Prueba(val e: ImageComposeScene, val d: Despachador, val estado: EstadoAio, val juegos: EstadoJuegos, val cine: EstadoCine, val musica: EstadoMusica) {
        private val mezclador = MezcladorControles()
        private var t = 0L

        fun tecla(k: Key, alt: Boolean = false) {
            e.sendKeyEvent(KeyEvent(k, KeyEventType.KeyDown, isAltPressed = alt))
            e.sendKeyEvent(KeyEvent(k, KeyEventType.KeyUp, isAltPressed = alt))
            e.render(0)
        }

        /** Un botón del control (ya convertido a botón de AIO). */
        fun boton(b: Boton) {
            d.enviar(EventoEntrada(b, TipoEvento.Pulsar, Aparato.Control))
            d.enviar(EventoEntrada(b, TipoEvento.Soltar, Aparato.Control))
            e.render(0)
        }

        /** Lecturas del control una tras otra (cada una 16 ms después), pasando por el mezclador como en la app. */
        fun control(vararg lecturas: Set<Boton>) {
            for (l in lecturas) {
                mezclador.paso(listOf(LecturaPad(l)), t).forEach { d.enviar(it) }
                t += 16
                e.render(0)
            }
        }

        fun clic(x: Float, y: Float) {
            e.sendPointerEvent(PointerEventType.Move, Offset(x, y))
            e.sendPointerEvent(PointerEventType.Press, Offset(x, y))
            e.sendPointerEvent(PointerEventType.Release, Offset(x, y))
            e.render(0)
        }
    }

    private fun probar(cuerpo: Prueba.() -> Unit) = enHiloUi {
        val estado = EstadoAio(persistir = false)
        val juegos = EstadoJuegos()
        val cine = EstadoCine()
        val musica = EstadoMusica()
        val d = Despachador()
        val e = ImageComposeScene(1440, 810, Density(1f)) {
            AppAio(
                cine = com.aio.datos.MotorCineMuestra(), abrirEnlace = {}, estado = estado, juegos = juegos,
                estadoCine = cine, musica = com.aio.datos.MotorMusicaMuestra(), estadoMusica = musica, despachador = d,
            )
        }
        try {
            e.render(0)
            Prueba(e, d, estado, juegos, cine, musica).cuerpo()
        } finally { e.close() }
    }

    @Test fun guiaMenuYLaTeclaInicioAbrenElMenuLateral() = probar {
        boton(Boton.Guia)
        assertTrue(estado.menuPrincipal, "Guía lo abre")
        boton(Boton.Guia)
        assertFalse(estado.menuPrincipal, "Guía otra vez lo cierra")
        // Menú (≡) solo cuenta al soltarlo
        control(setOf(Boton.Menu))
        assertFalse(estado.menuPrincipal, "mientras se mantiene Menú todavía no (podría venir Vista)")
        control(emptySet())
        assertTrue(estado.menuPrincipal, "Menú solo lo abre al soltarlo")
        control(setOf(Boton.Menu), emptySet())
        assertFalse(estado.menuPrincipal, "Menú otra vez lo cierra")
        tecla(Key.MoveHome)
        assertTrue(estado.menuPrincipal, "la tecla Inicio lo abre")
        tecla(Key.Escape)
        assertFalse(estado.menuPrincipal, "B lo cierra")
        tecla(Key.F10)
        assertTrue(estado.menuPrincipal, "F10 (Menú del teclado) también")
        tecla(Key.MoveHome)
        assertFalse(estado.menuPrincipal)
    }

    @Test fun vistaMasMenuAbreElMenuRapidoYNoElLateral() = probar {
        // primero Menú y luego Vista (lo difícil: Menú solo abriría el lateral)
        control(setOf(Boton.Menu), setOf(Boton.Menu, Boton.Vista), setOf(Boton.Vista), emptySet())
        assertNotNull(estado.menuRapido, "Vista + Menú abre el menú rápido")
        assertFalse(estado.menuPrincipal, "y no el menú lateral")
        tecla(Key.Escape)
        assertNull(estado.menuRapido)
        // al revés: Vista primero
        control(setOf(Boton.Vista), setOf(Boton.Vista, Boton.Menu), setOf(Boton.Menu), emptySet())
        assertNotNull(estado.menuRapido)
        assertFalse(estado.menuPrincipal)
        tecla(Key.Escape)
        // y Alt + Q
        tecla(Key.Q, alt = true)
        assertNotNull(estado.menuRapido, "Alt + Q abre el menú rápido")
        assertFalse(estado.menuPrincipal)
    }

    @Test fun lbYRbNoCambianDeSeccionNiDePestana() = probar {
        boton(Boton.RB); boton(Boton.LB)
        assertEquals(Seccion.Inicio, estado.seccion, "Inicio")
        tecla(Key.E); tecla(Key.Q)
        assertEquals(Seccion.Inicio, estado.seccion, "con el teclado (Q/E) tampoco")
        estado.seccion = Seccion.Cine
        e.render(0)
        val pestanaCine = cine.pestana
        boton(Boton.RB); boton(Boton.LB); boton(Boton.RB)
        assertEquals(Seccion.Cine, estado.seccion, "Cine no se sale por un LB/RB")
        assertEquals(pestanaCine, cine.pestana, "ni cambia de pestaña")
        estado.seccion = Seccion.Musica
        e.render(0)
        val destinoMusica = musica.destino
        boton(Boton.LB); boton(Boton.RB); boton(Boton.LB)
        assertEquals(Seccion.Musica, estado.seccion, "Música no se sale por un LB/RB")
        assertEquals(destinoMusica, musica.destino, "ni cambia de pestaña")
        // LT/RT siguen moviendo las pestañas de Cine
        estado.seccion = Seccion.Cine
        e.render(0)
        boton(Boton.RT)
        assertEquals(PestanaCine.entries[(pestanaCine.ordinal + 1) % PestanaCine.entries.size], cine.pestana, "RT: pestaña siguiente de Cine")
    }

    @Test fun bEnLaRaizDeUnaSeccionAbreElMenuLateral() = probar {
        tecla(Key.Escape)
        assertTrue(estado.menuPrincipal, "Inicio: B abre el menú lateral")
        assertEquals(Seccion.Inicio, estado.seccion)
        tecla(Key.Escape)
        assertFalse(estado.menuPrincipal)
        for (s in listOf(Seccion.Juegos, Seccion.Cine, Seccion.Musica)) {
            estado.seccion = s
            e.render(0)
            tecla(Key.Escape)
            assertTrue(estado.menuPrincipal, "$s: B sin nada que regresar abre el menú lateral")
            assertEquals(s, estado.seccion, "$s: no se sale de la sección")
            tecla(Key.Escape)
            assertFalse(estado.menuPrincipal)
        }
    }

    @Test fun desdeElMenuLateralSeVaATodasPartes() = probar {
        // abre con el enfoque en donde estás (Inicio) y con Música y Cine: Inicio, Biblioteca, Descubrir, Descargas,
        // Música, Cine, Buscar, Notificaciones, Configuración, Controles, Energía
        tecla(Key.MoveHome)
        repeat(4) { tecla(Key.DirectionDown) }
        tecla(Key.Enter)
        assertEquals(Seccion.Musica, estado.seccion, "Música")
        assertFalse(estado.menuPrincipal)
        tecla(Key.MoveHome)
        tecla(Key.DirectionDown)
        tecla(Key.Enter)
        assertEquals(Seccion.Cine, estado.seccion, "abre en Música: uno abajo es Cine")
        // Notificaciones
        tecla(Key.MoveHome)
        repeat(2) { tecla(Key.DirectionDown) }
        tecla(Key.Enter)
        assertTrue(estado.centroAvisos, "Notificaciones abre el centro de notificaciones")
        tecla(Key.Escape)
        assertFalse(estado.centroAvisos)
        // Buscar › En tu biblioteca de juegos: Juegos › Biblioteca con el enfoque en su búsqueda
        tecla(Key.MoveHome)
        tecla(Key.DirectionDown)
        tecla(Key.Enter)
        tecla(Key.Enter)
        assertEquals(Seccion.Juegos, estado.seccion)
        assertEquals(PestanaJuegos.Biblioteca, juegos.pestana)
        e.render(0)
        assertFalse(juegos.pedirBusqueda, "la Biblioteca tomó el pedido de búsqueda (su caja queda enfocada)")
        // Buscar › En Música
        tecla(Key.MoveHome)
        repeat(5) { tecla(Key.DirectionDown) }
        tecla(Key.Enter)
        repeat(2) { tecla(Key.DirectionDown) }
        tecla(Key.Enter)
        assertEquals(Seccion.Musica, estado.seccion)
        assertEquals(com.aio.musica.DestinoMusica.Buscar, musica.destino, "Buscar › En Música")
    }

    @Test fun elAccesoDeAbajoALaIzquierdaAbreElMenuConUnClic() = probar {
        clic(48f, 789f)
        assertTrue(estado.menuPrincipal, "un clic en «≡ Menú» abre el menú lateral")
        clic(1000f, 400f)
        assertFalse(estado.menuPrincipal, "un clic fuera lo cierra")
    }
}
