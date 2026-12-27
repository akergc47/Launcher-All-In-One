package com.aio.cine.nuvio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalDensity
import androidx.navigation3.runtime.rememberNavBackStack
import com.aio.cine.AccionesFuentesCine
import com.aio.cine.EstadoCarga
import com.aio.cine.FuenteCine
import com.aio.cine.GrupoFuentesCine
import com.aio.cine.NavegacionCine
import com.aio.cine.OrdenReproductor
import com.aio.cine.PantallaCine
import com.aio.cine.PedidoReproduccion
import com.aio.cine.VistaFuentesCine
import com.aio.cine.AlternativaCine
import com.aio.cine.SinCoincidenciaCine
import com.aio.cine.reproductor.DatosFuente
import com.aio.cine.reproductor.FuenteAutomatica
import com.aio.cine.reproductor.ObjetivoFuente
import com.aio.cine.reproductor.PreferenciaFuente
import com.aio.cine.reproductor.nombreCorto
import com.aio.reproduccion.LosslessCine
import com.aio.reproduccion.LosslessScaling
import com.nuvio.app.AioFuentes
import com.nuvio.app.PlayerDestination
import com.nuvio.app.StreamDestination
import com.nuvio.app.disposeRouteResources
import com.nuvio.app.navigationSavedStateConfiguration
import com.nuvio.app.features.details.MetaDetailsRepository
import com.nuvio.app.features.downloads.DownloadSubtitles
import com.nuvio.app.features.downloads.DownloadsRepository
import com.nuvio.app.features.p2p.P2pSettingsRepository
import com.nuvio.app.features.player.PlayerCommand
import com.nuvio.app.features.player.PlayerControllerBridge
import com.nuvio.app.features.player.PlayerLaunch
import com.nuvio.app.features.player.PlayerLaunchStore
import com.nuvio.app.features.player.PlayerSettingsRepository
import com.nuvio.app.features.profiles.ProfileRepository
import com.nuvio.app.features.streams.StreamBadgeSettingsRepository
import com.nuvio.app.features.streams.StreamDebridCacheState
import com.nuvio.app.features.streams.StreamItem
import com.nuvio.app.features.streams.StreamLaunch
import com.nuvio.app.features.streams.StreamLaunchStore
import com.nuvio.app.features.streams.StreamsRepository
import com.nuvio.app.features.streams.resolveStreamResumeState
import com.nuvio.app.features.watchprogress.WatchProgressRepository
import com.nuvio.app.navigation.AppRoute
import com.nuvio.app.navigation.NuvioNavigator
import com.nuvio.app.navigation.PlayerRoute
import com.nuvio.app.navigation.StreamRoute
import kotlinx.coroutines.launch

/**
 * Fuentes y reproductor de Cine con lo de Nuvio: la lógica de abrir un stream es la de StreamDestination (último
 * enlace, reproducción automática, Debrid, Usenet, servidores, P2P) y el reproductor es PlayerDestination; AIO
 * dibuja la lista y su navegación (cada uno vive en una pila de Nuvio de una sola pantalla, cuyo «atrás» y
 * «reemplazar» van a la pila de Cine).
 */
internal class FuentesYReproductor(private val motor: MotorCineNuvio) {
    private val lossless = LosslessCine(enviar = { LosslessScaling.enviarAtajo(it, ventanaAio()) })

    fun pedir(p: PedidoReproduccion): Long {
        val t = p.titulo
        val ep = p.episodio
        return StreamLaunchStore.put(
            StreamLaunch(
                profileId = ProfileRepository.activeProfileId,
                type = t.tipo,
                videoId = ep?.videoId ?: t.id,
                parentMetaId = t.id,
                parentMetaType = t.tipo,
                title = t.nombre,
                logo = t.logo,
                poster = t.poster,
                background = t.fondo,
                seasonNumber = ep?.temporada,
                episodeNumber = ep?.episodio,
                episodeTitle = ep?.titulo?.takeIf { it.isNotBlank() },
                episodeThumbnail = ep?.miniatura,
                resumePositionMs = p.reanudarMs?.takeIf { it > 0 },
                manualSelection = p.elegirFuente,
                startFromBeginning = p.desdeElPrincipio,
                bestMatchTarget = p.objetivo?.texto,
            ),
        )
    }

    fun reproducirDescarga(id: String): Long? {
        val item = DownloadsRepository.uiState.value.items.firstOrNull { it.id == id } ?: return null
        val url = DownloadsRepository.playableLocalFileUri(item) ?: return null
        com.nuvio.app.features.streams.StreamBestMatch.sessionTarget = null
        val guardado = item.videoId.takeIf { it.isNotBlank() }?.let(WatchProgressRepository::progressForVideo)?.takeIf { it.isResumable }
        return PlayerLaunchStore.put(
            PlayerLaunch(
                profileId = ProfileRepository.activeProfileId,
                title = item.title,
                sourceUrl = url,
                sourceHeaders = emptyMap(),
                sourceResponseHeaders = emptyMap(),
                externalSubtitles = DownloadSubtitles.localSubtitles(url),
                streamType = null,
                logo = item.logo,
                poster = item.poster,
                background = item.background,
                seasonNumber = item.seasonNumber,
                episodeNumber = item.episodeNumber,
                episodeTitle = item.episodeTitle,
                episodeThumbnail = item.episodeThumbnail,
                streamTitle = item.streamTitle,
                streamSubtitle = item.streamSubtitle,
                providerName = item.providerName,
                providerAddonId = item.providerAddonId,
                contentType = item.contentType,
                videoId = item.videoId,
                parentMetaId = item.parentMetaId,
                parentMetaType = item.parentMetaType,
                initialPositionMs = guardado?.lastPositionMs?.takeIf { it > 0L } ?: 0L,
                initialProgressFraction = guardado?.progressFraction?.takeIf { it > 0f },
            ),
        )
    }

    /** El tráiler de Sintel (Blender Foundation, CC BY), a 24 fps: para probar los 60 FPS sin buscar una película. */
    fun videoDePrueba(): Long = PlayerLaunchStore.put(
        PlayerLaunch(
            profileId = ProfileRepository.activeProfileId,
            title = "Video de prueba · Sintel",
            sourceUrl = "https://media.w3.org/2010/05/sintel/trailer.mp4",
            sourceHeaders = emptyMap(),
            sourceResponseHeaders = emptyMap(),
            streamTitle = "Tráiler de Sintel (Blender Foundation, CC BY)",
            streamSubtitle = null,
            providerName = "Muestra",
            providerAddonId = null,
            streamType = null,
            logo = null,
            poster = null,
            background = null,
            seasonNumber = null,
            episodeNumber = null,
            episodeTitle = null,
            episodeThumbnail = null,
            contentType = "movie",
            videoId = VideoDePrueba,
            parentMetaId = VideoDePrueba,
            parentMetaType = "movie",
        ),
    ).also { pruebas += it }

    private val pruebas = mutableSetOf<Long>()

    fun soltar(p: PantallaCine) {
        // el video de prueba no se queda en «Seguir viendo»
        if (p is PantallaCine.Reproductor && pruebas.remove(p.clave)) WatchProgressRepository.clearProgress(VideoDePrueba, VideoDePrueba)
        when (p) {
            is PantallaCine.Fuentes -> disposeRouteResources(StreamRoute(p.clave))
            is PantallaCine.Reproductor -> disposeRouteResources(PlayerRoute(p.clave))
            else -> {}
        }
    }

    /** Una pila de Nuvio con [ruta] sola: su «atrás» y lo que abre van a la pila de Cine. */
    @Composable
    private fun navegador(ruta: AppRoute, nav: NavegacionCine): NuvioNavigator {
        val pila = rememberNavBackStack(navigationSavedStateConfiguration, ruta)
        return remember(pila, nav) {
            NuvioNavigator(
                backStack = pila,
                onExternalNavigate = { r, _ -> (r as? PlayerRoute)?.let { nav.abrirReproductor(it.launchId) } },
                onExternalBack = { nav.volver() },
                onExternalReplace = { r -> (r as? PlayerRoute)?.let { nav.reemplazarPorReproductor(it.launchId) } },
            )
        }
    }

    @Composable
    fun Fuentes(clave: Long, nav: NavegacionCine, contenido: @Composable (VistaFuentesCine, AccionesFuentesCine) -> Unit) {
        val navegador = navegador(StreamRoute(clave), nav)
        val p2p by remember { P2pSettingsRepository.ensureLoaded(); P2pSettingsRepository.uiState }.collectAsState()
        val alcance = rememberCoroutineScope()
        // lo de AIO se dibuja con la escala de AIO; lo de Nuvio (diálogo de P2P) con la de la ventana
        val densidadAio = LocalDensity.current
        EntornoNuvio {
            StreamDestination(
                route = StreamRoute(clave),
                navController = navegador,
                p2pEnabled = p2p.p2pEnabled,
                openExternalPlayback = { abrirExterno(it) },
                openExternalStreamUrl = { motor.servicios.abrirEnlace(it); true },
                onLandscapeLoadingChanged = {},
                aioContenido = { f ->
                    CompositionLocalProvider(LocalDensity provides densidadAio) { ListaFuentes(f, nav, contenido) }
                },
            )
        }
    }

    @Composable
    private fun ListaFuentes(f: AioFuentes, nav: NavegacionCine, contenido: @Composable (VistaFuentesCine, AccionesFuentesCine) -> Unit) {
        val l = f.launch
        if (f.videoResuelto) {
            LaunchedEffect(l.type, f.videoId, l.seasonNumber, l.episodeNumber, l.manualSelection, l.bestMatchTarget) {
                StreamsRepository.load(
                    type = l.type, videoId = f.videoId, parentMetaId = l.parentMetaId ?: f.videoId,
                    season = l.seasonNumber, episode = l.episodeNumber, manualSelection = l.manualSelection, bestMatchTarget = l.bestMatchTarget,
                )
            }
        }
        val ui by StreamsRepository.uiState.collectAsState()
        val progreso by WatchProgressRepository.uiState.collectAsState()
        val guardado = if (l.startFromBeginning) null else progreso.progressForVideo(f.videoId, l.parentMetaId, l.seasonNumber, l.episodeNumber)
        val reanudar = resolveStreamResumeState(guardado, l.resumePositionMs, l.resumeProgressFraction, l.startFromBeginning)
        val streams = ui.allStreams
        // Configuración › Cine › Al reproducir
        val etiquetado by remember { StreamBadgeSettingsRepository.ensureLoaded(); StreamBadgeSettingsRepository.uiState }.collectAsState()
        val meta = MetaDetailsRepository.uiState.value.meta?.takeIf { it.id == (l.parentMetaId ?: f.videoId) }
        // la fuente automática: mientras busca lo dice y, si ninguna cumple, la mejor va primero con el porqué
        val ajustes by PlayerSettingsRepository.uiState.collectAsState()
        val objetivo = ObjetivoFuente.de(l.bestMatchTarget)
        val automatica = objetivo != null || ajustes.streamAutoPlayMode == com.nuvio.app.features.streams.StreamAutoPlayMode.BEST_MATCH && !l.manualSelection
        val datosReproductor = motor.servicios.preferenciasReproductor.datos
        val sugerida = remember(streams, automatica, ui.isDirectAutoPlayFlow, datosReproductor.calidades, ajustes.preferredAudioLanguage, ajustes.preferredSubtitleLanguage, meta) {
            if (!automatica || ui.isDirectAutoPlayFlow || streams.isEmpty() || ui.groups.all { it.addonId == "embedded" }) null
            else {
                val p = EleccionNuvio.preferencia(datosReproductor, l.bestMatchTarget)
                val d = streams.map { it.datos(meta?.language) }
                FuenteAutomatica.ordenar(streams.indices.toList(), p) { d[it] }.first().first.let { i -> i to FuenteAutomatica.motivo(d[i], p) }
            }
        }
        val sinCoincidencia = remember(ui.groups, ui.isDirectAutoPlayFlow, objetivo, meta) {
            if (objetivo == null || ui.isDirectAutoPlayFlow || ui.autoPlayStream != null) null
            else sinCoincidencia(objetivo, ui.groups.flatMap { it.streams }.map { it.datos(meta?.language) }, com.aio.sistema.PantallaHdr.activo) { o ->
                nav.reemplazarPorFuentes(StreamLaunchStore.put(l.copy(bestMatchTarget = o.texto)))
            }
        }
        val vista = VistaFuentesCine(
            titulo = l.title,
            episodio = if (l.seasonNumber != null && l.episodeNumber != null) listOfNotNull("T${l.seasonNumber} E${l.episodeNumber}", l.episodeTitle).joinToString(" · ") else null,
            reanudar = reanudar.positionMs?.let { "Reanudar desde ${tiempoTexto(it)}" }
                ?: reanudar.progressFraction?.let { "Reanudar desde el ${(it * 100).toInt()} %" },
            fondo = l.background ?: l.poster,
            logo = l.logo,
            carga = when {
                !f.videoResuelto || ui.isAnyLoading && streams.isEmpty() -> EstadoCarga.Cargando
                streams.isEmpty() && ui.emptyStateReason != null -> EstadoCarga.Vacio
                streams.isEmpty() -> EstadoCarga.Cargando
                else -> EstadoCarga.Listo
            },
            grupos = ui.groups.map { g -> GrupoFuentesCine(g.addonId, g.addonName, g.streams.size, g.isLoading, g.error) },
            filtro = ui.selectedFilter,
            fuentes = remember(streams, etiquetado) {
                val veces = HashMap<String, Int>()
                streams.mapIndexed { i, s ->
                    val clave = listOf(s.addonId, s.streamLabel, s.infoHash ?: s.nzbUrl ?: s.playableDirectUrl ?: s.externalOpenUrl ?: s.description, s.fileIdx).joinToString("|")
                    val n = veces.merge(clave, 1, Int::plus)
                    val fu = s.aFuente(i).copy(clave = "$clave#$n")
                    if (etiquetado.showFileSizeBadges) fu else fu.copy(tamano = null)
                }
            }.let { f -> sugerida?.first?.let { i -> f.getOrNull(i) }?.let { s -> listOf(s.copy(destacadas = listOf("Sugerida") + s.destacadas)) + (f - s) } ?: f },
            motivoSugerida = sugerida?.second,
            preparando = f.preparando,
            mensajePreparando = f.mensajePreparando
                ?: if (!automatica || ui.autoPlayStream != null) null else if (objetivo != null) "Buscando ${objetivo.nombre}…" else if (ui.isDirectAutoPlayFlow) "Buscando la mejor fuente…" else null,
            sinCoincidencia = sinCoincidencia,
            mensaje = ui.emptyStateReason?.let { motivoFuentes(it) },
            anio = meta?.releaseInfo?.take(4)?.takeIf { a -> a.length == 4 && a.all(Char::isDigit) },
            duracion = meta?.let { m -> m.videos.firstOrNull { it.id == f.videoId }?.runtime?.let { min -> tiempoTexto(min * 60_000L) } ?: m.runtime },
            pendientes = ui.groups.count { it.isLoading },
        )
        val acciones = AccionesFuentesCine(
            alElegir = { fu -> streams.getOrNull(fu.id)?.let { f.onStreamSelected(it, reanudar.positionMs, reanudar.progressFraction) } },
            alAbrirExterno = { fu -> streams.getOrNull(fu.id)?.let { f.onStreamActionOpen(it, true, reanudar.positionMs, reanudar.progressFraction) } },
            alCopiarEnlace = { fu ->
                streams.getOrNull(fu.id)?.let { s -> s.playableDirectUrl ?: s.externalOpenUrl ?: s.torrentMagnetUri }?.let { url ->
                    runCatching { java.awt.Toolkit.getDefaultToolkit().systemClipboard.setContents(java.awt.datatransfer.StringSelection(url), null) }
                    motor.servicios.aviso("Se copió el enlace del stream.")
                } ?: motor.servicios.aviso("Esta fuente no tiene un enlace directo.")
            },
            alFiltrar = { StreamsRepository.selectFilter(it) },
            alRecargar = {
                StreamsRepository.reload(l.type, f.videoId, l.parentMetaId ?: f.videoId, l.seasonNumber, l.episodeNumber, l.manualSelection, l.bestMatchTarget)
            },
            alVolver = f.onBack,
        )
        contenido(vista, acciones)
    }

    /** Nuvio no tiene reproductor externo en Windows: AIO no lo ofrece. */
    private fun abrirExterno(launch: PlayerLaunch): Boolean {
        motor.servicios.aviso(SinExterno)
        return false
    }

    @Composable
    fun Reproductor(clave: Long, nav: NavegacionCine) {
        val ruta = PlayerRoute(clave)
        val navegador = navegador(ruta, nav)
        val ajustes by remember { PlayerSettingsRepository.ensureLoaded(); PlayerSettingsRepository.uiState }.collectAsState()
        val alcance = rememberCoroutineScope()
        val s = motor.servicios
        val mejoras = remember(clave) { MejorasReproductor(alcance, s.preferenciasReproductor, s.aviso, { com.nuvio.app.rutaLibmpvAio() }, s.atajoLossless, lossless) }
        DisposableEffect(clave) {
            ReproductorAio.imagenEnImagenPosible = motor.admiteImagenEnImagen
            val pip = com.nuvio.app.features.player.desktop.DesktopPlayerPictureInPicture
            pip.dentroDeAio = { s.preferenciasReproductor.datos.lugarPip.dentro(com.aio.sistema.ModoXbox::activo) }
            pip.alPasarDentro = { s.aviso("La película pequeña va dentro de AIO: Windows no dejó abrirla aparte") }
            ReproductorAio.mantener = null
            ReproductorAio.extra = { mejoras.escribir(this) }
            ReproductorAio.alCrearse = { mejoras.alCrearse() }
            ReproductorAio.alQuitarSubtitulos = { mejoras.revisarSecundario() }
            ReproductorAio.alEvento = { tipo, texto, valor -> if (!mejoras.evento(tipo, texto, valor)) alcance.launch { evento(tipo, valor, nav) } }
            s.preferenciasReproductor.alCambiar = { mejoras.alCambiarPreferencias() }
            // el motor de video pudo crearse antes que esto
            if (ReproductorAio.conectado) mejoras.alCrearse()
            s.alEmpezarReproduccion()
            onDispose {
                lossless.alSalir(s.atajoLossless())
                ReproductorAio.opcionesVentanita = false
                ReproductorAio.mantener = null
                ReproductorAio.alEvento = { _, _, _ -> }
                ReproductorAio.alCrearse = {}
                ReproductorAio.alQuitarSubtitulos = {}
                ReproductorAio.extra = {}
                s.preferenciasReproductor.alCambiar = {}
                mejoras.cerrar()
                s.alTerminarReproduccion()
            }
        }
        // Configuración › Cine › 60 FPS › «Activar al empezar»: cuando ya hay imagen en el reproductor
        LaunchedEffect(clave) {
            if (!s.losslessAlEmpezar() || !LosslessScaling.compatible) return@LaunchedEffect
            var intentos = 0
            while (!ReproductorAio.hayImagen() && intentos < 240) { kotlinx.coroutines.delay(500); intentos++ }
            if (!ReproductorAio.hayImagen()) return@LaunchedEffect
            kotlinx.coroutines.delay(1_500)
            lossless.encender(s.atajoLossless())?.let(s.aviso)
            ReproductorAio.refrescar()
        }
        // la imagen en imagen de Nuvio entra o sale (R3, P, o la X de su ventana): AIO lo sabe para mover el reproductor
        LaunchedEffect(clave) {
            com.nuvio.app.features.player.desktop.DesktopPlayerPictureInPicture.changes.collect {
                nav.imagenEnImagen(com.nuvio.app.features.player.desktop.DesktopPlayerPictureInPicture.isEnabled)
            }
        }
        // se cambió el estilo de los subtítulos (desde Ajustes): el estilo guardado en uso cambia con él; y la imagen
        LaunchedEffect(ajustes.subtitleStyle, ajustes.assSubtitleStyle) { mejoras.alCambiarEstilo() }
        LaunchedEffect(ajustes.showPlayerLoadingStatus) { ReproductorAio.refrescar() }
        val externalPlayerLauncher = com.nuvio.app.features.player.rememberExternalPlayerLauncher { }
        EntornoNuvio {
            PlayerDestination(
                route = ruta,
                navController = navegador,
                externalPlayerId = ajustes.externalPlayerId,
                externalPlayerNotConfiguredText = SinExterno,
                externalPlayerFailedText = SinExterno,
                onExternalPlayerLaunch = {},
                launchExternalPlayer = externalPlayerLauncher,
                openExternalStreamUrl = { s.abrirEnlace(it); true },
                onSystemBackHandlerChanged = { _, _ -> },
                // sin Watch Party
                onOpenPartyMedia = {},
            )
        }
    }

    /** Los eventos de la ventanita (imagen en imagen) que manda la página del reproductor. */
    private fun evento(tipo: String, valor: Double, nav: NavegacionCine) {
        when (tipo) {
            // la ventanita: a pantalla completa, cerrar la película o cambiarla de esquina (0 a 3)
            // dentro de AIO, el arrastre lo hace AIO («aioVentanitaArrastrar|x,y», en píxeles)
            "aioVentanitaTamano" -> com.nuvio.app.features.player.desktop.DesktopPlayerPictureInPicture.cambiarTamano(valor.toInt())
            "aioVentanitaVolver" -> motor.alternarImagenEnImagen()
            "aioVentanitaEsquina" -> com.nuvio.app.features.player.desktop.DesktopPlayerPictureInPicture.moverAEsquina(valor.toInt())
            "aioExit" -> if (!PlayerControllerBridge.dispatch(PlayerCommand.Back)) nav.volver()
        }
    }

    fun orden(o: OrdenReproductor): Boolean {
        when (o) {
            OrdenReproductor.Salir -> return PlayerControllerBridge.dispatch(PlayerCommand.Back)
            OrdenReproductor.CerrarPanel -> ReproductorAio.ordenar("atras")
            OrdenReproductor.OpcionesVentanita -> ReproductorAio.ordenar("opciones")
        }
        return ReproductorAio.conectado
    }
}

/**
 * No se abrió nada con el botón [pedido]: qué se dice y qué se ofrece. Nunca se reproduce otra cosa sin preguntar. null: no hay ni
 * una fuente (eso lo dice la lista vacía).
 */
internal fun sinCoincidencia(pedido: ObjetivoFuente, fuentes: List<DatosFuente>, hdr: Boolean, buscar: (ObjetivoFuente) -> Unit): SinCoincidenciaCine? {
    if (fuentes.isEmpty()) return null
    fun cuantas(n: Int) = if (n == 1) "1 fuente" else "$n fuentes"
    val buenas = fuentes.count { FuenteAutomatica.puntuar(it, PreferenciaFuente(pedido.calidad, pedido.idioma)).cumple }
    val otras = FuenteAutomatica.alternativas(fuentes, pedido, hdr).map { (o, n) -> AlternativaCine(if (o.idioma == null) "${o.calidad.nombre} con varios audios" else o.nombre, cuantas(n)) { buscar(o) } }
    val enIdioma = pedido.idioma?.let { " en ${nombreCorto(it)}" }.orEmpty()
    return if (buenas > 0) SinCoincidenciaCine(
        "No se pudo abrir ${pedido.calidad.nombre}$enIdioma", "Hay ${cuantas(buenas)}, pero tardó en contestar o no se pudo abrir sola.",
        listOf(AlternativaCine("Intentar otra vez: ${pedido.nombre}", cuantas(buenas)) { buscar(pedido) }) + otras,
    ) else SinCoincidenciaCine(
        "No hay ${pedido.calidad.nombre}$enIdioma", if (otras.isEmpty()) "Tampoco hay en otra calidad o idioma que se pueda abrir sola." else "Esto es lo más parecido que encontraron tus complementos:", otras,
    )
}

private fun StreamItem.aFuente(i: Int): FuenteCine {
    val texto = listOfNotNull(name, title, description, behaviorHints.filename).joinToString(" ")
    val destacadas = buildList {
        debridCacheStatus?.let { d -> if (d.state == StreamDebridCacheState.CACHED) add("${d.providerName} en caché") }
        if (isUsenet) add("Usenet")
        if (serverTarget != null) add("Tu servidor")
        if (!isTorrentStream && !isUsenet && serverTarget == null && playableDirectUrl != null) add("HTTP")
    }
    val etiquetas = buildList {
        // las de tu JSON de etiquetas (Complementos › Etiquetas de streams)
        badges.forEach { add(it.name) }
        calidadDe(texto)?.let { add(it) }
        if (Regex("""(?i)\b(DV|DoVi|Dolby ?Vision)\b""").containsMatchIn(texto)) add("DV")
        if (Regex("""(?i)\bHDR10\+""").containsMatchIn(texto)) add("HDR10+") else if (Regex("""(?i)\bHDR(10)?\b""").containsMatchIn(texto)) add("HDR10")
        if (Regex("""(?i)\bAtmos\b""").containsMatchIn(texto)) add("Atmos")
        if (Regex("""(?i)\bREMUX\b""").containsMatchIn(texto)) add("REMUX")
        if (Regex("""(?i)\b(HEVC|x265|H\.?265)\b""").containsMatchIn(texto)) add("HEVC")
        if (Regex("""(?i)\bAV1\b""").containsMatchIn(texto)) add("AV1")
        if (isTorrentStream && debridCacheStatus == null) add("P2P")
    }.filter { it.isNotBlank() }.distinctBy { it.lowercase() }
    // el archivo (lo que da el complemento en su título o en las pistas) sin los renglones de tamaño y semillas
    val archivo = behaviorHints.filename?.takeIf { it.isNotBlank() }
        ?: (title ?: description)?.lines()?.firstOrNull { it.isNotBlank() }?.trim()
        ?: streamLabel
    val tamano = (behaviorHints.videoSize ?: debridCacheStatus?.cachedSize)?.takeIf { it > 0 }
        ?.let { String.format(java.util.Locale.ROOT, "%.1f GB", it / 1_073_741_824.0).replace('.', ',') }
        ?: Regex("""(?i)(\d+(?:[.,]\d+)?)\s*(GB|MB)""").find(texto)?.let { "${it.groupValues[1].replace('.', ',')} ${it.groupValues[2].uppercase()}" }
    val semillas = Regex("""👤\s*(\d+)""").find(texto)?.groupValues?.get(1)?.let { "$it semillas" }
    return FuenteCine(
        id = i,
        origen = addonName,
        nombre = streamLabel,
        descripcion = (title?.takeIf { it.isNotBlank() && it != name } ?: description)?.trim(),
        etiquetas = etiquetas,
        conEnlace = playableDirectUrl != null,
        grupo = addonId,
        archivo = archivo,
        tamano = tamano,
        semillas = semillas,
        destacadas = destacadas,
    )
}

/** «4K», «1080p», «720p»… si el texto lo dice. */
private fun calidadDe(t: String): String? = when {
    Regex("""(?i)\b(2160p|4k|uhd)\b""").containsMatchIn(t) -> "4K"
    Regex("""(?i)\b1440p\b""").containsMatchIn(t) -> "1440p"
    Regex("""(?i)\b1080p\b""").containsMatchIn(t) -> "1080p"
    Regex("""(?i)\b720p\b""").containsMatchIn(t) -> "720p"
    Regex("""(?i)\b(480p|sd)\b""").containsMatchIn(t) -> "480p"
    else -> null
}

private fun motivoFuentes(m: com.nuvio.app.features.streams.StreamsEmptyStateReason): String = when (m) {
    com.nuvio.app.features.streams.StreamsEmptyStateReason.NoAddonsInstalled -> "No tienes complementos de streams. Instala uno en Complementos."
    com.nuvio.app.features.streams.StreamsEmptyStateReason.NoCompatibleAddons -> "Ningún complemento tiene streams para esto."
    com.nuvio.app.features.streams.StreamsEmptyStateReason.NoStreamsFound -> "No se encontraron fuentes."
    com.nuvio.app.features.streams.StreamsEmptyStateReason.StreamFetchFailed -> "No se pudieron pedir las fuentes."
}

/** La ventana de AIO (Lossless Scaling escala la que está al frente). */
private fun ventanaAio(): java.awt.Window? =
    java.awt.Frame.getFrames().filter { it.isDisplayable && it.isVisible }.let { v -> v.firstOrNull { it.title == "AIO" } ?: v.firstOrNull() }

private const val VideoDePrueba = "aio-video-de-prueba"
private const val SinExterno = "En Windows solo está el reproductor de Cine."
