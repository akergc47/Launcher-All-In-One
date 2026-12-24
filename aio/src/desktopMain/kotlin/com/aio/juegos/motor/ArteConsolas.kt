package com.aio.juegos.motor

import java.io.File
import java.util.Locale
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import org.json.JSONArray
import org.json.JSONObject

/*
 * El arte de los juegos que no vende ninguna tienda de PC: los de consola que se juegan recompilados o con un port de fans
 * (RecompLauncher, Ship of Harkinian…) y los de cualquier otro lanzador. Sin clave: la colección de carátulas de libretro
 * (RetroArch) en GitHub y Wikipedia. Con la clave de Twitch de Cuentas, también IGDB.
 */

/** Una consola en la colección de libretro. [indice]: en qué carpeta de su base está la lista de nombres. */
internal enum class ConsolaLibretro(val nombre: String, val corto: String, val indice: String) {
    GameCube("Nintendo - GameCube", "GameCube", "redump"),
    Xbox("Microsoft - Xbox", "Xbox clásica", "redump"),
    Ps2("Sony - PlayStation 2", "PlayStation 2", "redump"),
    N64("Nintendo - Nintendo 64", "Nintendo 64", "no-intro"),
    Ps1("Sony - PlayStation", "PlayStation", "redump"),
    Wii("Nintendo - Wii", "Wii", "redump"),
    Dreamcast("Sega - Dreamcast", "Dreamcast", "redump"),
    Snes("Nintendo - Super Nintendo Entertainment System", "Super Nintendo", "no-intro"),
    Nes("Nintendo - Nintendo Entertainment System", "NES", "no-intro"),
    Genesis("Sega - Mega Drive - Genesis", "Genesis", "no-intro"),
    Gba("Nintendo - Game Boy Advance", "Game Boy Advance", "no-intro"),
    Ds("Nintendo - Nintendo DS", "Nintendo DS", "no-intro"),
    N3ds("Nintendo - Nintendo 3DS", "Nintendo 3DS", "no-intro"),
    Psp("Sony - PlayStation Portable", "PSP", "redump"),
    Saturn("Sega - Saturn", "Saturn", "redump"),
    Gb("Nintendo - Game Boy", "Game Boy", "no-intro"),
    Gbc("Nintendo - Game Boy Color", "Game Boy Color", "no-intro"),
}

/** Un juego de una consola: cómo se llama y con qué nombre de archivo está cada imagen. */
internal data class JuegoLibretro(val consola: ConsolaLibretro, val titulo: String, val archivo: String)

/** Lectura de los nombres de libretro (aparte, para probarla sin red). */
internal object LecturaLibretro {
    private const val Base = "https://raw.githubusercontent.com"
    fun direccionIndice(c: ConsolaLibretro) = "$Base/libretro/libretro-database/master/metadat/${c.indice}/${Http.encode(c.nombre)}.dat"

    /** [carpeta]: «Named_Boxarts», «Named_Logos», «Named_Snaps» o «Named_Titles». */
    fun direccion(j: JuegoLibretro, carpeta: String) =
        "$Base/libretro-thumbnails/${j.consola.nombre.replace(' ', '_')}/master/$carpeta/${Http.encode(j.archivo.replace(Regex("""[&*/:`<>?\\|"]"""), "_"))}.png"

    private val nombre = Regex("""(?m)^\s*name "([^"\n]+)"""")
    private val sobra = Regex("""(?i)\((?:[^)]*\b)?(?:demo|beta|proto|prototype|sample|kiosk|addon|dlc|update|unl|pirate|aftermarket|bonus|promo|program|test|video)\b[^)]*\)""")

    /** Los nombres de un índice (.dat), sin demos ni contenido aparte. */
    fun nombres(dat: String): List<String> = nombre.findAll(dat).drop(1).map { it.groupValues[1] }.filter { '(' in it && !sobra.containsMatchIn(it) }.distinct().toList()

    /** «Legend of Zelda, The - Majora's Mask (USA) (Rev 1)» → «The Legend of Zelda: Majora's Mask». */
    fun titulo(archivo: String): String {
        val sin = archivo.substringBefore(" (").trim()
        val i = sin.indexOf(" - ")
        val principal = if (i < 0) sin else sin.take(i)
        val con = Regex("""^(.*), (The|A|An|El|La|Los|Las|Le|Les|Die|Der|Das)$""").matchEntire(principal)?.destructured?.let { (n, a) -> "$a $n" } ?: principal
        return if (i < 0) con else "$con: ${sin.substring(i + 3)}"
    }

    /** Qué tan buena es la versión: la de Estados Unidos primero y sin revisiones ni otros discos. */
    private fun orden(archivo: String): Int = (when {
        "(USA" in archivo || ", USA" in archivo -> 0
        "(World" in archivo -> 1
        "(Europe" in archivo || "(Latin America" in archivo || "(Spain" in archivo -> 2
        else -> 4
    }) * 10 + (if ("(Rev" in archivo || "(v" in archivo) 1 else 0) + (if ("(Disc" in archivo && "(Disc 1)" !in archivo) 5 else 0) + archivo.count { it == '(' }

    private fun limpio(t: String) = t.replace(Regex("""(?i)\bnew york\b"""), "NY").replace(Regex("""(?i)^the\s+|(?<=[:\-–] )the\s+"""), "")

    /** Qué tanto es [titulo] lo que se busca (ver [MismoJuego.nota]). */
    fun nota(titulo: String, escrito: String): Int {
        val n = MismoJuego.nota(limpio(titulo), limpio(escrito))
        if (n > 0) return n
        // «Zelda Majora's Mask» y «The Legend of Zelda: Majora's Mask»: el subtítulo completo y algo del nombre
        val e = palabras(escrito); val principal = palabras(titulo.substringBefore(": ")); val sub = palabras(titulo.substringAfter(": ", ""))
        if (e.size < 2 || sub.isEmpty()) return 0
        val antes = e.dropLast(sub.size)
        return if (e.takeLast(sub.size) == sub && antes.isNotEmpty() && antes.all { it in principal }) 2 else 0
    }

    private fun palabras(t: String) = DownloadSourceParser.normalize(limpio(t)).split(' ').filter { it.isNotEmpty() }

    /** Los juegos de [nombres] que responden a [escrito], el mejor primero: uno por título, en su mejor versión. */
    fun buscar(c: ConsolaLibretro, nombres: List<String>, escrito: String): List<Pair<JuegoLibretro, Int>> {
        val primera = DownloadSourceParser.normalize(limpio(escrito)).substringBefore(' ')
        if (primera.isEmpty()) return emptyList()
        return nombres.groupBy { titulo(it) }.mapNotNull { (t, versiones) ->
            // la primera palabra descarta casi todo sin comparar letra por letra
            if (!(" " + DownloadSourceParser.normalize(limpio(t))).contains(" " + primera.take(3))) return@mapNotNull null
            val n = nota(t, escrito)
            if (n == 0) null else JuegoLibretro(c, t, versiones.minBy(::orden)) to n
        }.sortedByDescending { it.second }
    }

    /**
     * De lo que se encontró, el juego del que no hay duda (para ponerle portada sin preguntar): el que se llama igual; si no,
     * el único que tiene ese nombre con su subtítulo, o el que nombran las [pistas] (el ejecutable y su carpeta). null: hay duda.
     */
    fun seguro(l: List<Pair<JuegoLibretro, Int>>, pistas: List<String>): String? {
        l.firstOrNull { it.second == 3 }?.let { return it.first.titulo }
        val titulos = l.filter { it.second == 2 }.map { it.first.titulo }.distinctBy { DownloadSourceParser.normalize(it) }
        titulos.singleOrNull()?.let { return it }
        return titulos.firstOrNull { t -> pistas.any { p -> nota(t, p) == 3 } }
    }

    /** A dónde lleva el acceso directo [texto] que está en [url] (solo dentro de la misma colección). */
    fun destino(url: String, texto: String): String? {
        val t = texto.trim().takeIf { it.length < 400 && '\n' !in it && it.endsWith(".png", true) } ?: return null
        val partes = url.substringBeforeLast('/').split('/').toMutableList()
        for (p in t.split('/')) when (p) { "", "." -> {}; ".." -> partes.removeLast(); else -> partes += Http.encode(p) }
        return partes.joinToString("/").takeIf { it.startsWith("$Base/libretro-thumbnails/") }
    }

    fun arte(j: JuegoLibretro): ArteDeTienda {
        fun i(carpeta: String) = listOf(ImagenTienda(direccion(j, carpeta)))
        return ArteDeTienda("RetroArch · ${j.consola.corto}", j.titulo, i("Named_Boxarts"), emptyList(), i("Named_Logos"), i("Named_Snaps") + i("Named_Titles"))
    }
}

/** Las carátulas de libretro. Bloquea: en un hilo de fondo. */
internal class ArteConsolas(
    /** Dónde se guardan las listas de nombres (se bajan una vez y se renuevan cada [DiasIndice] días). */
    private val carpeta: () -> File,
    private val bajar: (String) -> String = { Http.getText(it, timeoutMs = 20_000) },
    /** Dónde está de verdad una imagen; null: no hay. */
    private val donde: (String) -> String? = ::dondeEsta,
) {
    private val listas = java.util.concurrent.ConcurrentHashMap<ConsolaLibretro, List<String>>()

    private fun archivo(c: ConsolaLibretro) = File(carpeta(), c.name + ".txt")

    private fun nombres(c: ConsolaLibretro): List<String> = listas[c] ?: run {
        val f = archivo(c)
        val guardada = runCatching { f.takeIf { it.isFile }?.readLines()?.filter { it.isNotBlank() } }.getOrNull().orEmpty()
        val reciente = guardada.isNotEmpty() && System.currentTimeMillis() - f.lastModified() < DiasIndice * 86_400_000L
        val l = if (reciente) guardada else try {
            LecturaLibretro.nombres(bajar(LecturaLibretro.direccionIndice(c))).also { n ->
                if (n.isNotEmpty()) runCatching { f.parentFile?.mkdirs(); f.writeText(n.joinToString("\n")) }
            }.ifEmpty { guardada }
        } catch (e: java.io.IOException) { guardada.ifEmpty { throw e } }
        if (l.isNotEmpty()) listas[c] = l
        l
    }

    /** En todas las consolas a la vez. Lanza IOException si no contestó ninguna. */
    fun buscar(nombre: String): List<Pair<JuegoLibretro, Int>> {
        val pedidos = ConsolaLibretro.entries.map { c -> CompletableFuture.supplyAsync({ LecturaLibretro.buscar(c, nombres(c), nombre) }, hilos) }
        var error: Throwable? = null
        val l = pedidos.mapNotNull { p -> try { p.get() } catch (e: java.util.concurrent.ExecutionException) { error = e.cause ?: e; null } }
        if (l.isEmpty()) throw (error as? java.io.IOException ?: java.io.IOException(error))
        return l.flatten().sortedWith(compareBy({ -it.second }, { it.first.consola.ordinal }))
    }

    /** Las imágenes que existen de [a] (la lista de nombres no dice cuáles tienen). */
    private fun existentes(a: ArteDeTienda): ArteDeTienda {
        fun l(x: List<ImagenTienda>) = x.map { i -> CompletableFuture.supplyAsync({ runCatching { donde(i.url) }.getOrNull()?.let { ImagenTienda(it) } }, imagenes) }
        val p = l(a.portadas); val g = l(a.logos); val c = l(a.capturas)
        return a.copy(portadas = p.mapNotNull { it.get() }, logos = g.mapNotNull { it.get() }, capturas = c.mapNotNull { it.get() })
    }

    /** Para elegir viendo las imágenes: a lo más [Maximo] juegos. */
    fun para(nombre: String): List<ArteDeTienda> = buscar(nombre).take(Maximo).map { (j, _) -> CompletableFuture.supplyAsync({ existentes(LecturaLibretro.arte(j)) }, hilos) }.map { it.get() }

    /** Para ponerla sola: el juego del que no hay duda (ver [LecturaLibretro.seguro]), en la primera consola con su carátula. */
    fun segura(nombre: String, pistas: List<String>): ArteDeTienda? {
        val l = buscar(nombre)
        val clave = DownloadSourceParser.normalize(LecturaLibretro.seguro(l, pistas) ?: return null)
        return l.asSequence().filter { DownloadSourceParser.normalize(it.first.titulo) == clave }.map { existentes(LecturaLibretro.arte(it.first)) }.firstOrNull { it.portadas.isNotEmpty() }
    }

    fun olvidar() = listas.clear()

    companion object {
        const val Maximo = 12
        const val DiasIndice = 45L
        private val imagenes = Executors.newFixedThreadPool(12) { r -> Thread(r, "arte-consolas-imagen").apply { isDaemon = true } }

        /** En GitHub, una imagen repetida es un acceso directo: un texto con la ruta de la otra. */
        private fun dondeEsta(url: String): String? {
            var u = url
            repeat(3) {
                val r = Http.request(u, "HEAD", timeoutMs = 8_000)
                if (r.status !in 200..299) return null
                if (r.header("Content-Type")?.startsWith("text/") != true) return u
                u = LecturaLibretro.destino(u, Http.getText(u, timeoutMs = 8_000)) ?: return null
            }
            return null
        }

        private val hilos = Executors.newFixedThreadPool(5) { r -> Thread(r, "arte-consolas").apply { isDaemon = true } }
    }
}

/** La portada del cuadro de datos de Wikipedia (en inglés: es la que tiene las carátulas). Sin clave. */
internal object ArteWikipedia {
    private val aclaracion = Regex("""(?i)\s*\((?:[^)]*\s)?(?:video game|game|videojuego)\)$""")

    fun direccion(nombre: String) = "https://en.wikipedia.org/w/api.php?" + Http.query(
        mapOf(
            "action" to "query", "format" to "json", "generator" to "search", "gsrsearch" to "$nombre video game", "gsrlimit" to "8",
            "prop" to "pageimages|description", "piprop" to "original|thumbnail", "pithumbsize" to "600", "pilicense" to "any",
        ),
    )

    /** Solo páginas de videojuegos que se llamen como [nombre], la mejor primero. */
    fun leer(json: JSONObject, nombre: String): List<Pair<ArteDeTienda, Int>> {
        val paginas = json.optJSONObject("query")?.optJSONObject("pages") ?: return emptyList()
        return paginas.keys().asSequence().mapNotNull { paginas.optJSONObject(it) }.mapNotNull { p ->
            if (!p.optString("description").contains("video game", ignoreCase = true)) return@mapNotNull null
            val titulo = p.optString("title").replace(aclaracion, "")
            val nota = LecturaLibretro.nota(titulo, nombre).takeIf { it > 0 } ?: return@mapNotNull null
            fun url(o: JSONObject?) = o?.optString("source")?.takeIf { it.startsWith("https://") }?.substringBefore('?')
            val original = p.optJSONObject("original")
            val u = url(original) ?: return@mapNotNull null
            if (u.endsWith(".svg", true)) return@mapNotNull null // un logo, no la carátula
            val i = ImagenTienda(u, url(p.optJSONObject("thumbnail")) ?: u, original!!.optInt("width"), original.optInt("height"))
            // apaisada: no es una carátula
            if (i.ancho > i.alto * 1.25) return@mapNotNull null
            ArteDeTienda("Wikipedia", titulo, listOf(i)) to nota
        }.sortedByDescending { it.second }.toList()
    }

    fun buscar(nombre: String): List<Pair<ArteDeTienda, Int>> = leer(JSONObject(Http.getText(direccion(nombre), mapOf("Accept" to "application/json", "User-Agent" to "AIO-Launcher/1.0"), 9_000)), nombre)
}

/** IGDB con tu Client ID y Client Secret de Twitch («id:secreto», de Cuentas). */
internal object ArteIgdb {
    @Volatile private var ficha: Triple<String, String, Long>? = null

    private fun acceso(clave: String): String {
        ficha?.let { (c, t, hasta) -> if (c == clave && hasta > System.currentTimeMillis()) return t }
        val r = Http.request(
            "https://id.twitch.tv/oauth2/token", "POST", timeoutMs = 9_000, contentType = "application/x-www-form-urlencoded",
            body = Http.query(mapOf("client_id" to clave.substringBefore(':'), "client_secret" to clave.substringAfter(':', ""), "grant_type" to "client_credentials")).toByteArray(),
        )
        if (r.status !in 200..299) throw HttpException(r.status, "Twitch no aceptó la clave")
        val j = JSONObject(r.body)
        return j.getString("access_token").also { ficha = Triple(clave, it, System.currentTimeMillis() + (j.optLong("expires_in", 3600) - 120) * 1000) }
    }

    fun leer(json: JSONArray, nombre: String): List<Pair<ArteDeTienda, Int>> = (0 until json.length()).mapNotNull { json.optJSONObject(it) }.mapNotNull { g ->
        val n = LecturaLibretro.nota(g.optString("name"), nombre).takeIf { it > 0 } ?: return@mapNotNull null
        fun img(o: JSONObject, grande: String, chica: String) = o.optString("image_id").takeIf { it.matches(Regex("[A-Za-z0-9_]+")) }?.let { id ->
            fun u(t: String) = "https://images.igdb.com/igdb/image/upload/t_$t/$id.jpg"
            ImagenTienda(u(grande), u(chica), o.optInt("width"), o.optInt("height"))
        }
        fun lista(k: String) = g.optJSONArray(k)?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) } }.orEmpty().mapNotNull { img(it, "1080p", "screenshot_med") }
        ArteDeTienda("IGDB", g.optString("name"), listOfNotNull(g.optJSONObject("cover")?.let { img(it, "cover_big_2x", "cover_big") }), lista("artworks"), emptyList(), lista("screenshots")) to n
    }.sortedByDescending { it.second }

    fun buscar(nombre: String, clave: String): List<Pair<ArteDeTienda, Int>> {
        if (clave.substringBefore(':').isBlank() || clave.substringAfter(':', "").isBlank()) return emptyList()
        val pide = """search "${nombre.replace(Regex("""[\\";]"""), " ")}"; fields name,cover.image_id,cover.width,cover.height,artworks.image_id,artworks.width,artworks.height,screenshots.image_id,screenshots.width,screenshots.height; limit 12;"""
        val r = Http.request("https://api.igdb.com/v4/games", "POST", mapOf("Client-ID" to clave.substringBefore(':'), "Authorization" to "Bearer ${acceso(clave)}", "Accept" to "application/json"), pide.toByteArray(), "text/plain", timeoutMs = 9_000)
        if (r.status !in 200..299) throw HttpException(r.status, "HTTP ${r.status} — IGDB")
        return leer(JSONArray(r.body), nombre)
    }
}

/** Lo que dicen del juego su ejecutable y su carpeta: «DefJamFightForNY.exe» → «Def Jam Fight For NY». */
internal fun pistasDe(g: Game): List<String> {
    fun parte(p: String?) = p?.trimEnd('/', '\\')?.substringAfterLast('/')?.substringAfterLast('\\')
    return listOfNotNull(parte(g.exePath)?.substringBeforeLast('.'), parte(g.installDir)).map { MismoJuego.paraBuscar(it) }
        .map { it.replace(Regex("""(?i)\b(recomp|recompiled|recompilation|port|pc|usa|ntsc|pal)\b"""), " ").replace(Regex("""\s+"""), " ").trim() }
        .filter { it.lowercase(Locale.ROOT).length >= 3 }.distinct()
}
