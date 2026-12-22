package com.aio.juegos

import com.aio.musica.CancionMusica
import com.aio.musica.RefColeccion
import com.aio.musica.TipoColeccion
import com.aio.musica.motor.ItemListaYt
import com.aio.musica.motor.YouTubeMusica

/** De dónde sale la banda sonora de un juego (aparte para probar sin red). Todo bloquea: en un hilo de fondo. */
internal interface FuenteBanda {
    fun albumes(texto: String): List<ItemListaYt>
    fun playlists(texto: String): List<ItemListaYt>
    fun canciones(texto: String): List<CancionMusica>
    fun lista(id: String): List<CancionMusica>
}

/** La búsqueda de Música (YouTube Music). */
internal object FuenteBandaYouTube : FuenteBanda {
    override fun albumes(texto: String) = YouTubeMusica.buscarAlbumes(texto)
    override fun playlists(texto: String) = YouTubeMusica.buscarPlaylists(texto)
    override fun canciones(texto: String) = YouTubeMusica.buscarCanciones(texto)
    override fun lista(id: String) = YouTubeMusica.lista(id).canciones
}

/** Lo que se halló: las canciones y la lista de donde son (null si son canciones sueltas). */
internal data class BandaHallada(val titulo: String, val autor: String, val portada: String?, val canciones: List<CancionMusica>, val ref: RefColeccion?)

/**
 * Busca la banda sonora de un juego por su nombre: primero un álbum que se llame como él, después una playlist y, si no
 * hay, canciones sueltas que digan ser de su banda sonora. No se conforma con algo parecido: una lista de otro juego (o de
 * otra entrega de la saga) no cuenta.
 */
internal object BuscadorBanda {
    private val palabras = Regex("""\b(soundtracks?|ost|score|banda sonora|music (of|from)|musica (de|del)|original game|game music|videogame)\b""")
    private val ajenas = Regex("""\b(covers?|remix(es)?|lo ?fi|piano|tribute|guitar|orchestral cover|karaoke|8 ?bit|metal|epic version|ambience|extended)\b""")
    private val antes = setOf("the", "music", "songs", "of", "from", "for", "official", "original", "game", "videogame", "video", "soundtrack", "ost", "score", "and", "banda", "sonora", "de", "la", "del", "musica", "juego", "selections")
    private val numero = Regex("""^(\d{1,2}|i{1,3}|iv|v|vi{1,3}|ix|x)$""")
    private val romanos = mapOf("ii" to "2", "iii" to "3", "iv" to "4", "v" to "5", "vi" to "6", "vii" to "7", "viii" to "8", "ix" to "9")

    private fun limpiar(t: String) = com.aio.juegos.motor.DownloadSourceParser.normalize(t.replace('+', ' ')).split(' ').joinToString(" ") { romanos[it] ?: it }

    /** De cuántas canciones en adelante es una banda sonora y no un sencillo. */
    private const val Completa = 5

    /** Cuánto parece ser [titulo] la banda sonora de [juego]; 0: no lo es. [esLista]: una playlist tiene que decirlo. */
    fun puntos(juego: String, titulo: String, autor: String = "", esLista: Boolean = false): Int {
        val j = NombresCatalogo.clave(juego).let(::limpiar).ifEmpty { return 0 }
        val t = " ${limpiar(titulo)} "
        val i = t.indexOf(" $j ")
        if (i < 0) return 0
        // «Conquer & Control» no es «Control»: antes del nombre solo va «The Music of…» y cosas así
        if (t.substring(0, i).trim().split(' ').any { it.isNotEmpty() && it !in antes }) return 0
        // «Hades II» no es «Hades»: lo que sigue del nombre es el número de otra entrega
        val sigue = t.substring(i + j.length + 2).trim().substringBefore(' ')
        if (numero.matches(sigue)) return 0
        val loDice = palabras.containsMatchIn(t)
        if (!loDice && (esLista || t.trim() != j)) return 0
        if (ajenas.containsMatchIn(t) && !ajenas.containsMatchIn(j)) return 0
        return (if (loDice) 10 else 4) + (if (i == 0) 3 else 0) + (if (esLista) 0 else 3) - (t.trim().length - j.length) / 12 + (if ("various" in autor.lowercase()) -1 else 0)
    }

    /** null: no se encontró. Lanza la excepción de red si no se pudo preguntar nada. */
    fun buscar(titulo: String, fuente: FuenteBanda): BandaHallada? {
        val juego = titulo.replace(Regex("[™®©]"), "").trim()
        // un sencillo de dos canciones solo si no hay nada más completo
        var corta: BandaHallada? = null
        var error: Exception? = null
        var respondio = false
        fun <T> intentar(bloque: () -> List<T>): List<T> = try { bloque().also { respondio = true } } catch (e: Exception) { error = e; emptyList() }
        fun probar(items: List<ItemListaYt>, tipo: TipoColeccion, esLista: Boolean): BandaHallada? =
            items.distinctBy { it.id }.map { it to puntos(juego, it.titulo, it.detalle, esLista) }.filter { it.second > 0 }.sortedByDescending { it.second }.take(4)
                .firstNotNullOfOrNull { (x, _) ->
                    val canciones = intentar { fuente.lista(x.id) }
                    val h = BandaHallada(x.titulo, x.detalle, x.portada, canciones, RefColeccion(tipo, x.id, x.titulo))
                    if (canciones.size < Completa) { if (canciones.isNotEmpty() && corta == null) corta = h; null } else h
                }
        probar(intentar { fuente.albumes("$juego original soundtrack") } + intentar { fuente.albumes("$juego OST") }, TipoColeccion.Album, false)?.let { return it }
        probar(intentar { fuente.playlists("$juego soundtrack") }, TipoColeccion.PlaylistInternet, true)?.let { return it }
        corta?.let { return it }
        val sueltas = intentar { fuente.canciones("$juego soundtrack") }
            .filter { c -> puntos(juego, "${c.titulo} ${c.album.orEmpty()}", esLista = true) > 0 }.distinctBy { it.id }
        if (sueltas.isNotEmpty()) return BandaHallada("Canciones de $juego", "", sueltas.first().portada, sueltas, null)
        if (!respondio) error?.let { throw it }
        return null
    }

    /** «24 canciones · 1 h 12 min». */
    fun resumen(canciones: List<CancionMusica>): String {
        val min = (canciones.sumOf { it.duracionSeg } + 30) / 60
        val n = if (canciones.size == 1) "1 canción" else "${canciones.size} canciones"
        return if (min <= 0) n else "$n · " + if (min >= 60) "${min / 60} h ${min % 60} min" else "$min min"
    }
}
