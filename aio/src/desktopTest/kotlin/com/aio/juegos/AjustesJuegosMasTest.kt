package com.aio.juegos

import com.aio.configuracion.combinacionDe
import com.aio.juegos.motor.Game
import com.aio.juegos.motor.GameSource
import com.aio.juegos.motor.GogRatings
import com.aio.juegos.motor.MemoryStore
import com.aio.juegos.motor.OpenCriticRatings
import java.awt.event.KeyEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.json.JSONArray
import org.json.JSONObject

/** Tiendas y cuentas, Rendimiento en juego y Estadísticas y calificaciones: lo que se guarda y lo que hace. */
class AjustesJuegosMasTest {
    private fun juego(origen: GameSource, oculto: Boolean = false) =
        Game(id = Game.idFor(origen, "x"), source = origen, sourceId = "x", title = "X", hidden = oculto)

    @Test fun lasTiendasApagadasSeGuardanYEsconden() {
        val almacen = MemoryStore()
        val p = PreferenciasJuegos(almacen)
        assertTrue(p.tiendaVisible(juego(GameSource.STEAM)))
        p.tiendasApagadas = setOf("STEAM", "EA")
        assertFalse(p.tiendaVisible(juego(GameSource.STEAM)))
        assertFalse(p.tiendaVisible(juego(GameSource.EA)))
        assertTrue(p.tiendaVisible(juego(GameSource.GOG)))
        // lo agregado a mano siempre se ve; los programas encontrados, solo con «Agregar mis apps como juegos»
        assertTrue(p.tiendaVisible(juego(GameSource.MANUAL)))
        assertFalse(p.tiendaVisible(juego(GameSource.INSTALLED)))
        p.appsComoJuegos = true
        assertTrue(p.tiendaVisible(juego(GameSource.INSTALLED)))
        // otra lectura del mismo almacén (al volver a abrir AIO)
        val otra = PreferenciasJuegos(almacen)
        assertEquals(setOf("EA", "STEAM"), otra.tiendasApagadas)
        assertTrue(otra.appsComoJuegos)
    }

    @Test fun elAtajoDeLosslessSoloAceptaLoQueAioSabeMandar() {
        val almacen = MemoryStore()
        val p = PreferenciasJuegos(almacen)
        assertEquals("ctrl+alt+s", p.atajoLossless)
        p.atajoLossless = "ctrl+shift+f9"
        assertEquals("ctrl+shift+f9", almacen.getString("ls_hotkey"), "la misma clave que lee el motor")
        almacen.putString("ls_hotkey", "ctrl+??")
        assertEquals("ctrl+alt+s", PreferenciasJuegos(almacen).atajoLossless, "un atajo roto vuelve al de fábrica")
    }

    @Test fun combinacionesDeTeclas() {
        assertEquals("ctrl+alt+s", combinacionDe(true, true, false, false, KeyEvent.VK_S))
        assertEquals("alt+shift+7", combinacionDe(false, true, true, false, KeyEvent.VK_7))
        assertEquals("f12", combinacionDe(false, false, false, false, KeyEvent.VK_F12))
        assertEquals("win+f13", combinacionDe(false, false, false, true, KeyEvent.VK_F13))
        assertNull(combinacionDe(false, false, false, false, KeyEvent.VK_S), "una letra sola es escribir")
        assertNull(combinacionDe(false, false, true, false, KeyEvent.VK_S), "Shift solo tampoco")
        assertNull(combinacionDe(true, false, false, false, KeyEvent.VK_CONTROL), "solo modificadores: aún no")
        listOf("ctrl+alt+s", "alt+shift+7", "f12", "win+f13").forEach {
            assertTrue(com.aio.juegos.motor.HotkeySender.parse(it) != null, "AIO sabe mandar $it")
        }
    }

    @Test fun calificacionesDeGogYOpenCritic() {
        val gog = JSONObject().put(
            "products",
            JSONArray()
                .put(JSONObject().put("title", "Hollow Knight: Voidheart Edition").put("reviewsRating", 49).put("reviewsCount", 10))
                .put(JSONObject().put("title", "Hollow Knight").put("reviewsRating", 47).put("reviewsCount", 900)),
        )
        assertEquals(4.7f, GogRatings.parse(gog, "Hollow Knight"))
        assertNull(GogRatings.parse(gog, "Celeste"), "sin un nombre parecido no hay calificación")
        val sinResenas = JSONObject().put("products", JSONArray().put(JSONObject().put("title", "Celeste").put("reviewsRating", 0)))
        assertNull(GogRatings.parse(sinResenas, "Celeste"))

        val busqueda = JSONArray()
            .put(JSONObject().put("id", 1).put("name", "Hades II").put("dist", 0.2))
            .put(JSONObject().put("id", 2).put("name", "Hades").put("dist", 0.0))
        assertEquals(2L, OpenCriticRatings.parseSearch(busqueda, "Hades"))
        assertNull(OpenCriticRatings.parseSearch(busqueda, "Celeste"))
        assertEquals(93, OpenCriticRatings.parseGame(JSONObject().put("topCriticScore", 92.6)))
        assertNull(OpenCriticRatings.parseGame(JSONObject().put("topCriticScore", -1)), "-1: muy pocas reseñas")
    }

    @Test fun lasCalificacionesNuevasNoBorranLasViejas() {
        val g = juego(GameSource.STEAM).copy(communityPercent = 90, communityReviews = 1000, gogRating = 4.5f)
        val nuevo = g.conCalificaciones(Calificaciones(steam = 92, resenas = 1100, gog = null, openCritic = 88, idSteam = "10"), ahora = 5L)
        assertEquals(92, nuevo.communityPercent)
        assertEquals(4.5f, nuevo.gogRating, "GOG no respondió esta vez: se queda la de antes")
        assertEquals(88, nuevo.openCriticScore)
        assertEquals("10", nuevo.steamAppId)
        assertEquals(5L, nuevo.ratingsCheckedMs)
        // y se guardan con la biblioteca
        val leido = Game.fromJson(nuevo.toJson())!!
        assertEquals(4.5f, leido.gogRating)
        assertEquals(88, leido.openCriticScore)
        assertEquals(5L, leido.ratingsCheckedMs)
        assertEquals(9L, Game.fromJson(nuevo.copy(animatedCheckedMs = 9L).toJson())!!.animatedCheckedMs)
        val b = leido.aBiblioteca()
        assertEquals(92, b.calificacionSteam)
        assertEquals(4.5f, b.calificacionGog)
        assertEquals(88, b.calificacionOpenCritic)
    }

    @Test fun cuantoLeFaltaEnElInicio() {
        val g = juego(GameSource.STEAM).copy(hltbMainHours = 50.0, trackedMinutes = 120)
        val j = g.aBiblioteca()
        assertEquals(48.0, j.faltanHoras)
        val r = com.aio.app.recientesDe(listOf(j)).single()
        assertEquals("Te faltan ~48 h para la historia", r.faltan)
        assertEquals("te faltan ~48 h", r.faltanCorto)
        val sinEmpezar = com.aio.app.recientesDe(listOf(juego(GameSource.STEAM).copy(hltbMainHours = 50.0).aBiblioteca())).single()
        assertNull(sinEmpezar.faltan, "sin jugarlo aún no se dice cuánto falta")
    }

    @Test fun elModoBigPicture() {
        assertTrue(ModoBigPicture.Automatico.activo(hayControl = true))
        assertFalse(ModoBigPicture.Automatico.activo(hayControl = false))
        assertTrue(ModoBigPicture.Siempre.activo(hayControl = false))
        assertFalse(ModoBigPicture.Nunca.activo(hayControl = true))
    }
}
