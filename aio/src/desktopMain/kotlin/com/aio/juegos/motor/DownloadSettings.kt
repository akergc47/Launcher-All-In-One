package com.aio.juegos.motor

/** What happens with magnet links when you choose a download. */
internal enum class MagnetHandling(val label: String) {
    ASK("Preguntar cada vez"),
    TORRENT_APP("Abrir en mi app de torrents"),
    DEBRID("Enviar a mi servicio debrid"),
    ;

    companion object {
        fun fromName(name: String?) = entries.firstOrNull { it.name == name } ?: ASK
    }
}

/** Options of the Downloads section. Keys of the services are kept encrypted ([secrets]). */
internal class DownloadSettings(private val store: KeyValueStore, private val secrets: KeyValueStore) {
    var folder: String?
        get() = store.getString("dl_folder")?.takeIf { it.isNotBlank() }
        set(value) = store.putString("dl_folder", value)
    var maxConcurrent: Int
        get() = store.int("dl_concurrent", 2).coerceIn(1, 4)
        set(value) = store.putInt("dl_concurrent", value.coerceIn(1, 4))
    var magnetHandling: MagnetHandling
        get() = MagnetHandling.fromName(store.getString("dl_magnet"))
        set(value) = store.putString("dl_magnet", value.name)
    var preferredService: DebridService?
        get() = DebridService.fromId(store.getString("dl_service"))
        set(value) = store.putString("dl_service", value?.id)

    /** Use the keys already set in the app's Settings → Debrid (Real-Debrid, TorBox, Premiumize). */
    var useAppDebridKeys: Boolean
        get() = store.bool("dl_app_keys", true)
        set(value) = store.putBool("dl_app_keys", value)

    fun ownKey(service: DebridService): String = secrets.getString("dl_key_${service.id}").orEmpty()
    fun setOwnKey(service: DebridService, key: String) = secrets.putString("dl_key_${service.id}", key.trim().ifBlank { null })

    var autoExtract: Boolean
        get() = store.bool("dl_extract", true)
        set(value) = store.putBool("dl_extract", value)
    var deleteArchives: Boolean
        get() = store.bool("dl_delete_archives", false)
        set(value) = store.putBool("dl_delete_archives", value)
    var defenderScan: Boolean
        get() = store.bool("dl_defender", true)
        set(value) = store.putBool("dl_defender", value)
    var notifyDone: Boolean
        get() = store.bool("dl_notify", true)
        set(value) = store.putBool("dl_notify", value)
    var openFolderWhenDone: Boolean
        get() = store.bool("dl_open_folder", false)
        set(value) = store.putBool("dl_open_folder", value)
    var addToLibrary: Boolean
        get() = store.bool("dl_add_library", true)
        set(value) = store.putBool("dl_add_library", value)
    var sevenZipPath: String?
        get() = store.getString("dl_7z")?.takeIf { it.isNotBlank() }
        set(value) = store.putString("dl_7z", value)
    var speedLimitKBps: Int
        get() = store.int("dl_limit", 0).coerceAtLeast(0)
        set(value) = store.putInt("dl_limit", value.coerceAtLeast(0))
    var hideUntrusted: Boolean
        get() = store.bool("dl_hide_untrusted", true)
        set(value) = store.putBool("dl_hide_untrusted", value)
    var confirmRisky: Boolean
        get() = store.bool("dl_confirm_risky", true)
        set(value) = store.putBool("dl_confirm_risky", value)
    var syncSourcesOnStart: Boolean
        get() = store.bool("dl_sync_start", true)
        set(value) = store.putBool("dl_sync_start", value)
    var acceptedNotice: Boolean
        get() = store.bool("dl_notice", false)
        set(value) = store.putBool("dl_notice", value)
}
