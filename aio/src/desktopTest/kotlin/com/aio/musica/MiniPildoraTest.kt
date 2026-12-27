@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.aio.musica

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Density
import com.aio.capturas.Portadas
import com.aio.datos.MotorMusicaMuestra
import com.aio.entrada.Boton
import com.aio.prueba.enHiloUi
import com.aio.shell.Seccion
import com.aio.ui.ConEstiloBase
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** El mini reproductor en píldora y su etiqueta con avance: qué enseña en reposo, cómo se ensancha y sus capturas (Mini_*.png). */
class MiniPildoraTest {
    private fun probar(cuerpo: PruebaMusica.() -> Unit) = PruebaMusica.probar(EstiloMusica.Tarjetas, seccion = Seccion.Juegos, portadas = Portadas::de, cuerpo = cuerpo)

    private fun PruebaMusica.punto(tipo: PointerEventType, x: Float, y: Float, aparato: PointerType) { e.sendPointerEvent(tipo, Offset(x, y), type = aparato); cuadros(2) }

    @Test fun laEtiquetaAvanzaYEnPausaSeApaga() = probar {
        motor.adelantar(60); captura("Mini_EtiquetaSonando")
        fun morados(): Int { val b = org.jetbrains.skia.Bitmap.makeFromImage(e.render(9_000_000_000L)); return (0 until 1440).count { x -> b.getColor(x, 25).let { c -> (c and 0xFF) > 230 && (c shr 8 and 0xFF) in 90..140 } } }
        val antes = morados()
        assertTrue(antes > 10, "se ve la línea de avance: $antes")
        motor.adelantar(60); cuadros()
        assertTrue(morados() > antes, "avanza con la canción")
        motor.alternarPausa(); captura("Mini_EtiquetaPausa")
        assertEquals(0, morados(), "en pausa baja su opacidad")
        clic(1300f, 12f)
        assertTrue(m.miniAbierto, "un clic la despliega")
    }

    @Test fun enReposoYEnsanchada() = probar {
        mantener(Boton.L3)
        assertFalse(m.miniEnsanchado); assertEquals(620f, m.anchoMini.value)
        captura("Mini_Pildora")
        boton(Boton.Derecha)
        assertTrue(m.miniEnsanchado, "el primer paso de la cruceta la ensancha"); assertEquals("mini:adelantar", foco, "y ya cae en +10 s")
        captura("Mini_PildoraEnfocada")
        val orden = listOf("mini:adelantar", "mini:siguiente", "mini:bajar", "mini:silencio", "mini:subir", "mini:cola", "mini:gusta", "mini:abrir", "mini:cerrar")
        for (k in orden) { assertEquals(k, foco); boton(Boton.Derecha) }
        val c = motor.ahora.actual!!.id; val g = motor.esMeGusta(c)
        elegir("mini:gusta"); assertNotEquals(g, motor.esMeGusta(c)); captura("Mini_PildoraMeGusta")
        boton(Boton.X); assertEquals(g, motor.esMeGusta(c), "X hace lo mismo")
        elegir("mini:cola"); captura("Mini_PildoraCola"); boton(Boton.B)
        elegir("mini:silencio"); captura("Mini_PildoraSilencio")
        boton(Boton.B); mantener(Boton.L3)
        assertFalse(m.miniEnsanchado, "al abrirla otra vez, en reposo"); assertEquals("mini:pausa", foco)
        elegir("mini:abrir"); assertFalse(m.miniAbierto); assertEquals(Seccion.Musica, aio.seccion); assertTrue(m.reproduciendo)
    }

    @Test fun laEquisQuitaTambienLaEtiqueta() = probar {
        mantener(Boton.L3); elegir("mini:cerrar")
        assertFalse(m.miniAbierto); assertTrue(m.miniQuitado)
        mantener(Boton.L3); assertFalse(m.miniQuitado)
    }

    @Test fun unMouseQuietoNoLaEnsanchaYElQueSeMueveSi() = probar {
        punto(PointerEventType.Move, 1000f, 60f, PointerType.Mouse)
        mantener(Boton.L3); cuadros(10)
        assertFalse(m.miniEnsanchado, "el mouse quieto debajo no cuenta")
        punto(PointerEventType.Move, 1010f, 60f, PointerType.Mouse); punto(PointerEventType.Move, 1012f, 60f, PointerType.Mouse)
        assertTrue(m.miniEnsanchado); assertEquals("mini:pausa", foco, "sin mover el enfoque del control")
    }

    @Test fun conElDedoSeEnsanchaAlSoltarYSusBotonesSirven() = probar {
        mantener(Boton.L3)
        val x = 830f; val y = 58f // la portada
        punto(PointerEventType.Press, x, y, PointerType.Touch)
        assertFalse(m.miniEnsanchado, "todavía no: los botones se correrían bajo el dedo")
        punto(PointerEventType.Release, x, y, PointerType.Touch); cuadros(10)
        assertTrue(m.miniEnsanchado); assertTrue(m.miniAbierto); assertTrue(motor.ahora.sonando)
        fun toque(cx: Float) { punto(PointerEventType.Press, cx, y, PointerType.Touch); punto(PointerEventType.Release, cx, y, PointerType.Touch) }
        // la fila ensanchada empieza en 546: portada, texto (hasta 782), ⏮, −10, pausa, +10, ⏭
        val antes = motor.ahora.posicionMs
        toque(546f + 10 + 56 + 170 + 36 * 2 + 54 + 18); assertEquals(antes + 10_000, motor.ahora.posicionMs, "+10 s")
        toque(546f + 10 + 56 + 170 + 36 + 18); assertEquals(antes, motor.ahora.posicionMs, "−10 s")
        toque(1416f - 12 - 18); assertFalse(m.miniAbierto, "✕")
    }

    @Test fun conCineEnPausaLoDiceDebajo() = enHiloUi {
        val motor = MotorMusicaMuestra(Portadas::de); val m = EstadoMusica().apply { abrirMini(true) }
        val e = ImageComposeScene(1440, 300, Density(1f)) { ConEstiloBase { MiniDesplegable(motor, m, cinePausado = true) {} } }
        try {
            repeat(20) { e.render(it * 40_000_000L).close() }
            val dir = File(System.getProperty("aio.capturas") ?: "build/aio-capturas").apply { mkdirs() }
            File(dir, "Mini_PildoraCineEnPausa.png").writeBytes(e.render(900_000_000L).encodeToData(EncodedImageFormat.PNG)!!.bytes)
        } finally { e.close() }
    }
}
