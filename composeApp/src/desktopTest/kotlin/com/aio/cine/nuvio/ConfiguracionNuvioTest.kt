package com.aio.cine.nuvio

import com.aio.datos.ConfiguracionAio
import com.aio.datos.ModoImportar
import com.aio.datos.ParteConfig
import com.aio.datos.Rutas
import com.nuvio.app.core.storage.DesktopStorage
import com.nuvio.app.features.plugins.StoredPluginsState
import com.nuvio.app.features.plugins.isPluginRepositoryRefreshDue
import com.nuvio.app.features.plugins.restorePluginScraper
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Lo que exporta e importa AIO de Cine es lo que Nuvio lee: las mismas carpetas y el mismo formato. */
class ConfiguracionNuvioTest {
    @Test fun lasMismasCarpetasQueNuvio() {
        assertEquals(DesktopStorage.rootDir.toFile().absoluteFile, Rutas.nuvio.absoluteFile)
        assertEquals(DesktopStorage.cacheDir.toFile().absoluteFile, Rutas.nuvioCache.absoluteFile)
    }

    /** Los almacenes que se exportan existen en Nuvio con ese nombre (si cambia uno, esto avisa). */
    @Test fun losPluginsVuelvenSinCodigoYSeBajanOtraVez() {
        val a = Files.createTempDirectory("aio-a").toFile(); val b = Files.createTempDirectory("aio-b").toFile()
        val estado = """{"pluginsEnabled":true,"repositories":[{"manifestUrl":"https://p.com/manifest.json","name":"P","scraperCount":2,"lastUpdated":${System.currentTimeMillis()}}],"scrapers":[
            {"id":"s1","repositoryUrl":"https://p.com/manifest.json","name":"S1","description":"","version":"1","filename":"s1.js","supportedTypes":["movie"],"enabled":false,"manifestEnabled":true},
            {"id":"s2","repositoryUrl":"https://p.com/manifest.json","name":"S2","description":"","version":"1","filename":"s2.js","supportedTypes":["movie"],"enabled":true,"manifestEnabled":true}]}"""
        File(a, "nuvio_plugins.properties").outputStream().use { s -> Properties().apply { setProperty("plugins_state_1", estado); setProperty("scraper_code_1_x", "codigo()") }.store(s, null) }
        val texto = ConfiguracionAio(a, a).exportar(setOf(ParteConfig.Plugins))
        assertFalse("codigo()" in texto)
        val p = ConfiguracionAio.leer(texto)
        ConfiguracionAio(b, b).aplicar(p, p.partes.keys, ModoImportar.Combinar, File(b, "copia.zip"))
        val leido = Properties().apply { File(b, "nuvio_plugins.properties").inputStream().use { load(it) } }.getProperty("plugins_state_1")
        val s = Json { ignoreUnknownKeys = true }.decodeFromString<StoredPluginsState>(leido)
        assertTrue(isPluginRepositoryRefreshDue(s.repositories.single().lastUpdated, System.currentTimeMillis()), "al abrir se baja otra vez")
        assertEquals(mapOf("s1" to false, "s2" to true), s.scrapers.mapNotNull { x -> x.restorePluginScraper { null }?.scraper }.associate { it.id to it.enabled }, "y siguen encendidos los mismos")
    }
}
