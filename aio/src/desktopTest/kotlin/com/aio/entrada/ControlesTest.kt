package com.aio.entrada

import com.aio.ui.GlifosBotones
import java.util.zip.CRC32
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Los mapas de bytes de DualSense y Joy-Con contra reportes de ejemplo armados a mano con la documentación (hid-playstation
 * de Linux y las notas de dekuNukem). NO están probados con los aparatos: confirman que el código entiende lo que
 * documentan esas fuentes, no que el aparato mande eso.
 */
class ControlesTest {
    /** Un reporte USB de DualSense (0x01, 64 bytes) con las palancas al centro y los botones dados. */
    private fun usb(b0: Int = 0x08, b1: Int = 0, b2: Int = 0, l2: Int = 0, r2: Int = 0, estado: Int = 0x00): ByteArray {
        val r = ByteArray(64)
        r[0] = 0x01
        for (i in 1..4) r[i] = 128.toByte()
        r[5] = l2.toByte(); r[6] = r2.toByte()
        r[8] = b0.toByte(); r[9] = b1.toByte(); r[10] = b2.toByte()
        r[53] = estado.toByte()
        return r
    }

    private fun bt(b0: Int = 0x08, b1: Int = 0, b2: Int = 0): ByteArray {
        val r = ByteArray(78)
        r[0] = 0x31; r[1] = 0x10
        for (i in 2..5) r[i] = 128.toByte()
        r[9] = b0.toByte(); r[10] = b1.toByte(); r[11] = b2.toByte()
        r[54] = 0x1A.toByte()
        return r
    }

    @Test fun dualSenseUsbBotonesDeLaCara() {
        val e = DualSense.parsear(usb(b0 = 0x08 or 0x20 or 0x40 or 0x10 or 0x80))!!
        assertEquals(setOf(Boton.A, Boton.B, Boton.X, Boton.Y), e.pad.botones, "✕ ○ □ △ son A B X Y por su posición")
        assertTrue(DualSense.parsear(usb())!!.pad.botones.isEmpty(), "sin nada presionado y con la cruceta en 8")
    }

    @Test fun dualSenseCrucetaHombrosGatillosYMenus() {
        assertEquals(setOf(Boton.Arriba), DualSense.parsear(usb(b0 = 0x00))!!.pad.botones)
        assertEquals(setOf(Boton.Abajo, Boton.Derecha), DualSense.parsear(usb(b0 = 0x03))!!.pad.botones)
        assertEquals(setOf(Boton.Izquierda), DualSense.parsear(usb(b0 = 0x06))!!.pad.botones)
        val m = DualSense.parsear(usb(b1 = 0x01 or 0x02 or 0x10 or 0x20, b2 = 0x01))!!.pad.botones
        assertEquals(setOf(Boton.LB, Boton.RB, Boton.Vista, Boton.Menu, Boton.Guia), m, "L1 R1 Crear Opciones PS")
        assertEquals(setOf(Boton.LT), DualSense.parsear(usb(l2 = 200))!!.pad.botones, "el gatillo cuenta pasada la mitad")
        assertTrue(DualSense.parsear(usb(r2 = 100))!!.pad.botones.isEmpty())
        assertEquals(setOf(Boton.RT), DualSense.parsear(usb(b1 = 0x08))!!.pad.botones, "R2 como botón")
    }

    @Test fun dualSensePalancas() {
        val r = usb()
        r[1] = 255.toByte(); r[2] = 0 // X izquierda a la derecha, Y arriba (en el reporte, 0 es arriba)
        val p = DualSense.parsear(r)!!.pad
        assertTrue(p.lx > 0.99f && p.ly > 0.99f, "derecha y arriba: ${p.lx} ${p.ly}")
        assertTrue(kotlin.math.abs(DualSense.parsear(usb())!!.pad.lx) < 0.01f, "al centro vale cero")
    }

    @Test fun dualSenseBluetoothCompletoYSimple() {
        val e = DualSense.parsear(bt(b0 = 0x08 or 0x20, b2 = 0x01))!!
        assertEquals(setOf(Boton.A, Boton.Guia), e.pad.botones)
        assertTrue(DualSense.parsear(ByteArray(78) { 0 }) == null, "un reporte de otra clase no se entiende")
        // reporte simple de 10 bytes: X, Y, X der, Y der, botones 0, 1, 2, L2, R2
        val s = byteArrayOf(0x01, 128.toByte(), 128.toByte(), 128.toByte(), 128.toByte(), 0x48, 0x20, 0, 0, 0xFF.toByte())
        assertEquals(setOf(Boton.B, Boton.Menu, Boton.RT), DualSense.parsear(s)!!.pad.botones, "○ (0x40), Opciones y R2 a fondo; cruceta en 8")
        assertNull(DualSense.parsear(s, 10)!!.bateria, "el simple no trae batería")
    }

    @Test fun dualSenseBateria() {
        assertEquals(DualSense.Bateria(75, cargando = false, llena = false), DualSense.parsear(usb(estado = 0x07))!!.bateria)
        assertEquals(DualSense.Bateria(55, cargando = true, llena = false), DualSense.parsear(usb(estado = 0x15))!!.bateria)
        assertEquals(DualSense.Bateria(100, cargando = false, llena = true), DualSense.parsear(usb(estado = 0x2A))!!.bateria)
        assertEquals(100, DualSense.bateria(0x0A)!!.porcentaje, "10 de 10 no pasa de 100")
        assertNull(DualSense.bateria(0xF0), "estado desconocido: no se inventa un número")
        assertEquals(DualSense.Bateria(65, cargando = true, llena = false).texto, DualSense.bateria(0x16)!!.texto)
        assertTrue(DualSense.bateria(0x16)!!.texto.contains("65"))
    }

    @Test fun dualSenseSalidaDeVibracion() {
        val u = DualSense.salidaVibracion(bluetooth = false, fuerte = 200, debil = 50)
        assertEquals(64, u.size)
        assertEquals(0x02, u[0].toInt())
        assertEquals(0x03, u[1].toInt(), "valid_flag0: vibración")
        assertEquals(50, u[3].toInt() and 0xFF, "motor derecho (débil)")
        assertEquals(200, u[4].toInt() and 0xFF, "motor izquierdo (fuerte)")
        assertEquals(0x04, u[39].toInt(), "valid_flag2")
        val b = DualSense.salidaVibracion(bluetooth = true, fuerte = 10, debil = 20, secuencia = 3)
        assertEquals(78, b.size)
        assertEquals(0x31, b[0].toInt()); assertEquals(0x30, b[1].toInt() and 0xFF, "la secuencia va en el nibble alto"); assertEquals(0x10, b[2].toInt())
        assertEquals(20, b[5].toInt()); assertEquals(10, b[6].toInt())
        // el CRC32 de los 74 bytes con el prefijo 0xA2, en little-endian
        val crc = CRC32().apply { update(0xA2); update(b, 0, 74) }.value
        val guardado = (0..3).fold(0L) { a, i -> a or ((b[74 + i].toLong() and 0xFF) shl (8 * i)) }
        assertEquals(crc, guardado)
        // apagar los motores deja ceros (y vuelve a llevar CRC)
        assertEquals(0, DualSense.salidaVibracion(false, 0, 0)[3].toInt())
    }

    /** Un reporte estándar 0x30 de Nintendo con los botones de la derecha, compartidos y de la izquierda. */
    private fun sw(der: Int = 0, comp: Int = 0, izq: Int = 0, bat: Int = 0x80): ByteArray {
        val r = ByteArray(49)
        r[0] = 0x30; r[2] = bat.toByte(); r[3] = der.toByte(); r[4] = comp.toByte(); r[5] = izq.toByte()
        return r
    }

    @Test fun nintendoBotonesPorPosicion() {
        val e = ControlNintendo.parsear(sw(der = 0x04 or 0x08 or 0x01 or 0x02, comp = 0x03 or 0x10, izq = 0xC0))!!
        assertEquals(
            setOf(Boton.A, Boton.B, Boton.X, Boton.Y, Boton.Vista, Boton.Menu, Boton.Guia, Boton.LB, Boton.LT),
            e.pad.botones,
            "la B de Nintendo (abajo) es A; la A (derecha) es B; la Y (izquierda) es X; la X (arriba) es Y",
        )
        assertEquals(setOf(Boton.RB, Boton.RT), ControlNintendo.parsear(sw(der = 0xC0))!!.pad.botones)
        assertEquals(setOf(Boton.Arriba, Boton.Izquierda), ControlNintendo.parsear(sw(izq = 0x02 or 0x08))!!.pad.botones, "la cruceta de la izquierda")
        assertNull(ControlNintendo.parsear(ByteArray(49) { 0x21 }), "las respuestas a órdenes no son botones")
        assertNull(ControlNintendo.parsear(byteArrayOf(0x3F, 0, 0)), "muy corto")
    }

    @Test fun nintendoPalancasYBateria() {
        val r = sw()
        // palanca izquierda al máximo en X (4095) y en el centro en Y (2048): bytes 6-8
        r[6] = 0xFF.toByte(); r[7] = (0x0F or (0x00 shl 4)).toByte(); r[8] = 0x80.toByte()
        val p = ControlNintendo.parsear(r)!!.pad
        assertTrue(p.lx > 0.99f, "x ${p.lx}")
        assertTrue(kotlin.math.abs(p.ly) < 0.01f, "y ${p.ly}")
        assertEquals(0f, p.rx, "la palanca del otro lado llega en ceros y no es «todo a la izquierda»")
        assertEquals("llena", ControlNintendo.bateria(0x80))
        assertEquals("baja (cargando)", ControlNintendo.bateria(0x50))
        assertEquals("media", ControlNintendo.parsear(sw(bat = 0x60))!!.bateria)
        val orden = ControlNintendo.pedirReporteCompleto(2)
        assertEquals(listOf(0x01, 0x02, 0x00, 0x01, 0x40, 0x40), orden.take(6).map { it.toInt() }, "salida 0x01, contador y vibración neutra")
        assertEquals(0x03, orden[10].toInt()); assertEquals(0x30, orden[11].toInt(), "orden 0x03: reporte estándar")
    }

    // ───────────── el mezclador (lo que llega al Despachador)

    private fun pad(vararg b: Boton, lx: Float = 0f, ly: Float = 0f) = LecturaPad(b.toSet(), lx, ly)

    @Test fun dosAparatosQueDicenLoMismoNoDuplican() {
        val m = MezcladorControles()
        val a = m.paso(listOf(pad(Boton.A), pad(Boton.A)), 0)
        assertEquals(listOf(EventoEntrada(Boton.A, TipoEvento.Pulsar, Aparato.Control)), a)
        assertTrue(m.paso(listOf(pad(Boton.A), pad(Boton.A)), 16).isEmpty(), "mantenido: nada nuevo")
        assertEquals(listOf(EventoEntrada(Boton.A, TipoEvento.Soltar, Aparato.Control)), m.paso(listOf(pad(), pad()), 32))
    }

    @Test fun lasDireccionesSeRepitenALos400YCada120() {
        val m = MezcladorControles()
        m.paso(listOf(pad(Boton.Abajo)), 0)
        assertTrue(m.paso(listOf(pad(Boton.Abajo)), 300).isEmpty())
        assertEquals(TipoEvento.Repetir, m.paso(listOf(pad(Boton.Abajo)), 410).single().tipo)
        assertTrue(m.paso(listOf(pad(Boton.Abajo)), 500).isEmpty())
        assertEquals(TipoEvento.Repetir, m.paso(listOf(pad(Boton.Abajo)), 535).single().tipo)
        // un botón no se repite
        m.paso(listOf(pad(Boton.A)), 600)
        assertTrue(m.paso(listOf(pad(Boton.A)), 1200).none { it.boton == Boton.A })
    }

    @Test fun laPalancaIzquierdaEsCrucetaConMargen() {
        val m = MezcladorControles()
        assertTrue(m.paso(listOf(pad(lx = 0.4f)), 0).isEmpty(), "menos de la mitad: nada")
        assertEquals(Boton.Derecha, m.paso(listOf(pad(lx = 0.6f)), 16).single().boton)
        assertTrue(m.paso(listOf(pad(lx = 0.4f)), 32).isEmpty(), "ya entró: sigue hasta que baje de dos tercios")
        assertEquals(TipoEvento.Soltar, m.paso(listOf(pad(lx = 0.1f)), 48).single().tipo)
        assertEquals(Boton.Arriba, m.paso(listOf(pad(ly = 0.9f)), 64).single().boton, "Y arriba es Arriba")
    }

    @Test fun laZonaMuertaDeLaCrucetaSeAjusta() {
        val chica = MezcladorControles { ZonaMuertaNav.Pequena.entra }
        assertEquals(Boton.Izquierda, chica.paso(listOf(pad(lx = -0.35f)), 0).single().boton, "con zona pequeña basta con poco")
        val grande = MezcladorControles { ZonaMuertaNav.Grande.entra }
        assertTrue(grande.paso(listOf(pad(lx = -0.6f)), 0).isEmpty(), "con zona grande, 0.6 no alcanza")
        assertEquals(Boton.Izquierda, grande.paso(listOf(pad(lx = -0.8f)), 16).single().boton)
    }

    @Test fun vistaMasMenuEsElMenuRapido() {
        val m = MezcladorControles()
        val e = m.paso(listOf(pad(Boton.Vista, Boton.Menu)), 0)
        assertEquals(listOf(Boton.MenuRapido), e.map { it.boton })
        // lo mismo con Crear + Opciones de un DualSense (son Vista y Menú)
        val ds = DualSense.parsear(usb(b1 = 0x30))!!.pad
        assertEquals(listOf(Boton.MenuRapido), MezcladorControles().paso(listOf(ds), 0).map { it.boton })
    }

    @Test fun laPalancaDerechaNoMueveElEnfoque() {
        val m = MezcladorControles()
        assertTrue(m.paso(listOf(LecturaPad(rx = 1f, ry = 1f)), 0).isEmpty())
        assertEquals(1f, m.derechaX)
    }

    // ───────────── botones cambiados y despachador

    @Test fun cambiarDeLugarSoloEntreABXY() {
        val r = AjustesControles.asignar(emptyMap(), Boton.A, Boton.B)
        assertEquals(mapOf(Boton.A to Boton.B, Boton.B to Boton.A), r, "intercambia: la A pasa a la B y la B a la A")
        // el botón físico B hace «elegir» (A) y el físico A hace «atrás» (B)
        val r2 = AjustesControles.asignar(r, Boton.X, Boton.A)
        assertEquals(Boton.X, r2[Boton.A], "el físico A ahora hace X")
        assertEquals(Boton.B, r2[Boton.X], "el físico X hace lo que hacía el A (B)")
        assertEquals(Boton.A, r2[Boton.B])
        assertEquals(r, AjustesControles.asignar(r, Boton.A, Boton.B), "ya estaba ahí: no cambia nada")
        assertEquals(emptyMap(), AjustesControles.asignar(r, Boton.A, Boton.A), "volver al de siempre")
        assertEquals(emptyMap(), AjustesControles.asignar(emptyMap(), Boton.LB, Boton.A), "LB no se cambia")
    }

    @Test fun elRemapeoSeGuardaYSeLee() {
        val a = AjustesControles()
        a.remapeo = mapOf(Boton.A to Boton.B, Boton.B to Boton.A)
        a.estiloBotones = EstiloBotones.PlayStation
        a.vibracion = NivelVibracion.Fuerte
        a.zonaMuertaNav = ZonaMuertaNav.Grande
        a.controlElegido = "dualsense:1"
        a.tecladoAbrirSolo = false
        a.tecladoPosicion = PosicionTeclado.Arriba
        a.punteroActivo = false
        a.punteroVelocidad = VelocidadPuntero.Rapida
        a.punteroZona = ZonaMuertaPuntero.Grande
        a.punteroDesplazamiento = VelocidadDesplazamiento.Rapido
        val p = java.util.Properties()
        a.escribir(p)
        val b = AjustesControles()
        b.leer(p)
        assertEquals(a.remapeo, b.remapeo); assertEquals(EstiloBotones.PlayStation, b.estiloBotones)
        assertEquals(NivelVibracion.Fuerte, b.vibracion); assertEquals(ZonaMuertaNav.Grande, b.zonaMuertaNav)
        assertEquals("dualsense:1", b.controlElegido); assertFalse(b.tecladoAbrirSolo); assertEquals(PosicionTeclado.Arriba, b.tecladoPosicion)
        assertFalse(b.punteroActivo); assertEquals(VelocidadPuntero.Rapida, b.punteroVelocidad)
        assertEquals(ZonaMuertaPuntero.Grande, b.punteroZona); assertEquals(VelocidadDesplazamiento.Rapido, b.punteroDesplazamiento)
        // lo que no se entiende vuelve a lo de siempre
        assertEquals(emptyMap(), AjustesControles.leerRemapeo("A=A,Z=B,LB=A,A"))
        val vacio = AjustesControles().apply { leer(java.util.Properties()) }
        assertTrue(vacio.tecladoAbrirSolo && vacio.punteroActivo); assertEquals(EstiloBotones.Automatico, vacio.estiloBotones)
    }

    @Test fun elDespachadorCambiaLosBotonesDelControlPeroNoLosDelTeclado() {
        val d = Despachador()
        d.remapeo = { mapOf(Boton.A to Boton.B, Boton.B to Boton.A) }
        val vistos = mutableListOf<Boton>()
        d.agregar { vistos += it.boton; true }
        d.enviar(EventoEntrada(Boton.A, TipoEvento.Pulsar, Aparato.Control))
        d.enviar(EventoEntrada(Boton.A, TipoEvento.Pulsar, Aparato.Teclado))
        d.enviar(EventoEntrada(Boton.Arriba, TipoEvento.Pulsar, Aparato.Control))
        assertEquals(listOf(Boton.B, Boton.A, Boton.Arriba), vistos)
    }

    @Test fun laCapturaSeComeElBotonFisicoSinCambiarlo() {
        val d = Despachador()
        d.remapeo = { mapOf(Boton.A to Boton.B, Boton.B to Boton.A) }
        var usados = 0
        d.agregar { usados++; true }
        val capturados = mutableListOf<Boton>()
        d.captura = { capturados += it }
        assertTrue(d.enviar(EventoEntrada(Boton.A, TipoEvento.Pulsar, Aparato.Control)))
        d.enviar(EventoEntrada(Boton.A, TipoEvento.Soltar, Aparato.Control))
        d.enviar(EventoEntrada(Boton.Arriba, TipoEvento.Pulsar, Aparato.Control))
        assertEquals(listOf(Boton.A), capturados, "se entrega el botón físico, sin cambiar, y solo al pulsar un A, B, X o Y")
        assertEquals(0, usados, "ninguna pantalla se entera mientras espera")
        d.captura = null
        d.enviar(EventoEntrada(Boton.A, TipoEvento.Pulsar, Aparato.Control))
        assertEquals(1, usados)
    }

    @Test fun elTecladoFisicoYElRatonCambianElAparato() {
        val d = Despachador()
        assertEquals(Aparato.Control, d.aparato)
        d.usoTecladoORaton()
        assertEquals(Aparato.Teclado, d.aparato)
        d.enviar(EventoEntrada(Boton.A, TipoEvento.Pulsar, Aparato.Control))
        assertEquals(Aparato.Control, d.aparato)
        d.ratonPropioHasta = System.currentTimeMillis() + 5000
        d.raton()
        assertEquals(Aparato.Control, d.aparato, "un clic del puntero de la palanca no es del ratón")
        d.ratonPropioHasta = 0
        d.raton()
        assertEquals(Aparato.Teclado, d.aparato)
    }

    // ───────────── íconos de botones

    @Test fun losIconosCambianSegunElControl() {
        assertEquals("A", GlifosBotones.etiqueta("A", FamiliaControl.Xbox))
        assertEquals("Vista + Menú", GlifosBotones.etiqueta("Vista + Menú", FamiliaControl.Xbox))
        assertEquals("✕", GlifosBotones.etiqueta("A", FamiliaControl.PlayStation))
        assertEquals("△", GlifosBotones.etiqueta("Y", FamiliaControl.PlayStation))
        assertEquals("L1 · R1", GlifosBotones.etiqueta("LB · RB", FamiliaControl.PlayStation))
        assertEquals("Crear + Opciones", GlifosBotones.etiqueta("Vista + Menú", FamiliaControl.PlayStation))
        assertEquals("PS", GlifosBotones.etiqueta("Guía", FamiliaControl.PlayStation))
        assertEquals("Mantener ✕", GlifosBotones.etiqueta("Mantener A", FamiliaControl.PlayStation))
        assertEquals("B", GlifosBotones.etiqueta("A", FamiliaControl.Nintendo), "la posición manda: el de abajo es la B de Nintendo")
        assertEquals("Y", GlifosBotones.etiqueta("X", FamiliaControl.Nintendo))
        assertEquals("L · R", GlifosBotones.etiqueta("LB · RB", FamiliaControl.Nintendo))
        assertEquals("− y +", GlifosBotones.etiqueta("Vista + Menú", FamiliaControl.Nintendo))
        assertEquals("Inicio", GlifosBotones.etiqueta("Guía", FamiliaControl.Nintendo))
        assertEquals("Alt + Q", GlifosBotones.etiqueta("Alt + Q", FamiliaControl.PlayStation), "lo del teclado no se toca")
        assertEquals("Enter", GlifosBotones.etiqueta("Enter", FamiliaControl.Nintendo))
        assertEquals("Ctrl+Alt+S", GlifosBotones.etiqueta("Ctrl+Alt+S", FamiliaControl.PlayStation))
        // en un texto solo cambian LT, RT, LB y RB: una A suelta de la frase se queda
        assertEquals("/ R2 Pestañas de Cine", GlifosBotones.texto("/ RT Pestañas de Cine", FamiliaControl.PlayStation))
        assertEquals("Ir a Música", GlifosBotones.texto("Ir a Música", FamiliaControl.PlayStation))
    }

    @Test fun cadaControlTieneLasMarcasYElEstiloAutomaticoSigueAlActivo() {
        assertNotNull(EstiloBotones.entries.first { it.familia == null })
        assertEquals(FamiliaControl.Nintendo, EstiloBotones.Nintendo.familia)
    }

    // ───────────── L3 y R3 (el clic de las palancas)

    @Test fun xinputLeeLosClicsDeLasPalancas() {
        assertEquals(setOf(Boton.L3), XInputWin.botonesDe(0x0040))
        assertEquals(setOf(Boton.R3), XInputWin.botonesDe(0x0080))
        assertEquals(setOf(Boton.L3, Boton.R3, Boton.A), XInputWin.botonesDe(0x0040 or 0x0080 or 0x1000))
        assertTrue(XInputWin.botonesDe(0x0000).isEmpty())
        // lo que ya se leía sigue igual: Vista (back 0x20) y Menú (start 0x10) no se confunden con las palancas
        assertEquals(setOf(Boton.Vista, Boton.Menu), XInputWin.botonesDe(0x0020 or 0x0010))
    }

    @Test fun dualSenseLeeL3YR3PorUsbYBluetooth() {
        assertEquals(setOf(Boton.L3), DualSense.parsear(usb(b1 = 0x40))!!.pad.botones)
        assertEquals(setOf(Boton.R3), DualSense.parsear(usb(b1 = 0x80))!!.pad.botones)
        assertEquals(setOf(Boton.L3, Boton.R3), DualSense.parsear(usb(b1 = 0xC0))!!.pad.botones)
        assertEquals(setOf(Boton.L3), DualSense.parsear(bt(b1 = 0x40))!!.pad.botones, "Bluetooth, reporte completo")
        assertEquals(setOf(Boton.R3), DualSense.parsear(bt(b1 = 0x80))!!.pad.botones)
        // los demás botones de ese byte siguen siendo los suyos
        assertEquals(setOf(Boton.LB, Boton.L3), DualSense.parsear(usb(b1 = 0x01 or 0x40))!!.pad.botones)
        // el reporte simple de Bluetooth (0x01, 10 bytes): L3 y R3 van en el mismo byte que L2/R2 y Crear/Opciones
        val simple = ByteArray(10)
        simple[0] = 0x01
        for (i in 1..4) simple[i] = 128.toByte()
        simple[5] = 0x08
        simple[6] = (0x40 or 0x80).toByte()
        assertEquals(setOf(Boton.L3, Boton.R3), DualSense.parsear(simple)!!.pad.botones, "Bluetooth, reporte simple")
    }

    @Test fun nintendoLeeElClicDeLaPalancaDeCadaJoyCon() {
        assertEquals(setOf(Boton.L3), ControlNintendo.parsear(sw(comp = 0x08))!!.pad.botones, "palanca izquierda (Joy-Con izquierdo o Pro)")
        assertEquals(setOf(Boton.R3), ControlNintendo.parsear(sw(comp = 0x04))!!.pad.botones, "palanca derecha")
        assertEquals(setOf(Boton.L3, Boton.R3), ControlNintendo.parsear(sw(comp = 0x0C))!!.pad.botones, "Pro Controller con las dos")
        // dos Joy-Con sueltos: cada uno manda el clic de su palanca y el mezclador junta los dos
        val izq = ControlNintendo.parsear(sw(comp = 0x08))!!.pad
        val der = ControlNintendo.parsear(sw(comp = 0x04))!!.pad
        val eventos = MezcladorControles().paso(listOf(izq, der), 0)
        assertEquals(setOf(Boton.L3, Boton.R3), eventos.map { it.boton }.toSet())
    }

    @Test fun elMezcladorDejaPasarL3YR3ComoBotonesNormalesConLaCombinacionDeFabrica() {
        val m = MezcladorControles()
        assertEquals(listOf(Boton.L3), m.paso(listOf(pad(Boton.L3)), 0).map { it.boton })
        assertEquals(listOf(TipoEvento.Soltar), m.paso(listOf(pad()), 16).map { it.tipo })
    }

    @Test fun losGlifosDeLasPalancasSegunLaMarca() {
        assertEquals("L3", GlifosBotones.etiqueta("L3", FamiliaControl.Xbox))
        assertEquals("R3", GlifosBotones.etiqueta("R3", FamiliaControl.Xbox))
        assertEquals("L3", GlifosBotones.etiqueta("L3", FamiliaControl.PlayStation))
        assertEquals("R3", GlifosBotones.etiqueta("R3", FamiliaControl.PlayStation))
        assertEquals("Palanca I", GlifosBotones.etiqueta("L3", FamiliaControl.Nintendo))
        assertEquals("Palanca D", GlifosBotones.etiqueta("R3", FamiliaControl.Nintendo))
        assertEquals("Mantener Palanca D", GlifosBotones.etiqueta("Mantener R3", FamiliaControl.Nintendo))
        assertEquals("Mantener L3 para la música", GlifosBotones.texto("Mantener L3 para la música", FamiliaControl.PlayStation))
        assertEquals("Mantener Palanca I para la música", GlifosBotones.texto("Mantener L3 para la música", FamiliaControl.Nintendo))
    }

    // ───────────── la combinación del menú rápido (configurable)

    private fun conCombinacion(c: CombinacionMenuRapido) = MezcladorControles().also { it.combinacion = { c } }

    private fun botonesDe(eventos: List<EventoEntrada>, t: TipoEvento = TipoEvento.Pulsar) = eventos.filter { it.tipo == t }.map { it.boton }

    @Test fun cadaCombinacionAbreElMenuRapidoYSoloEsa() {
        // Vista + Menú
        assertEquals(listOf(Boton.MenuRapido), botonesDe(conCombinacion(CombinacionMenuRapido.VistaMenu).paso(listOf(pad(Boton.Vista, Boton.Menu)), 0)))
        assertTrue(botonesDe(conCombinacion(CombinacionMenuRapido.VistaMenu).paso(listOf(pad(Boton.L3, Boton.R3)), 0)).none { it == Boton.MenuRapido }, "L3 + R3 no lo abre con Vista + Menú")
        // L3 + R3 juntos
        val lr = conCombinacion(CombinacionMenuRapido.L3R3)
        assertEquals(listOf(Boton.L3), botonesDe(lr.paso(listOf(pad(Boton.L3)), 0)), "L3 solo sigue siendo L3 (empieza su mantener)")
        val juntas = lr.paso(listOf(pad(Boton.L3, Boton.R3)), 100)
        assertTrue(Boton.MenuRapido in botonesDe(juntas), "las dos juntas abren el menú rápido")
        assertTrue(Boton.L3 in botonesDe(juntas, TipoEvento.Soltar), "L3 se suelta para cancelar lo que mantenía")
        assertTrue(botonesDe(lr.paso(listOf(pad(Boton.L3, Boton.R3)), 116)).isEmpty(), "mantenerlas no repite nada")
        assertTrue(botonesDe(lr.paso(listOf(pad(Boton.R3)), 132)).none { it == Boton.R3 }, "soltar una no deja a la otra como un R3 nuevo")
        assertEquals(listOf(Boton.R3), botonesDe(lr.paso(listOf(pad()), 148).let { lr.paso(listOf(pad(Boton.R3)), 164) }), "ya sueltas las dos, R3 vuelve a ser R3")
        // LB + RB + Abajo
        val ab = conCombinacion(CombinacionMenuRapido.LbRbAbajo)
        ab.paso(listOf(pad(Boton.LB, Boton.RB)), 0)
        val abajo = ab.paso(listOf(pad(Boton.LB, Boton.RB, Boton.Abajo)), 16)
        assertTrue(Boton.MenuRapido in botonesDe(abajo))
        assertTrue(Boton.Abajo !in botonesDe(abajo), "ese Abajo no mueve el enfoque")
        assertTrue(Boton.MenuRapido !in botonesDe(conCombinacion(CombinacionMenuRapido.LbRbAbajo).paso(listOf(pad(Boton.Abajo)), 0)), "Abajo solo es Abajo")
        // Abajo antes que LB y RB tampoco cuenta
        val tarde = conCombinacion(CombinacionMenuRapido.LbRbAbajo)
        tarde.paso(listOf(pad(Boton.Abajo)), 0)
        assertTrue(Boton.MenuRapido !in botonesDe(tarde.paso(listOf(pad(Boton.Abajo, Boton.LB, Boton.RB)), 16)))
    }

    @Test fun mantenerVistaTardaYSoltarAntesEsUnToqueDeVista() {
        val m = conCombinacion(CombinacionMenuRapido.MantenerVista)
        assertTrue(m.paso(listOf(pad(Boton.Vista)), 0).isEmpty(), "Vista no se manda mientras no se sabe si es un toque")
        assertEquals("menuRapido", m.mantenido?.clave, "el círculo va llenándose")
        assertTrue(m.paso(listOf(pad(Boton.Vista)), 700).isEmpty())
        val abre = m.paso(listOf(pad(Boton.Vista)), 810)
        assertEquals(listOf(Boton.MenuRapido), botonesDe(abre), "a los 800 ms abre el menú rápido")
        assertNull(m.mantenido, "y el círculo se quita")
        val suelta = m.paso(listOf(pad()), 900)
        assertTrue(suelta.none { it.boton == Boton.Vista }, "soltar después de abrirlo no es un toque de Vista")
        // soltarlo antes: un toque normal de Vista (al soltar)
        val corto = conCombinacion(CombinacionMenuRapido.MantenerVista)
        corto.paso(listOf(pad(Boton.Vista)), 0)
        val e = corto.paso(listOf(pad()), 300)
        assertEquals(listOf(Boton.Vista), botonesDe(e), "un toque de Vista")
        assertEquals(listOf(Boton.Vista), botonesDe(e, TipoEvento.Soltar))
        assertNull(corto.mantenido)
    }

    @Test fun laCombinacionSeGuardaYSeLee() {
        val a = AjustesControles()
        assertEquals(CombinacionMenuRapido.VistaMenu, a.menuRapido, "de fábrica")
        a.menuRapido = CombinacionMenuRapido.L3R3
        val guardado = java.util.Properties().also { a.escribir(it) }
        val b = AjustesControles().also { it.leer(guardado) }
        assertEquals(CombinacionMenuRapido.L3R3, b.menuRapido)
        // un valor que ya no existe (o un archivo viejo sin la clave) vuelve a la de fábrica
        val raro = java.util.Properties().also { it.setProperty("controles.menuRapido", "Inventada") }
        assertEquals(CombinacionMenuRapido.VistaMenu, AjustesControles().also { it.leer(raro) }.menuRapido)
        assertEquals(CombinacionMenuRapido.VistaMenu, AjustesControles().also { it.leer(java.util.Properties()) }.menuRapido)
    }

    @Test fun lasPistasNombranLaCombinacionElegidaConLosBotonesDeLaMarca() {
        assertEquals("L3 + R3", GlifosBotones.etiqueta("Vista + Menú", FamiliaControl.Xbox, CombinacionMenuRapido.L3R3))
        assertEquals("Palanca I + Palanca D", GlifosBotones.etiqueta("Vista + Menú", FamiliaControl.Nintendo, CombinacionMenuRapido.L3R3))
        assertEquals("Mantener Crear", GlifosBotones.etiqueta("Vista + Menú", FamiliaControl.PlayStation, CombinacionMenuRapido.MantenerVista))
        assertEquals("Mantener −", GlifosBotones.etiqueta("Vista + Menú", FamiliaControl.Nintendo, CombinacionMenuRapido.MantenerVista))
        assertEquals("L1 + R1 + Abajo", GlifosBotones.etiqueta("Vista + Menú", FamiliaControl.PlayStation, CombinacionMenuRapido.LbRbAbajo))
        assertEquals("Vista + Menú abre el menú rápido", GlifosBotones.texto("Vista + Menú abre el menú rápido", FamiliaControl.Xbox))
        assertEquals("L3 + R3 abre el menú rápido", GlifosBotones.texto("Vista + Menú abre el menú rápido", FamiliaControl.Xbox, CombinacionMenuRapido.L3R3))
    }
}
