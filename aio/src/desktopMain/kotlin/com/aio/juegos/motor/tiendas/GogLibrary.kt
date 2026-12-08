package com.aio.juegos.motor.tiendas

import com.aio.juegos.motor.ArtworkRef
import com.aio.juegos.motor.DetectedGame
import com.aio.juegos.motor.GameArtwork
import com.aio.juegos.motor.GameSource
import com.aio.juegos.motor.MediaType
import com.aio.juegos.motor.ScanResult
import com.aio.juegos.motor.WinEnv
import com.aio.juegos.motor.WinRegistry
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import org.json.JSONObject

/**
 * GOG Galaxy: installed games from the registry (GOG.com\Games) and the owned library, playtime and
 * artwork from Galaxy 2.0's own database. GOG games are DRM-free, so installed ones start straight
 * from their executable; uninstalled ones open in Galaxy to be installed.
 */
internal object GogLibrary {
    private const val GamesKey = "HKLM\\SOFTWARE\\WOW6432Node\\GOG.com\\Games"

    fun galaxyDatabase(): Path = WinEnv.programData.resolve("GOG.com").resolve("Galaxy").resolve("storage").resolve("galaxy-2.0.db")

    fun galaxyClient(): Path? {
        val fromRegistry = WinRegistry.queryValue("HKLM\\SOFTWARE\\WOW6432Node\\GOG.com\\GalaxyClient\\paths", "client")
        return listOfNotNull(
            fromRegistry?.let { runCatching { Paths.get(it).resolve("GalaxyClient.exe") }.getOrNull() },
            WinEnv.programFilesX86.resolve("GOG Galaxy").resolve("GalaxyClient.exe"),
        ).firstOrNull { Files.isRegularFile(it) }
    }

    fun openInGalaxy(productId: String) = "goggalaxy://openGameView/$productId"

    fun installedGames(): List<DetectedGame> = WinRegistry.subKeys(GamesKey).mapNotNull { id ->
        val values = WinRegistry.values("$GamesKey\\$id")
        val dependsOn = values["dependsOn"].orEmpty()
        if (dependsOn.isNotBlank()) return@mapNotNull null // DLC
        val title = values["gameName"]?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val path = values["path"]?.takeIf { it.isNotBlank() }
        val exe = values["exe"]?.takeIf { it.isNotBlank() }
            ?: values["launchCommand"]?.trim()?.trim('"')?.takeIf { it.endsWith(".exe", true) }
        DetectedGame(
            source = GameSource.GOG,
            sourceId = values["gameID"]?.takeIf { it.isNotBlank() } ?: id,
            title = title,
            installed = path != null && Files.isDirectory(Paths.get(path)),
            installDir = path,
            exePath = exe,
            launchArgs = values["launchParam"].orEmpty(),
            installUri = openInGalaxy(id),
            uninstallCommand = values["uninstallCommand"],
            storeUri = openInGalaxy(id),
        )
    }

    private data class GalaxyEntry(
        val productId: String,
        val title: String?,
        val artwork: GameArtwork,
        val minutes: Long,
        val lastPlayedMs: Long?,
        val developer: String?,
        val publisher: String?,
        val releaseDate: String?,
        val genres: List<String>,
    )

    private fun readGalaxy(): List<GalaxyEntry> = SqliteReader.read(galaxyDatabase()) { connection ->
        val tables = SqliteReader.tables(connection)
        if ("LibraryReleaseKeys" !in tables || "GamePieces" !in tables || "GamePieceTypes" !in tables) return@read emptyList()
        val owned = SqliteReader.rows(connection, "SELECT DISTINCT releaseKey FROM LibraryReleaseKeys")
            .mapNotNull { it["releaseKey"] }
            .filter { it.startsWith("gog_") }
        val types = SqliteReader.rows(connection, "SELECT id, type FROM GamePieceTypes")
            .associate { (it["id"] ?: "") to (it["type"] ?: "") }
        val pieces = HashMap<String, MutableMap<String, String>>()
        SqliteReader.rows(connection, "SELECT releaseKey, gamePieceTypeId, value FROM GamePieces").forEach { row ->
            val key = row["releaseKey"] ?: return@forEach
            if (!key.startsWith("gog_")) return@forEach
            val type = types[row["gamePieceTypeId"]] ?: return@forEach
            val value = row["value"] ?: return@forEach
            pieces.getOrPut(key) { HashMap() }[type] = value
        }
        val times = if ("GameTimes" in tables) {
            SqliteReader.rows(connection, "SELECT releaseKey, minutesInGame FROM GameTimes")
                .associate { (it["releaseKey"] ?: "") to (it["minutesInGame"]?.toLongOrNull() ?: 0L) }
        } else {
            emptyMap()
        }
        val lastPlayed = if ("LastPlayedDates" in tables) {
            SqliteReader.rows(connection, "SELECT gameReleaseKey, lastPlayedDate FROM LastPlayedDates")
                .associate { (it["gameReleaseKey"] ?: "") to it["lastPlayedDate"] }
        } else {
            emptyMap()
        }
        owned.map { key ->
            val p = pieces[key].orEmpty()
            fun obj(type: String) = p[type]?.let { runCatching { JSONObject(it) }.getOrNull() }
            val title = (obj("title") ?: obj("originalTitle"))?.optString("title")?.takeIf { it.isNotBlank() }
            val images = obj("images") ?: obj("originalImages")
            val meta = obj("meta") ?: obj("originalMeta")
            fun image(name: String) = images?.optString(name)?.takeIf { it.startsWith("http") }?.let { ArtworkRef(it, MediaType.IMAGE) }
            fun list(name: String) = meta?.optJSONArray(name)?.let { a -> (0 until a.length()).mapNotNull { idx -> a.optString(idx).takeIf { s -> s.isNotBlank() } } }.orEmpty()
            GalaxyEntry(
                productId = key.removePrefix("gog_"),
                title = title,
                artwork = GameArtwork(
                    cover = image("verticalCover"),
                    hero = image("background"),
                    logo = image("logo"),
                    icon = image("squareIcon"),
                ),
                minutes = times[key] ?: 0L,
                lastPlayedMs = lastPlayed[key]?.let { parseGalaxyDate(it) },
                developer = list("developers").firstOrNull(),
                publisher = list("publishers").firstOrNull(),
                releaseDate = meta?.optLong("releaseDate", 0L)?.takeIf { it > 0 }?.let {
                    java.time.Instant.ofEpochSecond(it).toString().substring(0, 10)
                },
                genres = list("genres"),
            )
        }
    }.orEmpty()

    private fun parseGalaxyDate(text: String): Long? = runCatching {
        java.time.LocalDateTime.parse(text.trim().replace(' ', 'T').substringBefore('.'))
            .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    }.getOrNull()

    fun scan(): ScanResult {
        val installed = installedGames().associateBy { it.sourceId }
        val galaxy = readGalaxy()
        if (installed.isEmpty() && galaxy.isEmpty() && !Files.isRegularFile(galaxyDatabase())) {
            return ScanResult(GameSource.GOG, emptyList(), complete = false, message = "GOG Galaxy no está instalado")
        }
        val result = LinkedHashMap<String, DetectedGame>()
        installed.values.forEach { result[it.sourceId] = it }
        galaxy.forEach { entry ->
            val inst = result[entry.productId]
            if (inst != null) {
                result[entry.productId] = inst.copy(
                    importedMinutes = entry.minutes,
                    lastPlayedMs = entry.lastPlayedMs,
                    artwork = entry.artwork,
                    developer = entry.developer,
                    publisher = entry.publisher,
                    releaseDate = entry.releaseDate,
                    genres = entry.genres,
                )
            } else {
                val title = entry.title ?: return@forEach
                result[entry.productId] = DetectedGame(
                    source = GameSource.GOG,
                    sourceId = entry.productId,
                    title = title,
                    installed = false,
                    installUri = openInGalaxy(entry.productId),
                    storeUri = openInGalaxy(entry.productId),
                    importedMinutes = entry.minutes,
                    lastPlayedMs = entry.lastPlayedMs,
                    developer = entry.developer,
                    publisher = entry.publisher,
                    releaseDate = entry.releaseDate,
                    genres = entry.genres,
                    artwork = entry.artwork,
                )
            }
        }
        return ScanResult(GameSource.GOG, result.values.toList(), complete = true)
    }
}
