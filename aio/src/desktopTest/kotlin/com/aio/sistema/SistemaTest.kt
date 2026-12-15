package com.aio.sistema

import com.aio.app.FormatoHora
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SistemaTest {
    private class RegistroFalso(var valor: String? = null) : InicioConWindows.Registro {
        override fun leer(nombre: String) = valor
        override fun poner(nombre: String, valor: String): Boolean { this.valor = valor; return true }
        override fun borrar(nombre: String): Boolean { valor = null; return true }
    }

    @Test fun horaDeDoceYDeVeinticuatro() {
        val t = LocalTime.of(19, 24)
        assertEquals("7:24 p. m.", Hora.texto(FormatoHora.Doce, t))
        assertEquals("19:24", Hora.texto(FormatoHora.Veinticuatro, t))
        assertEquals("12:05 a. m.", Hora.texto(FormatoHora.Doce, LocalTime.of(0, 5)))
        assertEquals("7:24 p. m.", Hora.texto(FormatoHora.Sistema, t, sistemaDoce = true))
        assertEquals("19:24", Hora.texto(FormatoHora.Sistema, t, sistemaDoce = false))
    }

    @Test fun saludoSegunLaHora() {
        assertEquals("Buenos días", Hora.saludo(LocalTime.of(8, 0)))
        assertEquals("Buenas tardes", Hora.saludo(LocalTime.of(15, 0)))
        assertEquals("Buenas noches", Hora.saludo(LocalTime.of(23, 0)))
        assertEquals("Buenas noches", Hora.saludo(LocalTime.of(3, 0)))
    }

    @Test fun inicioConWindowsEnciendeYApaga() {
        val r = RegistroFalso()
        val exe = "C:\\Program Files\\AIO\\AIO.exe"
        assertEquals(InicioConWindows.Estado.Apagado, InicioConWindows.estado(exe, r, esWindows = true))
        assertTrue(InicioConWindows.poner(true, exe, r, esWindows = true))
        assertEquals("\"$exe\"", r.valor)
        assertEquals(InicioConWindows.Estado.Encendido, InicioConWindows.estado(exe, r, esWindows = true))
        assertEquals(InicioConWindows.Estado.Desactualizado, InicioConWindows.estado("D:\\Otra\\AIO.exe", r, esWindows = true))
        assertTrue(InicioConWindows.poner(false, exe, r, esWindows = true))
        assertEquals(InicioConWindows.Estado.Apagado, InicioConWindows.estado(exe, r, esWindows = true))
    }

    @Test fun inicioConWindowsNoDisponibleFueraDeWindowsOSinPrograma() {
        val r = RegistroFalso()
        assertEquals(InicioConWindows.Estado.NoDisponible, InicioConWindows.estado("x.exe", r, esWindows = false))
        assertEquals(InicioConWindows.Estado.NoDisponible, InicioConWindows.estado(null, r, esWindows = true))
        assertFalse(InicioConWindows.poner(true, "x.exe", r, esWindows = false))
        assertEquals(null, r.valor)
    }
}
