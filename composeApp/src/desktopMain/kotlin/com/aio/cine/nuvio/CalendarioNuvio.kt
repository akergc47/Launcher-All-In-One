package com.aio.cine.nuvio

import com.aio.cine.calendario.FalloFuente
import com.aio.cine.calendario.FuentesCalendario
import com.aio.cine.calendario.MotivoFallo
import com.aio.cine.calendario.OrigenSeguido
import com.aio.cine.calendario.Seguido
import com.nuvio.app.features.addons.httpRequestRaw
import com.nuvio.app.features.library.LibraryItem
import com.nuvio.app.features.library.LibraryRepository
import com.nuvio.app.features.tmdb.TmdbSettingsRepository
import com.nuvio.app.features.tmdb.buildTmdbUrl
import com.nuvio.app.features.trakt.TraktAuthRepository
import com.nuvio.app.features.watchprogress.WatchProgressEntry
import com.nuvio.app.features.watchprogress.WatchProgressRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/**
 * De dónde saca sus fechas el Calendario de Cine: TMDB con la clave que ya usa Nuvio (la tuya o la de la compilación), la
 * cuenta de Trakt si está conectada y TVmaze (sin cuenta ni clave; solo recibe el id de IMDb de cada serie) para las horas.
 */
internal object CalendarioNuvio : FuentesCalendario {
    private val json = Json { ignoreUnknownKeys = true }

    private fun clave(): String = runCatching { TmdbSettingsRepository.effectiveApiKey() }.getOrDefault("")
    override val hayTmdb: Boolean get() = clave().isNotBlank()

    override suspend fun tmdb(ruta: String, consulta: Map<String, String>): String {
        val k = clave().ifBlank { throw FalloFuente(MotivoFallo.ClaveRechazada, "sin clave de TMDB") }
        return pedir(buildTmdbUrl(ruta, k, consulta))
    }

    override suspend fun tvmaze(ruta: String): String = pedir("https://api.tvmaze.com/$ruta")

    override suspend fun trakt(ruta: String): String? {
        val cabeceras = TraktAuthRepository.authorizedHeaders() ?: return null
        return pedir("${com.nuvio.app.features.trakt.TraktCredentials.apiBaseUrl}/$ruta", cabeceras)
    }

    private suspend fun pedir(url: String, cabeceras: Map<String, String> = emptyMap()): String {
        val r = try {
            httpRequestRaw("GET", url, mapOf("Accept" to "application/json") + cabeceras, "")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // nunca se dice la dirección en el error: lleva la clave
            throw FalloFuente(MotivoFallo.SinConexion, e::class.simpleName)
        }
        return when {
            r.status in 200..299 -> r.body
            r.status == 401 || r.status == 403 -> throw FalloFuente(MotivoFallo.ClaveRechazada, "${r.status}")
            r.status == 404 -> throw FalloFuente(MotivoFallo.NoEncontrado)
            else -> throw FalloFuente(MotivoFallo.Otro, "${r.status}")
        }
    }

    override suspend fun idTmdb(id: String, serie: Boolean): Int? {
        id.removePrefix("tmdb:").takeIf { id.startsWith("tmdb:") }?.let { return it.substringBefore(':').toIntOrNull() }
        if (!id.startsWith("tt")) return null
        val j = json.parseToJsonElement(tmdb("find/${id.substringBefore(':')}", mapOf("external_source" to "imdb_id"))) as? JsonObject ?: return null
        val l = j[if (serie) "tv_results" else "movie_results"] as? JsonArray
        return ((l?.firstOrNull() as? JsonObject)?.get("id") as? JsonPrimitive)?.intOrNull
    }

    override suspend fun idImdb(tmdb: Int, serie: Boolean): String? {
        val j = json.parseToJsonElement(tmdb("${if (serie) "tv" else "movie"}/$tmdb/external_ids")) as? JsonObject ?: return null
        return (j["imdb_id"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.startsWith("tt") }
    }

    override suspend fun automaticos(): List<Seguido> {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { ArranqueCine.preparar() }
        ArranqueCine.listo.first { it }
        LibraryRepository.ensureLoaded()
        WatchProgressRepository.ensureLoaded()
        val p = WatchProgressRepository.uiState.value
        return seguidosDe(LibraryRepository.uiState.value.items, p.entries.filter { it.parentMetaId !in p.hiddenContentIds }, java.time.Year.now().value)
    }
}

/**
 * Lo que entra solo al calendario: de la biblioteca, las series y las películas que aún pueden estrenarse (las de años pasados
 * no), y las series que estás viendo. Solo con id de IMDb o de TMDB (lo de tus servidores no tiene fechas que buscar).
 */
internal fun seguidosDe(biblioteca: List<LibraryItem>, progreso: List<WatchProgressEntry>, anio: Int): List<Seguido> {
    fun util(id: String) = id.startsWith("tt") || id.startsWith("tmdb:")
    fun imdb(id: String) = id.takeIf { it.startsWith("tt") }?.substringBefore(':')
    fun tmdb(id: String) = id.takeIf { it.startsWith("tmdb:") }?.removePrefix("tmdb:")?.substringBefore(':')?.toIntOrNull()
    val guardados = biblioteca.filter { util(it.id) || it.imdbId != null || it.tmdbId != null }.mapNotNull { l ->
        val de = l.releaseInfo?.take(4)?.toIntOrNull()
        val pelicula = l.type == "movie"
        if (pelicula && de != null && de < anio - 1) return@mapNotNull null
        Seguido(l.id, if (pelicula) "movie" else "series", l.name, l.poster, de, OrigenSeguido.Biblioteca, l.tmdbId ?: tmdb(l.id), l.imdbId ?: imdb(l.id))
    }
    val viendo = progreso.filter { it.seasonNumber != null && util(it.parentMetaId) }.distinctBy { it.parentMetaId }
        .map { Seguido(it.parentMetaId, "series", it.title, it.poster, null, OrigenSeguido.Viendo, tmdb(it.parentMetaId), imdb(it.parentMetaId)) }
    return (guardados + viendo).distinctBy { it.clave }
}
