package com.aio.salvapantallas

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import com.aio.app.Encima
import com.aio.app.EstadoAio
import com.aio.app.MotoresJuegos
import com.aio.cine.EstadoCine
import com.aio.cine.MotorCine
import com.aio.entrada.Aparato
import com.aio.entrada.Despachador
import com.aio.juegos.EstadoJuegos
import com.aio.juegos.appSteam
import com.aio.juegos.ocultoDelInicio
import com.aio.juegos.motor.Game
import com.aio.juegos.tiendaVisible
import com.aio.musica.EstadoMusica
import com.aio.musica.MotorMusica
import com.aio.shell.Seccion
import com.aio.sistema.Hora
import com.aio.ui.AnimacionesTapadas
import com.aio.ui.LocalAnimacionesVivas
import com.aio.ui.tapaElRaton
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.LocalTime

/*
 * El salvapantallas conectado con la app: qué lo impide, de dónde salen sus datos y la capa que lo dibuja. Mientras se usa AIO no hay
 * nada compuesto de aquí (ni se lee Cine ni la biblioteca): eso empieza cuando faltan 10 s.
 */

/** Cuánto se espera, en «Probar ahora», a que esté la primera imagen. */
private const val EsperaPruebaMs = 1_500L

/** De cuántos juegos se miran las capturas guardadas, cuántas canciones tuyas entran y lo más que se espera una imagen antes de saltarla. */
private const val JuegosQueSeMiran = 24
private const val CancionesQueSeMiran = 30
private const val EsperaImagenMs = 12_000L

/** El temporizador y lo que se usa (botones, palanca). Las teclas y el puntero los ve [vigilarInactividad]. */
@Composable
internal fun ConectarSalvapantallas(
    estado: EstadoAio, despachador: Despachador, motores: MotoresJuegos, juegos: EstadoJuegos, estadoCine: EstadoCine, musica: MotorMusica?, estadoMusica: EstadoMusica,
    alFrente: Boolean, bloqueado: () -> Boolean, enTrailer: () -> Boolean,
) {
    val s = estado.salvapantallas
    DisposableEffect(despachador, s) {
        despachador.vigia = s::boton
        despachador.alMoverPalanca = s::palanca
        onDispose { despachador.vigia = null; despachador.alMoverPalanca = null }
    }
    val frente by rememberUpdatedState(alFrente || !estado.persistir)
    fun impedimentos() = ImpedimentosSalva(
        musicaSonando = musica?.ahora?.sonando == true,
        enMusica = estado.encima == Encima.Nada && estado.seccion == Seccion.Musica,
        video = estadoCine.reproduciendo || bloqueado() || enTrailer(),
        juegoAbierto = motores.biblioteca.abiertos.isNotEmpty() || juegos.iniciandoConStart != null,
        mini = estadoMusica.miniAbierto,
        ventanaEncima = estado.asistente || estado.novedades.ventana || estado.guias.actual != null || estado.explorador != null || estado.teclado?.abierto == true ||
            (estado.encima == Encima.Configuracion && (estado.ajustes.paneles.isNotEmpty() || estado.ajustes.indiceAbierto)) ||
            juegos.lossless || estadoCine.importarColecciones != null || estadoCine.moviendo != null || despachador.ventanasAbiertas > 0,
        losslessActivo = com.aio.reproduccion.LosslessScaling.interruptor.activo || estado.losslessDePrueba?.interruptor?.activo == true,
        detras = !frente,
    )
    // lo que lo impide, al empezar, lo quita; al terminar, la espera empieza de nuevo. En «Probar ahora» solo cuenta irse de AIO
    LaunchedEffect(s) {
        snapshotFlow { impedimentos().alguno }.collect { hay -> if (hay && s.activo && !s.prueba) s.cerrar() else s.actividad() }
    }
    LaunchedEffect(frente) { if (!frente) { s.olvidarPresionado(); if (s.fase != FaseSalva.Quieto) s.cerrar() } }
    val espera = estado.esperaSalvaMs
    LaunchedEffect(s, espera) {
        if (espera == null) { if (s.fase != FaseSalva.Quieto && !s.prueba) s.cerrar(); return@LaunchedEffect }
        s.vigilar(espera) { impedimentos().alguno || !despachador.paraAio() }
    }
}

/** Lo de atrás no se dibuja mientras el salvapantallas cubre toda la ventana. */
internal fun Modifier.sinDibujarSiSeTapa(s: EstadoSalvapantallas): Modifier = drawWithContent { if (!s.tapaTodo) drawContent() }

/** El salvapantallas: se prepara cuando falta poco, se ve y se va. [leyendaAparte]: lo que ocupa abajo a la derecha la notificación de descarga. */
@Composable
internal fun CapaSalvapantallas(
    estado: EstadoAio, motores: MotoresJuegos, cine: MotorCine?, calendario: com.aio.cine.calendario.CalendarioCine?, musica: MotorMusica?, despachador: Despachador, leyendaAparte: Dp,
) {
    val s = estado.salvapantallas
    // sigue compuesto un momento después de cerrarlo, mientras se desvanece
    var saliendo by remember { mutableStateOf(false) }
    if (s.fase == FaseSalva.Quieto && !saliendo) return
    val vivas = LocalAnimacionesVivas.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val densidad = LocalDensity.current
        val medidas = remember(maxWidth, maxHeight, densidad.density) { with(densidad) { MedidasSalva(maxWidth.roundToPx(), maxHeight.roundToPx(), densidad.density) } }
        var elementos by remember { mutableStateOf<List<ElementoSalva>?>(null) }
        val imagenes = remember { ImagenesSalva() }
        // lo que se turna queda fijo al activarse
        if (s.fase == FaseSalva.Preparando) JuntarElementos(estado, motores, cine, calendario, musica) { elementos = it }
        val turnos = remember(elementos) { TurnosSalva(BarajaSalva(elementos.orEmpty())) }
        val segundos = estado.generales.salvaSegundos
        LaunchedEffect(turnos, medidas) {
            if (s.fase == FaseSalva.Quieto) return@LaunchedEffect
            turnos.correr(
                cadaMs = segundos * 1_000L,
                esperar = { snapshotFlow { s.activo }.first { it } },
                cargar = { e -> withTimeoutOrNull(EsperaImagenMs) { imagenes.cargar(medidas.de(e.escena), motores.enLinea) } == true },
                conservar = { e -> imagenes.conservar(medidas.de(e.escena)) },
            )
        }
        // «Probar ahora»: en cuanto hay algo que ver
        LaunchedEffect(s.prueba, s.fase) {
            if (!s.prueba || s.fase != FaseSalva.Preparando) return@LaunchedEffect
            withTimeoutOrNull(EsperaPruebaMs) { snapshotFlow { turnos.actual != null || elementos?.isEmpty() == true }.first { it } }
            s.activar()
        }
        val alfa = remember { Animatable(0f) }
        LaunchedEffect(s.activo) {
            if (s.activo) {
                saliendo = true
                alfa.animateTo(1f, tween(if (vivas) 900 else 0))
                s.tapaTodo = true
            } else if (saliendo) {
                alfa.animateTo(0f, tween(if (vivas) 180 else 0))
                saliendo = false
            }
        }
        DisposableEffect(s) {
            onDispose { s.tapaTodo = false; AnimacionesTapadas.si = false }
        }
        val tapa = s.tapaTodo
        SideEffect { AnimacionesTapadas.si = tapa }
        if (!s.activo && !saliendo) return@BoxWithConstraints
        val reloj = remember { RelojSalva() }
        LaunchedEffect(reloj, vivas, s.activo) { if (s.activo) reloj.correr(vivas) }
        val formato = estado.generales.formatoHora
        // la hora cambia con el minuto: despierta una vez por minuto
        val hora by produceState(horaDe(formato), formato) { while (true) { value = horaDe(formato); delay(60_050L - System.currentTimeMillis() % 60_000L) } }
        // «Texto grande» no agranda la hora, que ya es enorme
        CompositionLocalProvider(LocalDensity provides Density(densidad.density, 1f)) {
            BoxWithConstraints(Modifier.fillMaxSize().tapaElRaton().graphicsLayer { alpha = alfa.value }) {
                DibujoSalvapantallas(turnos.actual?.escena ?: EscenaSalva.Neutra, imagenes, medidas, reloj, hora, vivas, conControl = despachador.aparato == Aparato.Control, leyendaAparte)
            }
        }
    }
}

private fun horaDe(f: com.aio.app.FormatoHora) = HoraSalva(Hora.texto(f, LocalTime.now()), fechaLarga(LocalDate.now()), java.time.Instant.now(), Hora.en24(f))

/** Junta lo que ya sabe AIO de las categorías encendidas. Lo apagado ni se lee. */
@Composable
private fun JuntarElementos(
    estado: EstadoAio, motores: MotoresJuegos, cine: MotorCine?, calendario: com.aio.cine.calendario.CalendarioCine?, musica: MotorMusica?, alJuntar: (List<ElementoSalva>) -> Unit,
) {
    val g = estado.generales
    val encendidas = g.categoriasSalva
    val conJuegos = CategoriaSalva.Videojuegos in encendidas
    val juegos by produceState<List<JuegoSalva>?>(null, motores.biblioteca.juegos, conJuegos, g.salvaInteresJuegos) { value = if (conJuegos) juegosDe(motores, g.salvaInteresJuegos) else emptyList() }
    val conMusica = CategoriaSalva.Musica in encendidas
    val canciones by produceState(emptyList<CancionSalva>(), musica, conMusica, g.salvaInteresMusica) {
        if (musica == null || !conMusica) { value = emptyList(); return@produceState }
        val gustadas = musica.gustadas(CancionesQueSeMiran); val escuchadas = musica.escuchadas(CancionesQueSeMiran)
        value = cancionesDe(gustadas, escuchadas, emptyList())
        // las parecidas se preguntan a internet: lo tuyo ya se puede ver mientras tanto
        if (g.salvaInteresMusica && motores.enLinea) musica.parecidasAGustadas(10).takeIf { it.isNotEmpty() }?.let { value = cancionesDe(gustadas, escuchadas, it) }
    }
    val conCine = CategoriaSalva.Peliculas in encendidas || CategoriaSalva.Series in encendidas
    val inicio = if (!conCine) null else cine?.run { remember(this) { preparar(com.aio.cine.UsoCine.Datos) }; vistaInicio() }
    val biblioteca = if (!conCine) null else cine?.vistaBiblioteca()
    val estrenos = if (conCine) calendario?.datos?.estrenos.orEmpty() else emptyList()
    val listos = juegos ?: return
    // la misma suerte mientras se junta: si llega algo más, lo demás no cambia
    val semilla = remember { kotlin.random.Random.nextInt() }
    val elementos = remember(listos, canciones, inicio, biblioteca, estrenos, encendidas, g.salvaInteresCine) {
        val azar = kotlin.random.Random(semilla)
        ReglasSalva.elementos(
            DatosSalva(
                peliculasDe(inicio, biblioteca, g.salvaInteresCine, azar), seriesDe(estrenos, inicio, calendario?.ahora() ?: java.time.Instant.now()),
                seriesDeLista(inicio, biblioteca, g.salvaInteresCine, azar), listos, canciones,
            ),
            encendidas,
        )
    }
    SideEffect { alJuntar(elementos) }
}

/**
 * Tus juegos (ni ocultos ni de tiendas apagadas), los que jugaste hace menos primero, con sus capturas ya guardadas y su arte. Con
 * [interes], también algunos de los que Descubrir ya tenía guardados y no tienes.
 */
private suspend fun juegosDe(m: MotoresJuegos, interes: Boolean): List<JuegoSalva> {
    val p = m.biblioteca.preferencias
    fun capturas(g: Game) = m.descubrir.fichas[m.descubrir.claveMia(g.title, g.appSteam)]?.capturas.orEmpty()
    val todos = m.biblioteca.juegos
    val mios = todos.filter { !it.ocultoDelInicio && (p?.tiendaVisible(it) ?: true) }
        .sortedWith(compareByDescending<Game> { it.lastPlayedMs ?: 0L }.thenByDescending { it.installed }.thenByDescending { it.favorite }.thenByDescending { it.addedMs })
        .take(JuegosQueSeMiran)
        .map { g ->
            // lo guardado de su página, si ya se abrió alguna vez; aquí no se le pregunta a Steam
            if (capturas(g).isEmpty()) runCatching { m.descubrir.completarMio(g.title, g.appSteam, enLinea = false) }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
            JuegoSalva(
                g.id, g.title, capturas(g).take(4).map { it.grande }.distinct(), g.artwork.hero?.location ?: g.artwork.cover?.location,
                detalle = g.lastPlayedMs?.takeIf { it > 0 }?.let { "Última vez ${com.aio.inicio.haceCuantoTiempo(it, System.currentTimeMillis())}" }.orEmpty(),
            )
        }
    if (!interes) return mios
    val nombres = todos.map { com.aio.juegos.NombresCatalogo.clave(it.title) }.toSet()
    val ids = todos.mapNotNull { it.appSteam }.toSet()
    return mios + m.tienda.guardados().filter { it.appId !in ids && com.aio.juegos.NombresCatalogo.clave(it.nombre) !in nombres && (it.fondo ?: it.portada) != null }.shuffled().take(10).map {
        JuegoSalva("tienda:${it.appId}", it.nombre, emptyList(), it.fondo ?: it.portada, "PODRÍA INTERESARTE", listOfNotNull(it.desarrollador, it.lanzamiento?.year?.toString()).joinToString(" · "))
    }
}
