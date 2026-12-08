package com.aio.juegos.motor

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import org.json.JSONArray
import org.json.JSONObject

/**
 * The game library on disk: Biblioteca\games.json (the games) and Biblioteca\sessions.json (the
 * play sessions). Writes go through a temporary file and a backup of the previous version is kept.
 */
internal class GameDatabase(private val folder: Path) {
    private val gamesFile: Path get() = folder.resolve("games.json")
    private val sessionsFile: Path get() = folder.resolve("sessions.json")
    private val lock = Any()

    fun loadGames(): List<Game> = synchronized(lock) {
        readArray(gamesFile)?.let { array ->
            (0 until array.length()).mapNotNull { array.optJSONObject(it)?.let(Game::fromJson) }
        } ?: readArray(backup(gamesFile))?.let { array ->
            (0 until array.length()).mapNotNull { array.optJSONObject(it)?.let(Game::fromJson) }
        }.orEmpty()
    }

    fun saveGames(games: List<Game>) = synchronized(lock) {
        writeAtomically(gamesFile, JSONArray(games.map { it.toJson() }).toString(1))
    }

    fun loadSessions(): List<PlaySession> = synchronized(lock) {
        readArray(sessionsFile)?.let { array ->
            (0 until array.length()).mapNotNull { array.optJSONObject(it)?.let(PlaySession::fromJson) }
        }.orEmpty()
    }

    fun saveSessions(sessions: List<PlaySession>) = synchronized(lock) {
        writeAtomically(sessionsFile, JSONArray(sessions.map { it.toJson() }).toString())
    }

    fun exportTo(target: Path, games: List<Game>, sessions: List<PlaySession>) {
        val json = JSONObject()
            .put("format", "aio-games")
            .put("version", 1)
            .put("games", JSONArray(games.map { it.toJson() }))
            .put("sessions", JSONArray(sessions.map { it.toJson() }))
        writeAtomically(target, json.toString(1))
    }

    fun importFrom(source: Path): Pair<List<Game>, List<PlaySession>>? = runCatching {
        val json = JSONObject(Files.readString(source))
        val games = json.optJSONArray("games") ?: JSONArray()
        val sessions = json.optJSONArray("sessions") ?: JSONArray()
        (0 until games.length()).mapNotNull { games.optJSONObject(it)?.let(Game::fromJson) } to
            (0 until sessions.length()).mapNotNull { sessions.optJSONObject(it)?.let(PlaySession::fromJson) }
    }.getOrNull()

    private fun backup(file: Path): Path = file.resolveSibling(file.fileName.toString() + ".bak")

    private fun readArray(file: Path): JSONArray? {
        if (!Files.isRegularFile(file)) return null
        return runCatching { JSONArray(Files.readString(file)) }.getOrNull()
    }

    private fun writeAtomically(file: Path, text: String) {
        runCatching {
            Files.createDirectories(file.toAbsolutePath().parent)
            val temp = file.resolveSibling(file.fileName.toString() + ".tmp")
            Files.writeString(temp, text)
            if (Files.isRegularFile(file)) {
                runCatching { Files.copy(file, backup(file), StandardCopyOption.REPLACE_EXISTING) }
            }
            try {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            } catch (_: Exception) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING)
            }
        }
    }
}

/** Merges fresh scan results into the saved library without losing anything the user changed. */
internal object LibraryMerger {
    fun merge(existing: List<Game>, results: List<ScanResult>, now: Long = System.currentTimeMillis()): List<Game> {
        val byId = LinkedHashMap<String, Game>()
        existing.forEach { byId[it.id] = it }
        for (result in results) {
            val seen = HashSet<String>()
            for (detected in result.games) {
                seen += detected.id
                val current = byId[detected.id]
                byId[detected.id] = if (current == null) fromDetected(detected, now) else update(current, detected)
            }
            if (result.complete) {
                // Games of this store that the scan no longer finds are not installed any more; they stay owned.
                byId.values.filter { it.source == result.source && it.id !in seen && it.installed }
                    .forEach { gone ->
                        if (gone.source == GameSource.MANUAL) return@forEach
                        byId[gone.id] = gone.copy(installed = false)
                    }
            }
        }
        return dedupeInstalledPrograms(byId.values.toList())
    }

    fun fromDetected(d: DetectedGame, now: Long): Game = Game(
        id = d.id,
        source = d.source,
        sourceId = d.sourceId,
        title = d.title,
        installed = d.installed,
        installDir = d.installDir,
        exePath = d.exePath,
        launchArgs = d.launchArgs,
        launchUri = d.launchUri,
        installUri = d.installUri,
        uninstallCommand = d.uninstallCommand,
        storeUri = d.storeUri,
        sizeBytes = d.sizeBytes,
        developer = d.developer,
        publisher = d.publisher,
        releaseDate = d.releaseDate,
        genres = d.genres,
        artwork = d.artwork,
        importedMinutes = d.importedMinutes,
        lastPlayedMs = d.lastPlayedMs,
        addedMs = now,
        steamAppId = d.steamAppId,
        processNames = emptyList(),
    )

    fun update(g: Game, d: DetectedGame): Game {
        fun <T> keep(field: String, current: T, fresh: T): T = if (g.isEdited(field)) current else fresh
        var artwork = g.artwork
        for (kind in ArtworkKind.entries) {
            val field = Game.artworkField(kind)
            if (g.isEdited(field)) continue
            val fresh = d.artwork[kind]
            // Only move to the store's image when there is none yet or the old one was also the store's.
            if (fresh != null && (artwork[kind] == null || artwork[kind]?.isRemote == true)) {
                artwork = artwork.with(kind, fresh)
            }
        }
        return g.copy(
            title = keep(Game.FIELD_TITLE, g.title, d.title),
            installed = d.installed,
            installDir = keep(Game.FIELD_INSTALL_DIR, g.installDir, d.installDir ?: g.installDir),
            exePath = keep(Game.FIELD_EXE, g.exePath, d.exePath ?: g.exePath),
            launchArgs = keep(Game.FIELD_ARGS, g.launchArgs, d.launchArgs.ifBlank { g.launchArgs }),
            launchUri = d.launchUri ?: g.launchUri,
            installUri = d.installUri ?: g.installUri,
            uninstallCommand = d.uninstallCommand ?: g.uninstallCommand,
            storeUri = d.storeUri ?: g.storeUri,
            sizeBytes = d.sizeBytes ?: g.sizeBytes,
            developer = keep(Game.FIELD_DEVELOPER, g.developer, d.developer ?: g.developer),
            publisher = keep(Game.FIELD_PUBLISHER, g.publisher, d.publisher ?: g.publisher),
            releaseDate = keep(Game.FIELD_RELEASE, g.releaseDate, d.releaseDate ?: g.releaseDate),
            genres = keep(Game.FIELD_GENRES, g.genres, d.genres.ifEmpty { g.genres }),
            artwork = artwork,
            importedMinutes = maxOf(g.importedMinutes, d.importedMinutes),
            lastPlayedMs = listOfNotNull(g.lastPlayedMs, d.lastPlayedMs).maxOrNull(),
            steamAppId = d.steamAppId ?: g.steamAppId,
        )
    }

    /** A program found under "Apps & features" that a store already lists is dropped (same folder). */
    private fun dedupeInstalledPrograms(games: List<Game>): List<Game> {
        val storeDirs = games.filter { it.source != GameSource.INSTALLED && it.installDir != null }
            .map { it.installDir!!.lowercase().trimEnd('\\', '/') }
            .toSet()
        return games.filterNot { g ->
            g.source == GameSource.INSTALLED && g.installDir?.lowercase()?.trimEnd('\\', '/') in storeDirs
        }
    }
}
