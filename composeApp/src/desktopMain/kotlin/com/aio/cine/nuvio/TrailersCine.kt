package com.aio.cine.nuvio

import com.aio.cine.TituloCine
import com.aio.musica.motor.YouTubeMusica
import com.nuvio.app.features.addons.httpGetText
import com.nuvio.app.features.details.MetaDetailsRepository
import com.nuvio.app.features.tmdb.TmdbService
import com.nuvio.app.features.tmdb.TmdbSettingsRepository
import com.nuvio.app.features.tmdb.buildTmdbUrl
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.text.Normalizer
import java.util.concurrent.ConcurrentHashMap

/*
 * De dónde sale el tráiler de cada título. Se juntan los del complemento (Cinemeta: `trailers` y `trailerStreams`) y los de TMDB en
 * tu idioma, en inglés y en los demás; gana el que esté hablado en tu idioma. Si ninguno lo está, se busca en YouTube
 * «<título> <año> tráiler oficial latino». Lo que quede se ordena del mejor al peor, porque muchos videos ya no existen o están
 * bloqueados: quien lo reproduce prueba con el siguiente.
 */

/** Un video de YouTube que puede ser el tráiler. */
internal data class CandidatoTrailer(
    val id: String,
    val nombre: String = "",
    /** «es», «en»… y «MX», «ES»… si se saben. */
    val idioma: String? = null,
    val region: String? = null,
    val tipo: String = "Trailer",
    val oficial: Boolean = false,
    val temporada: Int? = null,
)

/** Lo que se sabe del título para buscarlo: sus nombres (el de tu idioma primero), su año y su idioma original. */
internal data class DatosTitulo(val nombres: List<String>, val anio: Int?, val esSerie: Boolean, val candidatos: List<CandidatoTrailer> = emptyList(), val original: String? = null)

internal class VideoEncontrado(val id: String, val titulo: String, val canal: String, val segundos: Long)

/** De dónde se leen. Cada una puede fallar (sin red): entonces se sigue con las demás y el resultado dura poco. */
internal interface FuentesTrailer {
    /** null: ningún complemento conoce el título. */
    suspend fun complemento(t: TituloCine): DatosTitulo?
    /** [idioma]: «es-419», «en»… null: el original. Devuelve null si no hay clave de TMDB o no lo encuentra. */
    suspend fun tmdb(t: TituloCine, idioma: String?): DatosTitulo?
    suspend fun buscar(texto: String): List<VideoEncontrado>
}

internal class CadenaTrailers(private val fuentes: FuentesTrailer, private val archivo: File? = null, private val ahora: () -> Long = System::currentTimeMillis) {
    @Serializable
    private class Guardado(val ids: List<String>, val hasta: Long)

    private val json = Json { ignoreUnknownKeys = true }
    private val guardados: ConcurrentHashMap<String, Guardado> by lazy {
        ConcurrentHashMap(runCatching { json.decodeFromString<Map<String, Guardado>>(archivo!!.readText()) }.getOrDefault(emptyMap()).filterValues { it.hasta > ahora() })
    }

    @Volatile private var sinYouTubeHasta = 0L

    /** Los videos que pueden ser el tráiler de [t], del mejor al peor (vacío: no tiene). [idioma]: el de audio preferido (null: el original). */
    suspend fun buscar(t: TituloCine, idioma: String?): List<String> {
        val clave = "${t.clave}|${idioma.orEmpty()}"
        guardados[clave]?.takeIf { it.hasta > ahora() }?.let { return it.ids }
        var fallas = 0
        suspend fun <T : Any> pedir(limiteMs: Long = 12_000L, que: suspend () -> T?): T? {
            var respondio = false
            return try { withTimeoutOrNull(limiteMs) { que().also { respondio = true } } } catch (e: CancellationException) { throw e } catch (_: Exception) { null }.also { if (!respondio) fallas++ }
        }
        // si YouTube pide esperar, no se le insiste en cada título; y teniendo ya algo que mostrar, no se le espera mucho
        suspend fun enYouTube(texto: String, hay: Boolean): List<VideoEncontrado> {
            if (ahora() < sinYouTubeHasta) { fallas++; return emptyList() }
            val antes = fallas
            return pedir(if (hay) 4_000L else 12_000L) { fuentes.buscar(texto.replace(Regex("\\s+"), " ").trim()) }.orEmpty().also { if (fallas > antes) sinYouTubeHasta = ahora() + 3 * Minuto }
        }

        val deComplemento = pedir { fuentes.complemento(t) }
        val deTmdb = pedir { fuentes.tmdb(t, idioma) }
        val original = deTmdb?.original ?: deComplemento?.original
        val anio = deTmdb?.anio ?: deComplemento?.anio ?: t.anio?.let(::primerAnio)
        val serie = deTmdb?.esSerie ?: (t.tipo != "movie")
        val nombres = (deTmdb?.nombres.orEmpty() + deComplemento?.nombres.orEmpty() + t.nombre).filter { it.isNotBlank() }.distinctBy(::llano)
        var todos = (deComplemento?.candidatos.orEmpty() + deTmdb?.candidatos.orEmpty()).unir()

        // ninguno hablado en tu idioma: a YouTube
        val nota = todos.maxOfOrNull { notaIdioma(it, idioma, original) } ?: 0
        if (nota < NotaPerfecta && idioma != null && !(original != null && mismoIdioma(original, idioma))) {
            val vistos = enYouTube("${nombres.first()} ${anio ?: ""} ${palabrasDeTrailer(idioma)}", todos.isNotEmpty())
            todos = (todos + vistos.aceptar(nombres, anio, serie).map { it.copy(idioma = idiomaDelNombre(it.nombre)) }).unir()
        }
        if (todos.isEmpty()) for (n in nombres.take(2)) {
            todos = enYouTube("$n ${anio ?: ""} trailer oficial", false).aceptar(nombres, anio, serie)
            if (todos.isNotEmpty()) break
        }
        val ids = ordenar(todos, idioma, original).map { it.id }.take(6)
        val dura = when { fallas > 0 && ids.isEmpty() -> 10 * Minuto; fallas > 0 -> 3 * Hora; ids.isEmpty() -> 24 * Hora; else -> 14 * 24 * Hora }
        guardados[clave] = Guardado(ids, ahora() + dura)
        if (dura >= 3 * Hora) guardar()
        return ids
    }

    /**
     * Los videos que pueden ser el tráiler del videojuego [nombre] hablado en [idioma], del mejor al peor. Solo los que dicen
     * estarlo; con español latino, uno doblado en España no cuenta (se prefiere en inglés con subtítulos). Se recuerda.
     */
    suspend fun buscarJuego(nombre: String, anio: Int?, idioma: String): List<String> =
        deJuego("juego2:${llano(nombre)}|$idioma", "$nombre ${palabrasDeTrailer(idioma)} videojuego", nombre, anio) { l ->
            ordenar(l.filter { notaIdioma(it, idioma, null) >= if (esLatino(idioma)) 5 else 4 }, idioma, null)
        }

    /** Los que están en inglés (o en su idioma original): primero los que dicen traer subtítulos en [idioma]. A los demás se les ponen los de YouTube. */
    suspend fun buscarJuegoEnIngles(nombre: String, anio: Int?, idioma: String): List<String> =
        deJuego("juego-en:${llano(nombre)}|$idioma", "$nombre official trailer", nombre, anio) { l ->
            val conSubtitulos = l.filter { notaIdioma(it, idioma, null) == 3 }
            conSubtitulos + l.filter { it !in conSubtitulos && (it.idioma == null || it.idioma == "en") }.sortedWith(compareByDescending<CandidatoTrailer> { it.tipo == "Trailer" }.thenByDescending { it.oficial })
        }

    private suspend fun deJuego(clave: String, texto: String, nombre: String, anio: Int?, elegir: (List<CandidatoTrailer>) -> List<CandidatoTrailer>): List<String> {
        guardados[clave]?.takeIf { it.hasta > ahora() }?.let { return it.ids }
        if (ahora() < sinYouTubeHasta) return emptyList()
        val vistos = try { withTimeoutOrNull(8_000L) { fuentes.buscar(texto) } } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
        if (vistos == null) { sinYouTubeHasta = ahora() + 3 * Minuto; return emptyList() }
        val utiles = vistos.map { VideoEncontrado(it.id, it.titulo.replace(DeVideojuego, " "), it.canal, it.segundos) }
            .aceptar(listOf(nombre), anio, serie = false).map { it.copy(idioma = idiomaDelNombre(it.nombre)) }
        val ids = elegir(utiles).map { it.id }.take(4)
        guardados[clave] = Guardado(ids, ahora() + (if (ids.isEmpty()) 3 * 24 else 14 * 24) * Hora)
        guardar()
        return ids
    }

    /** Ninguno se pudo abrir: se vuelven a buscar pasado un rato, no en dos semanas. */
    fun ningunoSirvio(t: TituloCine, idioma: String?) {
        val clave = "${t.clave}|${idioma.orEmpty()}"
        guardados[clave]?.let { guardados[clave] = Guardado(it.ids, minOf(it.hasta, ahora() + 12 * Hora)) }
    }

    @Synchronized
    private fun guardar() {
        val f = archivo ?: return
        runCatching {
            // los más nuevos; con miles, el archivo no crece sin fin
            val m = guardados.entries.filter { it.value.hasta > ahora() + Hora }.sortedByDescending { it.value.hasta }.take(3000).associate { it.key to it.value }
            f.parentFile?.mkdirs()
            f.writeText(json.encodeToString(m))
        }
    }

    internal companion object {
        const val Minuto = 60_000L
        const val Hora = 60 * Minuto
        const val NotaPerfecta = 6

        private val Latinoamerica = setOf("MX", "AR", "CL", "CO", "PE", "VE", "UY", "EC", "BO", "PY", "CR", "PA", "GT", "HN", "SV", "NI", "DO", "CU", "PR", "US")
        private val DiceLatino = Regex("""(?i)\blatino(?:am[eé]rica)?\b|\blatam\b|\bdoblad[oa]\b|\bes-419\b|\bdoblaje latino\b""")
        private val DiceCastellano = Regex("""(?i)\bcastellano\b|\bespa[ñn]a\b""")
        private val DiceSubtitulado = Regex("""(?i)\bsubt[ií]tul\w*|\bsub(?:s|bed|titled)?\b|\bvose?\b""")
        private val DiceEspanol = Regex("""(?i)\bespa[ñn]ol\b|\btr[aá]iler oficial\b""")

        /** Lo que llevan los tráileres de juegos además de su nombre («PS5», «PC Games», «videojuego»). */
        private val DeVideojuego = Regex("""(?i)\b(?:videojuegos?|video\s?games?|juego|games?|ps\s?[45]|playstation(?:\s?[45])?|xbox(?: series(?: x\|?s?)?| one)?|nintendo|switch(?: 2)?|pc|steam|epic games|lanzamiento|launch|cinem[aá]tico|cinematic|anuncio|announcement|historia|story)\b""")

        /** «PlayStation España» sube doblajes de España y «Xbox Latinoamérica», latinos. null: el canal no lo dice. */
        fun regionDelCanal(canal: String): String? = when {
            Regex("""(?i)\bespa[ñn]a\b|\bspain\b""").containsMatchIn(canal) -> "ES"
            Regex("""(?i)latino|\blatam\b|\bm[eé]xico\b|\blatin america\b""").containsMatchIn(canal) -> "MX"
            else -> null
        }

        fun mismoIdioma(a: String, b: String) = a.substringBefore('-').equals(b.substringBefore('-'), true)
        private fun esLatino(idioma: String) = idioma.equals("es-419", true) || idioma.equals("es-MX", true)

        /** El idioma que se lee en el título de un video («Avatar | Tráiler Oficial Doblado» es español). */
        fun idiomaDelNombre(n: String): String? = when {
            DiceLatino.containsMatchIn(n) || DiceCastellano.containsMatchIn(n) || DiceEspanol.containsMatchIn(n) -> "es"
            else -> null
        }

        /**
         * Qué tan hablado en tu idioma está, de 0 a [NotaPerfecta]. Con español latino: doblado al latino, español sin decir de dónde,
         * de España, original con subtítulos en español y, al final, el original solo.
         */
        fun notaIdioma(c: CandidatoTrailer, idioma: String?, original: String?): Int {
            val suIdioma = c.idioma ?: idiomaDelNombre(c.nombre)
            val sub = DiceSubtitulado.containsMatchIn(c.nombre)
            if (idioma == null) return if (original != null && suIdioma != null && mismoIdioma(suIdioma, original)) NotaPerfecta else if (suIdioma == null || suIdioma == "en") 4 else if (sub) 3 else 1
            if (suIdioma == null || !mismoIdioma(suIdioma, idioma)) return if (original != null && suIdioma != null && mismoIdioma(suIdioma, original)) 2 else if (suIdioma == null || suIdioma == "en") 2 else 1
            // una película de tu idioma no necesita doblaje
            if (original != null && mismoIdioma(original, idioma) && !sub) return NotaPerfecta
            if (!esLatino(idioma)) return when { sub -> 3; idioma.equals("es", true) && (DiceLatino.containsMatchIn(c.nombre) || c.region in Latinoamerica) -> 4; else -> NotaPerfecta }
            val castellano = DiceCastellano.containsMatchIn(c.nombre) || (c.region == "ES" && !DiceLatino.containsMatchIn(c.nombre))
            return when {
                sub -> 3
                castellano -> 4
                DiceLatino.containsMatchIn(c.nombre) || c.region in Latinoamerica -> NotaPerfecta
                else -> 5
            }
        }

        fun ordenar(l: List<CandidatoTrailer>, idioma: String?, original: String?): List<CandidatoTrailer> = l.sortedWith(
            compareByDescending<CandidatoTrailer> { notaIdioma(it, idioma, original) }
                .thenByDescending { when (it.tipo.lowercase()) { "trailer" -> 3; "teaser" -> 2; "clip" -> 1; else -> 0 } }
                .thenBy { it.temporada != null }.thenByDescending { it.oficial },
        )

        /** El mismo video dos veces: se queda lo que se sepa de cada uno. */
        private fun List<CandidatoTrailer>.unir(): List<CandidatoTrailer> = groupBy { it.id }.values.map { l ->
            l.reduce { a, b -> a.copy(nombre = listOf(a.nombre, b.nombre).maxBy { it.length }, idioma = a.idioma ?: b.idioma, region = a.region ?: b.region, oficial = a.oficial || b.oficial, temporada = a.temporada ?: b.temporada) }
        }

        fun palabrasDeTrailer(idioma: String): String = when {
            esLatino(idioma) -> "tráiler oficial latino"
            idioma.startsWith("es", true) -> "tráiler oficial español"
            idioma.startsWith("pt", true) -> "trailer oficial dublado"
            idioma.startsWith("fr", true) -> "bande annonce vf"
            idioma.startsWith("de", true) -> "trailer deutsch"
            idioma.startsWith("it", true) -> "trailer italiano"
            else -> "official trailer"
        }

        fun primerAnio(s: String): Int? = Regex("""\b(?:19|20)\d{2}\b""").find(s)?.value?.toInt()

        /** Sin acentos, mayúsculas ni signos. */
        fun llano(s: String): String = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("""\p{M}"""), "").replace("&", " y ").replace(Regex("""[^\p{L}\p{N}]+"""), " ").trim()

        private val EsTrailer = Regex("""\b(?:trailer|teaser|avance|bande annonce)\b""")
        private val NoEsTrailer = Regex("""\b(?:reaccion|reaction|review|resena|critica|analisis|explicad[oa]|explained|breakdown|parodia|parody|fan made|fanmade|concept|concepto|gameplay|videojuego|video game|unboxing|soundtrack|cancion|easter eggs|ranking|honest trailer|lego version|escena|resumen|recap|curiosidades)\b""")
        private val DeRelleno = setOf(
            "trailer", "teaser", "avance", "tv", "spot", "oficial", "official", "final", "nuevo", "new", "first", "primer", "latino", "latinoamerica", "espanol", "castellano", "doblado", "doblada", "subtitulado", "sub", "audio", "en", "al", "de", "el", "la",
            "hd", "4k", "uhd", "1080p", "full", "movie", "pelicula", "film", "serie", "series", "netflix", "disney", "plus", "hbo", "max", "prime", "video", "apple", "paramount", "pictures", "studios", "warner", "bros", "universal", "marvel", "sony", "exclusivamente", "cines", "solo", "in", "theaters", "season", "temporada", "original", "remasterizado", "estreno", "y", "mexico", "amazon", "crunchyroll", "a24",
        )

        private val Cortes = Regex("""\s*[()\[\]|/:•·]\s*|\s+[-–—]+\s+|--+|\.\s+""")

        /** ¿Alguna parte del título del video es [nombre] y nada más? («Sueños de libertad (The Shawshank Redemption) tráiler»). */
        private fun seLlama(titulo: String, nombre: String): Boolean {
            val propias = nombre.split(' ').toSet()
            val limpias = titulo.split(Cortes).map { p -> llano(p).split(' ').filter { it.isNotEmpty() && (it in propias || (it !in DeRelleno && !Regex("(?:19|20)\\d{2}").matches(it))) }.joinToString(" ") }.filter { it.isNotEmpty() }
            return nombre in limpias || (2..3).any { n -> limpias.take(n).joinToString(" ") == nombre } || limpias.firstOrNull()?.let { Regex("${Regex.escape(nombre)} \\d{1,2}").matches(it) } == true
        }

        /**
         * Los resultados que de verdad son un tráiler de este título. «Dune: Parte Dos» no es «Dune», ni «Call Me by Your Name» es «Your
         * Name»; si hay videos que se llaman exactamente así, los que llevan algo de más («Thor: Un mundo oscuro») no cuentan.
         */
        fun List<VideoEncontrado>.aceptar(nombres: List<String>, anio: Int?, serie: Boolean): List<CandidatoTrailer> {
            val validos = mapNotNull { v ->
                val visto = llano(v.titulo)
                if (v.segundos !in 15..330 || !EsTrailer.containsMatchIn(visto) || NoEsTrailer.containsMatchIn(visto)) return@mapNotNull null
                val nombre = nombres.map(::llano).filter { it.isNotEmpty() && seLlama(v.titulo, it) }.maxByOrNull { it.length } ?: return@mapNotNull null
                val resto = visto.replaceFirst(nombre, " ").split(' ').filter { it.isNotEmpty() }
                // otro año es otra película con el mismo nombre (en una serie, otra temporada)
                val otroAnio = resto.firstNotNullOfOrNull { p -> p.takeIf { Regex("(?:19|20)\\d{2}").matches(it) }?.toInt() }
                if (!serie && anio != null && otroAnio != null && kotlin.math.abs(otroAnio - anio) > 1) return@mapNotNull null
                val sigue = resto.firstOrNull()
                if (!serie && visto.startsWith(nombre) && (sigue?.toIntOrNull()?.let { it in 2..12 } == true || sigue in DeUnaParte)) return@mapNotNull null
                val demas = resto.count { it !in DeRelleno && it.toIntOrNull() == null }
                CandidatoTrailer(v.id, v.titulo, region = regionDelCanal(v.canal), tipo = if ("teaser" in visto) "Teaser" else "Trailer", oficial = "oficial" in visto || "official" in visto) to demas
            }
            return (if (validos.any { it.second == 0 }) validos.filter { it.second == 0 } else validos).map { it.first }
        }

        private val DeUnaParte = setOf("parte", "part", "ii", "iii", "iv", "vol", "volumen", "capitulo", "chapter")
    }
}

/** Las de verdad: los complementos y TMDB como los lee Nuvio, y YouTube como lo busca Música. */
internal object FuentesTrailerNuvio : FuentesTrailer {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    override suspend fun complemento(t: TituloCine): DatosTitulo? {
        val m = MetaDetailsRepository.peek(t.tipo, t.id) ?: MetaDetailsRepository.fetch(t.tipo, t.id) ?: return null
        return DatosTitulo(
            listOf(m.name), m.releaseInfo?.let(CadenaTrailers::primerAnio), t.tipo != "movie",
            m.trailers.filter { it.site.equals("YouTube", true) }.mapNotNull { x ->
                val id = (YouTubeMusica.idVideo(x.key) ?: x.key).takeIf { Regex("[A-Za-z0-9_-]{11}").matches(it) } ?: return@mapNotNull null
                CandidatoTrailer(id, x.displayName ?: x.name, x.iso6391, null, x.type, x.official, x.seasonNumber)
            },
            m.language?.let { com.nuvio.app.features.player.normalizeLanguageCode(it) },
        )
    }

    @Serializable private class Videos(val results: List<Video> = emptyList())
    @Serializable private class Video(
        val key: String = "", val name: String = "", val site: String = "", val type: String = "", val official: Boolean = false,
        @SerialName("iso_639_1") val idioma: String? = null, @SerialName("iso_3166_1") val region: String? = null,
    )
    @Serializable private class Ficha(
        val title: String? = null, val name: String? = null, @SerialName("original_title") val tituloOriginal: String? = null, @SerialName("original_name") val nombreOriginal: String? = null,
        @SerialName("release_date") val estreno: String? = null, @SerialName("first_air_date") val primeraEmision: String? = null, @SerialName("original_language") val idioma: String? = null,
        @SerialName("number_of_seasons") val temporadas: Int = 0, val videos: Videos? = null,
    )

    private fun Videos.candidatos(temporada: Int? = null) = results.filter { it.site.equals("YouTube", true) && it.key.isNotBlank() }.map { CandidatoTrailer(it.key, it.name, it.idioma, it.region, it.type, it.official, temporada) }

    override suspend fun tmdb(t: TituloCine, idioma: String?): DatosTitulo? {
        val clave = TmdbSettingsRepository.effectiveApiKey().ifBlank { return null }
        // lo que no es película se busca como serie (el anime de Kitsu dice «anime»)
        val tipo = if (TmdbService.normalizeMediaType(t.tipo) == "movie") "movie" else "tv"
        val imdb = MetaDetailsRepository.peek(t.tipo, t.id)?.imdbId
        val id = TmdbService.ensureTmdbId(t.id, tipo, imdb) ?: return null
        val region = when (idioma) { null -> "en-US"; "es-419" -> "es-MX"; "es" -> "es-ES"; else -> idioma }
        val corto = region.substringBefore('-')
        suspend fun videos(ruta: String, idiomas: String) = json.decodeFromString<Videos>(httpGetText(buildTmdbUrl(ruta, clave, mapOf("language" to region, "include_video_language" to idiomas))))
        val f = json.decodeFromString<Ficha>(httpGetText(buildTmdbUrl("$tipo/$id", clave, mapOf("language" to region, "append_to_response" to "videos", "include_video_language" to listOf(corto, "en", "null").distinct().joinToString(",")))))
        var c = f.videos?.candidatos().orEmpty()
        if (c.isEmpty()) c = videos("$tipo/$id/videos", TodosLosIdiomas).candidatos()
        // sin tráiler de la serie entera: el de su primera temporada o el de la más nueva
        if (c.isEmpty() && tipo == "tv") for (n in listOf(1, f.temporadas).filter { it > 0 }.distinct()) {
            c = videos("tv/$id/season/$n/videos", TodosLosIdiomas).candidatos(n)
            if (c.isNotEmpty()) break
        }
        return DatosTitulo(
            listOfNotNull(f.title ?: f.name, f.tituloOriginal ?: f.nombreOriginal), (f.estreno ?: f.primeraEmision)?.let(CadenaTrailers::primerAnio), tipo == "tv", c, f.idioma,
        )
    }

    private const val TodosLosIdiomas = "es,en,null,ja,ko,fr,de,it,pt,zh,hi,tr,ru,sv,da,no,pl,nl,th,ar"

    override suspend fun buscar(texto: String): List<VideoEncontrado> = runInterruptible(Dispatchers.IO) {
        YouTubeMusica.buscarEnYouTube(texto).take(15).map { VideoEncontrado(it.id, it.titulo, it.canal, it.segundos) }
    }
}
