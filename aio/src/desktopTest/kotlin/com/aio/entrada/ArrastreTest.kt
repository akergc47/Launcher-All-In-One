@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.aio.entrada

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.aio.app.AppAio
import com.aio.app.EstadoAio
import com.aio.cine.EnfoqueFilas
import com.aio.cine.EscenaCine
import com.aio.cine.FilaFoco
import com.aio.cine.FilaSeguir
import com.aio.cine.FilasFicha
import com.aio.cine.PantallaCine
import com.aio.cine.TiraCine
import com.aio.cine.conCine
import com.aio.cine.dondeQueda
import com.aio.datos.MotorCineMuestra
import com.aio.inicio.ZonaCarrusel
import com.aio.juegos.EstadoJuegos
import com.aio.prueba.enHiloUi
import kotlin.math.abs
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Un dedo (o el ratón apretado) sobre una escena sin ventana: cada movimiento es un cuadro de 16 ms. */
internal class Dedo(private val e: ImageComposeScene, private val raton: Boolean = false, var ns: Long = 0L) {
    private var donde = Offset.Zero
    fun cuadros(n: Int) = repeat(n) { ns += 16_666_667L; e.render(ns) }
    private fun mandar(t: PointerEventType, apretado: Boolean, boton: Boolean = false) = e.sendPointerEvent(
        t, donde, timeMillis = ns / 1_000_000L, type = if (raton) PointerType.Mouse else PointerType.Touch,
        buttons = if (raton) PointerButtons(isPrimaryPressed = apretado) else null, button = if (boton && raton) PointerButton.Primary else null,
    )
    fun bajar(x: Float, y: Float) { donde = Offset(x, y); if (raton) mandar(PointerEventType.Move, false); mandar(PointerEventType.Press, true, true); cuadros(1) }
    /** Avanza en [pasos] cuadros. */
    fun mover(dx: Float, dy: Float = 0f, pasos: Int = 10, alPaso: () -> Unit = {}) = repeat(pasos) { donde += Offset(dx / pasos, dy / pasos); mandar(PointerEventType.Move, true); cuadros(1); alPaso() }
    fun levantar() { mandar(PointerEventType.Release, false, true); cuadros(1) }
    fun toque(x: Float, y: Float) { bajar(x, y); levantar(); cuadros(2) }
}

/**
 * Arrastrar con el dedo en toda AIO: lo de adentro lo sigue punto por punto, sigue con inercia, un arrastre no elige nada, y el
 * control sigue desde donde quedó. El dedo se simula: cómo lo entrega Windows en una pantalla de verdad no se puede probar aquí.
 */
class ArrastreTest {
    @AfterTest fun sinDedo() = Toque.olvidar()

    /** Una fila de 20 tarjetas de 200 con separación de 20, dentro de una página que se desplaza. */
    private class Tira(raton: Boolean) : AutoCloseable {
        val foco = EnfoqueFilas().apply { poner(listOf(FilaFoco("f", 20))) }
        var x0 = 0f
        var pagina = 0
        val abiertos = mutableListOf<Int>()
        val composiciones = IntArray(20)
        val e = ImageComposeScene(1440, 810, Density(1f)) {
            val s = rememberScrollState()
            pagina = s.value
            Column(Modifier.fillMaxSize().verticalConDedo(s)) {
                TiraCine(
                    remember { List(20) { 200.dp } }, foco.indice("f"), 200.dp, separacion = 20.dp, margen = 100.dp,
                    alTocar = { k -> if (foco.esta("f", k)) abiertos += k else foco.enfocar("f", k) }, alPasar = {}, alArrastrar = { foco.llevar("f", it) },
                ) { k, _ -> Box(Modifier.fillMaxSize().background(Color.Red).onGloballyPositioned { if (k == 0 || k == base) x0 = it.positionInRoot().x - k * 220f }) }
                Box(Modifier.fillMaxWidth().height(2000.dp))
            }
        }
        /** La tarjeta con la que se mide la posición de la fila (la primera deja de dibujarse al salir de la vista). */
        var base = 0
        val d = Dedo(e, raton).apply { cuadros(3) }
        fun boton(b: Boton) { foco.mover(b); d.cuadros(2) }
        override fun close() = e.close()
    }

    private fun conTira(raton: Boolean = false, cuerpo: Tira.() -> Unit) = enHiloUi { Tira(raton).use(cuerpo) }

    @Test fun laFilaSigueAlDedoSinSaltosYQuedaEnUnaTarjeta() = conTira {
        assertEquals(100f, x0)
        d.bajar(900f, 100f)
        val xs = mutableListOf(x0)
        // despacio, 5 puntos por cuadro
        d.mover(-150f, pasos = 30) { xs += x0 }
        val pasos = xs.zipWithNext { a, b -> a - b }
        assertTrue(pasos.all { it in -0.5f..6.5f }, "avanza lo mismo que el dedo, sin brincos: $pasos")
        assertTrue(100f - x0 in 130f..150f, "le sigue el paso (menos el umbral): ${100f - x0}")
        assertEquals(0, foco.indice("f"), "mientras se arrastra el enfoque no se mueve")
        d.levantar(); d.cuadros(80)
        assertEquals(1, foco.indice("f"), "queda en la más cercana")
        assertEquals(-120f, x0, 1f, "completa, en su lugar")
        assertTrue(abiertos.isEmpty(), "al soltar no se abre nada")
    }

    @Test fun conImpulsoSigueConInerciaYSeFrenaSola() = conTira {
        base = 5
        d.bajar(1200f, 100f)
        d.mover(-300f, pasos = 6)
        val alSoltar = x0
        d.levantar()
        val destino = foco.indice("f")
        assertTrue(destino >= 4, "llega más lejos que el dedo (300 puntos son una y media): $destino")
        val xs = mutableListOf(alSoltar)
        repeat(90) { d.cuadros(1); xs += x0 }
        assertTrue(xs.zipWithNext { a, b -> a - b }.all { it >= -0.5f }, "sin regresar ni rebotar")
        assertEquals(100f - destino * 220f, xs.last(), 1f)
        assertTrue(abiertos.isEmpty())
    }

    @Test fun unToqueAbreYTemblarNoEsArrastrar() = conTira {
        d.bajar(420f, 100f); d.mover(6f, 4f, pasos = 4); d.levantar(); d.cuadros(2)
        assertEquals(listOf(1), abiertos, "un solo toque con el dedo la abre")
        assertEquals(1, foco.indice("f"))
    }

    @Test fun tocarlaEnMovimientoLaDetieneSinAbrirNada() = conTira {
        base = 5
        d.bajar(1200f, 100f); d.mover(-300f, pasos = 6); d.levantar(); d.cuadros(4)
        d.bajar(700f, 100f)
        val quieta = x0
        d.cuadros(10)
        assertEquals(quieta, x0, 0.6f, "se queda debajo del dedo")
        d.levantar(); d.cuadros(60)
        assertTrue(abiertos.isEmpty(), "ese toque no elige: $abiertos")
        assertEquals(100f - foco.indice("f") * 220f, x0, 1f, "y se acomoda en una tarjeta")
    }

    @Test fun conElRatonApretadoTambienYElClicSigueIgual() = conTira(raton = true) {
        d.bajar(900f, 100f); d.mover(-400f, pasos = 40); d.cuadros(12); d.levantar(); d.cuadros(80)
        assertEquals(2, foco.indice("f"))
        assertTrue(abiertos.isEmpty())
        d.toque(420f, 100f)
        assertEquals(3 to emptyList<Int>(), foco.indice("f") to abiertos.toList(), "con el ratón, el primer clic enfoca")
        d.cuadros(60); d.toque(180f, 100f)
        assertEquals(listOf(3), abiertos.toList(), "y el segundo abre")
    }

    @Test fun haciaArribaSeMueveLaPaginaYNoLaFila() = conTira {
        d.bajar(700f, 150f); d.mover(10f, -120f, pasos = 12); d.cuadros(10); d.levantar(); d.cuadros(40)
        assertTrue(pagina > 90, "$pagina")
        assertEquals(100f, x0, 0.5f); assertEquals(0, foco.indice("f"))
    }

    @Test fun despuesElControlSigueDesdeAhi() = conTira {
        base = 5
        d.bajar(1200f, 100f); d.mover(-600f, pasos = 60); d.cuadros(10); d.levantar(); d.cuadros(80)
        val k = foco.indice("f")
        assertTrue(k in 2..3)
        boton(Boton.Derecha)
        assertEquals(k + 1, foco.indice("f"))
        d.cuadros(50)
        assertEquals(100f - (k + 1) * 220f, x0, 1f)
        // y si se usa a media inercia, manda él
        d.bajar(1200f, 100f); d.mover(-300f, pasos = 6); d.levantar(); d.cuadros(3)
        val j = foco.indice("f")
        base = j - 1
        boton(Boton.Izquierda); d.cuadros(60)
        assertEquals(j - 1, foco.indice("f")); assertEquals(100f - (j - 1) * 220f, x0, 1f)
    }

    @Test fun enLasOrillasSeDetieneYRegresa() = conTira {
        d.bajar(300f, 100f); d.mover(400f, pasos = 20)
        assertTrue(x0 in 150f..260f, "pasando la orilla cuesta más: $x0")
        d.levantar(); d.cuadros(60)
        assertEquals(100f, x0, 1f); assertEquals(0, foco.indice("f"))
    }

    @Test fun dondeQuedaUnaFilaQueSeSuelta() {
        val p = FloatArray(6) { it * 100f }
        assertEquals(1, dondeQueda(p, 120f, 0f, 0f)); assertEquals(0, dondeQueda(p, 30f, 0f, 0f))
        assertEquals(1, dondeQueda(p, 20f, 300f, 0f), "un empujón corto pasa al menos una")
        assertEquals(4, dondeQueda(p, 300f, 9000f, 0f), "nunca más allá de la última")
        assertEquals(0, dondeQueda(p, 100f, -9000f, 300f)); assertEquals(0, dondeQueda(FloatArray(1), 0f, 500f, 0f))
    }

    // ───────────── Las pantallas de verdad ─────────────

    private fun EscenaCine.dedo() = Dedo(escena, ns = t)

    @Test fun losEpisodiosDeUnaSerieSeArrastranSinReproducirNada() = conCine(vistaPrevia = false) {
        val serie = com.aio.datos.MuestraCine.inicio.seguirViendo.first { it.titulo.esSerie }.titulo
        estado.abrirFicha(serie); cuadros(6)
        foco.enfocar(FilasFicha.Episodios, 0); cuadros(60)
        val antes = motor.pedidos.size
        val total = foco.filas.first { it.clave == FilasFicha.Episodios }.cantidad
        assertTrue(total >= 3, "la muestra trae $total episodios")
        val d = dedo()
        d.bajar(900f, 420f); d.mover(-560f, pasos = 40); d.cuadros(10); d.levantar(); d.cuadros(60)
        assertEquals(1, foco.indice(FilasFicha.Episodios), "uno por cada ancho que se recorre")
        assertEquals(antes, motor.pedidos.size, "no se reproduce nada: ${motor.pedidos}")
        assertTrue(estado.arriba is PantallaCine.Ficha)
        // el enfoque no brinca a lo que quedó debajo del dedo
        d.cuadros(10); assertEquals(FilasFicha.Episodios, foco.fila)
        t = d.ns; boton(Boton.Derecha); assertEquals(2, foco.indice(FilasFicha.Episodios))
        // la página, hacia abajo y de regreso con el control
        d.ns = t; d.bajar(700f, 500f); d.mover(0f, -250f, pasos = 20); d.levantar(); d.cuadros(40)
        assertEquals(FilasFicha.Episodios, foco.fila, "mover la página no cambia el enfoque")
    }

    @Test fun elInicioDeCineSeArrastraALosLadosYDeFilaEnFila() = conCine(vistaPrevia = false) {
        cuadros(40)
        val d = dedo()
        d.bajar(900f, 560f); d.mover(-380f, pasos = 30); d.cuadros(10); d.levantar(); d.cuadros(60)
        assertEquals(FilaSeguir, foco.fila)
        assertEquals(2, foco.indice(FilaSeguir))
        assertNull(estado.arriba)
        d.bajar(700f, 700f); d.mover(0f, -300f, pasos = 25); d.cuadros(10); d.levantar(); d.cuadros(60)
        assertEquals("cinemeta:movie:top", foco.fila, "hacia arriba, la fila que sigue")
        assertNull(estado.arriba)
        d.bajar(700f, 500f); d.mover(0f, 300f, pasos = 25); d.cuadros(10); d.levantar(); d.cuadros(60)
        assertEquals(FilaSeguir, foco.fila)
        assertEquals(2, foco.indice(FilaSeguir), "y recuerda dónde quedó")
        assertEquals(0, motor.pedidos.count { it.startsWith("fuentes:") })
    }

    private class Inicio(val estado: EstadoAio, val juegos: EstadoJuegos, val d: Dedo, val control: Despachador)

    private fun conInicio(cuerpo: Inicio.() -> Unit) = enHiloUi {
        val estado = EstadoAio(persistir = false); val juegos = EstadoJuegos(); val control = Despachador()
        val e = ImageComposeScene(1440, 810, Density(1f)) { AppAio(cine = MotorCineMuestra(), abrirEnlace = {}, estado = estado, juegos = juegos, despachador = control) }
        try { Inicio(estado, juegos, Dedo(e).apply { cuadros(5) }, control).cuerpo() } finally { e.close() }
    }

    @Test fun elCarruselDelInicioSigueAlDedoYElEnfoqueVaConEl() = conInicio {
        assertEquals(0, estado.enfocadoInicio)
        val pasados = mutableListOf<Int>()
        d.bajar(900f, 400f)
        d.mover(-330f, pasos = 33) { pasados += estado.enfocadoInicio }
        assertEquals((0..3).toList(), pasados.distinct(), "pasa por cada juego, sin saltarse ninguno")
        d.cuadros(10); d.levantar(); d.cuadros(60)
        assertEquals(3, estado.enfocadoInicio)
        assertEquals(ZonaCarrusel.Juegos, estado.carrusel.zona)
        assertNull(juegos.ficha, "soltar no abre el juego de abajo")
        assertFalse(estado.menuPrincipal)
        // con el control, desde ahí
        control.enviar(EventoEntrada(Boton.Derecha, TipoEvento.Pulsar, Aparato.Control)); d.cuadros(30)
        assertEquals(4, estado.enfocadoInicio)
        control.enviar(EventoEntrada(Boton.Izquierda, TipoEvento.Pulsar, Aparato.Control)); d.cuadros(30)
        assertEquals(3, estado.enfocadoInicio)
    }

    @Test fun elCarruselTieneInerciaYNoSePasaDeLasOrillas() = conInicio {
        d.bajar(1000f, 400f); d.mover(-300f, pasos = 6)
        val alSoltar = estado.enfocadoInicio
        d.levantar()
        val vistos = mutableListOf<Int>()
        repeat(70) { d.cuadros(1); vistos += estado.enfocadoInicio }
        assertTrue(vistos.last() > alSoltar, "sigue avanzando: $alSoltar → $vistos")
        assertEquals(vistos.sorted(), vistos, "sin regresar")
        repeat(4) { d.bajar(300f, 400f); d.mover(900f, pasos = 6); d.levantar(); d.cuadros(50) }
        assertEquals(0, estado.enfocadoInicio)
        assertNull(juegos.ficha)
        // un toque en una portada de un lado la trae al centro
        d.toque(860f, 400f); d.cuadros(30)
        assertEquals(1, estado.enfocadoInicio)
    }

    @Test fun deslizarDesdeLaOrillaIzquierdaAbreElMenuDeInicio() = conInicio {
        val antes = estado.enfocadoInicio
        d.bajar(12f, 400f); d.mover(160f, pasos = 12); d.levantar(); d.cuadros(30)
        assertTrue(estado.menuPrincipal, "desde la orilla, hacia la derecha: el menú")
        assertEquals(antes, estado.enfocadoInicio, "el carrusel de abajo no se movió")
        assertNull(juegos.ficha, "ni se abrió un juego")
    }

    @Test fun lejosDeLaOrillaODeOtroLadoNoAbreElMenu() = conInicio {
        // en medio de la pantalla, el carrusel sigue siendo del dedo
        d.bajar(500f, 400f); d.mover(160f, pasos = 12); d.levantar(); d.cuadros(30)
        assertFalse(estado.menuPrincipal)
        // desde la orilla pero hacia abajo, o hacia la izquierda: tampoco
        d.bajar(12f, 300f); d.mover(10f, 200f, pasos = 12); d.levantar(); d.cuadros(30)
        assertFalse(estado.menuPrincipal)
        d.bajar(40f, 300f); d.mover(-30f, pasos = 6); d.levantar(); d.cuadros(30)
        assertFalse(estado.menuPrincipal)
        // un movimiento corto no alcanza
        d.bajar(12f, 400f); d.mover(30f, pasos = 6); d.levantar(); d.cuadros(30)
        assertFalse(estado.menuPrincipal)
    }

    @Test fun conElRatonNoAbreElMenu() = enHiloUi {
        val estado = EstadoAio(persistir = false)
        val e = ImageComposeScene(1440, 810, Density(1f)) { AppAio(cine = MotorCineMuestra(), abrirEnlace = {}, estado = estado, juegos = EstadoJuegos(), despachador = Despachador()) }
        try {
            Dedo(e, raton = true).apply { cuadros(5); bajar(12f, 400f); mover(160f, pasos = 12); levantar(); cuadros(30) }
            assertFalse(estado.menuPrincipal)
        } finally { e.close() }
    }

    @Test fun enCineTambienAbreElMenu() = conInicio {
        estado.seccion = com.aio.shell.Seccion.Cine; d.cuadros(30)
        d.bajar(12f, 400f); d.mover(160f, pasos = 12); d.levantar(); d.cuadros(30)
        assertTrue(estado.menuPrincipal)
    }

    @Test fun lasListasDeSiempreTambienTienenInercia() = enHiloUi {
        var y = 0; var toques by mutableIntStateOf(0)
        val e = ImageComposeScene(400, 400, Density(1f)) {
            val s = rememberScrollState(); y = s.value
            Column(Modifier.fillMaxSize().then(Modifier).verticalConDedo(s)) { repeat(60) { Box(Modifier.fillMaxWidth().height(60.dp).clickable { toques++ }) } }
        }
        try {
            // como en Windows: el dedo llega con forma de ratón (aquí sin su seña), y el ratón no arrastra las listas verticales
            Dedo(e, raton = true).apply { cuadros(2); bajar(200f, 300f); mover(0f, -200f, pasos = 10); levantar(); cuadros(10) }
            assertEquals(0, y)
            toques = 0
            val d = Dedo(e, ns = 2_000_000_000L).apply { cuadros(2); bajar(200f, 300f); mover(0f, -200f, pasos = 10) }
            val alSoltar = y
            assertTrue(alSoltar in 150..200, "$alSoltar")
            d.levantar(); d.cuadros(60)
            assertTrue(y > alSoltar + 50, "sigue: $alSoltar → $y")
            assertEquals(0, toques)
            assertTrue(abs(y) < 3200)
        } finally { e.close() }
    }
}
