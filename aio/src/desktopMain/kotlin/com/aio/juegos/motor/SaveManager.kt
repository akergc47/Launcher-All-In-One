package com.aio.juegos.motor

import com.aio.juegos.motor.tiendas.SteamLibrary
import java.io.BufferedReader
import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardCopyOption
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import org.json.JSONArray
import org.json.JSONObject
import org.yaml.snakeyaml.LoaderOptions
import org.yaml.snakeyaml.Yaml

/** One save rule of the Ludusavi manifest (a path pattern with tags and conditions). */
internal data class SaveRule(val pattern: String, val tags: List<String>, val windowsOnly: Boolean, val stores: List<String>)

internal data class ManifestEntry(
    val title: String,
    val rules: List<SaveRule>,
    val installDirNames: List<String>,
    val steamId: String?,
    val gogId: String?,
)

/**
 * The Ludusavi manifest (built from PCGamingWiki): where thousands of games keep their saves.
 * The file is downloaded once into Manifiestos and refreshed every two weeks. An index of titles
 * and store ids is built in one pass; a game's own block is parsed only when it is needed.
 */
internal class LudusaviManifest(private val file: Path) {
    companion object {
        const val Url = "https://raw.githubusercontent.com/mtkennerly/ludusavi-manifest/master/data/manifest.yaml"
        private const val MaxAgeMs = 14L * 24 * 60 * 60 * 1000

        fun normalizeTitle(title: String): String =
            title.lowercase(Locale.ROOT).replace("&", "and").filter { it.isLetterOrDigit() }

        /** "Foo: Bar": → Foo: Bar   'Foo''s': → Foo's   Plain: → Plain */
        fun parseTopLevelKey(line: String): String? {
            if (line.isEmpty() || line[0].isWhitespace() || line.startsWith("#") || line.startsWith("---")) return null
            val trimmed = line.trimEnd()
            if (!trimmed.endsWith(":")) return null
            val raw = trimmed.dropLast(1)
            return when {
                raw.startsWith("'") && raw.endsWith("'") && raw.length >= 2 -> raw.substring(1, raw.length - 1).replace("''", "'")
                raw.startsWith("\"") && raw.endsWith("\"") && raw.length >= 2 ->
                    raw.substring(1, raw.length - 1).replace("\\\"", "\"").replace("\\\\", "\\")
                else -> raw
            }
        }
    }

    private data class IndexEntry(val title: String, val line: Int)

    @Volatile private var titleIndex: Map<String, IndexEntry>? = null
    @Volatile private var steamIndex: Map<String, IndexEntry>? = null
    @Volatile private var gogIndex: Map<String, IndexEntry>? = null

    val isDownloaded: Boolean get() = Files.isRegularFile(file)

    fun needsRefresh(): Boolean = !isDownloaded ||
        runCatching { System.currentTimeMillis() - Files.getLastModifiedTime(file).toMillis() > MaxAgeMs }.getOrDefault(true)

    fun download(onProgress: (Float) -> Unit = {}) {
        Http.download(Url, file, onProgress = onProgress)
        titleIndex = null
        steamIndex = null
        gogIndex = null
    }

    @Synchronized
    private fun ensureIndex() {
        if (titleIndex != null || !isDownloaded) return
        val titles = HashMap<String, IndexEntry>(40_000)
        val steam = HashMap<String, IndexEntry>(20_000)
        val gog = HashMap<String, IndexEntry>(10_000)
        var current: IndexEntry? = null
        var inSteam = false
        var inGog = false
        Files.newBufferedReader(file).use { reader: BufferedReader ->
            var lineNo = 0
            while (true) {
                val line = reader.readLine() ?: break
                lineNo++
                val key = parseTopLevelKey(line)
                if (key != null) {
                    current = IndexEntry(key, lineNo)
                    titles.putIfAbsent(normalizeTitle(key), current!!)
                    inSteam = false
                    inGog = false
                    continue
                }
                val entry = current ?: continue
                when {
                    line == "  steam:" -> { inSteam = true; inGog = false }
                    line == "  gog:" -> { inGog = true; inSteam = false }
                    line.startsWith("    id: ") && (inSteam || inGog) -> {
                        val id = line.substringAfter("id:").trim().trim('\'', '"')
                        if (inSteam) steam.putIfAbsent(id, entry) else gog.putIfAbsent(id, entry)
                        inSteam = false
                        inGog = false
                    }
                    line.length > 2 && line[0] == ' ' && line[1] == ' ' && line[2] != ' ' -> { inSteam = false; inGog = false }
                }
            }
        }
        titleIndex = titles
        steamIndex = steam
        gogIndex = gog
    }

    fun find(title: String, steamId: String?, gogId: String?): ManifestEntry? {
        ensureIndex()
        val hit = steamId?.let { steamIndex?.get(it) }
            ?: gogId?.let { gogIndex?.get(it) }
            ?: titleIndex?.get(normalizeTitle(title))
            ?: return null
        return readEntry(hit)
    }

    private fun readEntry(hit: IndexEntry): ManifestEntry? {
        val block = StringBuilder()
        Files.newBufferedReader(file).use { reader ->
            var lineNo = 0
            while (true) {
                val line = reader.readLine() ?: break
                lineNo++
                if (lineNo < hit.line) continue
                if (lineNo > hit.line && parseTopLevelKey(line) != null) break
                if (lineNo == hit.line) block.append("entry:\n") else block.append(line).append('\n')
            }
        }
        @Suppress("UNCHECKED_CAST")
        val root = runCatching {
            Yaml(LoaderOptions().apply { codePointLimit = 10_000_000 }).load<Map<String, Any?>>(block.toString())
        }.getOrNull()?.get("entry") as? Map<String, Any?> ?: return ManifestEntry(hit.title, emptyList(), emptyList(), null, null)
        val rules = (root["files"] as? Map<*, *>).orEmpty().mapNotNull { (pattern, spec) ->
            val p = pattern?.toString() ?: return@mapNotNull null
            val specMap = spec as? Map<*, *>
            val tags = (specMap?.get("tags") as? List<*>).orEmpty().map { it.toString() }
            val whens = (specMap?.get("when") as? List<*>).orEmpty().mapNotNull { it as? Map<*, *> }
            val oses = whens.mapNotNull { it["os"]?.toString() }
            val stores = whens.mapNotNull { it["store"]?.toString() }
            SaveRule(p, tags, windowsOnly = oses.isNotEmpty() && "windows" in oses, stores = stores)
        }.filter { rule ->
            // Keep Windows rules and rules without an OS condition.
            val whenOs = rule.windowsOnly
            whenOs || !rule.pattern.startsWith("<xdg") && !rule.pattern.startsWith("<home>/Library")
        }
        val installDirs = (root["installDir"] as? Map<*, *>).orEmpty().keys.mapNotNull { it?.toString() }
        val steamId = (root["steam"] as? Map<*, *>)?.get("id")?.toString()
        val gogId = (root["gog"] as? Map<*, *>)?.get("id")?.toString()
        return ManifestEntry(hit.title, rules, installDirs, steamId, gogId)
    }
}

/** A folder holding a game's saves, with the files found there. */
internal data class SaveLocation(
    val folder: Path,
    val files: List<Path>,
    val fromManifest: Boolean,
    val pattern: String? = null,
) {
    val totalBytes: Long get() = files.sumOf { runCatching { Files.size(it) }.getOrDefault(0L) }
    val newestMs: Long? get() = files.maxOfOrNull { runCatching { Files.getLastModifiedTime(it).toMillis() }.getOrDefault(0L) }
}

internal data class SaveBackup(val file: Path, val createdMs: Long, val sizeBytes: Long, val label: String)

/** Finds where a game keeps its saves and makes, restores and imports save backups. */
internal class SaveManager(private val manifest: LudusaviManifest, private val backupsRoot: Path) {
    private val stamp = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")

    fun expand(pattern: String, game: Game, steamRoot: Path?, steamAccountId: String?): String? {
        val base = game.installDir?.replace('\\', '/')
        val gameDirName = game.installDir?.let { Paths.get(it).fileName?.toString() }
        val replacements = mapOf(
            "<base>" to base,
            "<game>" to gameDirName,
            "<root>" to (if (game.source == GameSource.STEAM) steamRoot?.toString()?.replace('\\', '/') else base?.substringBeforeLast('/')),
            "<home>" to WinEnv.userHome.toString().replace('\\', '/'),
            "<storeUserId>" to steamAccountId,
            "<osUserName>" to WinEnv.userName,
            "<winAppData>" to WinEnv.appData.toString().replace('\\', '/'),
            "<winLocalAppData>" to WinEnv.localAppData.toString().replace('\\', '/'),
            "<winLocalAppDataLow>" to WinEnv.localLow.toString().replace('\\', '/'),
            "<winDocuments>" to WinEnv.documents.toString().replace('\\', '/'),
            "<winPublic>" to WinEnv.publicDir.toString().replace('\\', '/'),
            "<winProgramData>" to WinEnv.programData.toString().replace('\\', '/'),
            "<winDir>" to WinEnv.winDir.toString().replace('\\', '/'),
            "<storeGameId>" to game.sourceId,
        )
        var out = pattern
        for ((key, value) in replacements) {
            if (out.contains(key)) {
                if (value == null) {
                    // <storeUserId> unknown: match any user folder.
                    if (key == "<storeUserId>") out = out.replace(key, "*") else return null
                } else {
                    out = out.replace(key, value)
                }
            }
        }
        if (out.contains('<')) return null // a placeholder for another OS
        return out
    }

    /** Resolves a glob path (with *, ** and ? wildcards) to the files that exist. */
    fun glob(pattern: String): Pair<Path, List<Path>>? {
        val segments = pattern.replace('\\', '/').split('/')
        val firstWild = segments.indexOfFirst { it.contains('*') || it.contains('?') || it.contains('[') }
        val baseText = (if (firstWild < 0) segments else segments.take(firstWild)).joinToString("/")
        val base = runCatching { Paths.get(baseText) }.getOrNull() ?: return null
        if (!Files.exists(base)) return null
        if (firstWild < 0) {
            return if (Files.isDirectory(base)) {
                base to listFiles(base, 12)
            } else {
                (base.parent ?: base) to listOf(base)
            }
        }
        val rest = segments.drop(firstWild).joinToString("/")
        val matcher = FileSystems.getDefault().getPathMatcher("glob:" + rest)
        val depth = if (rest.contains("**")) 12 else segments.size - firstWild
        val matched = runCatching {
            Files.walk(base, depth).use { stream ->
                stream.filter { path ->
                    path != base && matcher.matches(base.relativize(path).toString().replace('\\', '/').let { Paths.get(it) })
                }.toList()
            }
        }.getOrDefault(emptyList())
        val files = matched.flatMap { if (Files.isDirectory(it)) listFiles(it, 12) else listOf(it) }.distinct()
        if (files.isEmpty()) return null
        return base to files
    }

    private fun listFiles(dir: Path, depth: Int): List<Path> = runCatching {
        Files.walk(dir, depth).use { s -> s.filter { Files.isRegularFile(it) }.limit(5_000).toList() }
    }.getOrDefault(emptyList())

    fun locate(game: Game, steamRoot: Path? = SteamLibrary.findRoot()): List<SaveLocation> {
        val out = LinkedHashMap<Path, SaveLocation>()
        // 1. Folders the user set by hand.
        game.savePaths.forEach { raw ->
            val dir = runCatching { Paths.get(raw) }.getOrNull() ?: return@forEach
            if (Files.isDirectory(dir)) out[dir] = SaveLocation(dir, listFiles(dir, 12), fromManifest = false)
        }
        // 2. The Ludusavi manifest.
        val accountId = steamRoot?.let { SteamLibrary.users(it).firstOrNull()?.accountId?.toString() }
        val entry = runCatching { manifest.find(game.title, game.steamAppId, if (game.source == GameSource.GOG) game.sourceId else null) }.getOrNull()
        entry?.rules?.filter { it.tags.isEmpty() || "save" in it.tags }?.forEach { rule ->
            val expanded = expand(rule.pattern, game, steamRoot, accountId) ?: return@forEach
            val (base, files) = glob(expanded) ?: return@forEach
            val folder = commonFolder(files) ?: base
            val previous = out[folder]
            out[folder] = SaveLocation(folder, ((previous?.files ?: emptyList()) + files).distinct(), fromManifest = true, pattern = rule.pattern)
        }
        // 3. Common places named after the game.
        if (out.isEmpty()) heuristicFolders(game).forEach { dir -> out[dir] = SaveLocation(dir, listFiles(dir, 6), fromManifest = false) }
        return out.values.toList()
    }

    private fun commonFolder(files: List<Path>): Path? {
        if (files.isEmpty()) return null
        var common: Path? = files.first().parent
        for (f in files) {
            while (common != null && !f.startsWith(common)) common = common.parent
        }
        return common
    }

    fun heuristicFolders(game: Game): List<Path> {
        val wanted = LudusaviManifest.normalizeTitle(game.title)
        if (wanted.length < 3) return emptyList()
        val roots = listOf(
            WinEnv.documents.resolve("My Games"), WinEnv.documents, WinEnv.savedGames, WinEnv.appData,
            WinEnv.localAppData, WinEnv.localLow,
        )
        val found = ArrayList<Path>()
        for (root in roots) {
            if (!Files.isDirectory(root)) continue
            val children = runCatching { Files.list(root).use { it.toList() } }.getOrDefault(emptyList())
            for (child in children) {
                if (!Files.isDirectory(child)) continue
                val name = LudusaviManifest.normalizeTitle(child.fileName.toString())
                if (name == wanted || (name.length >= 4 && wanted.startsWith(name))) found.add(child)
                // Publisher folder (LocalLow\Publisher\Game).
                if (root == WinEnv.localLow || root == WinEnv.appData || root == WinEnv.localAppData) {
                    runCatching { Files.list(child).use { it.toList() } }.getOrDefault(emptyList())
                        .filter { Files.isDirectory(it) && LudusaviManifest.normalizeTitle(it.fileName.toString()) == wanted }
                        .forEach { found.add(it) }
                }
            }
        }
        game.installDir?.let { Paths.get(it) }?.let { dir ->
            listOf("saves", "save", "savegames", "savedata", "saved").map { dir.resolve(it) }.filter { Files.isDirectory(it) }.forEach { found.add(it) }
        }
        return found.distinct()
    }

    fun backupsFor(game: Game): Path = backupsRoot.resolve(ArtworkStore(backupsRoot).safeName(game.title.ifBlank { game.id }))

    fun listBackups(game: Game): List<SaveBackup> {
        val dir = backupsFor(game)
        if (!Files.isDirectory(dir)) return emptyList()
        return runCatching {
            Files.list(dir).use { s -> s.filter { it.fileName.toString().endsWith(".zip") }.toList() }
        }.getOrDefault(emptyList()).map { file ->
            SaveBackup(
                file = file,
                createdMs = runCatching { Files.getLastModifiedTime(file).toMillis() }.getOrDefault(0L),
                sizeBytes = runCatching { Files.size(file) }.getOrDefault(0L),
                label = file.fileName.toString().removeSuffix(".zip"),
            )
        }.sortedByDescending { it.createdMs }
    }

    /** Zips every save location into Saves\<game>\<date>.zip, with a small index to restore it later. */
    fun backup(game: Game, locations: List<SaveLocation>, label: String = "copia"): SaveBackup? {
        val withFiles = locations.filter { it.files.isNotEmpty() }
        if (withFiles.isEmpty()) return null
        val dir = backupsFor(game).also { Files.createDirectories(it) }
        val name = "${LocalDateTime.now().format(stamp)}_${label.replace(Regex("[^A-Za-z0-9_-]"), "")}.zip"
        val target = dir.resolve(name)
        val index = JSONArray()
        ZipOutputStream(Files.newOutputStream(target)).use { zip ->
            withFiles.forEachIndexed { i, location ->
                index.put(JSONObject().put("index", i).put("folder", location.folder.toString()))
                location.files.forEach { file ->
                    val relative = runCatching { location.folder.relativize(file).toString().replace('\\', '/') }.getOrNull() ?: return@forEach
                    zip.putNextEntry(ZipEntry("$i/$relative"))
                    runCatching { Files.copy(file, zip) }
                    zip.closeEntry()
                }
            }
            zip.putNextEntry(ZipEntry("aio-save.json"))
            zip.write(JSONObject().put("game", game.title).put("gameId", game.id).put("locations", index).toString(1).toByteArray())
            zip.closeEntry()
        }
        return listBackups(game).firstOrNull { it.file == target }
    }

    /** Puts a Aio backup back where it came from (after saving the current state). */
    fun restore(game: Game, backup: Path, currentLocations: List<SaveLocation>): Int {
        backup(game, currentLocations, "antes-de-restaurar")
        val folders = HashMap<String, Path>()
        ZipInputStream(Files.newInputStream(backup)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (entry.name == "aio-save.json") {
                    val json = JSONObject(String(zip.readBytes()))
                    val locations = json.optJSONArray("locations") ?: JSONArray()
                    for (i in 0 until locations.length()) {
                        val loc = locations.getJSONObject(i)
                        folders[loc.optInt("index").toString()] = Paths.get(loc.getString("folder"))
                    }
                }
                entry = zip.nextEntry
            }
        }
        var restored = 0
        ZipInputStream(Files.newInputStream(backup)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && entry.name != "aio-save.json") {
                    val idx = entry.name.substringBefore('/')
                    val relative = entry.name.substringAfter('/')
                    val folder = folders[idx]
                    if (folder != null && relative.isNotBlank()) {
                        val target = folder.resolve(relative).normalize()
                        if (target.startsWith(folder)) {
                            Files.createDirectories(target.parent)
                            Files.copy(zip, target, StandardCopyOption.REPLACE_EXISTING)
                            restored++
                        }
                    }
                }
                entry = zip.nextEntry
            }
        }
        return restored
    }

    /**
     * Puts the user's own save (a file, a folder or a .zip) into [target]. With [replace] the
     * folder's current files are removed first; otherwise the new files are added next to them
     * (same names are overwritten). A backup is always made first.
     */
    fun importSave(game: Game, source: Path, target: Path, replace: Boolean, currentLocations: List<SaveLocation>): Int {
        backup(game, currentLocations, "antes-de-importar")
        Files.createDirectories(target)
        if (replace) {
            runCatching {
                Files.walk(target).use { s ->
                    s.sorted(Comparator.reverseOrder()).filter { it != target }.forEach { Files.deleteIfExists(it) }
                }
            }
        }
        var copied = 0
        when {
            Files.isDirectory(source) -> {
                Files.walk(source).use { stream ->
                    stream.filter { Files.isRegularFile(it) }.forEach { file ->
                        val dest = target.resolve(source.relativize(file).toString()).normalize()
                        if (dest.startsWith(target)) {
                            Files.createDirectories(dest.parent)
                            Files.copy(file, dest, StandardCopyOption.REPLACE_EXISTING)
                            copied++
                        }
                    }
                }
            }
            source.fileName.toString().endsWith(".zip", true) -> {
                val isAioBackup = ZipInputStream(Files.newInputStream(source)).use { zip ->
                    generateSequence { zip.nextEntry }.any { it.name == "aio-save.json" }
                }
                if (isAioBackup) return restore(game, source, currentLocations)
                ZipInputStream(Files.newInputStream(source)).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory) {
                            val dest = target.resolve(entry.name).normalize()
                            if (dest.startsWith(target)) {
                                Files.createDirectories(dest.parent)
                                Files.copy(zip, dest, StandardCopyOption.REPLACE_EXISTING)
                                copied++
                            }
                        }
                        entry = zip.nextEntry
                    }
                }
            }
            Files.isRegularFile(source) -> {
                Files.copy(source, target.resolve(source.fileName.toString()), StandardCopyOption.REPLACE_EXISTING)
                copied++
            }
        }
        return copied
    }
}
