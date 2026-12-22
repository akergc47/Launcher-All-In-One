package com.aio.cine

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.aio.app.AppAio
import com.aio.app.Encima
import com.aio.app.EstadoAio
import com.aio.datos.MotorCineMuestra
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.EventoEntrada
import com.aio.entrada.TipoEvento
import com.aio.prueba.enHiloUi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Configuración › Cine con el control: los 60 FPS, las filas del motor y sus paneles. */
class AjustesCineTest {
    private class Prueba(val motor: MotorCineMuestra, val estado: EstadoAio, val motores: com.aio.app.MotoresJuegos, val d: Despachador, val escena: ImageComposeScene) {
        val p get() = motores.preferencias
        fun pintar() { escena.render(0); escena.render(0) }

        fun boton(b: Boton) {
            d.enviar(EventoEntrada(b, TipoEvento.Pulsar, Aparato.Control))
            d.enviar(EventoEntrada(b, TipoEvento.Soltar, Aparato.Control))
            pintar()
        }

        /** Enfoca [clave] en [pagina] y pulsa A. */
        fun elegir(pagina: PaginaCine, clave: String) {
            estado.ajustes.abrirCine(pagina, clave)
            pintar()
            assertEquals(clave, estado.ajustes.claveEnfocada.clave)
            boton(Boton.A)
        }
    }

    private fun probar(cuerpo: Prueba.() -> Unit) = enHiloUi {
        val motor = MotorCineMuestra()
        val motores = com.aio.app.MotoresJuegos.crear(false)
        val estado = EstadoAio(persistir = false).apply { motoresDePrueba = motores; abrirConfiguracionCine() }
        val d = Despachador()
        val escena = ImageComposeScene(1440, 810, Density(1f)) { AppAio(cine = motor, abrirEnlace = {}, estado = estado, despachador = d) }
        try {
            Prueba(motor, estado, motores, d, escena).run { repeat(30) { escena.render(0) }; cuerpo() }
        } finally { escena.close() }
    }

    @Test fun elMenuDeCineEsElDeLaIlustracion() {
        assertEquals(listOf("Multimedia", "Servicios", "Personalización", "Sistema"), PaginaCine.entries.mapNotNull { it.grupo })
        assertEquals(10, PaginaCine.Reproduccion.hijas.size)
        assertEquals(PaginaCine.Reproductor, PaginaCine.Reproduccion.hijas.first())
        assertEquals(PaginaCine.VistaPrevia, PaginaCine.Diseno.hijas.last())
    }

    @Test fun losSesentaFpsSeGuardan() = probar {
        elegir(PaginaCine.SesentaFps, "ls:auto")
        assertTrue(p.losslessCineAlEmpezar)
        estado.ajustes.abrirCine(PaginaCine.SesentaFps, "ls:destino"); pintar()
        boton(Boton.Derecha)
        assertTrue(p.losslessCineTriple)
        boton(Boton.Izquierda)
        assertFalse(p.losslessCineTriple)
        elegir(PaginaCine.SesentaFps, "ls:probar")
        assertTrue("videoDePrueba" in motor.pedidos)
        assertEquals(Encima.Nada, estado.encima, "el video de prueba se ve en Cine")
    }

    @Test fun laTipografiaSeEligeDeLaLista() = probar {
        elegir(PaginaCine.Subtitulos, "fuente")
        // el panel tiene su propio enfoque: empieza en la elegida
        boton(Boton.Abajo)
        boton(Boton.A)
        assertEquals(1, motor.tipografia)
        assertTrue(estado.ajustes.paneles.isEmpty(), "al elegir se cierra")
        // y sin abrirla, con ← →
        boton(Boton.Derecha)
        assertEquals(2, motor.tipografia)
        // la cruceta vuelve a la lista
        boton(Boton.Abajo)
        boton(Boton.A)
        assertTrue(motor.negrita)
    }

    @Test fun bCierraElPanelSinSalirDeConfiguracion() = probar {
        elegir(PaginaCine.Subtitulos, "borrar")
        boton(Boton.B)
        assertEquals(Encima.Configuracion, estado.encima)
        assertTrue("restablecer" !in motor.pedidos)
        boton(Boton.B)
        assertEquals(Encima.Nada, estado.encima, "sin panel, B sale")
    }

    @Test fun confirmarRestablecer() = probar {
        elegir(PaginaCine.Subtitulos, "borrar")
        boton(Boton.Abajo) // de «Cancelar» a «Restablecer»
        boton(Boton.A)
        assertTrue("restablecer" in motor.pedidos, "${motor.pedidos}")
    }

    @Test fun losCatalogosSeOrdenanYSeApagan() = probar {
        val primero = motor.ordenCatalogos.first()
        elegir(PaginaCine.Inicio, "cat:$primero")
        boton(Boton.Abajo) // de «Mostrar» a «Bajar un lugar»
        boton(Boton.A)
        assertEquals(primero, motor.ordenCatalogos[1])
        boton(Boton.B)
        assertEquals("cat:$primero", estado.ajustes.claveEnfocada.clave, "el enfoque sigue al catálogo que se movió")
        boton(Boton.Izquierda)
        assertTrue("catalogo:$primero:false" in motor.pedidos, "${motor.pedidos}")
    }

    @Test fun unTextoSeEscribeYSeGuarda() = probar {
        elegir(PaginaCine.Subtitulos, "nombre")
        val panel = estado.ajustes.paneles.last()
        assertEquals("campo", estado.ajustes.focoDelPanel()?.clave)
        panel.borrador = "Mi catálogo"; pintar()
        boton(Boton.Abajo); boton(Boton.A)
        assertEquals("Mi catálogo", motor.nombreCatalogo)
        assertTrue(estado.ajustes.paneles.isEmpty())
    }
}
