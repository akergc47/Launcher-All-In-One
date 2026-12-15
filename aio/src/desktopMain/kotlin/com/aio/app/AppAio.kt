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
import com.aio.juegos.activo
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
import com.aio.datos.MuestraPanel
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.LocalDespachador
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.ManejarMapa
import com.aio.entrada.TipoEvento
import com.aio.entrada.rememberMapaEnfoque
import com.aio.inicio.EstiloInicio
import com.aio.juegos.EstadoJuegos
import com.aio.juegos.aBiblioteca
import com.aio.datos.LocalAbrirJuego
import com.aio.ui.CajaCss
import com.aio.juegos.MotorJuegos
import com.aio.juegos.PestanaJuegos
import com.aio.inicio.InicioCarrusel
import com.aio.inicio.InicioColumnas
import com.aio.inicio.InicioConsola
import com.aio.inicio.InicioEscritorio
import com.aio.inicio.InicioMinimal
import com.aio.inicio.InicioMosaico
import com.aio.inicio.InicioPanel
import com.aio.shell.AccionesBarra
import com.aio.shell.BarraSuperior
import com.aio.shell.LocalAccionesBarra
import com.aio.shell.LocalModoEscritorio
import com.aio.shell.Seccion
import com.aio.temas.EditorTema
import com.aio.temas.EstadoEditorTema
import com.aio.temas.IdTema
import com.aio.temas.InicioMiniEnPantalla
import com.aio.temas.PaginaTemas
import com.aio.ui.AioColores
import com.aio.shell.EstadoSistema
import com.aio.video.VideoInicioVivo
import com.aio.ui.AioTema
import com.aio.ui.ColumnaCss
import com.aio.ui.ConEstiloBase
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.pesoCss
import com.aio.ui.texto
import com.aio.ui.titulo

/** Ancho de las ilustraciones: AIO se escala para que ocupen el ancho de la ventana. */
private const val AnchoDiseno = 1440f

/**
 * AIO: las secciones (Inicio, Juegos, Música, Cine), Configuración, los temas y el editor,
 * con control (XInput) y teclado. [cine] es el motor de Cine (Nuvio por dentro; null: Cine no está disponible).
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
    /** Cierra AIO (menú principal › Energía › Cerrar AIO); null: no se ofrece. */
    alCerrarAio: (() -> Unit)? = null,
) {
    val despachador = remember { Despachador() }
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
    val avisos = remember { com.aio.avisos.ServicioAvisos(estado.avisos, alFrente = { !estado.persistir || com.aio.menus.PrimerPlano.esDeAio() }) }
    val foco = remember { FocusRequester() }
    // los controles (XInput, DualSense, Joy-Con), el puntero con la palanca, los botones cambiados y el teclado en pantalla
    val conjunto = rememberControlesYTeclado(estado, despachador, alcance, foco)
    val control = conjunto.control
    val teclado = conjunto.teclado
    LaunchedEffect(Unit) { runCatching { foco.requestFocus() } }
    // la biblioteca de juegos (en las pruebas, en una carpeta temporal y sin buscar en las tiendas)
    val motores = remember { MotoresJuegos.crear(estado.persistir) }
    DisposableEffect(motores) { motores.iniciar(); onDispose { motores.detener() } }
    // sonidos al navegar: los del tema del Inicio (o tus archivos), con el volumen de Configuración › Juegos
    DisposableEffect(motores) {
        if (estado.persistir) com.aio.ui.SonidosNavegacion.ajustes = {
            val t = estado.temaInicio ?: estado.temaElegido
            val sonidos = com.aio.temas.OpcionesEditor.SonidosNavegar
            val origen = estado.ajustesDe(t).sonidos ?: com.aio.temas.SonidosTema.DelTema
            com.aio.ui.SonidosNavegacion.Ajustes(
                sonido = sonidos[estado.personalizacionDe(t).sonido.coerceIn(sonidos.indices)],
                volumen = motores.preferencias.sonidosVolumen,
                misArchivos = if (origen == com.aio.temas.SonidosTema.MisArchivos) motores.carpetaSonidos.toFile() else null,
                apagados = origen == com.aio.temas.SonidosTema.Apagados,
            )
        }
        onDispose { com.aio.ui.SonidosNavegacion.ajustes = null }
    }
    // Reglas de reproducción (PLAN-AIO.md): Cine, Juegos y Música. La música de fondo de los juegos se pausa según
    // «Se pausa sola cuando» de Configuración › Juegos.
    val reglas = remember {
        com.aio.reproduccion.ReglasReproduccion { m ->
            val p = motores.preferencias
            when (m) {
                com.aio.reproduccion.MotivoPausaFondo.Musica -> p.pausaMusica
                com.aio.reproduccion.MotivoPausaFondo.Cine -> p.pausaCine
                com.aio.reproduccion.MotivoPausaFondo.Juego -> p.pausaJuego
            }
        }
    }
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
                    aviso = {
                        estadoMusica.aviso = it
                        avisoDeMotor(avisos, com.aio.avisos.CategoriaAviso.Musica, it, com.aio.avisos.IconoAviso.Musica, com.aio.avisos.DestinoAviso.Musica, fueraDe(estado, Seccion.Musica))
                    },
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
                aviso = {
                    estadoCine.aviso = it
                    avisoDeMotor(avisos, com.aio.avisos.CategoriaAviso.Cine, it, com.aio.avisos.IconoAviso.Cine, com.aio.avisos.DestinoAviso.Cine, fueraDe(estado, Seccion.Cine))
                },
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
            if (ninguno) alcance.launch { reglas.alCerrarJuego() }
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
    // la hora y la bateria de verdad en la barra de arriba (la del control: AIO aún no la lee y no se muestra)
    val formatoHora = estado.generales.formatoHora
    val sistema by produceState(EstadoSistema(null, null, ""), formatoHora) {
        while (true) {
            val bateria = withContext(Dispatchers.IO) { com.aio.juegos.motor.SystemActions.stats().batteryPercent }
            value = EstadoSistema(null, bateria, com.aio.sistema.Hora.texto(formatoHora, java.time.LocalTime.now()))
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
        // detrás de un juego, del control solo pasa Vista + Menú (y Alt + Q, con el atajo global)
        despachador.paraAio = { !estado.persistir || estado.menuRapido != null || com.aio.menus.PrimerPlano.esDeAio() }
        despachador.menuRapidoFuera = { aparato ->
            if (estado.menuRapido != null) cerrarMenuRapido(true)
            else if (motores.preferencias.menuSobreJuegos && !estado.asistente) abrirMenuRapido(aparato)
        }
        onDispose { despachador.paraAio = { true }; despachador.menuRapidoFuera = null }
    }
    AtajoGlobalMenuRapido(estado.persistir && motores.preferencias.menuSobreJuegos && motores.biblioteca.abiertos.isNotEmpty(), despachador)
    AvisosDeAio(avisos, estado, motores, musica, cine, despachador.hayControl)
    // primer inicio y video de inicio: el asistente sale la primera vez; después, el video si está encendido
    var reproduccion by remember { mutableStateOf<ReproduccionVideo?>(null) }
    fun reproducirVideo(archivo: java.io.File) {
        val v = com.aio.video.VideoMpv(rutaLibmpv)
        if (v.disponible) reproduccion = ReproduccionVideo(archivo, v) else v.cerrar()
    }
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
        // 1440 de diseño = el ancho de la ventana (en Big Picture y en escritorio)
        val anchoPx = with(densidadOriginal) { maxWidth.toPx() }
        val escala = Density((anchoPx / AnchoDiseno).coerceAtLeast(0.5f), if (estado.generales.textoGrande) 1.15f else 1f)
        // «Modo Big Picture» (Configuración › Juegos › Menú rápido y Big Picture): al conectar un control, siempre o nunca
        val escritorio = !motores.preferencias.modoBigPicture.activo(despachador.hayControl)
        val acciones = AccionesBarra(
            alElegirSeccion = { estado.seccion = it; estado.encima = Encima.Nada },
            alAbrirConfiguracion = { estado.encima = if (estado.encima == Encima.Configuracion) Encima.Nada else Encima.Configuracion },
            alAbrirNotificaciones = { estado.centroAvisos = !estado.centroAvisos },
        )
        CompositionLocalProvider(
            LocalDensity provides escala,
            LocalAioTema provides AioTema(estado.acento),
            LocalDespachador provides despachador,
            LocalAccionesBarra provides acciones,
            LocalModoEscritorio provides escritorio,
            LocalFocoRaiz provides foco,
            com.aio.shell.LocalEstadoSistema provides sistema,
            com.aio.avisos.LocalAvisos provides avisos,
            com.aio.entrada.LocalControlesAio provides control,
            com.aio.teclado.LocalTeclado provides teclado,
            com.aio.ui.GlifosBotones.Local provides control.familiaDeBotones(),
        ) {
            ConEstiloBase {
                // atrás de todo: LB/RB cambian de sección y Menú abre Configuración
                ManejarEntrada { e ->
                    if (e.tipo != TipoEvento.Pulsar) return@ManejarEntrada false
                    // en el asistente y en el video de inicio, LB/RB y Menú no sacan de ahí
                    if (estado.asistente || reproduccion != null) return@ManejarEntrada false
                    when (e.boton) {
                        Boton.LB, Boton.RB -> {
                            val secciones = Seccion.entries
                            val i = secciones.indexOf(estado.seccion).coerceAtLeast(0)
                            val d = if (e.boton == Boton.LB) -1 else 1
                            estado.seccion = secciones[(i + d + secciones.size) % secciones.size]
                            true
                        }
                        Boton.Menu -> { estado.encima = Encima.Configuracion; true }
                        Boton.MenuRapido -> { if (estado.menuRapido == null) abrirMenuRapido(e.aparato) else cerrarMenuRapido(true); true }
                        Boton.Guia -> { estado.menuPrincipal = !estado.menuPrincipal; if (estado.menuPrincipal) estado.centroAvisos = false; true }
                        else -> false
                    }
                }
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
                            // un clic (o A) en una portada del Inicio abre la página del juego
                            CompositionLocalProvider(
                                LocalAbrirJuego provides { j -> j.id?.let { juegos.ficha = it } },
                                // una sugerencia del Inicio abre su página de Descubrir encima
                                com.aio.datos.LocalAbrirSugerencia provides { id -> juegos.descarga = id },
                            ) {
                                SeccionActual(estado, motores, juegos, cine, estadoCine, densidadOriginal, abrirEnlace, musica, estadoMusica)
                            }
                            CapasDeJuegos(motores, juegos, abrirEnlace)
                            // el mini reproductor de Música en las demás secciones
                            if (musica != null && estado.seccion != Seccion.Musica && (musica.ajustes.miniAlSalir || estadoMusica.miniPedido)) {
                                com.aio.musica.MiniReproductor(
                                    musica, estadoMusica, reglas.cinePausadoPorMusica, musica.ajustes.esquinaMini,
                                    alAbrirMusica = { estado.seccion = Seccion.Musica },
                                )
                            }
                        }
                        Encima.Configuracion -> PantallaConfiguracion(
                            estado, abrirEnlace, motores, cine, estadoCine, musica, rutaLibmpv, version, ::reproducirVideo,
                            alEditarMenuRapido = { abrirMenuRapido(despachador.aparato, edicion = true) },
                        )
                        Encima.Temas -> PantallaTemas(estado)
                        Encima.Editor -> PantallaEditor(estado)
                        Encima.AnimacionInicio -> PantallaAnimacionInicio(estado, motores)
                    }
                    // encima de todo: los avisos, el centro de notificaciones y el menú principal
                    PilaAvisosViva(estado, avisos)
                    if (estado.centroAvisos) CentroAvisosVivo(estado, juegos, avisos)
                    if (estado.menuPrincipal) MenuPrincipalVivo(
                        estado, motores, juegos, hayMusica = musica != null, hayCine = cine != null, enBigPicture = !escritorio,
                        sistema = sistemaMenu, alCerrarAio = alCerrarAio,
                    )
                    }
                }
                // el teclado en pantalla, encima de todo lo de AIO (menos del menú rápido, que es otra ventana)
                com.aio.teclado.TecladoPantalla(teclado)
                // el menú rápido: en su ventana (encima de lo que esté al frente) o, en las pruebas, dentro de AIO
                val apertura = estado.menuRapido
                if (apertura != null && enVideo == null && !estado.asistente) {
                    val menu: @Composable () -> Unit = {
                        MenuRapidoVivo(
                            apertura, estado, motores, musica, avisos, sistemaMenu, despachador.hayControl, !escritorio, alcance,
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
        Seccion.Inicio -> InicioActual(estado, motores, juegos, musica)
        Seccion.Juegos -> PantallaJuegos(estado, motores, juegos, abrirEnlace)
        // Cine con el diseño de AIO; lo que dibuja Nuvio (el reproductor) usa la densidad de la ventana
        Seccion.Cine -> if (cine != null) CompositionLocalProvider(com.aio.cine.LocalDensidadVentana provides densidadOriginal) {
            com.aio.cine.SeccionCine(cine, estadoCine, alSalir = { estado.seccion = Seccion.Inicio })
        } else ColumnaCss(Modifier.fillMaxSize()) {
            BarraSuperior(Seccion.Cine)
            Pendiente("Cine no está disponible en esta compilación.")
        }
        Seccion.Musica -> if (musica != null) com.aio.musica.SeccionMusica(
            musica, estadoMusica,
            alSalir = { estado.seccion = Seccion.Inicio },
            alAbrirAjustes = {
                estado.seccionAjustes = SeccionAjustes.Musica
                estado.entradaAjustes = 0
                estado.encima = Encima.Configuracion
            },
        ) else ColumnaCss(Modifier.fillMaxSize()) {
            BarraSuperior(Seccion.Musica)
            Pendiente("Música no está disponible en esta compilación.")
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

/** El Inicio: el tema puesto en el Inicio o, si no hay, el estilo elegido. Izquierda/derecha mueven el enfoque. */
@Composable
private fun InicioActual(estado: EstadoAio, motores: MotoresJuegos, juegos: EstadoJuegos, musica: com.aio.musica.MotorMusica?) {
    val motor = motores.biblioteca
    // como en la Biblioteca: sin ocultos ni juegos de tiendas apagadas, con las horas de Configuración › Juegos
    val p = motor.preferencias
    val todos = remember(motor.juegos, p?.tiendasApagadas, p?.appsComoJuegos, p?.horas) {
        motor.juegos.filter { !it.hidden && (p?.tiendaVisible(it) ?: true) }.map { it.aBiblioteca(p?.horas ?: com.aio.juegos.HorasJugadas.Combinar) }
    }
    val reales = todos.isNotEmpty()
    // de Juegos: la descarga que va y el catálogo de Descubrir (para «Para ti» y «Nuevo en tus fuentes»)
    val dl = motores.descargas
    val descarga = remember(dl.trabajos) { descargaReal(dl.trabajos) { dl.nombreJuego(it) } }
    val md = motores.descubrir
    val catalogo = remember(md.juegos, md.datos, md.precios, md.tipoCambio) {
        md.juegos.map { j -> com.aio.juegos.VistaCatalogo.tarjeta(j, md.datos[j.clave], md.precio(j.clave)) }
    }
    val paraTi = remember(catalogo, todos) { paraTiReal(catalogo, todos) }
    val nuevos = remember(catalogo) { catalogo.filter { it.portada != null }.sortedByDescending { it.agregado }.take(4) }
    // Música: la canción del reproductor (una vez por segundo, no cuatro) y lo último que abriste
    val ultimaCancion by remember(musica) { androidx.compose.runtime.derivedStateOf(androidx.compose.runtime.structuralEqualityPolicy()) { musica?.ahora?.let(::ultimaCancionReal) } }
    val estaSonando by remember(musica) { androidx.compose.runtime.derivedStateOf { musica?.ahora?.sonando == true } }
    val recientesMusica = musica?.vistaInicio()?.recientes.orEmpty()
    val columnaMusica = remember(ultimaCancion, estaSonando, recientesMusica) {
        musica?.ahora?.let { columnaMusicaReal(it, recientesMusica) } ?: emptyList()
    }
    val datos = remember(todos, descarga, paraTi, ultimaCancion, columnaMusica) {
        if (reales) datosInicioReales(todos, descarga, paraTi, ultimaCancion, columnaMusica) else Muestra.inicio
    }
    val panel = remember(todos, motor.sesiones, motor.amigos.amigos, motor.amigos.leida, descarga, nuevos) {
        if (reales) panelReal(todos, motor.sesiones, descarga, nuevos, motor.amigos.amigos, motor.amigos.leida) else MuestraPanel.panel
    }
    val carrusel = remember(todos) { if (reales) carruselReal(todos) else MuestraCarrusel.juegos }
    val tema = estado.temaInicio
    val total = when {
        tema == null && estado.estiloInicio == EstiloInicio.Carrusel -> carrusel.size
        else -> datos.recientes.size
    }
    ManejarEntrada { e ->
        if (!e.baja) return@ManejarEntrada false
        if (tema == null && estado.estiloInicio == EstiloInicio.Columnas) {
            val c = datos.columnas ?: return@ManejarEntrada false
            val filas = listOf(c.juegos, c.musica, c.cine).map { it.size }
            when (e.boton) {
                Boton.Izquierda -> estado.columnaInicio = (estado.columnaInicio - 1).coerceAtLeast(0)
                Boton.Derecha -> estado.columnaInicio = (estado.columnaInicio + 1).coerceAtMost(2)
                Boton.Arriba -> estado.enfocadoInicio = (estado.enfocadoInicio - 1).coerceAtLeast(0)
                Boton.Abajo -> estado.enfocadoInicio = (estado.enfocadoInicio + 1).coerceAtMost(filas[estado.columnaInicio] - 1)
                else -> return@ManejarEntrada false
            }
            estado.enfocadoInicio = estado.enfocadoInicio.coerceAtMost(filas[estado.columnaInicio] - 1)
            return@ManejarEntrada true
        }
        when (e.boton) {
            Boton.Izquierda -> { estado.enfocadoInicio = (estado.enfocadoInicio - 1).coerceAtLeast(0); true }
            Boton.Derecha -> { estado.enfocadoInicio = (estado.enfocadoInicio + 1).coerceAtMost(total - 1); true }
            // A: la página del juego enfocado
            Boton.A -> {
                if (e.tipo != TipoEvento.Pulsar) return@ManejarEntrada true
                val f = estado.enfocadoInicio.coerceIn(0, (total - 1).coerceAtLeast(0))
                val id = if (tema == null && estado.estiloInicio == EstiloInicio.Carrusel) carrusel.getOrNull(f)?.id
                else if (tema == null && estado.estiloInicio == EstiloInicio.Mosaico) datos.recientes.firstOrNull()?.id
                else datos.recientes.getOrNull(f)?.id
                id?.let { juegos.ficha = it }
                true
            }
            else -> false
        }
    }
    val f = estado.enfocadoInicio.coerceIn(0, (total - 1).coerceAtLeast(0))
    when {
        tema != null -> InicioMiniEnPantalla(tema)
        else -> when (estado.estiloInicio) {
            EstiloInicio.Consola -> InicioConsola(datos, enfocado = f)
            EstiloInicio.Escritorio -> InicioEscritorio(datos, enfocado = f)
            EstiloInicio.Mosaico -> InicioMosaico(datos)
            EstiloInicio.Panel -> InicioPanel(panel)
            EstiloInicio.Carrusel -> InicioCarrusel(datos, carrusel, f, MuestraCarrusel.filtros)
            EstiloInicio.Minimal -> InicioMinimal(datos, enfocado = f)
            EstiloInicio.Columnas -> InicioColumnas(datos, columna = estado.columnaInicio, renglon = estado.enfocadoInicio)
        }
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
                estado.seccionAjustes == SeccionAjustes.General && estado.entradaAjustes in 5..7 -> PaginaControlesDeGeneral(estado)
                estado.seccionAjustes == SeccionAjustes.Musica && musica != null -> com.aio.musica.PaginaAjustesMusica(musica, estado.entradaAjustes)
                estado.seccionAjustes == SeccionAjustes.General && estado.entradaAjustes == 11 ->
                    CompositionLocalProvider(com.aio.configuracion.LocalUsosDeClaves provides usosDeClaves(cine)) {
                        PaginaClavesViva(abrirEnlace, estado.claveAbierta ?: com.aio.configuracion.ServicioClave.SteamGridDB) {
                            cine?.ponerClaves(clavesDeCine())
                        }
                    }
                estado.seccionAjustes == SeccionAjustes.Juegos && estado.entradaAjustes == 0 -> PaginaBibliotecaPortadas(motores.preferencias)
                estado.seccionAjustes == SeccionAjustes.Juegos && estado.entradaAjustes == 1 -> PaginaTiendasViva(estado, motores)
                estado.seccionAjustes == SeccionAjustes.Juegos && estado.entradaAjustes == 3 -> PaginaSonidosViva(estado, motores)
                estado.seccionAjustes == SeccionAjustes.Juegos && estado.entradaAjustes == 5 -> com.aio.configuracion.PaginaMenuRapido(
                    motores.preferencias, enBigPicture = !com.aio.shell.LocalModoEscritorio.current,
                    accesos = com.aio.menus.leerAccesos(motores.preferencias.menuRapido).size,
                    alEditarAccesos = alEditarMenuRapido,
                    alRestablecer = { motores.preferencias.menuRapido = "" },
                )
                estado.seccionAjustes == SeccionAjustes.General && estado.entradaAjustes == 8 -> PaginaNotificacionesViva(estado)
                estado.seccionAjustes == SeccionAjustes.Juegos && estado.entradaAjustes == 6 -> PaginaRendimientoViva(motores)
                estado.seccionAjustes == SeccionAjustes.Juegos && estado.entradaAjustes == 7 ->
                    com.aio.configuracion.PaginaEstadisticasCalificaciones(
                        motores.preferencias,
                        conOpenCritic = remember(estado.entradaAjustes) { clavesPuestas() }.contains(com.aio.configuracion.ServicioClave.OpenCritic),
                        acciones = com.aio.configuracion.AccionesMasJuegos(alAbrirClave = { abrirClave(estado, it) }),
                    )
                estado.seccionAjustes == SeccionAjustes.Juegos && estado.entradaAjustes == 4 -> PaginaFuentesViva(estado, motores)
                estado.seccionAjustes == SeccionAjustes.Juegos && estado.entradaAjustes == 2 -> PaginaTemaDelInicio(
                    estado,
                    alVerTemas = { estado.encima = Encima.Temas },
                    alEditar = { estado.encima = Encima.Editor },
                )
                else -> Texto(
                    "Esta parte de Configuración llega en un próximo bloque.",
                    texto(14.sp, color = AioColores.Apagado), Modifier.padding(start = 4.dp, top = 8.dp),
                )
            }
        }
    }
}

/** Los 12 temas en pantalla completa: elegir una tarjeta pone ese tema; B regresa a Configuración. */
@Composable
private fun PantallaTemas(estado: EstadoAio) {
    val mapa = rememberMapaEnfoque()
    ManejarMapa(mapa) { e ->
        if (e.tipo == TipoEvento.Pulsar && e.boton == Boton.B) { estado.encima = Encima.Configuracion; true } else false
    }
    CompositionLocalProvider(LocalMapaEnfoque provides mapa) {
        PaginaTemas(
            estado.ajustesDe(estado.temaElegido),
            Modifier.fillMaxSize(),
            alElegir = { estado.elegirTema(it) },
            alCambiarAjustes = { estado.cambiarAjustesTema(estado.temaElegido, it) },
        )
    }
}

/** El editor del tema elegido. Guardar lo guarda y regresa; cancelar regresa sin guardar. */
@Composable
private fun PantallaEditor(estado: EstadoAio) {
    val t = estado.temaElegido
    val editor = remember(t) { EstadoEditorTema(estado.personalizacionDe(t)) }
    fun salir() { estado.encima = Encima.Configuracion }
    EditorTema(
        editor,
        nombre = "${t.nombre} (mi versión)",
        alCambiarTema = { estado.encima = Encima.Temas },
        alGuardar = { estado.personalizaciones[t] = editor.guardada; estado.guardar(); salir() },
        alCancelar = { salir() },
    )
}

/** Sonidos, música y animaciones con lo de verdad: el sonido y la animación de Jugar son los del tema que usas. */
@Composable
private fun PaginaSonidosViva(estado: EstadoAio, motores: MotoresJuegos) {
    val t = estado.temaInicio ?: estado.temaElegido
    val p = estado.personalizacionDe(t)
    val sonidos = com.aio.temas.OpcionesEditor.SonidosNavegar
    val animaciones = com.aio.temas.OpcionesEditor.AnimacionesJugar
    fun cambiar(nueva: com.aio.temas.PersonalizacionTema) {
        estado.personalizaciones[t] = nueva
        estado.guardar()
    }
    PaginaSonidos(
        motores.preferencias,
        sonidoTema = sonidos[p.sonido.coerceIn(sonidos.indices)],
        animacionJugar = animaciones[p.animacion.coerceIn(animaciones.indices)],
        carpetaSonidos = motores.carpetaSonidos.toString(),
        animacionInicio = com.aio.juegos.AnimacionesInicio.first { it.n == motores.preferencias.animacionInicio }.nombre,
        acciones = com.aio.configuracion.AccionesAjustesJuegos(
            alSonidoTema = { cambiar(p.copy(sonido = (p.sonido + 1) % sonidos.size)) },
            alAnimacionJugar = { cambiar(p.copy(animacion = (p.animacion + 1) % animaciones.size)) },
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
    com.aio.configuracion.PaginaRendimiento(
        p, textoAtajo(p.atajoLossless), capturando,
        com.aio.configuracion.AccionesMasJuegos(alCambiarAtajo = capturar),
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
        Triple("Datos de AIO", "Ajustes, temas y lo que AIO guarda", com.aio.datos.Rutas.datos.toPath()),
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

/** Un aviso de un motor («No se pudo bajar «x»: error» → título y detalle) para el centro de notificaciones. */
private fun avisoDeMotor(
    avisos: com.aio.avisos.ServicioAvisos, cat: com.aio.avisos.CategoriaAviso, texto: String, icono: com.aio.avisos.IconoAviso,
    destino: com.aio.avisos.DestinoAviso, emergente: Boolean,
) {
    val i = texto.indexOf(": ")
    val (titulo, detalle) = if (i in 1 until texto.length - 2) texto.substring(0, i) to texto.substring(i + 2) else texto to ""
    avisos.mandar(cat, titulo, detalle, icono, abrir = destino, emergente = emergente)
}

/** No se está viendo esa sección (su propio aviso no se ve: el de AIO sí debe salir). */
private fun fueraDe(estado: EstadoAio, s: Seccion) = estado.seccion != s || estado.encima != Encima.Nada

/** La ventana de AIO (la que se llama «AIO»; si no, la primera ventana visible). */
private fun ventanaAio(): java.awt.Frame? =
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
