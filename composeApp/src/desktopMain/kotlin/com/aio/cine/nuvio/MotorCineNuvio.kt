package com.aio.cine.nuvio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.aio.cine.ColeccionCine
import com.aio.cine.ComplementoCine
import com.aio.cine.DescargaCine
import com.aio.cine.EpisodioCine
import com.aio.cine.EstadoCarga
import com.aio.cine.EstadoDescargaCine
import com.aio.cine.FichaCine
import com.aio.cine.FilaCine
import com.aio.cine.MotorCine
import com.aio.cine.OrigenBiblioteca
import com.aio.cine.PersonaCine
import com.aio.cine.RepositorioPluginsCine
import com.aio.cine.RevisionColecciones
import com.aio.cine.SeguirViendoCine
import com.aio.cine.ServiciosCine
import com.aio.cine.TituloCine
import com.aio.cine.VistaBibliotecaCine
import com.aio.cine.VistaBuscarCine
import com.aio.cine.VistaColeccionesCine
import com.aio.cine.VistaComplementosCine
import com.aio.cine.VistaDescargasCine
import com.aio.cine.VistaFichaCine
import com.aio.cine.VistaInicioCine
import com.nuvio.app.features.addons.AddAddonResult
import com.nuvio.app.features.addons.AddonRepository
import com.nuvio.app.features.collection.Collection
import com.nuvio.app.features.collection.CollectionRepository
import com.nuvio.app.features.collection.upsertCollectionById
import com.nuvio.app.features.details.MetaDetails
import com.nuvio.app.features.details.MetaDetailsRepository
import com.nuvio.app.features.downloads.DownloadItem
import com.nuvio.app.features.downloads.DownloadStatus
import com.nuvio.app.features.downloads.DownloadsRepository
import com.nuvio.app.features.home.HomeRepository
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.home.PosterShape
import com.nuvio.app.features.library.LibraryItem
import com.nuvio.app.features.library.LibraryRepository
import com.nuvio.app.features.library.LibrarySourceMode
import com.nuvio.app.features.plugins.AddPluginRepositoryResult
import com.nuvio.app.features.plugins.PluginRepository
import com.nuvio.app.features.profiles.ProfileRepository
import com.nuvio.app.features.search.SearchHistoryRepository
import com.nuvio.app.features.search.SearchRepository
import com.nuvio.app.features.tracking.TrackingProviderId
import com.nuvio.app.features.tracking.TrackingProviderRegistry
import com.nuvio.app.features.tracking.TrackingSettingsRepository
import com.nuvio.app.core.poster.CustomPosterScreen
import com.nuvio.app.core.poster.CustomPosterUrlRepository
import com.nuvio.app.core.poster.CustomPosterUrlResolver
import com.nuvio.app.features.details.MetaScreenSectionKey
import com.nuvio.app.features.details.MetaScreenSettingsRepository
import com.nuvio.app.features.details.MetaScreenSettingsUiState
import com.nuvio.app.features.trakt.TraktCommentsSettings
import com.nuvio.app.features.watchprogress.ContinueWatchingClickAction
import com.nuvio.app.features.watchprogress.ContinueWatchingPreferencesRepository
import com.nuvio.app.features.watchprogress.ContinueWatchingSortMode
import com.nuvio.app.features.watched.WatchedItem
import com.nuvio.app.features.watched.WatchedRepository
import com.nuvio.app.features.watched.watchedItemKeys
import com.nuvio.app.features.watchprogress.WatchProgressEntry
import com.nuvio.app.features.watchprogress.WatchProgressRepository
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import com.nuvio.app.features.details.seriesPrimaryAction
import kotlinx.serialization.json.Json

/**
 * Cine con Nuvio: las vistas del contrato de AIO llenas con los repositorios de Nuvio y sus acciones. Las fuentes y
 * el reproductor están en FuentesYReproductor.kt (la misma clase, otra parte).
 */
class MotorCineNuvio : MotorCine {
    internal var servicios = ServiciosCine()
    private val json = Json { ignoreUnknownKeys = true }

    init { ArranqueCine.arrancar() }

    // ───────────── Vistas ─────────────

    @Composable
    override fun vistaInicio(): VistaInicioCine {
        val listo by ArranqueCine.listo.collectAsState()
        val home by HomeRepository.uiState.collectAsState()
        val addons by AddonRepository.uiState.collectAsState()
        val progreso by WatchProgressRepository.uiState.collectAsState()
        val vistos by WatchedRepository.uiState.collectAsState()
        val lib by LibraryRepository.uiState.collectAsState()
        // Configuración › Cine › Seguir viendo y los pósteres propios
        val sv by remember { ContinueWatchingPreferencesRepository.ensureLoaded(); ContinueWatchingPreferencesRepository.uiState }.collectAsState()
        val posteres = posteresPropios(CustomPosterScreen.HOME)
        // «siguiente»: series cuyo último episodio visto se terminó (el que sigue, de su meta)
        val siguientes by androidx.compose.runtime.produceState(
            emptyList<Pair<Long, SeguirViendoCine>>(), progreso.entries, vistos.watchedKeys, sv.upNextFromFurthestEpisode, sv.showUnairedNextUp,
        ) {
            value = siguientesEpisodios(progreso.entries, progreso.hiddenContentIds, vistos.items, vistos.watchedKeys, sv.upNextFromFurthestEpisode, sv.showUnairedNextUp)
        }
        return remember(listo, home, addons, progreso, siguientes, lib, sv, posteres) {
            val enCurso = progreso.continueWatchingEntries
                .filter { it.parentMetaId !in progreso.hiddenContentIds }
                .map { it.lastUpdatedEpochMs to it.aSeguirViendo() }
            val ids = enCurso.map { it.second.titulo.id }.toSet()
            val juntos = (enCurso + siguientes.filter { it.second.titulo.id !in ids })
                .sortedByDescending { it.first }.map { it.second }
            val seguir = if (!sv.isVisible) emptyList() else juntos
                // «Lo que aún no sale, al final»
                .let { l -> if (sv.sortMode == ContinueWatchingSortMode.DEFAULT) l else l.sortedBy { it.sinEstrenar } }
                .map { s ->
                    s.copy(
                        imagen = if (sv.useEpisodeThumbnails) s.imagen else s.titulo.fondo ?: s.titulo.poster,
                        desenfocar = sv.blurNextUp && sv.useEpisodeThumbnails && s.posicionMs == 0L && s.temporada != null,
                        abrirFicha = sv.clickAction == ContinueWatchingClickAction.DETAILS,
                    )
                }
            val filas = home.sections.map { s ->
                FilaCine(s.key, s.title, s.subtitle, s.addonName, s.items.map { posteres(it.aTitulo()) }, s.availableItemCount)
            }
            VistaInicioCine(
                carga = when {
                    !listo || home.isLoading -> EstadoCarga.Cargando
                    home.errorMessage != null && filas.isEmpty() -> EstadoCarga.Error
                    filas.isEmpty() -> EstadoCarga.Vacio
                    else -> EstadoCarga.Listo
                },
                destacados = home.heroItems.map { posteres(it.aTitulo()) },
                seguirViendo = seguir,
                filas = filas,
                mensaje = home.errorMessage,
                ofrecerCinemeta = listo && addons.addons.isEmpty(),
                bibliotecaIds = lib.items.map { it.id }.toSet(),
            )
        }
    }

    @Composable
    override fun vistaBuscar(texto: String, persona: PersonaCine?): VistaBuscarCine {
        val personas by androidx.compose.runtime.produceState(emptyList<PersonaCine>(), texto) {
            value = if (texto.isBlank()) emptyList() else PersonasTmdb.buscar(texto)
        }
        val dePersona by androidx.compose.runtime.produceState<FilaCine?>(null, persona) {
            value = null
            if (persona != null) value = PersonasTmdb.titulos(persona)
        }
        val addons by AddonRepository.uiState.collectAsState()
        val listos = addons.addons.count { it.manifest != null }
        LaunchedEffect(texto, listos) {
            if (texto.isBlank()) SearchRepository.clear() else SearchRepository.search(texto, addons.addons)
        }
        val s by SearchRepository.uiState.collectAsState()
        val recientes by SearchHistoryRepository.uiState.collectAsState()
        val posteres = posteresPropios(CustomPosterScreen.SEARCH)
        return remember(texto, s, recientes, personas, dePersona, posteres) {
            val filas = s.sections.map { sec -> FilaCine(sec.key, sec.title, sec.subtitle, sec.addonName, sec.items.map { posteres(it.aTitulo()) }, sec.availableItemCount) }
            VistaBuscarCine(
                texto = texto,
                carga = when {
                    texto.isBlank() -> EstadoCarga.Vacio
                    s.isLoading -> EstadoCarga.Cargando
                    s.errorMessage != null && filas.isEmpty() -> EstadoCarga.Error
                    filas.isEmpty() -> EstadoCarga.Vacio
                    else -> EstadoCarga.Listo
                },
                filas = filas,
                recientes = recientes,
                mensaje = s.errorMessage ?: s.emptyStateReason?.let { motivoBusqueda(it) },
                personas = personas,
                dePersona = dePersona,
            )
        }
    }

    @Composable
    override fun vistaBiblioteca(): VistaBibliotecaCine {
        val lib by remember { LibraryRepository.ensureLoaded(); LibraryRepository.uiState }.collectAsState()
        val conectados by TrackingProviderRegistry.connectedProviderIds.collectAsState()
        val progreso by WatchProgressRepository.uiState.collectAsState()
        val vistos by WatchedRepository.uiState.collectAsState()
        val propios by EstadosBiblioteca.estados.collectAsState()
        val posteres = posteresPropios(CustomPosterScreen.LIBRARY)
        return remember(lib, conectados, progreso, vistos, propios, posteres) {
            // lo que eligió el usuario (X) o, si no, lo que dice lo visto: a medias = Viendo, visto = Completado
            val estados = lib.items.associate { it ->
                val clave = "${it.type}:${it.id}"
                clave to (propios[clave] ?: when {
                    progreso.entries.any { p -> p.parentMetaId == it.id && p.isResumable } -> com.aio.cine.EstadoBiblioteca.Viendo
                    watchedItemKeys(type = it.type, id = it.id, season = null, episode = null).any(vistos.watchedKeys::contains) -> com.aio.cine.EstadoBiblioteca.Completado
                    else -> com.aio.cine.EstadoBiblioteca.Pendiente
                })
            }
            VistaBibliotecaCine(
                estados = estados,
                carga = if (!lib.isLoaded || lib.isLoading) EstadoCarga.Cargando else if (lib.items.isEmpty()) EstadoCarga.Vacio else EstadoCarga.Listo,
                origen = if (lib.sourceMode == LibrarySourceMode.TRAKT) OrigenBiblioteca.Trakt else OrigenBiblioteca.Local,
                traktConectado = TrackingProviderId.TRAKT in conectados,
                secciones = lib.sections.map { sec -> FilaCine("lib:${sec.type}", sec.displayTitle, titulos = sec.items.map { posteres(it.aTitulo()) }) },
                titulos = lib.items.sortedByDescending { it.savedAtEpochMs }.map { posteres(it.aTitulo()) },
                mensaje = lib.errorMessage,
            )
        }
    }

    @Composable
    override fun vistaColecciones(): VistaColeccionesCine {
        val c by remember { CollectionRepository.initialize(); CollectionRepository.collections }.collectAsState()
        return remember(c) {
            VistaColeccionesCine(
                c.map { col ->
                    ColeccionCine(
                        id = col.id,
                        titulo = col.title,
                        carpetas = col.folders.size,
                        emoji = col.folders.firstNotNullOfOrNull { it.coverEmoji },
                        imagen = col.backdropImageUrl,
                        forma = when (col.viewMode.uppercase()) { "ROWS" -> "Filas"; "FOLLOW_LAYOUT" -> "Como el Inicio"; else -> "Pestañas" },
                        fijadaArriba = col.pinToTop,
                    )
                },
            )
        }
    }

    @Composable
    override fun vistaDescargas(): VistaDescargasCine {
        val d by remember { DownloadsRepository.ensureLoaded(); DownloadsRepository.uiState }.collectAsState()
        val velocidades = com.nuvio.app.features.downloads.rememberDownloadSpeeds(d.items)
        return remember(d, velocidades.toMap()) {
            // la carpeta donde Nuvio guarda las descargas (la misma de siempre) y lo libre en su disco
            val carpeta = runCatching { com.nuvio.app.core.storage.DesktopStorage.rootDir.resolve("downloads").toFile() }.getOrNull()
            val usado = d.items.sumOf { if (it.status == DownloadStatus.Completed) it.totalBytes ?: it.downloadedBytes else it.downloadedBytes }
            val libre = carpeta?.let { c -> runCatching { (if (c.exists()) c else c.parentFile)?.usableSpace }.getOrNull() }
            VistaDescargasCine(
                d.items.sortedByDescending { it.createdAtEpochMs }.map { it.aDescarga(velocidades[it.id]) },
                carpeta = carpeta?.absolutePath,
                usadoBytes = usado,
                totalBytes = libre?.let { it + usado },
            )
        }
    }

    @Composable
    override fun vistaComplementos(): VistaComplementosCine {
        val a by AddonRepository.uiState.collectAsState()
        val p by remember { PluginRepository.initialize(); PluginRepository.uiState }.collectAsState()
        val etiquetas by remember { com.nuvio.app.features.streams.StreamBadgeSettingsRepository.ensureLoaded(); com.nuvio.app.features.streams.StreamBadgeSettingsRepository.uiState }.collectAsState()
        return remember(a, p, etiquetas) {
            VistaComplementosCine(
                complementos = a.addons.map { m ->
                    val man = m.manifest
                    ComplementoCine(
                        url = m.manifestUrl,
                        nombre = m.displayTitle,
                        version = man?.version,
                        descripcion = man?.description,
                        logo = man?.logoUrl,
                        activo = m.enabled,
                        catalogos = man?.catalogs?.size ?: 0,
                        recursos = man?.resources.orEmpty().mapNotNull { r ->
                            when (r.name) { "catalog" -> "Catálogos"; "stream" -> "Streams"; "subtitles" -> "Subtítulos"; "meta" -> "Metadatos"; else -> null }
                        }.distinct(),
                        configurable = man?.behaviorHints?.configurable == true,
                        actualizando = m.isRefreshing,
                        error = m.errorMessage,
                        oficial = m.manifestUrl.substringBefore("?").equals(Cinemeta, ignoreCase = true),
                    )
                },
                repositorios = p.repositories.map { r ->
                    RepositorioPluginsCine(r.manifestUrl, r.name, r.scraperCount, r.isRefreshing, r.errorMessage, actualizadoTexto(r.lastUpdated))
                },
                pluginsActivos = p.pluginsEnabled,
                agruparPorRepositorio = p.groupStreamsByRepository,
                listaProveedores = p.scrapers.map { sc ->
                    com.aio.cine.ProveedorCine(sc.id, sc.name, p.repositories.firstOrNull { it.manifestUrl == sc.repositoryUrl }?.name ?: "", sc.enabled)
                },
                etiquetas = etiquetas.rules.imports.map { im ->
                    com.aio.cine.EtiquetasStreamsCine(im.sourceUrl, im.sourceUrl.substringAfterLast('/').substringBefore('?').ifBlank { im.sourceUrl }, im == etiquetas.rules.activeImport)
                },
                tipografias = runCatching { com.nuvio.app.features.player.SubtitleFonts.installed().size }.getOrDefault(0),
            )
        }
    }

    @Composable
    override fun vistaFicha(tipo: String, id: String): VistaFichaCine {
        LaunchedEffect(tipo, id) { MetaDetailsRepository.load(tipo, id) }
        val ui by MetaDetailsRepository.uiState.collectAsState()
        val lib by LibraryRepository.uiState.collectAsState()
        val vistos by WatchedRepository.uiState.collectAsState()
        val progreso by WatchProgressRepository.uiState.collectAsState()
        val secciones by remember { MetaScreenSettingsRepository.ensureLoaded(); MetaScreenSettingsRepository.uiState }.collectAsState()
        val comentariosSi by remember { TraktCommentsSettings.ensureLoaded(); TraktCommentsSettings.enabled }.collectAsState()
        return remember(ui, lib, vistos, progreso, tipo, id, secciones, comentariosSi) {
            val meta = ui.meta?.takeIf { it.id == id || !ui.isLoading }
            if (meta == null) {
                VistaFichaCine(if (ui.isLoading || ui.errorMessage == null) EstadoCarga.Cargando else EstadoCarga.Error, mensaje = ui.errorMessage)
            } else {
                val ficha = fichaDe(meta, lib.items.any { it.id == meta.id }, vistos.watchedKeys, progreso.entries)
                VistaFichaCine(EstadoCarga.Listo, ficha.segun(secciones, comentariosSi))
            }
        }
    }

    @Composable
    override fun comentarios(tipo: String, id: String): List<com.aio.cine.ComentarioCine>? {
        val conectados by TrackingProviderRegistry.connectedProviderIds.collectAsState()
        if (TrackingProviderId.TRAKT !in conectados) return null
        val ui by MetaDetailsRepository.uiState.collectAsState()
        val meta = ui.meta?.takeIf { it.id == id }
        val lista by androidx.compose.runtime.produceState(emptyList<com.aio.cine.ComentarioCine>(), meta?.id) {
            value = emptyList()
            if (meta != null) value = runCatching { com.nuvio.app.features.trakt.TraktCommentsRepository.getCommentsPage(meta).items }.getOrDefault(emptyList())
                .map { c -> com.aio.cine.ComentarioCine(c.authorDisplayName, c.comment, c.spoiler || c.containsInlineSpoilers, c.rating, c.likes) }
        }
        return lista
    }

    override fun reproducirTrailer(trailer: com.aio.cine.TrailerCine) = servicios.abrirEnlace(trailer.url)

    @Composable
    override fun perfil(): String {
        val p by ProfileRepository.state.collectAsState()
        return p.activeProfile?.name?.takeIf { it.isNotBlank() } ?: ArranqueCine.PerfilLocal
    }

    // ───────────── Acciones ─────────────

    override fun guardarBusqueda(texto: String) = SearchHistoryRepository.recordSearch(texto)

    override fun instalarCinemeta() {
        kotlinx.coroutines.MainScope().launch { runCatching { instalarComplemento(Cinemeta) }.getOrNull()?.let { servicios.aviso(it) } }
    }

    override fun alternarBiblioteca(titulo: TituloCine) {
        LibraryRepository.toggleLocalSaved(
            LibraryItem(
                id = titulo.id, type = titulo.tipo, name = titulo.nombre, poster = titulo.poster, banner = titulo.fondo, logo = titulo.logo,
                description = titulo.descripcion, releaseInfo = titulo.anio, imdbRating = titulo.calificacion, genres = titulo.generos,
                posterShape = if (titulo.apaisado) PosterShape.Landscape else PosterShape.Poster,
                savedAtEpochMs = System.currentTimeMillis(),
            ),
        )
    }

    override fun cambiarEstadoBiblioteca(titulo: TituloCine, estado: com.aio.cine.EstadoBiblioteca) = EstadosBiblioteca.cambiar(titulo.clave, estado)

    override fun cambiarOrigenBiblioteca(origen: OrigenBiblioteca) {
        TrackingSettingsRepository.setLibrarySourceMode(if (origen == OrigenBiblioteca.Trakt) LibrarySourceMode.TRAKT else LibrarySourceMode.LOCAL)
    }

    override fun alternarVisto(titulo: TituloCine, episodio: EpisodioCine?) {
        WatchedRepository.toggleWatched(
            WatchedItem(
                id = titulo.id, type = titulo.tipo, name = titulo.nombre, poster = titulo.poster, releaseInfo = titulo.anio,
                season = episodio?.temporada, episode = episodio?.episodio, videoId = episodio?.videoId,
                markedAtEpochMs = System.currentTimeMillis(),
            ),
        )
    }

    override fun revisarColecciones(json: String): RevisionColecciones {
        val r = CollectionRepository.validateJson(json)
        return RevisionColecciones(r.valid, r.collectionCount, r.folderCount, r.error)
    }

    /** Las que ya existen con el mismo id se reemplazan; las demás se quedan. */
    override fun importarColecciones(json: String): String? = runCatching {
        val r = CollectionRepository.validateJson(json)
        require(r.valid) { r.error ?: "El JSON no es válido." }
        val nuevas = this.json.decodeFromString<List<Collection>>(json)
        val todas = nuevas.fold(CollectionRepository.collections.value) { acc, c -> acc.upsertCollectionById(c) }
        CollectionRepository.setCollections(todas)
    }.exceptionOrNull()?.let { it.message ?: "No se pudieron importar las colecciones." }

    override fun exportarColecciones(): String = CollectionRepository.exportToJson()
    override fun quitarColeccion(id: String) = CollectionRepository.removeCollection(id)

    override fun pausarDescarga(id: String) = DownloadsRepository.pauseDownload(id)
    override fun reanudarDescarga(id: String) {
        val d = DownloadsRepository.uiState.value.items.firstOrNull { it.id == id }
        if (d?.status == DownloadStatus.Failed) DownloadsRepository.retryDownload(id) else DownloadsRepository.resumeDownload(id)
    }
    override fun eliminarDescarga(id: String) = DownloadsRepository.cancelDownload(id)

    override suspend fun instalarComplemento(url: String): String? = when (val r = AddonRepository.addAddon(url)) {
        is AddAddonResult.Success -> null
        // un complemento que pide consentimiento de seguimiento se instala igual (AIO no muestra ese diálogo de Nuvio)
        is AddAddonResult.TrackingConsentRequired -> (AddonRepository.installWithTrackingConsent(r.manifest) as? AddAddonResult.Error)?.message
        is AddAddonResult.Error -> r.message
    }

    override fun quitarComplemento(url: String) = AddonRepository.removeAddon(url)
    override fun activarComplemento(url: String, activo: Boolean) = AddonRepository.setAddonEnabled(url, activo)
    override fun moverComplemento(desde: Int, hasta: Int) { AddonRepository.moveAddon(desde, hasta) }
    override fun actualizarComplemento(url: String) { AddonRepository.refreshAddon(url) }

    override fun paginaConfiguracion(url: String): String? {
        val m = AddonRepository.uiState.value.addons.firstOrNull { it.manifestUrl == url }?.manifest ?: return null
        if (!m.behaviorHints.configurable) return null
        val pagina = url.substringBefore("?").removeSuffix("/manifest.json") + "/configure"
        servicios.abrirEnlace(pagina)
        return pagina
    }

    override suspend fun instalarRepositorioPlugins(url: String): String? =
        (PluginRepository.addRepository(url) as? AddPluginRepositoryResult.Error)?.message

    override fun quitarRepositorioPlugins(url: String) = PluginRepository.removeRepository(url)
    override fun actualizarRepositorioPlugins(url: String) = PluginRepository.refreshRepository(url)
    override fun activarPlugins(activos: Boolean) = PluginRepository.setPluginsEnabled(activos)
    override fun agruparPorRepositorio(activo: Boolean) = PluginRepository.setGroupStreamsByRepository(activo)

    override suspend fun probarProveedor(id: String): String = PluginRepository.testScraper(id).fold(
        onSuccess = { r -> if (r.isEmpty()) "no encontró streams." else "encontró ${r.size} stream${if (r.size == 1) "" else "s"} (${r.mapNotNull { it.quality }.distinct().take(4).joinToString(", ").ifEmpty { "sin calidad" }})." },
        onFailure = { "falló: ${it.message ?: "sin respuesta"}" },
    )

    override suspend fun importarEtiquetas(url: String): String? =
        (com.nuvio.app.features.streams.StreamBadgeSettingsRepository.importStreamBadgeRulesFromUrl(url) as? com.nuvio.app.features.streams.StreamBadgeImportResult.Error)?.message

    override fun quitarEtiquetas(url: String) = com.nuvio.app.features.streams.StreamBadgeSettingsRepository.deleteStreamBadgeRulesSource(url)
    override fun activarEtiquetas(url: String) = com.nuvio.app.features.streams.StreamBadgeSettingsRepository.setActiveStreamBadgeRulesSource(url)

    override fun importarTipografia(nombre: String, bytes: ByteArray): String? =
        runCatching { com.nuvio.app.features.player.SubtitleFonts.import(nombre, bytes) }.exceptionOrNull()?.let { "No es una tipografía .ttf u .otf que se pueda usar." }

    override fun conectar(servicios: ServiciosCine) { this.servicios = servicios }

    // ───────────── Configuración › Cine ─────────────

    private val ajustesCine = AjustesCineNuvio { servicios }

    @Composable
    override fun ajustes(pagina: com.aio.cine.PaginaCine): List<com.aio.cine.GrupoCineAjustes> = ajustesCine.pagina(pagina)

    override fun ponerClaves(claves: com.aio.cine.ClavesCine) = ajustesCine.ponerClaves(claves)

    override val traeClaveTmdb: Boolean get() = com.nuvio.app.features.tmdb.TmdbConfig.API_KEY.isNotBlank()

    override fun videoDePrueba(): Long = fuentes.videoDePrueba()

    // ───────────── Fuentes y reproductor (FuentesYReproductor.kt) ─────────────

    private val fuentes = FuentesYReproductor(this)
    override fun pedirFuentes(pedido: com.aio.cine.PedidoReproduccion): Long = fuentes.pedir(pedido)
    override fun reproducirDescarga(id: String): Long? = fuentes.reproducirDescarga(id)

    @Composable
    override fun Fuentes(clave: Long, navegacion: com.aio.cine.NavegacionCine, contenido: @Composable (com.aio.cine.VistaFuentesCine, com.aio.cine.AccionesFuentesCine) -> Unit) =
        fuentes.Fuentes(clave, navegacion, contenido)

    @Composable
    override fun Reproductor(clave: Long, navegacion: com.aio.cine.NavegacionCine) = fuentes.Reproductor(clave, navegacion)

    override fun ordenReproductor(orden: com.aio.cine.OrdenReproductor): Boolean = fuentes.orden(orden)

    // imagen en imagen: la ventana pequeña de Nuvio (DesktopPlayerPictureInPicture), solo en Windows y macOS
    override val admiteImagenEnImagen: Boolean
        get() = com.nuvio.app.features.player.desktop.DesktopHostOs.current.let {
            it == com.nuvio.app.features.player.desktop.DesktopHostOs.WINDOWS || it == com.nuvio.app.features.player.desktop.DesktopHostOs.MACOS
        }

    override fun alternarImagenEnImagen(): Boolean {
        if (!admiteImagenEnImagen || !ReproductorAio.conectado) return false
        com.nuvio.app.features.player.desktop.DesktopPlayerPictureInPicture.toggle()
        return true
    }

    override fun indicarMantener(m: com.aio.entrada.Mantenido?) {
        ReproductorAio.mantener = m
        ReproductorAio.refrescar()
    }
    override val menuRapidoAbierto: Boolean get() = ReproductorAio.menuAbierto

    // reglas de reproducción: tu música pausa Cine cuando está en imagen en imagen
    override val enImagenEnImagen: Boolean
        get() = com.nuvio.app.features.player.desktop.DesktopPlayerPictureInPicture.isEnabled

    override fun pausarReproduccion(): Boolean {
        val c = com.nuvio.app.features.player.desktop.DesktopPlayerPictureInPicture.controladorAio() ?: return false
        if (c.isPausedForMediaControls()) return false
        c.dispatchMediaPlayback(false)
        return true
    }

    override fun reanudarReproduccion() {
        com.nuvio.app.features.player.desktop.DesktopPlayerPictureInPicture.controladorAio()?.dispatchMediaPlayback(true)
    }
    override fun soltar(pantalla: com.aio.cine.PantallaCine) = fuentes.soltar(pantalla)

    companion object {
        const val Cinemeta = "https://v3-cinemeta.strem.io/manifest.json"
    }
}


/**
 * Personas en TMDB (con la clave de TMDB de Nuvio): las que coinciden con lo buscado y los títulos de una (con su
 * id de IMDb, para que los complementos los encuentren). Sin clave no hay personas.
 */
internal object PersonasTmdb {
    private val json = Json { ignoreUnknownKeys = true }

    private fun clave(): String = runCatching { com.nuvio.app.features.tmdb.TmdbSettingsRepository.effectiveApiKey() }.getOrDefault("")

    private suspend fun pedir(ruta: String, consulta: Map<String, String>): kotlinx.serialization.json.JsonObject? {
        val k = clave().ifBlank { return null }
        val url = com.nuvio.app.features.tmdb.buildTmdbUrl(ruta, k, consulta)
        return runCatching { json.parseToJsonElement(com.nuvio.app.features.addons.httpGetText(url)) as kotlinx.serialization.json.JsonObject }.getOrNull()
    }

    private fun kotlinx.serialization.json.JsonObject.texto(k: String) =
        (this[k] as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }

    suspend fun buscar(texto: String): List<PersonaCine> {
        val r = pedir("search/person", mapOf("query" to java.net.URLEncoder.encode(texto.trim(), "UTF-8"), "language" to "es-MX")) ?: return emptyList()
        val lista = r["results"] as? kotlinx.serialization.json.JsonArray ?: return emptyList()
        return lista.mapNotNull { it as? kotlinx.serialization.json.JsonObject }.take(12).mapNotNull { p ->
            val nombre = p.texto("name") ?: return@mapNotNull null
            val papel = when (p.texto("known_for_department")) {
                "Acting" -> "Actuación"; "Directing" -> "Dirección"; "Writing" -> "Guion"; "Production" -> "Producción"
                "Sound" -> "Música"; "Camera" -> "Fotografía"; "Editing" -> "Edición"; null -> null; else -> p.texto("known_for_department")
            }
            PersonaCine(nombre, papel, p.texto("profile_path")?.let { "https://image.tmdb.org/t/p/w185$it" }, id = (p["id"] as? kotlinx.serialization.json.JsonPrimitive)?.content)
        }
    }

    /** Lo más conocido de la persona (hasta 20), con id de IMDb. */
    suspend fun titulos(p: PersonaCine): FilaCine? {
        val id = p.id ?: return null
        val r = pedir("person/$id/combined_credits", mapOf("language" to "es-MX")) ?: return null
        val todos = listOf("cast", "crew").flatMap { k -> (r[k] as? kotlinx.serialization.json.JsonArray).orEmpty() }
            .mapNotNull { it as? kotlinx.serialization.json.JsonObject }
            .filter { it.texto("media_type") == "movie" || it.texto("media_type") == "tv" }
            .distinctBy { (it["id"] as? kotlinx.serialization.json.JsonPrimitive)?.content }
            .sortedByDescending { (it["popularity"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.toDoubleOrNull() ?: 0.0 }
            .take(20)
        val titulos = kotlinx.coroutines.coroutineScope {
            todos.map { t ->
                async {
                    val tmdb = (t["id"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.toIntOrNull() ?: return@async null
                    val tv = t.texto("media_type") == "tv"
                    val imdb = runCatching { com.nuvio.app.features.tmdb.TmdbService.tmdbToImdb(tmdb, if (tv) "tv" else "movie") }.getOrNull() ?: return@async null
                    TituloCine(
                        id = imdb, tipo = if (tv) "series" else "movie",
                        nombre = t.texto("title") ?: t.texto("name") ?: return@async null,
                        poster = t.texto("poster_path")?.let { "https://image.tmdb.org/t/p/w342$it" },
                        anio = (t.texto("release_date") ?: t.texto("first_air_date"))?.take(4),
                    )
                }
            }.mapNotNull { it.await() }
        }
        return FilaCine("persona:$id", "Con ${p.nombre}", titulos = titulos)
    }
}

/**
 * En qué va cada título de la biblioteca cuando el usuario lo elige (X en la Biblioteca). Se guarda en este equipo
 * (aio_cine_biblioteca.properties, junto a los datos de Nuvio); sin elegir, lo dice lo visto.
 */
internal object EstadosBiblioteca {
    private val almacen by lazy { com.nuvio.app.core.storage.DesktopStorage.store("aio_cine_biblioteca") }
    private val _estados = kotlinx.coroutines.flow.MutableStateFlow<Map<String, com.aio.cine.EstadoBiblioteca>>(emptyMap())
    val estados: kotlinx.coroutines.flow.StateFlow<Map<String, com.aio.cine.EstadoBiblioteca>> get() {
        if (!cargado) cargar()
        return _estados
    }
    private var cargado = false

    private fun cargar() {
        cargado = true
        val texto = runCatching { almacen.getString("estados") }.getOrNull().orEmpty()
        _estados.value = texto.lines().mapNotNull { l ->
            val k = l.substringBeforeLast('=', "").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val e = runCatching { com.aio.cine.EstadoBiblioteca.valueOf(l.substringAfterLast('=')) }.getOrNull() ?: return@mapNotNull null
            k to e
        }.toMap()
    }

    fun cambiar(clave: String, estado: com.aio.cine.EstadoBiblioteca) {
        if (!cargado) cargar()
        _estados.value = _estados.value + (clave to estado)
        runCatching { almacen.putString("estados", _estados.value.entries.joinToString("\n") { "${it.key}=${it.value.name}" }) }
    }
}

// ───────────── De Nuvio a AIO ─────────────

internal fun MetaPreview.aTitulo() = TituloCine(
    id = id, tipo = type, nombre = name, poster = poster, fondo = banner, logo = logo, anio = releaseInfo,
    descripcion = description, calificacion = imdbRating, generos = genres, duracion = runtime,
    apaisado = posterShape == PosterShape.Landscape,
)

internal fun LibraryItem.aTitulo() = TituloCine(
    id = id, tipo = type, nombre = name, poster = poster, fondo = banner, logo = logo, anio = releaseInfo,
    descripcion = description, calificacion = imdbRating, generos = genres, apaisado = posterShape == PosterShape.Landscape,
)

internal fun MetaDetails.aTitulo() = TituloCine(
    id = id, tipo = type, nombre = name, poster = poster, fondo = background, logo = logo, anio = releaseInfo,
    descripcion = description, calificacion = imdbRating, generos = genres, duracion = runtime,
)

/**
 * El episodio que sigue de cada serie cuyo último episodio visto se terminó (hasta 10, las más recientes), con la
 * misma regla de Nuvio (seriesPrimaryAction). Cada una con la hora de su último episodio, para ordenarlas.
 */
internal suspend fun siguientesEpisodios(
    entradas: List<WatchProgressEntry>,
    ocultas: Set<String>,
    vistos: List<WatchedItem>,
    clavesVistas: Set<String>,
    desdeElMasAvanzado: Boolean = true,
    conNoEmitidos: Boolean = false,
): List<Pair<Long, SeguirViendoCine>> {
    val ultimas = entradas.filter { it.seasonNumber != null && it.episodeNumber != null && it.parentMetaId !in ocultas }
        .groupBy { it.parentMetaId }
        .mapNotNull { (_, l) -> l.maxByOrNull { it.lastUpdatedEpochMs } }
        .filter { it.isEffectivelyCompleted }
        .sortedByDescending { it.lastUpdatedEpochMs }
        .take(10)
    val hoy = com.nuvio.app.features.watchprogress.CurrentDateProvider.todayIsoDate()
    return ultimas.mapNotNull { e ->
        val meta = runCatching { MetaDetailsRepository.fetch(e.parentMetaType, e.parentMetaId) }.getOrNull() ?: return@mapNotNull null
        val accion = runCatching { meta.seriesPrimaryAction(
            entries = entradas, watchedItems = vistos, todayIsoDate = hoy, watchedKeys = clavesVistas,
            preferFurthestEpisode = desdeElMasAvanzado, showUnairedNextUp = conNoEmitidos,
        ) }.getOrNull()
            ?: return@mapNotNull null
        if (accion.resumePositionMs != null || accion.seasonNumber == null || accion.episodeNumber == null) return@mapNotNull null
        val ep = "T${accion.seasonNumber} E${accion.episodeNumber}"
        e.lastUpdatedEpochMs to SeguirViendoCine(
            titulo = meta.aTitulo(), videoId = accion.videoId, temporada = accion.seasonNumber, episodio = accion.episodeNumber,
            tituloEpisodio = accion.episodeTitle, detalle = "$ep · siguiente", progreso = 0f, posicionMs = 0L, duracionMs = 0L,
            imagen = accion.episodeThumbnail ?: meta.background ?: meta.poster,
            sinEstrenar = meta.videos.firstOrNull { it.id == accion.videoId }?.released?.take(10)?.let { it > hoy } == true,
        )
    }
}

/** Pone a cada título el póster de tu dirección de pósteres, si la usas en esa pantalla. */
@Composable
internal fun posteresPropios(pantalla: CustomPosterScreen): (TituloCine) -> TituloCine {
    val patron by remember { CustomPosterUrlRepository.ensureLoaded(); CustomPosterUrlRepository.pattern }.collectAsState()
    val pantallas by CustomPosterUrlRepository.enabledScreens.collectAsState()
    return remember(patron, pantallas) {
        val uso = if (pantalla in pantallas) patron else ""
        if (uso.isBlank()) ({ t: TituloCine -> t }) else ({ t: TituloCine ->
            val url = CustomPosterUrlResolver.resolve(uso, CustomPosterUrlResolver.extractIds(t.id), if (t.esSerie) "series" else "movie")
            if (url == null) t else t.copy(poster = url)
        })
    }
}

/** «actualizado hoy», «actualizado hace 2 días» (null si no se sabe). */
internal fun actualizadoTexto(epochMs: Long): String? {
    if (epochMs <= 0L) return null
    val dias = ((System.currentTimeMillis() - epochMs) / 86_400_000L).toInt()
    return when {
        dias <= 0 -> "actualizado hoy"
        dias == 1 -> "actualizado ayer"
        else -> "actualizado hace $dias días"
    }
}

/** «1 h 12 min», «24 min». */
internal fun tiempoTexto(ms: Long): String {
    val min = (ms / 60_000L).toInt()
    return if (min >= 60) "${min / 60} h ${min % 60} min" else "$min min"
}

internal fun WatchProgressEntry.aSeguirViendo(): SeguirViendoCine {
    val falta = (durationMs - lastPositionMs).takeIf { durationMs > 0 && it > 0 }
    val ep = if (seasonNumber != null && episodeNumber != null) "T$seasonNumber E$episodeNumber" else null
    val detalle = listOfNotNull(ep, falta?.let { (if (ep == null) "Faltan " else "faltan ") + tiempoTexto(it) }).joinToString(" · ")
        .ifEmpty { "${(progressFraction * 100).toInt()} %" }
    return SeguirViendoCine(
        titulo = TituloCine(parentMetaId, parentMetaType, title, poster = poster, fondo = background, logo = logo),
        videoId = videoId, temporada = seasonNumber, episodio = episodeNumber, tituloEpisodio = episodeTitle,
        detalle = detalle, progreso = progressFraction, posicionMs = lastPositionMs, duracionMs = durationMs,
        imagen = episodeThumbnail ?: background ?: poster,
    )
}

private fun motivoBusqueda(m: com.nuvio.app.features.search.SearchEmptyStateReason): String = when (m) {
    com.nuvio.app.features.search.SearchEmptyStateReason.NoActiveAddons -> "No tienes complementos activos."
    com.nuvio.app.features.search.SearchEmptyStateReason.NoSearchCatalogs -> "Tus complementos no tienen catálogos de búsqueda."
    com.nuvio.app.features.search.SearchEmptyStateReason.NoResults -> "No se encontró nada."
    com.nuvio.app.features.search.SearchEmptyStateReason.RequestFailed -> "No se pudo buscar."
}

private fun DownloadItem.aDescarga(velocidad: Long?): DescargaCine {
    val gb = { b: Long -> String.format(java.util.Locale("es", "MX"), "%.1f GB", b / 1_073_741_824.0).replace('.', ',') }
    val nombre = title + if (seasonNumber != null && episodeNumber != null) " · T$seasonNumber E$episodeNumber" else ""
    val bajando = status == DownloadStatus.Downloading
    val falta = totalBytes?.let { t -> (t - downloadedBytes).coerceAtLeast(0L) }
    val partes = listOfNotNull(
        streamTitle.takeIf { it.isNotBlank() },
        totalBytes?.takeIf { it > 0 }?.let(gb),
        when (status) {
            DownloadStatus.Completed -> "Lista para ver sin internet"
            DownloadStatus.Downloading -> "${(progressFraction * 100).toInt()} %"
            DownloadStatus.Paused -> "En pausa"
            DownloadStatus.Failed -> "Falló"
        },
        velocidad?.takeIf { bajando && it > 0 }?.let { String.format(java.util.Locale.ROOT, "%.1f MB/s", it / 1_048_576.0).replace('.', ',') },
        velocidad?.takeIf { bajando && it > 0 && falta != null }?.let { v -> "quedan " + tiempoTexto(falta!! * 1000L / v) },
    )
    return DescargaCine(
        id = id, titulo = nombre, detalle = partes.joinToString(" · "),
        estado = when (status) {
            DownloadStatus.Completed -> EstadoDescargaCine.Completa
            DownloadStatus.Downloading -> EstadoDescargaCine.Bajando
            DownloadStatus.Paused -> EstadoDescargaCine.Pausada
            DownloadStatus.Failed -> EstadoDescargaCine.Fallida
        },
        progreso = progressFraction, poster = episodeThumbnail ?: background ?: poster, tipo = parentMetaType, idPadre = parentMetaId, error = errorMessage,
    )
}

/** La ficha con lo de Configuración › Cine › Pantalla meta (secciones, calificaciones, episodios sin ver). */
private fun FichaCine.segun(a: MetaScreenSettingsUiState, comentarios: Boolean): FichaCine {
    fun si(k: MetaScreenSectionKey) = a.items.firstOrNull { it.key == k }?.enabled != false
    val conTrailers = si(MetaScreenSectionKey.TRAILERS)
    return copy(
        reparto = if (si(MetaScreenSectionKey.CAST)) reparto else emptyList(),
        trailers = if (conTrailers) trailers else emptyList(),
        conTrailer = conTrailers && conTrailer,
        masComoEsto = if (si(MetaScreenSectionKey.MORE_LIKE_THIS)) masComoEsto else emptyList(),
        conDetalles = si(MetaScreenSectionKey.DETAILS),
        conComentarios = comentarios && si(MetaScreenSectionKey.COMMENTS),
        calificaciones = if (a.showOverallRatings) calificaciones else emptyList(),
        fuenteCalificaciones = fuenteCalificaciones.takeIf { a.showOverallRatings },
        episodios = if (a.blurUnwatchedEpisodes) episodios.map { it.copy(desenfocar = !it.visto) } else episodios,
    )
}

private fun fichaDe(meta: MetaDetails, enBiblioteca: Boolean, vistos: Set<String>, progreso: List<WatchProgressEntry>): FichaCine {
    val titulo = meta.aTitulo()
    fun visto(s: Int?, e: Int?) = watchedItemKeys(type = meta.type, id = meta.id, season = s, episode = e).any(vistos::contains)
    val deEste = progreso.filter { it.parentMetaId == meta.id }
    val episodios = meta.videos.filter { it.season != null && it.episode != null }.map { v ->
        val p = deEste.firstOrNull { it.videoId == v.id }
        EpisodioCine(
            videoId = v.id, temporada = v.season!!, episodio = v.episode!!, titulo = v.title, descripcion = v.overview,
            miniatura = v.thumbnail, duracion = v.runtime, estreno = v.released,
            visto = visto(v.season, v.episode) || p?.isEffectivelyCompleted == true,
            progreso = p?.takeIf { it.isResumable }?.progressFraction,
        )
    }
    val temporadas = episodios.map { it.temporada }.distinct().sortedWith(compareBy<Int> { it == 0 }.thenBy { it })
    val reanudar = deEste.filter { it.isResumable }.maxByOrNull { it.lastUpdatedEpochMs }?.aSeguirViendo()
    val tipo = if (titulo.esSerie) "Serie" else "Película"
    val linea = listOfNotNull(
        tipo, meta.releaseInfo, meta.networks.firstOrNull()?.name ?: meta.productionCompanies.firstOrNull()?.name,
        temporadas.count { it > 0 }.takeIf { it > 0 }?.let { "$it temporada${if (it == 1) "" else "s"}" } ?: meta.runtime,
    ).joinToString(" · ")
    val calificaciones = buildList {
        meta.imdbRating?.takeIf { it.isNotBlank() }?.let { add("IMDb" to it) }
        meta.externalRatings.filter { !it.source.equals("imdb", true) }.forEach { r ->
            add(r.source to if (r.value <= 10.0) String.format(java.util.Locale.ROOT, "%.1f", r.value) else "${r.value.toInt()} %")
        }
    }
    return FichaCine(
        titulo = titulo, linea = linea, calificaciones = calificaciones,
        reparto = meta.cast.take(24).map { PersonaCine(it.name, it.role, it.photo) },
        temporadas = temporadas, episodios = episodios, masComoEsto = meta.moreLikeThis.map { it.aTitulo() },
        enBiblioteca = enBiblioteca, visto = visto(null, null), reanudar = reanudar,
        trailers = meta.trailers.mapNotNull { t ->
            val url = when (t.site.lowercase()) {
                "youtube" -> "https://www.youtube.com/watch?v=${t.key}"
                "vimeo" -> "https://vimeo.com/${t.key}"
                else -> t.key.takeIf { it.startsWith("http") }
            } ?: return@mapNotNull null
            com.aio.cine.TrailerCine(t.displayName ?: t.name, url, if (t.type.equals("Trailer", true)) "Tráiler" else t.type)
        },
        fuenteCalificaciones = if (meta.externalRatings.any { !it.source.equals("imdb", true) }) "MDBList" else null,
        detalles = listOfNotNull(
            meta.genres.takeIf { it.isNotEmpty() }?.let { "Géneros" to it.joinToString(", ") },
            meta.runtime?.let { "Duración" to it },
            meta.releaseInfo?.let { "Año" to it },
            meta.status?.let { "Estado" to it },
            meta.ageRating?.let { "Clasificación" to it },
            meta.director.takeIf { it.isNotEmpty() }?.let { "Dirección" to it.joinToString(", ") },
            meta.writer.takeIf { it.isNotEmpty() }?.let { "Guion" to it.joinToString(", ") },
            meta.country?.let { "País" to it },
            meta.language?.let { "Idioma" to it },
        ),
    )
}
