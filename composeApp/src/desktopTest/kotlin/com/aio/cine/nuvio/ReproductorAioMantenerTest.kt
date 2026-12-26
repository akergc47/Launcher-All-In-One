package com.aio.cine.nuvio

import com.aio.entrada.Mantenido
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Lo que AIO y la página del reproductor se dicen: el círculo de «mantener», lo que viaja con los controles y los eventos. */
class ReproductorAioMantenerTest {
    private fun leer(t: String): JsonObject = Json.parseToJsonElement(t).jsonObject
    private fun JsonObject.texto(k: String) = getValue(k).jsonPrimitive.content

    @AfterTest fun limpiar() {
        ReproductorAio.imagenEnImagenPosible = false
        ReproductorAio.opcionesVentanita = false
        ReproductorAio.alEvento = { _, _, _ -> }
        ReproductorAio.extra = {}
        ReproductorAio.descarga = null
        ReproductorAio.alOcultarDescarga = {}
    }

    @Test fun laDescargaVaEnElMensajeYEnLosControlesYSuBotonRegresaAAio() {
        assertEquals(setOf("t"), ReproductorAio.mensajeDescarga(null).keys, "sin descarga, la página la quita")
        ReproductorAio.descarga = com.aio.cine.DescargaEnPelicula("Juego \"raro\"", "62 % · 24 MB/s", 0.62f, "Avanza", 1, oculta = false, terminada = false, boton = "Menu", etiqueta = "Ocultar descarga")
        // si la página cargó después, le llega con los controles
        val d = leer(ReproductorAio.json()).getValue("descarga").jsonObject
        assertEquals("Juego \"raro\"", d.texto("titulo")); assertEquals("Avanza", d.texto("tono")); assertEquals("Menu", d.texto("boton")); assertEquals("0.62", d.texto("avance"))
        var veces = 0
        ReproductorAio.alOcultarDescarga = { veces++ }
        assertTrue(ReproductorAio.evento("aioDescarga", 1.0)); assertEquals(1, veces)
    }

    @Test fun sinNadaQueMantenerElMensajeQuitaElCirculoYNoSePrometeLaImagenEnImagen() {
        assertEquals(setOf("t"), ReproductorAio.mensajeMantener(null).keys)
        assertFalse(leer(ReproductorAio.json()).getValue("pip").jsonPrimitive.boolean, "sin imagen en imagen en este equipo la página no la promete")
    }

    @Test fun mantenerBSeMandaConSuIdSuEtiquetaYLoQueYaLlevaba() {
        ReproductorAio.imagenEnImagenPosible = true
        assertTrue(leer(ReproductorAio.json()).getValue("pip").jsonPrimitive.boolean)
        val m = ReproductorAio.mensajeMantener(Mantenido("B", "Salir de la película", 1_000, 800), ahora = 1_300)
        assertEquals("mantener", m.texto("t"))
        assertEquals(1_000L, m.getValue("id").jsonPrimitive.long, "el id es cuándo empezó: la página arranca el círculo una vez por id")
        assertEquals("Salir de la película", m.texto("etiqueta"))
        assertEquals(800, m.getValue("ms").jsonPrimitive.int)
        assertEquals(300, m.getValue("lleva").jsonPrimitive.int, "lo que ya llevaba")
        assertEquals(800, ReproductorAio.mensajeMantener(Mantenido("B", "x", 1_000, 800), ahora = 9_000).getValue("lleva").jsonPrimitive.int, "nunca más de lo que dura")
    }

    @Test fun lasComillasDeLaEtiquetaNoRompenElJson() {
        val m = ReproductorAio.mensajeMantener(Mantenido("X", "Salir de \"la\" película", 1_000, 800))
        assertEquals("Salir de \"la\" película", leer(m.toString()).texto("etiqueta"))
    }

    @Test fun elJsonDeAioSeAgregaAlDeNuvioSinRomperlo() {
        ReproductorAio.extra = { put("aspecto", 2) }
        val j = leer(ReproductorAio.agregarA("{\"title\":\"x\"}", ReproductorAio.json()))
        assertEquals("x", j.texto("title"))
        val aio = j.getValue("aio").jsonObject
        assertTrue("ls" !in aio, "ya no hay letrero de 60 FPS sobre la película")
        assertEquals(2, aio.getValue("aspecto").jsonPrimitive.int, "lo que pone el reproductor abierto")
        assertEquals(setOf("aio"), leer(ReproductorAio.agregarA("{}", "{}")).keys)
    }

    @Test fun losEventosDeLaPaginaLleganConSuTextoYLosDeNuvioNo() {
        val vistos = mutableListOf<Triple<String, String, Double>>()
        ReproductorAio.alEvento = { t, x, v -> vistos += Triple(t, x, v) }
        assertTrue(ReproductorAio.evento("aioEstiloNombre|mio-1|Mi | estilo", 0.0))
        assertTrue(ReproductorAio.evento("aioRetardo", -250.0))
        assertTrue(ReproductorAio.evento("mpvReply", 7.0), "las respuestas de mpv son de AIO")
        assertFalse(ReproductorAio.evento("seekTo", 1.0), "lo de Nuvio sigue su camino")
        assertEquals(listOf(Triple("aioEstiloNombre", "mio-1|Mi | estilo", 0.0), Triple("aioRetardo", "", -250.0), Triple("mpvReply", "", 7.0)), vistos)
        ReproductorAio.evento("aioOpcionesVentanita", 1.0)
        assertTrue(ReproductorAio.opcionesVentanita)
    }
}
