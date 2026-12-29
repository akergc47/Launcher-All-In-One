package com.aio.juegos

import androidx.compose.ui.graphics.Color
import com.aio.datos.BorradoSeguro
import com.aio.juegos.motor.DownloadJob
import com.aio.juegos.motor.DownloadSourceParser
import com.aio.juegos.motor.DownloadState
import com.aio.juegos.motor.UriKind
import java.io.File
import java.util.Locale

/** De qué es lo que ocupa espacio en Descargas. */
enum class TipoDescarga(val titulo: String, val plural: String, val color: Color) {
    Zip("ZIP", "ZIP", Color(0xFFFFB84D)), Torrent("Torrent", "Torrent", Color(0xFF5AD1FF)),
    Instalador("Instalador", "Instaladores", Color(0xFF9BE08A)), Carpeta("Carpeta instalada", "Carpetas instaladas", Color(0xFFB79CFF)),
}

/** Un renglón de Descargas: los archivos de un tipo que dejó una descarga. Sin [archivos]: ya no está en el disco y solo queda en el historial. */
internal data class DescargaEnDisco(
    val id: String,
    /** La descarga de la que salió; null: estaba suelto en la carpeta de descargas. */
    val trabajo: String?,
    val juego: String,
    val tipo: TipoDescarga,
    val carpeta: File,
    val archivos: List<File>,
    val bytes: Long,
    val fechaMs: Long,
    /** El juego está en la biblioteca y ya no necesita este archivo. */
    val yaInstalado: Boolean = false,
) {
    val enDisco: Boolean get() = archivos.isNotEmpty()
}

/** Todo lo de Descargas, ya medido. */
internal class ResumenDescargas(val elementos: List<DescargaEnDisco>, val disco: String, val libres: Long) {
    val total: Long = elementos.sumOf { it.bytes }
    val porTipo: Map<TipoDescarga, Long> = TipoDescarga.entries.associateWith { t -> elementos.filter { it.tipo == t }.sumOf { it.bytes } }
    val masPesados: List<DescargaEnDisco> = elementos.filter { it.enDisco }.sortedByDescending { it.bytes }
    val historial: List<DescargaEnDisco> = elementos.sortedByDescending { it.fechaMs }
    /** Lo que se libera al borrar los comprimidos de juegos que ya están instalados. */
    val porLiberar: Long = elementos.filter { it.tipo == TipoDescarga.Zip && it.yaInstalado }.sumOf { it.bytes }
}

/** Arma y borra lo de Descargas. Lee el disco: en IO. */
internal object HistorialDescargas {
    private val comprimido = Regex("""(?i)\.(zip|rar|7z|iso|tar|gz|xz|r\d\d|z\d\d|\d{3})$""")
    private val instalador = Regex("""(?i)(^|[^a-z])(setup|install|installer|instalador)[^\\/]*\.(exe|msi|bin)$|\.msi$""")

    private fun clave(f: File) = f.absoluteFile.normalize().path.lowercase(Locale.ROOT)

    /** Las descargas terminadas con lo que queda de ellas y los instaladores [sueltos] de la carpeta. [instalados]: claves de los juegos de tu biblioteca que están instalados. */
    fun leer(
        trabajos: List<DownloadJob>, nombre: (String) -> String, carpeta: File, sueltos: List<com.aio.datos.InstaladorBajado>, instalados: Set<String>,
        /** ¿La carpeta de esta descarga es la que AIO le hizo? Si no, no se mide ni se ofrece borrarla. */
        propia: (DownloadJob) -> Boolean = { true },
    ): ResumenDescargas {
        val vistos = HashSet<String>()
        val l = ArrayList<DescargaEnDisco>()
        // la más nueva primero: si dos descargas usaron la misma carpeta, sus archivos se cuentan una vez
        for (j in trabajos.filter { it.state == DownloadState.DONE }.sortedByDescending { it.finishedMs ?: it.createdMs }) l += deTrabajo(j, nombre(j.title), trabajos, instalados, vistos, propia(j))
        for (s in sueltos) {
            if (!vistos.add(clave(s.archivo))) continue
            val tipo = if (comprimido.containsMatchIn(s.archivo.name)) TipoDescarga.Zip else TipoDescarga.Instalador
            l += DescargaEnDisco("suelto:${clave(s.archivo)}", null, s.juego, tipo, s.archivo.absoluteFile.parentFile, listOf(s.archivo), s.bytes, s.archivo.lastModified(), NombresCatalogo.clave(s.juego) in instalados)
        }
        val raiz = generateSequence(carpeta.absoluteFile) { it.parentFile }.firstOrNull { it.isDirectory } ?: carpeta
        return ResumenDescargas(l, generateSequence(raiz) { it.parentFile }.last().path.trimEnd('\\', '/').ifEmpty { "/" }, raiz.usableSpace)
    }

    private fun deTrabajo(j: DownloadJob, juego: String, todos: List<DownloadJob>, instalados: Set<String>, vistos: MutableSet<String>, propia: Boolean): List<DescargaEnDisco> {
        val raiz = File(j.folder)
        val fecha = j.finishedMs ?: j.createdMs
        val porTorrent = DownloadSourceParser.kindOf(j.uri).let { it == UriKind.MAGNET || it == UriKind.TORRENT_FILE }
        // otra descarga que sigue en esa carpeta: no se mide a medias
        val ocupada = todos.any { it.id != j.id && !it.state.finished && clave(File(it.folder)) == clave(raiz) }
        val bajados = j.files.map { File(raiz, it) }.filter { clave(it).startsWith(clave(raiz) + File.separator) }.map(::clave).toSet()
        val grupos = if (ocupada || !propia) emptyMap() else BorradoSeguro.archivosDe(raiz).filter { vistos.add(clave(it)) }.groupBy { f ->
            when {
                clave(f) in bajados && porTorrent -> TipoDescarga.Torrent
                clave(f) in bajados && comprimido.containsMatchIn(f.name) -> TipoDescarga.Zip
                (clave(f) in bajados && instalador.containsMatchIn(f.name)) || j.installer?.let { clave(File(it)) } == clave(f) -> TipoDescarga.Instalador
                else -> TipoDescarga.Carpeta
            }
        }
        val listo = NombresCatalogo.clave(juego) in instalados
        if (grupos.isEmpty()) {
            val tipo = when { porTorrent -> TipoDescarga.Torrent; j.files.any { comprimido.containsMatchIn(it) } -> TipoDescarga.Zip; j.installer != null -> TipoDescarga.Instalador; else -> TipoDescarga.Carpeta }
            return listOf(DescargaEnDisco("${j.id}:nada", j.id, juego, tipo, raiz, emptyList(), 0, fecha))
        }
        return grupos.map { (t, f) -> DescargaEnDisco("${j.id}:${t.name}", j.id, juego, t, raiz, f, f.sumOf { it.length() }, fecha, listo) }
    }

    /**
     * Las carpetas donde se puede borrar: la de descargas de los ajustes y las que creó cada descarga (la de antes, si la cambiaste). La de una descarga
     * solo cuenta si está dentro de la de los ajustes o tiene el nombre que AIO le pone: así un historial dañado no convierte cualquier carpeta en una de descargas.
     */
    fun raices(carpeta: File, trabajos: List<DownloadJob>, nombreCarpeta: (String) -> String): List<File> =
        listOf(carpeta) + trabajos.filter { esPropia(it, carpeta, nombreCarpeta) }.map { File(it.folder) }

    fun esPropia(j: DownloadJob, carpeta: File, nombreCarpeta: (String) -> String): Boolean =
        File(j.folder).let { it.isAbsolute && (it.name.equals(nombreCarpeta(j.title), ignoreCase = true) || (it.normalize().parentFile != null && clave(it.normalize().parentFile) == clave(carpeta))) }

    /** Borra los archivos de [d] y las carpetas que queden vacías. Devuelve los bytes liberados; [quedo]: algo no se pudo borrar. */
    fun borrar(d: DescargaEnDisco, seguro: BorradoSeguro): Resultado {
        val libres = seguro.borrar(d.archivos)
        if (d.trabajo != null) seguro.quitarVacias(d.carpeta)
        return Resultado(libres, d.archivos.count { it.exists() })
    }

    class Resultado(val bytes: Long, val quedaron: Int)
}

/** «84.6 GB», «850 MB»: con un decimal, como en el diseño. */
internal fun pesoCorto(bytes: Long): String {
    val gb = bytes / 1_073_741_824.0
    return when {
        bytes <= 0 -> "0 GB"
        gb >= 100 -> "%,.0f GB".format(Locale.US, gb)
        gb >= 1 -> "%.1f GB".format(Locale.US, gb).replace(".0 GB", " GB")
        bytes >= 1_048_576 -> "${bytes / 1_048_576} MB"
        else -> "${(bytes / 1024).coerceAtLeast(1)} KB"
    }
}
