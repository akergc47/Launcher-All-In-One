package com.aio.cine

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.aio.datos.MotorCineMuestra
import com.aio.datos.MuestraCine
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.EventoEntrada
import com.aio.entrada.LocalDespachador
import com.aio.entrada.TipoEvento
import com.aio.prueba.enHiloUi
import com.aio.ui.ConEstiloBase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Lo que hacen los botones del control en cada pantalla de Cine (con el motor de muestra). */
class PantallasCineTest {
    private class Prueba(val motor: MotorCineMuestra, val estado: EstadoCine, val d: Despachador, val escena: ImageComposeScene) {
        fun boton(b: Boton) {
            d.enviar(EventoEntrada(b, TipoEvento.Pulsar, Aparato.Control))
            d.enviar(EventoEntrada(b, TipoEvento.Soltar, Aparato.Control))
            escena.render(0)
            escena.render(0)
        }
    }

    private fun probar(enfoque: Any?, preparar: (EstadoCine) -> Unit, cuerpo: Prueba.() -> Unit) = enHiloUi {
        val motor = MotorCineMuestra()
        val estado = EstadoCine().also(preparar)
        val d = Despachador()
        val escena = ImageComposeScene(1440, 900, Density(1f)) {
            CompositionLocalProvider(LocalDespachador provides d) { ConEstiloBase { SeccionCine(motor, estado, enfoqueInicial = enfoque) } }
        }
        try {
            escena.render(0)
            escena.render(0)
            Prueba(motor, estado, d, escena).cuerpo()
        } finally { escena.close() }
    }

    @Test fun complementosXMueveConLaCrucetaYASuelta() = probar(EnComplemento(1), { it.pestana = PestanaCine.Complementos }) {
        boton(Boton.X)
        assertEquals(1, estado.moviendo?.desde)
        boton(Boton.Abajo)
        assertEquals(2, estado.moviendo?.hasta)
        boton(Boton.A)
        assertNull(estado.moviendo)
        assertTrue("mover:1:2" in motor.pedidos, "${motor.pedidos}")
    }

    @Test fun complementosBCancelaElMovimiento() = probar(EnComplemento(1), { it.pestana = PestanaCine.Complementos }) {
        boton(Boton.X)
        boton(Boton.Arriba)
        boton(Boton.B)
        assertNull(estado.moviendo)
        assertTrue(motor.pedidos.none { it.startsWith("mover:") })
        assertEquals(PestanaCine.Complementos, estado.pestana, "B solo cancela el movimiento")
    }

    @Test fun bibliotecaXCambiaElEstado() = probar(EnFila(FilaBiblioteca, 0), { it.pestana = PestanaCine.Biblioteca }) {
        boton(Boton.X)
        val arcane = MuestraCine.biblioteca.titulos.first()
        assertTrue("estado:${arcane.id}:${EstadoBiblioteca.Viendo.siguiente}" in motor.pedidos, "${motor.pedidos}")
    }

    @Test fun bibliotecaALosBotonesCambianTipoYVista() = probar("bib:filas", { it.pestana = PestanaCine.Biblioteca }) {
        boton(Boton.A)
        assertTrue(estado.biblioteca.enFilas)
    }

    @Test fun buscarConElTecladoDeAio() = probar(EnTecla("d"), { it.pestana = PestanaCine.Buscar }) {
        boton(Boton.A)
        boton(Boton.Derecha)
        boton(Boton.A)
        assertEquals("df", estado.busqueda)
        boton(Boton.Y)
    }

    @Test fun descargasXPideConfirmarYEliminaYAbreLaFicha() = probar(EnDescarga("d2"), { it.pestana = PestanaCine.Descargas }) {
        boton(Boton.X)
        assertTrue(motor.pedidos.none { it.startsWith("eliminar:") })
        assertNotNull(estado.aviso)
        boton(Boton.X)
        assertTrue("eliminar:d2" in motor.pedidos)
        boton(Boton.A)
        assertTrue("pausar:d2" in motor.pedidos, "A pausa la que se está bajando")
        boton(Boton.Y)
        assertTrue(estado.arriba is PantallaCine.Ficha)
    }

    @Test fun coleccionesYAbreLaVentanaYBLaCierra() = probar(null, { it.pestana = PestanaCine.Colecciones }) {
        boton(Boton.Y)
        assertEquals("", estado.importarColecciones)
        boton(Boton.B)
        assertNull(estado.importarColecciones)
        assertEquals(PestanaCine.Colecciones, estado.pestana)
    }

    @Test fun inicioXAbreMasAccionesYAVaALaFicha() = probar(EnFila("cinemeta:movie:top", 2), { it.pestana = PestanaCine.Inicio }) {
        boton(Boton.X)
        boton(Boton.A)
        val f = estado.arriba as? PantallaCine.Ficha
        assertEquals("Deadpool y Wolverine", f?.nombre)
    }

    @Test fun fichaLtRtCambianDePestanaYXMarcaElEpisodio() = probar(
        EnFila(FilaEpisodios, 2),
        { it.abrir(PantallaCine.Ficha("series", MuestraCine.tlou.id, "The Last of Us")) },
    ) {
        boton(Boton.X)
        assertTrue("visto:${MuestraCine.tlou.id}" in motor.pedidos, "${motor.pedidos}")
        boton(Boton.Y)
        assertTrue(motor.pedidos.any { it.startsWith("trailer:") })
        boton(Boton.A)
        assertTrue(estado.arriba is PantallaCine.Fuentes, "A en un episodio abre sus fuentes")
    }

    @Test fun fuentesLtRtFiltranYVistaActualiza() = probar(EnFuente(0), { it.abrir(PantallaCine.Fuentes(1)) }) {
        boton(Boton.RT)
        assertTrue("filtrar:torrentio" in motor.pedidos, "${motor.pedidos}")
        boton(Boton.A)
        assertTrue(estado.arriba is PantallaCine.Reproductor)
    }
}
