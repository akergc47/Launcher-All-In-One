package com.aio.musica.motor

import com.aio.juegos.motor.Http
import com.aio.musica.CancionMusica
import com.aio.musica.claveTitulo
import com.aio.musica.lugarDeCancion
import com.aio.musica.normalizar
import org.json.JSONObject

/** De dónde sale el álbum de una canción (aparte para probar sin red). Todo bloquea y puede lanzar. */
interface FuenteAlbum {
    /** Los nombres de los álbumes donde sale la canción, como los da un catálogo público. */
    fun nombres(titulo: String, artista: String): List<String>
    fun albumes(texto: String): List<ItemListaYt>
    fun lista(id: String): ListaYt
}

/** Deezer dice en qué álbum sale una canción (la búsqueda de YouTube Music no lo trae); el álbum se abre de YouTube Music. */
internal object FuenteAlbumPublica : FuenteAlbum {
    override fun nombres(titulo: String, artista: String): List<String> {
        val q = "artist:\"${artista.replace("\"", "")}\" track:\"${titulo.replace("\"", "")}\""
        return deBusqueda(Http.getText("https://api.deezer.com/search?" + Http.query(mapOf("q" to q, "limit" to "25")), timeoutMs = 10_000), titulo, artista)
    }

    internal fun deBusqueda(texto: String, titulo: String, artista: String): List<String> {
        val o = JSONObject(texto)
        o.optJSONObject("error")?.let { throw java.io.IOException("Deezer: ${it.optString("message")}") }
        val l = o.optJSONArray("data") ?: return emptyList()
        return List(l.length()) { l.getJSONObject(it) }
            .filter { t -> claveTitulo(t.optString("title"), artista) == claveTitulo(titulo, artista) && BuscadorAlbum.mismoArtista(t.optJSONObject("artist")?.optString("name").orEmpty(), artista) }
            .mapNotNull { it.optJSONObject("album")?.optString("title")?.takeIf(String::isNotBlank) }.distinct()
    }

    override fun albumes(texto: String) = YouTubeMusica.buscarAlbumes(texto)
    override fun lista(id: String) = YouTubeMusica.lista(id)
}

/**
 * Halla el álbum donde sale una canción: con el nombre que ya trae o, si no, con los que dé la fuente. Solo vale uno donde de verdad
 * esté la canción (o que se llame igual y sea del mismo artista, si el nombre ya se sabía). Un disco se prefiere al sencillo, y
 * cualquiera de los dos a una recopilación.
 */
internal object BuscadorAlbum {
    private val recopilacion = Regex("""\b(best of|greatest|grandes exitos|exitos|lo mejor|lo esencial|the essential|anthology|antologia|collection|coleccion|top \d+|hits|playlist|mix|various)\b""")
    private const val Sencillo = 3

    /** «Ruta 57 (Edición de lujo)» → «ruta 57». */
    private fun claveAlbum(t: String) = normalizar(t.replace(Regex("""[(\[][^)\]]*[)\]]"""), "").replace(Regex("""\s+-\s+(single|ep|sencillo)\s*$""", RegexOption.IGNORE_CASE), "")).ifEmpty { normalizar(t) }

    internal fun mismoArtista(a: String, b: String): Boolean {
        val x = " ${normalizar(a)} "; val y = " ${normalizar(b)} "
        return x.isBlank() || y.isBlank() || x in y || y in x
    }

    /** null: no se encontró. Lanza la excepción de red si no se halló y YouTube Music no contestó algo (entonces no se sabe). */
    fun buscar(c: CancionMusica, fuente: FuenteAlbum): ListaYt? {
        val artista = c.artistas.firstOrNull()?.nombre.orEmpty()
        val titulo = ClienteLrclib.limpiarTitulo(c.titulo)
        var error: Exception? = null
        fun <T> intentar(que: () -> T): T? = try { que() } catch (e: InterruptedException) { throw e } catch (e: Exception) {
            // dos veces sin respuesta: no contesta, y seguir preguntando solo haría esperar
            if (error != null) throw e
            error = e
            null
        }

        val vistos = HashMap<String, ListaYt?>()
        fun cargar(id: String) = vistos.getOrPut(id) { intentar { fuente.lista(id) } }
        fun conNombre(nombre: String): Pair<ListaYt?, ListaYt?> {
            val k = claveAlbum(nombre)
            val hallados = intentar { fuente.albumes("$nombre $artista".trim()) }.orEmpty()
                .filter { a -> claveAlbum(a.titulo).let { it == k || it.startsWith("$k ") || k.startsWith("$it ") } }
                .sortedBy { a -> (if (claveAlbum(a.titulo) == k) 0 else 2) + (if (mismoArtista(a.detalle, artista)) 0 else 1) }.take(3)
            var igual: ListaYt? = null
            for (a in hallados) {
                val l = cargar(a.id) ?: continue
                if (lugarDeCancion(l.canciones, c) >= 0) return l to igual
                if (igual == null && l.canciones.isNotEmpty() && claveAlbum(a.titulo) == k && a.detalle.isNotBlank() && mismoArtista(a.detalle, artista)) igual = l
            }
            return null to igual
        }

        var parecido: ListaYt? = null
        c.album?.takeIf { it.isNotBlank() }?.let { n -> val (si, igual) = conNombre(n); if (si != null) return si; parecido = igual }
        var sencillo: ListaYt? = null
        val nombres = if (titulo.isBlank() || artista.isBlank()) emptyList() else runCatching { fuente.nombres(titulo, artista) }.onFailure { if (it is InterruptedException) throw it }.getOrDefault(emptyList())
        val (recopilaciones, discos) = nombres.partition { recopilacion.containsMatchIn(normalizar(it)) }
        // «Thriller» antes que «Thriller 25 Super Deluxe Edition»
        val claves = discos.map(::claveAlbum).distinct()
        for (n in discos.sortedBy { n -> claves.any { claveAlbum(n).startsWith("$it ") } }.distinctBy(::claveAlbum).take(3)) {
            val l = conNombre(n).first ?: continue
            if (l.canciones.size > Sencillo) return l
            if (sencillo == null) sencillo = l
        }
        (parecido ?: sencillo)?.let { return it }
        for (n in recopilaciones.take(2)) conNombre(n).first?.let { return it }
        // el nombre no se supo: un álbum del artista que salga al buscar la canción y que la tenga
        if (artista.isNotBlank()) for (a in intentar { fuente.albumes("$titulo $artista") }.orEmpty().filter { it.detalle.isNotBlank() && mismoArtista(it.detalle, artista) }.take(3)) {
            cargar(a.id)?.takeIf { lugarDeCancion(it.canciones, c) >= 0 }?.let { return it }
        }
        error?.let { throw it }
        return null
    }
}
