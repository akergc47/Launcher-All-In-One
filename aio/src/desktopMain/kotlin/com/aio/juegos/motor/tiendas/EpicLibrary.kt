package com.aio.juegos.motor.tiendas

import com.aio.juegos.motor.ArtworkRef
import com.aio.juegos.motor.DetectedGame
import com.aio.juegos.motor.GameArtwork
import com.aio.juegos.motor.GameSource
import com.aio.juegos.motor.MediaType
import com.aio.juegos.motor.ScanResult
import com.aio.juegos.motor.WinEnv
import com.aio.juegos.motor.WinRegistry
import com.aio.juegos.motor.optStringOrNull
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.Base64
import org.json.JSONArray
import org.json.JSONObject

/**
 * Epic Games: installed games from the launcher's manifests (*.item) and the owned library from the
 * launcher's catalog cache (catcache.bin, base64 JSON). Launching and installing go through the
 * launcher's own protocol, so its login and cloud saves keep working.
 */
internal object EpicLibrary {
    private data class CatalogEntry(
        val catalogItemId: String,
        val namespace: String,
        val appName: String?,
        val title: String,
        val developer: String?,
        val isGame: Boolean,
        val artwork: GameArtwork,
    )

    fun appUri(namespace: String?, catalogItemId: String?, appName: String, action: String): String {
        val id = if (!namespace.isNullOrBlank() && !catalogItemId.isNullOrBlank()) {
            "$namespace%3A$catalogItemId%3A$appName"
        } else {
            appName
        }
        val silent = if (action == "launch") "&silent=true" else ""
        return "com.epicgames.launcher://apps/$id?action=$action$silent"
    }

    fun manifestsDir(): Path? {
        val fromRegistry = WinRegistry.queryValue("HKLM\\SOFTWARE\\WOW6432Node\\Epic Games\\EpicGamesLauncher", "AppDataPath")
            ?.let { runCatching { Paths.get(it).resolve("Manifests") }.getOrNull() }
        return listOfNotNull(
            fromRegistry,
            WinEnv.programData.resolve("Epic").resolve("EpicGamesLauncher").resolve("Data").resolve("Manifests"),
        ).firstOrNull { Files.isDirectory(it) }
    }

    fun catalogCacheFile(): Path = WinEnv.localAppData.resolve("EpicGamesLauncher").resolve("Saved").resolve("Data")
        .resolve("Catalog").resolve("catcache.bin")

    fun parseManifest(text: String): DetectedGame? {
        val json = runCatching { JSONObject(text) }.getOrNull() ?: return null
        val appName = json.optStringOrNull("AppName") ?: return null
        val main = json.optStringOrNull("MainGameAppName")
        if (main != null && main != appName) return null // DLC
        if (json.optBoolean("bIsIncompleteInstall", false)) return null
        val categories = json.optJSONArray("AppCategories")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
        if (categories.isNotEmpty() && "games" !in categories && "applications" !in categories) return null
        val title = json.optStringOrNull("DisplayName") ?: appName
        val location = json.optStringOrNull("InstallLocation")
        val exe = json.optStringOrNull("LaunchExecutable")?.let { exe -> location?.let { Paths.get(it).resolve(exe).toString() } }
        val namespace = json.optStringOrNull("CatalogNamespace")
        val itemId = json.optStringOrNull("CatalogItemId")
        return DetectedGame(
            source = GameSource.EPIC,
            sourceId = appName,
            title = title,
            installed = location != null,
            installDir = location,
            exePath = exe,
            launchUri = appUri(namespace, itemId, appName, "launch"),
            installUri = appUri(namespace, itemId, appName, "install"),
            uninstallCommand = appUri(namespace, itemId, appName, "uninstall"),
            storeUri = "com.epicgames.launcher://store/",
            sizeBytes = json.optLong("InstallSize", 0L).takeIf { it > 0 },
        )
    }

    fun installedGames(): List<DetectedGame> {
        val dir = manifestsDir() ?: return emptyList()
        val files = runCatching {
            Files.list(dir).use { s -> s.filter { it.fileName.toString().endsWith(".item", true) }.toList() }
        }.getOrDefault(emptyList())
        return files.mapNotNull { runCatching { parseManifest(Files.readString(it)) }.getOrNull() }
    }

    private fun keyImages(item: JSONObject): GameArtwork {
        val images = item.optJSONArray("keyImages") ?: return GameArtwork()
        val byType = HashMap<String, String>()
        for (i in 0 until images.length()) {
            val image = images.optJSONObject(i) ?: continue
            val type = image.optString("type")
            val url = image.optString("url").takeIf { it.isNotBlank() } ?: continue
            byType.putIfAbsent(type, url)
        }
        fun ref(vararg types: String) = types.firstNotNullOfOrNull { byType[it] }?.let { ArtworkRef(it, MediaType.IMAGE) }
        return GameArtwork(
            cover = ref("DieselGameBoxTall", "OfferImageTall", "Thumbnail"),
            hero = ref("DieselGameBox", "OfferImageWide", "DieselStoreFrontWide"),
            logo = ref("DieselGameBoxLogo"),
            icon = ref("Thumbnail"),
        )
    }

    private fun parseCatalog(text: String): List<CatalogEntry> {
        val decoded = runCatching { String(Base64.getDecoder().decode(text.trim()), Charsets.UTF_8) }.getOrNull() ?: text
        val array = runCatching { JSONArray(decoded) }.getOrNull() ?: return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val id = item.optStringOrNull("id") ?: return@mapNotNull null
            val title = item.optStringOrNull("title") ?: return@mapNotNull null
            val namespace = item.optStringOrNull("namespace") ?: return@mapNotNull null
            val categories = item.optJSONArray("categories")?.let { a ->
                (0 until a.length()).mapNotNull { a.optJSONObject(it)?.optString("path") }
            }.orEmpty()
            val isDlc = item.has("mainGameItem") && !item.isNull("mainGameItem")
            val isGame = !isDlc && ("games" in categories || categories.isEmpty()) &&
                "addons" !in categories && "digitalextras" !in categories && "engines" !in categories
            val appName = item.optJSONArray("releaseInfo")?.let { releases ->
                (0 until releases.length()).firstNotNullOfOrNull { releases.optJSONObject(it)?.optStringOrNull("appId") }
            }
            CatalogEntry(
                catalogItemId = id,
                namespace = namespace,
                appName = appName,
                title = title,
                developer = item.optStringOrNull("developer"),
                isGame = isGame,
                artwork = keyImages(item),
            )
        }
    }

    fun scan(): ScanResult {
        val manifests = manifestsDir()
        val cacheFile = catalogCacheFile()
        if (manifests == null && !Files.isRegularFile(cacheFile)) {
            return ScanResult(GameSource.EPIC, emptyList(), complete = false, message = "Epic Games Launcher no está instalado")
        }
        val result = LinkedHashMap<String, DetectedGame>()
        val catalog = runCatching { parseCatalog(Files.readString(cacheFile)) }.getOrDefault(emptyList())
        val catalogByApp = catalog.filter { it.appName != null }.associateBy { it.appName!! }
        installedGames().forEach { game ->
            val entry = catalogByApp[game.sourceId]
            result[game.sourceId] = game.copy(
                title = entry?.title ?: game.title,
                developer = entry?.developer,
                artwork = entry?.artwork ?: game.artwork,
            )
        }
        catalog.filter { it.isGame && it.appName != null }.forEach { entry ->
            val appName = entry.appName!!
            if (appName in result) return@forEach
            result[appName] = DetectedGame(
                source = GameSource.EPIC,
                sourceId = appName,
                title = entry.title,
                installed = false,
                launchUri = appUri(entry.namespace, entry.catalogItemId, appName, "launch"),
                installUri = appUri(entry.namespace, entry.catalogItemId, appName, "install"),
                storeUri = "com.epicgames.launcher://store/",
                developer = entry.developer,
                artwork = entry.artwork,
            )
        }
        return ScanResult(GameSource.EPIC, result.values.toList(), complete = manifests != null)
    }
}
