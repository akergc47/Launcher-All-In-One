package com.aio.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.aio.avisos.CategoriaAviso
import com.aio.avisos.CentroNotificaciones
import com.aio.avisos.DestinoAviso
import com.aio.avisos.EstiloCapa
import com.aio.avisos.IconoAviso
import com.aio.avisos.PilaAvisos
import com.aio.avisos.ServicioAvisos
import com.aio.configuracion.AjustesApariencia
import com.aio.configuracion.CapaConEfecto
import com.aio.configuracion.SeccionAjustes
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.ManejarMapa
import com.aio.entrada.TipoEvento
import com.aio.entrada.rememberMapaEnfoque
import com.aio.juegos.EstadoJuegos
import com.aio.juegos.PestanaJuegos
import com.aio.juegos.motor.DownloadState
import com.aio.menus.AccionEnergia
import com.aio.menus.AccionesMenuRapido
import com.aio.menus.CabeceraMenu
import com.aio.menus.ContenidoPanel
import com.aio.menus.Deslizador
import com.aio.menus.EntradaPrincipal
import com.aio.menus.EstadoAudio
import com.aio.menus.EstadoMenuPrincipal
import com.aio.menus.EstadoMenuRapido
import com.aio.menus.FuncionMenu
import com.aio.menus.JuegoMenu
import com.aio.menus.ManejarMenuPrincipal
import com.aio.menus.ManejarMenuRapido
import com.aio.menus.MenuPrincipal
import com.aio.menus.ModoPantalla
import com.aio.menus.MusicaMenu
import com.aio.menus.OpcionPanel
import com.aio.menus.PanelMenuRapido
import com.aio.menus.PerfilMenu
import com.aio.menus.Rendimiento
import com.aio.menus.SistemaMenu
import com.aio.menus.escribirAccesos
import com.aio.menus.leerAccesos
import com.aio.shell.Seccion
import com.aio.ui.AioIconos
import com.aio.ui.CajaCss
import com.aio.ui.absolutoCss
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * Los menús y los avisos con lo de verdad: el menú rápido (encima de AIO o de un juego, en su propia ventana), el menú
 * principal (Guía), el centro de notificaciones y los avisos que mandan Juegos, Música y Cine.
 */

/** El menú rápido está abierto. [previa]: la ventana que estaba al frente (para devolverle el foco al cerrar). */
internal class AperturaMenuRapido(val edicion: Boolean, val previa: Long?, val conControl: Boolean)

/** El efecto de una capa según Apariencia y efectos («Se aplica a»: si no, sólida). */
internal fun estiloCapa(a: AjustesApariencia, capa: CapaConEfecto): EstiloCapa =
    if (capa in a.aplicaA) EstiloCapa(a.efecto, a.nivel, a.tinte) else EstiloCapa(com.aio.ui.EfectoCapas.Solido)

private val LocaleMx = Locale.forLanguageTag("es-MX")

/** «Sesión: 1 h 12 min». */
internal fun textoSesion(ms: Long): String {
    val min = (ms / 60_000).coerceAtLeast(0)
    return if (min >= 60) "Sesión: ${min / 60} h ${min % 60} min" else "Sesión: $min min"
}

/**
 * El menú rápido con lo de verdad. [sistema]: Windows (volumen, brillo, radios…). [alCerrar]: true devuelve el foco a la
 * ventana que estaba al frente (el juego). [alIrAAio]: cierra el menú, trae AIO al frente y hace lo pedido. [alcance]:
 * para lo que sigue después de cerrar el menú (la captura, el atajo de Lossless Scaling).
 */
@Composable
internal fun MenuRapidoVivo(
    apertura: AperturaMenuRapido,
    estado: EstadoAio,
    motores: MotoresJuegos,
    musica: com.aio.musica.MotorMusica?,
    avisos: ServicioAvisos,
    sistema: SistemaMenu,
    hayControl: Boolean,
    alcance: CoroutineScope,
    alCerrar: (devolverFoco: Boolean) -> Unit,
    alIrAAio: (() -> Unit) -> Unit,
) {
    val p = motores.preferencias
    val menu = remember(apertura) {
        EstadoMenuRapido(leerAccesos(p.menuRapido)).also { m ->
            m.edicion = apertura.edicion
            if (apertura.conControl) m.mapa.enfocado = m.accesos.firstOrNull()?.let { "f:${it.name}" }
        }
    }
    // lo del sistema, cada cosa por su lado (las radios tardan más que el volumen)
    var audio by remember { mutableStateOf<EstadoAudio?>(null) }
    var audioLeido by remember { mutableStateOf(false) }
    var brillo by remember { mutableStateOf<Int?>(null) }
    var brilloLeido by remember { mutableStateOf(false) }
    var radios by remember { mutableStateOf<Map<String, Boolean>?>(null) }
    var rendimiento by remember { mutableStateOf<Rendimiento?>(null) }
    var fps by remember { mutableStateOf<String?>(null) }
    var todasSalidas by remember { mutableStateOf(false) }
    LaunchedEffect(apertura) { audio = withContext(Dispatchers.IO) { sistema.audio() }; audioLeido = true }
    LaunchedEffect(apertura) { brillo = withContext(Dispatchers.IO) { sistema.brillo() }; brilloLeido = true }
    LaunchedEffect(apertura) { radios = withContext(Dispatchers.IO) { sistema.radios() } }
    LaunchedEffect(apertura) {
        while (true) {
            rendimiento = withContext(Dispatchers.IO) { sistema.rendimiento() }
            fps = withContext(Dispatchers.IO) { sistema.fps() }
            delay(1500)
        }
    }
    fun enSegundoPlano(bloque: suspend () -> Unit) { alcance.launch { bloque() } }
    fun aviso(titulo: String, detalle: String = "", icono: IconoAviso = IconoAviso.Info, alerta: Boolean = false, cat: CategoriaAviso = CategoriaAviso.Sistema) =
        avisos.mandar(cat, titulo, detalle, icono, alerta)

    // el juego abierto (el que empezó al último) y la canción
    val b = motores.biblioteca
    val abierto = b.abiertos.mapNotNull { id -> b.juego(id)?.let { it to (b.inicioDe(id) ?: 0L) } }.maxByOrNull { it.second }
    val juego = abierto?.let { (g, inicio) ->
        JuegoMenu(g.id, g.title, textoSesion(if (inicio > 0) System.currentTimeMillis() - inicio else 0), com.aio.juegos.colorDe(g.id), g.artwork.cover?.location)
    }
    val ahora = musica?.ahora
    val cancion = ahora?.actual?.let { c ->
        MusicaMenu(c.titulo, c.artistas.joinToString(", ") { it.nombre }, ahora.sonando, com.aio.juegos.colorDe(c.id), c.portada)
    }
    val hora = com.aio.sistema.Hora.texto(estado.generales.formatoHora, LocalTime.now()).substringBefore(' ')
    val fecha = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", LocaleMx))
    val cabecera = CabeceraMenu(hora, fecha, rendimiento?.bateria?.let { "Batería $it %" }, hayControl, juego, cancion)

    // lo que dice cada acceso y cuáles van encendidos
    menu.etiquetaDe = { f ->
        when (f) {
            FuncionMenu.Volumen -> audio?.let { if (it.silencio) "Silencio" else "Volumen ${it.volumen} %" }
            FuncionMenu.Brillo -> brillo?.let { "Brillo $it %" }
            FuncionMenu.Fps -> fps?.substringBefore(" ·")
            else -> null
        }
    }
    menu.activoDe = { f ->
        when (f) {
            FuncionMenu.Wifi -> radios?.get("WiFi") == true
            FuncionMenu.Bluetooth -> radios?.get("Bluetooth") == true
            else -> false
        }
    }

    fun info(t: String) = ContenidoPanel(listOf(OpcionPanel("info", t, apagada = true)))
    // el volumen y el brillo con ←/→ mantenidos cambian muchas veces por segundo: Windows recibe solo el último valor
    val escribirVolumen = remember(apertura) {
        com.aio.menus.UltimoValor<Int>(alcance) { v -> withContext(Dispatchers.IO) { sistema.ponerVolumen(v) } }
    }
    val escribirBrillo = remember(apertura) {
        com.aio.menus.UltimoValor<Int>(alcance) { v -> withContext(Dispatchers.IO) { sistema.ponerBrillo(v) } }
    }
    fun ponerVolumen(v: Int) {
        // cambiar el volumen con la PC en silencio la saca del silencio (una sola vez)
        if (audio?.silencio == true) enSegundoPlano { withContext(Dispatchers.IO) { sistema.ponerSilencio(false) } }
        audio = audio?.copy(volumen = v, silencio = false)
        escribirVolumen.poner(v)
    }
    fun alternarRadio(tipo: String) {
        val r = radios ?: return
        val encendida = r[tipo] ?: return
        radios = r + (tipo to !encendida)
        enSegundoPlano {
            val ok = withContext(Dispatchers.IO) { sistema.ponerRadio(tipo, !encendida) }
            radios = withContext(Dispatchers.IO) { sistema.radios() }
            if (!ok) aviso("No se pudo cambiar ${if (tipo == "WiFi") "el Wi‑Fi" else "el Bluetooth"}", "Windows no lo dejó cambiar desde AIO", IconoAviso.Error, alerta = true)
        }
    }
    val panel: ContenidoPanel? = when (menu.abierto) {
        FuncionMenu.Volumen -> audio?.let { a ->
            ContenidoPanel(
                listOf(OpcionPanel("silencio", "Silenciar", AioIconos.VolumenBajo, elegida = a.silencio) {
                    audio = a.copy(silencio = !a.silencio)
                    enSegundoPlano { withContext(Dispatchers.IO) { sistema.ponerSilencio(!a.silencio) } }
                }),
                deslizador = Deslizador(a.volumen, AioIconos.Volumen, ::ponerVolumen),
            )
        } ?: info(if (audioLeido) "No se pudo leer el volumen de Windows." else "Leyendo el volumen…")
        FuncionMenu.SalidaAudio -> audio?.let { a ->
            val todas = a.salidas.map { s ->
                OpcionPanel("salida:${s.id}", s.nombre, AioIconos.Audifonos, elegida = s.id == a.actual) {
                    audio = a.copy(actual = s.id)
                    enSegundoPlano {
                        if (!withContext(Dispatchers.IO) { sistema.elegirSalida(s.id) }) aviso("No se pudo cambiar la salida de audio", s.nombre, IconoAviso.Error, alerta = true)
                        audio = withContext(Dispatchers.IO) { sistema.audio() } ?: audio
                    }
                }
            }
            val visibles = if (todasSalidas) todas else todas.take(3)
            val faltan = todas.size - visibles.size
            ContenidoPanel(
                visibles.ifEmpty { listOf(OpcionPanel("info", "Windows no tiene salidas de audio activas.", apagada = true)) },
                mas = if (faltan > 0) OpcionPanel("mas", "+ $faltan ${if (faltan == 1) "salida más" else "salidas más"}") { todasSalidas = true } else null,
            )
        } ?: info(if (audioLeido) "No se pudieron leer las salidas de audio." else "Leyendo las salidas de audio…")
        FuncionMenu.Brillo -> brillo?.let { v ->
            ContenidoPanel(emptyList(), deslizador = Deslizador(v, AioIconos.Brillo) { n ->
                brillo = n
                escribirBrillo.poner(n)
            })
        } ?: info(if (brilloLeido) "Esta pantalla no deja cambiar el brillo desde Windows (los monitores de escritorio casi nunca)." else "Leyendo el brillo…")
        FuncionMenu.Wifi -> info(if (radios == null) "Leyendo el Wi‑Fi…" else "Esta PC no tiene Wi‑Fi o Windows no deja cambiarlo desde AIO.")
        FuncionMenu.Bluetooth -> info(if (radios == null) "Leyendo el Bluetooth…" else "Esta PC no tiene Bluetooth o Windows no deja cambiarlo desde AIO.")
        FuncionMenu.Pantalla -> ContenidoPanel(ModoPantalla.entries.map { m ->
            OpcionPanel("pantalla:${m.name}", m.nombre, AioIconos.Monitor) {
                enSegundoPlano {
                    if (withContext(Dispatchers.IO) { sistema.pantalla(m) }) aviso("Pantalla: ${m.nombre}")
                    else aviso("No se pudo cambiar la pantalla", m.nombre, IconoAviso.Error, alerta = true)
                }
            }
        })
        FuncionMenu.Rendimiento -> rendimiento?.let { r ->
            ContenidoPanel(listOfNotNull(
                OpcionPanel("cpu", "Procesador: ${r.cpu?.let { "$it %" } ?: "—"}", AioIconos.Procesador, apagada = true),
                OpcionPanel("ram", "Memoria: ${"%.1f".format(LocaleMx, r.ramUsada)} de ${"%.1f".format(LocaleMx, r.ramTotal)} GB", AioIconos.Grafica, apagada = true),
                r.bateria?.let { OpcionPanel("bat", "Batería: $it %${if (r.cargando == true) " · cargando" else ""}", AioIconos.BateriaPc, apagada = true) },
            ))
        } ?: info("Leyendo…")
        FuncionMenu.Fps -> info(fps ?: "Sin FPS: AIO los lee de RivaTuner Statistics Server (viene con MSI Afterburner) mientras está abierto.")
        FuncionMenu.Avisos -> ContenidoPanel(
            avisos.historial.take(3).map { a -> OpcionPanel("aviso:${a.id}", "${a.titulo} · ${avisos.hace(a)}", AioIconos.Campana, apagada = true) }
                .ifEmpty { listOf(OpcionPanel("ninguno", "No hay avisos en esta sesión.", apagada = true)) } +
                OpcionPanel("emergentes", "Avisos emergentes", AioIconos.Campana, elegida = avisos.ajustes.emergentes) {
                    avisos.ajustes.emergentes = !avisos.ajustes.emergentes
                    estado.guardar()
                } +
                OpcionPanel("todos", "Ver todos en AIO", AioIconos.FlechaDerecha) { alIrAAio { estado.centroAvisos = true } },
        )
        FuncionMenu.Energia -> ContenidoPanel(AccionEnergia.entries.map { a ->
            val clave = "e:${a.name}"
            OpcionPanel(clave, if (menu.confirmar == clave) "${a.confirmar} Elige otra vez" else a.nombre, a.icono(), elegida = menu.confirmar == clave) {
                if (menu.confirmar != clave) menu.confirmar = clave
                else {
                    menu.confirmar = null
                    alCerrar(false)
                    enSegundoPlano { withContext(Dispatchers.IO) { sistema.energia(a) } }
                }
            }
        })
        else -> null
    }

    fun elegir(f: FuncionMenu) {
        menu.confirmar = null
        when (f) {
            FuncionMenu.Volumen, FuncionMenu.SalidaAudio, FuncionMenu.Brillo, FuncionMenu.Pantalla, FuncionMenu.Rendimiento,
            FuncionMenu.Fps, FuncionMenu.Avisos, FuncionMenu.Energia -> menu.abierto = if (menu.abierto == f) null else f
            FuncionMenu.Wifi, FuncionMenu.Bluetooth -> {
                val tipo = if (f == FuncionMenu.Wifi) "WiFi" else "Bluetooth"
                if (radios?.containsKey(tipo) == true) { menu.abierto = null; alternarRadio(tipo) }
                else menu.abierto = if (menu.abierto == f) null else f
            }
            FuncionMenu.Proyectar -> { alCerrar(false); enSegundoPlano { withContext(Dispatchers.IO) { sistema.proyectar() } } }
            FuncionMenu.Captura -> {
                alCerrar(true)
                enSegundoPlano {
                    delay(450) // que el menú ya no salga en la foto
                    val archivo = withContext(Dispatchers.IO) { sistema.captura() }
                    if (archivo != null) aviso("Captura guardada", archivo.parent ?: "", IconoAviso.Captura)
                    else aviso("No se pudo guardar la captura", "", IconoAviso.Error, alerta = true)
                }
            }
            FuncionMenu.Teclado -> {
                alCerrar(true)
                enSegundoPlano { delay(250); if (!withContext(Dispatchers.IO) { sistema.teclado() }) aviso("No se pudo abrir el teclado de Windows", "", IconoAviso.Error, alerta = true) }
            }
            FuncionMenu.Lupa -> {
                alCerrar(true)
                enSegundoPlano { delay(250); if (!withContext(Dispatchers.IO) { sistema.lupa() }) aviso("No se pudo abrir la Lupa de Windows", "", IconoAviso.Error, alerta = true) }
            }
            FuncionMenu.Grabar -> {
                alCerrar(true)
                enSegundoPlano {
                    delay(400)
                    if (withContext(Dispatchers.IO) { sistema.grabar() }) aviso("Se pidió grabar lo último a la Barra de juegos", "Solo graba si tienes activado «Grabar lo que pasó» en Windows", IconoAviso.Captura)
                    else aviso("No se pudo pedir la grabación", "", IconoAviso.Error, alerta = true)
                }
            }
            FuncionMenu.Lossless -> {
                alCerrar(true)
                enSegundoPlano {
                    delay(400)
                    val error = com.aio.reproduccion.LosslessScaling.asegurarAbierto()
                        ?: if (withContext(Dispatchers.IO) { com.aio.reproduccion.LosslessScaling.enviarAtajo(p.atajoLossless) }) null else com.aio.reproduccion.LosslessScaling.SinAtajo
                    if (error != null) aviso("Lossless Scaling", error, IconoAviso.Error, alerta = true, cat = CategoriaAviso.Juegos)
                }
            }
            FuncionMenu.Musica -> alIrAAio { estado.seccion = Seccion.Musica; estado.encima = Encima.Nada }
        }
    }

    val acciones = AccionesMenuRapido(
        alElegir = ::elegir,
        alVolverAlJuego = { juego?.let { alCerrar(false); b.enfocar(it.id) } },
        alCerrarJuego = {
            if (menu.confirmar != "cerrarJuego") menu.confirmar = "cerrarJuego"
            else { menu.confirmar = null; juego?.let { b.cerrar(it.id) }; alCerrar(false) }
        },
        alPausarMusica = { musica?.alternarPausa() },
        alSiguienteCancion = { musica?.siguiente() },
        alEditar = { menu.edicion = true; menu.abierto = null; menu.levantado = null; menu.confirmar = null },
        alTerminarEdicion = {
            p.menuRapido = escribirAccesos(menu.accesos)
            menu.edicion = false
            menu.levantado = null
        },
    )
    ManejarMenuRapido(menu, panel, acciones) { alCerrar(true) }
    PanelMenuRapido(menu, cabecera, panel, estiloCapa(estado.apariencia, CapaConEfecto.MenuRapido), Modifier.fillMaxSize(), acciones)
}

/**
 * El menú rápido en su propia ventana: transparente, sin bordes y siempre encima, pegada a la derecha de la pantalla
 * principal (440 + 24 de ancho en la escala de su ilustración, 1600 × 900). Toma el foco al abrirse; si pierdes el foco
 * (clic en el juego), se cierra.
 */
@Composable
internal fun VentanaMenuRapido(despachador: Despachador, alPedirCerrar: () -> Unit, contenido: @Composable () -> Unit) {
    val pantalla = remember {
        runCatching { java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.defaultConfiguration.bounds }.getOrNull()
            ?: java.awt.Rectangle(0, 0, 1600, 900)
    }
    val factor = pantalla.width / 1600f
    val ancho = (440 + 24) * factor
    val escalaLetras = LocalDensity.current.fontScale
    val estadoVentana = androidx.compose.ui.window.rememberWindowState(
        position = androidx.compose.ui.window.WindowPosition((pantalla.x + pantalla.width - ancho).dp, pantalla.y.dp),
        size = DpSize(ancho.dp, pantalla.height.dp),
    )
    val cerrar by androidx.compose.runtime.rememberUpdatedState(alPedirCerrar)
    androidx.compose.ui.window.Window(
        onCloseRequest = { cerrar() },
        state = estadoVentana,
        title = "AIO · Menú rápido",
        undecorated = true,
        transparent = true,
        resizable = false,
        alwaysOnTop = true,
        onKeyEvent = { despachador.tecla(it) },
    ) {
        val abiertoEn = remember { System.currentTimeMillis() }
        LaunchedEffect(window) {
            window.toFront()
            runCatching { com.aio.juegos.motor.SystemActions.focusAwtWindow(window) }
            window.requestFocus()
        }
        DisposableEffect(window) {
            val oyente = object : java.awt.event.WindowAdapter() {
                override fun windowLostFocus(e: java.awt.event.WindowEvent?) {
                    // un clic en el juego (o en otra ventana) cierra el menú; no justo al abrir
                    if (System.currentTimeMillis() - abiertoEn > 800) cerrar()
                }
            }
            window.addWindowFocusListener(oyente)
            onDispose { window.removeWindowFocusListener(oyente) }
        }
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density * factor, escalaLetras)) {
            CajaCss(Modifier.fillMaxSize().padding(12.dp)) { contenido() }
        }
    }
}

/** Dónde estás, como la clave de su entrada del menú lateral (lleva la marca del color principal). */
internal fun entradaActual(estado: EstadoAio, juegos: EstadoJuegos): String = when {
    estado.encima == Encima.Configuracion || estado.encima == Encima.AnimacionInicio -> "configuracion"
    estado.centroAvisos -> "notificaciones"
    else -> when (estado.seccion) {
        Seccion.Inicio -> "inicio"
        Seccion.Juegos -> when (juegos.pestana) {
            PestanaJuegos.Descubrir -> "descubrir"
            PestanaJuegos.Descargas -> "descargas"
            else -> "biblioteca"
        }
        Seccion.Musica -> "musica"
        Seccion.Cine -> "cine"
    }
}

/**
 * El menú lateral (Guía, Menú, la tecla Inicio o el acceso de abajo a la izquierda) con lo de verdad: las secciones,
 * Buscar (en tu biblioteca, en Descubrir, en Música o en Cine), Notificaciones, Configuración, Controles y Energía,
 * con la hora y la batería abajo. Abre con el enfoque en donde estás.
 */
@Composable
internal fun MenuPrincipalVivo(
    estado: EstadoAio,
    motores: MotoresJuegos,
    juegos: EstadoJuegos,
    avisos: ServicioAvisos,
    hayMusica: Boolean,
    hayCine: Boolean,
    sistema: SistemaMenu,
    estadoSistema: com.aio.menus.EstadoSistema,
    /** Música › Buscar y Cine › Buscar (null: esa sección no está). */
    alBuscarMusica: (() -> Unit)?,
    alBuscarCine: (() -> Unit)?,
    alCerrarAio: (() -> Unit)?,
) {
    fun cerrar() { estado.menuPrincipal = false }
    fun ir(s: Seccion, pestana: PestanaJuegos? = null) {
        estado.seccion = s
        estado.encima = Encima.Nada
        estado.centroAvisos = false
        if (pestana != null) { juegos.ficha = null; juegos.descarga = null; juegos.pestana = pestana }
        cerrar()
    }
    val actual = remember { entradaActual(estado, juegos) }
    val entradas = buildList {
        add(EntradaPrincipal("inicio", "Inicio", { AioIconos.Inicio }) { ir(Seccion.Inicio) })
        add(EntradaPrincipal("biblioteca", "Biblioteca", { AioIconos.Biblioteca }) { ir(Seccion.Juegos, PestanaJuegos.Biblioteca) })
        add(EntradaPrincipal("descubrir", "Descubrir", { AioIconos.Destello }) { ir(Seccion.Juegos, PestanaJuegos.Descubrir) })
        add(EntradaPrincipal("descargas", "Descargas", { AioIconos.Descargar }) { ir(Seccion.Juegos, PestanaJuegos.Descargas) })
        if (hayMusica) add(EntradaPrincipal("musica", "Música", { AioIconos.Musica }) { ir(Seccion.Musica) })
        if (hayCine) add(EntradaPrincipal("cine", "Cine", { AioIconos.Cine }) { ir(Seccion.Cine) })
        add(EntradaPrincipal(
            "buscar", "Buscar", { AioIconos.Buscar },
            sub = buildList {
                add(EntradaPrincipal("b:biblioteca", "En tu biblioteca de juegos", { AioIconos.Biblioteca }) {
                    ir(Seccion.Juegos, PestanaJuegos.Biblioteca); juegos.pedirBusqueda = true
                })
                add(EntradaPrincipal("b:descubrir", "En Descubrir (tus fuentes)", { AioIconos.Destello }) {
                    ir(Seccion.Juegos, PestanaJuegos.Descubrir); juegos.pedirBusqueda = true
                })
                if (alBuscarMusica != null) add(EntradaPrincipal("b:musica", "En Música", { AioIconos.Musica }) { ir(Seccion.Musica); alBuscarMusica() })
                if (alBuscarCine != null) add(EntradaPrincipal("b:cine", "En Cine", { AioIconos.Cine }) { ir(Seccion.Cine); alBuscarCine() })
            },
        ))
        add(EntradaPrincipal("notificaciones", "Notificaciones", { AioIconos.Campana }, insignia = avisos.sinLeer) {
            estado.centroAvisos = true
            cerrar()
        })
        add(EntradaPrincipal(
            "configuracion", "Configuración", { AioIconos.Engrane },
            sub = SeccionAjustes.entries.filter { (it != SeccionAjustes.Musica || hayMusica) && (it != SeccionAjustes.Cine || hayCine) }.map { s ->
                EntradaPrincipal("cfg:${s.name}", s.nombre, s.icono) {
                    estado.seccionAjustes = s
                    estado.entradaAjustes = 0
                    estado.encima = Encima.Configuracion
                    estado.centroAvisos = false
                    cerrar()
                }
            },
        ))
        add(EntradaPrincipal("controles", "Controles", { AioIconos.Juegos }) {
            estado.seccionAjustes = SeccionAjustes.General
            estado.entradaAjustes = SeccionAjustes.General.menu.indexOfFirst { it.nombre == "Controles" }
            estado.encima = Encima.Configuracion
            estado.centroAvisos = false
            cerrar()
        })
        add(EntradaPrincipal(
            "energia", "Energía", { AioIconos.Apagar },
            sub = buildList {
                for (a in AccionEnergia.entries) add(EntradaPrincipal("e:${a.name}", a.nombre, a.icono, confirmar = a.confirmar) {
                    cerrar()
                    Thread { sistema.energia(a) }.apply { isDaemon = true }.start()
                })
                if (alCerrarAio != null) add(EntradaPrincipal("salir", "Cerrar AIO", { AioIconos.Cerrar }, confirmar = "¿Cerrar AIO?") { alCerrarAio() })
            },
        ))
    }
    val menu = remember { EstadoMenuPrincipal().apply { foco = entradas.indexOfFirst { it.clave == actual }.coerceAtLeast(0) } }
    val perfil by produceState(PerfilMenu(nombreUsuario(), "", false)) {
        val red = withContext(Dispatchers.IO) { hayRed() }
        value = PerfilMenu(nombreUsuario(), if (red) "En línea" else "Sin conexión", red)
    }
    ManejarMenuPrincipal(entradas, menu, ::cerrar)
    MenuPrincipal(perfil, entradas, menu, sistema = estadoSistema, actual = actual, animar = estado.persistir, alCerrar = ::cerrar)
}

/** El nombre de la cuenta de Windows («jugador» → «Jugador»). */
private fun nombreUsuario(): String =
    System.getProperty("user.name").orEmpty().ifBlank { "Jugador" }.replaceFirstChar { it.titlecase(LocaleMx) }

/** Hay una red conectada (una interfaz activa que no es la de la propia PC). */
private fun hayRed(): Boolean = runCatching {
    java.net.NetworkInterface.getNetworkInterfaces().toList().any { i -> i.isUp && !i.isLoopback && !i.isVirtual && i.inetAddresses.hasMoreElements() }
}.getOrDefault(false)

/** El centro de notificaciones con lo de verdad: B cierra, X vacía, A en un aviso lleva a donde pasó. */
@Composable
internal fun CentroAvisosVivo(estado: EstadoAio, juegos: EstadoJuegos, avisos: ServicioAvisos) {
    val mapa = rememberMapaEnfoque()
    fun cerrar() { estado.centroAvisos = false }
    LaunchedEffect(Unit) { avisos.marcarLeidos() }
    LaunchedEffect(avisos.sinLeer) { if (avisos.sinLeer > 0) avisos.marcarLeidos() }
    ManejarMapa(mapa) { e ->
        if (e.tipo != TipoEvento.Pulsar) return@ManejarMapa true
        when (e.boton) {
            Boton.B -> { cerrar(); true }
            Boton.X -> { avisos.vaciar(); true }
            // el menú lateral (Guía, Menú) y el menú rápido: se cierra el centro y se abren ellos
            Boton.MenuRapido, Boton.Guia, Boton.Menu -> { cerrar(); false }
            else -> true
        }
    }
    CompositionLocalProvider(LocalMapaEnfoque provides mapa) {
        CentroNotificaciones(
            avisos.historial.toList(), avisos::hace, estiloCapa(estado.apariencia, CapaConEfecto.Notificaciones),
            alVaciar = { avisos.vaciar() },
            alElegir = { a ->
                when (a.abrir) {
                    DestinoAviso.DescargasJuegos -> { estado.seccion = Seccion.Juegos; juegos.ficha = null; juegos.descarga = null; juegos.pestana = PestanaJuegos.Descargas }
                    DestinoAviso.Juegos -> estado.seccion = Seccion.Juegos
                    null -> return@CentroNotificaciones
                }
                estado.encima = Encima.Nada
                cerrar()
            },
            alAbrirApariencia = {
                estado.seccionAjustes = SeccionAjustes.General
                estado.entradaAjustes = 0
                estado.encima = Encima.Configuracion
                cerrar()
            },
        )
    }
}

/** Los avisos que salen abajo a la izquierda (un clic abre el centro). */
@Composable
internal fun PilaAvisosViva(estado: EstadoAio, avisos: ServicioAvisos) {
    PilaAvisos(
        avisos.enPantalla.toList(), estiloCapa(estado.apariencia, CapaConEfecto.Notificaciones),
        duracion = avisos.ajustes.duracion,
        alTerminar = { avisos.quitarDePantalla(it) },
        alElegir = { estado.centroAvisos = true },
    )
}

/**
 * Lo que ya pasa en AIO, como avisos: un control que se conecta o se suelta, las descargas de juegos que terminan o
 * fallan y lo que falla al abrir un juego. Lo que la pantalla de donde viene ya muestra no sale abajo, solo queda en el
 * centro. Música y Cine no mandan avisos: lo suyo se ve dentro de su propia pantalla.
 */
@Composable
internal fun AvisosDeAio(
    avisos: ServicioAvisos,
    estado: EstadoAio,
    motores: MotoresJuegos,
    hayControl: Boolean,
) {
    // controles (XInput): solo los cambios después de abrir AIO
    val inicio = remember { System.currentTimeMillis() }
    val controlAntes = remember { arrayOf<Boolean?>(null) }
    LaunchedEffect(hayControl) {
        val antes = controlAntes[0]
        controlAntes[0] = hayControl
        if (antes == null || antes == hayControl || System.currentTimeMillis() - inicio < 4_000) return@LaunchedEffect
        if (hayControl) avisos.mandar(CategoriaAviso.Dispositivos, "Control conectado", "Xbox o compatible", IconoAviso.Control)
        else avisos.mandar(CategoriaAviso.Dispositivos, "Control desconectado", "AIO sigue con teclado y ratón", IconoAviso.Control, alerta = true)
    }
    // descargas de juegos
    val dl = motores.descargas
    val estados = remember { HashMap<String, DownloadState>() }
    LaunchedEffect(dl.trabajos) {
        for (j in dl.trabajos) {
            val antes = estados.put(j.id, j.state)
            if (antes == null || antes == j.state) continue
            val nombre = dl.nombreJuego(j.title)
            when (j.state) {
                DownloadState.DONE -> avisos.mandar(CategoriaAviso.Descargas, "$nombre está listo", "Descarga completa", IconoAviso.Descarga, abrir = DestinoAviso.DescargasJuegos)
                DownloadState.FAILED -> avisos.mandar(CategoriaAviso.Descargas, "No se pudo bajar $nombre", j.message.orEmpty(), IconoAviso.Error, alerta = true, abrir = DestinoAviso.DescargasJuegos)
                DownloadState.HANDED_OFF -> avisos.mandar(CategoriaAviso.Descargas, "$nombre se envió", j.route.label, IconoAviso.Descarga, abrir = DestinoAviso.DescargasJuegos)
                else -> {}
            }
        }
    }
    // lo que falla al abrir un juego (Juegos lo muestra en su pantalla)
    val error = motores.biblioteca.error
    LaunchedEffect(error) {
        if (error != null) avisos.mandar(
            CategoriaAviso.Juegos, "Algo falló en Juegos", error, IconoAviso.Error, alerta = true, abrir = DestinoAviso.Juegos,
            emergente = estado.seccion != Seccion.Juegos || estado.encima != Encima.Nada,
        )
    }
}

/**
 * Alt + Q en todo Windows (RegisterHotKey) mientras hay un juego abierto y «Abrirlo encima de los juegos» está
 * encendido: así el teclado también abre el menú rápido con el juego al frente. Sin juego no se registra (Alt + Q
 * queda libre para las demás apps).
 */
@Composable
internal fun AtajoGlobalMenuRapido(activo: Boolean, despachador: Despachador) {
    DisposableEffect(activo) {
        if (!activo) return@DisposableEffect onDispose { }
        val atajo = com.aio.juegos.motor.GlobalHotkey(com.sun.jna.platform.win32.WinUser.MOD_ALT, 0x51) {
            java.awt.EventQueue.invokeLater {
                despachador.enviar(com.aio.entrada.EventoEntrada(Boton.MenuRapido, TipoEvento.Pulsar, Aparato.Teclado))
            }
        }
        atajo.start()
        onDispose { atajo.stop() }
    }
}

/** El ancho de la capa del menú rápido dentro de AIO (pruebas: sin ventana aparte). */
@Composable
internal fun CapaMenuRapidoEnAio(contenido: @Composable () -> Unit) {
    CajaCss(Modifier.fillMaxSize()) {
        CajaCss(Modifier.absolutoCss(derecha = 12.dp, arriba = 12.dp, abajo = 12.dp, ancho = 440.dp)) { contenido() }
    }
}

/** Configuración › General › Notificaciones con lo de verdad (se guarda en aio.properties). */
@Composable
internal fun PaginaNotificacionesViva(estado: EstadoAio) {
    val avisos = com.aio.avisos.LocalAvisos.current
    com.aio.configuracion.PaginaNotificaciones(
        estado.avisos, avisos?.historial?.size ?: 0,
        alCambiar = { estado.guardar() },
        alVaciar = { avisos?.vaciar() },
    )
}
