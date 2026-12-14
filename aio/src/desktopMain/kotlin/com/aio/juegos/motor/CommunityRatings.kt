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

    fun forAppId(appId: String): Summary? = runCatching { fetch(appId) }.getOrNull()

    /** Like [forAppId], but a network failure throws (so the caller can try again later). */
    fun fetch(appId: String): Summary? {
        val url = "https://store.steampowered.com/appreviews/$appId?" +
            Http.query(mapOf("json" to "1", "language" to "all", "purchase_type" to "all", "num_per_page" to "0", "filter" to "summary"))
        return parse(Http.getJson(url))
    }

    /** The Steam app id for a game: its own, or the best title match in the Steam store. */
    fun appIdFor(game: Game): String? {
        game.steamAppId?.takeIf { it.isNotBlank() }?.let { return it }
        if (game.source == GameSource.STEAM) game.sourceId.takeIf { it.all(Char::isDigit) }?.let { return it }
        val matches = runCatching { SteamStoreArtwork.search(game.title) }.getOrDefault(emptyList())
        return matches.firstOrNull { HowLongToBeat.similarity(it.name, game.title) >= 0.8 }?.id
    }
}

/** Stars on GOG (0–5) from its public catalog, matched by title (no key needed). */
internal object GogRatings {
    /** The best match for [title] in a catalog answer: its stars, or null when it has no reviews or no close match. */
    fun parse(json: JSONObject, title: String): Float? {
        val products = json.optJSONArray("products") ?: return null
        val match = (0 until products.length()).map { products.getJSONObject(it) }
            .filter { HowLongToBeat.similarity(it.optString("title"), title) >= 0.8 }
            .maxByOrNull { HowLongToBeat.similarity(it.optString("title"), title) } ?: return null
        val rating = match.optInt("reviewsRating", 0) // de 0 a 50
        if (rating <= 0 || match.optInt("reviewsCount", 1) <= 0) return null
        return (rating / 10f).coerceIn(0f, 5f)
    }

    fun forTitle(title: String): Float? = runCatching { fetch(title) }.getOrNull()

    /** Like [forTitle], but a network failure throws. */
    fun fetch(title: String): Float? {
        val url = "https://catalog.gog.com/v1/catalog?" +
            Http.query(mapOf("limit" to "5", "query" to "like:$title", "productType" to "in:game,pack", "order" to "desc:score"))
        return parse(Http.getJson(url), title)
    }
}

/** OpenCritic's top-critic score (0–100), through its RapidAPI (needs the user's free key). */
internal object OpenCriticRatings {
    private const val Host = "opencritic-api.p.rapidapi.com"

    /** The id of the closest name in a search answer (null when none is close). */
    fun parseSearch(results: org.json.JSONArray, title: String): Long? =
        (0 until results.length()).map { results.getJSONObject(it) }
            .filter { HowLongToBeat.similarity(it.optString("name"), title) >= 0.8 }
            .maxByOrNull { HowLongToBeat.similarity(it.optString("name"), title) }
            ?.optLong("id")?.takeIf { it > 0 }

    /** The score of a game answer; OpenCritic gives -1 when it has too few reviews. */
    fun parseGame(json: JSONObject): Int? =
        json.optDouble("topCriticScore", -1.0).takeIf { it >= 0 }?.let { Math.round(it).toInt().coerceIn(0, 100) }

    fun forTitle(title: String, key: String): Int? = runCatching { fetch(title, key) }.getOrNull()

    /** Like [forTitle], but a network failure throws. */
    fun fetch(title: String, key: String): Int? {
        if (key.isBlank()) return null
        val headers = mapOf("X-RapidAPI-Key" to key, "X-RapidAPI-Host" to Host)
        val id = parseSearch(Http.getJsonArray("https://$Host/game/search?" + Http.query(mapOf("criteria" to title)), headers), title)
            ?: return null
        return parseGame(Http.getJson("https://$Host/game/$id", headers))
    }
}
