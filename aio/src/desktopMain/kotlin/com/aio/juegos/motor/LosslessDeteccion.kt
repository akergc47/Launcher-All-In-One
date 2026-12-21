package com.aio.juegos.motor

import com.aio.juegos.motor.tiendas.SteamLibrary
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/** Lo que dejó la búsqueda de Lossless Scaling: el ejecutable (si está) y todas las rutas que se probaron, en orden. */
internal data class ResultadoLossless(val exe: Path?, val probadas: List<Path>, val origen: String? = null) {
    val encontrado: Boolean get() = exe != null

    /** El aviso cuando no está: dice exactamente dónde se buscó y dónde decirle a AIO que está. */
    fun mensajeNoEncontrado(): String {
        val muestra = probadas.take(MaximoMostradas).joinToString("\n") { "• $it" }
        val mas = (probadas.size - MaximoMostradas).takeIf { it > 0 }?.let { "\n• … y $it más" }.orEmpty()
        return "No encontré LosslessScaling.exe. Busqué en:\n$muestra$mas\n" +
            "Si lo tienes en otro lugar, indica su ruta en Configuración › Juegos › Rendimiento en juego › Ruta de Lossless Scaling."
    }

    /** Para la línea de ayuda en Configuración: lo mismo en una sola línea. */
    fun resumenUnaLinea(): String =
        "No lo encontré. Busqué en: " + probadas.take(MaximoMostradas).joinToString(" · ") +
            ((probadas.size - MaximoMostradas).takeIf { it > 0 }?.let { " · … y $it más" }.orEmpty())

    companion object { const val MaximoMostradas = 8 }
}

/**
 * Encuentra LosslessScaling.exe sin suponer cómo se instaló (ni preguntar si «se compró»: si el ejecutable existe, se abre):
 *  1. la ruta que el usuario puso (un archivo o la carpeta donde está);
 *  2. Steam: todas sus bibliotecas (steamapps/libraryfolders.vdf, no solo la de la carpeta de Steam), con el
 *     `installdir` del appmanifest_993090.acf y la carpeta de siempre («Lossless Scaling»);
 *  3. el registro de Windows («Steam App 993090», con su InstallLocation);
 *  4. la versión suelta: Program Files, Program Files (x86) y %LOCALAPPDATA%\Programs.
 * Todo entra por parámetros para probarlo con carpetas de mentira.
 */
internal class DetectorLossless(
    /** Carpetas que podrían ser la de Steam (con steamapps dentro). */
    private val raicesSteam: () -> List<Path> = { SteamLibrary.candidateRoots() },
    /** Carpetas «Program Files» y parecidas donde puede estar suelto. */
    private val carpetasProgramas: () -> List<Path> = { listOf(WinEnv.programFiles, WinEnv.programFilesX86) },
    private val datosLocales: () -> Path? = { WinEnv.localAppData },
    /** InstallLocation de las claves de desinstalación de Steam y del instalador suelto (vacío fuera de Windows). */
    private val ubicacionesRegistro: () -> List<String> = { ubicacionesDelRegistro() },
) {
    fun buscar(rutaManual: String?): ResultadoLossless {
        val probadas = LinkedHashSet<Path>()
        fun probar(origen: String, exe: Path): ResultadoLossless? {
            val normal = runCatching { exe.normalize() }.getOrDefault(exe)
            probadas.add(normal)
            return if (runCatching { Files.isRegularFile(normal) }.getOrDefault(false)) ResultadoLossless(normal, probadas.toList(), origen) else null
        }

        // 1. la que puso el usuario: un archivo (el que sea) o la carpeta donde está
        rutaManual?.trim()?.trim('"')?.takeIf { it.isNotEmpty() }?.let { texto ->
            val ruta = runCatching { Paths.get(texto) }.getOrNull()
            if (ruta != null) {
                // una carpeta (existente, o una ruta sin «.exe» al final) o un archivo
                val esCarpeta = runCatching { Files.isDirectory(ruta) }.getOrDefault(false) ||
                    (!runCatching { Files.exists(ruta) }.getOrDefault(false) && !texto.endsWith(".exe", ignoreCase = true))
                val candidatos = if (esCarpeta) listOf(ruta.resolve(Exe)) else listOf(ruta)
                candidatos.forEach { c -> probar("la ruta que indicaste", c)?.let { return it } }
            }
        }

        // 2. Steam: cada biblioteca (steamapps), por el manifiesto y por la carpeta de siempre
        raicesSteam().forEach { raiz ->
            val bibliotecas = runCatching { SteamLibrary.libraryFolders(raiz) }.getOrDefault(emptyList())
            val porDefecto = if (bibliotecas.isEmpty()) listOf(raiz.resolve("steamapps")) else bibliotecas
            porDefecto.forEach { steamapps ->
                val instalado = instaladoPorManifiesto(steamapps)
                if (instalado != null) probar("Steam", steamapps.resolve("common").resolve(instalado).resolve(Exe))?.let { return it }
                probar("Steam", steamapps.resolve("common").resolve(CarpetaSteam).resolve(Exe))?.let { return it }
            }
        }

        // 3. el registro (Steam App 993090, el instalador suelto)
        ubicacionesRegistro().forEach { ubicacion ->
            val base = runCatching { Paths.get(ubicacion.trim().trim('"')) }.getOrNull() ?: return@forEach
            probar("el registro de Windows", base.resolve(Exe))?.let { return it }
        }

        // 4. suelto (no instalado por Steam)
        carpetasProgramas().forEach { pf -> probar("Archivos de programa", pf.resolve(CarpetaSteam).resolve(Exe))?.let { return it } }
        datosLocales()?.let { local ->
            probar("Archivos de programa", local.resolve("Programs").resolve(CarpetaSteam).resolve(Exe))?.let { return it }
            probar("Archivos de programa", local.resolve(CarpetaSteam).resolve(Exe))?.let { return it }
        }
        return ResultadoLossless(null, probadas.toList())
    }

    /** La carpeta («installdir») que Steam anotó para Lossless Scaling en esa biblioteca, si la tiene. */
    private fun instaladoPorManifiesto(steamapps: Path): String? {
        val acf = steamapps.resolve("appmanifest_$AppIdSteam.acf")
        if (!runCatching { Files.isRegularFile(acf) }.getOrDefault(false)) return null
        return runCatching { Vdf.parse(Files.readString(acf))["AppState"]?.string("installdir")?.takeIf { it.isNotBlank() } }.getOrNull()
    }

    companion object {
        const val Exe = "LosslessScaling.exe"
        const val CarpetaSteam = "Lossless Scaling"
        const val AppIdSteam = "993090"

        private fun ubicacionesDelRegistro(): List<String> {
            if (!WinEnv.isWindows) return emptyList()
            val bases = listOf(
                "HKLM\\SOFTWARE\\WOW6432Node\\Microsoft\\Windows\\CurrentVersion\\Uninstall",
                "HKLM\\SOFTWARE\\Microsoft\\Windows\\CurrentVersion\\Uninstall",
                "HKCU\\SOFTWARE\\Microsoft\\Windows\\CurrentVersion\\Uninstall",
            )
            return bases.flatMap { base ->
                listOf("Steam App $AppIdSteam", CarpetaSteam).mapNotNull { clave ->
                    WinRegistry.queryValue("$base\\$clave", "InstallLocation")?.takeIf { it.isNotBlank() }
                }
            }
        }
    }
}
