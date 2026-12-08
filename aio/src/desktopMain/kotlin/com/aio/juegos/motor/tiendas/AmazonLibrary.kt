package com.aio.juegos.motor.tiendas

import com.aio.juegos.motor.ArtworkRef
import com.aio.juegos.motor.DetectedGame
import com.aio.juegos.motor.GameArtwork
import com.aio.juegos.motor.GameSource
import com.aio.juegos.motor.MediaType
import com.aio.juegos.motor.ScanResult
import com.aio.juegos.motor.WinEnv
import java.nio.file.Files
import java.nio.file.Path

/** Amazon Games (Prime Gaming): installed and owned games from the client's own SQLite files. */
internal object AmazonLibrary {
    private fun sqlDir(): Path = WinEnv.localAppData.resolve("Amazon Games").resolve("Data").resolve("Games").resolve("Sql")

    fun playUri(id: String) = "amazon-games://play/$id"

    private fun pick(row: Map<String, String?>, vararg names: String): String? =
        names.firstNotNullOfOrNull { name -> row.entries.firstOrNull { it.key.equals(name, true) }?.value?.takeIf { it.isNotBlank() } }

    fun scan(): ScanResult {
        val dir = sqlDir()
        if (!Files.isDirectory(dir)) {
            return ScanResult(GameSource.AMAZON, emptyList(), complete = false, message = "Amazon Games no está instalado")
        }
        val installed = SqliteReader.read(dir.resolve("GameInstallInfo.sqlite")) { c ->
            SqliteReader.rows(c, "SELECT * FROM DbSet")
        }.orEmpty().mapNotNull { row ->
            val id = pick(row, "Id", "ProductId") ?: return@mapNotNull null
            val title = pick(row, "ProductTitle", "Title") ?: return@mapNotNull null
            val directory = pick(row, "InstallDirectory")
            val isInstalled = pick(row, "Installed")?.let { it == "1" || it.equals("true", true) } ?: (directory != null)
            id to DetectedGame(
                source = GameSource.AMAZON,
                sourceId = id,
                title = title,
                installed = isInstalled && directory != null && Files.isDirectory(Path.of(directory)),
                installDir = directory,
                launchUri = playUri(id),
                installUri = playUri(id),
                storeUri = playUri(id),
            )
        }.toMap(LinkedHashMap())

        val products = SqliteReader.read(dir.resolve("GameProductInfo.sqlite")) { c ->
            SqliteReader.rows(c, "SELECT * FROM DbSet")
        }.orEmpty()
        products.forEach { row ->
            val id = pick(row, "Id", "ProductIdStr", "ProductId") ?: return@forEach
            val title = pick(row, "ProductTitle", "Title") ?: return@forEach
            val icon = pick(row, "ProductIconUrl")?.let { ArtworkRef(it, MediaType.IMAGE) }
            val logo = pick(row, "ProductLogoUrl")?.let { ArtworkRef(it, MediaType.IMAGE) }
            val hero = pick(row, "BackgroundUrl1", "ProductBackgroundUrl")?.let { ArtworkRef(it, MediaType.IMAGE) }
            val artwork = GameArtwork(cover = null, hero = hero, logo = logo, icon = icon)
            val developer = pick(row, "DevelopersJson")?.trim('[', ']')?.split(',')?.firstOrNull()?.trim('"', ' ')
            val publisher = pick(row, "ProductPublisher")
            val existing = installed[id]
            installed[id] = existing?.copy(artwork = artwork, developer = developer, publisher = publisher)
                ?: DetectedGame(
                    source = GameSource.AMAZON,
                    sourceId = id,
                    title = title,
                    installed = false,
                    launchUri = playUri(id),
                    installUri = playUri(id),
                    storeUri = playUri(id),
                    developer = developer,
                    publisher = publisher,
                    artwork = artwork,
                )
        }
        return ScanResult(GameSource.AMAZON, installed.values.toList(), complete = true)
    }
}
