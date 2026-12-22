package com.aio.cine.calendario

import org.json.JSONArray
import org.json.JSONObject

/** TMDB, TVmaze y Trakt de mentira: contestan con lo que se les da, con la forma de sus respuestas de verdad. */
internal class FuentesFalsas(override var hayTmdb: Boolean = true) : FuentesCalendario {
    /** Un episodio: temporada, número, día que da TMDB, nombre y, si TVmaze la sabe, su hora exacta. */
    class Ep(val t: Int, val n: Int, val dia: String, val nombre: String = "Episodio $n", val hora: String? = null, val diaTvMaze: String = dia)

    private class Serie(val tmdb: Int, val imdb: String, val nombre: String, val poster: String?, val episodios: List<Ep>)
    private class Peli(val tmdb: Int, val imdb: String, val nombre: String, val fecha: String, val porPais: Map<String, List<Pair<Int, String>>>)

    private val series = mutableListOf<Serie>()
    private val pelis = mutableListOf<Peli>()
    var seguidos = mutableListOf<Seguido>()
    /** Las respuestas de Trakt por ruta (sin fechas); null: no está conectado. */
    var trakt: ((String) -> String)? = null
    /** Todo falla con este motivo. */
    var fallo: MotivoFallo? = null
    val pedidos = mutableListOf<String>()

    fun serie(tmdb: Int, imdb: String, nombre: String, vararg eps: Ep, poster: String? = null, origen: OrigenSeguido? = OrigenSeguido.Biblioteca): FuentesFalsas {
        series += Serie(tmdb, imdb, nombre, poster, eps.toList())
        if (origen != null) seguidos += Seguido(imdb, "series", nombre, poster, null, origen)
        return this
    }

    /** [porPais]: tipo de estreno de TMDB (3 cines, 2 limitado, 4 digital…) y su fecha, por país. */
    fun pelicula(tmdb: Int, imdb: String, nombre: String, fecha: String, porPais: Map<String, List<Pair<Int, String>>>, poster: String? = null, origen: OrigenSeguido? = OrigenSeguido.Biblioteca): FuentesFalsas {
        pelis += Peli(tmdb, imdb, nombre, fecha, porPais)
        if (origen != null) seguidos += Seguido(imdb, "movie", nombre, poster, null, origen)
        return this
    }

    private fun falla() { fallo?.let { throw FalloFuente(it) } }

    override suspend fun tmdb(ruta: String, consulta: Map<String, String>): String {
        synchronized(pedidos) { pedidos += "tmdb:$ruta" }
        falla()
        if (!hayTmdb) throw FalloFuente(MotivoFallo.ClaveRechazada)
        val p = ruta.split('/')
        if (p[0] == "tv") {
            val s = series.firstOrNull { it.tmdb == p[1].toInt() } ?: throw FalloFuente(MotivoFallo.NoEncontrado)
            if (p.size == 2) return JSONObject().put("id", s.tmdb).put("name", s.nombre).put("backdrop_path", "/fondo${s.tmdb}.jpg").put(
                "seasons",
                JSONArray(s.episodios.groupBy { it.t }.map { (t, l) -> JSONObject().put("season_number", t).put("episode_count", l.size).put("air_date", l.first().dia) }),
            ).toString()
            val l = s.episodios.filter { it.t == p[3].toInt() }
            return JSONObject().put("episodes", JSONArray(l.map { e -> JSONObject().put("season_number", e.t).put("episode_number", e.n).put("name", e.nombre).put("air_date", e.dia).put("still_path", "/ep${s.tmdb}_${e.t}_${e.n}.jpg") })).toString()
        }
        if (p[0] == "movie") {
            val m = pelis.firstOrNull { it.tmdb == p[1].toInt() } ?: throw FalloFuente(MotivoFallo.NoEncontrado)
            return JSONObject().put("id", m.tmdb).put("title", m.nombre).put("release_date", m.fecha).put("backdrop_path", "/fondo${m.tmdb}.jpg").put(
                "release_dates",
                JSONObject().put("results", JSONArray(m.porPais.map { (c, l) -> JSONObject().put("iso_3166_1", c).put("release_dates", JSONArray(l.map { (tipo, dia) -> JSONObject().put("type", tipo).put("release_date", "${dia}T00:00:00.000Z") })) })),
            ).toString()
        }
        return JSONObject().put("results", JSONArray()).toString()
    }

    override suspend fun tvmaze(ruta: String): String {
        synchronized(pedidos) { pedidos += "tvmaze:$ruta" }
        falla()
        val s = series.firstOrNull { ruta.endsWith("=${it.imdb}") || ruta == "shows/${it.tmdb}/episodes" }?.takeIf { x -> x.episodios.any { it.hora != null } } ?: throw FalloFuente(MotivoFallo.NoEncontrado)
        if (ruta.startsWith("lookup")) return JSONObject().put("id", s.tmdb).toString()
        return JSONArray(s.episodios.map { e -> JSONObject().put("season", e.t).put("number", e.n).put("name", e.nombre).put("airdate", e.diaTvMaze).put("airtime", if (e.hora == null) "" else "20:00").put("airstamp", e.hora ?: "${e.diaTvMaze}T12:00:00+00:00") }).toString()
    }

    override suspend fun trakt(ruta: String): String? { falla(); return trakt?.invoke(ruta) }
    override suspend fun idTmdb(id: String, serie: Boolean): Int? { falla(); return if (serie) series.firstOrNull { it.imdb == id }?.tmdb else pelis.firstOrNull { it.imdb == id }?.tmdb }
    override suspend fun idImdb(tmdb: Int, serie: Boolean): String? { falla(); return if (serie) series.firstOrNull { it.tmdb == tmdb }?.imdb else pelis.firstOrNull { it.tmdb == tmdb }?.imdb }
    override suspend fun automaticos(): List<Seguido> = seguidos

    companion object {
        /** Unas semanas de estrenos alrededor del 21 de diciembre de 2026, para las capturas y las pruebas de navegación. */
        fun ejemplo(poster: (String, String, Long) -> String? = { _, _, _ -> null }): FuentesFalsas {
            fun semanal(t: Int, desde: String, n: Int, hora: String?, nombres: List<String> = emptyList()): Array<Ep> {
                val d = java.time.LocalDate.parse(desde)
                return Array(n) { i -> Ep(t, i + 1, "${d.plusWeeks(i.toLong())}", nombres.getOrNull(i) ?: "Episodio ${i + 1}", hora?.let { "${d.plusWeeks(i.toLong()).plusDays(1)}T$it" }) }
            }
            return FuentesFalsas()
                .serie(100088, "tt3581920", "The Last of Us", *semanal(3, "2026-12-07", 7, "02:00:00+00:00", listOf("Llegada", "La cabaña", "Seattle", "El estadio")), poster = poster("tt3581920", "The Last of Us", 0xFF2E4A3A))
                .serie(95396, "tt11280740", "Severance", *semanal(3, "2026-12-04", 8, "02:00:00+00:00"), poster = poster("tt11280740", "Severance", 0xFF3A4A5A))
                .serie(1, "tt1000001", "Tulsa King", *semanal(4, "2026-12-13", 6, null), poster = poster("tt1000001", "Tulsa King", 0xFF7A5A2E))
                .serie(2, "tt1000002", "Fallout", *semanal(3, "2026-12-16", 8, "08:00:00+00:00"), poster = poster("tt1000002", "Fallout", 0xFF2E5F7A))
                .serie(3, "tt1000003", "One Piece", *semanal(24, "2026-12-06", 6, "14:15:00+00:00"), poster = poster("tt1000003", "One Piece", 0xFF7A2E2E))
                .serie(4, "tt1000004", "Andor", *Array(6) { i -> Ep(3, i + 1, "2026-12-25", hora = "2026-12-25T08:00:00+00:00") }, poster = poster("tt1000004", "Andor", 0xFF4A4F5C))
                .pelicula(5, "tt2000001", "Dune: Parte Tres", "2026-12-18", mapOf("MX" to listOf(3 to "2026-12-25"), "US" to listOf(3 to "2026-12-18")), poster = poster("tt2000001", "Dune: Parte Tres", 0xFF6B3A2E))
                .pelicula(6, "tt2000002", "La Odisea", "2026-12-30", mapOf("US" to listOf(3 to "2026-12-30")), poster = poster("tt2000002", "La Odisea", 0xFF2E3F6B))
                .pelicula(7, "tt2000003", "Avengers: Doomsday", "2026-12-25", mapOf("MX" to listOf(3 to "2026-12-25", 4 to "2027-02-12")), poster = poster("tt2000003", "Avengers: Doomsday", 0xFF5A2E6B))
        }
    }
}
