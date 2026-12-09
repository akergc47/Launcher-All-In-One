package com.aio.app

import com.aio.datos.Rutas
import com.aio.juegos.EjecutableJuego
import com.aio.juegos.MotorDescargas
import com.aio.juegos.MotorDescubrir
import com.aio.juegos.MotorJuegos
import java.nio.file.Files
import java.nio.file.Path

/**
 * Los motores de Juegos, todos sobre la misma carpeta de datos (Juegos): la biblioteca, el catálogo de Descubrir
 * y la cola de descargas. [enLinea]: false en las pruebas (carpeta temporal, sin buscar en tiendas ni en internet).
 */
internal class MotoresJuegos(raiz: Path, val enLinea: Boolean) {
    val biblioteca = MotorJuegos(raiz)
    val descubrir = MotorDescubrir(raiz)
    val descargas = MotorDescargas(raiz, descubrir.almacen)
    /** Ajustes de Juegos (en el mismo Ajustes.json de la carpeta de datos). */
    val ajustes = com.aio.juegos.motor.GamesSettings(descubrir.almacen)

    init {
        biblioteca.atajoLossless = { ajustes.losslessHotkey }
        // una descarga sin instalador (portable o preinstalada) se agrega sola a la biblioteca con su .exe
        descargas.alTerminar = { j ->
            if (j.installer == null && descargas.ajustes.addToLibrary) {
                val exe = EjecutableJuego.buscar(java.nio.file.Paths.get(j.folder))
                if (exe != null) {
                    val g = biblioteca.agregar(descargas.nombreJuego(j.title), exe, esJuego = true)
                    // lo que ocupa la carpeta (para «Espacio usado» en Estadísticas)
                    tamanoCarpeta(java.nio.file.Paths.get(j.folder))?.let { t -> biblioteca.juego(g.id)?.let { biblioteca.actualizar(it.copy(sizeBytes = t)) } }
                    descargas.anotar(j.id, "Listo · instalado en ${carpetaCorta(j.folder)}")
                }
            } else if (j.installer != null) {
                descargas.anotar(j.id, "Listo · abre el instalador para terminar")
            }
        }
    }

    fun iniciar() {
        biblioteca.iniciar(buscarAlEmpezar = enLinea)
        descubrir.iniciar(enLinea)
        descargas.iniciar()
    }

    fun detener() {
        descargas.detener()
        descubrir.detener()
        biblioteca.detener()
    }

    companion object {
        fun crear(persistir: Boolean): MotoresJuegos =
            if (persistir) MotoresJuegos(Rutas.datos.toPath().resolve("Juegos"), enLinea = true)
            else MotoresJuegos(Files.createTempDirectory("aio-prueba-juegos"), enLinea = false)
    }
}

/** Lo que ocupan las portadas guardadas y las imágenes bajadas (bytes). */
internal fun MotoresJuegos.tamanoImagenes(): Long =
    listOf(biblioteca.carpetas.artwork, biblioteca.carpetas.manifests.resolve("imagenes")).sumOf { if (Files.isDirectory(it)) tamanoCarpeta(it) ?: 0L else 0L }

/** Bytes de todos los archivos de [carpeta] (null si no se puede leer). */
internal fun tamanoCarpeta(carpeta: Path): Long? = runCatching {
    Files.walk(carpeta).use { s -> s.filter { Files.isRegularFile(it) }.mapToLong { runCatching { Files.size(it) }.getOrDefault(0L) }.sum() }
}.getOrNull()

/** «Juegos\Hades II»: las dos últimas partes de la carpeta. */
internal fun carpetaCorta(carpeta: String): String {
    val p = java.nio.file.Paths.get(carpeta)
    val n = p.nameCount
    return if (n >= 2) "${p.getName(n - 2)}\\${p.getName(n - 1)}" else carpeta
}
