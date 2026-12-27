package com.nuvio.app.features.trakt

import com.aio.cine.nuvio.falloTrakt
import com.aio.cine.nuvio.paginaTrakt
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Conectar Trakt de punta a punta con un Trakt de mentiras en esta misma máquina: pedir el código, esperar el permiso, renovar y fallar. */
class TraktConexionTest {
    /** Lo que contesta cada dirección, en orden (la última se repite). null: corta la conexión sin contestar. */
    private val respuestas = HashMap<String, ArrayDeque<Pair<Int, String>?>>()
    private val pedidos = CopyOnWriteArrayList<Triple<String, String, String?>>()
    private lateinit var servidor: HttpServer
    private val r = TraktAuthRepository

    private fun contestar(ruta: String, vararg l: Pair<Int, String>?) { respuestas[ruta] = ArrayDeque(l.toList()) }
    private fun atender(e: HttpExchange) {
        val cuerpo = e.requestBody.readBytes().decodeToString()
        pedidos += Triple(e.requestURI.path, cuerpo, e.requestHeaders.getFirst("trakt-api-key"))
        val cola = respuestas[e.requestURI.path]
        val x = if (cola == null) 404 to "" else if (cola.size > 1) cola.removeFirst() else cola.first()
        if (x == null) { e.close(); return }
        val b = x.second.encodeToByteArray()
        e.sendResponseHeaders(x.first, if (b.isEmpty()) -1 else b.size.toLong()); e.responseBody.use { it.write(b) }
    }

    private val codigo = 200 to """{"device_code":"d1","user_code":"ABCD1234","verification_url":"https://trakt.tv/activate","expires_in":600,"interval":1}"""
    private fun token(n: String, expira: Int = 86_400) = 200 to """{"access_token":"$n","refresh_token":"r-$n","token_type":"bearer","expires_in":$expira,"created_at":${System.currentTimeMillis() / 1000},"scope":"public"}"""
    private val usuario = 200 to """{"user":{"username":"ana","ids":{"slug":"ana"}}}"""

    @BeforeTest fun empezar() {
        servidor = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply { createContext("/", ::atender); executor = java.util.concurrent.Executors.newCachedThreadPool { Thread(it).apply { isDaemon = true } }; start() }
        TraktCredentials.apiBaseUrl = "http://127.0.0.1:${servidor.address.port}"
        r.clearLocalState(); r.ensureLoaded(); r.setOwnCredentials("", "")
    }

    @AfterTest fun terminar() {
        r.onCancelAuthorization(); r.setOwnCredentials("", ""); r.clearLocalState(); r.removeStoredProfile(1)
        TraktCredentials.apiBaseUrl = "https://api.trakt.tv"; servidor.stop(0)
    }

    private fun hasta(que: String, listo: (TraktAuthUiState) -> Boolean): TraktAuthUiState = runBlocking { withTimeout(20_000) { while (!listo(r.uiState.value)) delay(20) }; r.uiState.value }

    @Test fun sinClaveNoSePuedeYConLaDelUsuarioSi() {
        assertFalse(r.hasRequiredCredentials(), "esta compilación no trae la clave: es la causa de que no funcionara")
        assertNull(r.onConnectRequested()); assertTrue(pedidos.isEmpty())
        r.setOwnCredentials("mi-id", ""); assertFalse(r.hasRequiredCredentials(), "a medias no cuenta")
        r.setOwnCredentials("mi-id", "mi-secreto"); assertTrue(r.hasRequiredCredentials()); assertTrue(r.uiState.value.credentialsConfigured)
    }

    @Test fun seConectaAunqueLaRedFalleMientrasEspera() {
        contestar("/oauth/device/code", codigo)
        // sin contestar, Trakt ocupado, todavía sin permiso y por fin el permiso
        contestar("/oauth/device/token", null, 503 to "", 400 to "", token("t1"))
        contestar("/users/settings", usuario)
        r.setOwnCredentials("mi-id", "mi-secreto")
        r.onConnectRequested()
        assertEquals("ABCD1234", hasta("el código") { it.pendingDeviceUserCode != null }.pendingDeviceUserCode)
        val s = hasta("conectado") { it.mode == TraktConnectionMode.CONNECTED && it.username != null && !it.isLoading }
        assertEquals("ana", s.username); assertNull(s.failure)
        assertTrue(pedidos.first { it.first == "/oauth/device/token" }.second.let { "mi-id" in it && "mi-secreto" in it && "d1" in it })
        assertEquals("mi-id", pedidos.first { it.first == "/users/settings" }.third)
        assertNull(runBlocking { r.checkConnection() })
        // al cambiar de app, esa sesión ya no sirve
        r.setOwnCredentials("otra", "otra"); assertEquals(TraktConnectionMode.DISCONNECTED, r.uiState.value.mode)
    }

    @Test fun cadaFallaSeDice() {
        r.setOwnCredentials("mi-id", "mi-secreto")
        fun pedir(vararg x: Pair<Int, String>?, token: Pair<Int, String>? = 400 to ""): TraktFailure? {
            r.onCancelAuthorization(); contestar("/oauth/device/code", *x); contestar("/oauth/device/token", token)
            r.onConnectRequested(); return hasta("la falla") { it.failure != null }.failure
        }
        assertEquals(TraktFailure.BAD_CREDENTIALS, pedir(401 to """{"error":"invalid_client","error_description":"client not found"}"""))
        assertEquals(TraktFailure.SERVICE_DOWN, pedir(502 to "")); assertEquals(TraktFailure.RATE_LIMITED, pedir(429 to "")); assertEquals(TraktFailure.OFFLINE, pedir(null))
        assertEquals(TraktFailure.DENIED, pedir(codigo, token = 418 to "")); assertEquals(TraktFailure.CODE_EXPIRED, pedir(codigo, token = 410 to ""))
        assertEquals(TraktFailure.CODE_REJECTED, pedir(codigo, token = 404 to "")); assertEquals(TraktFailure.BAD_CREDENTIALS, pedir(codigo, token = 401 to """{"error":"invalid_client"}"""))
        assertFalse(r.uiState.value.isLoading, "y se puede intentar otra vez")
        TraktFailure.entries.forEach { assertNotNull(falloTrakt(it)) }
    }

    @Test fun laSesionSeRenuevaConLaDireccionDeLaAppYSiNoSePuedeLoDice() {
        contestar("/oauth/device/code", codigo); contestar("/oauth/device/token", token("viejo", expira = 1)); contestar("/users/settings", usuario); contestar("/oauth/token", token("nuevo"))
        r.setOwnCredentials("mi-id", "mi-secreto"); r.onConnectRequested()
        hasta("conectado") { it.mode == TraktConnectionMode.CONNECTED && !it.isLoading }
        val cabeceras = runBlocking { r.authorizedHeaders() }!!
        assertEquals("Bearer nuevo", cabeceras["Authorization"])
        val renovar = pedidos.first { it.first == "/oauth/token" }.second
        assertTrue("urn:ietf:wg:oauth:2.0:oob" in renovar && "r-viejo" in renovar, renovar)
        // Trakt revocó la sesión: antes decía «Conectado» y no sincronizaba nada
        contestar("/users/settings", 401 to ""); contestar("/oauth/token", 400 to """{"error":"invalid_grant"}""")
        assertEquals(TraktFailure.SESSION_EXPIRED, runBlocking { r.checkConnection() })
        assertEquals(TraktConnectionMode.DISCONNECTED, r.uiState.value.mode)
        assertEquals("Tu sesión de Trakt venció. Conecta otra vez.", falloTrakt(r.uiState.value.failure))
    }

    @Test fun laPaginaSeAbreConElCodigoPuesto() {
        assertEquals("https://trakt.tv/activate/ABCD1234", paginaTrakt("https://trakt.tv/activate", "ABCD1234"))
        assertEquals("https://trakt.tv/activate", paginaTrakt("javascript:alert(1)", null))
        assertEquals("https://otra.trakt.tv/x", paginaTrakt("https://otra.trakt.tv/x/", "A"))
    }
}
