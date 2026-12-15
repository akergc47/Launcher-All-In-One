package com.aio.datos

import java.io.File

/**
 * Dónde guarda AIO sus datos. En la versión portable (si junto al programa hay una carpeta «AIOData») todo va ahí;
 * si no, en %APPDATA%\AIO (o ~/.aio fuera de Windows).
 */
object Rutas {
    val datos: File by lazy {
        val programa = runCatching {
            File(Rutas::class.java.protectionDomain.codeSource.location.toURI()).parentFile
        }.getOrNull()
        val portable = generateSequence(programa) { it.parentFile }.take(4).map { File(it, "AIOData") }.firstOrNull { it.isDirectory }
        val carpeta = portable
            ?: System.getenv("APPDATA")?.let { File(it, "AIO") }
            ?: File(System.getProperty("user.home"), ".aio")
        // un respaldo que se pidió importar se pone ahora, antes de que nadie lea ajustes (los archivos aún no están en uso)
        carpeta.apply { mkdirs() }.also { runCatching { Respaldo.aplicarPendiente(it) } }
    }

    /** Archivo de ajustes dentro de la carpeta de datos. */
    fun archivo(nombre: String): File = File(datos, nombre)
}
