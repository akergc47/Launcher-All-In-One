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
        carpeta.apply { mkdirs() }.also { runCatching { Respaldo.aplicarPendiente(it) }; runCatching { ConfiguracionPendiente.alEmpezar(it, nuvio) } }
    }

    private fun deWindows() = System.getProperty("os.name").orEmpty().lowercase().contains("win")
    private fun variable(n: String) = System.getenv(n)?.takeIf { it.isNotBlank() }?.let(::File)
    private val casa get() = File(System.getProperty("user.home"))

    /** Donde guarda sus ajustes el motor de Cine (Nuvio): la misma cuenta que hace su DesktopStorage (lo comprueba una prueba). */
    val nuvio: File get() = if (deWindows()) File(variable("APPDATA") ?: File(casa, "AppData/Roaming"), "Nuvio") else File(variable("XDG_CONFIG_HOME") ?: File(casa, ".config"), "nuvio")

    /** Y su caché. */
    val nuvioCache: File get() = if (deWindows()) File(variable("LOCALAPPDATA") ?: File(casa, "AppData/Local"), "Nuvio/Cache") else File(variable("XDG_CACHE_HOME") ?: File(casa, ".cache"), "nuvio")

    /** Archivo de ajustes dentro de la carpeta de datos. */
    fun archivo(nombre: String): File = File(datos, nombre)
}
