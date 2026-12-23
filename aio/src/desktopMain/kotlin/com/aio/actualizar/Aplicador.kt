package com.aio.actualizar

import java.io.File
import java.io.IOException
import java.util.zip.ZipInputStream

/**
 * Deja listo lo descargado y lanza actualizar.ps1, que espera a que AIO se cierre, cambia los archivos (o corre el instalador) y la
 * abre otra vez. AIO no puede hacerlo sola: Windows no deja cambiar un programa mientras está abierto.
 */
internal object Aplicador {
    /** Lo que se cambia en la portable: sin estos tres, el .zip no es AIO. */
    private val Indispensables = listOf("AIO.exe", "app", "runtime")

    /** Saca [zip] en [nueva] (sin AIOData). Lanza IOException si trae rutas que salen de ahí o no es AIO. */
    fun extraer(zip: File, nueva: File) {
        nueva.deleteRecursively()
        nueva.mkdirs()
        val raiz = nueva.canonicalFile.toPath()
        ZipInputStream(zip.inputStream().buffered()).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                // Compress-Archive de Windows PowerShell separa con \
                val nombre = e.name.replace('\\', '/')
                if (nombre.substringBefore('/').equals("AIOData", ignoreCase = true)) continue
                val f = File(nueva, nombre).canonicalFile
                if (!f.toPath().startsWith(raiz)) throw IOException("El paquete trae una ruta que no debe: $nombre")
                if (e.isDirectory || nombre.endsWith("/")) f.mkdirs()
                else { f.parentFile.mkdirs(); f.outputStream().use { z.copyTo(it) } }
            }
        }
        if (Indispensables.any { !File(nueva, it).exists() }) throw IOException("El paquete no trae AIO completo")
    }

    /**
     * El comando que pone la actualización. [nueva]: la carpeta con lo nuevo (la portable completa o, con [cambios], solo lo que
     * cambió) o el .msi. [huella]: SHA-256 de cambios.json o del .msi; se comprueba otra vez ya con permisos. La instalada está en
     * Archivos de programa: Windows pide permiso una vez.
     */
    fun comando(script: File, i: Instalacion, nueva: File, registro: File, proceso: Long, cambios: Boolean = false, huella: String = "", numero: Int = 0, windows: String = System.getenv("SystemRoot") ?: "C:\\Windows"): List<String> {
        val (completa, programa) = when (i) {
            is Instalacion.Portable -> "portable" to i.programa
            is Instalacion.Instalada -> "instalador" to i.programa
            Instalacion.NoSePuede -> error("No hay qué actualizar")
        }
        val modo = if (cambios) "cambios" else completa
        return listOf(
            "$windows\\System32\\WindowsPowerShell\\v1.0\\powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-WindowStyle", "Hidden",
            "-File", script.absolutePath, "-Proceso", "$proceso", "-Programa", programa.absolutePath, "-Modo", modo, "-Nueva", nueva.absolutePath, "-Registro", registro.absolutePath,
        ) + (if (huella.isEmpty()) emptyList() else listOf("-Huella", huella)) + listOf("-Numero", "$numero") + (if (i is Instalacion.Instalada) listOf("-Elevar") else emptyList())
    }

    fun escribirScript(carpeta: File): File = File(carpeta, "actualizar.ps1").also { f ->
        f.writeBytes(Aplicador::class.java.classLoader.getResourceAsStream("actualizar/actualizar.ps1")!!.use { it.readBytes() })
    }

    /** Lanza [comando] suelto de AIO. No arranca en la carpeta de AIO: si no, Windows no dejaría moverla. */
    fun lanzar(comando: List<String>) {
        ProcessBuilder(comando).directory(File(System.getProperty("java.io.tmpdir")))
            .redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start()
    }
}
