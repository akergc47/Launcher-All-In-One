package com.aio.actualizar

import java.io.File
import java.util.Properties

/**
 * La versión de este AIO: el número de compilación de GitHub (sube de uno en uno) y su commit. Lo escribe Gradle en
 * aio-version.properties (aio/build.gradle.kts); compilado a mano, el número es 0 y no hay con qué comparar.
 */
class VersionAio(val numero: Int, val commit: String, val fecha: String) {
    val deGithub: Boolean get() = numero > 0
    /** «Compilación 214 · 5558db2 · 22 dic 2026». */
    val texto: String get() = if (!deGithub) "Compilada a mano" + commit.take(7).let { if (it.isEmpty()) "" else " · $it" } else listOf("Compilación $numero", commit.take(7), fecha).filter { it.isNotBlank() }.joinToString(" · ")

    companion object {
        val esta: VersionAio by lazy {
            val p = Properties()
            runCatching { VersionAio::class.java.classLoader.getResourceAsStream("aio-version.properties")?.use(p::load) }
            VersionAio(p.getProperty("numero")?.toIntOrNull() ?: 0, p.getProperty("commit").orEmpty(), p.getProperty("fecha").orEmpty())
        }
    }
}

/** Cómo está puesto AIO en esta PC: de eso depende qué se descarga y cómo se cambia. */
sealed interface Instalacion {
    /** El .zip: [carpeta] es la de AIO.exe, con AIOData adentro. */
    class Portable(val carpeta: File, val programa: File) : Instalacion
    /** El instalador (.msi): [programa] queda en el mismo lugar al actualizar. */
    class Instalada(val programa: File) : Instalacion
    /** La carpeta de AIO.exe, con app y runtime. */
    val donde: File? get() = when (this) { is Portable -> carpeta; is Instalada -> programa.absoluteFile.parentFile; NoSePuede -> null }

    /** No es Windows o AIO no se abrió desde su programa. */
    object NoSePuede : Instalacion

    companion object {
        /** La portable se reconoce como en [com.aio.datos.Rutas]: por la carpeta AIOData. */
        fun deEstaPc(programa: String? = com.aio.sistema.InicioConWindows.programa(), esWindows: Boolean = com.aio.juegos.motor.WinEnv.isWindows): Instalacion {
            val exe = programa?.let(::File)?.takeIf { esWindows && it.isFile } ?: return NoSePuede
            val carpeta = exe.absoluteFile.parentFile ?: return NoSePuede
            return if (File(carpeta, "AIOData").isDirectory) Portable(carpeta, exe) else Instalada(exe)
        }
    }
}
