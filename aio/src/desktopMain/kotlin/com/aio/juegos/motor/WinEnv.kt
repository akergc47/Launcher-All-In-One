package com.aio.juegos.motor

import java.io.File
import java.nio.charset.Charset
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Windows environment and small process helpers shared by the scanners. */
internal object WinEnv {
    val isWindows: Boolean = System.getProperty("os.name").orEmpty().lowercase(Locale.ROOT).contains("win")

    fun env(name: String): String? = System.getenv(name)?.takeIf { it.isNotBlank() }

    val userHome: Path get() = Paths.get(System.getProperty("user.home").orEmpty())
    val appData: Path get() = env("APPDATA")?.let(Paths::get) ?: userHome.resolve("AppData/Roaming")
    val localAppData: Path get() = env("LOCALAPPDATA")?.let(Paths::get) ?: userHome.resolve("AppData/Local")
    val localLow: Path get() = localAppData.parent?.resolve("LocalLow") ?: userHome.resolve("AppData/LocalLow")
    val programData: Path get() = env("ProgramData")?.let(Paths::get) ?: Paths.get("C:/ProgramData")
    val programFiles: Path get() = env("ProgramFiles")?.let(Paths::get) ?: Paths.get("C:/Program Files")
    val programFilesX86: Path get() = env("ProgramFiles(x86)")?.let(Paths::get) ?: Paths.get("C:/Program Files (x86)")
    val publicDir: Path get() = env("PUBLIC")?.let(Paths::get) ?: Paths.get("C:/Users/Public")
    val winDir: Path get() = env("WINDIR")?.let(Paths::get) ?: Paths.get("C:/Windows")
    /** The archiver that comes with Windows 10 and 11 (null elsewhere). */
    fun systemTar(): Path? = if (!isWindows) null else winDir.resolve("System32/tar.exe").takeIf { runCatching { Files.isRegularFile(it) }.getOrDefault(false) }

    val userName: String get() = env("USERNAME") ?: System.getProperty("user.name").orEmpty()

    /** The Documents folder, following a OneDrive / custom location when Windows reports one. */
    val documents: Path by lazy {
        val fromRegistry = if (isWindows) {
            WinRegistry.queryValue(
                "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Explorer\\User Shell Folders",
                "Personal",
            )?.let(::expandEnv)
        } else {
            null
        }
        fromRegistry?.let { runCatching { Paths.get(it) }.getOrNull() }?.takeIf { Files.isDirectory(it) }
            ?: userHome.resolve("Documents")
    }

    val savedGames: Path get() = userHome.resolve("Saved Games")

    /** Expands %VAR% references. Unknown variables are left as they are. */
    fun expandEnv(value: String): String {
        val regex = Regex("%([^%]+)%")
        return regex.replace(value) { match -> env(match.groupValues[1]) ?: match.value }
    }

    /** Every fixed drive letter root that exists (C:\, D:\…). */
    fun driveRoots(): List<Path> =
        File.listRoots().orEmpty().map { it.toPath() }.filter { runCatching { Files.isDirectory(it) }.getOrDefault(false) }

    fun consoleCharset(): Charset = if (isWindows) {
        runCatching { Charset.forName("windows-1252") }.getOrDefault(Charsets.UTF_8)
    } else {
        Charsets.UTF_8
    }
}

internal data class CommandResult(val exitCode: Int, val output: String) {
    val ok: Boolean get() = exitCode == 0
}

internal object ProcessRunner {
    /** Runs a command and returns its combined output. Never throws; a failure is exit code -1. */
    fun run(command: List<String>, timeoutSeconds: Long = 20, charset: Charset = WinEnv.consoleCharset()): CommandResult =
        runCatching {
            val process = ProcessBuilder(command).redirectErrorStream(true).start()
            val output = StringBuilder()
            val reader = Thread {
                runCatching {
                    process.inputStream.bufferedReader(charset).use { r -> output.append(r.readText()) }
                }
            }.apply {
                isDaemon = true
                start()
            }
            if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                reader.join(500)
                return@runCatching CommandResult(-1, output.toString())
            }
            reader.join(2_000)
            CommandResult(process.exitValue(), output.toString())
        }.getOrElse { CommandResult(-1, it.message.orEmpty()) }

    /** Starts a command without waiting for it. */
    fun spawn(command: List<String>, workingDir: File? = null): Process? = runCatching {
        ProcessBuilder(command).apply {
            workingDir?.takeIf { it.isDirectory }?.let { directory(it) }
            redirectErrorStream(true)
            redirectOutput(ProcessBuilder.Redirect.DISCARD)
        }.start()
    }.getOrNull()

    /** Runs a PowerShell snippet (no profile, hidden) and returns its output. */
    fun powershell(script: String, timeoutSeconds: Long = 30): CommandResult =
        run(
            listOf("powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-Command", script),
            timeoutSeconds,
            Charsets.UTF_8,
        )

    /** Opens a URI (steam://, com.epicgames.launcher://, https://…) with its registered handler. */
    fun openUri(uri: String): Boolean {
        if (WinEnv.isWindows) {
            // The shell's own protocol handler: works for custom protocols (steam://, uplay://…) and,
            // unlike "cmd /c start", doesn't treat the '&' in query strings as a command separator.
            val started = spawn(listOf("rundll32.exe", "url.dll,FileProtocolHandler", uri)) != null
            if (started) return true
        }
        return runCatching {
            if (java.awt.Desktop.isDesktopSupported()) {
                java.awt.Desktop.getDesktop().browse(java.net.URI(uri))
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }

    /** Opens a file or folder in Explorer. */
    fun reveal(path: Path): Boolean {
        if (WinEnv.isWindows) {
            val target = path.toAbsolutePath().toString()
            val command = if (Files.isDirectory(path)) listOf("explorer.exe", target) else listOf("explorer.exe", "/select,", target)
            return spawn(command) != null
        }
        return runCatching { java.awt.Desktop.getDesktop().open(path.toFile()); true }.getOrDefault(false)
    }
}
