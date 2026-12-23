@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.aio.app

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.unit.Density
import com.aio.cine.EstadoCine
import com.aio.cine.PantallaCine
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
import com.aio.ui.LocalRegistroMedidas
import com.aio.ui.RegistroMedidas
import org.jetbrains.skia.EncodedImageFormat
import java.awt.Rectangle
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** El mini reproductor que acompaña, el volumen con el control, el círculo de mantener y el menú «Juegos», con sus capturas. */
class MiniVolumenYCirculoTest {
    private class Prueba(
        val e: ImageComposeScene, val d: Despachador, val estado: EstadoAio, val juegos: EstadoJuegos, val cine: EstadoCine, val motorCine: MotorCineMuestra,
        val musica: MotorMusicaMuestra, val estadoMusica: EstadoMusica, val registro: RegistroMedidas, val reloj: LongArray,
    ) {
        var t = 0L
        fun cuadros(n: Int = 3) = repeat(n) { t += 16_666_667L; e.render(t) }
        fun evento(b: Boton, f: TipoEvento) { d.enviar(EventoEntrada(b, f, Aparato.Control)); cuadros() }
        fun boton(b: Boton) { evento(b, TipoEvento.Pulsar); evento(b, TipoEvento.Soltar) }
        fun mantener(b: Boton) { evento(b, TipoEvento.Pulsar); reloj[0] += 1000; d.mantenedor.paso(); cuadros(); evento(b, TipoEvento.Soltar) }
        fun tecla(k: Key) { e.sendKeyEvent(KeyEvent(k, KeyEventType.KeyDown)); e.sendKeyEvent(KeyEvent(k, KeyEventType.KeyUp)); cuadros() }

        fun asoma() = seAsomaElMini(estado, estadoMusica, cine, juegos)

        /** La etiqueta asomada: el texto de la canción pegado al borde de arriba. */
        fun etiqueta(): Boolean {
            cuadros()
            val c = musica.ahora.actual ?: return false
            return asoma() && registro.todas().any { it.tipo == "txt" && it.y < 20f && it.valor == "${c.titulo} · ${c.artista}" }
        }

        fun captura(nombre: String, espera: Int = 30) {
            cuadros(espera)
            val dir = File(System.getProperty("aio.capturas") ?: "build/aio-capturas").apply { mkdirs() }
            File(dir, "$nombre.png").writeBytes(e.render(t).encodeToData(EncodedImageFormat.PNG)!!.bytes)
        }
    }

    private fun probar(alto: Int = 810, cuerpo: Prueba.() -> Unit): Unit = enHiloUi {
        val estado = EstadoAio(persistir = false); val juegos = EstadoJuegos(); val cine = EstadoCine(); val motorCine = MotorCineMuestra()
        val musica = MotorMusicaMuestra(); val estadoMusica = EstadoMusica(); val reloj = longArrayOf(0L); val d = Despachador { reloj[0] }; val registro = RegistroMedidas()
        val e = ImageComposeScene(1440, alto, Density(1f)) {
            CompositionLocalProvider(LocalRegistroMedidas provides registro) {
                AppAio(cine = motorCine, abrirEnlace = {}, estado = estado, juegos = juegos, estadoCine = cine, musica = musica, estadoMusica = estadoMusica, despachador = d)
            }
        }
        try {
            Prueba(e, d, estado, juegos, cine, motorCine, musica, estadoMusica, registro, reloj).run { cuadros(); cuerpo() }
        } finally { e.close(); System.gc() }
    }

    private fun Prueba.verPelicula() {
        estado.seccion = Seccion.Cine
        cine.abrir(PantallaCine.Reproductor(motorCine.pedirFuentes(com.aio.cine.PedidoReproduccion(com.aio.datos.MuestraCine.tlou, com.aio.datos.MuestraCine.episodios[2]))))
        cuadros()
    }

    // ───────────── El mini reproductor

    @Test fun laEtiquetaAcompanaPorTodaLaAppSinTomarElEnfoque() = probar {
        val lugares: List<Pair<String, () -> Unit>> = listOf(
            "Inicio" to { estado.seccion = Seccion.Inicio },
            "Biblioteca" to { estado.seccion = Seccion.Juegos },
            "Descubrir" to { juegos.pestana = PestanaJuegos.Descubrir },
            "Cine" to { estado.seccion = Seccion.Cine; cine.pestana = PestanaCine.Calendario },
            "Ficha" to { cine.abrirFicha(com.aio.datos.MuestraCine.dune) },
            "Configuracion" to { estado.abrirConfiguracion(PaginaAjustes.Sonidos) },
        )
        for ((nombre, ir) in lugares) {
            ir()
            assertTrue(etiqueta(), "$nombre: se asoma la canción")
            assertFalse(estadoMusica.miniAbierto)
            captura("App_MiniEtiqueta_$nombre")
        }
        // navegar no la quita ni la despliega
        estado.encima = Encima.Nada; estado.seccion = Seccion.Inicio; cuadros()
        repeat(2) { boton(Boton.Derecha) }
        assertEquals(2, estado.enfocadoInicio, "la cruceta es del Inicio")
        assertTrue(etiqueta())
        // en Música (que ya tiene su reproductor) y sobre una película no sale
        estado.seccion = Seccion.Musica
        assertFalse(asoma(), "en Música no hace falta")
        verPelicula()
        assertFalse(asoma(), "sobre la película tampoco")
    }

    @Test fun desplegadoSeGuardaYSuEquisLoQuita() = probar {
        mantener(Boton.L3)
        assertTrue(estadoMusica.miniAbierto)
        captura("App_MiniAbierto")
        boton(Boton.B)
        assertFalse(estadoMusica.miniAbierto)
        assertTrue(etiqueta(), "B lo guarda: queda la etiqueta")
        // abrir el menú lateral también lo guarda
        mantener(Boton.L3)
        boton(Boton.Menu)
        assertTrue(estado.menuPrincipal)
        assertFalse(estadoMusica.miniAbierto)
        boton(Boton.Menu)
        assertTrue(etiqueta())
        // ✕ quita la etiqueta; L3 la trae de vuelta
        mantener(Boton.L3)
        estadoMusica.quitarMini()
        assertFalse(asoma())
        mantener(Boton.L3); mantener(Boton.L3)
        assertTrue(etiqueta())
    }

    // ───────────── El volumen

    @Test fun vistaConLaCrucetaCambiaElVolumenYVistaSolaSiguePausando() = probar {
        val v = musica.ahora.volumen
        val sonaba = musica.ahora.sonando
        evento(Boton.Vista, TipoEvento.Pulsar)
        evento(Boton.Abajo, TipoEvento.Pulsar); evento(Boton.Abajo, TipoEvento.Repetir); evento(Boton.Abajo, TipoEvento.Soltar)
        assertEquals(v - 10, musica.ahora.volumen, "cada paso (y cada repetición) son 5")
        captura("App_Volumen", espera = 14)
        evento(Boton.Arriba, TipoEvento.Pulsar); evento(Boton.Arriba, TipoEvento.Soltar)
        assertEquals(v - 5, musica.ahora.volumen)
        evento(Boton.Vista, TipoEvento.Soltar)
        assertEquals(sonaba, musica.ahora.sonando, "soltar Vista después no pausa")
        assertEquals(com.aio.inicio.ZonaCarrusel.Juegos, estado.carrusel.zona, "↓ no llegó al Inicio")
        // en Música, un toque de Vista pausa (al soltarla)
        estado.seccion = Seccion.Musica
        cuadros()
        boton(Boton.Vista)
        assertEquals(!sonaba, musica.ahora.sonando)
        // y las flechas solas son de la pantalla
        val antes = musica.ahora.volumen
        boton(Boton.Abajo)
        assertEquals(antes, musica.ahora.volumen)
        // con el teclado, + y −
        tecla(Key.NumPadAdd)
        assertEquals(antes + 5, musica.ahora.volumen)
        tecla(Key.Minus)
        assertEquals(antes, musica.ahora.volumen)
    }

    @Test fun viendoUnaPeliculaElVolumenEsElSuyo() = probar {
        verPelicula()
        val v = musica.ahora.volumen
        evento(Boton.Vista, TipoEvento.Pulsar); boton(Boton.Abajo); evento(Boton.Vista, TipoEvento.Soltar)
        assertTrue("volumen:95" in motorCine.pedidos, "${motorCine.pedidos}")
        assertEquals(v, musica.ahora.volumen)
        assertTrue(motorCine.botones.none { it.startsWith("Abajo") || it.startsWith("Vista") }, "la película no recibe ↓ ni Vista: ${motorCine.botones}")
        boton(Boton.Vista)
        assertEquals(listOf("Vista:Pulsar", "Vista:Soltar"), motorCine.botones.filter { it.startsWith("Vista") }, "Vista sola sí")
    }

    @Test fun conElMiniDesplegadoLaBarraQuedaASuLado() = probar {
        mantener(Boton.L3)
        evento(Boton.Vista, TipoEvento.Pulsar); boton(Boton.Arriba); evento(Boton.Vista, TipoEvento.Soltar)
        assertTrue(estadoMusica.miniAbierto)
        captura("App_VolumenConMini", espera = 14)
    }

    // ───────────── El círculo de mantener

    @Test fun elCirculoVaAbajoALaDerecha() {
        for ((alto, sufijo) in listOf(810 to "", 900 to "_1610")) probar(alto) {
            evento(Boton.L3, TipoEvento.Pulsar)
            reloj[0] += 400
            cuadros()
            val txt = registro.todas().last { it.tipo == "txt" && it.valor == "Mini reproductor" }
            assertTrue(txt.x > 1300f && txt.x + txt.ancho <= 1420f + 1f, "a 20 de la derecha: ${txt.x} + ${txt.ancho}")
            assertTrue(txt.y + txt.alto in alto - 76f..alto - 64f + 1f, "arriba de las indicaciones de botones: ${txt.y} + ${txt.alto}")
            captura("App_CirculoMantener$sufijo")
            evento(Boton.L3, TipoEvento.Soltar)
        }
    }

    @Test fun laPeliculaEnUnaEsquinaNoTapaElCirculo() {
        val ventana = Rectangle(0, 0, 2560, 1600)
        assertEquals(0f, corridoPorVentanita(null, ventana))
        assertEquals(504f * 1440 / 2560, corridoPorVentanita(Rectangle(2056, 1306, 480, 270), ventana), 0.01f)
        assertEquals(0f, corridoPorVentanita(Rectangle(24, 24, 480, 270), ventana), "en otra esquina no estorba")
        // en otro monitor
        assertEquals(0f, corridoPorVentanita(Rectangle(4000, 1300, 480, 270), ventana))
    }

    // ───────────── Capturas del menú y del paso a la Biblioteca

    @Test fun capturasDelMenuYDelDeslizamiento() = probar {
        boton(Boton.Menu)
        boton(Boton.Abajo); boton(Boton.Derecha)
        captura("App_MenuLateral_Juegos")
        boton(Boton.B)
        repeat(3) { boton(Boton.Abajo) }
        boton(Boton.A)
        captura("App_MenuLateral_Buscar")
        boton(Boton.B); boton(Boton.B)
        assertFalse(estado.menuPrincipal)
        boton(Boton.Abajo)
        d.enviar(EventoEntrada(Boton.Abajo, TipoEvento.Pulsar, Aparato.Control))
        cuadros(13)
        assertTrue(estado.deslizando)
        val dir = File(System.getProperty("aio.capturas") ?: "build/aio-capturas")
        File(dir, "App_InicioABiblioteca.png").writeBytes(e.render(t).encodeToData(EncodedImageFormat.PNG)!!.bytes)
    }
}
