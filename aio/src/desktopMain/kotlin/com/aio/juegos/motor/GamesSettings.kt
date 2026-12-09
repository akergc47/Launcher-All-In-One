package com.aio.juegos.motor

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import org.json.JSONArray

/** Where settings are kept. The app backs it with its own settings files; tests use [MemoryStore]. */
internal interface KeyValueStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String?)
}

internal class MemoryStore : KeyValueStore {
    private val map = HashMap<String, String>()
    override fun getString(key: String): String? = synchronized(map) { map[key] }
    override fun putString(key: String, value: String?) {
        synchronized(map) { if (value == null) map.remove(key) else map[key] = value }
    }
}

internal fun KeyValueStore.bool(key: String, default: Boolean): Boolean = getString(key)?.toBooleanStrictOrNull() ?: default
internal fun KeyValueStore.putBool(key: String, value: Boolean) = putString(key, value.toString())
internal fun KeyValueStore.int(key: String, default: Int): Int = getString(key)?.toIntOrNull() ?: default
internal fun KeyValueStore.putInt(key: String, value: Int) = putString(key, value.toString())
internal fun KeyValueStore.float(key: String, default: Float): Float = getString(key)?.toFloatOrNull() ?: default
internal fun KeyValueStore.putFloat(key: String, value: Float) = putString(key, value.toString())
internal fun KeyValueStore.stringList(key: String): List<String> = getString(key)?.let { raw ->
    runCatching { JSONArray(raw).let { a -> (0 until a.length()).map { a.getString(it) } } }.getOrNull()
}.orEmpty()
internal fun KeyValueStore.putStringList(key: String, values: List<String>) = putString(key, JSONArray(values).toString())

internal enum class CloseBehavior(val label: String) {
    EXIT("Cerrar la aplicación por completo"),
    TRAY("Enviar a la bandeja del sistema"),
    MINIMIZE("Solo minimizar"),
    ;

    companion object {
        fun fromName(name: String?) = entries.firstOrNull { it.name == name } ?: EXIT
    }
}

internal enum class StickMode(val label: String) {
    FOCUS("Navegar por la interfaz"),
    POINTER("Mover el puntero del mouse"),
    ;

    companion object {
        fun fromName(name: String?) = entries.firstOrNull { it.name == name } ?: FOCUS
    }
}

internal enum class LibraryView(val label: String) {
    GRID("Cuadrícula"),
    LIST("Lista"),
    CONSOLE("Carrusel de consola"),
    ;

    companion object {
        fun fromName(name: String?) = entries.firstOrNull { it.name == name } ?: GRID
    }
}

internal enum class LibrarySort(val label: String) {
    TITLE("Nombre"),
    LAST_PLAYED("Jugado recientemente"),
    PLAYTIME("Más horas"),
    ADDED("Agregado recientemente"),
    SOURCE("Tienda"),
    RATING("Tu calificación"),
    SIZE("Más pesados"),
    ;

    companion object {
        fun fromName(name: String?) = entries.firstOrNull { it.name == name } ?: LAST_PLAYED
    }
}

/**
 * Every option of the Games section, the controller support, the window behaviour and the
 * background music. Reads and writes go straight to [store], so all pages stay in step.
 */
internal class GamesSettings(private val store: KeyValueStore, private val secrets: KeyValueStore = store) {
    // First run
    var onboardingDone: Boolean
        get() = store.bool("onboarding_done", false)
        set(value) = store.putBool("onboarding_done", value)

    var dataRoot: String?
        get() = store.getString("data_root")?.takeIf { it.isNotBlank() }
        set(value) = store.putString("data_root", value)

    // Window
    var closeBehavior: CloseBehavior
        get() = CloseBehavior.fromName(store.getString("close_behavior"))
        set(value) = store.putString("close_behavior", value.name)
    var startMinimized: Boolean
        get() = store.bool("start_minimized", false)
        set(value) = store.putBool("start_minimized", value)
    var startInGames: Boolean
        get() = store.bool("start_in_games", false)
        set(value) = store.putBool("start_in_games", value)
    var startInConsoleMode: Boolean
        get() = store.bool("start_console_mode", false)
        set(value) = store.putBool("start_console_mode", value)
    var minimizeOnGameLaunch: Boolean
        get() = store.bool("minimize_on_launch", true)
        set(value) = store.putBool("minimize_on_launch", value)
    var restoreAfterGameExit: Boolean
        get() = store.bool("restore_after_exit", true)
        set(value) = store.putBool("restore_after_exit", value)
    var trackPlaytime: Boolean
        get() = store.bool("track_playtime", true)
        set(value) = store.putBool("track_playtime", value)
    var confirmPowerActions: Boolean
        get() = store.bool("confirm_power", true)
        set(value) = store.putBool("confirm_power", value)

    // Library
    var enabledSources: Set<GameSource>
        get() {
            val stored = store.stringList("sources")
            if (stored.isEmpty()) return GameSource.entries.filter { it != GameSource.INSTALLED }.toSet()
            return stored.mapNotNull { name -> GameSource.entries.firstOrNull { it.name == name } }.toSet()
        }
        set(value) = store.putStringList("sources", value.map { it.name })
    var extraScanFolders: List<String>
        get() = store.stringList("scan_folders")
        set(value) = store.putStringList("scan_folders", value)
    var recompFolders: List<String>
        get() = store.stringList("recomp_folders")
        set(value) = store.putStringList("recomp_folders", value)
    var showHidden: Boolean
        get() = store.bool("show_hidden", false)
        set(value) = store.putBool("show_hidden", value)
    /** Looks up the HowLongToBeat times of the games by itself (slowly, once per game). */
    var hltbAuto: Boolean
        get() = store.bool("hltb_auto", true)
        set(value) = store.putBool("hltb_auto", value)
    var libraryView: LibraryView
        get() = LibraryView.fromName(store.getString("library_view"))
        set(value) = store.putString("library_view", value.name)
    var librarySort: LibrarySort
        get() = LibrarySort.fromName(store.getString("library_sort"))
        set(value) = store.putString("library_sort", value.name)
    var cardSize: Float
        get() = store.float("card_size", 1f).coerceIn(0.7f, 1.6f)
        set(value) = store.putFloat("card_size", value.coerceIn(0.7f, 1.6f))
    var autoScanOnStart: Boolean
        get() = store.bool("auto_scan", true)
        set(value) = store.putBool("auto_scan", value)
    var autoArtwork: Boolean
        get() = store.bool("auto_artwork", true)
        set(value) = store.putBool("auto_artwork", value)
    var animatedArtwork: Boolean
        get() = store.bool("animated_artwork", true)
        set(value) = store.putBool("animated_artwork", value)
    var accentHex: String
        get() = store.getString("accent") ?: "#7C5CFF"
        set(value) = store.putString("accent", value)

    // Accounts and API keys (kept in the secret store)
    var steamApiKey: String
        get() = secrets.getString("steam_api_key").orEmpty()
        set(value) = secrets.putString("steam_api_key", value.trim().ifBlank { null })
    var steamId64: String
        get() = store.getString("steam_id64").orEmpty()
        set(value) = store.putString("steam_id64", value.trim().ifBlank { null })
    var steamGridDbKey: String
        get() = secrets.getString("sgdb_api_key").orEmpty()
        set(value) = secrets.putString("sgdb_api_key", value.trim().ifBlank { null })
    var openXblKey: String
        get() = secrets.getString("openxbl_key").orEmpty()
        set(value) = secrets.putString("openxbl_key", value.trim().ifBlank { null })
    var psnNpsso: String
        get() = secrets.getString("psn_npsso").orEmpty()
        set(value) = secrets.putString("psn_npsso", value.trim().ifBlank { null })
    var psnRefreshToken: String
        get() = secrets.getString("psn_refresh").orEmpty()
        set(value) = secrets.putString("psn_refresh", value.trim().ifBlank { null })
    var jamendoClientId: String
        get() = secrets.getString("jamendo_client_id").orEmpty()
        set(value) = secrets.putString("jamendo_client_id", value.trim().ifBlank { null })

    // Controller
    var gamepadEnabled: Boolean
        get() = store.bool("pad_enabled", true)
        set(value) = store.putBool("pad_enabled", value)
    var gamepadNotify: Boolean
        get() = store.bool("pad_notify", true)
        set(value) = store.putBool("pad_notify", value)
    var gamepadVibration: Boolean
        get() = store.bool("pad_vibration", true)
        set(value) = store.putBool("pad_vibration", value)
    var gamepadLed: Boolean
        get() = store.bool("pad_led", true)
        set(value) = store.putBool("pad_led", value)
    var confirmWithEast: Boolean
        get() = store.bool("pad_confirm_east", false)
        set(value) = store.putBool("pad_confirm_east", value)
    var stickMode: StickMode
        get() = StickMode.fromName(store.getString("pad_stick_mode"))
        set(value) = store.putString("pad_stick_mode", value.name)
    var pointerSpeed: Float
        get() = store.float("pad_pointer_speed", 1f).coerceIn(0.3f, 3f)
        set(value) = store.putFloat("pad_pointer_speed", value)
    var quickMenuHoldMs: Int
        get() = store.int("pad_qm_hold", 600).coerceIn(250, 2_000)
        set(value) = store.putInt("pad_qm_hold", value)
    var quickMenuBackStart: Boolean
        get() = store.bool("pad_qm_backstart", true)
        set(value) = store.putBool("pad_qm_backstart", value)
    /** El atajo de Lossless Scaling («ctrl+alt+s»): el mismo que tengas en Lossless Scaling. */
    var losslessHotkey: String
        get() = store.getString("ls_hotkey")?.takeIf { HotkeySender.parse(it) != null } ?: "ctrl+alt+s"
        set(value) = store.putString("ls_hotkey", value)
    /** Hasta cuánto pueden ocupar las portadas e imágenes guardadas (MB). */
    var coverCacheMb: Int
        get() = store.int("cache_portadas_mb", 200).coerceIn(50, 5_000)
        set(value) = store.putInt("cache_portadas_mb", value)
    var quickMenuHotkey: Boolean
        get() = store.bool("qm_hotkey", true)
        set(value) = store.putBool("qm_hotkey", value)
    var showButtonHints: Boolean
        get() = store.bool("pad_hints", true)
        set(value) = store.putBool("pad_hints", value)

    // Background music
    var bgMusicEnabled: Boolean
        get() = store.bool("bg_music", false)
        set(value) = store.putBool("bg_music", value)
    var bgMusicTrack: String
        get() = store.getString("bg_music_track") ?: "builtin:aurora"
        set(value) = store.putString("bg_music_track", value)
    var bgMusicVolume: Float
        get() = store.float("bg_music_volume", 0.35f).coerceIn(0f, 1f)
        set(value) = store.putFloat("bg_music_volume", value.coerceIn(0f, 1f))
    var bgMusicPauseOnFocusLoss: Boolean
        get() = store.bool("bg_music_focus", true)
        set(value) = store.putBool("bg_music_focus", value)
    var bgCustomTracks: List<String>
        get() = store.stringList("bg_custom_tracks")
        set(value) = store.putStringList("bg_custom_tracks", value)

    // Music downloads
    var musicFolderOverride: String?
        get() = store.getString("music_folder")?.takeIf { it.isNotBlank() }
        set(value) = store.putString("music_folder", value)

    // Gamer profile
    var gamerTag: String
        get() = store.getString("gamer_tag").orEmpty()
        set(value) = store.putString("gamer_tag", value)
    var gamerAvatar: String?
        get() = store.getString("gamer_avatar")?.takeIf { it.isNotBlank() }
        set(value) = store.putString("gamer_avatar", value)
    var gamerBanner: String?
        get() = store.getString("gamer_banner")?.takeIf { it.isNotBlank() }
        set(value) = store.putString("gamer_banner", value)
    var gamerBio: String
        get() = store.getString("gamer_bio").orEmpty()
        set(value) = store.putString("gamer_bio", value)
}

/**
 * The folder the user picked on first run, and one sub folder per kind of data. Everything Aio
 * downloads for games and music lands here, never scattered across the disk.
 */
internal class DataFolders(val root: Path) {
    val library: Path get() = sub("Biblioteca")
    val artwork: Path get() = sub("Portadas")
    val saves: Path get() = sub("Saves")
    val music: Path get() = sub("Musica")
    val backgroundMusic: Path get() = sub("Musica/Fondo")
    val screenshots: Path get() = sub("Capturas")
    val downloads: Path get() = sub("Descargas")
    val manifests: Path get() = sub("Manifiestos")
    val logs: Path get() = sub("Registros")
    val profile: Path get() = sub("Perfil")

    val all: List<Pair<String, Path>>
        get() = listOf(
            "Biblioteca de juegos" to library,
            "Portadas, logos y videos" to artwork,
            "Copias de partidas guardadas" to saves,
            "Música descargada" to music,
            "Música de fondo personalizada" to backgroundMusic,
            "Capturas de pantalla" to screenshots,
            "Descargas" to downloads,
            "Manifiestos y caché" to manifests,
            "Registros" to logs,
            "Perfil de jugador" to profile,
        )

    fun createAll() {
        all.forEach { (_, path) -> runCatching { Files.createDirectories(path) } }
    }

    private fun sub(name: String): Path = root.resolve(name).also { runCatching { Files.createDirectories(it) } }

    companion object {
        /** Before the user picks a folder: Documents\AIO (or next to the portable app). */
        fun defaultRoot(portableDir: Path?): Path =
            portableDir?.resolve("AIOData") ?: WinEnv.documents.resolve("AIO")

        fun resolve(settings: GamesSettings, portableDir: Path?): DataFolders {
            val chosen = settings.dataRoot?.let { runCatching { Paths.get(it) }.getOrNull() }
            return DataFolders(chosen ?: defaultRoot(portableDir))
        }
    }
}
