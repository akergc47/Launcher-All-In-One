package com.aio.juegos.motor

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.text.Normalizer
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.Locale
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

/**
 * Download sources in the same JSON format as Hydra Launcher's: the user adds them by link or
 * file. Aio ships none and doesn't recommend any.
 *
 * ```
 * { "name": "…", "downloads": [ { "title": "…", "uris": ["magnet:?…", "https://…"],
 *   "uploadDate": "2024-05-01T10:00:00.000Z", "fileSize": "12.4 GB" } ] }
 * ```
 */
internal enum class SourceTrust(val label: String, val description: String) {
    TRUSTED("Confiable", "La conoces y la usas desde hace tiempo"),
    UNKNOWN("Sin evaluar", "Todavía no decides"),
    CAUTION("Con precaución", "Algunos enlaces te dieron problemas"),
    UNTRUSTED("No confiable", "Se oculta al buscar si así lo eliges"),
    ;

    companion object {
        fun fromName(name: String?) = entries.firstOrNull { it.name == name } ?: UNKNOWN
    }
}

internal data class DownloadSource(
    val id: String,
    val name: String,
    /** Where it's synced from; null for a file the user picked (kept as a copy). */
    val url: String?,
    val enabled: Boolean = true,
    val favorite: Boolean = false,
    val trust: SourceTrust = SourceTrust.UNKNOWN,
    val addedMs: Long = System.currentTimeMillis(),
    val lastSyncMs: Long? = null,
    val count: Int = 0,
    val error: String? = null,
    val notes: String = "",
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("name", name).put("url", url ?: JSONObject.NULL)
        .put("enabled", enabled).put("favorite", favorite).put("trust", trust.name)
        .put("addedMs", addedMs).put("lastSyncMs", lastSyncMs ?: JSONObject.NULL)
        .put("count", count).put("error", error ?: JSONObject.NULL).put("notes", notes)

    companion object {
        fun fromJson(o: JSONObject): DownloadSource? {
            val id = o.optString("id").takeIf { it.isNotBlank() } ?: return null
            return DownloadSource(
                id = id,
                name = o.optString("name").ifBlank { "Fuente" },
                url = o.optString("url").takeIf { !o.isNull("url") && it.isNotBlank() },
                enabled = o.optBoolean("enabled", true),
                favorite = o.optBoolean("favorite", false),
                trust = SourceTrust.fromName(o.optString("trust")),
                addedMs = o.optLong("addedMs", 0L),
                lastSyncMs = if (o.isNull("lastSyncMs") || !o.has("lastSyncMs")) null else o.optLong("lastSyncMs"),
                count = o.optInt("count", 0),
                error = o.optString("error").takeIf { !o.isNull("error") && it.isNotBlank() },
                notes = o.optString("notes"),
            )
        }
    }
}

/** Labels read from a title, for the filters. */
internal enum class EntryTag(val label: String) {
    PORTABLE("Portable"),
    PREINSTALLED("Preinstalado"),
    SPANISH("Español"),
    MULTILANG("Varios idiomas"),
    DLC("Con DLC"),
    UPDATE("Actualización"),
}

internal enum class UriKind(val label: String) {
    MAGNET("Torrent (magnet)"),
    TORRENT_FILE("Archivo .torrent"),
    DIRECT("Descarga directa"),
    HOSTER("Servidor de descargas"),
    OTHER("Otro enlace"),
}

internal data class SourceEntry(
    val sourceId: String,
    val title: String,
    val uris: List<String>,
    val uploadDate: String? = null,
    val uploadMs: Long? = null,
    val fileSizeText: String? = null,
    val sizeBytes: Long? = null,
) {
    val tags: Set<EntryTag> by lazy { DownloadSourceParser.tagsOf(title) }
    val key: String by lazy { DownloadSourceParser.normalize(title) }
}

internal enum class RiskLevel(val label: String) { LOW("Riesgo bajo"), MEDIUM("Riesgo medio"), HIGH("Riesgo alto") }

internal data class RiskReport(val level: RiskLevel, val reasons: List<String>)

internal object DownloadSourceParser {
    data class Parsed(val name: String?, val entries: List<SourceEntry>, val skipped: Int)

    private const val MAX_ENTRIES = 400_000

    /** Reads a source; tolerant with field names ("uris", "uri", "url", "links", "magnet"…). */
    fun parse(text: String, sourceId: String): Parsed {
        val trimmed = text.trim().removePrefix("﻿").trim()
        require(trimmed.startsWith("{") || trimmed.startsWith("[")) { "El archivo no es JSON." }
        val root: Any = if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONObject(trimmed)
        val data = (root as? JSONObject)?.optJSONObject("data")
        val name = ((root as? JSONObject)?.optString("name")?.takeIf { it.isNotBlank() }
            ?: data?.optString("name")?.takeIf { it.isNotBlank() })?.trim()?.take(80)
        val items: JSONArray = when (root) {
            is JSONArray -> root
            is JSONObject -> listOf("downloads", "games", "items", "repacks", "data", "results")
                .firstNotNullOfOrNull { key -> root.optJSONArray(key) }
                ?: data?.optJSONArray("downloads")
                ?: throw IllegalArgumentException("El JSON no tiene la lista \"downloads\" de una fuente de Hydra.")
            else -> JSONArray()
        }
        val entries = ArrayList<SourceEntry>(minOf(items.length(), MAX_ENTRIES))
        var skipped = 0
        for (i in 0 until minOf(items.length(), MAX_ENTRIES)) {
            val item = items.optJSONObject(i)
            if (item == null) {
                skipped++
                continue
            }
            val title = (item.optString("title").ifBlank { item.optString("name") }).trim()
            val uris = LinkedHashSet<String>()
            for (key in listOf("uris", "links", "urls", "magnets")) {
                item.optJSONArray(key)?.let { array ->
                    for (j in 0 until array.length()) {
                        val value = array.opt(j)
                        val uri = when (value) {
                            is String -> value
                            is JSONObject -> value.optString("url").ifBlank { value.optString("uri").ifBlank { value.optString("link") } }
                            else -> ""
                        }.trim()
                        if (uri.isNotEmpty()) uris += uri
                    }
                }
            }
            for (key in listOf("uris", "links", "urls", "magnets")) {
                (item.opt(key) as? String)?.trim()?.takeIf { it.isNotEmpty() }?.let { uris += it }
            }
            for (key in listOf("uri", "url", "link", "magnet")) {
                item.optString(key).trim().takeIf { it.isNotEmpty() }?.let { uris += it }
            }
            val usable = uris.filter { isUsableUri(it) }
            if (title.isEmpty() || usable.isEmpty()) {
                skipped++
                continue
            }
            val dateText = item.optString("uploadDate").ifBlank { item.optString("date") }.takeIf { it.isNotBlank() }
            val sizeText = when (val size = item.opt("fileSize") ?: item.opt("size")) {
                is Number -> size.toLong().toString()
                is String -> size.takeIf { it.isNotBlank() }
                else -> null
            }
            entries += SourceEntry(
                sourceId = sourceId,
                title = title.take(300),
                uris = usable,
                uploadDate = dateText,
                uploadMs = parseDate(dateText),
                fileSizeText = sizeText,
                sizeBytes = parseSize(sizeText),
            )
        }
        return Parsed(name, entries, skipped)
    }

    fun isUsableUri(uri: String): Boolean {
        val lower = uri.lowercase(Locale.ROOT)
        return lower.startsWith("magnet:?") || lower.startsWith("https://") || lower.startsWith("http://")
    }

    fun kindOf(uri: String): UriKind {
        val lower = uri.lowercase(Locale.ROOT)
        if (lower.startsWith("magnet:?")) return UriKind.MAGNET
        if (!lower.startsWith("http")) return UriKind.OTHER
        val path = lower.substringBefore('?').substringBefore('#')
        val ext = path.substringAfterLast('/').substringAfterLast('.', "")
        return when {
            ext == "torrent" -> UriKind.TORRENT_FILE
            ext in directExtensions || Regex("""\.(r\d{2}|\d{3}|part\d+\.rar)$""").containsMatchIn(path) -> UriKind.DIRECT
            else -> UriKind.HOSTER
        }
    }

    private val directExtensions = setOf("zip", "rar", "7z", "iso", "exe", "msi", "bin", "tar", "gz", "xz", "zst", "cab", "pkg", "nsp", "xci", "chd", "cue")

    /** "12.4 GB", "850 MB", "1,2 GiB", or a plain number of bytes. */
    fun parseSize(text: String?): Long? {
        val raw = text?.trim()?.replace(',', '.') ?: return null
        raw.toLongOrNull()?.let { return it.takeIf { n -> n > 0 } }
        val match = Regex("""([\d.]+)\s*([KMGT]?)(I?B)?""", RegexOption.IGNORE_CASE).find(raw) ?: return null
        val number = match.groupValues[1].toDoubleOrNull() ?: return null
        val unit = when (match.groupValues[2].uppercase(Locale.ROOT)) {
            "K" -> 1024.0
            "M" -> 1024.0 * 1024
            "G" -> 1024.0 * 1024 * 1024
            "T" -> 1024.0 * 1024 * 1024 * 1024
            else -> 1.0
        }
        return (number * unit).toLong().takeIf { it > 0 }
    }

    fun parseDate(text: String?): Long? {
        val raw = text?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return runCatching { Instant.parse(raw).toEpochMilli() }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(raw).toInstant().toEpochMilli() }.getOrNull()
            ?: runCatching { LocalDate.parse(raw.take(10)).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli() }.getOrNull()
            ?: raw.toLongOrNull()?.let { if (it < 10_000_000_000L) it * 1000 else it }
    }

    /** Lower case, no accents, no [brackets] or (notes), no versions: for matching titles. */
    fun normalize(title: String): String {
        var t = Normalizer.normalize(title, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT)
        t = t.replace(Regex("""\[[^\]]*]|\([^)]*\)|\{[^}]*}"""), " ")
        t = t.replace(Regex("""\b(v|ver|version|build|b)\s?\d[\w.\-]*"""), " ")
        t = t.replace(Regex("""\+\s*\d*\s*(dlcs?|bonus|updates?|ost|soundtracks?)\b.*"""), " ")
        t = t.replace("&", " and ").replace(Regex("""['’`]"""), "")
        t = t.replace(Regex("""[^a-z0-9]+"""), " ")
        return t.trim().replace(Regex("""\s+"""), " ")
    }

    fun tagsOf(title: String): Set<EntryTag> {
        val t = Normalizer.normalize(title, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT)
        val tags = HashSet<EntryTag>()
        if (Regex("""\bportable\b""").containsMatchIn(t)) tags += EntryTag.PORTABLE
        if (Regex("""\bpre[\s\-_]?(installed|instalado|install)\b""").containsMatchIn(t)) tags += EntryTag.PREINSTALLED
        if (Regex("""\b(espanol|spanish|latino|castellano|esp)\b""").containsMatchIn(t)) tags += EntryTag.SPANISH
        if (Regex("""\bmulti\s?\d*\b""").containsMatchIn(t)) tags += EntryTag.MULTILANG
        if (Regex("""\bdlcs?\b""").containsMatchIn(t)) tags += EntryTag.DLC
        if (Regex("""\b(update|patch|hotfix)\b""").containsMatchIn(t) && !Regex("""\+\s*\d*\s*updates?""").containsMatchIn(t)) tags += EntryTag.UPDATE
        return tags
    }

    /** Whether a source title is a release of [gameTitle] (not a different game that starts the same). */
    fun matches(entryKey: String, gameTitle: String): Boolean {
        val game = normalize(gameTitle)
        if (game.length < 2) return false
        if (entryKey == game) return true
        if (entryKey.startsWith("$game ")) {
            // "hades" must not match "hades ii": a number or roman numeral right after is a sequel.
            val next = entryKey.removePrefix("$game ").substringBefore(' ')
            return !(next.toIntOrNull() != null || next in setOf("ii", "iii", "iv", "v", "vi", "vii", "viii", "ix", "x", "2", "3", "4", "5"))
        }
        return HowLongToBeat.similarity(entryKey, game) >= 0.9
    }

    private val shorteners = setOf(
        "bit.ly", "tinyurl.com", "adf.ly", "ouo.io", "ouo.press", "shrinkme.io", "shorte.st", "linkvertise.com",
        "exe.io", "cutt.ly", "is.gd", "t.co", "rb.gy", "shrtco.de",
    )
    private val executable = setOf("exe", "msi", "scr", "bat", "cmd", "vbs", "ps1", "js", "jar", "com", "pif")

    /**
     * A rough idea of how careful to be, from what Aio can see: how much you trust the source and
     * what the link looks like. It is not a virus scan.
     */
    fun risk(entry: SourceEntry, source: DownloadSource?, uri: String = entry.uris.first()): RiskReport {
        val reasons = ArrayList<String>()
        var score = when (source?.trust ?: SourceTrust.UNKNOWN) {
            SourceTrust.TRUSTED -> 0
            SourceTrust.UNKNOWN -> 1
            SourceTrust.CAUTION -> 2
            SourceTrust.UNTRUSTED -> 4
        }
        when (source?.trust ?: SourceTrust.UNKNOWN) {
            SourceTrust.UNKNOWN -> reasons += "La fuente no ha sido evaluada"
            SourceTrust.CAUTION -> reasons += "Marcaste la fuente con precaución"
            SourceTrust.UNTRUSTED -> reasons += "Marcaste la fuente como no confiable"
            SourceTrust.TRUSTED -> Unit
        }
        val lower = uri.lowercase(Locale.ROOT)
        if (lower.startsWith("http://")) {
            score += 1
            reasons += "El enlace no usa conexión segura (https)"
        }
        val host = runCatching { java.net.URI(uri).host?.lowercase(Locale.ROOT)?.removePrefix("www.") }.getOrNull()
        if (host != null && host in shorteners) {
            score += 2
            reasons += "Es un acortador de enlaces (suelen llevar a anuncios)"
        }
        val ext = lower.substringBefore('?').substringAfterLast('/').substringAfterLast('.', "")
        if (ext in executable) {
            score += 3
            reasons += "Descarga un programa ejecutable directamente"
        }
        if (entry.sizeBytes == null) reasons += "La fuente no indica el tamaño"
        val level = when {
            score >= 4 -> RiskLevel.HIGH
            score >= 2 -> RiskLevel.MEDIUM
            else -> RiskLevel.LOW
        }
        return RiskReport(level, reasons)
    }
}

/** The sources and their cached JSON (in the data folder, Descargas/Fuentes). */
internal class DownloadSourceStore(private val store: KeyValueStore, private val cacheDir: () -> Path) {
    fun sources(): List<DownloadSource> = store.getString("download_sources")?.let { raw ->
        runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { DownloadSource.fromJson(array.getJSONObject(it)) }
        }.getOrNull()
    }.orEmpty()

    fun save(list: List<DownloadSource>) {
        store.putString("download_sources", JSONArray(list.map { it.toJson() }).toString())
    }

    fun upsert(source: DownloadSource) {
        val list = sources()
        save(if (list.any { it.id == source.id }) list.map { if (it.id == source.id) source else it } else list + source)
    }

    fun remove(id: String) {
        save(sources().filterNot { it.id == id })
        runCatching { Files.deleteIfExists(cacheFile(id)) }
    }

    fun newId(): String = "src-" + UUID.randomUUID().toString().take(8)

    fun cacheFile(id: String): Path = cacheDir().also { runCatching { Files.createDirectories(it) } }.resolve("$id.json")

    fun writeCache(id: String, text: String) {
        val target = cacheFile(id)
        val temp = target.resolveSibling("$id.json.tmp")
        Files.writeString(temp, text)
        Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING)
    }

    fun readCache(id: String): String? = runCatching { Files.readString(cacheFile(id)) }.getOrNull()
}

/** All entries of the enabled sources, searchable. */
internal class SourceIndex(val entries: List<SourceEntry>) {
    data class Filters(
        val onlyFavorites: Boolean = false,
        val hideUntrusted: Boolean = true,
        val requiredTags: Set<EntryTag> = emptySet(),
        val kinds: Set<UriKind> = emptySet(),
        val sourceId: String? = null,
    )

    enum class Sort(val label: String) { RELEVANCE("Relevancia"), NEWEST("Más reciente"), SIZE_ASC("Más pequeño"), SIZE_DESC("Más grande") }

    fun search(query: String, sources: Map<String, DownloadSource>, filters: Filters, sort: Sort, limit: Int = 300): List<SourceEntry> {
        val tokens = DownloadSourceParser.normalize(query).split(' ').filter { it.isNotBlank() }
        val result = entries.asSequence()
            .filter { e -> tokens.isEmpty() || tokens.all { e.key.contains(it) } }
            .filter { e -> pass(e, sources, filters) }
            .toList()
        val sorted = when (sort) {
            Sort.RELEVANCE -> {
                val joined = tokens.joinToString(" ")
                result.sortedWith(
                    compareByDescending<SourceEntry> { sources[it.sourceId]?.favorite == true }
                        .thenByDescending { if (joined.isNotEmpty() && it.key.startsWith(joined)) 1 else 0 }
                        .thenBy { sources[it.sourceId]?.trust?.ordinal ?: 1 }
                        .thenByDescending { it.uploadMs ?: 0L },
                )
            }
            Sort.NEWEST -> result.sortedByDescending { it.uploadMs ?: 0L }
            Sort.SIZE_ASC -> result.sortedBy { it.sizeBytes ?: Long.MAX_VALUE }
            Sort.SIZE_DESC -> result.sortedByDescending { it.sizeBytes ?: 0L }
        }
        return sorted.take(limit)
    }

    /** Download options for a game of the library, favourites and trusted sources first. */
    fun forGame(title: String, sources: Map<String, DownloadSource>, filters: Filters): List<SourceEntry> {
        val first = DownloadSourceParser.normalize(title).substringBefore(' ')
        return entries.asSequence()
            .filter { it.key.startsWith(first) || first.length < 3 }
            .filter { DownloadSourceParser.matches(it.key, title) }
            .filter { pass(it, sources, filters) }
            .sortedWith(
                compareByDescending<SourceEntry> { sources[it.sourceId]?.favorite == true }
                    .thenBy { sources[it.sourceId]?.trust?.ordinal ?: 1 }
                    .thenByDescending { it.uploadMs ?: 0L },
            )
            .take(200)
            .toList()
    }

    private fun pass(e: SourceEntry, sources: Map<String, DownloadSource>, filters: Filters): Boolean {
        val source = sources[e.sourceId] ?: return false
        if (!source.enabled) return false
        if (filters.sourceId != null && e.sourceId != filters.sourceId) return false
        if (filters.onlyFavorites && !source.favorite) return false
        if (filters.hideUntrusted && source.trust == SourceTrust.UNTRUSTED) return false
        if (filters.requiredTags.isNotEmpty() && !e.tags.containsAll(filters.requiredTags)) return false
        if (filters.kinds.isNotEmpty() && e.uris.none { DownloadSourceParser.kindOf(it) in filters.kinds }) return false
        return true
    }
}
