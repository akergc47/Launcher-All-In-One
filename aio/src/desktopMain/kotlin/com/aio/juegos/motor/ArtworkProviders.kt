package com.aio.juegos.motor

import com.aio.juegos.motor.tiendas.SteamLibrary
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale

/** A picture (or animation / video) offered in the artwork browser. */
internal data class ArtworkCandidate(
    val url: String,
    val thumbUrl: String,
    val kind: ArtworkKind,
    val mediaType: MediaType,
    val width: Int = 0,
    val height: Int = 0,
    val provider: String,
    val author: String? = null,
)

internal data class ArtworkGameMatch(
    val id: String,
    val name: String,
    val provider: String,
    val year: String? = null,
    val thumbUrl: String? = null,
)

/** The Steam store: works without any key, and also has most games sold elsewhere. */
internal object SteamStoreArtwork {
    const val Provider = "Steam"

    fun search(term: String): List<ArtworkGameMatch> {
        val url = "https://store.steampowered.com/api/storesearch/?" + Http.query(mapOf("term" to term, "l" to "spanish", "cc" to "MX"))
        val items = Http.getJson(url).optJSONArray("items") ?: return emptyList()
        return (0 until items.length()).mapNotNull { i ->
            val item = items.optJSONObject(i) ?: return@mapNotNull null
            if (item.optString("type") != "app") return@mapNotNull null
            val id = item.optLong("id", -1).takeIf { it > 0 }?.toString() ?: return@mapNotNull null
            ArtworkGameMatch(id, item.optString("name"), Provider, thumbUrl = item.optString("tiny_image").takeIf { it.isNotBlank() })
        }
    }

    fun artworkFor(appId: String): List<ArtworkCandidate> = listOf(
        ArtworkCandidate(SteamLibrary.coverUrl(appId), SteamLibrary.coverUrlSmall(appId), ArtworkKind.COVER, MediaType.IMAGE, 600, 900, Provider),
        ArtworkCandidate(SteamLibrary.heroUrl(appId), SteamLibrary.heroUrl(appId), ArtworkKind.HERO, MediaType.IMAGE, 1920, 620, Provider),
        ArtworkCandidate(SteamLibrary.headerUrl(appId), SteamLibrary.headerUrl(appId), ArtworkKind.HERO, MediaType.IMAGE, 460, 215, Provider),
        ArtworkCandidate(SteamLibrary.logoUrl(appId), SteamLibrary.logoUrl(appId), ArtworkKind.LOGO, MediaType.IMAGE, 640, 360, Provider),
    )
}

/**
 * SteamGridDB (www.steamgriddb.com): the community library of covers, heroes, logos and icons,
 * including animated ones. Needs the user's free API key.
 */
internal class SteamGridDb(private val apiKey: String) {
    companion object {
        const val Provider = "SteamGridDB"
        private const val Base = "https://www.steamgriddb.com/api/v2"
    }

    private val headers get() = mapOf("Authorization" to "Bearer $apiKey")

    val available: Boolean get() = apiKey.isNotBlank()

    fun search(term: String): List<ArtworkGameMatch> {
        val json = Http.getJson("$Base/search/autocomplete/${Http.encode(term)}", headers)
        val data = json.optJSONArray("data") ?: return emptyList()
        return (0 until data.length()).mapNotNull { i ->
            val game = data.optJSONObject(i) ?: return@mapNotNull null
            val id = game.optLong("id", -1).takeIf { it > 0 }?.toString() ?: return@mapNotNull null
            val year = game.optLong("release_date", 0).takeIf { it > 0 }?.let {
                java.time.Instant.ofEpochSecond(it).atZone(java.time.ZoneOffset.UTC).year.toString()
            }
            ArtworkGameMatch(id, game.optString("name"), Provider, year)
        }
    }

    /** Finds the SteamGridDB game id of a Steam app. */
    fun gameIdForSteamApp(appId: String): String? = runCatching {
        Http.getJson("$Base/games/steam/$appId", headers).optJSONObject("data")?.optLong("id")?.takeIf { it > 0 }?.toString()
    }.getOrNull()

    fun artwork(gameId: String, kind: ArtworkKind, animated: Boolean? = null, page: Int = 0): List<ArtworkCandidate> {
        val endpoint = when (kind) {
            ArtworkKind.COVER -> "grids"
            ArtworkKind.HERO -> "heroes"
            ArtworkKind.LOGO -> "logos"
            ArtworkKind.ICON -> "icons"
        }
        val params = buildMap {
            put("nsfw", "false")
            put("humor", "any")
            if (page > 0) put("page", page.toString())
            if (kind == ArtworkKind.COVER) put("dimensions", "600x900,342x482,660x930")
            when (animated) {
                true -> put("types", "animated")
                false -> put("types", "static")
                null -> put("types", "static,animated")
            }
        }
        val json = Http.getJson("$Base/$endpoint/game/$gameId?" + Http.query(params), headers)
        val data = json.optJSONArray("data") ?: return emptyList()
        return (0 until data.length()).mapNotNull { i ->
            val item = data.optJSONObject(i) ?: return@mapNotNull null
            val url = item.optString("url").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val mime = item.optString("mime")
            val taggedAnimated = item.optJSONArray("tags")?.toString()?.contains("animated", ignoreCase = true) == true
            val media = when {
                mime.startsWith("video/") || url.endsWith(".webm", true) || url.endsWith(".mp4", true) -> MediaType.VIDEO
                animated == true || taggedAnimated || mime == "image/gif" || mime == "image/apng" -> MediaType.ANIMATED
                else -> MediaType.IMAGE
            }
            ArtworkCandidate(
                url = url,
                thumbUrl = item.optString("thumb").ifBlank { url },
                kind = kind,
                mediaType = media,
                width = item.optInt("width"),
                height = item.optInt("height"),
                provider = Provider,
                author = item.optJSONObject("author")?.optString("name"),
            )
        }
    }
}

/** Keeps chosen artwork inside the user's data folder (Portadas\<game>\…), so it works offline. */
internal class ArtworkStore(private val folder: Path) {
    fun dirFor(gameId: String): Path = folder.resolve(safeName(gameId)).also { Files.createDirectories(it) }

    fun safeName(text: String): String = text.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9._-]+"), "_").take(80)

    private fun extensionOf(url: String, mediaType: MediaType): String {
        val ext = url.substringBefore('?').substringAfterLast('.', "").lowercase(Locale.ROOT)
        return when {
            ext in setOf("png", "jpg", "jpeg", "webp", "gif", "apng", "webm", "mp4", "ico", "bmp", "mkv", "mov") -> ext
            mediaType == MediaType.VIDEO -> "webm"
            mediaType == MediaType.ANIMATED -> "gif"
            else -> "png"
        }
    }

    /** Downloads a remote candidate and returns the saved file as an artwork reference. */
    fun download(gameId: String, candidate: ArtworkCandidate): ArtworkRef {
        val ext = extensionOf(candidate.url, candidate.mediaType)
        val target = dirFor(gameId).resolve("${candidate.kind.name.lowercase(Locale.ROOT)}-${System.currentTimeMillis()}.$ext")
        Http.download(candidate.url, target)
        return ArtworkRef(target.toString(), candidate.mediaType)
    }

    /** Copies a file the user picked (image, GIF or video) next to the other artwork of the game. */
    fun importFile(gameId: String, kind: ArtworkKind, source: Path): ArtworkRef {
        val media = MediaType.guess(source.toString())
        val ext = extensionOf(source.toString(), media)
        val target = dirFor(gameId).resolve("${kind.name.lowercase(Locale.ROOT)}-${System.currentTimeMillis()}.$ext")
        Files.copy(source, target)
        return ArtworkRef(target.toString(), media)
    }
}
