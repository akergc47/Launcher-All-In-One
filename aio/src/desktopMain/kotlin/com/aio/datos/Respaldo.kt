package com.aio.datos

import java.io.File
import java.io.InputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Respaldo de AIO: la carpeta de datos ([Rutas.datos]) en un solo archivo .zip, y volver a ponerla.
 *
 * Lleva los ajustes, las claves de servicios, la biblioteca de juegos, las portadas elegidas, las partidas guardadas
 * que AIO copió, la biblioteca de Música y lo demás que AIO guarda. No lleva tus videos de inicio ni lo que se vuelve a bajar solo (la caché de
 * imágenes y la de Música) ni los respaldos de antes. Un archivo de respaldo trae las claves: se guarda como una
 * contraseña.
 *
 * Importar no toca nada mientras AIO está abierta (sus archivos están en uso): deja el .zip como «pendiente» y se
 * aplica al empezar la próxima vez, antes de leer cualquier ajuste (ver [Rutas.datos]).
 */
object Respaldo {
    /** Dentro del .zip: dice que es un respaldo de AIO y de cuándo es. */
    const val MARCA = "aio-respaldo.txt"
    const val PENDIENTE = "respaldo-pendiente.zip"
    const val ANTES_DE_IMPORTAR = "antes-de-importar.zip"

    /** Carpetas (relativas a los datos) que no entran: se rehacen solas. */
    private val excluidas = listOf("Juegos/Manifiestos/imagenes", "Juegos/Manifiestos/tienda", "musica/cache", "miniaturas-video", "actualizacion", "Juegos/Videos de inicio")
    private val excluidosPorNombre = setOf(PENDIENTE, ANTES_DE_IMPORTAR, "aio.lock", ConfiguracionPendiente.PENDIENTE, ConfiguracionPendiente.COPIA, ConfiguracionPendiente.RESULTADO)

    private fun entra(relativa: String): Boolean {
        if (relativa in excluidosPorNombre) return false
        return excluidas.none { relativa == it || relativa.startsWith("$it/") }
    }

    /** El nombre que se propone al exportar: «AIO-respaldo-2026-12-15.zip». */
    fun nombreSugerido(ahora: LocalDateTime = LocalDateTime.now()): String =
        "AIO-respaldo-${ahora.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))}.zip"

    /** Guarda [datos] en [destino]. Devuelve cuántos archivos entraron y cuántos bytes ocupa el .zip. */
    fun exportar(datos: File, destino: File, ahora: LocalDateTime = LocalDateTime.now()): ResultadoRespaldo {
        destino.absoluteFile.parentFile?.mkdirs()
        var archivos = 0
        val temporal = File(destino.absoluteFile.parentFile, destino.name + ".parte")
        ZipOutputStream(temporal.outputStream().buffered()).use { zip ->
            zip.putNextEntry(ZipEntry(MARCA))
            zip.write("Respaldo de AIO · ${ahora.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)}\n".toByteArray())
            zip.closeEntry()
            val raiz = datos.absoluteFile.toPath()
            datos.walkTopDown().filter { it.isFile }.forEach { f ->
                val relativa = raiz.relativize(f.absoluteFile.toPath()).joinToString("/")
                // el destino puede estar dentro de los datos: no se mete a sí mismo
                if (!entra(relativa) || f.absoluteFile == temporal.absoluteFile || f.absoluteFile == destino.absoluteFile) return@forEach
                runCatching {
                    zip.putNextEntry(ZipEntry(relativa).apply { time = f.lastModified() })
                    f.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                    archivos++
                }
            }
        }
        if (destino.exists()) destino.delete()
        check(temporal.renameTo(destino)) { "No se pudo guardar el respaldo." }
        return ResultadoRespaldo(archivos, destino.length())
    }

    /** ¿Es un respaldo de AIO? (trae la marca). */
    fun esRespaldo(archivo: File): Boolean = runCatching {
        ZipInputStream(archivo.inputStream().buffered()).use { z ->
            generateSequence { z.nextEntry }.any { it.name == MARCA }
        }
    }.getOrDefault(false)

    /** Deja [archivo] para que se aplique al empezar AIO la próxima vez. Falla si no es un respaldo de AIO. */
    fun programarImportacion(datos: File, archivo: File): Boolean {
        if (!esRespaldo(archivo)) return false
        return runCatching {
            archivo.copyTo(File(datos, PENDIENTE), overwrite = true)
            true
        }.getOrDefault(false)
    }

    /** ¿Hay una importación esperando? */
    fun hayPendiente(datos: File): Boolean = File(datos, PENDIENTE).isFile

    /** Quita la importación pendiente. */
    fun cancelarPendiente(datos: File) { File(datos, PENDIENTE).delete() }

    /**
     * Aplica la importación pendiente (si la hay) sobre [datos]: antes guarda lo que había en «antes-de-importar.zip».
     * Se llama una sola vez al empezar, antes de leer nada. Devuelve cuántos archivos se pusieron (null: no había).
     */
    fun aplicarPendiente(datos: File): Int? {
        val pendiente = File(datos, PENDIENTE)
        if (!pendiente.isFile) return null
        return try {
            if (!esRespaldo(pendiente)) return null
            runCatching { exportar(datos, File(datos, ANTES_DE_IMPORTAR)) }
            extraer(pendiente.inputStream().buffered(), datos)
        } finally {
            pendiente.delete()
        }
    }

    internal fun extraer(entrada: InputStream, datos: File): Int {
        var puestos = 0
        val raiz = datos.canonicalFile
        ZipInputStream(entrada).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                if (e.isDirectory || e.name == MARCA) continue
                val destino = File(raiz, e.name).canonicalFile
                // un .zip no puede escribir fuera de la carpeta de datos («../»)
                if (!destino.path.startsWith(raiz.path + File.separator)) continue
                if (!entra(e.name.replace('\\', '/'))) continue
                destino.parentFile?.mkdirs()
                destino.outputStream().use { z.copyTo(it) }
                puestos++
            }
        }
        return puestos
    }
}

class ResultadoRespaldo(val archivos: Int, val bytes: Long)
