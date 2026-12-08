package com.aio.juegos.motor

import java.io.IOException
import org.json.JSONArray
import org.json.JSONObject

/** Debrid services that turn a magnet or a file-host link into fast direct downloads. */
internal enum class DebridService(val id: String, val label: String, val keyUrl: String) {
    REAL_DEBRID("realdebrid", "Real-Debrid", "https://real-debrid.com/apitoken"),
    TORBOX("torbox", "TorBox", "https://torbox.app/settings"),
    ALLDEBRID("alldebrid", "AllDebrid", "https://alldebrid.com/apikeys/"),
    PREMIUMIZE("premiumize", "Premiumize", "https://www.premiumize.me/account"),
    ;

    companion object {
        fun fromId(id: String?) = entries.firstOrNull { it.id == id }
    }
}

/** A key, and whether it's an OAuth token (from the app's own debrid sign-in) or a plain API key. */
internal data class DebridCredential(val service: DebridService, val key: String, val oauthToken: Boolean = false)

/** A file ready to download. */
internal data class DirectFile(val url: String, val fileName: String?, val size: Long? = null)

/** Progress while the service fetches the torrent on its side (0..1, or null when unknown). */
internal fun interface ServiceProgress {
    fun update(progress: Float?, status: String)
}

internal class DebridException(message: String) : IOException(message)

/**
 * The few calls a download needs, per service: add a magnet, wait until the service has it, and
 * get direct links; or unlock a file-host link. Blocking; run on a background thread.
 */
internal object DebridDownloads {
    private const val AGENT = "AIO"
    private const val POLL_MS = 4_000L
    private const val MAX_WAIT_MS = 6L * 60 * 60 * 1000

    // ----------------------------------------------------------------------------------- common

    private fun json(response: HttpResponse, what: String): JSONObject {
        val body = response.body.trim()
        if (response.status == 401 || response.status == 403) throw DebridException("$what: la clave no es válida o tu cuenta no está activa (HTTP ${response.status}).")
        if (!body.startsWith("{")) throw DebridException("$what: respuesta inesperada (HTTP ${response.status}).")
        return JSONObject(body)
    }

    private fun form(fields: List<Pair<String, String>>): ByteArray =
        fields.joinToString("&") { (k, v) -> Http.encode(k) + "=" + Http.encode(v) }.toByteArray()

    private fun sleep(cancelled: () -> Boolean) {
        var waited = 0L
        while (waited < POLL_MS) {
            if (cancelled()) throw InterruptedException()
            Thread.sleep(250)
            waited += 250
        }
    }

    /** Magnet → direct links, waiting while the service downloads it. */
    fun resolveMagnet(credential: DebridCredential, magnet: String, progress: ServiceProgress, cancelled: () -> Boolean): List<DirectFile> =
        when (credential.service) {
            DebridService.REAL_DEBRID -> RealDebrid.magnet(credential.key, magnet, progress, cancelled)
            DebridService.TORBOX -> TorBox.magnet(credential.key, magnet, progress, cancelled)
            DebridService.ALLDEBRID -> AllDebrid.magnet(credential.key, magnet, progress, cancelled)
            DebridService.PREMIUMIZE -> Premiumize.source(credential, magnet, progress, cancelled)
        }

    /** A file-host link → a direct link (TorBox doesn't do this here). */
    fun unlockLink(credential: DebridCredential, link: String): List<DirectFile> = when (credential.service) {
        DebridService.REAL_DEBRID -> listOf(RealDebrid.unrestrict(credential.key, link))
        DebridService.ALLDEBRID -> listOf(AllDebrid.unlock(credential.key, link))
        DebridService.PREMIUMIZE -> Premiumize.direct(credential, link) ?: throw DebridException("Premiumize no pudo abrir ese enlace.")
        DebridService.TORBOX -> throw DebridException("TorBox no desbloquea enlaces de servidores desde AIO; usa otro servicio o el navegador.")
    }

    fun validate(credential: DebridCredential): Boolean = runCatching {
        when (credential.service) {
            DebridService.REAL_DEBRID -> Http.request("https://api.real-debrid.com/rest/1.0/user", headers = bearer(credential.key)).status in 200..299
            DebridService.TORBOX -> Http.request("https://api.torbox.app/v1/api/user/me", headers = bearer(credential.key)).status in 200..299
            DebridService.ALLDEBRID -> json(Http.request("https://api.alldebrid.com/v4/user?agent=$AGENT", headers = bearer(credential.key)), "AllDebrid")
                .optString("status") == "success"
            DebridService.PREMIUMIZE -> json(Http.request(Premiumize.url("/api/account/info", credential), headers = Premiumize.headers(credential)), "Premiumize")
                .optString("status") == "success"
        }
    }.getOrDefault(false)

    private fun bearer(key: String) = mapOf("Authorization" to "Bearer $key", "Accept" to "application/json")

    // ------------------------------------------------------------------------------- Real-Debrid

    private object RealDebrid {
        private const val BASE = "https://api.real-debrid.com/rest/1.0"

        fun magnet(key: String, magnet: String, progress: ServiceProgress, cancelled: () -> Boolean): List<DirectFile> {
            val added = json(Http.request("$BASE/torrents/addMagnet", "POST", bearer(key), form(listOf("magnet" to magnet)), "application/x-www-form-urlencoded"), "Real-Debrid")
            val id = added.optString("id").takeIf { it.isNotBlank() }
                ?: throw DebridException("Real-Debrid no aceptó el magnet: ${added.optString("error", "error desconocido")}")
            val start = System.currentTimeMillis()
            while (true) {
                val info = json(Http.request("$BASE/torrents/info/${Http.encode(id)}", headers = bearer(key)), "Real-Debrid")
                val status = info.optString("status")
                when (status) {
                    "waiting_files_selection" -> {
                        Http.request("$BASE/torrents/selectFiles/${Http.encode(id)}", "POST", bearer(key), form(listOf("files" to "all")), "application/x-www-form-urlencoded")
                        progress.update(null, "Real-Debrid: eligiendo archivos")
                    }
                    "downloaded" -> {
                        val links = info.optJSONArray("links") ?: JSONArray()
                        if (links.length() == 0) throw DebridException("Real-Debrid terminó pero no dio enlaces.")
                        return (0 until links.length()).map { unrestrict(key, links.getString(it)) }
                    }
                    "magnet_error", "error", "virus", "dead" -> throw DebridException("Real-Debrid: el torrent falló ($status).")
                    else -> progress.update(info.optDouble("progress", 0.0).toFloat() / 100f, "Real-Debrid: $status")
                }
                if (System.currentTimeMillis() - start > MAX_WAIT_MS) throw DebridException("Real-Debrid tardó demasiado.")
                sleep(cancelled)
            }
        }

        fun unrestrict(key: String, link: String): DirectFile {
            val o = json(Http.request("$BASE/unrestrict/link", "POST", bearer(key), form(listOf("link" to link)), "application/x-www-form-urlencoded"), "Real-Debrid")
            val download = o.optString("download").takeIf { it.isNotBlank() }
                ?: throw DebridException("Real-Debrid no pudo desbloquear el enlace: ${o.optString("error", "error desconocido")}")
            return DirectFile(download, o.optString("filename").takeIf { it.isNotBlank() }, o.optLong("filesize").takeIf { it > 0 })
        }
    }

    // ----------------------------------------------------------------------------------- TorBox

    private object TorBox {
        private const val BASE = "https://api.torbox.app/v1/api"

        fun magnet(key: String, magnet: String, progress: ServiceProgress, cancelled: () -> Boolean): List<DirectFile> {
            val boundary = "AIO" + System.nanoTime()
            val body = buildString {
                for ((name, value) in listOf("magnet" to magnet, "allow_zip" to "true")) {
                    append("--").append(boundary).append("\r\n")
                    append("Content-Disposition: form-data; name=\"").append(name).append("\"\r\n\r\n")
                    append(value).append("\r\n")
                }
                append("--").append(boundary).append("--\r\n")
            }.toByteArray()
            val created = json(Http.request("$BASE/torrents/createtorrent", "POST", bearer(key), body, "multipart/form-data; boundary=$boundary"), "TorBox")
            val data = created.optJSONObject("data")
            val id = data?.let { if (it.has("torrent_id")) it.optInt("torrent_id") else it.optInt("id") }?.takeIf { it > 0 }
                ?: throw DebridException("TorBox no aceptó el magnet: ${created.optString("detail", created.optString("error", "error desconocido"))}")
            val start = System.currentTimeMillis()
            while (true) {
                val listed = json(Http.request("$BASE/torrents/mylist?id=$id&bypass_cache=true", headers = bearer(key)), "TorBox")
                val item = listed.optJSONObject("data") ?: listed.optJSONArray("data")?.optJSONObject(0)
                if (item != null) {
                    val finished = item.optBoolean("download_finished", false) || item.optBoolean("download_present", false)
                    if (finished) {
                        val link = json(
                            Http.request("$BASE/torrents/requestdl?" + Http.query(mapOf("token" to key, "torrent_id" to id.toString(), "zip_link" to "true", "redirect" to "false")), headers = bearer(key)),
                            "TorBox",
                        ).optString("data").takeIf { it.startsWith("http") } ?: throw DebridException("TorBox no dio el enlace de descarga.")
                        val name = item.optString("name").ifBlank { "torbox-$id" }
                        return listOf(DirectFile(link, "$name.zip", item.optLong("size").takeIf { it > 0 }))
                    }
                    val state = item.optString("download_state").ifBlank { "en cola" }
                    if (state.contains("error", true) || state.contains("failed", true)) throw DebridException("TorBox: el torrent falló ($state).")
                    progress.update(item.optDouble("progress", 0.0).toFloat().coerceIn(0f, 1f), "TorBox: $state")
                }
                if (System.currentTimeMillis() - start > MAX_WAIT_MS) throw DebridException("TorBox tardó demasiado.")
                sleep(cancelled)
            }
        }
    }

    // --------------------------------------------------------------------------------- AllDebrid

    private object AllDebrid {
        private const val BASE = "https://api.alldebrid.com"

        private fun call(key: String, path: String, fields: List<Pair<String, String>>): JSONObject {
            val o = json(Http.request("$BASE$path?agent=$AGENT", "POST", bearer(key), form(fields), "application/x-www-form-urlencoded"), "AllDebrid")
            if (o.optString("status") != "success") {
                val error = o.optJSONObject("error")
                throw DebridException("AllDebrid: ${error?.optString("message") ?: error?.optString("code") ?: "error desconocido"}")
            }
            return o.optJSONObject("data") ?: JSONObject()
        }

        fun magnet(key: String, magnet: String, progress: ServiceProgress, cancelled: () -> Boolean): List<DirectFile> {
            val uploaded = call(key, "/v4/magnet/upload", listOf("magnets[]" to magnet)).optJSONArray("magnets")?.optJSONObject(0)
                ?: throw DebridException("AllDebrid no aceptó el magnet.")
            uploaded.optJSONObject("error")?.let { throw DebridException("AllDebrid: ${it.optString("message")}") }
            val id = uploaded.optLong("id").takeIf { it > 0 } ?: throw DebridException("AllDebrid no dio un identificador.")
            val start = System.currentTimeMillis()
            while (true) {
                val data = call(key, "/v4.1/magnet/status", listOf("id" to id.toString()))
                val magnets = data.opt("magnets")
                val status = (magnets as? JSONArray)?.optJSONObject(0) ?: magnets as? JSONObject
                    ?: throw DebridException("AllDebrid no encontró el magnet.")
                val code = status.optInt("statusCode", -1)
                when {
                    code == 4 -> return files(key, id)
                    code >= 5 -> throw DebridException("AllDebrid: ${status.optString("status", "error")}")
                    else -> {
                        val size = status.optDouble("size", 0.0)
                        val done = status.optDouble("downloaded", 0.0)
                        progress.update(if (size > 0) (done / size).toFloat().coerceIn(0f, 1f) else null, "AllDebrid: ${status.optString("status")}")
                    }
                }
                if (System.currentTimeMillis() - start > MAX_WAIT_MS) throw DebridException("AllDebrid tardó demasiado.")
                sleep(cancelled)
            }
        }

        private fun files(key: String, id: Long): List<DirectFile> {
            val magnet = call(key, "/v4/magnet/files", listOf("id[]" to id.toString())).optJSONArray("magnets")?.optJSONObject(0)
                ?: throw DebridException("AllDebrid no dio la lista de archivos.")
            val links = ArrayList<Pair<String, Long?>>()
            fun walk(nodes: JSONArray?) {
                if (nodes == null) return
                for (i in 0 until nodes.length()) {
                    val node = nodes.optJSONObject(i) ?: continue
                    val link = node.optString("l")
                    if (link.isNotBlank()) {
                        links += link to node.optLong("s").takeIf { it > 0 }
                    } else {
                        walk(node.optJSONArray("e"))
                    }
                }
            }
            walk(magnet.optJSONArray("files"))
            if (links.isEmpty()) throw DebridException("AllDebrid terminó pero no dio enlaces.")
            return links.map { (link, size) -> unlock(key, link).let { if (it.size == null) it.copy(size = size) else it } }
        }

        fun unlock(key: String, link: String): DirectFile {
            val data = call(key, "/v4/link/unlock", listOf("link" to link))
            var direct = data.optString("link")
            val delayed = data.optLong("delayed", 0L)
            var tries = 0
            while (direct.isBlank() && delayed > 0 && tries < 60) {
                tries++
                Thread.sleep(3_000)
                val d = call(key, "/v4/link/delayed", listOf("id" to delayed.toString()))
                direct = d.optString("link")
                if (direct.isBlank() && d.optInt("status") == 3) throw DebridException("AllDebrid no pudo preparar el archivo.")
            }
            if (direct.isBlank()) throw DebridException("AllDebrid no pudo desbloquear el enlace.")
            return DirectFile(direct, data.optString("filename").takeIf { it.isNotBlank() }, data.optLong("filesize").takeIf { it > 0 })
        }
    }

    // -------------------------------------------------------------------------------- Premiumize

    private object Premiumize {
        private const val BASE = "https://www.premiumize.me"

        /** API keys travel as a parameter; the app's sign-in gives an OAuth token for the header. */
        fun url(path: String, credential: DebridCredential): String =
            if (credential.oauthToken) "$BASE$path" else "$BASE$path?apikey=${Http.encode(credential.key)}"

        fun headers(credential: DebridCredential): Map<String, String> =
            if (credential.oauthToken) bearer(credential.key) else mapOf("Accept" to "application/json")

        fun direct(credential: DebridCredential, source: String): List<DirectFile>? {
            val o = json(Http.request(url("/api/transfer/directdl", credential), "POST", headers(credential), form(listOf("src" to source)), "application/x-www-form-urlencoded"), "Premiumize")
            if (o.optString("status") != "success") return null
            val content = o.optJSONArray("content") ?: return null
            val files = (0 until content.length()).mapNotNull { i ->
                val f = content.optJSONObject(i) ?: return@mapNotNull null
                val link = f.optString("link").takeIf { it.startsWith("http") } ?: return@mapNotNull null
                DirectFile(link, f.optString("path").substringAfterLast('/').takeIf { it.isNotBlank() }, f.optLong("size").takeIf { it > 0 })
            }
            return files.takeIf { it.isNotEmpty() }
        }

        fun source(credential: DebridCredential, magnet: String, progress: ServiceProgress, cancelled: () -> Boolean): List<DirectFile> {
            direct(credential, magnet)?.let { return it }
            val created = json(Http.request(url("/api/transfer/create", credential), "POST", headers(credential), form(listOf("src" to magnet)), "application/x-www-form-urlencoded"), "Premiumize")
            if (created.optString("status") != "success") throw DebridException("Premiumize: ${created.optString("message", "no aceptó el magnet")}")
            val id = created.optString("id")
            val start = System.currentTimeMillis()
            while (true) {
                sleep(cancelled)
                val list = json(Http.request(url("/api/transfer/list", credential), headers = headers(credential)), "Premiumize")
                val transfers = list.optJSONArray("transfers") ?: JSONArray()
                val transfer = (0 until transfers.length()).mapNotNull { transfers.optJSONObject(it) }.firstOrNull { it.optString("id") == id }
                val status = transfer?.optString("status").orEmpty()
                when (status) {
                    "finished", "seeding" -> return direct(credential, magnet) ?: throw DebridException("Premiumize terminó pero no dio enlaces.")
                    "error", "timeout", "deleted", "banned" -> throw DebridException("Premiumize: ${transfer?.optString("message") ?: status}")
                    else -> progress.update(transfer?.optDouble("progress", 0.0)?.toFloat()?.coerceIn(0f, 1f), "Premiumize: ${status.ifBlank { "en cola" }}")
                }
                if (System.currentTimeMillis() - start > MAX_WAIT_MS) throw DebridException("Premiumize tardó demasiado.")
            }
        }
    }
}
