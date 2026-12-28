package com.aio.ui

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PresupuestoImagenesTest {
    private fun de1Mb(): ImageBitmap = org.jetbrains.skia.Surface.makeRasterN32Premul(512, 512).use { it.makeImageSnapshot().toComposeImageBitmap() }

    @Test fun seSueltaLaQueHaceMasQueNoSeVeSeaDeQuienSea() {
        PresupuestoImagenes.soltarTodo()
        val portadas = UltimasImagenes(100, Long.MAX_VALUE)
        val fondos = UltimasImagenes(100, Long.MAX_VALUE)
        portadas["a"] = de1Mb(); fondos["x"] = de1Mb(); portadas["b"] = de1Mb(); fondos["y"] = de1Mb()
        portadas["a"] // se vuelve a ver: ahora la más vieja es «x»
        PresupuestoImagenes.recortar(3L shl 20)
        assertNull(fondos["x"]); assertNotNull(portadas["a"]); assertNotNull(portadas["b"]); assertNotNull(fondos["y"])
        PresupuestoImagenes.recortar(0)
        assertEquals(1, portadas.cuantas(), "de cada una queda la última"); assertEquals(1, fondos.cuantas())
        PresupuestoImagenes.soltarTodo()
        assertEquals(0L, portadas.pesoTotal() + fondos.pesoTotal())
        assertTrue(PresupuestoImagenes.tope in (128L shl 20)..(200L shl 20))
    }
}
