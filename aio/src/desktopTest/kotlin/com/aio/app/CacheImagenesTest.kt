package com.aio.app

import java.nio.file.Files
import java.nio.file.attribute.FileTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CacheImagenesTest {
    @Test fun recortaLasBajadasMasViejasYNuncaLasElegidas() {
        val m = MotoresJuegos.crear(persistir = false)
        val dir = m.carpetaImagenes.also { Files.createDirectories(it) }
        val elegida = m.biblioteca.carpetas.artwork.resolve("juego/portada.png")
        Files.createDirectories(elegida.parent)
        Files.write(elegida, ByteArray(300))
        val ahora = System.currentTimeMillis()
        val bajadas = (0 until 5).map { i ->
            dir.resolve("img$i.jpg").also { Files.write(it, ByteArray(100)); Files.setLastModifiedTime(it, FileTime.fromMillis(ahora - (5 - i) * 60_000L)) }
        }
        assertEquals(800L, m.tamanoImagenes())
        // límite 600: se van las 2 más viejas
        assertEquals(200L, m.recortarImagenes(600L))
        assertEquals(listOf(false, false, true, true, true), bajadas.map { Files.exists(it) })
        // liberar todo: se van las bajadas, la elegida se queda
        assertEquals(300L, m.recortarImagenes(0L))
        assertTrue(Files.exists(elegida))
        assertEquals(300L, m.tamanoImagenes())
    }
}
