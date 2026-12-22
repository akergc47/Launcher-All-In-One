package com.nuvio.app.features.home

import com.nuvio.app.features.addons.AddonManifestParser
import com.nuvio.app.features.addons.ManagedAddon
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Los catálogos de un complemento de plataformas de streaming: con la forma en que AIOMetadata, Streaming Catalogs y otros los
 * publican (`genre` obligatorio con «None», una plataforma repetida en varios catálogos, o las plataformas como géneros).
 */
class StreamingCatalogsManifestTest {
    private val manifest = """
    {"id":"mx.example.plataformas","version":"2.4.0","name":"Plataformas MX","description":"Catálogos por servicio",
     "resources":["catalog",{"name":"meta","types":["movie","series"],"idPrefixes":["tt","tmdb:"]}],"types":["movie","series"],"idPrefixes":["tt"],
     "behaviorHints":{"configurable":true},
     "catalogs":[
      {"id":"streaming.nfx","type":"movie","name":"Netflix","extra":[{"name":"genre","options":["None","Action","Drama"],"isRequired":true},{"name":"skip"}],"showInHome":false},
      {"id":"streaming.nfx","type":"series","name":"Netflix","extra":[{"name":"genre","options":["None","Action","Drama"],"isRequired":true},{"name":"skip"}],"showInHome":false},
      {"id":"nfx.kids","type":"movie","name":"Netflix · Kids · Most Popular","extra":[{"name":"skip"}]},
      {"id":"streaming.dnp","type":"movie","name":"Disney+ (Movies)","extra":[{"name":"genre","options":["None"],"isRequired":true}]},
      {"id":"streaming.dnp","type":"series","name":"Disney+ (Series)","extra":[{"name":"genre","options":["None"],"isRequired":true}]},
      {"id":"terror.clasicos","type":"movie","name":"Terror - Clásicos"},
      {"id":"terror.nuevas","type":"movie","name":"Terror - Nuevas"},
      {"id":"plataformas","type":"movie","name":"Por plataforma","extra":[{"name":"genre","options":["Netflix","Disney+","HBO Max","ViX"],"isRequired":true},{"name":"skip"}]},
      {"id":"anuales","type":"movie","name":"Nuevas","extra":[{"name":"genre","options":["2026","2025"],"isRequired":true}]},
      {"id":"tendencias","type":"movie","name":"Tendencias"},
      {"id":"vieja","type":"series","name":"Forma vieja","genres":["Drama","Comedy"],"extraSupported":["genre","skip"],"extraRequired":["genre"]},
      {"id":"buscar","type":"movie","name":"Buscar","extra":[{"name":"search","isRequired":true}]},
      {"id":"ultimos","type":"series","name":"Últimos","extra":[{"name":"lastVideosIds","isRequired":true}]}
     ]}
    """.trimIndent()

    private fun addon(url: String = "https://plataformas.example/abc/manifest.json") = ManagedAddon(manifestUrl = url, manifest = AddonManifestParser.parse(url, manifest))
    private val definitions = buildHomeCatalogDefinitions(listOf(addon()))
    private fun definition(key: String) = definitions.single { it.key == "mx.example.plataformas:$key" }

    @Test
    fun `every catalog that can be a home row is offered`() {
        val keys = definitions.map { it.key.removePrefix("mx.example.plataformas:") }
        assertEquals(
            listOf(
                "movie:streaming.nfx", "series:streaming.nfx", "movie:nfx.kids", "movie:streaming.dnp", "series:streaming.dnp", "movie:terror.clasicos", "movie:terror.nuevas",
                "movie:plataformas#genre=Netflix", "movie:plataformas#genre=Disney+", "movie:plataformas#genre=HBO Max", "movie:plataformas#genre=ViX",
                "movie:anuales", "movie:tendencias", "series:vieja",
            ),
            keys,
            "solo faltan el de buscar y el que pide identificadores",
        )
    }

    @Test
    fun `catalogs the addon keeps out of the home start off and are asked with a genre`() {
        assertFalse(definition("movie:streaming.nfx").enabledByDefault)
        assertEquals("None", definition("movie:streaming.nfx").genre)
        assertEquals("Netflix", definition("movie:streaming.nfx").catalogName, "«None» no se lee en el nombre")
        assertEquals("2026", definition("movie:anuales").genre)
        assertEquals("Nuevas · 2026", definition("movie:anuales").catalogName)
        assertEquals("Drama", definition("series:vieja").genre, "la forma vieja del manifiesto también vale")
        assertTrue(definition("movie:tendencias").enabledByDefault)
        assertNull(definition("movie:tendencias").genre)
    }

    @Test
    fun `platforms and shared prefixes become folders`() {
        val folders = definitions.filter { it.folder != null }.groupBy({ it.folder!! }, { it.nameInFolder })
        assertEquals(listOf("Netflix", "Disney+", "Terror", "Por plataforma"), folders.keys.toList())
        assertEquals(listOf("", "", "Kids · Most Popular"), folders["Netflix"])
        assertEquals(listOf("", ""), folders["Disney+"])
        assertEquals(listOf("Clásicos", "Nuevas"), folders["Terror"])
        assertEquals(listOf("Netflix", "Disney+", "HBO Max", "ViX"), folders["Por plataforma"])
        assertNull(definition("movie:tendencias").folder)
    }

    @Test
    fun `a platform chosen as genre is its own row`() {
        val vix = definition("movie:plataformas#genre=ViX")
        assertEquals("plataformas", vix.catalogId)
        assertEquals("ViX", vix.genre)
        assertEquals("ViX · Por plataforma", vix.catalogName)
        assertFalse(vix.enabledByDefault)
    }

    @Test
    fun `the same addon installed twice keeps both sets of catalogs`() {
        val two = buildHomeCatalogDefinitions(listOf(addon(), addon("https://plataformas.example/otra/manifest.json")))
        assertEquals(definitions.size * 2, two.size)
        assertEquals(two.size, two.map { it.key }.distinct().size)
        assertEquals(definitions.map { it.key }, two.take(definitions.size).map { it.key }, "las del primero no cambian")
    }

    @Test
    fun `platform names are recognised as whole words`() {
        assertEquals("HBO Max", platformOf("Max Originals"))
        assertNull(platformOf("Mad Max"))
        assertEquals("Prime Video", platformOf("Prime  Video"))
        assertEquals("Netflix", platformOf("Top 10 en Netflix hoy"))
        assertNull(platformOf("Populares"))
    }
}
