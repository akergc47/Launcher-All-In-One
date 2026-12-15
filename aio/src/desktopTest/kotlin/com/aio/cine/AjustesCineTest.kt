package com.aio.cine

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.aio.configuracion.AccionesAjustesCine
import com.aio.configuracion.AccionesSesentaFps
import com.aio.configuracion.PantallaAjustesCine
import com.aio.configuracion.SeccionAjustes
import com.aio.datos.MotorCineMuestra
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.EventoEntrada
import com.aio.entrada.LocalDespachador
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.ManejarMapa
import com.aio.entrada.MapaEnfoque
import com.aio.entrada.TipoEvento
import com.aio.juegos.PreferenciasJuegos
import com.aio.prueba.enHiloUi
import com.aio.ui.ConEstiloBase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Configuración › Cine con el control: el menú, la página de 60 FPS, las filas y sus ventanas. */
class AjustesCineTest {
    /** Lo que la pantalla cambia fuera de sí misma. */
    private class Fuera(inicial: PaginaCine) {
        var pagina by mutableStateOf(inicial)
        var salio = false
        var probado = false
    }

    private class Prueba(val motor: MotorCineMuestra, val p: PreferenciasJuegos, val mapa: MapaEnfoque, val d: Despachador, val escena: ImageComposeScene, val fuera: Fuera) {
        val pagina get() = fuera.pagina
        val salio get() = fuera.salio
        val probado get() = fuera.probado

        fun pintar() { escena.render(0); escena.render(0) }

        fun boton(b: Boton) {
            d.enviar(EventoEntrada(b, TipoEvento.Pulsar, Aparato.Control))
            d.enviar(EventoEntrada(b, TipoEvento.Soltar, Aparato.Control))
            pintar()
        }

        /** Enfoca [clave] y pulsa A. */
        fun elegir(clave: Any) {
            mapa.enfocado = clave
            pintar()
            boton(Boton.A)
        }
    }

    private fun probar(pagina: PaginaCine, cuerpo: Prueba.() -> Unit) = enHiloUi {
        val motor = MotorCineMuestra()
        val preferencias = PreferenciasJuegos()
        val mapa = MapaEnfoque()
        val d = Despachador()
        val fuera = Fuera(pagina)
        val escena = ImageComposeScene(1440, 1480, Density(1f)) {
            CompositionLocalProvider(LocalDespachador provides d, LocalMapaEnfoque provides mapa) {
                ConEstiloBase {
                    ManejarMapa(mapa) { e -> if (e.tipo == TipoEvento.Pulsar && e.boton == Boton.B) { fuera.salio = true; true } else false }
                    PantallaAjustesCine(
                        fuera.pagina, motor.ajustes(fuera.pagina), preferencias, "Ctrl + Alt + S", capturando = false,
                        AccionesAjustesCine(
                            alElegirPagina = { fuera.pagina = it },
                            sesentaFps = AccionesSesentaFps(alProbar = { fuera.probado = true }),
                        ),
                    )
                }
            }
        }
        val prueba = Prueba(motor, preferencias, mapa, d, escena, fuera)
        try {
            prueba.pintar()
            prueba.cuerpo()
        } finally { escena.close() }
    }

    @Test fun elMenuDeCineEsElDeLaIlustracion() {
        val menu = SeccionAjustes.Cine.menu
        assertEquals(PaginaCine.entries.map { it.nombre }, menu.map { it.nombre })
        assertEquals(listOf("Multimedia", "Servicios", "Personalización", "Sistema"), menu.mapNotNull { it.grupo })
        assertEquals(10, PaginaCine.Reproduccion.hijas.size)
        assertEquals(PaginaCine.Reproductor, PaginaCine.Reproduccion.hijas.first())
        assertEquals(PaginaCine.VistaPrevia, PaginaCine.Diseno.hijas.last())
    }

    @Test fun losSesentaFpsSeGuardan() = probar(PaginaCine.SesentaFps) {
        elegir("ls:menu")
        assertFalse(p.losslessCineEnMenu)
        elegir("ls:auto")
        assertTrue(p.losslessCineAlEmpezar)
        elegir("ls:x3")
        assertTrue(p.losslessCineTriple)
        elegir("ls:x2")
        assertFalse(p.losslessCineTriple)
        elegir("ls:probar")
        assertTrue(probado)
    }

    @Test fun conLaCrucetaSeLlegaDeLasFilasAlMenuYSeCambiaDePagina() = probar(PaginaCine.SesentaFps) {
        mapa.enfocado = "ls:menu"
        pintar()
        boton(Boton.Izquierda)
        assertTrue((mapa.enfocado as String).startsWith("menu:"), "${mapa.enfocado}")
        elegir("menu:${PaginaCine.Subtitulos.ordinal}")
        assertEquals(PaginaCine.Subtitulos, pagina)
    }

    @Test fun laTipografiaSeEligeDeLaLista() = probar(PaginaCine.Subtitulos) {
        elegir("aj:fuente")
        // la ventana tiene su propio enfoque: empieza en la elegida
        boton(Boton.Abajo)
        boton(Boton.A)
        assertEquals(1, motor.tipografia)
        // cerrada la ventana, la cruceta vuelve a la página
        elegir("aj:negrita")
        assertTrue(motor.negrita)
    }

    @Test fun bCierraLaVentanaSinSalirDeConfiguracion() = probar(PaginaCine.Subtitulos) {
        elegir("aj:borrar")
        boton(Boton.B)
        assertFalse(salio)
        assertTrue("restablecer" !in motor.pedidos)
        boton(Boton.B)
        assertTrue(salio, "sin ventana, B sale")
    }

    @Test fun confirmarRestablecer() = probar(PaginaCine.Subtitulos) {
        elegir("aj:borrar")
        boton(Boton.Abajo) // de «Cancelar» a «Restablecer»
        boton(Boton.A)
        assertTrue("restablecer" in motor.pedidos, "${motor.pedidos}")
    }

    @Test fun losCatalogosSeOrdenanYSeApagan() = probar(PaginaCine.Inicio) {
        val primero = motor.ordenCatalogos.first()
        elegir("aj:cat:$primero:bajar")
        assertEquals(primero, motor.ordenCatalogos[1])
        elegir("aj:cat:$primero")
        assertTrue("catalogo:$primero:false" in motor.pedidos, "${motor.pedidos}")
    }
}
