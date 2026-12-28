package com.aio.entrada

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Qué iconos llevan las leyendas, con controles simulados. */
class IconosBotonesTest {
    private fun auto(a: Aparato, usado: FamiliaControl?, sin: Boolean = false) = IconosBotones.elegir(EstiloBotones.Automatico, a, sin, usado)

    @Test fun enAutomaticoMandaLoUltimoQueSeUso() {
        for (f in FamiliaControl.entries) {
            assertEquals(IconosBotones(f, false), auto(Aparato.Control, f))
            assertEquals(true, auto(Aparato.Teclado, f).teclas, "se tocó el teclado con el control $f conectado")
        }
        assertEquals(IconosBotones(FamiliaControl.Xbox, true), auto(Aparato.Control, null, sin = true), "sin ningún control, las teclas")
        assertEquals(IconosBotones(FamiliaControl.Xbox, false), auto(Aparato.Control, null), "si no se sabe, Xbox")
    }

    @Test fun losFijosNoCambian() {
        for (a in Aparato.entries) for (sin in listOf(true, false)) for (usado in FamiliaControl.entries + null) {
            assertEquals(IconosBotones(FamiliaControl.PlayStation, false), IconosBotones.elegir(EstiloBotones.PlayStation, a, sin, usado))
            assertEquals(IconosBotones(FamiliaControl.Xbox, false), IconosBotones.elegir(EstiloBotones.Xbox, a, sin, usado))
            assertEquals(true, IconosBotones.elegir(EstiloBotones.Teclado, a, sin, usado).teclas)
        }
    }

    @Test fun elTecladoYElControlSeTurnanEnElDespachador() {
        val d = Despachador()
        d.enviar(EventoEntrada(Boton.A, TipoEvento.Pulsar, Aparato.Teclado))
        assertEquals(true, auto(d.aparato, FamiliaControl.PlayStation).teclas)
        d.enviar(EventoEntrada(Boton.A, TipoEvento.Pulsar, Aparato.Control))
        assertEquals(IconosBotones(FamiliaControl.PlayStation, false), auto(d.aparato, FamiliaControl.PlayStation))
        d.raton()
        assertEquals(true, auto(d.aparato, FamiliaControl.PlayStation).teclas, "un clic del ratón")
    }

    @Test fun laMarcaSaleDelFabricanteODelNombre() {
        assertEquals(FamiliaControl.PlayStation, familiaDe(0x054C))
        assertEquals(FamiliaControl.Nintendo, familiaDe(0x057E))
        assertEquals(FamiliaControl.Xbox, familiaDe(0x045E, "Controller (XBOX 360 For Windows)"))
        assertEquals(FamiliaControl.PlayStation, familiaDe(0x0F0D, "HORI Wired Controller for PS5"))
        assertEquals(FamiliaControl.Nintendo, familiaDe(0x0E6F, "Pro Controller"))
        assertEquals(FamiliaControl.Xbox, familiaDe(0x1234, "Gamepad"), "el que no dice nada")
    }

    @Test fun elXboxQueImitaUnDualShockSaleComoPlayStation() {
        assertEquals(FamiliaControl.Xbox, familiaDeXInput(1, 0))
        assertEquals(FamiliaControl.PlayStation, familiaDeXInput(1, 1))
        assertEquals(FamiliaControl.Xbox, familiaDeXInput(2, 1), "con otro control XInput no se sabe cuál es: Xbox")
        assertEquals(true, esDualShock4(0x054C, 0x09CC)); assertEquals(false, esDualShock4(0x054C, 0x0CE6))
    }

    @Test fun elUltimoControlTocadoGana() {
        val u = UltimoControl()
        val nada = LecturaPad(); val a = LecturaPad(setOf(Boton.A))
        assertNull(u.paso(mapOf("xinput:0" to nada, "dualsense:1" to nada)))
        assertEquals("xinput:0", u.paso(mapOf("xinput:0" to a, "dualsense:1" to nada)))
        assertNull(u.paso(mapOf("xinput:0" to a, "dualsense:1" to nada)), "sigue presionado: no es nuevo")
        assertEquals("dualsense:1", u.paso(mapOf("xinput:0" to a, "dualsense:1" to a)), "gana el que se acaba de tocar")
        assertEquals("xinput:0", u.paso(mapOf("xinput:0" to LecturaPad(setOf(Boton.A), lx = 0.9f), "dualsense:1" to nada)), "una palanca también cuenta")
        assertNull(u.paso(mapOf("xinput:0" to LecturaPad(lx = 0.1f))), "una palanca gastada, no")
    }

    @Test fun elAjusteSeGuarda() {
        val a = AjustesControles().apply { estiloBotones = EstiloBotones.Teclado }
        val p = java.util.Properties(); a.escribir(p)
        assertEquals(EstiloBotones.Teclado, AjustesControles().apply { leer(p) }.estiloBotones)
    }
}
