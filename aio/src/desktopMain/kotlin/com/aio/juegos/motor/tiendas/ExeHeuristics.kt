package com.aio.juegos.motor.tiendas

import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import kotlin.io.path.nameWithoutExtension

/** Picks a game's main executable and tells game folders from ordinary programs. */
internal object ExeHeuristics {
    private val excluded = Regex(
        "(unins|uninstall|setup|install|redist|vcredist|vc_redist|dxsetup|directx|dotnet|crashreport|crashhandler|" +
            "crashpad|unitycrashhandler|ue4prereq|ueprereq|prereq|easyanticheat|eac_|battleye|be_service|beclient|" +
            "updater|update|patcher|cleanup|helper|notification|overlay|webhelper|cefprocess|subprocess|errorreport|" +
            "bugreport|benchmark|dedicated|server|editor|sdk|python|pythonw|java|javaw|node|7z|unzip|winrar|" +
            "dxwebsetup|oalinst|physx|touchup|activation|register|quicksfv|vrmonitor|launcherpatcher)",
        RegexOption.IGNORE_CASE,
    )

    /** Files whose presence in a folder strongly suggests a game. */
    private val gameMarkers = listOf(
        "unityplayer.dll", "gameassembly.dll", "steam_api.dll", "steam_api64.dll", "eossdk-win64-shipping.dll",
        "galaxy64.dll", "galaxy.dll", "fmod.dll", "fmodex.dll", "fmodstudio.dll", "binkw32.dll", "binkw64.dll",
        "bink2w64.dll", "physx3_x64.dll", "xinput1_3.dll", "d3dx9_43.dll", "openal32.dll", "sdl2.dll", "sdl3.dll",
        "libretro.dll", "nw.dll", "renpy.exe", "game.exe",
    )

    private val gameFolders = listOf("engine", "content", "data", "paks", "binaries", "mono", "managed")

    /** Instaladores, desinstaladores, actualizadores y demás herramientas que no son el programa. */
    fun isTool(fileName: String): Boolean = excluded.containsMatchIn(fileName.substringBeforeLast('.'))

    fun candidateExes(dir: Path, maxDepth: Int = 3): List<Path> = runCatching {
        Files.walk(dir, maxDepth).use { stream ->
            stream.filter { path ->
                Files.isRegularFile(path) &&
                    path.fileName.toString().lowercase(Locale.ROOT).endsWith(".exe") &&
                    !excluded.containsMatchIn(path.fileName.nameWithoutExtension)
            }.toList()
        }
    }.getOrDefault(emptyList())

    private fun normalize(text: String): String = text.lowercase(Locale.ROOT).filter { it.isLetterOrDigit() }

    /** The executable most likely to start the game, or null if the folder has none. */
    fun pickMainExe(dir: Path, titleHint: String? = null): Path? {
        if (!Files.isDirectory(dir)) return null
        val exes = candidateExes(dir)
        if (exes.isEmpty()) return null
        val wanted = normalize(titleHint ?: dir.fileName?.toString().orEmpty())
        return exes.maxByOrNull { exe -> score(dir, exe, wanted) }
    }

    fun score(root: Path, exe: Path, wanted: String): Double {
        val name = normalize(exe.fileName.nameWithoutExtension)
        val depth = runCatching { root.relativize(exe).nameCount - 1 }.getOrDefault(3)
        var score = 0.0
        if (wanted.isNotEmpty()) {
            if (name == wanted) score += 60
            else if (name.isNotEmpty() && (wanted.contains(name) || name.contains(wanted))) score += 35
            else score += commonPrefix(name, wanted) * 3.0
        }
        if (exe.fileName.toString().contains("-Win64-Shipping", ignoreCase = true)) score += 8
        if (name.contains("launcher")) score -= 6
        score -= depth * 10
        val sizeMb = runCatching { Files.size(exe) / (1024.0 * 1024.0) }.getOrDefault(0.0)
        score += minOf(sizeMb, 200.0) / 10.0
        return score
    }

    private fun commonPrefix(a: String, b: String): Int {
        var i = 0
        while (i < a.length && i < b.length && a[i] == b[i]) i++
        return i
    }

    /** True when the folder looks like an installed game (engine files, store SDKs, pak folders…). */
    fun looksLikeGame(dir: Path): Boolean {
        if (!Files.isDirectory(dir)) return false
        val names = runCatching {
            Files.walk(dir, 2).use { s -> s.map { it.fileName?.toString()?.lowercase(Locale.ROOT).orEmpty() }.toList() }
        }.getOrDefault(emptyList()).toSet()
        if (gameMarkers.any { it in names }) return true
        if (names.any { it.endsWith(".pak") || it.endsWith(".unity3d") || it.endsWith(".assets") || it.endsWith(".rpa") }) return true
        if (names.any { it.endsWith("_data") }) return true // Unity "<Game>_Data"
        return gameFolders.count { it in names } >= 2
    }

    /** Process names worth watching for playtime: every exe in the install folder except tools. */
    fun processNames(dir: Path?): List<String> {
        dir ?: return emptyList()
        return candidateExes(dir, 4).map { it.fileName.toString() }.distinct().take(25)
    }
}
