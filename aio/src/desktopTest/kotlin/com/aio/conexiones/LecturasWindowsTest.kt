package com.aio.conexiones

import org.json.JSONArray
import org.json.JSONObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** De lo que contesta el ayudante a los datos de AIO. Los nombres van en español y en inglés, como los pone cada Windows. */
class LecturasWindowsTest {
    private val clasico = "Bluetooth#Bluetooth00:1a:7d:da:71:13-94:db:56:01:02:03"
    private val le = "BluetoothLE#BluetoothLE00:1a:7d:da:71:13-94:db:56:01:02:03"

    @Test fun unDispositivoConLosDosBluetoothEsUnoSolo() {
        val l = LecturasWindows.dispositivos(JSONArray("""[
            {"id":"$clasico","nombre":"Audífonos de Ana","conectado":true,"direccion":"94:db:56:01:02:03","contenedor":"c1","clase":"4","apariencia":""},
            {"id":"$le","nombre":"","conectado":false,"direccion":"","contenedor":"","clase":"","apariencia":"","bateria":70},
            {"id":"BluetoothLE#BluetoothLE00:1a:7d:da:71:13-c8:3f:26:aa:bb:cc","nombre":"Xbox Wireless Controller","conectado":false,"direccion":null,"apariencia":15}]"""))
        assertEquals(listOf("Audífonos de Ana", "Xbox Wireless Controller"), l.map { it.nombre })
        assertEquals(listOf(clasico, le), l[0].ids); assertTrue(l[0].conectado); assertEquals(70, l[0].bateria); assertEquals("c1", l[0].contenedor)
        assertEquals(TipoBluetooth.Audio, l[0].tipo); assertEquals(TipoBluetooth.Control, l[1].tipo); assertEquals("C8:3F:26:AA:BB:CC", l[1].direccion, "de su id, si Windows no la dice")
        assertNull(l[1].bateria)
        assertTrue(LecturasWindows.dispositivos(null).isEmpty())
    }

    @Test fun lasRedesSinRepetirYLaConectadaPrimero() {
        val w = LecturasWindows.wifi(JSONObject("""{"encendido":true,"estado":1,"actual":{"perfil":"Casa 2","ssid":"Casa","hex":"43617361","senal":80,"bajada":866700},
            "redes":[
              {"perfil":"","ssid":"Señal ñandú","hex":"5365","senal":95,"autenticacion":9,"cifrado":4,"conectada":false,"guardada":false},
              {"perfil":"","ssid":"Casa","hex":"43617361","senal":82,"autenticacion":7,"cifrado":4,"conectada":false,"guardada":false},
              {"perfil":"Casa 2","ssid":"Casa","hex":"43617361","senal":79,"autenticacion":7,"cifrado":4,"conectada":true,"guardada":true},
              {"perfil":"","ssid":"","hex":"","senal":60,"autenticacion":7,"cifrado":4,"conectada":false,"guardada":false},
              {"perfil":"","ssid":"","hex":"000000","senal":60,"autenticacion":7,"cifrado":4,"conectada":false,"guardada":false},
              {"perfil":"","ssid":"Free WiFi","hex":"46","senal":30,"autenticacion":1,"cifrado":0,"conectada":false,"guardada":false}],
            "perfiles":["Casa 2","Hotel \"Centro\" & Co","Work"]}"""))
        assertEquals(listOf("Casa", "Señal ñandú", "Free WiFi"), w.redes.map { it.ssid })
        assertEquals("Casa 2", w.actual?.perfil); assertEquals(82, w.actual?.senal); assertEquals(866, w.mbps)
        assertEquals(SeguridadWifi.Wpa3, w.redes[1].seguridad); assertEquals(SeguridadWifi.Abierta, w.redes[2].seguridad)
        assertEquals(listOf("Hotel \"Centro\" & Co", "Work"), w.lejos); assertFalse(w.sinUbicacion)
    }

    @Test fun apagadoOSinPermisoDeUbicacion() {
        assertEquals(EstadoWifi(false), LecturasWindows.wifi(JSONObject("""{"encendido":false}""")))
        val w = LecturasWindows.wifi(JSONObject("""{"encendido":true,"estado":1,"ubicacion":false,"redes":[],"perfiles":["Casa"]}"""))
        assertTrue(w.sinUbicacion); assertNull(w.actual); assertEquals(listOf("Casa"), w.lejos)
    }

    @Test fun laSeguridad() {
        assertEquals(SeguridadWifi.Otra, LecturasWindows.seguridad(1, 1), "abierta con WEP no es abierta")
        assertEquals(SeguridadWifi.Wpa2Tkip, LecturasWindows.seguridad(7, 2)); assertEquals(SeguridadWifi.Empresa, LecturasWindows.seguridad(6, 4)); assertEquals(SeguridadWifi.Mejorada, LecturasWindows.seguridad(10, 4))
    }

    @Test fun laContrasena() {
        assertNotNull(LecturasWindows.problemaDeClave("corta")); assertNotNull(LecturasWindows.problemaDeClave("contraseña1")); assertNotNull(LecturasWindows.problemaDeClave("a".repeat(65))); assertNotNull(LecturasWindows.problemaDeClave("z".repeat(64)))
        for (c in listOf("12345678", "a'b\"c;\$(x)&|", "f0".repeat(32), "a".repeat(63))) assertNull(LecturasWindows.problemaDeClave(c), c)
    }

    @Test fun losMonitores() {
        val p = LecturasWindows.pantallas(JSONObject("""{"proyeccion":4,"monitores":[
            {"id":"\\\\.\\DISPLAY1","nombre":"","integrada":true,"principal":true,"ancho":2560,"alto":1600,"hz":144,"modos":["640x480@60","1920x1200@60","2560x1600@60","2560x1600@144","basura"]},
            {"id":"\\\\.\\DISPLAY2","nombre":"LG TV","ancho":1920,"alto":1080,"hz":60,"modos":[]}]}"""))
        assertEquals(Proyeccion.Extender, p.proyeccion)
        assertEquals(listOf("2560 × 1600 a 144 Hz", "2560 × 1600 a 60 Hz", "1920 × 1200 a 60 Hz"), p.monitores[0].modos.map { "$it" })
        assertEquals("Pantalla de este equipo", p.monitores[0].nombre); assertEquals("\\\\.\\DISPLAY1", p.monitores[0].id)
        assertEquals(listOf(p.monitores[1].modo), p.monitores[1].modos, "al menos el que tiene puesto")
        assertNull(LecturasWindows.pantallas(JSONObject("{}")).proyeccion)
    }

    @Test fun sonidoBrilloYSistema() {
        val s = LecturasWindows.sonido(JSONObject("""{"volumen":35,"silencio":true,"salidas":[{"id":"a","nombre":"Speakers (Realtek(R) Audio)","actual":true}],"entradas":[],"apps":[{"nombre":"","volumen":100},{"nombre":"Spotify","volumen":70,"sonando":true}]}"""))
        assertEquals(35, s.volumen); assertTrue(s.silencio); assertEquals(listOf("Spotify", ""), s.apps.map { it.nombre })
        assertNull(LecturasWindows.sonido(JSONObject("""{"salidas":[],"entradas":[]}""")).volumen)
        assertEquals(listOf("Pantalla de este equipo", "Monitor externo"), LecturasWindows.brillo(JSONObject("""{"pantallas":[{"id":"wmi:0","nombre":"","nivel":60},{"id":"ddc:0","nombre":"Generic PnP Monitor","nivel":30}]}""")).map { it.nombre })
        val radios = """"radios":[{"clase":"WiFi","estado":"%s"},{"clase":"Bluetooth","estado":"Off"}]"""
        assertEquals(false, LecturasWindows.sistema(JSONObject("{${radios.format("On")},\"energia\":2}"), 50, false).avion)
        LecturasWindows.sistema(JSONObject("{${radios.format("Off")},\"energia\":-1}"), null, false).let { assertEquals(true, it.avion); assertNull(it.energia); assertNull(it.bateria) }
        assertNull(LecturasWindows.sistema(JSONObject("{}"), null, false).avion, "sin radios no hay modo avión")
    }

    @Test fun todaFallaTieneSuMotivo() {
        // los códigos que puede mandar el ayudante están todos explicados
        val fuente = listOf("ps1", "cs").joinToString("\n") { javaClass.classLoader.getResource("aio/conexiones/ayudante.$it")!!.readText() }
        val codigos = Regex("Falla (?:\\$\\(.*?\\{ )?'([a-z_]+)'").findAll(fuente).map { it.groupValues[1] } + Regex("new Falla\\(([^;]*)\\);").findAll(fuente).flatMap { Regex("\"([a-z_]+)\"").findAll(it.groupValues[1]).map { x -> x.groupValues[1] } }
        val sinTexto = codigos.toSet().filter { it !in setOf("no_se_pudo", "desconocido") && LecturasWindows.motivo(it) == LecturasWindows.motivo("windows") }
        assertTrue(codigos.toSet().size > 12); assertEquals(emptyList(), sinTexto)
        assertTrue(fuente.all { it.code < 128 }, "Windows PowerShell 5.1 leería mal los acentos de un archivo sin marca")
    }
}
