package com.aio.juegos.motor

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLDecoder
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardCopyOption
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream
import org.json.JSONArray
import org.json.JSONObject

internal enum class DownloadState(val label: String) {
    QUEUED("En cola"),
    RESOLVING("Preparando"),
    IN_SERVICE("En el servicio"),
    DOWNLOADING("Descargando"),
    PAUSED("En pausa"),
    SCANNING("Analizando con Defender"),
    EXTRACTING("Extrayendo"),
    DONE("Completada"),
    HANDED_OFF("Enviada"),
    FAILED("Error"),
    CANCELED("Cancelada"),
    ;

    val active: Boolean get() = this in setOf(RESOLVING, IN_SERVICE, DOWNLOADING, SCANNING, EXTRACTING)
    val finished: Boolean get() = this in setOf(DONE, HANDED_OFF, FAILED, CANCELED)

    companion object {
        fun fromName(name: String?) = entries.firstOrNull { it.name == name } ?: QUEUED
    }
}

/** How a link is fetched. */
internal enum class DownloadRoute(val label: String) {
    DIRECT("Descarga directa con AIO"),
    DEBRID("Con un servicio debrid"),
    TORRENT_APP("En tu app de torrents"),
    BROWSER("En el navegador"),
    ;

    companion object {
        fun fromName(name: String?) = entries.firstOrNull { it.name == name } ?: DIRECT
    }
}

internal data class DownloadJob(
    val id: String,
    val title: String,
    val gameId: String?,
    val sourceId: String?,
    val uri: String,
    val route: DownloadRoute,
    val service: DebridService?,
    val folder: String,
    val state: DownloadState = DownloadState.QUEUED,
    val progress: Float = 0f,
    val serviceProgress: Float? = null,
    val bytesDone: Long = 0L,
    val bytesTotal: Long? = null,
    val speedBps: Long = 0L,
    val etaSeconds: Long? = null,
    val message: String? = null,
    /** Names of the files downloaded into [folder]. */
    val files: List<String> = emptyList(),
    /** An installer found after extracting (setup.exe), to offer running it. */
    val installer: String? = null,
    val createdMs: Long = System.currentTimeMillis(),
    val finishedMs: Long? = null,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("title", title).put("gameId", gameId ?: JSONObject.NULL).put("sourceId", sourceId ?: JSONObject.NULL)
        .put("uri", uri).put("route", route.name).put("service", service?.id ?: JSONObject.NULL).put("folder", folder)
        .put("state", state.name).put("progress", progress.toDouble()).put("bytesDone", bytesDone)
        .put("bytesTotal", bytesTotal ?: JSONObject.NULL).put("message", message ?: JSONObject.NULL)
        .put("files", JSONArray(files)).put("installer", installer ?: JSONObject.NULL)
        .put("createdMs", createdMs).put("finishedMs", finishedMs ?: JSONObject.NULL)

    companion object {
        fun newId(): String = "dl-" + UUID.randomUUID().toString().take(12)

        fun fromJson(o: JSONObject): DownloadJob? = runCatching {
            fun str(key: String) = if (o.isNull(key)) null else o.optString(key).takeIf { it.isNotBlank() }
            val state = DownloadState.fromName(o.optString("state"))
            DownloadJob(
                id = o.getString("id"),
                title = o.optString("title"),
                gameId = str("gameId"),
                sourceId = str("sourceId"),
                uri = o.getString("uri"),
                route = DownloadRoute.fromName(o.optString("route")),
                service = DebridService.fromId(str("service")),
                folder = o.getString("folder"),
                // A download cut by closing the app continues from where it stopped, when resumed.
                state = if (state.active) DownloadState.PAUSED else state,
                progress = o.optDouble("progress", 0.0).toFloat(),
                bytesDone = o.optLong("bytesDone", 0L),
                bytesTotal = if (o.isNull("bytesTotal")) null else o.optLong("bytesTotal"),
                message = str("message"),
                files = o.optJSONArray("files")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty(),
                installer = str("installer"),
                createdMs = o.optLong("createdMs", System.currentTimeMillis()),
                finishedMs = if (o.isNull("finishedMs") || !o.has("finishedMs")) null else o.optLong("finishedMs"),
            )
        }.getOrNull()
    }
}

/** The options a job reads when it runs. */
internal data class DownloadOptions(
    val autoExtract: Boolean = true,
    val deleteArchives: Boolean = false,
    val defenderScan: Boolean = true,
    val speedLimitBytes: Long = 0L,
    val sevenZip: Path? = null,
)

/**
 * Runs downloads on background threads: asks the debrid service when needed, fetches the files
 * (resuming .part files), and then scans, extracts and cleans up. Each change is reported to
 * [onUpdate]; scheduling (how many at once) is up to the caller.
 */
internal class DownloadEngine(
    private val options: () -> DownloadOptions,
    private val credential: (DebridService) -> DebridCredential?,
    private val onUpdate: (DownloadJob) -> Unit,
) {
    private enum class Stop { PAUSE, CANCEL }

    private class Stopped(val how: Stop) : Exception()

    private val executor: ExecutorService = Executors.newCachedThreadPool { r -> Thread(r, "aio-download").apply { isDaemon = true } }
    private val stops = ConcurrentHashMap<String, Stop>()
    private val running = ConcurrentHashMap.newKeySet<String>()

    fun isRunning(id: String) = id in running

    fun start(job: DownloadJob) {
        if (!running.add(job.id)) return
        stops.remove(job.id)
        executor.execute {
            try {
                run(job)
            } finally {
                running.remove(job.id)
                stops.remove(job.id)
            }
        }
    }

    /** Extracts again what is still packed in a finished download (7-Zip was missing, or the user added files). */
    fun extractAgain(job: DownloadJob) {
        if (!running.add(job.id)) return
        executor.execute {
            try {
                val folder = Paths.get(job.folder)
                val first = ArchiveTools.pending(folder).map { folder.relativize(it).toString() }
                val again = ArchiveTools.expandVolumes(folder, first)
                postProcess(folder, again, job.copy(message = null, installer = null), scan = false) { onUpdate(it) }
            } catch (e: Exception) {
                onUpdate(job.copy(state = DownloadState.DONE, message = "No se pudo extraer: ${e.message}"))
            } finally {
                running.remove(job.id)
            }
        }
    }

    fun pause(id: String) {
        stops[id] = Stop.PAUSE
    }

    fun cancel(id: String) {
        stops[id] = Stop.CANCEL
    }

    fun shutdown() {
        running.forEach { stops[it] = Stop.PAUSE }
        executor.shutdown()
        runCatching { executor.awaitTermination(3, TimeUnit.SECONDS) }
    }

    private fun check(id: String) {
        stops[id]?.let { throw Stopped(it) }
    }

    private fun run(start: DownloadJob) {
        var job = start
        fun emit(next: DownloadJob) {
            job = next
            onUpdate(next)
        }
        val folder = Paths.get(job.folder)
        try {
            Files.createDirectories(folder)
            val kind = DownloadSourceParser.kindOf(job.uri)
            val links: List<DirectFile> = when (job.route) {
                DownloadRoute.TORRENT_APP -> {
                    emit(job.copy(state = DownloadState.RESOLVING, message = "Abriendo tu app de torrents…"))
                    val target = if (kind == UriKind.TORRENT_FILE) fetchSmall(job.uri, folder.resolve(safeName(nameFromUrl(job.uri) ?: "descarga.torrent"))).toString() else job.uri
                    val ok = ProcessRunner.openUri(target)
                    if (!ok) throw IOException("No hay una app de torrents asociada a los enlaces magnet. Instala una (qBittorrent, por ejemplo) o usa un servicio debrid.")
                    emit(job.copy(state = DownloadState.HANDED_OFF, progress = 1f, message = "Se abrió en tu app de torrents. Elige ahí la carpeta y sigue el progreso.", finishedMs = System.currentTimeMillis()))
                    return
                }
                DownloadRoute.BROWSER -> {
                    if (!ProcessRunner.openUri(job.uri)) throw IOException("No se pudo abrir el navegador.")
                    emit(job.copy(state = DownloadState.HANDED_OFF, progress = 1f, message = "Se abrió en el navegador.", finishedMs = System.currentTimeMillis()))
                    return
                }
                DownloadRoute.DEBRID -> {
                    val service = job.service ?: throw IOException("Elige un servicio debrid.")
                    val cred = credential(service) ?: throw IOException("Falta la clave de ${service.label} (Descargas → Servicios).")
                    emit(job.copy(state = DownloadState.RESOLVING, message = "Enviando a ${service.label}…"))
                    when (kind) {
                        UriKind.MAGNET -> resolveMagnet(cred, job.uri, job) { emit(it) }
                        UriKind.TORRENT_FILE -> {
                            val torrent = fetchSmall(job.uri, Files.createTempFile("aio", ".torrent"))
                            val magnet = TorrentFiles.magnet(TorrentFiles.read(Files.readAllBytes(torrent)))
                            runCatching { Files.deleteIfExists(torrent) }
                            resolveMagnet(cred, magnet, job) { emit(it) }
                        }
                        else -> DebridDownloads.unlockLink(cred, job.uri)
                    }
                }
                DownloadRoute.DIRECT -> listOf(DirectFile(job.uri, null))
            }
            check(job.id)
            emit(job.copy(state = DownloadState.DOWNLOADING, serviceProgress = null, message = null))
            val names = ArrayList(job.files)
            var doneBefore = 0L
            val total = links.mapNotNull { it.size }.takeIf { it.size == links.size }?.sum()
            links.forEachIndexed { index, link ->
                check(job.id)
                val name = names.getOrNull(index)
                val onName: (String) -> Unit = { chosen ->
                    // Remembered at once, so a pause resumes the same .part file.
                    if (index < names.size) names[index] = chosen else names += chosen
                    emit(job.copy(files = names.toList()))
                }
                val result = fetch(link, folder, name, job.id, onName) { fileDone, fileTotal, speed ->
                    val allDone = doneBefore + fileDone
                    val allTotal = total ?: if (links.size == 1) fileTotal else null
                    val progress = when {
                        allTotal != null && allTotal > 0 -> (allDone.toFloat() / allTotal).coerceIn(0f, 1f)
                        fileTotal != null && fileTotal > 0 -> ((index + fileDone.toFloat() / fileTotal) / links.size).coerceIn(0f, 1f)
                        else -> index.toFloat() / links.size
                    }
                    val eta = if (speed > 0 && allTotal != null) (allTotal - allDone).coerceAtLeast(0) / speed else null
                    emit(job.copy(progress = progress, bytesDone = allDone, bytesTotal = allTotal, speedBps = speed, etaSeconds = eta))
                }
                if (index < names.size) names[index] = result.fileName.toString() else names += result.fileName.toString()
                doneBefore += runCatching { Files.size(result) }.getOrDefault(0L)
                emit(job.copy(files = names.toList()))
            }
            emit(job.copy(progress = 1f, speedBps = 0, etaSeconds = 0, files = names.toList()))
            postProcess(folder, names, job) { emit(it) }
        } catch (stopped: Stopped) {
            if (stopped.how == Stop.CANCEL) {
                job.files.forEach { runCatching { Files.deleteIfExists(folder.resolve("$it.part")) } }
                runCatching { Files.list(folder).use { s -> s.filter { it.fileName.toString().endsWith(".part") }.forEach { Files.deleteIfExists(it) } } }
                emit(job.copy(state = DownloadState.CANCELED, speedBps = 0, message = null, finishedMs = System.currentTimeMillis()))
            } else {
                emit(job.copy(state = DownloadState.PAUSED, speedBps = 0, message = null))
            }
        } catch (_: InterruptedException) {
            emit(job.copy(state = DownloadState.PAUSED, speedBps = 0))
        } catch (error: Throwable) {
            emit(job.copy(state = DownloadState.FAILED, speedBps = 0, message = error.message ?: error.javaClass.simpleName, finishedMs = System.currentTimeMillis()))
        }
    }

    private fun resolveMagnet(cred: DebridCredential, magnet: String, job: DownloadJob, emit: (DownloadJob) -> Unit): List<DirectFile> {
        var current = job
        return try {
            DebridDownloads.resolveMagnet(
                cred,
                magnet,
                { progress, status ->
                    current = current.copy(state = DownloadState.IN_SERVICE, serviceProgress = progress, message = status)
                    emit(current)
                },
                cancelled = { stops.containsKey(job.id) },
            )
        } catch (_: InterruptedException) {
            throw Stopped(stops[job.id] ?: Stop.PAUSE)
        }
    }

    // ------------------------------------------------------------------------------- fetching

    private fun open(url: String, from: Long): HttpURLConnection {
        var current = url
        repeat(8) {
            val c = URI(current).toURL().openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false
            c.connectTimeout = 30_000
            c.readTimeout = 60_000
            c.setRequestProperty("User-Agent", Http.UserAgent)
            if (from > 0) c.setRequestProperty("Range", "bytes=$from-")
            val code = c.responseCode
            if (code in 300..399) {
                val location = c.getHeaderField("Location") ?: return c
                current = URI(current).resolve(location).toString()
                c.disconnect()
            } else {
                return c
            }
        }
        throw IOException("Demasiadas redirecciones.")
    }

    /** Downloads one file into [folder], resuming "<name>.part" when there is one. */
    private fun fetch(link: DirectFile, folder: Path, knownName: String?, jobId: String, onName: (String) -> Unit, progress: (Long, Long?, Long) -> Unit): Path {
        var attempt = 0
        var name = knownName
        while (true) {
            try {
                return fetchOnce(link, folder, name, jobId, { chosen -> name = chosen; onName(chosen) }, progress)
            } catch (stopped: Stopped) {
                throw stopped
            } catch (error: IOException) {
                attempt++
                if (attempt >= 4 || error is NotAFileException) throw error
                Thread.sleep(2_000L * attempt)
            }
        }
    }

    private class NotAFileException(message: String) : IOException(message)

    private fun fetchOnce(
        link: DirectFile,
        folder: Path,
        knownName: String?,
        jobId: String,
        onName: (String) -> Unit,
        progress: (Long, Long?, Long) -> Unit,
    ): Path {
        val guess = safeName(knownName ?: link.fileName ?: nameFromUrl(link.url) ?: "descarga")
        val finalGuess = folder.resolve(guess)
        if (knownName != null && Files.isRegularFile(finalGuess) && !Files.exists(folder.resolve("$guess.part"))) return finalGuess
        var part = folder.resolve("$guess.part")
        val from = if (Files.isRegularFile(part)) Files.size(part) else 0L
        val connection = open(link.url, from)
        try {
            val code = connection.responseCode
            if (code == 416 && from > 0) {
                Files.move(part, finalGuess, StandardCopyOption.REPLACE_EXISTING)
                return finalGuess
            }
            if (code !in 200..299) throw IOException("El servidor respondió HTTP $code.")
            val type = connection.contentType.orEmpty().lowercase(Locale.ROOT)
            if (type.startsWith("text/html")) throw NotAFileException("El enlace abre una página web, no un archivo. Ábrelo en el navegador o usa un servicio debrid.")
            var name = guess
            if (knownName == null && link.fileName == null) {
                dispositionName(connection.getHeaderField("Content-Disposition"))?.let { name = safeName(it) }
            }
            if (name != guess && from > 0) {
                // The bytes asked for belong to another file name: start this one cleanly.
                connection.disconnect()
                return fetchOnce(link, folder, name, jobId, onName, progress)
            }
            onName(name)
            val target = folder.resolve(name)
            if (name != guess) part = folder.resolve("$name.part")
            val append = code == 206 && from > 0
            val length = connection.contentLengthLong.takeIf { it > 0 }
            val total = length?.let { if (append) it + from else it } ?: link.size
            var done = if (append) from else 0L
            val limit = options().speedLimitBytes
            connection.inputStream.use { input: InputStream ->
                FileOutputStream(part.toFile(), append).use { out ->
                    val buffer = ByteArray(256 * 1024)
                    var windowStart = System.nanoTime()
                    var windowBytes = 0L
                    var lastReport = 0L
                    var speed = 0L
                    while (true) {
                        check(jobId)
                        val read = input.read(buffer)
                        if (read < 0) break
                        out.write(buffer, 0, read)
                        done += read
                        windowBytes += read
                        val elapsed = System.nanoTime() - windowStart
                        if (limit > 0) {
                            val expectedNs = windowBytes * 1_000_000_000L / limit
                            if (expectedNs > elapsed) Thread.sleep((expectedNs - elapsed) / 1_000_000L)
                        }
                        if (elapsed >= 1_000_000_000L) {
                            speed = windowBytes * 1_000_000_000L / elapsed
                            windowStart = System.nanoTime()
                            windowBytes = 0
                        }
                        val now = System.currentTimeMillis()
                        if (now - lastReport >= 500) {
                            lastReport = now
                            progress(done, total, speed)
                        }
                    }
                }
            }
            if (total != null && done < total) throw IOException("La descarga se cortó (${done} de $total bytes).")
            Files.move(part, target, StandardCopyOption.REPLACE_EXISTING)
            progress(done, total, 0)
            return target
        } finally {
            connection.disconnect()
        }
    }

    /** Small files (.torrent) in one go. */
    private fun fetchSmall(url: String, target: Path): Path {
        val c = open(url, 0)
        try {
            if (c.responseCode !in 200..299) throw IOException("No se pudo bajar el .torrent (HTTP ${c.responseCode}).")
            c.inputStream.use { Files.copy(it, target, StandardCopyOption.REPLACE_EXISTING) }
            return target
        } finally {
            c.disconnect()
        }
    }

    // ----------------------------------------------------------------------- after downloading

    private fun postProcess(folder: Path, files: List<String>, start: DownloadJob, scan: Boolean = true, emit: (DownloadJob) -> Unit) {
        var job = start
        val opts = options()
        val notes = ArrayList<String>()
        if (scan && opts.defenderScan && WinEnv.isWindows) {
            job = job.copy(state = DownloadState.SCANNING, message = "Microsoft Defender está revisando los archivos…")
            emit(job)
            when (ArchiveTools.defenderScan(folder)) {
                ArchiveTools.ScanResult.CLEAN -> notes += "Defender no encontró amenazas"
                ArchiveTools.ScanResult.THREATS -> notes += "⚠ Defender encontró amenazas y actuó sobre ellas; revisa Seguridad de Windows"
                ArchiveTools.ScanResult.UNAVAILABLE -> notes += "No se pudo analizar con Defender"
            }
        }
        val archives = ArchiveTools.firstVolumes(files)
        var installer: String? = null
        if ((opts.autoExtract || !scan) && archives.isNotEmpty()) {
            var allOk = true
            archives.forEachIndexed { i, name ->
                job = job.copy(state = DownloadState.EXTRACTING, progress = 0f, message = "Extrayendo ${i + 1} de ${archives.size}: $name")
                emit(job)
                val result = ArchiveTools.extract(folder.resolve(name), folder, opts.sevenZip) { p -> emit(job.copy(progress = p)) }
                if (!result.ok) {
                    allOk = false
                    notes += result.message
                }
            }
            if (allOk) {
                notes += "Extraído"
                if (opts.deleteArchives) {
                    files.filter { ArchiveTools.isArchivePart(it) }.forEach { runCatching { Files.deleteIfExists(folder.resolve(it)) } }
                    notes += "comprimidos borrados"
                }
            }
        }
        installer = ArchiveTools.findInstaller(folder)?.toString()
        // a veces adentro del comprimido viene otro (o un .iso) con el juego: se abre también, una vez más
        if (opts.autoExtract && installer == null && com.aio.juegos.EjecutableJuego.buscar(folder, 6) == null) {
            for (inner in ArchiveTools.pending(folder).take(6)) {
                job = job.copy(state = DownloadState.EXTRACTING, progress = 0f, message = "Extrayendo ${inner.fileName}…")
                emit(job)
                val result = ArchiveTools.extract(inner, inner.parent, opts.sevenZip) { p -> emit(job.copy(progress = p)) }
                if (!result.ok) notes += result.message
            }
            installer = ArchiveTools.findInstaller(folder)?.toString()
        }
        job = job.copy(
            state = DownloadState.DONE,
            progress = 1f,
            message = notes.joinToString(" · ").ifBlank { null },
            installer = installer,
            finishedMs = System.currentTimeMillis(),
        )
        emit(job)
    }

    companion object {
        fun nameFromUrl(url: String): String? = runCatching {
            val path = URI(url).path ?: return null
            URLDecoder.decode(path.substringAfterLast('/'), Charsets.UTF_8).takeIf { it.isNotBlank() && it.contains('.') }
        }.getOrNull()

        fun dispositionName(header: String?): String? {
            header ?: return null
            Regex("""filename\*\s*=\s*[^']*'[^']*'([^;]+)""", RegexOption.IGNORE_CASE).find(header)?.let {
                return runCatching { URLDecoder.decode(it.groupValues[1].trim(), Charsets.UTF_8) }.getOrNull()
            }
            return Regex("""filename\s*=\s*"?([^";]+)"?""", RegexOption.IGNORE_CASE).find(header)?.groupValues?.get(1)?.trim()
        }

        /** A name Windows accepts. */
        fun safeName(name: String): String {
            val cleaned = name.replace(Regex("""[\\/:*?"<>|\u0000-\u001F]"""), "_").trim().trimEnd('.', ' ')
            val base = cleaned.ifBlank { "descarga" }
            val reserved = setOf("con", "prn", "aux", "nul") + (1..9).flatMap { listOf("com$it", "lpt$it") }
            return (if (base.substringBefore('.').lowercase(Locale.ROOT) in reserved) "_$base" else base).take(180)
        }
    }
}

/** Extracting archives, finding installers and asking Microsoft Defender. */
internal object ArchiveTools {
    data class Result(val ok: Boolean, val message: String)

    enum class ScanResult { CLEAN, THREATS, UNAVAILABLE }

    private val partRar = Regex("""\.part(\d+)\.rar$""", RegexOption.IGNORE_CASE)
    private val numbered = Regex("""\.(\d{3})$""")
    private val oldRarVolume = Regex("""\.r\d{2}$""", RegexOption.IGNORE_CASE)

    fun isArchivePart(name: String): Boolean {
        val lower = name.lowercase(Locale.ROOT)
        return lower.endsWith(".zip") || lower.endsWith(".7z") || lower.endsWith(".rar") ||
            numbered.containsMatchIn(lower) || oldRarVolume.containsMatchIn(lower)
    }

    /** The file to open for each archive (the first volume of a split one). */
    fun firstVolumes(names: List<String>): List<String> = names.filter { name ->
        val lower = name.lowercase(Locale.ROOT)
        when {
            partRar.containsMatchIn(lower) -> partRar.find(lower)!!.groupValues[1].toInt() == 1
            lower.endsWith(".rar") || lower.endsWith(".zip") || lower.endsWith(".7z") -> true
            numbered.containsMatchIn(lower) -> lower.endsWith(".001")
            else -> false
        }
    }

    fun find7Zip(userPath: String?): Path? {
        val candidates = listOfNotNull(
            userPath?.let { runCatching { Paths.get(it) }.getOrNull() },
            WinEnv.programFiles.resolve("7-Zip/7z.exe"),
            WinEnv.programFilesX86.resolve("7-Zip/7z.exe"),
            WinEnv.localAppData.resolve("Programs/7-Zip/7z.exe"),
        )
        return candidates.firstOrNull { runCatching { Files.isRegularFile(it) }.getOrDefault(false) }
    }

    private fun unrar(): Path? = listOf(
        WinEnv.programFiles.resolve("WinRAR/UnRAR.exe"),
        WinEnv.programFilesX86.resolve("WinRAR/UnRAR.exe"),
    ).firstOrNull { runCatching { Files.isRegularFile(it) }.getOrDefault(false) }

    fun extract(archive: Path, destination: Path, sevenZip: Path?, progress: (Float) -> Unit): Result {
        val lower = archive.fileName.toString().lowercase(Locale.ROOT)
        if (sevenZip != null) {
            return runTool(listOf(sevenZip.toString(), "x", archive.toString(), "-o$destination", "-y", "-aoa", "-bsp1", "-bso1"), progress, archive)
        }
        if (lower.endsWith(".zip")) return extractZip(archive, destination, progress)
        if (lower.contains(".rar") || oldRarVolume.containsMatchIn(lower)) {
            unrar()?.let { tool ->
                return runTool(listOf(tool.toString(), "x", "-y", "-o+", archive.toString(), destination.toString() + File.separator), progress, archive)
            }
        }
        // Windows 11 opens .rar, .7z and .iso by itself (tar.exe); older versions can't read them and fail
        WinEnv.systemTar()?.let { tar ->
            if (runTool(listOf(tar.toString(), "-xf", archive.toString(), "-C", destination.toString()), progress, archive).ok) return Result(true, "")
        }
        return Result(false, "Falta 7-Zip para extraer ${archive.fileName}: instálalo (es gratis, 7-zip.org) y presiona Instalar otra vez")
    }

    private fun runTool(command: List<String>, progress: (Float) -> Unit, archive: Path): Result {
        val process = runCatching {
            ProcessBuilder(command).redirectErrorStream(true).start()
        }.getOrElse { return Result(false, "No se pudo abrir el extractor: ${it.message}") }
        // No password prompt: an encrypted archive fails instead of waiting forever.
        runCatching { process.outputStream.close() }
        val output = StringBuilder()
        val percent = Regex("""(\d{1,3})%""")
        process.inputStream.bufferedReader().use { reader ->
            val buffer = CharArray(512)
            val window = StringBuilder()
            while (true) {
                val n = reader.read(buffer)
                if (n < 0) break
                window.append(buffer, 0, n)
                if (output.length < 20_000) output.append(buffer, 0, n)
                percent.findAll(window).lastOrNull()?.groupValues?.get(1)?.toIntOrNull()?.let { progress((it / 100f).coerceIn(0f, 1f)) }
                if (window.length > 200) window.delete(0, window.length - 50)
            }
        }
        val code = runCatching { process.waitFor() }.getOrDefault(-1)
        val text = output.toString()
        return when {
            // 7-Zip: 1 is only a warning; for the others it is an error
            code == 0 || code == 1 && command.first().lowercase(Locale.ROOT).contains("7z") -> Result(true, "")
            text.contains("password", ignoreCase = true) || text.contains("contraseña", ignoreCase = true) ->
                Result(false, "${archive.fileName} tiene contraseña: extráelo a mano")
            else -> Result(false, "No se pudo extraer ${archive.fileName} (código $code)")
        }
    }

    private fun extractZip(archive: Path, destination: Path, progress: (Float) -> Unit): Result = runCatching {
        val total = Files.size(archive).coerceAtLeast(1)
        val base = destination.toAbsolutePath().normalize()
        Files.newInputStream(archive).use { raw ->
            val counting = CountingStream(raw)
            ZipInputStream(counting).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    val target = base.resolve(entry.name).normalize()
                    if (!target.startsWith(base)) continue
                    if (entry.isDirectory) {
                        Files.createDirectories(target)
                    } else {
                        Files.createDirectories(target.parent)
                        Files.copy(zip, target, StandardCopyOption.REPLACE_EXISTING)
                    }
                    progress((counting.count.toFloat() / total).coerceIn(0f, 1f))
                }
            }
        }
        Result(true, "")
    }.getOrElse { Result(false, "No se pudo extraer ${archive.fileName}: ${it.message}") }

    private class CountingStream(private val inner: InputStream) : InputStream() {
        var count = 0L
        override fun read(): Int = inner.read().also { if (it >= 0) count++ }
        override fun read(b: ByteArray, off: Int, len: Int): Int = inner.read(b, off, len).also { if (it > 0) count += it }
        override fun close() = inner.close()
    }

    /** The most likely installer anywhere inside the folder. */
    fun findInstaller(folder: Path): Path? = com.aio.juegos.Instaladores.buscar(folder).firstOrNull()?.ruta

    /** [first] volumes plus the rest of the parts in their folders, relative to [folder]. */
    fun expandVolumes(folder: Path, first: List<String>): List<String> = first.map { folder.resolve(it).parent }.distinct().flatMap { dir ->
        runCatching { Files.list(dir).use { s -> s.filter { Files.isRegularFile(it) && isArchivePart(it.fileName.toString()) }.map { folder.relativize(it).toString() }.toList() } }.getOrDefault(emptyList())
    }

    /** Archives (and disc images) still packed inside the folder. */
    fun pending(folder: Path): List<Path> = runCatching {
        Files.walk(folder, 4).use { s -> s.filter { Files.isRegularFile(it) }.toList() }
            .groupBy { it.parent }.flatMap { (dir, files) ->
                val names = files.map { it.fileName.toString() }
                (firstVolumes(names) + names.filter { it.endsWith(".iso", ignoreCase = true) }).map { dir.resolve(it) }
            }
    }.getOrDefault(emptyList())

    private fun mpCmdRun(): Path? {
        val platform = WinEnv.programData.resolve("Microsoft/Windows Defender/Platform")
        val newest = runCatching {
            Files.list(platform).use { s -> s.filter { Files.isRegularFile(it.resolve("MpCmdRun.exe")) }.toList() }
                .maxByOrNull { it.fileName.toString() }?.resolve("MpCmdRun.exe")
        }.getOrNull()
        return newest ?: WinEnv.programFiles.resolve("Windows Defender/MpCmdRun.exe").takeIf { Files.isRegularFile(it) }
    }

    /** A custom scan of the folder; Defender itself quarantines what it finds. */
    fun defenderScan(folder: Path): ScanResult {
        val tool = mpCmdRun() ?: return ScanResult.UNAVAILABLE
        val result = ProcessRunner.run(listOf(tool.toString(), "-Scan", "-ScanType", "3", "-File", folder.toString()), 3_600)
        return when (result.exitCode) {
            0 -> ScanResult.CLEAN
            2 -> ScanResult.THREATS
            else -> ScanResult.UNAVAILABLE
        }
    }
}
