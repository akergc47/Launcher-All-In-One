package com.aio.cine.nuvio

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.aio.cine.EpisodioCine
import com.aio.cine.NavegacionCine
import com.aio.cine.PantallaCine
import com.aio.cine.PedidoReproduccion
import com.aio.cine.TituloCine
import com.aio.cine.VistaFuentesCine
import com.aio.cine.reproductor.CalidadFuente
import com.aio.cine.reproductor.EleccionCine
import com.aio.cine.reproductor.ObjetivoFuente
import com.aio.cine.reproductor.PreferenciasReproductor
import com.nuvio.app.features.addons.AddonRepository
import com.nuvio.app.features.player.AudioLanguageOption
import com.nuvio.app.features.player.AudioTrack
import com.nuvio.app.features.player.OwnSubtitleLanguages
import com.nuvio.app.features.player.PlayerLaunchStore
import com.nuvio.app.features.player.PlayerSettingsRepository
import com.nuvio.app.features.player.SubtitleLanguageOption
import com.nuvio.app.features.player.findPreferredAudioTrackIndex
import com.nuvio.app.features.streams.StreamAutoPlayMode
import com.nuvio.app.features.streams.StreamAutoPlaySelector
import com.nuvio.app.features.streams.StreamAutoPlaySource
import com.nuvio.app.features.streams.StreamBestMatch
import com.nuvio.app.features.streams.StreamsRepository
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import java.net.InetSocketAddress
import java.util.concurrent.Executors
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * «4K Latino» y «1080p Latino» de punta a punta, con complementos de streams de verdad en esta máquina: del botón a lo que recibe el
 * reproductor. Solo falta el video.
 */
class BotonesRapidosTest {
    /** Lo que contesta cada complemento (nombre → descripción de cada fuente) y cuánto tarda. */
    private class Complemento(val nombre: String, val fuentes: List<String>, val tardaMs: Long = 0) {
        val pedidos = java.util.concurrent.atomic.AtomicInteger()
        lateinit var http: HttpServer
        val url get() = "http://127.0.0.1:${http.address.port}/manifest.json"
        fun empezar() {
            http = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
                executor = Executors.newCachedThreadPool { r -> Thread(r).apply { isDaemon = true } }
                createContext("/") { x ->
                    val t = if (x.requestURI.path.endsWith("manifest.json")) """{"id":"prueba.${nombre.lowercase()}","name":"$nombre","description":"","version":"1.0.0","resources":["stream"],"types":["movie","series"],"catalogs":[]}"""
                    else {
                        pedidos.incrementAndGet(); Thread.sleep(tardaMs)
                        fuentes.withIndex().joinToString(",", """{"streams":[""", "]}") { (i, f) -> """{"name":"$nombre","description":"$f","url":"https://videos.example/${nombre.lowercase()}/$i.mkv"}""" }
                    }
                    val b = t.toByteArray()
                    runCatching { x.sendResponseHeaders(200, b.size.toLong()); x.responseBody.use { it.write(b) } }
                }
                start()
            }
        }
    }

    private class Navegacion : NavegacionCine {
        var reproductor: Long? = null; var otras: Long? = null; var volvio = false
        override fun abrirReproductor(clave: Long) { reproductor = clave }
        override fun reemplazarPorReproductor(clave: Long) { reproductor = clave }
        override fun reemplazarPorFuentes(clave: Long) { otras = clave }
        override fun volver() { volvio = true }
    }

    private val ajustes = PlayerSettingsRepository
    private val pelicula = TituloCine("tt90000001", "movie", "Una película")
    private val puestos = mutableListOf<Complemento>()

    private var modo = StreamAutoPlayMode.MANUAL
    private var audio = ""; private var subs = ""; private var reusar = false

    @BeforeTest fun empezar() {
        ajustes.ensureLoaded()
        ajustes.uiState.value.let { modo = it.streamAutoPlayMode; audio = it.preferredAudioLanguage; subs = it.preferredSubtitleLanguage; reusar = it.streamReuseLastLinkEnabled }
        ajustes.setPreferredAudioLanguage("es-419"); ajustes.setPreferredSubtitleLanguage("es-419")
        StreamsRepository.clear()
    }

    @AfterTest fun limpiar() {
        puestos.forEach { AddonRepository.removeAddon(it.url); it.http.stop(0) }
        StreamsRepository.clear()
        StreamBestMatch.sessionTarget = null; StreamBestMatch.matching = { _, _ -> emptyList() }
        ajustes.setStreamAutoPlayMode(modo); ajustes.setPreferredAudioLanguage(audio); ajustes.setPreferredSubtitleLanguage(subs); ajustes.setStreamReuseLastLinkEnabled(reusar)
        OwnSubtitleLanguages.languages = null
    }

    private fun poner(vararg c: Complemento) = c.forEach { it.empezar(); puestos += it; val r = runBlocking { AddonRepository.addAddon(it.url) }; assertTrue(r is com.nuvio.app.features.addons.AddAddonResult.Success, "$r") }

    private class Vida : LifecycleOwner { override val lifecycle = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED } }

    /** Abre la pantalla de fuentes de [clave] y la dibuja hasta que [hasta] se cumpla. */
    private fun ver(motor: MotorCineNuvio, clave: Long, nav: Navegacion, vistas: MutableList<VistaFuentesCine> = mutableListOf(), segundos: Int = 12, hasta: (VistaFuentesCine?) -> Boolean): VistaFuentesCine? {
        val vida = Vida()
        val escena = ImageComposeScene(200, 120) {
            CompositionLocalProvider(LocalLifecycleOwner provides vida) { motor.Fuentes(clave, nav) { v, _ -> if (vistas.lastOrNull() != v) vistas += v } }
        }
        try {
            val t0 = System.nanoTime()
            while (!hasta(vistas.lastOrNull())) {
                assertTrue(System.nanoTime() - t0 < segundos * 1_000_000_000L, "no pasó: ${vistas.lastOrNull()}")
                escena.render(System.nanoTime() - t0); Thread.sleep(15)
            }
            return vistas.lastOrNull()
        } finally { escena.close() }
    }

    private fun fuente(nav: Navegacion) = PlayerLaunchStore.get(assertNotNull(nav.reproductor))!!.sourceUrl

    @Test fun cadaBotonReproduceDeInmediatoLoSuyo() {
        val a = Complemento("Uno", listOf("2160p English 20 GB", "1080p Castellano 6 GB", "1080p Latino 6 GB", "720p Latino 2 GB"))
        val b = Complemento("Dos", listOf("1080p English 6 GB", "2160p DUAL Latino 60 GB", "2160p DUAL Latino 20 GB"))
        poner(a, b)
        val motor = MotorCineNuvio()
        motor.conectar(com.aio.cine.ServiciosCine())
        // aunque Reproducir esté en «La elijo yo» y se reutilice el último enlace: el botón busca lo que dice
        ajustes.setStreamAutoPlayMode(StreamAutoPlayMode.MANUAL); ajustes.setStreamReuseLastLinkEnabled(true)
        val esperado = listOf(ObjetivoFuente(CalidadFuente.CuatroK, "es-419") to "dos/2.mkv", ObjetivoFuente(CalidadFuente.FullHd, "es-419") to "uno/2.mkv", ObjetivoFuente(CalidadFuente.CuatroK, "en") to "uno/0.mkv")
        for ((objetivo, url) in esperado) {
            val nav = Navegacion(); val vistas = mutableListOf<VistaFuentesCine>()
            val t0 = System.nanoTime()
            val clave = motor.pedirFuentes(PedidoReproduccion(pelicula, objetivo = objetivo))
            ver(motor, clave, nav, vistas) { nav.reproductor != null }
            assertEquals("https://videos.example/$url", fuente(nav), objetivo.nombre)
            assertTrue(vistas.any { it.preparando && it.mensajePreparando == "Buscando ${objetivo.nombre}…" }, "${vistas.map { it.mensajePreparando }}")
            assertTrue(vistas.all { it.preparando || it.carga == com.aio.cine.EstadoCarga.Cargando }, "nunca se ve la lista")
            assertTrue(vistas.none { it.preparando && it.sinCoincidencia != null && it.fuentes.isEmpty() })
            assertEquals(objetivo.texto, StreamBestMatch.sessionTarget, "el siguiente episodio y el respaldo siguen con lo mismo")
            assertTrue(System.nanoTime() - t0 < 6_000_000_000L)
            motor.soltar(PantallaCine.Fuentes(clave))
        }
        assertEquals(1, a.pedidos.get(), "los demás botones usan lo que ya se buscó")
        // Reproducir, en «La elijo yo», sigue enseñando la lista
        ajustes.setStreamReuseLastLinkEnabled(false)
        val nav = Navegacion()
        val v = ver(motor, motor.pedirFuentes(PedidoReproduccion(pelicula)), nav) { it != null && it.fuentes.size == 7 && it.pendientes == 0 }!!
        assertNull(nav.reproductor); assertFalse(v.preparando); assertNull(v.sinCoincidencia); assertNull(StreamBestMatch.sessionTarget)
    }

    @Test fun unEpisodioTambien() {
        poner(Complemento("Uno", listOf("Serie S01E02 1080p Latino 2 GB", "Serie S01E02 2160p Latino 8 GB")))
        val motor = MotorCineNuvio().apply { conectar(com.aio.cine.ServiciosCine()) }
        val nav = Navegacion()
        val serie = TituloCine("tt90000002", "series", "Una serie")
        ver(motor, motor.pedirFuentes(PedidoReproduccion(serie, EpisodioCine("tt90000002:1:2", 1, 2, "Dos"), reanudarMs = 90_000, objetivo = ObjetivoFuente(CalidadFuente.CuatroK, "es-419"))), nav) { nav.reproductor != null }
        assertEquals("https://videos.example/uno/1.mkv", fuente(nav))
        val l = PlayerLaunchStore.get(nav.reproductor!!)!!
        assertEquals(1 to 2, l.seasonNumber to l.episodeNumber); assertEquals(90_000, l.initialPositionMs, "sigue donde ibas")
    }

    @Test fun siNoHayNoReproduceOtraCosaYLaAlternativaSi() {
        poner(Complemento("Uno", listOf("2160p English 20 GB", "1080p Latino 6 GB", "2160p Castellano 20 GB")))
        val motor = MotorCineNuvio().apply { conectar(com.aio.cine.ServiciosCine()) }
        val nav = Navegacion()
        val v = ver(motor, motor.pedirFuentes(PedidoReproduccion(pelicula, objetivo = ObjetivoFuente(CalidadFuente.CuatroK, "es-419"))), nav) { it?.sinCoincidencia != null }!!
        assertNull(nav.reproductor, "no se abrió nada")
        val s = v.sinCoincidencia!!
        assertEquals("No hay 4K en Latino", s.titulo)
        assertEquals(setOf("4K Inglés", "4K Español", "1080p Latino"), s.alternativas.map { it.titulo }.toSet()); assertEquals("1080p Latino", s.alternativas.last().titulo)
        s.alternativas.last().hacer()
        val otra = assertNotNull(nav.otras, "se busca lo otro en la misma pantalla")
        motor.soltar(PantallaCine.Fuentes(0))
        val nav2 = Navegacion()
        ver(motor, otra, nav2) { nav2.reproductor != null }
        assertEquals("https://videos.example/uno/1.mkv", fuente(nav2))
    }

    @Test fun noEsperaAUnComplementoLento() {
        poner(Complemento("Lento", listOf("2160p Latino 25 GB"), tardaMs = 9_000), Complemento("Uno", listOf("2160p Latino 20 GB")))
        val motor = MotorCineNuvio().apply { conectar(com.aio.cine.ServiciosCine()) }
        val nav = Navegacion(); val vistas = mutableListOf<VistaFuentesCine>()
        ver(motor, motor.pedirFuentes(PedidoReproduccion(pelicula.copy(id = "tt90000003"), objetivo = ObjetivoFuente(CalidadFuente.CuatroK, "es-419"))), nav, vistas, segundos = 7) { nav.reproductor != null }
        assertEquals("https://videos.example/uno/0.mkv", fuente(nav))
        assertTrue(vistas.any { it.preparando && it.pendientes == 1 && it.grupos.size == 2 }, "se ve cuántos van")
    }

    // ───────────── Ajustes ─────────────

    @Test fun losValoresDeFabricaYLoQueYaElegiste() {
        val archivo = kotlin.io.path.createTempFile("aio-repro", ".json").toFile().apply { delete() }
        val p = PreferenciasReproductor(archivo)
        val estilo = ajustes.uiState.value.subtitleStyle
        try {
            // un AIO de antes: subtítulos de Nuvio «Forzados» y audio «El del archivo»
            ajustes.setPreferredAudioLanguage(AudioLanguageOption.DEFAULT); ajustes.setPreferredSubtitleLanguage("en"); ajustes.setSubtitleStyle(estilo.copy(useForcedSubtitles = true))
            EleccionNuvio.deFabrica(); EleccionNuvio.ponerAlDia(p)
            assertEquals(AudioLanguageOption.ORIGINAL, ajustes.uiState.value.preferredAudioLanguage)
            assertEquals("en", ajustes.uiState.value.preferredSubtitleLanguage, "lo que elegiste se queda")
            assertFalse(ajustes.uiState.value.subtitleStyle.useForcedSubtitles, "si no, con el audio en tu idioma no saldrían")
            // después, los forzados son los que enciendas
            ajustes.setSubtitleStyle(estilo.copy(useForcedSubtitles = true))
            EleccionNuvio.deFabrica(); EleccionNuvio.ponerAlDia(PreferenciasReproductor(archivo))
            assertTrue(ajustes.uiState.value.subtitleStyle.useForcedSubtitles)
            ajustes.setPreferredSubtitleLanguage(SubtitleLanguageOption.FORCED)
            EleccionNuvio.deFabrica()
            assertEquals(SubtitleLanguageOption.NONE, ajustes.uiState.value.preferredSubtitleLanguage)
        } finally { ajustes.setSubtitleStyle(estilo); archivo.delete() }
        assertEquals(EleccionCine().calidades, PreferenciasReproductor().datos.calidades)
    }

    // ───────────── Pistas ─────────────

    @Test fun deDosAudiosEnEspanolSePoneElLatino() {
        fun a(i: Int, l: String, n: String) = AudioTrack(index = i, id = "$i", label = n, language = l, isSelected = false)
        val pistas = listOf(a(0, "eng", "English"), a(1, "spa", "Castellano"), a(2, "spa", "Español Latino"))
        assertEquals(2, findPreferredAudioTrackIndex(pistas, listOf("es-419")))
        assertEquals(1, findPreferredAudioTrackIndex(pistas, listOf("es")))
        assertEquals(1, findPreferredAudioTrackIndex(pistas.take(2), listOf("es-419")), "si solo hay ese, ese")
        assertEquals(1, findPreferredAudioTrackIndex(listOf(a(0, "spa", "Castellano"), a(1, "spa", "Stereo")), listOf("es-419")))
    }

    @Test fun elTextoDelAvisoYLoGenerico() {
        assertEquals("No hay subtítulos en español", sinSubtitulos("es-419")); assertEquals("No hay subtítulos en inglés", sinSubtitulos("en"))
        assertEquals(listOf("es-419"), OwnSubtitleLanguages.withGenericSpanish(listOf("es-419")), "sin AIO, como en Nuvio")
        OwnSubtitleLanguages.languages = listOf("es-419")
        assertEquals(listOf("es-419", "es", "en"), OwnSubtitleLanguages.withGenericSpanish(listOf("es-419", "en")))
        assertEquals(listOf("en"), OwnSubtitleLanguages.withGenericSpanish(listOf("en")))
    }

    @Test fun elBotonNoTocaLaSeleccionDeSiempre() {
        val l = listOf(com.nuvio.app.features.streams.StreamItem(name = "1080p Latino", url = "https://x.example/1", addonName = "A", addonId = "A"))
        var pedido: String? = "nada"
        StreamBestMatch.matching = { x, o -> pedido = o; x }
        fun elegir(objetivo: String?) = StreamAutoPlaySelector.selectAutoPlayStream(l, StreamAutoPlayMode.BEST_MATCH, "", StreamAutoPlaySource.ALL_SOURCES, setOf("A"), emptySet(), emptySet(), bestMatchTarget = objetivo)
        elegir(null); assertNull(pedido)
        elegir("4k|es-419"); assertEquals("4k|es-419", pedido)
        assertEquals("movie::tt1::null::null::false", StreamsRepository.requestToken("movie", "tt1"))
    }
}
