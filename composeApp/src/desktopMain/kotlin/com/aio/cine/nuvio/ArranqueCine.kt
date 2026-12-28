package com.aio.cine.nuvio

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import coil3.ImageLoader
import coil3.annotation.ExperimentalCoilApi
import coil3.compose.setSingletonImageLoaderFactory
import coil3.request.CachePolicy
import coil3.request.crossfade
import coil3.svg.SvgDecoder
import com.nuvio.app.core.auth.AuthRepository
import com.nuvio.app.core.auth.AuthState
import com.nuvio.app.core.auth.AuthStorage
import com.nuvio.app.core.network.NetworkStatusRepository
import com.nuvio.app.core.poster.CustomPosterFallbackInterceptor
import com.nuvio.app.core.ui.CardDepthStyleRepository
import com.nuvio.app.core.ui.LocalCardDepthStyleUiState
import com.nuvio.app.core.ui.LocalPosterCardStyleUiState
import com.nuvio.app.core.ui.NuvioTheme
import com.nuvio.app.core.ui.PosterCardStyleRepository
import com.nuvio.app.core.ui.addPlatformDecoders
import com.nuvio.app.core.ui.configurePlatformImageLoader
import com.nuvio.app.core.ui.desktopUiScaleForWindow
import com.nuvio.app.core.ui.platformProvidesImageLoader
import com.nuvio.app.features.addons.AddonRepository
import com.nuvio.app.features.addons.enabledAddons
import com.nuvio.app.features.addons.isWaitingForFirstEnabledManifest
import com.nuvio.app.features.collection.CollectionRepository
import com.nuvio.app.features.home.HomeCatalogSettingsRepository
import com.nuvio.app.features.home.HomeRepository
import com.nuvio.app.features.home.buildAddonCatalogRefreshSignature
import com.nuvio.app.features.home.buildHomeCatalogDefinitions
import com.nuvio.app.features.library.LibrarySourceMode
import com.nuvio.app.features.profiles.ProfileRepository
import com.nuvio.app.features.servers.ServerRepository
import com.nuvio.app.features.servers.plex.PlexArtworkInterceptor
import com.nuvio.app.features.servers.silo.SiloArtworkInterceptor
import com.nuvio.app.features.settings.ThemeSettingsRepository
import com.nuvio.app.features.tracking.TrackingSettingsRepository
import com.nuvio.app.warmProfileBoundRepositories
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Arranque de Nuvio para Cine, sin cuenta: un usuario local (el «continuar sin cuenta» de Nuvio), un perfil local
 * («Sala») elegido sin preguntar, los repositorios del perfil y los catálogos del Inicio. No se arranca membresía,
 * Watch Party ni sincronización con la cuenta de Nuvio; Simkl no se usa como origen de la biblioteca.
 */
internal object ArranqueCine {
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _listo = MutableStateFlow(false)
    val listo: StateFlow<Boolean> = _listo
    /** Ya se empezó a preparar (en el hilo de la interfaz). */
    var empezado = false
        private set
    private var conCatalogos = false

    const val PerfilLocal = "Sala"

    /**
     * El perfil y los repositorios (la biblioteca, lo visto, las claves). No al abrir AIO: al entrar a Cine o a Configuración o, si no,
     * a los segundos de haber abierto, cuando ya nada más compite.
     */
    fun preparar() {
        if (empezado) return
        empezado = true
        com.nuvio.app.features.plugins.configureDesktopQuickJsLibrary()
        ProfileRepository.loadCachedProfiles()
        com.nuvio.app.features.autosync.AutoSyncPreferencesDesktop.initialize()
        com.nuvio.app.features.discordrpc.DiscordPresenceManager.start()
        alcance.launch {
            runCatching {
                if (AuthStorage.loadAnonymousUserId() == null) AuthRepository.signInAnonymously()
                AuthRepository.initialize()
                NetworkStatusRepository.ensureStarted()
                val usuario = (AuthRepository.state.value as? AuthState.Authenticated)?.userId
                if (usuario != null) {
                    ProfileRepository.ensureLoaded(usuario)
                    if (ProfileRepository.state.value.profiles.isEmpty()) {
                        ProfileRepository.createProfile(name = PerfilLocal, avatarColorHex = "#E5484D")
                    }
                }
                val perfil = ProfileRepository.state.value.activeProfile ?: ProfileRepository.state.value.profiles.firstOrNull()
                perfil?.let { ProfileRepository.switchToProfile(it.profileIndex) }
                warmProfileBoundRepositories()
                EleccionNuvio.deFabrica()
                ServerRepository.ensureLoaded()
                // sin Simkl: si venía de Nuvio con la biblioteca de Simkl, vuelve a la local
                TrackingSettingsRepository.ensureLoaded()
                if (TrackingSettingsRepository.uiState.value.librarySourceMode == LibrarySourceMode.SIMKL) {
                    TrackingSettingsRepository.setLibrarySourceMode(LibrarySourceMode.LOCAL)
                }
            }
            _listo.value = true
        }
    }

    /** Los catálogos del Inicio de Cine (van a internet): solo cuando se van a ver. */
    fun catalogos() {
        if (conCatalogos) return
        conCatalogos = true
        alcance.launch {
            listo.first { it }
            // las filas de tus colecciones en el Inicio siguen a lo que importes o quites
            launch { CollectionRepository.initialize(); CollectionRepository.collections.collectLatest { HomeCatalogSettingsRepository.syncCollections(it) } }
            // los catálogos del Inicio siguen a los complementos (como MainAppContent)
            AddonRepository.uiState
                .map { buildAddonCatalogRefreshSignature(it.addons) }
                .distinctUntilChanged()
                .collectLatest {
                    val activos = AddonRepository.uiState.value.addons.enabledAddons()
                    if (activos.isWaitingForFirstEnabledManifest()) return@collectLatest
                    val definiciones = withContext(Dispatchers.Default) { buildHomeCatalogDefinitions(activos) }
                    HomeCatalogSettingsRepository.syncCatalogs(activos, definiciones)
                    HomeRepository.refresh(activos, definitions = definiciones)
                }
        }
    }
}

/**
 * Lo que necesita lo que dibuja Nuvio dentro de AIO (el reproductor y sus diálogos): la densidad de la ventana, el
 * tema de Nuvio y el cargador de imágenes. A diferencia de AppEnvironment de Nuvio, no arranca su propio control ni
 * sus atajos de teclado (los de AIO mandan).
 */
@OptIn(ExperimentalCoilApi::class)
@Composable
internal fun EntornoNuvio(contenido: @Composable () -> Unit) {
    val densidad = com.aio.cine.LocalDensidadVentana.current ?: LocalDensity.current
    CompositionLocalProvider(LocalDensity provides densidad) {
        if (!platformProvidesImageLoader) {
            setSingletonImageLoaderFactory { context ->
                ImageLoader.Builder(context)
                    .crossfade(true)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .components {
                        add(CustomPosterFallbackInterceptor())
                        add(PlexArtworkInterceptor())
                        add(SiloArtworkInterceptor())
                        addPlatformDecoders()
                        add(SvgDecoder.Factory())
                        add(coil3.network.ktor3.KtorNetworkFetcherFactory(cacheStrategy = { coil3.network.cachecontrol.CacheControlCacheStrategy() }))
                    }
                    .configurePlatformImageLoader()
                    .build()
            }
        }
        val tema by remember { ThemeSettingsRepository.ensureLoaded(); ThemeSettingsRepository.selectedTheme }.collectAsState()
        val amoled by ThemeSettingsRepository.amoledEnabled.collectAsState()
        val colores by ThemeSettingsRepository.customThemeColors.collectAsState()
        val poster by remember { PosterCardStyleRepository.ensureLoaded(); PosterCardStyleRepository.uiState }.collectAsState()
        val profundidad by remember { CardDepthStyleRepository.ensureLoaded(); CardDepthStyleRepository.uiState }.collectAsState()
        BoxWithConstraints(Modifier.fillMaxSize()) {
            NuvioTheme(appTheme = tema, amoled = amoled, customThemeColors = colores, desktopUiScale = desktopUiScaleForWindow(maxWidth.value, maxHeight.value)) {
                CompositionLocalProvider(
                    LocalPosterCardStyleUiState provides poster,
                    LocalCardDepthStyleUiState provides profundidad,
                ) { contenido() }
            }
        }
    }
}
