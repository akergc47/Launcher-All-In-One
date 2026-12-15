package com.aio.datos

import com.aio.video.VideosInicio
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RespaldoTest {
    private fun carpeta() = Files.createTempDirectory("aio-respaldo").toFile()

    @Test fun exportaEImportaLosDatos() {
        val datos = carpeta()
        File(datos, "aio.properties").writeText("acento=1")
        File(datos, "Juegos").mkdirs(); File(datos, "Juegos/Ajustes.json").writeText("{\"a\":1}")
        // lo que no entra
        File(datos, "Juegos/Videos de inicio").mkdirs(); File(datos, "Juegos/Videos de inicio/a.mp4").writeText("video")
        File(datos, "musica/cache").mkdirs(); File(datos, "musica/cache/x").writeText("x")
        val zip = File(carpeta(), "r.zip")
        val r = Respaldo.exportar(datos, zip)
        assertEquals(2, r.archivos)
        assertTrue(Respaldo.esRespaldo(zip))
        val otros = carpeta()
        File(otros, "aio.properties").writeText("acento=2")
        assertTrue(Respaldo.programarImportacion(otros, zip))
        assertTrue(Respaldo.hayPendiente(otros))
        assertNotNull(Respaldo.aplicarPendiente(otros))
        assertEquals("acento=1", File(otros, "aio.properties").readText())
        assertEquals("{\"a\":1}", File(otros, "Juegos/Ajustes.json").readText())
        assertFalse(File(otros, "Juegos/Videos de inicio/a.mp4").exists())
        assertFalse(Respaldo.hayPendiente(otros))
        assertTrue(File(otros, Respaldo.ANTES_DE_IMPORTAR).isFile, "antes de poner el respaldo se guarda lo que había")
    }

    @Test fun unZipQueNoEsDeAioNoSeAcepta() {
        val zip = File(carpeta(), "otro.zip")
        ZipOutputStream(zip.outputStream()).use { it.putNextEntry(ZipEntry("a.txt")); it.write(1); it.closeEntry() }
        assertFalse(Respaldo.esRespaldo(zip))
        assertFalse(Respaldo.programarImportacion(carpeta(), zip))
    }

    @Test fun nadaSaleDeLaCarpetaDeDatos() {
        val datos = carpeta()
        val zip = File(carpeta(), "malo.zip")
        ZipOutputStream(zip.outputStream()).use {
            it.putNextEntry(ZipEntry(Respaldo.MARCA)); it.write(1); it.closeEntry()
            it.putNextEntry(ZipEntry("../fuera.txt")); it.write(2); it.closeEntry()
        }
        runCatching { Respaldo.extraer(zip.inputStream(), datos) }
        assertFalse(File(datos.parentFile, "fuera.txt").exists(), "una ruta con «..» no escribe fuera de los datos")
    }

    @Test fun videosDeInicioListaYEligeSoloLosValidos() {
        val c = carpeta()
        File(c, "b.mp4").writeText("x"); File(c, "a.webm").writeText("x"); File(c, "c.txt").writeText("x")
        val lista = VideosInicio.listar(c)
        assertEquals(listOf("a.webm", "b.mp4"), lista.map { it.name })
        assertEquals("b.mp4", VideosInicio.paraEsteArranque(lista, "b.mp4", false)?.name)
        assertEquals("a.webm", VideosInicio.paraEsteArranque(lista, "borrado.mp4", false)?.name, "si el elegido ya no está, el primero")
        assertNull(VideosInicio.paraEsteArranque(emptyList(), null, true))
        assertNotNull(VideosInicio.paraEsteArranque(lista, null, true, Random(1)))
        // copiar sin pisar
        val origen = File(carpeta(), "a.webm").apply { writeText("nuevo") }
        val copia = VideosInicio.agregar(c, origen.toPath())
        assertEquals("a (2).webm", copia?.name)
        assertNull(VideosInicio.agregar(c, File(carpeta(), "x.txt").apply { writeText("x") }.toPath()))
        assertEquals("1:07", VideosInicio.duracionTexto(67_000))
    }
}
