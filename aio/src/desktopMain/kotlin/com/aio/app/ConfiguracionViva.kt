package com.aio.app

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import com.aio.configuracion.GrupoAjustes
import com.aio.configuracion.MarcoConfiguracion
import com.aio.configuracion.NavegacionAjustes
import com.aio.configuracion.PaginaAjustes
import com.aio.configuracion.buscarAjustes
import com.aio.entrada.Boton
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.TipoEvento
import com.aio.shell.Seccion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/*
 * Configuración con lo de verdad: el marco (barra de grupos, lista de páginas, página, camino, buscador y pistas) con
 * [NavegacionAjustes], y cada página con sus datos y acciones reales. Aparte de AppAio para no alargar su composición.
 */

/** Los grupos que se ven: Música y Cine solo si están en esta compilación. */
internal fun gruposVisibles(hayMusica: Boolean, hayCine: Boolean): List<GrupoAjustes> =
    GrupoAjustes.entries.filter { (it != GrupoAjustes.Musica || hayMusica) && (it != GrupoAjustes.Cine || hayCine) }

/** Configuración entera: el enfoque por niveles (B regresa un nivel; en la barra de grupos, cierra), el buscador y la página. */
@Composable
internal fun PantallaConfiguracion(
    estado: EstadoAio,
    abrirEnlace: (String) -> Unit,
    motores: MotoresJuegos,
    cine: com.aio.cine.MotorCine?,
    estadoCine: com.aio.cine.EstadoCine,
    musica: com.aio.musica.MotorMusica?,
    rutaLibmpv: () -> String?,
    version: String,
    probarVideo: (java.io.File) -> Unit,
    alEditarMenuRapido: () -> Unit,
) {
    val nav = estado.ajustes
    val grupos = gruposVisibles(musica != null, cine != null)
    val resultados = remember(nav.consulta, grupos) { buscarAjustes(nav.consulta, grupos) }
    val focoRaiz = LocalFocoRaiz.current
    ManejarEntrada { e -> nav.manejar(e, grupos, resultados) { estado.encima = Encima.Nada } }
    // el resaltado del ajuste al que llevó el buscador se apaga solo
    LaunchedEffect(nav.mapa.resaltado) { if (nav.mapa.resaltado != null) { kotlinx.coroutines.delay(2500); nav.mapa.resaltado = null } }
    // si se mueve el enfoque a otro control, deja de resaltarse el de antes
    LaunchedEffect(nav.mapa.enfocado) { if (nav.mapa.enfocado != nav.mapa.resaltado) nav.mapa.resaltado = null }
    CompositionLocalProvider(LocalMapaEnfoque provides nav.mapa) {
        val busqueda: @Composable () -> Unit = {
            com.aio.configuracion.PanelBusqueda(nav, resultados) { runCatching { focoRaiz?.requestFocus() } }
        }
        if (nav.grupo == GrupoAjustes.Cine && cine != null) AjustesCineVivo(estado, motores, cine, estadoCine) { pagina, encima ->
            MarcoConfiguracion(nav, grupos, busqueda = busqueda, encima = encima, pagina = pagina)
        }
        else MarcoConfiguracion(nav, grupos, busqueda = busqueda) {
            PaginaViva(nav.pagina, estado, abrirEnlace, motores, cine, musica, rutaLibmpv, version, probarVideo, alEditarMenuRapido)
        }
    }
}

/** La página [p] con lo de verdad. */
@Composable
private fun PaginaViva(
    p: PaginaAjustes,
    estado: EstadoAio,
    abrirEnlace: (String) -> Unit,
    motores: MotoresJuegos,
    cine: com.aio.cine.MotorCine?,
    musica: com.aio.musica.MotorMusica?,
    rutaLibmpv: () -> String?,
    version: String,
    probarVideo: (java.io.File) -> Unit,
    alEditarMenuRapido: () -> Unit,
) {
    when (p.grupo) {
        GrupoAjustes.PantallaSonido -> PaginaPantallaSonido(p, estado, motores, rutaLibmpv, probarVideo)
        GrupoAjustes.Controles -> PaginaControlesAtajos(p, estado, motores, cine, alEditarMenuRapido)
        GrupoAjustes.Juegos -> PaginaJuegosViva(p, estado, motores)
        GrupoAjustes.Musica -> if (musica != null) com.aio.musica.PaginaAjustesMusica(musica, p.musica)
        GrupoAjustes.Cine -> {}
        GrupoAjustes.Cuentas -> CompositionLocalProvider(com.aio.configuracion.LocalUsosDeClaves provides usosDeClaves(cine)) {
            com.aio.configuracion.PaginaClavesViva(abrirEnlace, estado.ajustes.claveAbierta ?: com.aio.configuracion.ServicioClave.SteamGridDB) {
                cine?.ponerClaves(clavesDeCine())
            }
        }
        GrupoAjustes.SistemaDatos -> when (p) {
            PaginaAjustes.InicioWindows -> PaginaInicioConWindowsViva()
            PaginaAjustes.Carpetas -> PaginaCarpetasViva(estado, motores, musica)
            else -> PaginaRespaldoViva(estado)
        }
        GrupoAjustes.AcercaDe -> com.aio.configuracion.PaginaAcercaDe(version.ifBlank { "sin número" }, EnlaceProyecto, alAbrirLicencia = { abrirEnlace("$EnlaceProyecto/blob/main/LICENSE") }) { abrirEnlace(EnlaceProyecto) }
    }
}

@Composable
private fun PaginaPantallaSonido(p: PaginaAjustes, estado: EstadoAio, motores: MotoresJuegos, rutaLibmpv: () -> String?, probarVideo: (java.io.File) -> Unit) {
    when (p) {
        PaginaAjustes.Aspecto -> PaginaAspectoViva(estado)
        PaginaAjustes.Sonidos -> com.aio.configuracion.PaginaSonidosMovimiento(
            motores.preferencias,
            carpetaSonidos = motores.carpetaSonidos.toString(),
            acciones = com.aio.configuracion.AccionesAjustesJuegos(
                alAbrirSonidos = { runCatching { java.awt.Desktop.getDesktop().open(motores.carpetaSonidos.toFile()) } },
            ),
        )
        PaginaAjustes.Notificaciones -> PaginaNotificacionesViva(estado)
        PaginaAjustes.Efecto -> com.aio.configuracion.PaginaApariencia(estado.apariencia) { estado.apariencia = it; estado.guardar() }
        else -> PaginaVideoInicioViva(estado, rutaLibmpv, probarVideo)
    }
}

@Composable
private fun PaginaControlesAtajos(p: PaginaAjustes, estado: EstadoAio, motores: MotoresJuegos, cine: com.aio.cine.MotorCine?, alEditarMenuRapido: () -> Unit) {
    when (p) {
        PaginaAjustes.Control -> PaginaControlesViva(estado, cine?.admiteImagenEnImagen == true)
        PaginaAjustes.MenuRapido -> com.aio.configuracion.PaginaMenuRapido(
            motores.preferencias,
            accesos = com.aio.menus.leerAccesos(motores.preferencias.menuRapido).size,
            alEditarAccesos = alEditarMenuRapido,
            alRestablecer = { motores.preferencias.menuRapido = "" },
            combinacion = estado.controles.menuRapido,
            alCambiarCombinacion = {
                estado.controles.menuRapido = com.aio.configuracion.siguiente(estado.controles.menuRapido, com.aio.entrada.CombinacionMenuRapido.entries)
                estado.guardar()
            },
        )
        PaginaAjustes.Teclado -> PaginaTecladoViva(estado)
        else -> PaginaPunteroViva(estado)
    }
}

@Composable
private fun PaginaJuegosViva(p: PaginaAjustes, estado: EstadoAio, motores: MotoresJuegos) {
    when (p) {
        PaginaAjustes.Biblioteca -> com.aio.configuracion.PaginaBibliotecaPortadas(
            motores.preferencias,
            animacionInicio = com.aio.juegos.AnimacionesInicio.first { it.n == motores.preferencias.animacionInicio }.nombre,
            acciones = com.aio.configuracion.AccionesAjustesJuegos(alAnimacionInicio = { estado.encima = Encima.AnimacionInicio }),
        )
        PaginaAjustes.Tiendas -> PaginaTiendasViva(motores)
        PaginaAjustes.Fuentes -> PaginaFuentesViva(estado, motores)
        PaginaAjustes.AlJugar -> PaginaMientrasJuegasViva(estado, motores)
        else -> com.aio.configuracion.PaginaHorasCalificaciones(motores.preferencias)
    }
}

@Composable
private fun PaginaTiendasViva(motores: MotoresJuegos) {
    val b = motores.biblioteca
    val tiendas = remember(b.juegos, b.tiendasEncontradas) { infoTiendas(b) }
    com.aio.configuracion.PaginaTiendas(
        motores.preferencias, tiendas, b.estadoBusqueda ?: if (b.buscando) "Buscando…" else null,
        com.aio.configuracion.AccionesMasJuegos(alBuscarAhora = { if (motores.enLinea) b.buscarEnTiendas() }),
    )
}

/** Mientras juegas; «Atajo de Lossless Scaling» espera la combinación nueva (Esc o B cancelan). */
@Composable
private fun PaginaMientrasJuegasViva(estado: EstadoAio, motores: MotoresJuegos) {
    val p = motores.preferencias
    val g = estado.generales
    val (capturando, capturar) = capturaDeAtajo(motores)
    // lo que dice la detección (se vuelve a leer al cambiar la ruta); buscar en carpetas es lento: fuera del hilo de la pantalla
    var deteccion by remember { mutableStateOf("Buscando Lossless Scaling…") }
    LaunchedEffect(p.rutaLossless) {
        deteccion = withContext(Dispatchers.IO) { com.aio.reproduccion.LosslessScaling.resumenDeteccion(p.rutaLossless.ifBlank { null }) }
    }
    com.aio.configuracion.PaginaMientrasJuegas(
        p, textoAtajo(p.atajoLossless), capturando, g.prioridadBajaEnJuego,
        com.aio.configuracion.AccionesMasJuegos(
            alCambiarAtajo = capturar,
            alBuscarLossless = { elegirLossless(p.rutaLossless)?.let { p.rutaLossless = it } },
            alQuitarRutaLossless = { p.rutaLossless = "" },
            alCambiarPrioridad = { g.prioridadBajaEnJuego = it; estado.guardar() },
        ),
        deteccion,
    )
}

/** Configuración › Cine con lo vivo: los ajustes del motor, el atajo, el video de prueba y Lossless Scaling, dentro del [marco]. */
@Composable
private fun AjustesCineVivo(
    estado: EstadoAio,
    motores: MotoresJuegos,
    cine: com.aio.cine.MotorCine,
    estadoCine: com.aio.cine.EstadoCine,
    marco: @Composable (pagina: @Composable () -> Unit, encima: @Composable () -> Unit) -> Unit,
) {
    val nav = estado.ajustes
    val pagina = nav.paginaCine
    val grupos = androidx.compose.runtime.key(pagina) { cine.ajustes(pagina) }
    val alcance = rememberCoroutineScope()
    val (capturando, capturar) = capturaDeAtajo(motores)
    fun aCine() { estado.seccion = Seccion.Cine; estado.encima = Encima.Nada }
    com.aio.configuracion.PantallaAjustesCine(
        pagina, grupos, motores.preferencias, textoAtajo(motores.preferencias.atajoLossless), capturando,
        com.aio.configuracion.AccionesAjustesCine(
            alElegirPagina = { nav.elegirPaginaCine(it); nav.nivel = com.aio.configuracion.NivelAjustes.Paginas },
            alAbrirComplementos = { aCine(); estadoCine.abrir(com.aio.cine.PantallaCine.Complementos) },
            sesentaFps = com.aio.configuracion.AccionesSesentaFps(
                alCambiarAtajo = capturar,
                alProbar = {
                    val clave = cine.videoDePrueba()
                    if (clave == null) estadoCine.aviso = "No se pudo abrir el video de prueba."
                    else { aCine(); estadoCine.abrir(com.aio.cine.PantallaCine.Reproductor(clave)) }
                },
                alAbrirLossless = {
                    alcance.launch {
                        estadoCine.aviso = com.aio.reproduccion.LosslessScaling.asegurarAbierto() ?: "Lossless Scaling está abierto."
                    }
                },
            ),
        ),
    ) { contenido, encima ->
        marco(contenido) {
            encima()
            estadoCine.aviso?.let { com.aio.cine.AvisoCine(it) { estadoCine.aviso = null } }
        }
    }
}

/** Las tiendas en el orden del primer inicio, con lo que sabe la biblioteca (cuántos juegos, si se encontró). */
private val OrdenTiendas = listOf(
    Triple(com.aio.juegos.motor.GameSource.STEAM, com.aio.datos.Tienda.Steam, "Horas desde tu PC, sin iniciar sesión"),
    Triple(com.aio.juegos.motor.GameSource.EPIC, com.aio.datos.Tienda.Epic, "AIO cuenta las horas que juegues desde aquí"),
    Triple(com.aio.juegos.motor.GameSource.XBOX, com.aio.datos.Tienda.Xbox, "Horas no disponibles; AIO cuenta las suyas"),
    Triple(com.aio.juegos.motor.GameSource.GOG, com.aio.datos.Tienda.Gog, "Horas desde GOG Galaxy"),
    Triple(com.aio.juegos.motor.GameSource.EA, com.aio.datos.Tienda.Ea, ""),
    Triple(com.aio.juegos.motor.GameSource.UBISOFT, com.aio.datos.Tienda.Ubisoft, ""),
    Triple(com.aio.juegos.motor.GameSource.AMAZON, com.aio.datos.Tienda.Amazon, ""),
    Triple(com.aio.juegos.motor.GameSource.BATTLENET, com.aio.datos.Tienda.BattleNet, ""),
)

/** Los nombres como en el primer inicio («Xbox (PC)»). */
private val com.aio.juegos.motor.GameSource.nombreTienda: String
    get() = if (this == com.aio.juegos.motor.GameSource.XBOX) "Xbox (PC)" else label

/** Las tiendas con lo que sabe la biblioteca: cuántos juegos hay de cada una y si se encontró. */
internal fun infoTiendas(b: com.aio.juegos.MotorJuegos): List<com.aio.configuracion.InfoTienda> {
    val cuantos = b.juegos.groupingBy { it.source }.eachCount()
    return OrdenTiendas.map { (origen, tienda, explicacion) ->
        val n = cuantos[origen] ?: 0
        val instalada = b.tiendasEncontradas[origen.name] ?: (n > 0)
        com.aio.configuracion.InfoTienda(
            origen.name, tienda, origen.nombreTienda,
            if (instalada || n > 0) explicacion else "Se agregará cuando lo instales", n, instalada,
        )
    }
}

/** Espera la combinación de Lossless Scaling: devuelve si está esperando y cómo empezar. */
@Composable
internal fun capturaDeAtajo(motores: MotoresJuegos): Pair<Boolean, () -> Unit> {
    val p = motores.preferencias
    var capturando by remember { mutableStateOf(false) }
    val foco = remember { androidx.compose.ui.focus.FocusRequester() }
    val focoRaiz = LocalFocoRaiz.current
    fun terminar() {
        capturando = false
        runCatching { focoRaiz?.requestFocus() }
    }
    if (capturando) {
        com.aio.entrada.ManejarEntrada { e ->
            if (e.tipo == TipoEvento.Pulsar && e.boton == Boton.B) { terminar(); true } else false
        }
        Box(
            Modifier.size(0.dp).focusRequester(foco).focusable().onPreviewKeyEvent { ev ->
                if (ev.type == androidx.compose.ui.input.key.KeyEventType.KeyDown) {
                    val codigo = ev.key.nativeKeyCode // el VK de Java
                    when (codigo) {
                        java.awt.event.KeyEvent.VK_ESCAPE -> terminar()
                        java.awt.event.KeyEvent.VK_BACK_SPACE -> { p.atajoLossless = "ctrl+alt+s"; terminar() }
                        else -> com.aio.configuracion.combinacionDe(ev.isCtrlPressed, ev.isAltPressed, ev.isShiftPressed, ev.isMetaPressed, codigo)
                            ?.let { p.atajoLossless = it; terminar() }
                    }
                }
                true // mientras espera, ninguna tecla mueve AIO
            },
        )
        LaunchedEffect(Unit) { runCatching { foco.requestFocus() } }
    }
    return capturando to { capturando = true }
}

/** Lo que de verdad hace cada clave en esta compilación. */
private fun usosDeClaves(cine: com.aio.cine.MotorCine?): Map<com.aio.configuracion.ServicioClave, String> = buildMap {
    put(com.aio.configuracion.ServicioClave.AllDebrid, "Fuentes en caché para descargas de juegos")
    if (cine?.traeClaveTmdb != true) put(com.aio.configuracion.ServicioClave.Tmdb, "Fichas completas y búsqueda de personas en Cine (AIO no trae una)")
}

/** Las claves de Cuentas y claves que usa Cine. */
internal fun clavesDeCine(): com.aio.cine.ClavesCine {
    val c = runCatching { com.aio.configuracion.AlmacenClaves.cargar() }.getOrDefault(emptyMap())
    fun v(s: com.aio.configuracion.ServicioClave) = c[s]?.valor.orEmpty()
    return com.aio.cine.ClavesCine(
        tmdb = v(com.aio.configuracion.ServicioClave.Tmdb),
        mdblist = v(com.aio.configuracion.ServicioClave.MdbList),
        torbox = v(com.aio.configuracion.ServicioClave.TorBox),
        realDebrid = v(com.aio.configuracion.ServicioClave.RealDebrid),
    )
}


/** «850 MB», «1.4 GB». */
private fun megasOGigas(bytes: Long): String {
    val mb = bytes / 1_048_576.0
    return if (mb >= 1024) "%.1f GB".format(java.util.Locale.US, mb / 1024) else "${Math.round(mb)} MB"
}


/** El explorador para elegir LosslessScaling.exe (se puede elegir cualquier .exe; también se acepta la carpeta puesta a mano). */
private fun elegirLossless(actual: String): String? = runCatching {
    if (java.awt.GraphicsEnvironment.isHeadless()) return null
    val d = java.awt.FileDialog(null as java.awt.Frame?, "Elige LosslessScaling.exe", java.awt.FileDialog.LOAD)
    runCatching { java.io.File(actual).let { f -> (if (f.isDirectory) f else f.parentFile)?.takeIf { it.isDirectory }?.let { d.directory = it.absolutePath } } }
    d.setFilenameFilter { _, n -> n.endsWith(".exe", ignoreCase = true) }
    d.file = "LosslessScaling.exe"
    d.isVisible = true
    val f = d.file ?: return null
    java.io.File(d.directory, f).absolutePath
}.getOrNull()
/**
 * Carpetas y espacio con lo de verdad: cambiar la carpeta principal (como en el asistente: crea Juegos, Música y
 * Respaldos y muda la música), abrir cada carpeta, el límite de la caché y liberar espacio.
 */
@Composable
private fun PaginaCarpetasViva(estado: EstadoAio, motores: MotoresJuegos, musica: com.aio.musica.MotorMusica?) {
    var version by remember { mutableStateOf(0) }
    var avisoPrincipal by remember { mutableStateOf<String?>(null) }
    var liberando by remember { mutableStateOf(false) }
    val alcance = rememberCoroutineScope()
    val raiz = motores.biblioteca.carpetas.root
    val rutas = listOf(
        Triple("Datos de AIO", "Ajustes y lo que AIO guarda", com.aio.datos.Rutas.datos.toPath()),
        Triple("Juegos", "Tu biblioteca, portadas elegidas, sonidos y fuentes", raiz),
        Triple("Descargas de juegos", "Donde se guardan los juegos que bajas", java.nio.file.Paths.get(motores.descargas.carpetaJuegos)),
    )
    val tamanos by produceState(List(rutas.size) { "…" }, version) {
        value = withContext(Dispatchers.IO) {
            rutas.map { (_, _, r) -> (if (java.nio.file.Files.isDirectory(r)) tamanoCarpeta(r) else 0L)?.let { megasOGigas(it) } ?: "—" }
        }
    }
    val limite = motores.ajustes.coverCacheMb
    val cache by produceState("…", version) {
        value = withContext(Dispatchers.IO) { "${megasOGigas(motores.tamanoImagenes())} de ${megasOGigas(limite * 1_048_576L)}" }
    }
    com.aio.configuracion.PaginaCarpetas(
        rutas.mapIndexed { i, (t, e, r) -> com.aio.configuracion.CarpetaAio(t, e, r.toString(), tamanos[i]) },
        cache, limite, liberando,
        alAbrir = { i -> runCatching { java.nio.file.Files.createDirectories(rutas[i].third); java.awt.Desktop.getDesktop().open(rutas[i].third.toFile()) } },
        alCambiarLimite = {
            val l = com.aio.configuracion.LimitesCache
            motores.ajustes.coverCacheMb = l[(l.indexOf(limite).coerceAtLeast(0) + 1) % l.size]
            version++
            alcance.launch(Dispatchers.IO) {
                motores.recortarImagenes(motores.ajustes.coverCacheMb * 1_048_576L)
                withContext(Dispatchers.Main) { version++ }
            }
        },
        alLiberar = {
            if (!liberando) {
                liberando = true
                alcance.launch(Dispatchers.IO) {
                    motores.recortarImagenes(0L)
                    withContext(Dispatchers.Main) { liberando = false; version++ }
                }
            }
        },
        principal = estado.generales.carpetaPrincipal,
        avisoPrincipal = avisoPrincipal,
        alCambiarPrincipal = {
            elegirCarpeta("Elegir la carpeta principal", estado.generales.carpetaPrincipal)?.let { nueva ->
                val musicaNueva = aplicarCarpetaPrincipal(nueva, motores, estado)
                avisoPrincipal = "Listo: $nueva. La música se está mudando a su carpeta Música."
                version++
                if (musica != null) alcance.launch {
                    musica.moverCarpeta(musicaNueva.toString())?.let { avisoPrincipal = "Listo: $nueva. La música no se pudo mudar: $it" }
                        ?: run { avisoPrincipal = "Listo: $nueva" }
                }
            }
        },
    )
}

