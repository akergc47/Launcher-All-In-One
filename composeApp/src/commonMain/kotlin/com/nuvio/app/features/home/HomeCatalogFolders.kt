package com.nuvio.app.features.home

import com.nuvio.app.features.addons.AddonCatalog
import com.nuvio.app.features.addons.AddonExtraProperty

/*
 * Qué catálogos de un complemento se pueden poner en el Inicio y en qué carpeta va cada uno (AIO).
 *
 * El protocolo de Stremio no tiene carpetas. Los complementos de plataformas de streaming las imitan de tres maneras, y las tres
 * se reconocen aquí:
 *  - varios catálogos de la misma plataforma («Netflix» de películas y de series, «Netflix · Kids Movies · Most Popular»);
 *  - varios catálogos con el mismo principio en el nombre («Terror · Clásicos», «Terror · Nuevas»);
 *  - un solo catálogo cuyo `genre` es la lista de plataformas: el catálogo es la carpeta y cada opción, un catálogo.
 *
 * Además, muchos (AIOMetadata entre ellos) marcan `genre` como obligatorio en lo que no quieren en el Inicio por su cuenta. Esos
 * catálogos sí sirven, pero hay que pedirlos con un género: están apagados hasta que el usuario los enciende.
 */

/** Un catálogo que puede ser una fila del Inicio. [optional]: apagado hasta que se encienda. */
internal data class HomeCatalogEntry(
    val catalog: AddonCatalog,
    val name: String,
    /** Lo que se le manda en `genre` (null: nada). */
    val genre: String? = null,
    /** Es una de las opciones de `genre` del catálogo (no el catálogo entero). */
    val isGenreOption: Boolean = false,
    val optional: Boolean = false,
    val folder: String? = null,
    /** Su nombre dentro de la carpeta, sin repetir el de ella (vacío: solo lo distingue si es de películas o de series). */
    val nameInFolder: String = name,
)

private const val NO_GENRE = "none"

private fun AddonCatalog.genre(): AddonExtraProperty? = extra.firstOrNull { it.name == "genre" }

/** Falso si pide algo que el Inicio no puede darle: una búsqueda, una lista de identificadores… */
internal fun AddonCatalog.canBeHomeRow(): Boolean = extra.none { it.isRequired && it.name != "genre" && it.name != "skip" }

internal fun homeCatalogEntries(addonName: String, catalogs: List<AddonCatalog>): List<HomeCatalogEntry> {
    val entries = catalogs.filter { it.canBeHomeRow() }.flatMap { catalog ->
        val genre = catalog.genre()
        val options = genre?.options.orEmpty()
        val platforms = options.filter { platformOf(it) != null }
        val real = options.filterNot { it.equals(NO_GENRE, ignoreCase = true) }
        val byPlatform = platforms.size >= 2 && platforms.size * 2 >= real.size
        when {
            byPlatform -> buildList {
                if (genre?.isRequired != true) add(HomeCatalogEntry(catalog, catalog.name, folder = catalog.name, nameInFolder = ""))
                real.forEach { add(HomeCatalogEntry(catalog, "$it · ${catalog.name}", genre = it, isGenreOption = true, optional = true, folder = catalog.name, nameInFolder = it)) }
            }
            genre?.isRequired == true -> {
                // «None» es como estos complementos dicen «todo»; si no está, vale el primero (en Cinemeta, el año en curso)
                val chosen = options.firstOrNull { it.equals(NO_GENRE, ignoreCase = true) } ?: options.firstOrNull()
                val shown = chosen?.takeUnless { it.equals(NO_GENRE, ignoreCase = true) }
                listOf(HomeCatalogEntry(catalog, listOfNotNull(catalog.name, shown).joinToString(" · "), genre = chosen, optional = true))
            }
            else -> listOf(HomeCatalogEntry(catalog, catalog.name))
        }
    }
    return withFolders(addonName, entries)
}

private fun withFolders(addonName: String, entries: List<HomeCatalogEntry>): List<HomeCatalogEntry> {
    val names = entries.map { it.name.replace(Spaces, " ").trim() }
    val platforms = names.map(::platformOf)
    val prefixes = names.map { name -> name.split(Separators, limit = 2).takeIf { it.size == 2 }?.first()?.trim()?.takeIf { it.isNotEmpty() && !it.equals(addonName, ignoreCase = true) } }
    val folders = entries.indices.map { i ->
        val platform = platforms[i]
        val prefix = prefixes[i]
        when {
            entries[i].folder != null -> entries[i].folder
            platform != null && platforms.count { it == platform } >= 2 -> platform
            prefix != null && prefixes.count { it.equals(prefix, ignoreCase = true) } >= 2 -> prefixes.first { it.equals(prefix, ignoreCase = true) }
            else -> null
        }
    }
    // una carpeta con todo lo del complemento no agrupa nada
    val first = folders.firstOrNull()
    if (first != null && folders.all { it.equals(first, ignoreCase = true) } && entries.none { it.isGenreOption }) return entries
    return entries.mapIndexed { i, entry ->
        val folder = folders[i]
        if (folder == null || entry.folder != null) entry else entry.copy(folder = folder, nameInFolder = nameInside(names[i], folder))
    }
}

/** «Netflix · Kids Movies» dentro de «Netflix»: «Kids Movies»; «Top 10 Netflix»: «Top 10»; «Netflix»: «». */
private fun nameInside(name: String, folder: String): String {
    val pattern = Platforms.firstOrNull { it.first == folder }?.second
    val rest = if (pattern != null) name.replaceFirst(pattern, " ") else if (name.startsWith(folder, ignoreCase = true)) name.drop(folder.length) else name
    return rest.replace(TypeWords, " ").replace(Spaces, " ").trim { !it.isLetterOrDigit() && it != ')' && it != '(' }.replace(Regex("""\(\s*\)|\[\s*]"""), "").trim()
}

private val Spaces = Regex("""\s+""")
private val Separators = Regex("""\s+[·•|–—-]\s+|:\s+|\s*›\s*""")

/** Lo que ya dice el tipo del catálogo cuando va entre paréntesis: «Netflix (Movies)». */
private val TypeWords = Regex("""[(\[]\s*(movies?|series|shows?|tv shows?|pel[ií]culas?|films?|tv)\s*[)\]]""", RegexOption.IGNORE_CASE)

private fun platform(name: String, pattern: String) = name to Regex("""(?<![\p{L}\p{N}])(?:$pattern)(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)

private val Platforms = listOf(
    platform("Netflix", "netflix"),
    platform("Disney+", """disney\s*(?:\+|plus)"""),
    platform("HBO Max", """hbo(?:\s*max)?|^max"""),
    platform("Prime Video", """(?:amazon\s+)?prime\s+video|amazon\s+prime"""),
    platform("Apple TV+", """apple\s*tv\s*(?:\+|plus)?"""),
    platform("Paramount+", """paramount\s*(?:\+|plus)"""),
    platform("Discovery+", """discovery\s*(?:\+|plus)"""),
    platform("Movistar Plus+", """movistar\s*(?:plus)?\s*\+?"""),
    platform("Star+", """star\s*(?:\+|plus)"""),
    platform("AMC+", """amc\s*(?:\+|plus)"""),
    platform("Canal+", """canal\s*(?:\+|plus)"""),
    platform("ViX", """vix"""),
    platform("Claro video", """claro\s*video"""),
    platform("Hulu", "hulu"), platform("Peacock", "peacock"), platform("Crunchyroll", "crunchyroll"), platform("MUBI", "mubi"),
    platform("SkyShowtime", "skyshowtime"), platform("Showtime", "showtime"), platform("Starz", "starz"), platform("Filmin", "filmin"),
    platform("Atresplayer", "atresplayer"), platform("Rakuten TV", """rakuten(?:\s*tv)?"""), platform("Globoplay", "globoplay"),
    platform("Pluto TV", """pluto\s*tv"""), platform("Tubi", """tubi(?:\s*tv)?"""), platform("Shudder", "shudder"), platform("HIDIVE", "hidive"),
    platform("CuriosityStream", """curiosity\s*stream"""), platform("BritBox", "britbox"), platform("Hayu", "hayu"), platform("NOW", """now\s*tv"""),
    platform("Crave", "crave"), platform("Videoland", "videoland"), platform("Viu", "viu"), platform("Hotstar", """(?:jio)?hotstar"""),
)

/** La plataforma de streaming que se nombra en [text] (null: ninguna). */
internal fun platformOf(text: String): String? = Platforms.firstOrNull { it.second.containsMatchIn(text) }?.first
