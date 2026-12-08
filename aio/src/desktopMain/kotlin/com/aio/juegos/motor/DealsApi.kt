package com.aio.juegos.motor

import java.time.Instant
import org.json.JSONObject

internal data class DealStore(val id: String, val name: String, val iconUrl: String?, val active: Boolean)

internal data class GameDeal(
    val dealId: String,
    val title: String,
    val storeId: String,
    val salePrice: Double,
    val normalPrice: Double,
    val savingsPercent: Int,
    val thumbUrl: String?,
    val steamAppId: String?,
    val metacritic: Int?,
    val steamRating: String?,
    val dealRating: Double?,
    val releaseDateMs: Long?,
) {
    val redirectUrl: String get() = "https://www.cheapshark.com/redirect?dealID=$dealId"
    val isFree: Boolean get() = salePrice <= 0.0
}

internal data class FreeGame(
    val title: String,
    val store: String,
    val imageUrl: String?,
    val url: String,
    val endsAtMs: Long?,
    val startsAtMs: Long?,
    val worth: String?,
    val description: String?,
    val upcoming: Boolean,
)

internal enum class DealSort(val label: String, val apiValue: String) {
    RATING("Mejor oferta", "Deal Rating"),
    SAVINGS("Mayor descuento", "Savings"),
    PRICE("Precio más bajo", "Price"),
    METACRITIC("Metacritic", "Metacritic"),
    RECENT("Más recientes", "Recent"),
    RELEASE("Lanzamiento", "Release"),
}

/**
 * Deals from many PC stores (CheapShark: Steam, Epic, GOG, Humble, Fanatical, GMG…), Epic's weekly
 * free games and current giveaways (GamerPower). None of them needs an account.
 */
internal object DealsApi {
    private const val CheapShark = "https://www.cheapshark.com/api/1.0"

    fun stores(): List<DealStore> {
        val array = Http.getJsonArray("$CheapShark/stores")
        return (0 until array.length()).mapNotNull { i ->
            val obj = array.optJSONObject(i) ?: return@mapNotNull null
            DealStore(
                id = obj.optString("storeID"),
                name = obj.optString("storeName"),
                iconUrl = obj.optJSONObject("images")?.optString("icon")?.takeIf { it.isNotBlank() }?.let { "https://www.cheapshark.com$it" },
                active = obj.optInt("isActive", 1) == 1,
            )
        }.filter { it.active }
    }

    fun deals(
        title: String = "",
        storeIds: Collection<String> = emptyList(),
        sort: DealSort = DealSort.RATING,
        maxPrice: Int? = null,
        page: Int = 0,
        aaaOnly: Boolean = false,
    ): List<GameDeal> {
        val params = mutableMapOf<String, String?>(
            "pageNumber" to page.toString(),
            "pageSize" to "60",
            "sortBy" to sort.apiValue,
            "onSale" to "1",
        )
        if (title.isNotBlank()) params["title"] = title
        if (storeIds.isNotEmpty()) params["storeID"] = storeIds.joinToString(",")
        maxPrice?.let { params["upperPrice"] = it.toString() }
        if (aaaOnly) params["AAA"] = "1"
        val array = Http.getJsonArray("$CheapShark/deals?" + Http.query(params))
        return (0 until array.length()).mapNotNull { i -> array.optJSONObject(i)?.let(::parseDeal) }
    }

    fun parseDeal(obj: JSONObject): GameDeal? {
        val id = obj.optString("dealID").takeIf { it.isNotBlank() } ?: return null
        return GameDeal(
            dealId = id,
            title = obj.optString("title"),
            storeId = obj.optString("storeID"),
            salePrice = obj.optString("salePrice").toDoubleOrNull() ?: 0.0,
            normalPrice = obj.optString("normalPrice").toDoubleOrNull() ?: 0.0,
            savingsPercent = (obj.optString("savings").toDoubleOrNull() ?: 0.0).toInt(),
            thumbUrl = obj.optString("thumb").takeIf { it.isNotBlank() },
            steamAppId = obj.optString("steamAppID").takeIf { it.isNotBlank() && it != "null" },
            metacritic = obj.optString("metacriticScore").toIntOrNull()?.takeIf { it > 0 },
            steamRating = obj.optString("steamRatingText").takeIf { it.isNotBlank() && it != "null" },
            dealRating = obj.optString("dealRating").toDoubleOrNull(),
            releaseDateMs = obj.optLong("releaseDate", 0L).takeIf { it > 0 }?.times(1000),
        )
    }

    /** Epic's current and upcoming free games. */
    fun epicFreeGames(country: String = "MX", locale: String = "es-MX"): List<FreeGame> {
        val url = "https://store-site-backend-static.ak.epicgames.com/freeGamesPromotions?" +
            Http.query(mapOf("locale" to locale, "country" to country, "allowCountries" to country))
        val elements = Http.getJson(url).optJSONObject("data")?.optJSONObject("Catalog")
            ?.optJSONObject("searchStore")?.optJSONArray("elements") ?: return emptyList()
        val out = ArrayList<FreeGame>()
        for (i in 0 until elements.length()) {
            val e = elements.optJSONObject(i) ?: continue
            val promotions = e.optJSONObject("promotions") ?: continue
            fun firstOffer(key: String): JSONObject? =
                promotions.optJSONArray(key)?.optJSONObject(0)?.optJSONArray("promotionalOffers")?.optJSONObject(0)
            val current = firstOffer("promotionalOffers")
            val upcoming = firstOffer("upcomingPromotionalOffers")
            val offer = current ?: upcoming ?: continue
            val discount = offer.optJSONObject("discountSetting")?.optInt("discountPercentage", -1) ?: -1
            if (discount != 0) continue
            val images = e.optJSONArray("keyImages")
            var image: String? = null
            if (images != null) {
                for (j in 0 until images.length()) {
                    val img = images.optJSONObject(j) ?: continue
                    if (img.optString("type") in listOf("OfferImageTall", "Thumbnail", "DieselStoreFrontTall")) {
                        image = img.optString("url")
                        break
                    }
                }
                if (image == null) image = images.optJSONObject(0)?.optString("url")
            }
            val slug = e.optJSONObject("catalogNs")?.optJSONArray("mappings")?.optJSONObject(0)?.optString("pageSlug")
                ?.takeIf { it.isNotBlank() } ?: e.optString("productSlug").takeIf { it.isNotBlank() && it != "[]" }
            out += FreeGame(
                title = e.optString("title"),
                store = "Epic Games",
                imageUrl = image,
                url = slug?.let { "https://store.epicgames.com/$locale/p/$it" } ?: "https://store.epicgames.com/$locale/free-games",
                endsAtMs = offer.optString("endDate").takeIf { it.isNotBlank() }?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() },
                startsAtMs = offer.optString("startDate").takeIf { it.isNotBlank() }?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() },
                worth = null,
                description = e.optString("description").takeIf { it.isNotBlank() },
                upcoming = current == null,
            )
        }
        return out
    }

    /** Current PC game giveaways on every store (GamerPower). */
    fun giveaways(): List<FreeGame> {
        val array = Http.getJsonArray("https://www.gamerpower.com/api/giveaways?platform=pc&type=game")
        return (0 until array.length()).mapNotNull { i ->
            val g = array.optJSONObject(i) ?: return@mapNotNull null
            FreeGame(
                title = g.optString("title"),
                store = g.optString("platforms").substringBefore(',').ifBlank { "PC" },
                imageUrl = g.optString("image").ifBlank { g.optString("thumbnail") }.takeIf { it.isNotBlank() },
                url = g.optString("open_giveaway_url").ifBlank { g.optString("gamerpower_url") },
                endsAtMs = g.optString("end_date").takeIf { it.isNotBlank() && it != "N/A" }?.let {
                    runCatching { java.time.LocalDateTime.parse(it.replace(' ', 'T')).atZone(java.time.ZoneId.of("UTC")).toInstant().toEpochMilli() }.getOrNull()
                },
                startsAtMs = null,
                worth = g.optString("worth").takeIf { it.isNotBlank() && it != "N/A" },
                description = g.optString("description").takeIf { it.isNotBlank() },
                upcoming = false,
            )
        }
    }

    /** The store page to open for a deal: the store's own app when possible. */
    fun storeTarget(deal: GameDeal): String = when {
        deal.storeId == "1" && deal.steamAppId != null -> "steam://store/${deal.steamAppId}"
        else -> deal.redirectUrl
    }
}
