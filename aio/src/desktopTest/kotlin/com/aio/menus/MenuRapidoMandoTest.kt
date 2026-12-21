package com.aio.menus

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.aio.avisos.EstiloCapa
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.EventoEntrada
import com.aio.entrada.LocalDespachador
import com.aio.entrada.TipoEvento
import com.aio.prueba.enHiloUi
import com.aio.ui.AioIconos
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** El menú rápido con el control: el volumen y el brillo se ajustan con ←/→ después de entrar con A, y lo demás se recorre sin tocar nada más. */
class MenuRapidoMandoTest {
    private fun ev(b: Boton, t: TipoEvento = TipoEvento.Pulsar) = EventoEntrada(b, t, Aparato.Control)

    private class Escena(val d: Despachador, val s: ImageComposeScene, val menu: EstadoMenuRapido, val cerrado: IntArray) {
        fun toque(b: Boton) { d.enviar(EventoEntrada(b, TipoEvento.Pulsar, Aparato.Control)); d.enviar(EventoEntrada(b, TipoEvento.Soltar, Aparato.Control)); repeat(2) { s.render(0) } }
        fun baja(b: Boton, t: TipoEvento = TipoEvento.Pulsar) { d.enviar(EventoEntrada(b, t, Aparato.Control)); repeat(2) { s.render(0) } }
    }

    /** El menú con el panel del [acceso] ya abierto, con [panelDe] debajo (lee el valor para que se redibuje). */
    private fun conMenu(acceso: FuncionMenu, panelDe: () -> ContenidoPanel, bloque: Escena.() -> Unit) = enHiloUi {
        val d = Despachador()
        val menu = EstadoMenuRapido().apply { mapa.enfocado = "f:${acceso.name}"; abierto = acceso }
        val cerrado = IntArray(1)
        val s = ImageComposeScene(1600, 900, Density(1f)) {
            CompositionLocalProvider(LocalDespachador provides d) {
                val panel = panelDe()
                ManejarMenuRapido(menu, panel, AccionesMenuRapido()) { cerrado[0]++ }
                PanelMenuRapido(menu, CabeceraMenu("7:24", "domingo", null, false, null, null), panel, EstiloCapa())
            }
        }
        try {
            repeat(3) { s.render(0) }
            Escena(d, s, menu, cerrado).bloque()
        } finally { s.close() }
    }

    @Test fun elVolumenSeAjustaConLaCrucetaDespuesDeEntrarConA() {
        var valor by mutableIntStateOf(50)
        conMenu(FuncionMenu.Volumen, { ContenidoPanel(emptyList(), Deslizador(valor, AioIconos.Volumen) { valor = it }) }) {
            assertEquals("deslizador", menu.mapa.enfocado, "al abrir el panel el enfoque pasa a su deslizador")
            assertFalse(menu.ajustando)
            toque(Boton.A)
            assertTrue(menu.ajustando, "A en la fila del deslizador entra a ajustar")
            toque(Boton.Derecha)
            assertEquals(55, valor, "derecha sube de 5 en 5")
            baja(Boton.Derecha, TipoEvento.Repetir)
            assertEquals(60, valor, "mantener la cruceta repite")
            toque(Boton.Izquierda)
            assertEquals(55, valor, "izquierda baja")
            toque(Boton.Arriba); toque(Boton.Abajo)
            assertTrue(menu.ajustando, "arriba y abajo no sacan del ajuste")
            assertEquals("deslizador", menu.mapa.enfocado)
            assertEquals(55, valor)
            toque(Boton.A)
            assertFalse(menu.ajustando, "A termina el ajuste")
            toque(Boton.Derecha)
            assertEquals(55, valor, "fuera del ajuste ←/→ ya no cambian el valor")
        }
    }

    @Test fun elValorNoSePasaDeCeroNiDeCien() {
        var valor by mutableIntStateOf(98)
        conMenu(FuncionMenu.Brillo, { ContenidoPanel(emptyList(), Deslizador(valor, AioIconos.Brillo) { valor = it }) }) {
            toque(Boton.A)
            toque(Boton.Derecha); toque(Boton.Derecha)
            assertEquals(100, valor)
            repeat(25) { toque(Boton.Izquierda) }
            assertEquals(0, valor)
        }
    }

    @Test fun bSaleDelAjusteLuegoCierraElPanelYLuegoElMenu() {
        var valor by mutableIntStateOf(20)
        conMenu(FuncionMenu.Volumen, { ContenidoPanel(emptyList(), Deslizador(valor, AioIconos.Volumen) { valor = it }) }) {
            toque(Boton.A)
            assertTrue(menu.ajustando)
            toque(Boton.B)
            assertFalse(menu.ajustando, "B sale del ajuste")
            assertEquals(FuncionMenu.Volumen, menu.abierto, "sin cerrar el panel")
            assertEquals(0, cerrado[0])
            toque(Boton.B)
            assertEquals(null, menu.abierto, "otro B cierra el panel")
            assertEquals("f:${FuncionMenu.Volumen.name}", menu.mapa.enfocado, "y el enfoque vuelve a su acceso")
            toque(Boton.B)
            assertEquals(1, cerrado[0], "y el siguiente cierra el menú")
        }
    }

    @Test fun alAbrirUnPanelConOpcionesElEnfoqueVaALaPrimeraFila() {
        val opciones = listOf(
            OpcionPanel("salida:a", "Bocinas", AioIconos.Audifonos, elegida = true) {},
            OpcionPanel("salida:b", "Audífonos", AioIconos.Audifonos) {},
        )
        conMenu(FuncionMenu.SalidaAudio, { ContenidoPanel(opciones) }) {
            assertEquals("p:salida:a", menu.mapa.enfocado)
        }
        // un panel que solo informa no se come el enfoque
        conMenu(FuncionMenu.Fps, { ContenidoPanel(listOf(OpcionPanel("info", "Sin FPS", apagada = true))) }) {
            assertEquals("f:${FuncionMenu.Fps.name}", menu.mapa.enfocado)
        }
    }

    @Test fun elAjusteSeCancelaSiElDeslizadorDesaparece() {
        var valor by mutableIntStateOf(50)
        var conDeslizador by androidx.compose.runtime.mutableStateOf(true)
        conMenu(FuncionMenu.Volumen, { if (conDeslizador) ContenidoPanel(emptyList(), Deslizador(valor, AioIconos.Volumen) { valor = it }) else ContenidoPanel(emptyList()) }) {
            toque(Boton.A)
            assertTrue(menu.ajustando)
            conDeslizador = false
            repeat(3) { s.render(0) }
            assertFalse(menu.ajustando)
        }
    }

    @Test fun conElRatonSeLevantaUnAccesoYSeSueltaEnOtroLugar() {
        val menu = EstadoMenuRapido()
        assertTrue(menu.moverA(FuncionMenu.Volumen, 3))
        assertEquals(3, menu.accesos.indexOf(FuncionMenu.Volumen))
        assertTrue(menu.moverA(FuncionMenu.Volumen, 99), "más allá del final se queda al final")
        assertEquals(menu.accesos.lastIndex, menu.accesos.indexOf(FuncionMenu.Volumen))
        assertFalse(menu.moverA(FuncionMenu.Volumen, menu.accesos.lastIndex), "ya estaba ahí")
    }

    @Test fun elVolumenMantenidoSoloEscribeElUltimoValorMientrasWindowsSigueOcupado() = runBlocking {
        val escritos = mutableListOf<Int>()
        val primera = CompletableDeferred<Unit>()
        val u = UltimoValor<Int>(this) { v -> escritos += v; if (v == 1) primera.await() }
        u.poner(1)
        yield()
        for (v in 2..9) u.poner(v)
        yield()
        assertEquals(listOf(1), escritos, "mientras la primera escritura sigue, no se amontonan otras")
        primera.complete(Unit)
        coroutineContext[Job]!!.children.toList().forEach { it.join() }
        assertEquals(listOf(1, 9), escritos, "al terminar se escribe solo el último, y en orden")
        u.poner(10)
        coroutineContext[Job]!!.children.toList().forEach { it.join() }
        assertEquals(listOf(1, 9, 10), escritos)
    }
}
