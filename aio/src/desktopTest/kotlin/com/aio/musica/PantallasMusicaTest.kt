@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.aio.musica

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import com.aio.datos.MotorMusicaMuestra
import com.aio.datos.MuestraMusica
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.EventoEntrada
import com.aio.entrada.LocalDespachador
import com.aio.entrada.TipoEvento
import com.aio.prueba.enHiloUi
import com.aio.ui.ConEstiloBase
import com.aio.ui.LocalRegistroMedidas
import com.aio.ui.RegistroMedidas
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.assertFalse

/** Lo que hacen las pantallas de Música: clic derecho, renombrar, porcentaje de descarga, menú del control, mini y «Última canción». */
class PantallasMusicaTest {
    private class Prueba(val motor: MotorMusicaMuestra, val estado: EstadoMusica, val d: Despachador, val escena: ImageComposeScene, val registro: RegistroMedidas) {
        fun boton(b: Boton) {
            d.enviar(EventoEntrada(b, TipoEvento.Pulsar, Aparato.Control))
            d.enviar(EventoEntrada(b, TipoEvento.Soltar, Aparato.Control))
            escena.render(0)
            escena.render(0)
        }
        fun textos(): String = registro.json()
    }

    private fun probar(escritorio: Boolean = true, enfoque: Any? = null, preparar: (EstadoMusica, MotorMusicaMuestra) -> Unit = { _, _ -> }, cuerpo: Prueba.() -> Unit) = enHiloUi {
        val motor = MotorMusicaMuestra()
        val estado = EstadoMusica()
        preparar(estado, motor)
        val d = Despachador()
        val registro = RegistroMedidas()
        val escena = ImageComposeScene(1440, 810, Density(1f)) {
            CompositionLocalProvider(LocalDespachador provides d, LocalRegistroMedidas provides registro, com.aio.shell.LocalModoEscritorio provides escritorio) {
                ConEstiloBase { SeccionMusica(motor, estado, enfoqueInicial = enfoque) }
            }
        }
        try {
            escena.render(0)
            escena.render(0)
            Prueba(motor, estado, d, escena, registro).cuerpo()
        } finally { escena.close() }
    }

    private fun abrirAlbum(e: EstadoMusica, @Suppress("UNUSED_PARAMETER") m: MotorMusicaMuestra) =
        e.abrirColeccion(RefColeccion(TipoColeccion.Album, "OLAKruta57", "Ruta 57"))

    @Test fun clicDerechoDelRatonAbreElMenuDeLaCancionEnElPunto() = probar(preparar = ::abrirAlbum) {
        // la fila de la segunda canción: se busca su título en lo medido
        val titulo = MuestraMusica.album[1].titulo
        val t = org.json.JSONArray(textos()).let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.first { it.optString("valor") == titulo && it.getDouble("x") > 320 && it.getDouble("y") > 250 }
        val p = Offset(t.getDouble("x").toFloat() + 5f, t.getDouble("y").toFloat() + 5f)
        escena.sendPointerEvent(PointerEventType.Press, p, button = PointerButton.Secondary)
        escena.sendPointerEvent(PointerEventType.Release, p, button = PointerButton.Secondary)
        escena.render(0)
        val menu = assertNotNull(estado.menu, "el clic derecho abre el menú")
        assertEquals(MuestraMusica.album[1].id, ((menu.objetivo as ObjetivoMenu.Cancion).cancion.id))
        assertNotNull(menu.ancla, "el menú sale donde se hizo clic")
        assertTrue(kotlin.math.abs(menu.ancla!!.x - p.x) < 3f && kotlin.math.abs(menu.ancla!!.y - p.y) < 3f, "${menu.ancla} vs $p")
    }

    @Test fun elClicIzquierdoNoAbreElMenu() = probar(preparar = ::abrirAlbum) {
        val titulo = MuestraMusica.album[1].titulo
        val t = org.json.JSONArray(textos()).let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.first { it.optString("valor") == titulo && it.getDouble("x") > 320 && it.getDouble("y") > 250 }
        val p = Offset(t.getDouble("x").toFloat() + 5f, t.getDouble("y").toFloat() + 5f)
        escena.sendPointerEvent(PointerEventType.Press, p, button = PointerButton.Primary)
        escena.sendPointerEvent(PointerEventType.Release, p, button = PointerButton.Primary)
        escena.render(0)
        assertNull(estado.menu)
    }

    @Test fun renombrarPlaylistDesdeElMenuAbreLaVentanaConSuNombre() = probar {
        val tarjeta = TarjetaMusica(RefColeccion(TipoColeccion.Playlist, "manejar", "Para manejar"), "Para manejar", "Playlist")
        ejecutarOpcion(OpcionMenuMusica.Renombrar, ObjetivoMenu.Lista(tarjeta, editable = true), motor, estado)
        escena.render(0)
        val n = assertNotNull(estado.nombrar, "se abre la ventana para ponerle otro nombre")
        assertEquals("manejar", n.id)
        assertEquals("Para manejar", n.nombre)
    }

    @Test fun elMenuDeUnaPlaylistPropiaOfreceRenombrarYBorrar() {
        val tarjeta = TarjetaMusica(RefColeccion(TipoColeccion.Playlist, "manejar", "Para manejar"), "Para manejar", "Playlist")
        val ops = opcionesMenu(ObjetivoMenu.Lista(tarjeta, editable = true), false)
        assertTrue(OpcionMenuMusica.Renombrar in ops && OpcionMenuMusica.BorrarPlaylist in ops, "$ops")
        val ajena = opcionesMenu(ObjetivoMenu.Lista(tarjeta, editable = false), false)
        assertFalse(OpcionMenuMusica.Renombrar in ajena || OpcionMenuMusica.BorrarPlaylist in ajena, "$ajena")
    }

    @Test fun laCancionQueSeDescargaMuestraSuPorcentaje() {
        val c = MuestraMusica.album[0].copy(descarga = EstadoDescarga.Bajando, progreso = 42)
        enHiloUi {
            val registro = RegistroMedidas()
            val motor = MotorMusicaMuestra()
            val escena = ImageComposeScene(900, 120, Density(1f)) {
                CompositionLocalProvider(LocalRegistroMedidas provides registro) {
                    ConEstiloBase { FilaCancionMusica(c, "c", 1, motor, EstadoMusica(), false) {} }
                }
            }
            try {
                escena.render(0); escena.render(0)
                assertTrue("42 %" in registro.json(), "se ve el avance de la descarga")
            } finally { escena.close() }
        }
    }

    @Test fun enBigPictureMenuAbreElMenuDeLaTarjetaYBLoCierra() = probar(escritorio = false, enfoque = "sigue:1:RDmix1") {
        boton(Boton.Menu)
        assertNotNull(estado.menu, "Menú abre las opciones de la tarjeta enfocada")
        boton(Boton.B)
        assertNull(estado.menu)
    }

    @Test fun bigPictureNoPrometeTransmitir() = probar(escritorio = false) {
        assertFalse("Transmitir" in textos())
    }

    @Test fun elMiniReproductorMuestraLaCancionYLaTarjetaDeCineSoloSiCineEstaPausado() {
        fun medir(pausado: Boolean): String {
            var json = ""
            enHiloUi {
                val registro = RegistroMedidas()
                val motor = MotorMusicaMuestra()
                val escena = ImageComposeScene(1440, 810, Density(1f)) {
                    CompositionLocalProvider(LocalRegistroMedidas provides registro) {
                        ConEstiloBase { MiniReproductor(motor, EstadoMusica(), cinePausado = pausado, esquina = 3, alAbrirMusica = {}) }
                    }
                }
                try { escena.render(0); escena.render(0); json = registro.json() } finally { escena.close() }
            }
            return json
        }
        val con = medir(true)
        val sin = medir(false)
        assertTrue(MuestraMusica.album[0].titulo.isNotEmpty())
        assertTrue("Cine · en pausa por la música" in con)
        assertFalse("Cine · en pausa por la música" in sin)
        assertFalse("Transmitir" in con)
    }

    @Test fun laUltimaCancionDelInicioSaleDelReproductorYSinCancionNoHayNada() {
        assertNull(com.aio.app.ultimaCancionReal(VistaReproduccion()))
        val c = MuestraMusica.album[0]
        val u = assertNotNull(com.aio.app.ultimaCancionReal(VistaReproduccion(actual = c, estado = EstadoSonido.EnPausa, posicionMs = 102_000, duracionMs = 238_000)))
        assertEquals(c.titulo, u.titulo)
        assertEquals("1:42 de 3:58", u.posicion)
        assertTrue(u.progreso in 0.42f..0.44f)
        val col = com.aio.app.columnaMusicaReal(VistaReproduccion(actual = c, estado = EstadoSonido.EnPausa), MuestraMusica.inicio.recientes)
        assertTrue(col.first().detalle.startsWith("En pausa"), col.first().detalle)
        assertTrue(col.size <= 4)
    }
}
