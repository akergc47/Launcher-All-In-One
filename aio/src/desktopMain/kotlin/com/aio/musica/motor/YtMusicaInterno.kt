package com.aio.musica.motor

import com.aio.musica.ArtistaRef
import com.aio.musica.CancionMusica
import com.aio.musica.OrigenCancion
import com.aio.musica.normalizar
import org.json.JSONArray
import org.json.JSONObject
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * La página de un artista como la arma YouTube Music (la API interna de music.youtube.com, con las cabeceras y la versión
 * de cliente que ya saca NewPipeExtractor). NewPipe solo ve el canal de YouTube: no trae la discografía completa con su
 * año, ni «Los fans también escuchan», ni las playlists donde sale. Se pide en inglés para leer los títulos de cada
 * sección sin adivinar; lo que se muestra se pone en español aquí. Todo bloquea: se llama desde un hilo de fondo.
 */
internal object YtMusicaInterno {
    private const val Base = "https://music.youtube.com/youtubei/v1/"
    /** El filtro «Canciones» de la búsqueda (el mismo que usa NewPipe). */
    private const val FiltroCanciones = "Eg-KAQwIARAAGAAgACgAMABqChAEEAUQAxAKEAk%3D"
    private const val PaginasMax = 5

    /** «MPREb_…» → «OLAK5uy_…» (la lista que abre el álbum). */
    private val listasDeAlbum = ConcurrentHashMap<String, String>()

    /** Un álbum, sencillo, playlist o artista como sale en las secciones de la página. */
    data class Elemento(val titulo: String, val browseId: String?, val tipoPagina: String, val subtitulo: List<String>, val portada: String?, val lista: String?) {
        /** «2019» si lo trae. */
        val anio: String? get() = subtitulo.map { it.trim() }.firstOrNull { it.matches(Regex("""\d{4}""")) }
        /** «Álbum», «Sencillo», «EP» (lo que diga antes del año). */
        val tipo: String? get() = subtitulo.map { it.trim() }.firstOrNull { it.isNotEmpty() && it != "•" && !it.matches(Regex("""\d{4}""")) }?.let { traducirTipo(it) }
    }

    private fun traducirTipo(t: String) = when (t.lowercase()) {
        "album" -> "Álbum"
        "single" -> "Sencillo"
        "ep" -> "EP"
        "playlist" -> "Playlist"
        "artist" -> "Artista"
        else -> t
    }

    // ───────────── Pedir ─────────────

    private fun pedir(endpoint: String, cuerpo: JSONObject, consulta: String = ""): JSONObject {
        YouTubeMusica.preparar()
        val version = YoutubeParsingHelper.getYoutubeMusicClientVersion()
        cuerpo.put(
            "context", JSONObject()
                .put("client", JSONObject().put("clientName", "WEB_REMIX").put("clientVersion", version).put("hl", "en").put("gl", "MX").put("platform", "DESKTOP").put("utcOffsetMinutes", 0))
                .put("request", JSONObject().put("internalExperimentFlags", JSONArray()).put("useSsl", true))
                .put("user", JSONObject().put("lockedSafetyMode", false)),
        )
        val r = NewPipe.getDownloader().postWithContentTypeJson(
            "$Base$endpoint?prettyPrint=false$consulta", YoutubeParsingHelper.getYoutubeMusicHeaders(), cuerpo.toString().toByteArray(Charsets.UTF_8),
        )
        if (r.responseCode() !in 200..299) throw IOException("YouTube Music respondió ${r.responseCode()}")
        return JSONObject(r.responseBody())
    }

    private fun explorar(browseId: String, params: String? = null): JSONObject =
        pedir("browse", JSONObject().put("browseId", browseId).apply { if (!params.isNullOrBlank()) put("params", params) })

    private fun continuar(endpoint: String, token: String): JSONObject {
        val t = java.net.URLEncoder.encode(token, Charsets.UTF_8)
        return pedir(endpoint, JSONObject(), "&ctoken=$t&continuation=$t&type=next")
    }

    // ───────────── Leer el JSON ─────────────

    /** Todos los objetos guardados bajo [clave] en cualquier lugar de [nodo] (sin entrar en ellos). */
    internal fun recolectar(nodo: Any?, clave: String, salida: MutableList<JSONObject> = mutableListOf()): MutableList<JSONObject> {
        when (nodo) {
            is JSONObject -> for (k in nodo.keys()) {
                val v = nodo.opt(k)
                if (k == clave && v is JSONObject) salida += v else recolectar(v, clave, salida)
            }
            is JSONArray -> for (i in 0 until nodo.length()) recolectar(nodo.opt(i), clave, salida)
        }
        return salida
    }

    /** La primera cadena de [nodo] (bajo la llave [clave], si se da) que cumpla [prueba]. */
    internal fun primeraCadena(nodo: Any?, clave: String? = null, prueba: (String) -> Boolean): String? {
        when (nodo) {
            is JSONObject -> for (k in nodo.keys()) {
                val v = nodo.opt(k)
                if (v is String) { if ((clave == null || k == clave) && prueba(v)) return v }
                else primeraCadena(v, clave, prueba)?.let { return it }
            }
            is JSONArray -> for (i in 0 until nodo.length()) primeraCadena(nodo.opt(i), clave, prueba)?.let { return it }
        }
        return null
    }

    private fun corridas(o: JSONObject?): List<JSONObject> {
        val r = o?.optJSONArray("runs") ?: return emptyList()
        return List(r.length()) { r.optJSONObject(it) }.filterNotNull()
    }

    internal fun texto(o: JSONObject?): String = o?.optString("simpleText")?.takeIf { it.isNotEmpty() } ?: corridas(o).joinToString("") { it.optString("text") }

    private fun browse(o: JSONObject?): JSONObject? = o?.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")

    private fun tipoPagina(be: JSONObject?): String = be?.optJSONObject("browseEndpointContextSupportedConfigs")
        ?.optJSONObject("browseEndpointContextMusicConfig")?.optString("pageType").orEmpty()

    /** La imagen más grande de hasta [maximo] px de ancho de las que haya en [nodo]. */
    internal fun imagen(nodo: Any?, maximo: Int = 800): String? {
        val lista = mutableListOf<JSONArray>()
        fun buscar(n: Any?) {
            if (lista.isNotEmpty()) return
            when (n) {
                is JSONObject -> for (k in n.keys()) { val v = n.opt(k); if (k == "thumbnails" && v is JSONArray) { lista += v; return } else buscar(v) }
                is JSONArray -> for (i in 0 until n.length()) buscar(n.opt(i))
            }
        }
        buscar(nodo)
        val l = lista.firstOrNull() ?: return null
        val todas = List(l.length()) { l.optJSONObject(it) }.filterNotNull().filter { it.optString("url").isNotBlank() }
        if (todas.isEmpty()) return null
        val elegida = todas.filter { it.optInt("width") in 1..maximo }.maxByOrNull { it.optInt("width") }
            ?: todas.filter { it.optInt("width") > 0 }.minByOrNull { it.optInt("width") } ?: todas.last()
        val u = elegida.optString("url")
        return if (u.startsWith("//")) "https:$u" else u
    }

    internal fun elemento(o: JSONObject): Elemento? {
        val titulo = texto(o.optJSONObject("title")).trim()
        if (titulo.isEmpty()) return null
        val be = browse(o) ?: corridas(o.optJSONObject("title")).firstNotNullOfOrNull { browse(it) }
        val id = be?.optString("browseId")?.takeIf { it.isNotBlank() }
        val subtitulo = corridas(o.optJSONObject("subtitle")).map { it.optString("text") }
        val lista = primeraCadena(o, "playlistId") { it.startsWith("OLAK5uy_") }
        return Elemento(titulo, id, tipoPagina(be), subtitulo, imagen(o.optJSONObject("thumbnailRenderer") ?: o), lista)
    }

    private val separador = Regex("""^\s*(,|&|and|y|x|•)?\s*$""", RegexOption.IGNORE_CASE)
    private val duracion = Regex("""^\d{1,2}:\d{2}(:\d{2})?$""")
    private val etiquetas = setOf("song", "video", "episode", "canción", "cancion")

    /** Una canción de una fila de YouTube Music (canciones populares, resultados de buscar). */
    internal fun cancionDeFila(o: JSONObject): CancionMusica? {
        val video = o.optJSONObject("playlistItemData")?.optString("videoId")?.takeIf { it.isNotBlank() }
            ?: primeraCadena(o, "videoId") { it.length >= 6 } ?: return null
        val columnas = o.optJSONArray("flexColumns")?.let { a -> List(a.length()) { a.optJSONObject(it)?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")?.optJSONObject("text") } }.orEmpty()
        val titulo = texto(columnas.firstOrNull()).trim().ifEmpty { return null }
        val resto = columnas.drop(1).flatMap { corridas(it) }
        // los artistas: lo que hay en la segunda columna antes del primer «•» (después de «Song», si lo trae)
        val tramos = mutableListOf(mutableListOf<JSONObject>())
        for (r in corridas(columnas.getOrNull(1))) if (r.optString("text").trim() == "•") tramos += mutableListOf<JSONObject>() else tramos.last() += r
        val delArtista = tramos.filter { it.isNotEmpty() }
            .dropWhile { t -> t.size == 1 && browse(t[0]) == null && t[0].optString("text").trim().lowercase() in etiquetas }.firstOrNull().orEmpty()
        val artistas = delArtista.filter { !separador.matches(it.optString("text")) }.flatMap { r ->
            val be = browse(r)
            val idArtista = be?.optString("browseId")?.takeIf { it.startsWith("UC") }
            if (idArtista != null || tipoPagina(be).contains("ARTIST")) listOf(ArtistaRef(r.optString("text").trim(), idArtista))
            else if (be != null) emptyList() // es el álbum, no un artista
            else YouTubeMusica.separarArtistas(r.optString("text")).map { ArtistaRef(it) }
        }.filter { it.nombre.isNotBlank() && !duracion.matches(it.nombre) }
        val album = resto.firstOrNull { tipoPagina(browse(it)) == "MUSIC_PAGE_TYPE_ALBUM" }
        val dur = (resto + (o.optJSONArray("fixedColumns")?.let { a -> List(a.length()) { a.optJSONObject(it) }.filterNotNull().flatMap { f -> corridas(f.optJSONObject("musicResponsiveListItemFixedColumnRenderer")?.optJSONObject("text")) } }.orEmpty()))
            .map { it.optString("text").trim() }.firstOrNull { duracion.matches(it) }
        return CancionMusica(
            id = "yt:$video", titulo = titulo,
            artistas = artistas.ifEmpty { listOf(ArtistaRef("YouTube Music")) },
            album = album?.optString("text")?.trim(),
            albumId = album?.let { browse(it)?.optString("browseId") }?.takeIf { it.isNotBlank() },
            duracionSeg = dur?.let { segundos(it) } ?: 0,
            portada = imagen(o.optJSONObject("thumbnail"), 600),
            origen = OrigenCancion.YouTube,
        )
    }

    private fun segundos(t: String): Int = t.split(':').fold(0) { a, p -> a * 60 + (p.toIntOrNull() ?: 0) }

    private fun token(nodo: Any?): String? =
        recolectar(nodo, "nextContinuationData").firstNotNullOfOrNull { it.optString("continuation").takeIf { s -> s.isNotBlank() } }
            ?: recolectar(nodo, "continuationCommand").firstNotNullOfOrNull { it.optString("token").takeIf { s -> s.isNotBlank() } }

    // ───────────── El artista ─────────────

    data class PaginaArtista(
        val nombre: String,
        val portada: String?,
        val populares: List<CancionMusica>,
        val albumes: List<Elemento>,
        val sencillos: List<Elemento>,
        val apareceEn: List<Elemento>,
        val playlists: List<Elemento>,
        val relacionados: List<Elemento>,
        /** La lista con todas sus canciones, de la más escuchada a la menos («VL…»); la página solo trae 5. */
        val todasLasCanciones: String? = null,
    )

    fun artista(id: String): PaginaArtista {
        val r = explorar(id)
        val cabecera = listOf("musicImmersiveHeaderRenderer", "musicVisualHeaderRenderer", "musicHeaderRenderer")
            .firstNotNullOfOrNull { recolectar(r.optJSONObject("header") ?: r, it).firstOrNull() }
        val nombre = texto(cabecera?.optJSONObject("title")).trim()
        val portada = imagen(cabecera?.optJSONObject("thumbnail") ?: cabecera?.optJSONObject("foregroundThumbnail"), 1600)
        val contenido = r.optJSONObject("contents") ?: r
        val estante = recolectar(contenido, "musicShelfRenderer").firstOrNull()
        val populares = estante?.let { s -> recolectar(s, "musicResponsiveListItemRenderer").mapNotNull { cancionDeFila(it) } }.orEmpty()
        val todas = (corridas(estante?.optJSONObject("title")).firstNotNullOfOrNull { browse(it) } ?: estante?.optJSONObject("bottomEndpoint")?.optJSONObject("browseEndpoint"))
            ?.optString("browseId")?.takeIf { it.isNotBlank() }
        val albumes = mutableListOf<Elemento>(); val sencillos = mutableListOf<Elemento>(); val apareceEn = mutableListOf<Elemento>()
        val playlists = mutableListOf<Elemento>(); val relacionados = mutableListOf<Elemento>()
        for (c in recolectar(contenido, "musicCarouselShelfRenderer")) {
            val h = c.optJSONObject("header")?.optJSONObject("musicCarouselShelfBasicHeaderRenderer")
            val titulo = texto(h?.optJSONObject("title")).lowercase()
            val items = recolectar(c.optJSONArray("contents"), "musicTwoRowItemRenderer").mapNotNull { elemento(it) }
            if (items.isEmpty()) continue
            val mas = h?.optJSONObject("moreContentButton")?.optJSONObject("buttonRenderer")?.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")
            fun completos(): List<Elemento> {
                val m = mas ?: return items
                val b = m.optString("browseId").takeIf { it.isNotBlank() } ?: return items
                return runCatching { rejilla(b, m.optString("params")) }.getOrNull()?.takeIf { it.size >= items.size } ?: items
            }
            val tipo = items.first().tipoPagina
            when {
                "appears on" in titulo -> apareceEn += items
                "featured on" in titulo || "playlist" in titulo -> playlists += items.filter { it.tipoPagina.contains("PLAYLIST") }
                "fans might also like" in titulo || "similar" in titulo || "related" in titulo || tipo.contains("ARTIST") -> relacionados += items.filter { it.tipoPagina.contains("ARTIST") }
                "single" in titulo || titulo == "eps" -> sencillos += completos()
                "album" in titulo -> albumes += completos()
                tipo == "MUSIC_PAGE_TYPE_ALBUM" -> if (albumes.isEmpty() && titulo.isBlank()) albumes += completos() else apareceEn += items
                else -> Unit // videos, presentaciones en vivo
            }
        }
        return PaginaArtista(nombre, portada, populares, albumes.distinctBy { it.browseId ?: it.titulo }, sencillos.distinctBy { it.browseId ?: it.titulo },
            apareceEn.distinctBy { it.browseId ?: it.titulo }, playlists.distinctBy { it.browseId ?: it.titulo }, relacionados.distinctBy { it.browseId ?: it.titulo }, todas)
    }

    /** Todo lo de «Mostrar todo» de una sección (la discografía entera), con sus páginas siguientes. */
    private fun rejilla(browseId: String, params: String?): List<Elemento> {
        var r = explorar(browseId, params)
        val todos = recolectar(r.optJSONObject("contents") ?: r, "musicTwoRowItemRenderer").mapNotNull { elemento(it) }.toMutableList()
        var n = 1
        while (n < PaginasMax) {
            val t = token(r.optJSONObject("contents") ?: r.optJSONObject("continuationContents") ?: r.optJSONArray("onResponseReceivedActions")) ?: break
            r = runCatching { continuar("browse", t) }.getOrNull() ?: break
            val mas = recolectar(r, "musicTwoRowItemRenderer").mapNotNull { elemento(it) }
            if (mas.isEmpty()) break
            todos += mas
            n++
        }
        return todos
    }

    /** Las primeras [maximo] canciones de una lista de YouTube Music por su página («VL…»), en su orden. */
    fun cancionesDeLista(browseId: String, maximo: Int): List<CancionMusica> {
        val id = if (browseId.startsWith("VL")) browseId else "VL$browseId"
        var r = explorar(id)
        val todas = recolectar(r.optJSONObject("contents") ?: r, "musicResponsiveListItemRenderer").mapNotNull { cancionDeFila(it) }.toMutableList()
        var n = 1
        while (todas.size < maximo && n < 3) {
            val t = token(r.optJSONObject("contents") ?: r.optJSONObject("continuationContents") ?: r.optJSONArray("onResponseReceivedActions")) ?: break
            r = runCatching { continuar("browse", t) }.getOrNull() ?: break
            val mas = recolectar(r, "musicResponsiveListItemRenderer").mapNotNull { cancionDeFila(it) }
            if (mas.isEmpty()) break
            todas += mas
            n++
        }
        return todas.distinctBy { it.id }.take(maximo)
    }

    /** Canciones de buscar [texto] en YouTube Music (solo «Canciones»), con hasta [paginas] páginas. */
    fun buscarCanciones(texto: String, paginas: Int = 2): List<CancionMusica> {
        var r = pedir("search", JSONObject().put("query", texto).put("params", FiltroCanciones))
        val todas = recolectar(r.optJSONObject("contents") ?: r, "musicResponsiveListItemRenderer").mapNotNull { cancionDeFila(it) }.toMutableList()
        var n = 1
        while (n < paginas) {
            val t = token(r.optJSONObject("contents") ?: r.optJSONObject("continuationContents")) ?: break
            r = runCatching { continuar("search", t) }.getOrNull() ?: break
            val mas = recolectar(r, "musicResponsiveListItemRenderer").mapNotNull { cancionDeFila(it) }
            if (mas.isEmpty()) break
            todas += mas
            n++
        }
        return todas.distinctBy { it.id }
    }

    /**
     * Canciones de otros donde sale el artista ([id], [nombre]): las de la búsqueda con su nombre en las que es invitado
     * (no el primero de los artistas) o que lo nombran en el título («feat.», «con»).
     */
    fun colaboraciones(id: String, nombre: String, maximo: Int = 40): List<CancionMusica> {
        val n = normalizar(nombre)
        if (n.isBlank()) return emptyList()
        fun esEl(a: ArtistaRef) = a.id == id || normalizar(a.nombre) == n
        val invitado = Regex("""\b(feat|ft|featuring|con|with|x)\b""")
        fun participa(c: CancionMusica): Boolean {
            val primero = c.artistas.firstOrNull() ?: return false
            if (esEl(primero)) return false
            if (c.artistas.drop(1).any(::esEl)) return true
            val t = " ${normalizar(c.titulo)} "
            return invitado.containsMatchIn(t) && " $n " in t
        }
        val halladas = LinkedHashMap<String, CancionMusica>()
        for (q in listOf(nombre, "$nombre feat")) {
            val l = runCatching { buscarCanciones(q, 2) }.getOrDefault(emptyList())
            l.filter(::participa).forEach { halladas.putIfAbsent(it.id, it) }
            if (halladas.size >= maximo) break
        }
        return halladas.values.take(maximo)
    }

    /** La lista («OLAK5uy_…») de un álbum de YouTube Music («MPREb_…»); null si no se halla. */
    fun listaDeAlbum(browseId: String): String? {
        listasDeAlbum[browseId]?.let { return it }
        val r = explorar(browseId)
        val l = primeraCadena(r, "playlistId") { it.startsWith("OLAK5uy_") }
            ?: primeraCadena(r) { it.contains("list=OLAK5uy_") }?.let { YouTubeMusica.idLista(it) }
        if (l != null) listasDeAlbum[browseId] = l
        return l
    }
}
