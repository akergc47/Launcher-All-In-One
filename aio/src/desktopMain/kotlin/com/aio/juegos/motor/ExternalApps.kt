package com.aio.juegos.motor

import com.aio.juegos.motor.tiendas.RecompLibrary
import com.aio.juegos.motor.tiendas.SteamLibrary
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale

internal enum class AppCategory(val label: String) {
    LAUNCHER("Tiendas y launchers"),
    REMOTE("Jugar a distancia"),
    TOOL("Herramientas"),
}

/**
 * An app Aio can open: a game launcher, a remote-play client or a tool such as DS4Windows or
 * Lossless Scaling. [uri] apps open through Windows' protocol handlers and need no path.
 */
internal data class ExternalAppDef(
    val id: String,
    val name: String,
    val category: AppCategory,
    val description: String,
    val exeNames: List<String> = emptyList(),
    val candidates: () -> List<Path> = { emptyList() },
    val uri: String? = null,
    val shellTarget: String? = null,
    val args: List<String> = emptyList(),
    val downloadUrl: String? = null,
)

internal object ExternalApps {
    private fun pf(vararg parts: String) = WinEnv.programFiles.resolve(parts.joinToString("/"))
    private fun pf86(vararg parts: String) = WinEnv.programFilesX86.resolve(parts.joinToString("/"))
    private fun local(vararg parts: String) = WinEnv.localAppData.resolve(parts.joinToString("/"))

    private fun steamExe(): List<Path> = listOfNotNull(SteamLibrary.findRoot()?.resolve("steam.exe"))

    private fun steamCommon(folder: String, exe: String): List<Path> {
        val root = SteamLibrary.findRoot() ?: return emptyList()
        return runCatching { SteamLibrary.libraryFolders(root) }.getOrDefault(listOf(root))
            .map { it.resolve("steamapps/common/$folder/$exe") }
    }

    private fun recompExe(): List<Path> = RecompLibrary.defaultFolders().flatMap { folder ->
        listOf("RecompLauncher.exe", "N64RecompLauncher.exe", "Recomp Launcher.exe").map { folder.resolve(it) }
    }

    val steam = ExternalAppDef(
        "steam", "Steam", AppCategory.LAUNCHER, "La app de Steam con tu biblioteca y tienda.",
        exeNames = listOf("steam.exe"), candidates = ::steamExe, uri = "steam://open/main",
    )
    val steamStore = ExternalAppDef(
        "steam-store", "Tienda de Steam", AppCategory.LAUNCHER, "Abre la tienda dentro de la app de Steam, no en el navegador.",
        exeNames = listOf("steam.exe"), uri = "steam://store",
    )
    val steamBigPicture = ExternalAppDef(
        "steam-bp", "Steam Big Picture", AppCategory.LAUNCHER, "El modo de pantalla grande de Steam.",
        exeNames = listOf("steam.exe"), uri = "steam://open/bigpicture",
    )
    val epic = ExternalAppDef(
        "epic", "Epic Games Launcher", AppCategory.LAUNCHER, "Tienda y biblioteca de Epic Games.",
        exeNames = listOf("EpicGamesLauncher.exe"),
        candidates = {
            listOf(
                pf86("Epic Games", "Launcher", "Portal", "Binaries", "Win64", "EpicGamesLauncher.exe"),
                pf86("Epic Games", "Launcher", "Portal", "Binaries", "Win32", "EpicGamesLauncher.exe"),
                pf("Epic Games", "Launcher", "Portal", "Binaries", "Win64", "EpicGamesLauncher.exe"),
            )
        },
        uri = "com.epicgames.launcher://store",
    )
    val gog = ExternalAppDef(
        "gog", "GOG Galaxy", AppCategory.LAUNCHER, "Biblioteca de GOG y de tus otras tiendas.",
        exeNames = listOf("GalaxyClient.exe"),
        candidates = { listOf(pf86("GOG Galaxy", "GalaxyClient.exe"), pf("GOG Galaxy", "GalaxyClient.exe")) },
        downloadUrl = "https://www.gog.com/galaxy",
    )
    val ubisoft = ExternalAppDef(
        "ubisoft", "Ubisoft Connect", AppCategory.LAUNCHER, "Juegos de Ubisoft.",
        exeNames = listOf("UbisoftConnect.exe", "upc.exe"),
        candidates = {
            listOf(
                pf86("Ubisoft", "Ubisoft Game Launcher", "UbisoftConnect.exe"),
                pf86("Ubisoft", "Ubisoft Game Launcher", "upc.exe"),
            )
        },
        uri = "uplay://",
    )
    val ea = ExternalAppDef(
        "ea", "EA app", AppCategory.LAUNCHER, "Juegos de Electronic Arts.",
        exeNames = listOf("EADesktop.exe"),
        candidates = { listOf(pf("Electronic Arts", "EA Desktop", "EA Desktop", "EADesktop.exe")) },
    )
    val battleNet = ExternalAppDef(
        "battlenet", "Battle.net", AppCategory.LAUNCHER, "Juegos de Blizzard y Activision.",
        exeNames = listOf("Battle.net.exe", "Battle.net Launcher.exe"),
        candidates = { listOf(pf86("Battle.net", "Battle.net Launcher.exe"), pf("Battle.net", "Battle.net Launcher.exe")) },
    )
    val amazon = ExternalAppDef(
        "amazon", "Amazon Games", AppCategory.LAUNCHER, "Juegos de Prime Gaming.",
        exeNames = listOf("Amazon Games.exe"),
        candidates = { listOf(local("Amazon Games", "App", "Amazon Games.exe")) },
    )
    val xbox = ExternalAppDef(
        "xbox", "Xbox", AppCategory.LAUNCHER, "Game Pass, tus juegos de Xbox para PC y juego remoto de tu consola.",
        exeNames = listOf("XboxPcApp.exe"),
        shellTarget = "shell:AppsFolder\\Microsoft.GamingApp_8wekyb3d8bbwe!Microsoft.Xbox.App",
    )
    val playnite = ExternalAppDef(
        "playnite", "Playnite (pantalla grande)", AppCategory.LAUNCHER, "Playnite en su modo de pantalla completa.",
        exeNames = listOf("Playnite.FullscreenApp.exe"),
        candidates = { listOf(local("Playnite", "Playnite.FullscreenApp.exe"), pf("Playnite", "Playnite.FullscreenApp.exe")) },
        downloadUrl = "https://playnite.link",
    )
    val recomp = ExternalAppDef(
        "recomp", "RecompLauncher", AppCategory.LAUNCHER, "Tus ports de N64 y otros recompilados.",
        exeNames = listOf("RecompLauncher.exe", "N64RecompLauncher.exe"), candidates = ::recompExe,
    )
    val psRemotePlay = ExternalAppDef(
        "ps-remote", "PS Remote Play", AppCategory.REMOTE, "Juega en tu PlayStation 5 o 4 desde esta PC.",
        exeNames = listOf("RemotePlay.exe"),
        candidates = { listOf(pf86("Sony", "PS Remote Play", "RemotePlay.exe"), pf("Sony", "PS Remote Play", "RemotePlay.exe")) },
        downloadUrl = "https://remoteplay.dl.playstation.net/remoteplay/lang/es/",
    )
    val chiaki = ExternalAppDef(
        "chiaki", "chiaki-ng", AppCategory.REMOTE, "Cliente libre de juego remoto para PS5 y PS4.",
        exeNames = listOf("chiaki.exe", "chiaki-ng.exe"),
        candidates = { listOf(pf("chiaki-ng", "chiaki.exe"), local("Programs", "chiaki-ng", "chiaki.exe")) },
        downloadUrl = "https://github.com/streetpea/chiaki-ng/releases",
    )
    val xboxRemote = ExternalAppDef(
        "xbox-remote", "Juego remoto de Xbox", AppCategory.REMOTE, "Tu consola Xbox Series o One desde la app Xbox (Mi biblioteca → consola).",
        exeNames = listOf("XboxPcApp.exe"),
        shellTarget = "shell:AppsFolder\\Microsoft.GamingApp_8wekyb3d8bbwe!Microsoft.Xbox.App",
    )
    val greenlight = ExternalAppDef(
        "greenlight", "Greenlight", AppCategory.REMOTE, "Cliente libre para xCloud y juego remoto de Xbox.",
        exeNames = listOf("Greenlight.exe"),
        candidates = { listOf(local("Programs", "greenlight", "Greenlight.exe"), pf("Greenlight", "Greenlight.exe")) },
        downloadUrl = "https://github.com/unknownskl/greenlight/releases",
    )
    val ds4 = ExternalAppDef(
        "ds4windows", "DS4Windows", AppCategory.TOOL, "Hace que los mandos de PlayStation funcionen como uno de Xbox en todos los juegos. Se abre minimizado en la bandeja.",
        exeNames = listOf("DS4Windows.exe"),
        candidates = {
            listOf(
                pf("DS4Windows", "DS4Windows.exe"), pf86("DS4Windows", "DS4Windows.exe"),
                local("DS4Windows", "DS4Windows.exe"), WinEnv.userHome.resolve("Downloads/DS4Windows/DS4Windows.exe"),
                java.nio.file.Paths.get("C:/DS4Windows/DS4Windows.exe"),
            )
        },
        args = listOf("-m"),
        downloadUrl = "https://github.com/schmaldeo/DS4Windows/releases",
    )
    val lossless = ExternalAppDef(
        "lossless", "Lossless Scaling", AppCategory.TOOL, "Escalado y generación de fotogramas para juegos, películas y series.",
        exeNames = listOf("LosslessScaling.exe"),
        candidates = { steamCommon("Lossless Scaling", "LosslessScaling.exe") },
        uri = "steam://rungameid/993090",
        downloadUrl = "https://store.steampowered.com/app/993090/",
    )
    val all: List<ExternalAppDef> = listOf(
        steam, steamStore, steamBigPicture, epic, gog, ubisoft, ea, battleNet, amazon, xbox, playnite, recomp,
        psRemotePlay, chiaki, xboxRemote, greenlight, ds4, lossless,
    )

    fun byId(id: String) = all.firstOrNull { it.id == id }

    /** The executable: the one the user picked, else the first that exists. */
    fun find(app: ExternalAppDef, userPath: String?): Path? {
        userPath?.let { p -> runCatching { java.nio.file.Paths.get(p) }.getOrNull()?.takeIf { Files.isRegularFile(it) }?.let { return it } }
        return runCatching { app.candidates() }.getOrDefault(emptyList()).firstOrNull { runCatching { Files.isRegularFile(it) }.getOrDefault(false) }
    }

    /** Launchable without a path: protocol or Store-app entries are always offered. */
    fun available(app: ExternalAppDef, userPath: String?): Boolean =
        find(app, userPath) != null || app.uri != null || (app.shellTarget != null && WinEnv.isWindows)

    /** File names (lower case) of every running program, read once for several checks. */
    fun runningExeNames(): Set<String> = runCatching {
        val out = HashSet<String>()
        ProcessHandle.allProcesses().forEach { handle ->
            handle.info().command().ifPresent { out += it.substringAfterLast('\\').substringAfterLast('/').lowercase(Locale.ROOT) }
        }
        out
    }.getOrDefault(emptySet())

    fun isRunning(app: ExternalAppDef, running: Set<String> = runningExeNames()): Boolean =
        app.exeNames.any { it.lowercase(Locale.ROOT) in running }

    fun launch(app: ExternalAppDef, userPath: String?): Boolean {
        val exe = find(app, userPath)
        return when {
            app.uri != null && (exe == null || app.id in setOf("steam-store", "steam-bp")) -> ProcessRunner.openUri(app.uri)
            exe != null -> ProcessRunner.spawn(listOf(exe.toString()) + app.args, exe.parent?.toFile()) != null
            app.shellTarget != null -> ProcessRunner.spawn(listOf("explorer.exe", app.shellTarget)) != null
            app.uri != null -> ProcessRunner.openUri(app.uri)
            else -> false
        }
    }

    /** DS4Windows closes cleanly with its own command; the rest with taskkill. */
    fun close(app: ExternalAppDef, userPath: String?): Boolean {
        if (!WinEnv.isWindows) return false
        if (app.id == ds4.id) {
            find(app, userPath)?.let { exe ->
                if (ProcessRunner.run(listOf(exe.toString(), "-command", "Shutdown"), 10).ok) return true
            }
        }
        return app.exeNames.map { name -> ProcessRunner.run(listOf("taskkill", "/IM", name), 10).ok }.any { it }
    }
}

/** Key combinations such as "ctrl+alt+s", sent to the window in front (for Lossless Scaling). */
internal object HotkeySender {
    private val names = mapOf(
        "ctrl" to 0x11, "control" to 0x11, "alt" to 0x12, "shift" to 0x10, "win" to 0x5B,
        "tab" to 0x09, "enter" to 0x0D, "space" to 0x20, "home" to 0x24, "end" to 0x23,
        "insert" to 0x2D, "delete" to 0x2E, "pageup" to 0x21, "pagedown" to 0x22,
    )

    /** Virtual-key codes of a combination; null when a part isn't understood. */
    fun parse(combo: String): List<Int>? {
        val parts = combo.lowercase(Locale.ROOT).split('+').map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) return null
        return parts.map { part ->
            names[part] ?: when {
                part.length == 1 && part[0] in 'a'..'z' -> part[0].uppercaseChar().code
                part.length == 1 && part[0] in '0'..'9' -> part[0].code
                part.startsWith("f") && part.drop(1).toIntOrNull() in 1..24 -> 0x70 + part.drop(1).toInt() - 1
                else -> return null
            }
        }
    }

    fun send(combo: String): Boolean {
        val keys = parse(combo) ?: return false
        if (!WinEnv.isWindows) return false
        val user32 = User32Extra.instance ?: return false
        return runCatching {
            keys.forEach { vk -> user32.keybd_event(vk.toByte(), 0, 0, null) }
            Thread.sleep(40)
            keys.asReversed().forEach { vk -> user32.keybd_event(vk.toByte(), 0, 2, null) }
            true
        }.getOrDefault(false)
    }
}
