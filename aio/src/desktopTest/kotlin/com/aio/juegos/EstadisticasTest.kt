package com.aio.juegos

import com.aio.juegos.motor.CompletionStatus
import com.aio.juegos.motor.Game
import com.aio.juegos.motor.GameSource
import com.aio.juegos.motor.PlaySession
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals

class EstadisticasTest {
    private val hoy = LocalDate.of(2026, 12, 8) // martes
    private val zona = ZoneOffset.UTC
    private val ahora = hoy.atTime(20, 0).toInstant(zona).toEpochMilli()
    private fun ms(d: LocalDate, h: Int = 18) = d.atTime(h, 0).toInstant(zona).toEpochMilli()
    private fun sesion(id: String, d: LocalDate, minutos: Long) = PlaySession(id, ms(d), ms(d) + minutos * 60_000L)

    private val juegos = listOf(
        Game(
            id = "steam:1", source = GameSource.STEAM, sourceId = "1", title = "HELLDIVERS 2", installed = true,
            installDir = "D:\\Steam\\Helldivers 2", sizeBytes = 600_000_000_000L, importedMinutes = 315 * 60L,
            lastPlayedMs = ms(hoy.minusDays(2)), hltbMainHours = 400.0, communityPercent = 92, userRating = 5,
        ),
        Game(
            id = "epic:2", source = GameSource.EPIC, sourceId = "2", title = "Hades II", installed = true,
            installDir = "E:\\Epic\\Hades II", sizeBytes = 200_000_000_000L, trackedMinutes = 10 * 60L,
            lastPlayedMs = ms(hoy.minusDays(1)), hltbMainHours = 13.0, userRating = 4,
        ),
        Game(
            id = "gog:3", source = GameSource.GOG, sourceId = "3", title = "The Witcher 3", installed = false,
            importedMinutes = 96 * 60L, status = CompletionStatus.BEATEN, userRating = 5,
        ),
        // una app y un juego oculto no cuentan
        Game(id = "manual:4", source = GameSource.MANUAL, sourceId = "4", title = "Discord", installed = true, trackedMinutes = 999L),
        Game(id = "steam:5", source = GameSource.STEAM, sourceId = "5", title = "Oculto", hidden = true, importedMinutes = 50 * 60L),
        // un juego descargado con AIO (agregado a mano, pero marcado como juego)
        Game(
            id = "manual:6", source = GameSource.MANUAL, sourceId = "6", title = "Bodycam", installed = true,
            installDir = "D:\\AIO\\Juegos\\Bodycam", sizeBytes = 100_000_000_000L, tags = listOf(ETIQUETA_JUEGO),
        ),
    )
    private val sesiones = listOf(
        sesion("epic:2", hoy.minusDays(1), 240), // esta semana
        sesion("epic:2", hoy.minusDays(8), 360), // la semana pasada
        sesion("steam:1", hoy.minusDays(40), 120), // hace más de 30 días
    )

    private fun datos(cambio: EstadoEstadisticas.() -> Unit = {}) =
        estadisticasDe(juegos, sesiones, EstadoEstadisticas().apply(cambio), hoy, zona, ahora)

    @Test fun cifrasDeTodoElTiempo() {
        val c = datos().cifras.associate { it.etiqueta to (it.valor to it.detalle) }
        assertEquals("421 h" to "de Steam, GOG y AIO", c["Tiempo total"])
        assertEquals("4" to "3 instalados", c["Juegos"])
        assertEquals("1" to "25 %", c["Terminados"])
        // activos (jugados en 30 días y con duración): HELLDIVERS 2 (faltan 85 h) y Hades II (3 h)
        assertEquals("~88 h" to "2 juegos activos", c["Para terminar los que juegas"])
        assertEquals("900 GB" to "D: y E:", c["Espacio usado"])
    }

    @Test fun periodoCuentaSoloLoJugadoConAio() {
        val c = datos { periodo = PeriodoStats.Mes }.cifras.first()
        assertEquals("10 h" to "jugadas con AIO", c.valor to c.detalle)
        assertEquals(listOf(FilaStats("Hades II", "10 h", 1f)), datos { periodo = PeriodoStats.Mes }.masJugados)
    }

    @Test fun semanasDeLunesADomingo() {
        val s = datos().semanas
        assertEquals(12, s.size)
        assertEquals("S12", s.last().etiqueta)
        // esta semana 4 h, la pasada 6 h (la más alta)
        assertEquals(4f / 6f, s[11].alto, 0.001f)
        assertEquals(1f, s[10].alto)
        val porSesion = datos { sesiones = true }.semanas
        assertEquals(1f, porSesion[11].alto)
        assertEquals(1f, porSesion[10].alto)
    }

    @Test fun listas() {
        val d = datos()
        assertEquals(listOf("HELLDIVERS 2", "The Witcher 3", "Hades II"), d.masJugados.map { it.nombre })
        assertEquals("315 h", d.masJugados.first().valor)
        assertEquals(listOf("Hades II", "HELLDIVERS 2"), d.falta.map { it.nombre })
        assertEquals("faltan ~3 h", d.falta.first().valor)
        assertEquals(listOf("Hades II", "The Witcher 3", "HELLDIVERS 2"), datos { menosJugados = true }.masJugados.map { it.nombre })
        assertEquals(listOf(FilaStats("HELLDIVERS 2", "Steam 92 %", .92f)), d.comunidad)
        assertEquals(listOf("HELLDIVERS 2", "The Witcher 3", "Hades II"), d.tuyos.map { it.nombre })
        assertEquals("Hades II", datos { peorTuyos = true }.tuyos.first().nombre)
    }

    @Test fun espacioPorTiendaYPorJuego() {
        val d = datos()
        assertEquals("900 GB", d.espacioTotal)
        assertEquals(listOf("Steam", "Epic", "Agregado a mano"), d.espacio.map { it.nombre })
        assertEquals(600f / 900f, d.espacio.first().parte, 0.001f)
        assertEquals(listOf("HELLDIVERS 2", "Hades II", "Bodycam"), datos { porJuego = true }.espacio.map { it.nombre })
    }

    @Test fun filtroDeTiendaYCambioDeTienda() {
        val d = datos { tienda = "Epic" }
        assertEquals("Hades II", d.masJugados.single().nombre)
        val e = EstadoEstadisticas()
        val tiendas = listOf("Steam", "Epic")
        e.moverTienda(tiendas); assertEquals("Steam", e.tienda)
        e.moverTienda(tiendas); assertEquals("Epic", e.tienda)
        e.moverTienda(tiendas); assertEquals(null, e.tienda)
    }
}
