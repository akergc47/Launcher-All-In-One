package com.aio.musica.motor

import com.aio.musica.ArtistaRef
import com.aio.musica.CancionMusica
import com.aio.musica.OrigenCancion
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.logging.Level
import java.util.logging.Logger

/** Un archivo de música de tu PC con lo que dicen sus etiquetas. */
data class ArchivoPc(
    val cancion: CancionMusica,
    val tamano: Long,
    val modificado: Long,
    /** Letra dentro de las etiquetas (USLT/LYRICS) o en un .lrc al lado. */
    val letra: String? = null,
    val pista: Int = 0,
)

/**
 * «En mi PC»: busca música en tus carpetas y lee sus etiquetas (título, artista, álbum, año, género, pista, duración,
 * letra y portada) con jaudiotagger. Lo leído se guarda en «musica/mipc.json» y solo se vuelve a leer lo que cambió.
 * Nunca escribe, convierte ni borra tus archivos: las portadas se copian a la caché de AIO.
 */
class EnMiPc(private val carpetaDatos: File) {
    private val indice = File(carpetaDatos, "mipc.json")
    private val portadas = File(carpetaDatos, "cache/portadas-pc")

    companion object {
        val Extensiones = setOf("mp3", "flac", "ogg", "oga", "opus", "m4a", "mp4", "aac", "wav", "wma", "aif", "aiff", "alac", "ape", "wv", "dsf", "webm", "mka")

        init {
            // jaudiotagger escribe muchísimo en el registro
            Logger.getLogger("org.jaudiotagger").level = Level.OFF
        }

        fun idDe(f: File) = "pc:" + f.absolutePath
    }

    /** Lo leído la última vez (para mostrar algo al abrir, antes de volver a buscar). */
    fun cargarIndice(): List<ArchivoPc> = runCatching {
        if (!indice.isFile) return emptyList()
        val a = JSONArray(indice.readText())
        List(a.length()) { i ->
            val o = a.getJSONObject(i)
            val letra = o.optString("letra").ifEmpty { null }
            ArchivoPc(AlmacenMusica.cancionDe(o.getJSONObject("c")).copy(letraGuardada = letra != null), o.optLong("tam"), o.optLong("mod"), letra, o.optInt("pista"))
        }
    }.getOrDefault(emptyList())

    private fun guardarIndice(l: List<ArchivoPc>) = runCatching {
        carpetaDatos.mkdirs()
        indice.writeText(JSONArray(l.map { p ->
            JSONObject().put("c", AlmacenMusica.cancionJson(p.cancion)).put("tam", p.tamano).put("mod", p.modificado).put("pista", p.pista)
                .apply { p.letra?.let { put("letra", it) } }
        }).toString())
    }

    /**
     * Recorre [carpetas] (con subcarpetas) y devuelve la música que hay. Lo que no cambió (mismo tamaño y fecha) no se
     * vuelve a leer. [avance] recibe cuántos archivos van.
     */
    fun buscar(carpetas: List<String>, avance: (Int) -> Unit = {}): List<ArchivoPc> {
        val antes = cargarIndice().associateBy { it.cancion.id }
        val hallados = mutableListOf<ArchivoPc>()
        for (raiz in carpetas.map(::File).filter { it.isDirectory }) {
            raiz.walkTopDown().onEnter { !it.isHidden }.filter { it.isFile && it.extension.lowercase() in Extensiones }.forEach { f ->
                val id = idDe(f)
                val previo = antes[id]
                // lo que no cambió no se vuelve a leer (salvo que se haya borrado su portada de la caché)
                val igual = previo != null && previo.tamano == f.length() && previo.modificado == f.lastModified() &&
                    previo.cancion.portada?.let { File(it).isFile } != false
                hallados += if (igual) previo!! else leer(f)
                if (hallados.size % 25 == 0) avance(hallados.size)
            }
        }
        val unicos = hallados.distinctBy { it.cancion.id }
        guardarIndice(unicos)
        return unicos
    }

    /** Lee las etiquetas de un archivo (si no se puede, el nombre del archivo hace de título). */
    fun leer(f: File): ArchivoPc {
        var titulo = f.nameWithoutExtension
        var artista: String? = null
        var album: String? = null
        var anio: String? = null
        var genero: String? = null
        var pista = 0
        var duracion = 0
        var letra: String? = null
        var portada: String? = null
        runCatching {
            val af = org.jaudiotagger.audio.AudioFileIO.read(f)
            duracion = af.audioHeader?.trackLength ?: 0
            af.tag?.let { t ->
                fun campo(k: org.jaudiotagger.tag.FieldKey) = runCatching { t.getFirst(k) }.getOrNull()?.trim()?.ifEmpty { null }
                campo(org.jaudiotagger.tag.FieldKey.TITLE)?.let { titulo = it }
                artista = campo(org.jaudiotagger.tag.FieldKey.ARTIST) ?: campo(org.jaudiotagger.tag.FieldKey.ALBUM_ARTIST)
                album = campo(org.jaudiotagger.tag.FieldKey.ALBUM)
                anio = campo(org.jaudiotagger.tag.FieldKey.YEAR)?.take(4)
                genero = campo(org.jaudiotagger.tag.FieldKey.GENRE)?.let(::limpiarGenero)
                pista = campo(org.jaudiotagger.tag.FieldKey.TRACK)?.substringBefore('/')?.toIntOrNull() ?: 0
                letra = campo(org.jaudiotagger.tag.FieldKey.LYRICS)
                portada = runCatching { t.firstArtwork?.binaryData }.getOrNull()?.let { guardarPortada(f, it) }
            }
        }
        // si no trae portada: «cover.jpg», «folder.jpg»… de la carpeta
        if (portada == null) {
            portada = f.parentFile?.listFiles()?.firstOrNull {
                it.isFile && it.nameWithoutExtension.lowercase() in setOf("cover", "folder", "front", "portada", "album") &&
                    it.extension.lowercase() in setOf("jpg", "jpeg", "png", "webp")
            }?.absolutePath
        }
        // una letra .lrc al lado del archivo manda sobre la de las etiquetas (suele estar sincronizada)
        val lrc = File(f.parentFile, f.nameWithoutExtension + ".lrc")
        if (lrc.isFile) letra = runCatching { lrc.readText() }.getOrNull() ?: letra
        // «Artista - Título» en el nombre del archivo, si no hay etiquetas
        if (artista == null && titulo == f.nameWithoutExtension && " - " in titulo) {
            artista = titulo.substringBefore(" - ").trim()
            titulo = titulo.substringAfter(" - ").trim()
        }
        val c = CancionMusica(
            id = idDe(f), titulo = titulo,
            artistas = YouTubeMusica.separarArtistas(artista ?: "Desconocido").map { ArtistaRef(it) },
            album = album, duracionSeg = duracion, portada = portada, origen = OrigenCancion.MiPc,
            anio = anio, genero = genero, letraGuardada = letra != null,
        )
        return ArchivoPc(c, f.length(), f.lastModified(), letra, pista)
    }

    /** «(17)» → «Rock» (los géneros de ID3v1 por número). */
    private fun limpiarGenero(g: String): String {
        val n = Regex("""^\((\d+)\)""").find(g)?.groupValues?.get(1)?.toIntOrNull()
        return if (n != null) runCatching { org.jaudiotagger.tag.reference.GenreTypes.getInstanceOf().getValueForId(n) }.getOrNull() ?: g else g
    }

    private fun guardarPortada(f: File, bytes: ByteArray): String? = runCatching {
        // una por álbum (misma carpeta), no una por canción
        val clave = MessageDigest.getInstance("SHA-1").digest((f.parentFile?.absolutePath ?: f.absolutePath).toByteArray() + bytes.size.toString().toByteArray())
            .joinToString("") { "%02x".format(it) }.take(20)
        val destino = File(portadas, "$clave.webp")
        if (destino.isFile || ArchivosMusica.guardarWebp(bytes, destino, 600)) destino.absolutePath else null
    }.getOrNull()
}
