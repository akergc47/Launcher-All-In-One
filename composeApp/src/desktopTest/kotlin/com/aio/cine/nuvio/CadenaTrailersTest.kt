package com.aio.cine.nuvio

import com.aio.cine.TituloCine
import com.aio.cine.nuvio.CadenaTrailers.Companion.aceptar
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** De dónde sale el tráiler de cada título: complemento, TMDB, YouTube, en el idioma preferido y recordando lo encontrado. */
class CadenaTrailersTest {
    private class Falsas(
        var complemento: (TituloCine) -> DatosTitulo? = { null }, var tmdb: (TituloCine) -> DatosTitulo? = { null }, var youtube: (String) -> List<VideoEncontrado> = { emptyList() },
    ) : FuentesTrailer {
        val busquedas = mutableListOf<String>(); var pedidos = 0
        override suspend fun complemento(t: TituloCine): DatosTitulo? { pedidos++; return complemento.invoke(t) }
        override suspend fun tmdb(t: TituloCine, idioma: String?): DatosTitulo? = tmdb.invoke(t)
        override suspend fun buscar(texto: String): List<VideoEncontrado> { busquedas += texto; return youtube(texto) }
    }

    private val dune = TituloCine("tt1160419", "movie", "Dune", anio = "2021")
    private val cinemeta = DatosTitulo(listOf("Dune"), 2021, false, listOf(CandidatoTrailer("addonaddon1", "Trailer")))
    private fun CadenaTrailers.de(t: TituloCine, idioma: String? = "es-419") = runBlocking { buscar(t, idioma) }

    @Test fun ganaElDobladoAlLatinoDeTmdb() {
        val f = Falsas({ cinemeta }, {
            DatosTitulo(listOf("Duna", "Dune"), 2021, false, listOf(
                CandidatoTrailer("inglesingle", "Official Main Trailer", "en", "US", oficial = true), CandidatoTrailer("subtitulado", "Tráiler Oficial Subtitulado", "es", "MX", oficial = true),
                CandidatoTrailer("castellano1", "Tráiler Oficial", "es", "ES", oficial = true), CandidatoTrailer("teaserlatin", "Teaser Doblado", "es", "MX", "Teaser"), CandidatoTrailer("latinolatin", "Tráiler Oficial Doblado", "es", "MX"),
            ), "en")
        })
        assertEquals(listOf("latinolatin", "teaserlatin", "castellano1", "subtitulado", "addonaddon1"), CadenaTrailers(f).de(dune).filter { it != "inglesingle" }.take(5))
        assertTrue(f.busquedas.isEmpty(), "si ya hay uno latino no se busca en YouTube")
    }

    @Test fun sinLatinoSeBuscaEnYouTubeYSiNoCaeAlOriginal() {
        val f = Falsas({ cinemeta }, { DatosTitulo(listOf("Duna", "Dune"), 2021, false, emptyList(), "en") }, {
            listOf(
                VideoEncontrado("reaccionrea", "REACCIÓN a Duna tráiler oficial latino", "x", 200), VideoEncontrado("partedosdos", "Duna: Parte Dos | Tráiler Oficial Doblado", "WB", 150),
                VideoEncontrado("duna1984xxx", "Duna (1984) Trailer Latino", "x", 120), VideoEncontrado("largolargox", "Duna Tráiler y todo lo que sabemos", "x", 900),
                VideoEncontrado("dunalatinoo", "DUNA | Tráiler Oficial Doblado", "WB México", 150),
            )
        })
        assertEquals(listOf("dunalatinoo", "addonaddon1"), CadenaTrailers(f).de(dune))
        assertEquals(listOf("Duna 2021 tráiler oficial latino"), f.busquedas, "con el nombre en tu idioma")
        f.youtube = { emptyList() }
        assertEquals(listOf("addonaddon1"), CadenaTrailers(f).de(dune), "sin nada en español, el original")
        // otro idioma, otras palabras; y el idioma original no se busca doblado
        CadenaTrailers(f).de(dune, "en")
        assertTrue(f.busquedas.none { "official trailer" in it })
    }

    @Test fun loQueNadieTieneSeBuscaPorSuNombre() {
        val f = Falsas(youtube = { t -> if ("latino" in t) emptyList() else listOf(VideoEncontrado("raraanimexx", "Rara Película - Official Trailer", "x", 90)) })
        assertEquals(listOf("raraanimexx"), CadenaTrailers(f).de(TituloCine("kitsu:12", "anime", "Rara película")))
        assertEquals(listOf("Rara película tráiler oficial latino", "Rara película trailer oficial"), f.busquedas)
    }

    @Test fun unaPeliculaEnEspanolNoNecesitaDoblaje() {
        val f = Falsas(tmdb = { DatosTitulo(listOf("Roma"), 2018, false, listOf(CandidatoTrailer("romaromarom", "Roma | Tráiler oficial", "es", "ES")), "es") })
        assertEquals(listOf("romaromarom"), CadenaTrailers(f).de(TituloCine("tt6155172", "movie", "Roma")))
        assertTrue(f.busquedas.isEmpty())
    }

    @Test fun elTrailerDeUnVideojuegoSoloSiEstaEnTuIdioma() {
        val f = Falsas(youtube = {
            listOf(
                VideoEncontrado("inglesingle", "Hades II - Launch Trailer | PS5 Games", "x", 90), VideoEncontrado("gameplaygam", "Hades II Gameplay en español latino", "x", 200),
                VideoEncontrado("latinolatin", "Hades II - Tráiler de lanzamiento en Español Latino | Nintendo Switch 2", "x", 95), VideoEncontrado("otrojuegoxx", "Hades | Tráiler oficial latino", "x", 95),
            )
        })
        val c = CadenaTrailers(f)
        assertEquals(listOf("latinolatin"), runBlocking { c.buscarJuego("Hades II", 2025, "es-419") })
        runBlocking { c.buscarJuego("Hades II", 2025, "es-419") }
        assertEquals(1, f.busquedas.size, "se recuerda")
        f.youtube = { listOf(VideoEncontrado("inglesingle", "Celeste - Official Trailer", "x", 90)) }
        assertEquals(emptyList(), runBlocking { c.buscarJuego("Celeste", 2018, "es-419") }, "sin uno en español queda el de Steam")
        // con latino, uno de España no cuenta: ni si lo dice el título ni si lo dice el canal
        f.youtube = { listOf(VideoEncontrado("espanaespan", "Astro Bot - Tráiler oficial en ESPAÑOL", "PlayStation España", 90), VideoEncontrado("castellanoo", "Astro Bot | Tráiler oficial castellano", "x", 90)) }
        assertEquals(emptyList(), runBlocking { c.buscarJuego("Astro Bot", 2024, "es-419") })
        assertEquals(listOf("espanaespan", "castellanoo"), runBlocking { c.buscarJuego("Astro Bot", 2024, "es") }.sortedDescending())
        f.youtube = { listOf(VideoEncontrado("latinoameri", "Astro Bot - Tráiler oficial", "PlayStation Latinoamérica", 90)) }
        assertEquals(listOf("latinoameri"), runBlocking { CadenaTrailers(f).buscarJuego("Astro Bot", 2024, "es-419") })
    }

    @Test fun sinLatinoElDelVideojuegoVaEnInglesConSubtitulos() {
        val f = Falsas(youtube = {
            listOf(
                VideoEncontrado("espanaespan", "Celeste - Tráiler oficial en español", "PlayStation España", 90), VideoEncontrado("reaccionrea", "Celeste official trailer REACTION", "x", 90),
                VideoEncontrado("inglesingle", "Celeste - Official Trailer | Nintendo Switch", "Nintendo", 90), VideoEncontrado("subtitulado", "Celeste - Tráiler subtitulado en español", "x", 90),
            )
        })
        val c = CadenaTrailers(f)
        assertEquals(listOf("subtitulado", "inglesingle"), runBlocking { c.buscarJuegoEnIngles("Celeste", 2018, "es-419") })
        assertEquals("Celeste official trailer", f.busquedas.single())
    }

    @Test fun losSubtitulosAutomaticosSoloSiNoHayOtros() {
        val x = com.nuvio.app.features.trailer.InAppYouTubeExtractor()
        fun respuesta(vararg pistas: String) = kotlinx.serialization.json.Json.parseToJsonElement("""{"captions":{"playerCaptionsTracklistRenderer":{"captionTracks":[${pistas.joinToString(",")}]}}}""").jsonObject
        val asr = """{"baseUrl":"https://y/asr?a=1","languageCode":"en","kind":"asr","isTranslatable":true}"""
        val humana = """{"baseUrl":"https://y/en?a=1","languageCode":"en","isTranslatable":true}"""
        val latina = """{"baseUrl":"https://y/mx?a=1","languageCode":"es-MX","isTranslatable":true}"""
        val es = listOf("es-419", "es")
        assertEquals(null, x.pickSubtitles(respuesta(asr), es))
        assertEquals("https://y/asr?a=1&tlang=es-419&fmt=vtt", x.pickSubtitles(respuesta(asr), es, autoCaptions = true))
        assertEquals("https://y/en?a=1&tlang=es-419&fmt=vtt", x.pickSubtitles(respuesta(asr, humana), es, autoCaptions = true))
        assertEquals("https://y/mx?a=1&fmt=vtt", x.pickSubtitles(respuesta(asr, humana, latina), es, autoCaptions = true))
    }

    @Test fun seRecuerdaTambienQueNoTiene() {
        var hora = 1_000_000L
        val archivo = File.createTempFile("trailers", ".json").apply { delete(); deleteOnExit() }
        val f = Falsas()
        val c = CadenaTrailers(f, archivo) { hora }
        assertEquals(emptyList(), c.de(dune)); c.de(dune)
        assertEquals(1, f.pedidos, "la segunda vez no se pregunta")
        // en otra sesión tampoco, hasta que caduca
        CadenaTrailers(f, archivo) { hora }.de(dune); assertEquals(1, f.pedidos)
        hora += 25 * CadenaTrailers.Hora
        f.complemento = { cinemeta }
        assertEquals(listOf("addonaddon1"), CadenaTrailers(f, archivo) { hora }.de(dune))
    }

    @Test fun sinRedSeIntentaPronto() {
        var hora = 1_000_000L
        val f = Falsas({ throw java.io.IOException("sin red") }, { throw java.io.IOException("sin red") }, { throw java.io.IOException("sin red") })
        val c = CadenaTrailers(f) { hora }
        assertEquals(emptyList(), c.de(dune))
        f.complemento = { cinemeta }
        hora += 11 * CadenaTrailers.Minuto
        assertEquals(listOf("addonaddon1"), c.de(dune))
        // si TMDB falla, lo demás sigue sirviendo
        assertEquals(2, f.pedidos)
    }

    @Test fun losResultadosDeOtraCosaNoValen() {
        fun acepta(titulo: String, nombre: String, anio: Int? = null, serie: Boolean = false, s: Long = 120) = listOf(VideoEncontrado("a", titulo, "", s)).aceptar(listOf(nombre), anio, serie).isNotEmpty()
        assertTrue(acepta("Up: Una aventura de altura - Trailer Latino", "Up"))
        assertTrue(!acepta("Top 10 trailers que subieron el hype up en cines esta semana", "Up"))
        assertTrue(!acepta("Shrek 2 - Trailer Latino", "Shrek"))
        assertTrue(acepta("Shrek | Tráiler Oficial en Español Latino", "Shrek", 2001))
        assertTrue(acepta("Stranger Things 5 | Tráiler oficial | Netflix", "Stranger Things", 2016, serie = true))
        assertTrue(!acepta("Dune trailer reaction", "Dune"))
        assertTrue(!acepta("Dune trailer", "Dune", s = 3600))
        assertTrue(!acepta("CALL ME BY YOUR NAME. Tráiler Oficial HD en español", "Your Name."))
        assertTrue(!acepta("Terror en Chernobyl Tráiler en Español HD", "Chernobyl", serie = true))
        assertTrue(!acepta("El Camino: A Breaking Bad Movie (2019) Tráiler Oficial", "Breaking Bad", serie = true))
        assertTrue(!acepta("Barbie en La Princesa y la Costurera Trailer Latino", "Barbie"))
        assertTrue(acepta("Sueños de libertad (The Shawshank redemption) trailer en español", "The Shawshank Redemption"))
        assertTrue(acepta("Dune: Part Two | Official Trailer", "Dune: Part Two", 2024))
        val thor = listOf(VideoEncontrado("mundo", "Thor: Un Mundo Oscuro - Tráiler Latino", "", 120), VideoEncontrado("thor", "Thor - Tráiler Latino", "", 120))
        assertEquals(listOf("thor"), thor.aceptar(listOf("Thor"), 2011, false).map { it.id }, "con uno exacto, los demás no cuentan")
        assertTrue(acepta("AMÉLIE Trailer Oficial", "Amelie"))
    }

    /**
     * Con internet (AIO_RED=true): cuántos de 32 títulos variados tienen tráiler, solo con lo de antes (el del complemento) y con
     * la cadena entera. Aquí no hay clave de TMDB: sale de Cinemeta y YouTube.
     */
    @Test fun medidaConInternet() {
        if (System.getenv("AIO_RED") != "true") return
        val ids = """
            movie tt1160419|movie tt15239678|movie tt0111161|movie tt0068646|movie tt6155172|movie tt0126029|movie tt1049413|movie tt0211915|movie tt0245429|movie tt5311514|movie tt6751668
            movie tt0317248|movie tt15398776|movie tt1517268|movie tt0050083|movie tt0017136|movie tt10648342|movie tt0457430|movie tt3521164|movie tt2380307
            series tt0903747|series tt4574334|series tt0944947|series tt11280740|series tt6468322|series tt10919420|series tt2560140|series tt0386676|series tt3581920|series tt7366338|series tt0141842|series tt5071412
        """.trim().split('|', '\n').map { it.trim().split(' ') }
        val cadena = CadenaTrailers(RedCinemeta)
        fun vive(id: String?) = id != null && runCatching { (java.net.URI("https://www.youtube.com/oembed?format=json&url=https://www.youtube.com/watch?v=$id").toURL().openConnection() as java.net.HttpURLConnection).responseCode == 200 }.getOrDefault(false)
        var antes = 0; var ahora = 0; var enEspanol = 0; var vivosAntes = 0; var vivosAhora = 0
        val filas = ids.map { (tipo, id) ->
            val d = runBlocking { runCatching { RedCinemeta.complemento(TituloCine(id, tipo, "")) }.getOrNull() }
            val t = TituloCine(id, tipo, d?.nombres?.firstOrNull().orEmpty(), anio = d?.anio?.toString())
            val t0 = System.nanoTime()
            val r = runBlocking { cadena.buscar(t, "es-419") }
            val ms = (System.nanoTime() - t0) / 1_000_000
            Thread.sleep(3_000) // sin apurar a YouTube
            val nota = CadenaTrailers.notaIdioma(CandidatoTrailer(r.firstOrNull().orEmpty(), RedCinemeta.titulos[r.firstOrNull()].orEmpty()), "es-419", null)
            // antes se abría uno solo, el primero del complemento; ahora, el primero que responda de tres
            if (d?.candidatos?.isNotEmpty() == true) antes++
            if (vive(d?.candidatos?.firstOrNull()?.id)) vivosAntes++
            if (r.isNotEmpty()) ahora++
            if (r.take(3).any(::vive)) vivosAhora++
            if (nota >= 4) enEspanol++
            "%-28s antes=%d ahora=%d idioma=%d %5d ms %s %s".format(t.nombre.take(28), d?.candidatos?.size ?: 0, r.size, nota, ms, r.firstOrNull(), RedCinemeta.titulos[r.firstOrNull()].orEmpty())
        }
        val texto = (filas + "TOTAL ${ids.size}: con tráiler antes $antes (abre $vivosAntes), ahora $ahora (abre $vivosAhora); hablados en español $enEspanol").joinToString("\n")
        println(texto)
        File("build/aio-medidas/trailers.txt").apply { parentFile.mkdirs() }.writeText(texto)
        assertTrue(ahora >= ids.size * 9 / 10, texto)
    }

    /** Cinemeta directo (sin perfil de Nuvio) y el YouTube de verdad. */
    private object RedCinemeta : FuentesTrailer {
        val titulos = mutableMapOf<String, String>()
        override suspend fun complemento(t: TituloCine): DatosTitulo? {
            val texto = java.net.URI("https://v3-cinemeta.strem.io/meta/${t.tipo}/${t.id}.json").toURL().readText()
            val j = kotlinx.serialization.json.Json.parseToJsonElement(texto).jsonObject.getValue("meta").jsonObject
            fun dice(k: String) = j[k]?.jsonPrimitive?.contentOrNull.orEmpty()
            val l = listOf("trailers" to "source", "trailerStreams" to "ytId").flatMap { (a, k) -> (j[a] as? JsonArray).orEmpty().mapNotNull { it.jsonObject[k]?.jsonPrimitive?.contentOrNull } }.distinct()
            return DatosTitulo(listOf(dice("name")), CadenaTrailers.primerAnio(dice("releaseInfo")), t.tipo != "movie", l.map { CandidatoTrailer(it) })
        }
        override suspend fun tmdb(t: TituloCine, idioma: String?): DatosTitulo? = FuentesTrailerNuvio.tmdb(t, idioma)
        override suspend fun buscar(texto: String) = FuentesTrailerNuvio.buscar(texto).onEach { titulos[it.id] = it.titulo }
    }
}
