package com.aio.cine.nuvio

import com.nuvio.app.core.storage.DesktopStorage
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.Properties

/**
 * Lo de Cine «sin cuenta» (complementos, biblioteca, avance, ajustes) mientras hay una cuenta de Nuvio: se guarda aparte al entrar y
 * vuelve tal cual al salir. Vive junto a los datos de Nuvio, en [carpeta].
 */
internal object CopiaSinCuenta {
    private val raiz: Path get() = DesktopStorage.rootDir
    val carpeta: Path get() = raiz.resolve("aio-sin-cuenta")
    private const val Sesion = "nuvio_auth.properties"

    val existe: Boolean get() = Files.isDirectory(carpeta)

    /** Copia todo antes de entrar. La copia aparece completa o no aparece. */
    fun guardar() {
        val nueva = raiz.resolve("aio-sin-cuenta.nueva")
        borrar(nueva)
        Files.createDirectories(nueva)
        DesktopStorage.accountFiles().forEach { Files.copy(it, nueva.resolve(it.fileName), StandardCopyOption.COPY_ATTRIBUTES) }
        borrar(carpeta)
        Files.move(nueva, carpeta)
    }

    /** Vuelve a poner lo de antes (sin lo de la cuenta) y quita la copia. */
    fun restaurar() {
        val copiados = DesktopStorage.accountFiles(carpeta).sortedBy { it.fileName.toString() == Sesion }
        val nombres = copiados.map { it.fileName.toString() }.toSet()
        DesktopStorage.accountFiles().filter { it.fileName.toString() !in nombres }.forEach(Files::deleteIfExists)
        // el que dice «sin cuenta», al último: si AIO se cierra a la mitad, al abrir se empieza otra vez
        copiados.forEach { Files.copy(it, raiz.resolve(it.fileName), StandardCopyOption.REPLACE_EXISTING) }
        DesktopStorage.reload()
        borrar(carpeta)
    }

    /**
     * Los ajustes con los que se empieza en el perfil [perfil] de la cuenta: los que ya tenías aquí. Si la cuenta trae los suyos para PC,
     * los reemplazan al sincronizar.
     */
    fun sembrarAjustes(perfil: Int) {
        if (!existe) return
        val mio = Regex("\"activeProfileIndex\":(\\d+)").find(leer("nuvio_profiles").values.joinToString())?.groupValues?.get(1) ?: "1"
        for (nombre in ConAjustes) {
            val almacen = DesktopStorage.store(nombre)
            val nuevos = leer(nombre).filterKeys { it.endsWith("_$mio") }.mapKeys { it.key.removeSuffix("_$mio") + "_$perfil" }
            // lo que ese perfil ya tenga aquí no se toca
            if (nuevos.keys.any(almacen::contains)) continue
            nuevos.forEach { (k, v) -> almacen.putString(k, v) }
        }
    }

    private val ConAjustes = listOf(
        "nuvio_player_settings", "nuvio_theme_settings", "nuvio_poster_card_style", "nuvio_card_depth_style", "nuvio_meta_screen_settings", "nuvio_continue_watching_preferences",
    )

    private fun leer(nombre: String): Map<String, String> {
        val f = carpeta.resolve("$nombre.properties")
        if (!Files.exists(f)) return emptyMap()
        val p = Properties().apply { Files.newInputStream(f).use(::load) }
        return p.stringPropertyNames().associateWith(p::getProperty)
    }

    private fun borrar(dir: Path) {
        if (Files.exists(dir)) dir.toFile().deleteRecursively()
    }
}
