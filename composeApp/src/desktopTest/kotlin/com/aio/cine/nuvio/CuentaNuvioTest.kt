package com.aio.cine.nuvio

import com.aio.cine.ClavesCine
import com.aio.cine.FilaBoton
import com.aio.cine.FilaCampo
import com.aio.cine.FilaDato
import com.aio.cine.FilaMarca
import com.aio.cine.FilaPanel
import com.aio.cine.ServiciosCine
import com.nuvio.app.core.auth.AuthRepository
import com.nuvio.app.core.auth.AuthState
import com.nuvio.app.core.auth.AuthStorage
import com.nuvio.app.core.network.ServerCapabilities
import com.nuvio.app.core.network.ServerConfiguration
import com.nuvio.app.core.network.ServerConfigurationRepository
import com.nuvio.app.core.network.SupabaseProvider
import com.nuvio.app.core.storage.DesktopStorage
import com.nuvio.app.core.sync.ProfileSyncResult
import com.nuvio.app.core.sync.ProfileSyncStep
import com.nuvio.app.features.addons.AddonRepository
import com.nuvio.app.features.library.LibraryItem
import com.nuvio.app.features.library.LibraryRepository
import com.nuvio.app.features.player.PlayerSettingsRepository
import com.nuvio.app.features.profiles.NuvioProfile
import com.nuvio.app.features.profiles.ProfileRepository
import com.nuvio.app.features.tmdb.TmdbSettingsRepository
import com.nuvio.app.features.watchprogress.WatchProgressRepository
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.net.InetSocketAddress
import java.util.Base64
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Un servidor de Nuvio de mentira en este equipo, con una cuenta. Apunta todo lo que le piden. */
private class NuvioDeMentira {
    class Pedido(val ruta: String, val cuerpo: String)
    val pedidos = CopyOnWriteArrayList<Pedido>()
    @Volatile var perfiles = """[{"id":"p1","user_id":"$Usuario","profile_index":1,"name":"Ana"}]"""
    @Volatile var fallaPerfiles = false
    @Volatile var sesionValida = true
    @Volatile var caido = false
    @Volatile var duracion = 3600
    @Volatile var codigoAprobado = false
    @Volatile var credenciales = "[]"
    private var numero = 0
    private val servidor = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    val url get() = "http://127.0.0.1:${servidor.address.port}"

    private fun usuario() = """{"id":"$Usuario","aud":"authenticated","email":"$Correo","app_metadata":{},"user_metadata":{},"created_at":"2026-01-01T00:00:00Z"}"""
    private fun sesion(): String {
        fun b(s: String) = Base64.getUrlEncoder().withoutPadding().encodeToString(s.toByteArray())
        val vence = System.currentTimeMillis() / 1000 + duracion
        val token = b("""{"alg":"HS256","typ":"JWT"}""") + "." + b("""{"sub":"$Usuario","exp":$vence,"n":${++numero}}""") + ".firma"
        return """{"access_token":"$token","token_type":"bearer","expires_in":$duracion,"expires_at":$vence,"refresh_token":"r$numero","user":${usuario()}}"""
    }

    private fun contestar(ruta: String, cuerpo: String): Pair<Int, String> = when {
        ruta.startsWith("/auth/v1/token") && "grant_type=password" in ruta ->
            if (Contrasena in cuerpo && Correo in cuerpo) 200 to sesion() else 400 to """{"code":400,"error_code":"invalid_credentials","msg":"Invalid login credentials"}"""
        ruta.startsWith("/auth/v1/token") -> if (sesionValida) 200 to sesion() else 400 to """{"code":400,"error_code":"refresh_token_not_found","msg":"Invalid Refresh Token: Refresh Token Not Found"}"""
        ruta.startsWith("/auth/v1/user") -> if (sesionValida) 200 to usuario() else 403 to """{"code":403,"error_code":"session_not_found","msg":"Session from session_id claim in JWT does not exist"}"""
        ruta.startsWith("/auth/v1/logout") -> 204 to ""
        ruta.endsWith("/rpc/sync_pull_profiles") -> if (fallaPerfiles) 503 to """{"message":"no"}""" else 200 to perfiles
        ruta.startsWith("/rest/v1/addons") -> 200 to (if ("eq.2" in ruta) "[]" else """[{"url":"$url/cuenta/manifest.json","name":"El de la cuenta","enabled":true,"sort_order":0}]""")
        ruta.endsWith("_delta_cursor") -> 200 to "0"
        ruta.endsWith("/rpc/sync_pull_library") -> 200 to """[{"content_id":"tt0000001","content_type":"movie","name":"De la cuenta","added_at":1700000000000}]"""
        ruta.endsWith("/rpc/sync_pull_watch_progress") -> 200 to """[{"content_id":"tt0000002","content_type":"movie","video_id":"tt0000002","position":600000,"duration":6000000,"last_watched":${System.currentTimeMillis()},"progress_key":"tt0000002"}]"""
        ruta.endsWith("/rpc/sync_pull_provider_credentials") -> 200 to credenciales
        ruta.endsWith("/rpc/start_device_login_session") -> 200 to """[{"device_code":"dc","user_code":"ABC123","verification_uri_complete":"https://nuvio.tv/link?code=ABC123","poll_interval_seconds":2}]"""
        ruta.endsWith("/rpc/poll_tv_login_session") -> 200 to """[{"status":"${if (codigoAprobado) "approved" else "pending"}"}]"""
        ruta.endsWith("/functions/v1/tv-logins-exchange") -> 200 to sesion()
        ruta.endsWith("/rpc/verify_profile_pin") -> 200 to """[{"unlocked":${"\"1234\"" in cuerpo},"retry_after_seconds":0}]"""
        ruta.endsWith("/manifest.json") -> 200 to """{"id":"x${ruta.hashCode()}","version":"1.0.0","name":"Complemento","description":"","resources":[],"types":["movie"],"catalogs":[]}"""
        ruta.startsWith("/rest/v1/") -> 200 to "[]"
        else -> 404 to "{}"
    }

    init {
        servidor.executor = Executors.newCachedThreadPool { Thread(it).apply { isDaemon = true } }
        servidor.createContext("/") { x ->
            val ruta = x.requestURI.toString()
            val cuerpo = x.requestBody.readBytes().decodeToString()
            pedidos += Pedido(ruta, cuerpo)
            val (codigo, texto) = if (caido) 503 to """{"message":"caido"}""" else contestar(ruta, cuerpo)
            x.responseHeaders.add("Content-Type", "application/json")
            val b = texto.toByteArray()
            x.sendResponseHeaders(codigo, if (codigo == 204) -1 else b.size.toLong())
            if (codigo != 204) x.responseBody.use { it.write(b) }
            x.close()
        }
        servidor.start()
    }

    /** Lo que alguien quiso guardar en la cuenta. */
    fun subidas() = pedidos.filter { "/rpc/sync_push" in it.ruta || "/rpc/sync_delete" in it.ruta }
    fun cerrar() = servidor.stop(0)

    companion object {
        const val Usuario = "11111111-2222-3333-4444-555555555555"
        const val Correo = "ana@ejemplo.test"
        const val Contrasena = "la-buena-123"
    }
}

/** Entrar, volver a abrir y salir con los repositorios y el cliente de verdad de Nuvio, contra un servidor de mentira. */
class CuentaNuvioTest {
    private lateinit var nube: NuvioDeMentira
    private val servicios = ServiciosCine()
    private val muestra = com.aio.datos.MotorCineMuestra()
    private val ajustes = AjustesCineNuvio({ muestra }) { servicios }

    @BeforeTest fun empezar() = runBlocking {
        nube = NuvioDeMentira()
        ServerConfigurationRepository.saveCustom(ServerConfiguration(nube.url, "clave-publica", ServerCapabilities(true, true), isCustom = true))
        SupabaseProvider.reset()
        ArranqueCine.preparar()
        assertNotNull(withTimeoutOrNull(20_000) { ArranqueCine.listo.first { it } })
        CuentaNuvio.arrancar()
        assertEquals(EstadoCuenta.SinCuenta(), CuentaNuvio.estado.value)
    }

    @AfterTest fun terminar() = runBlocking {
        nube.caido = false; nube.sesionValida = true
        if (CuentaNuvio.enCuenta) { CuentaNuvio.cerrarSesion(); esperar { it is EstadoCuenta.SinCuenta } }
        SupabaseProvider.reset()
        ServerConfigurationRepository.useOfficial()
        nube.cerrar()
    }

    private suspend fun esperar(ms: Long = 30_000, que: (EstadoCuenta) -> Boolean): EstadoCuenta =
        withTimeoutOrNull(ms) { CuentaNuvio.estado.first(que) } ?: error("Se quedó en ${CuentaNuvio.estado.value}; pidió ${nube.pedidos.map { it.ruta }.takeLast(12)}")
    private suspend fun hasta(que: String, ms: Long = 10_000, si: () -> Boolean) { assertNotNull(withTimeoutOrNull(ms) { while (!si()) delay(50) }, que) }
    private fun alDia(e: EstadoCuenta) = e is EstadoCuenta.Conectada && !e.trayendo
    private suspend fun entrar(): EstadoCuenta.Conectada { CuentaNuvio.entrar(NuvioDeMentira.Correo, NuvioDeMentira.Contrasena); return esperar { alDia(it) || it is EstadoCuenta.SinCuenta } as? EstadoCuenta.Conectada ?: error("${CuentaNuvio.estado.value}") }
    /** Como cerrar AIO y volver a abrirla. */
    private suspend fun reabrir() { SupabaseProvider.reset(); ProfileRepository.clearInMemory(); ProfileRepository.loadCachedProfiles(); CuentaNuvio.arrancar(esperaMs = 5_000) }
    private fun complementos() = AddonRepository.uiState.value.addons.map { it.manifestUrl }
    private fun biblioteca() = LibraryRepository.uiState.value.items.map { it.id }.toSet()

    /** Lo de «sin cuenta» con lo que se compara al salir. */
    private suspend fun ponerLoMio(): String {
        val mio = "${nube.url}/mio/manifest.json"
        complementos().forEach(AddonRepository::removeAddon)
        AddonRepository.addAddon(mio)
        assertEquals(listOf(mio), complementos())
        if ("tt9999999" !in biblioteca()) LibraryRepository.toggleLocalSaved(LibraryItem(id = "tt9999999", type = "movie", name = "Mía", poster = null, banner = null, logo = null, description = null, releaseInfo = null, imdbRating = null, genres = emptyList(), savedAtEpochMs = 1))
        hasta("la biblioteca local se guarda") { "tt9999999" in DesktopStorage.accountFiles().filter { "nuvio_library.p" in it.toString() }.joinToString { it.toFile().readText() } }
        PlayerSettingsRepository.setPreferredAudioLanguage("ja")
        return mio
    }

    private suspend fun comoAntes(mio: String, usuario: String?) {
        hasta("Cine queda listo") { ArranqueCine.listo.value }
        assertFalse(CuentaNuvio.enCuenta); assertFalse(CopiaSinCuenta.existe)
        assertEquals(usuario, AuthStorage.loadAnonymousUserId())
        assertEquals(listOf(mio), complementos())
        hasta("vuelve tu biblioteca") { biblioteca() == setOf("tt9999999") }
        assertEquals("ja", PlayerSettingsRepository.uiState.value.preferredAudioLanguage)
        assertTrue(WatchProgressRepository.uiState.value.entries.none { it.parentMetaId == "tt0000002" }, "sin el avance de la cuenta")
        assertEquals(ArranqueCine.PerfilLocal, ProfileRepository.state.value.activeProfile?.name)
        val guardado = DesktopStorage.accountFiles().joinToString { it.toFile().readText() }
        assertFalse(NuvioDeMentira.Usuario in guardado || NuvioDeMentira.Correo in guardado || "tt0000001" in guardado, "no queda nada de la cuenta en el disco")
    }

    @Test fun entrarReabrirYSalir() = runBlocking {
        val mio = ponerLoMio()
        val usuario = AuthStorage.loadAnonymousUserId()
        ajustes.ponerClaves(ClavesCine(tmdb = "clave-tmdb-de-aio"))
        val bajada = DesktopStorage.rootDir.resolve("downloads").toFile().apply { mkdirs() }.resolve("pelicula.mp4").apply { writeText("video") }

        // contraseña mala: nada cambia
        CuentaNuvio.entrar(NuvioDeMentira.Correo, "mala")
        assertEquals("El correo o la contraseña no son correctos.", (esperar { it is EstadoCuenta.SinCuenta && it.aviso != null } as EstadoCuenta.SinCuenta).aviso)
        assertEquals(listOf(mio), complementos()); assertEquals(usuario, AuthStorage.loadAnonymousUserId()); assertFalse(CopiaSinCuenta.existe)

        // la buena: llega lo de la cuenta y no se sube nada de lo de aquí
        val c = entrar()
        assertEquals(NuvioDeMentira.Correo, c.correo); assertNull(c.aviso)
        assertNull(AuthStorage.loadAnonymousUserId()); assertTrue(CopiaSinCuenta.existe)
        assertEquals("Ana", ProfileRepository.state.value.activeProfile?.name)
        assertEquals(listOf("${nube.url}/cuenta/manifest.json"), complementos())
        assertEquals(setOf("tt0000001"), biblioteca())
        hasta("llega el avance") { WatchProgressRepository.uiState.value.entries.any { it.parentMetaId == "tt0000002" } }
        assertEquals("ja", PlayerSettingsRepository.uiState.value.preferredAudioLanguage, "la cuenta no tiene ajustes de PC: se siguen los de aquí")
        assertEquals("clave-tmdb-de-aio", TmdbSettingsRepository.uiState.value.apiKey, "la clave de AIO sirve en Cine")
        delay(2_500)
        assertEquals(emptyList(), nube.subidas().map { it.ruta }, "nada se sube solo")
        assertTrue(nube.pedidos.none { "clave-tmdb-de-aio" in it.cuerpo })

        // al abrir otra vez sigue la sesión, sin usuario local encima
        reabrir()
        assertEquals(NuvioDeMentira.Correo, (esperar { alDia(it) } as EstadoCuenta.Conectada).correo)
        assertNull(AuthStorage.loadAnonymousUserId())
        assertIs<AuthState.Authenticated>(AuthRepository.state.value).let { assertFalse(it.isAnonymous) }
        assertEquals(setOf("tt0000001"), biblioteca())

        // y lo que cambias sí llega a tu cuenta
        LibraryRepository.toggleLocalSaved(LibraryItem(id = "tt0000003", type = "movie", name = "Nueva", poster = null, banner = null, logo = null, description = null, releaseInfo = null, imdbRating = null, genres = emptyList(), savedAtEpochMs = 2))
        hasta("se guarda en la cuenta") { nube.subidas().any { "sync_push_library_items" in it.ruta && "tt0000003" in it.cuerpo && "tt9999999" !in it.cuerpo } }

        val antes = nube.subidas().size
        CuentaNuvio.cerrarSesion()
        assertNull((esperar { it is EstadoCuenta.SinCuenta } as EstadoCuenta.SinCuenta).aviso)
        comoAntes(mio, usuario)
        assertTrue(bajada.exists(), "las descargas se quedan"); bajada.delete()
        delay(1_500)
        assertEquals(antes, nube.subidas().size, "salir no borra ni sube nada en la cuenta")

        // entrar otra vez en la misma sesión de AIO tampoco sube nada
        entrar(); delay(2_500)
        assertEquals(antes, nube.subidas().size, nube.subidas().drop(antes).joinToString { it.ruta })
    }

    @Test fun laSesionQueVenceVuelveASinCuenta() = runBlocking {
        val mio = ponerLoMio(); val usuario = AuthStorage.loadAnonymousUserId()
        entrar()
        nube.sesionValida = false
        reabrir()
        assertEquals(CuentaNuvio.SesionVencida, (esperar { it is EstadoCuenta.SinCuenta } as EstadoCuenta.SinCuenta).aviso)
        comoAntes(mio, usuario)
        nube.sesionValida = true
        assertNull(entrar().aviso, "y se puede volver a entrar")
    }

    @Test fun sinServidorAlAbrirNoTrabaCine() = runBlocking {
        ponerLoMio(); entrar()
        nube.caido = true
        reabrir()
        assertTrue(ArranqueCine.listo.value); assertTrue(CuentaNuvio.enCuenta)
        esperar { alDia(it) || (it is EstadoCuenta.Conectada && it.aviso != null) }
        assertEquals(listOf("${nube.url}/cuenta/manifest.json"), complementos(), "lo último que llegó")
        nube.caido = false
        hasta("deja de traer") { alDia(CuentaNuvio.estado.value) }
        CuentaNuvio.sincronizar()
        assertNull((esperar { alDia(it) && (it as EstadoCuenta.Conectada).aviso == null } as EstadoCuenta.Conectada).aviso)
    }

    /** El token ya venció y no hay cómo renovarlo todavía: Cine abre con lo guardado y se pone al día cuando el servidor vuelve. */
    @Test fun conElTokenVencidoYSinServidorTampocoSeTraba() = runBlocking {
        ponerLoMio()
        nube.duracion = 3
        entrar()
        nube.caido = true
        delay(4_000)
        reabrir()
        assertTrue(ArranqueCine.listo.value); assertTrue(CuentaNuvio.enCuenta)
        assertEquals(AuthState.Loading, AuthRepository.state.value)
        assertTrue("Sin conexión" in (CuentaNuvio.estado.value as EstadoCuenta.Conectada).aviso!!)
        assertEquals(listOf("${nube.url}/cuenta/manifest.json"), complementos()); assertEquals(setOf("tt0000001"), biblioteca())
        nube.duracion = 3600; nube.caido = false
        esperar(45_000) { alDia(it) && (it as EstadoCuenta.Conectada).let { c -> c.correo != null && c.aviso == null } }
        assertTrue(CopiaSinCuenta.existe)
    }

    @Test fun siNoSeLeenLosPerfilesNoSeTocaLaCuenta() = runBlocking {
        val mio = ponerLoMio(); val usuario = AuthStorage.loadAnonymousUserId()
        nube.fallaPerfiles = true
        CuentaNuvio.entrar(NuvioDeMentira.Correo, NuvioDeMentira.Contrasena)
        assertTrue("perfiles" in (esperar { it is EstadoCuenta.SinCuenta && it.aviso != null } as EstadoCuenta.SinCuenta).aviso!!)
        assertEquals(emptyList(), nube.subidas().map { it.ruta }, "no crea un perfil encima de los que no pudo leer")
        comoAntes(mio, usuario)
    }

    @Test fun conCodigoYVariosPerfiles() = runBlocking {
        ponerLoMio()
        nube.perfiles = """[{"user_id":"u","profile_index":1,"name":"Papá","pin_enabled":true},{"user_id":"u","profile_index":2,"name":"Sofi"},{"user_id":"u","profile_index":3,"name":"Leo","pin_enabled":true}]"""
        var pagina = ""
        CuentaNuvio.entrarConCodigo { pagina = it }
        assertEquals("ABC-123", (esperar { it is EstadoCuenta.ConCodigo } as EstadoCuenta.ConCodigo).codigo)
        CuentaNuvio.cancelarCodigo()
        assertEquals(EstadoCuenta.SinCuenta(), CuentaNuvio.estado.value); assertFalse(CopiaSinCuenta.existe)
        CuentaNuvio.entrarConCodigo { pagina = it }
        esperar { it is EstadoCuenta.ConCodigo }
        assertEquals("https://nuvio.tv/link?code=ABC123", pagina)
        nube.codigoAprobado = true
        esperar { alDia(it) }
        assertEquals("Sofi", ProfileRepository.state.value.activeProfile?.name, "el primero que no pide PIN")
        assertEquals(emptyList(), complementos(), "cada perfil con lo suyo")
        val filas = ajustes.filaCuenta(CuentaNuvio.estado.value, ProfileRepository.state.value.profiles, ProfileRepository.state.value.activeProfile, false).contenido().flatMap { it.filas }
        assertEquals(listOf("Papá", "Sofi", "Leo"), filas.filter { it.clave.startsWith("n:perfil") }.map { it.titulo })
        assertTrue((filas.first { it.titulo == "Sofi" } as FilaMarca).marcada); assertIs<FilaPanel>(filas.first { it.titulo == "Leo" })

        var dijo: String? = "nada"
        CuentaNuvio.usarPerfil(1, "0000") { dijo = it }
        hasta("contesta el PIN") { dijo != "nada" }
        assertEquals("Ese PIN no es correcto.", dijo); assertEquals("Sofi", ProfileRepository.state.value.activeProfile?.name)
        CuentaNuvio.usarPerfil(1, "1234") { dijo = it }
        hasta("abre con el PIN bueno") { dijo == null }
        esperar { alDia(it) }
        assertEquals("Papá", ProfileRepository.state.value.activeProfile?.name)
        assertEquals(listOf("${nube.url}/cuenta/manifest.json"), complementos())
        delay(1_500)
        assertEquals(emptyList(), nube.subidas().map { it.ruta }, "cambiar de perfil no sube nada")
        reabrir(); esperar { alDia(it) }
        assertEquals("Papá", ProfileRepository.state.value.activeProfile?.name, "recuerda el que elegiste")
    }

    @Test fun siTodosPidenPinEsperaAQueElijas() = runBlocking {
        nube.perfiles = """[{"user_id":"u","profile_index":1,"name":"Papá","pin_enabled":true}]"""
        CuentaNuvio.entrar(NuvioDeMentira.Correo, NuvioDeMentira.Contrasena)
        esperar { it is EstadoCuenta.Conectada || it is EstadoCuenta.SinCuenta }
        assertTrue(CuentaNuvio.faltaPerfil); assertTrue(ArranqueCine.listo.value, "Cine no se queda cargando")
        assertTrue(CuentaNuvio.esperandoComplementos(sinNinguno = true), "agregar uno ahora taparía los de la cuenta")
        CuentaNuvio.usarPerfil(1, "1234")
        esperar { alDia(it) && !CuentaNuvio.faltaPerfil }
        assertFalse(CuentaNuvio.esperandoComplementos(sinNinguno = false))
    }

    @Test fun laClaveDeLaCuentaManda() = runBlocking {
        nube.credenciales = """[{"provider":"tmdb","credential_json":{"api_key":"la-de-la-cuenta"}}]"""
        ajustes.ponerClaves(ClavesCine(tmdb = "clave-tmdb-de-aio", mdblist = "clave-mdb-de-aio"))
        entrar()
        assertEquals("la-de-la-cuenta", TmdbSettingsRepository.uiState.value.apiKey)
        assertEquals("clave-mdb-de-aio", com.nuvio.app.features.mdblist.MdbListSettingsRepository.uiState.value.apiKey)
        delay(2_000)
        assertTrue(nube.pedidos.none { "de-aio" in it.cuerpo })
    }

    @Test fun comoAbreCine() {
        fun modo(anonimo: String?, sesion: Boolean, copia: Boolean, servidor: Boolean = true) = CuentaNuvio.modoAlAbrir(anonimo, sesion, copia, servidor)
        assertEquals(ModoAlAbrir.SinCuenta, modo("a", sesion = false, copia = false))
        assertEquals(ModoAlAbrir.SinCuenta, modo("a", sesion = true, copia = true), "se cerró antes de apartar nada")
        assertEquals(ModoAlAbrir.SinCuenta, modo(null, sesion = false, copia = false), "la primera vez")
        assertEquals(ModoAlAbrir.ConCuenta, modo(null, sesion = true, copia = true))
        assertEquals(ModoAlAbrir.ConCuenta, modo(null, sesion = true, copia = false))
        assertEquals(ModoAlAbrir.RecuperarSinCuenta, modo(null, sesion = false, copia = true), "se cerró a la mitad")
        assertEquals(ModoAlAbrir.RecuperarSinCuenta, modo(null, sesion = true, copia = true, servidor = false))
        assertEquals(ModoAlAbrir.SinCuenta, modo(null, sesion = true, copia = false, servidor = false))
    }

    @Test fun losErroresSeEntiendenYNoRepitenLoEscrito() = runBlocking {
        assertEquals(CuentaNuvio.SinInternet, CuentaNuvio.mensajeDe(IOException("ana@ejemplo.test")) { false })
        assertEquals(CuentaNuvio.SinServidor, CuentaNuvio.mensajeDe(IOException("x")) { true })
        assertEquals("No se pudo iniciar sesión. Intenta otra vez.", CuentaNuvio.mensajeDe(IllegalStateException("ana@ejemplo.test")) { true })
        nube.caido = true
        CuentaNuvio.entrar(NuvioDeMentira.Correo, NuvioDeMentira.Contrasena)
        assertEquals(CuentaNuvio.SinServidor, (esperar { it is EstadoCuenta.SinCuenta && it.aviso != null } as EstadoCuenta.SinCuenta).aviso)
        CuentaNuvio.entrar("sin-arroba", "x")
        assertEquals("Escribe tu correo y tu contraseña.", (CuentaNuvio.estado.value as EstadoCuenta.SinCuenta).aviso)
        assertNull(CuentaNuvio.avisoDe(ProfileSyncResult(emptySet())))
        assertTrue("complementos" in CuentaNuvio.avisoDe(ProfileSyncResult(setOf(ProfileSyncStep.Addons)))!!)
    }

    @Test fun lasFilasDeCadaEstado() {
        fun filas(e: EstadoCuenta, p: List<NuvioProfile> = emptyList()) = ajustes.filaCuenta(e, p, p.firstOrNull(), false)
        fun FilaPanel.todas() = contenido().flatMap { it.filas }
        val sin = filas(EstadoCuenta.SinCuenta("Motivo"))
        assertEquals("Sin cuenta", sin.valor)
        assertEquals("Motivo", (sin.todas().first { it.clave == "n:aviso" } as FilaDato).explicacion)
        assertTrue(sin.todas().filterIsInstance<FilaCampo>().first { it.clave == "n:contrasena" }.contrasena)
        assertFalse(sin.todas().first { it.clave == "n:entrar" }.activa, "sin escribir nada")
        assertEquals("Iniciando…", filas(EstadoCuenta.Ocupada()).valor)
        assertEquals("No disponible aquí", filas(EstadoCuenta.NoDisponible).valor)
        val con = filas(EstadoCuenta.Conectada("ana@ejemplo.test"), listOf(NuvioProfile(profileIndex = 1, name = "Ana")))
        assertEquals("Conectada (ana@ejemplo.test)", con.valor)
        assertNotNull((con.todas().first { it.clave == "n:salir" } as FilaBoton).confirmar)
        for (e in listOf(EstadoCuenta.SinCuenta("x"), EstadoCuenta.Conectada("a"), EstadoCuenta.ConCodigo("ABC-123", "u"))) filas(e).todas().let { l -> assertEquals(l.size, l.map { it.clave }.toSet().size) }
    }
}
