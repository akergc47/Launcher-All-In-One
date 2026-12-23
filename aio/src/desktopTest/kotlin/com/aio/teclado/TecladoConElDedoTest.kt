@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.aio.teclado

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Density
import com.aio.app.AppAio
import com.aio.app.EstadoAio
import com.aio.cine.EstadoCine
import com.aio.cine.PestanaCine
import com.aio.configuracion.PaginaAjustes
import com.aio.datos.MotorCineMuestra
import com.aio.datos.MotorMusicaMuestra
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.EventoEntrada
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
import kotlin.test.assertTrue

/**
 * Escribir con el dedo en una consola portátil. Lo que fallaba: el teclado en pantalla se cerraba con cualquier clic del ratón, y en
 * Windows un toque llega como clic: al tocar la primera tecla desaparecía. Además un toque en un campo no lo abría.
 */
class TecladoConElDedoTest {
    private class Prueba(val e: ImageComposeScene, val d: Despachador, val estado: EstadoAio, val juegos: EstadoJuegos, val musica: EstadoMusica, val cine: EstadoCine) {
        val t get() = estado.teclado!!
        private var ms = 0L
        fun pintar(n: Int = 4) = repeat(n) { ms += 16; e.render(ms * 1_000_000).close() }

        fun toque(donde: Offset, tipo: PointerType = PointerType.Touch) {
            val boton = PointerButton.Primary.takeIf { tipo == PointerType.Mouse }
            if (tipo == PointerType.Mouse) e.sendPointerEvent(PointerEventType.Move, donde, timeMillis = ms, type = tipo)
            e.sendPointerEvent(PointerEventType.Press, donde, timeMillis = ms, type = tipo, buttons = PointerButtons(isPrimaryPressed = true), button = boton); pintar(2)
            // un dedo nunca está quieto del todo
            e.sendPointerEvent(PointerEventType.Move, donde + Offset(2f, 1f), timeMillis = ms, type = tipo, buttons = PointerButtons(isPrimaryPressed = true)); pintar(1)
            e.sendPointerEvent(PointerEventType.Release, donde, timeMillis = ms, type = tipo, buttons = PointerButtons(), button = boton); pintar()
        }

        fun boton(b: Boton) { for (x in listOf(TipoEvento.Pulsar, TipoEvento.Soltar)) d.enviar(EventoEntrada(b, x, Aparato.Control)); pintar() }
        fun tecla(k: Key) { e.sendKeyEvent(KeyEvent(k, KeyEventType.KeyDown, codePoint = 'z'.code)); e.sendKeyEvent(KeyEvent(k, KeyEventType.KeyUp)); pintar() }

        /** El centro de la tecla [n] de la fila [fila] (0 números, 1 «qwerty…»; todas las de esas filas miden lo mismo). */
        fun lugar(fila: Int, n: Int, cuantas: Int): Offset {
            val z = assertNotNull(t.zonaTeclado, "el teclado está a la vista")
            val ancho = (964f - 8f * (cuantas - 1)) / cuantas
            return Offset(z.left + 18f + n * (ancho + 8f) + ancho / 2, z.top + 16f + 40f + 10f + fila * 62f + 26f)
        }
        fun letra(c: Char) = "qwertyuiop´".indexOf(c).let { lugar(1, it, 11) }

        /** Abre la pantalla con [abrir], halla su campo con el control (Y), lo cierra y comprueba que con el dedo se puede escribir en él. */
        fun escribirEn(nombre: String, leer: () -> String, abrir: () -> Unit) {
            abrir(); pintar(40)
            if (!t.abierto) boton(Boton.Y)
            if (!t.abierto) boton(Boton.A) // en la Biblioteca la caja queda enfocada y A la abre
            pintar(30)
            val zona = assertNotNull(t.objetivo?.zona, "$nombre: con el control se abre el teclado")
            boton(Boton.B); pintar(4)
            assertFalse(t.abierto, "$nombre: B lo cierra")
            val campo = Offset(zona.left + minOf(20f, zona.width / 2), zona.center.y)
            toque(campo)
            assertTrue(t.abierto, "$nombre: tocar el campo abre el teclado")
            pintar(30)
            val antes = leer()
            toque(letra('q')); toque(letra('u')); toque(letra('e'))
            assertTrue(t.abierto, "$nombre: tocar las teclas no lo cierra")
            assertEquals(antes.length + 3, leer().length, "$nombre: se escribe")
            assertTrue(leer().contains("que"), "$nombre: ${leer()}")
            assertTrue(d.escribiendo, "$nombre: el campo sigue con el foco")
            pintar(60)
            assertTrue(t.abierto, "$nombre: y se queda abierto")
            // fuera del teclado y del campo: se cierra
            val z = t.zonaTeclado!!
            toque(Offset(z.left - 100f, z.center.y))
            assertFalse(t.abierto, "$nombre: tocar fuera lo cierra")
            t.cerrar()
        }
    }

    private fun probar(juegosDePrueba: Int = 0, cuerpo: Prueba.() -> Unit) = enHiloUi {
        val motores = com.aio.app.MotoresJuegos.crear(false)
        val estado = EstadoAio(persistir = false).apply { motoresDePrueba = motores }; val juegos = EstadoJuegos(); val m = EstadoMusica(); val c = EstadoCine(); val d = Despachador()
        val e = ImageComposeScene(1440, 810, Density(1f)) {
            AppAio(cine = MotorCineMuestra(), musica = MotorMusicaMuestra(), abrirEnlace = {}, estado = estado, juegos = juegos, estadoMusica = m, estadoCine = c, despachador = d)
        }
        try { Prueba(e, d, estado, juegos, m, c).run {
            pintar(); d.hayControl = true
            if (juegosDePrueba > 0) {
                var i = 0
                while (!motores.biblioteca.cargado && i++ < 200) { Thread.sleep(10); pintar(1) }
                repeat(juegosDePrueba) { n -> motores.biblioteca.agregar("Juego $n", java.nio.file.Path.of("/tmp/aio-juego-$n.exe"), esJuego = true) }
                pintar()
            }
            cuerpo()
        } } finally { e.close() }
    }

    @Test fun enLaBusquedaDeConfiguracion() = probar { escribirEn("Configuración", { estado.ajustes.consulta }) { estado.abrirConfiguracion(PaginaAjustes.Aspecto) } }

    @Test fun enUnaClaveDeConfiguracion() = probar {
        escribirEn("una clave", { t.objetivo!!.texto }) { estado.abrirConfiguracion(PaginaAjustes.Claves, ajuste = "clave:TorBox"); estado.ajustes.abrirPanel(); pintar(); boton(Boton.A) }
    }

    @Test fun enMusica() = probar { escribirEn("Música", { musica.busqueda }) { estado.seccion = Seccion.Musica } }

    @Test fun enCine() = probar { escribirEn("Cine", { cine.busqueda }) { estado.seccion = Seccion.Cine; cine.irA(PestanaCine.Buscar) } }

    @Test fun enLaBibliotecaDeJuegos() = probar(juegosDePrueba = 6) { escribirEn("Biblioteca", { juegos.biblioteca.busqueda }) { estado.seccion = Seccion.Juegos; juegos.pestana = PestanaJuegos.Biblioteca; pintar(8); juegos.pedirBusqueda = true } }

    @Test fun enDescubrir() = probar { escribirEn("Descubrir", { juegos.descubrir.busqueda }) { estado.seccion = Seccion.Juegos; juegos.pestana = PestanaJuegos.Descubrir; juegos.descubrir.abrirVerMas(buscar = true) } }

    /** El nombre con que se buscan las imágenes. */
    @Test fun enAgregarJuegos() = probar {
        estado.seccion = Seccion.Juegos
        escribirEn("Agregar juegos", { juegos.agregar!!.actual!!.nombre }) {
            juegos.agregar = com.aio.juegos.EdicionAgregar({ "" }, enLinea = false).apply { agregarEjecutable(java.nio.file.Path.of("/tmp/Juegos/Celeste/Celeste.exe")) }
            juegos.pestana = PestanaJuegos.Agregar
        }
    }

    @Test fun conElRatonTampocoSeCierraAlTocarSusTeclasYConElTecladoSi() = probar {
        estado.abrirConfiguracion(PaginaAjustes.Aspecto); pintar(12)
        boton(Boton.Y); pintar(30)
        assertTrue(t.abierto)
        // el puntero con la palanca o un ratón
        toque(letra('w'), PointerType.Mouse)
        assertTrue(t.abierto); assertEquals("w", estado.ajustes.consulta)
        // un teclado de verdad: el de la pantalla se va y el campo sigue listo
        tecla(Key.Z)
        assertFalse(t.abierto, "al escribir con un teclado de verdad se quita")
        assertTrue(d.escribiendo)
    }

    @Test fun conElRatonUnCampoNoAbreElTeclado() = probar {
        estado.abrirConfiguracion(PaginaAjustes.Aspecto); pintar(12)
        boton(Boton.Y)
        val zona = t.objetivo!!.zona!!
        boton(Boton.B)
        toque(zona.center, PointerType.Mouse)
        assertFalse(t.abierto, "hay un teclado a la mano")
    }

    @Test fun elToqueNoCambiaLosBotonesQueSeMuestran() = probar {
        boton(Boton.Abajo)
        toque(Offset(700f, 20f))
        assertEquals(Aparato.Control, d.aparato, "en una consola portátil el control sigue en las manos")
    }
}
