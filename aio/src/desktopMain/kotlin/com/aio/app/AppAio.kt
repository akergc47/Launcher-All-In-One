package com.aio.app

import androidx.compose.ui.input.key.key
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.foundation.layout.size
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.onPreviewKeyEvent
import com.aio.juegos.tiendaVisible
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import com.aio.configuracion.PaginaSonidos
import com.aio.configuracion.PaginaBibliotecaPortadas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.configuracion.MarcoConfiguracion
import com.aio.configuracion.PaginaApariencia
import com.aio.configuracion.PaginaClavesViva
import com.aio.configuracion.SeccionAjustes
import com.aio.datos.Muestra
import com.aio.datos.MuestraCarrusel
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.LocalDespachador
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.ManejarMapa
import com.aio.entrada.TipoEvento
import com.aio.entrada.rememberMapaEnfoque
import com.aio.juegos.EstadoJuegos
import com.aio.juegos.aBiblioteca
import com.aio.ui.CajaCss
import com.aio.juegos.MotorJuegos
import com.aio.juegos.PestanaJuegos
import com.aio.shell.Seccion
import com.aio.ui.AioColores
import com.aio.menus.EstadoSistema
import com.aio.video.VideoInicioVivo
import com.aio.ui.AioTema
import com.aio.ui.ColumnaCss
import com.aio.ui.ConEstiloBase
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.pesoCss
import com.aio.ui.texto
import com.aio.ui.titulo

/** Tamaño de las ilustraciones (1440 × 810 dp): AIO se escala para que ese tamaño quepa entero en la ventana. */
private const val AnchoDiseno = 1440f
private const val AltoDiseno = 810f

/**
 * La escala de AIO para una ventana de [anchoPx] × [altoPx] píxeles: la mayor con la que el área de diseño
 * (1440 × 810 dp) sigue cabiendo entera. En pantallas 16:9 y 16:10 (la Legion Go es 2560 × 1600) manda el ancho y en
 * las más anchas (21:9) manda el alto, así nunca se recorta nada; el resto del alto o del ancho es espacio extra
 * para el contenido. No depende del escalado de Windows (100 a 200 %): se parte de los píxeles reales de la ventana.
 */
internal fun escalaDeDiseno(anchoPx: Float, altoPx: Float): Float =
    minOf(anchoPx / AnchoDiseno, altoPx / AltoDiseno).coerceAtLeast(0.5f)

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
    musica: com.aio.musica.MotorMusica? = null,
    estadoMusica: com.aio.musica.EstadoMusica = remember { com.aio.musica.EstadoMusica() },
    /** Dónde está libmpv (el que trae Cine): lo usa el video de inicio. */
    rutaLibmpv: () -> String? = { null },
    /** El número de versión de AIO (Configuración › Actualizaciones y respaldo). */
    version: String = "",
    /** Cierra AIO (menú lateral › Energía › Cerrar AIO); null: no se ofrece. */
    alCerrarAio: (() -> Unit)? = null,
    /** Por donde llegan los botones (las pruebas mandan los del control por aquí). */
    despachador: Despachador = remember { Despachador() },
    /** Los avisos de AIO (las pruebas dan el suyo para leer lo que salió). */
    avisos: com.aio.avisos.ServicioAvisos = remember { com.aio.avisos.ServicioAvisos(estado.avisos, alFrente = { !estado.persistir || com.aio.menus.PrimerPlano.esDeAio() }) },
) {
    val alcance = rememberCoroutineScope()
    // lo de Windows de los menús (en las pruebas, nada)
    val sistemaMenu: com.aio.menus.SistemaMenu = remember {
        if (estado.persistir) {
            // el script de PowerShell de volumen, brillo y radios se guarda junto a los datos de AIO
            com.aio.juegos.motor.WinControls.scriptDir = com.aio.datos.Rutas.datos.toPath().resolve("scripts")
            com.aio.menus.SistemaWindows
        } else com.aio.menus.SinSistema
    }
    DisposableEffect(Unit) { onDispose { if (estado.persistir) runCatching { com.aio.juegos.motor.WinControls.shutdown() } } }
    // avisos de toda AIO (salen abajo solo si AIO está al frente; si no, quedan en el centro)
    val foco = remember { FocusRequester() }
    // los controles (XInput, DualSense, Joy-Con), el puntero con la palanca, los botones cambiados y el teclado en pantalla
    val conjunto = rememberControlesYTeclado(estado, despachador, alcance, foco)
    val control = conjunto.control
    val teclado = conjunto.teclado
    LaunchedEffect(Unit) { runCatching { foco.requestFocus() } }
    // la biblioteca de juegos (en las pruebas, en una carpeta temporal y sin buscar en las tiendas)
    val motores = remember { MotoresJuegos.crear(estado.persistir) }
    DisposableEffect(motores) { motores.iniciar(); onDispose { motores.detener() } }
    // sonidos al navegar: «Cristal», con el volumen de Configuración › Juegos; si la carpeta de sonidos tiene mover,
    // elegir o atras (.wav u .ogg), suenan esos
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
    // Cine: lo que AIO le da (atajo de Lossless Scaling, color, Configuración › Cine, avisos)
    DisposableEffect(cine, estadoCine) {
        cine?.conectar(
            com.aio.cine.ServiciosCine(
                atajoLossless = { motores.preferencias.atajoLossless },
                losslessEnMenu = { motores.preferencias.losslessCineEnMenu },
                losslessAlEmpezar = { motores.preferencias.losslessCineAlEmpezar },
                losslessFactor = { if (motores.preferencias.losslessCineTriple) 3 else 2 },
                acento = { estado.acento.toArgb() },
                abrirAjustesCine = {
                    estadoCine.cerrarReproduccion()
                    estado.seccionAjustes = SeccionAjustes.Cine
                    estado.entradaAjustes = 0
                    estado.encima = Encima.Configuracion
                },
                aviso = { estadoCine.aviso = it },
                abrirEnlace = abrirEnlace,
                alEmpezarReproduccion = { reglas.alEmpezarCine() },
                alTerminarReproduccion = { reglas.alTerminarCine() },
            ),
        )
        if (estado.persistir) cine?.ponerClaves(clavesDeCine())
        estadoCine.alSoltar = { cine?.soltar(it) }
        onDispose { estadoCine.alSoltar = {} }
    }
    // «Rendimiento en juego»: AIO se minimiza al abrir un juego desde AIO y vuelve al cerrarse el último.
    // Reglas de reproducción: al abrir un juego (desde AIO o desde otra tienda) se cierra la película o serie.
    DisposableEffect(motores) {
        var minimizadoPorJuego = false
        motores.biblioteca.alAbrirJuego = { desdeAio ->
            alcance.launch { reglas.alAbrirJuego() }
            // «Prioridad baja de AIO» (Configuración › General › Rendimiento y ahorro)
            if (estado.persistir && estado.generales.prioridadBajaEnJuego) com.aio.sistema.PrioridadProceso.poner(true)
            if (estado.persistir && desdeAio && motores.preferencias.minimizarAlJugar) ventanaAio()?.let { v ->
                v.extendedState = v.extendedState or java.awt.Frame.ICONIFIED
                minimizadoPorJuego = true
            }
        }
        motores.biblioteca.alCerrarJuego = { ninguno ->
            if (estado.persistir && ninguno && estado.generales.prioridadBajaEnJuego) com.aio.sistema.PrioridadProceso.poner(false)
            if (estado.persistir && ninguno && minimizadoPorJuego) {
                minimizadoPorJuego = false
                if (motores.preferencias.volverAlSalir) ventanaAio()?.let { v ->
                    v.extendedState = v.extendedState and java.awt.Frame.ICONIFIED.inv()
                    v.toFront()
                    runCatching { com.aio.juegos.motor.SystemActions.focusAwtWindow(v) }
                }
            }
        }
        onDispose {
            motores.biblioteca.alAbrirJuego = {}
            motores.biblioteca.alCerrarJuego = {}
        }
    }
    // la Biblioteca abre con el filtro, el orden y el tamaño de Configuración › Juegos
    remember(motores) {
        juegos.biblioteca.mostrar = motores.preferencias.filtroAlAbrir
        juegos.biblioteca.orden = motores.preferencias.ordenAlAbrir
        juegos.biblioteca.tamano = motores.preferencias.tamano
    }
    // la hora y la batería de verdad, abajo del menú lateral
    val formatoHora = estado.generales.formatoHora
    val sistema by produceState(EstadoSistema(null, com.aio.sistema.Hora.texto(formatoHora, java.time.LocalTime.now())), formatoHora) {
        while (true) {
            val bateria = withContext(Dispatchers.IO) { com.aio.juegos.motor.SystemActions.stats().batteryPercent }
            value = EstadoSistema(bateria, com.aio.sistema.Hora.texto(formatoHora, java.time.LocalTime.now()))
            kotlinx.coroutines.delay(15_000)
        }
    }
    // menú rápido: dentro de AIO o encima de un juego (en su propia ventana); al cerrar, el foco vuelve a donde estaba
    fun abrirMenuRapido(aparato: com.aio.entrada.Aparato, edicion: Boolean = false) {
        if (estado.menuRapido != null) return
        estado.menuPrincipal = false
        val previa = if (estado.persistir) com.aio.menus.PrimerPlano.actual() else null
        estado.menuRapido = AperturaMenuRapido(edicion, previa, aparato == com.aio.entrada.Aparato.Control)
    }
    fun cerrarMenuRapido(devolverFoco: Boolean) {
        val a = estado.menuRapido ?: return
        estado.menuRapido = null
        if (devolverFoco && estado.persistir) alcance.launch {
            kotlinx.coroutines.delay(60)
            withContext(Dispatchers.IO) { com.aio.menus.PrimerPlano.volverA(a.previa) }
        }
    }
    fun irAAio(accion: () -> Unit) {
        cerrarMenuRapido(false)
        accion()
        if (estado.persistir) ventanaAio()?.let { v ->
            v.extendedState = v.extendedState and java.awt.Frame.ICONIFIED.inv()
            v.toFront()
            runCatching { com.aio.juegos.motor.SystemActions.focusAwtWindow(v) }
        }
    }
    DisposableEffect(despachador) {
        // detrás de un juego, del control solo pasa la combinación del menú rápido (y Alt + Q, con el atajo global)
        despachador.paraAio = { !estado.persistir || estado.menuRapido != null || com.aio.menus.PrimerPlano.esDeAio() }
        despachador.menuRapidoFuera = { aparato ->
            if (estado.menuRapido != null) cerrarMenuRapido(true)
            else if (motores.preferencias.menuSobreJuegos && !estado.asistente) abrirMenuRapido(aparato)
        }
        onDispose { despachador.paraAio = { true }; despachador.menuRapidoFuera = null }
    }
    AtajoGlobalMenuRapido(estado.persistir && motores.preferencias.menuSobreJuegos && motores.biblioteca.abiertos.isNotEmpty(), despachador)
    AvisosDeAio(avisos, estado, motores, despachador.hayControl)
    // primer inicio y video de inicio: el asistente sale la primera vez; después, el video si está encendido
    var reproduccion by remember { mutableStateOf<ReproduccionVideo?>(null) }
    fun reproducirVideo(archivo: java.io.File) {
        val v = com.aio.video.VideoMpv(rutaLibmpv)
        if (v.disponible) reproduccion = ReproduccionVideo(archivo, v) else v.cerrar()
    }
    // L3 y R3 (y M y P) mantenidos: la música y la imagen en imagen
    AtajosMantenidos(estado, despachador, musica, estadoMusica, cine, estadoCine, avisos, bloqueado = { reproduccion != null })
    LaunchedEffect(Unit) {
        if (!estado.persistir) return@LaunchedEffect
        val g = estado.generales
        if (!g.primerInicioHecho) estado.asistente = true
        else if (g.videoActivo) {
            val archivos = com.aio.video.VideosInicio.listar(com.aio.video.VideosInicio.carpeta(g.carpetaPrincipal))
            com.aio.video.VideosInicio.paraEsteArranque(archivos, g.videoElegido, g.videoAleatorio)?.let { reproducirVideo(it) }
        }
    }
    val densidadOriginal = LocalDensity.current
    BoxWithConstraints(
        Modifier.fillMaxSize().background(AioColores.Fondo)
            .avisarSiUsaTecladoORaton(despachador)
            .onKeyEvent { despachador.tecla(it) }.focusRequester(foco).focusable(),
    ) {
        // AIO se dibuja a 1440 × 810 dp y se escala a los píxeles reales de la ventana (sea cual sea el escalado de Windows)
        val escala = Density(
            escalaDeDiseno(with(densidadOriginal) { maxWidth.toPx() }, with(densidadOriginal) { maxHeight.toPx() }),
            if (estado.generales.textoGrande) 1.15f else 1f,
        )
        CompositionLocalProvider(
            LocalDensity provides escala,
            LocalAioTema provides AioTema(estado.acento),
            LocalDespachador provides despachador,
            LocalFocoRaiz provides foco,
            com.aio.avisos.LocalAvisos provides avisos,
            // las filas de pistas pegadas a la izquierda dejan lugar al acceso al menú lateral
            com.aio.shell.LocalReservaMenu provides com.aio.shell.ReservaAccesoMenu,
            com.aio.entrada.LocalControlesAio provides control,
            com.aio.teclado.LocalTeclado provides teclado,
            com.aio.ui.GlifosBotones.Local provides control.familiaDeBotones(),
            com.aio.ui.GlifosBotones.Combinacion provides estado.controles.menuRapido,
        ) {
            ConEstiloBase {
                // atrás de todo: Guía, Menú (≡) solo o la tecla Inicio abren el menú lateral; B sin nada que regresar también.
                // LB/RB ya no cambian de sección: no hacen nada (así un LB/RB por accidente no saca de Cine ni de Música).
                ManejarEntrada { e ->
                    if (e.tipo != TipoEvento.Pulsar) return@ManejarEntrada false
                    // en el asistente y en el video de inicio, Guía y Menú no sacan de ahí
                    if (estado.asistente || reproduccion != null) return@ManejarEntrada false
                    when (e.boton) {
                        Boton.LB, Boton.RB -> true
                        Boton.Guia, Boton.Menu -> { if (estado.menuPrincipal) estado.menuPrincipal = false else estado.abrirMenuLateral(); true }
                        Boton.MenuRapido -> { if (estado.menuRapido == null) abrirMenuRapido(e.aparato) else cerrarMenuRapido(true); true }
                        // la raíz de una sección (nadie más usó B): el menú lateral, para ir a otra parte
                        Boton.B -> if (estado.encima == Encima.Nada) { estado.abrirMenuLateral(); true } else false
                        else -> false
                    }
                }
                // al abrir el menú lateral se cierra el teclado en pantalla
                LaunchedEffect(estado.menuPrincipal) { if (estado.menuPrincipal && teclado.objetivo != null) teclado.cerrar(true) }
                val enVideo = reproduccion
                when {
                    // el video de inicio va encima de todo; al terminar, AIO sigue donde estaba
                    enVideo != null -> VideoInicioVivo(
                        enVideo.video, enVideo.archivo, estado.generales.videoVolumen,
                        mensaje = { mensajeDeVideo(estado, motores) },
                        alTerminar = { reproduccion = null },
                    )
                    estado.asistente -> AsistenteVivo(estado, motores, musica) { estado.asistente = false }
                    else -> Box(Modifier.fillMaxSize()) {
                    when (estado.encima) {
                        Encima.Nada -> CajaCss(Modifier.fillMaxSize()) {
                            SeccionActual(estado, motores, juegos, cine, estadoCine, densidadOriginal, abrirEnlace, musica, estadoMusica)
                            CapasDeJuegos(estado, motores, juegos, abrirEnlace)
                        }
                        Encima.Configuracion -> PantallaConfiguracion(
                            estado, abrirEnlace, motores, cine, estadoCine, musica, rutaLibmpv, version, ::reproducirVideo,
                            alEditarMenuRapido = { abrirMenuRapido(despachador.aparato, edicion = true) },
                        )
                        Encima.AnimacionInicio -> PantallaAnimacionInicio(estado, motores)
                    }
                    // el reproductor de Cine: un solo lugar para toda la app, así sigue vivo (en una esquina) si lo pasas a
                    // imagen en imagen y sigues navegando
                    ReproductorDeCine(estado, cine, estadoCine, densidadOriginal)
                    // el mini reproductor de Música: en las demás secciones o donde lo pidas con L3 (M)
                    if (musica != null && estadoMusica.miniVisible(
                            hayCancion = musica.ahora.actual != null,
                            fueraDeMusica = estado.encima == Encima.Nada && estado.seccion != Seccion.Musica,
                            miniAlSalir = musica.ajustes.miniAlSalir,
                        )
                    ) {
                        com.aio.musica.MiniReproductor(
                            musica, estadoMusica, reglas.cinePausadoPorMusica, musica.ajustes.esquinaMini,
                            alAbrirMusica = { estado.seccion = Seccion.Musica; estado.encima = Encima.Nada },
                        )
                    }
                    // encima de todo: los avisos, el centro de notificaciones, el acceso al menú lateral y el menú lateral
                    PilaAvisosViva(estado, avisos)
                    if (estado.centroAvisos) CentroAvisosVivo(estado, juegos, avisos)
                    // el acceso de abajo a la izquierda (no sobre una película a pantalla completa ni sobre la animación de un juego)
                    val viendoCine = estado.encima == Encima.Nada && estado.seccion == Seccion.Cine && estadoCine.arriba is com.aio.cine.PantallaCine.Reproductor
                    if (!estado.menuPrincipal && !viendoCine && juegos.iniciandoConStart == null) {
                        com.aio.shell.AccesoMenu(
                            control.familiaDeBotones(), conTeclado = despachador.aparato == com.aio.entrada.Aparato.Teclado,
                            sinLeer = avisos.sinLeer > 0,
                            modifier = Modifier.align(Alignment.BottomStart).padding(start = 32.dp, bottom = 10.dp),
                            alAbrir = { estado.abrirMenuLateral() },
                        )
                    }
                    if (estado.menuPrincipal) MenuPrincipalVivo(
                        estado, motores, juegos, avisos, hayMusica = musica != null, hayCine = cine != null,
                        sistema = sistemaMenu, estadoSistema = sistema,
                        alBuscarMusica = if (musica != null) ({ estadoMusica.irA(com.aio.musica.PestanaMusica.Buscar) }) else null,
                        alBuscarCine = if (cine != null) ({ estadoCine.irA(com.aio.cine.PestanaCine.Buscar) }) else null,
                        alCerrarAio = alCerrarAio,
                    )
                    // la película en imagen en imagen mientras ves otra parte de AIO (un clic o R3 mantenido la regresan)
                    if (estadoCine.enImagenEnImagen && !viendoPelicula(estado, estadoCine) && !estado.menuPrincipal) {
                        PildoraImagenEnImagen(alVolver = { cine?.alternarImagenEnImagen() })
                    }
                    // el círculo de lo que se está manteniendo (L3, R3, M, P, Mantener Vista…)
                    com.aio.entrada.CapaMantener(despachador.mantenedor)
                    }
                }
                // el teclado en pantalla, encima de todo lo de AIO (menos del menú rápido, que es otra ventana)
                com.aio.teclado.TecladoPantalla(teclado)
                // el menú rápido: en su ventana (encima de lo que esté al frente) o, en las pruebas, dentro de AIO
                val apertura = estado.menuRapido
                if (apertura != null && enVideo == null && !estado.asistente) {
                    val menu: @Composable () -> Unit = {
                        MenuRapidoVivo(
                            apertura, estado, motores, musica, avisos, sistemaMenu, despachador.hayControl, alcance,
                            alCerrar = ::cerrarMenuRapido, alIrAAio = ::irAAio,
                        )
                    }
                    if (estado.persistir) VentanaMenuRapido(despachador, { cerrarMenuRapido(false) }, menu)
                    else CapaMenuRapidoEnAio(menu)
                }
            }
        }
    }
}

@Composable
private fun SeccionActual(
    estado: EstadoAio,
    motores: MotoresJuegos,
    juegos: EstadoJuegos,
    cine: com.aio.cine.MotorCine?,
    estadoCine: com.aio.cine.EstadoCine,
    densidadOriginal: Density,
    abrirEnlace: (String) -> Unit,
    musica: com.aio.musica.MotorMusica?,
    estadoMusica: com.aio.musica.EstadoMusica,
) {
    // una canción nueva vuelve a mostrar el mini reproductor si se había cerrado
    // (derivado: la posición cambia 4 veces por segundo y la sección no debe volver a dibujarse por eso)
    val sonandoId by remember(musica) { androidx.compose.runtime.derivedStateOf(androidx.compose.runtime.structuralEqualityPolicy()) { musica?.ahora?.actual?.id } }
    LaunchedEffect(sonandoId) { if (sonandoId != null) estadoMusica.miniCerrado = false }
    // al volver a Música el «Mini reproductor» pedido ya no hace falta
    LaunchedEffect(estado.seccion) { if (estado.seccion == Seccion.Musica) estadoMusica.miniPedido = false }
    when (estado.seccion) {
        Seccion.Inicio -> InicioVivo(estado, motores, juegos, musica)
        Seccion.Juegos -> PantallaJuegos(estado, motores, juegos, abrirEnlace)
        // Cine con el diseño de AIO; lo que dibuja Nuvio (el reproductor) usa la densidad de la ventana
        Seccion.Cine -> if (cine != null) CompositionLocalProvider(com.aio.cine.LocalDensidadVentana provides densidadOriginal) {
            // B sin nada que regresar: el menú lateral
            com.aio.cine.SeccionCine(cine, estadoCine, alSalir = { estado.abrirMenuLateral() }, reproductorAfuera = true)
        } else Pendiente("Cine no está disponible en esta compilación.")
        Seccion.Musica -> if (musica != null) com.aio.musica.SeccionMusica(
            musica, estadoMusica,
            alSalir = { estado.abrirMenuLateral() },
            alAbrirAjustes = {
                estado.seccionAjustes = SeccionAjustes.Musica
                estado.entradaAjustes = 0
                estado.encima = Encima.Configuracion
            },
        ) else Pendiente("Música no está disponible en esta compilación.")
    }
}

/** Lo que aún no está construido (se dice claro, sin simular la pantalla). */
@Composable
private fun Pendiente(texto: String) {
    Box(Modifier.fillMaxSize().padding(48.dp), contentAlignment = Alignment.Center) {
        Texto(texto, texto(16.sp, color = AioColores.Apagado))
    }
}

/** Configuración con su enfoque: B cierra; LT/RT cambian de sección de Configuración. */
@Composable
private fun PantallaConfiguracion(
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
    val mapa = rememberMapaEnfoque()
    ManejarMapa(mapa) { e ->
        if (e.tipo != TipoEvento.Pulsar) return@ManejarMapa false
        when (e.boton) {
            Boton.B -> { estado.encima = Encima.Nada; true }
            Boton.LT, Boton.RT, Boton.LB, Boton.RB -> {
                val s = SeccionAjustes.entries
                val d = if (e.boton == Boton.LT || e.boton == Boton.LB) -1 else 1
                estado.seccionAjustes = s[(estado.seccionAjustes.ordinal + d + s.size) % s.size]
                estado.entradaAjustes = 0
                true
            }
            else -> false
        }
    }
    CompositionLocalProvider(LocalMapaEnfoque provides mapa) {
        if (estado.seccionAjustes == SeccionAjustes.Cine && cine != null) AjustesCineVivo(estado, motores, cine, estadoCine)
        else MarcoConfiguracion(
            estado.seccionAjustes, estado.entradaAjustes,
            alElegirSeccion = { estado.seccionAjustes = it; estado.entradaAjustes = 0 },
            alElegirEntrada = { estado.entradaAjustes = it; estado.claveAbierta = null },
        ) {
            when {
                estado.seccionAjustes == SeccionAjustes.General && estado.entradaAjustes == 0 ->
                    PaginaApariencia(estado.apariencia) { estado.apariencia = it; estado.guardar() }
                estado.seccionAjustes == SeccionAjustes.General && estado.entradaAjustes == 1 -> PaginaIdiomaRegionViva(estado, musica)
                estado.seccionAjustes == SeccionAjustes.General && estado.entradaAjustes == 2 -> PaginaInicioConWindowsViva()
                estado.seccionAjustes == SeccionAjustes.General && estado.entradaAjustes == 3 -> PaginaVideoInicioViva(estado, rutaLibmpv, probarVideo)
                estado.seccionAjustes == SeccionAjustes.General && estado.entradaAjustes == 9 -> PaginaRendimientoAhorroViva(estado, motores)
                estado.seccionAjustes == SeccionAjustes.General && estado.entradaAjustes == 10 -> PaginaRespaldoViva(estado, version, abrirEnlace)
                estado.seccionAjustes == SeccionAjustes.General && estado.entradaAjustes == 4 -> PaginaCarpetasViva(motores)
                estado.seccionAjustes == SeccionAjustes.General && estado.entradaAjustes in 5..7 -> PaginaControlesDeGeneral(estado, cine?.admiteImagenEnImagen == true)
                estado.seccionAjustes == SeccionAjustes.Musica && musica != null -> com.aio.musica.PaginaAjustesMusica(musica, estado.entradaAjustes)
                estado.seccionAjustes == SeccionAjustes.General && estado.entradaAjustes == 11 ->
                    CompositionLocalProvider(com.aio.configuracion.LocalUsosDeClaves provides usosDeClaves(cine)) {
                        PaginaClavesViva(abrirEnlace, estado.claveAbierta ?: com.aio.configuracion.ServicioClave.SteamGridDB) {
                            cine?.ponerClaves(clavesDeCine())
                        }
                    }
                estado.seccionAjustes == SeccionAjustes.Juegos && estado.entradaAjustes == 0 -> PaginaBibliotecaPortadas(motores.preferencias)
                estado.seccionAjustes == SeccionAjustes.Juegos && estado.entradaAjustes == 1 -> PaginaTiendasViva(estado, motores)
                estado.seccionAjustes == SeccionAjustes.Juegos && estado.entradaAjustes == 2 -> PaginaSonidosViva(estado, motores)
                estado.seccionAjustes == SeccionAjustes.Juegos && estado.entradaAjustes == 4 -> com.aio.configuracion.PaginaMenuRapido(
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
                estado.seccionAjustes == SeccionAjustes.General && estado.entradaAjustes == 8 -> PaginaNotificacionesViva(estado)
                estado.seccionAjustes == SeccionAjustes.Juegos && estado.entradaAjustes == 5 -> PaginaRendimientoViva(motores)
                estado.seccionAjustes == SeccionAjustes.Juegos && estado.entradaAjustes == 6 ->
                    com.aio.configuracion.PaginaEstadisticasCalificaciones(
                        motores.preferencias,
                        conOpenCritic = remember(estado.entradaAjustes) { clavesPuestas() }.contains(com.aio.configuracion.ServicioClave.OpenCritic),
                        acciones = com.aio.configuracion.AccionesMasJuegos(alAbrirClave = { abrirClave(estado, it) }),
                    )
                estado.seccionAjustes == SeccionAjustes.Juegos && estado.entradaAjustes == 3 -> PaginaFuentesViva(estado, motores)
                else -> Texto(
                    "Esta parte de Configuración llega en un próximo bloque.",
                    texto(14.sp, color = AioColores.Apagado), Modifier.padding(start = 4.dp, top = 8.dp),
                )
            }
        }
    }
}

/** Sonidos y animaciones con lo de verdad. */
@Composable
private fun PaginaSonidosViva(estado: EstadoAio, motores: MotoresJuegos) {
    PaginaSonidos(
        motores.preferencias,
        carpetaSonidos = motores.carpetaSonidos.toString(),
        animacionInicio = com.aio.juegos.AnimacionesInicio.first { it.n == motores.preferencias.animacionInicio }.nombre,
        acciones = com.aio.configuracion.AccionesAjustesJuegos(
            alAbrirSonidos = { runCatching { java.awt.Desktop.getDesktop().open(motores.carpetaSonidos.toFile()) } },
            alAnimacionInicio = { estado.encima = Encima.AnimacionInicio },
        ),
    )
}

/** Las claves de servicios que ya pusiste. */
private fun clavesPuestas(): Set<com.aio.configuracion.ServicioClave> =
    runCatching { com.aio.configuracion.AlmacenClaves.cargar().filterValues { it.valor.isNotBlank() }.keys }.getOrDefault(emptySet())

/** Va a General › Claves de servicios con [servicio] abierta. */
private fun abrirClave(estado: EstadoAio, servicio: com.aio.configuracion.ServicioClave) {
    estado.claveAbierta = servicio
    estado.seccionAjustes = SeccionAjustes.General
    estado.entradaAjustes = SeccionAjustes.General.menu.indexOfFirst { it.nombre == "Claves de servicios" }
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

@Composable
private fun PaginaTiendasViva(estado: EstadoAio, motores: MotoresJuegos) {
    val b = motores.biblioteca
    val tiendas = remember(b.juegos, b.tiendasEncontradas) { infoTiendas(b) }
    com.aio.configuracion.PaginaTiendas(
        motores.preferencias, tiendas, b.estadoBusqueda ?: if (b.buscando) "Buscando…" else null,
        remember(estado.entradaAjustes) { clavesPuestas() },
        com.aio.configuracion.AccionesMasJuegos(
            alAbrirClave = { abrirClave(estado, it) },
            alBuscarAhora = { if (motores.enLinea) b.buscarEnTiendas() },
        ),
    )
}

/** Rendimiento en juego; «Atajo de Lossless Scaling» espera la combinación nueva (Esc o B cancelan). */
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

@Composable
private fun PaginaRendimientoViva(motores: MotoresJuegos) {
    val p = motores.preferencias
    val (capturando, capturar) = capturaDeAtajo(motores)
    // lo que dice la detección (se vuelve a leer al cambiar la ruta); buscar en carpetas es lento: fuera del hilo de la pantalla
    var deteccion by remember { mutableStateOf("Buscando Lossless Scaling…") }
    LaunchedEffect(p.rutaLossless) {
        deteccion = withContext(Dispatchers.IO) { com.aio.reproduccion.LosslessScaling.resumenDeteccion(p.rutaLossless.ifBlank { null }) }
    }
    com.aio.configuracion.PaginaRendimiento(
        p, textoAtajo(p.atajoLossless), capturando,
        com.aio.configuracion.AccionesMasJuegos(
            alCambiarAtajo = capturar,
            alBuscarLossless = { elegirLossless(p.rutaLossless)?.let { p.rutaLossless = it } },
            alQuitarRutaLossless = { p.rutaLossless = "" },
        ),
        deteccion,
    )
}

/** Configuración › Cine con lo vivo: los ajustes del motor, el atajo, el video de prueba y Lossless Scaling. */
@Composable
private fun AjustesCineVivo(estado: EstadoAio, motores: MotoresJuegos, cine: com.aio.cine.MotorCine, estadoCine: com.aio.cine.EstadoCine) {
    val pagina = com.aio.cine.PaginaCine.entries.getOrElse(estado.entradaAjustes) { com.aio.cine.PaginaCine.SesentaFps }
    val grupos = androidx.compose.runtime.key(pagina) { cine.ajustes(pagina) }
    val alcance = rememberCoroutineScope()
    val (capturando, capturar) = capturaDeAtajo(motores)
    fun aCine() { estado.seccion = Seccion.Cine; estado.encima = Encima.Nada }
    CajaCss(Modifier.fillMaxSize()) {
        com.aio.configuracion.PantallaAjustesCine(
            pagina, grupos, motores.preferencias, textoAtajo(motores.preferencias.atajoLossless), capturando,
            com.aio.configuracion.AccionesAjustesCine(
                alElegirSeccion = { estado.seccionAjustes = it; estado.entradaAjustes = 0 },
                alElegirPagina = { estado.entradaAjustes = it.ordinal },
                alAbrirComplementos = { aCine(); estadoCine.irA(com.aio.cine.PestanaCine.Complementos) },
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
        )
        estadoCine.aviso?.let { com.aio.cine.AvisoCine(it) { estadoCine.aviso = null } }
    }
}

/** Lo que de verdad hace cada clave en esta compilación. */
private fun usosDeClaves(cine: com.aio.cine.MotorCine?): Map<com.aio.configuracion.ServicioClave, String> = buildMap {
    put(com.aio.configuracion.ServicioClave.AllDebrid, "Fuentes en caché para descargas de juegos")
    if (cine?.traeClaveTmdb != true) put(com.aio.configuracion.ServicioClave.Tmdb, "Fichas completas y búsqueda de personas en Cine (AIO no trae una)")
}

/** Las claves de General › Claves de servicios que usa Cine. */
private fun clavesDeCine(): com.aio.cine.ClavesCine {
    val c = runCatching { com.aio.configuracion.AlmacenClaves.cargar() }.getOrDefault(emptyMap())
    fun v(s: com.aio.configuracion.ServicioClave) = c[s]?.valor.orEmpty()
    return com.aio.cine.ClavesCine(
        tmdb = v(com.aio.configuracion.ServicioClave.Tmdb),
        mdblist = v(com.aio.configuracion.ServicioClave.MdbList),
        torbox = v(com.aio.configuracion.ServicioClave.TorBox),
        realDebrid = v(com.aio.configuracion.ServicioClave.RealDebrid),
    )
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
        com.aio.juegos.PaginaAnimacionInicio(
            elegida = p.animacionInicio,
            modifier = Modifier.fillMaxSize(),
            volumen = p.sonidosVolumen / 100f,
            alElegir = { p.animacionInicio = it },
        )
    }
}

/** Carpetas y almacenamiento con lo de verdad: abrir cada carpeta, el límite de la caché y liberar espacio. */
@Composable
private fun PaginaCarpetasViva(motores: MotoresJuegos) {
    var version by remember { mutableStateOf(0) }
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
    )
}

/** «850 MB», «1.4 GB». */
private fun megasOGigas(bytes: Long): String {
    val mb = bytes / 1_048_576.0
    return if (mb >= 1024) "%.1f GB".format(java.util.Locale.US, mb / 1024) else "${Math.round(mb)} MB"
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
