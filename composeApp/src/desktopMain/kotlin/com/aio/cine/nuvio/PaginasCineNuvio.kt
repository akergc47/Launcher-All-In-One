package com.aio.cine.nuvio

import com.aio.cine.CompaniaCine
import com.aio.cine.EstadoCarga
import com.aio.cine.FilaCine
import com.aio.cine.PersonaCine
import com.aio.cine.TituloCine
import com.aio.cine.VistaPaginaCine
import com.nuvio.app.features.collection.FolderDetailUiState
import com.nuvio.app.features.tmdb.TmdbEntityBrowseData
import com.nuvio.app.features.tmdb.TmdbEntityKind
import com.nuvio.app.features.tmdb.TmdbEntityMediaType
import com.nuvio.app.features.tmdb.TmdbEntityRailType
import com.nuvio.app.features.tmdb.TmdbMetadataService
import com.nuvio.app.features.tmdb.TmdbSettingsRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import java.time.LocalDate
import java.time.Period
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Mexico = Locale("es", "MX")

/**
 * Personas en TMDB (con la clave de TMDB de Nuvio): las que coinciden con lo buscado y la página de una, con sus películas y
 * series. Sin clave no hay personas.
 */
internal object PersonasTmdb {
    private val json = Json { ignoreUnknownKeys = true }

    private suspend fun pedir(ruta: String, consulta: Map<String, String>): JsonObject? {
        val k = runCatching { TmdbSettingsRepository.effectiveApiKey() }.getOrDefault("").ifBlank { return null }
        val url = com.nuvio.app.features.tmdb.buildTmdbUrl(ruta, k, consulta)
        return runCatching { json.parseToJsonElement(com.nuvio.app.features.addons.httpGetText(url)) as JsonObject }.getOrNull()
    }

    suspend fun buscar(texto: String): List<PersonaCine> {
        val r = pedir("search/person", mapOf("query" to java.net.URLEncoder.encode(texto.trim(), "UTF-8"), "language" to "es-MX")) ?: return emptyList()
        return r.objetos("results").take(12).mapNotNull { p ->
            PersonaCine(p.texto("name") ?: return@mapNotNull null, oficio(p.texto("known_for_department")), p.texto("profile_path")?.let { "https://image.tmdb.org/t/p/w185$it" }, id = p.numero("id")?.toString())
        }
    }

    suspend fun pagina(p: PersonaCine): VistaPaginaCine {
        val vacia = VistaPaginaCine(EstadoCarga.Error, p.papel, p.nombre, foto = p.foto, mensaje = "No se pudo abrir la página de ${p.nombre}. Necesita conexión y una clave de TMDB.")
        val id = p.id ?: buscar(p.nombre).firstOrNull()?.id ?: return vacia
        return coroutineScope {
            val persona = async { pedir("person/$id", mapOf("language" to "es-MX")) }
            val creditos = async { pedir("person/$id/combined_credits", mapOf("language" to "es-MX")) }
            val yo = persona.await() ?: return@coroutineScope vacia
            // sin biografía en español, la de inglés
            val biografia = yo.texto("biography") ?: pedir("person/$id", mapOf("language" to "en-US"))?.texto("biography")
            paginaDePersona(p, yo, biografia, creditos.await(), LocalDate.now())
        }
    }
}

private fun JsonObject.texto(k: String): String? = (this[k] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }
private fun JsonObject.numero(k: String): Int? = (this[k] as? JsonPrimitive)?.intOrNull
private fun JsonObject.decimal(k: String): Double? = (this[k] as? JsonPrimitive)?.doubleOrNull
private fun JsonObject.objetos(k: String): List<JsonObject> = (this[k] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }

private fun oficio(t: String?): String? = when (t) {
    "Acting" -> "Actuación"; "Directing" -> "Dirección"; "Writing" -> "Guion"; "Production" -> "Producción"
    "Sound" -> "Música"; "Camera" -> "Fotografía"; "Editing" -> "Edición"; else -> t
}

/** La página de una persona con lo que da TMDB: cuándo nació (y murió), de dónde es, su biografía y lo que hizo. */
internal fun paginaDePersona(p: PersonaCine, yo: JsonObject, biografia: String?, creditos: JsonObject?, hoy: LocalDate): VistaPaginaCine {
    // de quien actúa, lo que actuó; de quien dirige o escribe, lo que hizo detrás de cámaras (y si no hay, lo otro)
    val actua = yo.texto("known_for_department").let { it == null || it == "Acting" }
    val reparto = creditos?.objetos("cast").orEmpty(); val equipo = creditos?.objetos("crew").orEmpty()
    val suyos = (if (actua) reparto.ifEmpty { equipo } else equipo.ifEmpty { reparto })
        // los programas de entrevistas y noticias, donde solo salió de invitado, no cuentan
        .filter { x -> !(actua && x.texto("media_type") == "tv" && (x["genre_ids"] as? JsonArray).orEmpty().any { (it as? JsonPrimitive)?.intOrNull in listOf(10767, 10763) }) }
        .distinctBy { "${it.texto("media_type")}:${it.numero("id")}" }
        .sortedByDescending { (it.decimal("vote_count") ?: 0.0) + (it.decimal("popularity") ?: 0.0) }
    fun fila(tipoTmdb: String, clave: String, titulo: String): FilaCine {
        val tv = tipoTmdb == "tv"
        val l = suyos.filter { it.texto("media_type") == tipoTmdb }.mapNotNull { x ->
            TituloCine(
                id = "tmdb:${x.numero("id") ?: return@mapNotNull null}", tipo = if (tv) "series" else "movie", nombre = x.texto("title") ?: x.texto("name") ?: return@mapNotNull null,
                poster = x.texto("poster_path")?.let { "https://image.tmdb.org/t/p/w500$it" }, fondo = x.texto("backdrop_path")?.let { "https://image.tmdb.org/t/p/w1280$it" },
                anio = (x.texto("release_date") ?: x.texto("first_air_date"))?.take(4), descripcion = x.texto("overview"),
                calificaciones = x.decimal("vote_average")?.takeIf { it > 0 }?.let { listOf("TMDB" to "${(it * 10).toInt()} %") } ?: emptyList(),
            )
        }
        return FilaCine(clave, titulo, titulos = l)
    }
    return VistaPaginaCine(
        EstadoCarga.Listo, antetitulo = p.papel ?: oficio(yo.texto("known_for_department")), titulo = yo.texto("name") ?: p.nombre,
        linea = lineaDePersona(yo.texto("birthday"), yo.texto("deathday"), yo.texto("place_of_birth"), hoy), texto = biografia,
        foto = yo.texto("profile_path")?.let { "https://image.tmdb.org/t/p/h632$it" } ?: p.foto,
        filas = listOf(fila("movie", "persona:peliculas", "Películas"), fila("tv", "persona:series", "Series")).filter { it.titulos.isNotEmpty() },
        mensaje = if (suyos.isEmpty()) "TMDB no tiene películas ni series de esta persona." else null,
    )
}

/** «Nació el 8 de junio de 1965 (61 años) • Nueva York» o «1940 – 2020 (80 años) • …». */
internal fun lineaDePersona(nacio: String?, murio: String?, lugar: String?, hoy: LocalDate): String? {
    fun dia(t: String?) = t?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() }
    val largo = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Mexico)
    val n = dia(nacio); val m = dia(murio)
    val vida = when {
        n != null && m != null -> "${n.format(largo)} – ${m.format(largo)} (${Period.between(n, m).years} años)"
        n != null -> "Nació el ${n.format(largo)} (${Period.between(n, hoy).years} años)"
        m != null -> "Murió el ${m.format(largo)}"
        else -> null
    }
    return listOfNotNull(vida, lugar).joinToString(" • ").ifEmpty { null }
}

/** La página de una productora o de una cadena: sus filas de TMDB (necesita «Enriquecer con TMDB» en Configuración › Cine). */
internal suspend fun paginaDeCompania(k: CompaniaCine): VistaPaginaCine {
    val vacia = VistaPaginaCine(EstadoCarga.Error, if (k.esCadena) "Cadena" else "Productora", k.nombre, logo = k.logo)
    if (!TmdbSettingsRepository.snapshot().enabled) return vacia.copy(mensaje = "Para ver lo de ${k.nombre}, enciende «Enriquecer con TMDB» en Configuración › Cine.")
    val id = k.id ?: return vacia.copy(mensaje = "TMDB no tiene la página de ${k.nombre}.")
    val d = runCatching { TmdbMetadataService.fetchEntityBrowse(if (k.esCadena) TmdbEntityKind.NETWORK else TmdbEntityKind.COMPANY, id, if (k.esCadena) "series" else "movie", k.nombre) }.getOrNull()
        ?: return vacia.copy(mensaje = "No se pudo abrir la página de ${k.nombre}.")
    return d.aPagina(k)
}

internal fun TmdbEntityBrowseData.aPagina(k: CompaniaCine): VistaPaginaCine {
    val filas = rails.filter { it.items.isNotEmpty() }.map { r ->
        val que = if (r.mediaType == TmdbEntityMediaType.TV) "Series" else "Películas"
        val cuales = when (r.railType) { TmdbEntityRailType.POPULAR -> "populares"; TmdbEntityRailType.TOP_RATED -> "mejor calificadas"; TmdbEntityRailType.RECENT -> "recientes" }
        FilaCine("compania:${r.mediaType}:${r.railType}", "$que $cuales", titulos = r.items.map { it.aTitulo() })
    }
    return VistaPaginaCine(
        if (filas.isEmpty()) EstadoCarga.Vacio else EstadoCarga.Listo, if (k.esCadena) "Cadena" else "Productora", header.name,
        linea = listOfNotNull(header.secondaryLabel, header.originCountry?.let(::pais)).filter { it.isNotBlank() }.distinct().joinToString(" · ").ifEmpty { null },
        texto = header.description, logo = header.logo ?: k.logo, filas = filas, mensaje = if (filas.isEmpty()) "TMDB no tiene películas ni series de ${header.name}." else null,
    )
}

/** Una carpeta de una colección: una fila por cada uno de sus catálogos («carpeta:N», N su lugar entre las pestañas de Nuvio). */
internal fun FolderDetailUiState.aPagina(posteres: (TituloCine) -> TituloCine): VistaPaginaCine {
    val f = folder ?: return VistaPaginaCine(if (isLoading) EstadoCarga.Cargando else EstadoCarga.Error, mensaje = if (isLoading) null else "Esa carpeta ya no está en tus colecciones.")
    val filas = tabs.withIndex().filter { !it.value.isAllTab && it.value.items.isNotEmpty() }.map { (i, t) ->
        FilaCine("$FilaDeCarpeta$i", listOf(t.label, t.typeLabel).filter { it.isNotBlank() }.distinct().joinToString(" · "), titulos = t.items.map { posteres(it.aTitulo()) }.distinctBy { it.clave })
    }
    return VistaPaginaCine(
        when { filas.isNotEmpty() -> EstadoCarga.Listo; isLoading -> EstadoCarga.Cargando; tabs.any { it.error != null } -> EstadoCarga.Error; else -> EstadoCarga.Vacio },
        antetitulo = collectionTitle.ifBlank { null }, titulo = f.title, logo = f.titleLogoUrl, fondo = f.heroBackdropUrl, filas = filas,
        mensaje = if (filas.isNotEmpty() || isLoading) null else tabs.firstNotNullOfOrNull { it.error }?.let { "No se pudo leer esta carpeta: $it" } ?: "Esta carpeta está vacía.",
    )
}

internal const val FilaDeCarpeta = "carpeta:"

/** Los códigos de los países por su nombre en inglés (así los escriben muchos complementos, como Cinemeta). */
private val paisesEnIngles: Map<String, String> by lazy { Locale.getISOCountries().associateBy { Locale.Builder().setRegion(it).build().getDisplayCountry(Locale.ENGLISH).lowercase() } + mapOf("usa" to "US", "uk" to "GB") }

/** «Estados Unidos» de «US» o de «United States» (si no lo conoce, tal cual). */
internal fun pais(t: String): String = t.split(',').joinToString(", ") { p ->
    val k = p.trim()
    val codigo = if (k.length == 2 && k.all { it.isLetter() }) k.uppercase() else paisesEnIngles[k.lowercase()] ?: return@joinToString k
    Locale.Builder().setRegion(codigo).build().getDisplayCountry(Mexico).ifBlank { k }
}

/** «Inglés» de «en». */
internal fun idioma(t: String): String {
    val k = t.trim()
    return (if (k.length in 2..3 && k.all { it.isLetter() }) Locale.forLanguageTag(k.lowercase()).getDisplayLanguage(Mexico).ifBlank { k } else k).replaceFirstChar { it.uppercase() }
}
