package com.aio.sistema

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ArranqueTest {
    @Test fun soloQuedaElArchivoDeEstaVersion() {
        val raiz = Files.createTempDirectory("aio-arranque").toFile()
        val f = File(raiz, "AIO/arranque-60.jsa")
        ArchivoDeArranque.preparar(ArchivoDeArranque.Uso.NoHay, f)
        assertTrue(f.parentFile.isDirectory, "la carpeta queda lista para que Java lo escriba al cerrar")
        val viejo = File(f.parentFile, "arranque-59.jsa").apply { writeText("x") }
        val otro = File(f.parentFile, "otra-cosa.txt").apply { writeText("x") }
        f.writeText("x")
        ArchivoDeArranque.preparar(ArchivoDeArranque.Uso.Usado, f)
        assertFalse(viejo.exists(), "el de la versión anterior se borra")
        assertTrue(f.exists() && otro.exists())
        // uno que Java no aceptó no se rehace solo: se borra para que lo cree otra vez
        ArchivoDeArranque.preparar(ArchivoDeArranque.Uso.NoUsado, f)
        assertFalse(f.exists())
    }

    @Test fun guardaLosUltimosVeinte() {
        val f = File(Files.createTempDirectory("aio-arranques").toFile(), "arranques.json")
        RegistroDeArranque.marca("Prueba"); RegistroDeArranque.marca("Prueba")
        repeat(23) { RegistroDeArranque.guardar(f, ArchivoDeArranque.Uso.SinSaber) }
        val l = RegistroDeArranque.leer(f)
        assertEquals(20, l.size)
        assertEquals(1, l.first().marcas.count { it.first == "Prueba" }, "cada marca cuenta la primera vez")
        val texto = RegistroDeArranque.comoTexto(l)
        assertEquals(21, texto.lines().size)
        assertTrue("arranque rápido: No se sabe" in texto)
        f.writeText("roto"); assertEquals(emptyList(), RegistroDeArranque.leer(f), "un archivo dañado no estorba")
    }

    @Test fun lasTiendasNoSeBuscanEnCadaArranque() {
        val h = 3_600_000L
        val ahora = 100 * h
        assertTrue(com.aio.juegos.tocaBuscar("", "a", ahora), "nunca se buscó")
        assertFalse(com.aio.juegos.tocaBuscar("${ahora - h}|a", "a", ahora), "hace una hora y nada cambió")
        assertTrue(com.aio.juegos.tocaBuscar("${ahora - h}|a", "b", ahora), "se instaló algo")
        assertTrue(com.aio.juegos.tocaBuscar("${ahora - 13 * h}|a", "a", ahora), "ya pasó medio día")
        assertTrue(com.aio.juegos.tocaBuscar("${ahora + h}|a", "a", ahora), "el reloj de la PC se movió")
    }
}
