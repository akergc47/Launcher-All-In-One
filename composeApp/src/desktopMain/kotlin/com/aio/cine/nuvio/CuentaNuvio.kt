package com.aio.cine.nuvio

import com.nuvio.app.core.auth.AuthRepository
import com.nuvio.app.core.auth.AuthState
import com.nuvio.app.core.auth.AuthStorage
import com.nuvio.app.core.auth.DeviceLinkAuthFailure
import com.nuvio.app.core.auth.DeviceLinkAuthRepository
import com.nuvio.app.core.auth.DeviceLinkAuthState
import com.nuvio.app.core.auth.KEY_HAD_ACCOUNT_SESSION
import com.nuvio.app.core.auth.findCause
import com.nuvio.app.core.network.NetworkStatusRepository
import com.nuvio.app.core.network.ServerConfigurationRepository
import com.nuvio.app.core.network.SupabaseProvider
import com.nuvio.app.core.storage.LocalAccountDataCleaner
import com.nuvio.app.core.sync.ProfileSyncResult
import com.nuvio.app.core.sync.ProfileSyncStep
import com.nuvio.app.core.sync.SyncManager
import com.nuvio.app.features.profiles.NuvioProfile
import com.nuvio.app.features.profiles.ProfileRepository
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.exception.AuthErrorCode
import io.github.jan.supabase.auth.exception.AuthRestException
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.exceptions.RestException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException

/** En qué va la cuenta de Nuvio de Cine. */
internal sealed interface EstadoCuenta {
    /** Esta compilación no trae el servidor de Nuvio: solo sin cuenta. */
    data object NoDisponible : EstadoCuenta
    /** [aviso]: por qué no se pudo entrar o por qué se salió. */
    data class SinCuenta(val aviso: String? = null) : EstadoCuenta
    /** Entrando, saliendo o cambiando de perfil. */
    data class Ocupada(val que: String = "Iniciando…") : EstadoCuenta
    data class ConCodigo(val codigo: String, val direccion: String, val terminando: Boolean = false) : EstadoCuenta
    /** [correo] null: guardada pero aún sin poder preguntarle al servidor. [trayendo]: llegan complementos, ajustes, biblioteca y avance. */
    data class Conectada(val correo: String?, val trayendo: Boolean = false, val aviso: String? = null) : EstadoCuenta
}

/** Cómo empieza Cine al abrir AIO. */
internal enum class ModoAlAbrir { SinCuenta, RecuperarSinCuenta, ConCuenta }

/**
 * La cuenta de Nuvio en Cine (uso personal). Entrar, salir y sincronizar lo hace Nuvio (AuthRepository, DeviceLinkAuthRepository,
 * SyncManager); aquí se decide el orden y se aparta lo de «sin cuenta» ([CopiaSinCuenta]) para devolverlo al salir. Nada se borra
 * hasta que el servidor acepta la sesión, y nunca se escriben el correo, la contraseña ni la sesión en registros.
 */
internal object CuentaNuvio {
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    /** Una sola cosa a la vez: arrancar, entrar, salir o cambiar de perfil. */
    private val turno = Mutex()
    private val _estado = MutableStateFlow<EstadoCuenta>(EstadoCuenta.SinCuenta())
    val estado: StateFlow<EstadoCuenta> = _estado

    /** Lo que se ve en Cine es de la cuenta. */
    @Volatile var enCuenta = false
        private set
    /** Ya se eligió perfil: hasta entonces no se sincroniza. */
    @Volatile private var perfilAbierto = false
    /** Se abrió con lo guardado: falta preguntarle al servidor. */
    @Volatile private var faltaTraer = false
    private var intento: Job? = null
    private var traida: Job? = null
    private var vigia: Job? = null

    val hayServidor: Boolean get() = ServerConfigurationRepository.active.value.let { it.backendUrl.isNotBlank() && it.publishableKey.isNotBlank() }

    // ───────────── Al abrir AIO ─────────────

    fun modoAlAbrir(anonimo: String? = AuthStorage.loadAnonymousUserId(), conSesion: Boolean = AuthStorage.loadFlag(KEY_HAD_ACCOUNT_SESSION), copia: Boolean = CopiaSinCuenta.existe, servidor: Boolean = hayServidor): ModoAlAbrir = when {
        anonimo != null -> ModoAlAbrir.SinCuenta
        conSesion && servidor -> ModoAlAbrir.ConCuenta
        copia -> ModoAlAbrir.RecuperarSinCuenta
        else -> ModoAlAbrir.SinCuenta
    }

    /** Se sabe antes de empezar (lo necesitan las claves de Configuración › Cuentas). */
    fun leerModo() {
        enCuenta = modoAlAbrir() == ModoAlAbrir.ConCuenta
        if (!hayServidor) _estado.value = EstadoCuenta.NoDisponible
    }

    /** Deja Cine listo: con la cuenta guardada, si la hay; si no, sin cuenta como siempre. */
    suspend fun arrancar(esperaMs: Long = 6_000) = try {
        turno.withLock {
            val modo = modoAlAbrir()
            enCuenta = modo == ModoAlAbrir.ConCuenta
            perfilAbierto = false
            if (modo == ModoAlAbrir.ConCuenta) conLaGuardada(esperaMs) else {
                if (modo == ModoAlAbrir.RecuperarSinCuenta) CopiaSinCuenta.restaurar()
                sinCuenta(null)
            }
        }
    } finally {
        if (vigia == null) vigia = alcance.launch { vigilar() }
    }

    private suspend fun conLaGuardada(esperaMs: Long) {
        _estado.value = EstadoCuenta.Ocupada("Abriendo tu cuenta…")
        AuthRepository.reinitialize()
        when (val s = sesion(esperaMs)) {
            AuthState.Unauthenticated -> return volver(SesionVencida)
            is AuthState.Authenticated -> {
                ProfileRepository.ensureLoaded(s.userId)
                if (ProfileRepository.state.value.profiles.isNotEmpty() || traerPerfiles() == null) {
                    val p = perfilDeEntrada()
                    if (p != null) { abrir(p.profileIndex); return }
                    faltaTraer = false; _estado.value = EstadoCuenta.Conectada(s.email); return
                }
                if (AuthRepository.state.value == AuthState.Unauthenticated) return volver(SesionVencida)
            }
            AuthState.Loading -> {}
        }
        // sin internet (o el servidor no contesta): Cine abre con lo que ya se había bajado y vigilar() lo pone al día después
        faltaTraer = true
        ProfileRepository.state.value.activeProfile?.let { abrir(it.profileIndex, traer = false) }
        _estado.value = EstadoCuenta.Conectada(null, aviso = "Sin conexión con Nuvio: se ve lo último que llegó. Se pone al día solo.")
    }

    /** La sesión que caduca o se cierra desde otro lado, y la que por fin contesta. */
    private suspend fun vigilar() {
        AuthRepository.state.collect {
            if (!enCuenta) return@collect
            turno.withLock {
                if (!enCuenta) return@withLock
                when (val s = AuthRepository.state.value) {
                    AuthState.Unauthenticated -> volver(SesionVencida)
                    is AuthState.Authenticated -> if (faltaTraer && !s.isAnonymous) {
                        val antes = ProfileRepository.state.value.activeProfile?.profileIndex.takeIf { perfilAbierto }
                        ProfileRepository.ensureLoaded(s.userId)
                        if (traerPerfiles() == null) {
                            val p = perfilDeEntrada()?.profileIndex
                            when {
                                p == null -> { faltaTraer = false; _estado.value = EstadoCuenta.Conectada(s.email) }
                                p == antes -> traer()
                                else -> abrir(p)
                            }
                        } else if (AuthRepository.state.value == AuthState.Unauthenticated) volver(SesionVencida)
                        else _estado.value = EstadoCuenta.Conectada(s.email, aviso = "No se pudieron leer tus perfiles. Presiona Sincronizar para intentar otra vez.")
                    }
                    AuthState.Loading -> {}
                }
            }
        }
    }

    // ───────────── Entrar ─────────────

    fun entrar(correo: String, contrasena: String) {
        if (enCuenta || _estado.value !is EstadoCuenta.SinCuenta) return
        if (!correo.contains('@') || contrasena.isEmpty()) { _estado.value = EstadoCuenta.SinCuenta("Escribe tu correo y tu contraseña."); return }
        _estado.value = EstadoCuenta.Ocupada()
        intento = alcance.launch {
            ArranqueCine.listo.first { it }
            AuthRepository.signInWithEmail(correo.trim(), contrasena).fold(
                onSuccess = { pasarACuenta() },
                onFailure = { _estado.value = EstadoCuenta.SinCuenta(mensajeDe(it) { NetworkStatusRepository.probePublicInternet() }) },
            )
            AuthRepository.clearError()
        }
    }

    /** Con un código, desde el teléfono o la PC (nuvio.tv/link). */
    fun entrarConCodigo(alTener: (String) -> Unit = {}) {
        if (enCuenta || _estado.value !is EstadoCuenta.SinCuenta) return
        _estado.value = EstadoCuenta.Ocupada("Pidiendo el código…")
        intento = alcance.launch {
            ArranqueCine.listo.first { it }
            val auth = SupabaseProvider.client.auth
            val anterior = (auth.sessionStatus.value as? SessionStatus.Authenticated)?.session?.accessToken
            DeviceLinkAuthRepository.cancel()
            DeviceLinkAuthRepository.start()
            var abierto = false
            val fallo = combine(DeviceLinkAuthRepository.state, auth.sessionStatus, ::Pair).first { (d, s) ->
                if (d is DeviceLinkAuthState.Waiting) {
                    _estado.value = EstadoCuenta.ConCodigo(d.code, d.verificationUrl, d.isCompleting)
                    if (!abierto) { abierto = true; alTener(d.verificationUrl) }
                }
                d is DeviceLinkAuthState.Failed || (d is DeviceLinkAuthState.Waiting && d.isCompleting && s is SessionStatus.Authenticated && s.session.accessToken != anterior)
            }.first as? DeviceLinkAuthState.Failed
            DeviceLinkAuthRepository.cancel()
            if (fallo == null) pasarACuenta() else _estado.value = EstadoCuenta.SinCuenta(
                when (fallo.reason) {
                    DeviceLinkAuthFailure.Expired -> "El código venció. Pide otro."
                    DeviceLinkAuthFailure.Start -> if (NetworkStatusRepository.probePublicInternet()) SinServidor else SinInternet
                    DeviceLinkAuthFailure.Complete -> "Nuvio no completó el inicio con código. Pide otro o entra con tu correo."
                },
            )
        }
    }

    fun cancelarCodigo() {
        val e = _estado.value
        if (e !is EstadoCuenta.ConCodigo || e.terminando) return
        intento?.cancel()
        DeviceLinkAuthRepository.cancel()
        _estado.value = EstadoCuenta.SinCuenta()
    }

    /** El servidor ya aceptó la sesión: se aparta lo de este equipo y se abre lo de la cuenta. Si algo falla, todo queda como estaba. */
    private suspend fun pasarACuenta() = withContext(NonCancellable) {
        turno.withLock {
            _estado.value = EstadoCuenta.Ocupada()
            try { CopiaSinCuenta.guardar() } catch (e: Exception) {
                runCatching { SupabaseProvider.client.auth.clearSession() }
                _estado.value = EstadoCuenta.SinCuenta("No se pudo apartar lo que tienes sin cuenta (¿disco lleno?). No se cambió nada.")
                return@withLock
            }
            ArranqueCine.poner(false)
            val error = runCatching {
                LocalAccountDataCleaner.wipe()
                // lo que Nuvio tuviera por subir (espera medio segundo) se descarta mientras aún es «sin cuenta»
                delay(800)
                enCuenta = true
                AuthRepository.reinitialize()
                val s = sesion(20_000) as? AuthState.Authenticated ?: return@runCatching "Nuvio aceptó tus datos, pero no abrió la sesión. Intenta otra vez."
                ProfileRepository.ensureLoaded(s.userId)
                traerPerfiles()?.let { return@runCatching it }
                perfilDeEntrada()?.let { abrir(it.profileIndex) } ?: run { ArranqueCine.poner(true); _estado.value = EstadoCuenta.Conectada(s.email) }
                null
            }.getOrElse { "No se pudo abrir tu cuenta. Intenta otra vez." }
            if (error != null) { runCatching { AuthRepository.signOut() }; volver(error) }
        }
    }

    /** Lee los perfiles de la cuenta (y crea «Sala» si de verdad no tiene ninguno). null: bien. */
    private suspend fun traerPerfiles(): String? {
        // «no se pudo leer» no es «no tiene»: crear uno entonces taparía los de la cuenta
        if (!ProfileRepository.pullProfiles()) return "No se pudieron leer los perfiles de tu cuenta. Intenta otra vez."
        if (ProfileRepository.state.value.profiles.isEmpty()) ProfileRepository.createProfile(name = ArranqueCine.PerfilLocal, avatarColorHex = ArranqueCine.ColorPerfil)
        return if (ProfileRepository.state.value.profiles.isEmpty()) "No se pudo crear un perfil en tu cuenta. Intenta otra vez." else null
    }

    /** El que se abre sin preguntar: el último que elegiste aquí o el primero sin PIN. null: todos piden PIN. */
    private fun perfilDeEntrada(): NuvioProfile? = ProfileRepository.state.value.let { elegirPerfil(it.profiles, it.activeProfile, it.hasEverSelectedProfile) }

    internal fun elegirPerfil(perfiles: List<NuvioProfile>, activo: NuvioProfile?, yaElegido: Boolean): NuvioProfile? =
        activo?.takeIf { yaElegido || !it.pinEnabled } ?: perfiles.firstOrNull { !it.pinEnabled }

    private suspend fun sesion(ms: Long): AuthState = withTimeoutOrNull(ms) { AuthRepository.state.first { it != AuthState.Loading } } ?: AuthRepository.state.value

    // ───────────── Con la cuenta ─────────────

    private suspend fun abrir(perfil: Int, traer: Boolean = true) {
        ArranqueCine.poner(false)
        detenerTraida()
        CopiaSinCuenta.sembrarAjustes(perfil)
        ArranqueCine.abrirPerfil(perfil, conCuenta = true)
        perfilAbierto = true
        ArranqueCine.poner(true)
        if (traer) traer()
    }

    /** Complementos, ajustes, biblioteca, avance, colecciones y catálogos; después, lo nuevo cada 15 minutos. */
    private fun traer() {
        val s = AuthRepository.state.value as? AuthState.Authenticated ?: return
        val perfil = ProfileRepository.activeProfileId
        faltaTraer = false
        _estado.value = EstadoCuenta.Conectada(s.email, trayendo = true)
        traida?.cancel()
        traida = alcance.launch {
            val fin = CompletableDeferred<ProfileSyncResult>()
            SyncManager.pullAllForProfile(perfil) { fin.complete(it) }
            val r = withTimeoutOrNull(90_000) { fin.await() }
            if (!enCuenta || ProfileRepository.activeProfileId != perfil) return@launch
            SyncManager.startPeriodicNuvioSyncPull(perfil)
            _estado.value = EstadoCuenta.Conectada(s.email, aviso = avisoDe(r))
        }
    }

    private fun detenerTraida() {
        traida?.cancel()
        SyncManager.cancelAccountSync()
    }

    /** Vuelve a pedir todo a la cuenta. */
    fun sincronizar() {
        if (!enCuenta) return
        alcance.launch {
            turno.withLock {
                if (!enCuenta) return@withLock
                if (AuthRepository.state.value !is AuthState.Authenticated) { NetworkStatusRepository.requestRefresh(force = true); return@withLock }
                val fallo = traerPerfiles()
                val p = perfilDeEntrada()?.profileIndex
                when {
                    fallo != null -> _estado.value = EstadoCuenta.Conectada((AuthRepository.state.value as? AuthState.Authenticated)?.email, aviso = fallo)
                    p == null -> {}
                    perfilAbierto && p == ProfileRepository.activeProfileId -> traer()
                    else -> abrir(p)
                }
            }
        }
    }

    /** Cambia de perfil. [alTerminar] recibe null o por qué no se pudo. */
    fun usarPerfil(indice: Int, pin: String = "", alTerminar: (String?) -> Unit = {}) {
        val p = ProfileRepository.state.value.profiles.firstOrNull { it.profileIndex == indice } ?: return
        if (!enCuenta) return
        alcance.launch {
            if (p.pinEnabled) {
                val r = ProfileRepository.verifyPin(indice, pin)
                if (!r.unlocked) { alTerminar(if (r.retryAfterSeconds > 0) "Demasiados intentos: espera ${r.retryAfterSeconds} segundos." else "Ese PIN no es correcto."); return@launch }
            }
            turno.withLock {
                if (enCuenta && !(perfilAbierto && ProfileRepository.activeProfileId == indice)) {
                    _estado.value = EstadoCuenta.Ocupada("Abriendo el perfil…")
                    abrir(indice)
                }
            }
            alTerminar(null)
        }
    }

    /** Con la cuenta abierta pero sin perfil: todos piden PIN. */
    val faltaPerfil: Boolean get() = enCuenta && !perfilAbierto && ProfileRepository.state.value.profiles.isNotEmpty()

    /**
     * Todavía no se sabe qué complementos tiene la cuenta. Agregar uno ahora subiría una lista con solo ese y borraría los demás de la
     * cuenta: hay que esperar.
     */
    fun esperandoComplementos(sinNinguno: Boolean): Boolean {
        if (!enCuenta) return false
        val c = _estado.value as? EstadoCuenta.Conectada ?: return true
        return !perfilAbierto || c.trayendo || (sinNinguno && c.aviso != null)
    }

    // ───────────── Salir ─────────────

    fun cerrarSesion(alTerminar: () -> Unit = {}) {
        if (!enCuenta) return
        _estado.value = EstadoCuenta.Ocupada("Cerrando sesión…")
        alcance.launch {
            turno.withLock {
                if (!enCuenta) return@withLock
                ArranqueCine.poner(false)
                // sin internet el servidor no se entera, pero la sesión se borra de este equipo igual
                runCatching { AuthRepository.signOut() }
                volver(null)
            }
            alTerminar()
        }
    }

    /** Sin la cuenta (Nuvio ya borró lo suyo): vuelve lo que había antes de entrar. */
    private suspend fun volver(aviso: String?) {
        ArranqueCine.poner(false)
        enCuenta = false
        perfilAbierto = false
        faltaTraer = false
        detenerTraida()
        if (CopiaSinCuenta.existe) runCatching { CopiaSinCuenta.restaurar() }
        sinCuenta(aviso)
    }

    private suspend fun sinCuenta(aviso: String?) {
        if (AuthStorage.loadAnonymousUserId() == null) AuthRepository.signInAnonymously()
        AuthRepository.reinitialize()
        AuthRepository.clearError()
        AuthRepository.state.value.let { it as? AuthState.Authenticated }?.let { ProfileRepository.ensureLoaded(it.userId) }
        if (ProfileRepository.state.value.profiles.isEmpty()) ProfileRepository.createProfile(name = ArranqueCine.PerfilLocal, avatarColorHex = ArranqueCine.ColorPerfil)
        val perfil = ProfileRepository.state.value.let { it.activeProfile ?: it.profiles.firstOrNull() }
        ArranqueCine.abrirPerfil(perfil?.profileIndex, conCuenta = false)
        _estado.value = if (hayServidor) EstadoCuenta.SinCuenta(aviso) else EstadoCuenta.NoDisponible
        ArranqueCine.poner(true)
    }

    // ───────────── Lo que se dice ─────────────

    const val SinInternet = "No hay internet. Revisa tu conexión e intenta otra vez."
    const val SinServidor = "El servidor de Nuvio no responde. Intenta más tarde."
    const val SesionVencida = "Tu sesión de Nuvio venció o se cerró desde otro lado. Vuelve a entrar; mientras, Cine usa lo que tenías sin cuenta."

    /** Por qué no se pudo entrar, sin nada de lo que mandó el usuario ni lo que contestó el servidor. */
    suspend fun mensajeDe(e: Throwable, hayInternet: suspend () -> Boolean): String {
        val r = e.findCause<RestException>()
        val a = r as? AuthRestException
        return when {
            a?.errorCode == AuthErrorCode.InvalidCredentials || r?.description.orEmpty().contains("invalid login credentials", true) -> "El correo o la contraseña no son correctos."
            a?.errorCode == AuthErrorCode.EmailNotConfirmed -> "Falta confirmar tu correo: abre el mensaje que te mandó Nuvio."
            a?.errorCode == AuthErrorCode.UserBanned -> "Nuvio tiene bloqueada esta cuenta."
            r?.statusCode == 429 -> "Demasiados intentos. Espera unos minutos."
            r != null && r.statusCode >= 500 -> SinServidor
            r != null -> "Nuvio no aceptó el inicio de sesión (código ${r.statusCode})."
            e.findCause<IOException>() != null -> if (hayInternet()) SinServidor else SinInternet
            else -> "No se pudo iniciar sesión. Intenta otra vez."
        }
    }

    internal fun avisoDe(r: ProfileSyncResult?): String? {
        if (r == null) return "Nuvio tarda en contestar: puede faltar algo. Presiona Sincronizar para intentar otra vez."
        val falta = r.failedSteps.map {
            when (it) {
                ProfileSyncStep.Addons -> "complementos"
                ProfileSyncStep.Plugins -> "plugins"
                ProfileSyncStep.ProfileSettings -> "ajustes"
                ProfileSyncStep.ProviderCredentials -> "claves"
                ProfileSyncStep.Library -> "biblioteca"
                ProfileSyncStep.ActiveWatchSource -> "avance y vistos"
                ProfileSyncStep.Collections -> "colecciones"
                ProfileSyncStep.HomeCatalogSettings -> "catálogos"
                ProfileSyncStep.MediaServers -> "servidores de video"
            }
        }
        return if (falta.isEmpty()) null else "No se pudo traer: ${falta.joinToString(", ")}. Presiona Sincronizar para intentar otra vez."
    }
}
