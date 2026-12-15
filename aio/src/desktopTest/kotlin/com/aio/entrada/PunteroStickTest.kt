package com.aio.entrada

import java.awt.Rectangle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PunteroStickTest {
    private class Falsa : SalidaPuntero {
        var x = 500; var y = 400
        val movimientos = mutableListOf<Pair<Int, Int>>()
        val botones = mutableListOf<Boolean>()
        val rueda = mutableListOf<Int>()
        override fun posicion() = x to y
        override fun mover(x: Int, y: Int) { this.x = x; this.y = y; movimientos += x to y }
        override fun boton(abajo: Boolean) { botones += abajo }
        override fun rueda(muescas: Int) { rueda += muescas }
    }

    private fun crear(salida: Falsa, activo: Boolean = true, alFrente: Boolean = true, area: Rectangle? = Rectangle(0, 0, 1000, 800), usos: MutableList<Unit> = mutableListOf()) =
        PunteroStick(
            activo = { activo }, velocidad = { VelocidadPuntero.Media }, zonaMuerta = { ZonaMuertaPuntero.Media },
            desplazamiento = { VelocidadDesplazamiento.Medio }, limites = { area }, puedeActuar = { alFrente }, salida = salida,
            alUsarse = { usos += Unit },
        )

    @Test fun dentroDeLaZonaMuertaNoSeMueve() {
        assertEquals(0f to 0f, PunteroStick.desplazamientoPx(0.1f, 0.1f, 0.18f, 850f, 16))
        val s = Falsa(); val p = crear(s)
        p.paso(0.15f, 0f, emptySet(), 16, 0)
        assertTrue(s.movimientos.isEmpty())
        assertFalse(p.enUso(1))
    }

    @Test fun masInclinacionEsMasVelocidadConCurva() {
        val (poco, _) = PunteroStick.desplazamientoPx(0.4f, 0f, 0.18f, 850f, 1000)
        val (mucho, _) = PunteroStick.desplazamientoPx(1f, 0f, 0.18f, 850f, 1000)
        assertEquals(850f, mucho, 0.01f, "a tope: la velocidad de Configuración")
        assertTrue(poco > 0f && poco < mucho * 0.25f, "con poca inclinación sale muy fino: $poco")
        val (_, abajo) = PunteroStick.desplazamientoPx(0f, -1f, 0.18f, 850f, 1000)
        assertEquals(-850f, abajo, 0.01f, "la Y de la palanca es hacia arriba")
    }

    @Test fun laPalancaMueveElPunteroYYArribaEsHaciaArriba() {
        val s = Falsa(); val p = crear(s)
        var t = 0L
        repeat(30) { p.paso(1f, 0f, emptySet(), 16, t); t += 16 }
        assertTrue(s.x > 500 && s.y == 400, "a la derecha: ${s.x},${s.y}")
        val antes = s.y
        repeat(30) { p.paso(0f, 1f, emptySet(), 16, t); t += 16 }
        assertTrue(s.y < antes, "palanca arriba, pantalla hacia arriba")
        assertTrue(p.enUso(t))
        assertFalse(p.enUso(t + 4000), "pasados 3 s sin tocar la palanca, deja de estar en uso")
    }

    @Test fun nuncaSaleDeLasVentanasDeAio() {
        val s = Falsa(); val p = crear(s, area = Rectangle(100, 50, 300, 200))
        var t = 0L
        repeat(200) { p.paso(1f, 1f, emptySet(), 16, t); t += 16 }
        assertEquals(100 + 300 - 1, s.x); assertEquals(50, s.y)
        repeat(400) { p.paso(-1f, -1f, emptySet(), 16, t); t += 16 }
        assertEquals(100, s.x); assertEquals(50 + 200 - 1, s.y)
    }

    @Test fun apagadoOSinAioAlFrenteNoHaceNada() {
        val a = Falsa(); crear(a, activo = false).paso(1f, 1f, setOf(Boton.LT), 16, 0)
        val b = Falsa(); crear(b, alFrente = false).paso(1f, 1f, setOf(Boton.LT), 16, 0)
        val c = Falsa(); crear(c, area = null).paso(1f, 1f, emptySet(), 16, 0)
        listOf(a, b, c).forEach { assertTrue(it.movimientos.isEmpty() && it.rueda.isEmpty() && it.botones.isEmpty()) }
        assertFalse(crear(Falsa(), activo = false).interceptar(EventoEntrada(Boton.A, TipoEvento.Pulsar, Aparato.Control), 0))
    }

    @Test fun aHaceClicSoloMientrasElPunteroSeUsaYMantenerArrastra() {
        val s = Falsa(); val usos = mutableListOf<Unit>(); val p = crear(s, usos = usos)
        val a = { t: TipoEvento -> EventoEntrada(Boton.A, t, Aparato.Control) }
        assertFalse(p.interceptar(a(TipoEvento.Pulsar), 0), "sin usar el puntero, A es de la pantalla")
        p.paso(1f, 0f, emptySet(), 16, 100) // se mueve: en uso
        assertTrue(p.interceptar(a(TipoEvento.Pulsar), 120))
        assertEquals(listOf(true), s.botones, "A baja el botón del ratón")
        assertTrue(p.arrastrando)
        assertTrue(p.interceptar(a(TipoEvento.Repetir), 400))
        assertEquals(listOf(true), s.botones, "mantenerlo no repite el clic")
        assertTrue(p.interceptar(a(TipoEvento.Soltar), 900))
        assertEquals(listOf(true, false), s.botones)
        assertFalse(p.arrastrando)
        assertTrue(usos.isNotEmpty(), "se avisó que el clic es del puntero")
    }

    @Test fun unaDireccionOBDevuelvenElEnfoqueYSueltanElClic() {
        val s = Falsa(); val p = crear(s)
        p.paso(1f, 0f, emptySet(), 16, 0)
        p.interceptar(EventoEntrada(Boton.A, TipoEvento.Pulsar, Aparato.Control), 10)
        assertFalse(p.interceptar(EventoEntrada(Boton.Abajo, TipoEvento.Pulsar, Aparato.Control), 20), "la dirección pasa a la pantalla")
        assertEquals(listOf(true, false), s.botones, "y no deja el botón del ratón apretado")
        assertFalse(p.enUso(30))
        assertFalse(p.interceptar(EventoEntrada(Boton.A, TipoEvento.Pulsar, Aparato.Control), 40), "ya no está en uso: A es de la pantalla")
    }

    @Test fun gatillosRuedanMientrasSeUsaYNoCambianDePestana() {
        val s = Falsa(); val p = crear(s)
        p.paso(0f, 0f, setOf(Boton.RT), 16, 0)
        assertTrue(s.rueda.isEmpty(), "sin usar el puntero, RT es de las pestañas")
        assertFalse(p.interceptar(EventoEntrada(Boton.RT, TipoEvento.Pulsar, Aparato.Control), 0))
        p.paso(1f, 0f, emptySet(), 16, 100)
        assertTrue(p.interceptar(EventoEntrada(Boton.RT, TipoEvento.Pulsar, Aparato.Control), 110), "RT ya no cambia de pestaña")
        p.paso(0f, 0f, setOf(Boton.RT), 16, 200)
        p.paso(0f, 0f, setOf(Boton.RT), 16, 230) // antes de los 75 ms: no
        p.paso(0f, 0f, setOf(Boton.RT), 16, 300)
        p.paso(0f, 0f, setOf(Boton.LT), 16, 400)
        p.paso(0f, 0f, setOf(Boton.LT, Boton.RT), 16, 500) // los dos: nada
        assertEquals(listOf(1, 1, -1), s.rueda)
    }
}
