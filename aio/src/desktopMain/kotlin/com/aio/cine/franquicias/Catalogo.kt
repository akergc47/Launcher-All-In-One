package com.aio.cine.franquicias

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.aio.cine.HistorialCine
import com.aio.cine.MotorCine
import com.aio.datos.Rutas
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/*
 * Mapas de sagas (Inicio de Cine). Las sagas son las de Doomsday (tjklint/jellyfin-doomsday, GPL-3.0) que trae Nuvio One,
 * más las de series que agrega AIO (resources/aio/franquicias/sagas-propias.json) y, con una clave de TMDB, las colecciones
 * de películas de TMDB de la lista [MasSagas]. Las fuentes para verlas son las de tus complementos: la saga solo acomoda.
 *
 * Lo visto: solo cuenta lo que se vio después de la primera vez que se abrió esto ([CatalogoFranquicias.inicio]). Lo de antes
 * no se lee, así que cada saga empieza en blanco y se sigue desde que empiezas a verla.
 */

/** Lo que eligió el usuario: la ruta de cada saga. */
@Immutable
data class EleccionesSagas(val rutas: Map<String, String> = emptyMap())

/** Todo con lo que se dibujan los mapas. */
@Immutable
data class EstadoSagas(
    val packs: List<FranchisePack>,
    val elecciones: EleccionesSagas,
    val visto: WatchedSnapshot,
    /** Episodios por temporada de cada serie, por su id de contenido. */
    val conteos: Map<String, Map<Int, Int>>,
) {
    fun pack(id: String): FranchisePack? = packs.firstOrNull { it.id == id }
    fun ruta(p: FranchisePack): FranchiseRoute = p.route(elecciones.rutas[p.id])
    fun paradas(p: FranchisePack, r: FranchiseRoute = ruta(p)): List<FranchiseStop> =
        p.nodesOf(r).map { FranchiseProgress.resolve(it, visto, conteos[it.contentId]) }

    fun portada(p: FranchisePack): PortadaSaga {
        val r = ruta(p)
        val s = paradas(p, r)
        return PortadaSaga(p, r, s, s.count { it.isWatched })
    }

    /** Las de la fila: las que vas viendo primero, luego las de la app por popularidad y al final las de TMDB. */
    fun portadas(): List<PortadaSaga> = packs.map(::portada).sortedWith(
        compareByDescending<PortadaSaga> { it.enCurso }.thenBy { it.pack.origen.ordinal }.thenByDescending { it.pack.popularity },
    )
}

@Immutable
data class PortadaSaga(val pack: FranchisePack, val ruta: FranchiseRoute, val paradas: List<FranchiseStop>, val vistas: Int) {
    val enCurso: Boolean = vistas < paradas.size && (vistas > 0 || paradas.any { it.status == StopStatus.IN_PROGRESS })
    val siguiente: FranchiseStop? = FranchiseProgress.nextUp(paradas)
    val parte: Float get() = if (paradas.isEmpty()) 0f else vistas.toFloat() / paradas.size
}

/** Las sagas de películas que se buscan en las colecciones de TMDB (con clave). Las que ya están arriba se saltan solas. */
internal val MasSagas = listOf(
    "Toy Story", "Pirates of the Caribbean", "Shrek", "The Godfather", "Back to the Future", "The Terminator", "Die Hard",
    "The Bourne", "Lethal Weapon", "Rambo", "Planet of the Apes (Reboot)", "Ocean's", "The Hangover", "Saw", "Scream", "Halloween",
    "Insidious", "Paranormal Activity", "Resident Evil", "Underworld", "Blade", "Kill Bill", "Bad Boys", "Rush Hour",
    "Night at the Museum", "Cars", "Finding Nemo", "The Incredibles", "Frozen", "Despicable Me", "Minions", "Ice Age", "Madagascar",
    "Kung Fu Panda", "How to Train Your Dragon", "Hotel Transylvania", "Taken", "The Expendables", "Kingsman", "Jumanji",
    "Men in Black", "Ghostbusters", "The Mummy", "Child's Play", "A Nightmare on Elm Street", "Friday the 13th",
    "The Texas Chainsaw Massacre", "The Purge", "Sherlock Holmes", "Now You See Me", "Divergent", "The Maze Runner",
    "The Chronicles of Narnia", "Twilight", "Deadpool", "Spider-Man", "The Amazing Spider-Man", "The Dark Knight", "Venom",
    "Dune", "Avatar", "Pitch Perfect", "Home Alone", "The Karate Kid", "Beverly Hills Cop", "Top Gun", "Jaws", "It", "The Ring",
    "Sonic the Hedgehog", "The Lion King", "Tron", "Meet the Parents", "Paddington", "The Equalizer", "Creed", "Puss in Boots",
)

/** Las sagas y lo que se guarda de ellas. Se lee la primera vez que se pide (en el Inicio de Cine), fuera de la interfaz. */
object CatalogoFranquicias {
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val carpeta: File get() = File(Rutas.datos, "franquicias")
    private val archivoEstado: File get() = File(carpeta, "estado.json")
    private val archivoTmdb: File get() = File(carpeta, "tmdb.json")
    private val archivoConteos: File get() = File(carpeta, "conteos.json")
    private val archivoCaras: File get() = File(carpeta, "caras.json")

    /** Las de la app; null hasta leerlas. */
    var propias by mutableStateOf<List<FranchisePack>?>(null)
        private set
    /** Las de TMDB ya armadas. */
    var deTmdb by mutableStateOf<List<FranchisePack>>(emptyList())
        private set
    var elecciones by mutableStateOf(EleccionesSagas())
        private set
    /** Desde cuándo se cuenta lo visto (la primera vez que se leyó esto). */
    var inicio by mutableStateOf(Long.MAX_VALUE)
        private set
    val conteos = mutableStateMapOf<String, Map<Int, Int>>()
    /** Foto de cada actor (por [claveCara]); vacía cuando se buscó y no hay. */
    val caras = mutableStateMapOf<String, String>()

    private var empezado = false
    private val candado = Mutex()

    fun empezar(motor: MotorCine) {
        if (empezado) return
        empezado = true
        alcance.launch {
            leerGuardado()
            propias = leerPacks()
            // las de TMDB, despacio y una vez: lo que ya se buscó se queda en el disco
            delay(4_000)
            armarTmdb(motor)
        }
    }

    // ───────────── las de la app ─────────────

    private fun recurso(nombre: String): String? =
        CatalogoFranquicias::class.java.getResourceAsStream("/aio/franquicias/$nombre")?.use { it.readBytes().toString(Charsets.UTF_8) }

    private fun leerPacks(): List<FranchisePack> {
        val lista = ArrayList<FranchisePack>()
        for (archivo in listOf("packs.json", "sagas-propias.json")) runCatching {
            val a = JSONObject(recurso(archivo) ?: return@runCatching).getJSONArray("packs")
            for (i in 0 until a.length()) FranchisePackParser.parse(a.getJSONObject(i))?.let { p -> if (lista.none { it.id == p.id }) lista += p }
        }
        return lista
    }

    // ───────────── lo guardado ─────────────

    private fun leerGuardado() {
        carpeta.mkdirs()
        val o = runCatching { JSONObject(archivoEstado.readText()) }.getOrNull()
        val desde = o?.optLong("inicio")?.takeIf { it > 0 }
        inicio = desde ?: System.currentTimeMillis()
        elecciones = EleccionesSagas(o?.optJSONObject("rutas")?.let { m -> m.keys().asSequence().associateWith { m.getString(it) } }.orEmpty())
        if (desde == null) guardarEstado()
        runCatching {
            val c = JSONObject(archivoConteos.readText())
            c.keys().forEach { id -> val t = c.getJSONObject(id); conteos[id] = t.keys().asSequence().associate { it.toInt() to t.getInt(it) } }
        }
        runCatching { val c = JSONObject(archivoCaras.readText()); c.keys().forEach { caras[it] = c.getString(it) } }
    }

    private fun guardarEstado() {
        runCatching {
            carpeta.mkdirs()
            escribir(archivoEstado, JSONObject().put("inicio", inicio).put("rutas", JSONObject(elecciones.rutas)).toString())
        }
    }

    private fun escribir(f: File, texto: String) {
        val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.writeText(texto)
        if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
    }

    fun elegirRuta(pack: String, ruta: String) {
        elecciones = elecciones.copy(rutas = elecciones.rutas + (pack to ruta))
        alcance.launch { guardarEstado() }
    }

    // ───────────── lo visto ─────────────

    /** Lo visto desde [inicio], como lo pide el cálculo de cada parada. */
    fun visto(h: HistorialCine, desde: Long): WatchedSnapshot {
        val movies = HashSet<String>()
        val started = HashMap<String, Float>()
        val episodes = HashMap<String, MutableSet<Pair<Int, Int>>>()
        val startedEpisodes = HashMap<String, MutableSet<Pair<Int, Int>>>()
        for (m in h.marcas) {
            if (m.enMs < desde) continue
            val s = m.temporada
            val e = m.episodio
            if (s != null && e != null) {
                if (m.terminado) episodes.getOrPut(m.id) { HashSet() } += s to e
                else if (m.fraccion > 0.01f) startedEpisodes.getOrPut(m.id) { HashSet() } += s to e
            } else if (m.terminado) movies += m.id
            else if (m.fraccion > 0.01f) started[m.id] = maxOf(started[m.id] ?: 0f, m.fraccion)
        }
        return WatchedSnapshot(movies, started - movies, episodes, startedEpisodes)
    }

    // ───────────── episodios y caras ─────────────

    private val pedidos = HashSet<String>()

    /** Episodios por temporada de las series que ya empezaste y de las que hace falta saberlo. */
    fun pedirConteos(motor: MotorCine, estado: EstadoSagas) {
        val faltan = estado.packs.asSequence().flatMap { it.nodes.asSequence() }
            .filter { n -> n.tv && n.episodeTo == null && n.contentId !in conteos && estado.visto.idsOf(n).any { id -> estado.visto.episodes[id].orEmpty().isNotEmpty() || estado.visto.startedEpisodes[id].orEmpty().isNotEmpty() } }
            .map { it.contentId }.distinct().filter { synchronized(pedidos) { pedidos.add("c:$it") } }.toList()
        if (faltan.isEmpty()) return
        alcance.launch {
            for (id in faltan) {
                val d = motor.datosParaSaga("series", id) ?: continue
                if (d.episodios.isNotEmpty()) conteos[id] = d.episodios.filterKeys { it > 0 }
            }
            runCatching {
                escribir(archivoConteos, JSONObject().apply { conteos.forEach { (id, t) -> put(id, JSONObject(t.mapKeys { it.key.toString() })) } }.toString())
            }
        }
    }

    fun claveCara(actor: String): String = actor.trim().lowercase()

    /** Las fotos de quienes presentan estas paradas, del reparto que dan tus complementos. */
    fun pedirCaras(motor: MotorCine, nodos: List<FranchiseNode>) {
        val faltan = nodos.filter { n -> n.introduces.any { it.image == null && it.actor.isNotBlank() && claveCara(it.actor) !in caras } }
            .distinctBy { it.contentId }.filter { synchronized(pedidos) { pedidos.add("r:${it.contentId}") } }
        if (faltan.isEmpty()) return
        alcance.launch {
            candado.withLock {
                for (n in faltan) {
                    val d = motor.datosParaSaga(n.contentType, n.contentId) ?: continue
                    val porNombre = d.reparto.mapNotNull { (nombre, foto) -> foto?.takeIf { it.isNotBlank() }?.let { claveCara(nombre) to it } }.toMap()
                    n.introduces.forEach { c -> val k = claveCara(c.actor); if (k !in caras) caras[k] = porNombre[k].orEmpty() }
                }
                runCatching { escribir(archivoCaras, JSONObject(caras.filterValues { it.isNotEmpty() }).toString()) }
            }
        }
    }

    // ───────────── TMDB ─────────────

    private suspend fun armarTmdb(motor: MotorCine) {
        if (!motor.tieneTmdb()) return
        val guardado = runCatching { JSONObject(archivoTmdb.readText()) }.getOrDefault(JSONObject())
        val propiasAhora = propias.orEmpty()
        // las películas que ya están en una saga de la app: una colección que las repite no se agrega
        val conocidos = propiasAhora.flatMap { p -> p.nodes.filter { !it.tv }.mapNotNull { it.tmdb } }.toHashSet()
        val hoy = System.currentTimeMillis()
        var cambio = false
        val armadas = ArrayList<FranchisePack>()
        for ((i, nombre) in MasSagas.withIndex()) {
            var e = guardado.optJSONObject(nombre)
            val viejo = e == null || hoy - e.optLong("en") > 30L * 86_400_000
            if (viejo) {
                delay(250)
                val s = motor.buscarSaga(nombre)
                val partes = s?.let { motor.partesDeSaga(it.id) }
                if (s != null && partes == null) continue // no se pudo leer: otra vez la próxima
                e = JSONObject().put("en", hoy)
                if (s != null && partes != null) {
                    e.put("id", s.id).put("nombre", s.nombre).put("poster", s.poster ?: "").put("fondo", s.fondo ?: "")
                    e.put("partes", JSONArray(partes.map { t -> JSONObject().put("id", t.id).put("nombre", t.nombre).put("anio", t.anio ?: "").put("poster", t.poster ?: "").put("fondo", t.fondo ?: "") }))
                }
                guardado.put(nombre, e)
                cambio = true
            }
            packDeTmdb(e!!, i)?.takeIf { p -> p.nodes.count { it.tmdb in conocidos } * 2 < p.nodes.size && armadas.none { it.id == p.id } }?.let { armadas += it; deTmdb = armadas.toList() }
        }
        if (cambio) runCatching { escribir(archivoTmdb, guardado.toString()) }
    }

    private val acentos = listOf(0xFFE5A100, 0xFF3FA7D6, 0xFFE4572E, 0xFF8E6CEF, 0xFF29BF8A, 0xFFE23E8A, 0xFF5B8DEF, 0xFFD9822B)
    private val emblemas = listOf("popcorn", "clapperboard", "drama-masks", "crystal-ball", "treasure-map", "hourglass")

    /** [idPack]: para una colección de la que no se sabe su id (la de una ficha); si no, «tmdb-» y su id. */
    internal fun packDeTmdb(e: JSONObject, orden: Int, idPack: String? = null): FranchisePack? {
        val id = e.optInt("id").takeIf { it > 0 } ?: idPack?.hashCode()?.let { it and 0x7FFFFFFF } ?: return null
        val nombre = nombreDeColeccion(e.optString("nombre")) ?: return null
        val a = e.optJSONArray("partes") ?: return null
        val nodos = (0 until a.length()).mapNotNull { k ->
            val t = a.getJSONObject(k)
            val tid = t.optString("id").removePrefix("tmdb:").toIntOrNull()
            val anio = t.optString("anio").take(4).toIntOrNull() ?: return@mapNotNull null
            FranchiseNode(
                key = "p${tid ?: k}", tmdb = tid, imdb = t.optString("id").takeIf { it.startsWith("tt") }, tv = false, title = t.optString("nombre"),
                year = anio, group = nombre, seasons = emptyList(), episodeFrom = null, episodeTo = null, introduces = emptyList(),
                poster = t.optString("poster").ifBlank { null }, fondo = t.optString("fondo").ifBlank { null },
            )
        }.filter { it.title.isNotBlank() && (it.tmdb != null || it.imdb != null) }.distinctBy { it.key }
        if (nodos.size < 2) return null
        return FranchisePack(
            id = idPack ?: "tmdb-$id", name = nombre, shortName = nombre, category = "other", popularity = 40 - orden / 4,
            accent = acentos[id % acentos.size].toInt(), emblem = emblemas[id % emblemas.size], nodes = nodos,
            routes = listOf(FranchiseRoute("release", "Release order", nodos.map { it.key })), finale = null,
            origen = OrigenSaga.Tmdb, poster = e.optString("poster").ifBlank { null }, fondo = e.optString("fondo").ifBlank { null },
        )
    }

    /** «Rambo - Colección», «Colección Rambo», «Rambo Collection» → «Rambo». */
    internal fun nombreDeColeccion(t: String?): String? = t?.trim()?.removeSuffix(" - Colección")?.removeSuffix(" (Colección)")
        ?.removeSuffix(" Collection")?.removeSuffix(" - Collection")?.removeSuffix(" - Coleccion")?.removePrefix("Colección ")?.trim()?.ifBlank { null }

    /** Una saga armada fuera de aquí (la colección de una ficha): queda entre las buscadas de esta sesión. */
    internal fun agregarBuscada(p: FranchisePack) { buscadas = (buscadas + p).distinctBy { it.id } }

    /** Todas, en el orden de la fila. */
    fun todas(): List<FranchisePack>? = propias?.let { p -> (p + deTmdb + buscadas).distinctBy { it.id } }

    // ───────────── Buscar ─────────────

    /** Las colecciones de TMDB que salieron al buscar (en esta sesión): se pueden abrir como cualquier saga. */
    var buscadas by mutableStateOf<List<FranchisePack>>(emptyList())
        private set

    private fun normal(t: String): String = java.text.Normalizer.normalize(t, java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()

    /** Las sagas que coinciden con lo buscado: por su nombre primero y luego por el de alguno de sus títulos. */
    fun coinciden(estado: EstadoSagas, texto: String): List<PortadaSaga> {
        val q = normal(texto)
        if (q.length < 2) return emptyList()
        val porNombre = ArrayList<FranchisePack>()
        val porTitulo = ArrayList<FranchisePack>()
        for (p in estado.packs) {
            val nombres = listOf(normal(p.name), normal(p.shortName))
            when {
                nombres.any { it.contains(q) || (it.length >= 4 && q.contains(it)) } -> porNombre += p
                q.length >= 3 && p.nodes.any { normal(it.title).contains(q) } -> porTitulo += p
            }
        }
        return (porNombre + porTitulo).map(estado::portada)
    }

    private val buscando = HashSet<String>()

    /** Con clave de TMDB: la colección de películas que se llame como lo buscado, armada como saga. */
    suspend fun buscarEnTmdb(motor: MotorCine, texto: String) {
        val q = texto.trim()
        if (q.length < 3 || !motor.tieneTmdb() || !synchronized(buscando) { buscando.add(q.lowercase()) }) return
        val s = motor.buscarSaga(q) ?: return
        if (todas().orEmpty().any { it.id == "tmdb-${s.id}" }) return
        val partes = motor.partesDeSaga(s.id) ?: run { synchronized(buscando) { buscando.remove(q.lowercase()) }; return }
        val e = JSONObject().put("id", s.id).put("nombre", s.nombre).put("poster", s.poster ?: "").put("fondo", s.fondo ?: "")
            .put("partes", JSONArray(partes.map { t -> JSONObject().put("id", t.id).put("nombre", t.nombre).put("anio", t.anio ?: "").put("poster", t.poster ?: "").put("fondo", t.fondo ?: "") }))
        val pack = packDeTmdb(e, 0) ?: return
        // si es la misma de una saga de la app (Matrix, Rocky…), basta con esa
        val conocidos = propias.orEmpty().flatMap { p -> p.nodes.filter { !it.tv }.mapNotNull { it.tmdb } }.toHashSet()
        if (pack.nodes.count { it.tmdb in conocidos } * 2 >= pack.nodes.size) return
        buscadas = (buscadas + pack).distinctBy { it.id }
    }
}

/** El estado de las sagas que siguen a Cine: lo visto, los conteos y lo elegido. null mientras no se lean. */
@Composable
internal fun rememberEstadoSagas(motor: MotorCine): EstadoSagas? {
    LaunchedEffect(motor) { CatalogoFranquicias.empezar(motor) }
    val packs = CatalogoFranquicias.todas() ?: return null
    val h = motor.historialVisto()
    val inicio = CatalogoFranquicias.inicio
    val elecciones = CatalogoFranquicias.elecciones
    val conteos = CatalogoFranquicias.conteos.toMap()
    val visto = remember(h, inicio) { CatalogoFranquicias.visto(h, inicio) }
    val estado = remember(packs, elecciones, visto, conteos) { EstadoSagas(packs, elecciones, visto, conteos) }
    LaunchedEffect(estado) { CatalogoFranquicias.pedirConteos(motor, estado) }
    return estado
}
