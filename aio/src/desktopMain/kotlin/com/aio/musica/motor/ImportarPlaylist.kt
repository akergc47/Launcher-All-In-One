package com.aio.musica.motor

import com.aio.juegos.motor.Http
import com.aio.musica.CancionMusica
import com.aio.musica.PlaylistInternet
import com.aio.musica.normalizar
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.abs

/** Una canción de una lista de otro servicio o de un archivo (lo que hay que buscar en YouTube Music). */
data class PistaExterna(val titulo: String, val artista: String, val duracionSeg: Int = 0, val archivoLocal: File? = null) {
    val texto: String get() = if (artista.isBlank()) titulo else "$titulo — $artista"
}

/** Lo leído de un enlace o un archivo. Si es de YouTube Music, [canciones] ya viene lista y no hay que buscar. */
data class ListaExterna(val nombre: String, val servicio: String, val pistas: List<PistaExterna> = emptyList(), val canciones: List<CancionMusica> = emptyList())

/**
 * Leer playlists públicas de YouTube Music, Spotify, Apple Music y Deezer, y archivos .m3u/.m3u8/.csv, sin claves:
 * - YouTube Music / YouTube: con NewPipeExtractor (las canciones salen directo).
 * - Deezer: su API pública (api.deezer.com), sin clave.
 * - Spotify: la página «embed» de la playlist (trae nombre, artistas y duración; puede traer solo las primeras 100).
 * - Apple Music: los datos estructurados (JSON-LD) de la página pública.
 * Bloquea: se llama desde un hilo de fondo.
 */
object ImportarPlaylist {
    fun leer(enlaceOArchivo: String): ListaExterna {
        val t = enlaceOArchivo.trim()
        val archivo = File(t)
        if (archivo.isFile) return leerArchivo(archivo)
        val url = if (t.startsWith("http")) t else "https://$t"
        return when {
            "youtube.com" in url || "youtu.be" in url -> {
                val id = YouTubeMusica.idLista(url) ?: throw IllegalArgumentException("El enlace de YouTube no es de una playlist.")
                val l = YouTubeMusica.lista(id, 1000)
                ListaExterna(l.titulo, "YouTube Music", canciones = l.canciones)
            }
            "deezer" in url -> deezer(url)
            "spotify.com" in url -> spotify(url)
            "music.apple.com" in url -> apple(url)
            else -> throw IllegalArgumentException("Ese enlace no es de YouTube Music, Spotify, Apple Music ni Deezer.")
        }
    }

    private fun deezer(enlace: String): ListaExterna {
        // los enlaces cortos (link.deezer.com/…) llevan a la página con el id
        val url = if ("/playlist/" in enlace) enlace else Http.request(enlace).let { r -> r.header("Location") ?: enlace }
        val id = Regex("""/playlist/(\d+)""").find(url)?.groupValues?.get(1) ?: throw IllegalArgumentException("No es un enlace de playlist de Deezer.")
        val info = JSONObject(Http.getText("https://api.deezer.com/playlist/$id"))
        info.optJSONObject("error")?.let { throw IllegalStateException("Deezer: ${it.optString("message")}") }
        val pistas = mutableListOf<PistaExterna>()
        var siguiente: String? = "https://api.deezer.com/playlist/$id/tracks?limit=400"
        while (siguiente != null && pistas.size < 2000) {
            val p = JSONObject(Http.getText(siguiente))
            val datos = p.optJSONArray("data") ?: break
            for (i in 0 until datos.length()) {
                val o = datos.getJSONObject(i)
                pistas += PistaExterna(o.optString("title"), o.optJSONObject("artist")?.optString("name").orEmpty(), o.optInt("duration"))
            }
            siguiente = p.optString("next").ifEmpty { null }
        }
        return ListaExterna(info.optString("title", "Playlist de Deezer"), "Deezer", pistas)
    }

    private fun spotify(enlace: String): ListaExterna {
        val id = Regex("""playlist/([A-Za-z0-9]+)""").find(enlace)?.groupValues?.get(1) ?: throw IllegalArgumentException("No es un enlace de playlist de Spotify.")
        val html = Http.getText("https://open.spotify.com/embed/playlist/$id")
        val json = Regex("""<script id="__NEXT_DATA__" type="application/json">(.+?)</script>""", RegexOption.DOT_MATCHES_ALL).find(html)?.groupValues?.get(1)
            ?: throw IllegalStateException("No se pudo leer la playlist de Spotify (¿es pública?).")
        val entidad = JSONObject(json).optJSONObject("props")?.optJSONObject("pageProps")?.optJSONObject("state")?.optJSONObject("data")?.optJSONObject("entity")
            ?: throw IllegalStateException("No se pudo leer la playlist de Spotify.")
        val lista = entidad.optJSONArray("trackList") ?: JSONArray()
        val pistas = List(lista.length()) { i ->
            val o = lista.getJSONObject(i)
            PistaExterna(o.optString("title"), o.optString("subtitle").replace(" ", " "), (o.optLong("duration") / 1000).toInt())
        }
        return ListaExterna(entidad.optString("name", entidad.optString("title", "Playlist de Spotify")), "Spotify", pistas)
    }

    private fun apple(enlace: String): ListaExterna {
        val html = Http.getText(enlace)
        val bloques = Regex("""<script[^>]*type="application/ld\+json"[^>]*>(.+?)</script>""", RegexOption.DOT_MATCHES_ALL).findAll(html).map { it.groupValues[1] }
        for (b in bloques) {
            val o = runCatching { JSONObject(b) }.getOrNull() ?: continue
            val pistasJson = o.optJSONArray("track") ?: continue
            val pistas = List(pistasJson.length()) { i ->
                val p = pistasJson.getJSONObject(i)
                val artista = p.optJSONObject("byArtist")?.optString("name") ?: p.optJSONArray("byArtist")?.optJSONObject(0)?.optString("name") ?: ""
                PistaExterna(p.optString("name"), artista, duracionIso(p.optString("duration")))
            }
            return ListaExterna(o.optString("name", "Playlist de Apple Music"), "Apple Music", pistas)
        }
        throw IllegalStateException("No se pudo leer la playlist de Apple Music (¿es pública?).")
    }

    /** «PT3M8S» → 188. */
    internal fun duracionIso(s: String): Int {
        val m = Regex("""PT(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?""").find(s) ?: return 0
        return (m.groupValues[1].toIntOrNull() ?: 0) * 3600 + (m.groupValues[2].toIntOrNull() ?: 0) * 60 + (m.groupValues[3].toIntOrNull() ?: 0)
    }

    /** .m3u/.m3u8 («#EXTINF:188,Artista - Título» y rutas) o .csv (columnas de título y artista, como las de Exportify). */
    fun leerArchivo(f: File): ListaExterna {
        val texto = f.readText()
        return when (f.extension.lowercase()) {
            "m3u", "m3u8" -> ListaExterna(f.nameWithoutExtension, "Archivo .m3u", leerM3u(texto, f.parentFile))
            "csv" -> ListaExterna(f.nameWithoutExtension, "Archivo .csv", leerCsv(texto))
            else -> throw IllegalArgumentException("Solo se importan archivos .m3u, .m3u8 o .csv.")
        }
    }

    internal fun leerM3u(texto: String, carpeta: File?): List<PistaExterna> {
        val pistas = mutableListOf<PistaExterna>()
        var info: Pair<Int, String>? = null
        for (l in texto.lines().map { it.trim().removePrefix("﻿") }) {
            when {
                l.startsWith("#EXTINF:", true) -> {
                    val resto = l.substringAfter(':')
                    info = (resto.substringBefore(',').trim().toIntOrNull() ?: 0) to resto.substringAfter(',', "").trim()
                }
                l.isEmpty() || l.startsWith("#") -> Unit
                else -> {
                    val local = File(l).takeIf { it.isAbsolute } ?: carpeta?.let { File(it, l) }
                    val nombre = info?.second?.ifEmpty { null } ?: File(l).nameWithoutExtension
                    val (artista, titulo) = if (" - " in nombre) nombre.substringBefore(" - ").trim() to nombre.substringAfter(" - ").trim() else "" to nombre
                    pistas += PistaExterna(titulo, artista, info?.first?.coerceAtLeast(0) ?: 0, local?.takeIf { it.isFile })
                    info = null
                }
            }
        }
        return pistas
    }

    internal fun leerCsv(texto: String): List<PistaExterna> {
        val filas = texto.lines().filter { it.isNotBlank() }.map(::partirCsv)
        if (filas.isEmpty()) return emptyList()
        val cab = filas.first().map { normalizar(it) }
        fun col(vararg nombres: String) = cab.indexOfFirst { c -> nombres.any { c == it || c.startsWith(it) } }
        val iTitulo = col("track name", "title", "titulo", "cancion", "name", "song", "nombre")
        val iArtista = col("artist name", "artist", "artista", "artists")
        val iDur = col("duration ms", "track duration ms", "duration", "duracion")
        val datos = if (iTitulo >= 0) filas.drop(1) else filas
        val t = if (iTitulo >= 0) iTitulo else 0
        val a = if (iTitulo >= 0) iArtista else 1
        return datos.mapNotNull { f ->
            val titulo = f.getOrNull(t)?.trim().orEmpty()
            if (titulo.isEmpty()) return@mapNotNull null
            val d = f.getOrNull(iDur)?.trim()?.toDoubleOrNull()?.let { if (it > 10_000) (it / 1000).toInt() else it.toInt() } ?: 0
            PistaExterna(titulo, f.getOrNull(a)?.trim()?.replace(";", ", ").orEmpty(), d)
        }
    }

    /** Parte un renglón de CSV respetando las comillas. */
    internal fun partirCsv(l: String): List<String> {
        val r = mutableListOf<String>()
        val sb = StringBuilder()
        var comillas = false
        var i = 0
        val sep = if (l.count { it == ';' } > l.count { it == ',' }) ';' else ','
        while (i < l.length) {
            val c = l[i]
            when {
                c == '"' && comillas && i + 1 < l.length && l[i + 1] == '"' -> { sb.append('"'); i++ }
                c == '"' -> comillas = !comillas
                c == sep && !comillas -> { r += sb.toString(); sb.clear() }
                else -> sb.append(c)
            }
            i++
        }
        r += sb.toString()
        return r
    }

    /**
     * Busca [p] en YouTube Music. Devuelve la mejor y si es segura (mismo título y artista, duración a menos de 6 s);
     * si no es segura queda «por revisar».
     */
    fun emparejar(p: PistaExterna, buscar: (String) -> List<CancionMusica> = YouTubeMusica::buscarCanciones): Pair<CancionMusica?, Boolean> {
        val candidatos = runCatching { buscar(listOf(p.titulo, p.artista).filter { it.isNotBlank() }.joinToString(" ")) }.getOrDefault(emptyList()).take(8)
        if (candidatos.isEmpty()) return null to false
        val (mejor, puntos) = candidatos.map { it to puntaje(p, it) }.maxBy { it.second }
        return mejor to (puntos >= 5.0)
    }

    internal fun puntaje(p: PistaExterna, c: CancionMusica): Double {
        val t = normalizar(ClienteLrclib.limpiarTitulo(p.titulo))
        val ct = normalizar(ClienteLrclib.limpiarTitulo(c.titulo))
        var s = 0.0
        if (ct == t) s += 3 else if (ct.contains(t) || t.contains(ct)) s += 1.5
        val artistas = YouTubeMusica.separarArtistas(p.artista).map(::normalizar)
        val cArtistas = c.artistas.map { normalizar(it.nombre) }
        if (artistas.isEmpty()) s += 1
        else if (artistas.any { a -> cArtistas.any { it == a || it.contains(a) || a.contains(it) } }) s += 2.5
        if (p.duracionSeg > 0 && c.duracionSeg > 0) {
            val d = abs(p.duracionSeg - c.duracionSeg)
            s += if (d <= 3) 1.5 else if (d <= 6) 0.5 else if (d > 20) -2.0 else 0.0
        }
        return s
    }

    /** Playlists de Deezer con ese nombre (API pública, sin clave). */
    fun buscarDeezer(texto: String): List<PlaylistInternet> = runCatching {
        val o = JSONObject(Http.getText("https://api.deezer.com/search/playlist?" + Http.query(mapOf("q" to texto, "limit" to "6")), timeoutMs = 12_000))
        val a = o.optJSONArray("data") ?: return@runCatching emptyList()
        val q = normalizar(texto)
        List(a.length()) { i ->
            val p = a.getJSONObject(i)
            PlaylistInternet(
                p.optString("title"), "Deezer", p.optInt("nb_tracks").takeIf { it > 0 }, p.optString("link"),
                p.optString("picture_medium").ifEmpty { null }, normalizar(p.optString("title")) == q,
            )
        }
    }.getOrDefault(emptyList())
}
