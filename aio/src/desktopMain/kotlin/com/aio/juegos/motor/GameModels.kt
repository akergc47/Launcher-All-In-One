package com.aio.juegos.motor

import org.json.JSONArray
import org.json.JSONObject

/** Where a game in the library comes from. The order is the order of the store filters in the UI. */
internal enum class GameSource(val label: String, val shortLabel: String) {
    STEAM("Steam", "Steam"),
    EPIC("Epic Games", "Epic"),
    GOG("GOG Galaxy", "GOG"),
    AMAZON("Amazon Games", "Amazon"),
    UBISOFT("Ubisoft Connect", "Ubisoft"),
    EA("EA app", "EA"),
    BATTLENET("Battle.net", "Battle.net"),
    XBOX("Xbox / Microsoft Store", "Xbox"),
    RECOMP("RecompLauncher", "Recomp"),
    INSTALLED("Programas instalados", "Instalado"),
    MANUAL("Agregado manualmente", "Manual"),
    ;

    companion object {
        fun fromName(name: String?): GameSource =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: MANUAL
    }
}

internal enum class CompletionStatus(val label: String) {
    NOT_PLAYED("Sin jugar"),
    PLAYING("Jugando"),
    PLAYED("Jugado"),
    BEATEN("Terminado"),
    COMPLETED("Completado al 100%"),
    ABANDONED("Abandonado"),
    ON_HOLD("En pausa"),
    PLAN_TO_PLAY("Por jugar"),
    ;

    val isFinished: Boolean get() = this == BEATEN || this == COMPLETED

    companion object {
        fun fromName(name: String?): CompletionStatus =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: NOT_PLAYED
    }
}

internal enum class ArtworkKind(val label: String) {
    COVER("Portada"),
    HERO("Fondo / Hero"),
    LOGO("Logo"),
    ICON("Icono"),
    ;

    companion object {
        fun fromName(name: String?): ArtworkKind? = entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
    }
}

/** How an artwork file is drawn: a still image, an animated image (GIF / WebP / APNG) or a video. */
internal enum class MediaType {
    IMAGE,
    ANIMATED,
    VIDEO,
    ;

    companion object {
        fun fromName(name: String?): MediaType = entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: IMAGE

        private val videoExtensions = setOf("mp4", "webm", "mkv", "mov", "m4v", "avi")
        private val animatedExtensions = setOf("gif", "apng")

        /** Guesses the media type from a path or URL. Animated WebP can't be told apart by name: it is decoded as animated anyway. */
        fun guess(location: String, mime: String? = null): MediaType {
            val lowerMime = mime?.lowercase().orEmpty()
            if (lowerMime.startsWith("video/")) return VIDEO
            if (lowerMime == "image/gif" || lowerMime == "image/apng") return ANIMATED
            val ext = location.substringBefore('?').substringAfterLast('.', "").lowercase()
            return when (ext) {
                in videoExtensions -> VIDEO
                in animatedExtensions -> ANIMATED
                "webp" -> ANIMATED
                else -> IMAGE
            }
        }
    }
}

/** One artwork slot: a local file path or an http(s) URL. */
internal data class ArtworkRef(
    val location: String,
    val mediaType: MediaType = MediaType.guess(location),
) {
    val isRemote: Boolean get() = location.startsWith("http://", true) || location.startsWith("https://", true)

    fun toJson(): JSONObject = JSONObject()
        .put("location", location)
        .put("mediaType", mediaType.name)

    companion object {
        fun fromJson(obj: JSONObject?): ArtworkRef? {
            obj ?: return null
            val location = obj.optString("location").takeIf { it.isNotBlank() } ?: return null
            return ArtworkRef(location, MediaType.fromName(obj.optString("mediaType", null)))
        }
    }
}

internal data class GameArtwork(
    val cover: ArtworkRef? = null,
    val hero: ArtworkRef? = null,
    val logo: ArtworkRef? = null,
    val icon: ArtworkRef? = null,
) {
    operator fun get(kind: ArtworkKind): ArtworkRef? = when (kind) {
        ArtworkKind.COVER -> cover
        ArtworkKind.HERO -> hero
        ArtworkKind.LOGO -> logo
        ArtworkKind.ICON -> icon
    }

    fun with(kind: ArtworkKind, ref: ArtworkRef?): GameArtwork = when (kind) {
        ArtworkKind.COVER -> copy(cover = ref)
        ArtworkKind.HERO -> copy(hero = ref)
        ArtworkKind.LOGO -> copy(logo = ref)
        ArtworkKind.ICON -> copy(icon = ref)
    }

    /** Fills empty slots from [fallback] without replacing anything already set. */
    fun orFrom(fallback: GameArtwork): GameArtwork = GameArtwork(
        cover = cover ?: fallback.cover,
        hero = hero ?: fallback.hero,
        logo = logo ?: fallback.logo,
        icon = icon ?: fallback.icon,
    )

    fun toJson(): JSONObject = JSONObject().apply {
        cover?.let { put("cover", it.toJson()) }
        hero?.let { put("hero", it.toJson()) }
        logo?.let { put("logo", it.toJson()) }
        icon?.let { put("icon", it.toJson()) }
    }

    companion object {
        fun fromJson(obj: JSONObject?): GameArtwork {
            obj ?: return GameArtwork()
            return GameArtwork(
                cover = ArtworkRef.fromJson(obj.optJSONObject("cover")),
                hero = ArtworkRef.fromJson(obj.optJSONObject("hero")),
                logo = ArtworkRef.fromJson(obj.optJSONObject("logo")),
                icon = ArtworkRef.fromJson(obj.optJSONObject("icon")),
            )
        }
    }
}

/**
 * A game in the library. Fields listed in [userEdited] were changed by the user and are never
 * overwritten by a later library scan.
 */
internal data class Game(
    val id: String,
    val source: GameSource,
    val sourceId: String,
    val title: String,
    val installed: Boolean = false,
    val installDir: String? = null,
    val exePath: String? = null,
    val launchArgs: String = "",
    val workingDir: String? = null,
    val launchUri: String? = null,
    val installUri: String? = null,
    val uninstallCommand: String? = null,
    val storeUri: String? = null,
    val sizeBytes: Long? = null,
    val description: String? = null,
    val developer: String? = null,
    val publisher: String? = null,
    val releaseDate: String? = null,
    val genres: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val platform: String = "PC",
    val favorite: Boolean = false,
    val hidden: Boolean = false,
    val status: CompletionStatus = CompletionStatus.NOT_PLAYED,
    val userRating: Int? = null,
    val notes: String = "",
    val artwork: GameArtwork = GameArtwork(),
    /** Minutes tracked by Aio itself. */
    val trackedMinutes: Long = 0L,
    /** Minutes reported by the store (Steam, GOG…) when it was imported. */
    val importedMinutes: Long = 0L,
    val lastPlayedMs: Long? = null,
    val addedMs: Long = System.currentTimeMillis(),
    val hltbMainHours: Double? = null,
    val hltbExtraHours: Double? = null,
    val hltbCompletionistHours: Double? = null,
    /** The user's own estimate of how long the game takes, preferred over HowLongToBeat. */
    val estimatedHours: Double? = null,
    val savePaths: List<String> = emptyList(),
    val processNames: List<String> = emptyList(),
    val steamAppId: String? = null,
    val userEdited: Set<String> = emptySet(),
    /** Share of positive Steam reviews (0–100) and how many there are: the community's rating. */
    val communityPercent: Int? = null,
    val communityReviews: Int? = null,
    /** Stars on GOG (0–5) and OpenCritic's top-critic score (0–100). */
    val gogRating: Float? = null,
    val openCriticScore: Int? = null,
    /** When AIO last looked the ratings up (so games without any are not asked about on every start). */
    val ratingsCheckedMs: Long? = null,
    /** When AIO last looked for an animated cover on SteamGridDB. */
    val animatedCheckedMs: Long? = null,
    /** AIO activa Lossless Scaling (envía su atajo) al abrir el juego. */
    val losslessOnLaunch: Boolean = false,
    /** «Ocultar del inicio»: no sale en el Inicio (salvo con el filtro «Ocultos»); en la Biblioteca sigue igual, a diferencia de [hidden]. */
    val hiddenFromHome: Boolean = false,
) {
    /** Total time played: the store's figure or Aio's own, whichever is bigger, so nothing is counted twice. */
    val playtimeMinutes: Long get() = maxOf(trackedMinutes, importedMinutes)

    val playtimeHours: Double get() = playtimeMinutes / 60.0

    /** Hours a playthrough takes: the user's estimate, else HowLongToBeat's main story time. */
    val targetHours: Double? get() = estimatedHours ?: hltbMainHours

    /** Hours left until the main story is done (0 when finished), or null when there is no estimate. */
    val remainingHours: Double?
        get() {
            if (status.isFinished) return 0.0
            val target = targetHours ?: return null
            return (target - playtimeHours).coerceAtLeast(0.0)
        }

    /** 0..1 progress towards [targetHours]. */
    val progress: Float?
        get() {
            if (status.isFinished) return 1f
            val target = targetHours?.takeIf { it > 0.0 } ?: return null
            return (playtimeHours / target).toFloat().coerceIn(0f, 1f)
        }

    val canLaunch: Boolean get() = installed && (launchUri != null || exePath != null)

    val canInstall: Boolean get() = !installed && installUri != null

    fun isEdited(field: String): Boolean = field in userEdited

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("source", source.name)
        put("sourceId", sourceId)
        put("title", title)
        put("installed", installed)
        putOpt("installDir", installDir)
        putOpt("exePath", exePath)
        put("launchArgs", launchArgs)
        putOpt("workingDir", workingDir)
        putOpt("launchUri", launchUri)
        putOpt("installUri", installUri)
        putOpt("uninstallCommand", uninstallCommand)
        putOpt("storeUri", storeUri)
        putOpt("sizeBytes", sizeBytes)
        putOpt("description", description)
        putOpt("developer", developer)
        putOpt("publisher", publisher)
        putOpt("releaseDate", releaseDate)
        put("genres", JSONArray(genres))
        put("tags", JSONArray(tags))
        put("platform", platform)
        put("favorite", favorite)
        put("hidden", hidden)
        put("status", status.name)
        putOpt("userRating", userRating)
        put("notes", notes)
        put("artwork", artwork.toJson())
        put("trackedMinutes", trackedMinutes)
        put("importedMinutes", importedMinutes)
        putOpt("lastPlayedMs", lastPlayedMs)
        put("addedMs", addedMs)
        putOpt("hltbMainHours", hltbMainHours)
        putOpt("hltbExtraHours", hltbExtraHours)
        putOpt("hltbCompletionistHours", hltbCompletionistHours)
        putOpt("estimatedHours", estimatedHours)
        put("savePaths", JSONArray(savePaths))
        put("processNames", JSONArray(processNames))
        putOpt("steamAppId", steamAppId)
        put("userEdited", JSONArray(userEdited.sorted()))
        putOpt("communityPercent", communityPercent)
        putOpt("communityReviews", communityReviews)
        gogRating?.let { put("gogRating", it.toDouble()) }
        putOpt("openCriticScore", openCriticScore)
        putOpt("ratingsCheckedMs", ratingsCheckedMs)
        putOpt("animatedCheckedMs", animatedCheckedMs)
        if (losslessOnLaunch) put("losslessOnLaunch", true)
        if (hiddenFromHome) put("hiddenFromHome", true)
    }

    companion object {
        const val FIELD_TITLE = "title"
        const val FIELD_EXE = "exePath"
        const val FIELD_ARGS = "launchArgs"
        const val FIELD_INSTALL_DIR = "installDir"
        const val FIELD_DESCRIPTION = "description"
        const val FIELD_DEVELOPER = "developer"
        const val FIELD_PUBLISHER = "publisher"
        const val FIELD_RELEASE = "releaseDate"
        const val FIELD_GENRES = "genres"
        const val FIELD_COVER = "artwork.cover"
        const val FIELD_HERO = "artwork.hero"
        const val FIELD_LOGO = "artwork.logo"
        const val FIELD_ICON = "artwork.icon"

        fun artworkField(kind: ArtworkKind): String = when (kind) {
            ArtworkKind.COVER -> FIELD_COVER
            ArtworkKind.HERO -> FIELD_HERO
            ArtworkKind.LOGO -> FIELD_LOGO
            ArtworkKind.ICON -> FIELD_ICON
        }

        fun idFor(source: GameSource, sourceId: String): String = "${source.name.lowercase()}:$sourceId"

        fun fromJson(obj: JSONObject): Game? {
            val id = obj.optString("id").takeIf { it.isNotBlank() } ?: return null
            val title = obj.optString("title").takeIf { it.isNotBlank() } ?: return null
            return Game(
                id = id,
                source = GameSource.fromName(obj.optString("source")),
                sourceId = obj.optString("sourceId", id),
                title = title,
                installed = obj.optBoolean("installed", false),
                installDir = obj.optStringOrNull("installDir"),
                exePath = obj.optStringOrNull("exePath"),
                launchArgs = obj.optString("launchArgs", ""),
                workingDir = obj.optStringOrNull("workingDir"),
                launchUri = obj.optStringOrNull("launchUri"),
                installUri = obj.optStringOrNull("installUri"),
                uninstallCommand = obj.optStringOrNull("uninstallCommand"),
                storeUri = obj.optStringOrNull("storeUri"),
                sizeBytes = obj.optLongOrNull("sizeBytes"),
                description = obj.optStringOrNull("description"),
                developer = obj.optStringOrNull("developer"),
                publisher = obj.optStringOrNull("publisher"),
                releaseDate = obj.optStringOrNull("releaseDate"),
                genres = obj.optStringList("genres"),
                tags = obj.optStringList("tags"),
                platform = obj.optString("platform", "PC"),
                favorite = obj.optBoolean("favorite", false),
                hidden = obj.optBoolean("hidden", false),
                status = CompletionStatus.fromName(obj.optString("status")),
                userRating = obj.optIntOrNull("userRating"),
                notes = obj.optString("notes", ""),
                artwork = GameArtwork.fromJson(obj.optJSONObject("artwork")),
                trackedMinutes = obj.optLong("trackedMinutes", 0L),
                importedMinutes = obj.optLong("importedMinutes", 0L),
                lastPlayedMs = obj.optLongOrNull("lastPlayedMs"),
                addedMs = obj.optLong("addedMs", System.currentTimeMillis()),
                hltbMainHours = obj.optDoubleOrNull("hltbMainHours"),
                hltbExtraHours = obj.optDoubleOrNull("hltbExtraHours"),
                hltbCompletionistHours = obj.optDoubleOrNull("hltbCompletionistHours"),
                estimatedHours = obj.optDoubleOrNull("estimatedHours"),
                savePaths = obj.optStringList("savePaths"),
                processNames = obj.optStringList("processNames"),
                steamAppId = obj.optStringOrNull("steamAppId"),
                userEdited = obj.optStringList("userEdited").toSet(),
                communityPercent = obj.optIntOrNull("communityPercent"),
                communityReviews = obj.optIntOrNull("communityReviews"),
                gogRating = obj.optDoubleOrNull("gogRating")?.toFloat(),
                openCriticScore = obj.optIntOrNull("openCriticScore"),
                ratingsCheckedMs = obj.optLongOrNull("ratingsCheckedMs"),
                animatedCheckedMs = obj.optLongOrNull("animatedCheckedMs"),
                losslessOnLaunch = obj.optBoolean("losslessOnLaunch", false),
                hiddenFromHome = obj.optBoolean("hiddenFromHome", false),
            )
        }
    }
}

/** One play session tracked by Aio. */
internal data class PlaySession(
    val gameId: String,
    val startMs: Long,
    val endMs: Long,
) {
    val minutes: Long get() = ((endMs - startMs).coerceAtLeast(0L) / 60_000L)

    fun toJson(): JSONObject = JSONObject().put("gameId", gameId).put("startMs", startMs).put("endMs", endMs)

    companion object {
        fun fromJson(obj: JSONObject): PlaySession? {
            val gameId = obj.optString("gameId").takeIf { it.isNotBlank() } ?: return null
            val start = obj.optLong("startMs", -1L).takeIf { it > 0 } ?: return null
            val end = obj.optLong("endMs", -1L).takeIf { it >= start } ?: return null
            return PlaySession(gameId, start, end)
        }
    }
}

/**
 * A game found by a library scan, before it is merged into the saved library. Scanners only fill
 * what they know; [LibraryMerger] keeps everything the user changed.
 */
internal data class DetectedGame(
    val source: GameSource,
    val sourceId: String,
    val title: String,
    val installed: Boolean,
    val installDir: String? = null,
    val exePath: String? = null,
    val launchArgs: String = "",
    val launchUri: String? = null,
    val installUri: String? = null,
    val uninstallCommand: String? = null,
    val storeUri: String? = null,
    val sizeBytes: Long? = null,
    val importedMinutes: Long = 0L,
    val lastPlayedMs: Long? = null,
    val developer: String? = null,
    val publisher: String? = null,
    val releaseDate: String? = null,
    val genres: List<String> = emptyList(),
    val artwork: GameArtwork = GameArtwork(),
    val steamAppId: String? = null,
) {
    val id: String get() = Game.idFor(source, sourceId)
}

/** The outcome of scanning one store: the games it found, or why it couldn't be read. */
internal data class ScanResult(
    val source: GameSource,
    val games: List<DetectedGame>,
    /** True when the store was found and read, so games missing from [games] are really uninstalled. */
    val complete: Boolean,
    val message: String? = null,
)

internal fun JSONObject.optStringOrNull(key: String): String? =
    if (has(key) && !isNull(key)) optString(key).takeIf { it.isNotBlank() } else null

internal fun JSONObject.optLongOrNull(key: String): Long? =
    if (has(key) && !isNull(key)) optLong(key) else null

internal fun JSONObject.optIntOrNull(key: String): Int? =
    if (has(key) && !isNull(key)) optInt(key) else null

internal fun JSONObject.optDoubleOrNull(key: String): Double? =
    if (has(key) && !isNull(key)) optDouble(key).takeIf { !it.isNaN() } else null

internal fun JSONObject.optStringList(key: String): List<String> {
    val array = optJSONArray(key) ?: return emptyList()
    return (0 until array.length()).mapNotNull { index -> array.optString(index).takeIf { it.isNotBlank() } }
}
