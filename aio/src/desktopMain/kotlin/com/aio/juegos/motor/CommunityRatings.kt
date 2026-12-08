package com.aio.juegos.motor

import org.json.JSONObject

/**
 * What players think of a game, from Steam's reviews (the only store with a public, keyless
 * source; Xbox and PlayStation don't publish theirs). Games bought elsewhere are matched to
 * their Steam page by title.
 */
internal object SteamReviews {
    data class Summary(val percent: Int, val total: Int)

    /** Steam's own wording for a share of positive reviews, in Spanish. */
    fun label(percent: Int, total: Int): String = when {
        total < 10 -> "Pocas reseñas"
        percent >= 95 && total >= 500 -> "Extremadamente positivas"
        percent >= 80 -> if (total >= 50) "Muy positivas" else "Positivas"
        percent >= 70 -> "Mayormente positivas"
        percent >= 40 -> "Variadas"
        percent >= 20 -> "Mayormente negativas"
        total >= 500 -> "Extremadamente negativas"
        total >= 50 -> "Muy negativas"
        else -> "Negativas"
    }

    fun parse(json: JSONObject): Summary? {
        val summary = json.optJSONObject("query_summary") ?: return null
        val total = summary.optInt("total_reviews", 0)
        val positive = summary.optInt("total_positive", 0)
        if (total <= 0) return null
        return Summary(((positive * 100.0) / total).toInt().coerceIn(0, 100), total)
    }

    fun forAppId(appId: String): Summary? = runCatching {
        val url = "https://store.steampowered.com/appreviews/$appId?" +
            Http.query(mapOf("json" to "1", "language" to "all", "purchase_type" to "all", "num_per_page" to "0", "filter" to "summary"))
        parse(Http.getJson(url))
    }.getOrNull()

    /** The Steam app id for a game: its own, or the best title match in the Steam store. */
    fun appIdFor(game: Game): String? {
        game.steamAppId?.takeIf { it.isNotBlank() }?.let { return it }
        if (game.source == GameSource.STEAM) game.sourceId.takeIf { it.all(Char::isDigit) }?.let { return it }
        val matches = runCatching { SteamStoreArtwork.search(game.title) }.getOrDefault(emptyList())
        return matches.firstOrNull { HowLongToBeat.similarity(it.name, game.title) >= 0.8 }?.id
    }
}
