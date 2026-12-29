package com.aio.juegos.motor

import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

internal data class RunningProcess(val pid: Long, val command: String)

/** Finds, matches and stops the processes of a game. */
internal object GameProcesses {
    private val tooGenericDirs: Set<String> by lazy {
        listOf(
            WinEnv.programFiles, WinEnv.programFilesX86, WinEnv.winDir, WinEnv.userHome, WinEnv.appData,
            WinEnv.localAppData, WinEnv.programData, WinEnv.documents,
        ).map { normalize(it.toString()) }.toSet() + WinEnv.driveRoots().map { normalize(it.toString()) }
    }

    fun normalize(path: String): String = path.replace('/', '\\').trimEnd('\\').lowercase(Locale.ROOT)

    fun snapshot(): List<RunningProcess> = runCatching {
        ProcessHandle.allProcesses().use { stream ->
            stream.map { handle -> handle.info().command().orElse(null)?.let { RunningProcess(handle.pid(), it) } }
                .toList()
                .filterNotNull()
        }
    }.getOrDefault(emptyList())

    /**
     * The same as [snapshot], asking Windows only for the processes that were not in [known] (opening each of the 200-300 processes to
     * read its path is what costs). [known] is replaced with what there is now; pass an empty map now and then to start over.
     */
    fun snapshot(known: MutableMap<Long, String?>): List<RunningProcess> = runCatching {
        val now = HashMap<Long, String?>()
        ProcessHandle.allProcesses().use { stream ->
            stream.forEach { h -> val pid = h.pid(); now[pid] = if (known.containsKey(pid)) known[pid] else h.info().command().orElse(null) }
        }
        known.clear(); known.putAll(now)
        now.mapNotNull { (pid, c) -> c?.let { RunningProcess(pid, it) } }
    }.getOrDefault(emptyList())

    /** True when [dir] is specific enough to identify one game (not "C:\Program Files" or a drive). */
    fun isTrackableDir(dir: String?): Boolean {
        dir ?: return false
        val n = normalize(dir)
        if (n.length < 6 || n in tooGenericDirs) return false
        return n.count { it == '\\' } >= 1
    }

    fun matches(game: Game, process: RunningProcess): Boolean {
        val command = normalize(process.command)
        game.installDir?.takeIf(::isTrackableDir)?.let { dir ->
            if (command.startsWith(normalize(dir) + "\\")) return true
        }
        game.exePath?.let { if (command == normalize(it)) return true }
        if (game.processNames.isNotEmpty()) {
            val name = command.substringAfterLast('\\')
            if (game.processNames.any { it.equals(name, ignoreCase = true) }) return true
        }
        return false
    }

    /** What [pid] started, directly or not. */
    fun descendants(pid: Long): List<RunningProcess> = runCatching {
        ProcessHandle.of(pid).map { h -> h.descendants().use { s -> s.toList() } }.orElse(emptyList())
            .mapNotNull { h -> h.info().command().orElse(null)?.let { RunningProcess(h.pid(), it) } }
    }.getOrDefault(emptyList())

    private val notGames = setOf(
        "steam.exe", "steamwebhelper.exe", "steamservice.exe", "gameoverlayui.exe", "gameoverlayui64.exe", "epicgameslauncher.exe", "epicwebhelper.exe", "eosoverlayrenderer-win64-shipping.exe",
        "galaxyclient.exe", "upc.exe", "uplaywebcore.exe", "ubisoftconnect.exe", "eadesktop.exe", "ealauncher.exe", "origin.exe", "battle.net.exe", "agent.exe",
        "chrome.exe", "msedge.exe", "msedgewebview2.exe", "firefox.exe", "opera.exe", "brave.exe", "discord.exe", "losslessscaling.exe",
        "crashhandler.exe", "crashpad_handler.exe", "unitycrashhandler64.exe", "unitycrashhandler32.exe", "crashreportclient.exe",
    )

    /** A process a launcher started that can be the game itself: not a store, a browser, a crash reporter nor something of Windows. */
    fun canBeGame(process: RunningProcess): Boolean {
        val command = normalize(process.command)
        return command.substringAfterLast('\\') !in notGames && !command.startsWith(normalize(WinEnv.winDir.toString()) + "\\")
    }

    fun running(game: Game, processes: List<RunningProcess> = snapshot()): List<RunningProcess> = processes.filter { matches(game, it) }
}

/** Splits a command-line argument string, keeping "quoted parts" together. */
internal fun splitArguments(args: String): List<String> {
    val out = ArrayList<String>()
    val current = StringBuilder()
    var quoted = false
    var hasToken = false
    for (c in args) {
        when {
            c == '"' -> {
                quoted = !quoted
                hasToken = true
            }
            c.isWhitespace() && !quoted -> {
                if (hasToken) out += current.toString()
                current.setLength(0)
                hasToken = false
            }
            else -> {
                current.append(c)
                hasToken = true
            }
        }
    }
    if (hasToken) out += current.toString()
    return out
}

internal sealed interface LaunchResult {
    data object Started : LaunchResult
    data class Failed(val message: String) : LaunchResult
}

/** Starts and installs games: through the store's protocol when there is one, else the executable. */
internal object GameLauncher {
    fun launch(game: Game): LaunchResult {
        val uri = game.launchUri
        val exe = game.exePath
        // An edited executable wins over the store protocol (the user chose it on purpose).
        if (exe != null && (uri == null || game.isEdited(Game.FIELD_EXE) || game.isEdited(Game.FIELD_ARGS))) {
            return launchExe(Paths.get(exe), game.launchArgs, game.workingDir)
        }
        if (uri != null) return openShellTarget(uri)
        return LaunchResult.Failed("Este juego no tiene un ejecutable configurado. Edítalo y elige su .exe.")
    }

    fun install(game: Game): LaunchResult {
        val uri = game.installUri ?: return LaunchResult.Failed("Esta tienda no permite instalar desde AIO. Abre su launcher.")
        return openShellTarget(uri)
    }

    fun uninstall(game: Game): LaunchResult {
        val command = game.uninstallCommand ?: return LaunchResult.Failed("No hay un desinstalador registrado para este juego.")
        if (command.contains("://")) return openShellTarget(command)
        val started = if (WinEnv.isWindows) {
            ProcessRunner.spawn(listOf("cmd.exe", "/c", command)) != null
        } else {
            false
        }
        return if (started) LaunchResult.Started else LaunchResult.Failed("No se pudo iniciar el desinstalador.")
    }

    fun openShellTarget(raw: String): LaunchResult {
        val target = inSteamApp(raw)
        val ok = if (target.startsWith("shell:", ignoreCase = true)) {
            ProcessRunner.spawn(listOf("explorer.exe", target)) != null
        } else {
            ProcessRunner.openUri(target)
        }
        return if (ok) LaunchResult.Started else LaunchResult.Failed("No se pudo abrir $target. ¿Está instalado el launcher de la tienda?")
    }

    /** Pages of the Steam store and community open inside the Steam app when it's installed. */
    fun inSteamApp(url: String): String {
        val lower = url.lowercase(java.util.Locale.ROOT)
        val steamWeb = lower.startsWith("https://store.steampowered.com") || lower.startsWith("http://store.steampowered.com") ||
            lower.startsWith("https://steamcommunity.com") || lower.startsWith("http://steamcommunity.com")
        if (!steamWeb) return url
        return if (runCatching { com.aio.juegos.motor.tiendas.SteamLibrary.findRoot() }.getOrNull() != null) "steam://openurl/$url" else url
    }

    fun launchExe(exe: Path, args: String, workingDir: String?): LaunchResult {
        if (!Files.isRegularFile(exe)) return LaunchResult.Failed("No se encontró el ejecutable:\n$exe")
        val dir = workingDir?.let { File(it) }?.takeIf { it.isDirectory } ?: exe.parent?.toFile()
        val command = listOf(exe.toString()) + splitArguments(args)
        val direct = runCatching {
            ProcessBuilder(command).directory(dir).redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
        }
        if (direct.isSuccess) return LaunchResult.Started
        val message = direct.exceptionOrNull()?.message.orEmpty()
        // error=740: the game asks for administrator rights. Let Windows show its UAC prompt.
        if (WinEnv.isWindows && (message.contains("740") || message.contains("elevation", true))) {
            fun quote(s: String) = "'" + s.replace("'", "''") + "'"
            val argList = if (args.isBlank()) "" else " -ArgumentList ${quote(args)}"
            val wd = dir?.let { " -WorkingDirectory ${quote(it.toString())}" }.orEmpty()
            val result = ProcessRunner.powershell("Start-Process -FilePath ${quote(exe.toString())}$argList$wd -Verb RunAs", 60)
            return if (result.ok) LaunchResult.Started else LaunchResult.Failed("Windows no permitió iniciar el juego como administrador.")
        }
        return LaunchResult.Failed("No se pudo iniciar el juego: $message")
    }
}

/**
 * Watches running processes and records play sessions for every installed game, whether it was
 * started from Aio or not. Callbacks run on the monitor's own thread.
 */
internal class PlaytimeMonitor(
    private val games: () -> List<Game>,
    private val onSessionStart: (Game) -> Unit,
    private val onSessionEnd: (Game, PlaySession) -> Unit,
    private val pollMs: Long = 4_000L,
    /** The processes started by a process, directly or not (tests use their own). */
    private val childrenOf: (Long) -> List<RunningProcess> = GameProcesses::descendants,
) {
    private class Active(val gameId: String, val startMs: Long, var lastSeenMs: Long, @Volatile var pids: Set<Long>) {
        /** What its launcher started while it was opening, wherever its .exe is: the game may be one of them. */
        val children = LinkedHashSet<RunningProcess>()
    }

    /** Games that were already running the first time the monitor looked. */
    @Volatile var runningBefore: Set<String> = emptySet()
        private set
    private var looked = false

    /** Released when a process of a game ends: the monitor finds out at once, without looking every little while. */
    private val wake = java.util.concurrent.Semaphore(0)
    private val watched = HashSet<Long>()

    private fun watchEnd() {
        val pids = active.values.flatMap { it.pids }.toSet()
        watched.retainAll(pids)
        for (pid in pids) if (watched.add(pid)) runCatching { ProcessHandle.of(pid).ifPresent { h -> h.onExit().thenRun { wake.release() } } }
    }

    private val active = ConcurrentHashMap<String, Active>()
    private val running = AtomicBoolean(false)
    @Volatile private var expectedGameId: String? = null
    @Volatile private var expectedUntilMs: Long = 0L
    private var thread: Thread? = null

    val activeGameIds: Set<String> get() = active.keys.toSet()

    fun pidsOf(gameId: String): Set<Long> = active[gameId]?.pids.orEmpty()

    /** Tells the monitor a game was just launched, so it polls faster until the game shows up. */
    fun expect(gameId: String) {
        expectedGameId = gameId
        expectedUntilMs = System.currentTimeMillis() + 10 * 60_000L
    }

    fun start() {
        if (!running.compareAndSet(false, true)) return
        thread = Thread({ loop() }, "aio-playtime-monitor").apply {
            isDaemon = true
            start()
        }
    }

    fun stop() {
        running.set(false)
        thread?.interrupt()
        // Close open sessions so the time played so far is kept.
        val now = System.currentTimeMillis()
        val byId = games().associateBy { it.id }
        active.values.toList().forEach { a ->
            active.remove(a.gameId)
            byId[a.gameId]?.let { onSessionEnd(it, PlaySession(a.gameId, a.startMs, now)) }
        }
    }

    private fun loop() {
        val known = HashMap<Long, String?>()
        var rounds = 0
        while (running.get()) {
            // nothing installed: nothing to look for. The paths are read again from scratch every so often (a pid can be reused)
            // mientras el juego sigue abierto basta ver que su proceso vive (casi gratis); todos los procesos, una de cada tres vueltas
            if (stillPlaying() && expectedGameId == null && rounds % 3 != 0) { rounds++; val now = System.currentTimeMillis(); active.values.forEach { it.lastSeenMs = now } }
            else if (games().any { it.installed } || active.isNotEmpty()) runCatching {
                if (rounds++ % 8 == 0) known.clear()
                tick(processes = GameProcesses.snapshot(known))
            }
            val fast = expectedGameId != null && System.currentTimeMillis() < expectedUntilMs
            watchEnd()
            val wait = when {
                fast -> 1_500L
                // AIO is in the tray and the game goes on: its end wakes this up by itself
                com.aio.sistema.Jugando.pausa.value && stillPlaying() -> maxOf(pollMs, PLAYING_POLL_MS)
                // its processes are gone: is it over, or is the launcher handing over?
                active.isNotEmpty() && !stillPlaying() -> minOf(pollMs, 2_000L)
                else -> pollMs
            }
            try {
                if (wake.tryAcquire(wait, java.util.concurrent.TimeUnit.MILLISECONDS)) wake.drainPermits()
            } catch (_: InterruptedException) {
                return
            }
        }
    }

    /** Every game in progress still has one of its processes alive. */
    private fun stillPlaying(): Boolean = active.isNotEmpty() && active.values.all { a -> a.pids.any { ProcessHandle.of(it).map(ProcessHandle::isAlive).orElse(false) } }

    fun tick(now: Long = System.currentTimeMillis(), processes: List<RunningProcess> = GameProcesses.snapshot()) {
        val candidates = games().filter { it.installed && (GameProcesses.isTrackableDir(it.installDir) || it.exePath != null || it.processNames.isNotEmpty()) }
        val seen = HashMap<String, Set<Long>>()
        for (game in candidates) {
            val pids = processes.filter { GameProcesses.matches(game, it) }.map { it.pid }.toSet()
            if (pids.isNotEmpty()) seen[game.id] = pids
        }
        if (!looked) { looked = true; runningBefore = seen.keys.toSet() }
        // a launcher that starts the game from another folder and closes: what it started keeps the session going
        for (a in active.values) {
            val mine = seen[a.gameId]
            if (mine != null) {
                if (now - a.startMs < HAND_OFF_MS) mine.forEach { pid -> a.children += childrenOf(pid).filter(GameProcesses::canBeGame) }
            } else if (a.children.isNotEmpty()) {
                val alive = a.children.filter { it in processes }
                if (alive.isNotEmpty()) seen[a.gameId] = alive.map { it.pid }.toSet()
            }
        }
        val byId = candidates.associateBy { it.id }
        for ((id, pids) in seen) {
            val current = active[id]
            if (current == null) {
                active[id] = Active(id, now, now, pids)
                if (expectedGameId == id) expectedGameId = null
                byId[id]?.let(onSessionStart)
            } else {
                current.lastSeenMs = now
                current.pids = pids
            }
        }
        // A game is over when none of its processes has been seen for a little while (longer right after opening it: launch hand-offs).
        active.values.toList().forEach { a ->
            if (a.gameId !in seen && now - a.lastSeenMs > if (a.lastSeenMs - a.startMs < HAND_OFF_MS) 12_000L else 6_000L) {
                active.remove(a.gameId)
                val game = byId[a.gameId] ?: games().firstOrNull { it.id == a.gameId } ?: return@forEach
                onSessionEnd(game, PlaySession(a.gameId, a.startMs, a.lastSeenMs))
            }
        }
    }

    private companion object {
        /** How long after a game opens its launcher may still hand over to another process. */
        const val HAND_OFF_MS = 3 * 60_000L
        const val PLAYING_POLL_MS = 15_000L
    }
}
