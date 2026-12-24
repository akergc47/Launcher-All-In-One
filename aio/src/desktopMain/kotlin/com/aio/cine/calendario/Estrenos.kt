package com.aio.cine.calendario

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

/*
 * El Calendario de Cine: qué se estrena y cuándo, siempre en hora del centro de México. Aquí no hay red ni pantalla: solo
 * cómo se leen TMDB, TVmaze y Trakt y las reglas de fechas (el armado sigue a CalendarBuilder y CalendarTvmazeTimes de
 * NuvioTVOS, GPL-3.0, reescritos).
 */

/**
 * La hora del centro de México, sea cual sea la zona de la PC. México quitó el horario de verano en octubre de 2022: si el
 * Java de la PC trae reglas viejas (dirían UTC−5 en julio), se usa UTC−6 fijo.
 */
val ZonaMexico: ZoneId = ZoneId.of("America/Mexico_City").let { z ->
    if (z.rules.getOffset(Instant.parse("2026-07-01T12:00:00Z")) == ZoneOffset.ofHours(-6)) z else ZoneOffset.ofHours(-6)
}

/** El día en México en ese instante. */
fun diaEnMexico(t: Instant): LocalDate = t.atZone(ZonaMexico).toLocalDate()

enum class TipoEstreno { Serie, Pelicula }

/** Qué se estrena (lo que se lee junto al episodio o en lugar de él). */
enum class ClaseEstreno(val titulo: String?) {
    Episodio(null), EstrenoSerie("Serie nueva"), EstrenoTemporada("Nueva temporada"), FinalTemporada("Fin de temporada"),
    Cines("En cines"), Limitado("Estreno limitado"), Digital("Estreno digital"), General("Estreno"),
}

/** De dónde salió la hora (TVmaze pide que se diga). */
enum class FuenteHora { Trakt, TvMaze }

/** Un episodio o una película con su fecha en México. */
data class Estreno(
    /** El título de Cine que se abre (su id de catálogo y su tipo de Stremio). */
    val id: String,
    val tipoTitulo: String,
    val nombre: String,
    val tipo: TipoEstreno,
    /** El día del estreno en México. */
    val dia: LocalDate,
    /** La hora exacta, solo si la fuente la da; null: hora por confirmar (nunca se inventa). */
    val hora: Instant? = null,
    val fuenteHora: FuenteHora? = null,
    val clase: ClaseEstreno = ClaseEstreno.Episodio,
    val temporada: Int? = null,
    val episodio: Int? = null,
    val nombreEpisodio: String? = null,
    val poster: String? = null,
    /** La imagen a lo ancho (la del episodio o el fondo). */
    val imagen: String? = null,
    val fondo: String? = null,
    val tmdb: Int? = null,
    /** Una película sin fecha para México: de qué país es la que se muestra («Estados Unidos»), o «general». null: es la de México. */
    val pais: String? = null,
) {
    val clave: String get() = "$tipoTitulo:$id:${temporada ?: ""}:${episodio ?: ""}:$clase:$dia"

    /** La clave del título (agrupa los episodios de una serie). */
    val claveTitulo: String get() = tmdb?.let { "$tipo:$it" } ?: "$tipoTitulo:$id"

    /** «T2 E6». */
    val codigo: String? get() = if (temporada != null && episodio != null) "T$temporada E$episodio" else null
}

/** Lo que se sigue: por qué está en el calendario. */
enum class OrigenSeguido { Agregado, Biblioteca, Viendo, Trakt }

data class Seguido(
    val id: String,
    /** «series» o «movie». */
    val tipoTitulo: String,
    val nombre: String,
    val poster: String? = null,
    val anio: Int? = null,
    val origen: OrigenSeguido = OrigenSeguido.Agregado,
    val tmdb: Int? = null,
    val imdb: String? = null,
) {
    val esSerie: Boolean get() = tipoTitulo != "movie"
    val clave: String get() = "$tipoTitulo:$id"

    /** ¿Es [otroId]? (el mismo título puede venir con su id de IMDb o con el de TMDB). */
    fun es(tipo: String, otroId: String): Boolean =
        (tipo == "movie") != esSerie && (id == otroId || (imdb != null && imdb == otroId) || (tmdb != null && "tmdb:$tmdb" == otroId))
}

// ───────────── Fechas y textos ─────────────

private val Mexico = Locale("es", "MX")
private val DiaYMes = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Mexico)
private val HoraCorta = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
private val Hora24 = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)

object TextosEstreno {
    /** «Hoy · Lunes 21 de diciembre», «Mañana · …», «Sábado 26 de diciembre». */
    fun dia(d: LocalDate, hoy: LocalDate): String {
        val t = d.format(DiaYMes).replaceFirstChar { it.uppercase() }
        return when (ChronoUnit.DAYS.between(hoy, d)) { 0L -> "Hoy · $t"; 1L -> "Mañana · $t"; -1L -> "Ayer · $t"; else -> t }
    }

    /** «8:00 p. m.» (o «20:00» con [en24]) en hora de México; sin hora, «hora por confirmar». */
    fun hora(t: Instant?, en24: Boolean = false): String {
        if (t == null) return "hora por confirmar"
        val h = t.atZone(ZonaMexico)
        return if (en24) h.format(Hora24) else h.format(HoraCorta).replace("AM", "a. m.").replace("PM", "p. m.")
    }

    /** «Faltan 2 días», «Mañana», «Hoy». */
    fun cuenta(dias: Int): String = when {
        dias <= 0 -> "Hoy"
        dias == 1 -> "Mañana"
        else -> "Faltan $dias días"
    }

    /** Lo que se dice de una película cuya fecha no es la de México. */
    fun paisPrestado(pais: String?): String? = when (pais) {
        null -> null
        PaisGeneral -> "Sin fecha para México: es la fecha general"
        else -> "Sin fecha para México: es la de $pais"
    }
}

/** [Estreno.pais] cuando la fuente no dice de qué país es la fecha. */
const val PaisGeneral = "general"

/** El nombre en español de un país por su código («US» → «Estados Unidos»). */
internal fun nombrePais(codigo: String): String =
    Locale.Builder().setRegion(codigo.uppercase()).build().getDisplayCountry(Mexico).ifBlank { codigo }

private fun fechaIso(s: String?): LocalDate? = s?.trim()?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
private fun JSONObject.textoO(k: String): String? = if (isNull(k)) null else optString(k).trim().takeIf { it.isNotEmpty() }
private fun JSONArray.objetos(): List<JSONObject> = (0 until length()).mapNotNull { optJSONObject(it) }
private fun imagenTmdb(ruta: String?, tamano: String): String? = ruta?.let { "https://image.tmdb.org/t/p/$tamano$it" }

// ───────────── Leer TMDB ─────────────

internal object LeerTmdb {
    /** Las temporadas que hay que pedir de una serie: la del último y la del siguiente episodio, y las que empiezan en el periodo. */
    fun temporadas(serie: JSONObject, desde: LocalDate, hasta: LocalDate): List<Int> {
        val s = sortedSetOf<Int>()
        serie.optJSONObject("next_episode_to_air")?.let { e -> fechaIso(e.textoO("air_date"))?.let { d -> if (d <= hasta) s += e.optInt("season_number") } }
        serie.optJSONObject("last_episode_to_air")?.let { e -> fechaIso(e.textoO("air_date"))?.let { d -> if (d >= desde) s += e.optInt("season_number") } }
        serie.optJSONArray("seasons")?.objetos()?.forEach { t ->
            val d = fechaIso(t.textoO("air_date"))
            if (d != null && d in desde..hasta) s += t.optInt("season_number")
        }
        return s.filter { it > 0 }.takeLast(3)
    }

    /** Los episodios de [serie] entre [desde] y [hasta]. TMDB solo da el día: la hora queda por confirmar. */
    fun episodios(de: Seguido, serie: JSONObject, episodios: List<JSONObject>, desde: LocalDate, hasta: LocalDate): List<Estreno> {
        val tmdb = serie.optInt("id").takeIf { it > 0 }
        val fondo = imagenTmdb(serie.textoO("backdrop_path"), "w780")
        return episodios.mapNotNull { e ->
            val d = fechaIso(e.textoO("air_date")) ?: return@mapNotNull null
            val t = e.optInt("season_number"); val n = e.optInt("episode_number")
            if (t <= 0 || n <= 0 || d !in desde..hasta) return@mapNotNull null
            Estreno(
                id = de.id, tipoTitulo = de.tipoTitulo, nombre = serie.textoO("name") ?: de.nombre, tipo = TipoEstreno.Serie, dia = d,
                clase = clase(t, n, e.textoO("episode_type")), temporada = t, episodio = n,
                nombreEpisodio = e.textoO("name"),
                poster = imagenTmdb(serie.textoO("poster_path"), "w500") ?: de.poster,
                imagen = imagenTmdb(e.textoO("still_path"), "w500") ?: fondo, fondo = fondo, tmdb = tmdb,
            )
        }.distinctBy { it.temporada to it.episodio }
    }

    fun clase(temporada: Int, episodio: Int, tipo: String? = null): ClaseEstreno = when {
        episodio == 1 && temporada == 1 -> ClaseEstreno.EstrenoSerie
        episodio == 1 -> ClaseEstreno.EstrenoTemporada
        tipo.equals("finale", ignoreCase = true) -> ClaseEstreno.FinalTemporada
        else -> ClaseEstreno.Episodio
    }

    /** Los tipos de fecha de una película que son un estreno (no los preestrenos, el disco ni la televisión). */
    private val tipos = mapOf(3 to ClaseEstreno.Cines, 2 to ClaseEstreno.Limitado, 4 to ClaseEstreno.Digital)

    /**
     * El estreno de una película en México: en cines (o limitado, si solo hay ese) y el digital. Si TMDB no tiene fecha para
     * México, la de Estados Unidos (casi siempre sale el mismo día o esa semana); si tampoco, la del país que la estrena antes, y
     * al final la fecha general. Esas van marcadas con su [Estreno.pais]: la pantalla dice que no son de México.
     */
    fun pelicula(de: Seguido, p: JSONObject): List<Estreno> {
        val paises = p.optJSONObject("release_dates")?.optJSONArray("results")?.objetos().orEmpty()
        fun fechas(codigo: String): List<Pair<LocalDate, ClaseEstreno>> = paises.firstOrNull { it.optString("iso_3166_1").equals(codigo, true) }
            ?.optJSONArray("release_dates")?.objetos().orEmpty()
            .mapNotNull { f -> val c = tipos[f.optInt("type")] ?: return@mapNotNull null; fechaIso(f.textoO("release_date"))?.let { it to c } }
            .let { l ->
                // el limitado solo cuenta si no hay estreno normal en cines; de cada clase, la primera fecha
                val sin = if (l.any { it.second == ClaseEstreno.Cines }) l.filter { it.second != ClaseEstreno.Limitado } else l
                sin.groupBy { it.second }.map { (_, v) -> v.minBy { it.first } }.sortedBy { it.first }
            }
        var pais: String? = null
        var lista = fechas("MX")
        if (lista.isEmpty()) { lista = fechas("US"); pais = nombrePais("US") }
        if (lista.isEmpty()) {
            val otro = paises.mapNotNull { c -> val k = c.optString("iso_3166_1"); fechas(k).filter { it.second != ClaseEstreno.Digital }.minByOrNull { it.first }?.let { k to it } }.minByOrNull { it.second.first }
            if (otro != null) { lista = listOf(otro.second); pais = nombrePais(otro.first) }
        }
        if (lista.isEmpty()) fechaIso(p.textoO("release_date"))?.let { lista = listOf(it to ClaseEstreno.General); pais = PaisGeneral }
        val fondo = imagenTmdb(p.textoO("backdrop_path"), "w780")
        return lista.map { (d, c) ->
            Estreno(
                id = de.id, tipoTitulo = "movie", nombre = p.textoO("title") ?: de.nombre, tipo = TipoEstreno.Pelicula, dia = d, clase = c,
                poster = imagenTmdb(p.textoO("poster_path"), "w500") ?: de.poster, imagen = fondo, fondo = fondo, tmdb = p.optInt("id").takeIf { it > 0 }, pais = pais,
            )
        }
    }
}

// ───────────── Leer TVmaze ─────────────

/** Un episodio de TVmaze. [hora]: null si TVmaze no tiene hora fija (lo que sale en streaming sin hora anunciada). */
internal data class EmisionTvMaze(val temporada: Int, val episodio: Int, val dia: LocalDate, val hora: Instant?, val nombre: String?, val imagen: String?)

internal object LeerTvMaze {
    fun episodios(json: String): List<EmisionTvMaze> = JSONArray(json).objetos().mapNotNull { e ->
        val d = fechaIso(e.textoO("airdate")) ?: return@mapNotNull null
        // airstamp siempre viene (con el mediodía si no hay hora): solo vale si airtime trae la hora
        val h = if (e.textoO("airtime") == null) null else e.textoO("airstamp")?.let { runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull() }
        EmisionTvMaze(e.optInt("season"), e.optInt("number"), d, h, e.textoO("name"), e.optJSONObject("image")?.let { it.textoO("original") ?: it.textoO("medium") })
    }

    /** Sin TMDB, los episodios salen de TVmaze solo. */
    fun aEstrenos(de: Seguido, lista: List<EmisionTvMaze>, desde: LocalDate, hasta: LocalDate): List<Estreno> = lista.filter { it.temporada > 0 && it.episodio > 0 }.map { e ->
        val clase = LeerTmdb.clase(e.temporada, e.episodio)
        Estreno(
            de.id, de.tipoTitulo, de.nombre, TipoEstreno.Serie, e.hora?.let(::diaEnMexico) ?: e.dia, e.hora, e.hora?.let { FuenteHora.TvMaze }, clase,
            e.temporada, e.episodio, e.nombre, poster = de.poster, imagen = e.imagen, tmdb = de.tmdb,
        )
    }.filter { it.dia in desde..hasta }

    /**
     * Pone a los episodios de TMDB (que solo tienen el día en el país de la serie) la hora de TVmaze y los cambia al día que es
     * en México. Se buscan por temporada y número con un día de diferencia a lo más; si no, por ser el único de ese día. Los que
     * TVmaze no tiene con hora se quedan con su día y la hora por confirmar.
     */
    fun ponerHoras(estrenos: List<Estreno>, emisiones: List<EmisionTvMaze>): List<Estreno> {
        val usadas = HashSet<EmisionTvMaze>()
        val salida = estrenos.toMutableList()
        val sinPar = mutableListOf<Int>()
        salida.forEachIndexed { i, e ->
            val m = emisiones.firstOrNull { it !in usadas && it.temporada == e.temporada && it.episodio == e.episodio && abs(ChronoUnit.DAYS.between(it.dia, e.dia)) <= 1 }
            if (m == null) sinPar += i else { usadas += m; salida[i] = con(e, m) }
        }
        val porDia = sinPar.groupingBy { salida[it].dia }.eachCount()
        for (i in sinPar) {
            val e = salida[i]
            if (porDia[e.dia] != 1) continue
            val unica = emisiones.filter { it !in usadas && it.dia == e.dia }.singleOrNull() ?: continue
            usadas += unica
            salida[i] = con(e, unica)
        }
        return salida
    }

    private fun con(e: Estreno, m: EmisionTvMaze) = if (m.hora == null) e else e.copy(dia = diaEnMexico(m.hora), hora = m.hora, fuenteHora = FuenteHora.TvMaze)
}

// ───────────── Leer Trakt ─────────────

internal object LeerTrakt {
    private fun ids(o: JSONObject): Pair<String?, Int?> = o.optJSONObject("ids").let { i -> i?.textoO("imdb") to i?.optInt("tmdb")?.takeIf { it > 0 } }

    /** «calendars/my/shows»: cada episodio con su hora en UTC (se pasa a la de México). */
    fun series(json: String): List<Estreno> = JSONArray(json).objetos().mapNotNull { x ->
        val hora = x.textoO("first_aired")?.let { runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull() } ?: return@mapNotNull null
        val s = x.optJSONObject("show") ?: return@mapNotNull null
        val e = x.optJSONObject("episode") ?: return@mapNotNull null
        val (imdb, tmdb) = ids(s)
        val t = e.optInt("season"); val n = e.optInt("number")
        if (t <= 0 || n <= 0) return@mapNotNull null
        Estreno(
            imdb ?: tmdb?.let { "tmdb:$it" } ?: return@mapNotNull null, "series", s.textoO("title") ?: return@mapNotNull null, TipoEstreno.Serie, diaEnMexico(hora), hora, FuenteHora.Trakt,
            LeerTmdb.clase(t, n, if (e.textoO("episode_type")?.contains("finale") == true) "finale" else null), t, n, e.textoO("title"), tmdb = tmdb,
        )
    }

    /** Las series de esos episodios, como seguidas. */
    fun seguidas(l: List<Estreno>): List<Seguido> = l.distinctBy { it.claveTitulo }.map { Seguido(it.id, "series", it.nombre, origen = OrigenSeguido.Trakt, tmdb = it.tmdb, imdb = it.id.takeIf { i -> i.startsWith("tt") }) }

    /** «calendars/my/movies»: qué películas sigues; su fecha (que no es la de México) queda de respaldo. */
    fun peliculas(json: String): List<Pair<Seguido, LocalDate?>> = JSONArray(json).objetos().mapNotNull { x ->
        val m = x.optJSONObject("movie") ?: return@mapNotNull null
        val (imdb, tmdb) = ids(m)
        val id = imdb ?: tmdb?.let { "tmdb:$it" } ?: return@mapNotNull null
        Seguido(id, "movie", m.textoO("title") ?: return@mapNotNull null, anio = m.optInt("year").takeIf { it > 0 }, origen = OrigenSeguido.Trakt, tmdb = tmdb, imdb = imdb) to fechaIso(x.textoO("released"))
    }
}

/** Las horas de Trakt mandan sobre las demás (son del propio episodio) y se agregan los que faltaban. */
internal fun conTrakt(estrenos: List<Estreno>, deTrakt: List<Estreno>): List<Estreno> {
    val porEpisodio = deTrakt.associateBy { Triple(it.claveTitulo, it.temporada, it.episodio) }
    val usados = HashSet<Triple<String, Int?, Int?>>()
    val juntos = estrenos.map { e ->
        val k = Triple(e.claveTitulo, e.temporada, e.episodio)
        val t = porEpisodio[k] ?: return@map e
        usados += k
        e.copy(dia = t.dia, hora = t.hora, fuenteHora = t.fuenteHora)
    }
    val conArte = juntos.associateBy { it.claveTitulo }
    return juntos + deTrakt.filter { Triple(it.claveTitulo, it.temporada, it.episodio) !in usados }.map { t -> conArte[t.claveTitulo]?.let { a -> t.copy(id = a.id, nombre = a.nombre, poster = a.poster, imagen = t.imagen ?: a.fondo, fondo = a.fondo) } ?: t }
}

/** Primero lo que tiene hora, en su orden; luego por nombre y episodio. */
val OrdenEstrenos: Comparator<Estreno> = compareBy<Estreno>({ it.dia }, { it.hora ?: Instant.MAX }, { it.nombre.lowercase() }, { it.temporada ?: 0 }, { it.episodio ?: 0 })

// ───────────── El aviso del Inicio ─────────────

/** El próximo episodio de una serie que sigues, a dos días o menos. [otras]: cuántas series más se estrenan en ese plazo. */
data class AvisoEstreno(val estreno: Estreno, val dias: Int, val otras: Int) {
    val esHoy: Boolean get() = dias == 0
    val cuenta: String get() = TextosEstreno.cuenta(dias)
    val texto: String get() = if (esHoy) "Hoy se estrena el nuevo episodio de ${estreno.nombre}" else "${estreno.nombre}: nuevo episodio"
}

/** Con cuántos días de anticipación sale el aviso. */
const val DiasDeAviso = 2

/** La serie más cercana de [estrenos] que se estrena hoy, mañana o pasado mañana (en México); null: no hay que avisar nada. */
fun avisoDeEstreno(estrenos: List<Estreno>, ahora: Instant): AvisoEstreno? = avisosDeEstreno(estrenos, ahora).firstOrNull()

/** Todas las series que se estrenan en ese plazo, la más cercana primero: de cada una, su próximo episodio. */
fun avisosDeEstreno(estrenos: List<Estreno>, ahora: Instant): List<AvisoEstreno> {
    val hoy = diaEnMexico(ahora)
    val series = estrenos.filter { it.tipo == TipoEstreno.Serie && it.dia in hoy..hoy.plusDays(DiasDeAviso.toLong()) }.sortedWith(OrdenEstrenos).distinctBy { it.claveTitulo }
    return series.map { AvisoEstreno(it, ChronoUnit.DAYS.between(hoy, it.dia).toInt(), series.size - 1) }
}

/** ¿Toca la animación? Solo el día del estreno y la primera vez que se ve el Inicio ese día ([ultima]: cuándo se vio la anterior). */
fun tocaAnimar(aviso: AvisoEstreno?, ultima: LocalDate?, ahora: Instant): Boolean = aviso?.esHoy == true && ultima != diaEnMexico(ahora)
