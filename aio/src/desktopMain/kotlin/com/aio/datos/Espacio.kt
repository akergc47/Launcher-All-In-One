package com.aio.datos

import com.aio.ui.ClaseImagen
import java.io.File
import java.io.IOException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes

/*
 * Configuración › Sistema › Almacenamiento: qué ocupa espacio y se puede borrar. Regla: solo entra lo que AIO bajó o hizo y puede
 * volver a hacer. La biblioteca, las partidas, los ajustes, las claves, el progreso, las portadas que elegiste, la música
 * descargada y los juegos nunca están aquí.
 */

/** Cada cosa que se puede borrar. [seguro]: entra en «Borrar todo lo seguro». [pregunta]: lo que se dice antes de borrar. */
enum class QueOcupa(val nombre: String, val explicacion: String, val pregunta: String, val seguro: Boolean = true) {
    PortadasJuegos("Portadas de juegos", "Portadas, fondos y logos que AIO bajó. Las que elegiste tú se quedan.", "Se vuelven a bajar al ver tu biblioteca. Las que elegiste se quedan."),
    FuentesExternas("Imágenes de fuentes externas", "Las portadas chicas de Descubrir y «Ver más».", "Se vuelven a bajar al entrar a Descubrir."),
    Cine("Pósteres de Cine", "Pósteres, fondos y logos de películas y series.", "Se vuelven a bajar al entrar a Cine."),
    Capturas("Capturas y tráileres", "Capturas de juegos, miniaturas de video y lo que se guarda de los tráileres.", "Se vuelven a bajar al verlas."),
    Musica("Caché de Música", "Portadas y recomendaciones guardadas. Tus canciones descargadas no se tocan.", "Las recomendaciones y portadas se vuelven a bajar. Tu música descargada, tus playlists y tus Me gusta se quedan."),
    Datos("Fichas y precios guardados", "Descripciones, precios y nombres de juegos que AIO consultó en internet.", "Se vuelven a consultar poco a poco; Descubrir puede tardar más la primera vez."),
    Peliculas("Video guardado al ver películas", "Los pedazos de películas y series que se guardan mientras se ven (P2P) y subtítulos temporales.", "Lo que dejaste a la mitad sigue donde iba, pero el video se vuelve a bajar."),
    Otras("Otras imágenes", "Imágenes bajadas que no son de lo anterior.", "Se vuelven a bajar al verlas."),
    Registros("Registros de errores", "Anotaciones de fallas para revisar problemas.", "No cambia nada de AIO."),
    Actualizaciones("Actualizaciones descargadas", "El paquete de una versión nueva o restos de una anterior.", "Si hay una versión lista para poner, tendrá que descargarse otra vez.", seguro = false),
    CopiasPrevias("Copias de antes de importar", "Lo que AIO guardó antes de poner un respaldo o una configuración, por si querías regresar.", "Ya no podrás deshacer la última importación.", seguro = false),
}

/** Dónde está todo. [nuvioCache]: la caché de Nuvio (Cine). */
class LugaresAio(val datos: File, val juegos: File = File(datos, "Juegos"), val nuvioCache: File? = null) {
    val imagenes = File(juegos, "Manifiestos/imagenes")
    private val manifiestos = File(juegos, "Manifiestos")
    val musica = File(datos, "musica")

    /** Los archivos de [q], ninguno fuera de las carpetas de AIO. */
    fun archivos(q: QueOcupa): List<File> {
        fun img(vararg c: ClaseImagen) = imagenes.listFiles()?.filter { f -> f.isFile && c.any { f.name.startsWith(it.prefijo) } }.orEmpty()
        fun de(vararg f: File) = f.flatMap(::dentro)
        fun nuvio(vararg n: String) = nuvioCache?.let { c -> n.flatMap { dentro(File(c, it)) } }.orEmpty()
        return when (q) {
            QueOcupa.PortadasJuegos -> img(ClaseImagen.Juego)
            QueOcupa.FuentesExternas -> imagenes.listFiles()?.filter { it.isFile && it.name.startsWith("mini_") }.orEmpty()
            QueOcupa.Cine -> img(ClaseImagen.Cine) + nuvio("gif-cache", "member_profile_backgrounds", "member_profile_avatars")
            QueOcupa.Capturas -> img(ClaseImagen.Captura) + de(File(datos, "miniaturas-video"), File(datos, "cine-trailers.json"))
            // «portadas-pc» sale de tus archivos y solo se rehace al volver a buscarlos: se queda
            QueOcupa.Musica -> img(ClaseImagen.Musica) + de(File(musica, "cache"), File(musica, "recomendaciones.json")).filterNot { it.toPath().startsWith(File(musica, "cache/portadas-pc").toPath()) }
            QueOcupa.Datos -> de(File(manifiestos, "fichas"), File(manifiestos, "consolas"), File(manifiestos, "descubrir-steam.json"), File(manifiestos, "descubrir-precios.json"), File(manifiestos, "arte-buscado.json"))
            QueOcupa.Peliculas -> nuvio("nuvio-engine", "subtitles", "audiosync")
            QueOcupa.Otras -> imagenes.listFiles()?.filter { f -> f.isFile && !f.name.startsWith("mini_") && ClaseImagen.entries.none { it != ClaseImagen.Otra && f.name.startsWith(it.prefijo) } }.orEmpty()
            QueOcupa.Registros -> de(File(juegos, "Registros")) + nuvio("sentry")
            QueOcupa.Actualizaciones -> de(File(datos, "actualizacion"))
            QueOcupa.CopiasPrevias -> de(File(datos, Respaldo.ANTES_DE_IMPORTAR), File(datos, ConfiguracionPendiente.COPIA))
        }
    }

    fun ocupa(q: QueOcupa): Long = archivos(q).sumOf { it.length() }

    /** Borra [q] y devuelve los bytes que se liberaron de verdad (lo que Windows tiene en uso se queda). */
    fun borrar(q: QueOcupa): Long = archivos(q).sumOf { f -> val n = f.length(); if (borrarArchivo(f)) n else 0L }

    companion object {
        /** Todos los archivos de [f] (o él mismo), sin seguir accesos directos: lo que apuntan no es de AIO. */
        fun dentro(f: File): List<File> {
            val p = f.toPath()
            if (Files.isSymbolicLink(p) || !f.exists()) return emptyList()
            if (f.isFile) return listOf(f)
            val l = ArrayList<File>()
            runCatching {
                Files.walkFileTree(p, object : SimpleFileVisitor<Path>() {
                    override fun visitFile(x: Path, a: BasicFileAttributes): FileVisitResult { if (a.isRegularFile) l += x.toFile(); return FileVisitResult.CONTINUE }
                    override fun visitFileFailed(x: Path, e: IOException) = FileVisitResult.CONTINUE
                })
            }
            return l
        }

        fun borrarArchivo(f: File): Boolean = runCatching { Files.deleteIfExists(f.toPath()) }.getOrDefault(false)
    }
}

/** Un instalador o .zip de un juego que ya se bajó. [deAio]: lo descargó AIO (si no, estaba en tu carpeta de descargas). */
class InstaladorBajado(val archivo: File, val juego: String, val bytes: Long, val deAio: Boolean)

/** Lo que se necesita saber de una descarga para encontrar sus archivos. */
class DescargaHecha(val carpeta: String, val archivos: List<String>, val juego: String, val instalador: String?, val enCurso: Boolean)

/**
 * Los .zip, .rar, .7z, .iso e instaladores que quedaron de descargas de juegos. Nunca sale un ejecutable de tu biblioteca ni nada de
 * una descarga en curso; dentro de la carpeta de un juego instalado solo cuentan los archivos que AIO sabe que bajó (un juego
 * puede traer sus propios .zip).
 */
object InstaladoresBajados {
    private val comprimido = Regex("""(?i)\.(zip|rar|7z|iso|tar|gz|xz|r\d\d|z\d\d|\d{3})$""")
    private val instalador = Regex("""(?i)(^|[^a-z])(setup|install|installer|instalador)[^\\/]*\.(exe|msi)$|\.msi$""")

    /** [enUso]: los ejecutables de tu biblioteca. [instalados]: las carpetas de tus juegos. [propias]: las de AIO, donde no se busca. */
    fun buscar(carpeta: File, hechas: List<DescargaHecha>, enUso: Set<String>, instalados: List<String>, propias: List<File>): List<InstaladorBajado> {
        fun clave(f: File) = f.absoluteFile.normalize().path.lowercase()
        val usados = enUso.map { clave(File(it)) }.toSet()
        val juegos = instalados.map { clave(File(it)) }
        val enCurso = hechas.filter { it.enCurso }.map { clave(File(it.carpeta)) }
        val salida = LinkedHashMap<String, InstaladorBajado>()
        fun poner(f: File, juego: String, deAio: Boolean) {
            val k = clave(f)
            if (!f.isFile || Files.isSymbolicLink(f.toPath()) || k in usados || k in salida || enCurso.any { k == it || k.startsWith(it + File.separator) }) return
            salida[k] = InstaladorBajado(f, juego, f.length(), deAio)
        }
        for (d in hechas.filterNot { it.enCurso }) {
            val raiz = File(d.carpeta)
            for (n in d.archivos) {
                val f = File(raiz, n)
                // el nombre viene del servidor: que no salga de su carpeta
                if (!clave(f).startsWith(clave(raiz) + File.separator)) continue
                if (comprimido.containsMatchIn(n) || instalador.containsMatchIn(n)) poner(f, d.juego, true)
                poner(File(raiz, "$n.part"), "${d.juego} (a medias)", true)
            }
            d.instalador?.let { poner(File(it), d.juego, true) }
        }
        val saltar = propias.map(::clave).toSet()
        fun suelto(f: File) = (comprimido.containsMatchIn(f.name) || instalador.containsMatchIn(f.name))
        carpeta.listFiles().orEmpty().forEach { f ->
            when {
                clave(f) in saltar || Files.isSymbolicLink(f.toPath()) -> {}
                f.isFile -> if (suelto(f)) poner(f, f.nameWithoutExtension, false)
                f.isDirectory && juegos.none { it == clave(f) || it.startsWith(clave(f) + File.separator) } -> f.listFiles().orEmpty().filter { it.isFile && suelto(it) }.forEach { poner(it, f.name, false) }
            }
        }
        return salida.values.sortedByDescending { it.bytes }
    }
}
