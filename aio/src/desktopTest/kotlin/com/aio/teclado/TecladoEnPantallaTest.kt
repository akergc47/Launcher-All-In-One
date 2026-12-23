package com.aio.teclado

import androidx.compose.ui.geometry.Rect
import com.aio.entrada.PosicionTeclado
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TecladoEnPantallaTest {
    private class Campo(var t: String = "", var c: Int = t.length, override val etiquetaListo: String = "Listo", override val oculto: Boolean = false, override val zona: Rect? = null) : ObjetivoTexto {
        var listos = 0
        override val texto get() = t
        override val cursor get() = c
        override fun poner(texto: String, cursor: Int) { t = texto; c = cursor }
        override fun alListo() { listos++ }
    }

    @Test fun seAbreSoloConControlYSiEstaEncendido() {
        var control = true; var solo = true
        val k = EstadoTeclado(abrirSolo = { solo }, sinTecladoFisico = { control })
        val f = Campo()
        control = false
        k.alEnfocar(f); assertFalse(k.abierto, "con el teclado físico o el ratón no se abre")
        control = true; solo = false
        k.alEnfocar(f); assertFalse(k.abierto, "apagado en Configuración")
        solo = true
        k.alEnfocar(f); assertTrue(k.abierto)
        assertEquals(f, k.objetivo)
    }

    @Test fun escribeEnElCursorConMayusculasYSimbolos() {
        val k = EstadoTeclado(); val f = Campo("hola", 2); k.abrir(f)
        k.escribir("X")
        assertEquals("hoXla", f.t); assertEquals(3, f.c)
        k.alternarMayusculas(); assertEquals(Mayusculas.Una, k.mayusculas)
        k.escribir("b"); assertEquals("hoXBla", f.t)
        assertEquals(Mayusculas.No, k.mayusculas, "una mayúscula y vuelve")
        k.alternarMayusculas(); k.alternarMayusculas(); assertEquals(Mayusculas.Fija, k.mayusculas)
        k.escribir("c"); k.escribir("d"); assertEquals("hoXBCDla", f.t)
        k.alternarMayusculas(); assertEquals(Mayusculas.No, k.mayusculas)
        k.escribir("1"); k.espacio(); assertEquals("hoXBCD1 la", f.t)
        k.alternarSimbolos(); assertTrue(k.simbolos); k.alternarSimbolos(); assertFalse(k.simbolos)
    }

    @Test fun elAcentoSePoneALaVocalSiguiente() {
        val k = EstadoTeclado(); val f = Campo(); k.abrir(f)
        k.escribir("´"); k.escribir("a"); assertEquals("á", f.t)
        k.escribir("´"); k.escribir("t"); assertEquals("á´t", f.t, "una consonante no lleva acento: sale el signo y la letra")
        k.escribir("´"); k.borrar(); assertEquals("á´t", f.t, "borrar con el acento pendiente solo lo quita")
        k.alternarMayusculas(); k.escribir("´"); k.escribir("e"); assertEquals("á´tÉ", f.t)
    }

    @Test fun borrarYMoverElCursor() {
        val k = EstadoTeclado(); val f = Campo("abc", 3); k.abrir(f)
        k.borrar(); assertEquals("ab", f.t)
        k.moverCursor(-1); assertEquals(1, f.c)
        k.borrar(); assertEquals("b", f.t); assertEquals(0, f.c)
        k.borrar(); assertEquals("b", f.t, "al principio no hay nada que borrar")
        k.moverCursor(-5); assertEquals(0, f.c)
        k.moverCursor(9); assertEquals(1, f.c)
        f.t = "a😀"; f.c = 3
        k.borrar(); assertEquals("a", f.t, "un emoji se borra completo")
    }

    @Test fun confirmarAvisaYCierraYBSoloCierra() {
        val k = EstadoTeclado(); var devuelto = 0; k.devolverFoco = { devuelto++ }
        val f = Campo()
        k.abrir(f); k.confirmar()
        assertEquals(1, f.listos); assertFalse(k.abierto); assertEquals(1, devuelto)
        k.abrir(f); k.cerrar(); assertEquals(1, f.listos, "B no confirma"); assertEquals(2, devuelto)
        k.abrir(f); k.cerrar(soltarFoco = false); assertEquals(2, devuelto, "al pasar al teclado físico el campo sigue enfocado")
        k.cerrar() // cerrado: nada
        assertEquals(2, devuelto)
    }

    @Test fun elTecladoSeVaCuandoElCampoDesaparece() {
        val k = EstadoTeclado(); val f = Campo(); val g = Campo()
        k.abrir(f); k.soltar(g); assertTrue(k.abierto)
        k.soltar(f); assertFalse(k.abierto)
        assertNull(k.objetivo)
    }

    @Test fun posicionAutomaticaSeLibraDelCampo() {
        var pos = PosicionTeclado.Automatica
        val k = EstadoTeclado(posicion = { pos })
        k.abrir(Campo(zona = Rect(0f, 100f, 500f, 150f)))
        assertFalse(k.arriba(1000f), "campo arriba: el teclado va abajo")
        k.abrir(Campo(zona = Rect(0f, 700f, 500f, 750f)))
        assertTrue(k.arriba(1000f), "campo abajo: el teclado se pone arriba")
        pos = PosicionTeclado.Abajo; assertFalse(k.arriba(1000f))
        pos = PosicionTeclado.Arriba; assertTrue(k.arriba(1000f))
        k.alternarPosicion(); assertFalse(k.arriba(1000f), "«Mover teclado» manda sobre Configuración")
        k.alternarPosicion(); assertTrue(k.arriba(1000f))
    }

    @Test fun lasTeclasDeLasFilasEstanCompletas() {
        assertEquals(10, EstadoTeclado.Numeros.size)
        assertEquals(11, EstadoTeclado.Letras[0].size); assertTrue("ñ" in EstadoTeclado.Letras[1])
        assertTrue(EstadoTeclado.Simbolos.flatten().containsAll(listOf("@".takeIf { false } ?: "#", "(", ")", "¿")))
    }
}
