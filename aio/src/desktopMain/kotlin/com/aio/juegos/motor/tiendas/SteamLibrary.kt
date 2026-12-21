package com.aio.juegos.motor.tiendas

import com.aio.juegos.motor.ArtworkRef
import com.aio.juegos.motor.DetectedGame
import com.aio.juegos.motor.GameArtwork
import com.aio.juegos.motor.GameSource
import com.aio.juegos.motor.Http
import com.aio.juegos.motor.MediaType
import com.aio.juegos.motor.ScanResult
import com.aio.juegos.motor.Vdf
import com.aio.juegos.motor.VdfNode
import com.aio.juegos.motor.WinEnv
import com.aio.juegos.motor.WinRegistry
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import org.json.JSONObject

internal data class SteamUser(
    val steamId64: String,
    val accountName: String,
    val personaName: String,
    val mostRecent: Boolean,
    val timestamp: Long,
) {
    /** The 32-bit account id used for the userdata folder. */
    val accountId: Long? get() = steamId64.toLongOrNull()?.let { it - SteamLibrary.SteamId64Base }?.takeIf { it > 0 }
}

internal data class SteamLocalPlay(val minutes: Long, val lastPlayedMs: Long?)

/**
 * Steam: installed games from the library folders' app manifests, plus every game the account owns
 * (Steam Web API with the user's free key, or the games the local Steam client has a record of).
 */
internal object SteamLibrary {
    const val SteamId64Base = 76561197960265728L
    private const val CdnBase = "https://shared.cloudflare.steamstatic.com/store_item_assets/steam/apps"

    /** Steam tools that are not games (runtimes, redistributables, Proton). */
    private val toolNames = Regex(
        "^(Proton( |$)|Steam Linux Runtime|Steamworks Common Redistributables|Steamworks SDK|SteamVR Performance Test)",
        RegexOption.IGNORE_CASE,
    )
    private val toolAppIds = setOf("228980", "1070560", "1391110", "1628350", "1493710", "2180100", "250820")

    fun launchUri(appId: String) = "steam://rungameid/$appId"
    fun installUri(appId: String) = "steam://install/$appId"
    fun uninstallUri(appId: String) = "steam://uninstall/$appId"
    fun storeUri(appId: String) = "steam://store/$appId"

    fun coverUrl(appId: String) = "$CdnBase/$appId/library_600x900_2x.jpg"
    fun coverUrlSmall(appId: String) = "$CdnBase/$appId/library_600x900.jpg"
    fun heroUrl(appId: String) = "$CdnBase/$appId/library_hero.jpg"
    fun logoUrl(appId: String) = "$CdnBase/$appId/logo.png"
    fun headerUrl(appId: String) = "$CdnBase/$appId/header.jpg"

    /** Every folder that could be Steam's: the registry's (current user, then the machine) and the default install folders. */
    fun candidateRoots(): List<Path> {
        val candidates = buildList {
            WinRegistry.queryValue("HKCU\\Software\\Valve\\Steam", "SteamPath")?.let { add(it) }
            WinRegistry.queryValue("HKLM\\SOFTWARE\\WOW6432Node\\Valve\\Steam", "InstallPath")?.let { add(it) }
            WinRegistry.queryValue("HKLM\\SOFTWARE\\Valve\\Steam", "InstallPath")?.let { add(it) }
            add(WinEnv.programFilesX86.resolve("Steam").toString())
            add(WinEnv.programFiles.resolve("Steam").toString())
        }
        return candidates.mapNotNull { runCatching { Paths.get(it) }.getOrNull() }.distinct()
    }

    fun findRoot(): Path? = candidateRoots().firstOrNull { Files.isDirectory(it.resolve("steamapps")) }

    fun libraryFolders(root: Path): List<Path> {
        val folders = linkedSetOf(root.resolve("steamapps").normalize())
        val vdf = root.resolve("steamapps").resolve("libraryfolders.vdf")
        runCatching {
            val node = Vdf.parse(Files.readString(vdf))
            val libs = node["libraryfolders"] ?: node["LibraryFolders"]
            libs?.entries?.forEach { (_, child) ->
                // New format: a block with "path"; old format: "1" "D:\\SteamLibrary".
                val path = child.string("path") ?: child.value
                if (!path.isNullOrBlank()) {
                    runCatching { Paths.get(path).resolve("steamapps").normalize() }.getOrNull()?.let(folders::add)
                }
            }
        }
        return folders.filter { Files.isDirectory(it) }
    }

    /** Parses one appmanifest_*.acf. Returns null for tools and half-installed apps. */
    fun parseManifest(text: String, steamappsDir: Path?): DetectedGame? {
        val state = Vdf.parse(text)["AppState"] ?: return null
        val appId = state.string("appid") ?: return null
        val name = state.string("name")?.takeIf { it.isNotBlank() } ?: return null
        if (appId in toolAppIds || toolNames.containsMatchIn(name)) return null
        val stateFlags = state.long("StateFlags") ?: 0L
        val fullyInstalled = (stateFlags and 4L) != 0L
        val installDir = state.string("installdir")?.let { dir -> steamappsDir?.resolve("common")?.resolve(dir)?.toString() }
        val size = state.long("SizeOnDisk")
        val lastPlayed = state.long("LastPlayed")?.takeIf { it > 0 }?.times(1000)
        return DetectedGame(
            source = GameSource.STEAM,
            sourceId = appId,
            title = name,
            installed = fullyInstalled,
            installDir = installDir,
            launchUri = launchUri(appId),
            installUri = installUri(appId),
            uninstallCommand = uninstallUri(appId),
            storeUri = storeUri(appId),
            sizeBytes = size,
            lastPlayedMs = lastPlayed,
            artwork = defaultArtwork(appId),
            steamAppId = appId,
        )
    }

    fun defaultArtwork(appId: String, root: Path? = null): GameArtwork {
        val local = root?.let { localArtwork(it, appId) } ?: GameArtwork()
        return local.orFrom(
            GameArtwork(
                cover = ArtworkRef(coverUrlSmall(appId), MediaType.IMAGE),
                hero = ArtworkRef(heroUrl(appId), MediaType.IMAGE),
                logo = ArtworkRef(logoUrl(appId), MediaType.IMAGE),
            ),
        )
    }

    /** The images Steam already downloaded for its own library (both cache layouts). */
    fun localArtwork(root: Path, appId: String): GameArtwork {
        val cache = root.resolve("appcache").resolve("librarycache")
        if (!Files.isDirectory(cache)) return GameArtwork()
        fun find(fileName: String): ArtworkRef? {
            val flat = cache.resolve("${appId}_$fileName")
            if (Files.isRegularFile(flat)) return ArtworkRef(flat.toString(), MediaType.IMAGE)
            val folder = cache.resolve(appId)
            if (!Files.isDirectory(folder)) return null
            return runCatching {
                Files.walk(folder, 3).use { stream ->
                    stream.filter { Files.isRegularFile(it) && it.fileName.toString().equals(fileName, true) }
                        .findFirst().orElse(null)
                }
            }.getOrNull()?.let { ArtworkRef(it.toString(), MediaType.IMAGE) }
        }
        return GameArtwork(
            cover = find("library_600x900.jpg"),
            hero = find("library_hero.jpg"),
            logo = find("logo.png"),
        )
    }

    fun installedGames(root: Path): List<DetectedGame> {
        val games = LinkedHashMap<String, DetectedGame>()
        for (steamapps in libraryFolders(root)) {
            val manifests = runCatching {
                Files.list(steamapps).use { s ->
                    s.filter { it.fileName.toString().startsWith("appmanifest_") && it.fileName.toString().endsWith(".acf") }.toList()
                }
            }.getOrDefault(emptyList())
            for (manifest in manifests) {
                val game = runCatching { parseManifest(Files.readString(manifest), steamapps) }.getOrNull() ?: continue
                val withArt = game.copy(artwork = localArtwork(root, game.sourceId).orFrom(game.artwork))
                val existing = games[game.sourceId]
                if (existing == null || (!existing.installed && withArt.installed)) games[game.sourceId] = withArt
            }
        }
        return games.values.toList()
    }

    fun parseLoginUsers(text: String): List<SteamUser> {
        val users = Vdf.parse(text)["users"] ?: return emptyList()
        return users.entries.map { (id, node) ->
            SteamUser(
                steamId64 = id,
                accountName = node.string("AccountName").orEmpty(),
                personaName = node.string("PersonaName").orEmpty(),
                mostRecent = node.string("MostRecent") == "1",
                timestamp = node.long("Timestamp") ?: 0L,
            )
        }.sortedWith(compareByDescending<SteamUser> { it.mostRecent }.thenByDescending { it.timestamp })
    }

    fun users(root: Path): List<SteamUser> =
        runCatching { parseLoginUsers(Files.readString(root.resolve("config").resolve("loginusers.vdf"))) }.getOrDefault(emptyList())

    /** Playtime and last-played per app from the client's local config (covers owned games that aren't installed). */
    fun parseLocalConfig(text: String): Map<String, SteamLocalPlay> {
        val root = Vdf.parse(text)["UserLocalConfigStore"] ?: return emptyMap()
        val steam = root.path("Software", "Valve", "Steam") ?: return emptyMap()
        val apps = steam["apps"] ?: steam["Apps"] ?: return emptyMap()
        return apps.entries.mapNotNull { (appId, node) ->
            if (appId.toLongOrNull() == null) return@mapNotNull null
            val minutes = node.long("Playtime") ?: 0L
            val last = node.long("LastPlayed")?.takeIf { it > 0 }?.times(1000)
            if (minutes <= 0 && last == null) return@mapNotNull null
            appId to SteamLocalPlay(minutes, last)
        }.toMap()
    }

    fun localPlay(root: Path, user: SteamUser): Map<String, SteamLocalPlay> {
        val accountId = user.accountId ?: return emptyMap()
        val file = root.resolve("userdata").resolve(accountId.toString()).resolve("config").resolve("localconfig.vdf")
        return runCatching { parseLocalConfig(Files.readString(file)) }.getOrDefault(emptyMap())
    }

    /** Every game the account owns, with names and playtime, through the Steam Web API. */
    fun ownedGames(apiKey: String, steamId64: String): List<DetectedGame> {
        val url = "https://api.steampowered.com/IPlayerService/GetOwnedGames/v1/?" + Http.query(
            mapOf(
                "key" to apiKey,
                "steamid" to steamId64,
                "include_appinfo" to "1",
                "include_played_free_games" to "1",
                "format" to "json",
            ),
        )
        return parseOwnedGames(Http.getJson(url))
    }

    fun parseOwnedGames(json: JSONObject): List<DetectedGame> {
        val games = json.optJSONObject("response")?.optJSONArray("games") ?: return emptyList()
        return (0 until games.length()).mapNotNull { index ->
            val game = games.optJSONObject(index) ?: return@mapNotNull null
            val appId = game.optLong("appid", -1L).takeIf { it > 0 }?.toString() ?: return@mapNotNull null
            val name = game.optString("name").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            if (appId in toolAppIds || toolNames.containsMatchIn(name)) return@mapNotNull null
            DetectedGame(
                source = GameSource.STEAM,
                sourceId = appId,
                title = name,
                installed = false,
                launchUri = launchUri(appId),
                installUri = installUri(appId),
                uninstallCommand = uninstallUri(appId),
                storeUri = storeUri(appId),
                importedMinutes = game.optLong("playtime_forever", 0L),
                lastPlayedMs = game.optLong("rtime_last_played", 0L).takeIf { it > 0 }?.times(1000),
                artwork = defaultArtwork(appId),
                steamAppId = appId,
            )
        }
    }

    /** Looks up a Steam app name on the store (used for owned games the local client only knows by number). */
    fun storeName(appId: String): Pair<String, String>? = runCatching {
        val json = Http.getJson("https://store.steampowered.com/api/appdetails?appids=$appId&l=spanish&filters=basic")
        val data = json.optJSONObject(appId)?.takeIf { it.optBoolean("success") }?.optJSONObject("data") ?: return null
        val name = data.optString("name").takeIf { it.isNotBlank() } ?: return null
        name to data.optString("type", "game")
    }.getOrNull()

    /**
     * Full scan. [nameCache] keeps names (and types) already looked up so each unknown app is only
     * asked for once; [maxLookups] limits store lookups per scan.
     */
    fun scan(
        apiKey: String,
        steamIdOverride: String,
        nameCache: MutableMap<String, Pair<String, String>>,
        maxLookups: Int = 40,
    ): ScanResult {
        val root = findRoot() ?: return ScanResult(GameSource.STEAM, emptyList(), complete = false, message = "Steam no está instalado")
        val installed = installedGames(root).associateBy { it.sourceId }.toMutableMap()
        val user = users(root).firstOrNull()
        val steamId = steamIdOverride.ifBlank { user?.steamId64.orEmpty() }
        val local = user?.let { localPlay(root, it) }.orEmpty()
        val result = LinkedHashMap<String, DetectedGame>()
        var message: String? = null

        var owned: List<DetectedGame> = emptyList()
        if (apiKey.isNotBlank() && steamId.isNotBlank()) {
            owned = runCatching { ownedGames(apiKey, steamId) }
                .onFailure { message = "No se pudo leer la biblioteca de Steam en línea: ${it.message}" }
                .getOrDefault(emptyList())
        }
        owned.forEach { game ->
            val inst = installed.remove(game.sourceId)
            val localPlay = local[game.sourceId]
            result[game.sourceId] = (inst ?: game).copy(
                title = inst?.title ?: game.title,
                installed = inst?.installed ?: false,
                importedMinutes = maxOf(game.importedMinutes, localPlay?.minutes ?: 0L),
                lastPlayedMs = listOfNotNull(game.lastPlayedMs, inst?.lastPlayedMs, localPlay?.lastPlayedMs).maxOrNull(),
                artwork = (inst?.artwork ?: localArtwork(root, game.sourceId)).orFrom(game.artwork),
            )
        }
        installed.values.forEach { game ->
            val localPlay = local[game.sourceId]
            result[game.sourceId] = game.copy(
                importedMinutes = maxOf(game.importedMinutes, localPlay?.minutes ?: 0L),
                lastPlayedMs = listOfNotNull(game.lastPlayedMs, localPlay?.lastPlayedMs).maxOrNull(),
            )
        }
        // Without the Web API: owned games the client has played, named through the store.
        if (owned.isEmpty()) {
            var lookups = 0
            local.forEach { (appId, play) ->
                if (appId in result || appId in toolAppIds) return@forEach
                val cached = nameCache[appId] ?: if (lookups < maxLookups) {
                    lookups++
                    storeName(appId)?.also { nameCache[appId] = it }
                } else {
                    null
                }
                val (name, type) = cached ?: return@forEach
                if (type != "game") return@forEach
                result[appId] = DetectedGame(
                    source = GameSource.STEAM,
                    sourceId = appId,
                    title = name,
                    installed = false,
                    launchUri = launchUri(appId),
                    installUri = installUri(appId),
                    uninstallCommand = uninstallUri(appId),
                    storeUri = storeUri(appId),
                    importedMinutes = play.minutes,
                    lastPlayedMs = play.lastPlayedMs,
                    artwork = defaultArtwork(appId, root),
                    steamAppId = appId,
                )
            }
            if (message == null && apiKey.isBlank()) {
                message = "Para ver toda tu biblioteca de Steam (también lo no instalado) agrega tu clave de Steam Web API en Ajustes."
            }
        }
        return ScanResult(GameSource.STEAM, result.values.toList(), complete = true, message = message)
    }

    fun parseVdfForTest(text: String): VdfNode = Vdf.parse(text)
}
