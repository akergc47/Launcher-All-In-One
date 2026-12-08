package com.aio.juegos.motor

import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

internal enum class FreeMusicSource(val label: String, val needsKey: Boolean) {
    INTERNET_ARCHIVE("Internet Archive", false),
    JAMENDO("Jamendo", true),
}

/** A track from a free / Creative Commons music library: it can be streamed and saved legally. */
internal data class FreeTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String?,
    val durationSec: Int,
    val streamUrl: String,
    val downloadUrl: String?,
    val imageUrl: String?,
    val license: String?,
    val source: FreeMusicSource,
) {
    val canDownload: Boolean get() = downloadUrl != null

    /** "Artista - Título.mp3", safe for Windows. */
    fun fileName(): String {
        val ext = (downloadUrl ?: streamUrl).substringBefore('?').substringAfterLast('.', "mp3").lowercase(Locale.ROOT)
            .takeIf { it.length in 2..4 } ?: "mp3"
        val base = "$artist - $title".replace(Regex("[\\\\/:*?\"<>|]"), " ").replace(Regex("\\s+"), " ").trim().take(120)
        return "$base.$ext"
    }
}

/** Searches the Internet Archive's free music collections and Jamendo (Creative Commons). */
internal object FreeMusicApi {
    private val pool = Executors.newFixedThreadPool(4) { r -> Thread(r, "aio-free-music").apply { isDaemon = true } }

    fun search(query: String, sources: Set<FreeMusicSource>, jamendoClientId: String): List<FreeTrack> {
        val tasks = buildList<Callable<List<FreeTrack>>> {
            if (FreeMusicSource.INTERNET_ARCHIVE in sources) add(Callable { runCatching { internetArchive(query) }.getOrDefault(emptyList()) })
            if (FreeMusicSource.JAMENDO in sources && jamendoClientId.isNotBlank()) {
                add(Callable { runCatching { jamendo(query, jamendoClientId) }.getOrDefault(emptyList()) })
            }
        }
        return pool.invokeAll(tasks, 45, TimeUnit.SECONDS).flatMap { future -> runCatching { future.get() }.getOrDefault(emptyList()) }
    }

    fun internetArchive(query: String, maxItems: Int = 8): List<FreeTrack> {
        val q = "($query) AND mediatype:(audio) AND (collection:(opensource_audio) OR collection:(netlabels) OR collection:(audio_music) OR collection:(freemusicarchive))"
        val url = "https://archive.org/advancedsearch.php?" + Http.query(
            mapOf("q" to q, "rows" to maxItems.toString(), "output" to "json", "sort[]" to "downloads desc"),
        ) + "&fl[]=identifier&fl[]=title&fl[]=creator&fl[]=licenseurl"
        val docs = Http.getJson(url).optJSONObject("response")?.optJSONArray("docs") ?: return emptyList()
        val items = (0 until docs.length()).mapNotNull { docs.optJSONObject(it) }
        val futures = items.map { doc ->
            pool.submit(Callable {
                runCatching {
                    val id = doc.optString("identifier")
                    val meta = Http.getJson("https://archive.org/metadata/${Http.encode(id)}")
                    val metadata = meta.optJSONObject("metadata")
                    val album = metadata?.optString("title")?.takeIf { it.isNotBlank() } ?: doc.optString("title")
                    val creator = metadata?.opt("creator")?.let { if (it is org.json.JSONArray) it.optString(0) else it.toString() }
                        ?.takeIf { it.isNotBlank() } ?: "Desconocido"
                    val license = metadata?.optString("licenseurl")?.takeIf { it.isNotBlank() } ?: doc.optString("licenseurl").takeIf { it.isNotBlank() }
                    val files = meta.optJSONArray("files") ?: return@runCatching emptyList<FreeTrack>()
                    (0 until files.length()).mapNotNull { files.optJSONObject(it) }
                        .filter { f ->
                            val format = f.optString("format")
                            format == "VBR MP3" || format == "MP3" || format == "128Kbps MP3" || format == "64Kbps MP3" || format == "Ogg Vorbis"
                        }
                        .distinctBy { it.optString("title").ifBlank { it.optString("name").substringBeforeLast('.') } }
                        .take(12)
                        .map { f ->
                            val name = f.optString("name")
                            val fileUrl = "https://archive.org/download/${Http.encode(id)}/" + name.split('/').joinToString("/") { Http.encode(it) }
                            FreeTrack(
                                id = "ia:$id/$name",
                                title = f.optString("title").ifBlank { name.substringAfterLast('/').substringBeforeLast('.') },
                                artist = f.optString("artist").ifBlank { f.optString("creator") }.ifBlank { creator },
                                album = album,
                                durationSec = f.optString("length").let { parseLength(it) },
                                streamUrl = fileUrl,
                                downloadUrl = fileUrl,
                                imageUrl = "https://archive.org/services/img/${Http.encode(id)}",
                                license = license,
                                source = FreeMusicSource.INTERNET_ARCHIVE,
                            )
                        }
                }.getOrDefault(emptyList())
            })
        }
        return futures.flatMap { runCatching { it.get(30, TimeUnit.SECONDS) }.getOrDefault(emptyList()) }
    }

    fun parseLength(text: String): Int {
        if (text.isBlank()) return 0
        if (text.contains(':')) {
            return text.split(':').fold(0) { acc, part -> acc * 60 + (part.toDoubleOrNull()?.toInt() ?: 0) }
        }
        return text.toDoubleOrNull()?.toInt() ?: 0
    }

    fun jamendo(query: String, clientId: String): List<FreeTrack> {
        val url = "https://api.jamendo.com/v3.0/tracks/?" + Http.query(
            mapOf(
                "client_id" to clientId,
                "format" to "json",
                "limit" to "40",
                "search" to query,
                "audioformat" to "mp32",
                "include" to "licenses",
            ),
        )
        val results = Http.getJson(url).optJSONArray("results") ?: return emptyList()
        return (0 until results.length()).mapNotNull { i ->
            val t = results.optJSONObject(i) ?: return@mapNotNull null
            val stream = t.optString("audio").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            FreeTrack(
                id = "jamendo:" + t.optString("id"),
                title = t.optString("name"),
                artist = t.optString("artist_name"),
                album = t.optString("album_name").takeIf { it.isNotBlank() },
                durationSec = t.optInt("duration"),
                streamUrl = stream,
                downloadUrl = t.optString("audiodownload").takeIf { it.isNotBlank() && t.optBoolean("audiodownload_allowed", true) },
                imageUrl = t.optString("album_image").ifBlank { t.optString("image") }.takeIf { it.isNotBlank() },
                license = t.optString("license_ccurl").takeIf { it.isNotBlank() },
                source = FreeMusicSource.JAMENDO,
            )
        }
    }

    /** Saves a track into [folder] (Artist - Title.ext) and returns the file. */
    fun download(track: FreeTrack, folder: Path, onProgress: (Float) -> Unit = {}): Path {
        val url = track.downloadUrl ?: throw IllegalStateException("Esta canción no permite descargas")
        Files.createDirectories(folder)
        var target = folder.resolve(track.fileName())
        var n = 2
        while (Files.exists(target)) {
            target = folder.resolve(track.fileName().substringBeforeLast('.') + " ($n)." + track.fileName().substringAfterLast('.'))
            n++
        }
        return Http.download(url, target, onProgress = onProgress)
    }
}
