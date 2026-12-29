package com.aio.cine.nuvio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.aio.cine.reproductor.idiomasOfrecidos
import com.aio.cine.reproductor.nombreIdioma
import com.aio.cine.reproductor.BotonReproductor
import com.aio.cine.reproductor.DatosReproductor
import com.aio.cine.reproductor.LugarImagenEnImagen
import com.aio.sistema.FrecuenciaPantalla
import com.aio.cine.ClavesCine
import com.aio.cine.FilaBoton
import com.aio.cine.FilaCampo
import com.aio.cine.FilaCineAjuste
import com.aio.cine.FilaDato
import com.aio.cine.FilaElemento
import com.aio.cine.FilaInterruptor
import com.aio.cine.FilaIr
import com.aio.cine.FilaMarca
import com.aio.cine.FilaOpciones
import com.aio.cine.FilaPanel
import com.aio.cine.FilaTexto
import com.aio.cine.FilaVarias
import com.aio.cine.GrupoCineAjustes
import com.aio.cine.PaginaCine
import com.aio.cine.ServiciosCine
import com.aio.cine.TonoFila
import com.nuvio.app.core.poster.CustomPosterScreen
import com.nuvio.app.core.poster.CustomPosterUrlRepository
import com.nuvio.app.core.sync.ProviderCredentialIds
import com.nuvio.app.core.sync.ProviderCredentialSync
import com.nuvio.app.features.addons.AddonRepository
import com.nuvio.app.features.audiosync.AudioSamplingMode
import com.nuvio.app.features.audiosync.AudioSyncSettings
import com.nuvio.app.features.audiosync.SubtitleSyncStatus
import com.nuvio.app.features.audiosync.ensureAudioSyncInitialized
import com.nuvio.app.features.autosync.AutoSyncPreferencesRepository
import com.nuvio.app.features.debrid.DebridDeviceAuthorizationTokenResult
import com.nuvio.app.features.debrid.DebridProviderApis
import com.nuvio.app.features.debrid.DebridProviders
import com.nuvio.app.features.debrid.DebridSettingsRepository
import com.nuvio.app.features.debrid.DebridStreamAudioChannel
import com.nuvio.app.features.debrid.DebridStreamAudioTag
import com.nuvio.app.features.debrid.DebridStreamEncode
import com.nuvio.app.features.debrid.DebridStreamLanguage
import com.nuvio.app.features.debrid.DebridStreamPreferences
import com.nuvio.app.features.debrid.DebridStreamQuality
import com.nuvio.app.features.debrid.DebridStreamResolution
import com.nuvio.app.features.debrid.DebridStreamSortMode
import com.nuvio.app.features.debrid.DebridStreamVisualTag
import com.nuvio.app.features.debrid.PremiumizeConfig
import com.nuvio.app.features.details.MetaScreenSectionKey
import com.nuvio.app.features.details.MetaScreenSettingsRepository
import com.nuvio.app.features.home.HomeCatalogSettingsRepository
import com.nuvio.app.features.library.LibrarySourceMode
import com.nuvio.app.features.mdblist.MdbListMetadataService
import com.nuvio.app.features.mdblist.MdbListSettingsRepository
import com.nuvio.app.features.mdblist.MdbListTracker
import com.nuvio.app.features.p2p.P2pCacheSize
import com.nuvio.app.features.p2p.P2pSettingsRepository
import com.nuvio.app.features.p2p.P2pStreamingEngine
import com.nuvio.app.features.p2p.P2pTorrentProfile
import com.nuvio.app.features.player.AudioLanguageOption
import com.nuvio.app.features.player.MAX_STILL_WATCHING_EPISODE_THRESHOLD
import com.nuvio.app.features.player.MIN_STILL_WATCHING_EPISODE_THRESHOLD
import com.nuvio.app.features.player.PlayerSettingsRepository
import com.nuvio.app.features.player.PlayerSettingsUiState
import com.nuvio.app.features.player.SOURCE_FALLBACK_MAX_SOURCES_RANGE
import com.nuvio.app.features.player.STREAM_AUTO_PLAY_TIMEOUT_VALUES
import com.nuvio.app.features.player.SubtitleColorSwatches
import com.nuvio.app.features.player.SubtitleFonts
import com.nuvio.app.features.player.SubtitleLanguageOption
import com.nuvio.app.features.player.SubtitleStyleState
import com.nuvio.app.features.player.skip.AutoSkipSegmentType
import com.nuvio.app.features.player.skip.NextEpisodeThresholdMode
import com.nuvio.app.features.player.resetAppearance
import com.nuvio.app.features.player.subtitleFontSizeRangeSp
import com.nuvio.app.features.player.subtitleOutlineWidthRange
import com.nuvio.app.features.plugins.PluginRepository
import com.nuvio.app.features.profiles.NuvioProfile
import com.nuvio.app.features.profiles.ProfileRepository
import com.nuvio.app.features.search.SearchHistoryRepository
import com.nuvio.app.features.settings.DesktopRendererSettings
import com.nuvio.app.features.streams.StreamAutoPlayMode
import com.nuvio.app.features.streams.StreamAutoPlaySource
import com.nuvio.app.features.streams.StreamBadgeSettingsRepository
import com.nuvio.app.features.tmdb.TmdbConfig
import com.nuvio.app.features.tmdb.TmdbSettingsRepository
import com.nuvio.app.features.tracking.TrackingProviderId
import com.nuvio.app.features.tracking.TrackingSettingsRepository
import com.nuvio.app.features.tracking.WatchProgressSource
import com.nuvio.app.features.trakt.MoreLikeThisSourcePreference
import com.nuvio.app.features.trakt.TraktAuthRepository
import com.nuvio.app.features.trakt.TraktCommentsSettings
import com.nuvio.app.features.trakt.TraktConnectionMode
import com.nuvio.app.features.trakt.TraktContinueWatchingDaysOptions
import com.nuvio.app.features.trakt.TraktFailure
import com.nuvio.app.features.watchprogress.ContinueWatchingClickAction
import com.nuvio.app.features.watchprogress.ContinueWatchingEnrichmentCache
import com.nuvio.app.features.watchprogress.ContinueWatchingPreferencesRepository
import com.nuvio.app.features.watchprogress.ContinueWatchingSortMode
import com.nuvio.app.features.watchprogress.WatchProgressRepository
import com.nuvio.app.features.watchprogress.WatchProgressSourceCoordinator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/*
 * Configuración › Cine: cada página arma sus filas leyendo los repositorios de Nuvio y sus acciones escriben en
 * ellos. No entran membresía, Watch Party ni Simkl; tampoco lo que en Windows no hace nada
 * (reproductor externo, motor y búfer de Android, ajustes de iOS), que se explica donde toca.
 */
internal class AjustesCineNuvio(private val motor: () -> com.aio.cine.MotorCine, private val servicios: () -> ServiciosCine) {
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // ── Debrid con código ──
    private var debridCodigo by mutableStateOf<CodigoDebrid?>(null)
    private var debridMensaje by mutableStateOf<String?>(null)
    private var debridTrabajo: Job? = null

    private class CodigoDebrid(val proveedor: String, val codigo: String, val url: String)

    // ── Claves de Configuración › Cuentas ──
    private var puestas = ClavesCine()

    private var ultimas: ClavesCine? = null

    init {
        ArranqueCine.clavesDelPerfil = { conCuenta -> puestas = ClavesCine(); ultimas?.let { aplicarClaves(it, soloFaltantes = conCuenta) } }
        ProviderCredentialSync.localFallback = { proveedor ->
            ultimas?.let {
                when (proveedor) {
                    ProviderCredentialIds.TMDB -> it.tmdb
                    ProviderCredentialIds.MDBLIST -> it.mdblist
                    ProviderCredentialIds.debrid(DebridProviders.TORBOX_ID) -> it.torbox
                    ProviderCredentialIds.debrid(DebridProviders.REAL_DEBRID_ID) -> it.realDebrid
                    else -> null
                }
            }.orEmpty()
        }
    }

    /** Con cuenta, las claves de AIO se usan en Cine pero ponerlas no las sube a Nuvio, y al abrir AIO manda la que ya tenga la cuenta. */
    fun ponerClaves(c: ClavesCine) {
        val primera = ultimas == null
        ultimas = c
        if (!CuentaNuvio.enCuenta) { aplicarClaves(c, soloFaltantes = false); return }
        ProviderCredentialSync.clearAccountState()
        aplicarClaves(c, soloFaltantes = primera)
        if (ArranqueCine.listo.value) ProviderCredentialSync.startObserving()
    }

    /** Lo nuevo se pone; lo que se borró en AIO se borra en Nuvio solo si Nuvio aún tiene lo que puso AIO. */
    private fun aplicarClaves(c: ClavesCine, soloFaltantes: Boolean) {
        fun pasar(nueva: String, antes: String, actual: () -> String, poner: (String) -> Unit) {
            when {
                nueva.isNotBlank() -> if (nueva != actual() && (!soloFaltantes || actual().isBlank())) poner(nueva)
                antes.isNotBlank() && actual() == antes -> poner("")
            }
        }
        TmdbSettingsRepository.ensureLoaded()
        MdbListSettingsRepository.ensureLoaded()
        DebridSettingsRepository.ensureLoaded()
        pasar(c.tmdb, puestas.tmdb, { TmdbSettingsRepository.uiState.value.apiKey }, TmdbSettingsRepository::setApiKey)
        pasar(c.mdblist, puestas.mdblist, { MdbListSettingsRepository.uiState.value.apiKey }, MdbListSettingsRepository::setApiKey)
        for ((id, nueva, antes) in listOf(
            Triple(DebridProviders.TORBOX_ID, c.torbox, puestas.torbox),
            Triple(DebridProviders.REAL_DEBRID_ID, c.realDebrid, puestas.realDebrid),
        )) {
            pasar(nueva, antes, { DebridSettingsRepository.uiState.value.providerApiKeys[id].orEmpty() }) {
                DebridSettingsRepository.setProviderApiKey(id, it)
            }
        }
        // la app de Trakt del usuario («id:secreto»); a medias no cuenta
        if (c.trakt != puestas.trakt || c.trakt.isNotBlank()) TraktAuthRepository.setOwnCredentials(c.trakt.substringBefore(':'), c.trakt.substringAfter(':', ""))
        puestas = c
    }

    /** Pide el código de Trakt y abre su página en cuanto llega. */
    private fun conectarTrakt() {
        val ya = TraktAuthRepository.onConnectRequested()
        if (ya != null) { servicios().abrirEnlace(ya); return }
        traktTrabajo?.cancel()
        traktTrabajo = alcance.launch {
            val listo = withTimeoutOrNull(30_000) { TraktAuthRepository.uiState.first { it.pendingDeviceUserCode != null || (!it.isLoading && it.failure != null) } } ?: return@launch
            if (listo.pendingDeviceUserCode != null) servicios().abrirEnlace(paginaTrakt(listo.pendingDeviceVerificationUrl, listo.pendingDeviceUserCode))
        }
    }

    private var traktTrabajo: Job? = null

    @Composable
    fun pagina(p: PaginaCine): List<GrupoCineAjustes> = when (p) {
        PaginaCine.SesentaFps -> emptyList()
        PaginaCine.Fuentes -> fuentes()
        PaginaCine.Idiomas -> idiomas()
        PaginaCine.Complementos -> complementos()
        PaginaCine.Catalogos -> CatalogosCineNuvio.grupos() + inicio()
        PaginaCine.VistaPrevia -> EleccionNuvio.idiomaDe(jugador().preferredAudioLanguage).let { com.aio.cine.gruposDeVistaPrevia(servicios(), it?.let(::nombreIdioma)?.replaceFirstChar(Char::lowercase)) }
        PaginaCine.Servicios -> serviciosConectados()
        PaginaCine.Avanzado -> avanzado()
    }

    // ───────────── Ayudas ─────────────

    private fun grupo(titulo: String, vararg filas: FilaCineAjuste?, nota: String? = null) =
        GrupoCineAjustes(titulo, filas.filterNotNull(), nota)

    private fun si(clave: String, titulo: String, explicacion: String, valor: Boolean, activa: Boolean = true, cambiar: (Boolean) -> Unit) =
        FilaInterruptor(clave, titulo, explicacion, valor, activa, cambiar = cambiar)

    private fun <T> uno(
        clave: String, titulo: String, explicacion: String, opciones: List<T>, actual: T, nombre: (T) -> String,
        activa: Boolean = true, elegir: (T) -> Unit,
    ) = FilaOpciones(clave, titulo, explicacion, opciones.map(nombre), opciones.indexOf(actual), activa) { elegir(opciones[it]) }

    private fun <T> varios(
        clave: String, titulo: String, explicacion: String, opciones: List<T>, marcadas: Collection<T>, nombre: (T) -> String,
        vacio: String, activa: Boolean = true, cambiar: (List<T>) -> Unit,
    ): FilaVarias {
        val indices = opciones.indices.filter { opciones[it] in marcadas }.toSet()
        val resumen = when (indices.size) {
            0 -> vacio
            1 -> nombre(opciones[indices.first()])
            else -> "${indices.size} elegidos"
        }
        return FilaVarias(clave, titulo, explicacion, opciones.map(nombre), indices, resumen, activa) { i, on ->
            // en el orden de las opciones
            cambiar(opciones.filterIndexed { j, o -> if (j == i) on else o in marcadas })
        }
    }

    /** Lo que casi nunca se cambia: un renglón que abre su panel. */
    private fun panel(clave: String, titulo: String, explicacion: String, valor: String, grupos: List<GrupoCineAjustes>) =
        FilaPanel(clave, titulo, explicacion, valor) { grupos }

    private fun segundos(n: Int) = "$n s"

    private fun decimal(x: Float): String = if (x % 1f == 0f) x.toInt().toString() else x.toString().trimEnd('0').replace('.', ',')

    // ───────────── Reproducción ─────────────

    @Composable
    private fun jugador() = remember { PlayerSettingsRepository.ensureLoaded(); PlayerSettingsRepository.uiState }.collectAsState().value

    /** Lo que el reproductor recuerda y Nuvio no tiene (los mismos ajustes que ··· en el reproductor). */
    private fun preferencias() = servicios().preferenciasReproductor

    @Composable
    private fun fuentes(): List<GrupoCineAjustes> {
        val a = jugador()
        val addons by AddonRepository.uiState.collectAsState()
        val plugins by PluginRepository.uiState.collectAsState()
        val auto = a.streamAutoPlayMode != StreamAutoPlayMode.MANUAL
        val p = preferencias()
        val complementos = addons.addons.filter { x -> x.enabled && x.manifest?.resources.orEmpty().any { it.name == "stream" } }
            .mapNotNull { it.manifest?.name }.distinct()
        val proveedores = plugins.scrapers.filter { it.enabled }.map { it.name }.distinct()
        val porcentaje = a.nextEpisodeThresholdMode == NextEpisodeThresholdMode.PERCENTAGE
        val solas = listOf(AutoSkipSegmentType.INTRO to "Intro", AutoSkipSegmentType.RECAP to "Resumen", AutoSkipSegmentType.OUTRO to "Créditos del episodio", AutoSkipSegmentType.MOVIE_CREDITS to "Créditos de la película")
        val mas = listOf(
            grupo(
                "Al buscar la fuente",
                if (a.streamAutoPlayMode == StreamAutoPlayMode.REGEX_MATCH) FilaTexto(
                    "regex", "Expresión regular", "Se usa la primera fuente cuyo texto la cumpla", a.streamAutoPlayRegex, "4K|2160p",
                    guardar = PlayerSettingsRepository::setStreamAutoPlayRegex,
                ) else null,
                uno("origen", "Dónde buscarla", "", StreamAutoPlaySource.entries, a.streamAutoPlaySource, {
                    when (it) {
                        StreamAutoPlaySource.ALL_SOURCES -> "Todas las fuentes"
                        StreamAutoPlaySource.INSTALLED_ADDONS_ONLY -> "Solo complementos"
                        StreamAutoPlaySource.ENABLED_PLUGINS_ONLY -> "Solo plugins"
                    }
                }, auto, PlayerSettingsRepository::setStreamAutoPlaySource),
                varios("aut:comp", "Complementos permitidos", "Ninguno marcado: todos", complementos, a.streamAutoPlaySelectedAddons, { it }, "Todos",
                    auto && a.streamAutoPlaySource != StreamAutoPlaySource.ENABLED_PLUGINS_ONLY && complementos.isNotEmpty()) {
                    PlayerSettingsRepository.setStreamAutoPlaySelectedAddons(it.toSet())
                },
                varios("aut:plug", "Plugins permitidos", "Ninguno marcado: todos", proveedores, a.streamAutoPlaySelectedPlugins, { it }, "Todos",
                    auto && a.streamAutoPlaySource != StreamAutoPlaySource.INSTALLED_ADDONS_ONLY && proveedores.isNotEmpty()) {
                    PlayerSettingsRepository.setStreamAutoPlaySelectedPlugins(it.toSet())
                },
                uno("espera", "Esperar a las fuentes", "Cuánto se espera antes de elegir", STREAM_AUTO_PLAY_TIMEOUT_VALUES, a.streamAutoPlayTimeoutSeconds, {
                    when (it) { 0 -> "Sin espera"; Int.MAX_VALUE -> "Hasta que respondan todas"; else -> segundos(it) }
                }, auto, PlayerSettingsRepository::setStreamAutoPlayTimeoutSeconds),
                si("respaldo", "Probar la siguiente fuente", "Si la elegida no arranca", a.streamAutoPlayFallbackOnFailure, auto, PlayerSettingsRepository::setStreamAutoPlayFallbackOnFailure),
                uno("respaldo:n", "Cuántas fuentes probar", "", SOURCE_FALLBACK_MAX_SOURCES_RANGE.toList(), a.streamAutoPlayFallbackMaxSources, { "$it" },
                    auto && a.streamAutoPlayFallbackOnFailure, PlayerSettingsRepository::setStreamAutoPlayFallbackMaxSources),
                uno("respaldo:s", "Espera por cada fuente", "", (5..45 step 5).toList(), a.streamAutoPlayFallbackStartupTimeoutSeconds, ::segundos,
                    auto && a.streamAutoPlayFallbackOnFailure, PlayerSettingsRepository::setStreamAutoPlayFallbackStartupTimeoutSeconds),
                si("reusar", "Reutilizar el último enlace", "Al seguir viendo, usa la misma fuente sin volver a buscar", a.streamReuseLastLinkEnabled, cambiar = PlayerSettingsRepository::setStreamReuseLastLinkEnabled),
                uno("reusar:h", "Cuánto se recuerda", "", listOf(1, 2, 3, 6, 12, 24, 48, 72, 168), a.streamReuseLastLinkCacheHours, {
                    when (it) { 1 -> "1 hora"; 168 -> "7 días"; else -> "$it horas" }
                }, a.streamReuseLastLinkEnabled, PlayerSettingsRepository::setStreamReuseLastLinkCacheHours),
            ),
            grupo(
                "Siguiente episodio",
                si("sig:primera", "Si no hay fuente preferida, usar la primera", "Con la selección de fuentes en Manual", a.streamAutoPlayNextEpisodeFallbackEnabled,
                    a.streamAutoPlayMode == StreamAutoPlayMode.MANUAL, PlayerSettingsRepository::setStreamAutoPlayNextEpisodeFallbackEnabled),
                si("sig:pre", "Buscar sus fuentes antes", "Las pide antes de que acabe el episodio", a.preloadNextEpisodeSources, cambiar = PlayerSettingsRepository::setPreloadNextEpisodeSources),
                uno("sig:modo", "Cuándo se ofrece", "", NextEpisodeThresholdMode.entries, a.nextEpisodeThresholdMode, {
                    if (it == NextEpisodeThresholdMode.PERCENTAGE) "Por porcentaje visto" else "Minutos antes del final"
                }, elegir = PlayerSettingsRepository::setNextEpisodeThresholdMode),
                if (porcentaje) uno("sig:pct", "Porcentaje visto", "Si el episodio no trae marcas de créditos", (0..6).map { 97f + it * 0.5f }, a.nextEpisodeThresholdPercent, { "${decimal(it)} %" }, elegir = PlayerSettingsRepository::setNextEpisodeThresholdPercent)
                else uno("sig:min", "Minutos antes del final", "Si el episodio no trae marcas de créditos", (0..7).map { it * 0.5f }, a.nextEpisodeThresholdMinutesBeforeEnd, { "${decimal(it)} min" }, elegir = PlayerSettingsRepository::setNextEpisodeThresholdMinutesBeforeEnd),
                si("binge", "Preferir el mismo grupo", "La misma calidad y lanzamiento que el episodio anterior", a.streamAutoPlayPreferBingeGroup, cambiar = PlayerSettingsRepository::setStreamAutoPlayPreferBingeGroup),
                si("binge:reusar", "Recordar el grupo", "También al volver otro día", a.streamAutoPlayReuseBingeGroup, a.streamAutoPlayPreferBingeGroup, PlayerSettingsRepository::setStreamAutoPlayReuseBingeGroup),
                si("sigues", "Preguntar si sigues viendo", "Después de varios episodios seguidos sin tocar nada", a.stillWatchingEnabled, cambiar = PlayerSettingsRepository::setStillWatchingEnabled),
                uno("sigues:n", "Después de", "", (MIN_STILL_WATCHING_EPISODE_THRESHOLD..MAX_STILL_WATCHING_EPISODE_THRESHOLD).toList(), a.stillWatchingEpisodeThreshold,
                    { "$it episodios" }, a.stillWatchingEnabled, PlayerSettingsRepository::setStillWatchingEpisodeThreshold),
            ),
            grupo(
                "Anime",
                si("animeskip", "Marcas de AnimeSkip", "Para anime; pide tu propio Client ID", a.animeSkipEnabled, cambiar = PlayerSettingsRepository::setAnimeSkipEnabled),
                FilaTexto("animeskip:id", "Client ID de AnimeSkip", "Se crea en anime-skip.com", a.animeSkipClientId, "Client ID", activa = a.animeSkipEnabled,
                    guardar = PlayerSettingsRepository::setAnimeSkipClientId),
            ),
        )
        return com.aio.asistente.gruposDeEleccion(EleccionNuvio.leer(p)) { EleccionNuvio.guardar(it, p) } + listOf(
            grupo(
                "Al reproducir",
                uno("auto", "Qué hace el botón Reproducir", "Con «La mejor fuente» se abre sola la que cumpla tus calidades, tu idioma y tus subtítulos; si ninguna cumple, sale la lista con la mejor arriba. Los botones de calidad e idioma siempre buscan solos",
                    // la expresión solo se ofrece a quien ya la usa
                    listOfNotNull(StreamAutoPlayMode.BEST_MATCH, StreamAutoPlayMode.FIRST_STREAM, StreamAutoPlayMode.REGEX_MATCH.takeIf { it == a.streamAutoPlayMode }, StreamAutoPlayMode.MANUAL), a.streamAutoPlayMode, {
                    when (it) {
                        StreamAutoPlayMode.BEST_MATCH -> "La mejor fuente"
                        StreamAutoPlayMode.FIRST_STREAM -> "La primera fuente"
                        StreamAutoPlayMode.REGEX_MATCH -> "La que cumpla la expresión"
                        StreamAutoPlayMode.MANUAL -> "La elijo yo"
                    }
                }, elegir = PlayerSettingsRepository::setStreamAutoPlayMode),
                si("sig", "Reproducir el siguiente episodio", "Al terminar, empieza el que sigue", a.streamAutoPlayNextEpisodeEnabled, cambiar = PlayerSettingsRepository::setStreamAutoPlayNextEpisodeEnabled),
                si("saltar", "Botón para saltar", "Intro, resumen y créditos cuando hay marcas", a.skipIntroEnabled, cambiar = PlayerSettingsRepository::setSkipIntroEnabled),
                varios("saltar:solo", "Saltar sin preguntar", "Lo marcado se salta solo", solas.map { it.first }, a.autoSkipSegmentTypes, { t -> solas.first { it.first == t }.second }, "Nada", a.skipIntroEnabled) { marcadas ->
                    solas.forEach { (t, _) -> PlayerSettingsRepository.setAutoSkipSegmentTypeEnabled(t, t in marcadas) }
                },
                panel("fuentes:mas", "Más opciones de fuentes y episodios", "Dónde buscar, cuánto esperar, qué hacer si una falla y cuándo ofrecer el siguiente episodio. Así como vienen funcionan bien.", "Abrir", mas),
                nota = "Cuánto salta, la vista previa, la velocidad, la imagen y la información sobre el video se cambian mientras la ves, en ··· del reproductor.",
            ),
        )
    }

    // ───── Tus idiomas (los comparten Fuentes, Audio y Subtítulos) ─────

    /** Los que se ofrecen: los tuyos y el elegido, o todos. */
    private fun ofrecidos(actual: String?): List<String> = preferencias().datos.let { idiomasOfrecidos(EleccionNuvio.Codigos, it.idiomas, it.todosLosIdiomas, actual) }

    private fun nombreAudio(c: String?) = when (c) {
        null -> "Ninguno"
        AudioLanguageOption.DEFAULT -> "El del archivo"
        AudioLanguageOption.DEVICE -> "El de Windows"
        AudioLanguageOption.ORIGINAL -> "El original"
        else -> nombreIdioma(c)
    }

    private fun nombreSubtitulo(c: String?) = when (c) {
        null, SubtitleLanguageOption.NONE -> "Ninguno"
        SubtitleLanguageOption.DEVICE -> "El de Windows"
        SubtitleLanguageOption.FORCED -> "Forzados"
        else -> nombreIdioma(c)
    }

    private fun grupoIdiomas(): GrupoCineAjustes {
        val p = preferencias()
        val d = p.datos
        val orden = d.idiomas.filter { it in EleccionNuvio.Codigos } + EleccionNuvio.Codigos.filter { it !in d.idiomas }.sortedBy { nombreIdioma(it) }
        return grupo(
            "Tus idiomas",
            varios("mios", "Tus idiomas", "Los que salen en las segundas opciones y en los subtítulos del reproductor", orden, d.idiomas, { nombreIdioma(it) }, "Ninguno") { l ->
                // al menos uno
                if (l.isNotEmpty()) p.cambiar { it.copy(idiomas = l) }
            },
            si("todos", "Mostrar todos los idiomas", "También los que no son tuyos. En el reproductor hay un botón para verlos solo esa vez", d.todosLosIdiomas) { on -> p.cambiar { it.copy(todosLosIdiomas = on) } },
        )
    }

    /** Lo que se ve sobre la película y no está en ··· del reproductor. */
    @Composable
    private fun sobreLaPelicula(): List<GrupoCineAjustes> {
        val a = jugador()
        return listOf(
            grupo(
                "Sobre la película",
                si("carga", "Pantalla de carga", "El arte del título mientras arranca", a.showLoadingOverlay, cambiar = PlayerSettingsRepository::setShowLoadingOverlay),
                si("pausa", "Información al pausar", "Título y sinopsis sobre el video en pausa", a.pauseOverlayEnabled, cambiar = PlayerSettingsRepository::setPauseOverlayEnabled),
                si("padres", "Guía parental", "Avisos de contenido al empezar", a.showParentalGuide, cambiar = PlayerSettingsRepository::setShowParentalGuide),
                si("titulo", "Nombre del capítulo", "Junto al tiempo, debajo de la barra", a.chapterTitleEnabled, cambiar = PlayerSettingsRepository::setChapterTitleEnabled),
                uno("acelerar:v", "Velocidad al mantener A", "", listOf(1.25f, 1.5f, 1.75f, 2f, 2.5f, 3f), a.holdToSpeedValue, { "×${decimal(it)}" }, a.holdToSpeedEnabled, PlayerSettingsRepository::setHoldToSpeedValue),
            ),
        )
    }

    @Composable
    private fun idiomas(): List<GrupoCineAjustes> {
        val a = jugador()
        val e = a.subtitleStyle
        fun estilo(n: SubtitleStyleState) = PlayerSettingsRepository.setSubtitleStyle(n)
        fun letra(id: String) = PlayerSettingsRepository.uiState.value.subtitleStyle.let { x -> estilo(x.copy(appearance = x.appearance.copy(fontId = id))) }
        // la lista de tipografías se vuelve a leer al importar (cambia la elegida o se vuelve a abrir la página)
        val letras = remember(e.appearance.fontId) { SubtitleFonts.installed() }
        remember { AutoSyncPreferencesRepository.ensureLoaded(); runCatching { ensureAudioSyncInitialized() } }
        val auto by AutoSyncPreferencesRepository.preferredSubtitleAutoSyncOnStart.collectAsState()
        val agresiva by AutoSyncPreferencesRepository.aggressiveMode.collectAsState()
        val tolerancia by AutoSyncPreferencesRepository.syncToleranceMs.collectAsState()
        val porAudio by AudioSyncSettings.fallbackEnabled.collectAsState()
        val muestreo by AudioSyncSettings.samplingMode.collectAsState()
        val modelo by SubtitleSyncStatus.speechModel.collectAsState()
        val sincronia = listOf(
            grupo(
                "",
                si("sync:agresiva", "Modo agresivo", "Acepta correcciones con menos certeza", agresiva, cambiar = AutoSyncPreferencesRepository::setAggressiveMode),
                uno("sync:tol", "Tolerancia", "Desfases menores se dejan como están", AutoSyncPreferencesRepository.syncToleranceOptionsMs, tolerancia, { "$it ms" },
                    elegir = AutoSyncPreferencesRepository::setSyncToleranceMs),
                si("sync:audio", "Usar el audio como respaldo", "Si no hay otros subtítulos con qué comparar", porAudio, auto, AudioSyncSettings::setFallbackEnabled),
                uno("sync:muestreo", "Muestreo del audio", "", listOf(AudioSamplingMode.LOW, AudioSamplingMode.HIGH), muestreo,
                    { if (it == AudioSamplingMode.HIGH) "Alto" else "Bajo" }, auto && porAudio, AudioSyncSettings::setSamplingMode),
                when {
                    !modelo.supported -> null
                    modelo.downloading -> FilaDato("voz", "Modelo de voz (inglés)", "Descargando…", "${(modelo.progress * 100).toInt()} %")
                    modelo.downloaded -> FilaBoton("voz", "Modelo de voz (inglés)", "Descargado · ${modelo.sizeMb} MB", "Borrar", confirmar = "Se borra del equipo; se puede volver a descargar.") {
                        SubtitleSyncStatus.modelActions?.delete()
                    }
                    else -> FilaBoton("voz", "Modelo de voz (inglés)", modelo.error ?: "Opcional, ${modelo.sizeMb} MB", "Descargar") { SubtitleSyncStatus.modelActions?.download() }
                },
            ),
        )
        val conSubtitulos = a.preferredSubtitleLanguage != SubtitleLanguageOption.NONE
        return listOf(
            grupo(
                "Audio",
                uno("audio2", "Segunda opción de audio", "Si la película no trae tu idioma favorito", listOf(null, AudioLanguageOption.ORIGINAL) + ofrecidos(a.secondaryPreferredAudioLanguage), a.secondaryPreferredAudioLanguage, ::nombreAudio,
                    elegir = PlayerSettingsRepository::setSecondaryPreferredAudioLanguage),
            ),
            grupo(
                "Subtítulos",
                if (conSubtitulos) uno("sub2", "Segunda opción de subtítulos", "Si no hay en el preferido", listOf(null, SubtitleLanguageOption.FORCED) + ofrecidos(a.secondaryPreferredSubtitleLanguage), a.secondaryPreferredSubtitleLanguage, ::nombreSubtitulo,
                    elegir = PlayerSettingsRepository::setSecondaryPreferredSubtitleLanguage) else null,
                // con «Reproducir siempre con subtítulos» salen completos
                if (conSubtitulos) null else si("forzados", "Subtítulos forzados", "Solo lo que se habla en otro idioma, cuando el audio ya está en el tuyo", e.useForcedSubtitles) { estilo(e.copy(useForcedSubtitles = it)) },
                si("sdh", "Quitar descripciones para sordos", "Borra [música], (risas) y nombres de quien habla", e.stripSdh) { estilo(e.copy(stripSdh = it)) },
                si("sync", "Sincronizar al empezar", "Ajusta el tiempo de los subtítulos externos", auto, cambiar = AutoSyncPreferencesRepository::setPreferredSubtitleAutoSyncOnStart),
                panel("sync:mas", "Más de la sincronización", "Qué tanto corrige y si usa el audio.", "Abrir", sincronia),
                FilaBoton("importar", "Agregar una tipografía", "Un archivo .ttf u .otf de tu PC; queda elegida", "Elegir archivo") { importarLetra()?.let(::letra) },
                if (e.appearance.fontId != "default" && letras.any { it.id == e.appearance.fontId }) FilaBoton(
                    "borrarletra", "Borrar la tipografía elegida", letras.first { it.id == e.appearance.fontId }.name, "Borrar", confirmar = "Se quita de la lista de tipografías.",
                ) { SubtitleFonts.remove(e.appearance.fontId); letra("default") } else null,
                nota = "Encenderlos y su idioma están en «Al reproducir». El tamaño, el color, el contorno, la tipografía, los retardos, la amplificación y el realce del diálogo se cambian mientras ves la película, en ··· del reproductor, y se recuerdan.",
            ),
            grupoIdiomas(),
        )
    }

    /** Elegir un .ttf u .otf e importarlo; devuelve su id. */
    private fun importarLetra(): String? {
        val d = java.awt.FileDialog(null as java.awt.Frame?, "Elegir tipografía", java.awt.FileDialog.LOAD)
        d.setFilenameFilter { _, n -> n.lowercase().endsWith(".ttf") || n.lowercase().endsWith(".otf") }
        // en Windows el filtro de arriba no se usa: se filtra por el nombre
        d.file = "*.ttf;*.otf"
        d.isVisible = true
        val archivo = d.file ?: return null
        return runCatching { SubtitleFonts.import(archivo, java.io.File(d.directory, archivo).readBytes()).id }
            .onFailure { servicios().aviso("No es una tipografía .ttf u .otf que se pueda usar.") }.getOrNull()
    }

    private var bytesLimpiados by mutableStateOf<String?>(null)

    private fun filaCacheP2p(): FilaCineAjuste =
        FilaBoton("cache:p2p", "Borrar la caché P2P", bytesLimpiados ?: "Lo descargado al reproducir por P2P", "Borrar") {
            alcance.launch {
                bytesLimpiados = runCatching { "Se liberaron ${P2pStreamingEngine.clearCache().reclaimedBytes / 1_048_576} MB" }
                    .getOrElse { "No se pudo borrar ahora (¿hay algo reproduciéndose?)" }
            }
        }

    private fun filaCacheSeguir(): FilaCineAjuste =
        FilaBoton("cache:seguir", "Actualizar «Seguir viendo»", "Borra su caché de imágenes y datos; tu avance no se toca", "Actualizar") {
            val perfil = ProfileRepository.activeProfileId
            ContinueWatchingEnrichmentCache.clearAll(perfil)
            alcance.launch {
                WatchProgressRepository.clearLocalAndForceSnapshotRefreshFromServer(perfil)
                servicios().aviso("Se actualizó «Seguir viendo».")
            }
        }

    @Composable
    private fun p2p(): List<GrupoCineAjustes> {
        val s by remember { P2pSettingsRepository.ensureLoaded(); P2pSettingsRepository.uiState }.collectAsState()
        if (!P2pSettingsRepository.isVisible) return emptyList()
        val encender = if (!s.p2pEnabled) FilaBoton(
            "p2p", "Reproducir torrents (P2P)", "Apagado", "Activar",
            confirmar = "Con P2P tu dirección IP la ven los demás pares y también compartes lo que descargas. Actívalo solo si lo que ves es legal donde estás.",
        ) { P2pSettingsRepository.setP2pEnabled(true) }
        else si("p2p", "Reproducir torrents (P2P)", "Viene encendido. Al ver algo por P2P, los demás pares ven tu dirección IP y también compartes lo que descargas; con Debrid no pasa", true) { P2pSettingsRepository.setP2pEnabled(it) }
        return listOf(
            grupo(
                "P2P",
                encender,
                si("p2p:datos", "Ocultar estadísticas del torrent", "Velocidad y pares sobre el video", s.hideTorrentStats, s.p2pEnabled, P2pSettingsRepository::setHideTorrentStats),
                uno("p2p:perfil", "Perfil de conexiones", "Más rápido usa más red y procesador", P2pTorrentProfile.entries, s.torrentProfile, {
                    when (it) { P2pTorrentProfile.SOFT -> "Suave"; P2pTorrentProfile.BALANCED -> "Equilibrado"; P2pTorrentProfile.FAST -> "Rápido" }
                }, s.p2pEnabled, P2pSettingsRepository::setTorrentProfile),
                uno("p2p:cache", "Caché en disco", "", P2pCacheSize.entries, s.cacheSize, {
                    when (it) { P2pCacheSize.MEMORY_ONLY -> "Solo memoria"; P2pCacheSize.NONE -> "Ninguna"; else -> "${it.bytes / (1024L * 1024 * 1024)} GB" }
                }, s.p2pEnabled, P2pSettingsRepository::setCacheSize),
            ),
        )
    }

    // ───────────── Contenido y servicios ─────────────

    @Composable
    private fun complementos(): List<GrupoCineAjustes> {
        val recientes by remember { SearchHistoryRepository.ensureLoaded(); SearchHistoryRepository.enabled }.collectAsState()
        val s by remember { PluginRepository.initialize(); PluginRepository.uiState }.collectAsState()
        val m = motor()
        return listOf(
            com.aio.cine.grupoDeComplementos(m.vistaComplementos().complementos, m),
            grupo(
                "Más",
                FilaIr("ir:complementos", "Instalar complementos y plugins", "En Cine › Complementos · ${s.repositories.size} repositorios de plugins"),
                si("plugins", "Usar plugins", "Proveedores de fuentes de repositorios", s.pluginsEnabled, cambiar = PluginRepository::setPluginsEnabled),
                si("recientes", "Guardar búsquedas recientes", "Se ven al abrir Buscar", recientes, cambiar = SearchHistoryRepository::setEnabled),
            ),
        )
    }

    /** Un renglón por servicio: qué es, si está puesto y, dentro, sus opciones. */
    @Composable
    private fun serviciosConectados(): List<GrupoCineAjustes> {
        val t by remember { TmdbSettingsRepository.ensureLoaded(); TmdbSettingsRepository.uiState }.collectAsState()
        val m by remember { MdbListSettingsRepository.ensureLoaded(); MdbListSettingsRepository.uiState }.collectAsState()
        val d by remember { DebridSettingsRepository.ensureLoaded(); DebridSettingsRepository.uiState }.collectAsState()
        val k by remember { TraktAuthRepository.ensureLoaded(); TraktAuthRepository.uiState }.collectAsState()
        val x by remember { P2pSettingsRepository.ensureLoaded(); P2pSettingsRepository.uiState }.collectAsState()
        val conectados = DebridProviders.visible().filter { !d.providerApiKeys[it.id].isNullOrBlank() }
        fun puesto(si: Boolean) = if (si) "Encendido" else "Apagado"
        val p2p = p2p()
        return listOf(
            cuentaNuvio(),
            grupo(
                "Servicios conectados",
                panel("s:debrid", "Debrid y TorBox", "Abren las fuentes al instante, sin esperar.", conectados.joinToString(", ") { it.displayName }.ifEmpty { "Sin conectar" }, debrid()),
                panel("s:tmdb", "TMDB", "Fichas, imágenes, reparto y tráileres.", if (t.enabled && t.apiKey.isBlank() && TmdbConfig.API_KEY.isBlank()) "Encendido · falta tu clave" else puesto(t.enabled), tmdb()),
                panel("s:mdb", "MDBList", "Calificaciones de Rotten Tomatoes, Metacritic, Letterboxd y más.", if (m.enabled && !m.hasCredentials) "Encendido · falta tu clave" else puesto(m.enabled), mdblist()),
                panel("s:trakt", "Seguimiento (Trakt)", "Tu avance y tu biblioteca, también en otros equipos.", if (k.mode == TraktConnectionMode.CONNECTED) (if (k.failure == null) "Conectado" else "Revisar") else if (!TraktAuthRepository.hasRequiredCredentials()) "Falta tu clave" else "Sin conectar", seguimiento()),
                if (p2p.isEmpty()) null else panel("s:p2p", "Torrents (P2P)", "Reproduce sin un servicio Debrid.", puesto(x.p2pEnabled), p2p),
                nota = "Las claves se ponen en Cuentas.",
            ),
        )
    }

    // ───── Cuenta de Nuvio ─────

    private var correo by mutableStateOf("")
    private var contrasena by mutableStateOf("")
    private var pin by mutableStateOf("")
    /** Por qué no se abrió un perfil con PIN (su número y el motivo). */
    private var avisoPin by mutableStateOf<Pair<Int, String>?>(null)

    /** La fila «Cuenta de Nuvio» (también sale en Configuración › Cuentas). */
    @Composable
    fun cuentaNuvio(): GrupoCineAjustes {
        val e by CuentaNuvio.estado.collectAsState()
        val perfiles by ProfileRepository.state.collectAsState()
        // lo escrito no se queda en memoria al entrar
        LaunchedEffect(e is EstadoCuenta.Conectada) { if (e is EstadoCuenta.Conectada) { contrasena = ""; correo = "" } }
        return grupo("Cuenta de Nuvio", filaCuenta(e, perfiles.profiles, perfiles.activeProfile, CuentaNuvio.faltaPerfil))
    }

    internal fun filaCuenta(e: EstadoCuenta, perfiles: List<NuvioProfile>, activo: NuvioProfile?, faltaPerfil: Boolean): FilaPanel {
        val (valor, tono) = when (e) {
            EstadoCuenta.NoDisponible -> "No disponible aquí" to TonoFila.Normal
            is EstadoCuenta.SinCuenta -> "Sin cuenta" to if (e.aviso != null) TonoFila.Aviso else TonoFila.Normal
            is EstadoCuenta.Ocupada -> e.que to TonoFila.Normal
            is EstadoCuenta.ConCodigo -> "Iniciando" to TonoFila.Normal
            is EstadoCuenta.Conectada -> (e.correo?.let { "Conectada ($it)" } ?: "Conectada") to if (e.aviso != null || faltaPerfil) TonoFila.Aviso else TonoFila.Bien
        }
        val grupos = when (e) {
            EstadoCuenta.NoDisponible -> listOf(grupo("", FilaDato("n:no", "No disponible en esta compilación", "Esta versión de AIO se armó sin el servidor de Nuvio. Cine funciona igual, sin cuenta.")))
            is EstadoCuenta.Ocupada -> listOf(grupo("", FilaDato("n:va", e.que, "Tarda unos segundos.")))
            is EstadoCuenta.ConCodigo -> listOf(
                if (e.terminando) grupo("", FilaDato("n:codigo", "Código aceptado", "Abriendo tu cuenta…"))
                else grupo(
                    "",
                    FilaBoton("n:codigo", "Código: ${e.codigo}", "Entra a nuvio.tv/link en tu teléfono o PC, inicia sesión y escribe el código; AIO se conecta sola", "Abrir página") { servicios().abrirEnlace(e.direccion) },
                    FilaBoton("n:codigo:no", "Cancelar", "", "Cancelar", hacer = CuentaNuvio::cancelarCodigo),
                ),
            )
            is EstadoCuenta.SinCuenta -> listOf(
                grupo(
                    "Con tu correo",
                    e.aviso?.let { FilaDato("n:aviso", "No estás conectado", it) },
                    FilaCampo("n:correo", "Correo", correo, "Correo de tu cuenta de Nuvio") { correo = it.trim() },
                    FilaCampo("n:contrasena", "Contraseña", contrasena, "Contraseña de tu cuenta de Nuvio", contrasena = true) { contrasena = it },
                    FilaBoton("n:entrar", "Iniciar sesión", "Trae tus complementos, ajustes, biblioteca y avance", "Entrar", activa = correo.isNotBlank() && contrasena.isNotEmpty()) { CuentaNuvio.entrar(correo, contrasena) },
                ),
                grupo(
                    "Con un código",
                    FilaBoton("n:concodigo", "Iniciar con un código", "Sin escribir la contraseña aquí: lo apruebas en nuvio.tv/link", "Pedir código") { CuentaNuvio.entrarConCodigo { servicios().abrirEnlace(it) } },
                    nota = "La contraseña no se guarda. Lo que tienes hoy sin cuenta se aparta y vuelve si cierras sesión.",
                ),
            )
            is EstadoCuenta.Conectada -> listOfNotNull(
                grupo(
                    "",
                    FilaDato("n:quien", e.correo ?: "Tu cuenta de Nuvio", e.aviso ?: if (e.trayendo) "Trayendo complementos, ajustes, biblioteca y avance…" else if (faltaPerfil) "Elige un perfil para traer lo suyo." else "Al día. Tu biblioteca y tu avance se revisan cada 15 minutos; lo demás, al abrir AIO."),
                    FilaBoton("n:sync", "Sincronizar ahora", "Vuelve a traer todo de tu cuenta", if (e.trayendo) "Trayendo…" else "Sincronizar", activa = !e.trayendo && !faltaPerfil, hacer = CuentaNuvio::sincronizar),
                ),
                if (perfiles.isEmpty()) null else GrupoCineAjustes(if (faltaPerfil) "Elige tu perfil" else "Perfil", perfiles.map { filaPerfil(it, !faltaPerfil && it.profileIndex == activo?.profileIndex) }),
                grupo(
                    "",
                    FilaBoton("n:salir", "Cerrar sesión", "Cine vuelve a lo que tenías sin cuenta", "Cerrar sesión", confirmar = "Se quita de esta PC lo que llegó de tu cuenta (en Nuvio no se borra nada) y vuelve lo que tenías sin cuenta. Las descargas se quedan.") { CuentaNuvio.cerrarSesion() },
                    nota = "Lo que cambies en Cine también se guarda en tu cuenta de Nuvio. Las claves de Configuración › Cuentas no se suben al ponerlas ahí, pero sí si después cambias una clave o conectas un servicio dentro de Cine.",
                ),
            )
        }
        return FilaPanel("s:nuvio", "Cuenta de Nuvio", "Tus complementos, ajustes, biblioteca y avance de Nuvio, también aquí.", valor, tono) { grupos }
    }

    private fun filaPerfil(p: NuvioProfile, puesto: Boolean): FilaCineAjuste {
        val clave = "n:perfil:${p.profileIndex}"
        val nombre = p.name.ifBlank { "Perfil ${p.profileIndex}" }
        if (!p.pinEnabled || puesto) return FilaMarca(clave, nombre, "", puesto, unica = true) { if (!puesto) CuentaNuvio.usarPerfil(p.profileIndex) }
        val motivo = avisoPin?.takeIf { it.first == p.profileIndex }?.second.orEmpty()
        val escrito = pin
        return FilaPanel(clave, nombre, "Pide su PIN para abrirse", "PIN") {
            listOf(
                grupo(
                    "",
                    FilaCampo("n:pin", "PIN de $nombre", escrito, "PIN (solo números)", contrasena = true) { x -> pin = x.filter(Char::isDigit) },
                    FilaBoton("n:pin:ok", "Abrir el perfil", motivo, "Abrir", activa = escrito.isNotEmpty()) {
                        pin = ""; avisoPin = null
                        CuentaNuvio.usarPerfil(p.profileIndex, escrito) { aviso -> avisoPin = aviso?.let { p.profileIndex to it } }
                    },
                ),
            )
        }
    }

    private val idiomasTmdb = listOf("es-MX", "es-ES", "en", "pt-BR", "pt-PT", "fr", "de", "it", "ja", "ko", "zh-CN", "ru", "nl", "pl", "tr", "ar", "hi")

    private class ParteTmdb(val nombre: String, val puesta: Boolean, val poner: (Boolean) -> Unit)

    @Composable
    private fun tmdb(): List<GrupoCineAjustes> {
        val t by remember { TmdbSettingsRepository.ensureLoaded(); TmdbSettingsRepository.uiState }.collectAsState()
        val conClave = t.apiKey.isNotBlank() || TmdbConfig.API_KEY.isNotBlank()
        val r = TmdbSettingsRepository
        val partes = listOf(
            ParteTmdb("Tráileres", t.useTrailers, r::setUseTrailers), ParteTmdb("Fondos, logotipos y pósteres", t.useArtwork, r::setUseArtwork),
            ParteTmdb("Título, sinopsis y géneros", t.useBasicInfo, r::setUseBasicInfo), ParteTmdb("Duración, estado, país e idioma", t.useDetails, r::setUseDetails),
            ParteTmdb("Reparto y equipo", t.useCredits, r::setUseCredits), ParteTmdb("Productoras", t.useProductions, r::setUseProductions), ParteTmdb("Cadenas", t.useNetworks, r::setUseNetworks),
            ParteTmdb("Episodios", t.useEpisodes, r::setUseEpisodes), ParteTmdb("Pósteres de temporada", t.useSeasonPosters, r::setUseSeasonPosters),
            ParteTmdb("Más como esto", t.useMoreLikeThis, r::setUseMoreLikeThis), ParteTmdb("Sagas y colecciones", t.useCollections, r::setUseCollections),
        )
        return listOf(
            grupo(
                "TMDB",
                si("tmdb", "Enriquecer con TMDB", if (conClave) "Completa las fichas con datos de TMDB" else "Necesita tu clave de TMDB (Configuración › Cuentas)",
                    t.enabled, conClave || t.enabled, TmdbSettingsRepository::setEnabled),
                uno("tmdb:idioma", "Idioma de los datos", "", if (t.language in idiomasTmdb) idiomasTmdb else idiomasTmdb + t.language, t.language, ::nombreIdioma,
                    t.enabled, TmdbSettingsRepository::setLanguage),
            ),
            grupo(
                "",
                varios("t:partes", "Qué se toma de TMDB", "Lo que no marques sale de tus complementos", partes, partes.filter { it.puesta }, { it.nombre }, "Nada", t.enabled) { marcadas -> partes.forEach { x -> (x in marcadas).let { si -> if (si != x.puesta) x.poner(si) } } },
            ),
        )
    }

    @Composable
    private fun mdblist(): List<GrupoCineAjustes> {
        val m by remember { MdbListSettingsRepository.ensureLoaded(); MdbListSettingsRepository.uiState }.collectAsState()
        val auth by MdbListTracker.auth.state.collectAsState()
        val proveedores = listOf(
            MdbListMetadataService.PROVIDER_IMDB to "IMDb", MdbListMetadataService.PROVIDER_TMDB to "TMDB",
            MdbListMetadataService.PROVIDER_TOMATOES to "Rotten Tomatoes", MdbListMetadataService.PROVIDER_METACRITIC to "Metacritic",
            MdbListMetadataService.PROVIDER_TRAKT to "Trakt", MdbListMetadataService.PROVIDER_LETTERBOXD to "Letterboxd",
            MdbListMetadataService.PROVIDER_AUDIENCE to "Público de Rotten Tomatoes", MdbListMetadataService.PROVIDER_MAL to "MyAnimeList",
        )
        val cuenta = if (!MdbListTracker.auth.hasRequiredCredentials()) null else {
            val sesion = auth.session
            grupo(
                "Cuenta de MDBList",
                when {
                    auth.isAuthenticated -> FilaBoton("cuenta", "Conectada", auth.user?.toString().orEmpty().take(0), "Desconectar", confirmar = "Se cierra la sesión de MDBList.") {
                        alcance.launch { MdbListTracker.account.disconnect() }
                    }
                    sesion != null -> FilaBoton("cuenta", "Código: ${sesion.userCode}", "Escríbelo en ${sesion.verificationUri}", "Abrir página") {
                        servicios().abrirEnlace(sesion.verificationUriComplete)
                    }
                    else -> FilaBoton("cuenta", "Conectar MDBList", "Con un código, desde el navegador", "Conectar") {
                        alcance.launch { MdbListTracker.account.connect()?.let { servicios().abrirEnlace(it) } }
                    }
                },
                if (sesion != null && !auth.isAuthenticated) FilaBoton("cuenta:no", "Cancelar", "", "Cancelar") { MdbListTracker.account.cancel() } else null,
            )
        }
        return listOfNotNull(
            grupo(
                "MDBList",
                si("mdb", "Calificaciones de MDBList", if (m.hasCredentials) "En las fichas, junto a la de IMDb" else "Necesita tu clave (Configuración › Cuentas)",
                    m.enabled, m.hasCredentials || m.enabled, MdbListSettingsRepository::setEnabled),
            ),
            grupo(
                "",
                varios("mdb:cuales", "Calificaciones que se muestran", "", proveedores, proveedores.filter { m.isProviderEnabled(it.first) }, { it.second }, "Ninguna", m.enabled) { marcadas ->
                    proveedores.forEach { x -> if ((x in marcadas) != m.isProviderEnabled(x.first)) MdbListSettingsRepository.setProviderEnabled(x.first, x in marcadas) }
                },
            ),
            cuenta,
        )
    }

    private fun conectarDebrid(proveedor: String, nombre: String) {
        debridTrabajo?.cancel()
        debridMensaje = "Pidiendo el código…"
        debridTrabajo = alcance.launch {
            val api = DebridProviderApis.apiFor(proveedor) ?: return@launch
            val auth = runCatching { api.startDeviceAuthorization("AIO") }.getOrNull()
            if (auth == null) { debridMensaje = "No se pudo pedir el código de $nombre."; return@launch }
            debridMensaje = null
            debridCodigo = CodigoDebrid(proveedor, auth.userCode, auth.friendlyVerificationUrl)
            servicios().abrirEnlace(auth.friendlyVerificationUrl)
            while (isActive) {
                delay(auth.intervalSeconds.coerceAtLeast(2) * 1_000L)
                when (val r = runCatching { api.redeemDeviceAuthorization(auth.deviceCode) }.getOrNull()) {
                    is DebridDeviceAuthorizationTokenResult.Authorized -> {
                        DebridSettingsRepository.setProviderApiKey(proveedor, r.accessToken)
                        break
                    }
                    DebridDeviceAuthorizationTokenResult.Expired -> { debridMensaje = "El código de $nombre venció. Pide otro."; break }
                    is DebridDeviceAuthorizationTokenResult.Failed -> { debridMensaje = r.message ?: "$nombre rechazó el código."; break }
                    else -> {}
                }
            }
            debridCodigo = null
        }
    }

    @Composable
    private fun debrid(): List<GrupoCineAjustes> {
        val d by remember { DebridSettingsRepository.ensureLoaded(); DebridSettingsRepository.uiState }.collectAsState()
        val p = d.streamPreferences
        val conectados = DebridProviders.visible().filter { !d.providerApiKeys[it.id].isNullOrBlank() }
        val conProveedor = conectados.isNotEmpty()
        fun preferencias(n: DebridStreamPreferences) = DebridSettingsRepository.setStreamPreferences(n)

        val cuentas = DebridProviders.visible()
            // Premiumize solo se puede conectar si la compilación trae su identificador
            .filter { it.id != DebridProviders.PREMIUMIZE_ID || PremiumizeConfig.CLIENT_ID.isNotBlank() || it in conectados }
            .flatMap { proveedor ->
                val codigo = debridCodigo?.takeIf { it.proveedor == proveedor.id }
                when {
                    proveedor in conectados -> listOf(
                        FilaBoton("d:${proveedor.id}", proveedor.displayName, "Conectado", "Desconectar", confirmar = "Se olvida la clave de ${proveedor.displayName} en Cine.") {
                            DebridSettingsRepository.setProviderApiKey(proveedor.id, "")
                        },
                    )
                    codigo != null -> listOf(
                        FilaBoton("d:${proveedor.id}", "Código: ${codigo.codigo}", "Escríbelo en ${codigo.url}; se conecta solo", "Abrir página") { servicios().abrirEnlace(codigo.url) },
                        FilaBoton("d:${proveedor.id}:no", "Cancelar", "", "Cancelar") { debridTrabajo?.cancel(); debridCodigo = null },
                    )
                    else -> listOf(
                        FilaBoton("d:${proveedor.id}", "Conectar ${proveedor.displayName}", "Con un código; o pega la clave en Configuración › Cuentas", "Conectar") {
                            conectarDebrid(proveedor.id, proveedor.displayName)
                        },
                    )
                }
            }

        val tamanos = listOf(0 to 0, 0 to 5, 0 to 10, 5 to 20, 10 to 50, 20 to 100)
        fun <T> lista(clave: String, titulo: String, todos: List<T>, marcadas: List<T>, nombre: (T) -> String, vacio: String, poner: (List<T>) -> Unit) =
            varios(clave, titulo, "", todos, marcadas, nombre, vacio, d.enabled, poner)

        val filtros = listOf(
            grupo(
                "Límites y orden de las fuentes",
                uno("d:max", "Máximo de resultados", "", listOf(0, 5, 10, 20, 50), p.maxResults, { if (it == 0) "Sin límite" else "$it" }, d.enabled) { preferencias(p.copy(maxResults = it)) },
                uno("d:maxres", "Máximo por resolución", "", listOf(0, 1, 2, 3, 5), p.maxPerResolution, { if (it == 0) "Sin límite" else "$it" }, d.enabled) { preferencias(p.copy(maxPerResolution = it)) },
                uno("d:maxcal", "Máximo por calidad", "", listOf(0, 1, 2, 3, 5), p.maxPerQuality, { if (it == 0) "Sin límite" else "$it" }, d.enabled) { preferencias(p.copy(maxPerQuality = it)) },
                uno("d:tam", "Tamaño del archivo", "", tamanos, p.sizeMinGb to p.sizeMaxGb, { (a, b) ->
                    when { a == 0 && b == 0 -> "Cualquiera"; a == 0 -> "Hasta $b GB"; else -> "$a a $b GB" }
                }, d.enabled) { preferencias(p.copy(sizeMinGb = it.first, sizeMaxGb = it.second)) },
                uno("d:orden", "Orden", "", DebridStreamSortMode.entries, d.streamSortMode, {
                    when (it.name) {
                        "DEFAULT" -> "El del servicio"
                        "QUALITY_DESC" -> "Mejor calidad primero"
                        "SIZE_DESC" -> "Más grandes primero"
                        "SIZE_ASC" -> "Más chicos primero"
                        else -> it.name
                    }
                }, d.enabled, DebridSettingsRepository::setStreamSortMode),
            ),
            grupo(
                "",
                panel("d:pref:mas", "Preferidas", "Van primero en la lista", "Abrir", listOf(grupo("",
                lista("d:p:res", "Resoluciones", DebridStreamResolution.entries, p.preferredResolutions, { it.label }, "Ninguna") { preferencias(p.copy(preferredResolutions = it)) },
                lista("d:p:cal", "Calidades", DebridStreamQuality.entries, p.preferredQualities, { it.label }, "Ninguna") { preferencias(p.copy(preferredQualities = it)) },
                lista("d:p:vis", "Imagen", DebridStreamVisualTag.entries, p.preferredVisualTags, { it.label }, "Ninguna") { preferencias(p.copy(preferredVisualTags = it)) },
                lista("d:p:aud", "Audio", DebridStreamAudioTag.entries, p.preferredAudioTags, { it.label }, "Ninguno") { preferencias(p.copy(preferredAudioTags = it)) },
                lista("d:p:can", "Canales", DebridStreamAudioChannel.entries, p.preferredAudioChannels, { it.label }, "Ninguno") { preferencias(p.copy(preferredAudioChannels = it)) },
                lista("d:p:cod", "Códecs", DebridStreamEncode.entries, p.preferredEncodes, { it.label }, "Ninguno") { preferencias(p.copy(preferredEncodes = it)) },
                lista("d:p:idi", "Idiomas", DebridStreamLanguage.entries, p.preferredLanguages, { nombreIdioma(it.code) }, "Ninguno") { preferencias(p.copy(preferredLanguages = it)) },
                ))),
                panel("d:obl:mas", "Obligatorias", "Solo se muestran estas", "Abrir", listOf(grupo("",
                lista("d:r:res", "Resoluciones", DebridStreamResolution.entries, p.requiredResolutions, { it.label }, "Cualquiera") { preferencias(p.copy(requiredResolutions = it)) },
                lista("d:r:cal", "Calidades", DebridStreamQuality.entries, p.requiredQualities, { it.label }, "Cualquiera") { preferencias(p.copy(requiredQualities = it)) },
                lista("d:r:vis", "Imagen", DebridStreamVisualTag.entries, p.requiredVisualTags, { it.label }, "Cualquiera") { preferencias(p.copy(requiredVisualTags = it)) },
                lista("d:r:aud", "Audio", DebridStreamAudioTag.entries, p.requiredAudioTags, { it.label }, "Cualquiera") { preferencias(p.copy(requiredAudioTags = it)) },
                lista("d:r:can", "Canales", DebridStreamAudioChannel.entries, p.requiredAudioChannels, { it.label }, "Cualquiera") { preferencias(p.copy(requiredAudioChannels = it)) },
                lista("d:r:cod", "Códecs", DebridStreamEncode.entries, p.requiredEncodes, { it.label }, "Cualquiera") { preferencias(p.copy(requiredEncodes = it)) },
                lista("d:r:idi", "Idiomas", DebridStreamLanguage.entries, p.requiredLanguages, { nombreIdioma(it.code) }, "Cualquiera") { preferencias(p.copy(requiredLanguages = it)) },
                ))),
                panel("d:exc:mas", "Excluidas", "No se muestran", "Abrir", listOf(grupo("",
                lista("d:x:res", "Resoluciones", DebridStreamResolution.entries, p.excludedResolutions, { it.label }, "Ninguna") { preferencias(p.copy(excludedResolutions = it)) },
                lista("d:x:cal", "Calidades", DebridStreamQuality.entries, p.excludedQualities, { it.label }, "Ninguna") { preferencias(p.copy(excludedQualities = it)) },
                lista("d:x:vis", "Imagen", DebridStreamVisualTag.entries, p.excludedVisualTags, { it.label }, "Ninguna") { preferencias(p.copy(excludedVisualTags = it)) },
                lista("d:x:aud", "Audio", DebridStreamAudioTag.entries, p.excludedAudioTags, { it.label }, "Ninguno") { preferencias(p.copy(excludedAudioTags = it)) },
                lista("d:x:can", "Canales", DebridStreamAudioChannel.entries, p.excludedAudioChannels, { it.label }, "Ninguno") { preferencias(p.copy(excludedAudioChannels = it)) },
                lista("d:x:cod", "Códecs", DebridStreamEncode.entries, p.excludedEncodes, { it.label }, "Ninguno") { preferencias(p.copy(excludedEncodes = it)) },
                lista("d:x:idi", "Idiomas", DebridStreamLanguage.entries, p.excludedLanguages, { nombreIdioma(it.code) }, "Ninguno") { preferencias(p.copy(excludedLanguages = it)) },
                FilaTexto("d:g:si", "Grupos de lanzamiento obligatorios", "Separados por comas", p.requiredReleaseGroups.joinToString(", "), "GRUPO1, GRUPO2", activa = d.enabled) {
                    preferencias(p.copy(requiredReleaseGroups = grupos(it)))
                },
                FilaTexto("d:g:no", "Grupos de lanzamiento excluidos", "Separados por comas", p.excludedReleaseGroups.joinToString(", "), "GRUPO1, GRUPO2", activa = d.enabled) {
                    preferencias(p.copy(excludedReleaseGroups = grupos(it)))
                },
                ))),
            ),
        )

        return listOf(
            GrupoCineAjustes("Servicios", cuentas, debridMensaje),
            grupo(
                "Uso",
                si("d:resolver", "Resolver enlaces con estos servicios", if (conProveedor) "Las fuentes en caché abren como enlace directo" else "Conecta un servicio primero",
                    d.enabled, conProveedor || d.enabled, DebridSettingsRepository::setLinkResolvingEnabled),
                si("d:nube", "Biblioteca en la nube", "Tus archivos guardados en el servicio aparecen en Biblioteca", d.cloudLibraryEnabled, conProveedor,
                    DebridSettingsRepository::setCloudLibraryEnabled),
                if (conectados.size > 1) uno("d:pref", "Servicio preferido", "", conectados.map { it.id }, d.preferredResolverProviderId,
                    { id -> DebridProviders.byId(id)?.displayName ?: id }, d.enabled, DebridSettingsRepository::setPreferredResolverProviderId) else null,
                uno("d:prep", "Preparar enlaces antes", "Cuántas fuentes se dejan listas al abrir la lista", listOf(0, 1, 2, 3, 5), d.instantPlaybackPreparationLimit,
                    { if (it == 0) "Apagado" else "$it" }, d.enabled, DebridSettingsRepository::setInstantPlaybackPreparationLimit),
            ),
            grupo("", panel("d:filtros", "Filtrar las fuentes de Debrid", "Límites, orden y qué calidades o idiomas preferir, exigir o esconder. La fuente automática ya elige por ti.", "Abrir", filtros)),
        )
    }

    private fun grupos(t: String) = t.split(',').map { it.trim() }.filter { it.isNotEmpty() }

    // ───────────── Seguimiento ─────────────

    @Composable
    private fun seguimiento(): List<GrupoCineAjustes> {
        val t by remember { TraktAuthRepository.ensureLoaded(); TraktAuthRepository.uiState }.collectAsState()
        val s by remember { TrackingSettingsRepository.ensureLoaded(); TrackingSettingsRepository.uiState }.collectAsState()
        val comentarios by remember { TraktCommentsSettings.ensureLoaded(); TraktCommentsSettings.enabled }.collectAsState()
        val mdb by remember { MdbListSettingsRepository.ensureLoaded(); MdbListTracker.auth.state }.collectAsState()
        val conTrakt = t.mode == TraktConnectionMode.CONNECTED
        val cuenta = when {
            !t.credentialsConfigured && !TraktAuthRepository.hasRequiredCredentials() -> grupo(
                "Trakt",
                FilaDato("trakt", "Falta tu app de Trakt", "Trakt pide que cada programa se identifique y AIO no trae esa clave. Créala gratis en trakt.tv y pégala en Configuración › Cuentas › Clave de Trakt; ahí están los pasos.", "Sin configurar"),
                FilaBoton("trakt:pagina", "Crear mi app de Trakt", "Se abre trakt.tv en el navegador", "Abrir página") { servicios().abrirEnlace("https://trakt.tv/oauth/applications") },
            )
            conTrakt -> grupo(
                "Trakt",
                FilaBoton("trakt", "Conectado" + (t.username?.let { " como $it" } ?: ""), falloTrakt(t.failure) ?: "Lo que veas se manda a Trakt. Abajo eliges si tu biblioteca y tu avance salen de ahí.", "Desconectar", confirmar = "Se cierra la sesión de Trakt en este equipo.") {
                    TraktAuthRepository.onDisconnectRequested()
                },
                FilaBoton("trakt:probar", "Comprobar la conexión", if (t.isLoading) "Preguntando a Trakt…" else "Pregunta a Trakt si tu sesión sigue funcionando y la renueva", if (t.isLoading) "Un momento…" else "Comprobar", activa = !t.isLoading) {
                    alcance.launch { servicios().aviso(falloTrakt(TraktAuthRepository.checkConnection()) ?: "Trakt funciona.") }
                },
                FilaBoton("trakt:reconectar", "Reconectar", "Si algo no se sincroniza: cierra la sesión y pide un código nuevo", "Reconectar", activa = !t.isLoading) {
                    alcance.launch {
                        TraktAuthRepository.onDisconnectRequested()
                        withTimeoutOrNull(15_000) { TraktAuthRepository.uiState.first { it.mode == TraktConnectionMode.DISCONNECTED && !it.isLoading } }
                        conectarTrakt()
                    }
                },
            )
            t.pendingDeviceUserCode != null -> grupo(
                "Trakt",
                FilaBoton("trakt", "Código: ${t.pendingDeviceUserCode}", falloTrakt(t.failure) ?: "Escríbelo en ${t.pendingDeviceVerificationUrl}; se conecta solo", "Abrir página") {
                    servicios().abrirEnlace(paginaTrakt(t.pendingDeviceVerificationUrl, t.pendingDeviceUserCode))
                },
                FilaBoton("trakt:no", "Cancelar", "", "Cancelar") { TraktAuthRepository.onCancelAuthorization() },
            )
            else -> grupo(
                "Trakt",
                FilaBoton("trakt", if (t.failure == null) "Conectar Trakt" else "Volver a conectar Trakt", falloTrakt(t.failure) ?: "Con un código, desde el navegador", if (t.isLoading) "Un momento…" else "Conectar", activa = !t.isLoading, hacer = ::conectarTrakt),
            )
        }
        val conMdb = mdb.isAuthenticated
        val origenes = buildList { add(LibrarySourceMode.LOCAL); if (conTrakt) add(LibrarySourceMode.TRAKT); if (conMdb) add(LibrarySourceMode.MDBLIST) }
        val avances = buildList { add(WatchProgressSource.NUVIO_SYNC); if (conTrakt) add(WatchProgressSource.TRAKT); if (conMdb) add(WatchProgressSource.MDBLIST) }
        val listas = if (!conMdb) null else {
            remember(mdb) { MdbListTracker.library.prepare() }
            val opciones by MdbListTracker.library.listOptions.collectAsState(emptyList())
            GrupoCineAjustes("Listas de MDBList en la Biblioteca", opciones.map { o ->
                si("lista:${o.key}", o.name, "", o.visible) { v ->
                    MdbListTracker.library.setListVisibleAsync(o.key, v) { e -> if (e != null) servicios().aviso("No se pudo cambiar la lista.") }
                }
            })
        }
        return listOfNotNull(
            cuenta,
            grupo(
                "De dónde sale",
                uno("origen:bib", "Biblioteca", "", origenes, s.librarySourceMode, {
                    when (it) { LibrarySourceMode.TRAKT -> "Trakt"; LibrarySourceMode.MDBLIST -> "MDBList"; else -> "En este equipo" }
                }, origenes.size > 1, TrackingSettingsRepository::setLibrarySourceMode),
                uno("origen:avance", "Avance y vistos", "", avances, s.watchProgressSource, {
                    when (it) { WatchProgressSource.TRAKT -> "Trakt"; WatchProgressSource.MDBLIST -> "MDBList"; else -> "En este equipo" }
                }, avances.size > 1) { fuente ->
                    alcance.launch { WatchProgressSourceCoordinator.selectSource(ProfileRepository.activeProfileId, fuente) }
                },
                uno("similares", "«Más como esto»", "", MoreLikeThisSourcePreference.entries, s.moreLikeThisSource, {
                    if (it == MoreLikeThisSourcePreference.TRAKT) "Trakt" else "TMDB"
                }, conTrakt, TrackingSettingsRepository::setMoreLikeThisSource),
                uno("ventana", "«Seguir viendo» de Trakt", "Cuánto hacia atrás", TraktContinueWatchingDaysOptions, s.continueWatchingDaysCap,
                    { if (it == 0) "Todo" else "$it días" }, conTrakt && s.watchProgressSource == WatchProgressSource.TRAKT, TrackingSettingsRepository::setContinueWatchingDaysCap),
                uno("calif", "Tus calificaciones", "", listOf(null, TrackingProviderId.MDBLIST), s.ratingSource, { if (it == null) "Ninguna" else "MDBList" }, conMdb,
                    TrackingSettingsRepository::setRatingSource),
                si("comentarios", "Comentarios de Trakt", "En la ficha", comentarios, conTrakt, TraktCommentsSettings::setEnabled),
            ),
            listas,
        )
    }

    // ───────────── Diseño ─────────────

    @Composable
    private fun inicio(): List<GrupoCineAjustes> {
        val h by HomeCatalogSettingsRepository.uiState.collectAsState()
        val c by remember { ContinueWatchingPreferencesRepository.ensureLoaded(); ContinueWatchingPreferencesRepository.uiState }.collectAsState()
        val r = ContinueWatchingPreferencesRepository
        val deSeguir = listOf(
            grupo(
                "",
                uno("sv:orden", "Orden", "", listOf(ContinueWatchingSortMode.DEFAULT, ContinueWatchingSortMode.STREAMING_STYLE),
                    if (c.sortMode == ContinueWatchingSortMode.DEFAULT) c.sortMode else ContinueWatchingSortMode.STREAMING_STYLE,
                    { if (it == ContinueWatchingSortMode.DEFAULT) "Lo más reciente primero" else "Lo que aún no sale, al final" }, c.isVisible, r::setSortMode),
                uno("sv:accion", "Al elegir un título", "", listOf(ContinueWatchingClickAction.STREAM, ContinueWatchingClickAction.DETAILS), 
                    if (c.clickAction == ContinueWatchingClickAction.STREAM) c.clickAction else ContinueWatchingClickAction.DETAILS,
                    { if (it == ContinueWatchingClickAction.STREAM) "Seguir viendo" else "Abrir la ficha" }, c.isVisible, r::setClickAction),
                si("sv:avanzado", "Seguir desde el episodio más avanzado", "Aunque hayas repetido uno anterior", c.upNextFromFurthestEpisode, c.isVisible, r::setUpNextFromFurthestEpisode),
                si("sv:noemitidos", "Mostrar episodios aún no emitidos", "", c.showUnairedNextUp, c.isVisible, r::setShowUnairedNextUp),
                si("sv:miniaturas", "Usar la miniatura del episodio", "Si no, el arte de la serie", c.useEpisodeThumbnails, c.isVisible, r::setUseEpisodeThumbnails),
                si("sv:desenfoque", "Desenfocar el siguiente episodio", "Para no ver adelantos", c.blurNextUp, c.isVisible && c.useEpisodeThumbnails, r::setBlurNextUp),
            ),
        )
        return listOf(
            grupo(
                "Inicio de Cine",
                si("portada", "Portada destacada", "El título grande de arriba, el del póster enfocado", h.heroEnabled, cambiar = HomeCatalogSettingsRepository::setHeroEnabled),
                si("estrenados", "Ocultar lo no estrenado", "", h.hideUnreleasedContent, cambiar = HomeCatalogSettingsRepository::setHideUnreleasedContent),
                si("orden", "Seguir el orden de los complementos", "Las filas salen en el orden de tus complementos. Al mover un catálogo a mano se apaga", h.followAddonsOrder, cambiar = HomeCatalogSettingsRepository::setFollowAddonsOrder),
                si("sv", "Mostrar «Seguir viendo»", "En el inicio de Cine", c.isVisible, cambiar = r::setVisible),
                if (c.isVisible) panel("sv:mas", "Más de «Seguir viendo»", "Orden, qué pasa al elegir y sus imágenes.", "Abrir", deSeguir) else null,
                FilaBoton("inicio:reset", "Volver al orden original", "Los nombres, el orden y qué catálogos están activos", "Restablecer", confirmar = "Se pierden tus cambios a los catálogos.") {
                    HomeCatalogSettingsRepository.resetToDefaults()
                },
            ),
        )
    }

    /** Las secciones de la ficha que AIO dibuja y puede quitar. */
    private val seccionesFicha = listOf(
        MetaScreenSectionKey.CAST to "Reparto",
        MetaScreenSectionKey.TRAILERS to "Tráileres",
        MetaScreenSectionKey.MORE_LIKE_THIS to "Más como esto",
        MetaScreenSectionKey.COMMENTS to "Comentarios",
        MetaScreenSectionKey.DETAILS to "Detalles",
    )

    @Composable
    private fun meta(): List<GrupoCineAjustes> {
        val m by remember { MetaScreenSettingsRepository.ensureLoaded(); MetaScreenSettingsRepository.uiState }.collectAsState()
        return listOf(
            grupo(
                "Secciones de la ficha",
                seccionesFicha.filter { (k, _) -> m.items.firstOrNull { it.key == k }?.enabled != false }.let { puestas ->
                    varios("sec", "Qué secciones lleva", "", seccionesFicha, puestas, { it.second }, "Ninguna") { marcadas ->
                        seccionesFicha.forEach { x -> if ((x in marcadas) != (x in puestas)) MetaScreenSettingsRepository.setEnabled(x.first, x in marcadas) }
                    }
                },
            ),
            grupo(
                "Calificaciones y episodios",
                si("calificaciones", "Calificaciones en la ficha", "IMDb y las de MDBList", m.showOverallRatings, cambiar = MetaScreenSettingsRepository::setShowOverallRatings),
                si("desenfocar", "Desenfocar episodios no vistos", "Las miniaturas, para no ver adelantos", m.blurUnwatchedEpisodes, cambiar = MetaScreenSettingsRepository::setBlurUnwatchedEpisodes),
            ),
        )
    }

    @Composable
    private fun poster(): List<GrupoCineAjustes> {
        val patron by remember { CustomPosterUrlRepository.ensureLoaded(); CustomPosterUrlRepository.pattern }.collectAsState()
        val pantallas by CustomPosterUrlRepository.enabledScreens.collectAsState()
        val donde = listOf(CustomPosterScreen.HOME, CustomPosterScreen.SEARCH, CustomPosterScreen.LIBRARY)
        fun nombre(p: CustomPosterScreen) = when (p) { CustomPosterScreen.HOME -> "Inicio"; CustomPosterScreen.SEARCH -> "Buscar"; else -> "Biblioteca" }
        return listOf(
            grupo(
                "Pósteres propios",
                FilaTexto("poster:url", "Dirección de pósteres", "Un servicio como RPDB; usa {imdb_id} donde va el identificador", patron, "https://…/{imdb_id}.jpg") {
                    if (it.isBlank()) CustomPosterUrlRepository.clearPattern() else CustomPosterUrlRepository.setPattern(it)
                },
                varios("poster:donde", "Dónde se usan", "", donde, donde.filter { it in pantallas }, ::nombre, "En ningún lado", patron.isNotBlank()) { marcadas ->
                    donde.forEach { CustomPosterUrlRepository.setScreenEnabled(it, it in marcadas) }
                },
            ),
        )
    }

    // ───────────── Sistema ─────────────

    @Composable
    private fun avanzado(): List<GrupoCineAjustes> {
        var opengl by remember { mutableStateOf(DesktopRendererSettings.useOpenGl) }
        val a = jugador()
        val p = preferencias()
        val d = p.datos
        val fuentes by remember { StreamBadgeSettingsRepository.ensureLoaded(); StreamBadgeSettingsRepository.uiState }.collectAsState()
        return listOf(
            grupo(
                "Imagen en imagen",
                uno("pip:lugar", "Dónde va la película pequeña", "Automático: dentro de AIO en el modo Xbox de Windows (Legion Go y otras portátiles) y en una ventana aparte en el escritorio. Con R3 › Mover, la cruceta la cambia de esquina y LB/RB de tamaño",
                    LugarImagenEnImagen.entries, d.lugarPip, { it.nombre }) { l -> p.cambiar { it.copy(lugarPip = l) } },
            ),
            grupo(
                "Imagen",
                si("frecuencia", "Igualar la frecuencia del monitor", "Mientras ves la película, el monitor cambia a una frecuencia múltiplo de sus cuadros (24 fps → 48, 72, 120 o 144 Hz) y después regresa. La pantalla parpadea al cambiar", d.igualarFrecuencia) { on -> p.cambiar { it.copy(igualarFrecuencia = on) } }
                    .takeIf { FrecuenciaPantalla.disponible },
                uno("decoder", "Decodificador", "Qué se usa para decodificar el video", listOf(0, 1, 2), a.decoderPriority, {
                    when (it) { 0 -> "Solo el del equipo"; 1 -> "Preferir el del equipo"; else -> "Preferir el de la app" }
                }, elegir = PlayerSettingsRepository::setDecoderPriority),
                si("rtx:sr", "RTX Video Super Resolution", "Reescala el video con la tarjeta NVIDIA RTX", a.nvidiaRtxSuperResolutionEnabled, cambiar = PlayerSettingsRepository::setNvidiaRtxSuperResolutionEnabled),
                si("rtx:hdr", "RTX Video HDR", "Convierte SDR a HDR en monitores HDR", a.nvidiaRtxHdrEnabled, cambiar = PlayerSettingsRepository::setNvidiaRtxHdrEnabled),
                if (!DesktopRendererSettings.isSupported) null else si("opengl", "Usar OpenGL", if (DesktopRendererSettings.isExternallyControlled) "Lo fija una variable de Windows" else "Si ves pantallas en negro. Afecta a todo AIO y pide reiniciarlo",
                    opengl, !DesktopRendererSettings.isExternallyControlled) { DesktopRendererSettings.setUseOpenGl(it); opengl = it },
                nota = "Lo de NVIDIA necesita una tarjeta RTX y activarlo también en la app de NVIDIA.",
            ),
            grupo(
                "Qué se ve",
                panel("reproductor:mas", "Reproductor", "Lo que sale sobre la película al cargar, al pausar y al mantener A.", "Abrir", sobreLaPelicula()),
                panel("ficha:mas", "Ficha de una película o serie", "Sus secciones, calificaciones y miniaturas.", "Abrir", meta()),
                panel("poster:mas", "Pósteres de otro servicio", "Un servicio como RPDB.", "Abrir", poster()),
                si("tamano", "Tamaño del archivo en las fuentes", "En la lista de fuentes", fuentes.showFileSizeBadges, cambiar = StreamBadgeSettingsRepository::setShowFileSizeBadges),
            ),
            grupo("Mantenimiento", filaCacheSeguir(), filaCacheP2p()),
            GrupoCineAjustes(
                "Botones del reproductor",
                d.botones.mapIndexed { i, b ->
                    FilaElemento(
                        "boton:${b.id}", b.nombre,
                        when (b) { BotonReproductor.Episodios -> "Solo en series"; BotonReproductor.ImagenEnImagen -> "También con R3 mantenido"; BotonReproductor.Subtitulos -> "También con Y"; BotonReproductor.Audio -> "También con X"; else -> "" },
                        b !in d.botonesOcultos,
                        cambiar = { on -> p.cambiar { it.copy(botonesOcultos = if (on) it.botonesOcultos - b else it.botonesOcultos + b) } },
                        subir = if (i > 0) ({ p.cambiar { it.moverBoton(b, -1) } }) else null,
                        bajar = if (i < d.botones.lastIndex) ({ p.cambiar { it.moverBoton(b, 1) } }) else null,
                        bloque = "botones", alSoltar = { h -> p.cambiar { it.moverBoton(b, h - i) } },
                    )
                },
                "En este orden, de izquierda a derecha. ··· (Ajustes) siempre va al final.",
            ),
        )
    }
}

/** La página donde se escribe el código, ya con el código puesto. */
internal fun paginaTrakt(pagina: String?, codigo: String?): String {
    val p = pagina?.takeIf { it.startsWith("https://") }?.trimEnd('/') ?: "https://trakt.tv/activate"
    return if (codigo != null && p.endsWith("trakt.tv/activate")) "$p/$codigo" else p
}

/** Por qué no funciona Trakt y qué hacer. null: nada falló. */
internal fun falloTrakt(f: TraktFailure?): String? = when (f) {
    null -> null
    TraktFailure.OFFLINE -> "No se pudo hablar con Trakt. Revisa tu internet."
    TraktFailure.BAD_CREDENTIALS -> "Trakt no reconoce tu Client ID o tu Client Secret. Cópialos otra vez en Configuración › Cuentas › Clave de Trakt."
    TraktFailure.RATE_LIMITED -> "Trakt pidió esperar porque hubo muchos intentos. Prueba de nuevo en unos minutos."
    TraktFailure.SERVICE_DOWN -> "Trakt no está respondiendo (es de su lado). Prueba más tarde."
    TraktFailure.CODE_EXPIRED -> "El código venció antes de usarse. Pide otro."
    TraktFailure.CODE_REJECTED -> "Trakt ya no acepta ese código. Pide otro."
    TraktFailure.DENIED -> "En la página de Trakt se eligió no dar permiso. Conecta otra vez y presiona Sí."
    TraktFailure.SESSION_EXPIRED -> "Tu sesión de Trakt venció. Conecta otra vez."
    TraktFailure.UNEXPECTED -> "Trakt contestó algo que no se entiende. Prueba otra vez en un momento."
}
