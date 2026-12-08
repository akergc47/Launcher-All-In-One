package com.aio.juegos.motor

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLDecoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse as JdkResponse
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import java.util.Base64
import java.util.Locale
import java.util.zip.GZIPInputStream

/**
 * Reads what the user pastes to add a download source: plain links (one or several), the
 * hydralauncher://install-source?urls=… links of the source pages ("Install" buttons), and share
 * links of GitHub, Gist, Pastebin, Dropbox and Google Drive, turned into their direct-file form.
 */
internal object SourceLinks {
    private val linkPattern = Regex("""(?i)\b(?:https?|hydralauncher)://[^\s"'<>]+""")
    private val bareHost = Regex("""^[a-z0-9-]+(\.[a-z0-9-]+)+(:\d+)?(/\S*)?$""", RegexOption.IGNORE_CASE)

    /** True when the text is a JSON document itself rather than a link. */
    fun isJsonText(text: String): Boolean {
        val trimmed = text.trim().removePrefix("\uFEFF").trimStart()
        return trimmed.startsWith("{") || trimmed.startsWith("[")
    }

    /** Every source link in [text], normalized, without repeats. */
    fun extract(text: String): List<String> {
        val found = LinkedHashSet<String>()
        val cleaned = text.replace("\\/", "/")
        linkPattern.findAll(cleaned).forEach { match ->
            val raw = match.value.trimEnd('.', ',', ';', ')', ']', '}', '>')
            if (raw.startsWith("hydralauncher://", ignoreCase = true)) {
                deepLinkUrls(raw).forEach { found += normalize(it) }
            } else {
                found += normalize(raw)
            }
        }
        if (found.isEmpty()) {
            // "example.com/source.json", without https://.
            cleaned.split(Regex("""\s+"""))
                .map { it.trim().trim('"', '\'', '<', '>', ',') }
                .filter { it.isNotEmpty() && bareHost.matches(it) && it.contains('/') }
                .forEach { found += normalize("https://$it") }
        }
        return found.filter { it.startsWith("https://", true) || it.startsWith("http://", true) }
    }

    /** The source links inside a hydralauncher://install-source?urls=… link. */
    fun deepLinkUrls(link: String): List<String> {
        val query = link.substringAfter('?', "")
        if (query.isEmpty()) return emptyList()
        val result = ArrayList<String>()
        query.split('&').forEach { pair ->
            val key = pair.substringBefore('=').lowercase(Locale.ROOT)
            if (key != "urls" && key != "url") return@forEach
            val value = runCatching { URLDecoder.decode(pair.substringAfter('=', ""), Charsets.UTF_8) }.getOrNull().orEmpty()
            value.split(Regex(""",(?=\s*https?://)|\s+"""))
                .map { it.trim() }
                .filter { it.startsWith("https://", true) || it.startsWith("http://", true) }
                .forEach { result += it }
        }
        return result
    }

    /** Share-page links turned into the direct file. Other links come back unchanged. */
    fun normalize(input: String): String {
        val url = input.trim().trim('"', '\'')
        val uri = runCatching { URI(url.replace(" ", "%20")) }.getOrNull() ?: return url
        val host = uri.host?.lowercase(Locale.ROOT)?.removePrefix("www.") ?: return url
        val path = uri.rawPath.orEmpty()
        val parts = path.split('/').filter { it.isNotEmpty() }
        return when {
            // github.com/user/repo/blob/branch/file.json → raw.githubusercontent.com/user/repo/branch/file.json
            host == "github.com" && parts.size >= 5 && (parts[2] == "blob" || parts[2] == "raw") ->
                "https://raw.githubusercontent.com/${parts[0]}/${parts[1]}/" + parts.drop(3).joinToString("/")
            host == "gist.github.com" && parts.size == 2 ->
                "https://gist.githubusercontent.com/${parts[0]}/${parts[1]}/raw"
            host == "gist.github.com" && parts.size == 1 ->
                "https://gist.githubusercontent.com/anonymous/${parts[0]}/raw"
            host == "pastebin.com" && parts.size == 1 && parts[0].matches(Regex("[A-Za-z0-9]{4,16}")) ->
                "https://pastebin.com/raw/${parts[0]}"
            host.endsWith("dropbox.com") -> {
                val query = uri.rawQuery.orEmpty()
                val params = query.split('&').filter { it.isNotEmpty() && !it.startsWith("dl=") && !it.startsWith("raw=") }
                "https://${uri.rawAuthority}$path?" + (params + "dl=1").joinToString("&")
            }
            host == "drive.google.com" && parts.size >= 3 && parts[0] == "file" && parts[1] == "d" ->
                "https://drive.google.com/uc?export=download&id=${parts[2]}"
            host == "drive.google.com" && parts.firstOrNull() == "open" ->
                uri.rawQuery.orEmpty().split('&').firstOrNull { it.startsWith("id=") }
                    ?.let { "https://drive.google.com/uc?export=download&${it}" } ?: url
            else -> url
        }
    }
}

/** Why a source couldn't be read. */
internal enum class FetchProblem {
    NOT_FOUND,
    PRIVATE,
    BLOCKED,
    WEB_PAGE,
    NOT_JSON,
    TOO_BIG,
    NETWORK,
}

internal class SourceFetchException(
    message: String,
    val problem: FetchProblem,
    val url: String,
    val report: String,
) : IOException(message)

/**
 * Downloads a source file the way that works for the server, trying in turn: the HTTP/2 client,
 * the same with a plain client name, the classic HTTP/1.1 client with redirects between http and
 * https, and on Windows the system's own curl.exe and PowerShell (which also go through the
 * Windows proxy settings). Stops at the first answer that is a JSON file.
 */
internal object SourceFetcher {
    private const val MaxBytes = 300L * 1024 * 1024
    private const val TotalBudgetMs = 4L * 60 * 1000
    const val BrowserAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    private const val PlainAgent = "AIO/1.0 (download-sources)"
    private const val Accept = "application/json, text/plain, */*"
    private const val AcceptLanguage = "es-MX,es;q=0.9,en;q=0.8"

    data class Fetched(val text: String, val finalUrl: String, val via: String, val report: String)

    private class Raw(
        val status: Int,
        val bytes: ByteArray,
        val contentType: String?,
        val finalUrl: String,
        val headers: Map<String, String>,
    )

    private class Strategy(val label: String, val run: (url: String, timeoutMs: Long) -> Raw)

    private fun strategies(windows: Boolean): List<Strategy> = buildList {
        add(Strategy("Conexión HTTP/2") { url, t -> jdkClient(url, BrowserAgent, t) })
        add(Strategy("Conexión HTTP/2 (cliente simple)") { url, t -> jdkClient(url, PlainAgent, t) })
        add(Strategy("Conexión HTTP/1.1") { url, t -> classic(url, BrowserAgent, t) })
        if (windows) {
            add(Strategy("curl de Windows") { url, t -> curl(url, t) })
            add(Strategy("PowerShell de Windows") { url, t -> powershell(url, t) })
        }
    }

    /** Downloads [url]; [onStep] tells which attempt is running ("2 de 5 · …"). */
    fun fetch(url: String, windows: Boolean = WinEnv.isWindows, onStep: (String) -> Unit = {}): Fetched {
        val list = strategies(windows)
        val started = System.currentTimeMillis()
        val lines = ArrayList<String>()
        lines += "Fuente: $url"
        var sawBlocked = false
        var sawWebPage = false
        var sawNotJson = false
        var sawTooBig = false
        var firstNetworkError: String? = null
        var sample: String? = null
        for ((index, strategy) in list.withIndex()) {
            val left = TotalBudgetMs - (System.currentTimeMillis() - started)
            if (left < 5_000) {
                lines += "${index + 1}. ${strategy.label}: sin tiempo, no se intentó"
                continue
            }
            onStep("Intento ${index + 1} de ${list.size} · ${strategy.label}")
            val raw = try {
                strategy.run(url, minOf(90_000L, left))
            } catch (error: TooBigException) {
                sawTooBig = true
                lines += "${index + 1}. ${strategy.label}: el archivo pasa de ${MaxBytes / (1024 * 1024)} MB"
                break
            } catch (error: Throwable) {
                val text = describe(error)
                if (firstNetworkError == null) firstNetworkError = text
                lines += "${index + 1}. ${strategy.label}: sin respuesta — $text"
                continue
            }
            val text = decode(raw.bytes)
            val kind = when {
                raw.status in 200..299 && SourceLinks.isJsonText(text) -> "JSON"
                isBlockPage(raw, text) -> "bloqueado"
                looksLikeHtml(text) -> "página web"
                else -> "no es JSON"
            }
            lines += "${index + 1}. ${strategy.label}: HTTP ${raw.status} · ${raw.contentType ?: "sin tipo"} · ${formatBytes(raw.bytes.size.toLong())} · $kind" +
                if (raw.finalUrl != url) " · terminó en ${raw.finalUrl}" else ""
            if (kind == "JSON") {
                return Fetched(text.removePrefix("\uFEFF"), raw.finalUrl, strategy.label, lines.joinToString("\n"))
            }
            if (sample == null && text.isNotBlank()) sample = text.take(300).replace(Regex("""\s+"""), " ")
            when {
                raw.status == 404 || raw.status == 410 -> throw failure(FetchProblem.NOT_FOUND, url, lines, sample)
                raw.status == 401 -> throw failure(FetchProblem.PRIVATE, url, lines, sample)
                kind == "bloqueado" -> sawBlocked = true
                kind == "página web" -> if (raw.status in 200..299) sawWebPage = true else sawBlocked = sawBlocked || raw.status in setOf(403, 429, 503)
                raw.status in 200..299 -> sawNotJson = true
                raw.status in setOf(403, 429, 503) -> sawBlocked = true
            }
        }
        val problem = when {
            sawTooBig -> FetchProblem.TOO_BIG
            sawBlocked -> FetchProblem.BLOCKED
            sawWebPage -> FetchProblem.WEB_PAGE
            sawNotJson -> FetchProblem.NOT_JSON
            else -> FetchProblem.NETWORK
        }
        throw failure(problem, url, lines, sample, firstNetworkError)
    }

    private fun failure(problem: FetchProblem, url: String, lines: List<String>, sample: String?, network: String? = null): SourceFetchException {
        val report = buildString {
            append(lines.joinToString("\n"))
            sample?.let { append("\nInicio de la respuesta: ").append(it) }
        }
        return SourceFetchException(message(problem, network), problem, url, report)
    }

    fun message(problem: FetchProblem, network: String? = null): String = when (problem) {
        FetchProblem.NOT_FOUND -> "El servidor dice que ese archivo no existe (error 404). Revisa que el enlace esté completo."
        FetchProblem.PRIVATE -> "El archivo es privado: el servidor pidió iniciar sesión."
        FetchProblem.BLOCKED -> "El sitio bloqueó la descarga automática (protección anti-bots, como Cloudflare). " +
            "Ábrelo en tu navegador, guárdalo con Ctrl + S y agrégalo con «Desde archivo», o copia todo el texto y usa «Pegar»."
        FetchProblem.WEB_PAGE -> "Ese enlace abre una página web, no el archivo JSON. Copia el enlace directo al .json " +
            "(en GitHub, el botón «Raw») o guarda el archivo desde el navegador y usa «Desde archivo»."
        FetchProblem.NOT_JSON -> "Se descargó un archivo, pero no es un JSON de fuente."
        FetchProblem.TOO_BIG -> "El archivo es demasiado grande para ser una fuente."
        FetchProblem.NETWORK -> "No se pudo conectar" + (network?.let { ": $it" } ?: "") +
            ". Revisa tu conexión, la VPN, el antivirus o el firewall."
    }

    private fun describe(error: Throwable): String = when (error) {
        is java.net.UnknownHostException -> "no se encontró el servidor (${error.message})"
        is java.net.http.HttpTimeoutException, is java.net.SocketTimeoutException -> "tardó demasiado"
        is javax.net.ssl.SSLException -> "error de conexión segura (${error.message})"
        is java.net.ConnectException -> "conexión rechazada"
        else -> error.message?.takeIf { it.isNotBlank() } ?: error.javaClass.simpleName
    }

    // ------------------------------------------------------------------------------ helpers

    private class TooBigException : IOException("too big")

    private fun readLimited(input: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > MaxBytes) throw TooBigException()
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    /** Text of a downloaded file: un-gzips it if needed and honours a UTF-8/UTF-16 byte order mark. */
    fun decode(bytes: ByteArray): String {
        var data = bytes
        if (data.size > 2 && data[0] == 0x1f.toByte() && data[1] == 0x8b.toByte()) {
            data = runCatching { GZIPInputStream(data.inputStream()).use { readLimited(it) } }.getOrDefault(data)
        }
        return when {
            data.size >= 3 && data[0] == 0xEF.toByte() && data[1] == 0xBB.toByte() && data[2] == 0xBF.toByte() ->
                String(data, 3, data.size - 3, Charsets.UTF_8)
            data.size >= 2 && data[0] == 0xFF.toByte() && data[1] == 0xFE.toByte() ->
                String(data, 2, data.size - 2, Charsets.UTF_16LE)
            data.size >= 2 && data[0] == 0xFE.toByte() && data[1] == 0xFF.toByte() ->
                String(data, 2, data.size - 2, Charsets.UTF_16BE)
            else -> String(data, Charsets.UTF_8)
        }
    }

    fun looksLikeHtml(text: String): Boolean {
        val head = text.trimStart().take(2048).lowercase(Locale.ROOT)
        return head.startsWith("<") || head.contains("<html") || head.contains("<!doctype")
    }

    private fun isBlockPage(raw: Raw, text: String): Boolean {
        if (raw.headers.keys.any { it.equals("cf-mitigated", ignoreCase = true) }) return true
        val head = text.take(20_000)
        val markers = listOf("challenge-platform", "cf-chl", "cf_chl_opt", "Just a moment...", "Attention Required! | Cloudflare", "DDoS-Guard", "captcha")
        if (markers.any { head.contains(it, ignoreCase = true) }) return true
        val server = raw.headers.entries.firstOrNull { it.key.equals("server", ignoreCase = true) }?.value.orEmpty()
        return raw.status in setOf(403, 503) && server.contains("cloudflare", ignoreCase = true)
    }

    fun formatBytes(bytes: Long): String = when {
        bytes >= 1024L * 1024 -> String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024))
        bytes >= 1024 -> String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0)
        else -> "$bytes B"
    }

    /** A link with characters java.net.URI refuses (spaces, |, [ …) escaped. */
    fun toUri(url: String): URI = runCatching { URI(url) }.getOrElse {
        val allowed = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~:/?#[]@!$&'()*+,;=%"
        val escaped = buildString {
            url.toByteArray(Charsets.UTF_8).forEach { b ->
                val c = (b.toInt() and 0xFF).toChar()
                if (b >= 0 && c in allowed && c != '[' && c != ']') append(c) else append('%').append(String.format(Locale.ROOT, "%02X", b.toInt() and 0xFF))
            }
        }
        URI(escaped)
    }

    // ------------------------------------------------------------------------------ attempts

    /** One client for every source (it keeps its connections and its worker thread). */
    private val client: HttpClient by lazy {
        HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.ALWAYS)
            .connectTimeout(Duration.ofSeconds(20))
            .build()
    }

    private fun jdkClient(url: String, agent: String, timeoutMs: Long): Raw {
        val request = HttpRequest.newBuilder(toUri(url))
            .timeout(Duration.ofMillis(timeoutMs))
            .header("User-Agent", agent)
            .header("Accept", Accept)
            .header("Accept-Language", AcceptLanguage)
            .header("Accept-Encoding", "gzip")
            .GET()
            .build()
        val response = client.send(request, JdkResponse.BodyHandlers.ofInputStream())
        val bytes = response.body().use { readLimited(it) }
        val headers = response.headers().map().mapValues { it.value.firstOrNull().orEmpty() }
        return Raw(
            response.statusCode(),
            bytes,
            headers.entries.firstOrNull { it.key.equals("content-type", true) }?.value,
            response.uri().toString(),
            headers,
        )
    }

    private fun classic(url: String, agent: String, timeoutMs: Long): Raw {
        var current = toUri(url)
        repeat(10) {
            val connection = current.toURL().openConnection() as HttpURLConnection
            try {
                connection.instanceFollowRedirects = false
                connection.connectTimeout = minOf(timeoutMs, 20_000L).toInt()
                connection.readTimeout = timeoutMs.toInt()
                connection.setRequestProperty("User-Agent", agent)
                connection.setRequestProperty("Accept", Accept)
                connection.setRequestProperty("Accept-Language", AcceptLanguage)
                connection.setRequestProperty("Accept-Encoding", "gzip")
                val status = connection.responseCode
                val location = connection.getHeaderField("Location")
                if (status in 300..399 && !location.isNullOrBlank()) {
                    current = current.resolve(toUri(location))
                    return@repeat
                }
                val stream = if (status >= 400) connection.errorStream else connection.inputStream
                val bytes = stream?.use { readLimited(it) } ?: ByteArray(0)
                val headers = connection.headerFields.entries
                    .mapNotNull { (key, value) -> key?.let { it to value.firstOrNull().orEmpty() } }
                    .toMap()
                return Raw(status, bytes, connection.contentType, current.toString(), headers)
            } finally {
                connection.disconnect()
            }
        }
        throw IOException("demasiadas redirecciones")
    }

    private fun systemExe(vararg parts: String): Path? {
        val root = System.getenv("SystemRoot") ?: System.getenv("windir") ?: "C:\\Windows"
        var path = Path.of(root)
        parts.forEach { path = path.resolve(it) }
        return path.takeIf { Files.isRegularFile(it) }
    }

    private val statusLine = Regex("""NUVIO_STATUS (\d+)\s*(\S*)""")

    private fun curl(url: String, timeoutMs: Long): Raw {
        val exe = systemExe("System32", "curl.exe") ?: throw IOException("curl.exe no está en este Windows")
        val temp = Files.createTempFile("aio-source-", ".download")
        try {
            val seconds = (timeoutMs / 1000).coerceAtLeast(10)
            val result = ProcessRunner.run(
                listOf(
                    exe.toString(), "-L", "-sS", "--max-redirs", "10", "--max-time", seconds.toString(),
                    "-A", BrowserAgent, "-H", "Accept: $Accept", "-H", "Accept-Language: $AcceptLanguage",
                    "-o", temp.toString(), "-w", "\\nNUVIO_STATUS %{http_code} %{content_type}", url,
                ),
                timeoutSeconds = seconds + 10,
                charset = Charsets.UTF_8,
            )
            val match = statusLine.find(result.output)
            val status = match?.groupValues?.get(1)?.toIntOrNull() ?: 0
            if (status == 0) throw IOException(result.output.substringBefore("NUVIO_STATUS").trim().ifBlank { "curl no respondió" }.take(200))
            val bytes = if (Files.size(temp) > MaxBytes) throw TooBigException() else Files.readAllBytes(temp)
            return Raw(status, bytes, match?.groupValues?.get(2)?.ifBlank { null }, url, emptyMap())
        } finally {
            runCatching { Files.deleteIfExists(temp) }
        }
    }

    private fun psQuote(value: String): String = "'" + value.replace("'", "''") + "'"

    private fun powershell(url: String, timeoutMs: Long): Raw {
        val exe = systemExe("System32", "WindowsPowerShell", "v1.0", "powershell.exe") ?: throw IOException("PowerShell no está disponible")
        val temp = Files.createTempFile("aio-source-", ".download")
        try {
            val seconds = (timeoutMs / 1000).coerceAtLeast(10)
            val script = """
                ${'$'}ProgressPreference = 'SilentlyContinue'
                try { [Net.ServicePointManager]::SecurityProtocol = [Net.ServicePointManager]::SecurityProtocol -bor 3072 } catch {}
                try {
                  ${'$'}r = Invoke-WebRequest -Uri ${psQuote(url)} -UseBasicParsing -OutFile ${psQuote(temp.toString())} -PassThru -TimeoutSec $seconds -UserAgent ${psQuote(BrowserAgent)} -Headers @{ 'Accept' = ${psQuote(Accept)} }
                  Write-Output ('NUVIO_STATUS ' + [int]${'$'}r.StatusCode + ' ' + (${'$'}r.Headers['Content-Type'] -join ''))
                } catch {
                  ${'$'}code = 0
                  try { ${'$'}code = [int]${'$'}_.Exception.Response.StatusCode } catch {}
                  Write-Output ('NUVIO_STATUS ' + ${'$'}code + ' - ' + ${'$'}_.Exception.Message)
                }
            """.trimIndent()
            val encoded = Base64.getEncoder().encodeToString(script.toByteArray(Charsets.UTF_16LE))
            val result = ProcessRunner.run(
                listOf(exe.toString(), "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-EncodedCommand", encoded),
                timeoutSeconds = seconds + 20,
                charset = Charsets.UTF_8,
            )
            val match = statusLine.find(result.output)
            val status = match?.groupValues?.get(1)?.toIntOrNull() ?: 0
            if (status == 0) throw IOException(result.output.substringAfter(" - ", result.output).trim().ifBlank { "PowerShell no respondió" }.take(200))
            val bytes = when {
                !Files.exists(temp) -> ByteArray(0)
                Files.size(temp) > MaxBytes -> throw TooBigException()
                else -> Files.readAllBytes(temp)
            }
            return Raw(status, bytes, match?.groupValues?.get(2)?.takeIf { it.isNotBlank() && it != "-" }, url, emptyMap())
        } finally {
            runCatching { Files.deleteIfExists(temp) }
        }
    }
}
