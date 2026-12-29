package com.aio.juegos.motor

import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import org.json.JSONArray
import org.json.JSONObject

/** Una imagen de una tienda: la completa, una chica para elegirla y su tamaño (0: no lo dice). */
internal data class ImagenTienda(val url: String, val mini: String = url, val ancho: Int = 0, val alto: Int = 0)

/** Las imágenes de un juego en una tienda, sin cuenta ni clave. Las capturas sirven de fondo (o de portada, recortadas). */
internal data class ArteDeTienda(
    val tienda: String,
    val nombre: String,
    val portadas: List<ImagenTienda> = emptyList(),
    val fondos: List<ImagenTienda> = emptyList(),
    val logos: List<ImagenTienda> = emptyList(),
    val capturas: List<ImagenTienda> = emptyList(),
)

/** ¿Es el mismo juego? Se parecen los nombres y llevan los mismos números («Borderlands 3» no es «Borderlands 4»). */
internal object MismoJuego {
    private val romanos = mapOf("ii" to "2", "iii" to "3", "iv" to "4", "v" to "5", "vi" to "6", "vii" to "7", "viii" to "8", "ix" to "9", "x" to "10", "xi" to "11", "xii" to "12", "xiii" to "13", "xiv" to "14", "xv" to "15", "xvi" to "16")
    private val sobra = Regex("""\b(standard|deluxe|ultimate|gold|complete|premium|definitive|goty|game of the year|edition|edicion|estandar|remastered|for windows|windows|pc)\b""")

    private fun palabras(t: String): List<String> = DownloadSourceParser.normalize(t).split(' ').filter { it.isNotEmpty() }.map { romanos[it] ?: it }
    private fun numeros(t: String): List<String> = palabras(t).flatMap { p -> Regex("""\d+""").findAll(p).map { it.value }.toList() }.sorted()

    fun es(a: String, b: String, minimo: Double = 0.85): Boolean {
        if (numeros(a) != numeros(b)) return false
        fun junto(t: String) = palabras(t).joinToString(" ")
        val x = junto(a); val y = junto(b)
        if (x == y || HowLongToBeat.similarity(x, y) >= minimo) return true
        // «Forza Horizon 5: Edición Estándar» y «Forza Horizon 5»
        fun corto(t: String) = t.replace(sobra, " ").replace(Regex("""\s+"""), " ").trim()
        val cx = corto(x)
        return cx.isNotEmpty() && cx == corto(y)
    }

    private val accesorio = Regex("""\b(soundtrack|ost|banda sonora|dlc|season pass|expansion|demo|artbook|art book|pack|skins?|sfx|bundle|assets|wallpapers?|playtest|beta|coins|points|credits|currency)\b""")

    /**
     * Qué tanto es [titulo] (el de la tienda) lo que se escribió, para cuando se elige viendo las imágenes: 3 el mismo; 2 el mismo con
     * su subtítulo («Gwent» y «GWENT: The Witcher Card Game»); 1 lleva todas las palabras y algo más («Minecraft Dungeons», que solo
     * sirve si no hay nada mejor); 0 otro juego. Con otro número, o si es un complemento, nunca es el mismo.
     */
    fun nota(titulo: String, escrito: String): Int {
        if (es(titulo, escrito)) return 3
        val a = palabras(titulo); val b = palabras(escrito)
        if (b.isEmpty() || b.joinToString("").length < 3 || numeros(titulo) != numeros(escrito)) return 0
        if (accesorio.containsMatchIn(titulo.lowercase(Locale.ROOT)) && !accesorio.containsMatchIn(escrito.lowercase(Locale.ROOT))) return 0
        val principal = titulo.split(':', '–', '—', '|').first().split(" - ").first()
        if (principal.length < titulo.length && es(principal, escrito)) return 2
        return if (a.take(b.size) == b) 1 else 0
    }

    /** De [titulos], el que mejor responde a [escrito]. Sin [flexible], solo el mismo juego. Entre iguales, el que la tienda puso primero. */
    fun <T> elegir(l: List<T>, escrito: String, flexible: Boolean, titulo: (T) -> String): T? =
        if (!flexible) l.firstOrNull { es(titulo(it), escrito) }
        else l.map { it to nota(titulo(it), escrito) }.filter { it.second > 0 }.maxByOrNull { it.second }?.first

    /** El nombre de una carpeta o de un archivo como se busca en una tienda: «EldenRing_v1.10 [x64]» → «Elden Ring». */
    fun paraBuscar(t: String): String {
        val s = t.replace(Regex("""\[[^\]]*]|\([^)]*\)|\{[^}]*\}"""), " ").replace(Regex("""[_™®©]"""), " ").replace(Regex("""(?<=\p{L})\.(?=\p{L})"""), " ")
            // el nombre de un archivo, todo junto: «EldenRing», «Hades2»
            .trim().let { if (' ' in it) it else it.replace(Regex("""(?<=\p{Ll})(?=[\p{Lu}\d])"""), " ") }
            .replace(Regex("""(?i)\b(?:v|ver|version|build)[\s.]*\d[\w.]*\b|\b\d+(?:\.\d+){1,}\w*\b"""), " ")
            .replace(Regex("""(?i)\b(?:x64|x86|win(?:32|64|dows)?|64\s?bits?|32\s?bits?|launcher|setup|installer|portable|shipping)\b"""), " ")
            .replace(Regex("""\s+"""), " ").trim(' ', '-', '.', '+')
        return s.ifBlank { t.trim() }
    }
}

/** Lectura de lo que contestan las tiendas (aparte, para probarla sin red). */
internal object LecturaArte {
    private const val CdnSteam = "https://shared.akamai.steamstatic.com/store_item_assets/"

    /** «assets» de Steam: la dirección de verdad de [clave] (los juegos nuevos llevan un código en la ruta que no se puede adivinar). */
    private fun deSteam(assets: JSONObject, vararg claves: String): String? {
        val formato = assets.optString("asset_url_format").takeIf { "\${FILENAME}" in it } ?: return null
        val archivo = claves.firstNotNullOfOrNull { k -> assets.optString(k).takeIf { it.isNotBlank() } } ?: return null
        return CdnSteam + formato.replace("\${FILENAME}", archivo)
    }

    /** La portada chica (300 × 450) de «assets»; si el juego no tiene, su imagen ancha de la tienda. */
    fun portadaSteam(assets: JSONObject?): String? = assets?.let { deSteam(it, "library_capsule", "hero_capsule", "header", "main_capsule") }
    fun fondoSteam(assets: JSONObject?): String? = assets?.let { deSteam(it, "library_hero", "main_capsule", "header") }

    fun capsulaSteam(assets: JSONObject?): String? = assets?.let { deSteam(it, "main_capsule", "header") }

    /** GetItems: el arte y las capturas de una app. */
    fun steam(json: JSONObject): ArteDeTienda? {
        val x = json.optJSONObject("response")?.optJSONArray("store_items")?.optJSONObject(0) ?: return null
        val a = x.optJSONObject("assets") ?: return null
        val portada = deSteam(a, "library_capsule_2x", "library_capsule")?.let { ImagenTienda(it, deSteam(a, "library_capsule") ?: it, 600, 900) }
        val otra = deSteam(a, "hero_capsule_2x", "hero_capsule")?.let { ImagenTienda(it, deSteam(a, "hero_capsule") ?: it, 748, 896) }
        val fondo = deSteam(a, "library_hero_2x", "library_hero")?.let { ImagenTienda(it, deSteam(a, "library_hero") ?: it, if (a.has("library_hero_2x")) 3840 else 1920, if (a.has("library_hero_2x")) 1240 else 620) }
        val capturas = x.optJSONObject("screenshots")?.optJSONArray("all_ages_screenshots").objetos().mapNotNull { it.optString("filename").takeIf { f -> f.startsWith("steam/") } }.map { f ->
            val sin = f.substringBefore('?')
            ImagenTienda(CdnSteam + sin.replace(Regex("""\.jpg$"""), ".1920x1080.jpg"), CdnSteam + sin.replace(Regex("""\.jpg$"""), ".600x338.jpg"), 1920, 1080)
        }
        return ArteDeTienda("Steam", x.optString("name"), listOfNotNull(portada, otra), listOfNotNull(fondo), emptyList(), capturas)
    }

    private fun https(u: String?): String? = u?.takeIf { it.isNotBlank() }?.let { if (it.startsWith("//")) "https:$it" else it.replace("http://", "https://") }?.takeIf { it.startsWith("https://") }

    /** Las imágenes de GOG aceptan un tamaño antes de la extensión («…_392.jpg»). */
    private fun gogChica(u: String, tamano: String): String = u.replace(Regex("""\.(jpg|png|webp)$"""), "_$tamano.jpg")

    /** catalog.gog.com: el que se llama igual. */
    fun gogCatalogo(json: JSONObject, nombre: String, flexible: Boolean = false): ArteDeTienda? {
        val p = MismoJuego.elegir(json.optJSONArray("products").objetos(), nombre, flexible) { it.optString("title") } ?: return null
        val portada = https(p.optString("coverVertical"))
        val capturas = p.optJSONArray("screenshots")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty().filter { "{formatter}" in it }
        return ArteDeTienda(
            "GOG", p.optString("title"),
            listOfNotNull(portada?.let { ImagenTienda(it, gogChica(it, "392"), 342, 482) }),
            listOfNotNull(https(p.optString("galaxyBackgroundImage"))?.let { ImagenTienda(it) }, https(p.optString("coverHorizontal"))?.let { ImagenTienda(it) }),
            listOfNotNull(https(p.optString("logo"))?.let { ImagenTienda(it) }),
            capturas.map { ImagenTienda(it.replace("{formatter}", "1600"), it.replace("{formatter}", "product_card_screenshot_748"), 1600, 900) },
        )
    }

    /** api.gog.com/v2/games/<id>: el juego exacto de tu biblioteca de GOG. */
    fun gogJuego(json: JSONObject): ArteDeTienda? {
        val l = json.optJSONObject("_links") ?: return null
        val dentro = json.optJSONObject("_embedded")
        fun enlace(k: String) = https(l.optJSONObject(k)?.optString("href"))
        val capturas = dentro?.optJSONArray("screenshots").objetos().mapNotNull { it.optJSONObject("_links")?.optJSONObject("self")?.optString("href") }.filter { "{formatter}" in it }
        return ArteDeTienda(
            "GOG", dentro?.optJSONObject("product")?.optString("title").orEmpty(),
            listOfNotNull(enlace("boxArtImage")?.let { ImagenTienda(it, gogChica(it, "392"), 342, 482) }),
            listOfNotNull(enlace("galaxyBackgroundImage")?.let { ImagenTienda(it) }, enlace("backgroundImage")?.let { ImagenTienda(it) }),
            listOfNotNull(enlace("logo")?.let { ImagenTienda(it) }),
            capturas.map { ImagenTienda(it.replace("{formatter}", "1600"), it.replace("{formatter}", "product_card_screenshot_748"), 1600, 900) },
        )
    }

    /** productmapping de Epic: el nombre de la página del juego por su espacio (el que trae el launcher) o por su nombre. */
    fun paginaEpic(mapa: JSONObject, nombre: String, espacio: String?): String? {
        espacio?.let { mapa.optString(it).takeIf { s -> s.isNotBlank() } }?.let { return it }
        val paginas = mapa.keySet().map { mapa.optString(it) }
        val buscado = DownloadSourceParser.normalize(nombre).replace(' ', '-')
        return paginas.firstOrNull { it == buscado } ?: paginas.firstOrNull { MismoJuego.es(it.replace('-', ' '), nombre, 0.92) }
    }

    private fun epicChica(u: String, ancho: Int, alto: Int) = if ("unrealengine.com" in u) "$u?h=$alto&quality=medium&resize=1&w=$ancho" else u
    private val medida = Regex("""(\d{3,4})x(\d{3,4})""")

    /** La página de un juego en la tienda de Epic. */
    fun epic(json: JSONObject): ArteDeTienda? {
        val data = json.optJSONArray("pages").objetos().firstNotNullOfOrNull { p -> p.optJSONObject("data")?.takeIf { it.has("hero") || it.has("about") } } ?: return null
        val hero = data.optJSONObject("hero")
        fun img(u: String?, w: Int, h: Int): ImagenTienda? = https(u)?.let { x ->
            // el tamaño va en el nombre del archivo
            val (a, b) = medida.findAll(x).lastOrNull()?.destructured?.let { (p, q) -> p.toInt() to q.toInt() } ?: (0 to 0)
            ImagenTienda(x, epicChica(x, w, h), a, b)
        }
        val portadas = listOfNotNull(img(hero?.optString("portraitBackgroundImageUrl"), 300, 400), img(data.optJSONObject("about")?.optJSONObject("image")?.optString("src"), 300, 400))
            // «about» a veces es apaisada
            .filter { it.ancho == 0 || it.alto > it.ancho }.distinctBy { it.url }
        val fondo = img(hero?.optString("backgroundImageUrl"), 640, 360)
        val fotos = data.optJSONObject("carousel")?.optJSONArray("items").objetos().mapNotNull { img(it.optJSONObject("image")?.optString("src"), 640, 360) } +
            data.optJSONObject("gallery")?.optJSONArray("galleryImages").objetos().mapNotNull { img(it.optString("src"), 640, 360) }
        return ArteDeTienda(
            "Epic", json.optString("productName").ifBlank { json.optString("_title") }, portadas, listOfNotNull(fondo),
            listOfNotNull(hero?.optJSONObject("logoImage")?.optString("src")?.let { u -> https(u)?.let { ImagenTienda(it) } }), fotos.distinctBy { it.url },
        )
    }

    /** autosuggest de la tienda de Microsoft (Xbox): el id del que se llama igual. */
    fun idXbox(json: JSONObject, nombre: String, flexible: Boolean = false): String? =
        MismoJuego.elegir(json.optJSONArray("Results").objetos().flatMap { it.optJSONArray("Products").objetos() }.filter { it.optString("Type").equals("Game", true) }, nombre, flexible) { it.optString("Title") }?.optString("ProductId")?.takeIf { it.isNotBlank() }

    /** El producto de la tienda de Microsoft. */
    fun xbox(json: JSONObject): ArteDeTienda? {
        val p = json.optJSONArray("Products")?.optJSONObject(0)?.optJSONArray("LocalizedProperties")?.optJSONObject(0) ?: return null
        val imagenes = p.optJSONArray("Images").objetos()
        fun de(vararg para: String, mini: Int) = para.flatMap { q -> imagenes.filter { it.optString("ImagePurpose") == q } }.mapNotNull { i ->
            https(i.optString("Uri"))?.let { u -> ImagenTienda("$u?w=${i.optInt("Width").coerceIn(600, 2560)}", "$u?w=$mini", i.optInt("Width"), i.optInt("Height")) }
        }.distinctBy { it.url }
        return ArteDeTienda("Xbox", p.optString("ProductTitle"), de("Poster", "BrandedKeyArt", mini = 300), de("SuperHeroArt", "TitledHeroArt", mini = 640), emptyList(), de("Screenshot", mini = 640))
    }

    private fun JSONArray?.objetos(): List<JSONObject> = this?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) } }.orEmpty()
}

/**
 * El arte de los juegos en las tiendas que lo dan sin clave: Steam, GOG, Epic y Xbox (la tienda de Microsoft). Cada función
 * bloquea (en IO), devuelve null si la tienda no tiene el juego y lanza IOException si no contestó.
 */
internal object ArteTiendas {
    private const val EsperaMs = 9_000

    private fun json(url: String): JSONObject = JSONObject(Http.getText(url, mapOf("Accept" to "application/json"), EsperaMs))

    fun steam(app: String): ArteDeTienda? = LecturaArte.steam(itemSteam(app, capturas = true))

    private fun itemSteam(app: String, capturas: Boolean): JSONObject {
        val pide = JSONObject().put("ids", JSONArray().put(JSONObject().put("appid", app.toLong())))
            .put("context", JSONObject().put("language", "spanish").put("country_code", "MX"))
            .put("data_request", JSONObject().put("include_assets", true).put("include_screenshots", capturas))
        return json("https://api.steampowered.com/IStoreBrowseService/GetItems/v1/?" + Http.query(mapOf("input_json" to pide.toString())))
    }

    /** [id]: el de tu biblioteca de GOG; sin él se busca por nombre. */
    fun gog(nombre: String, id: String? = null, flexible: Boolean = false): ArteDeTienda? {
        if (id != null && id.isNotEmpty() && id.all(Char::isDigit)) {
            val r = try { LecturaArte.gogJuego(json("https://api.gog.com/v2/games/$id?locale=en-US")) } catch (e: HttpException) { null }
            if (r != null) return r
        }
        return LecturaArte.gogCatalogo(
            json("https://catalog.gog.com/v1/catalog?" + Http.query(mapOf("limit" to "12", "query" to "like:$nombre", "order" to "desc:score", "productType" to "in:game,pack", "countryCode" to "MX", "locale" to "en-US", "currencyCode" to "USD"))),
            nombre, flexible,
        )
    }

    @Volatile private var paginasEpic: JSONObject? = null

    /** [espacio]: el «namespace» que trae el launcher de Epic para los juegos de tu biblioteca. */
    fun epic(nombre: String, espacio: String? = null): ArteDeTienda? {
        val mapa = paginasEpic ?: json("https://store-content.ak.epicgames.com/api/content/productmapping").also { paginasEpic = it }
        val pagina = LecturaArte.paginaEpic(mapa, nombre, espacio) ?: return null
        return try { LecturaArte.epic(json("https://store-content.ak.epicgames.com/api/en-US/content/products/${Http.encode(pagina)}")) } catch (e: HttpException) { if (e.status == 404) null else throw e }
    }

    fun xbox(nombre: String, flexible: Boolean = false): ArteDeTienda? {
        val id = LecturaArte.idXbox(json("https://displaycatalog.mp.microsoft.com/v7.0/productFamilies/autosuggest?" + Http.query(mapOf("market" to "US", "languages" to "en-US", "query" to nombre, "mediaType" to "games", "productFamilyNames" to "Games"))), nombre, flexible) ?: return null
        return LecturaArte.xbox(json("https://displaycatalog.mp.microsoft.com/v7.0/products?" + Http.query(mapOf("bigIds" to id, "market" to "US", "languages" to "en-US"))))
    }

    /** Una portada chica para un juego que no está en Steam: la primera tienda que lo tenga. null: ninguna. Lanza IOException si ninguna contestó. */
    fun portadaSinSteam(nombre: String): Pair<String, String?>? {
        var error: java.io.IOException? = null
        var contestaron = 0
        for (buscar in listOf<(String) -> ArteDeTienda?>({ gog(it) }, { xbox(it) }, { epic(it) })) {
            val a = try { buscar(nombre).also { contestaron++ } } catch (e: java.io.IOException) { error = e; null } catch (e: org.json.JSONException) { null }
            a?.portadas?.firstOrNull()?.let { return it.mini to a.fondos.firstOrNull()?.mini }
        }
        if (contestaron == 0) error?.let { throw it }
        return null
    }

    // ── La dirección de verdad de las imágenes de Steam que no están donde siempre

    private const val HostViejo = "shared.cloudflare.steamstatic.com"
    private val deSteam = Regex("""/steam/apps/(\d+)/(library_600x900|library_600x900_2x|library_hero|header)\.jpg""")
    private val arteSteam = ConcurrentHashMap<String, ArteDeTienda>()

    /** La dirección vieja de Steam ahora solo manda a otra: se pide directo la de hoy. */
    fun deHoy(url: String): String = url.replace(HostViejo, "shared.akamai.steamstatic.com")

    /**
     * [url] no existe: si es una portada o un fondo de Steam con la dirección de siempre, dónde está de verdad (los juegos nuevos
     * llevan un código en la ruta). null: no se sabe otra. Bloquea; sin red, lanza IOException.
     */
    fun otraDireccion(url: String): String? {
        val (app, archivo) = deSteam.find(url)?.destructured ?: return null
        val a = arteSteam[app] ?: LecturaArte.steam(itemSteam(app, capturas = false))?.also { arteSteam[app] = it } ?: return null
        val i = if (archivo.startsWith("library_600")) a.portadas.firstOrNull() else a.fondos.firstOrNull()
        return (if (archivo.endsWith("_2x")) i?.url else i?.mini)?.takeIf { it != url }
    }

    /** El espacio («namespace») de un juego de Epic, de la dirección con que se abre. */
    fun espacioEpic(g: Game): String? = g.launchUri?.substringAfter("launcher://apps/", "")?.substringBefore('?')
        ?.let { runCatching { java.net.URLDecoder.decode(it, Charsets.UTF_8) }.getOrNull() }?.split(':')?.takeIf { it.size == 3 }?.first()?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() }
}
