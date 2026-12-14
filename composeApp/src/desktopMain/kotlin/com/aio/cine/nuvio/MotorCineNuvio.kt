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
import com.nuvio.app.features.watched.WatchedItem
import com.nuvio.app.features.watched.WatchedRepository
import com.nuvio.app.features.watched.watchedItemKeys
import com.nuvio.app.features.watchprogress.WatchProgressEntry
import com.nuvio.app.features.watchprogress.WatchProgressRepository
import kotlinx.coroutines.launch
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
        return remember(listo, home, addons, progreso) {
            val seguir = progreso.continueWatchingEntries
                .filter { it.parentMetaId !in progreso.hiddenContentIds }
                .map { it.aSeguirViendo() }
            val filas = home.sections.map { s ->
                FilaCine(s.key, s.title, s.subtitle, s.addonName, s.items.map { it.aTitulo() }, s.availableItemCount)
            }
            VistaInicioCine(
                carga = when {
                    !listo || home.isLoading -> EstadoCarga.Cargando
                    home.errorMessage != null && filas.isEmpty() -> EstadoCarga.Error
                    filas.isEmpty() -> EstadoCarga.Vacio
                    else -> EstadoCarga.Listo
                },
                destacados = home.heroItems.map { it.aTitulo() },
                seguirViendo = seguir,
                filas = filas,
                mensaje = home.errorMessage,
                ofrecerCinemeta = listo && addons.addons.isEmpty(),
            )
        }
    }

    @Composable
    override fun vistaBuscar(texto: String): VistaBuscarCine {
        val addons by AddonRepository.uiState.collectAsState()
        val listos = addons.addons.count { it.manifest != null }
        LaunchedEffect(texto, listos) {
            if (texto.isBlank()) SearchRepository.clear() else SearchRepository.search(texto, addons.addons)
        }
        val s by SearchRepository.uiState.collectAsState()
        val recientes by SearchHistoryRepository.uiState.collectAsState()
        return remember(texto, s, recientes) {
            val filas = s.sections.map { sec -> FilaCine(sec.key, sec.title, sec.subtitle, sec.addonName, sec.items.map { it.aTitulo() }, sec.availableItemCount) }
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
            )
        }
    }

    @Composable
    override fun vistaBiblioteca(): VistaBibliotecaCine {
        val lib by remember { LibraryRepository.ensureLoaded(); LibraryRepository.uiState }.collectAsState()
        val conectados by TrackingProviderRegistry.connectedProviderIds.collectAsState()
        return remember(lib, conectados) {
            VistaBibliotecaCine(
                carga = if (!lib.isLoaded || lib.isLoading) EstadoCarga.Cargando else if (lib.items.isEmpty()) EstadoCarga.Vacio else EstadoCarga.Listo,
                origen = if (lib.sourceMode == LibrarySourceMode.TRAKT) OrigenBiblioteca.Trakt else OrigenBiblioteca.Local,
                traktConectado = TrackingProviderId.TRAKT in conectados,
                secciones = lib.sections.map { sec -> FilaCine("lib:${sec.type}", sec.displayTitle, titulos = sec.items.map { it.aTitulo() }) },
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
        return remember(d) { VistaDescargasCine(d.items.sortedByDescending { it.createdAtEpochMs }.map { it.aDescarga() }) }
    }

    @Composable
    override fun vistaComplementos(): VistaComplementosCine {
        val a by AddonRepository.uiState.collectAsState()
        val p by remember { PluginRepository.initialize(); PluginRepository.uiState }.collectAsState()
        return remember(a, p) {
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
                    )
                },
                repositorios = p.repositories.map { r -> RepositorioPluginsCine(r.manifestUrl, r.name, r.scraperCount, r.isRefreshing, r.errorMessage) },
                pluginsActivos = p.pluginsEnabled,
                agruparPorRepositorio = p.groupStreamsByRepository,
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
        return remember(ui, lib, vistos, progreso, tipo, id) {
            val meta = ui.meta?.takeIf { it.id == id || !ui.isLoading }
            if (meta == null) {
                VistaFichaCine(if (ui.isLoading || ui.errorMessage == null) EstadoCarga.Cargando else EstadoCarga.Error, mensaje = ui.errorMessage)
            } else {
                VistaFichaCine(EstadoCarga.Listo, fichaDe(meta, lib.items.any { it.id == meta.id }, vistos.watchedKeys, progreso.entries))
            }
        }
    }

    @Composable
    override fun perfil(): String {
        val p by ProfileRepository.state.collectAsState()
        return p.activeProfile?.name?.takeIf { it.isNotBlank() } ?: ArranqueCine.PerfilLocal
    }

    // ───────────── Acciones ─────────────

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
    override fun activarPlugins(activos: Boolean) = PluginRepository.setPluginsEnabled(activos)

    override fun conectar(servicios: ServiciosCine) { this.servicios = servicios }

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
    override val menuRapidoAbierto: Boolean get() = ReproductorAio.menuAbierto
    override fun soltar(pantalla: com.aio.cine.PantallaCine) = fuentes.soltar(pantalla)

    companion object {
        const val Cinemeta = "https://v3-cinemeta.strem.io/manifest.json"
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

private fun DownloadItem.aDescarga(): DescargaCine {
    val gb = { b: Long -> String.format(java.util.Locale("es", "MX"), "%.1f GB", b / 1_073_741_824.0) }
    val nombre = title + if (seasonNumber != null && episodeNumber != null) " · T$seasonNumber E$episodeNumber" else ""
    val partes = listOfNotNull(
        streamTitle.takeIf { it.isNotBlank() },
        totalBytes?.takeIf { it > 0 }?.let(gb),
        when (status) {
            DownloadStatus.Completed -> "Lista para ver sin internet"
            DownloadStatus.Downloading -> "${(progressFraction * 100).toInt()} %"
            DownloadStatus.Paused -> "En pausa"
            DownloadStatus.Failed -> "Falló"
        },
    )
    return DescargaCine(
        id = id, titulo = nombre, detalle = partes.joinToString(" · "),
        estado = when (status) {
            DownloadStatus.Completed -> EstadoDescargaCine.Completa
            DownloadStatus.Downloading -> EstadoDescargaCine.Bajando
            DownloadStatus.Paused -> EstadoDescargaCine.Pausada
            DownloadStatus.Failed -> EstadoDescargaCine.Fallida
        },
        progreso = progressFraction, poster = poster, tipo = parentMetaType, idPadre = parentMetaId, error = errorMessage,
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
        enBiblioteca = enBiblioteca, visto = visto(null, null), reanudar = reanudar, conTrailer = meta.trailers.isNotEmpty(),
    )
}
