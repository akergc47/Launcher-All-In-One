@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.aio.cine

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.unit.Density
import com.aio.app.AppAio
import com.aio.app.EstadoAio
import com.aio.datos.MotorCineMuestra
import com.aio.datos.MuestraCine
import com.aio.prueba.enHiloUi
import com.aio.reproduccion.ControlCine
import com.aio.reproduccion.ControlMusica
import com.aio.reproduccion.LosslessCine
import com.aio.reproduccion.ReglasReproduccion
import com.aio.shell.Seccion
import com.aio.ui.ConEstiloBase
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Cine: navegación (pestañas, pila, reproductor), reglas de reproducción y 60 FPS con Lossless Scaling. */
class CineTest {
    private val salida = File(System.getProperty("aio.capturas") ?: "build/aio-capturas").apply { mkdirs() }

    @Test fun lasPestanasDanLaVueltaYNoCambianConAlgoEncima() {
        val e = EstadoCine()
        e.moverPestana(-1)
        assertEquals(PestanaCine.Complementos, e.pestana)
        e.moverPestana(1)
        assertEquals(PestanaCine.Inicio, e.pestana)
        e.abrirFicha(MuestraCine.tlou)
        e.moverPestana(1)
        assertEquals(PestanaCine.Inicio, e.pestana, "con la ficha abierta LT/RT no cambian de pestaña")
    }

    @Test fun laPilaSueltaLoQueQuitaYCerrarReproduccionDejaLaFicha() {
        val e = EstadoCine()
        val sueltas = mutableListOf<PantallaCine>()
        e.alSoltar = { sueltas += it }
        e.abrirFicha(MuestraCine.tlou)
        val fuentes = PantallaCine.Fuentes(1)
        e.abrir(fuentes)
        // reproducción automática: Fuentes se cambia por el reproductor
        e.navegacion(fuentes).reemplazarPorReproductor(7)
        assertEquals(PantallaCine.Reproductor(7), e.arriba)
        assertEquals(listOf<PantallaCine>(fuentes), sueltas)
        assertTrue(e.reproduciendo)
        e.cerrarReproduccion()
        assertTrue(e.arriba is PantallaCine.Ficha, "al abrir un juego se cierra el reproductor; la ficha se queda")
        assertFalse(e.reproduciendo)
        e.irA(PestanaCine.Descargas)
        assertNull(e.arriba)
        assertEquals(PestanaCine.Descargas, e.pestana)
    }

    @Test fun reglasAlAbrirUnJuegoSeCierraCineYAlVerCineSePausaLaMusica() {
        val r = ReglasReproduccion()
        var cerrado = false
        var pausada = false
        r.cine = object : ControlCine {
            override val reproduciendo = true
            override fun cerrarReproduccion() { cerrado = true }
        }
        r.musica = object : ControlMusica {
            override val sonando = true
            override fun pausarGuardando() { pausada = true }
        }
        r.alAbrirJuego()
        assertTrue(cerrado)
        assertFalse(pausada, "al abrir un juego la música sigue")
        r.alEmpezarCine()
        assertTrue(pausada)
    }

    @Test fun losslessSePausaConElMenuYSeApagaAlSalir() = runBlocking {
        val enviados = mutableListOf<String>()
        val ls = LosslessCine(asegurar = { null }, enviar = { enviados += it; true })
        // se prende desde el menú abierto: queda en pausa hasta cerrarlo
        assertNull(ls.alternar("ctrl+alt+s", menuAbierto = true))
        assertTrue(ls.activo && ls.enPausa)
        assertTrue(enviados.isEmpty())
        ls.alCerrarMenu("ctrl+alt+s")
        assertTrue(ls.corriendo)
        assertEquals(1, enviados.size)
        ls.alAbrirMenu("ctrl+alt+s")
        assertTrue(ls.enPausa)
        ls.alCerrarMenu("ctrl+alt+s")
        assertEquals(3, enviados.size)
        ls.alSalir("ctrl+alt+s")
        assertFalse(ls.activo)
        assertEquals(4, enviados.size, "al salir del reproductor se apaga")
        // sin Lossless Scaling instalado, se avisa y no se prende
        val sin = LosslessCine(asegurar = { "no instalado" }, enviar = { true })
        assertEquals("no instalado", sin.alternar("ctrl+alt+s", false))
        assertFalse(sin.activo)
    }

    private fun tecla(escena: ImageComposeScene, tecla: Key, alt: Boolean = false) {
        escena.sendKeyEvent(KeyEvent(tecla, KeyEventType.KeyDown, isAltPressed = alt))
        escena.sendKeyEvent(KeyEvent(tecla, KeyEventType.KeyUp, isAltPressed = alt))
        escena.render(0)
    }

    @Test fun seNavegaCineConElTecladoHastaElReproductor() = enHiloUi {
        val estado = EstadoAio(persistir = false).apply { seccion = Seccion.Cine }
        val cine = EstadoCine()
        val motor = MotorCineMuestra()
        val e = ImageComposeScene(1440, 810, Density(1f)) {
            AppAio(cine = motor, abrirEnlace = {}, estado = estado, estadoCine = cine)
        }
        try {
            e.render(0)
            tecla(e, Key.PageDown)
            assertEquals(PestanaCine.Buscar, cine.pestana, "RT: pestaña siguiente")
            tecla(e, Key.PageUp)
            assertEquals(PestanaCine.Inicio, cine.pestana)
            // abre una ficha y desde ella las fuentes de un episodio
            cine.abrirFicha(MuestraCine.tlou)
            e.render(0)
            tecla(e, Key.E)
            assertEquals(Seccion.Cine, estado.seccion, "en la ficha, RB cambia de temporada y no de sección")
            cine.abrir(PantallaCine.Fuentes(motor.pedirFuentes(PedidoReproduccion(MuestraCine.tlou, MuestraCine.episodios[2]))))
            e.render(0)
            // la cruceta llega a una fuente y A la reproduce
            tecla(e, Key.DirectionDown)
            repeat(12) { if (cine.arriba !is PantallaCine.Reproductor) { tecla(e, Key.DirectionDown); tecla(e, Key.Enter) } }
            assertTrue(cine.arriba is PantallaCine.Reproductor, "A en una fuente abre el reproductor: ${motor.pedidos}")
            // en el reproductor: LB no cambia de sección; Alt+Q abre el menú rápido y B lo cierra
            tecla(e, Key.Q)
            assertEquals(Seccion.Cine, estado.seccion)
            tecla(e, Key.Q, alt = true)
            assertTrue(motor.menuAbierto)
            tecla(e, Key.Escape)
            assertFalse(motor.menuAbierto)
            assertTrue(cine.arriba is PantallaCine.Reproductor)
            // B sale del reproductor (el motor de muestra no tiene reproductor que lo haga: lo hace Cine)
            tecla(e, Key.Escape)
            assertTrue(cine.arriba is PantallaCine.Fuentes)
            tecla(e, Key.Escape)
            tecla(e, Key.Escape)
            assertNull(cine.arriba)
            tecla(e, Key.Escape)
            assertEquals(Seccion.Inicio, estado.seccion, "B sin nada abierto regresa al Inicio de AIO")
        } finally { e.close() }
    }

    @Test fun capturasMinimasDeCine() = enHiloUi {
        val motor = MotorCineMuestra()
        fun capturar(nombre: String, preparar: (EstadoCine) -> Unit) {
            val cine = EstadoCine().also(preparar)
            val escena = ImageComposeScene(1440, 900, Density(1f)) { ConEstiloBase { SeccionCine(motor, cine) } }
            try {
                escena.render(0)
                escena.render(1_000_000L)
                val img = escena.render(741_000_000L)
                File(salida, "App_Cine_$nombre.png").writeBytes(img.encodeToData(EncodedImageFormat.PNG)!!.bytes)
            } finally { escena.close() }
        }
        PestanaCine.entries.forEach { p -> capturar(p.name) { it.pestana = p } }
        capturar("Ficha") { it.abrirFicha(MuestraCine.tlou) }
        capturar("Fuentes") { it.abrir(PantallaCine.Fuentes(1)) }
    }
}
