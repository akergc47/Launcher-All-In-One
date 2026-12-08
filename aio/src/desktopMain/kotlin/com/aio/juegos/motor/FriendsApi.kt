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

/** Xbox friends and their presence through OpenXBL (xbl.io), with the user's free API key. */
internal object XboxFriends {
    fun deviceLabel(type: String): String = when (type.lowercase()) {
        "scarlett" -> "Xbox Series X|S"
        "xboxone", "durango" -> "Xbox One"
        "xbox360" -> "Xbox 360"
        "pc", "win32", "windows", "windowsonecore" -> "PC"
        "ios", "android", "mobile" -> "Móvil"
        "web" -> "Web"
        else -> type
    }

    fun fetch(apiKey: String): List<Friend> {
        if (apiKey.isBlank()) throw FriendsException("Falta la clave de OpenXBL")
        val response = Http.request("https://xbl.io/api/v2/friends", headers = mapOf("X-Authorization" to apiKey, "Accept" to "application/json"))
        if (response.status == 401 || response.status == 403) throw FriendsException("La clave de OpenXBL no es válida")
        if (response.status !in 200..299) throw FriendsException("OpenXBL respondió ${response.status}")
        val people = JSONObject(response.body).optJSONArray("people") ?: return emptyList()
        return (0 until people.length()).mapNotNull { i -> people.optJSONObject(i)?.let(::parsePerson) }
    }

    fun parsePerson(p: JSONObject): Friend {
        val online = p.optString("presenceState").equals("Online", true)
        val text = p.optString("presenceText").takeIf { it.isNotBlank() }
        val devices = p.optJSONArray("presenceDevices")
        var device: String? = null
        var game: String? = null
        if (devices != null) {
            for (i in 0 until devices.length()) {
                val d = devices.optJSONObject(i) ?: continue
                device = device ?: d.optString("type").takeIf { it.isNotBlank() }?.let(::deviceLabel)
                val titles = d.optJSONArray("titles") ?: continue
                for (j in 0 until titles.length()) {
                    val t = titles.optJSONObject(j) ?: continue
                    val name = t.optString("name")
                    if (name.isNotBlank() && !name.equals("Home", true) && !name.equals("Online", true) &&
                        t.optString("placement").equals("Full", true)
                    ) {
                        game = game ?: name
                    }
                }
            }
        }
        if (game == null && text != null && online && !text.equals("Online", true) && !text.startsWith("Last seen", true)) game = text
        val status = when {
            !online -> FriendStatus.OFFLINE
            game != null -> FriendStatus.IN_GAME
            else -> FriendStatus.ONLINE
        }
        return Friend(
            platform = FriendPlatform.XBOX,
            id = p.optString("xuid"),
            name = p.optString("modernGamertag").ifBlank { p.optString("gamertag") }.ifBlank { p.optString("displayName") },
            avatarUrl = p.optString("displayPicRaw").takeIf { it.isNotBlank() },
            status = status,
            activity = game,
            device = device ?: text?.takeIf { !online && it.contains(":") }?.substringAfterLast(':')?.trim(),
        )
    }
}

/**
 * PlayStation Network friends and presence, signed in with the user's NPSSO token (copied once
 * from https://ca.account.sony.com/api/v1/ssocookie while signed in to playstation.com). The
 * refresh token is kept so the NPSSO is only needed again after about two months.
 */
internal class PsnFriends(private val npsso: String, private val refreshToken: String?, private val onRefreshToken: (String) -> Unit) {
    private companion object {
        const val ClientId = "09515159-7237-4370-9b40-3806e67c0891"
        const val BasicAuth = "Basic MDk1MTUxNTktNzIzNy00MzcwLTliNDAtMzgwNmU2N2MwODkxOnVjUGprYTV0bnRCMktxc1A="
        const val Redirect = "com.scee.psxandroid.scecompcall://redirect"
        const val Scope = "psn:mobile.v2.core psn:clientapp"
        const val TokenUrl = "https://ca.account.sony.com/api/authz/v3/oauth/token"
        const val Api = "https://m.np.playstation.com/api/userProfile/v1/internal/users"
    }

    private fun tokenFrom(response: HttpResponse): String {
        if (response.status !in 200..299) throw FriendsException("PlayStation no aceptó el inicio de sesión (${response.status})")
        val json = JSONObject(response.body)
        json.optString("refresh_token").takeIf { it.isNotBlank() }?.let(onRefreshToken)
        return json.optString("access_token").takeIf { it.isNotBlank() } ?: throw FriendsException("PlayStation no devolvió un token")
    }

    private fun accessToken(): String {
        val savedRefresh = refreshToken
        if (!savedRefresh.isNullOrBlank()) {
            val refreshed = runCatching {
                tokenFrom(
                    Http.postForm(
                        TokenUrl,
                        mapOf("refresh_token" to savedRefresh, "grant_type" to "refresh_token", "token_format" to "jwt", "scope" to Scope),
                        mapOf("Authorization" to BasicAuth),
                    ),
                )
            }.getOrNull()
            if (refreshed != null) return refreshed
        }
        if (npsso.isBlank()) throw FriendsException("Falta tu token NPSSO de PlayStation")
        val authorize = "https://ca.account.sony.com/api/authz/v3/oauth/authorize?" + Http.query(
            mapOf(
                "access_type" to "offline",
                "client_id" to ClientId,
                "redirect_uri" to Redirect,
                "response_type" to "code",
                "scope" to Scope,
            ),
        )
        val response = Http.request(authorize, headers = mapOf("Cookie" to "npsso=$npsso"), followRedirects = false)
        val location = response.header("Location") ?: throw FriendsException("El token NPSSO no es válido o expiró")
        val code = runCatching { URI(location).rawQuery }.getOrNull()?.split('&')
            ?.firstOrNull { it.startsWith("code=") }?.substringAfter("code=")
            ?: throw FriendsException("El token NPSSO no es válido o expiró")
        return tokenFrom(
            Http.postForm(
                TokenUrl,
                mapOf("code" to code, "redirect_uri" to Redirect, "grant_type" to "authorization_code", "token_format" to "jwt"),
                mapOf("Authorization" to BasicAuth),
            ),
        )
    }

    fun fetch(): List<Friend> {
        val token = accessToken()
        val auth = mapOf("Authorization" to "Bearer $token")
        val ids = Http.getJson("$Api/me/friends?limit=1000", auth).optJSONArray("friends")
            ?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
        if (ids.isEmpty()) return emptyList()
        val presences = HashMap<String, JSONObject>()
        ids.chunked(100).forEach { chunk ->
            runCatching {
                val json = Http.getJson("$Api/basicPresences?type=primary&accountIds=${chunk.joinToString(",")}", auth)
                val list = json.optJSONArray("basicPresences")
                if (list != null) {
                    for (i in 0 until list.length()) {
                        val p = list.optJSONObject(i) ?: continue
                        presences[p.optString("accountId")] = p
                    }
                }
            }
        }
        return ids.take(200).map { id ->
            val profile = runCatching { Http.getJson("$Api/$id/profiles", auth) }.getOrNull()
            parse(id, profile, presences[id])
        }
    }

    fun parse(id: String, profile: JSONObject?, presence: JSONObject?): Friend {
        val avatars = profile?.optJSONArray("avatars")
        var avatar: String? = null
        if (avatars != null) {
            for (i in 0 until avatars.length()) {
                val a = avatars.optJSONObject(i) ?: continue
                avatar = a.optString("url").takeIf { it.isNotBlank() } ?: avatar
                if (a.optString("size") == "l" || a.optString("size") == "xl") break
            }
        }
        val platformInfo = presence?.optJSONObject("primaryPlatformInfo")
        val online = platformInfo?.optString("onlineStatus") == "online" || presence?.optString("availability") == "availableToPlay"
        val game = presence?.optJSONArray("gameTitleInfoList")?.optJSONObject(0)?.optString("titleName")?.takeIf { it.isNotBlank() }
        val device = platformInfo?.optString("platform")?.takeIf { it.isNotBlank() }?.let {
            when (it.uppercase()) {
                "PS5" -> "PS5"
                "PS4" -> "PS4"
                "PSPC" -> "PC"
                "MOBILE_APP", "MOBILE" -> "Móvil (PS App)"
                else -> it
            }
        }
        return Friend(
            platform = FriendPlatform.PLAYSTATION,
            id = id,
            name = profile?.optString("onlineId")?.takeIf { it.isNotBlank() } ?: id,
            avatarUrl = avatar,
            status = when {
                !online -> FriendStatus.OFFLINE
                game != null -> FriendStatus.IN_GAME
                else -> FriendStatus.ONLINE
            },
            activity = game,
            device = device,
            lastSeenMs = platformInfo?.optString("lastOnlineDate")?.takeIf { it.isNotBlank() }
                ?.let { runCatching { java.time.Instant.parse(it).toEpochMilli() }.getOrNull() },
        )
    }
}
