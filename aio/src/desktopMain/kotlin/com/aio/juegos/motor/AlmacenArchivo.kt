package com.aio.juegos.motor

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import org.json.JSONObject

/**
 * Ajustes guardados en un archivo JSON (en la carpeta de datos). Cada cambio se escribe enseguida, por un archivo
 * temporal, así un corte de luz nunca deja el archivo a medias.
 */
internal class AlmacenArchivo(private val archivo: Path) : KeyValueStore {
    private val datos: JSONObject = runCatching { JSONObject(Files.readString(archivo)) }.getOrElse { JSONObject() }

    override fun getString(key: String): String? = synchronized(datos) { if (datos.isNull(key)) null else datos.optString(key, null) }

    override fun putString(key: String, value: String?) {
        val texto = synchronized(datos) {
            if (value == null) datos.remove(key) else datos.put(key, value)
            datos.toString(1)
        }
        synchronized(this) {
            runCatching {
                Files.createDirectories(archivo.parent)
                val temp = archivo.resolveSibling(archivo.fileName.toString() + ".tmp")
                Files.writeString(temp, texto)
                runCatching { Files.move(temp, archivo, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE) }
                    .getOrElse { Files.move(temp, archivo, StandardCopyOption.REPLACE_EXISTING) }
            }
        }
    }
}
