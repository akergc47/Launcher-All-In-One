package com.aio.musica.motor

import com.aio.juegos.motor.Http
import com.aio.musica.ArtistaRef
import com.aio.musica.CancionMusica
import com.aio.musica.EstanteMusica
import com.aio.musica.OrigenCancion
import com.aio.musica.normalizar
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.LocalDate
import kotlin.random.Random

/*
 * Las recomendaciones del principio de Música. Salen de listas públicas de verdad, sin cuenta ni clave (nada se inventa: cada fila dice
 * de dónde viene), y de lo que escuchas y buscas en AIO, que solo se guarda en esta PC:
 * - Lo más escuchado en México: la lista diaria de Apple Music.
 * - Lo del año: una playlist pública de Deezer con el año en su nombre, de las que más tienen de lo que suena en México.
 * - Lo parecido a tus artistas, sus estrenos y lo popular de tu género: Deezer.
 * La canción se busca en YouTube Music hasta que la pones (ver MotorMusicaReal.videoDe).
 */

/** De dónde salen (las pruebas dan las suyas). Todo bloquea y puede lanzar. */
interface FuenteRecomendaciones {
    /** Lo más escuchado hoy, en orden. */
    fun populares(): List<CancionNueva>
    /** Una playlist pública de los éxitos de [anio]: su nombre y sus canciones; [cual]: para que no salga siempre la misma. null: no hay. */
    fun exitosDe(anio: Int, cual: Int): Pair<String, List<CancionMusica>>?
    /** El artista que se llama así; null: no hay uno con ese nombre. */
    fun artista(nombre: String): ArtistaPublico?
    /** Canciones de él y de artistas parecidos. */
    fun parecidas(artistaId: Long): List<CancionMusica>
    /** Lo que ha sacado desde [desde], lo más nuevo primero. */
    fun estrenosDe(a: ArtistaPublico, desde: LocalDate): List<CancionNueva>
    /** Su género y lo popular en él; null: no se sabe. */
    fun popularesDeSuGenero(artistaId: Long): Pair<String, List<CancionMusica>>?
}

data class ArtistaPublico(val id: Long, val nombre: String)

/** Una canción y cuándo salió. */
data class CancionNueva(val cancion: CancionMusica, val salio: LocalDate?)

/** Lo que te gusta según lo que escuchas y buscas: los artistas, del que más al que menos, y lo último de cada cosa. */
data class PerfilMusica(val artistas: List<String>, val ultimoArtista: String?, val busquedas: List<String>, val conocidas: Set<String>) {
    /** Cambia cuando escuchas a otro artista o buscas otra cosa. */
    val firma: String get() = listOf(artistas.take(4).joinToString(","), ultimoArtista.orEmpty(), busquedas.firstOrNull().orEmpty()).joinToString("|")

    companion object {
        /** Cada escucha vale la mitad cada dos semanas: pesa más lo de ahora. Me gusta vale como dos escuchas. */
        fun de(d: DatosMusica, ahora: Long = System.currentTimeMillis()): PerfilMusica {
            val puntos = LinkedHashMap<String, Double>()
            val nombres = HashMap<String, String>()
            fun sumar(id: String, n: Double) {
                val a = d.canciones[id]?.cancion?.artistas?.firstOrNull()?.nombre?.takeIf { it.isNotBlank() } ?: return
                val k = normalizar(a)
                nombres.putIfAbsent(k, a)
                puntos.merge(k, n, Double::plus)
            }
            d.historial.take(400).forEach { e -> sumar(e.id, Math.pow(0.5, (ahora - e.fecha).coerceAtLeast(0) / (14 * 86_400_000.0))) }
            d.meGusta.take(200).forEach { sumar(it, 2.0) }
            return PerfilMusica(
                artistas = puntos.entries.sortedByDescending { it.value }.map { nombres.getValue(it.key) },
                ultimoArtista = d.historial.firstNotNullOfOrNull { e -> d.canciones[e.id]?.cancion?.artistas?.firstOrNull()?.nombre?.takeIf { it.isNotBlank() } },
                busquedas = d.busquedas,
                conocidas = d.historial.take(60).mapNotNull { e -> d.canciones[e.id]?.cancion?.let(::claveCancion) }.toSet(),
            )
        }
    }
}

/** La misma canción aunque venga de otro lado. */
internal fun claveCancion(c: CancionMusica) = normalizar(ClienteLrclib.limpiarTitulo(c.titulo)) + "|" + normalizar(c.artistas.firstOrNull()?.nombre.orEmpty())

/** Lo guardado: se ve al momento al abrir Música y también sin internet. */
data class RecomendacionesGuardadas(val fecha: Long = 0, val firma: String = "", val estantes: List<EstanteMusica> = emptyList())

class Recomendaciones(carpeta: File, private val fuente: FuenteRecomendaciones = FuentePublica) {
    private val archivo = File(carpeta, "recomendaciones.json")

    fun cargar(): RecomendacionesGuardadas = runCatching {
        if (!archivo.isFile) return@runCatching RecomendacionesGuardadas()
        val o = JSONObject(archivo.readText())
        val l = o.getJSONArray("estantes")
        RecomendacionesGuardadas(o.optLong("fecha"), o.optString("firma"), List(l.length()) { i ->
            val e = l.getJSONObject(i); val c = e.getJSONArray("canciones")
            EstanteMusica(e.getString("clave"), e.getString("titulo"), e.optString("detalle"), List(c.length()) { AlmacenMusica.cancionDe(c.getJSONObject(it)) })
        })
    }.getOrDefault(RecomendacionesGuardadas())

    fun guardar(r: RecomendacionesGuardadas) {
        runCatching {
            archivo.parentFile.mkdirs()
            val tmp = File(archivo.path + ".tmp")
            tmp.writeText(JSONObject().put("fecha", r.fecha).put("firma", r.firma).put("estantes", JSONArray(r.estantes.map { e ->
                JSONObject().put("clave", e.clave).put("titulo", e.titulo).put("detalle", e.detalle).put("canciones", JSONArray(e.canciones.map(AlmacenMusica::cancionJson)))
            })).toString())
            Files.move(tmp.toPath(), archivo.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    /**
     * Arma las filas para [p]. [vuelta]: cuántas veces se han pedido; con ella cambian los artistas de donde salen y el orden. La
     * fila que falle conserva la de [antes] (o no sale). [alLlegar]: las que ya están, en su orden, conforme llegan. null: no llegó ninguna.
     */
    suspend fun armar(p: PerfilMusica, vuelta: Int, antes: List<EstanteMusica>, hoy: LocalDate = LocalDate.now(), alLlegar: (List<EstanteMusica>) -> Unit = {}): List<EstanteMusica>? = coroutineScope {
        val azar = Random(vuelta)
        // entre tus cinco artistas de más arriba, tres distintos cada vez (el primero casi siempre)
        val semillas = (p.artistas.take(1) + p.artistas.drop(1).take(5).shuffled(azar)).take(3)
        val busqueda = p.busquedas.take(3).let { l -> if (l.isEmpty()) null else l[vuelta.mod(l.size)] }
        val permiso = Semaphore(3)
        val listas = arrayOfNulls<EstanteMusica>(Orden.size)
        var llegaron = 0
        val artistas = java.util.concurrent.ConcurrentHashMap<String, java.util.Optional<ArtistaPublico>>()
        fun artista(n: String): ArtistaPublico? = artistas.getOrPut(normalizar(n)) { java.util.Optional.ofNullable(fuente.artista(n)) }.orElse(null)
        fun nuevas(l: List<CancionMusica>) = l.distinctBy(::claveCancion).filter { claveCancion(it) !in p.conocidas }

        suspend fun fila(clave: String, hacer: () -> EstanteMusica?) = async(kotlinx.coroutines.Dispatchers.IO) {
            val r = permiso.withPermit { runCatching(hacer) }
            val e = r.getOrNull()?.takeIf { it.canciones.size >= MinimoPorFila }
            synchronized(listas) {
                if (r.isSuccess) llegaron++
                // sin internet se queda la de antes; si contestó que no hay nada (ya no escuchas a nadie parecido), se va
                listas[Orden.indexOf(clave)] = e ?: antes.firstOrNull { it.clave == clave }.takeIf { r.isFailure }
                alLlegar(listas.filterNotNull())
            }
        }

        val trabajos = buildList {
            if (semillas.isNotEmpty()) add(fila(ParaTi) {
                val porArtista = semillas.mapNotNull { artista(it) }.map { nuevas(fuente.parecidas(it.id)).shuffled(azar) }
                EstanteMusica(ParaTi, "Recomendado para ti", "Porque escuchas a ${enLista(semillas)}", intercalar(porArtista).distinctBy(::claveCancion).take(PorFila))
            })
            add(fila(DelMes) { EstanteMusica(DelMes, "Música popular este mes", "Lo más escuchado en México · Apple Music", fuente.populares().map { it.cancion }.take(PorFila)) })
            add(fila(DelAnio) {
                // en los primeros días de enero casi no hay listas del año nuevo
                val anio = if (hoy.dayOfYear <= 20) hoy.year - 1 else hoy.year
                fuente.exitosDe(anio, vuelta.mod(3))?.let { (nombre, l) -> EstanteMusica(DelAnio, "Top éxitos del año", "$anio · de la playlist «$nombre» de Deezer", l.distinctBy(::claveCancion).take(PorFila)) }
            })
            add(fila(Estrenos) {
                val desde = hoy.minusDays(75)
                val tuyos = p.artistas.take(5).mapNotNull { runCatching { artista(it) }.getOrNull() }.flatMap { runCatching { fuente.estrenosDe(it, desde) }.getOrDefault(emptyList()) }
                val deTodos = fuente.populares().filter { it.salio != null && !it.salio.isBefore(desde) }
                val l = (tuyos.sortedByDescending { it.salio } + deTodos.sortedByDescending { it.salio }).map { it.cancion }.distinctBy(::claveCancion).take(PorFila)
                EstanteMusica(Estrenos, "Nuevos lanzamientos", if (tuyos.isEmpty()) "Lo que salió hace poco y ya suena en México" else "De ${enLista(tuyos.map { it.cancion.artistas.first().nombre }.distinct().take(2))} y lo más reciente en México", l)
            })
            if (busqueda != null) add(fila(PorBusqueda) {
                artista(busqueda)?.let { a -> EstanteMusica(PorBusqueda, "Porque buscaste «$busqueda»", "${a.nombre} y parecidos", nuevas(fuente.parecidas(a.id)).shuffled(azar).take(PorFila)) }
            })
            val reciente = p.ultimoArtista
            if (reciente != null) add(fila(PorEscucha) {
                artista(reciente)?.let { a -> EstanteMusica(PorEscucha, "Más como ${a.nombre}", "Lo último que escuchaste", nuevas(fuente.parecidas(a.id)).filter { c -> normalizar(c.artistas.first().nombre) != normalizar(a.nombre) }.shuffled(azar).take(PorFila)) }
            })
            semillas.firstOrNull()?.let { s -> add(fila(DeGenero) {
                artista(s)?.let { fuente.popularesDeSuGenero(it.id) }?.let { (g, l) -> EstanteMusica(DeGenero, "Popular en $g", "El género que más escuchas", nuevas(l).take(PorFila)) }
            }) }
        }
        trabajos.forEach { it.await() }
        if (llegaron == 0) null else listas.filterNotNull()
    }

    companion object {
        const val ParaTi = "para-ti"; const val DelMes = "mes"; const val DelAnio = "anio"; const val Estrenos = "estrenos"
        const val PorBusqueda = "busqueda"; const val PorEscucha = "escucha"; const val DeGenero = "genero"
        /** El orden en que se ven. */
        val Orden = listOf(ParaTi, DelMes, DelAnio, Estrenos, PorBusqueda, PorEscucha, DeGenero)
        const val PorFila = 20
        private const val MinimoPorFila = 3
        /** Volver a abrir Música antes de esto, sin haber escuchado ni buscado otra cosa, no pide nada. */
        const val VigenciaMs = 5 * 60_000L

        internal fun enLista(l: List<String>) = when (l.size) { 0 -> ""; 1 -> l[0]; else -> l.dropLast(1).joinToString(", ") + " y " + l.last() }
        internal fun <T> intercalar(l: List<List<T>>): List<T> = (0 until (l.maxOfOrNull { it.size } ?: 0)).flatMap { i -> l.mapNotNull { it.getOrNull(i) } }
    }
}

/** Apple Music (su lista pública) y Deezer (su API pública). */
object FuentePublica : FuenteRecomendaciones {
    private const val Deezer = "https://api.deezer.com"

    private fun json(url: String): JSONObject {
        val o = JSONObject(Http.getText(url, timeoutMs = 12_000))
        o.optJSONObject("error")?.let { throw java.io.IOException("Deezer: ${it.optString("message")}") }
        return o
    }
    private fun lista(o: JSONObject): List<JSONObject> = o.optJSONArray("data")?.let { a -> List(a.length()) { a.getJSONObject(it) } }.orEmpty()

    internal fun deDeezer(t: JSONObject, portada: String? = null): CancionMusica? {
        val artista = t.optJSONObject("artist")?.optString("name").orEmpty()
        if (t.optLong("id") <= 0 || artista.isBlank() || !t.optBoolean("readable", true)) return null
        val album = t.optJSONObject("album")
        return CancionMusica(
            "dz:${t.getLong("id")}", t.optString("title"), listOf(ArtistaRef(artista)), album = album?.optString("title")?.ifEmpty { null }, duracionSeg = t.optInt("duration"),
            portada = album?.optString("cover_big")?.ifEmpty { null } ?: portada, origen = OrigenCancion.YouTube,
        )
    }

    override fun populares(): List<CancionNueva> = dePopulares(Http.getText("https://rss.marketingtools.apple.com/api/v2/mx/music/most-played/50/songs.json", timeoutMs = 12_000))

    internal fun dePopulares(texto: String): List<CancionNueva> {
        val a = JSONObject(texto).getJSONObject("feed").getJSONArray("results")
        return List(a.length()) { a.getJSONObject(it) }.map { r ->
            CancionNueva(
                CancionMusica(
                    "am:${r.getString("id")}", r.getString("name"), YouTubeMusica.separarArtistas(r.getString("artistName")).map { ArtistaRef(it) },
                    portada = r.optString("artworkUrl100").ifEmpty { null }?.replace("100x100", "500x500"), origen = OrigenCancion.YouTube, anio = r.optString("releaseDate").take(4).ifEmpty { null },
                ),
                runCatching { LocalDate.parse(r.optString("releaseDate")) }.getOrNull(),
            )
        }
    }

    override fun exitosDe(anio: Int, cual: Int): Pair<String, List<CancionMusica>>? {
        val halladas = listOf("éxitos $anio", "top $anio", "lo más escuchado $anio").flatMap { q -> runCatching { lista(json("$Deezer/search/playlist?" + Http.query(mapOf("q" to q, "limit" to "25")))) }.getOrDefault(emptyList()) }
        val buenas = halladas.distinctBy { it.optLong("id") }.filter { sirveParaElAnio(it.optString("title"), it.optInt("nb_tracks"), anio) }
        if (halladas.isEmpty()) throw java.io.IOException("Deezer no contestó")
        // cualquiera puede llamar así a su lista: valen las de muchos artistas, y mejor mientras más de ellos suenen hoy en México
        val deHoy = runCatching { populares() }.getOrDefault(emptyList()).flatMap { it.cancion.artistas }.map { normalizar(it.nombre) }.toSet()
        val revisadas = buenas.take(9).mapNotNull { p ->
            val l = runCatching { lista(json("$Deezer/playlist/${p.getLong("id")}/tracks?limit=80")).mapNotNull { deDeezer(it, p.optString("picture_big").ifEmpty { null }) } }.getOrNull() ?: return@mapNotNull null
            variadas(l)?.let { v -> Triple(p.optString("title").trim(), v, v.map { normalizar(it.artistas.first().nombre) }.toSet().count { it in deHoy }) }
        }.sortedByDescending { it.third }
        val mejores = revisadas.filter { it.third * 2 >= revisadas.first().third }
        return mejores.getOrNull(cual.mod(mejores.size.coerceAtLeast(1)))?.let { it.first to it.second }
    }

    /** A lo más dos canciones por artista; null: es casi toda del mismo (alguien promoviendo lo suyo). */
    internal fun variadas(l: List<CancionMusica>): List<CancionMusica>? {
        val veces = HashMap<String, Int>()
        val r = l.filter { veces.merge(normalizar(it.artistas.first().nombre), 1, Int::plus)!! <= 2 }
        return r.takeIf { veces.size >= 12 }
    }

    /** Que el nombre diga ese año y nada más ese («Éxitos 2025-2026» no), que sea de éxitos y que no sea enorme. */
    internal fun sirveParaElAnio(nombre: String, canciones: Int, anio: Int): Boolean {
        val anios = Regex("""\b(19|20)\d{2}\b""").findAll(nombre).map { it.value.toInt() }.toSet()
        val n = normalizar(nombre)
        return anios == setOf(anio) && canciones in 20..600 && Regex("""exito|top|hit|mejor|escuchad|popular""").containsMatchIn(n) && !Regex("""karaoke|navidad|christmas|gym|instrumental""").containsMatchIn(n)
    }

    override fun artista(nombre: String): ArtistaPublico? =
        lista(json("$Deezer/search/artist?" + Http.query(mapOf("q" to nombre, "limit" to "5")))).firstOrNull { normalizar(it.optString("name")) == normalizar(nombre) }
            ?.let { ArtistaPublico(it.getLong("id"), it.getString("name")) }

    override fun parecidas(artistaId: Long): List<CancionMusica> = lista(json("$Deezer/artist/$artistaId/radio?limit=40")).mapNotNull { deDeezer(it) }

    override fun estrenosDe(a: ArtistaPublico, desde: LocalDate): List<CancionNueva> =
        lista(json("$Deezer/artist/${a.id}/albums?limit=100")).mapNotNull { al -> runCatching { LocalDate.parse(al.optString("release_date")) }.getOrNull()?.takeIf { !it.isBefore(desde) }?.let { al to it } }
            .sortedByDescending { it.second }.take(2).flatMap { (al, salio) ->
                lista(json("$Deezer/album/${al.getLong("id")}/tracks?limit=3")).mapNotNull { t -> deDeezer(t, al.optString("cover_big").ifEmpty { null })?.copy(album = al.optString("title"), anio = salio.year.toString()) }.map { CancionNueva(it, salio) }
            }

    override fun popularesDeSuGenero(artistaId: Long): Pair<String, List<CancionMusica>>? {
        val album = lista(json("$Deezer/artist/$artistaId/top?limit=1")).firstOrNull()?.optJSONObject("album")?.optLong("id") ?: return null
        val g = lista(json("$Deezer/album/$album").optJSONObject("genres") ?: return null).firstOrNull() ?: return null
        val l = lista(json("$Deezer/chart/${g.getLong("id")}/tracks?limit=40")).mapNotNull { deDeezer(it) }
        return if (l.isEmpty()) null else g.getString("name") to l
    }
}
