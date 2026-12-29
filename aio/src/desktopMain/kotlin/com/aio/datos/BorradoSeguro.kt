package com.aio.datos

import java.io.File
import java.io.IOException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes

/**
 * Borrar lo que se descargó sin salirse nunca de sus carpetas. Una ruta guardada puede estar mal, traer «..» o pasar por un acceso directo o una unión
 * de Windows: por eso cada archivo se resuelve a donde está de verdad ([Path.toRealPath]) justo antes de borrarlo, y si no cae dentro de una de
 * [raices] (y fuera de [protegidas]) no se toca.
 */
class BorradoSeguro(raices: List<File>, protegidas: List<File> = emptyList()) {
    private val raices: List<Path> = raices.filter { sirveDeRaiz(it) }.mapNotNull(::real).distinct()
    private val protegidas: List<Path> = protegidas.mapNotNull(::real)

    /** Está dentro de una carpeta de descargas (no es la carpeta misma), no es un acceso directo ni pasa por uno, y no es de lo que AIO guarda. */
    fun permitido(f: File): Boolean {
        val p = runCatching { f.toPath().toAbsolutePath().normalize() }.getOrNull() ?: return false
        if (Files.isSymbolicLink(p)) return false
        val r = real(f) ?: return false
        return raices.any { r != it && r.startsWith(it) } && protegidas.none { r.startsWith(it) || it.startsWith(r) }
    }

    /** Borra [archivos] (solo archivos) y devuelve los bytes que se liberaron. Lo que no está permitido o Windows tiene en uso se queda. */
    fun borrar(archivos: List<File>): Long {
        var n = 0L
        for (f in archivos) {
            if (!f.isFile || !permitido(f)) continue
            val tam = f.length()
            if (LugaresAio.borrarArchivo(f)) n += tam
        }
        return n
    }

    /** Quita las carpetas que quedaron vacías dentro de [carpeta], y ella misma. */
    fun quitarVacias(carpeta: File) {
        if (!permitido(carpeta)) return
        val c = carpetasDe(carpeta)
        c.asReversed().forEach { d -> if (permitido(d) && d.list()?.isEmpty() == true) runCatching { Files.deleteIfExists(d.toPath()) } }
    }

    companion object {
        private fun real(f: File): Path? = runCatching { f.toPath().toRealPath() }.getOrNull()

        /** La raíz de un disco, la carpeta del usuario o lo que la contiene no se aceptan como carpeta de descargas. */
        fun sirveDeRaiz(f: File, casa: File = File(System.getProperty("user.home").orEmpty())): Boolean {
            val r = real(f) ?: return false
            if (r.parent == null || !Files.isDirectory(r)) return false
            return real(casa)?.startsWith(r) != true
        }

        /** ¿[d] es una carpeta de verdad, y no un acceso directo o una unión a otra parte? */
        private fun propia(d: Path): Boolean {
            val a = runCatching { Files.readAttributes(d, BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS) }.getOrNull() ?: return false
            return a.isDirectory && !a.isSymbolicLink && !a.isOther
        }

        private fun recorrer(carpeta: File, alEntrar: (File) -> Unit, alArchivo: (File) -> Unit) {
            val raiz = carpeta.toPath()
            if (!propia(raiz)) return
            runCatching {
                Files.walkFileTree(raiz, object : SimpleFileVisitor<Path>() {
                    override fun preVisitDirectory(d: Path, a: BasicFileAttributes): FileVisitResult { if (!propia(d)) return FileVisitResult.SKIP_SUBTREE; alEntrar(d.toFile()); return FileVisitResult.CONTINUE }
                    override fun visitFile(x: Path, a: BasicFileAttributes): FileVisitResult { if (a.isRegularFile) alArchivo(x.toFile()); return FileVisitResult.CONTINUE }
                    override fun visitFileFailed(x: Path, e: IOException) = FileVisitResult.CONTINUE
                    override fun postVisitDirectory(d: Path, e: IOException?) = FileVisitResult.CONTINUE
                })
            }
        }

        /** Los archivos de adentro, sin entrar a accesos directos ni uniones. */
        fun archivosDe(carpeta: File): List<File> = ArrayList<File>().also { l -> recorrer(carpeta, {}, { l += it }) }

        /** [carpeta] y las de adentro, de afuera hacia adentro. */
        private fun carpetasDe(carpeta: File): List<File> = ArrayList<File>().also { l -> recorrer(carpeta, { l += it }, {}) }
    }
}
