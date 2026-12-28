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

/** De cuántos juegos se miran las capturas guardadas. */
private const val JuegosQueSeMiran = 14

/** ¿En qué parte de AIO se está? */
internal fun lugarDe(estado: EstadoAio): LugarSalva = when {
    estado.encima != Encima.Nada -> LugarSalva.Otro
    estado.seccion == Seccion.Cine -> LugarSalva.Cine
    estado.seccion == Seccion.Juegos -> LugarSalva.Juegos
    else -> LugarSalva.Otro
}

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
    estado: EstadoAio, motores: MotoresJuegos, cine: MotorCine?, estadoCine: EstadoCine, calendario: com.aio.cine.calendario.CalendarioCine?, despachador: Despachador, leyendaAparte: Dp,
) {
    val s = estado.salvapantallas
    // sigue compuesto un momento después de cerrarlo, mientras se desvanece
    var saliendo by remember { mutableStateOf(false) }
    if (s.fase == FaseSalva.Quieto && !saliendo) return
    val vivas = LocalAnimacionesVivas.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val densidad = LocalDensity.current
        val medidas = remember(maxWidth, maxHeight, densidad.density) { with(densidad) { MedidasSalva(maxWidth.roundToPx(), maxHeight.roundToPx(), densidad.density) } }
        var escena by remember { mutableStateOf<EscenaSalva?>(null) }
        val imagenes = remember { ImagenesSalva() }
        // lo que se muestra queda fijo al activarse
        if (s.fase == FaseSalva.Preparando) ElegirEscena(estado, motores, cine, estadoCine, calendario) { escena = it }
        val e = escena
        val conRed = (s.fase == FaseSalva.Preparando || s.prueba) && motores.enLinea
        LaunchedEffect(e, conRed, medidas) { if (e != null && s.fase != FaseSalva.Quieto) imagenes.cargar(medidas.de(e), conRed) }
        // «Probar ahora»: en cuanto hay algo que ver
        LaunchedEffect(s.prueba, s.fase) {
            if (!s.prueba || s.fase != FaseSalva.Preparando) return@LaunchedEffect
            withTimeoutOrNull(EsperaPruebaMs) { snapshotFlow { escena != null && (escena == EscenaSalva.Neutra || imagenes.hay) }.first { it } }
            s.activar()
        }
        val alfa = remember { Animatable(0f) }
        LaunchedEffect(s.activo) {
            if (s.activo) {
                saliendo = true
                // la que salió esta vez, para que la próxima sea la otra
                val cual = when (escena) { is EscenaSalva.Pelicula1 -> 1; is EscenaSalva.Pelicula2 -> 2; else -> 0 }
                if (cual != 0 && cual != estado.generales.salvaUltimaPelicula) { estado.generales.salvaUltimaPelicula = cual; estado.guardar() }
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
                val x = e ?: EscenaSalva.Neutra
                DibujoSalvapantallas(x, imagenes, medidas, reloj, hora, rememberTurno(x), vivas, conControl = despachador.aparato == Aparato.Control, leyendaAparte)
            }
        }
    }
}

private fun horaDe(f: com.aio.app.FormatoHora) = HoraSalva(Hora.texto(f, LocalTime.now()), fechaLarga(LocalDate.now()), java.time.Instant.now(), Hora.en24(f))

/** Junta lo que ya sabe AIO y elige. Solo lee Cine si hace falta: con juegos que mostrar, no se toca. */
@Composable
private fun ElegirEscena(
    estado: EstadoAio, motores: MotoresJuegos, cine: MotorCine?, estadoCine: EstadoCine, calendario: com.aio.cine.calendario.CalendarioCine?, alElegir: (EscenaSalva) -> Unit,
) {
    val s = estado.salvapantallas
    val encendidas = estado.generales.categoriasSalva
    val juegos by produceState<List<JuegoSalva>?>(null, motores.biblioteca.juegos) { value = juegosDe(motores) }
    val listos = juegos ?: return
    val lugar = lugarDe(estado)
    val sinCine = !s.prueba && listos.isNotEmpty() && ReglasSalva.orden(lugar, false, encendidas).firstOrNull() == CategoriaSalva.Videojuegos
    val inicio = if (sinCine) null else cine?.run { remember(this) { preparar(com.aio.cine.UsoCine.Datos) }; vistaInicio() }
    val biblioteca = if (sinCine) null else cine?.vistaBiblioteca()
    val estrenos = calendario?.datos?.estrenos.orEmpty()
    val vez = s.pruebas
    val escena = remember(listos, inicio, biblioteca, estrenos, lugar, encendidas, vez) {
        val datos = DatosSalva(peliculasDe(inicio, biblioteca), serieDe(estrenos, inicio, calendario?.ahora() ?: java.time.Instant.now()), listos)
        // sin haber abierto nada en esta sesión, lo último que se vio
        val fueSerie = estadoCine.ultimoFueSerie ?: (inicio?.seguirViendo?.firstOrNull()?.titulo?.esSerie == true)
        if (s.prueba) ReglasSalva.paraProbar(vez, encendidas, datos)
        else ReglasSalva.elegir(ReglasSalva.orden(lugar, fueSerie, encendidas), datos, estado.generales.salvaUltimaPelicula)
    }
    SideEffect { alElegir(escena) }
}

/** Tus juegos a la vista (ni ocultos ni de tiendas apagadas), los que jugaste hace menos primero, con sus capturas ya guardadas y su fondo. */
private suspend fun juegosDe(m: MotoresJuegos): List<JuegoSalva> {
    val p = m.biblioteca.preferencias
    fun capturas(g: Game) = m.descubrir.fichas[m.descubrir.claveMia(g.title, g.appSteam)]?.capturas.orEmpty()
    return m.biblioteca.juegos.filter { !it.hidden && (p?.tiendaVisible(it) ?: true) }
        .sortedWith(compareByDescending<Game> { it.lastPlayedMs ?: 0L }.thenByDescending { it.favorite }.thenByDescending { it.addedMs })
        .take(JuegosQueSeMiran)
        .map { g ->
            // lo guardado de su página, si ya se abrió alguna vez; aquí no se le pregunta a Steam
            if (capturas(g).isEmpty()) runCatching { m.descubrir.completarMio(g.title, g.appSteam, enLinea = false) }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
            JuegoSalva(g.id, g.title, (capturas(g).take(3).map { it.grande } + listOfNotNull(g.artwork.hero?.location)).distinct())
        }
        .filter { it.imagenes.isNotEmpty() }
}
