package com.aio.cine.nuvio

import com.aio.entrada.Mantenido
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Lo que AIO le dice a la página del reproductor sobre lo que se mantiene (el círculo sobre el video) y la imagen en imagen. */
class ReproductorAioMantenerTest {
    private fun JSONObject(t: String): JsonObject = Json.parseToJsonElement(t).jsonObject
    private fun JsonObject.has(k: String) = containsKey(k)
    private fun JsonObject.getBoolean(k: String) = getValue(k).jsonPrimitive.boolean
    private fun JsonObject.getLong(k: String) = getValue(k).jsonPrimitive.long
    private fun JsonObject.getInt(k: String) = getValue(k).jsonPrimitive.int
    private fun JsonObject.getString(k: String) = getValue(k).jsonPrimitive.content
    private fun JsonObject.getJSONObject(k: String) = getValue(k).jsonObject

    @AfterTest fun limpiar() {
        ReproductorAio.mantener = null
        ReproductorAio.imagenEnImagenPosible = false
    }

    @Test fun sinNadaQueMantenerNoHayCirculoNiPistaDeImagenEnImagen() {
        val j = JSONObject(ReproductorAio.json())
        assertFalse(j.has("hold"))
        assertFalse(j.getBoolean("pip"), "sin imagen en imagen en este equipo la página no la promete")
    }

    @Test fun mantenerBSeMandaConSuIdSuEtiquetaYLoQueYaLlevaba() {
        ReproductorAio.imagenEnImagenPosible = true
        val desde = System.currentTimeMillis() - 300
        ReproductorAio.mantener = Mantenido("B", "Salir de la película", desde, 800)
        val j = JSONObject(ReproductorAio.json())
        assertTrue(j.getBoolean("pip"))
        val h = j.getJSONObject("hold")
        assertEquals(desde, h.getLong("id"), "el id es cuándo empezó: la página arranca el círculo una vez por id")
        assertEquals("Salir de la película", h.getString("label"))
        assertEquals(800, h.getInt("ms"))
        assertTrue(h.getInt("elapsed") in 300..800, "lo que ya llevaba: ${h.getInt("elapsed")}")
        ReproductorAio.mantener = null
        assertFalse(JSONObject(ReproductorAio.json()).has("hold"), "soltar quita el círculo")
    }

    @Test fun lasComillasDeLaEtiquetaNoRompenElJson() {
        ReproductorAio.mantener = Mantenido("X", "Salir de \"la\" película", 1_000, 800)
        assertEquals("Salir de \"la\" película", JSONObject(ReproductorAio.json()).getJSONObject("hold").getString("label"))
    }

    @Test fun elJsonDeAioSeAgregaAlDeNuvioSinRomperlo() {
        val junto = ReproductorAio.agregarA("{\"title\":\"x\"}", ReproductorAio.json())
        val j = JSONObject(junto)
        assertEquals("x", j.getString("title"))
        assertTrue(j.getJSONObject("aio").getBoolean("on"))
    }
}
