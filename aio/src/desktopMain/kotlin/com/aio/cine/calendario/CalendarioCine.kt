package com.aio.cine.calendario

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.aio.cine.FilaCine
import com.aio.cine.TituloCine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

/** Por qué no se pudo pedir algo a TMDB, TVmaze o Trakt. */
class FalloFuente(val motivo: MotivoFallo, detalle: String? = null) : Exception(detalle)

enum class MotivoFallo { SinConexion, ClaveRechazada, NoEncontrado, Otro }

/**
 * De dónde saca el Calendario sus fechas. composeApp las conecta con lo que ya tiene Nuvio (la clave de TMDB y la cuenta de
 * Trakt); las pruebas, con respuestas de mentira. Cada una devuelve el JSON o lanza [FalloFuente].
 */
interface FuentesCalendario {
    /** Hay clave de TMDB (la tuya o la que trae la compilación). */
    val hayTmdb: Boolean
    suspend fun tmdb(ruta: String, consulta: Map<String, String> = emptyMap()): String
    suspend fun tvmaze(ruta: String): String
    /** null: Trakt no está conectado. */
    suspend fun trakt(ruta: String): String?
    /** El id de TMDB de un título («tt…», «tmdb:…»); null si no lo tiene. */
    suspend fun idTmdb(id: String, serie: Boolean): Int?
    /** El de IMDb a partir del de TMDB. */
    suspend fun idImdb(tmdb: Int, serie: Boolean): String?
    /** Lo que entra solo al calendario: las series y películas de tu biblioteca y las series que estás viendo. */
    suspend fun automaticos(): List<Seguido>
}

/** Lo que agregaste al calendario y lo que quitaste de él (de lo que entra solo). Se guarda en AIO (cine-seguidos.json). */
class SeguidosCine(private val archivo: File?) {
    var agregados by mutableStateOf<List<Seguido>>(emptyList())
        private set
    /** Claves de lo que no quieres ver aunque esté en tu biblioteca. */
    var quitados by mutableStateOf<Set<String>>(emptySet())
        private set

    init {
        runCatching {
            val j = JSONObject(archivo!!.readText())
            agregados = j.optJSONArray("agregados").orEmptyObjetos().mapNotNull(::leerSeguido)
            quitados = j.optJSONArray("quitados")?.let { a -> (0 until a.length()).map { a.getString(it) }.toSet() } ?: emptySet()
        }
    }

    private fun guardar() {
        val f = archivo ?: return
        runCatching {
            f.parentFile?.mkdirs()
            f.writeText(JSONObject().put("agregados", JSONArray(agregados.map(::escribirSeguido))).put("quitados", JSONArray(quitados.toList())).toString(1))
        }
    }

    fun agregado(tipo: String, id: String): Boolean = agregados.any { it.es(tipo, id) }
    fun quitado(s: Seguido): Boolean = s.clave in quitados

    fun agregar(s: Seguido) {
        if (!agregado(s.tipoTitulo, s.id)) agregados = agregados + s.copy(origen = OrigenSeguido.Agregado)
        quitados = quitados - s.clave
        guardar()
    }

    fun quitar(tipo: String, id: String, tambienSolo: Boolean) {
        agregados = agregados.filterNot { it.es(tipo, id) }
        if (tambienSolo) quitados = quitados + "$tipo:$id"
        guardar()
    }

    /** Se supo su id de TMDB o de IMDb: se guarda para reconocerlo con cualquiera de los dos. */
    internal fun completar(l: List<Seguido>) {
        val nuevos = agregados.map { a -> l.firstOrNull { it.clave == a.clave }?.let { a.copy(tmdb = it.tmdb ?: a.tmdb, imdb = it.imdb ?: a.imdb, poster = it.poster ?: a.poster) } ?: a }
        if (nuevos != agregados) { agregados = nuevos; guardar() }
    }
}

/** Qué hay que decirle al usuario cuando el calendario no está completo. */
enum class ProblemaCalendario(val texto: String) {
    SinConexion("No se pudo actualizar: no hay conexión a internet."),
    SinClave("Sin una clave de TMDB no hay fechas de películas (y de las series, solo las que tiene TVmaze)."),
    ClaveRechazada("TMDB rechazó la clave. Revísala en Configuración › Cuentas y claves."),
    Fallo("Algunas fechas no se pudieron actualizar."),
}

/** Lo que muestra el Calendario ahora. */
data class DatosCalendario(
    val estrenos: List<Estreno> = emptyList(),
    /** Todo lo que se sigue (agregado, de la biblioteca, en curso o de Trakt), sin lo quitado. */
    val seguidos: List<Seguido> = emptyList(),
    /** Cuándo se actualizó (null: nunca). */
    val actualizado: Instant? = null,
    val cargando: Boolean = false,
    val problema: ProblemaCalendario? = null,
    val trakt: Boolean = false,
    /** Los que no tienen ninguna fecha en el periodo (se dice cuántos son). */
    val sinFecha: Int = 0,
)

/**
 * El calendario de estrenos de lo que sigues. Guarda el último (cine-calendario.json) para que el Inicio pueda avisar al abrir
 * AIO, sin esperar a internet. [ahora]: el reloj (las pruebas ponen el suyo). [pausaTvMazeMs]: cuánto hay entre una petición a
 * TVmaze y la siguiente (deja 20 cada 10 segundos).
 */
class CalendarioCine(
    private val fuentes: FuentesCalendario,
    val seguidos: SeguidosCine,
    private val archivo: File?,
    private val pausaTvMazeMs: Long = 550,
    val ahora: () -> Instant = Instant::now,
) {
    var datos by mutableStateOf(DatosCalendario())
        private set

    private val uno = Mutex()
    private val turnoTvMaze = Mutex()
    private var ultimaTvMaze = 0L
    private val turnoTmdb = Semaphore(6)
    /** Los ids de TVmaze ya encontrados (−1: no está); se guardan con el calendario. */
    private val idsTvMaze = HashMap<String, Int>()
    /** Lo que se seguía la última vez que se armó. */
    private var hechoCon: Set<String> = emptySet()

    init { leer() }

    val hoy: LocalDate get() = diaEnMexico(ahora())

    /** Los meses por los que se puede pasar: del anterior a tres después (o hasta el último con algo). */
    val meses: ClosedRange<YearMonth> get() {
        val m = YearMonth.from(hoy)
        val ultimo = datos.estrenos.maxOfOrNull { YearMonth.from(it.dia) } ?: m
        return m.minusMonths(1)..maxOf(m.plusMonths(3), ultimo)
    }

    /** ¿El título está en el calendario? (agregado por ti, o porque está en tu biblioteca, lo estás viendo o viene de Trakt). */
    fun sigue(tipo: String, id: String): Boolean = seguidos.agregado(tipo, id) || datos.seguidos.any { it.es(tipo, id) }

    /** «Seguir» de la ficha: lo agrega o lo quita (y lo quita aunque entre solo). true si quedó en el calendario. */
    fun alternar(t: TituloCine): Boolean {
        val tipo = if (t.esSerie) "series" else "movie"
        if (sigue(tipo, t.id)) {
            val solos = datos.seguidos.filter { it.es(tipo, t.id) && it.origen != OrigenSeguido.Agregado }
            seguidos.quitar(tipo, t.id, tambienSolo = solos.isNotEmpty())
            solos.forEach { seguidos.quitar(tipo, it.id, tambienSolo = true) }
            datos = datos.copy(
                seguidos = datos.seguidos.filterNot { it.es(tipo, t.id) },
                estrenos = datos.estrenos.filterNot { e -> (e.tipo == TipoEstreno.Serie) == t.esSerie && (e.id == t.id || "tmdb:${e.tmdb}" == t.id || solos.any { it.es(tipo, e.id) }) },
            )
            guardar()
            return false
        }
        val s = Seguido(t.id, tipo, t.nombre, t.poster, t.anio?.take(4)?.toIntOrNull(), imdb = t.id.takeIf { it.startsWith("tt") }, tmdb = t.id.removePrefix("tmdb:").toIntOrNull().takeIf { t.id.startsWith("tmdb:") })
        seguidos.agregar(s)
        datos = datos.copy(seguidos = datos.seguidos + s)
        return true
    }

    /** Actualiza si hace falta: si pasaron [horas], cambió el día o se sigue algo nuevo. */
    suspend fun actualizarSiHaceFalta(horas: Long = 3) {
        val a = datos.actualizado
        val nuevos = (seguidos.agregados.map { it.clave } + runCatching { fuentes.automaticos() }.getOrDefault(emptyList()).filterNot(seguidos::quitado).map { it.clave }).toSet()
        val viejo = a == null || a.plusSeconds(horas * 3600) < ahora() || diaEnMexico(a) != hoy
        if (viejo || !hechoCon.containsAll(nuevos)) actualizar()
    }

    /** Pide otra vez las fechas de todo lo que se sigue. Lo de antes se queda a la vista mientras tanto y si algo falla. */
    suspend fun actualizar() = uno.withLock {
        datos = datos.copy(cargando = true)
        try {
            withContext(Dispatchers.Default) { armar() }
        } finally {
            if (datos.cargando) datos = datos.copy(cargando = false)
        }
    }

    private class Fallos { @Volatile var peor: MotivoFallo? = null; @Volatile var cuantos = 0 }

    private suspend fun <T> intentar(f: Fallos, bloque: suspend () -> T): T? = try {
        bloque()
    } catch (e: CancellationException) { throw e } catch (e: FalloFuente) {
        if (e.motivo != MotivoFallo.NoEncontrado) { f.cuantos++; if (f.peor == null || e.motivo == MotivoFallo.ClaveRechazada || e.motivo == MotivoFallo.SinConexion) f.peor = e.motivo }
        null
    } catch (e: Exception) { f.cuantos++; if (f.peor == null) f.peor = MotivoFallo.Otro; null }

    private suspend fun armar() {
        val hoy = hoy
        val desde = YearMonth.from(hoy).minusMonths(1).atDay(1)
        val hasta = hoy.plusMonths(12)
        val fallos = Fallos()
        val propios = seguidos.agregados
        val solos = (intentar(fallos) { fuentes.automaticos() } ?: emptyList()).filterNot(seguidos::quitado)
        // Trakt: su calendario, de 33 en 33 días (lo más que da por petición)
        val deTrakt = mutableListOf<Estreno>()
        val peliculasTrakt = mutableListOf<Pair<Seguido, LocalDate?>>()
        var trakt = false
        var d = hoy.minusDays(7)
        repeat(4) { n ->
            val s = intentar(fallos) { fuentes.trakt("calendars/my/shows/$d/33") } ?: if (n == 0) return@repeat else null
            if (s != null) { trakt = true; deTrakt += LeerTrakt.series(s) }
            if (trakt) intentar(fallos) { fuentes.trakt("calendars/my/movies/$d/33") }?.let { peliculasTrakt += LeerTrakt.peliculas(it) }
            d = d.plusDays(33)
        }
        val seriesTrakt = LeerTrakt.seguidas(deTrakt).filterNot(seguidos::quitado)
        val todos = (propios + solos + seriesTrakt + peliculasTrakt.map { it.first }.filterNot(seguidos::quitado)).distinctBy { it.clave }
        // cada título con sus dos ids; el mismo título dos veces (por IMDb y por TMDB) cuenta una
        val conIds = coroutineScope { todos.map { s -> async { turnoTmdb.withPermit { conIds(s, fallos) } } }.awaitAll() }
            .let { l -> val vistos = HashSet<String>(); l.filter { s -> vistos.add(s.tmdb?.let { "${s.esSerie}:$it" } ?: s.clave) } }
        val porTitulo = coroutineScope {
            conIds.map { s -> async { s to (if (s.esSerie) diasDeSerie(s, desde, hasta, fallos) else pelicula(s, peliculasTrakt.firstOrNull { it.first.clave == s.clave }?.second, fallos)) } }.awaitAll()
        }
        val deTraktSeguidos = deTrakt.filter { e -> seriesTrakt.any { it.id == e.id } }
        fun juntar(l: List<Estreno>) = conTrakt(l, deTraktSeguidos).filter { it.dia in desde..hasta || (it.tipo == TipoEstreno.Pelicula && it.dia >= desde) }.distinctBy { it.clave }.sortedWith(OrdenEstrenos)
        // si algo falló, lo que se sabía de ese título
        fun deAntes(s: Seguido) = datos.estrenos.filter { it.claveTitulo == s.claveEstreno || it.id == s.id }
        // los días ya se pueden ver, con las horas que se sabían, mientras TVmaze dice las demás
        val horas = datos.estrenos.filter { it.hora != null }.associateBy { Triple(it.claveTitulo, it.temporada, it.episodio) }
        datos = datos.copy(
            seguidos = conIds, trakt = trakt,
            estrenos = juntar(porTitulo.flatMap { (s, e) -> e?.map { x -> horas[Triple(x.claveTitulo, x.temporada, x.episodio)]?.let { h -> x.copy(dia = h.dia, hora = h.hora, fuenteHora = h.fuenteHora) } ?: x } ?: deAntes(s) }),
        )
        val lista = juntar(porTitulo.flatMap { (s, e) -> (if (s.esSerie) conHoras(s, e, desde, hasta) else e) ?: deAntes(s) })
        seguidos.completar(conIds)
        val conFecha = lista.filter { it.dia >= hoy }.map { it.claveTitulo }.toSet()
        datos = DatosCalendario(
            estrenos = lista, seguidos = conIds, trakt = trakt, cargando = false,
            // sin conexión, la fecha de la última vez que sí se pudo
            actualizado = if (fallos.peor == MotivoFallo.SinConexion) datos.actualizado else ahora(),
            problema = when {
                fallos.peor == MotivoFallo.SinConexion -> ProblemaCalendario.SinConexion
                fallos.peor == MotivoFallo.ClaveRechazada -> ProblemaCalendario.ClaveRechazada
                !fuentes.hayTmdb && conIds.isNotEmpty() -> ProblemaCalendario.SinClave
                fallos.peor != null -> ProblemaCalendario.Fallo
                else -> null
            },
            sinFecha = conIds.count { it.claveEstreno !in conFecha },
        )
        hechoCon = todos.map { it.clave }.toSet()
        guardar()
    }

    private suspend fun conIds(de: Seguido, f: Fallos): Seguido {
        // los ids que ya se encontraron la vez pasada no se vuelven a pedir
        val s = datos.seguidos.firstOrNull { it.clave == de.clave }?.let { a -> de.copy(tmdb = de.tmdb ?: a.tmdb, imdb = de.imdb ?: a.imdb) } ?: de
        val imdb = s.imdb ?: s.id.takeIf { it.startsWith("tt") }?.substringBefore(':')
        val tmdb = s.tmdb ?: s.id.removePrefix("tmdb:").toIntOrNull().takeIf { s.id.startsWith("tmdb:") }
            ?: if (fuentes.hayTmdb) intentar(f) { fuentes.idTmdb(s.id, s.esSerie) } else null
        return s.copy(imdb = imdb ?: if (s.esSerie && tmdb != null && fuentes.hayTmdb) intentar(f) { fuentes.idImdb(tmdb, true) } else null, tmdb = tmdb)
    }

    /** Los episodios con su día, de TMDB; null: no se pudo saber. */
    private suspend fun diasDeSerie(s: Seguido, desde: LocalDate, hasta: LocalDate, f: Fallos): List<Estreno>? {
        return if (!fuentes.hayTmdb || s.tmdb == null) null else intentar(f) {
            val ficha = JSONObject(turnoTmdb.withPermit { fuentes.tmdb("tv/${s.tmdb}", mapOf("language" to "es-MX")) })
            val episodios = LeerTmdb.temporadas(ficha, desde, hasta).flatMap { n ->
                val t = intentar(f) { turnoTmdb.withPermit { fuentes.tmdb("tv/${s.tmdb}/season/$n", mapOf("language" to "es-MX")) } }
                if (t != null) JSONObject(t).optJSONArray("episodes").orEmptyObjetos()
                else listOfNotNull(ficha.optJSONObject("last_episode_to_air"), ficha.optJSONObject("next_episode_to_air")).filter { it.optInt("season_number") == n }
            }
            LeerTmdb.episodios(s, ficha, episodios, desde, hasta)
        }
    }

    /** Los [dias] de una serie con las horas de TVmaze; sin días de TMDB, los de TVmaze. null: no se pudo saber nada. */
    private suspend fun conHoras(s: Seguido, dias: List<Estreno>?, desde: LocalDate, hasta: LocalDate): List<Estreno>? {
        if (dias != null && dias.isEmpty()) return dias
        val emisiones = s.imdb?.let { emisionesDe(it) }
        return when {
            dias != null -> if (emisiones == null) dias else LeerTvMaze.ponerHoras(dias, emisiones)
            emisiones != null -> LeerTvMaze.aEstrenos(s, emisiones, desde, hasta)
            else -> null
        }
    }

    /** Una petición a TVmaze, con su pausa después de la anterior. */
    private suspend fun tvmaze(ruta: String): String = turnoTvMaze.withLock {
        val falta = ultimaTvMaze + pausaTvMazeMs - System.nanoTime() / 1_000_000L
        if (ultimaTvMaze != 0L && falta > 0) kotlinx.coroutines.delay(falta)
        ultimaTvMaze = System.nanoTime() / 1_000_000L
        fuentes.tvmaze(ruta)
    }

    private suspend fun emisionesDe(imdb: String): List<EmisionTvMaze>? {
        val id = synchronized(idsTvMaze) { idsTvMaze[imdb] } ?: run {
            val r = try { JSONObject(tvmaze("lookup/shows?imdb=$imdb")).optInt("id", -1) }
            catch (e: CancellationException) { throw e }
            catch (e: FalloFuente) { if (e.motivo == MotivoFallo.NoEncontrado) -1 else null }
            catch (e: Exception) { null }
            r?.also { synchronized(idsTvMaze) { idsTvMaze[imdb] = it } } ?: return null
        }
        if (id <= 0) return null
        // que TVmaze falle no es un problema del calendario: la hora queda por confirmar
        return runCatching { LeerTvMaze.episodios(tvmaze("shows/$id/episodes")) }.onFailure { if (it is CancellationException) throw it }.getOrNull()
    }

    private suspend fun pelicula(s: Seguido, deTrakt: LocalDate?, f: Fallos): List<Estreno>? {
        val e = if (!fuentes.hayTmdb || s.tmdb == null) null else intentar(f) {
            LeerTmdb.pelicula(s, JSONObject(turnoTmdb.withPermit { fuentes.tmdb("movie/${s.tmdb}", mapOf("language" to "es-MX", "append_to_response" to "release_dates")) }))
        }
        // sin TMDB, la de Trakt: no dice de qué país es
        return e ?: deTrakt?.let { listOf(Estreno(s.id, "movie", s.nombre, TipoEstreno.Pelicula, it, clase = ClaseEstreno.General, poster = s.poster, tmdb = s.tmdb, pais = PaisGeneral)) }
    }

    /** Lo que está por estrenarse según TMDB, para encontrar qué agregar: películas en México y series con episodios nuevos. */
    suspend fun sugerencias(): List<FilaCine> {
        if (!fuentes.hayTmdb) throw FalloFuente(MotivoFallo.ClaveRechazada, "sin clave")
        suspend fun fila(clave: String, titulo: String, ruta: String, tipo: String, q: Map<String, String>): FilaCine {
            val l = (1..2).flatMap { p -> JSONObject(fuentes.tmdb(ruta, q + mapOf("language" to "es-MX", "page" to "$p"))).optJSONArray("results").orEmptyObjetos() }
            return FilaCine(clave, titulo, titulos = l.distinctBy { it.optInt("id") }.mapNotNull { x ->
                val nombre = (if (tipo == "movie") x.optString("title") else x.optString("name")).ifBlank { return@mapNotNull null }
                TituloCine(
                    "tmdb:${x.optInt("id")}", tipo, nombre, x.optString("poster_path").takeIf { it.startsWith("/") }?.let { "https://image.tmdb.org/t/p/w500$it" },
                    x.optString("backdrop_path").takeIf { it.startsWith("/") }?.let { "https://image.tmdb.org/t/p/w1280$it" },
                    anio = (if (tipo == "movie") x.optString("release_date") else x.optString("first_air_date")).take(4), descripcion = x.optString("overview").ifBlank { null },
                )
            })
        }
        val h = hoy
        return listOf(
            fila("sug:cines", "Próximas películas en México", "discover/movie", "movie", mapOf("region" to "MX", "with_release_type" to "2|3", "release_date.gte" to "$h", "release_date.lte" to "${h.plusMonths(4)}", "sort_by" to "popularity.desc")),
            fila("sug:series", "Series con episodios nuevos", "discover/tv", "series", mapOf("air_date.gte" to "$h", "air_date.lte" to "${h.plusDays(14)}", "sort_by" to "popularity.desc", "without_genres" to "10763,10767,10766")),
            fila("sug:estrenos", "Series por estrenarse", "discover/tv", "series", mapOf("first_air_date.gte" to "$h", "first_air_date.lte" to "${h.plusMonths(6)}", "sort_by" to "popularity.desc", "without_genres" to "10763,10767,10766")),
        ).filter { it.titulos.isNotEmpty() }
    }

    // ───────────── Guardado ─────────────

    private fun guardar() {
        val f = archivo ?: return
        runCatching {
            f.parentFile?.mkdirs()
            val ids = synchronized(idsTvMaze) { JSONObject(idsTvMaze.toMap()) }
            f.writeText(
                JSONObject().put("actualizado", datos.actualizado?.toString()).put("tvmaze", ids).put("trakt", datos.trakt)
                    .put("seguidos", JSONArray(datos.seguidos.map(::escribirSeguido))).put("estrenos", JSONArray(datos.estrenos.map(::escribirEstreno))).toString(),
            )
        }
    }

    private fun leer() {
        runCatching {
            val j = JSONObject((archivo ?: return).takeIf { it.isFile }?.readText() ?: return)
            j.optJSONObject("tvmaze")?.let { o -> o.keys().forEach { k -> idsTvMaze[k] = o.getInt(k) } }
            datos = DatosCalendario(
                j.optJSONArray("estrenos").orEmptyObjetos().mapNotNull(::leerEstreno), j.optJSONArray("seguidos").orEmptyObjetos().mapNotNull(::leerSeguido),
                j.optString("actualizado").takeIf { it.isNotBlank() }?.let { runCatching { Instant.parse(it) }.getOrNull() }, trakt = j.optBoolean("trakt"),
            )
            hechoCon = datos.seguidos.map { it.clave }.toSet()
        }
    }
}

/** La misma clave que [Estreno.claveTitulo] de lo que se estrena de este título. */
private val Seguido.claveEstreno: String get() = tmdb?.let { "${if (esSerie) TipoEstreno.Serie else TipoEstreno.Pelicula}:$it" } ?: clave

internal fun JSONArray?.orEmptyObjetos(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
private fun JSONObject.o(k: String): String? = if (isNull(k)) null else optString(k).takeIf { it.isNotEmpty() }
private inline fun <reified E : Enum<E>> enumDe(n: String?): E? = enumValues<E>().firstOrNull { it.name == n }

private fun escribirSeguido(s: Seguido): JSONObject =
    JSONObject().put("id", s.id).put("tipo", s.tipoTitulo).put("nombre", s.nombre).put("poster", s.poster).put("anio", s.anio).put("origen", s.origen.name).put("tmdb", s.tmdb).put("imdb", s.imdb)

private fun leerSeguido(j: JSONObject): Seguido? {
    return Seguido(j.o("id") ?: return null, j.o("tipo") ?: return null, j.o("nombre") ?: return null, j.o("poster"), j.optInt("anio").takeIf { it > 0 }, enumDe<OrigenSeguido>(j.o("origen")) ?: OrigenSeguido.Agregado, j.optInt("tmdb").takeIf { it > 0 }, j.o("imdb"))
}

private fun escribirEstreno(e: Estreno): JSONObject = JSONObject().put("id", e.id).put("tipoTitulo", e.tipoTitulo).put("nombre", e.nombre).put("tipo", e.tipo.name).put("dia", e.dia.toString())
    .put("hora", e.hora?.toString()).put("fuenteHora", e.fuenteHora?.name).put("clase", e.clase.name).put("temporada", e.temporada).put("episodio", e.episodio).put("nombreEpisodio", e.nombreEpisodio)
    .put("poster", e.poster).put("imagen", e.imagen).put("fondo", e.fondo).put("tmdb", e.tmdb).put("pais", e.pais)

private fun leerEstreno(j: JSONObject): Estreno? = runCatching {
    Estreno(
        j.getString("id"), j.getString("tipoTitulo"), j.getString("nombre"), TipoEstreno.valueOf(j.getString("tipo")), LocalDate.parse(j.getString("dia")),
        j.o("hora")?.let(Instant::parse), enumDe<FuenteHora>(j.o("fuenteHora")), enumDe<ClaseEstreno>(j.o("clase")) ?: ClaseEstreno.Episodio,
        j.optInt("temporada").takeIf { it > 0 }, j.optInt("episodio").takeIf { it > 0 }, j.o("nombreEpisodio"), j.o("poster"), j.o("imagen"), j.o("fondo"), j.optInt("tmdb").takeIf { it > 0 }, j.o("pais"),
    )
}.getOrNull()
