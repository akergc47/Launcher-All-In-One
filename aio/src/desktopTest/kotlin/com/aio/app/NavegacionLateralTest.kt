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
import kotlin.test.assertTrue

/**
 * El menú lateral (sin barra arriba): Guía, Menú y la tecla Inicio lo abren; LB/RB ya no cambian de sección (ni de pestaña en Cine y Música); B en la raíz de una sección abre el menú;
 * desde el menú se va a cada parte; y su indicación, abajo a la derecha, lo abre con un clic.
 */
class NavegacionLateralTest {
    private class Prueba(val e: ImageComposeScene, val d: Despachador, val estado: EstadoAio, val juegos: EstadoJuegos, val cine: EstadoCine, val musica: EstadoMusica) {
        private val mezclador = MezcladorControles()
        private var t = 0L

        fun tecla(k: Key) {
            e.sendKeyEvent(KeyEvent(k, KeyEventType.KeyDown))
            e.sendKeyEvent(KeyEvent(k, KeyEventType.KeyUp))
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
        control(setOf(Boton.Menu))
        assertTrue(estado.menuPrincipal, "Menú (≡) lo abre al presionarlo")
        control(emptySet())
        assertTrue(estado.menuPrincipal, "y soltarlo no lo cierra")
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

    @Test fun vistaMasMenuNoEsUnaCombinacion() = probar {
        control(setOf(Boton.Vista), emptySet())
        assertFalse(estado.menuPrincipal, "Vista sola no abre nada")
        // juntas, cada una hace lo suyo: Menú abre el menú lateral y no hay nada más
        control(setOf(Boton.Vista, Boton.Menu), emptySet())
        assertTrue(estado.menuPrincipal)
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
        // abre con el enfoque en donde estás (Inicio) y con Música y Cine: Inicio, Juegos,
        // Música, Cine, Buscar, Notificaciones, Configuración, Controles, Energía
        tecla(Key.MoveHome)
        repeat(2) { tecla(Key.DirectionDown) }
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
        assertTrue(estado.menuPrincipal, "Notificaciones se despliega ahí mismo, sin salir del menú")
        tecla(Key.Escape)
        assertTrue(estado.menuPrincipal, "Esc cierra la lista")
        tecla(Key.Escape)
        assertFalse(estado.menuPrincipal)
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
        repeat(3) { tecla(Key.DirectionDown) }
        tecla(Key.Enter)
        repeat(2) { tecla(Key.DirectionDown) }
        tecla(Key.Enter)
        assertEquals(Seccion.Musica, estado.seccion)
        assertEquals(com.aio.musica.DestinoMusica.Buscar, musica.destino, "Buscar › En Música")
    }

    @Test fun juegosEsUnaSolaOpcionConSusTresLugares() = probar {
        for ((i, p) in listOf(PestanaJuegos.Biblioteca, PestanaJuegos.Descubrir, PestanaJuegos.Descargas).withIndex()) {
            estado.seccion = Seccion.Inicio
            juegos.pestana = PestanaJuegos.Biblioteca
            e.render(0)
            tecla(Key.MoveHome)
            tecla(Key.DirectionDown)
            tecla(Key.DirectionRight)
            repeat(i) { tecla(Key.DirectionDown) }
            tecla(Key.Enter)
            assertEquals(Seccion.Juegos, estado.seccion)
            assertEquals(p, juegos.pestana)
            assertFalse(estado.menuPrincipal)
        }
        // otra vez: se está en Descargas, y la lista abre ahí
        tecla(Key.MoveHome)
        tecla(Key.Enter)
        tecla(Key.DirectionUp)
        tecla(Key.Enter)
        assertEquals(PestanaJuegos.Descubrir, juegos.pestana, "uno arriba de Descargas")
        // ← cierra la lista sin salir del menú
        tecla(Key.MoveHome)
        tecla(Key.DirectionRight)
        tecla(Key.DirectionLeft)
        assertTrue(estado.menuPrincipal)
        tecla(Key.Escape)
        assertFalse(estado.menuPrincipal)
    }

    @Test fun laIndicacionDelMenuDeInicioLoAbreConUnClic() = probar {
        // abajo a la derecha, la última
        clic(1370f, 782f)
        assertTrue(estado.menuPrincipal, "un clic en «≡ Menú inicio» abre el menú lateral")
        clic(1000f, 400f)
        assertFalse(estado.menuPrincipal, "un clic fuera lo cierra")
    }
}
