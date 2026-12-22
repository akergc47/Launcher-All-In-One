package com.aio.cine.nuvio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.aio.cine.reproductor.CalidadFuente
import com.aio.cine.reproductor.idiomasOfrecidos
import com.aio.cine.reproductor.nombreIdioma
import com.aio.cine.reproductor.AspectoVideo
import com.aio.cine.reproductor.BotonReproductor
import com.aio.cine.reproductor.DatosReproductor
import com.aio.sistema.FrecuenciaPantalla
import com.aio.cine.ClavesCine
import com.aio.cine.FilaBoton
import com.aio.cine.FilaCineAjuste
import com.aio.cine.FilaDato
import com.aio.cine.FilaElemento
import com.aio.cine.FilaInterruptor
import com.aio.cine.FilaIr
import com.aio.cine.FilaOpciones
import com.aio.cine.FilaTexto
import com.aio.cine.FilaVarias
import com.aio.cine.GrupoCineAjustes
import com.aio.cine.PaginaCine
import com.aio.cine.ServiciosCine
import com.nuvio.app.core.poster.CustomPosterScreen
import com.nuvio.app.core.poster.CustomPosterUrlRepository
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
import com.nuvio.app.features.watchprogress.ContinueWatchingClickAction
import com.nuvio.app.features.watchprogress.ContinueWatchingEnrichmentCache
import com.nuvio.app.features.watchprogress.ContinueWatchingPreferencesRepository
import com.nuvio.app.features.watchprogress.ContinueWatchingSortMode
import com.nuvio.app.features.watchprogress.WatchProgressRepository
import com.nuvio.app.features.watchprogress.WatchProgressSourceCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/*
 * Configuración › Cine: cada página arma sus filas leyendo los repositorios de Nuvio y sus acciones escriben en
 * ellos. No entran cuenta, perfiles, membresía, Watch Party ni Simkl; tampoco lo que en Windows no hace nada
 * (reproductor externo, motor y búfer de Android, ajustes de iOS), que se explica donde toca.
 */
internal class AjustesCineNuvio(private val servicios: () -> ServiciosCine) {
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // ── Debrid con código ──
    private var debridCodigo by mutableStateOf<CodigoDebrid?>(null)
    private var debridMensaje by mutableStateOf<String?>(null)
    private var debridTrabajo: Job? = null

    private class CodigoDebrid(val proveedor: String, val codigo: String, val url: String)

    // ── Claves de Configuración › Cuentas ──
    private var puestas = ClavesCine()

    /** Lo nuevo se pone; lo que se borró en AIO se borra en Nuvio solo si Nuvio aún tiene lo que puso AIO. */
    fun ponerClaves(c: ClavesCine) {
        fun pasar(nueva: String, antes: String, actual: () -> String, poner: (String) -> Unit) {
            when {
                nueva.isNotBlank() -> if (nueva != actual()) poner(nueva)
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
        puestas = c
    }

    @Composable
    fun pagina(p: PaginaCine): List<GrupoCineAjustes> = when (p) {
        PaginaCine.SesentaFps -> emptyList()
        PaginaCine.Reproduccion, PaginaCine.Contenido, PaginaCine.Integraciones, PaginaCine.Diseno -> indice(p)
        PaginaCine.Reproductor -> reproductor()
        PaginaCine.Fuentes -> fuentes()
        PaginaCine.Siguiente -> siguiente()
        PaginaCine.Segmentos -> segmentos()
        PaginaCine.Interfaz -> interfaz()
        PaginaCine.Audio -> audio()
        PaginaCine.Subtitulos -> subtitulos()
        PaginaCine.Video -> video()
        PaginaCine.Bufer -> bufer()
        PaginaCine.P2p -> p2p()
        PaginaCine.Complementos -> complementos()
        PaginaCine.Plugins -> plugins()
        PaginaCine.Tmdb -> tmdb()
        PaginaCine.MdbList -> mdblist()
        PaginaCine.Debrid -> debrid()
        PaginaCine.Usenet -> aviso(
            "Usenet", "Usenet no está disponible en Windows",
            "Nuvio solo reproduce Usenet en sus versiones móviles: aquí no hay nada que ajustar.",
        )
        PaginaCine.Seguimiento -> seguimiento()
        PaginaCine.Inicio -> inicio()
        PaginaCine.Meta -> meta()
        PaginaCine.SeguirViendo -> seguirViendo()
        PaginaCine.Poster -> poster()
        PaginaCine.Streams -> streams()
        PaginaCine.VistaPrevia -> listOf(
            grupo(
                "Vista previa al enfocar",
                si("vista:previa", "Vista previa al enfocar", "Al detenerte 3 s en un póster del Inicio, se abre a lo ancho con su tráiler", servicios().vistaPrevia(), cambiar = servicios().ponerVistaPrevia),
                nota = "El tráiler dura unos segundos, sin sonido. Si el título no tiene, se queda su imagen.",
            ),
        )
        PaginaCine.Notificaciones -> listOf(
            grupo(
                "Avisos",
                si("aviso:estreno", "Aviso de estreno en el Inicio", "Arriba a la derecha, cuando una serie de tu calendario estrena hoy, mañana o pasado mañana", servicios().avisoEstreno(), cambiar = servicios().ponerAvisoEstreno),
                nota = "Es un aviso dentro del Inicio de AIO, no una notificación de Windows.",
            ),
        )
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

    private fun aviso(grupo: String, titulo: String, explicacion: String) = listOf(grupo(grupo, FilaDato("aviso", titulo, explicacion)))

    private fun indice(p: PaginaCine) = listOf(
        GrupoCineAjustes(p.nombre, p.hijas.map { FilaIr("ir:${it.name}", it.nombre, "", it) }),
    )

    private fun segundos(n: Int) = "$n s"

    private fun decimal(x: Float): String = if (x % 1f == 0f) x.toInt().toString() else x.toString().trimEnd('0').replace('.', ',')

    // ───────────── Reproducción ─────────────

    @Composable
    private fun jugador() = remember { PlayerSettingsRepository.ensureLoaded(); PlayerSettingsRepository.uiState }.collectAsState().value

    /** Lo que el reproductor recuerda y Nuvio no tiene (los mismos ajustes que ··· en el reproductor). */
    private fun preferencias() = servicios().preferenciasReproductor

    @Composable
    private fun reproductor(): List<GrupoCineAjustes> {
        val a = jugador()
        val p = preferencias()
        val d = p.datos
        return listOf(
            grupo(
                "Recorrer la película",
                uno("paso", "Cuánto salta", "Cada toque de ← o →; LT y RT saltan cuatro veces más", DatosReproductor.Pasos, d.paso, ::segundos) { n -> p.cambiar { it.copy(paso = n) } },
                si("acelera", "Recorrer cada vez más rápido", "Al mantener ← o →", d.mantenerAcelera) { on -> p.cambiar { it.copy(mantenerAcelera = on) } },
                si("miniaturas", "Vista previa al recorrer", "La miniatura sobre la barra y las de los capítulos. No sale con P2P ni Usenet", d.vistaPrevia) { on -> p.cambiar { it.copy(vistaPrevia = on) } },
            ),
            grupo(
                "Mantener para acelerar",
                si("acelerar", "Mantener pulsado para acelerar", "A en el control, Espacio o el botón del mouse: mientras lo mantienes, el video va más rápido", a.holdToSpeedEnabled, cambiar = PlayerSettingsRepository::setHoldToSpeedEnabled),
                uno("acelerar:v", "Velocidad al mantener", "", listOf(1.25f, 1.5f, 1.75f, 2f, 2.5f, 3f), a.holdToSpeedValue, { "×${decimal(it)}" }, a.holdToSpeedEnabled, PlayerSettingsRepository::setHoldToSpeedValue),
                si("mouse", "Gestos del mouse", "Un clic pausa y la rueda cambia el volumen", d.gestosMouse) { on -> p.cambiar { it.copy(gestosMouse = on) } },
            ),
            grupo(
                "Reproductor",
                FilaDato("interno", "Reproductor de Cine", "El de Nuvio (mpv). En Windows no se puede elegir un reproductor externo ni otro motor.", "Interno"),
            ),
        )
    }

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
        return listOf(
            grupo(
                "Al pulsar Reproducir",
                uno("auto", "Cómo se elige la fuente", "Con «La mejor fuente» no eliges nada: se abre la que cumpla tu calidad, tu idioma y tus subtítulos; si ninguna cumple, sale la lista con la mejor arriba. Para elegirla a mano: X en la película y «Elegir la fuente»",
                    listOf(StreamAutoPlayMode.BEST_MATCH, StreamAutoPlayMode.FIRST_STREAM, StreamAutoPlayMode.REGEX_MATCH, StreamAutoPlayMode.MANUAL), a.streamAutoPlayMode, {
                    when (it) {
                        StreamAutoPlayMode.BEST_MATCH -> "La mejor fuente"
                        StreamAutoPlayMode.FIRST_STREAM -> "La primera fuente"
                        StreamAutoPlayMode.REGEX_MATCH -> "La que cumpla la expresión"
                        StreamAutoPlayMode.MANUAL -> "La elijo yo"
                    }
                }, elegir = PlayerSettingsRepository::setStreamAutoPlayMode),
                uno("calidad", "Calidad preferida", "La de la fuente automática", CalidadFuente.entries, p.datos.calidadFuente, { it.nombre }, a.streamAutoPlayMode == StreamAutoPlayMode.BEST_MATCH) { c -> p.cambiar { it.copy(calidadFuente = c) } },
                filaAudio(a), filaConSubtitulos(a), filaIdiomaSubtitulos(a),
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
            ),
            grupoIdiomas(),
            grupo(
                "Si la fuente falla",
                si("respaldo", "Probar la siguiente fuente", "Si la elegida no arranca", a.streamAutoPlayFallbackOnFailure, auto, PlayerSettingsRepository::setStreamAutoPlayFallbackOnFailure),
                uno("respaldo:n", "Cuántas fuentes probar", "", SOURCE_FALLBACK_MAX_SOURCES_RANGE.toList(), a.streamAutoPlayFallbackMaxSources, { "$it" },
                    auto && a.streamAutoPlayFallbackOnFailure, PlayerSettingsRepository::setStreamAutoPlayFallbackMaxSources),
                uno("respaldo:s", "Espera por cada fuente", "", (5..45 step 5).toList(), a.streamAutoPlayFallbackStartupTimeoutSeconds, ::segundos,
                    auto && a.streamAutoPlayFallbackOnFailure, PlayerSettingsRepository::setStreamAutoPlayFallbackStartupTimeoutSeconds),
            ),
            grupo(
                "Último enlace",
                si("reusar", "Reutilizar el último enlace", "Al seguir viendo, usa la misma fuente sin volver a buscar", a.streamReuseLastLinkEnabled, cambiar = PlayerSettingsRepository::setStreamReuseLastLinkEnabled),
                uno("reusar:h", "Cuánto se recuerda", "", listOf(1, 2, 3, 6, 12, 24, 48, 72, 168), a.streamReuseLastLinkCacheHours, {
                    when (it) { 1 -> "1 hora"; 168 -> "7 días"; else -> "$it horas" }
                }, a.streamReuseLastLinkEnabled, PlayerSettingsRepository::setStreamReuseLastLinkCacheHours),
            ),
        )
    }

    // ───── Tus idiomas (los comparten Fuentes, Audio y Subtítulos) ─────

    /** Los que se ofrecen: los tuyos y el elegido, o todos. */
    private fun ofrecidos(actual: String?): List<String> = preferencias().datos.let { idiomasOfrecidos(EleccionNuvio.Codigos, it.idiomas, it.todosLosIdiomas, actual) }

    private fun filaAudio(a: PlayerSettingsUiState) = uno(
        "audio1", "Idioma de audio preferido", "La pista que se pone sola y lo que busca la fuente automática",
        listOf(AudioLanguageOption.DEFAULT, AudioLanguageOption.DEVICE, AudioLanguageOption.ORIGINAL) + ofrecidos(a.preferredAudioLanguage), a.preferredAudioLanguage, ::nombreAudio,
        elegir = PlayerSettingsRepository::setPreferredAudioLanguage,
    )

    private fun nombreAudio(c: String?) = when (c) {
        null -> "Ninguno"
        AudioLanguageOption.DEFAULT -> "El del archivo"
        AudioLanguageOption.DEVICE -> "El de Windows"
        AudioLanguageOption.ORIGINAL -> "El original"
        else -> nombreIdioma(c)
    }

    private fun filaConSubtitulos(a: PlayerSettingsUiState) = si(
        "subs", "Subtítulos", "Se ponen solos al empezar", a.preferredSubtitleLanguage != SubtitleLanguageOption.NONE,
    ) { EleccionNuvio.ponerSubtitulos(it, preferencias()) }

    private fun filaIdiomaSubtitulos(a: PlayerSettingsUiState): FilaCineAjuste {
        val con = a.preferredSubtitleLanguage != SubtitleLanguageOption.NONE
        // apagados se ve el que volverá al encenderlos
        val actual = if (con) a.preferredSubtitleLanguage else preferencias().datos.idiomaSubtitulos ?: EleccionNuvio.idiomaDe(a.preferredAudioLanguage)
        return uno(
            "sub1", "Idioma de los subtítulos", "El que se pone solo", listOf(SubtitleLanguageOption.DEVICE, SubtitleLanguageOption.FORCED) + ofrecidos(actual), actual, ::nombreSubtitulo, con,
        ) { it?.let(PlayerSettingsRepository::setPreferredSubtitleLanguage) }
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
            varios("mios", "Tus idiomas", "Los únicos que salen en estas listas y en los subtítulos del reproductor", orden, d.idiomas, { nombreIdioma(it) }, "Ninguno") { l ->
                // al menos uno
                if (l.isNotEmpty()) p.cambiar { it.copy(idiomas = l) }
            },
            si("todos", "Mostrar todos los idiomas", "También los que no son tuyos. En el reproductor hay un botón para verlos solo esa vez", d.todosLosIdiomas) { on -> p.cambiar { it.copy(todosLosIdiomas = on) } },
        )
    }

    @Composable
    private fun siguiente(): List<GrupoCineAjustes> {
        val a = jugador()
        val porcentaje = a.nextEpisodeThresholdMode == NextEpisodeThresholdMode.PERCENTAGE
        return listOf(
            grupo(
                "Siguiente episodio",
                si("sig", "Reproducir el siguiente episodio", "Al terminar, empieza el que sigue", a.streamAutoPlayNextEpisodeEnabled, cambiar = PlayerSettingsRepository::setStreamAutoPlayNextEpisodeEnabled),
                si("sig:primera", "Si no hay fuente preferida, usar la primera", "Con la selección de fuentes en Manual", a.streamAutoPlayNextEpisodeFallbackEnabled,
                    a.streamAutoPlayMode == StreamAutoPlayMode.MANUAL, PlayerSettingsRepository::setStreamAutoPlayNextEpisodeFallbackEnabled),
                si("sig:pre", "Buscar sus fuentes antes", "Las pide antes de que acabe el episodio", a.preloadNextEpisodeSources, cambiar = PlayerSettingsRepository::setPreloadNextEpisodeSources),
                uno("sig:modo", "Cuándo se ofrece", "", NextEpisodeThresholdMode.entries, a.nextEpisodeThresholdMode, {
                    if (it == NextEpisodeThresholdMode.PERCENTAGE) "Por porcentaje visto" else "Minutos antes del final"
                }, elegir = PlayerSettingsRepository::setNextEpisodeThresholdMode),
                if (porcentaje) uno("sig:pct", "Porcentaje visto", "Si el episodio no trae marcas de créditos", (0..6).map { 97f + it * 0.5f }, a.nextEpisodeThresholdPercent, { "${decimal(it)} %" }, elegir = PlayerSettingsRepository::setNextEpisodeThresholdPercent)
                else uno("sig:min", "Minutos antes del final", "Si el episodio no trae marcas de créditos", (0..7).map { it * 0.5f }, a.nextEpisodeThresholdMinutesBeforeEnd, { "${decimal(it)} min" }, elegir = PlayerSettingsRepository::setNextEpisodeThresholdMinutesBeforeEnd),
            ),
            grupo(
                "Grupo de fuentes",
                si("binge", "Preferir el mismo grupo", "La misma calidad y lanzamiento que el episodio anterior", a.streamAutoPlayPreferBingeGroup, cambiar = PlayerSettingsRepository::setStreamAutoPlayPreferBingeGroup),
                si("binge:reusar", "Recordar el grupo", "También al volver otro día", a.streamAutoPlayReuseBingeGroup, a.streamAutoPlayPreferBingeGroup, PlayerSettingsRepository::setStreamAutoPlayReuseBingeGroup),
            ),
            grupo(
                "¿Sigues viendo?",
                si("sigues", "Preguntar si sigues viendo", "Después de varios episodios seguidos sin tocar nada", a.stillWatchingEnabled, cambiar = PlayerSettingsRepository::setStillWatchingEnabled),
                uno("sigues:n", "Después de", "", (MIN_STILL_WATCHING_EPISODE_THRESHOLD..MAX_STILL_WATCHING_EPISODE_THRESHOLD).toList(), a.stillWatchingEpisodeThreshold,
                    { "$it episodios" }, a.stillWatchingEnabled, PlayerSettingsRepository::setStillWatchingEpisodeThreshold),
            ),
        )
    }

    @Composable
    private fun segmentos(): List<GrupoCineAjustes> {
        val a = jugador()
        fun tipo(t: AutoSkipSegmentType, nombre: String) = si("auto:${t.name}", nombre, "", t in a.autoSkipSegmentTypes, a.skipIntroEnabled) {
            PlayerSettingsRepository.setAutoSkipSegmentTypeEnabled(t, it)
        }
        return listOf(
            grupo("Saltar segmentos", si("saltar", "Botón para saltar", "Intro, resumen y créditos cuando hay marcas", a.skipIntroEnabled, cambiar = PlayerSettingsRepository::setSkipIntroEnabled)),
            grupo(
                "Saltar sin preguntar",
                tipo(AutoSkipSegmentType.INTRO, "Intro"), tipo(AutoSkipSegmentType.RECAP, "Resumen"),
                tipo(AutoSkipSegmentType.OUTRO, "Créditos del episodio"), tipo(AutoSkipSegmentType.MOVIE_CREDITS, "Créditos de la película"),
            ),
            grupo(
                "AnimeSkip",
                si("animeskip", "Marcas de AnimeSkip", "Para anime; pide tu propio Client ID", a.animeSkipEnabled, cambiar = PlayerSettingsRepository::setAnimeSkipEnabled),
                FilaTexto("animeskip:id", "Client ID de AnimeSkip", "Se crea en anime-skip.com", a.animeSkipClientId, "Client ID", activa = a.animeSkipEnabled,
                    guardar = PlayerSettingsRepository::setAnimeSkipClientId),
            ),
        )
    }

    @Composable
    private fun interfaz(): List<GrupoCineAjustes> {
        val a = jugador()
        val p = preferencias()
        val d = p.datos
        return listOf(
            grupo(
                "Mientras carga",
                si("carga", "Pantalla de carga", "El arte del título mientras arranca", a.showLoadingOverlay, cambiar = PlayerSettingsRepository::setShowLoadingOverlay),
                si("estado", "Estado de la carga", "Qué está haciendo el reproductor", a.showPlayerLoadingStatus, cambiar = PlayerSettingsRepository::setShowPlayerLoadingStatus),
            ),
            grupo(
                "Durante el video",
                si("pausa", "Información al pausar", "Título y sinopsis sobre el video en pausa", a.pauseOverlayEnabled, cambiar = PlayerSettingsRepository::setPauseOverlayEnabled),
                si("padres", "Guía parental", "Avisos de contenido al empezar", a.showParentalGuide, cambiar = PlayerSettingsRepository::setShowParentalGuide),
                si("titulo", "Nombre del capítulo", "Junto al tiempo, debajo de la barra", a.chapterTitleEnabled, cambiar = PlayerSettingsRepository::setChapterTitleEnabled),
                si("segmentos", "Intro y créditos de color en la barra", "Cuando se sabe dónde están", d.segmentosEnBarra) { on -> p.cambiar { it.copy(segmentosEnBarra = on) } },
                si("fin", "A qué hora termina", "«Termina a las 11:39 pm», arriba a la derecha", d.horaFin) { on -> p.cambiar { it.copy(horaFin = on) } },
                si("hora", "La hora, al pausar", "Arriba a la derecha", d.horaActual) { on -> p.cambiar { it.copy(horaActual = on) } },
                si("datos", "Datos técnicos encima del video", "Códec, bitrate, descarga y decodificador", d.datosEncima) { on -> p.cambiar { it.copy(datosEncima = on) } },
            ),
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
                    )
                },
                "En este orden, de izquierda a derecha. ··· (Ajustes) siempre va al final.",
            ),
        )
    }

    @Composable
    private fun audio(): List<GrupoCineAjustes> {
        val a = jugador()
        val p = preferencias()
        val d = p.datos
        return listOf(
            grupo(
                "Idioma del audio",
                filaAudio(a),
                uno("audio2", "Segunda opción", "Si no está el preferido", listOf(null, AudioLanguageOption.ORIGINAL) + ofrecidos(a.secondaryPreferredAudioLanguage), a.secondaryPreferredAudioLanguage, ::nombreAudio,
                    elegir = PlayerSettingsRepository::setSecondaryPreferredAudioLanguage),
            ),
            grupoIdiomas(),
            grupo(
                "Sonido",
                si("suave", "Reducir los sonidos fuertes", "Baja las explosiones y sube lo que casi no se oye", d.suave) { on -> p.cambiar { it.copy(suave = on) } },
                uno("dialogo", "Realzar el diálogo", "Sube las voces y baja los graves", listOf(0, 1, 2), d.dialogo, { listOf("Apagado", "Realzar", "Realzar más")[it] }) { n -> p.cambiar { it.copy(dialogo = n) } },
                uno("ganancia", "Amplificación", "Para lo que se oye muy bajo aun con el volumen al máximo", (0..DatosReproductor.GananciaMaxima).toList(), d.ganancia, { "$it dB" }) { n -> p.cambiar { it.copy(ganancia = n) } },
                nota = "Se oyen desde la siguiente película, o al momento si los cambias en ··· › Audio del reproductor.",
            ),
            grupo(
                "Retardo de audio",
                si("retardo", "Recordar el retardo entre películas", "El que pones en ··· › Audio del reproductor", d.recordarAudio) { on -> p.cambiar { it.copy(recordarAudio = on) } },
                si("retardo:cada", "Uno distinto para cada salida de audio", "Por ejemplo, audífonos Bluetooth y altavoces", d.porDispositivo, d.recordarAudio) { on -> p.cambiar { it.copy(porDispositivo = on) } },
            ),
        )
    }

    private fun nombreColor(c: Color): String {
        val colores = listOf("Blanco", "Amarillo", "Cian", "Coral", "Verde menta", "Morado", "Naranja", "Verde", "Azul", "Negro")
        val i = SubtitleColorSwatches.indexOfFirst { it == c.copy(alpha = 1f) }
        return colores.getOrNull(i) ?: if (c.copy(alpha = 1f) == Color.Black) "Negro" else "Personalizado"
    }

    @Composable
    private fun subtitulos(): List<GrupoCineAjustes> {
        val a = jugador()
        val e = a.subtitleStyle
        fun estilo(n: SubtitleStyleState) = PlayerSettingsRepository.setSubtitleStyle(n)
        fun apariencia(n: com.nuvio.app.features.player.SubtitleAppearance) = estilo(e.copy(appearance = n))
        // la lista de tipografías se vuelve a leer al importar (cambia la elegida o se vuelve a abrir la página)
        val letras = remember(e.appearance.fontId) { SubtitleFonts.installed() }
        remember { AutoSyncPreferencesRepository.ensureLoaded(); runCatching { ensureAudioSyncInitialized() } }
        val auto by AutoSyncPreferencesRepository.preferredSubtitleAutoSyncOnStart.collectAsState()
        val agresiva by AutoSyncPreferencesRepository.aggressiveMode.collectAsState()
        val tolerancia by AutoSyncPreferencesRepository.syncToleranceMs.collectAsState()
        val porAudio by AudioSyncSettings.fallbackEnabled.collectAsState()
        val muestreo by AudioSyncSettings.samplingMode.collectAsState()
        val modelo by SubtitleSyncStatus.speechModel.collectAsState()

        val colores = (SubtitleColorSwatches + Color.Black).distinct()
        fun color(clave: String, titulo: String, actual: Color, activa: Boolean = true, poner: (Color) -> Unit) =
            uno(clave, titulo, "", colores, actual.copy(alpha = 1f), ::nombreColor, activa, poner)
        val opacidades = listOf(0, 25, 50, 75, 100)
        fun opacidad(clave: String, titulo: String, actual: Color, activa: Boolean = true, poner: (Color) -> Unit) =
            uno(clave, titulo, "", opacidades, opacidades.minBy { kotlin.math.abs(it - actual.alpha * 100) }, { "$it %" }, activa) { poner(actual.copy(alpha = it / 100f)) }

        val tipografias = listOf("default") + letras.map { it.id }

        return listOf(
            grupo(
                "Idioma",
                filaConSubtitulos(a), filaIdiomaSubtitulos(a),
                uno("sub2", "Segunda opción", "Si no hay en el preferido", listOf(null, SubtitleLanguageOption.FORCED) + ofrecidos(a.secondaryPreferredSubtitleLanguage), a.secondaryPreferredSubtitleLanguage, ::nombreSubtitulo,
                    elegir = PlayerSettingsRepository::setSecondaryPreferredSubtitleLanguage),
                si("forzados", "Usar subtítulos forzados", "Cuando el audio ya está en tu idioma", e.useForcedSubtitles) { estilo(e.copy(useForcedSubtitles = it)) },
                si("sdh", "Quitar descripciones para sordos", "Borra [música], (risas) y nombres de quien habla", e.stripSdh) { estilo(e.copy(stripSdh = it)) },
            ),
            grupoIdiomas(),
            grupo(
                "Letra",
                uno("fuente", "Tipografía", "Las importadas se guardan en tu PC", tipografias, e.appearance.fontId,
                    { id -> letras.firstOrNull { it.id == id }?.name ?: "Predeterminada" }) { apariencia(e.appearance.copy(fontId = it)) },
                FilaBoton("importar", "Importar tipografía", "Un archivo .ttf u .otf de tu PC", "Elegir archivo") {
                    importarLetra()?.let { id -> apariencia(PlayerSettingsRepository.uiState.value.subtitleStyle.appearance.copy(fontId = id)) }
                },
                if (e.appearance.fontId != "default") FilaBoton("borrarletra", "Borrar la tipografía elegida", "", "Borrar", confirmar = "Se quita de la lista de tipografías.") {
                    SubtitleFonts.remove(e.appearance.fontId)
                    apariencia(e.appearance.copy(fontId = "default"))
                } else null,
                preferencias().let { p ->
                    uno("guardado", "Estilo guardado", "Los que guardas con nombre en ··· › Subtítulos del reproductor", p.datos.estilos, p.estiloDe(e.comoEstilo()), { it?.nombre ?: "Personalizado" }) { x ->
                        if (x != null) { p.elegirEstilo(x.id); estilo(e.conEstilo(x)) }
                    }
                },
                uno("tam", "Tamaño", "", (subtitleFontSizeRangeSp step 2).toList(), e.fontSizeSp, { "$it" }) { estilo(e.copy(fontSizeSp = it)) },
                si("negrita", "Negrita", "", e.bold) { estilo(e.copy(bold = it)) },
                color("color", "Color del texto", e.textColor) { estilo(e.copy(textColor = it.copy(alpha = e.textColor.alpha))) },
                opacidad("opacidad", "Opacidad del texto", e.textColor) { estilo(e.copy(textColor = it)) },
                uno("alto", "Distancia desde abajo", "", (0..200 step 5).toList(), e.bottomOffset, { "$it" }) { estilo(e.copy(bottomOffset = it)) },
            ),
            grupo(
                "Contorno, fondo y sombra",
                si("contorno", "Contorno", "", e.outlineEnabled) { estilo(e.copy(outlineEnabled = it)) },
                color("contorno:c", "Color del contorno", e.outlineColor, e.outlineEnabled) { estilo(e.copy(outlineColor = it)) },
                uno("contorno:g", "Grosor del contorno", "", subtitleOutlineWidthRange.toList(), e.outlineWidth, { "$it" }, e.outlineEnabled) { estilo(e.copy(outlineWidth = it)) },
                color("fondo", "Color del fondo", if (e.backgroundColor.alpha == 0f) Color.Black else e.backgroundColor) {
                    estilo(e.copy(backgroundColor = it.copy(alpha = e.backgroundColor.alpha.takeIf { x -> x > 0f } ?: 0.5f)))
                },
                opacidad("fondo:o", "Opacidad del fondo", e.backgroundColor) { estilo(e.copy(backgroundColor = it)) },
                uno("fondo:r", "Esquinas del fondo", "", (0..24 step 2).toList(), e.appearance.backgroundRadius, { "$it" }) { apariencia(e.appearance.copy(backgroundRadius = it)) },
                si("sombra", "Sombra", "", e.appearance.shadowEnabled) { apariencia(e.appearance.copy(shadowEnabled = it)) },
                uno("sombra:o", "Opacidad de la sombra", "", opacidades, opacidades.minBy { kotlin.math.abs(it - e.appearance.shadowOpacity) }, { "$it %" }, e.appearance.shadowEnabled) {
                    apariencia(e.appearance.copy(shadowOpacity = it))
                },
                uno("sombra:t", "Tamaño de la sombra", "", (1..8).toList(), e.appearance.shadowSize, { "$it" }, e.appearance.shadowEnabled) { apariencia(e.appearance.copy(shadowSize = it)) },
                FilaBoton("restablecer", "Restablecer la apariencia", "Letra, colores, contorno, fondo y sombra", "Restablecer", confirmar = "Se pierde la apariencia actual de los subtítulos.") {
                    estilo(e.resetAppearance())
                },
            ),
            grupo(
                "Avanzado",
                si("libass", "Estilos de los subtítulos ASS (libass)", "Respeta posiciones y letras de los subtítulos de anime", a.useLibass, cambiar = PlayerSettingsRepository::setUseLibass),
                si("ass:propio", "Aplicar mi apariencia a los ASS", "", e.appearance.customizeAss, a.useLibass) { apariencia(e.appearance.copy(customizeAss = it)) },
            ),
            grupo(
                "Sincronización automática",
                si("sync", "Sincronizar al empezar", "Ajusta el tiempo de los subtítulos externos", auto, cambiar = AutoSyncPreferencesRepository::setPreferredSubtitleAutoSyncOnStart),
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

    @Composable
    private fun video(): List<GrupoCineAjustes> {
        val a = jugador()
        val p = preferencias()
        val d = p.datos
        return listOf(
            grupo(
                "Pantalla",
                uno("aspecto", "Relación de aspecto", "Cómo llena el video la pantalla", AspectoVideo.entries, aspecto(a.resizeMode, d.recorteAutomatico), {
                    when (it) { AspectoVideo.Ajustar -> "Ajustar (original)"; AspectoVideo.RecorteAutomatico -> "Recorte automático"; AspectoVideo.Recortar -> "Recortar"; AspectoVideo.ZoomLigero -> "Zoom ligero"; AspectoVideo.Estirar -> "Estirar" }
                }) { n -> p.cambiar { it.copy(recorteAutomatico = n == AspectoVideo.RecorteAutomatico) }; PlayerSettingsRepository.setResizeMode(n.deNuvio()) },
                si("frecuencia", "Igualar la frecuencia del monitor", "Mientras ves la película, el monitor cambia a una frecuencia múltiplo de sus cuadros (24 fps → 48, 72, 120 o 144 Hz) y después regresa. La pantalla parpadea al cambiar", d.igualarFrecuencia) { on -> p.cambiar { it.copy(igualarFrecuencia = on) } }
                    .takeIf { FrecuenciaPantalla.disponible },
            ),
            grupo(
                "Decodificación",
                uno("decoder", "Decodificador", "Qué se usa para decodificar el video", listOf(0, 1, 2), a.decoderPriority, {
                    when (it) { 0 -> "Solo el del equipo"; 1 -> "Preferir el del equipo"; else -> "Preferir el de la app" }
                }, elegir = PlayerSettingsRepository::setDecoderPriority),
            ),
            grupo(
                "NVIDIA RTX",
                si("rtx:sr", "RTX Video Super Resolution", "Reescala el video con la tarjeta NVIDIA RTX", a.nvidiaRtxSuperResolutionEnabled, cambiar = PlayerSettingsRepository::setNvidiaRtxSuperResolutionEnabled),
                si("rtx:hdr", "RTX Video HDR", "Convierte SDR a HDR en monitores HDR", a.nvidiaRtxHdrEnabled, cambiar = PlayerSettingsRepository::setNvidiaRtxHdrEnabled),
                nota = "Necesita una tarjeta RTX y activarlo también en la app de NVIDIA.",
            ),
        )
    }

    private var bytesLimpiados by mutableStateOf<String?>(null)

    @Composable
    private fun bufer(): List<GrupoCineAjustes> = listOf(
        grupo(
            "Búfer",
            FilaDato("bufer", "Tamaño del búfer", "Fijo en Windows: hasta 150 MB por delante y 50 MB por detrás. Los ajustes de búfer de Nuvio son solo de Android.", "Fijo"),
        ),
        grupo("Caché", filaCacheP2p(), filaCacheSeguir()),
    )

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
        if (!P2pSettingsRepository.isVisible) return aviso("P2P", "P2P no está disponible", "Esta compilación no lo incluye.")
        val encender = if (!s.p2pEnabled) FilaBoton(
            "p2p", "Reproducir torrents (P2P)", "Apagado", "Activar",
            confirmar = "Con P2P tu dirección IP la ven los demás pares y también compartes lo que descargas. Actívalo solo si lo que ves es legal donde estás.",
        ) { P2pSettingsRepository.setP2pEnabled(true) }
        else si("p2p", "Reproducir torrents (P2P)", "Encendido", true) { P2pSettingsRepository.setP2pEnabled(it) }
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
                filaCacheP2p(),
            ),
        )
    }

    // ───────────── Contenido y servicios ─────────────

    @Composable
    private fun complementos(): List<GrupoCineAjustes> {
        val recientes by remember { SearchHistoryRepository.ensureLoaded(); SearchHistoryRepository.enabled }.collectAsState()
        val addons by AddonRepository.uiState.collectAsState()
        return listOf(
            grupo(
                "Complementos",
                FilaIr("ir:complementos", "Instalar, ordenar y configurar", "En Cine › Complementos · ${addons.addons.size} instalados", null),
            ),
            grupo("Búsqueda", si("recientes", "Guardar búsquedas recientes", "Se ven al abrir Buscar", recientes, cambiar = SearchHistoryRepository::setEnabled)),
        )
    }

    @Composable
    private fun plugins(): List<GrupoCineAjustes> {
        val s by remember { PluginRepository.initialize(); PluginRepository.uiState }.collectAsState()
        return listOf(
            grupo(
                "Plugins",
                si("plugins", "Usar plugins", "Proveedores de fuentes de repositorios", s.pluginsEnabled, cambiar = PluginRepository::setPluginsEnabled),
                si("plugins:grupo", "Agrupar las fuentes por repositorio", "", s.groupStreamsByRepository, s.pluginsEnabled, PluginRepository::setGroupStreamsByRepository),
                FilaIr("ir:complementos", "Repositorios y proveedores", "En Cine › Complementos · ${s.repositories.size} repositorios", null),
            ),
        )
    }

    private val idiomasTmdb = listOf("es-MX", "es-ES", "en", "pt-BR", "pt-PT", "fr", "de", "it", "ja", "ko", "zh-CN", "ru", "nl", "pl", "tr", "ar", "hi")

    @Composable
    private fun tmdb(): List<GrupoCineAjustes> {
        val t by remember { TmdbSettingsRepository.ensureLoaded(); TmdbSettingsRepository.uiState }.collectAsState()
        val conClave = t.apiKey.isNotBlank() || TmdbConfig.API_KEY.isNotBlank()
        fun parte(clave: String, titulo: String, explicacion: String, valor: Boolean, cambiar: (Boolean) -> Unit) =
            si(clave, titulo, explicacion, valor, t.enabled, cambiar)
        return listOf(
            grupo(
                "TMDB",
                si("tmdb", "Enriquecer con TMDB", if (conClave) "Completa las fichas con datos de TMDB" else "Necesita tu clave de TMDB (Configuración › Cuentas)",
                    t.enabled, conClave || t.enabled, TmdbSettingsRepository::setEnabled),
                uno("tmdb:idioma", "Idioma de los datos", "", if (t.language in idiomasTmdb) idiomasTmdb else idiomasTmdb + t.language, t.language, ::nombreIdioma,
                    t.enabled, TmdbSettingsRepository::setLanguage),
            ),
            grupo(
                "Qué se toma de TMDB",
                parte("t:trailers", "Tráileres", "", t.useTrailers, TmdbSettingsRepository::setUseTrailers),
                parte("t:arte", "Imágenes", "Fondos, logotipos y pósteres", t.useArtwork, TmdbSettingsRepository::setUseArtwork),
                parte("t:basico", "Información básica", "Título, sinopsis y géneros", t.useBasicInfo, TmdbSettingsRepository::setUseBasicInfo),
                parte("t:detalles", "Detalles", "Duración, estado, país e idioma", t.useDetails, TmdbSettingsRepository::setUseDetails),
                parte("t:reparto", "Reparto y equipo", "", t.useCredits, TmdbSettingsRepository::setUseCredits),
                parte("t:prod", "Productoras", "", t.useProductions, TmdbSettingsRepository::setUseProductions),
                parte("t:cadenas", "Cadenas", "", t.useNetworks, TmdbSettingsRepository::setUseNetworks),
                parte("t:episodios", "Episodios", "", t.useEpisodes, TmdbSettingsRepository::setUseEpisodes),
                parte("t:temporadas", "Pósteres de temporada", "", t.useSeasonPosters, TmdbSettingsRepository::setUseSeasonPosters),
                parte("t:similares", "Más como esto", "", t.useMoreLikeThis, TmdbSettingsRepository::setUseMoreLikeThis),
                parte("t:colecciones", "Sagas y colecciones", "", t.useCollections, TmdbSettingsRepository::setUseCollections),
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
                "Calificaciones que se muestran",
                *proveedores.map { (id, nombre) ->
                    si("mdb:$id", nombre, "", m.isProviderEnabled(id), m.enabled) { MdbListSettingsRepository.setProviderEnabled(id, it) }
                }.toTypedArray(),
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
                "Preferidas (primero en la lista)",
                lista("d:p:res", "Resoluciones", DebridStreamResolution.entries, p.preferredResolutions, { it.label }, "Ninguna") { preferencias(p.copy(preferredResolutions = it)) },
                lista("d:p:cal", "Calidades", DebridStreamQuality.entries, p.preferredQualities, { it.label }, "Ninguna") { preferencias(p.copy(preferredQualities = it)) },
                lista("d:p:vis", "Imagen", DebridStreamVisualTag.entries, p.preferredVisualTags, { it.label }, "Ninguna") { preferencias(p.copy(preferredVisualTags = it)) },
                lista("d:p:aud", "Audio", DebridStreamAudioTag.entries, p.preferredAudioTags, { it.label }, "Ninguno") { preferencias(p.copy(preferredAudioTags = it)) },
                lista("d:p:can", "Canales", DebridStreamAudioChannel.entries, p.preferredAudioChannels, { it.label }, "Ninguno") { preferencias(p.copy(preferredAudioChannels = it)) },
                lista("d:p:cod", "Códecs", DebridStreamEncode.entries, p.preferredEncodes, { it.label }, "Ninguno") { preferencias(p.copy(preferredEncodes = it)) },
                lista("d:p:idi", "Idiomas", DebridStreamLanguage.entries, p.preferredLanguages, { nombreIdioma(it.code) }, "Ninguno") { preferencias(p.copy(preferredLanguages = it)) },
            ),
            grupo(
                "Obligatorias (solo estas)",
                lista("d:r:res", "Resoluciones", DebridStreamResolution.entries, p.requiredResolutions, { it.label }, "Cualquiera") { preferencias(p.copy(requiredResolutions = it)) },
                lista("d:r:cal", "Calidades", DebridStreamQuality.entries, p.requiredQualities, { it.label }, "Cualquiera") { preferencias(p.copy(requiredQualities = it)) },
                lista("d:r:vis", "Imagen", DebridStreamVisualTag.entries, p.requiredVisualTags, { it.label }, "Cualquiera") { preferencias(p.copy(requiredVisualTags = it)) },
                lista("d:r:aud", "Audio", DebridStreamAudioTag.entries, p.requiredAudioTags, { it.label }, "Cualquiera") { preferencias(p.copy(requiredAudioTags = it)) },
                lista("d:r:can", "Canales", DebridStreamAudioChannel.entries, p.requiredAudioChannels, { it.label }, "Cualquiera") { preferencias(p.copy(requiredAudioChannels = it)) },
                lista("d:r:cod", "Códecs", DebridStreamEncode.entries, p.requiredEncodes, { it.label }, "Cualquiera") { preferencias(p.copy(requiredEncodes = it)) },
                lista("d:r:idi", "Idiomas", DebridStreamLanguage.entries, p.requiredLanguages, { nombreIdioma(it.code) }, "Cualquiera") { preferencias(p.copy(requiredLanguages = it)) },
            ),
            grupo(
                "Excluidas (no se muestran)",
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
            ),
            grupo(
                "Cómo se escriben las fuentes",
                FilaTexto("d:nombre", "Plantilla del nombre", "", d.streamNameTemplate, "", activa = d.enabled, guardar = DebridSettingsRepository::setStreamNameTemplate),
                FilaTexto("d:desc", "Plantilla de la descripción", "", d.streamDescriptionTemplate, "", activa = d.enabled, guardar = DebridSettingsRepository::setStreamDescriptionTemplate),
                FilaBoton("d:plantillas", "Restablecer las plantillas", "", "Restablecer") { DebridSettingsRepository.resetStreamTemplates() },
            ),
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
            !TraktAuthRepository.hasRequiredCredentials() -> grupo(
                "Trakt", FilaDato("trakt", "Trakt no está configurado", "Esta compilación de AIO no trae las credenciales de Trakt.", "No disponible"),
            )
            conTrakt -> grupo(
                "Trakt",
                FilaBoton("trakt", "Conectado" + (t.username?.let { " como $it" } ?: ""), "", "Desconectar", confirmar = "Se cierra la sesión de Trakt en este equipo.") {
                    TraktAuthRepository.onDisconnectRequested()
                },
            )
            t.pendingDeviceUserCode != null -> grupo(
                "Trakt",
                FilaBoton("trakt", "Código: ${t.pendingDeviceUserCode}", "Escríbelo en ${t.pendingDeviceVerificationUrl}; se conecta solo", "Abrir página") {
                    (TraktAuthRepository.pendingAuthorizationUrl() ?: t.pendingDeviceVerificationUrl)?.let(servicios().abrirEnlace)
                },
                FilaBoton("trakt:no", "Cancelar", "", "Cancelar") { TraktAuthRepository.onCancelAuthorization() },
                nota = t.errorMessage,
            )
            else -> grupo(
                "Trakt",
                FilaBoton("trakt", "Conectar Trakt", "Con un código, desde el navegador", if (t.isLoading) "Un momento…" else "Conectar", activa = !t.isLoading) {
                    TraktAuthRepository.onConnectRequested()?.let(servicios().abrirEnlace)
                },
                nota = t.errorMessage,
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
        val catalogos = h.items.mapIndexed { i, c ->
            FilaElemento(
                "cat:${c.key}", c.displayTitle, c.addonName, c.enabled,
                cambiar = { HomeCatalogSettingsRepository.setEnabled(c.key, it) },
                subir = if (c.canReorder && i > 0) ({ HomeCatalogSettingsRepository.moveUp(c.key) }) else null,
                bajar = if (c.canReorder && i < h.items.lastIndex) ({ HomeCatalogSettingsRepository.moveDown(c.key) }) else null,
                renombrar = { HomeCatalogSettingsRepository.setCustomTitle(c.key, it) },
            )
        }
        return listOf(
            grupo(
                "Portada e inicio",
                si("portada", "Portada destacada", "El título grande de arriba, el del póster enfocado", h.heroEnabled, cambiar = HomeCatalogSettingsRepository::setHeroEnabled),
                si("tipo", "Tipo en el nombre del catálogo", "«Popular · Películas»", h.showCatalogType, cambiar = HomeCatalogSettingsRepository::setShowCatalogType),
                si("estrenados", "Ocultar lo no estrenado", "", h.hideUnreleasedContent, cambiar = HomeCatalogSettingsRepository::setHideUnreleasedContent),
                si("orden", "Seguir el orden de los complementos", "", h.followAddonsOrder, cambiar = HomeCatalogSettingsRepository::setFollowAddonsOrder),
            ),
            GrupoCineAjustes(
                "Catálogos",
                if (catalogos.isEmpty()) listOf(FilaDato("nada", "Aún no hay catálogos", "Instala un complemento y abre Cine › Inicio.")) else catalogos,
            ),
            grupo(
                "Restablecer",
                FilaBoton("inicio:reset", "Volver al orden original", "Nombres, orden y visibilidad", "Restablecer", confirmar = "Se pierden tus cambios a los catálogos.") {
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
                *seccionesFicha.map { (clave, nombre) ->
                    si("sec:${clave.name}", nombre, "", m.items.firstOrNull { it.key == clave }?.enabled != false) { MetaScreenSettingsRepository.setEnabled(clave, it) }
                }.toTypedArray(),
            ),
            grupo(
                "Calificaciones y episodios",
                si("calificaciones", "Calificaciones en la ficha", "IMDb y las de MDBList", m.showOverallRatings, cambiar = MetaScreenSettingsRepository::setShowOverallRatings),
                si("desenfocar", "Desenfocar episodios no vistos", "Las miniaturas, para no ver adelantos", m.blurUnwatchedEpisodes, cambiar = MetaScreenSettingsRepository::setBlurUnwatchedEpisodes),
                nota = "El fondo, las transiciones y la forma de las tarjetas de la ficha son de AIO.",
            ),
        )
    }

    @Composable
    private fun seguirViendo(): List<GrupoCineAjustes> {
        val c by remember { ContinueWatchingPreferencesRepository.ensureLoaded(); ContinueWatchingPreferencesRepository.uiState }.collectAsState()
        val r = ContinueWatchingPreferencesRepository
        return listOf(
            grupo(
                "Seguir viendo",
                si("sv", "Mostrar «Seguir viendo»", "En el inicio de Cine", c.isVisible, cambiar = r::setVisible),
                uno("sv:orden", "Orden", "", listOf(ContinueWatchingSortMode.DEFAULT, ContinueWatchingSortMode.STREAMING_STYLE),
                    if (c.sortMode == ContinueWatchingSortMode.DEFAULT) c.sortMode else ContinueWatchingSortMode.STREAMING_STYLE,
                    { if (it == ContinueWatchingSortMode.DEFAULT) "Lo más reciente primero" else "Lo que aún no sale, al final" }, c.isVisible, r::setSortMode),
                uno("sv:accion", "Al elegir un título", "", listOf(ContinueWatchingClickAction.STREAM, ContinueWatchingClickAction.DETAILS), 
                    if (c.clickAction == ContinueWatchingClickAction.STREAM) c.clickAction else ContinueWatchingClickAction.DETAILS,
                    { if (it == ContinueWatchingClickAction.STREAM) "Seguir viendo" else "Abrir la ficha" }, c.isVisible, r::setClickAction),
            ),
            grupo(
                "Siguiente episodio",
                si("sv:avanzado", "Seguir desde el episodio más avanzado", "Aunque hayas repetido uno anterior", c.upNextFromFurthestEpisode, c.isVisible, r::setUpNextFromFurthestEpisode),
                si("sv:noemitidos", "Mostrar episodios aún no emitidos", "", c.showUnairedNextUp, c.isVisible, r::setShowUnairedNextUp),
            ),
            grupo(
                "Imágenes",
                si("sv:miniaturas", "Usar la miniatura del episodio", "Si no, el arte de la serie", c.useEpisodeThumbnails, c.isVisible, r::setUseEpisodeThumbnails),
                si("sv:desenfoque", "Desenfocar el siguiente episodio", "Para no ver adelantos", c.blurNextUp, c.isVisible && c.useEpisodeThumbnails, r::setBlurNextUp),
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
                nota = "El tamaño, las esquinas, las etiquetas y el relieve de las tarjetas son de AIO.",
            ),
        )
    }

    @Composable
    private fun streams(): List<GrupoCineAjustes> {
        val s by remember { StreamBadgeSettingsRepository.ensureLoaded(); StreamBadgeSettingsRepository.uiState }.collectAsState()
        return listOf(
            grupo(
                "Fuentes",
                si("tamano", "Tamaño del archivo", "En cada fuente", s.showFileSizeBadges, cambiar = StreamBadgeSettingsRepository::setShowFileSizeBadges),
                FilaIr("ir:complementos", "Etiquetas de calidad, HDR y audio", "Se importan en Cine › Complementos", null),
                nota = "La forma de la lista de fuentes es de AIO.",
            ),
        )
    }

    // ───────────── Sistema ─────────────

    @Composable
    private fun avanzado(): List<GrupoCineAjustes> {
        var opengl by remember { mutableStateOf(DesktopRendererSettings.useOpenGl) }
        return listOfNotNull(
            if (!DesktopRendererSettings.isSupported) null else grupo(
                "Gráficos",
                si("opengl", "Usar OpenGL", if (DesktopRendererSettings.isExternallyControlled) "Lo fija una variable de Windows" else "Si ves pantallas en negro. Afecta a todo AIO y pide reiniciarlo",
                    opengl, !DesktopRendererSettings.isExternallyControlled) { DesktopRendererSettings.setUseOpenGl(it); opengl = it },
            ),
            grupo("Caché", filaCacheSeguir(), filaCacheP2p()),
        )
    }
}
