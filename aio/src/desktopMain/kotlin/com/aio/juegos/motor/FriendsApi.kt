package com.aio.juegos.motor

import java.net.URI
import org.json.JSONObject

internal enum class FriendPlatform(val label: String) {
    STEAM("Steam"),
    XBOX("Xbox"),
    PLAYSTATION("PlayStation"),
}

internal enum class FriendStatus(val label: String, val rank: Int) {
    IN_GAME("Jugando", 0),
    ONLINE("En línea", 1),
    AWAY("Ausente", 2),
    BUSY("Ocupado", 3),
    OFFLINE("Desconectado", 4),
}

internal data class Friend(
    val platform: FriendPlatform,
    val id: String,
    val name: String,
    val avatarUrl: String?,
    val status: FriendStatus,
    /** The game being played, if any. */
    val activity: String?,
    /** Where they are connected from (PS5, Xbox Series X|S, PC, móvil…). */
    val device: String?,
    val lastSeenMs: Long? = null,
    val profileUrl: String? = null,
)

internal class FriendsException(message: String) : Exception(message)

/** Steam friends through the Steam Web API (the user's own free key). */
internal object SteamFriends {
    fun fetch(apiKey: String, steamId64: String): List<Friend> {
        if (apiKey.isBlank() || steamId64.isBlank()) throw FriendsException("Falta la clave de Steam Web API o tu SteamID")
        val list = Http.request(
            "https://api.steampowered.com/ISteamUser/GetFriendList/v1/?" +
                Http.query(mapOf("key" to apiKey, "steamid" to steamId64, "relationship" to "friend")),
        )
        if (list.status == 401) throw FriendsException("Tu lista de amigos de Steam es privada o la clave no es válida")
        if (list.status !in 200..299) throw FriendsException("Steam respondió ${list.status}")
        val friends = JSONObject(list.body).optJSONObject("friendslist")?.optJSONArray("friends") ?: return emptyList()
        val ids = (0 until friends.length()).mapNotNull { friends.optJSONObject(it)?.optString("steamid") }
        return ids.chunked(100).flatMap { chunk ->
            val json = Http.getJson(
                "https://api.steampowered.com/ISteamUser/GetPlayerSummaries/v2/?" +
                    Http.query(mapOf("key" to apiKey, "steamids" to chunk.joinToString(","))),
            )
            val players = json.optJSONObject("response")?.optJSONArray("players") ?: return@flatMap emptyList<Friend>()
            (0 until players.length()).mapNotNull { i -> players.optJSONObject(i)?.let(::parsePlayer) }
        }
    }

    fun parsePlayer(p: JSONObject): Friend {
        val game = p.optString("gameextrainfo").takeIf { it.isNotBlank() }
        val state = p.optInt("personastate", 0)
        val status = when {
            game != null -> FriendStatus.IN_GAME
            state == 0 -> FriendStatus.OFFLINE
            state == 2 -> FriendStatus.BUSY
            state == 3 || state == 4 -> FriendStatus.AWAY
            else -> FriendStatus.ONLINE
        }
        return Friend(
            platform = FriendPlatform.STEAM,
            id = p.optString("steamid"),
            name = p.optString("personaname"),
            avatarUrl = p.optString("avatarfull").takeIf { it.isNotBlank() },
            status = status,
            activity = game,
            device = if (status != FriendStatus.OFFLINE) "Steam" else null,
            lastSeenMs = p.optLong("lastlogoff", 0L).takeIf { it > 0 }?.times(1000),
            profileUrl = p.optString("profileurl").takeIf { it.isNotBlank() },
        )
    }
}
