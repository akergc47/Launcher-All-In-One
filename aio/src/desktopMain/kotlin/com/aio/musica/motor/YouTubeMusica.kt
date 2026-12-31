package com.aio.musica.motor

import com.aio.musica.ArtistaRef
import com.aio.musica.CalidadMusica
import com.aio.musica.CancionMusica
import com.aio.musica.OrigenCancion
import com.aio.musica.normalizar
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabInfo
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabs
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.net.ProxySelector
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

/**
 * Lo que NewPipeExtractor necesita para hablar con YouTube: peticiones HTTP con sus cabeceras (java.net.http, que
 * sí manda «Origin», a diferencia de HttpURLConnection). Usa el proxy del sistema si hay.
 */
internal class DescargadorNewPipe : Downloader() {
    private val cliente: HttpClient = HttpClient.newBuilder()
        .followRedirects(HttpClient.Redirect.NORMAL)
        .connectTimeout(Duration.ofSeconds(20))
        .proxy(ProxySelector.getDefault())
        .build()

    override fun execute(request: Request): Response {
        val b = HttpRequest.newBuilder(URI(request.url())).timeout(Duration.ofSeconds(30))
        var conAgente = false
        request.headers().forEach { (k, vs) ->
            if (k.equals("User-Agent", true)) conAgente = true
            // java.net.http no deja poner estas
            if (k.lowercase() in setOf("host", "connection", "content-length", "expect", "upgrade")) return@forEach
            vs.forEach { v -> b.header(k, v) }
        }
        if (!conAgente) b.header("User-Agent", AgenteNavegador)
        val datos = request.dataToSend()
        when (request.httpMethod()) {
            "GET" -> b.GET()
            "HEAD" -> b.method("HEAD", HttpRequest.BodyPublishers.noBody())
            else -> b.method(request.httpMethod(), if (datos != null) HttpRequest.BodyPublishers.ofByteArray(datos) else HttpRequest.BodyPublishers.noBody())
        }
        val r = cliente.send(b.build(), HttpResponse.BodyHandlers.ofString())
        if (r.statusCode() == 429) throw ReCaptchaException("YouTube pidió un captcha (demasiadas peticiones)", request.url())
        return Response(r.statusCode(), "", r.headers().map(), r.body(), r.uri().toString())
    }

    companion object {
        const val AgenteNavegador = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:128.0) Gecko/20100101 Firefox/128.0"
    }
}

/** El audio de una canción listo para oír o bajar: la dirección, las cabeceras que pide y lo que es. */
data class AudioResuelto(
    val url: String,
    val cabeceras: Map<String, String>,
    /** «webm» (Opus) o «m4a» (AAC). */
    val extension: String,
    val codec: String,
    /** kbit/s (promedio, como lo da NewPipe). */
    val bitrate: Int,
    /** Bytes del archivo (0 si no se sabe). */
    val tamano: Long,
    val itag: Int,
    /** La canción con lo que trae la página (duración, portada, género). */
    val cancion: CancionMusica,
)

/** Resultados de buscar en YouTube Music. */
data class ResultadosYt(
    val canciones: List<CancionMusica> = emptyList(),
    val albumes: List<ItemListaYt> = emptyList(),
    val artistas: List<ItemListaYt> = emptyList(),
    val playlists: List<ItemListaYt> = emptyList(),
)

/** Un álbum, una playlist o un artista de YouTube Music. */
data class ItemListaYt(
    val id: String, val titulo: String, val detalle: String, val portada: String?, val canciones: Long = -1, val url: String,
    /** «2019», si se sabe (la discografía de un artista). */
    val anio: String? = null,
    /** «Álbum», «Sencillo», «EP». */
    val tipo: String? = null,
)

/** Una lista de YouTube Music ya cargada. */
data class ListaYt(val id: String, val titulo: String, val autor: String, val autorId: String?, val portada: String?, val canciones: List<CancionMusica>, val url: String)

/** Un artista de YouTube Music. */
data class ArtistaYt(
    val id: String, val nombre: String, val portada: String?, val populares: List<CancionMusica>,
    /** Toda su discografía, de la más vieja a la más nueva. */
    val albumes: List<ItemListaYt>, val sencillos: List<ItemListaYt>,
    /** Discos de otros donde sale. */
    val apareceEn: List<ItemListaYt> = emptyList(),
    /** Canciones de otros donde participa. */
    val colaboraciones: List<CancionMusica> = emptyList(),
    /** Playlists donde sale («Featured on»). */
    val playlists: List<ItemListaYt> = emptyList(),
    /** «Los fans también escuchan». */
    val relacionados: List<ItemListaYt> = emptyList(),
    /** Ya se buscaron sus colaboraciones (van aparte: tardan más). */
    val completo: Boolean = false,
)

/**
 * YouTube Music con NewPipeExtractor: buscar (canciones, álbumes, artistas, playlists), cargar listas y artistas,
 * mixes, y resolver el audio de una canción. Todo bloquea: se llama desde un hilo de fondo.
 */
object YouTubeMusica {
    @Volatile private var listo = false
    private val servicio get() = ServiceList.YouTube

    /** Prepara NewPipe (en español de México). Se llama sola antes de cada operación. */
    @Synchronized
    fun preparar() {
        if (listo) return
        NewPipe.init(DescargadorNewPipe(), Localization("es", "MX"), ContentCountry("MX"))
        listo = true
    }

    /** «abc123» de «https://music.youtube.com/watch?v=abc123&list=…». */
    fun idVideo(url: String): String? =
        Regex("""[?&]v=([A-Za-z0-9_-]{6,})""").find(url)?.groupValues?.get(1)
            ?: Regex("""youtu\.be/([A-Za-z0-9_-]{6,})""").find(url)?.groupValues?.get(1)

    fun idLista(url: String): String? = Regex("""[?&]list=([A-Za-z0-9_-]+)""").find(url)?.groupValues?.get(1)

    fun idCanal(url: String?): String? = url?.let { Regex("""/channel/([A-Za-z0-9_-]+)""").find(it)?.groupValues?.get(1) }

    fun enlaceCancion(videoId: String) = "https://music.youtube.com/watch?v=$videoId"
    fun enlaceLista(id: String) = "https://music.youtube.com/playlist?list=$id"
    fun enlaceArtista(id: String) = "https://music.youtube.com/channel/$id"

    /** La imagen más grande de hasta [maximo] px de ancho (o la más grande si no se sabe el ancho). */
    internal fun mejorImagen(imagenes: List<Image>, maximo: Int = 800): String? {
        if (imagenes.isEmpty()) return null
        val conAncho = imagenes.filter { it.width > 0 }
        val elegida = conAncho.filter { it.width <= maximo }.maxByOrNull { it.width }
            ?: conAncho.minByOrNull { it.width }
            ?: imagenes.last()
        return elegida.url
    }

    /** «Los Satélites - Topic» → «Los Satélites». */
    internal fun limpiarAutor(s: String?): String = s.orEmpty().removeSuffix(" - Topic").trim()

    /** «Nova Ríos, Mar Azul & Delta» → los tres (para «Artistas que colaboran»). */
    fun separarArtistas(texto: String): List<String> =
        texto.split(Regex("""\s*(?:,|&| y | x | feat\.?| ft\.?| con )\s*""", RegexOption.IGNORE_CASE))
            .map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    internal fun cancionDe(i: StreamInfoItem, album: String? = null, albumId: String? = null, portadaLista: String? = null): CancionMusica? {
        val id = idVideo(i.url) ?: return null
        val autor = limpiarAutor(i.uploaderName)
        val canal = idCanal(i.uploaderUrl)
        val artistas = separarArtistas(autor).mapIndexed { n, a -> ArtistaRef(a, if (n == 0) canal else null) }
            .ifEmpty { listOf(ArtistaRef(autor.ifEmpty { "YouTube Music" }, canal)) }
        return CancionMusica(
            id = "yt:$id",
            titulo = i.name,
            artistas = artistas,
            album = album,
            albumId = albumId,
            duracionSeg = i.duration.coerceAtLeast(0).toInt(),
            portada = portadaLista ?: mejorImagen(i.thumbnails, 600),
            origen = OrigenCancion.YouTube,
        )
    }

    private fun itemLista(i: PlaylistInfoItem): ItemListaYt? {
        val id = idLista(i.url) ?: return null
        val autor = limpiarAutor(i.uploaderName)
        return ItemListaYt(id, i.name, autor, mejorImagen(i.thumbnails), i.streamCount, i.url)
    }

    private fun itemArtista(i: ChannelInfoItem): ItemListaYt? {
        val id = idCanal(i.url) ?: return null
        return ItemListaYt(id, limpiarAutor(i.name), "Artista", mejorImagen(i.thumbnails), -1, i.url)
    }

    private fun buscarCon(texto: String, filtro: String): List<InfoItem> {
        preparar()
        val qh = servicio.searchQHFactory.fromQuery(texto, listOf(filtro), "")
        return SearchInfo.getInfo(servicio, qh).relatedItems
    }

    /**
     * Canciones de YouTube Music. Donde YouTube Music no tiene su catálogo (según el país de la conexión, la búsqueda
     * de canciones sale vacía; pasa p. ej. desde servidores), se buscan sus videos musicales.
     */
    fun buscarCanciones(texto: String): List<CancionMusica> =
        buscarCon(texto, YoutubeSearchQueryHandlerFactory.MUSIC_SONGS).filterIsInstance<StreamInfoItem>().mapNotNull { cancionDe(it) }
            .ifEmpty { buscarVideos(texto) }

    fun buscarVideos(texto: String): List<CancionMusica> =
        buscarCon(texto, YoutubeSearchQueryHandlerFactory.MUSIC_VIDEOS).filterIsInstance<StreamInfoItem>().mapNotNull { cancionDe(it) }

    /** Un video de YouTube (no de YouTube Music) como sale al buscar. */
    data class VideoYt(val id: String, val titulo: String, val canal: String, val segundos: Long, val vistas: Long)

    /** Los primeros resultados de buscar [texto] en YouTube (los tráileres de Cine). */
    fun buscarEnYouTube(texto: String): List<VideoYt> =
        buscarCon(texto, YoutubeSearchQueryHandlerFactory.VIDEOS).filterIsInstance<StreamInfoItem>().mapNotNull { i -> idVideo(i.url)?.let { VideoYt(it, i.name.orEmpty(), i.uploaderName.orEmpty(), i.duration, i.viewCount) } }

    fun buscarAlbumes(texto: String): List<ItemListaYt> =
        buscarCon(texto, YoutubeSearchQueryHandlerFactory.MUSIC_ALBUMS).filterIsInstance<PlaylistInfoItem>().mapNotNull { itemLista(it) }

    fun buscarPlaylists(texto: String): List<ItemListaYt> =
        buscarCon(texto, YoutubeSearchQueryHandlerFactory.MUSIC_PLAYLISTS).filterIsInstance<PlaylistInfoItem>().mapNotNull { itemLista(it) }

    fun buscarArtistas(texto: String): List<ItemListaYt> =
        buscarCon(texto, YoutubeSearchQueryHandlerFactory.MUSIC_ARTISTS).filterIsInstance<ChannelInfoItem>().mapNotNull { itemArtista(it) }

    /** Una lista (álbum, playlist o mix) con hasta [maximo] canciones. */
    fun lista(id: String, maximo: Int = 500): ListaYt {
        // un álbum de YouTube Music por su página («MPREb_…»): se abre con su lista
        if (id.startsWith("MPREb_")) return lista(YtMusicaInterno.listaDeAlbum(id) ?: throw java.io.IOException("YouTube Music no dio la lista de este álbum."), maximo)
        preparar()
        val url = "https://www.youtube.com/playlist?list=$id"
        val info = PlaylistInfo.getInfo(servicio, url)
        val esAlbum = id.startsWith("OLAK5uy_")
        val portada = mejorImagen(info.thumbnails, 600)
        val items = info.relatedItems.toMutableList()
        var pagina = info.nextPage
        while (pagina != null && items.size < maximo) {
            val mas = runCatching { PlaylistInfo.getMoreItems(servicio, url, pagina) }.getOrNull() ?: break
            if (mas.items.isEmpty()) break
            items += mas.items
            pagina = if (mas.hasNextPage()) mas.nextPage else null
        }
        val titulo = info.name.removePrefix("Album - ").trim()
        val canciones = items.take(maximo).mapNotNull {
            cancionDe(it, album = if (esAlbum) titulo else null, albumId = if (esAlbum) id else null, portadaLista = if (esAlbum) portada else null)
        }.distinctBy { it.id }
        return ListaYt(id, titulo, limpiarAutor(info.uploaderName), idCanal(info.uploaderUrl), portada, canciones, enlaceLista(id))
    }

    /** El mix de YouTube Music a partir de una canción («RDAMVM<id>»): canciones parecidas. */
    fun mix(videoId: String, maximo: Int = 50): List<CancionMusica> =
        runCatching { lista("RDAMVM$videoId", maximo).canciones }.getOrNull()?.takeIf { it.isNotEmpty() }
            ?: runCatching { relacionadas(videoId) }.getOrDefault(emptyList())

    /** Las relacionadas de la página de la canción. */
    fun relacionadas(videoId: String): List<CancionMusica> {
        preparar()
        val info = StreamInfo.getInfo(servicio, "https://www.youtube.com/watch?v=$videoId")
        return info.relatedItems.filterIsInstance<StreamInfoItem>().mapNotNull { cancionDe(it) }
    }

    /**
     * Un artista como lo muestra YouTube Music: canciones populares, toda su discografía en orden de lanzamiento, playlists
     * donde sale y artistas relacionados. Si esa página no contesta, lo que da su canal de YouTube con NewPipe (menos cosas).
     * Las colaboraciones van aparte ([colaboraciones]).
     */
    fun artista(id: String): ArtistaYt {
        val p = runCatching { YtMusicaInterno.artista(id) }.getOrNull()
            ?.takeIf { it.albumes.isNotEmpty() || it.sencillos.isNotEmpty() || it.populares.isNotEmpty() }
            ?: return artistaDelCanal(id)
        val nombre = p.nombre.ifBlank { runCatching { artistaDelCanal(id).nombre }.getOrDefault("") }
        fun disco(e: YtMusicaInterno.Elemento, tipo: String, detalle: String = nombre): ItemListaYt? {
            val lista = e.lista ?: e.browseId ?: return null
            val url = if (e.lista != null) enlaceLista(e.lista) else "https://music.youtube.com/browse/${e.browseId}"
            return ItemListaYt(lista, e.titulo, detalle, e.portada, url = url, anio = e.anio, tipo = e.tipo ?: tipo)
        }
        // las más escuchadas primero: la lista de todas sus canciones (la página solo trae 5)
        val todasId = p.todasLasCanciones
        val deLista = if (todasId == null) emptyList() else runCatching { YtMusicaInterno.cancionesDeLista(todasId, Populares) }.getOrNull()
            ?.takeIf { it.isNotEmpty() } ?: runCatching { lista(todasId.removePrefix("VL"), Populares).canciones }.getOrDefault(emptyList())
        val populares = (deLista + p.populares).distinctBy { it.id }.take(Populares).takeIf { it.size >= 10 } ?: (p.populares + runCatching { buscarCanciones(nombre) }.getOrDefault(emptyList())
            .filter { c -> c.artistas.any { it.id == id } || c.artistas.firstOrNull()?.nombre.equals(nombre, true) }).distinctBy { it.id }.take(Populares)
        return ArtistaYt(
            id, nombre, p.portada, populares,
            albumes = enOrden(p.albumes.mapNotNull { disco(it, "Álbum") }),
            sencillos = enOrden(p.sencillos.mapNotNull { disco(it, "Sencillo") }),
            apareceEn = p.apareceEn.mapNotNull { e -> disco(e, "Álbum", e.subtitulo.map { it.trim() }.firstOrNull { it.isNotEmpty() && it != "•" && it != e.anio && it != e.tipo && it.lowercase() !in setOf("album", "single", "ep") }.orEmpty()) },
            playlists = p.playlists.mapNotNull { e ->
                val l = e.browseId?.removePrefix("VL")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                ItemListaYt(l, e.titulo, "Playlist", e.portada, url = enlaceLista(l))
            },
            relacionados = p.relacionados.mapNotNull { e -> e.browseId?.takeIf { it.startsWith("UC") }?.let { ItemListaYt(it, e.titulo, "Artista", e.portada, url = enlaceArtista(it)) } },
        )
    }

    /** Cuántas «Canciones principales» se muestran. */
    const val Populares = 25

    /** De la más vieja a la más nueva (YouTube Music las da al revés); las que no dicen año, al final. */
    internal fun enOrden(l: List<ItemListaYt>): List<ItemListaYt> =
        l.reversed().sortedBy { it.anio?.toIntOrNull() ?: Int.MAX_VALUE }

    /**
     * Las canciones de otros donde participa el artista [a] y los discos donde salen (lo de «Aparece en» más esos discos,
     * sin los suyos).
     */
    fun colaboraciones(a: ArtistaYt): ArtistaYt {
        val cs = runCatching { YtMusicaInterno.colaboraciones(a.id, a.nombre) }.getOrDefault(emptyList())
        val suyos = (a.albumes + a.sencillos).map { normalizar(it.titulo) }.toSet()
        val discos = cs.mapNotNull { c ->
            val id = c.albumId ?: return@mapNotNull null
            if (normalizar(c.album.orEmpty()) in suyos) return@mapNotNull null
            ItemListaYt(id, c.album ?: c.titulo, c.artistas.firstOrNull()?.nombre.orEmpty(), c.portada, url = "https://music.youtube.com/browse/$id", tipo = "Álbum")
        }
        val apareceEn = (a.apareceEn + discos).distinctBy { normalizar(it.titulo) + "|" + normalizar(it.detalle) }
        return a.copy(colaboraciones = cs, apareceEn = apareceEn, completo = true)
    }

    /** Un artista con lo que da su canal de YouTube (NewPipe): populares (buscadas con su nombre y de su canal), álbumes y sencillos. */
    private fun artistaDelCanal(id: String): ArtistaYt {
        preparar()
        val info = ChannelInfo.getInfo(servicio, "https://www.youtube.com/channel/$id")
        val nombre = limpiarAutor(info.name)
        fun pestana(nombre: String): List<InfoItem> = info.tabs.firstOrNull { t -> t.contentFilters.any { it == nombre } }
            ?.let { t -> runCatching { ChannelTabInfo.getInfo(servicio, t).relatedItems }.getOrNull() }.orEmpty()
        val albumes = pestana(ChannelTabs.ALBUMS).filterIsInstance<PlaylistInfoItem>().mapNotNull { itemLista(it) }
        val populares = runCatching { buscarCanciones(nombre) }.getOrDefault(emptyList())
            .filter { c -> c.artistas.any { it.id == id } || c.artistas.firstOrNull()?.nombre.equals(nombre, true) }
            .take(10)
        val sencillos = albumes.filter { it.canciones in 1..3 }
        return ArtistaYt(id, nombre, mejorImagen(info.avatars, 600), populares, albumes.filter { it !in sencillos }, sencillos)
    }

    /**
     * El audio de [videoId] en [calidad], sin recomprimir: Ahorro = Opus ~70 kbps (itag 250, o 249), Alta = Opus ~130
     * kbps (itag 251), Máxima = el de más bitrate que haya (Opus o AAC). Solo audio que se baja de una pieza (HTTP).
     */
    fun resolverAudio(videoId: String, calidad: CalidadMusica): AudioResuelto {
        preparar()
        val info = StreamInfo.getInfo(servicio, "https://www.youtube.com/watch?v=$videoId")
        val audios = info.audioStreams.filter { it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.isUrl }
            // el audio original (no doblado)
            .let { l -> l.filter { it.audioTrackType == null || it.audioTrackType?.name == "ORIGINAL" }.ifEmpty { l } }
        if (audios.isEmpty()) throw IllegalStateException("YouTube no dio audio para esta canción.")
        val elegido = elegirAudio(audios, calidad)
        val autor = limpiarAutor(info.uploaderName)
        val cancion = CancionMusica(
            id = "yt:$videoId", titulo = info.name,
            artistas = separarArtistas(autor).mapIndexed { n, a -> ArtistaRef(a, if (n == 0) idCanal(info.uploaderUrl) else null) },
            duracionSeg = info.duration.toInt(), portada = mejorImagen(info.thumbnails, 600),
            genero = info.tags.firstOrNull(),
        )
        val ext = when {
            elegido.format?.suffix == "m4a" || elegido.codec?.startsWith("mp4a") == true -> "m4a"
            else -> "webm"
        }
        return AudioResuelto(
            url = elegido.content, cabeceras = cabecerasPara(elegido.content), extension = ext, codec = elegido.codec ?: ext,
            bitrate = elegido.averageBitrate.takeIf { it > 0 } ?: elegido.bitrate, tamano = elegido.itagItem?.contentLength ?: 0L,
            itag = elegido.itag, cancion = cancion,
        )
    }

    /** Las cabeceras que pide la dirección del audio (el cliente que la pidió: visionOS o web). */
    fun cabecerasPara(url: String): Map<String, String> = buildMap {
        if (YoutubeParsingHelper.isVisionOsStreamingUrl(url)) put("User-Agent", YoutubeParsingHelper.getVisionOsUserAgent(Localization("es", "MX")))
        else {
            put("User-Agent", DescargadorNewPipe.AgenteNavegador)
            if (YoutubeParsingHelper.isWebStreamingUrl(url)) {
                put("Origin", "https://www.youtube.com")
                put("Referer", "https://www.youtube.com/")
            }
        }
    }

    internal fun elegirAudio(audios: List<AudioStream>, calidad: CalidadMusica): AudioStream {
        fun br(a: AudioStream) = a.averageBitrate.takeIf { it > 0 } ?: a.bitrate
        val opus = audios.filter { (it.codec ?: "").contains("opus", true) || it.format?.suffix in setOf("webm", "opus", "webma") }
        return when (calidad) {
            CalidadMusica.Ahorro -> audios.firstOrNull { it.itag == 250 } ?: audios.firstOrNull { it.itag == 249 }
                ?: opus.minByOrNull { br(it) } ?: audios.minBy { br(it) }
            CalidadMusica.Alta -> audios.firstOrNull { it.itag == 251 } ?: opus.maxByOrNull { br(it) }
                ?: audios.firstOrNull { it.itag == 140 } ?: audios.maxBy { br(it) }
            CalidadMusica.Maxima -> audios.maxBy { br(it) }
        }
    }
}
