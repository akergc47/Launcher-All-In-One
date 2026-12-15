@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.aio.asistente

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.unit.Density
import com.aio.app.AsistenteVivo
import com.aio.app.EstadoAio
import com.aio.app.MotoresJuegos
import com.aio.app.aplicarCarpetaPrincipal
import com.aio.entrada.Despachador
import com.aio.entrada.LocalDespachador
import com.aio.entrada.MapaEnfoque
import com.aio.juegos.ModoBigPicture
import com.aio.prueba.enHiloUi
import com.aio.ui.AioTema
import com.aio.ui.ConEstiloBase
import com.aio.ui.LocalAioTema
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** El asistente de primer inicio con teclado (los mismos botones que el control): avanza, vuelve y termina. */
class AsistenteVivoTest {
    private fun tecla(e: ImageComposeScene, k: Key) {
        e.sendKeyEvent(KeyEvent(k, KeyEventType.KeyDown))
        e.sendKeyEvent(KeyEvent(k, KeyEventType.KeyUp))
        e.render(0)
    }

    @Test fun recorreLosPasosYTermina() = enHiloUi {
        val estado = EstadoAio(persistir = false).apply { asistente = true }
        val motores = MotoresJuegos.crear(false)
        val mapa = MapaEnfoque()
        var paso = -1
        var terminado = false
        val d = Despachador()
        val foco = FocusRequester()
        val escena = ImageComposeScene(1440, 810, Density(1f)) {
            CompositionLocalProvider(LocalDespachador provides d, LocalAioTema provides AioTema(estado.acento)) {
                ConEstiloBase {
                    Box(Modifier.fillMaxSize().onKeyEvent { d.tecla(it) }.focusRequester(foco).focusable()) {
                        // sin Música (null) el paso 6 se salta
                        AsistenteVivo(estado, motores, null, mapa, pasoInicial = 2, alCambiarPaso = { paso = it }) { terminado = true; estado.asistente = false }
                    }
                }
            }
        }
        try {
            escena.render(0)
            escena.render(1_000_000L)
            runCatching { foco.requestFocus() }
            escena.render(2_000_000L)
            assertEquals(2, paso)
            mapa.enfocado = "siguiente"; tecla(escena, Key.Enter)
            assertEquals(3, paso, "Enter en Siguiente avanza")
            tecla(escena, Key.Escape)
            assertEquals(2, paso, "Esc vuelve al paso de antes")
            mapa.enfocado = "siguiente"; tecla(escena, Key.Enter); mapa.enfocado = "siguiente"; tecla(escena, Key.Enter) // 3 y 4
            assertEquals(4, paso)
            mapa.enfocado = "omitir"; tecla(escena, Key.Enter)
            assertEquals(6, paso, "sin Música se salta de Tiendas a Control")
            mapa.enfocado = "siguiente"; tecla(escena, Key.Enter)
            assertEquals(7, paso)
            assertFalse(terminado)
            mapa.enfocado = "entrar"; tecla(escena, Key.Enter)
            assertTrue(terminado, "Entrar a AIO termina el asistente")
            assertTrue(estado.generales.primerInicioHecho)
        } finally { escena.close() }
    }

    @Test fun elPrimerPasoAplicaElModoDeUso() = enHiloUi {
        val estado = EstadoAio(persistir = false)
        val motores = MotoresJuegos.crear(false)
        val mapa = MapaEnfoque()
        val d = Despachador()
        val foco = FocusRequester()
        val escena = ImageComposeScene(1440, 810, Density(1f)) {
            CompositionLocalProvider(LocalDespachador provides d, LocalAioTema provides AioTema(estado.acento)) {
                ConEstiloBase { Box(Modifier.fillMaxSize().onKeyEvent { d.tecla(it) }.focusRequester(foco).focusable()) { AsistenteVivo(estado, motores, null, mapa) { } } }
            }
        }
        try {
            escena.render(0); escena.render(1_000_000L)
            runCatching { foco.requestFocus() }; escena.render(2_000_000L)
            mapa.enfocado = "modo:${ModoUso.Control}"; tecla(escena, Key.Enter)
            assertEquals(ModoBigPicture.Siempre, motores.preferencias.modoBigPicture)
            mapa.enfocado = "modo:${ModoUso.TecladoMouse}"; tecla(escena, Key.Enter)
            assertEquals(ModoBigPicture.Nunca, motores.preferencias.modoBigPicture)
        } finally { escena.close() }
    }

    @Test fun laCarpetaPrincipalCreaLoSuyoYMandaLasDescargas() {
        // «Música» no cabe en el nombre de archivo si el sistema de pruebas no usa UTF-8 (en Windows sí)
        if (!java.nio.charset.Charset.forName(System.getProperty("sun.jnu.encoding") ?: "UTF-8").newEncoder().canEncode("Música")) return
        val estado = EstadoAio(persistir = false)
        val motores = MotoresJuegos.crear(false)
        val p = Files.createTempDirectory("aio-principal").resolve("MiAIO")
        val musica = aplicarCarpetaPrincipal(p, motores, estado)
        assertTrue(Files.isDirectory(p.resolve("Juegos/Videos de inicio")))
        assertTrue(Files.isDirectory(p.resolve("Respaldos")))
        assertTrue(Files.isDirectory(musica))
        assertEquals(p.resolve("Juegos").toString(), motores.descargas.ajustes.folder)
        assertEquals(p.toString(), estado.generales.carpetaPrincipal)
    }
}
