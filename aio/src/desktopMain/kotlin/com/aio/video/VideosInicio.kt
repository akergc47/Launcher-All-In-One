package com.aio.video

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.aio.datos.Rutas
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import kotlin.random.Random

/**
 * Los videos de inicio: los archivos de la carpeta «Videos de inicio» (.webm y .mp4), cuál suena en cada arranque y
 * sus miniaturas. La carpeta cuelga de la carpeta principal que se eligió en el primer inicio (Juegos\Videos de inicio);
 * sin carpeta principal, de la carpeta de datos de AIO.
 */
object VideosInicio {
    val extensiones = listOf("webm", "mp4")

    /** Dónde van los videos. */
    fun carpeta(principal: String?, datos: File = Rutas.datos): File =
        if (principal.isNullOrBlank()) File(datos, "Juegos/Videos de inicio") else File(File(principal, "Juegos"), "Videos de inicio")

    fun esVideo(nombre: String) = extensiones.any { nombre.endsWith(".$it", ignoreCase = true) }

    /** Los videos de [carpeta], por nombre. */
    fun listar(carpeta: File): List<File> =
        carpeta.listFiles { f -> f.isFile && esVideo(f.name) }.orEmpty().sortedBy { it.name.lowercase() }

    /** Copia [origen] a [carpeta] sin pisar a otro con el mismo nombre. Devuelve el archivo nuevo (null si no se pudo o no es un video). */
    fun agregar(carpeta: File, origen: Path): File? {
        if (!esVideo(origen.fileName.toString())) return null
        return runCatching {
            carpeta.mkdirs()
            val nombre = origen.fileName.toString()
            val base = nombre.substringBeforeLast('.')
            val ext = nombre.substringAfterLast('.')
            var destino = File(carpeta, nombre)
            var n = 2
            while (destino.exists()) { destino = File(carpeta, "$base ($n).$ext"); n++ }
            Files.copy(origen, destino.toPath(), StandardCopyOption.COPY_ATTRIBUTES)
            destino
        }.getOrNull()
    }

    /** Quita un video de la carpeta (el archivo se borra). */
    fun quitar(archivo: File): Boolean = runCatching { archivo.delete() }.getOrDefault(false)

    /**
     * El video de este arranque: uno al azar entre [archivos] ([aleatorio]) o el [elegido] por nombre; si el elegido ya no
     * está, el primero. null si no hay ninguno.
     */
    fun paraEsteArranque(archivos: List<File>, elegido: String?, aleatorio: Boolean, azar: Random = Random.Default): File? = when {
        archivos.isEmpty() -> null
        aleatorio -> archivos[azar.nextInt(archivos.size)]
        else -> archivos.firstOrNull { it.name == elegido } ?: archivos.first()
    }

    /** «0:05», «1:07». */
    fun duracionTexto(ms: Long): String {
        val s = (ms / 1000).coerceAtLeast(0)
        return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
    }
}

/** Lo que se sabe de un video para mostrarlo en la lista. */
class VistaVideo(val archivo: File, val duracionMs: Long, val miniatura: ImageBitmap?)

/**
 * Miniaturas y duraciones de los videos, guardadas en la carpeta de datos (miniaturas-video) para no abrir cada video
 * cada vez. Se sacan con libmpv: se abre el video en el 15 % y se toma el primer cuadro.
 */
class MiniaturasVideo(private val rutaLibmpv: () -> String?, private val carpeta: File = File(Rutas.datos, "miniaturas-video")) {
    private fun clave(a: File) = "${a.name.hashCode().toUInt().toString(16)}-${a.length()}-${a.lastModified() / 1000}"

    /** Lo que ya se guardó de [a] (null: aún no). */
    fun guardada(a: File): VistaVideo? {
        val k = clave(a)
        val png = File(carpeta, "$k.png")
        val txt = File(carpeta, "$k.txt")
        val ms = runCatching { txt.readText().trim().toLong() }.getOrNull() ?: return null
        val imagen = if (png.isFile) runCatching { org.jetbrains.skia.Image.makeFromEncoded(png.readBytes()).toComposeImageBitmap() }.getOrNull() else null
        return VistaVideo(a, ms, imagen)
    }

    /** Saca la miniatura y la duración de [a] (bloquea hasta 8 s; llamar fuera del hilo de la interfaz). */
    fun sacar(a: File): VistaVideo {
        guardada(a)?.let { return it }
        val v = VideoMpv(rutaLibmpv, mapOf("ao" to "null", "audio" to "no"))
        var imagen: ImageBitmap? = null
        var ms = 0L
        try {
            if (v.disponible) {
                v.tamano(320, 180)
                if (v.abrir(a.absolutePath, 0, inicioPorciento = 15)) {
                    val limite = System.currentTimeMillis() + 8000
                    while (System.currentTimeMillis() < limite && (!v.hayImagen || v.duracionMs <= 0) && v.estado != EstadoVideo.Fallo) Thread.sleep(40)
                    ms = v.duracionMs
                    imagen = v.fotograma
                }
            }
        } finally {
            v.cerrar()
        }
        val k = clave(a)
        runCatching {
            carpeta.mkdirs()
            if (ms > 0) File(carpeta, "$k.txt").writeText(ms.toString())
            imagen?.let { i ->
                val datos = org.jetbrains.skia.Image.makeFromBitmap(i.asSkiaBitmap()).encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG)
                datos?.let { File(carpeta, "$k.png").writeBytes(it.bytes) }
            }
        }
        return VistaVideo(a, ms, imagen)
    }
}
