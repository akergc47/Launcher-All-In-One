package com.aio.juegos.motor.tiendas

import com.aio.juegos.motor.ArtworkRef
import com.aio.juegos.motor.DetectedGame
import com.aio.juegos.motor.GameArtwork
import com.aio.juegos.motor.GameSource
import com.aio.juegos.motor.MediaType
import com.aio.juegos.motor.ProcessRunner
import com.aio.juegos.motor.ScanResult
import com.aio.juegos.motor.WinEnv
import com.aio.juegos.motor.WinRegistry
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import org.json.JSONArray
import org.json.JSONObject
import org.w3c.dom.Element

private fun stableId(text: String): String = Integer.toHexString(text.lowercase(Locale.ROOT).hashCode())

private fun gameFromFolder(source: GameSource, dir: Path, title: String? = null, sourceId: String? = null): DetectedGame? {
    val exe = ExeHeuristics.pickMainExe(dir, title) ?: return null
    val name = title ?: dir.fileName?.toString() ?: return null
    return DetectedGame(
        source = source,
        sourceId = sourceId ?: stableId(dir.toAbsolutePath().toString()),
        title = name,
        installed = true,
        installDir = dir.toString(),
        exePath = exe.toString(),
        sizeBytes = null,
    )
}

/** Ubisoft Connect: installed games registered by the launcher. */
internal object UbisoftLibrary {
    private const val InstallsKey = "HKLM\\SOFTWARE\\WOW6432Node\\Ubisoft\\Launcher\\Installs"

    fun scan(): ScanResult {
        val ids = WinRegistry.subKeys(InstallsKey)
        if (ids.isEmpty() && !WinRegistry.keyExists(InstallsKey)) {
            return ScanResult(GameSource.UBISOFT, emptyList(), complete = false, message = "Ubisoft Connect no está instalado")
        }
        val names = WinRegistry.installedPrograms()
            .filter { it.keyName.startsWith("Uplay Install ", true) }
            .associate { it.keyName.removePrefix("Uplay Install ").trim() to it.displayName }
        val games = ids.mapNotNull { id ->
            val dir = WinRegistry.queryValue("$InstallsKey\\$id", "InstallDir")?.let { runCatching { Paths.get(it) }.getOrNull() }
                ?: return@mapNotNull null
            if (!Files.isDirectory(dir)) return@mapNotNull null
            val title = names[id] ?: dir.fileName?.toString() ?: return@mapNotNull null
            DetectedGame(
                source = GameSource.UBISOFT,
                sourceId = id,
                title = title,
                installed = true,
                installDir = dir.toString(),
                exePath = ExeHeuristics.pickMainExe(dir, title)?.toString(),
                launchUri = "uplay://launch/$id/0",
                installUri = "uplay://install/$id",
                uninstallCommand = "uplay://uninstall/$id",
            )
        }
        return ScanResult(GameSource.UBISOFT, games, complete = true)
    }
}

/** EA app and Battle.net: their installed games, found through "Apps & features". */
internal object PublisherLibraries {
    private val battleNetCodes = mapOf(
        "world of warcraft" to "WoW",
        "overwatch" to "Pro",
        "diablo iv" to "Fen",
        "diablo iii" to "D3",
        "diablo ii resurrected" to "OSI",
        "hearthstone" to "WTCG",
        "heroes of the storm" to "Hero",
        "starcraft ii" to "S2",
        "starcraft" to "S1",
        "warcraft iii" to "W3",
        "call of duty" to "Auks",
    )

    fun battleNetClient(): Path? = listOf(
        WinEnv.programFilesX86.resolve("Battle.net").resolve("Battle.net.exe"),
        WinEnv.programFiles.resolve("Battle.net").resolve("Battle.net.exe"),
    ).firstOrNull { Files.isRegularFile(it) }

    private fun scanPublisher(source: GameSource, publisherMatch: Regex, skipNames: Regex): ScanResult {
        val programs = WinRegistry.installedPrograms().filter { p ->
            p.publisher?.let(publisherMatch::containsMatchIn) == true && !skipNames.containsMatchIn(p.displayName)
        }
        val games = programs.mapNotNull { program ->
            val dir = program.installLocation?.let { runCatching { Paths.get(it) }.getOrNull() }?.takeIf { Files.isDirectory(it) }
                ?: return@mapNotNull null
            val exe = ExeHeuristics.pickMainExe(dir, program.displayName)
            var launchUri: String? = null
            if (source == GameSource.BATTLENET) {
                val code = battleNetCodes.entries.firstOrNull { program.displayName.lowercase(Locale.ROOT).startsWith(it.key) }?.value
                if (code != null) launchUri = "battlenet://$code"
            }
            if (exe == null && launchUri == null) return@mapNotNull null
            DetectedGame(
                source = source,
                sourceId = stableId(program.keyName),
                title = program.displayName,
                installed = true,
                installDir = dir.toString(),
                exePath = exe?.toString(),
                launchUri = launchUri,
                uninstallCommand = program.uninstallString,
                sizeBytes = program.estimatedSizeKb?.times(1024),
                publisher = program.publisher,
            )
        }
        return ScanResult(source, games, complete = true)
    }

    fun scanEa(): ScanResult = scanPublisher(
        GameSource.EA,
        Regex("Electronic Arts|EA Swiss|Respawn|Criterion", RegexOption.IGNORE_CASE),
        Regex("^(EA app|EA Desktop|Origin|EA Anti ?Cheat)", RegexOption.IGNORE_CASE),
    )

    fun scanBattleNet(): ScanResult = scanPublisher(
        GameSource.BATTLENET,
        Regex("Blizzard|Activision", RegexOption.IGNORE_CASE),
        Regex("^(Battle\\.net|Blizzard Battle\\.net)", RegexOption.IGNORE_CASE),
    )
}

/** Xbox app / Microsoft Store PC games installed in XboxGames folders (Game Pass included). */
internal object XboxPcLibrary {
    data class XboxConfig(val identityName: String, val title: String, val executable: String?, val appId: String?, val logo: String?)

    fun parseConfig(xml: String): XboxConfig? = runCatching {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        }
        val doc = factory.newDocumentBuilder().parse(xml.byteInputStream())
        val identity = doc.getElementsByTagName("Identity").item(0) as? Element ?: return null
        val name = identity.getAttribute("Name").takeIf { it.isNotBlank() } ?: return null
        val visuals = doc.getElementsByTagName("ShellVisuals").item(0) as? Element
        val exe = doc.getElementsByTagName("Executable").item(0) as? Element
        XboxConfig(
            identityName = name,
            title = visuals?.getAttribute("DefaultDisplayName")?.takeIf { it.isNotBlank() && !it.startsWith("ms-resource") } ?: name,
            executable = exe?.getAttribute("Name")?.takeIf { it.isNotBlank() },
            appId = exe?.getAttribute("Id")?.takeIf { it.isNotBlank() },
            logo = visuals?.getAttribute("Square150x150Logo")?.takeIf { it.isNotBlank() }
                ?: visuals?.getAttribute("StoreLogo")?.takeIf { it.isNotBlank() },
        )
    }.getOrNull()

    /** Folders configured in the Xbox app (".GamingRoot" on each drive) plus the default XboxGames ones. */
    fun gameRoots(): List<Path> {
        val roots = LinkedHashSet<Path>()
        for (drive in WinEnv.driveRoots()) {
            roots.add(drive.resolve("XboxGames"))
            val gamingRoot = drive.resolve(".GamingRoot")
            if (Files.isRegularFile(gamingRoot)) {
                runCatching {
                    val bytes = Files.readAllBytes(gamingRoot)
                    val text = String(bytes, 8.coerceAtMost(bytes.size), (bytes.size - 8).coerceAtLeast(0), Charsets.UTF_16LE)
                    text.split('\u0000').map { it.trim() }.filter { it.isNotEmpty() }.forEach { part ->
                        runCatching { drive.resolve(part.trimStart('\\', '/')) }.getOrNull()?.let(roots::add)
                    }
                }
            }
        }
        return roots.filter { Files.isDirectory(it) }
    }

    private fun packageFamilies(): Map<String, String> {
        if (!WinEnv.isWindows) return emptyMap()
        val output = ProcessRunner.powershell(
            "Get-AppxPackage | ForEach-Object { \$_.Name + '|' + \$_.PackageFamilyName }",
            timeoutSeconds = 40,
        ).output
        return output.lines().mapNotNull { line ->
            val parts = line.trim().split('|')
            if (parts.size == 2 && parts[0].isNotBlank()) parts[0] to parts[1] else null
        }.toMap()
    }

    fun scan(): ScanResult {
        val roots = gameRoots()
        if (roots.isEmpty()) return ScanResult(GameSource.XBOX, emptyList(), complete = false, message = "No hay carpetas de Xbox Games")
        val families = packageFamilies()
        val games = roots.flatMap { root ->
            runCatching { Files.list(root).use { it.toList() } }.getOrDefault(emptyList())
        }.mapNotNull { gameDir ->
            val content = gameDir.resolve("Content")
            val config = content.resolve("MicrosoftGame.config")
            val parsed = runCatching { parseConfig(Files.readString(config)) }.getOrNull() ?: return@mapNotNull null
            val family = families[parsed.identityName]
            val launchUri = if (family != null && parsed.appId != null) "shell:AppsFolder\\$family!${parsed.appId}" else null
            val exe = parsed.executable?.let { content.resolve(it) }?.takeIf { Files.isRegularFile(it) }
            DetectedGame(
                source = GameSource.XBOX,
                sourceId = parsed.identityName,
                title = parsed.title,
                installed = true,
                installDir = content.toString(),
                exePath = if (launchUri == null) exe?.toString() else null,
                launchUri = launchUri,
                artwork = GameArtwork(
                    icon = parsed.logo?.let { content.resolve(it) }?.takeIf { Files.isRegularFile(it) }
                        ?.let { ArtworkRef(it.toString(), MediaType.IMAGE) },
                ),
            )
        }
        return ScanResult(GameSource.XBOX, games, complete = true)
    }
}

/**
 * Games installed by RecompLauncher / N64RecompLauncher. The launchers keep one folder per game
 * next to themselves (described in their games.json); the folders the user adds are scanned too.
 */
internal object RecompLibrary {
    fun defaultFolders(): List<Path> {
        val home = WinEnv.userHome
        val names = listOf("RecompLauncher", "N64RecompLauncher", "N64Recomp Launcher", "Recomp Launcher")
        val parents = listOf(WinEnv.localAppData, WinEnv.appData, home, home.resolve("Documents"), home.resolve("Desktop"), home.resolve("Downloads"), home.resolve("Games"))
        val fromRegistry = WinRegistry.installedPrograms()
            .filter { it.displayName.contains("Recomp", ignoreCase = true) }
            .mapNotNull { it.installLocation?.let { loc -> runCatching { Paths.get(loc) }.getOrNull() } }
        return (fromRegistry + parents.flatMap { p -> names.map { p.resolve(it) } }).distinct().filter { Files.isDirectory(it) }
    }

    private data class RecompEntry(val name: String, val folderName: String?)

    private fun readGamesJson(base: Path): List<RecompEntry> {
        val file = runCatching {
            Files.walk(base, 2).use { s -> s.filter { it.fileName.toString().equals("games.json", true) }.findFirst().orElse(null) }
        }.getOrNull() ?: return emptyList()
        val text = runCatching { Files.readString(file) }.getOrNull() ?: return emptyList()
        val out = ArrayList<RecompEntry>()
        fun collect(array: JSONArray) {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val name = obj.optString("name").ifBlank { obj.optString("title") }.takeIf { it.isNotBlank() } ?: continue
                out += RecompEntry(name, obj.optString("folderName").takeIf { it.isNotBlank() })
            }
        }
        runCatching {
            val trimmed = text.trim()
            if (trimmed.startsWith("[")) {
                collect(JSONArray(trimmed))
            } else {
                val root = JSONObject(trimmed)
                root.keys().forEach { key -> root.optJSONArray(key)?.let(::collect) }
            }
        }
        return out
    }

    fun scan(extraFolders: List<String>): ScanResult {
        val bases = (defaultFolders() + extraFolders.mapNotNull { runCatching { Paths.get(it) }.getOrNull() })
            .distinct().filter { Files.isDirectory(it) }
        if (bases.isEmpty()) {
            return ScanResult(GameSource.RECOMP, emptyList(), complete = false, message = "No se encontró RecompLauncher (agrega su carpeta en Ajustes)")
        }
        val games = LinkedHashMap<String, DetectedGame>()
        for (base in bases) {
            val entries = readGamesJson(base)
            val subDirs = runCatching {
                Files.walk(base, 2).use { s -> s.filter { Files.isDirectory(it) && it != base }.toList() }
            }.getOrDefault(emptyList())
            if (entries.isNotEmpty()) {
                for (entry in entries) {
                    val folder = entry.folderName ?: continue
                    val dir = subDirs.firstOrNull { it.fileName.toString().equals(folder, true) } ?: continue
                    gameFromFolder(GameSource.RECOMP, dir, entry.name)?.let { games[it.sourceId] = it }
                }
            }
            // Folders not described by games.json: any direct sub folder holding a game executable.
            val launcherExeNames = setOf("recomplauncher.exe", "n64recomplauncher.exe")
            runCatching { Files.list(base).use { it.toList() } }.getOrDefault(emptyList())
                .filter { Files.isDirectory(it) }
                .forEach { dir ->
                    if (games.values.any { it.installDir == dir.toString() }) return@forEach
                    val game = gameFromFolder(GameSource.RECOMP, dir) ?: return@forEach
                    if (game.exePath?.let { Paths.get(it).fileName.toString().lowercase(Locale.ROOT) } in launcherExeNames) return@forEach
                    games[game.sourceId] = game
                }
        }
        return ScanResult(GameSource.RECOMP, games.values.toList(), complete = true)
    }
}

/** Ordinary programs that look like games ("Apps & features" entries installed from a setup .exe). */
internal object InstalledProgramsScanner {
    private val nonGamePublishers = Regex(
        "^(Microsoft|Google|Intel|NVIDIA|Advanced Micro Devices|AMD|Realtek|Oracle|Adobe|Mozilla|Apple|Logitech|" +
            "Razer|Corsair|ASUS|ASUSTeK|MSI|Lenovo|HP|Dell|Valve|Epic Games, Inc\\.$|GOG|Ubisoft|Electronic Arts|Blizzard|" +
            "Amazon|Python|Node|JetBrains|Git|VideoLAN|The Document Foundation|Zoom|Discord|Spotify|WinRAR|Igor Pavlov|" +
            "Notepad|Brave|Opera|Dropbox|OBS)",
        RegexOption.IGNORE_CASE,
    )

    data class Candidate(val program: WinRegistry.InstalledProgram, val game: DetectedGame, val confidence: Int)

    /** Every program with a folder and an executable, scored by how much it looks like a game. */
    fun candidates(knownDirs: Set<String>): List<Candidate> = WinRegistry.installedPrograms().mapNotNull { program ->
        val dir = program.installLocation?.let { runCatching { Paths.get(it) }.getOrNull() }?.takeIf { Files.isDirectory(it) }
            ?: return@mapNotNull null
        val dirKey = dir.toAbsolutePath().normalize().toString().lowercase(Locale.ROOT)
        if (knownDirs.any { dirKey.startsWith(it) }) return@mapNotNull null
        var confidence = 0
        if (ExeHeuristics.looksLikeGame(dir)) confidence += 3
        val lowerDir = dirKey.replace('/', '\\')
        if (lowerDir.contains("\\games\\") || lowerDir.contains("gog games") || lowerDir.contains("\\juegos\\")) confidence += 2
        if (program.publisher?.let(nonGamePublishers::containsMatchIn) == true) confidence -= 4
        val exe = ExeHeuristics.pickMainExe(dir, program.displayName) ?: return@mapNotNull null
        Candidate(
            program,
            DetectedGame(
                source = GameSource.INSTALLED,
                sourceId = stableId(program.keyName + dirKey),
                title = program.displayName,
                installed = true,
                installDir = dir.toString(),
                exePath = exe.toString(),
                uninstallCommand = program.uninstallString,
                sizeBytes = program.estimatedSizeKb?.times(1024),
                publisher = program.publisher,
            ),
            confidence,
        )
    }.sortedByDescending { it.confidence }

    fun scan(knownDirs: Set<String>): ScanResult =
        ScanResult(GameSource.INSTALLED, candidates(knownDirs).filter { it.confidence >= 3 }.map { it.game }, complete = true)
}

/** Scans a folder such as D:\Juegos: every sub folder holding a game executable becomes a game. */
internal object FolderGameScanner {
    fun scan(folder: Path): List<DetectedGame> {
        if (!Files.isDirectory(folder)) return emptyList()
        val subDirs = runCatching { Files.list(folder).use { s -> s.filter { Files.isDirectory(it) }.toList() } }.getOrDefault(emptyList())
        return subDirs.mapNotNull { dir ->
            gameFromFolder(GameSource.MANUAL, dir, cleanTitle(dir.fileName.toString()), "folder-" + stableId(dir.toString()))
        }
    }

    /** One folder (a finished download): the folder itself, or the first sub folder holding the game. */
    fun scanOne(dir: Path, title: String? = null): DetectedGame? {
        if (!Files.isDirectory(dir)) return null
        gameFromFolder(GameSource.MANUAL, dir, title ?: cleanTitle(dir.fileName.toString()), "folder-" + stableId(dir.toString()))?.let { return it }
        val subDirs = runCatching { Files.list(dir).use { s -> s.filter { Files.isDirectory(it) }.toList() } }.getOrDefault(emptyList())
        return subDirs.firstNotNullOfOrNull { sub ->
            gameFromFolder(GameSource.MANUAL, sub, title ?: cleanTitle(sub.fileName.toString()), "folder-" + stableId(sub.toString()))
        }
    }

    /** "The_Witcher_3-GOTY v1.32" → "The Witcher 3 GOTY". */
    fun cleanTitle(name: String): String = name
        .replace(Regex("[\\s_.-]+v?\\d+(\\.\\d+)+.*$", RegexOption.IGNORE_CASE), "")
        .replace('_', ' ')
        .replace('.', ' ')
        .replace(Regex("[-]+"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    /** A single executable chosen by the user. */
    fun fromExe(exe: Path, title: String? = null): DetectedGame {
        val dir = exe.parent
        val name = title?.takeIf { it.isNotBlank() } ?: cleanTitle(dir?.fileName?.toString() ?: exe.fileName.toString().removeSuffix(".exe"))
        return DetectedGame(
            source = GameSource.MANUAL,
            sourceId = "exe-" + stableId(exe.toAbsolutePath().toString()),
            title = name,
            installed = true,
            installDir = dir?.toString(),
            exePath = exe.toString(),
        )
    }
}
