package com.aio.cine.reproductor

import java.util.Locale

/*
 * La fuente automática: al pulsar Reproducir, de lo que contestan los complementos se abre la mejor que cumpla lo que
 * pediste. El orden es calidad, idioma del audio, subtítulos y, entre iguales, la que abre al instante, la que tiene más
 * semillas y un tamaño razonable. Si ninguna cumple, se abre Fuentes con la mejor arriba y por qué.
 *
 * Los complementos no dicen el idioma ni la calidad aparte: van en el nombre del archivo y en la descripción
 * («Dune.2160p.DUAL.Latino», «🇲🇽 / 🇬🇧»), así que se leen de ahí.
 */

/** La calidad que se busca. */
enum class CalidadFuente(val id: String, val nombre: String, val lineas: Int) {
    FullHd("1080p", "1080p", 1080), CuatroK("4k", "4K", 2160),
    ;

    companion object { fun de(id: String?): CalidadFuente = entries.firstOrNull { it.id == id } ?: FullHd }
}

/** Lo que se pide. [idioma]: null si da igual (el del archivo). [subtitulos]: null si no quieres subtítulos. */
data class PreferenciaFuente(val calidad: CalidadFuente = CalidadFuente.FullHd, val idioma: String? = null, val subtitulos: String? = null)

/** Lo que se sabe de una fuente. */
data class DatosFuente(
    /** Todo lo que escribe el complemento: nombre, descripción y archivo. */
    val texto: String,
    val semillas: Int? = null,
    val bytes: Long? = null,
    /** Abre sin esperar: enlace directo o en caché del Debrid. */
    val alInstante: Boolean = false,
    /** Idiomas de los subtítulos que trae aparte. */
    val subtitulos: List<String> = emptyList(),
    val esEpisodio: Boolean = false,
    /** El idioma original de la película, si se sabe: lo que se oye si el archivo no dice otra cosa. */
    val idiomaOriginal: String? = null,
)

/** Cómo le fue a una fuente (más es mejor). Se comparan en este orden. */
data class PuntosFuente(val util: Boolean, val calidad: Int, val idioma: Int, val subtitulos: Int, val alInstante: Boolean, val resto: Double, val cumple: Boolean) : Comparable<PuntosFuente> {
    override fun compareTo(other: PuntosFuente): Int = compareValuesBy(
        this, other, { it.util }, { it.calidad }, { it.idioma }, { it.subtitulos }, { it.alInstante }, { it.resto },
    )
}

object FuenteAutomatica {
    private val BuscaLineas = listOf(
        2160 to Regex("""\b(2160p?|4k|uhd)\b""", RegexOption.IGNORE_CASE),
        1440 to Regex("""\b(1440p|2k|qhd)\b""", RegexOption.IGNORE_CASE),
        1080 to Regex("""\b(1080[pi]?|fhd|full ?hd)\b""", RegexOption.IGNORE_CASE),
        720 to Regex("""\b(720p?|hd ?rip)\b""", RegexOption.IGNORE_CASE),
        480 to Regex("""\b(576p|480p|360p|sd|dvd ?rip)\b""", RegexOption.IGNORE_CASE),
    )

    /** Grabadas en el cine: nunca se eligen solas. */
    private val DeCine = Regex("""\b(cam|hd-?cam|cam-?rip|ts(?=[ ._\-\])]+\w)|hd-?ts|telesync|telecine|hd-?tc|screener|dvdscr|scr)\b""", RegexOption.IGNORE_CASE)
    private val TresD = Regex("""\b(3d|h-?sbs|half-?sbs|h-?ou|half-?ou)\b""", RegexOption.IGNORE_CASE)
    private val Varios = Regex("""\b(multi|dual|dual[ .-]?audio|multi[ .-]?audio)\b""", RegexOption.IGNORE_CASE)
    private val HablaDeSubtitulos = Regex("""\b(subs?|subbed|subtitles?|subtitulad[oa]s?|subt[ií]tulos?|vose?|msubs?|esubs?|multi[ .-]?subs?)\b""", RegexOption.IGNORE_CASE)
    /** «Subs: español, inglés», «VOSE», «Sub Latino»: ese idioma es de los subtítulos, no del audio. */
    private val TrozoDeSubtitulos = Regex(
        """(\b(subs?|subtitles?|subt[ií]tulos?|subtitulad[oa]s?( en| al)?)\b\s*[:\-]?\s*[\[(]?(\s*[,/|+&]?\s*(\b(latino|espa[nñ]ol|castellano|spanish|english|ingl[eé]s|french|franc[eé]s|portugu[eê]s|portuguese|italian[o]?|german|alem[aá]n|spa|esp|eng|ing|lat|cast|por|fre|ita|ger|es|en|fr|pt|it|de)\b|[\x{1F1E6}-\x{1F1FF}]{2}))+)|\b(vose|vostfr)\b|\b(latino|espa[nñ]ol|castellano|spanish|english|ingl[eé]s|spa|esp|eng)[ .-]subs?\b(?!\s*:?\s*\p{L})""",
        RegexOption.IGNORE_CASE,
    )

    private const val Latino = "es-419"

    private class Senas(val codigo: String, palabras: String, vararg val banderas: String) {
        val palabra = Regex("""(?<![\p{L}])($palabras)(?![\p{L}])""", RegexOption.IGNORE_CASE)
        fun esta(t: String, enTexto: Set<String>) = palabra.containsMatchIn(t) || banderas.any { it in enTexto }
    }

    /** Las banderas, de dos en dos letras: «🇺🇦🇷🇺» es Ucrania y Rusia, no lleva dentro la de Argentina. */
    private val Banderas = Regex("""[\x{1F1E6}-\x{1F1FF}]{2}""")
    private fun banderas(t: String): Set<String> = Banderas.findAll(t).mapTo(HashSet()) { it.value }

    /** Cómo se escribe cada idioma en los nombres de los archivos. Las siglas de dos letras no: se confunden con todo. */
    private val Idiomas = listOf(
        Senas(Latino, """latino|latin[ .-]?spanish|spanish[ .-]?latin(o|[ .-]?america)?|latam|lat|es-?(419|la|mx)|espa[nñ]ol[ .-]?(latino(am[eé]rica)?|mx|mexico|m[eé]xico)""", "🇲🇽", "🇦🇷", "🇨🇴", "🇨🇱", "🇵🇪"),
        Senas("es-ES", """castellano|castilian|cast|es-?es|espa[nñ]ol[ .-]?(espa[nñ]a|castellano)|spanish[ .-]?(spain|castilian)""", "🇪🇸"),
        Senas("es", """espa[nñ]ol|spanish|spa|esp"""),
        Senas("en", """english|ingl[eé]s|eng|ing""", "🇬🇧", "🇺🇸"),
        Senas("pt-BR", """portuguese[ .-]?br(azil(ian)?)?|brazilian|dublado|pt-?br""", "🇧🇷"),
        Senas("pt", """portuguese|portugu[eê]s""", "🇵🇹"),
        Senas("fr", """french|fran[cç]ais|franc[eé]s|truefrench|vff|vfq|vf|fre|fra""", "🇫🇷"),
        Senas("it", """italian[o]?|ita""", "🇮🇹"),
        Senas("de", """german|deutsch|alem[aá]n|ger|deu""", "🇩🇪"),
        Senas("ja", """japanese|japon[eé]s|jap|jpn""", "🇯🇵"),
        Senas("ko", """korean|coreano|kor""", "🇰🇷"),
        Senas("zh", """chinese|chino|mandarin|chi|zho""", "🇨🇳", "🇹🇼"),
        Senas("ru", """russian|ruso|rus""", "🇷🇺"),
        Senas("hi", """hindi|hin""", "🇮🇳"),
        Senas("pl", """polish|polaco|pol|lektor""", "🇵🇱"),
        Senas("tr", """turkish|turco|tur""", "🇹🇷"),
        Senas("ar", """arabic|[aá]rabe|ara""", "🇸🇦", "🇦🇪"),
        Senas("uk", """ukrainian|ucraniano|ukr""", "🇺🇦"),
    )

    /** 2160, 1080, 720… o null si no lo dice. */
    fun lineas(texto: String): Int? = BuscaLineas.firstOrNull { it.second.containsMatchIn(texto) }?.first

    /** Los idiomas del audio que dice el texto (sin los de sus subtítulos). */
    fun idiomas(texto: String): Set<String> {
        val audio = TrozoDeSubtitulos.replace(texto, " ")
        val banderas = banderas(audio)
        val r = Idiomas.filter { it.esta(audio, banderas) }.mapTo(LinkedHashSet()) { it.codigo }
        // «Español latino» también dice «español»: el genérico solo cuenta si no dice cuál
        if (Latino in r || "es-ES" in r) r -= "es"
        if ("pt-BR" in r) r -= "pt"
        return r
    }

    private fun base(codigo: String) = codigo.lowercase(Locale.ROOT).substringBefore('-').substringBefore('_')

    /**
     * Qué tan seguro es que se oiga en [pedido]: 4 lo dice; 3 dice «español» sin decir cuál (o es su idioma original); 2 es
     * otra variante (castellano por latino); 1 trae varios audios sin decir cuáles; 0 es otro idioma o no se sabe.
     * Desde 3 cumple.
     */
    fun puntosIdioma(d: DatosFuente, pedido: String?): Int {
        if (pedido == null) return 4
        val dice = idiomas(d.texto)
        // «es» de los ajustes es el de España; en los archivos, «español» a secas puede ser cualquiera
        val exacto = when (pedido) { "es" -> "es-ES"; else -> pedido }
        if (dice.any { it.equals(exacto, true) }) return 4
        if (dice.any { it.equals(base(pedido), true) }) return if (base(pedido) == pedido && pedido != "es") 4 else 3
        if (dice.any { base(it) == base(pedido) }) return 2
        if (Varios.containsMatchIn(d.texto)) return 1
        // sin decir nada, se oye el original; y si ni eso se sabe, casi siempre es inglés
        return if (dice.isEmpty() && base(d.idiomaOriginal ?: "en") == base(pedido)) 3 else 0
    }

    /** 2 trae los tuyos; 1 dice que trae subtítulos; 0 no dice. (El reproductor además los busca en tus complementos.) */
    fun puntosSubtitulos(d: DatosFuente, pedido: String?): Int {
        if (pedido == null) return if (Regex("""\b(hc|hardsubs?|hardcoded|korsub)\b""", RegexOption.IGNORE_CASE).containsMatchIn(d.texto)) 0 else 1
        if (d.subtitulos.any { base(it) == base(pedido) || (base(pedido) == "es" && it.equals("spa", true)) }) return 2
        val trozos = TrozoDeSubtitulos.findAll(d.texto).joinToString(" ") { it.value }
        if (Idiomas.any { base(it.codigo) == base(pedido) && it.esta(trozos, banderas(trozos)) } || (base(pedido) == "es" && trozos.contains("vose", true))) return 2
        return if (HablaDeSubtitulos.containsMatchIn(d.texto) || d.subtitulos.isNotEmpty()) 1 else 0
    }

    /** Más cerca de lo pedido, más puntos; entre lo que no es, primero lo de menos resolución que cabe y luego lo de más. */
    private fun puntosCalidad(lineas: Int?, pedida: CalidadFuente): Int {
        val orden = when (pedida) {
            CalidadFuente.CuatroK -> listOf(2160, 1440, 1080, 720, null, 480)
            CalidadFuente.FullHd -> listOf(1080, 1440, 720, 2160, null, 480)
        }
        return orden.size - orden.indexOf(lineas)
    }

    /** De −1 a 1: qué tan razonable es el tamaño para esa resolución (ni comprimido de más ni un remux que no baja a tiempo). */
    private fun puntosTamano(d: DatosFuente, lineas: Int?): Double {
        val gb = (d.bytes ?: return 0.0) / 1_073_741_824.0
        if (gb <= 0) return 0.0
        val (min, max) = when (lineas) { 2160 -> 8.0 to 40.0; 1440 -> 4.0 to 20.0; 1080 -> 2.0 to 16.0; 720 -> 0.8 to 6.0; else -> 0.3 to 4.0 }
        val f = if (d.esEpisodio) 0.35 else 1.0
        return when {
            gb < min * f -> (gb / (min * f)) - 1
            gb > max * f -> ((max * f) / gb) - 1
            else -> 1.0
        }
    }

    /** Las semillas que dice el texto («👤 412», «Seeders: 40»). */
    fun semillas(texto: String): Int? =
        Regex("""(?:👤|👥|🌱|\bseed(?:er)?s?\b\s*:?)\s*(\d+)""", RegexOption.IGNORE_CASE).find(texto)?.groupValues?.get(1)?.toIntOrNull()

    /** El tamaño que dice el texto, en bytes. */
    fun bytes(texto: String): Long? = Regex("""(\d+(?:[.,]\d+)?)\s*(TB|GB|GiB|MB|MiB)\b""", RegexOption.IGNORE_CASE).find(texto)?.let { m ->
        val n = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
        (n * when (m.groupValues[2].uppercase(Locale.ROOT).first()) { 'T' -> 1_099_511_627_776.0; 'G' -> 1_073_741_824.0; else -> 1_048_576.0 }).toLong()
    }

    fun puntuar(d: DatosFuente, p: PreferenciaFuente): PuntosFuente {
        val lineas = lineas(d.texto)
        val util = !DeCine.containsMatchIn(d.texto) && !TresD.containsMatchIn(d.texto)
        val idioma = puntosIdioma(d, p.idioma)
        // 0, 10, 100, 1000 semillas: cada diez veces más suma lo mismo. Al instante no hacen falta.
        val semillas = if (d.alInstante) 3.0 else kotlin.math.log10((d.semillas ?: 0) + 1.0).coerceAtMost(3.0)
        val vacia = !d.alInstante && d.semillas == 0
        return PuntosFuente(
            util && !vacia, puntosCalidad(lineas, p.calidad), idioma, puntosSubtitulos(d, p.subtitulos), d.alInstante,
            semillas + puntosTamano(d, lineas) * 1.5, util && !vacia && lineas == p.calidad.lineas && idioma >= 3,
        )
    }

    /** Todas de la mejor a la peor, con sus puntos (las que empatan se quedan como venían). */
    fun <T> ordenar(fuentes: List<T>, p: PreferenciaFuente, datos: (T) -> DatosFuente): List<Pair<T, PuntosFuente>> =
        fuentes.map { it to puntuar(datos(it), p) }.sortedWith { a, b -> b.second.compareTo(a.second) }

    /** Por qué no se abrió sola [mejor], para decirlo en Fuentes. */
    fun motivo(mejor: DatosFuente, p: PreferenciaFuente): String {
        val puntos = puntuar(mejor, p)
        val lineas = lineas(mejor.texto)
        val idioma = p.idioma?.let { nombreIdioma(it).replaceFirstChar(Char::lowercase) }
        val hay = when (lineas) { null -> "calidad sin especificar"; 2160 -> "4K"; else -> "${lineas}p" }
        val audio = when {
            idioma == null -> ""
            puntos.idioma >= 3 -> " en $idioma"
            puntos.idioma == 2 -> ", en otra variante del idioma"
            puntos.idioma == 1 -> ", con varios audios"
            else -> ", sin audio en $idioma"
        }
        if (puntos.cumple) return "La fuente automática no pudo abrirse. Elige otra."
        if (!puntos.util) return "Solo hay fuentes grabadas en el cine, en 3D o sin semillas. Elige una si aun así quieres verla."
        return "No hay ${p.calidad.nombre}${idioma?.let { " en $it" } ?: ""}. La mejor: $hay$audio."
    }
}

/** «Español latino», «Inglés»… de un código de idioma. */
fun nombreIdioma(codigo: String): String = when (codigo.lowercase(Locale.ROOT)) {
    "es-419", "es-mx" -> "Español latino"
    "es", "es-es" -> "Español (España)"
    "pt-br" -> "Portugués (Brasil)"
    "pt" -> "Portugués (Portugal)"
    "zh-cn" -> "Chino (simplificado)"
    "zh-tw" -> "Chino (tradicional)"
    else -> Locale.forLanguageTag(codigo).getDisplayName(Locale.forLanguageTag("es")).replaceFirstChar { it.uppercase() }.ifBlank { codigo }
}

/** Los idiomas que se ofrecen: los [mios], el elegido y, si se piden, [todos]. */
fun idiomasOfrecidos(todos: List<String>, mios: List<String>, mostrarTodos: Boolean, elegido: String?): List<String> {
    val base = if (mostrarTodos) mios.filter { it in todos } + todos.filter { it !in mios }.sortedBy { nombreIdioma(it) } else mios.filter { it in todos }
    return if (elegido != null && elegido in todos && elegido !in base) base + elegido else base
}

/** Lo que se elige de Cine en el primer inicio (y se cambia en Configuración › Cine). */
data class EleccionCine(
    /** Reproducir busca y abre la mejor fuente; false: siempre eliges tú. */
    val automatica: Boolean = true,
    val calidad: CalidadFuente = CalidadFuente.FullHd,
    val audio: String = "es-419",
    val conSubtitulos: Boolean = true,
    val subtitulos: String = "es-419",
    /** Ver todos los idiomas en las listas, no solo los tuyos. */
    val todosLosIdiomas: Boolean = false,
    /** Los idiomas que se ofrecen aquí. */
    val idiomas: List<String> = IdiomasDeFabrica,
    val mios: List<String> = IdiomasDeFabrica,
)

/** Tus idiomas si no has elegido otros. */
val IdiomasDeFabrica = listOf("es-419", "es", "en")
