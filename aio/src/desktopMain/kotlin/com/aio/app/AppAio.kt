package com.aio.app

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
import com.aio.entrada.ControlXInput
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
import com.aio.inicio.InicioTema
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
 * AIO: las secciones (Inicio, Juegos, Música, Cine, TV en vivo, Navegador), Configuración, los temas y el editor,
 * con control (XInput) y teclado. [cine] es Nuvio (se dibuja con su propia escala). [abrirEnlace] abre una página
 * (en el navegador de AIO cuando exista; mientras, en el del sistema).
 */
@Composable
fun AppAio(
    cine: @Composable () -> Unit,
    abrirEnlace: (String) -> Unit,
    estado: EstadoAio = remember { EstadoAio().apply { cargar() } },
    juegos: EstadoJuegos = remember { EstadoJuegos() },
) {
    val despachador = remember { Despachador() }
    val alcance = rememberCoroutineScope()
    val control = remember { ControlXInput(despachador) }
    DisposableEffect(Unit) { control.iniciar(alcance); onDispose { control.detener() } }
    val foco = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { foco.requestFocus() } }
    // la biblioteca de juegos (en las pruebas, en una carpeta temporal y sin buscar en las tiendas)
    val motores = remember { MotoresJuegos.crear(estado.persistir) }
    DisposableEffect(motores) { motores.iniciar(); onDispose { motores.detener() } }
    val densidadOriginal = LocalDensity.current
    BoxWithConstraints(
        Modifier.fillMaxSize().background(AioColores.Fondo).onKeyEvent { despachador.tecla(it) }.focusRequester(foco).focusable(),
    ) {
        // 1440 de diseño = el ancho de la ventana (en Big Picture y en escritorio)
        val anchoPx = with(densidadOriginal) { maxWidth.toPx() }
        val escala = Density((anchoPx / AnchoDiseno).coerceAtLeast(0.5f), 1f)
        val escritorio = !despachador.hayControl
        val acciones = AccionesBarra(
            alElegirSeccion = { estado.seccion = it; estado.encima = Encima.Nada },
            alAbrirConfiguracion = { estado.encima = if (estado.encima == Encima.Configuracion) Encima.Nada else Encima.Configuracion },
        )
        CompositionLocalProvider(
            LocalDensity provides escala,
            LocalAioTema provides AioTema(estado.acento),
            LocalDespachador provides despachador,
            LocalAccionesBarra provides acciones,
            LocalModoEscritorio provides escritorio,
            LocalFocoRaiz provides foco,
        ) {
            ConEstiloBase {
                // atrás de todo: LB/RB cambian de sección y Menú abre Configuración
                ManejarEntrada { e ->
                    if (e.tipo != TipoEvento.Pulsar) return@ManejarEntrada false
                    when (e.boton) {
                        Boton.LB, Boton.RB -> {
                            val secciones = Seccion.entries.filter { escritorio || it != Seccion.Navegador }
                            val i = secciones.indexOf(estado.seccion).coerceAtLeast(0)
                            val d = if (e.boton == Boton.LB) -1 else 1
                            estado.seccion = secciones[(i + d + secciones.size) % secciones.size]
                            true
                        }
                        Boton.Menu -> { estado.encima = Encima.Configuracion; true }
                        else -> false
                    }
                }
                when (estado.encima) {
                    Encima.Nada -> CajaCss(Modifier.fillMaxSize()) {
                        // un clic (o A) en una portada del Inicio abre la página del juego
                        CompositionLocalProvider(LocalAbrirJuego provides { j -> j.id?.let { juegos.ficha = it } }) {
                            SeccionActual(estado, motores, juegos, cine, densidadOriginal, abrirEnlace)
                        }
                        CapasDeJuegos(motores, juegos, abrirEnlace)
                    }
                    Encima.Configuracion -> PantallaConfiguracion(estado, abrirEnlace, motores)
                    Encima.Temas -> PantallaTemas(estado)
                    Encima.Editor -> PantallaEditor(estado)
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
    cine: @Composable () -> Unit,
    densidadOriginal: Density,
    abrirEnlace: (String) -> Unit,
) {
    when (estado.seccion) {
        Seccion.Inicio -> InicioActual(estado, motores.biblioteca, juegos)
        Seccion.Juegos -> PantallaJuegos(estado, motores, juegos, abrirEnlace)
        Seccion.Cine -> ColumnaCss(Modifier.fillMaxSize()) {
            BarraSuperior(Seccion.Cine)
            // Nuvio con su propia escala
            Box(Modifier.pesoCss().fillMaxWidth()) { CompositionLocalProvider(LocalDensity provides densidadOriginal) { cine() } }
        }
        else -> ColumnaCss(Modifier.fillMaxSize()) {
            BarraSuperior(estado.seccion)
            Pendiente(
                when (estado.seccion) {
                    Seccion.Musica -> "Música llega en el bloque 5."
                    Seccion.Tv -> "TV en vivo llega en el bloque 6."
                    else -> "El Navegador llega en el bloque 6."
                },
            )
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
private fun InicioActual(estado: EstadoAio, motor: MotorJuegos, juegos: EstadoJuegos) {
    val todos = remember(motor.juegos) { motor.juegos.filter { !it.hidden }.map { it.aBiblioteca() } }
    val reales = todos.isNotEmpty()
    val datos = remember(todos) { if (reales) datosInicioReales(todos) else Muestra.inicio }
    val panel = remember(todos) { if (reales) panelReal(todos) else MuestraPanel.panel }
    val carrusel = remember(todos) { if (reales) carruselReal(todos) else MuestraCarrusel.juegos }
    val tema = estado.temaInicio
    val total = when {
        tema == null && estado.estiloInicio == EstiloInicio.Carrusel -> carrusel.size
        // en Aurora el último cuadro es la biblioteca
        tema == IdTema.Aurora -> datos.recientes.size + 1
        else -> datos.recientes.size
    }
    val abrirBiblioteca = { juegos.abrirPestana(PestanaJuegos.Biblioteca); estado.seccion = Seccion.Juegos }
    ManejarEntrada { e ->
        if (!e.baja) return@ManejarEntrada false
        if (tema == null && estado.estiloInicio == EstiloInicio.Columnas) {
            val c = datos.columnas ?: return@ManejarEntrada false
            val filas = listOf(c.juegos, c.musica, c.cine, c.tv).map { it.size }
            when (e.boton) {
                Boton.Izquierda -> estado.columnaInicio = (estado.columnaInicio - 1).coerceAtLeast(0)
                Boton.Derecha -> estado.columnaInicio = (estado.columnaInicio + 1).coerceAtMost(3)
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
                if (tema == IdTema.Aurora && f == datos.recientes.size) { abrirBiblioteca(); return@ManejarEntrada true }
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
        tema == IdTema.Aurora -> InicioTema(datos, enfocado = f, nombreTema = tema.nombre, alAbrirBiblioteca = abrirBiblioteca)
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
private fun PantallaConfiguracion(estado: EstadoAio, abrirEnlace: (String) -> Unit, motores: MotoresJuegos) {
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
        MarcoConfiguracion(
            estado.seccionAjustes, estado.entradaAjustes,
            alElegirSeccion = { estado.seccionAjustes = it; estado.entradaAjustes = 0 },
            alElegirEntrada = { estado.entradaAjustes = it; estado.claveAbierta = null },
        ) {
            when {
                estado.seccionAjustes == SeccionAjustes.General && estado.entradaAjustes == 0 ->
                    PaginaApariencia(estado.apariencia) { estado.apariencia = it; estado.guardar() }
                estado.seccionAjustes == SeccionAjustes.General && estado.entradaAjustes == 11 ->
                    PaginaClavesViva(abrirEnlace, estado.claveAbierta ?: com.aio.configuracion.ServicioClave.SteamGridDB)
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

/** Los 13 temas en pantalla completa: elegir una tarjeta pone ese tema; B regresa a Configuración. */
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
