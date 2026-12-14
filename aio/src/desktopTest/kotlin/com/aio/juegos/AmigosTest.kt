package com.aio.juegos

import com.aio.app.panelReal
import com.aio.app.semanaReal
import com.aio.datos.Tienda
import com.aio.juegos.motor.Friend
import com.aio.juegos.motor.FriendPlatform
import com.aio.juegos.motor.FriendStatus
import com.aio.juegos.motor.Game
import com.aio.juegos.motor.GameSource
import com.aio.juegos.motor.PlaySession
import androidx.compose.ui.graphics.Color
import java.nio.file.Files
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.json.JSONArray
import org.json.JSONObject

/** Amigos de Steam: qué juegos tiene cada uno, en la portada, en la página del juego y en el Panel. */
class AmigosTest {
    private fun amigo(id: String, nombre: String, estado: FriendStatus = FriendStatus.OFFLINE, jugando: String? = null) =
        Friend(FriendPlatform.STEAM, id, nombre, null, estado, jugando, null)

    @Test fun lasBibliotecasDeLosAmigosSeLeenYSeGuardan() {
        val respuesta = JSONObject().put(
            "response",
            JSONObject().put("game_count", 2).put(
                "games",
                JSONArray().put(JSONObject().put("appid", 553850).put("playtime_forever", 5040)).put(JSONObject().put("appid", 10).put("playtime_forever", 0)),
            ),
        )
        assertEquals(listOf("553850" to 5040L, "10" to 0L), MotorAmigos.leerJuegos(respuesta))
        assertEquals(emptyList(), MotorAmigos.leerJuegos(JSONObject().put("response", JSONObject())), "biblioteca privada")

        val amigos = listOf(amigo("1", "Carlos", FriendStatus.IN_GAME, "HELLDIVERS 2"), amigo("2", "Dani"))
        val mapa = mapOf("553850" to listOf(AmigoTiene("2", 5040), AmigoTiene("1", 0)))
        val (a, p, ms) = MotorAmigos.leer(MotorAmigos.escribir(amigos, mapa, 7L))
        assertEquals(listOf("Carlos", "Dani"), a.map { it.name })
        assertTrue(a.all { it.status == FriendStatus.OFFLINE }, "lo guardado no dice quién sigue en línea")
        assertEquals(mapa, p)
        assertEquals(7L, ms)

        // en la portada y en la página del juego
        val dir = Files.createTempDirectory("amigos")
        Files.writeString(dir.resolve("Amigos.json"), MotorAmigos.escribir(amigos, mapa, 7L).toString())
        val m = MotorAmigos(dir).apply { cargar() }
        assertTrue(m.leida)
        val g = Game(id = "steam:553850", source = GameSource.STEAM, sourceId = "553850", title = "HELLDIVERS 2")
        assertEquals(listOf("Dani", "Carlos"), m.enPortada(g).map { it.nombre }, "primero quien más horas tiene")
        val ficha = m.enFicha(g)
        assertEquals("84 h jugadas", ficha.first { it.nombre == "Dani" }.estado)
        assertEquals("Lo tiene · sin jugar", ficha.first { it.nombre == "Carlos" }.estado, "lo guardado: desconectado")
        val otro = Game(id = "epic:x", source = GameSource.EPIC, sourceId = "x", title = "Otro")
        assertEquals(emptyList(), m.enPortada(otro), "sin app de Steam no hay amigos")
    }

    @Test fun tuSemana() {
        val zona = ZoneOffset.UTC
        val hoy = LocalDate.of(2026, 12, 12) // sábado
        fun s(dia: LocalDate, min: Long) = dia.atStartOfDay(zona).toInstant().toEpochMilli().let { PlaySession("g", it + 3_600_000, it + 3_600_000 + min * 60_000) }
        val lunes = LocalDate.of(2026, 12, 7)
        val sesiones = listOf(s(lunes, 60), s(lunes.plusDays(5), 120), s(lunes.plusDays(5), 30), s(lunes.minusDays(3), 60))
        val (alturas, resaltado, resumen) = semanaReal(sesiones, hoy, zona)
        assertEquals(listOf(34, 4, 4, 4, 4, 74, 4), alturas)
        assertEquals(5, resaltado)
        assertEquals("3.5 h esta semana · +3 h", resumen)
        assertEquals("Sin jugar esta semana", semanaReal(emptyList(), hoy, zona).third)
    }

    @Test fun elPanelConAmigos() {
        val j = JuegoBiblioteca(id = "g", nombre = "HELLDIVERS 2", tienda = Tienda.Steam, color = Color.Red, minutos = 600, ultimaVez = 1L)
        val amigos = listOf(
            amigo("1", "Carlos", FriendStatus.IN_GAME, "HELLDIVERS 2"),
            amigo("2", "Mafer", FriendStatus.IN_GAME, "Fortnite"),
            amigo("3", "Dani", FriendStatus.ONLINE),
            amigo("4", "Luis"),
        )
        val p = panelReal(listOf(j), emptyList(), amigos = amigos, amigosLeidos = true, hoy = LocalDate.of(2026, 12, 12), zona = ZoneOffset.UTC)
        assertEquals(1, p.continuar.amigosJugando)
        assertEquals(listOf("C"), p.avataresJugando.map { it.first })
        assertEquals(listOf("Carlos", "Mafer", "Dani"), p.amigos.map { it.nombre }, "jugando primero, sin los desconectados")
        assertEquals(listOf("HELLDIVERS 2", "Fortnite", "En línea"), p.amigos.map { it.estado })
        val sinClave = panelReal(listOf(j), hoy = LocalDate.of(2026, 12, 12), zona = ZoneOffset.UTC)
        assertTrue(sinClave.amigos.isEmpty())
        assertTrue("clave de Steam" in sinClave.sinAmigos)
        assertEquals("Sin jugar esta semana", sinClave.resumenSemana)
        assertEquals(null, sinClave.descarga, "sin descargas no se inventa una")
        assertTrue(sinClave.nuevoEnFuentes.isEmpty())
    }

    @Test fun laDescargaQueVa() {
        fun job(id: String, estado: com.aio.juegos.motor.DownloadState, progreso: Float = 0f, bps: Long = 0, eta: Long? = null) =
            com.aio.juegos.motor.DownloadJob(
                id = id, title = "Juego $id", gameId = null, sourceId = null, uri = "x",
                route = com.aio.juegos.motor.DownloadRoute.entries.first(), service = null, folder = "D:\\Juegos",
                state = estado, progress = progreso, speedBps = bps, etaSeconds = eta,
            )
        val trabajos = listOf(
            job("1", com.aio.juegos.motor.DownloadState.DONE, 1f),
            job("2", com.aio.juegos.motor.DownloadState.DOWNLOADING, 0.62f, 48L * 1024 * 1024, 170),
            job("3", com.aio.juegos.motor.DownloadState.QUEUED),
        )
        val d = com.aio.app.descargaReal(trabajos) { it.removePrefix("Juego ") }!!
        assertEquals("2", d.nombre)
        assertEquals(62, d.porcentaje)
        assertEquals("48 MB/s", d.velocidad)
        assertEquals("faltan 3 min", d.falta)
        assertEquals("3", d.siguiente)
        assertEquals(null, com.aio.app.descargaReal(listOf(job("4", com.aio.juegos.motor.DownloadState.QUEUED))) { it }, "en cola no es «descargando»")
        val extrayendo = com.aio.app.descargaReal(listOf(job("5", com.aio.juegos.motor.DownloadState.EXTRACTING, 1f))) { it }!!
        assertEquals("Extrayendo", extrayendo.velocidad)
        assertEquals(null, extrayendo.falta)
    }

    @Test fun paraTiDeDescubrir() {
        val hoy = LocalDate.of(2026, 12, 12)
        fun t(id: String, nombre: String, steam: Int?, generos: Set<GeneroJuego> = emptySet(), lanz: LocalDate? = null, oferta: Boolean = false, mxn: Double? = null) =
            TarjetaDescubrir(
                id = id, nombre = nombre, detalle = "", color = Color.Gray, fuentes = emptyList(), generos = generos, steam = steam,
                lanzamiento = lanz, enOferta = oferta, precioMxn = mxn, precio = mxn?.let { "$ ${it.toInt()} · Steam" },
            )
        val catalogo = listOf(
            t("a", "Hades II", 97, setOf(GeneroJuego.Accion)),
            t("b", "Celeste", 99, setOf(GeneroJuego.Indie)),
            t("c", "Nuevo", 80, lanz = hoy.minusDays(3)),
            t("d", "Barato", 70, oferta = true, mxn = 99.0),
            t("e", "Ya lo tengo", 100),
        )
        val mios = listOf(
            JuegoBiblioteca(id = "x", nombre = "Ya lo tengo", tienda = Tienda.Steam, color = Color.Red, minutos = 10),
            JuegoBiblioteca(id = "y", nombre = "Doom", tienda = Tienda.Steam, color = Color.Red, minutos = 900, categorias = setOf(Categoria.Accion)),
        )
        val s = com.aio.app.paraTiReal(catalogo, mios, hoy)
        assertEquals(listOf("Hades II", "Celeste", "Nuevo", "Barato"), s.map { it.titulo })
        assertEquals(
            listOf("Por tus horas en acción", "99 % positivas en Steam", "Salió esta semana", "En oferta · $ 99 · Steam"),
            s.map { it.detalle },
        )
        assertEquals("a", s.first().id)
        assertTrue(com.aio.app.paraTiReal(emptyList(), mios, hoy).isEmpty())
    }
}
