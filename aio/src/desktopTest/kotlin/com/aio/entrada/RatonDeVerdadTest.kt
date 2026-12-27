@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.aio.entrada

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.aio.app.avisarSiUsaTecladoORaton
import com.aio.cine.alPasarRaton
import com.aio.prueba.enHiloUi
import com.aio.teclado.EstadoTeclado
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Con el puntero quieto encima de algo, navegar con el control desplaza la pantalla por debajo de él: eso no es «pasar el ratón» y no
 * debe mover el enfoque. En cuanto el ratón se mueve de verdad (o hace clic), vuelve a mandar.
 */
class RatonDeVerdadTest {
    @BeforeTest @AfterTest fun limpiar() { RatonDeVerdad.olvidar(); Toque.olvidar() }

    /** Una fila de 6 tarjetas de 200 que se corre, con el enfoque que toma el ratón. */
    private inner class Escena : AutoCloseable {
        var enfocada by mutableIntStateOf(0)
        var corrida by mutableStateOf(0)
        val d = Despachador()
        private var ns = 0L
        val e = ImageComposeScene(1200, 300, Density(1f)) {
            Box(Modifier.fillMaxSize().avisarSiUsaTecladoORaton(d, EstadoTeclado({ com.aio.entrada.AjustesControles().tecladoPosicion }, { false }, { false }, { false }))) {
                Row(Modifier.offset(x = (-corrida).dp)) { for (k in 0 until 6) Box(Modifier.size(200.dp).background(if (k == enfocada) Color.Red else Color.Gray).alPasarRaton { enfocada = k }) }
            }
        }
        fun cuadro() { ns += 16_666_667L; e.render(ns) }
        fun raton(x: Float, y: Float = 100f, t: PointerEventType = PointerEventType.Move) { e.sendPointerEvent(t, Offset(x, y), timeMillis = ns / 1_000_000); cuadro() }
        /** Como hace una pantalla: el control mueve el enfoque y la fila lo sigue. */
        fun derecha() { d.enviar(EventoEntrada(Boton.Derecha, TipoEvento.Pulsar, Aparato.Control)); enfocada++; corrida += 200; cuadro(); cuadro() }
        override fun close() = e.close()
    }

    private fun conEscena(f: Escena.() -> Unit) = enHiloUi { Escena().use { it.cuadro(); it.f() } }

    @Test fun elPunteroQuietoNoLeQuitaElEnfoqueAlControl() = conEscena {
        raton(500f); assertEquals(2, enfocada, "el ratón que se mueve enfoca")
        enfocada = 0
        for (k in 1..3) { derecha(); assertEquals(k, enfocada, "sigue donde lo dejó el control") }
        // lo que Compose repite solo al cambiar la pantalla, y un temblor
        raton(500f); raton(500f, t = PointerEventType.Enter); raton(503f); raton(498f, 102f)
        assertEquals(3, enfocada); assertFalse(RatonDeVerdad.manda)
    }

    @Test fun alMoverloDeVerdadVuelveAMandarAunqueYaEstuvieraEncima() = conEscena {
        raton(500f); enfocada = 0; derecha()
        // la fila se corrió 200: debajo del puntero está la 3
        raton(515f); assertTrue(RatonDeVerdad.manda); assertEquals(3, enfocada)
        raton(100f); assertEquals(1, enfocada, "y sigue como siempre")
    }

    @Test fun unMovimientoLentoTambienCuentaYUnClicEnseguida() = conEscena {
        raton(500f); enfocada = 0; derecha()
        for (x in 501..512) raton(x.toFloat()); assertEquals(3, enfocada, "se mide desde donde estaba")
        derecha(); assertFalse(RatonDeVerdad.manda)
        raton(512f, t = PointerEventType.Press); assertTrue(RatonDeVerdad.manda, "un clic es de verdad")
    }

    @Test fun lasFlechasDelTecladoCuentanIgualQueElControl() = conEscena {
        raton(500f); d.enviar(EventoEntrada(Boton.Abajo, TipoEvento.Pulsar, Aparato.Teclado)); assertFalse(RatonDeVerdad.manda)
    }
}
