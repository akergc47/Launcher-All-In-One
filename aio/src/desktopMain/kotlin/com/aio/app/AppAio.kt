package com.aio.app

import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.LocalDespachador
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.ManejarMapa
import com.aio.entrada.TipoEvento
import com.aio.entrada.deslizarDesdeLaOrilla
import com.aio.entrada.esconderPunteroQuieto
import com.aio.entrada.rememberMapaEnfoque
import com.aio.juegos.EstadoJuegos
import com.aio.ui.CajaCss
import com.aio.salvapantallas.sinDibujarSiSeTapa
import com.aio.salvapantallas.vigilarInactividad
import com.aio.shell.Seccion
import com.aio.ui.AioColores
import com.aio.menus.EstadoSistema
import com.aio.video.VideoInicioVivo
import com.aio.ui.AioTema
import com.aio.ui.ConEstiloBase
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.texto

/** Tamaño de las ilustraciones (1440 × 810 dp): AIO se escala para que ese tamaño quepa entero en la ventana (o más, con [factorDeInterfaz]). */
private const val AnchoDiseno = 1440f
private const val AltoDiseno = 810f

/**
 * La escala de AIO para una ventana de [anchoPx] × [altoPx] píxeles: la mayor con la que el área de diseño
 * (1440 × 810 dp) sigue cabiendo entera. En pantallas 16:9 y 16:10 (la Legion Go es 2560 × 1600) manda el ancho y en
 * las más anchas (21:9) manda el alto, así nunca se recorta nada; el resto del alto o del ancho es espacio extra
 * para el contenido. No depende del escalado de Windows (100 a 200 %): se parte de los píxeles reales de la ventana.
 * [factor]: «Tamaño de la interfaz»; con menos de 1 todo se ve más chico y cabe más.
 */
internal fun escalaDeDiseno(anchoPx: Float, altoPx: Float, factor: Float = 1f): Float =
    (minOf(anchoPx / AnchoDiseno, altoPx / AltoDiseno) * factor).coerceAtLeast(0.5f)

/**
 * Por cuánto se multiplica la escala con [tamano]. En Automático lo dice [escalado], el de Windows en esa pantalla: con 150 % o más
 * (la Legion Go, casi todas las laptops) no cambia nada; en un monitor al 125 % se ve un poco más chico, y al 100 %, más.
 */
internal fun factorDeInterfaz(tamano: TamanoInterfaz, escalado: Float): Float = tamano.factor ?: when {
    escalado >= 1.5f -> 1f
    escalado > 1.1f -> 0.92f
    else -> 0.82f
}

/**
 * AIO: las secciones (Inicio, Juegos, Música, Cine) y Configuración, con control (XInput), teclado y mouse. [cine] es el motor de Cine (Nuvio por dentro; null: Cine no está disponible).
 * [musica] es el de Música (YouTube Music, «En mi PC» y libmpv; null: Música no está disponible).
 * [abrirEnlace] abre una página (en el navegador del sistema).
 */
@Composable
fun AppAio(
    cine: com.aio.cine.MotorCine?,
    abrirEnlace: (String) -> Unit,
    estado: EstadoAio = remember { EstadoAio().apply { cargar() } },
    juegos: EstadoJuegos = remember { EstadoJuegos() },
    estadoCine: com.aio.cine.EstadoCine = remember { com.aio.cine.EstadoCine() },
    /** Los estrenos de lo que sigues (la pestaña Calendario de Cine y el aviso del Inicio). */
    calendario: com.aio.cine.calendario.CalendarioCine? = remember(cine) { cine?.let { calendarioDe(it, estado.persistir) } },
    musica: com.aio.musica.MotorMusica? = null,
    estadoMusica: com.aio.musica.EstadoMusica = remember { com.aio.musica.EstadoMusica() },
    /** Dónde está libmpv (el que trae Cine): lo usa el video de inicio. */
    rutaLibmpv: () -> String? = { null },
    /** Cierra AIO (menú lateral › Energía › Cerrar AIO); null: no se ofrece. */
    alCerrarAio: (() -> Unit)? = null,
    /** Por donde llegan los botones (las pruebas mandan los del control por aquí). */
    despachador: Despachador = remember { Despachador() },
    /** Los avisos de AIO (las pruebas dan el suyo para leer lo que salió). */
    avisos: com.aio.avisos.ServicioAvisos = remember { com.aio.avisos.ServicioAvisos() },
) {
    val alcance = rememberCoroutineScope()
    remember(musica != null, cine != null) { estado.hayMusica = musica != null; estado.hayCine = cine != null }
    // Energía del menú lateral (en las pruebas, nada)
    val sistemaMenu: com.aio.menus.SistemaMenu = remember { if (estado.persistir) com.aio.menus.SistemaWindows else com.aio.menus.SinSistema }
    val foco = remember { FocusRequester() }
    // los controles (XInput, DualSense, Joy-Con), el puntero con la palanca, los botones cambiados y el teclado en pantalla
    val conjunto = rememberControlesYTeclado(estado, despachador, alcance, foco)
    val control = conjunto.control
    val teclado = conjunto.teclado
    LaunchedEffect(Unit) { runCatching { foco.requestFocus() } }
    // la biblioteca de juegos y sus descargas (en las pruebas, en una carpeta temporal y sin buscar en las tiendas)
    val motores = remember { estado.motoresDePrueba ?: MotoresJuegos.crear(estado.persistir) }
    // Conexiones rápidas: no toca el equipo hasta que se abre su panel
    val conexiones = remember { com.aio.conexiones.EstadoConexiones(estado.conexionesDePrueba ?: com.aio.conexiones.ProveedorConexiones.crear(estado.persistir) { com.aio.datos.Rutas.archivo("conexiones") }, alcance, estado.losslessDePrueba ?: if (estado.persistir) com.aio.conexiones.LosslessDeEstaPc { motores.preferencias.atajoLossless } else com.aio.conexiones.LosslessSimulado()) }
    DisposableEffect(conexiones) { onDispose { conexiones.proveedor.cerrar() } }
    DisposableEffect(motores) { motores.iniciar(); onDispose { motores.detener() } }
    // el clic al navegar, con el volumen de Configuración; si la carpeta de sonidos tiene mover, elegir o atras (.wav u .ogg),
    // suenan esos
    DisposableEffect(motores) {
        if (estado.persistir) com.aio.ui.SonidosNavegacion.ajustes = {
            com.aio.ui.SonidosNavegacion.Ajustes(volumen = motores.preferencias.sonidosVolumen, misArchivos = motores.carpetaSonidos.toFile())
        }
        if (estado.persistir) com.aio.ui.SonidosNavegacion.precargar()
        onDispose { com.aio.ui.SonidosNavegacion.ajustes = null }
    }
    // Reglas de reproducción (PLAN-AIO.md): Cine, Juegos y Música
    val reglas = remember { com.aio.reproduccion.ReglasReproduccion() }
    DisposableEffect(reglas, estadoCine, cine) {
        reglas.cine = object : com.aio.reproduccion.ControlCine {
            override val reproduciendo get() = estadoCine.reproduciendo
            override fun cerrarReproduccion() = estadoCine.cerrarReproduccion()
            override val enImagenEnImagen get() = cine?.enImagenEnImagen == true
            override fun pausar() = cine?.pausarReproduccion() == true
            override fun reanudar() { cine?.reanudarReproduccion() }
        }
        onDispose { reglas.cine = null }
    }
    // Música: lo que AIO le da (avisos, copiar, reglas) y lo que las reglas le piden (pausar al ver Cine)
    DisposableEffect(reglas, musica) {
        val m = musica
        if (m != null) {
            reglas.musica = object : com.aio.reproduccion.ControlMusica {
                override val sonando get() = m.ahora.sonando
                override fun pausarGuardando() = m.pausar()
                override fun reanudar() = m.reanudar()
            }
            m.conectar(
                com.aio.musica.ServiciosMusica(
                    aviso = { estadoMusica.aviso = it },
                    copiar = { t -> runCatching { java.awt.Toolkit.getDefaultToolkit().systemClipboard.setContents(java.awt.datatransfer.StringSelection(t), null) } },
                    alEmpezarMusica = { reglas.alEmpezarMusica() },
                    alPausarMusica = { reglas.alPausarMusica() },
                ),
            )
        }
        onDispose {
            reglas.musica = null
            m?.conectar(com.aio.musica.ServiciosMusica())
            // al cerrar AIO: el audio se detiene y se guarda el lugar
            if (estado.persistir) m?.cerrar()
        }
    }
    // lo que recuerda el reproductor de Cine y Nuvio no tiene (cine-reproductor.json)
    val preferenciasReproductor = remember { com.aio.cine.reproductor.PreferenciasReproductor(if (estado.persistir) com.aio.datos.Rutas.archivo("cine-reproductor.json") else null) }
    // el tráiler del Inicio de Cine se calla si suena tu música o si AIO no está al frente; con una película corriendo en la
    // ventanita ni se reproduce. Si pides su sonido en la tarjeta, tu música se pausa mientras tanto
    val sonidoTrailer = remember(musica, preferenciasReproductor, reglas) {
        fun nivel(aunque: Boolean): Int {
            val d = preferenciasReproductor.datos
            val suenaMusica = musica?.ahora?.sonando == true
            return when {
                !despachador.paraAio() -> 0
                // la pusiste a la mitad del tráiler: manda ella
                aunque -> if (suenaMusica && reglas.enTrailer && "Música" !in reglas.pausadoPorTrailer) 0 else d.volumenTrailers
                !d.sonidoTrailers || suenaMusica -> 0
                else -> d.volumenTrailers
            }
        }
        com.aio.cine.SonidoTrailerCine({ nivel(false) }, { nivel(true) })
    }
    LaunchedEffect(preferenciasReproductor.datos.sonidoTrailers) { sonidoTrailer.olvidar() }
    // el tráiler a pantalla completa, de Cine o de un juego: siempre con sonido
    val trailerGrande = remember(reglas, preferenciasReproductor) {
        com.aio.cine.TrailerGrande(
            nivel = { if (despachador.paraAio()) preferenciasReproductor.datos.volumenTrailers else 0 },
            alEmpezar = reglas::alEmpezarTrailer, alTerminar = reglas::alTerminarTrailer, pausoAlgo = { reglas.pausadoPorTrailer.isNotEmpty() },
            alVolumen = { paso -> preferenciasReproductor.cambiar { it.copy(volumenTrailers = (it.volumenTrailers + 5 * paso).coerceIn(5, 100)) } },
        )
    }
    // los tráileres de los juegos: con su sonido, y lo que suena se pausa mientras tanto (el ajuste es el mismo de Cine)
    val trailersJuegos = remember(motores, cine, musica) {
        val buscador = BuscadorTrailerJuego(motores, alcance, { nombre, anio -> cine?.trailerDeJuego(nombre, anio) })
        com.aio.juegos.TrailersDeJuegos(
            alcance, buscador::buscar,
            crear = { cine?.videoDeJuego() ?: com.aio.cine.VideoTarjetaMpv(rutaLibmpv, mapOf("keep-open" to "yes")) },
            volumen = {
                val d = preferenciasReproductor.datos
                // si pusiste música a la mitad del tráiler, manda ella
                if (!d.sonidoTrailers || !despachador.paraAio() || (reglas.enTrailer && musica?.ahora?.sonando == true && "Música" !in reglas.pausadoPorTrailer)) 0 else d.volumenTrailers
            },
            alEmpezar = reglas::alEmpezarTrailer, alTerminar = reglas::alTerminarTrailer, grande = trailerGrande,
        )
    }
    // Cine: lo que AIO le da (atajo de Lossless Scaling, avisos)
    DisposableEffect(cine, estadoCine) {
        cine?.conectar(
            com.aio.cine.ServiciosCine(
                atajoLossless = { motores.preferencias.atajoLossless },
                losslessAlEmpezar = { motores.preferencias.losslessCineAlEmpezar },
                vistaPrevia = { estado.generales.cineVistaPrevia },
                ponerVistaPrevia = { estado.generales.cineVistaPrevia = it; estado.guardar() },
                avisoEstreno = { estado.generales.cineAvisoEstreno },
                ponerAvisoEstreno = { estado.generales.cineAvisoEstreno = it; estado.guardar() },
                preferenciasReproductor = preferenciasReproductor,
                aviso = { estadoCine.aviso = it },
                abrirEnlace = abrirEnlace,
                alEmpezarReproduccion = { reglas.alEmpezarCine() },
                alTerminarReproduccion = { reglas.alTerminarCine() },
                alOcultarDescarga = { estado.descargas.alternar() },
            ),
        )
        if (estado.persistir) cine?.ponerClaves(clavesDeCine())
        estadoCine.alSoltar = { cine?.soltar(it) }
        onDispose { estadoCine.alSoltar = {} }
    }
    // cuánto tardó en abrir (Configuración › Ayuda › Diagnóstico): se anota cuando ya no estorba
    LaunchedEffect(Unit) {
        androidx.compose.runtime.withFrameNanos { }
        androidx.compose.runtime.withFrameNanos { }
        com.aio.sistema.RegistroDeArranque.marca(com.aio.sistema.RegistroDeArranque.Lista)
        if (!estado.persistir) return@LaunchedEffect
        kotlinx.coroutines.delay(6_000)
        withContext(Dispatchers.IO) { com.aio.sistema.RegistroDeArranque.guardar(com.aio.datos.Rutas.archivo("arranques.json")) }
    }
    // «Mientras juegas» (ModoJuego): al abrirse un juego AIO se detiene y se va a la bandeja; al cerrarse el último, vuelve.
    // Reglas de reproducción: al abrir un juego (desde AIO o desde otra tienda) se cierra la película o serie.
    val modoJuego = remember(motores) {
        val acciones = estado.accionesModoJuegoDePrueba ?: if (!estado.persistir) SinModoJuego else AccionesModoJuegoReales(
            alcance, motores, cine, alSalir = { alCerrarAio?.invoke() },
            cerrarCapas = {
                estado.menuPrincipal = false; juegos.iniciandoConStart = null
                trailerGrande.cerrar(); trailersJuegos.soltarSonido(); teclado.cerrar(true)
            },
        )
        val p = motores.preferencias
        ModoJuego(
            alcance, acciones,
            AjustesModoJuego({ p.minimizarAlJugar && !estado.asistente && (estado.persistir || estado.accionesModoJuegoDePrueba != null) }, { p.pausarMusicaAlJugar }, { p.volverAlSalir }, { estado.generales.prioridadBajaEnJuego }),
            musica = { reglas.musica }, alFrente = { com.aio.menus.PrimerPlano.esDeAio() },
        )
    }
    DisposableEffect(motores) {
        val b = motores.biblioteca
        b.alAbrirJuego = { j -> alcance.launch { reglas.alAbrirJuego(); modoJuego.alAbrir(j) } }
        b.alCerrarJuego = { id -> alcance.launch { modoJuego.alCerrar(id) } }
        b.alVolverAlJuego = { id -> modoJuego.volverAlJuego(id) }
        onDispose {
            b.alAbrirJuego = {}; b.alCerrarJuego = {}; b.alVolverAlJuego = {}
            modoJuego.soltar()
        }
    }
    // de vuelta de un juego la pantalla se arma otra vez: el teclado y el control vuelven a ser suyos
    LaunchedEffect(modoJuego.enPausa) {
        if (modoJuego.enPausa) return@LaunchedEffect
        com.aio.ui.Reposo.usar()
        repeat(2) { androidx.compose.runtime.withFrameNanos { } }
        runCatching { foco.requestFocus() }
        if (modoJuego.veces > 0 && !estado.guias.vista(com.aio.guias.Guias.ModoJuego)) {
            estado.guias.marcarVista(com.aio.guias.Guias.ModoJuego)
            avisos.mandar("AIO se apartó mientras jugabas", "Se detuvo y se fue a la bandeja para dejarle la PC al juego. Se cambia en Configuración › Juegos › Mientras juegas.")
        }
    }
    // lo decorativo descansa si nadie toca AIO
    if (estado.persistir) LaunchedEffect(Unit) { com.aio.ui.Reposo.vigilar() }
    // al cambiar de sección, lo de la otra que hace más que no se ve deja la memoria (se vuelve a leer del disco)
    LaunchedEffect(estado.seccion) {
        if (!estado.persistir) return@LaunchedEffect
        kotlinx.coroutines.delay(20_000)
        withContext(Dispatchers.Default) { com.aio.ui.PresupuestoImagenes.recortar(com.aio.ui.PresupuestoImagenes.tope / 2) }
    }
    // el calendario de Cine se pone al día solo, aunque no entres a Cine: el Inicio avisa lo que está por estrenarse
    LaunchedEffect(calendario) {
        if (!estado.persistir || calendario == null) return@LaunchedEffect
        kotlinx.coroutines.delay(15_000)
        while (true) { com.aio.sistema.Jugando.esperar(); calendario.actualizarSiHaceFalta(horas = 6); kotlinx.coroutines.delay(20 * 60_000) }
    }
    // Cine no trabaja al abrir AIO: empieza al entrar (o en Configuración, que muestra lo suyo) y, si no, después de unos segundos
    val usoCine = when {
        estadoCine.reproduciendo || (estado.encima == Encima.Nada && estado.seccion == Seccion.Cine) -> com.aio.cine.UsoCine.Cine
        estado.encima == Encima.Configuracion || estado.asistente -> com.aio.cine.UsoCine.Datos
        else -> null
    }
    if (usoCine != null) remember(cine, usoCine) { cine?.preparar(usoCine) }
    LaunchedEffect(cine) {
        if (!estado.persistir || cine == null) return@LaunchedEffect
        kotlinx.coroutines.delay(12_000)
        cine.preparar(com.aio.cine.UsoCine.Reposo)
    }
    // al seguir algo nuevo desde su ficha, sus fechas se buscan enseguida
    LaunchedEffect(calendario, calendario?.seguidos?.agregados) {
        if (!estado.persistir || calendario == null || calendario.seguidos.agregados.isEmpty()) return@LaunchedEffect
        kotlinx.coroutines.delay(2_000)
        calendario.actualizarSiHaceFalta(horas = 6)
    }
    // la hora y la batería de verdad, abajo del menú lateral
    val formatoHora = estado.generales.formatoHora
    var pocasAnimaciones by remember { mutableStateOf(false) }
    // sin cargador, además, los tráileres no empiezan solos
    var sinCargador by remember { mutableStateOf(false) }
    val sistema by produceState(EstadoSistema(null, com.aio.sistema.Hora.texto(formatoHora, java.time.LocalTime.now())), formatoHora) {
        while (true) {
            com.aio.sistema.Jugando.esperar()
            val (bateria, ahorrar, pocas) = withContext(Dispatchers.IO) {
                val ahorrar = estado.persistir && motores.reducirAnimaciones()
                Triple(com.aio.juegos.motor.SystemActions.stats().batteryPercent, ahorrar, ahorrar || (estado.persistir && !com.aio.sistema.EfectosWindows.animaciones()))
            }
            sinCargador = ahorrar
            motores.reducirAnimacionesAhora = ahorrar
            pocasAnimaciones = pocas
            value = EstadoSistema(bateria, com.aio.sistema.Hora.texto(formatoHora, java.time.LocalTime.now()))
            kotlinx.coroutines.delay(15_000)
        }
    }
    // detrás de un juego el control se lee, pero sus botones son del juego: a AIO solo le llegan con una ventana suya al frente
    DisposableEffect(despachador) {
        despachador.paraAio = { !estado.persistir || com.aio.menus.PrimerPlano.esDeAio() }
        onDispose { despachador.paraAio = { true } }
    }
    AvisosDeAio(avisos, motores, despachador.hayControl)
    SeguirDescargas(estado, motores, despachador)
    val actualizador = rememberActualizador(estado, avisos, motores)
    // primer inicio y video de inicio: el asistente sale la primera vez; después, el video si está encendido
    var reproduccion by remember { mutableStateOf<ReproduccionVideo?>(null) }
    fun reproducirVideo(archivo: java.io.File) {
        val v = com.aio.video.VideoMpv(rutaLibmpv)
        if (v.disponible) reproduccion = ReproduccionVideo(archivo, v) else v.cerrar()
    }
    if (modoJuego.enPausa && reproduccion != null) androidx.compose.runtime.SideEffect { reproduccion = null }
    // L3 y R3 (y M y P) mantenidos: la música y la imagen en imagen
    AtajosMantenidos(estado, despachador, musica, estadoMusica, cine, estadoCine, avisos, bloqueado = { reproduccion != null || trailerGrande.abierto })
    ConectarDescargas(estado, motores, juegos, despachador, cine, estadoCine, bloqueado = { reproduccion != null || trailerGrande.abierto })
    // el volumen con el control (Vista mantenida y ↑ ↓) y con + y −
    val volumen = remember { EstadoVolumen() }
    VolumenConMando(volumen, despachador, estado, musica, cine, estadoCine, bloqueado = { reproduccion != null || trailerGrande.abierto })
    LaunchedEffect(Unit) {
        if (!estado.persistir) return@LaunchedEffect
        val g = estado.generales
        // «Esto es lo nuevo» una sola vez después de actualizar; a quien la acaba de instalar, no
        estado.novedades.alAbrir(usuarioNuevo = !g.primerInicioHecho)
        if (!g.primerInicioHecho) estado.asistente = true
        else if (g.videoActivo) {
            val archivos = com.aio.video.VideosInicio.listar(com.aio.video.VideosInicio.carpeta(g.carpetaPrincipal))
            com.aio.video.VideosInicio.paraEsteArranque(archivos, g.videoElegido, g.videoAleatorio)?.let { reproducirVideo(it) }
        }
    }
    // lo que no para de moverse se detiene con AIO detrás de otra ventana, o si se pidió menos movimiento
    val alFrente = androidx.compose.ui.platform.LocalWindowInfo.current.isWindowFocused
    val animacionesVivas = !estado.persistir || (alFrente && !pocasAnimaciones && motores.preferencias.transiciones != com.aio.juegos.Transiciones.Ninguna)
    com.aio.salvapantallas.ConectarSalvapantallas(
        estado, despachador, motores, juegos, estadoCine, musica, estadoMusica, alFrente,
        bloqueado = { reproduccion != null || trailerGrande.abierto }, enTrailer = { reglas.enTrailer || (trailersJuegos.video != null && !trailersJuegos.quieto) },
    )
    val densidadOriginal = LocalDensity.current
    val viendo = viendoPelicula(estado, estadoCine)
    DevolverTecladoAlSalirDelVideo(estado, viendo)
    BoxWithConstraints(
        Modifier.fillMaxSize().background(AioColores.Fondo)
            .vigilarInactividad(estado.salvapantallas)
            .avisarSiUsaTecladoORaton(despachador, teclado)
            // con el dedo: desde la orilla izquierda hacia la derecha abre el menú de inicio (donde el botón del menú lo abriría)
            .deslizarDesdeLaOrilla(AnchoDiseno, puede = { despachador.menuAbierto() == false }, abrir = { despachador.alternarMenu() })
            .esconderPunteroQuieto()
            .tecladoDeAio(despachador, foco, teclado, cedido = viendo),
    ) {
        // AIO se dibuja a 1440 × 810 dp y se escala a los píxeles reales de la ventana (sea cual sea el escalado de Windows),
        // por el «Tamaño de la interfaz»
        val (anchoPx, altoPx) = with(densidadOriginal) { maxWidth.toPx() to maxHeight.toPx() }
        val letra = if (estado.generales.textoGrande) 1.15f else 1f
        val escala = Density(escalaDeDiseno(anchoPx, altoPx, estado.factorInterfaz(densidadOriginal.density)), letra)
        val escalaNormal = Density(escalaDeDiseno(anchoPx, altoPx), letra)
        val sinLeer = avisos.sinLeer > 0
        val familia = control.familiaDeBotones()
        androidx.compose.runtime.SideEffect { com.aio.ui.GlifosBotones.actual = familia }
        val menuInicio = remember(sinLeer) { com.aio.shell.MenuInicio(sinLeer) { estado.abrirMenuLateral() } }
        val descarga = rememberDescargasEnPantalla(estado, motores, juegos, estadoCine, estadoMusica, cine, teclado, anchoPx, altoPx, escala.density, bloqueado = reproduccion != null)
        CompositionLocalProvider(
            LocalDensity provides escala,
            com.aio.shell.LocalExtraLeyendas provides descarga.leyendas,
            LocalAioTema provides AioTema(estado.acento),
            LocalDespachador provides despachador,
            LocalFocoRaiz provides foco,
            com.aio.avisos.LocalAvisos provides avisos,
            com.aio.actualizar.LocalActualizador provides actualizador,
            com.aio.guias.LocalGuias provides estado.guias,
            com.aio.ui.LocalAnimacionesVivas provides animacionesVivas,
            LocalCerrarAio provides cerrarParaActualizar(alCerrarAio),
            // la indicación del menú de inicio en todas las pantallas (menos donde no se puede abrir)
            com.aio.shell.LocalMenuInicio provides menuInicio.takeIf { !estado.asistente && reproduccion == null },
            com.aio.entrada.LocalControlesAio provides control,
            com.aio.teclado.LocalTeclado provides teclado,
            com.aio.ui.GlifosBotones.Local provides familia,
            com.aio.ui.GlifosBotones.LocalTeclas provides remember(control) { { control.iconos().teclas } },
            com.aio.cine.calendario.LocalHora24 provides com.aio.sistema.Hora.en24(formatoHora),
            com.aio.cine.LocalVistaPreviaCine provides (estado.generales.cineVistaPrevia && !sinCargador),
            com.aio.cine.LocalSonidoTrailer provides sonidoTrailer,
            LocalTrailersJuegos provides trailersJuegos,
            com.aio.cine.LocalTrailerGrande provides trailerGrande,
            LocalPausadoPorTrailer provides { reglas.pausadoPorTrailer },
        ) {
            ConEstiloBase {
                // atrás de todo: Guía, Menú (≡) solo o la tecla Inicio abren el menú lateral; B sin nada que regresar también.
                // LB/RB recorren las pestañas de Juegos (PestanasDeAio.kt); en lo demás no cambian de sección (así un LB/RB por accidente no
                // saca de Cine ni de Música).
                ManejarEntrada { e ->
                    if (e.tipo != TipoEvento.Pulsar) return@ManejarEntrada false
                    // en el asistente y en el video de inicio, Guía y Menú no sacan de ahí
                    if (estado.asistente || reproduccion != null) return@ManejarEntrada false
                    when (e.boton) {
                        Boton.LB, Boton.RB -> true
                        Boton.Guia, Boton.Menu -> { if (estado.menuPrincipal) estado.menuPrincipal = false else estado.abrirMenuLateral(); true }
                        // la raíz de una sección (nadie más usó B): el menú lateral, para ir a otra parte
                        Boton.B -> { if (estado.encima == Encima.Nada) estado.abrirMenuLateral() else estado.encima = Encima.Nada; true }
                        else -> false
                    }
                }
                SalidaDeSeguridad(estado, despachador, estadoCine, trailerGrande, bloqueado = { reproduccion != null })
                // al abrir el menú lateral se cierra el teclado en pantalla
                LaunchedEffect(estado.menuPrincipal) {
                    if (!estado.menuPrincipal) return@LaunchedEffect
                    teclado.cerrar(true)
                    // y la caja de texto de atrás deja de escribir: Enter y Esc son del menú
                    runCatching { foco.requestFocus() }
                }
                val enVideo = reproduccion
                when {
                    // en la bandeja por un juego: nada en pantalla, ni en la memoria. Lo que estaba abierto lo recuerdan los estados
                    modoJuego.enPausa -> Unit
                    // el video de inicio va encima de todo; al terminar, AIO sigue donde estaba
                    enVideo != null -> VideoInicioVivo(
                        enVideo.video, enVideo.archivo, estado.generales.videoVolumen,
                        mensaje = { mensajeDeVideo(estado, motores) },
                        alTerminar = { reproduccion = null },
                    )
                    estado.asistente -> AsistenteVivo(estado, motores, musica, cine) { estado.asistente = false }
                    else -> Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().sinDibujarSiSeTapa(estado.salvapantallas)) {
                    when (estado.encima) {
                        Encima.Nada -> CajaCss(Modifier.fillMaxSize()) {
                            // con la página de un juego, el menú lateral o un tráiler grande encima, lo de atrás no se mueve
                            val tapada = remember(juegos, trailerGrande) { { juegos.conPagina || juegos.iniciandoConStart != null || estado.menuPrincipal || trailerGrande.abierto } }
                            CompositionLocalProvider(com.aio.ui.LocalTapada provides tapada) {
                                SeccionActual(estado, motores, juegos, cine, estadoCine, calendario, sistema.hora, densidadOriginal, abrirEnlace, musica, estadoMusica)
                            }
                            CapasDeJuegos(estado, motores, juegos, abrirEnlace, musica, estadoMusica)
                        }
                        Encima.Configuracion -> PantallaConfiguracion(
                            estado, abrirEnlace, motores, cine, estadoCine, musica, rutaLibmpv, ::reproducirVideo,
                        )
                        Encima.AnimacionInicio -> PantallaAnimacionInicio(estado, motores)
                        Encima.Novedades -> com.aio.novedades.PantallaNovedades(estado.novedades.todas) { estado.encima = Encima.Nada }
                    }
                    }
                    // el reproductor de Cine: un solo lugar para toda la app, así sigue vivo (en una esquina) si lo pasas a
                    // imagen en imagen y sigues navegando
                    ReproductorDeCine(estado, cine, estadoCine, densidadOriginal)
                    // el mini reproductor de Música: arriba a la derecha de toda la app (asomado, o desplegado con L3 o M)
                    if (musica != null) MiniDeToda(estado, musica, estadoMusica, estadoCine, juegos, despachador, control, reglas)
                    BarraVolumen(volumen, estadoMusica, Modifier.align(Alignment.TopEnd), arriba = descarga.bajoVolumen.dp)
                    // encima de todo: el menú lateral (con las notificaciones)
                    if (estado.menuPrincipal) CompositionLocalProvider(com.aio.entrada.LocalNivelEntrada provides com.aio.entrada.NivelEntrada.Menu) { MenuPrincipalVivo(
                        estado, motores, juegos, avisos, hayMusica = musica != null, hayCine = cine != null,
                        sistema = sistemaMenu, estadoSistema = sistema,
                        alBuscarMusica = if (musica != null) ({ estadoMusica.buscar() }) else null,
                        alBuscarCine = if (cine != null) ({ estadoCine.irA(com.aio.cine.PestanaCine.Buscar) }) else null,
                        alCerrarAio = alCerrarAio, conexiones = conexiones,
                    ) }
                    // la película en imagen en imagen mientras ves otra parte de AIO (un clic o R3 mantenido la regresan)
                    if (estadoCine.enImagenEnImagen && !viendoPelicula(estado, estadoCine) && !estado.menuPrincipal) {
                        PildoraImagenEnImagen(alVolver = { cine?.alternarImagenEnImagen() })
                    }
                    com.aio.cine.CapaTrailerGrande(trailerGrande)
                    // el salvapantallas llena la pantalla con cualquier «Tamaño de la interfaz»
                    CompositionLocalProvider(LocalDensity provides escalaNormal) {
                        com.aio.salvapantallas.CapaSalvapantallas(estado, motores, cine, calendario, musica, despachador, leyendaAparte = (descarga.corrido * escala.density / escalaNormal.density).dp)
                    }
                    // la descarga de un juego, encima de todo menos de las guías y de «Esto es lo nuevo»
                    DescargaDeToda(estado, motores, juegos, estadoCine, descarga)
                    com.aio.guias.CapaGuia(estado.guias)
                    if (estado.novedades.ventana) estado.novedades.pendientes().firstOrNull()?.let { v ->
                        com.aio.novedades.VentanaNovedades(v, alVerTodas = { estado.abrirNovedades() }, alCerrar = { estado.novedades.cerrarVentana() })
                    }
                    // el círculo de lo que se está manteniendo (L3, R3, M, P…)
                    com.aio.entrada.CapaMantener(despachador.mantenedor) { (corridoPorVentanita(cine?.ventanita, ventanaAio()?.bounds, anchoPx / escala.density) + descarga.corrido).dp }
                    }
                }
                // el teclado en pantalla, encima de todo lo de AIO
                CompositionLocalProvider(com.aio.entrada.LocalNivelEntrada provides com.aio.entrada.NivelEntrada.Teclado) { com.aio.teclado.TecladoPantalla(teclado) }
            }
        }
    }
}

/**
 * Que nada pueda dejar a AIO sin salida: el botón del menú (≡, Guía, Inicio, F10) lo abre siempre, aunque la capa de encima se quede con
 * el botón, y B cierra la ventana de Windows que esté abierta. Donde no hay menú a propósito (el asistente, el video de inicio, una
 * película o su tráiler, la prueba de botones) no cambia nada: ahí se sale con B.
 */
@Composable
private fun SalidaDeSeguridad(estado: EstadoAio, despachador: Despachador, estadoCine: com.aio.cine.EstadoCine, trailer: com.aio.cine.TrailerGrande, bloqueado: () -> Boolean) {
    DisposableEffect(despachador) {
        despachador.menuAbierto = {
            if (estado.asistente || bloqueado() || despachador.mantenedor.suspendido || viendoPelicula(estado, estadoCine) || (trailer.abierto && trailer.comoCine)) null else estado.menuPrincipal
        }
        despachador.alternarMenu = {
            if (estado.menuPrincipal) estado.menuPrincipal = false
            else { if (trailer.abierto) trailer.cerrar(); estado.abrirMenuLateral() }
        }
        onDispose { despachador.menuAbierto = { null }; despachador.alternarMenu = {} }
    }
    // con una ventana de Windows abierta los botones no mueven lo de atrás: B la cierra, y el menú también (y se abre)
    ManejarEntrada(activo = com.aio.sistema.VentanasNativas.abierta, encima = true) { e ->
        if (e.tipo == TipoEvento.Pulsar && e.boton == Boton.B) com.aio.sistema.VentanasNativas.cancelar()
        e.tipo != TipoEvento.Soltar
    }
}

/**
 * El mini reproductor en toda la app: su etiqueta asomada (menos en Música, que ya tiene su reproductor a la vista, sobre una
 * película y durante la animación de un juego) o, si se pidió, desplegado.
 */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.MiniDeToda(
    estado: EstadoAio, musica: com.aio.musica.MotorMusica, estadoMusica: com.aio.musica.EstadoMusica, estadoCine: com.aio.cine.EstadoCine,
    juegos: EstadoJuegos, despachador: Despachador, control: com.aio.entrada.ControlesAio, reglas: com.aio.reproduccion.ReglasReproduccion,
) {
    com.aio.musica.MiniDesplegable(
        musica, estadoMusica, reglas.cinePausadoPorMusica,
        alAbrirMusica = { estado.irASeccion(Seccion.Musica, juegos); estadoMusica.abrirReproduciendo() },
        enMusica = estado.encima == Encima.Nada && estado.seccion == Seccion.Musica,
        alIrAMusica = {
            val seccion = estado.seccion
            val encima = estado.encima
            val ficha = juegos.ficha
            estado.irASeccion(Seccion.Musica, juegos)
            if (seccion == Seccion.Musica && encima == Encima.Nada) null else ({ estado.seccion = seccion; estado.encima = encima; juegos.ficha = ficha })
        },
    )
    if (!seAsomaElMini(estado, estadoMusica, estadoCine, juegos)) return
    com.aio.musica.EtiquetaMini(musica, Modifier.align(Alignment.TopEnd)) { estadoMusica.abrirMini(true) }
}

/** ¿Va la etiqueta del mini reproductor? (si además hay una canción cargada). */
internal fun seAsomaElMini(estado: EstadoAio, estadoMusica: com.aio.musica.EstadoMusica, estadoCine: com.aio.cine.EstadoCine, juegos: EstadoJuegos): Boolean {
    val enMusica = estado.encima == Encima.Nada && estado.seccion == Seccion.Musica
    return !estadoMusica.miniAbierto && !estadoMusica.miniQuitado && !enMusica && !viendoPelicula(estado, estadoCine) && juegos.iniciandoConStart == null
}

/**
 * Cuánto (en dp del diseño) hay que correr a la izquierda el círculo de «mantener» para que la película en imagen en imagen
 * ([ventanita], en el monitor) no lo tape; 0 si no está en esa esquina de la [ventana] de AIO. [ancho]: el de AIO en dp.
 */
internal fun corridoPorVentanita(ventanita: java.awt.Rectangle?, ventana: java.awt.Rectangle?, ancho: Float = AnchoDiseno): Float {
    if (ventanita == null || ventana == null || ventana.width <= 0) return 0f
    val esquina = java.awt.Rectangle(ventana.x + ventana.width * 7 / 8, ventana.y + ventana.height * 7 / 8, ventana.width / 8, ventana.height / 8)
    if (!esquina.intersects(ventanita)) return 0f
    return (ventana.x + ventana.width - ventanita.x).coerceIn(0, ventana.width) * ancho / ventana.width
}

/** El calendario de Cine con lo que guarda AIO (en las pruebas, sin guardar nada). */
private fun calendarioDe(cine: com.aio.cine.MotorCine, guardar: Boolean): com.aio.cine.calendario.CalendarioCine {
    fun archivo(n: String) = if (guardar) com.aio.datos.Rutas.archivo(n) else null
    return com.aio.cine.calendario.CalendarioCine(cine.fuentesCalendario, com.aio.cine.calendario.SeguidosCine(archivo("cine-seguidos.json")), archivo("cine-calendario.json"))
}

@Composable
private fun SeccionActual(
    estado: EstadoAio,
    motores: MotoresJuegos,
    juegos: EstadoJuegos,
    cine: com.aio.cine.MotorCine?,
    estadoCine: com.aio.cine.EstadoCine,
    calendario: com.aio.cine.calendario.CalendarioCine?,
    hora: String,
    densidadOriginal: Density,
    abrirEnlace: (String) -> Unit,
    musica: com.aio.musica.MotorMusica?,
    estadoMusica: com.aio.musica.EstadoMusica,
) {
    // el Inicio y las pestañas de Juegos comparten el resaltado de su barra; al llegar de otra sección es nuevo y no se anima
    val deJuegos = estado.seccion == Seccion.Inicio || estado.seccion == Seccion.Juegos
    val pestanas = remember(deJuegos) { if (deJuegos) com.aio.shell.IndicadorPestanas() else null }
    CompositionLocalProvider(com.aio.shell.LocalIndicadorJuegos provides pestanas) {
        when (estado.seccion) {
            Seccion.Inicio -> InicioVivo(
                estado, motores, juegos, calendario,
                // el Calendario de Cine, sin nada abierto encima
                alVerCalendario = { estadoCine.irA(com.aio.cine.PestanaCine.Calendario); estado.seccion = Seccion.Cine },
            ) { x ->
                // la ficha de la serie en Cine, en su episodio; al regresar queda el Calendario (si no había nada abierto)
                if (estadoCine.pila.isEmpty()) estadoCine.pestana = com.aio.cine.PestanaCine.Calendario
                estadoCine.abrirFicha(com.aio.cine.calendario.tituloDe(x), x.temporada, x.episodio)
                estado.seccion = Seccion.Cine
            }
            Seccion.Juegos -> PantallaJuegos(estado, motores, juegos)
            // Cine con el diseño de AIO; lo que dibuja Nuvio (el reproductor) usa la densidad de la ventana
            Seccion.Cine -> if (cine != null && calendario != null) CompositionLocalProvider(com.aio.cine.LocalDensidadVentana provides densidadOriginal) {
                // B sin nada que regresar: el menú lateral
                com.aio.cine.SeccionCine(
                    cine, estadoCine, calendario, alSalir = { estado.abrirMenuLateral() }, abrirAjustes = { estado.abrirConfiguracionCine(estado.ajustes.paginaCine) },
                    abrirClaves = { estado.abrirConfiguracion(com.aio.configuracion.PaginaAjustes.Claves) }, hora = hora, reproductorAfuera = true,
                )
            } else Pendiente("Cine no está disponible en esta compilación.")
            Seccion.Musica -> if (musica != null) com.aio.musica.SeccionMusica(
                musica, estadoMusica,
                alSalir = { estado.abrirMenuLateral() },
                alAbrirAjustes = { estado.abrirConfiguracion(com.aio.configuracion.PaginaAjustes.MusicaReproduccion) },
            ) else Pendiente("Música no está disponible en esta compilación.")
        }
    }
}

/** Lo que aún no está construido (se dice claro, sin simular la pantalla). */
@Composable
private fun Pendiente(texto: String) {
    Box(Modifier.fillMaxSize().padding(48.dp), contentAlignment = Alignment.Center) {
        Texto(texto, texto(16.sp, color = AioColores.Apagado))
    }
}

/** Animación al iniciar un juego (página completa): B regresa a Configuración. */
@Composable
private fun PantallaAnimacionInicio(estado: EstadoAio, motores: MotoresJuegos) {
    val mapa = rememberMapaEnfoque()
    ManejarMapa(mapa) { e ->
        if (e.tipo == TipoEvento.Pulsar && e.boton == Boton.B) { estado.encima = Encima.Configuracion; true } else false
    }
    val p = motores.preferencias
    CompositionLocalProvider(LocalMapaEnfoque provides mapa) {
        androidx.compose.foundation.layout.Column(Modifier.fillMaxSize()) {
            com.aio.juegos.PaginaAnimacionInicio(
                elegida = p.animacionInicio,
                modifier = Modifier.weight(1f),
                volumen = p.sonidosVolumen / 100f,
                alElegir = { p.animacionInicio = it },
            )
            com.aio.shell.BarraBotones(listOf(com.aio.shell.Pista("↑ ↓ ← →", "Moverse"), com.aio.shell.Pista("A", "Elegir"), com.aio.shell.Pista("B", "Regresar")))
        }
    }
}

/** La ventana de AIO (la que se llama «AIO»; si no, la primera ventana visible). */
internal fun ventanaAio(): java.awt.Frame? =
    java.awt.Frame.getFrames().filter { it.isDisplayable && it.isVisible }.let { v -> v.firstOrNull { it.title == "AIO" } ?: v.firstOrNull() }

/** Un video de inicio que está sonando: el archivo y su reproductor (uno nuevo cada vez). */
internal class ReproduccionVideo(val archivo: java.io.File, val video: com.aio.video.VideoMpv)

/** El mensaje de bienvenida con lo de verdad: el saludo de la hora, tu último juego y las descargas terminadas. */
internal fun mensajeDeVideo(estado: EstadoAio, motores: MotoresJuegos): com.aio.video.MensajeVideo? {
    if (!estado.generales.videoMensaje) return null
    val ahora = java.time.LocalTime.now()
    val ultimo = motores.biblioteca.juegos.filter { !it.hidden && it.lastPlayedMs != null }.maxByOrNull { it.lastPlayedMs ?: 0L }
    val listas = motores.descargas.trabajos.count { it.state == com.aio.juegos.motor.DownloadState.DONE }
    val partes = listOfNotNull(
        ultimo?.let { "${it.title} te espera donde lo dejaste" },
        if (listas > 0) "$listas ${if (listas == 1) "descarga lista" else "descargas listas"}" else null,
    )
    return com.aio.video.MensajeVideo(
        "¡${com.aio.sistema.Hora.saludo(ahora)}, jugador!",
        if (partes.isEmpty()) "Todo listo para jugar" else partes.joinToString(" · "),
        noche = ahora.hour >= 19 || ahora.hour < 6,
    )
}

