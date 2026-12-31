package com.aio.juegos

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.aio.sistema.Jugando
import com.aio.configuracion.AlmacenClaves
import com.aio.configuracion.ServicioClave
import com.aio.datos.Rutas
import com.aio.datos.Tienda
import com.aio.juegos.motor.ArtworkKind
import com.aio.juegos.motor.ArtworkRef
import com.aio.juegos.motor.CompletionStatus
import com.aio.juegos.motor.DataFolders
import com.aio.juegos.motor.Game
import com.aio.juegos.motor.GameDatabase
import com.aio.juegos.motor.GameLauncher
import com.aio.juegos.motor.GameProcesses
import com.aio.juegos.motor.GameSource
import com.aio.juegos.motor.HowLongToBeat
import com.aio.juegos.motor.LaunchResult
import com.aio.juegos.motor.LibraryMerger
import com.aio.juegos.motor.MediaType
import com.aio.juegos.motor.PlaySession
import com.aio.juegos.motor.PlaytimeMonitor
import com.aio.juegos.motor.ScanResult
import com.aio.juegos.motor.SteamGridDb
import com.aio.juegos.motor.SteamReviews
import com.aio.juegos.motor.GogRatings
import com.aio.juegos.motor.OpenCriticRatings
import com.aio.juegos.motor.SteamStoreArtwork
import com.aio.juegos.motor.SystemActions
import com.aio.juegos.motor.GameArtwork
import com.aio.juegos.motor.tiendas.AmazonLibrary
import com.aio.juegos.motor.tiendas.EpicLibrary
import com.aio.juegos.motor.tiendas.GogLibrary
import com.aio.juegos.motor.tiendas.InstalledProgramsScanner
import com.aio.juegos.motor.tiendas.PublisherLibraries
import com.aio.juegos.motor.tiendas.SteamLibrary
import com.aio.juegos.motor.tiendas.UbisoftLibrary
import com.aio.juegos.motor.tiendas.XboxPcLibrary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.nio.file.Files
import java.nio.file.Path

/**
 * La biblioteca de juegos de verdad (motor del repo anterior, revisado): busca en las tiendas instaladas (Steam,
 * Epic, GOG, Amazon, Ubisoft, EA, Battle.net y Xbox), guarda la biblioteca en la carpeta de datos (Juegos\Biblioteca),
 * abre los juegos, cuenta las horas de cada sesión y busca las portadas que falten (Steam, luego SteamGridDB con tu
 * clave). El estado se cambia solo en el hilo de la interfaz.
 */
internal class MotorJuegos(raiz: Path = Rutas.datos.toPath().resolve("Juegos")) {
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val carpetas = DataFolders(raiz)
    /** Amigos de Steam (con la clave de Steam Web API). */
    val amigos = MotorAmigos(carpetas.library)

    var juegos by mutableStateOf<List<Game>>(emptyList())
        private set
    var sesiones by mutableStateOf<List<PlaySession>>(emptyList())
        private set
    /** Ya se leyó la biblioteca guardada (aunque esté vacía). */
    var cargado by mutableStateOf(false)
        private set
    var buscando by mutableStateOf(false)
        private set
    /** «Buscando en Steam…» mientras busca. */
    var estadoBusqueda by mutableStateOf<String?>(null)
        private set
    /** Avisos de la última búsqueda (p. ej. «Steam no está instalado»). */
    var avisos by mutableStateOf<List<String>>(emptyList())
        private set
    /** Qué tiendas se encontraron en esta PC en la última búsqueda (nombre de GameSource → encontrada). */
    var tiendasEncontradas by mutableStateOf<Map<String, Boolean>>(emptyMap())
        private set
    /** Juegos abiertos ahora (los ve el monitor de procesos). */
    var abiertos by mutableStateOf<Set<String>>(emptySet())
        private set
    /** El juego que se está abriendo (hasta que aparece su proceso). */
    var abriendo by mutableStateOf<String?>(null)
        private set
    /** Último aviso de algo que falló al abrir (lo muestra la pantalla). */
    var error by mutableStateOf<String?>(null)

    private var base: GameDatabase? = null
    private val nombresSteam = HashMap<String, Pair<String, String>>()
    private var iniciado = false

    private val monitor = PlaytimeMonitor(
        games = { juegos },
        onSessionStart = { g -> enUi { alEmpezar(g) } },
        onSessionEnd = { g, s -> enUi { alTerminar(g, s) } },
    )

    /** Lee la biblioteca guardada, empieza a contar horas y, unos segundos después, busca en las tiendas. */
    fun iniciar(buscarAlEmpezar: Boolean = true, calificarAlEmpezar: Boolean = false, amigosEnLinea: Boolean = false) {
        if (iniciado) return
        iniciado = true
        if (amigosEnLinea) amigos.iniciar { AlmacenClaves.cargar()[ServicioClave.SteamWeb]?.valor.orEmpty() } else amigos.cargar()
        alcance.launch {
            val db = GameDatabase(carpetas.library)
            base = db
            val g = db.loadGames()
            val s = db.loadSessions()
            leerNombresSteam()
            withContext(Dispatchers.Main) {
                juegos = g
                sesiones = s
                cargado = true
            }
            runCatching { monitor.start() }
            if (buscarAlEmpezar) {
                delay(EsperaTiendasMs) // primero que termine de abrir AIO
                // las tiendas no se leen en cada arranque: solo si instalaste algo o ya pasaron 12 horas
                val huella = huellaDeTiendas()
                if (tocaBuscar(preferencias?.ultimaBusqueda.orEmpty(), huella, System.currentTimeMillis())) buscarEnTiendas()
                else withContext(Dispatchers.Main) { buscarPortadas(); buscarCalificaciones(); buscarAnimadas() }
            } else if (calificarAlEmpezar) {
                delay(EsperaTiendasMs)
                withContext(Dispatchers.Main) { buscarPortadas(); buscarCalificaciones(); buscarAnimadas() }
            }
        }
    }

    fun detener() {
        amigos.detener()
        runCatching { monitor.stop() }
        guardarYa()
        alcance.cancel()
    }

    fun juego(id: String?): Game? = id?.let { b -> juegos.firstOrNull { it.id == b } }

    fun actualizar(g: Game) {
        juegos = juegos.map { if (it.id == g.id) g else it }
        guardar()
    }

    fun ponerFavorito(id: String, si: Boolean) {
        juego(id)?.let { if (it.favorite != si) actualizar(it.copy(favorite = si)) }
    }

    fun alternarFavorito(id: String) {
        juego(id)?.let { actualizar(it.copy(favorite = !it.favorite)) }
    }

    /** «Ocultar del inicio». Al regresarlo también deja de estar escondido del resto de la app, si lo estaba desde antes. */
    fun ocultarDelInicio(id: String, si: Boolean) {
        juego(id)?.let { if (it.ocultoDelInicio != si) actualizar(it.copy(hiddenFromHome = si, hidden = si && it.hidden)) }
    }

    /** Guarda lo que se cambió en Editar datos. */
    fun editar(id: String, datos: DatosEditables) {
        val antes = juego(id) ?: return
        val nuevo = antes.conDatos(datos)
        if (nuevo.title == antes.title && nuevo.exePath == antes.exePath) { if (nuevo != antes) actualizar(nuevo); return }
        // con otro nombre es otra búsqueda: lo que se había encontrado con el de antes no vale (lo que elegiste, sí)
        actualizar(if (nuevo.title == antes.title) nuevo else nuevo.sinArteHallado())
        buscarPortadaSiFalta(nuevo.sinArteHallado())
    }

    /** Abre una carpeta en el explorador de archivos del sistema (las pruebas ponen el suyo). */
    var explorador: (java.io.File) -> Unit = { java.awt.Desktop.getDesktop().open(it) }

    /**
     * Abre la carpeta de instalación del juego en el explorador de archivos (sin ella, la de su ejecutable). [alSaber]: la que
     * se abrió, o null si no tiene ninguna en esta PC o no se pudo.
     */
    fun abrirCarpeta(id: String, alSaber: (java.io.File?) -> Unit = {}) {
        val g = juego(id) ?: return
        alcance.launch {
            // solo carpetas: nunca se ejecuta nada desde aquí
            val dir = carpetaDe(g)?.takeIf { d -> runCatching { explorador(d) }.isSuccess }
            withContext(Dispatchers.Main) { alSaber(dir) }
        }
    }

    fun calificar(id: String, estrellas: Int?) {
        juego(id)?.let { actualizar(it.copy(userRating = estrellas)) }
    }

    // ───────────── Tiendas ─────────────

    /** Busca los juegos de todas las tiendas y los junta con la biblioteca (lo que editaste no se toca). */
    fun buscarEnTiendas() {
        if (buscando) return
        buscando = true
        alcance.launch {
            val claves = AlmacenClaves.cargar()
            val claveSteam = claves[ServicioClave.SteamWeb]?.valor.orEmpty()
            val resultados = ArrayList<ScanResult>()
            val mensajes = ArrayList<String>()
            val apagadas = preferencias?.tiendasApagadas.orEmpty()
            suspend fun paso(origen: GameSource, nombre: String, bloque: () -> ScanResult) {
                // «Tiendas»: una tienda apagada no se busca (sus juegos se quedan, pero no se ven)
                if (origen.name in apagadas) return
                Jugando.esperar()
                withContext(Dispatchers.Main) { estadoBusqueda = "Buscando en $nombre…" }
                val r = runCatching(bloque).getOrElse { ScanResult(origen, emptyList(), false, "$nombre: ${it.message}") }
                resultados += r
                r.message?.let { mensajes += it }
            }
            paso(GameSource.STEAM, "Steam") { SteamLibrary.scan(claveSteam, "", nombresSteam).also { guardarNombresSteam() } }
            paso(GameSource.EPIC, "Epic Games") { EpicLibrary.scan() }
            paso(GameSource.GOG, "GOG Galaxy") { GogLibrary.scan() }
            paso(GameSource.AMAZON, "Amazon Games") { AmazonLibrary.scan() }
            paso(GameSource.UBISOFT, "Ubisoft Connect") { UbisoftLibrary.scan() }
            paso(GameSource.EA, "EA app") { PublisherLibraries.scanEa() }
            paso(GameSource.BATTLENET, "Battle.net") { PublisherLibraries.scanBattleNet() }
            paso(GameSource.XBOX, "Xbox") { XboxPcLibrary.scan() }
            // «Agregar mis apps como juegos»: programas instalados que parecen juegos y no son de una tienda
            if (preferencias?.appsComoJuegos == true) {
                val deTiendas = (juegos.mapNotNull { it.installDir } + resultados.flatMap { r -> r.games.mapNotNull { it.installDir } })
                    .map { it.lowercase().trimEnd('\\', '/') }.toSet()
                paso(GameSource.INSTALLED, "tus programas") { InstalledProgramsScanner.scan(deTiendas) }
            }
            val huella = huellaDeTiendas()
            withContext(Dispatchers.Main) {
                val antes = juegos.associateBy { it.id }
                val juntos = LibraryMerger.merge(juegos, resultados)
                juegos = juntos
                tiendasEncontradas = tiendasEncontradas + resultados.associate { it.source.name to (it.complete || it.games.isNotEmpty()) }
                estadoBusqueda = null
                buscando = false
                avisos = mensajes
                guardar()
                preferencias?.ultimaBusqueda = "${System.currentTimeMillis()}|$huella"
                buscarPortadas(nuevos = juntos.filter { it.id !in antes }.map { it.id })
                buscarCalificaciones()
                buscarAnimadas()
            }
        }
    }

    private var animando = false

    /**
     * «Descargar portadas animadas» con tu clave de SteamGridDB: a los juegos que tienen una portada fija de la tienda
     * (no una que elegiste) les pone la animada, si SteamGridDB tiene una. Cada juego se revisa una vez.
     */
    fun buscarAnimadas(cuantos: Int = 40) {
        if (animando || preferencias?.portadasAnimadas == false) return
        val campo = Game.artworkField(ArtworkKind.COVER)
        val pendientes = juegos.filter {
            !it.esApp && it.animatedCheckedMs == null && it.artwork.cover?.mediaType != MediaType.ANIMATED && !it.isEdited(campo)
        }.sortedByDescending { it.lastPlayedMs ?: 0L }.take(cuantos)
        if (pendientes.isEmpty()) return
        animando = true
        alcance.launch {
            try {
                val clave = AlmacenClaves.cargar()[ServicioClave.SteamGridDB]?.valor.orEmpty()
                if (clave.isBlank()) return@launch
                val sgdb = SteamGridDb(clave)
                for (g in pendientes) {
                    Jugando.esperar()
                    val animada = try {
                        val id = g.steamAppId?.let { sgdb.gameIdForSteamApp(it) }
                            ?: sgdb.search(g.title).firstOrNull { HowLongToBeat.similarity(it.name, g.title) >= 0.8 }?.id
                        id?.let { i -> sgdb.artwork(i, ArtworkKind.COVER, animated = true).firstOrNull { it.mediaType == MediaType.ANIMATED } }
                    } catch (e: java.io.IOException) {
                        break // sin internet o la clave ya no sirve: se intenta en la próxima búsqueda
                    } catch (e: Exception) {
                        null
                    }
                    withContext(Dispatchers.Main) {
                        val actual = juego(g.id) ?: return@withContext
                        // si mientras tanto elegiste una portada, esa se queda
                        val nueva = if (animada != null && !actual.isEdited(campo)) actual.artwork.copy(cover = ArtworkRef(animada.url, animada.mediaType))
                        else actual.artwork
                        actualizar(actual.copy(artwork = nueva, animatedCheckedMs = System.currentTimeMillis()))
                    }
                    delay(250)
                }
            } finally {
                animando = false
            }
        }
    }

    // ───────────── Calificaciones ─────────────

    private var calificando = false

    /**
     * «Traer calificaciones de la comunidad»: Steam (reseñas positivas) y GOG (estrellas) de los juegos que aún no
     * las tienen o que no se revisan hace un mes, de [cuantos] en [cuantos] y sin prisa. Las apps no se califican.
     */
    fun buscarCalificaciones(cuantos: Int = 60) {
        if (calificando || preferencias?.calificacionesComunidad == false) return
        val mes = 30L * 24 * 3_600_000
        val ahora = System.currentTimeMillis()
        val pendientes = juegos.filter { !it.esApp && (it.ratingsCheckedMs ?: 0L) < ahora - mes }
            .sortedByDescending { it.lastPlayedMs ?: 0L }.take(cuantos)
        if (pendientes.isEmpty()) return
        calificando = true
        alcance.launch {
            try {
                for (g in pendientes) {
                    Jugando.esperar()
                    val nuevo = calificacionesDe(g) ?: break // sin internet: se intenta en la próxima búsqueda
                    withContext(Dispatchers.Main) { juego(g.id)?.let { actualizar(it.conCalificaciones(nuevo)) } }
                    delay(300)
                }
            } finally {
                calificando = false
            }
        }
    }

    /** Al abrir la página de un juego: sus calificaciones (con OpenCritic si hay clave) y cuánto dura, si faltan. */
    fun completarFicha(id: String) {
        val g = juego(id) ?: return
        val p = preferencias
        if (p?.cuantoDura != false && g.hltbMainHours == null && g.estimatedHours == null && !g.esApp) buscarCuantoDura(id)
        if (p?.calificacionesComunidad == false || g.esApp) return
        val claveOc = AlmacenClaves.cargar()[ServicioClave.OpenCritic]?.valor.orEmpty()
        val faltaOc = claveOc.isNotBlank() && g.openCriticScore == null
        if (g.ratingsCheckedMs != null && !faltaOc) return
        alcance.launch {
            val nuevo = calificacionesDe(g, if (faltaOc) claveOc else "") ?: return@launch
            withContext(Dispatchers.Main) { juego(id)?.let { actualizar(it.conCalificaciones(nuevo)) } }
        }
    }

    /** Lo que se supo de [g] (null si no hubo internet). OpenCritic solo con [claveOpenCritic]. */
    private fun calificacionesDe(g: Game, claveOpenCritic: String = ""): Calificaciones? {
        var sinRed = false
        fun <T> intentar(bloque: () -> T?): T? = try {
            bloque()
        } catch (e: java.io.IOException) {
            sinRed = true
            null
        } catch (e: Exception) {
            null // una respuesta rara: no hay dato de esa fuente
        }
        val idSteam = g.steamAppId?.takeIf { it.isNotBlank() }
            ?: g.sourceId.takeIf { g.source == GameSource.STEAM && it.isNotEmpty() && it.all(Char::isDigit) }
            ?: intentar { SteamStoreArtwork.search(g.title).firstOrNull { HowLongToBeat.similarity(it.name, g.title) >= 0.8 }?.id }
        val steam = idSteam?.let { id -> intentar { SteamReviews.fetch(id) } }
        val gog = intentar { GogRatings.fetch(g.title) }
        val oc = if (claveOpenCritic.isNotBlank()) intentar { OpenCriticRatings.fetch(g.title, claveOpenCritic) } else null
        if (sinRed && steam == null && gog == null && oc == null) return null
        return Calificaciones(steam?.percent, steam?.total, gog, oc, idSteam)
    }

    /** Agrega un programa a mano («Agregar juegos»); [esJuego] marca los juegos (los descargados con AIO) para que no salgan como «App». */
    fun agregar(nombre: String, exe: Path, argumentos: String = "", esJuego: Boolean = false): Game {
        val ahora = System.currentTimeMillis()
        val g = Game(
            id = Game.idFor(GameSource.MANUAL, "${exe.toString().lowercase()}"),
            source = GameSource.MANUAL,
            sourceId = exe.toString(),
            title = nombre,
            installed = true,
            installDir = exe.parent?.toString(),
            exePath = exe.toString(),
            launchArgs = argumentos,
            tags = if (esJuego) listOf(ETIQUETA_JUEGO) else emptyList(),
            addedMs = ahora,
            userEdited = setOf(Game.FIELD_TITLE, Game.FIELD_EXE, Game.FIELD_ARGS),
        )
        juegos = juegos.filterNot { it.id == g.id } + g
        guardar()
        buscarPortadaSiFalta(g)
        return g
    }

    // ───────────── Portadas ─────────────

    /** Lo que se busca en internet para un juego (las pruebas ponen el suyo). null: no se encontró; lanza IOException si no hubo red. */
    internal var buscadorArte: (Game, String) -> Pair<GameArtwork, String?>? = ::buscarArte

    /** Las carátulas de consola, con sus listas de nombres guardadas en Manifiestos. */
    internal val arteConsolas = com.aio.juegos.motor.ArteConsolas({ carpetas.manifests.resolve("consolas").toFile() })

    private val cola = ColaArte(alcance, { id -> juego(id) }, { g -> buscadorArte(g, AlmacenClaves.cargar()[ServicioClave.SteamGridDB]?.valor.orEmpty()) }, ::ponerHalladas) { carpetas.manifests.resolve("arte-buscado.json") }

    /** Los que se están viendo van primero. */
    fun priorizarPortadas(ids: List<String>) = cola.priorizar(ids)

    /** Portadas de todos los que no tienen: unas pocas a la vez, primero lo que se ve y lo que más juegas. */
    fun buscarPortadas(nuevos: List<String> = emptyList()) {
        if (!arteEnLinea) return
        val faltan = juegos.filter { !it.hidden && (it.artwork.cover == null || it.id in nuevos) }.sortedByDescending { it.lastPlayedMs ?: 0L }
        cola.agregar(faltan.filter { it.artwork.cover == null || it.artwork.hero == null })
    }

    /** Portada, fondo y logo de [g], si le faltan. */
    fun buscarPortadaSiFalta(g: Game) {
        if (arteEnLinea && (g.artwork.cover == null || g.artwork.hero == null)) cola.agregar(listOf(g), yaMismo = true)
    }

    /** Varias a la vez: la biblioteca se vuelve a dibujar y a guardar una sola vez. */
    private fun ponerHalladas(l: Map<String, Pair<GameArtwork, String?>>) {
        juegos = juegos.map { g -> l[g.id]?.let { (arte, idSteam) -> g.copy(artwork = g.artwork.orFrom(arte), steamAppId = g.steamAppId ?: idSteam) } ?: g }
        guardar()
    }

    /**
     * Pone en el juego la imagen que elegiste (portada, fondo o logo): la baja a la carpeta de Portadas (así se ve sin
     * conexión y en toda AIO) y la marca como tuya, para que una nueva búsqueda no la cambie. Devuelve el error o null.
     * Aunque se salga de su página a la mitad, termina de guardarse.
     */
    suspend fun ponerImagen(id: String, c: ImagenCandidata): String? = withContext(kotlinx.coroutines.NonCancellable) { guardarImagen(id, c) }

    private suspend fun guardarImagen(id: String, c: ImagenCandidata): String? {
        val almacen = com.aio.juegos.motor.ArtworkStore(carpetas.artwork)
        val ref = try {
            withContext(Dispatchers.IO) { GuardarImagen.guardar(c, id, CalidadImagen.Buena, almacen) }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            return "No se pudo descargar esa imagen. Revisa tu internet y vuelve a intentar."
        }
        val antes = juego(id) ?: return "Ese juego ya no está en tu biblioteca."
        actualizar(antes.conImagenes(mapOf(c.tipo to ref)))
        // la que se había elegido antes ya no se usa: no se acumulan
        val vieja = antes.artwork[c.tipo.clase()]?.takeIf { !it.isRemote && it.location != ref.location } ?: return null
        withContext(Dispatchers.IO) {
            runCatching { Path.of(vieja.location).takeIf { it.startsWith(almacen.dirFor(id)) }?.let(Files::deleteIfExists) }
        }
        return null
    }

    /**
     * El arte de [g] sin preguntar: Steam, SteamGridDB (con tu clave), las otras tiendas y, para lo que no vende ninguna (juegos
     * de consola recompilados, ports de fans), las carátulas de consola, IGDB (con tu clave) y Wikipedia. Lanza IOException si no
     * se encontró y alguna no contestó: se intenta otra vez luego.
     */
    private fun buscarArte(g: Game, claveSgdb: String): Pair<GameArtwork, String?>? {
        var sinRed: java.io.IOException? = null
        fun <T> intentar(bloque: () -> T?): T? = try { bloque() } catch (e: com.aio.juegos.motor.HttpException) { if (e.status !in 400..499) sinRed = e; null } catch (e: java.io.IOException) { sinRed = e; null } catch (e: Exception) { null }
        val idSteam = g.steamAppId ?: intentar { SteamStoreArtwork.search(g.title).firstOrNull { com.aio.juegos.motor.MismoJuego.es(it.name, g.title) }?.id }
        val p = preferencias
        val animadas = p?.portadasAnimadas ?: true
        val sgdb = claveSgdb.takeIf { it.isNotBlank() }?.let { SteamGridDb(it) }
        val idSgdb = sgdb?.let { s -> intentar { idSteam?.let { s.gameIdForSteamApp(it) } ?: s.search(g.title).firstOrNull { com.aio.juegos.motor.LecturaLibretro.nota(it.name, g.title) >= 2 }?.id } }
        // «Descargar portadas animadas»: la portada animada de SteamGridDB (si hay) en lugar de la fija
        val animada = if (animadas && sgdb != null && idSgdb != null) {
            intentar { sgdb.artwork(idSgdb, ArtworkKind.COVER, animated = true).firstOrNull { it.mediaType == MediaType.ANIMATED } }
                ?.let { ArtworkRef(it.url, it.mediaType) }
        } else null
        fun deSgdb(): GameArtwork? {
            if (sgdb == null || idSgdb == null) return null
            fun primera(k: ArtworkKind) = intentar { sgdb.artwork(idSgdb, k, animated = false).firstOrNull() }?.let { ArtworkRef(it.url, it.mediaType) }
            return GameArtwork(cover = primera(ArtworkKind.COVER), hero = primera(ArtworkKind.HERO), logo = primera(ArtworkKind.LOGO)).takeIf { it.cover != null }
        }
        fun ref(i: com.aio.juegos.motor.ImagenTienda?) = i?.let { ArtworkRef(it.url, MediaType.IMAGE) }
        fun de(a: com.aio.juegos.motor.ArteDeTienda?) = a?.takeIf { it.portadas.isNotEmpty() }?.let { GameArtwork(cover = ref(it.portadas.first()), hero = ref((it.fondos + it.capturas).firstOrNull()), logo = ref(it.logos.firstOrNull())) }
        fun deConsola(): GameArtwork? = de(intentar { arteConsolas.segura(g.title, com.aio.juegos.motor.pistasDe(g)) })
        fun segura(l: List<Pair<com.aio.juegos.motor.ArteDeTienda, Int>>?) = l?.firstOrNull { it.second == 3 }?.first ?: l?.filter { it.second == 2 }?.distinctBy { it.first.nombre }?.singleOrNull()?.first
        val arte = if (idSteam != null) SteamLibrary.defaultArtwork(idSteam)
        else deSgdb() ?: deOtrasTiendas(g) { intentar(it) } ?: deConsola()
            ?: de(segura(AlmacenClaves.cargar()[ServicioClave.Igdb]?.valor?.takeIf { it.isNotBlank() }?.let { k -> intentar { com.aio.juegos.motor.ArteIgdb.buscar(g.title, k) } }))
            ?: de(segura(intentar { com.aio.juegos.motor.ArteWikipedia.buscar(g.title) }))
            ?: run { sinRed?.let { throw it }; return null }
        return (if (animada != null) arte.copy(cover = animada) else arte) to idSteam
    }

    /** El arte de un juego que no está en Steam: de su propia tienda y, si no, de la primera que lo tenga. */
    private fun deOtrasTiendas(g: Game, intentar: (() -> com.aio.juegos.motor.ArteDeTienda?) -> com.aio.juegos.motor.ArteDeTienda?): GameArtwork? {
        val tiendas = listOf<Pair<GameSource, () -> com.aio.juegos.motor.ArteDeTienda?>>(
            GameSource.GOG to { com.aio.juegos.motor.ArteTiendas.gog(g.title, g.sourceId.takeIf { g.source == GameSource.GOG }) },
            GameSource.EPIC to { com.aio.juegos.motor.ArteTiendas.epic(g.title, com.aio.juegos.motor.ArteTiendas.espacioEpic(g).takeIf { g.source == GameSource.EPIC }) },
            GameSource.XBOX to { com.aio.juegos.motor.ArteTiendas.xbox(g.title) },
        ).sortedBy { it.first != g.source }
        for ((_, buscar) in tiendas) {
            val a = intentar(buscar) ?: continue
            if (a.portadas.isEmpty()) continue
            fun ref(l: List<com.aio.juegos.motor.ImagenTienda>) = l.firstOrNull()?.let { ArtworkRef(it.url, MediaType.IMAGE) }
            return GameArtwork(cover = ref(a.portadas), hero = ref(a.fondos + a.capturas), logo = ref(a.logos))
        }
        return null
    }

    // ───────────── Jugar ─────────────

    fun jugar(id: String) {
        val g = juego(id) ?: return
        if (g.id in abiertos) {
            alVolverAlJuego(g.id)
            alcance.launch { SystemActions.focusProcessWindow(monitor.pidsOf(g.id)) }
            return
        }
        abriendo = g.id
        lanzado = g.id to System.currentTimeMillis()
        alcance.launch {
            val r = GameLauncher.launch(g)
            withContext(Dispatchers.Main) {
                when (r) {
                    is LaunchResult.Started -> {
                        monitor.expect(g.id)
                        // sin carpeta propia, el juego se reconoce por el nombre de su ejecutable
                        val exe = g.exePath?.let { runCatching { Path.of(it).fileName.toString() }.getOrNull() }
                        if (g.processNames.isEmpty() && !GameProcesses.isTrackableDir(g.installDir) && exe != null) {
                            juego(g.id)?.let { actualizar(it.copy(processNames = listOf(exe))) }
                        }
                        // si nunca aparece un proceso (p. ej. el launcher pide iniciar sesión) deja de decir «abriendo»
                        delay(45_000)
                        if (abriendo == g.id) abriendo = null
                    }
                    is LaunchResult.Failed -> {
                        abriendo = null
                        error = r.message
                    }
                }
            }
        }
    }

    fun instalar(id: String) {
        val g = juego(id) ?: return
        alcance.launch {
            val r = GameLauncher.install(g)
            if (r is LaunchResult.Failed) withContext(Dispatchers.Main) { error = r.message }
        }
    }

    /** ¿Se busca en internet el arte que falta? (en las pruebas, no). */
    var arteEnLinea = true

    /** Configuración › Juegos (la pone quien crea el motor; sin ella, lo de fábrica). */
    var preferencias: PreferenciasJuegos? = null

    /**
     * Al aparecer el proceso de un juego (para que AIO se aparte, según «Mientras juegas»).
     */
    var alAbrirJuego: (com.aio.app.JuegoAbierto) -> Unit = {}

    /** «Jugar» en un juego que ya está abierto. */
    var alVolverAlJuego: (id: String) -> Unit = {}

    /** Al cerrarse un juego (para volver a AIO). */
    var alCerrarJuego: (id: String) -> Unit = {}

    /** El atajo que AIO envía a Lossless Scaling («ctrl+alt+s»; lo pone Configuración). */
    var atajoLossless: () -> String = { "ctrl+alt+s" }

    /**
     * Con «Activar al abrir el juego»: abre Lossless Scaling si no está abierto (solo si está instalado), espera a que
     * el juego esté al frente y le manda el atajo. Si no está instalado, lo avisa.
     */
    private fun activarLossless(g: Game) {
        if (!com.aio.reproduccion.LosslessScaling.compatible) return
        alcance.launch {
            // el mismo Lossless Scaling que usa Cine (60 FPS en el reproductor)
            com.aio.reproduccion.LosslessScaling.asegurarAbierto()?.let { e ->
                withContext(Dispatchers.Main) { error = e }
                return@launch
            }
            // que la ventana del juego ya esté lista y al frente
            delay(4_000)
            if (g.id !in abiertos) return@launch
            SystemActions.focusProcessWindow(monitor.pidsOf(g.id))
            delay(400)
            if (!com.aio.reproduccion.LosslessScaling.enviarAtajo(atajoLossless())) {
                withContext(Dispatchers.Main) { error = com.aio.reproduccion.LosslessScaling.SinAtajo }
            }
        }
    }

    /** El último que se abrió con Jugar y cuándo: una tienda puede tardar minutos (actualizarlo, iniciar sesión) en abrirlo de verdad. */
    private var lanzado: Pair<String, Long>? = null

    private fun alEmpezar(g: Game) {
        abiertos = abiertos + g.id
        val desdeAio = abriendo == g.id || lanzado?.let { (id, ms) -> id == g.id && System.currentTimeMillis() - ms < 10 * 60_000L } == true
        if (abriendo == g.id) abriendo = null
        alAbrirJuego(com.aio.app.JuegoAbierto(g.id, desdeAio, esJuego = !g.esApp, yaEstaba = g.id in monitor.runningBefore && !desdeAio))
        val actual = juego(g.id) ?: return
        if (actual.losslessOnLaunch) activarLossless(actual)
        val estado = if (actual.status == CompletionStatus.NOT_PLAYED || actual.status == CompletionStatus.PLAN_TO_PLAY) CompletionStatus.PLAYING else actual.status
        actualizar(actual.copy(lastPlayedMs = System.currentTimeMillis(), status = estado))
    }

    private fun alTerminar(g: Game, s: PlaySession) {
        abiertos = abiertos - g.id
        // antes que nada: aunque ya no esté en la biblioteca, AIO tiene que volver
        alCerrarJuego(g.id)
        val actual = juego(g.id) ?: return
        // «Contar horas al jugar desde AIO» apagado: la sesión no se guarda
        if (s.minutes >= 1 && preferencias?.contarHoras != false) {
            sesiones = sesiones + s
            actualizar(actual.copy(trackedMinutes = actual.trackedMinutes + s.minutes, lastPlayedMs = s.endMs))
            if (actual.hltbMainHours == null && actual.estimatedHours == null && preferencias?.cuantoDura != false) buscarCuantoDura(actual.id)
        } else {
            guardar()
        }
    }

    /** Cuánto dura (HowLongToBeat): historia, historia + extras y 100 %. */
    fun buscarCuantoDura(id: String) {
        val g = juego(id) ?: return
        alcance.launch {
            val r = runCatching { HowLongToBeat.lookup(g.title) }.getOrNull() ?: return@launch
            withContext(Dispatchers.Main) {
                juego(id)?.let { actualizar(it.copy(hltbMainHours = r.mainHours, hltbExtraHours = r.extraHours, hltbCompletionistHours = r.completionistHours)) }
            }
        }
    }

    // ───────────── Guardado ─────────────

    private var guardando: kotlinx.coroutines.Job? = null

    /** Junta los cambios seguidos (las portadas llegan de a muchas): la biblioteca entera se escribe una vez, no una por cambio. */
    private fun guardar() {
        if (guardando?.isActive == true) return
        guardando = alcance.launch {
            delay(EsperaGuardarMs)
            val (g, s) = withContext(Dispatchers.Main) { guardando = null; juegos to sesiones }
            base?.saveGames(g); base?.saveSessions(s)
        }
    }

    private fun guardarYa() {
        runCatching { base?.saveGames(juegos); base?.saveSessions(sesiones) }
    }

    private val archivoNombres: Path get() = carpetas.manifests.resolve("steam-names.json")

    private fun leerNombresSteam() {
        runCatching {
            val json = JSONObject(Files.readString(archivoNombres))
            json.keys().forEach { k -> val e = json.getJSONObject(k); nombresSteam[k] = e.getString("name") to e.optString("type", "game") }
        }
    }

    private fun guardarNombresSteam() {
        runCatching {
            val json = JSONObject()
            nombresSteam.forEach { (id, p) -> json.put(id, JSONObject().put("name", p.first).put("type", p.second)) }
            Files.writeString(archivoNombres, json.toString())
        }
    }

    private fun enUi(bloque: () -> Unit) {
        alcance.launch(Dispatchers.Main) { bloque() }
    }
}

// ───────────── De la biblioteca a lo que dibujan las pantallas ─────────────

private const val EsperaGuardarMs = 400L

/** Sin las imágenes que AIO encontró sola (las que elegiste se quedan) ni la app de Steam que se dedujo por el nombre. */
internal fun Game.sinArteHallado(): Game {
    var a = artwork
    for (k in ArtworkKind.entries) if (!isEdited(Game.artworkField(k))) a = a.with(k, null)
    return copy(artwork = a, steamAppId = steamAppId.takeIf { source == GameSource.STEAM }, animatedCheckedMs = null)
}

/** Colores de las portadas sin imagen (los de las ilustraciones). */
private val ColoresPortada = listOf(
    0xFF7A2E2E, 0xFF2E4A7A, 0xFF3D2E7A, 0xFF2E6B5A, 0xFF7A5A2E, 0xFF4A4F5C,
    0xFF2E5F7A, 0xFF6B2E5A, 0xFF5A6B2E, 0xFF2F6E3B, 0xFF6B4F2E,
).map { Color(it) }

/** Un color fijo por juego (el mismo cada vez). */
fun colorDe(id: String): Color = ColoresPortada[Math.floorMod(id.hashCode(), ColoresPortada.size)]

internal fun tiendaDe(s: GameSource): Tienda = when (s) {
    GameSource.STEAM -> Tienda.Steam
    GameSource.EPIC -> Tienda.Epic
    GameSource.GOG -> Tienda.Gog
    GameSource.AMAZON -> Tienda.Amazon
    GameSource.UBISOFT -> Tienda.Ubisoft
    GameSource.EA -> Tienda.Ea
    GameSource.BATTLENET -> Tienda.BattleNet
    GameSource.XBOX -> Tienda.Xbox
    GameSource.RECOMP, GameSource.INSTALLED, GameSource.MANUAL -> Tienda.Aplicacion
}

/** Categorías del filtro a partir de los géneros y etiquetas (en inglés o español). */
internal fun categoriasDe(g: Game): Set<Categoria> {
    val t = (g.genres + g.tags).joinToString("|").lowercase()
    return buildSet {
        if ("action" in t || "acción" in t || "accion" in t) add(Categoria.Accion)
        if ("shooter" in t || "fps" in t || "disparos" in t) add(Categoria.Shooter)
        if ("racing" in t || "carreras" in t || "driving" in t) add(Categoria.Carreras)
        if ("rpg" in t || "role-playing" in t || "rol" in t) add(Categoria.Rpg)
        if ("open world" in t || "mundo abierto" in t) add(Categoria.MundoAbierto)
        if ("co-op" in t || "coop" in t || "cooperativ" in t) add(Categoria.Cooperativo)
        if ("indie" in t) add(Categoria.Indie)
    }
}

/** Calificaciones encontradas para un juego (null: no hay de esa fuente). */
internal data class Calificaciones(val steam: Int?, val resenas: Int?, val gog: Float?, val openCritic: Int?, val idSteam: String? = null)

/** El juego con las calificaciones nuevas; lo que no se encontró esta vez se conserva. */
internal fun Game.conCalificaciones(c: Calificaciones, ahora: Long = System.currentTimeMillis()): Game = copy(
    communityPercent = c.steam ?: communityPercent,
    communityReviews = c.resenas ?: communityReviews,
    gogRating = c.gog ?: gogRating,
    openCriticScore = c.openCritic ?: openCriticScore,
    steamAppId = steamAppId ?: c.idSteam,
    ratingsCheckedMs = ahora,
)

/** Etiqueta de los juegos agregados por AIO (los descargados): cuentan como juegos, no como apps. */
internal const val ETIQUETA_JUEGO = "aio:juego"

/** Programas agregados a mano o instalados que no son juegos: la portada dice «App» y no cuentan en las estadísticas. */
internal val Game.esApp: Boolean get() = source == GameSource.MANUAL && ETIQUETA_JUEGO !in tags

/** [horas]: de dónde salen las horas («Horas jugadas» en Configuración › Juegos). */
internal fun Game.aBiblioteca(horas: HorasJugadas = HorasJugadas.Combinar, amigos: List<AmigoJuego> = emptyList()): JuegoBiblioteca = JuegoBiblioteca(
    id = id,
    nombre = title,
    tienda = tiendaDe(source),
    color = colorDe(id),
    minutos = when (horas) {
        HorasJugadas.Combinar -> playtimeMinutes
        HorasJugadas.SoloTiendas -> importedMinutes
        HorasJugadas.SoloAio -> trackedMinutes
    },
    esApp = esApp,
    instalado = installed,
    favorito = favorite,
    categorias = categoriasDe(this),
    amigos = amigos,
    calificacionSteam = communityPercent,
    calificacionGog = gogRating,
    calificacionOpenCritic = openCriticScore,
    miCalificacion = userRating,
    agregado = addedMs,
    ultimaVez = lastPlayedMs,
    portada = artwork.cover?.location,
    faltanHoras = remainingHours?.takeIf { it >= 1 },
    oculto = ocultoDelInicio,
    saga = tags.firstOrNull { it.startsWith("saga:") }?.removePrefix("saga:")?.trim()?.takeIf { it.isNotEmpty() },
    fondo = artwork.hero?.location,
    logo = artwork.logo?.location,
    tamanoBytes = sizeBytes?.takeIf { it > 0 },
)

/** No sale en el Inicio: lo quitaste de ahí o estaba escondido de toda la app desde antes. */
internal val Game.ocultoDelInicio: Boolean get() = hiddenFromHome || hidden

/** Lo que se espera al abrir AIO antes de ver las tiendas: esos segundos son para lo que se está usando. */
private const val EsperaTiendasMs = 8_000L

/** Cada cuánto se buscan juegos en las tiendas aunque no se note ningún cambio. */
private const val CadaCuantoTiendasMs = 12 * 3_600_000L

/** ¿Hay que buscar? [ultima]: «cuándo|huella» de la última vez; vacía: nunca. */
internal fun tocaBuscar(ultima: String, huella: String, ahora: Long): Boolean {
    val cuando = ultima.substringBefore('|').toLongOrNull() ?: return true
    return ahora - cuando !in 0 until CadaCuantoTiendasMs || ultima.substringAfter('|', "") != huella
}

/** Cambia al instalar o quitar un juego de Steam o Epic: la fecha de las carpetas donde los anotan. Leerlas no cuesta nada. */
private fun huellaDeTiendas(): String = runCatching {
    val steam = SteamLibrary.findRoot()?.let { SteamLibrary.libraryFolders(it) }.orEmpty()
    val epic = System.getenv("ProgramData")?.let { Path.of(it, "Epic", "EpicGamesLauncher", "Data", "Manifests") }
    (steam + listOfNotNull(epic)).joinToString(",") { d -> runCatching { Files.getLastModifiedTime(d).toMillis() }.getOrDefault(0L).toString() }
}.getOrDefault("")
