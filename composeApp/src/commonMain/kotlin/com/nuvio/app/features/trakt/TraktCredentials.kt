package com.nuvio.app.features.trakt

import com.nuvio.app.isDesktop
import kotlin.concurrent.Volatile

/**
 * AIO: the Trakt application used to talk to the API. The build may ship one (TRAKT_CLIENT_ID and TRAKT_CLIENT_SECRET);
 * otherwise the user registers their own and types it in Settings.
 */
object TraktCredentials {
    @Volatile
    private var own: Pair<String, String>? = null

    val clientId: String get() = own?.first ?: TraktConfig.CLIENT_ID
    val clientSecret: String get() = own?.second ?: TraktConfig.CLIENT_SECRET

    val configured: Boolean get() = clientId.isNotBlank() && clientSecret.isNotBlank()

    /** Trakt refuses to renew a session when this is not the one the application was registered with. */
    val redirectUri: String get() = if (isDesktop) DEVICE_REDIRECT_URI else TraktConfig.REDIRECT_URI

    /** The user's own application; blank values go back to the one in the build. */
    internal fun setOwn(id: String, secret: String) {
        own = if (id.isBlank() || secret.isBlank()) null else id.trim() to secret.trim()
    }

    /** Tests point it to a local server. */
    @Volatile
    internal var apiBaseUrl: String = "https://api.trakt.tv"

    const val DEVICE_REDIRECT_URI = "urn:ietf:wg:oauth:2.0:oob"
}

/** AIO: why Trakt is not working, so the app can say it in plain words. */
enum class TraktFailure {
    OFFLINE,
    BAD_CREDENTIALS,
    RATE_LIMITED,
    SERVICE_DOWN,
    CODE_EXPIRED,
    CODE_REJECTED,
    DENIED,
    SESSION_EXPIRED,
    UNEXPECTED,
    ;

    companion object {
        fun ofStatus(status: Int): TraktFailure = when (status) {
            401, 403 -> BAD_CREDENTIALS
            429 -> RATE_LIMITED
            in 500..599 -> SERVICE_DOWN
            else -> UNEXPECTED
        }
    }
}
