package com.aio.app

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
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
import com.aio.cine.PaginaCine
import com.aio.configuracion.ContenidoPagina
import com.aio.configuracion.GrupoAjustes
import com.aio.configuracion.NavegacionAjustes
import com.aio.configuracion.PaginaAjustes
import com.aio.configuracion.seccionDeAjustes
import com.aio.entrada.Boton
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.TipoEvento
import com.aio.shell.Seccion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/*
 * Configuración con lo de verdad: la lista de [NavegacionAjustes] y, aquí, quién le pone las filas. Cada apartado se arma en
 * su propio pedacito de composición ([Publicar]): cuando algo cambia, solo se vuelve a armar el suyo. Los que no hacen falta
 * para lo primero que se ve llegan en los cuadros siguientes, y lo que cuesta calcular espera a que se llegue ahí.
 */

/** Las secciones que se ven: Música y Cine solo si están en esta compilación. */
internal fun gruposVisibles(hayMusica: Boolean, hayCine: Boolean): List<GrupoAjustes> =
    GrupoAjustes.entries.filter { (it != GrupoAjustes.Musica || hayMusica) && (it != GrupoAjustes.Cine || hayCine) }

/** Configuración entera. */
@Composable
internal fun PantallaConfiguracion(
    estado: EstadoAio,
    abrirEnlace: (String) -> Unit,
    motores: MotoresJuegos,
    cine: com.aio.cine.MotorCine?,
    estadoCine: com.aio.cine.EstadoCine,
    musica: com.aio.musica.MotorMusica?,
    rutaLibmpv: () -> String?,
    probarVideo: (java.io.File) -> Unit,
) {
    val nav = estado.ajustes
    val grupos = gruposVisibles(musica != null, cine != null)
    androidx.compose.runtime.remember(nav, grupos) { nav.grupos = grupos; nav.olvidarVistos(); true }
    nav.alIrFuera = { estado.seccion = Seccion.Cine; estado.encima = Encima.Nada; estadoCine.abrir(com.aio.cine.PantallaCine.Complementos) }
    val focoRaiz = LocalFocoRaiz.current
    ManejarEntrada { e -> nav.manejar(e) { estado.encima = Encima.Nada } }
    // el resaltado del ajuste al que se llegó por nombre se apaga solo
    LaunchedEffect(nav.resaltado) { if (nav.resaltado != null) { kotlinx.coroutines.delay(2500); nav.resaltado = null } }
    // los paneles no se quedan abiertos para la próxima vez
    androidx.compose.runtime.DisposableEffect(nav) { onDispose { nav.paneles.clear(); nav.cancelarLlevado() } }
    Box {
        Apartados(nav, estado, abrirEnlace, motores, cine, estadoCine, musica, rutaLibmpv, probarVideo)
        com.aio.configuracion.PantallaAjustes(nav) { runCatching { focoRaiz?.requestFocus() } }
        if (cine != null) estadoCine.aviso?.let { com.aio.cine.AvisoCine(it) { estadoCine.aviso = null } }
    }
}

/** Arma un apartado y se lo pasa a la lista. */
@Composable
private fun Publicar(nav: NavegacionAjustes, pagina: Any, contenido: @Composable () -> ContenidoPagina) {
    val c = contenido()
    SideEffect { nav.publicar(pagina, c) }
}

@Composable
private fun Apartados(
    nav: NavegacionAjustes, estado: EstadoAio, abrirEnlace: (String) -> Unit, motores: MotoresJuegos, cine: com.aio.cine.MotorCine?,
    estadoCine: com.aio.cine.EstadoCine, musica: com.aio.musica.MotorMusica?, rutaLibmpv: () -> String?, probarVideo: (java.io.File) -> Unit,
) {
    // primero la sección que se pidió; las demás, dos apartados por cuadro
    val primera = remember { nav.grupo }
    var cuantos by remember { mutableIntStateOf(0) }
    val orden = remember(cine, musica) { (PaginaAjustes.entries.filter { it.grupo != GrupoAjustes.Musica } + (if (cine != null) PaginaCine.entries else emptyList<Any>())).sortedBy { it.seccionDeAjustes != primera } }
    val juntos = remember(orden) { if (primera == GrupoAjustes.Cine) 0 else orden.count { it.seccionDeAjustes == primera } }
    LaunchedEffect(orden) { while (juntos + cuantos < orden.size) { withFrameNanos { }; cuantos += 2 } }
    val pedido = remember { nav.claveEnfocada.pagina }
    orden.forEachIndexed { i, p ->
        if (i < juntos + cuantos || p == pedido) key(p) {
            Publicar(nav, p) {
                when (p) {
                    is PaginaCine -> if (p == PaginaCine.SesentaFps) sesentaFpsVivo(estado, motores, cine!!, estadoCine) else ContenidoPagina(cine!!.ajustes(p))
                    else -> apartadoVivo(p as PaginaAjustes, estado, abrirEnlace, motores, cine, musica, rutaLibmpv, probarVideo)
                }
            }
        }
    }
    if (musica != null) PublicarMusica(nav, musica)
}

/** Música da todos sus apartados juntos (salen de la misma lectura del motor). */
@Composable
private fun PublicarMusica(nav: NavegacionAjustes, musica: com.aio.musica.MotorMusica) {
    val todos = com.aio.musica.apartadosMusica(musica)
    SideEffect { todos.forEach { (p, c) -> nav.publicar(p, c) } }
}

/** El apartado [p] con lo de verdad. */
@Composable
private fun apartadoVivo(
    p: PaginaAjustes, estado: EstadoAio, abrirEnlace: (String) -> Unit, motores: MotoresJuegos, cine: com.aio.cine.MotorCine?,
    musica: com.aio.musica.MotorMusica?, rutaLibmpv: () -> String?, probarVideo: (java.io.File) -> Unit,
): ContenidoPagina {
    val preferencias = motores.preferencias
    return when (p) {
        PaginaAjustes.Aspecto -> aspectoVivo(estado)
        PaginaAjustes.Sonidos -> com.aio.configuracion.apartadoSonidos(preferencias, motores.carpetaSonidos.toString()) {
            runCatching { java.awt.Desktop.getDesktop().open(motores.carpetaSonidos.toFile()) }
        }
        PaginaAjustes.VideoInicio -> videoInicioVivo(estado, estado.ajustes.visto(p), rutaLibmpv, probarVideo)
        PaginaAjustes.Control -> controlVivo(estado, cine?.admiteImagenEnImagen == true)
        PaginaAjustes.Teclado -> tecladoVivo(estado)
        PaginaAjustes.Biblioteca -> com.aio.configuracion.apartadoBiblioteca(
            preferencias, com.aio.juegos.AnimacionesInicio.first { it.n == preferencias.animacionInicio }.nombre,
        ) { estado.encima = Encima.AnimacionInicio }
        PaginaAjustes.Tiendas -> tiendasVivas(motores)
        PaginaAjustes.Fuentes -> fuentesVivas(estado, motores)
        PaginaAjustes.AlJugar -> alJugarVivo(estado, motores)
        PaginaAjustes.Claves -> com.aio.configuracion.clavesVivas(usosDeClaves(cine), abrirEnlace) { cine?.ponerClaves(clavesDeCine()) }
        PaginaAjustes.Actualizaciones -> actualizacionesVivas(estado)
        PaginaAjustes.InicioWindows -> inicioConWindowsVivo()
        PaginaAjustes.Carpetas -> carpetasVivas(estado, motores, musica)
        PaginaAjustes.Respaldo -> respaldoVivo(estado)
        PaginaAjustes.MusicaReproduccion, PaginaAjustes.MusicaDescargas, PaginaAjustes.MusicaLetras, PaginaAjustes.MusicaPc,
        -> ContenidoPagina(emptyList()) // los pone PublicarMusica
    }
}

@Composable
private fun tiendasVivas(motores: MotoresJuegos): ContenidoPagina {
    val b = motores.biblioteca
    val tiendas = remember(b.juegos, b.tiendasEncontradas) { infoTiendas(b) }
    return com.aio.configuracion.apartadoTiendas(motores.preferencias, tiendas, b.estadoBusqueda ?: if (b.buscando) "Buscando…" else null) { if (motores.enLinea) b.buscarEnTiendas() }
}

/** Mientras juegas; «Atajo de Lossless Scaling» espera la combinación nueva (Esc o B cancelan). */
@Composable
private fun alJugarVivo(estado: EstadoAio, motores: MotoresJuegos): ContenidoPagina {
    val p = motores.preferencias
    val g = estado.generales
    val (capturando, capturar) = capturaDeAtajo(motores)
    val visto = estado.ajustes.visto(PaginaAjustes.AlJugar)
    // lo que dice la detección (se vuelve a leer al cambiar la ruta); buscar en carpetas es lento: fuera del hilo de la pantalla
    var deteccion by remember { mutableStateOf("Buscando Lossless Scaling…") }
    LaunchedEffect(p.rutaLossless, visto) {
        if (visto) deteccion = withContext(Dispatchers.IO) { com.aio.reproduccion.LosslessScaling.resumenDeteccion(p.rutaLossless.ifBlank { null }) }
    }
    return com.aio.configuracion.apartadoAlJugar(
        p, textoAtajo(p.atajoLossless), capturando, g.prioridadBajaEnJuego,
        com.aio.configuracion.AccionesAlJugar(
            alCambiarAtajo = capturar,
            alBuscarLossless = { elegirLossless(p.rutaLossless)?.let { p.rutaLossless = it } },
            alQuitarRutaLossless = { p.rutaLossless = "" },
            alCambiarPrioridad = { g.prioridadBajaEnJuego = it; estado.guardar() },
        ),
        deteccion,
    )
}

/** Cine › 60 FPS: cuándo se enciende, el video de prueba y Lossless Scaling. */
@Composable
private fun sesentaFpsVivo(estado: EstadoAio, motores: MotoresJuegos, cine: com.aio.cine.MotorCine, estadoCine: com.aio.cine.EstadoCine): ContenidoPagina {
    val alcance = rememberCoroutineScope()
    return com.aio.configuracion.apartadoSesentaFps(
        motores.preferencias,
        com.aio.configuracion.AccionesSesentaFps(
            alProbar = {
                val clave = cine.videoDePrueba()
                if (clave == null) estadoCine.aviso = "No se pudo abrir el video de prueba."
                else { estado.seccion = Seccion.Cine; estado.encima = Encima.Nada; estadoCine.abrir(com.aio.cine.PantallaCine.Reproductor(clave)) }
            },
            alAbrirLossless = {
                alcance.launch { estadoCine.aviso = com.aio.reproduccion.LosslessScaling.asegurarAbierto() ?: "Lossless Scaling está abierto." }
            },
        ),
    )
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

/** Las claves de Cuentas que usa Cine. */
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
 * Almacenamiento con lo de verdad: cambiar la carpeta principal (como en el asistente: crea Juegos, Música y
 * Respaldos y muda la música), abrir cada carpeta, el límite de la caché y liberar espacio.
 */
@Composable
private fun carpetasVivas(estado: EstadoAio, motores: MotoresJuegos, musica: com.aio.musica.MotorMusica?): ContenidoPagina {
    val visto = estado.ajustes.visto(PaginaAjustes.Carpetas)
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
    // medir carpetas de juegos cuesta: no antes de llegar a este apartado
    val tamanos by produceState(List(rutas.size) { "…" }, version, visto) {
        if (!visto) return@produceState
        value = withContext(Dispatchers.IO) {
            rutas.map { (_, _, r) -> (if (java.nio.file.Files.isDirectory(r)) tamanoCarpeta(r) else 0L)?.let { megasOGigas(it) } ?: "—" }
        }
    }
    val limite = motores.ajustes.coverCacheMb
    val cache by produceState("…", version, visto) {
        if (!visto) return@produceState
        value = withContext(Dispatchers.IO) { megasOGigas(motores.tamanoImagenes()) }
    }
    return com.aio.configuracion.apartadoCarpetas(
        rutas.mapIndexed { i, (t, e, r) -> com.aio.configuracion.CarpetaAio(t, e, r.toString(), tamanos[i]) },
        cache, limite, liberando,
        alAbrir = { i -> runCatching { java.nio.file.Files.createDirectories(rutas[i].third); java.awt.Desktop.getDesktop().open(rutas[i].third.toFile()) } },
        alCambiarLimite = { mb ->
            motores.ajustes.coverCacheMb = mb
            version++
            alcance.launch(Dispatchers.IO) {
                motores.recortarImagenes(motores.ajustes.coverCacheMb * 1_048_576L)
                withContext(Dispatchers.Main) { version++ }
            }
        },
        alBorrar = {
            if (!liberando) {
                liberando = true
                alcance.launch(Dispatchers.IO) {
                    motores.recortarImagenes(0L)
                    com.aio.ui.olvidarImagenes()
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

/** Sistema › Actualizaciones. */
@Composable
private fun actualizacionesVivas(estado: EstadoAio): ContenidoPagina {
    val a = com.aio.actualizar.LocalActualizador.current
    val cerrar = LocalCerrarAio.current
    val version = (a?.version ?: com.aio.actualizar.VersionAio.esta).texto
    if (a == null) return com.aio.configuracion.apartadoActualizaciones(com.aio.actualizar.EstadoActualizacion.NoDisponible("No está disponible en esta compilación."), version, emptyList(), false)
    return com.aio.configuracion.apartadoActualizaciones(
        a.estado, version, a.nueva?.notas.orEmpty(), estado.generales.actualizarSola,
        alBuscar = { a.buscar() }, alDescargar = a::descargar, alCancelar = a::cancelar, alReiniciar = { a.reiniciar(cerrar) },
        alCambiarSola = { estado.generales.actualizarSola = it; estado.guardar() },
    )
}

/** Cierra AIO (para actualizarla). Si algo la detiene, termina a los 6 s: lo que la actualiza está esperando. */
internal val LocalCerrarAio = androidx.compose.runtime.staticCompositionLocalOf<() -> Unit> { {} }

internal fun cerrarParaActualizar(cerrar: (() -> Unit)?): () -> Unit = {
    kotlin.concurrent.thread(isDaemon = true, name = "cerrar-aio") { Thread.sleep(6_000); Runtime.getRuntime().halt(0) }
    cerrar?.invoke()
}

/** El actualizador de la app: busca al abrir si está encendido y avisa en las notificaciones. */
@Composable
internal fun rememberActualizador(estado: EstadoAio, avisos: com.aio.avisos.ServicioAvisos, motores: MotoresJuegos): com.aio.actualizar.Actualizador {
    val alcance = rememberCoroutineScope()
    val a = remember {
        estado.actualizadorDePrueba ?: com.aio.actualizar.Actualizador(
            alcance, if (estado.persistir) com.aio.datos.Rutas.archivo("actualizacion") else java.io.File("no-existe"), { estado.generales.actualizarSola },
            instalacion = if (estado.persistir) com.aio.actualizar.Instalacion.deEstaPc() else com.aio.actualizar.Instalacion.NoSePuede,
            avisar = { t, d -> alcance.launch { avisos.mandar(t, d, com.aio.avisos.IconoAviso.Descarga, abrir = com.aio.avisos.DestinoAviso.Actualizaciones) } },
            ocupado = { motores.biblioteca.abiertos.isNotEmpty() },
        )
    }
    LaunchedEffect(a) { if (estado.persistir) a.iniciar() }
    return a
}
