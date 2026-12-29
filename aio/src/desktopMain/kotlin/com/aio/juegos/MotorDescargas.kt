package com.aio.juegos

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.aio.configuracion.AlmacenClaves
import com.aio.configuracion.ServicioClave
import com.aio.juegos.motor.ArchiveTools
import com.aio.juegos.motor.DebridCredential
import com.aio.juegos.motor.DebridService
import com.aio.juegos.motor.DownloadEngine
import com.aio.juegos.motor.DownloadJob
import com.aio.juegos.motor.DownloadOptions
import com.aio.juegos.motor.DownloadRoute
import com.aio.juegos.motor.DownloadSettings
import com.aio.juegos.motor.DownloadSourceParser
import com.aio.juegos.motor.DownloadState
import com.aio.juegos.motor.KeyValueStore
import com.aio.juegos.motor.UriKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/** Una descarga guardada para después (no entra a la cola hasta que la pidas). */
internal data class DescargaGuardada(val id: String, val titulo: String, val gameId: String?, val sourceId: String?, val uri: String, val bytes: Long?) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("titulo", titulo).put("gameId", gameId ?: JSONObject.NULL)
        .put("sourceId", sourceId ?: JSONObject.NULL).put("uri", uri).put("bytes", bytes ?: JSONObject.NULL)

    companion object {
        fun fromJson(o: JSONObject): DescargaGuardada? = runCatching {
            DescargaGuardada(
                o.getString("id"), o.getString("titulo"), o.optString("gameId").takeIf { !o.isNull("gameId") && it.isNotBlank() },
                o.optString("sourceId").takeIf { !o.isNull("sourceId") && it.isNotBlank() }, o.getString("uri"),
                if (o.isNull("bytes") || !o.has("bytes")) null else o.optLong("bytes"),
            )
        }.getOrNull()
    }
}

/**
 * La cola de descargas de juegos (motor del repo anterior): baja los enlaces directos con AIO, manda los torrents y
 * los servidores de descargas a tu servicio (TorBox, Real-Debrid o AllDebrid, con la clave de Claves de servicios)
 * o, si no tienes uno, a tu app de torrents o al navegador; al terminar analiza con Defender, extrae y borra lo
 * temporal según tus ajustes. Descarga a la vez lo que digan los ajustes (1 a 4) y guarda la cola en la carpeta de
 * datos (Juegos\Descargas), así al volver a abrir AIO sigue donde iba.
 */
internal class MotorDescargas(private val raiz: Path, almacen: KeyValueStore) {
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val ajustes = DownloadSettings(almacen, almacen)
    private val archivo: Path = raiz.resolve("Descargas").resolve("descargas.json")

    /** Todas las descargas, en el orden de la cola (las terminadas quedan en el historial). */
    var trabajos by mutableStateOf<List<DownloadJob>>(emptyList())
        internal set
    var despues by mutableStateOf<List<DescargaGuardada>>(emptyList())
        private set

    private val motor = DownloadEngine(
        options = {
            DownloadOptions(
                autoExtract = ajustes.autoExtract,
                deleteArchives = ajustes.deleteArchives,
                defenderScan = ajustes.defenderScan,
                speedLimitBytes = ajustes.speedLimitKBps * 1024L,
                sevenZip = ArchiveTools.find7Zip(ajustes.sevenZipPath),
            )
        },
        credential = { credencial(it) },
        onUpdate = { j -> alcance.launch(Dispatchers.Main) { alCambiar(j) } },
    )
    private var ultimoGuardado = 0L

    /** Se llama una vez cuando una descarga termina bien (con AIO): agregarla a la biblioteca, etc. */
    var alTerminar: ((DownloadJob) -> Unit)? = null

    /** Dónde se guardan los juegos que bajas: la de los ajustes o, de fábrica, «Juegos» en la carpeta de AIO. */
    val carpetaJuegos: String get() = ajustes.folder ?: raiz.toString()

    fun iniciar() {
        val (t, d) = leer()
        // lo que iba a medias al cerrar vuelve a la cola (se reanuda con sus archivos .part)
        trabajos = t.map { if (it.state.active) it.copy(state = DownloadState.QUEUED, speedBps = 0, message = null) else it }
        despues = d
        buscarInstaladoresQueFaltan(trabajos)
        planificar()
    }

    fun detener() {
        motor.shutdown()
        guardar(forzar = true)
        alcance.cancel()
    }

    /** La que va ahora (la primera activa). */
    val actual: DownloadJob? get() = trabajos.firstOrNull { it.state.active || it.state == DownloadState.PAUSED && motor.isRunning(it.id) }
        ?: trabajos.firstOrNull { it.state == DownloadState.PAUSED }

    /** Las que esperan su turno. */
    val enCola: List<DownloadJob> get() = trabajos.filter { it.state == DownloadState.QUEUED }

    /**
     * Agrega una descarga: con [primero] pasa al principio de la cola (Descargar), si no, al final (En cola).
     * Si el mismo enlace ya está en la cola, solo lo mueve.
     */
    fun agregar(titulo: String, gameId: String?, sourceId: String?, uri: String, primero: Boolean): DownloadJob {
        trabajos.firstOrNull { it.uri == uri && !it.state.finished }?.let { ya ->
            if (primero && ya.state == DownloadState.QUEUED) trabajos = listOf(ya) + (trabajos - ya)
            planificar()
            return ya
        }
        val (ruta, servicio) = rutaPara(uri)
        val j = DownloadJob(
            id = DownloadJob.newId(),
            title = titulo,
            gameId = gameId,
            sourceId = sourceId,
            uri = uri,
            route = ruta,
            service = servicio,
            // la carpeta lleva el nombre del juego (sin « · fuente» ni «– actualización 1.4»)
            folder = Paths.get(carpetaJuegos, nombreCarpeta(nombreJuego(titulo))).toString(),
        )
        trabajos = if (primero) listOf(j) + trabajos else trabajos + j
        despues = despues.filterNot { it.uri == uri }
        guardar(forzar = true)
        planificar()
        return j
    }

    fun guardarParaDespues(titulo: String, gameId: String?, sourceId: String?, uri: String, bytes: Long?) {
        if (despues.any { it.uri == uri }) return
        despues = despues + DescargaGuardada("lt-" + java.util.UUID.randomUUID().toString().take(8), titulo, gameId, sourceId, uri, bytes)
        guardar(forzar = true)
    }

    fun quitarDeDespues(id: String) {
        despues = despues.filterNot { it.id == id }
        guardar(forzar = true)
    }

    fun pausar(id: String) {
        val j = trabajos.firstOrNull { it.id == id } ?: return
        if (motor.isRunning(id)) motor.pause(id) else if (j.state == DownloadState.QUEUED) alCambiar(j.copy(state = DownloadState.PAUSED))
    }

    fun reanudar(id: String) {
        val j = trabajos.firstOrNull { it.id == id } ?: return
        if (j.state == DownloadState.PAUSED || j.state == DownloadState.FAILED) alCambiar(j.copy(state = DownloadState.QUEUED, message = null))
    }

    fun cancelar(id: String) {
        val j = trabajos.firstOrNull { it.id == id } ?: return
        if (motor.isRunning(id)) motor.cancel(id) else alCambiar(j.copy(state = DownloadState.CANCELED, finishedMs = System.currentTimeMillis()))
    }

    /** Cambia el mensaje de una descarga (p. ej. «Listo · se agregó a tu biblioteca»). */
    fun anotar(id: String, mensaje: String) {
        trabajos.firstOrNull { it.id == id }?.let { alCambiar(it.copy(message = mensaje)) }
    }

    /** Con qué se abre un instalador (las pruebas ponen el suyo: nunca abren nada). */
    internal var abridor: (Path) -> ResultadoAbrir = AbrirInstalador::abrir

    /**
     * Instala lo que trajo la descarga; lo pides tú, AIO no lo abre solo. Lo busca de nuevo en toda la carpeta (pudiste extraerlo a
     * mano). Con [cual], ese. Lee el disco: fuera del hilo de la interfaz.
     */
    fun instalar(id: String, cual: Path? = null): ResultadoInstalar {
        val j = trabajos.firstOrNull { it.id == id } ?: return ResultadoInstalar.Fallo("Esa descarga ya no está en la lista")
        val carpeta = Paths.get(j.folder)
        if (!Files.isDirectory(carpeta)) return ResultadoInstalar.Fallo("La carpeta del juego ya no está: ${j.folder}")
        val opciones = if (cual != null) emptyList() else Instaladores.paraElegir(Instaladores.buscar(carpeta))
        val exe = cual ?: when (opciones.size) {
            0 -> {
                val juego = EjecutableJuego.buscar(carpeta, 6)
                if (juego == null) ArchiveTools.pending(carpeta).firstOrNull()?.let { return ResultadoInstalar.SinExtraer(it.fileName.toString()) }
                return ResultadoInstalar.SinInstalador(juego)
            }
            1 -> opciones.single().ruta
            else -> return ResultadoInstalar.Elegir(opciones)
        }
        return when (val r = abridor(exe)) {
            ResultadoAbrir.Abierto -> ResultadoInstalar.Abierto(exe.fileName.toString())
            ResultadoAbrir.Cancelado -> ResultadoInstalar.Cancelado
            is ResultadoAbrir.Fallo -> ResultadoInstalar.Fallo(r.motivo)
        }
    }

    /** Extrae lo que quedó comprimido en una descarga terminada. */
    fun extraer(id: String) { trabajos.firstOrNull { it.id == id && it.state == DownloadState.DONE }?.let { motor.extractAgain(it) } }

    /** Las terminadas antes de que se buscara en las subcarpetas: se les vuelve a buscar su instalador. */
    private fun buscarInstaladoresQueFaltan(l: List<DownloadJob>) {
        val faltan = l.filter { it.state == DownloadState.DONE && it.installer == null }
        if (faltan.isEmpty()) return
        alcance.launch {
            for (j in faltan) {
                val i = Instaladores.buscar(Paths.get(j.folder)).firstOrNull() ?: continue
                launch(Dispatchers.Main) { trabajos = trabajos.map { if (it.id == j.id) it.copy(installer = i.ruta.toString()) else it }; guardar(forzar = true) }
            }
        }
    }

    fun abrirCarpeta(id: String) {
        val j = trabajos.firstOrNull { it.id == id } ?: return
        runCatching { java.awt.Desktop.getDesktop().open(java.io.File(j.folder)) }
    }

    /** Quita del historial (solo las terminadas). */
    fun quitar(id: String) {
        trabajos = trabajos.filterNot { it.id == id && it.state.finished }
        guardar(forzar = true)
    }

    // ---- por dentro ----

    /** Hay un juego abierto y AIO está en la bandeja: nada se baja. */
    private var enJuego = false
    private val apartadas = HashSet<String>()

    /**
     * Mientras juegas ([si]) lo que se baja vuelve a la cola y nada empieza; al terminar sigue donde iba. Quedan «En cola», no «En pausa»: si
     * AIO se cierra antes, también siguen solas al volver a abrirla. Lo que ya se está extrayendo termina (a la mitad no sirve).
     */
    fun apartarse(si: Boolean) {
        if (enJuego == si) return
        enJuego = si
        if (si) trabajos.filter { it.state == DownloadState.DOWNLOADING || it.state == DownloadState.RESOLVING || it.state == DownloadState.IN_SERVICE }
            .forEach { if (motor.isRunning(it.id)) { apartadas += it.id; motor.pause(it.id) } }
        else planificar()
    }

    private fun alCambiar(cambio: DownloadJob) {
        val j = if (cambio.state == DownloadState.PAUSED && apartadas.remove(cambio.id)) cambio.copy(state = DownloadState.QUEUED) else cambio
        if (j.state.finished) apartadas.remove(j.id)
        val antes = trabajos.firstOrNull { it.id == j.id }
        trabajos = trabajos.map { if (it.id == j.id) j else it }
        if (j.state == DownloadState.DONE && antes != null && antes.state != DownloadState.DONE) alTerminar?.invoke(j)
        guardar(forzar = j.state.finished || j.state == DownloadState.PAUSED || j.state == DownloadState.QUEUED)
        planificar()
    }

    /**
     * Empieza las que esperan mientras haya lugar (Descargas a la vez). Una que ya terminó o se pausó no cuenta
     * aunque su hilo esté cerrando; si una que espera todavía tiene su hilo anterior (pausa y reanudar seguidos),
     * se vuelve a intentar en un momento.
     */
    private fun planificar() {
        if (enJuego) return
        val corriendo = trabajos.count { motor.isRunning(it.id) && !it.state.finished && it.state != DownloadState.PAUSED && it.state != DownloadState.QUEUED }
        var lugar = ajustes.maxConcurrent - corriendo
        var reintentar = false
        for (j in trabajos) {
            if (lugar <= 0) break
            if (j.state != DownloadState.QUEUED) continue
            if (motor.isRunning(j.id)) { reintentar = true; continue }
            motor.start(j)
            lugar--
        }
        if (reintentar) alcance.launch(Dispatchers.Main) { kotlinx.coroutines.delay(500); planificar() }
    }

    /** Cómo bajar un enlace: directo con AIO, con tu servicio, en tu app de torrents o en el navegador. */
    private fun rutaPara(uri: String): Pair<DownloadRoute, DebridService?> {
        val servicio = servicioConectado()
        return when (DownloadSourceParser.kindOf(uri)) {
            UriKind.DIRECT -> DownloadRoute.DIRECT to null
            UriKind.MAGNET, UriKind.TORRENT_FILE -> if (servicio != null) DownloadRoute.DEBRID to servicio else DownloadRoute.TORRENT_APP to null
            UriKind.HOSTER, UriKind.OTHER -> if (servicio != null) DownloadRoute.DEBRID to servicio else DownloadRoute.BROWSER to null
        }
    }

    /** El servicio con clave: el preferido de los ajustes o, si no, TorBox, Real-Debrid y AllDebrid en ese orden. */
    private fun servicioConectado(): DebridService? {
        val orden = listOfNotNull(ajustes.preferredService) + listOf(DebridService.TORBOX, DebridService.REAL_DEBRID, DebridService.ALLDEBRID)
        return orden.distinct().firstOrNull { credencial(it) != null }
    }

    private fun credencial(s: DebridService): DebridCredential? {
        val desdeClaves = when (s) {
            DebridService.TORBOX -> ServicioClave.TorBox
            DebridService.REAL_DEBRID -> ServicioClave.RealDebrid
            DebridService.ALLDEBRID -> ServicioClave.AllDebrid
            DebridService.PREMIUMIZE -> null
        }?.let { AlmacenClaves.cargar()[it]?.valor?.takeIf { v -> v.isNotBlank() } }
        val clave = desdeClaves ?: ajustes.ownKey(s).takeIf { it.isNotBlank() } ?: return null
        return DebridCredential(s, clave)
    }

    /** «Bodycam – actualización 1.4 · Mi fuente 2» → «Bodycam». */
    fun nombreJuego(titulo: String): String =
        NombresCatalogo.nombre(titulo.substringBeforeLast(" · "))
            .replace(Regex("""(?i)\s*[-–—:]?\s*(actualizaci[oó]n|update|parche|patch|hotfix)\b.*$"""), "").trim()
            .ifEmpty { titulo.substringBeforeLast(" · ") }

    /** El nombre de la carpeta que se le hace a la descarga [titulo]. */
    fun carpetaDe(titulo: String): String = nombreCarpeta(nombreJuego(titulo))

    private fun nombreCarpeta(titulo: String): String =
        titulo.replace(Regex("""[\\/:*?"<>|]"""), "").replace(Regex("""\s+"""), " ").trim().trimEnd('.').ifEmpty { "Juego" }.take(80)

    private fun guardar(forzar: Boolean) {
        val ahora = System.currentTimeMillis()
        if (!forzar && ahora - ultimoGuardado < 5_000) return
        ultimoGuardado = ahora
        val t = trabajos
        val d = despues
        alcance.launch {
            runCatching {
                Files.createDirectories(archivo.parent)
                val o = JSONObject().put("trabajos", JSONArray(t.map { it.toJson() })).put("despues", JSONArray(d.map { it.toJson() }))
                val temp = archivo.resolveSibling("descargas.json.tmp")
                Files.writeString(temp, o.toString())
                Files.move(temp, archivo, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            }
        }
    }

    private fun leer(): Pair<List<DownloadJob>, List<DescargaGuardada>> = runCatching {
        val o = JSONObject(Files.readString(archivo))
        val t = o.optJSONArray("trabajos")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let(DownloadJob::fromJson) } }.orEmpty()
        val d = o.optJSONArray("despues")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let(DescargaGuardada::fromJson) } }.orEmpty()
        t to d
    }.getOrDefault(emptyList<DownloadJob>() to emptyList())
}

/** Dónde está el juego dentro de lo que se bajó: el .exe más grande que no sea instalador ni complemento. */
internal object EjecutableJuego {
    private val fuera = Regex(
        """^(unins|setup|install|instalar|vc_?redist|vcredist|dxsetup|dxwebsetup|dotnet|ndp|ue4prereq|uninstall|crash|unitycrashhandler|easyanticheat|eac_|battleye|be_|quicksfv|7z|winrar|redist|directx|physx|oalinst|cleanup|touchup|notification_helper|vrmonitor).*\.exe$""",
        RegexOption.IGNORE_CASE,
    )

    fun buscar(carpeta: Path, profundidad: Int = 3): Path? = runCatching {
        Files.walk(carpeta, profundidad).use { s ->
            s.filter { Files.isRegularFile(it) && it.fileName.toString().endsWith(".exe", ignoreCase = true) }
                .filter { !fuera.matches(it.fileName.toString()) }
                .filter { p -> p.none { parte -> parte.toString().equals("_CommonRedist", true) || parte.toString().equals("Redist", true) || parte.toString().equals("__Installer", true) } }
                .toList()
        }.maxByOrNull { runCatching { Files.size(it) }.getOrDefault(0L) }
    }.getOrNull()
}
