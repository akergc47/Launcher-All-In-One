package com.aio.juegos.motor

import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

internal data class HltbResult(
    val name: String,
    val mainHours: Double?,
    val extraHours: Double?,
    val completionistHours: Double?,
    val imageUrl: String?,
    val similarity: Double,
)

/**
 * HowLongToBeat has no public API: its site's search endpoint (and the key it needs) is read from
 * the site's own script, as other open-source tools do. When the site changes this simply finds
 * nothing and the user can type their own estimate instead.
 */
internal object HowLongToBeat {
    private const val Site = "https://howlongtobeat.com"
    @Volatile private var cachedEndpoint: Pair<String, String?>? = null
    @Volatile private var cachedAtMs = 0L

    private fun headers() = mapOf(
        "Referer" to "$Site/",
        "Origin" to Site,
        "Accept" to "*/*",
    )

    /** Finds "/api/<endpoint>/" + key in the site's scripts. */
    private fun discoverEndpoint(): Pair<String, String?>? {
        cachedEndpoint?.let { if (System.currentTimeMillis() - cachedAtMs < 6 * 60 * 60 * 1000) return it }
        val html = Http.getText(Site, headers())
        val scripts = Regex("src=\"([^\"]+\\.js)\"").findAll(html).map { it.groupValues[1] }
            .filter { it.contains("_app-") || it.contains("/pages/") || it.contains("chunks") }
            .toList()
            .sortedByDescending { it.contains("_app-") }
        val concat = Regex("""fetch\(\s*["'`]/api/([A-Za-z0-9_]+)/["'`]\s*((?:\.concat\(\s*["'`][^"'`]*["'`]\s*\))+)""")
        val part = Regex("""\.concat\(\s*["'`]([^"'`]*)["'`]\s*\)""")
        val plain = Regex("""["'`]/api/(search|find|seek|lookup|s)/([A-Za-z0-9]{6,})["'`]""")
        for (src in scripts.take(12)) {
            val url = if (src.startsWith("http")) src else Site + (if (src.startsWith("/")) src else "/$src")
            val js = runCatching { Http.getText(url, headers()) }.getOrNull() ?: continue
            concat.find(js)?.let { match ->
                val key = part.findAll(match.groupValues[2]).joinToString("") { it.groupValues[1] }
                val found = match.groupValues[1] to key.ifBlank { null }
                cachedEndpoint = found
                cachedAtMs = System.currentTimeMillis()
                return found
            }
            plain.find(js)?.let { match ->
                val found = match.groupValues[1] to match.groupValues[2]
                cachedEndpoint = found
                cachedAtMs = System.currentTimeMillis()
                return found
            }
        }
        return null
    }

    private fun payload(term: String): JSONObject = JSONObject()
        .put("searchType", "games")
        .put("searchTerms", JSONArray(term.split(' ').filter { it.isNotBlank() }))
        .put("searchPage", 1)
        .put("size", 20)
        .put(
            "searchOptions",
            JSONObject()
                .put(
                    "games",
                    JSONObject()
                        .put("userId", 0)
                        .put("platform", "")
                        .put("sortCategory", "popular")
                        .put("rangeCategory", "main")
                        .put("rangeTime", JSONObject().put("min", JSONObject.NULL).put("max", JSONObject.NULL))
                        .put("gameplay", JSONObject().put("perspective", "").put("flow", "").put("genre", "").put("difficulty", ""))
                        .put("rangeYear", JSONObject().put("min", "").put("max", ""))
                        .put("modifier", ""),
                )
                .put("users", JSONObject().put("sortCategory", "postcount"))
                .put("lists", JSONObject().put("sortCategory", "follows"))
                .put("filter", "")
                .put("sort", 0)
                .put("randomizer", 0),
        )
        .put("useCache", true)

    fun similarity(a: String, b: String): Double {
        val x = a.lowercase(Locale.ROOT).filter { it.isLetterOrDigit() }
        val y = b.lowercase(Locale.ROOT).filter { it.isLetterOrDigit() }
        if (x.isEmpty() || y.isEmpty()) return 0.0
        if (x == y) return 1.0
        val distance = levenshtein(x, y)
        return 1.0 - distance.toDouble() / maxOf(x.length, y.length)
    }

    private fun levenshtein(a: String, b: String): Int {
        val prev = IntArray(b.length + 1) { it }
        val cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(cur[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost)
            }
            System.arraycopy(cur, 0, prev, 0, cur.size)
        }
        return prev[b.length]
    }

    fun parseResults(term: String, json: JSONObject): List<HltbResult> {
        val data = json.optJSONArray("data") ?: return emptyList()
        return (0 until data.length()).mapNotNull { i ->
            val game = data.optJSONObject(i) ?: return@mapNotNull null
            val name = game.optString("game_name").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            fun hours(key: String) = game.optLong(key, 0L).takeIf { it > 0 }?.let { it / 3600.0 }
            HltbResult(
                name = name,
                mainHours = hours("comp_main"),
                extraHours = hours("comp_plus"),
                completionistHours = hours("comp_100"),
                imageUrl = game.optString("game_image").takeIf { it.isNotBlank() }?.let { "$Site/games/$it" },
                similarity = similarity(term, name),
            )
        }.sortedByDescending { it.similarity }
    }

    fun search(term: String): List<HltbResult> {
        val (endpoint, key) = discoverEndpoint() ?: return emptyList()
        val extra = HashMap(headers())
        // Newer versions of the site hand out a short-lived token first.
        runCatching {
            val init = Http.request("$Site/api/$endpoint/init?t=${System.currentTimeMillis()}", headers = headers())
            if (init.status in 200..299) {
                JSONObject(init.body).optString("token").takeIf { it.isNotBlank() }?.let { extra["x-auth-token"] = it }
            }
        }
        val url = if (key != null) "$Site/api/$endpoint/$key" else "$Site/api/$endpoint"
        val response = Http.postJson(url, payload(term), extra)
        if (response.status !in 200..299) {
            cachedEndpoint = null
            return emptyList()
        }
        return parseResults(term, JSONObject(response.body))
    }

    /** The best match for a title, if it is close enough. */
    fun lookup(title: String): HltbResult? = runCatching {
        val cleaned = title.replace(Regex("[™®©]"), "").replace(Regex("\\s*[-:]?\\s*(GOTY|Game of the Year|Definitive|Complete|Remastered)( Edition)?\\s*$", RegexOption.IGNORE_CASE), "").trim()
        search(cleaned).firstOrNull { it.similarity >= 0.55 }
    }.getOrNull()
}
