@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.aio.app

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.unit.Density
import com.aio.avisos.CategoriaAviso
import com.aio.avisos.ServicioAvisos
import com.aio.cine.EstadoCine
import com.aio.cine.PantallaCine
import com.aio.datos.MotorCineMuestra
import com.aio.datos.MotorMusicaMuestra
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.EventoEntrada
import com.aio.entrada.TipoEvento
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
 * L3 y R3 mantenidos (y M y P del teclado), y B mantenido en el reproductor de Cine, dentro de AIO entera con el motor de
 * muestra y un reloj de mentira.
 */
class AtajosMantenidosTest {
    private class Prueba(
        val e: ImageComposeScene, val d: Despachador, val estado: EstadoAio, val cine: EstadoCine, val motorCine: MotorCineMuestra,
        val musica: MotorMusicaMuestra, val estadoMusica: EstadoMusica, val avisos: ServicioAvisos, private val reloj: () -> Long, private val avanzarReloj: (Long) -> Unit,
    ) {
        fun render() = repeat(3) { e.render(0) }
        fun pulsar(b: Boton) { d.enviar(EventoEntrada(b, TipoEvento.Pulsar, Aparato.Control)); render() }
        fun soltar(b: Boton) { d.enviar(EventoEntrada(b, TipoEvento.Soltar, Aparato.Control)); render() }
        fun toque(b: Boton) { pulsar(b); soltar(b) }
        fun esperar(ms: Long) { avanzarReloj(ms); d.mantenedor.paso(); render() }
        /** Mantiene el botón [ms] y lo suelta. */
        fun mantener(b: Boton, ms: Long = 1000) { pulsar(b); esperar(ms); soltar(b) }

        fun tecla(k: Key, tipo: KeyEventType) { e.sendKeyEvent(KeyEvent(k, tipo)); render() }
        fun mantenerTecla(k: Key, ms: Long = 1000) { tecla(k, KeyEventType.KeyDown); esperar(ms); tecla(k, KeyEventType.KeyUp) }

        fun miniVisible() = estadoMusica.miniAbierto

        /** Pone una película en el reproductor, en Cine. */
        fun verPelicula(): PantallaCine.Reproductor {
            estado.seccion = Seccion.Cine
            val r = PantallaCine.Reproductor(motorCine.pedirFuentes(com.aio.cine.PedidoReproduccion(com.aio.datos.MuestraCine.tlou, com.aio.datos.MuestraCine.episodios[2])))
            cine.abrir(r)
            render()
            return r
        }
    }

    private fun probar(cuerpo: Prueba.() -> Unit) = enHiloUi {
        var t = 0L
        val estado = EstadoAio(persistir = false)
        val cine = EstadoCine()
        val motorCine = MotorCineMuestra()
        val musica = MotorMusicaMuestra()
        val estadoMusica = EstadoMusica()
        val d = Despachador { t }
        val avisos = ServicioAvisos(estado.avisos)
        val e = ImageComposeScene(1440, 810, Density(1f)) {
            AppAio(
                cine = motorCine, abrirEnlace = {}, estado = estado, estadoCine = cine, musica = musica, estadoMusica = estadoMusica,
                despachador = d, avisos = avisos,
            )
        }
        try {
            repeat(3) { e.render(0) }
            Prueba(e, d, estado, cine, motorCine, musica, estadoMusica, avisos, { t }, { t += it }).cuerpo()
        } finally { e.close() }
    }

    // ───────────── L3 y M: el mini reproductor de Música

    @Test fun l3MantenidoAbreYCierraElMiniReproductorEnCualquierParte() = probar {
        val antes = miniVisible()
        mantener(Boton.L3)
        assertEquals(!antes, miniVisible(), "L3 mantenido cambia el mini reproductor")
        mantener(Boton.L3)
        assertEquals(antes, miniVisible(), "y otra vez lo deja como estaba")
    }

    @Test fun l3AbreElMiniAunDentroDeMusica() = probar {
        estado.seccion = Seccion.Musica
        render()
        assertFalse(miniVisible())
        mantener(Boton.L3)
        assertTrue(miniVisible(), "L3 lo abre aun dentro de Música")
        mantener(Boton.L3)
        assertFalse(miniVisible())
    }

    @Test fun l3ConElMenuLateralAbiertoLoCierraYAbreElMini() = probar {
        val antes = miniVisible()
        estado.abrirMenuLateral()
        render()
        mantener(Boton.L3)
        assertEquals(!antes, miniVisible(), "con el menú lateral abierto")
        assertFalse(estado.menuPrincipal, "el mini se queda con el control: el menú lateral se cierra")
    }

    @Test fun unToqueCortoDeL3NoHaceNada() = probar {
        val antes = miniVisible()
        pulsar(Boton.L3); esperar(200); soltar(Boton.L3)
        assertEquals(antes, miniVisible())
        assertTrue(avisos.historial.isEmpty())
    }

    @Test fun l3SinNadaCargadoEnMusicaAvisaYNoPrometeNada() = probar {
        musica.detener()
        render()
        assertNull(musica.ahora.actual)
        mantener(Boton.L3)
        assertFalse(miniVisible())
        val a = assertNotNull(avisos.historial.firstOrNull { it.titulo == "Música no tiene nada cargado" }, "sale un aviso corto")
        assertEquals(CategoriaAviso.Sistema, a.categoria)
    }

    @Test fun mMantenidaDelTecladoEsL3() = probar {
        val antes = miniVisible()
        mantenerTecla(Key.M)
        assertEquals(!antes, miniVisible())
        tecla(Key.M, KeyEventType.KeyDown); esperar(100); tecla(Key.M, KeyEventType.KeyUp)
        assertEquals(!antes, miniVisible(), "un toque de M no cambia nada")
    }

    // ───────────── B mantenido en el reproductor, y lo que nunca saca de la película

    @Test fun enElReproductorUnToqueDeBNoSaleYBMantenidoSi() = probar {
        verPelicula()
        assertTrue(cine.arriba is PantallaCine.Reproductor)
        toque(Boton.B)
        assertTrue(cine.arriba is PantallaCine.Reproductor, "un toque de B no saca de la película")
        assertTrue(motorCine.pedidos.contains("orden:CerrarPanel"), "solo pide cerrar el panel o el menú")
        assertFalse(motorCine.pedidos.contains("orden:Salir"))
        pulsar(Boton.B)
        esperar(300)
        assertNotNull(motorCine.mantenidoIndicado, "el círculo se le pide a la interfaz del reproductor (encima del video)")
        assertEquals("Salir de la película", motorCine.mantenidoIndicado?.etiqueta)
        esperar(200)
        assertTrue(cine.arriba is PantallaCine.Reproductor, "a los 500 ms todavía no")
        esperar(400)
        assertFalse(cine.arriba is PantallaCine.Reproductor, "B mantenida casi un segundo sale")
        soltar(Boton.B)
        assertNull(motorCine.mantenidoIndicado, "y el círculo se quita")
    }

    @Test fun soltarBAntesDeTiempoCancelaLaSalida() = probar {
        verPelicula()
        pulsar(Boton.B); esperar(500); soltar(Boton.B)
        esperar(2000)
        assertTrue(cine.arriba is PantallaCine.Reproductor)
        assertNull(motorCine.mantenidoIndicado)
    }

    @Test fun ningunOtroBotonSacaDeLaPelicula() = probar {
        verPelicula()
        for (b in listOf(Boton.LB, Boton.RB, Boton.LT, Boton.RT, Boton.Guia, Boton.Menu, Boton.Vista, Boton.X, Boton.Y, Boton.L3, Boton.R3, Boton.Izquierda, Boton.Derecha)) {
            toque(b)
            assertTrue(cine.arriba is PantallaCine.Reproductor, "$b no debe sacar de la película")
            assertEquals(Seccion.Cine, estado.seccion, "$b no cambia de sección")
            assertFalse(estado.menuPrincipal, "$b no abre el menú lateral sobre la película")
        }
        tecla(Key.MoveHome, KeyEventType.KeyDown); tecla(Key.MoveHome, KeyEventType.KeyUp)
        tecla(Key.F10, KeyEventType.KeyDown); tecla(Key.F10, KeyEventType.KeyUp)
        tecla(Key.PageUp, KeyEventType.KeyDown); tecla(Key.PageUp, KeyEventType.KeyUp)
        assertTrue(cine.arriba is PantallaCine.Reproductor)
        assertFalse(estado.menuPrincipal)
    }

    @Test fun elMenuRapidoSigueAbriendoseSobreLaPelicula() = probar {
        verPelicula()
        toque(Boton.MenuRapido)
        assertTrue(motorCine.menuAbierto, "Vista + Menú abre el menú rápido del reproductor")
        toque(Boton.B)
        assertFalse(motorCine.menuAbierto, "un toque de B lo cierra")
        assertTrue(cine.arriba is PantallaCine.Reproductor)
    }

    @Test fun losBotonesLeLleganALaInterfazDelReproductorAlPulsarRepetirYSoltar() = probar {
        verPelicula()
        motorCine.botones.clear()
        for (b in listOf(Boton.A, Boton.X, Boton.Y, Boton.LB, Boton.RB, Boton.LT, Boton.RT, Boton.Vista, Boton.Arriba, Boton.Abajo)) toque(b)
        assertEquals(
            listOf("A", "X", "Y", "LB", "RB", "LT", "RT", "Vista", "Arriba", "Abajo").flatMap { listOf("$it:Pulsar", "$it:Soltar") }, motorCine.botones,
        )
        motorCine.botones.clear()
        d.enviar(EventoEntrada(Boton.Derecha, TipoEvento.Pulsar, Aparato.Control)); d.enviar(EventoEntrada(Boton.Derecha, TipoEvento.Repetir, Aparato.Control)); soltar(Boton.Derecha)
        assertEquals(listOf("Derecha:Pulsar", "Derecha:Repetir", "Derecha:Soltar"), motorCine.botones, "mantener → recorre la película")
        motorCine.botones.clear()
        for (b in listOf(Boton.B, Boton.Guia, Boton.Menu, Boton.L3, Boton.R3)) toque(b)
        assertTrue(motorCine.botones.isEmpty(), "B, L3 y R3 los lleva el mantener; Guía y Menú no hacen nada: ${motorCine.botones}")
    }

    @Test fun escYRetrocesoMantenidosSalenYUnToqueNo() = probar {
        verPelicula()
        tecla(Key.Backspace, KeyEventType.KeyDown); tecla(Key.Backspace, KeyEventType.KeyUp)
        assertTrue(cine.arriba is PantallaCine.Reproductor)
        mantenerTecla(Key.Backspace)
        assertFalse(cine.arriba is PantallaCine.Reproductor, "Retroceso mantenido sale")
    }

    // ───────────── R3 y P: imagen en imagen

    @Test fun r3EnLaPeliculaLaPasaAImagenEnImagenYR3EnCualquierPartePermiteVolver() = probar {
        val r = verPelicula()
        mantener(Boton.R3)
        assertTrue(motorCine.pedidos.contains("pip:true"))
        assertTrue(cine.enImagenEnImagen)
        assertEquals(r, cine.pip)
        assertFalse(cine.arriba is PantallaCine.Reproductor, "el reproductor sale de la pila: se puede navegar por AIO")
        assertTrue(cine.reproduciendo, "pero la película sigue abierta")
        // navegar por otra parte de AIO con el video en la esquina
        estado.seccion = Seccion.Inicio
        render()
        toque(Boton.Derecha)
        assertTrue(cine.enImagenEnImagen, "navegar no la cierra")
        mantener(Boton.R3)
        assertTrue(motorCine.pedidos.contains("pip:false"))
        assertFalse(cine.enImagenEnImagen)
        assertTrue(cine.arriba is PantallaCine.Reproductor, "R3 en cualquier parte vuelve a la película")
        assertEquals(Seccion.Cine, estado.seccion, "y te lleva a ella")
    }

    @Test fun pDelTecladoEsR3() = probar {
        verPelicula()
        mantenerTecla(Key.P)
        assertTrue(cine.enImagenEnImagen)
        estado.seccion = Seccion.Juegos
        render()
        mantenerTecla(Key.P)
        assertFalse(cine.enImagenEnImagen)
        assertEquals(Seccion.Cine, estado.seccion)
    }

    @Test fun r3SinPeliculaNoHaceNada() = probar {
        mantener(Boton.R3)
        assertFalse(cine.enImagenEnImagen)
        assertTrue(motorCine.pedidos.none { it.startsWith("pip") })
    }

    @Test fun unToqueCortoDeR3NoActivaLaImagenEnImagen() = probar {
        verPelicula()
        pulsar(Boton.R3); esperar(200); soltar(Boton.R3)
        assertFalse(cine.enImagenEnImagen)
        assertTrue(cine.arriba is PantallaCine.Reproductor)
    }

    @Test fun unToqueDeR3ConLaVentanitaPuestaAbreSusOpcionesYLosBotonesSonDeElla() = probar {
        verPelicula()
        mantener(Boton.R3)
        estado.seccion = Seccion.Inicio
        render()
        toque(Boton.R3)
        assertTrue(motorCine.opcionesVentanita, "un toque de R3 abre las opciones")
        assertTrue(cine.enImagenEnImagen, "y no la quita")
        motorCine.botones.clear()
        toque(Boton.RB); toque(Boton.Derecha); toque(Boton.A)
        assertEquals(Seccion.Inicio, estado.seccion, "RB no cambia de sección con las opciones abiertas")
        assertEquals(listOf("RB:Pulsar", "RB:Soltar", "Derecha:Pulsar", "Derecha:Soltar", "A:Pulsar", "A:Soltar"), motorCine.botones)
        toque(Boton.B)
        assertFalse(motorCine.opcionesVentanita, "B las cierra")
        motorCine.botones.clear()
        toque(Boton.Derecha)
        assertTrue(motorCine.botones.isEmpty(), "cerradas, los botones vuelven a ser de AIO")
        assertTrue(cine.enImagenEnImagen)
    }

    @Test fun abrirOtraPeliculaConLaImagenEnImagenPuestaLaReemplaza() = probar {
        verPelicula()
        mantener(Boton.R3)
        assertTrue(cine.enImagenEnImagen)
        val otra = PantallaCine.Reproductor(motorCine.pedirFuentes(com.aio.cine.PedidoReproduccion(com.aio.datos.MuestraCine.tlou, com.aio.datos.MuestraCine.episodios[1])))
        cine.abrir(otra)
        assertFalse(cine.enImagenEnImagen, "solo hay una película a la vez")
        assertEquals(otra, cine.arriba)
    }

    @Test fun respuestaDelReproductorAlCerrarSuVentanaVuelveASuPlaza() = probar {
        verPelicula()
        mantener(Boton.R3)
        // la X de la ventana pequeña: el motor avisa que ya no está en imagen en imagen
        motorCine.navegacionDelReproductor()?.imagenEnImagen(false)
        render()
        assertFalse(cine.enImagenEnImagen)
        assertTrue(cine.arriba is PantallaCine.Reproductor)
        assertEquals(Seccion.Cine, estado.seccion)
    }
}
