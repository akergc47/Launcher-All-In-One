package com.aio.cine.nuvio

import com.aio.cine.FormaCarpeta
import com.aio.cine.NivelAviso
import com.aio.cine.PersonaCine
import com.aio.cine.TituloCine
import com.aio.cine.calendario.OrigenSeguido
import com.nuvio.app.features.collection.Collection
import com.nuvio.app.features.collection.CollectionFolder
import com.nuvio.app.features.details.MetaCompany
import com.nuvio.app.features.details.MetaDetails
import com.nuvio.app.features.details.MetaExternalRating
import com.nuvio.app.features.details.MetaPerson
import com.nuvio.app.features.details.MetaVideo
import com.nuvio.app.features.home.PosterShape
import com.nuvio.app.features.library.LibraryItem
import com.nuvio.app.features.player.ParentalGuideResult
import com.nuvio.app.features.watchprogress.WatchProgressEntry
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Lo de Nuvio como lo muestra Cine: fichas, colecciones, personas, la guía para padres y qué entra solo al calendario. */
class CineNuvioTest {
    private val serie = MetaDetails(
        id = "tt14452776", type = "series", name = "Tulsa King", releaseInfo = "2022-", status = "Returning Series", imdbRating = "7.9", ageRating = "B-15", runtime = "36 min",
        externalRatings = listOf(MetaExternalRating("imdb", 7.9), MetaExternalRating("tmdb", 82.0)), director = listOf("Taylor Sheridan"), country = "US", language = "en",
        cast = listOf(MetaPerson("Sylvester Stallone", "Dwight", tmdbId = 16483)), networks = listOf(MetaCompany("Paramount+", tmdbId = 4330)),
        videos = listOf(MetaVideo("tt:0:1", "Especial", season = 0, episode = 1), MetaVideo("tt:2:1", "Dos", season = 2, episode = 1), MetaVideo("tt:1:1", "Uno", season = 1, episode = 1, rating = 8.13), MetaVideo("x", "Sin número")),
    )

    @Test fun laFichaDeUnaSerie() {
        val f = fichaDe(serie, enBiblioteca = true, vistos = emptySet(), progreso = emptyList())
        assertEquals("Creador: Taylor Sheridan", f.creditos)
        assertEquals(listOf(1, 2, 0), f.temporadas, "los especiales, al final")
        assertEquals(3, f.episodios.size)
        assertEquals("8.1", f.episodios.first { it.temporada == 1 }.calificacion)
        assertEquals(listOf("IMDb" to "7.9", "tmdb" to "82 %"), f.titulo.calificaciones)
        assertEquals("Estados Unidos", f.pais)
        assertEquals("Inglés", f.idioma)
        assertEquals("2022-", f.fecha)
        assertEquals("16483", f.reparto.single().id)
        assertTrue(f.cadenas.single().esCadena)
        assertNull(f.reanudar)
    }

    @Test fun lasFechasDeLaFicha() {
        assertEquals("2008-2013", fechaDeFicha(serie.copy(releaseInfo = "2008", status = "Ended", lastAirDate = "2013-09-29")))
        assertEquals("2008-2013", fechaDeFicha(serie.copy(releaseInfo = "2008–2013", status = "Ended")))
        assertEquals("2019", fechaDeFicha(serie.copy(releaseInfo = "2019", status = "Ended", lastAirDate = "2019-06-03")))
        assertEquals("2024", fechaDeFicha(serie.copy(type = "movie", releaseInfo = "2024", status = "Released")))
        assertNull(fechaDeFicha(serie.copy(releaseInfo = null)))
    }

    @Test fun losCodigosDePaisYDeIdioma() {
        assertEquals("Estados Unidos, Reino Unido", pais("US, GB"))
        assertEquals("México", pais("México"))
        assertEquals("Canadá, Estados Unidos", pais("Canada, United States"))
        assertEquals("Japonés", idioma("ja"))
        assertEquals("Español", idioma("Español"))
    }

    @Test fun elEncabezadoCompletaLoQueFaltaSinCambiarLoSuyo() {
        val t = TituloCine("tt14452776", "series", "Tulsa King", poster = "mio", descripcion = "La mía")
        val c = t.con(serie.copy(poster = "otro", logo = "logo", description = "Otra"))
        assertEquals("mio", c.poster); assertEquals("La mía", c.descripcion)
        assertEquals("logo", c.logo); assertEquals("36 min", c.duracion); assertEquals("Returning Series", c.estado)
    }

    @Test fun laGuiaParaPadresDeLaMasFuerteALaMasLeve() {
        val g = ParentalGuideResult(nudity = "mild", violence = "moderate", profanity = "severe", alcohol = "none", frightening = null).avisos()
        assertEquals(listOf("Lenguaje inapropiado" to NivelAviso.Severo, "Violencia" to NivelAviso.Moderado, "Desnudez" to NivelAviso.Leve), g.map { it.tema to it.nivel })
    }

    @Test fun unaColeccionEsUnaFilaDeCarpetas() {
        val c = Collection(
            id = "streaming", title = "Streaming",
            folders = listOf(CollectionFolder("netflix", "Netflix", coverImageUrl = "n.png", focusGifUrl = "n.gif", tileShape = "landscape", hideTitle = true), CollectionFolder("max", "Max", focusGifUrl = "m.gif", focusGifEnabled = false, coverEmoji = "M")),
        )
        val f = c.aFila("Mis plataformas")
        assertEquals("collection_streaming" to "Mis plataformas", f.clave to f.titulo)
        assertEquals(FormaCarpeta.Apaisada to "n.gif", f.carpetas[0].forma to f.carpetas[0].gif)
        assertEquals(FormaCarpeta.Poster to null, f.carpetas[1].forma to f.carpetas[1].gif, "el GIF apagado no se usa")
    }

    @Test fun laPaginaDeUnaPersona() {
        val yo = Json.parseToJsonElement("""{"name":"Annabella Sciorra","known_for_department":"Acting","birthday":"1960-03-29","deathday":null,"place_of_birth":"Nueva York","profile_path":"/a.jpg"}""").jsonObject
        val creditos = Json.parseToJsonElement(
            """{"cast":[
            {"id":1,"media_type":"movie","title":"Poca","release_date":"1999-01-01","vote_count":3,"popularity":1.0},
            {"id":2,"media_type":"movie","title":"Mucha","release_date":"1991-01-01","vote_count":900,"popularity":9.0,"vote_average":7.44,"poster_path":"/p.jpg"},
            {"id":2,"media_type":"movie","title":"Mucha","vote_count":900,"popularity":9.0},
            {"id":3,"media_type":"tv","name":"Una serie","first_air_date":"2001-03-04","vote_count":50,"popularity":2.0},
            {"id":4,"media_type":"tv","name":"Entrevistas","genre_ids":[10767],"vote_count":5000,"popularity":99.0}],"crew":[{"id":9,"media_type":"movie","title":"Dirigida"}]}""",
        ).jsonObject
        val v = paginaDePersona(PersonaCine("Annabella Sciorra", "Gloria"), yo, "Bio", creditos, LocalDate.parse("2026-12-21"))
        assertEquals("Nació el 29 de marzo de 1960 (66 años) • Nueva York", v.linea)
        assertEquals("Gloria", v.antetitulo)
        assertEquals(listOf("Películas" to listOf("Mucha", "Poca"), "Series" to listOf("Una serie")), v.filas.map { f -> f.titulo to f.titulos.map { it.nombre } })
        assertEquals("tmdb:2", v.filas[0].titulos[0].id)
        assertEquals("1 de enero de 1940 – 2 de enero de 2020 (80 años)", lineaDePersona("1940-01-01", "2020-01-02", null, LocalDate.parse("2026-12-21")))
        assertNull(lineaDePersona(null, null, null, LocalDate.parse("2026-12-21")))
    }

    @Test fun loQueEntraSoloAlCalendario() {
        fun l(id: String, tipo: String, anio: String?) = LibraryItem(id = id, type = tipo, name = id, poster = null, banner = null, logo = null, description = null, releaseInfo = anio, imdbRating = null, genres = emptyList(), posterShape = PosterShape.Poster, savedAtEpochMs = 0)
        fun p(id: String, s: Int?) = WatchProgressEntry(contentType = "series", parentMetaId = id, parentMetaType = "series", videoId = "$id:1:1", title = id, seasonNumber = s, episodeNumber = 1, lastPositionMs = 1, durationMs = 10, lastUpdatedEpochMs = 1)
        val s = seguidosDe(
            listOf(l("tt1", "series", "2010-"), l("tt2", "movie", "2027"), l("tt3", "movie", "1994"), l("tt4", "movie", null), l("tmdb:77", "series", null), l("plex:9", "series", null)),
            listOf(p("tt1", 2), p("tt8", 1), p("tt8", 1), p("tt9", null)), 2026,
        )
        assertEquals(listOf("series:tt1", "movie:tt2", "movie:tt4", "series:tmdb:77", "series:tt8"), s.map { it.clave }, "las películas viejas y lo de tus servidores no; lo repetido, una vez")
        assertEquals(77, s[3].tmdb); assertEquals("tt1", s[0].imdb)
        assertEquals(OrigenSeguido.Viendo, s.last().origen)
    }
}
