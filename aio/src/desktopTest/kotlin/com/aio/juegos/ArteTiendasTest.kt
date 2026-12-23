package com.aio.juegos

import com.aio.juegos.motor.ArteTiendas
import com.aio.juegos.motor.Game
import com.aio.juegos.motor.GameSource
import com.aio.juegos.motor.LecturaArte
import com.aio.juegos.motor.LecturaCatalogo
import com.aio.juegos.motor.MediaType
import com.aio.juegos.motor.MismoJuego
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.json.JSONObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Las portadas de Steam, GOG, Epic y Xbox: cómo se leen (respuestas recortadas de las de verdad), que sean del mismo juego y cómo se juntan. */
class ArteTiendasTest {
    @Test fun soloValeElMismoJuego() {
        assertTrue(MismoJuego.es("Forza Horizon 5: Edición Estándar", "Forza Horizon 5"))
        assertTrue(MismoJuego.es("The Witcher® 3: Wild Hunt", "The Witcher 3 Wild Hunt"))
        assertTrue(MismoJuego.es("Hades II", "Hades 2"))
        assertTrue(MismoJuego.es("Alan Wake Remastered", "Alan Wake"))
        assertFalse(MismoJuego.es("Borderlands 3", "Borderlands 4"), "se parecen mucho y no son el mismo")
        assertFalse(MismoJuego.es("Hades", "Hades II"))
        assertFalse(MismoJuego.es("Cyberpunk SFX", "Cyberpunk 2077"))
    }

    /** Donde se elige viendo las imágenes, el nombre puede venir a medias o ser el de la carpeta. */
    @Test fun elNombreAMediasTambienSirveParaElegir() {
        assertEquals(3, MismoJuego.nota("Hades II", "Hades 2"))
        assertEquals(2, MismoJuego.nota("GWENT: The Witcher Card Game", "Gwent"))
        assertEquals(2, MismoJuego.nota("Minecraft: Java & Bedrock Edition for PC", "Minecraft"))
        assertEquals(1, MismoJuego.nota("Minecraft Dungeons", "Minecraft"), "solo si no hay nada mejor")
        assertEquals(0, MismoJuego.nota("Hades II", "Hades"), "otra entrega nunca")
        assertEquals(0, MismoJuego.nota("GWENT: Rogue Mage (Single-Player Expansion)", "Gwent")); assertEquals(0, MismoJuego.nota("Hades Original Soundtrack", "Hades")); assertEquals(0, MismoJuego.nota("Sonic Racing", "Minecraft"))
        assertFalse(MismoJuego.es("GWENT: The Witcher Card Game", "Gwent"), "lo automático sigue igual de estricto")
        val j = JSONObject("""{"products":[{"title":"Gwen The Hen","coverVertical":"https://x/a.jpg"},{"title":"GWENT: The Witcher Card Game","coverVertical":"https://x/g.jpg"}]}""")
        assertNull(LecturaArte.gogCatalogo(j, "Gwent")); assertEquals("https://x/g.jpg", LecturaArte.gogCatalogo(j, "Gwent", flexible = true)!!.portadas.single().url)
        // con el de verdad en una tienda, el que solo se parece en otra no cuenta
        fun a(tienda: String, n: String) = com.aio.juegos.motor.ArteDeTienda(tienda, n)
        val g = Game(id = "m", source = GameSource.MANUAL, sourceId = "m", title = "Minecraft")
        assertEquals(listOf("Xbox"), ProveedorArteReal.soloElMejor(g, listOf(a("Steam", "Minecraft Dungeons"), a("Xbox", "Minecraft: Java & Bedrock Edition for PC"))).map { it.tienda })
        assertEquals(1, ProveedorArteReal.soloElMejor(g, listOf(a("Steam", "Minecraft Dungeons"))).size)
        assertEquals("Elden Ring", MismoJuego.paraBuscar("EldenRing")); assertEquals("Hades 2", MismoJuego.paraBuscar("Hades2")); assertEquals("Elden Ring", MismoJuego.paraBuscar("Elden_Ring v1.10.2 [x64]"))
        assertEquals("DiRT Rally 2.0".substringBefore(" 2.0"), MismoJuego.paraBuscar("DiRT Rally")); assertEquals("Cyberpunk 2077", MismoJuego.paraBuscar("Cyberpunk 2077 (64-bit)")); assertEquals("Among Us", MismoJuego.paraBuscar("Among Us Launcher"))
    }

    private val steam = """{"response":{"store_items":[{"appid":3527290,"name":"PEAK","type":0,"best_purchase_option":{"final_price_in_cents":"5579","formatted_final_price":"Mex${'$'} 55.79","discount_pct":38},
        "assets":{"asset_url_format":"steam/apps/3527290/${'$'}{FILENAME}?t=17","library_capsule":"480b/library_600x900.jpg","library_capsule_2x":"480b/library_600x900_2x.jpg","library_hero":"d751/library_hero.jpg","header":"31ba/header.jpg"},
        "screenshots":{"all_ages_screenshots":[{"filename":"steam/apps/3527290/aa39/ss_aa39.jpg?t=17"}]}},{"appid":9,"name":"PEAK Soundtrack","type":11}]}}"""

    @Test fun steamDaLaDireccionDeVerdadDeLosJuegosNuevos() {
        val c = LecturaCatalogo.sugerencia(JSONObject(steam), "Peak")!!
        assertEquals("3527290", c.id); assertEquals(5579, c.precioCentavos); assertEquals(38, c.descuento)
        assertEquals("https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/3527290/480b/library_600x900.jpg?t=17", c.portada)
        assertNull(LecturaCatalogo.sugerencia(JSONObject(steam), "Peak 2"))
        val a = LecturaArte.steam(JSONObject(steam))!!
        assertTrue(a.portadas.single().url.contains("480b/library_600x900_2x.jpg"))
        assertEquals("https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/3527290/aa39/ss_aa39.600x338.jpg", a.capturas.single().mini)
        // sin portada vertical, la imagen de la tienda
        assertTrue(LecturaArte.portadaSteam(JSONObject("""{"asset_url_format":"steam/apps/1/${'$'}{FILENAME}?t=1","header":"h/header.jpg"}"""))!!.endsWith("h/header.jpg?t=1"))
    }

    @Test fun gogDaPortadaFondoYLogoDelJuegoCorrecto() {
        val j = JSONObject("""{"products":[
            {"title":"Cyberpunk SFX","coverVertical":"https://images.gog-statics.com/no.jpg"},
            {"title":"Cyberpunk 2077","coverVertical":"https://images.gog-statics.com/p.jpg","galaxyBackgroundImage":"https://images.gog-statics.com/f.jpg","logo":"https://images.gog-statics.com/l.png","screenshots":["https://images.gog-statics.com/c_{formatter}.jpg"]}]}""")
        val a = LecturaArte.gogCatalogo(j, "Cyberpunk 2077")!!
        assertEquals("https://images.gog-statics.com/p.jpg", a.portadas.single().url)
        assertEquals("https://images.gog-statics.com/p_392.jpg", a.portadas.single().mini, "para elegirla, una chica")
        assertEquals("https://images.gog-statics.com/l.png", a.logos.single().url)
        assertEquals("https://images.gog-statics.com/c_1600.jpg", a.capturas.single().url)
        assertNull(LecturaArte.gogCatalogo(j, "Celeste"))
    }

    @Test fun epicHallaSuPaginaPorElEspacioDelLauncherOPorElNombre() {
        val mapa = JSONObject("""{"min":"hades","c4763f":"alan-wake-2","x":"alan-wake-remastered"}""")
        assertEquals("hades", LecturaArte.paginaEpic(mapa, "lo que sea", "min"))
        assertEquals("alan-wake-2", LecturaArte.paginaEpic(mapa, "Alan Wake 2", null))
        assertNull(LecturaArte.paginaEpic(mapa, "Control", null))
        val a = LecturaArte.epic(JSONObject("""{"productName":"Satisfactory","pages":[{"data":{"hero":{"logoImage":{"src":"https://cdn2.unrealengine.com/logo-400x400-a.png"},"portraitBackgroundImageUrl":"https://cdn2.unrealengine.com/p-1200x1600-b.jpg","backgroundImageUrl":"https://cdn2.unrealengine.com/f-2560x1440-c.jpg"},
            "about":{"image":{"src":"https://cdn2.unrealengine.com/ancha-1920x1080-d.jpg"}},"carousel":{"items":[{"video":{}},{"image":{"src":"https://cdn2.unrealengine.com/g-1920x1080-e.jpg"}}]}}}]}"""))!!
        assertEquals(listOf(1200 to 1600), a.portadas.map { it.ancho to it.alto }, "la apaisada de «acerca de» no es portada")
        assertTrue("resize=1" in a.portadas.single().mini)
        assertEquals(1, a.logos.size); assertEquals(1, a.capturas.size)
        val g = Game(id = "epic:Min", source = GameSource.EPIC, sourceId = "Min", title = "Hades", launchUri = com.aio.juegos.motor.tiendas.EpicLibrary.appUri("min", "abc", "Min", "launch"))
        assertEquals("min", ArteTiendas.espacioEpic(g))
    }

    @Test fun xboxEligeElJuegoYSuPoster() {
        val s = JSONObject("""{"Results":[{"Products":[{"Type":"Game","Title":"Alan Wake Remastered","ProductId":"A"}]},{"Products":[{"Type":"Game","Title":"Alan Wake 2","ProductId":"B"}]}]}""")
        assertEquals("B", LecturaArte.idXbox(s, "Alan Wake 2"))
        val a = LecturaArte.xbox(JSONObject("""{"Products":[{"LocalizedProperties":[{"ProductTitle":"Alan Wake 2","Images":[{"ImagePurpose":"Logo","Uri":"//store-images.s-microsoft.com/l","Width":300,"Height":300},{"ImagePurpose":"Poster","Uri":"//store-images.s-microsoft.com/p","Width":1440,"Height":2160},{"ImagePurpose":"SuperHeroArt","Uri":"//store-images.s-microsoft.com/h","Width":3840,"Height":2160}]}]}]}"""))!!
        assertEquals("https://store-images.s-microsoft.com/p?w=1440", a.portadas.single().url)
        assertEquals("https://store-images.s-microsoft.com/p?w=300", a.portadas.single().mini)
        assertTrue(a.logos.isEmpty(), "su «logo» es el ícono cuadrado: no sirve")
    }

    private fun c(id: String, tienda: String = "x") = ImagenCandidata(id, "https://x/$id", "https://x/$id", TipoImagen.Portada, MediaType.IMAGE, 600, 900, tienda)

    @Test fun lasPrimerasCuatroSonDeLugaresDistintos() {
        val l = ProveedorArteReal.mezclar(listOf(listOf(c("s1"), c("s2")), listOf(c("g1")), emptyList(), listOf(c("d1"), c("d2"), c("d3"))))
        assertEquals(listOf("s1", "g1", "d1", "s2", "d2", "d3"), l.map { it.id })
    }

    @Test fun laMismaImagenDeOtraTiendaNoSeOfreceDosVeces() {
        val huellas = mapOf("steam" to 0b1111L, "gog" to 0b1110L, "epic" to 0x0F0F_0F0FL, "sgdb1" to -1L, "sgdb2" to 0x7000_0000_0000_0000L)
        val p = object : ProveedorArte {
            override fun tanda(juego: Game, tipo: TipoImagen, clave: String, pagina: Int) = if (pagina == 0) huellas.keys.map { c(it) } else emptyList()
            override fun sirve(c: ImagenCandidata) = true
            override fun huella(c: ImagenCandidata) = huellas[c.id]
        }
        val s = SelectorArte({ Game(id = "m:x", source = GameSource.MANUAL, sourceId = "x", title = "X") }, { "" }, p, CoroutineScope(Dispatchers.Unconfined), { null }, hilo = Dispatchers.Unconfined)
        s.abrir(TipoImagen.Portada)
        assertEquals(listOf("steam", "epic", "sgdb1", "sgdb2"), s.vista(TipoImagen.Portada).opciones.map { it.id })
    }

    /** Las tiendas dan lo mismo en cada tanda: una que no sirve (o repetida) volvía siempre y la búsqueda no acababa nunca. */
    @Test fun unaImagenQueNoSirveNoDejaBuscandoParaSiempre() {
        var tandas = 0
        var hayRed = false
        val p = object : ProveedorArte {
            override fun tanda(juego: Game, tipo: TipoImagen, clave: String, pagina: Int): List<ImagenCandidata> { check(++tandas < 20) { "no acaba" }; return listOf(c("rota"), c("a"), c("a-de-otra")) }
            override fun sirve(c: ImagenCandidata) = hayRed && c.id != "rota"
            override fun huella(c: ImagenCandidata) = 5L
        }
        val s = SelectorArte({ Game(id = "m:y", source = GameSource.MANUAL, sourceId = "y", title = "Y") }, { "" }, p, CoroutineScope(Dispatchers.Unconfined), { null }, hilo = Dispatchers.Unconfined)
        s.abrir(TipoImagen.Logo)
        assertTrue(s.vista(TipoImagen.Logo).opciones.isEmpty()); assertFalse(s.vista(TipoImagen.Logo).buscando)
        hayRed = true
        s.otras(TipoImagen.Logo)
        assertEquals(listOf("a"), s.vista(TipoImagen.Logo).opciones.map { it.id }, "al reintentar se vuelven a revisar")
        s.otras(TipoImagen.Logo)
        assertEquals(listOf("a"), s.vista(TipoImagen.Logo).opciones.map { it.id })
    }

    @Test fun laHuellaAguantaOtroTamanoYDistingueOtraImagen() {
        fun imagen(w: Int, h: Int, alReves: Boolean = false, calidad: Int = 90): ByteArray {
            val s = org.jetbrains.skia.Surface.makeRasterN32Premul(w, h)
            for (y in 0 until 12) for (x in 0 until 8) {
                val v = ((x * 53 + y * 97) % 11) * 23
                val px = if (alReves) 7 - x else x
                s.canvas.drawRect(org.jetbrains.skia.Rect.makeXYWH(px * w / 8f, y * h / 12f, w / 8f + 1, h / 12f + 1), org.jetbrains.skia.Paint().apply { color = org.jetbrains.skia.Color.makeRGB(v, v, 255 - v) })
            }
            return s.makeImageSnapshot().encodeToData(org.jetbrains.skia.EncodedImageFormat.JPEG, calidad)!!.bytes
        }
        fun distancia(a: ByteArray, b: ByteArray) = java.lang.Long.bitCount(com.aio.ui.huella(a) xor com.aio.ui.huella(b))
        assertTrue(distancia(imagen(600, 900), imagen(300, 450, calidad = 60)) <= SelectorArte.MismaImagen)
        assertTrue(distancia(imagen(600, 900), imagen(600, 900, alReves = true)) > 12)
    }

    /** Con internet de verdad (solo con «-Paio.red=true»). */
    @Test fun conInternet() {
        if (System.getProperty("aio.red") != "true") return
        for ((n, fuente) in listOf("Alan Wake 2" to GameSource.EPIC, "Fortnite" to GameSource.EPIC, "Cyberpunk 2077" to GameSource.GOG, "Gwent" to GameSource.GOG, "Forza Horizon 5" to GameSource.XBOX, "Hades II" to GameSource.STEAM, "PEAK" to GameSource.STEAM, "Minecraft" to GameSource.MANUAL)) {
            val g = Game(id = "red:$n", source = fuente, sourceId = n, title = n)
            for (t in TipoImagen.entries) {
                val antes = System.currentTimeMillis()
                val s = SelectorArte({ g }, { "" }, ProveedorArteReal, CoroutineScope(Dispatchers.Unconfined), { null }, hilo = Dispatchers.Unconfined)
                s.abrir(t)
                val v = s.vista(t)
                println("RED $n · $t: ${v.opciones.map { it.fuente }} de ${runCatching { ProveedorArteReal.tanda(g, t, "", 0).size }.getOrDefault(-1)} en ${System.currentTimeMillis() - antes} ms ${v.mensaje.orEmpty()}")
            }
        }
    }
}
