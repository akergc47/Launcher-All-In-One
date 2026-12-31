package com.aio.cine.nuvio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.aio.cine.AvisoPadresCine
import com.aio.cine.CarpetaCine
import com.aio.cine.ColeccionCine
import com.aio.cine.CompaniaCine
import com.aio.cine.ComplementoCine
import com.aio.cine.DescargaCine
import com.aio.cine.EpisodioCine
import com.aio.cine.EstadoCarga
import com.aio.cine.EstadoDescargaCine
import com.aio.cine.FichaCine
import com.aio.cine.FilaCine
import com.aio.cine.FormaCarpeta
import com.aio.cine.MotorCine
import com.aio.cine.NivelAviso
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
import com.aio.cine.VistaDescubrirCine
import com.aio.cine.VistaFichaCine
import com.aio.cine.VistaInicioCine
import com.aio.cine.VistaPaginaCine
import com.nuvio.app.core.poster.CustomPosterScreen
import com.nuvio.app.core.poster.CustomPosterUrlRepository
import com.nuvio.app.core.poster.CustomPosterUrlResolver
import com.nuvio.app.features.addons.AddAddonResult
import com.nuvio.app.features.addons.AddonRepository
import com.nuvio.app.features.addons.enabledAddons
import com.nuvio.app.features.catalog.CatalogTarget
import com.nuvio.app.features.catalog.fetchCatalogPage
import com.nuvio.app.features.collection.Collection
import com.nuvio.app.features.collection.CollectionRepository
import com.nuvio.app.features.collection.FolderDetailRepository
import com.nuvio.app.features.collection.upsertCollectionById
import com.nuvio.app.features.details.MetaDetails
import com.nuvio.app.features.details.MetaDetailsRepository
import com.nuvio.app.features.details.MetaExternalRating
import com.nuvio.app.features.details.MetaScreenSectionKey
import com.nuvio.app.features.details.MetaScreenSettingsRepository
import com.nuvio.app.features.details.MetaScreenSettingsUiState
import com.nuvio.app.features.details.seriesPrimaryAction
import com.nuvio.app.features.downloads.DownloadItem
import com.nuvio.app.features.downloads.DownloadStatus
import com.nuvio.app.features.downloads.DownloadsRepository
import com.nuvio.app.features.home.HomeCatalogSection
import com.nuvio.app.features.home.HomeCatalogSettingsRepository
import com.nuvio.app.features.home.HomeRepository
import com.nuvio.app.features.home.collectionFolderKey
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.home.PosterShape
import com.nuvio.app.features.library.LibraryItem
import com.nuvio.app.features.library.LibraryRepository
import com.nuvio.app.features.library.LibrarySourceMode
import com.nuvio.app.features.player.ParentalGuideRepository
import com.nuvio.app.features.player.ParentalGuideResult
import com.nuvio.app.features.plugins.AddPluginRepositoryResult
import com.nuvio.app.features.plugins.PluginRepository
import com.nuvio.app.features.search.DiscoverEmptyStateReason
import com.nuvio.app.features.search.SearchHistoryRepository
import com.nuvio.app.features.search.SearchRepository
import com.nuvio.app.features.tracking.TrackingProviderId
import com.nuvio.app.features.tracking.TrackingProviderRegistry
import com.nuvio.app.features.tracking.TrackingSettingsRepository
import com.nuvio.app.features.trakt.TraktCommentsSettings
import com.nuvio.app.features.watched.WatchedItem
import com.nuvio.app.features.watched.WatchedRepository
import com.nuvio.app.features.watched.watchedItemKeys
import com.nuvio.app.features.watchprogress.ContinueWatchingClickAction
import com.nuvio.app.features.watchprogress.ContinueWatchingPreferencesRepository
import com.nuvio.app.features.watchprogress.ContinueWatchingSortMode
import com.nuvio.app.features.watchprogress.WatchProgressEntry
import com.nuvio.app.features.watchprogress.WatchProgressRepository
import com.nuvio.app.features.watchprogress.nextUpDismissKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * Cine con Nuvio: las vistas del contrato de AIO llenas con los repositorios de Nuvio y sus acciones. Las fuentes y
 * el reproductor están en FuentesYReproductor.kt (la misma clase, otra parte).
 */
class MotorCineNuvio : MotorCine {
    internal var servicios = ServiciosCine()
    private val json = Json { ignoreUnknownKeys = true }

    /** Las claves que se pusieron antes de que Cine empezara: van con él. */
    private var clavesPendientes: com.aio.cine.ClavesCine? = null

    override fun preparar(uso: com.aio.cine.UsoCine) {
        ArranqueCine.preparar()
        clavesPendientes?.let { clavesPendientes = null; ajustesCine.ponerClaves(it) }
        if (uso != com.aio.cine.UsoCine.Reposo) ArranqueCine.catalogos()
        // el puente nativo (libmpv) y el motor web del reproductor, listos para la primera película
        if (uso == com.aio.cine.UsoCine.Cine) alcance.launch(kotlinx.coroutines.Dispatchers.IO) {
            kotlinx.coroutines.delay(1_500)
            com.nuvio.app.features.player.desktop.preloadNativePlayerBridgeAsync()
        }
    }

    /** Lo que se estaba bajando en Cine cuando empezó el juego: solo eso sigue al terminar. */
    private var descargasApartadas: List<String> = emptyList()
    private var sincronizaba: Int? = null

    override fun apartarse(si: Boolean) {
        if (!ArranqueCine.empezado) return
        runCatching {
            if (si) {
                descargasApartadas = DownloadsRepository.uiState.value.items.filter { it.status == DownloadStatus.Downloading }.map { it.id }
                descargasApartadas.forEach(DownloadsRepository::pauseDownload)
                sincronizaba = com.nuvio.app.core.sync.SyncManager.perfilQueSeSincroniza()
                com.nuvio.app.core.sync.SyncManager.stopPeriodicNuvioSyncPull()
            } else {
                descargasApartadas.forEach(DownloadsRepository::resumeDownload)
                descargasApartadas = emptyList()
                sincronizaba?.let { com.nuvio.app.core.sync.SyncManager.startPeriodicNuvioSyncPull(it) }
                sincronizaba = null
            }
        }
    }

    override fun soltarMemoria() {
        if (ArranqueCine.empezado) runCatching { coil3.SingletonImageLoader.get(coil3.PlatformContext.INSTANCE).memoryCache?.clear() }
    }

    // ───────────── Vistas ─────────────

    @Composable
    override fun vistaInicio(): VistaInicioCine {
        val listo by ArranqueCine.listo.collectAsState()
        val home by HomeRepository.uiState.collectAsState()
        val addons by AddonRepository.uiState.collectAsState()
        val progreso by WatchProgressRepository.uiState.collectAsState()
        val vistos by WatchedRepository.uiState.collectAsState()
        // qué filas se ven, en su orden (Configuración › Cine › Catálogos e Inicio de Cine) y las colecciones, que van entre los catálogos
        val orden by HomeCatalogSettingsRepository.uiState.collectAsState()
        val colecciones by remember { CollectionRepository.initialize(); CollectionRepository.collections }.collectAsState()
        val masPaginas = paginasExtra.toMap()
        val cuenta by CuentaNuvio.estado.collectAsState()
        // Configuración › Cine › Seguir viendo y los pósteres propios
        val sv by remember { ContinueWatchingPreferencesRepository.ensureLoaded(); ContinueWatchingPreferencesRepository.uiState }.collectAsState()
        val posteres = posteresPropios(CustomPosterScreen.HOME)
        // «siguiente»: series cuyo último episodio visto se terminó (el que sigue, de su meta)
        val siguientes by androidx.compose.runtime.produceState(
            emptyList<Pair<Long, SeguirViendoCine>>(), progreso.entries, vistos.watchedKeys, sv.upNextFromFurthestEpisode, sv.showUnairedNextUp,
        ) {
            value = siguientesEpisodios(progreso.entries, progreso.hiddenContentIds, vistos.items, vistos.watchedKeys, sv.upNextFromFurthestEpisode, sv.showUnairedNextUp)
        }
        return remember(listo, home, addons, progreso, siguientes, orden, colecciones, masPaginas, vistos.watchedKeys, sv, posteres, cuenta) {
            if (listo && CuentaNuvio.faltaPerfil) return@remember VistaInicioCine(
                carga = EstadoCarga.Error, mensaje = "Elige tu perfil en Configuración › Cine › Servicios conectados › Cuenta de Nuvio.",
            )
            val enCurso = progreso.continueWatchingEntries
                .filter { it.parentMetaId !in progreso.hiddenContentIds }
                .map { it.lastUpdatedEpochMs to it.aSeguirViendo() }
            val ids = enCurso.map { it.second.titulo.id }.toSet()
            // lo que se quitó de la fila (X › Quitar de Continuar viendo) no vuelve hasta que lo veas otra vez
            val juntos = (enCurso + siguientes.filter { it.second.titulo.id !in ids && nextUpDismissKey(it.second.titulo.id, null, null) !in sv.dismissedNextUpKeys })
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
            val porClave = home.sections.associateBy { it.key }
            val deCarpetas = colecciones.associateBy { "collection_${it.id}" }
            fun filaDe(s: HomeCatalogSection) = FilaCine(
                s.key, s.title, s.subtitle, s.addonName,
                (s.items.map { it.aTitulo() } + masPaginas[s.key]?.titulos.orEmpty()).distinctBy { it.clave }.map(posteres), s.availableItemCount,
            )
            val enOrden = orden.items.filter { it.enabled }.mapNotNull { x -> if (x.isCollection) deCarpetas[x.key]?.let { c -> c.copy(folders = c.folders.filter { f -> collectionFolderKey(c.id, f.id) !in orden.hiddenFolders }) }?.aFila(x.displayTitle) else porClave[x.key]?.let(::filaDe) }
            // lo que aún no esté en los ajustes del Inicio, al final
            val filas = (enOrden + home.sections.filter { s -> orden.items.none { it.key == s.key } }.map(::filaDe)).filter { it.titulos.isNotEmpty() || it.carpetas.isNotEmpty() }
            fun visto(t: TituloCine) = watchedItemKeys(type = t.tipo, id = t.id, season = null, episode = null).any(vistos.watchedKeys::contains)
            VistaInicioCine(
                carga = when {
                    !listo || home.isLoading -> EstadoCarga.Cargando
                    home.errorMessage != null && filas.isEmpty() -> EstadoCarga.Error
                    filas.isEmpty() -> EstadoCarga.Vacio
                    else -> EstadoCarga.Listo
                },
                seguirViendo = seguir,
                filas = filas,
                mensaje = home.errorMessage, conEncabezado = orden.heroEnabled,
                ofrecerCinemeta = listo && addons.addons.isEmpty() && !CuentaNuvio.esperandoComplementos(sinNinguno = true),
                vistos = if (vistos.watchedKeys.isEmpty()) emptySet() else filas.flatMap { f -> f.titulos.filter(::visto) }.map { it.clave }.toSet(),
            )
        }
    }

    @Composable
    override fun vistaBuscar(texto: String): VistaBuscarCine {
        val personas by androidx.compose.runtime.produceState(emptyList<PersonaCine>(), texto) {
            value = if (texto.isBlank()) emptyList() else PersonasTmdb.buscar(texto)
        }
        val addons by AddonRepository.uiState.collectAsState()
        val listos = addons.addons.count { it.manifest != null }
        LaunchedEffect(texto, listos) {
            if (texto.isBlank()) SearchRepository.clear() else SearchRepository.search(texto, addons.addons)
        }
        val s by SearchRepository.uiState.collectAsState()
        val recientes by remember { SearchHistoryRepository.ensureLoaded(); SearchHistoryRepository.uiState }.collectAsState()
        val posteres = posteresPropios(CustomPosterScreen.SEARCH)
        return remember(texto, s, recientes, personas, posteres) {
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
            )
        }
    }

    /** Lo leído de cada título para los filtros de Buscar (sin sus episodios ni su reparto). Los últimos 600. */
    private val datosLeidos = object : LinkedHashMap<String, TituloCine>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, TituloCine>) = size > 600
    }

    /** Seis a la vez y fuera de la interfaz; lo leído se enseña cada tanto y no de uno en uno. */
    @Composable
    override fun conDatos(titulos: List<TituloCine>, leer: Boolean): com.aio.cine.DatosResultados {
        fun completos() = titulos.map { t -> datosLeidos[t.clave]?.let { d -> t.copy(anio = t.anio ?: d.anio, generos = t.generos.ifEmpty { d.generos }, calificacion = t.calificacion ?: d.calificacion) } ?: t }
        var datos by remember(titulos) { androidx.compose.runtime.mutableStateOf(com.aio.cine.DatosResultados(titulos)) }
        LaunchedEffect(titulos, leer) {
            if (!leer) return@LaunchedEffect
            val faltan = titulos.filter { (it.generos.isEmpty() || it.calificacion == null) && it.clave !in datosLeidos }
            datos = com.aio.cine.DatosResultados(completos(), leyendo = faltan.isNotEmpty())
            if (faltan.isEmpty()) return@LaunchedEffect
            val turnos = kotlinx.coroutines.sync.Semaphore(6)
            var nuevos = 0
            kotlinx.coroutines.coroutineScope {
                faltan.forEach { t ->
                    launch {
                        turnos.acquire()
                        val d = try {
                            withContext(Dispatchers.IO) {
                                try { MetaDetailsRepository.fetch(t.tipo, t.id, cacheResult = false)?.aTitulo() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { null }
                            }
                        } finally { turnos.release() }
                        if (d != null) datosLeidos[t.clave] = d.copy(descripcion = null, calificaciones = emptyList())
                        if (++nuevos % 8 == 0) datos = com.aio.cine.DatosResultados(completos(), leyendo = true)
                    }
                }
            }
            datos = com.aio.cine.DatosResultados(completos())
        }
        return datos
    }

    @Composable
    override fun vistaDescubrir(): VistaDescubrirCine {
        val addons by AddonRepository.uiState.collectAsState()
        val firma = remember(addons) { addons.addons.enabledAddons().map { it.manifestUrl to (it.manifest != null) } }
        LaunchedEffect(firma) { SearchRepository.refreshDiscover(addons.addons) }
        val d by SearchRepository.discoverUiState.collectAsState()
        val posteres = posteresPropios(CustomPosterScreen.SEARCH)
        return remember(d, posteres) {
            VistaDescubrirCine(
                carga = when { d.isLoading -> EstadoCarga.Cargando; d.items.isNotEmpty() -> EstadoCarga.Listo; d.errorMessage != null -> EstadoCarga.Error; else -> EstadoCarga.Vacio },
                tipos = d.typeOptions, tipo = d.selectedType,
                // el mismo nombre en dos complementos se distingue con el del complemento
                catalogos = d.catalogOptions.map { o -> o.key to if (d.catalogOptions.count { it.catalogName == o.catalogName } > 1) "${o.catalogName} · ${o.addonName}" else o.catalogName },
                catalogo = d.selectedCatalogKey, generos = d.genreOptions, genero = d.selectedGenre, generoObligado = d.selectedCatalog?.genreRequired == true,
                titulos = d.items.map { posteres(it.aTitulo()) }.distinctBy { it.clave }, hayMas = d.canLoadMore,
                mensaje = when (d.emptyStateReason) {
                    DiscoverEmptyStateReason.NoActiveAddons -> "No tienes complementos activos. Agrégalos en Configuración › Cine › Complementos."
                    DiscoverEmptyStateReason.NoDiscoverCatalogs -> "Tus complementos no tienen catálogos para descubrir."
                    DiscoverEmptyStateReason.NoResults -> "Este catálogo no tiene títulos con ese género."
                    DiscoverEmptyStateReason.RequestFailed -> d.errorMessage ?: "No se pudo leer el catálogo."
                    null -> d.errorMessage
                },
            )
        }
    }

    override fun elegirTipoDescubrir(tipo: String) = SearchRepository.selectDiscoverType(tipo)
    override fun elegirCatalogoDescubrir(clave: String) = SearchRepository.selectDiscoverCatalog(clave)
    override fun elegirGeneroDescubrir(genero: String?) = SearchRepository.selectDiscoverGenre(genero)
    override fun masDeDescubrir() = SearchRepository.loadMoreDiscover()

    /** Lo que se pidió de más de cada catálogo del Inicio al llegar a su final. */
    private class PaginasExtra(val titulos: List<TituloCine>, val siguiente: Int?, val pidiendo: Boolean = false)
    private val paginasExtra = mutableStateMapOf<String, PaginasExtra>()
    private val alcance = kotlinx.coroutines.MainScope()

    override fun masDeFila(clave: String) {
        if (clave.startsWith(FilaDeCarpeta)) {
            clave.removePrefix(FilaDeCarpeta).toIntOrNull()?.let { FolderDetailRepository.selectTab(it); FolderDetailRepository.loadMoreSelectedTab() }
            return
        }
        val s = HomeRepository.uiState.value.sections.firstOrNull { it.key == clave } ?: return
        val destino = (s.target as? CatalogTarget.Addon)?.takeIf { it.supportsPagination } ?: return
        val antes = paginasExtra[clave]
        if (antes != null && (antes.pidiendo || antes.siguiente == null)) return
        val desde = antes?.siguiente ?: maxOf(s.availableItemCount, s.items.size)
        paginasExtra[clave] = PaginasExtra(antes?.titulos.orEmpty(), desde, pidiendo = true)
        alcance.launch {
            val p = runCatching { fetchCatalogPage(destino.manifestUrl, destino.contentType, destino.catalogId, destino.genre, skip = desde) }.getOrNull()
            val yaEstan = s.items.map { "${it.type}:${it.id}" }.toSet() + antes?.titulos.orEmpty().map { it.clave }
            val nuevos = p?.items.orEmpty().map { it.aTitulo() }.filter { it.clave !in yaEstan }
            // una página que no trae nada nuevo es el final (o el catálogo no sabe de páginas)
            paginasExtra[clave] = PaginasExtra(antes?.titulos.orEmpty() + nuevos, p?.nextSkip?.takeIf { nuevos.isNotEmpty() && it > desde })
        }
    }

    /** Lo que el catálogo no trae para el encabezado del Inicio (se pide al quedarse en el título; Nuvio lo guarda). */
    @Composable
    override fun detalle(titulo: TituloCine): TituloCine {
        val d by androidx.compose.runtime.produceState(titulo, titulo) {
            value = titulo
            val m = MetaDetailsRepository.peek(titulo.tipo, titulo.id) ?: runCatching { MetaDetailsRepository.fetch(titulo.tipo, titulo.id) }.getOrNull() ?: return@produceState
            value = titulo.con(m)
        }
        return d
    }

    @Composable
    override fun vistaPersona(persona: PersonaCine): VistaPaginaCine {
        val v by androidx.compose.runtime.produceState(VistaPaginaCine(EstadoCarga.Cargando, persona.papel, persona.nombre, foto = persona.foto), persona) { value = PersonasTmdb.pagina(persona) }
        return v.conPosteres()
    }

    @Composable
    override fun vistaCompania(compania: CompaniaCine): VistaPaginaCine {
        val v by androidx.compose.runtime.produceState(VistaPaginaCine(EstadoCarga.Cargando, if (compania.esCadena) "Cadena" else "Productora", compania.nombre, logo = compania.logo), compania) { value = paginaDeCompania(compania) }
        return v.conPosteres()
    }

    @Composable
    private fun VistaPaginaCine.conPosteres(): VistaPaginaCine {
        val posteres = posteresPropios(CustomPosterScreen.SEARCH)
        return remember(this, posteres) { copy(filas = filas.map { it.copy(titulos = it.titulos.map(posteres)) }) }
    }

    @Composable
    override fun vistaCarpeta(coleccion: String, carpeta: String): VistaPaginaCine {
        LaunchedEffect(coleccion, carpeta) { FolderDetailRepository.initialize(coleccion, carpeta) }
        val ui by FolderDetailRepository.uiState.collectAsState()
        val posteres = posteresPropios(CustomPosterScreen.HOME)
        return remember(ui, carpeta, posteres) {
            // la que estaba abierta antes no se enseña mientras se lee esta
            if (ui.folder != null && ui.folder?.id != carpeta) VistaPaginaCine(EstadoCarga.Cargando) else ui.aPagina(posteres)
        }
    }

    @Composable
    override fun guiaParaPadres(tipo: String, id: String): List<AvisoPadresCine> {
        val g by androidx.compose.runtime.produceState(emptyList<AvisoPadresCine>(), tipo, id) {
            value = emptyList()
            val imdb = id.takeIf { it.startsWith("tt") } ?: MetaDetailsRepository.peek(tipo, id)?.imdbId ?: return@produceState
            value = runCatching { ParentalGuideRepository.getParentalGuide(imdb) }.getOrNull()?.avisos().orEmpty()
        }
        return g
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

    // ───────────── Sagas ─────────────

    @Composable
    override fun historialVisto(): com.aio.cine.HistorialCine {
        val listo by ArranqueCine.listo.collectAsState()
        val progreso by WatchProgressRepository.uiState.collectAsState()
        val vistos by WatchedRepository.uiState.collectAsState()
        return remember(listo, progreso.entries, vistos.items) {
            val marcas = ArrayList<com.aio.cine.MarcaVistaCine>(progreso.entries.size + vistos.items.size)
            progreso.entries.forEach { e ->
                marcas += com.aio.cine.MarcaVistaCine(
                    e.parentMetaId.lowercase(), e.seasonNumber, e.episodeNumber, e.lastUpdatedEpochMs, e.isCompleted,
                    if (e.isCompleted) 1f else e.progressFraction.coerceIn(0f, 1f),
                )
            }
            vistos.items.forEach { w -> marcas += com.aio.cine.MarcaVistaCine(w.id.lowercase(), w.season, w.episode, w.markedAtEpochMs, true) }
            com.aio.cine.HistorialCine(marcas, listo)
        }
    }

    override suspend fun datosParaSaga(tipo: String, id: String): com.aio.cine.DatosTituloSaga? = withContext(Dispatchers.IO) {
        val meta = runCatching { MetaDetailsRepository.fetch(tipo, id, cacheResult = false) }.getOrNull() ?: return@withContext null
        val episodios = meta.videos.mapNotNull { v -> v.season?.takeIf { v.episode != null } }.groupingBy { it }.eachCount()
        com.aio.cine.DatosTituloSaga(episodios, meta.cast.map { it.name to it.photo })
    }

    override fun tieneTmdb(): Boolean = runCatching { com.nuvio.app.features.tmdb.TmdbSettingsRepository.effectiveApiKey().isNotBlank() }.getOrDefault(false)

    override suspend fun buscarSaga(nombre: String): com.aio.cine.SagaTmdb? {
        if (!tieneTmdb()) return null
        val r = runCatching { com.nuvio.app.features.collection.TmdbCollectionSourceResolver.searchCollections(nombre) }.getOrNull()?.firstOrNull() ?: return null
        fun img(p: String?, t: String) = p?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/$t/${it.removePrefix("/")}" }
        return com.aio.cine.SagaTmdb(r.id, r.name?.takeIf { it.isNotBlank() } ?: nombre, img(r.posterPath, "w500"), img(r.backdropPath, "w1280"))
    }

    override suspend fun partesDeSaga(id: Int): List<TituloCine>? {
        if (!tieneTmdb()) return null
        val fuente = com.nuvio.app.features.collection.CollectionSource(provider = "tmdb", tmdbSourceType = "collection", tmdbId = id, mediaType = "movie")
        val pagina = runCatching { com.nuvio.app.features.collection.TmdbCollectionSourceResolver.resolve(fuente) }.getOrNull() ?: return null
        return pagina.items.sortedBy { it.rawReleaseDate ?: it.releaseInfo ?: "9999" }.map { it.aTitulo() }
    }

    override suspend fun idTmdb(tipo: String, id: String): Int? {
        id.removePrefix("tmdb:").toIntOrNull()?.let { return it }
        if (!tieneTmdb()) return null
        val clase = if (tipo == "movie") "movie" else "tv"
        return runCatching { com.nuvio.app.features.tmdb.TmdbService.ensureTmdbId(id, clase) }.getOrNull()?.toIntOrNull()
    }

    // ───────────── El tráiler de la tarjeta que se abre ─────────────

    private val extractor by lazy { com.nuvio.app.features.trailer.InAppYouTubeExtractor() }
    /** Qué video es el tráiler de cada título (se recuerda entre sesiones). */
    private val cadena by lazy { CadenaTrailers(FuentesTrailerNuvio, com.aio.datos.Rutas.archivo("cine-trailers.json")) }
    /** Las direcciones ya resueltas y hasta cuándo valen: las de YouTube duran horas. null: no tiene o no se pudo. */
    private val trailersCortos = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, com.aio.cine.TrailerCorto?>>()

    private fun idiomaDeTrailers(): String? = EleccionNuvio.idiomaDe(com.nuvio.app.features.player.PlayerSettingsRepository.uiState.value.preferredAudioLanguage)

    /** «es-419» y luego cualquier español: las pistas de audio y los subtítulos que se aceptan. */
    private fun idiomasDeTrailers(): List<String> = idiomaDeTrailers()?.let { i -> listOf(i, i.substringBefore('-')).distinct() }.orEmpty()

    override suspend fun trailerCorto(titulo: TituloCine): com.aio.cine.TrailerCorto? {
        val ahora = System.currentTimeMillis()
        val idioma = idiomaDeTrailers()
        val clave = "${titulo.clave}|$idioma"
        trailersCortos[clave]?.takeIf { ahora < it.first }?.let { return it.second }
        val ids = cadena.buscar(titulo, idioma)
        // muchos videos ya no existen o están bloqueados en tu país: se prueban los tres mejores
        val t = ids.take(3).firstNotNullOfOrNull { id ->
            extractor.extractPreview("https://www.youtube.com/watch?v=$id", 720, idiomasDeTrailers())?.let { com.aio.cine.TrailerCorto(it.videoUrl, it.audioUrl, it.subtitlesUrl) }
        }
        if (t == null && ids.isNotEmpty()) cadena.ningunoSirvio(titulo, idioma)
        // si había y no se pudo (sin red, o YouTube pide esperar), se intenta otra vez en unos minutos
        trailersCortos[clave] = ahora + (if (t != null || ids.isEmpty()) 30 else 5) * 60_000L to t
        return t
    }

    override fun videoDeTarjeta(): com.aio.cine.VideoTarjeta = com.aio.cine.VideoTarjetaMpv(
        { com.nuvio.app.rutaLibmpvAio() }, com.nuvio.app.features.trailer.agenteDeTrailers()?.let { mapOf("user-agent" to it) }.orEmpty(), idiomasDeTrailers(),
    )

    /**
     * El tráiler de un videojuego, de YouTube: hablado en tu idioma (sin preferencia, español latino) y, si no lo hay, en inglés con
     * subtítulos en tu idioma. Con inglés el de Steam ya sirve: no se busca. null: ninguno de los dos (queda el de Steam).
     */
    override suspend fun trailerDeJuego(nombre: String, anio: Int?): com.aio.juegos.TrailerHallado? {
        val idioma = (idiomaDeTrailers() ?: "es-419").takeIf { !it.startsWith("en") } ?: return null
        val idiomas = listOf(idioma, idioma.substringBefore('-')).distinct()
        val clave = "juego:$nombre|$idioma"
        val ahora = System.currentTimeMillis()
        trailersDeJuegos[clave]?.takeIf { ahora < it.first }?.let { return it.second }
        suspend fun abrir(id: String, automaticos: Boolean = false) = extractor.extractPreview("https://www.youtube.com/watch?v=$id", 720, idiomas, automaticos)?.let { com.aio.cine.TrailerCorto(it.videoUrl, it.audioUrl, it.subtitlesUrl) }
        val propios = cadena.buscarJuego(nombre, anio, idioma)
        var hallado = propios.take(2).firstNotNullOfOrNull { abrir(it) }?.let { com.aio.juegos.TrailerHallado(it, nombreDeIdioma(idioma)) }
        var habia = propios.isNotEmpty()
        if (hallado == null) {
            val enIngles = cadena.buscarJuegoEnIngles(nombre, anio, idioma)
            habia = habia || enIngles.isNotEmpty()
            // sin subtítulos no gana nada sobre el de Steam, que abre más rápido
            hallado = enIngles.take(3).firstNotNullOfOrNull { id -> abrir(id, automaticos = true)?.takeIf { it.subtitulos != null } }
                ?.let { com.aio.juegos.TrailerHallado(it, "Inglés · subtítulos en ${nombreDeIdioma(idioma).substringBefore(' ').lowercase()}") }
        }
        trailersDeJuegos[clave] = ahora + (if (hallado != null || !habia) 30 else 5) * 60_000L to hallado
        return hallado
    }

    private val trailersDeJuegos = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, com.aio.juegos.TrailerHallado?>>()

    private fun nombreDeIdioma(i: String): String = when {
        i.equals("es-419", true) -> "Español latino"
        i.startsWith("es", true) -> "Español"
        else -> java.util.Locale.forLanguageTag(i).getDisplayLanguage(java.util.Locale.forLanguageTag("es")).replaceFirstChar { it.uppercase() }
    }

    override fun videoDeJuego(): com.aio.cine.VideoTarjeta = com.aio.cine.VideoTarjetaMpv(
        { com.nuvio.app.rutaLibmpvAio() }, mapOf("keep-open" to "yes") + com.nuvio.app.features.trailer.agenteDeTrailers()?.let { mapOf("user-agent" to it) }.orEmpty(), idiomasDeTrailers().ifEmpty { listOf("es-419", "es") },
    )

    // ───────────── La fuente automática y los idiomas ─────────────

    override val eleccion: com.aio.cine.reproductor.EleccionCine get() = EleccionNuvio.leer(servicios.preferenciasReproductor)
    override fun elegir(e: com.aio.cine.reproductor.EleccionCine) = EleccionNuvio.guardar(e, servicios.preferenciasReproductor)

    override fun reproducirTrailer(trailer: com.aio.cine.TrailerCine) = servicios.abrirEnlace(trailer.url)

    // ───────────── Acciones ─────────────

    override val fuentesCalendario: com.aio.cine.calendario.FuentesCalendario get() = CalendarioNuvio

    override fun guardarBusqueda(texto: String) = SearchHistoryRepository.recordSearch(texto)
    override fun borrarBusquedas() = SearchHistoryRepository.uiState.value.forEach(SearchHistoryRepository::removeSearch)

    override fun quitarDeSeguirViendo(s: SeguirViendoCine) {
        // lo que está a medias pierde su lugar guardado; lo ya visto sigue visto, y la serie no vuelve a la fila con «siguiente»
        WatchProgressRepository.uiState.value.entries.filter { it.parentMetaId == s.titulo.id && it.isResumable }.forEach { e ->
            if (e.seasonNumber != null && e.episodeNumber != null) WatchProgressRepository.removeProgress(e.parentMetaId, e.seasonNumber, e.episodeNumber) else WatchProgressRepository.removeProgress(e.parentMetaId)
        }
        if (s.temporada != null) ContinueWatchingPreferencesRepository.addDismissedNextUpKey(nextUpDismissKey(s.titulo.id, s.temporada, s.episodio))
    }

    override fun enBiblioteca(titulo: TituloCine): Boolean = LibraryRepository.uiState.value.items.any { it.id == titulo.id }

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

    private fun vistoDe(titulo: TituloCine, episodio: EpisodioCine?) = WatchedItem(
        id = titulo.id, type = titulo.tipo, name = titulo.nombre, poster = titulo.poster, releaseInfo = titulo.anio,
        season = episodio?.temporada, episode = episodio?.episodio, videoId = episodio?.videoId, markedAtEpochMs = System.currentTimeMillis(),
    )

    override fun alternarVisto(titulo: TituloCine, episodio: EpisodioCine?) = WatchedRepository.toggleWatched(vistoDe(titulo, episodio))

    override fun marcarVistos(titulo: TituloCine, episodios: List<EpisodioCine>, vistos: Boolean) {
        val l = episodios.map { vistoDe(titulo, it) }
        if (vistos) WatchedRepository.markWatched(l) else WatchedRepository.unmarkWatched(l)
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

    override suspend fun instalarComplemento(url: String): String? =
        if (CuentaNuvio.esperandoComplementos(AddonRepository.uiState.value.addons.isEmpty())) "Espera a que lleguen los complementos de tu cuenta de Nuvio e intenta otra vez."
        else agregarComplemento(url)

    private suspend fun agregarComplemento(url: String): String? = when (val r = AddonRepository.addAddon(url)) {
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

    override fun conectar(servicios: ServiciosCine) {
        this.servicios = servicios
        ReproductorAio.alOcultarDescarga = { this.servicios.alOcultarDescarga() }
        EleccionNuvio.conectar({ this.servicios.preferenciasReproductor.datos }, servicios.preferenciasReproductor)
    }

    // ───────────── Configuración › Cine ─────────────

    private val ajustesCine = AjustesCineNuvio({ this }) { servicios }

    @Composable
    override fun ajustes(pagina: com.aio.cine.PaginaCine): List<com.aio.cine.GrupoCineAjustes> = ajustesCine.pagina(pagina)

    @Composable
    override fun cuentaNuvio(): com.aio.cine.GrupoCineAjustes? = ajustesCine.cuentaNuvio()

    override fun ponerClaves(claves: com.aio.cine.ClavesCine) { if (ArranqueCine.empezado) ajustesCine.ponerClaves(claves) else clavesPendientes = claves }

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
    }
    override fun mostrarDescarga(d: com.aio.cine.DescargaEnPelicula?) { ReproductorAio.descarga = d }
    override val ventanita: java.awt.Rectangle?
        get() = com.nuvio.app.features.player.desktop.DesktopPlayerPictureInPicture.limitesEnPantalla

    override fun cambiarVolumen(paso: Int): Float? = ReproductorAio.cambiarVolumen(paso)

    override fun botonReproductor(e: com.aio.entrada.EventoEntrada) = ReproductorAio.boton(e.boton.name, e.tipo.name.lowercase())
    override val opcionesVentanita: Boolean get() = ReproductorAio.opcionesVentanita

    // reglas de reproducción: tu música pausa Cine cuando está en imagen en imagen
    override val enImagenEnImagen: Boolean
        get() = com.nuvio.app.features.player.desktop.DesktopPlayerPictureInPicture.isEnabled

    override val corriendoEnVentanita: Boolean
        get() = enImagenEnImagen && com.nuvio.app.features.player.desktop.DesktopPlayerPictureInPicture.controladorAio()?.isPausedForMediaControls() == false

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
    apaisado = posterShape == PosterShape.Landscape, estado = status, calificaciones = calificacionesDe(imdbRating, externalRatings),
)

internal fun LibraryItem.aTitulo() = TituloCine(
    id = id, tipo = type, nombre = name, poster = poster, fondo = banner, logo = logo, anio = releaseInfo,
    descripcion = description, calificacion = imdbRating, generos = genres, apaisado = posterShape == PosterShape.Landscape,
)

internal fun MetaDetails.aTitulo() = TituloCine(
    id = id, tipo = type, nombre = name, poster = poster, fondo = background, logo = logo, anio = releaseInfo,
    descripcion = description, calificacion = imdbRating, generos = genres, duracion = runtime, estado = status, calificaciones = calificacionesDe(imdbRating, externalRatings),
)

private fun calificacionesDe(imdb: String?, otras: List<MetaExternalRating>): List<Pair<String, String>> = buildList {
    imdb?.takeIf { it.isNotBlank() }?.let { add("IMDb" to it) }
    otras.filter { !it.source.equals("imdb", true) }.forEach { r ->
        add(r.source to if (r.value <= 10.0) String.format(java.util.Locale.ROOT, "%.1f", r.value) else "${r.value.toInt()} %")
    }
}

/** El título con lo que le falte de [m] (lo suyo manda). */
internal fun TituloCine.con(m: MetaDetails): TituloCine {
    val d = m.aTitulo()
    return copy(
        fondo = fondo ?: d.fondo, logo = logo ?: d.logo, poster = poster ?: d.poster, anio = d.anio ?: anio, descripcion = descripcion?.takeIf { it.isNotBlank() } ?: d.descripcion,
        calificacion = calificacion ?: d.calificacion, generos = generos.ifEmpty { d.generos }, duracion = duracion ?: d.duracion, estado = estado ?: d.estado,
        calificaciones = d.calificaciones.ifEmpty { calificaciones },
    )
}

/** La fila de una colección: sus carpetas. */
internal fun Collection.aFila(titulo: String): FilaCine = FilaCine(
    "collection_$id", titulo.ifBlank { title },
    carpetas = folders.map { f ->
        CarpetaCine(
            coleccion = id, id = f.id, titulo = f.title, portada = f.coverImageUrl, gif = f.focusGifUrl.takeIf { f.focusGifEnabled }, emoji = f.coverEmoji, logo = f.titleLogoUrl,
            fondo = f.heroBackdropUrl, sinTitulo = f.hideTitle,
            forma = when (f.posterShape) { PosterShape.Landscape -> FormaCarpeta.Apaisada; PosterShape.Square -> FormaCarpeta.Cuadrada; PosterShape.Poster -> FormaCarpeta.Poster },
        )
    },
)

/** De la más fuerte a la más leve; lo que no tiene, no sale. */
internal fun ParentalGuideResult.avisos(): List<AvisoPadresCine> = listOf(
    "Desnudez" to nudity, "Violencia" to violence, "Lenguaje inapropiado" to profanity, "Alcohol/Drogas" to alcohol, "Escenas aterradoras" to frightening,
).mapNotNull { (t, n) ->
    val nivel = when (n?.trim()?.lowercase()) { "severe" -> NivelAviso.Severo; "moderate" -> NivelAviso.Moderado; "mild" -> NivelAviso.Leve; else -> return@mapNotNull null }
    AvisoPadresCine(t, nivel)
}.sortedBy { it.nivel.ordinal }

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
    val detalles = si(MetaScreenSectionKey.DETAILS)
    return copy(
        titulo = if (a.showOverallRatings) titulo else titulo.copy(calificacion = null, calificaciones = emptyList()),
        creditos = creditos.takeIf { detalles }, pais = pais.takeIf { detalles }, idioma = idioma.takeIf { detalles },
        reparto = if (si(MetaScreenSectionKey.CAST)) reparto else emptyList(),
        trailers = if (si(MetaScreenSectionKey.TRAILERS)) trailers else emptyList(),
        masComoEsto = if (si(MetaScreenSectionKey.MORE_LIKE_THIS)) masComoEsto else emptyList(),
        cadenas = if (si(MetaScreenSectionKey.PRODUCTION)) cadenas else emptyList(), productoras = if (si(MetaScreenSectionKey.PRODUCTION)) productoras else emptyList(),
        deLaSaga = if (si(MetaScreenSectionKey.COLLECTION)) deLaSaga else emptyList(),
        conComentarios = comentarios && si(MetaScreenSectionKey.COMMENTS),
        episodios = if (a.blurUnwatchedEpisodes) episodios.map { it.copy(desenfocar = !it.visto) } else episodios,
    )
}

internal fun fichaDe(meta: MetaDetails, enBiblioteca: Boolean, vistos: Set<String>, progreso: List<WatchProgressEntry>): FichaCine {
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
            calificacion = v.rating?.takeIf { it > 0 }?.let { String.format(java.util.Locale.ROOT, "%.1f", it) },
        )
    }
    // los especiales (temporada 0), al final
    val temporadas = episodios.map { it.temporada }.distinct().sortedWith(compareBy<Int> { it == 0 }.thenBy { it })
    val quienes = meta.director.ifEmpty { if (titulo.esSerie) meta.writer else emptyList() }
    return FichaCine(
        titulo = titulo,
        creditos = quienes.takeIf { it.isNotEmpty() }?.let { (if (titulo.esSerie) "Creador: " else "Dirección: ") + it.take(3).joinToString(", ") },
        clasificacion = meta.ageRating?.takeIf { it.isNotBlank() }, fecha = fechaDeFicha(meta), pais = meta.country?.takeIf { it.isNotBlank() }?.let(::pais), idioma = meta.language?.takeIf { it.isNotBlank() }?.let(::idioma),
        reparto = meta.cast.take(24).map { PersonaCine(it.name, it.role, it.photo, id = it.tmdbId?.toString()) },
        temporadas = temporadas, episodios = episodios, masComoEsto = meta.moreLikeThis.map { it.aTitulo() },
        enBiblioteca = enBiblioteca, visto = visto(null, null), reanudar = deEste.filter { it.isResumable }.maxByOrNull { it.lastUpdatedEpochMs }?.aSeguirViendo(),
        trailers = meta.trailers.mapNotNull { t ->
            val youtube = t.site.equals("youtube", true)
            val url = when {
                youtube -> "https://www.youtube.com/watch?v=${t.key}"
                t.site.equals("vimeo", true) -> "https://vimeo.com/${t.key}"
                else -> t.key.takeIf { it.startsWith("http") }
            } ?: return@mapNotNull null
            val tipo = when (t.type.lowercase()) { "trailer" -> "Tráiler"; "teaser" -> "Avance"; "clip" -> "Clip"; "featurette", "behind the scenes" -> "Detrás de cámaras"; else -> t.type }
            com.aio.cine.TrailerCine(t.displayName ?: t.name, url, tipo, if (youtube) "https://i.ytimg.com/vi/${t.key}/hqdefault.jpg" else null)
        },
        cadenas = meta.networks.map { CompaniaCine(it.name, it.logo, it.tmdbId, esCadena = true) },
        productoras = meta.productionCompanies.map { CompaniaCine(it.name, it.logo, it.tmdbId) },
        saga = meta.collectionName, deLaSaga = meta.collectionItems.map { it.aTitulo() },
    )
}

/** «2022-» de una serie que sigue, «2016-2021» de una que terminó; de una película, su año (o la fecha si viene completa). */
internal fun fechaDeFicha(m: MetaDetails): String? {
    val desde = m.releaseInfo?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    if (m.type == "movie") return desde
    val primero = desde.take(4).takeIf { a -> a.length == 4 && a.all(Char::isDigit) } ?: return desde
    val termino = m.status?.lowercase()?.let { it in listOf("ended", "canceled", "cancelled") } == true
    val ultimo = desde.drop(5).take(4).takeIf { a -> a.length == 4 && a.all(Char::isDigit) } ?: m.lastAirDate?.take(4)
    return when { !termino -> "$primero-"; ultimo == null || ultimo == primero -> primero; else -> "$primero-$ultimo" }
}
