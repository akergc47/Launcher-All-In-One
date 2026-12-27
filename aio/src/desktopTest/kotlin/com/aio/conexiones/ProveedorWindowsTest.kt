package com.aio.conexiones

import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Lo que se le pide a Windows y cómo se espera, con un ayudante de mentira; y el ayudante de verdad si hay un PowerShell. */
class ProveedorWindowsTest {
    private class Canal(val contesta: (String, JSONObject) -> String) : CanalWindows {
        val pedidos = mutableListOf<Pair<String, JSONObject>>()
        fun veces(q: String) = pedidos.count { it.first == q }
        override fun pedir(que: String, con: JSONObject, segundos: Int): JSONObject { pedidos += que to con; return JSONObject(contesta(que, con)) }
        override fun cerrar() {}
    }
    private fun proveedor(c: CanalWindows, abrir: (String) -> Unit = {}) = ProveedorWindows(c, paso = 1, bateria = { 50 to false }, abrir = abrir)
    private val red = RedWifi("Casa \"x\"; rm & \$(calc)", "43", 80, SeguridadWifi.Wpa2)
    private val buds = DispositivoBluetooth(listOf("id1"), "Buds", "AA:BB:CC:DD:EE:FF", "c", TipoBluetooth.Audio)
    private fun lista(si: Boolean) = """{"encendido":true,"dispositivos":[{"id":"id1","nombre":"Buds","direccion":"AA:BB:CC:DD:EE:FF","conectado":$si}]}"""

    @Test fun unaRedNuevaEsperaAQueDeVerdadConecte() = runBlocking {
        var n = 0
        val c = Canal { q, _ -> if (q == "wifi.conexion") """{"estado":"${if (++n < 4) "corriendo" else "lista"}"}""" else "{}" }
        proveedor(c).conectarNueva(red, "secreta123")
        assertEquals(4, c.veces("wifi.conexion")); assertEquals(0, c.veces("wifi.rendirse"))
        c.pedidos.first().let { (q, d) -> assertEquals("wifi.conectar", q); assertEquals(red.ssid, d.getString("ssid"), "va como dato, tal cual"); assertEquals("wpa2", d.getString("seguridad")) }
    }

    @Test fun conLaContrasenaEquivocadaSeQuitaElPerfilYNoSeRepiteLaClave() = runBlocking {
        val c = Canal { q, _ -> if (q == "wifi.conexion") """{"estado":"error","motivo":5}""" else "{}" }
        val f = assertFailsWith<FallaConexion> { proveedor(c).conectarNueva(red, "equivocada1") }
        assertTrue("contraseña" in f.motivo); assertFalse("equivocada1" in f.toString()); assertEquals(1, c.veces("wifi.rendirse"))
        val otro = Canal { _, _ -> "{}" }
        assertFailsWith<FallaConexion> { proveedor(otro).conectarNueva(red, "corta") }; assertFailsWith<FallaConexion> { proveedor(otro).conectarNueva(red.copy(seguridad = SeguridadWifi.Empresa), "loquesea1") }
        assertTrue(otro.pedidos.isEmpty(), "ni se le pide a Windows")
    }

    @Test fun conectarUnDispositivoSeCompruebaEnLaLista() = runBlocking {
        var n = 0
        val c = Canal { q, _ -> when (q) { "bt.conectar" -> """{"medio":"sonido"}"""; "bt.leer" -> lista(++n >= 3); else -> "{}" } }
        proveedor(c).conectar(buds); assertEquals(3, c.veces("bt.leer"))
        val nunca = Canal { q, _ -> when (q) { "bt.conectar" -> """{"medio":"aviso"}"""; "bt.leer" -> lista(false); else -> "{}" } }
        assertTrue("botones" in assertFailsWith<FallaConexion> { proveedor(nunca).conectar(buds) }.motivo)
    }

    @Test fun emparejarPreguntaElPin() = runBlocking {
        val r = ArrayDeque(listOf("""{"estado":"corriendo","pregunta":""}""", """{"estado":"corriendo","pregunta":"confirmar","pin":"123456"}""", """{"estado":"lista"}"""))
        val vistas = mutableListOf<PreguntaPareja?>()
        proveedor(Canal { q, _ -> if (q == "bt.pareja") r.removeFirst() else "{}" }).emparejar(buds) { vistas += it }
        assertEquals(listOf(null, PreguntaPareja(PreguntaPareja.Que.Confirmar, "123456"), null, null), vistas)
        val f = assertFailsWith<FallaConexion> { proveedor(Canal { q, _ -> if (q == "bt.pareja") """{"estado":"error","motivo":"AuthenticationFailure"}""" else "{}" }).emparejar(buds) {} }
        assertEquals("El PIN no coincidió.", f.motivo)
    }

    @Test fun alQuitarElModoAvionRegresaSoloLoQueEstabaEncendido() = runBlocking {
        val c = Canal { q, _ -> if (q == "sistema.leer") """{"radios":[{"clase":"WiFi","estado":"On"},{"clase":"Bluetooth","estado":"Off"}]}""" else "{}" }
        val p = proveedor(c); p.modoAvion(true); p.modoAvion(false)
        val puestos = c.pedidos.filter { it.first == "radio.poner" }.map { it.second }
        assertEquals(listOf(false, true), puestos.map { it.getBoolean("encender") }); assertTrue(puestos.all { it.getJSONArray("solo").toList() == listOf("WiFi") })
    }

    @Test fun sinPowerShellLoDiceYNoInsisteEnCadaLectura() {
        var hora = 0L
        val a = Ayudante(Files.createTempDirectory("aio-ayudante").toFile(), listOf("/no/existe/powershell"), reloj = { hora })
        repeat(2) { assertEquals("sin_ayudante", assertFailsWith<FallaConexion> { a.pedir("hola") }.codigo) }
        a.cerrar()
    }

    /**
     * Con AIO_PWSH=ruta de un PowerShell: abre el ayudante, compila su C# y le habla. Solo lee. En Windows ejercita lo de verdad; en
     * Linux solo que el protocolo funciona y que cada falla llega con su código.
     */
    @Test fun elAyudanteDeVerdadContesta() {
        val pwsh = System.getenv("AIO_PWSH")?.takeIf { File(it).isFile } ?: return
        val carpeta = Files.createTempDirectory("aio-ayudante").toFile()
        val a = Ayudante(carpeta, listOf(pwsh, "-NoLogo", "-NoProfile", "-NonInteractive", "-InputFormat", "None", "-ExecutionPolicy", "Bypass"))
        try {
            assertTrue(a.pedir("hola").has("winrt"))
            for (q in listOf("sonido.leer", "wifi.leer", "bt.leer", "pantallas.leer", "brillo.leer", "sistema.leer")) println("$q -> " + runCatching { a.pedir(q, segundos = 25) }.fold({ it.keySet().toString() }, { (it as FallaConexion).codigo }))
            assertEquals("desconocido", assertFailsWith<FallaConexion> { a.pedir("nada", JSONObject().put("x", "'; calc; ñ \" \n")) }.codigo)
            assertTrue(a.pedir("hola").has("winrt"), "una falla no lo cierra")
            a.cerrar(); assertTrue(a.pedir("hola").has("winrt"), "y se puede volver a abrir")
        } finally { a.cerrar() }
    }
}
