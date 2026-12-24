package com.aio.juegos.motor

import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.zip.GZIPInputStream
import org.json.JSONArray
import org.json.JSONObject

internal class HttpException(val status: Int, message: String) : IOException(message)

internal data class HttpResponse(
    val status: Int,
    val body: String,
    val headers: Map<String, List<String>>,
) {
    fun header(name: String): String? =
        headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value?.firstOrNull()
}

/** A plain, blocking HTTP client for the game features. Call it from a background thread. */
internal object Http {
    const val UserAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Safari/537.36 AIO"

    fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8).replace("+", "%20")

    fun query(params: Map<String, String?>): String =
        params.entries.filter { it.value != null }.joinToString("&") { "${encode(it.key)}=${encode(it.value!!)}" }

    fun request(
        url: String,
        method: String = "GET",
        headers: Map<String, String> = emptyMap(),
        body: ByteArray? = null,
        contentType: String? = null,
        followRedirects: Boolean = true,
        timeoutMs: Int = 20_000,
    ): HttpResponse {
        val connection = URI(url).toURL().openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects = followRedirects
            connection.requestMethod = method
            connection.connectTimeout = timeoutMs
            connection.readTimeout = timeoutMs
            connection.setRequestProperty("User-Agent", UserAgent)
            connection.setRequestProperty("Accept-Encoding", "gzip")
            headers.forEach { (k, v) -> connection.setRequestProperty(k, v) }
            if (body != null) {
                connection.doOutput = true
                contentType?.let { connection.setRequestProperty("Content-Type", it) }
                connection.outputStream.use { it.write(body) }
            }
            val status = connection.responseCode
            val stream: InputStream? = if (status >= 400) connection.errorStream else connection.inputStream
            val decoded = when {
                // HEAD no trae cuerpo, aunque el servidor diga que vendría comprimido
                stream == null || method == "HEAD" -> null
                connection.contentEncoding.equals("gzip", ignoreCase = true) -> GZIPInputStream(stream)
                else -> stream
            }
            val text = decoded?.use { it.readBytes().toString(Charsets.UTF_8) }.orEmpty()
            val responseHeaders = connection.headerFields.entries
                .mapNotNull { (key, value) -> key?.let { it to value.orEmpty() } }
                .toMap()
            return HttpResponse(status, text, responseHeaders)
        } finally {
            connection.disconnect()
        }
    }

    fun getText(url: String, headers: Map<String, String> = emptyMap(), timeoutMs: Int = 20_000): String {
        val response = request(url, headers = headers, timeoutMs = timeoutMs)
        if (response.status !in 200..299) throw HttpException(response.status, "HTTP ${response.status} — $url")
        return response.body
    }

    fun getJson(url: String, headers: Map<String, String> = emptyMap()): JSONObject =
        JSONObject(getText(url, headers + ("Accept" to "application/json")))

    fun getJsonArray(url: String, headers: Map<String, String> = emptyMap()): JSONArray =
        JSONArray(getText(url, headers + ("Accept" to "application/json")))

    fun postForm(url: String, form: Map<String, String>, headers: Map<String, String> = emptyMap()): HttpResponse =
        request(
            url,
            method = "POST",
            headers = headers,
            body = query(form).toByteArray(),
            contentType = "application/x-www-form-urlencoded",
        )

    fun postJson(url: String, json: JSONObject, headers: Map<String, String> = emptyMap()): HttpResponse =
        request(
            url,
            method = "POST",
            headers = headers + ("Accept" to "application/json"),
            body = json.toString().toByteArray(),
            contentType = "application/json",
        )

    /**
     * Downloads [url] to [target] (through a temporary file, so a failed download never leaves a
     * half file). [onProgress] gets 0..1, or -1 when the size is unknown.
     */
    fun download(
        url: String,
        target: Path,
        headers: Map<String, String> = emptyMap(),
        onProgress: (Float) -> Unit = {},
        isCancelled: () -> Boolean = { false },
        /** Cuánto se espera a que conteste y entre un pedazo y otro. */
        connectMs: Int = 20_000,
        readMs: Int = 60_000,
    ): Path {
        Files.createDirectories(target.toAbsolutePath().parent)
        val temp = target.resolveSibling(target.fileName.toString() + ".part")
        val connection = URI(url).toURL().openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects = true
            connection.connectTimeout = connectMs
            connection.readTimeout = readMs
            connection.setRequestProperty("User-Agent", UserAgent)
            headers.forEach { (k, v) -> connection.setRequestProperty(k, v) }
            val status = connection.responseCode
            if (status !in 200..299) throw HttpException(status, "HTTP $status — $url")
            val total = connection.contentLengthLong
            connection.inputStream.use { input ->
                Files.newOutputStream(temp).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var done = 0L
                    var lastReport = 0L
                    while (true) {
                        if (isCancelled()) throw IOException("Descarga cancelada")
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        done += read
                        if (done - lastReport > 256 * 1024) {
                            lastReport = done
                            onProgress(if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else -1f)
                        }
                    }
                }
            }
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING)
            onProgress(1f)
            return target
        } catch (error: Throwable) {
            runCatching { Files.deleteIfExists(temp) }
            throw error
        } finally {
            connection.disconnect()
        }
    }
}
