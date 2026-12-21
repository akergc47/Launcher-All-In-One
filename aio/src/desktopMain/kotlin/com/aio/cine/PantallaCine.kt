package com.aio.cine

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.zIndex
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.Boton
import com.aio.entrada.EventoEntrada
import com.aio.entrada.LocalDespachador
import com.aio.entrada.ReglaMantener
import com.aio.entrada.TiemposMantener
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.ManejarMapa
import com.aio.entrada.MapaEnfoque
import com.aio.entrada.TipoEvento
import com.aio.entrada.accion
import com.aio.juegos.CampoTexto
import com.aio.juegos.ChipJuegos
import com.aio.shell.FilaPistas
import com.aio.shell.Pista
import com.aio.shell.Seccion
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.BarraProgreso
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Justificar
import com.aio.ui.Kbd
import com.aio.ui.LocalAioTema
import com.aio.ui.Portada
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.pesoCss
import com.aio.ui.texto
import com.aio.ui.titulo
import kotlinx.coroutines.launch

/**
 * La densidad de la ventana (sin la escala de 1440 de AIO): la usa el motor para lo que dibuja Nuvio (el
 * reproductor y sus diálogos). La pone AppAio.
 */
val LocalDensidadVentana = staticCompositionLocalOf<Density?> { null }

/**
 * La sección Cine: las pestañas (LT/RT; no hay barra arriba) y lo de la pestaña o, encima, la ficha, las fuentes o el
 * reproductor (B regresa). Cada pantalla sigue su ilustración (Cine*.dc.html) y lee solo el contrato ([MotorCine]).
 *
 * [alSalir]: B sin nada abierto (la app regresa al Inicio de AIO). [enfoqueInicial]: lo enfocado al abrir (las
 * capturas de revisión lo ponen como en la ilustración). [reproductorAfuera]: el reproductor lo compone quien llama (AppAio
 * lo mantiene vivo aunque cambies de sección, para la imagen en imagen) y aquí solo se atienden sus botones.
 */
@Composable
fun SeccionCine(
    motor: MotorCine,
    estado: EstadoCine,
    modifier: Modifier = Modifier,
    alSalir: () -> Unit = {},
    enfoqueInicial: Any? = null,
    reproductorAfuera: Boolean = false,
) {
    val arriba = estado.arriba
    if (arriba is PantallaCine.Reproductor) {
        ReproductorCine(motor, estado, arriba, alojar = !reproductorAfuera)
        return
    }
    // un mapa de enfoque por pantalla (al volver, cada una empieza sin nada marcado, como Juegos)
    val mapa = remember(arriba, estado.pestana) { MapaEnfoque().apply { enfocado = enfoqueInicial } }
    val focoRaiz = com.aio.app.LocalFocoRaiz.current
    ManejarMapa(mapa) { e -> manejarCine(e, estado, mapa, alSalir, focoRaiz) }
    // sin nada encima van las pestañas con el perfil (34 de alto); en la ficha y las fuentes, sin el perfil (30)
    val conPerfil = arriba == null
    CompositionLocalProvider(LocalMapaEnfoque provides mapa, LocalArribaContenidoCine provides (if (conPerfil) 112.dp else 108.dp) - com.aio.shell.AltoQuitado) {
      CajaCss(modifier.fillMaxSize().background(AioColores.Fondo).clipToBounds()) {
        ColumnaCss(Modifier.fillMaxSize()) {
            Spacer(Modifier.height(com.aio.shell.MargenSuperior))
            PestanasCine(estado.pestana, if (conPerfil) motor.perfil() else null, alElegir = { estado.irA(it) })
            // detrás de las pestañas: la ficha pinta su fondo desde arriba de la ventana
            CajaCss(Modifier.pesoCss(1f).fillMaxWidth().zIndex(-1f)) {
                when (arriba) {
                    is PantallaCine.Ficha -> FichaTituloCine(motor, estado, arriba, mapa)
                    is PantallaCine.Fuentes -> motor.Fuentes(arriba.clave, estado.navegacion(arriba)) { v, a -> FuentesCine(v, a, mapa) }
                    else -> when (estado.pestana) {
                        PestanaCine.Inicio -> InicioCine(motor, estado, mapa)
                        PestanaCine.Buscar -> BuscarCine(motor, estado, mapa)
                        PestanaCine.Biblioteca -> BibliotecaCine(motor, estado, mapa)
                        PestanaCine.Colecciones -> ColeccionesCine(motor, estado, mapa)
                        PestanaCine.Descargas -> DescargasCine(motor, estado, mapa)
                        PestanaCine.Complementos -> ComplementosCine(motor, estado, mapa)
                    }
                }
            }
        }
        estado.aviso?.let { AvisoCine(it) { estado.aviso = null } }
      }
    }
}

/** Los botones de Cine (fuera del reproductor): LT/RT pestañas, B atrás, Y buscar, LB/RB temporada en la ficha. */
private fun manejarCine(
    e: EventoEntrada,
    estado: EstadoCine,
    mapa: MapaEnfoque,
    alSalir: () -> Unit,
    focoRaiz: FocusRequester?,
): Boolean {
    if (e.tipo != TipoEvento.Pulsar) return false
    val arriba = estado.arriba
    return when (e.boton) {
        Boton.LT, Boton.RT -> {
            if (arriba == null) estado.moverPestana(if (e.boton == Boton.LT) -1 else 1)
            true
        }
        Boton.B -> {
            // primero sale de la caja de texto (Buscar, Complementos)
            if (esCampo(mapa.enfocado)) { runCatching { focoRaiz?.requestFocus() }; mapa.enfocado = null; return true }
            if (!estado.volver()) alSalir()
            true
        }
        Boton.Y -> {
            if (arriba == null && estado.pestana != PestanaCine.Buscar) { estado.pestana = PestanaCine.Buscar; true } else false
        }
        Boton.LB, Boton.RB -> {
            // en la ficha: temporada anterior o siguiente (no cambia de sección de AIO)
            val f = arriba as? PantallaCine.Ficha ?: return false
            val clave = "${f.tipo}:${f.id}"
            val actual = estado.temporadas[clave] ?: return true
            estado.temporadas[clave] = (actual + if (e.boton == Boton.LB) -1 else 1).coerceAtLeast(0)
            true
        }
        else -> false
    }
}

/** El campo de texto (Buscar, Complementos): B lo deja. */
internal const val ClaveCampo = "campoCine"

/** ¿Es una caja de texto? (ClaveCampo o otra que empiece con «campo»). */
internal fun esCampo(clave: Any?): Boolean = (clave as? String)?.startsWith("campo") == true

/**
 * Las pestañas (relleno 0 32 8, separación 8): LT, Inicio … Complementos, RT y, sin nada abierto encima, el perfil
 * local a la derecha («Perfil: Sala · sin cuenta»: Cine no usa cuentas).
 */
@Composable
fun PestanasCine(activa: PestanaCine, perfil: String?, modifier: Modifier = Modifier, alElegir: (PestanaCine) -> Unit = {}) {
    FilaCss(modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, bottom = 8.dp), separacion = 8.dp, envolver = true) {
        Kbd("LT", Modifier.padding(end = 2.dp))
        PestanaCine.entries.forEach { p ->
            ChipJuegos(p.titulo, p == activa, Modifier.accion("pestana:${p.name}", 999.dp) { alElegir(p) })
        }
        Kbd("RT", Modifier.padding(start = 2.dp))
        Box(Modifier.pesoCss(1f))
        if (perfil != null) FilaCss(
            Modifier.clip(RoundedCornerShape(999.dp)).background(AioColores.Tarjeta).padding(start = 5.dp, top = 5.dp, bottom = 5.dp, end = 12.dp),
            separacion = 8.dp,
        ) {
            CajaCss(Modifier.size(24.dp).clip(CircleShape).background(AioColores.Rojo), alineacion = Alignment.Center) {
                Texto(perfil.take(1).uppercase(), texto(11.sp, FontWeight.ExtraBold, Color.White), sinCorte = true)
            }
            Texto("Perfil: $perfil · sin cuenta", texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
        }
    }
}

@Composable
internal fun AvisoCine(texto: String, alCerrar: () -> Unit) {
    LaunchedEffect(texto) { kotlinx.coroutines.delay(5000); alCerrar() }
    CajaCss(Modifier.fillMaxSize().padding(bottom = 58.dp), alineacion = Alignment.BottomCenter) {
        com.aio.ui.Vidrio(radio = 18.dp) {
            FilaCss(Modifier.padding(vertical = 12.dp, horizontal = 18.dp), separacion = 12.dp) {
                AioIcono(AioIconos.Info, AioColores.Naranja, 20.dp)
                Texto(texto, texto(14.sp, FontWeight.Bold))
            }
        }
    }
}

/**
 * El reproductor a pantalla completa. Con el control: A pausa, ←→ y LT/RT 10 s, ↑↓ volumen, X audio, Y subtítulos,
 * RB episodios, Vista fuentes, R3 mantenido imagen en imagen y Vista + Menú (Alt + Q) el menú rápido; con el menú abierto
 * la cruceta, A y B lo recorren. Todo botón se queda aquí: LB no hace nada, y Guía y Menú no abren el menú lateral
 * mientras se ve algo (un botón apretado por accidente no saca de la película).
 *
 * Salir: solo manteniendo B (o Esc, o Retroceso) casi un segundo, con un círculo que se llena encima del video. Un toque
 * de B solo cierra el menú rápido o el panel que esté abierto (al soltarlo); si se mantiene, no cierra nada.
 */
@Composable
private fun ReproductorCine(motor: MotorCine, estado: EstadoCine, p: PantallaCine.Reproductor, alojar: Boolean) {
    val despachador = LocalDespachador.current
    DisposableEffect(despachador, motor, estado, p) {
        val quitar = despachador?.mantenedor?.registrar(
            ReglaMantener(
                Boton.B, TiemposMantener.Salir, { "Salir de la película" },
                alActivar = { if (!motor.ordenReproductor(OrdenReproductor.Salir)) estado.volver() },
                alToque = { motor.ordenReproductor(OrdenReproductor.CerrarPanel) },
            ),
        )
        onDispose { quitar?.invoke() }
    }
    // el círculo se dibuja encima del video (la interfaz del reproductor es una ventana nativa: Compose queda debajo)
    val manteniendo = despachador?.mantenedor?.visible
    LaunchedEffect(manteniendo, motor) { motor.indicarMantener(manteniendo) }
    DisposableEffect(motor) { onDispose { motor.indicarMantener(null) } }
    ManejarEntrada { e ->
        if (!e.baja) return@ManejarEntrada true
        val pulsar = e.tipo == TipoEvento.Pulsar
        val orden: OrdenReproductor? = if (motor.menuRapidoAbierto) when (e.boton) {
            Boton.Arriba -> OrdenReproductor.MenuArriba
            Boton.Abajo -> OrdenReproductor.MenuAbajo
            Boton.Izquierda -> OrdenReproductor.MenuIzquierda
            Boton.Derecha -> OrdenReproductor.MenuDerecha
            Boton.A -> if (pulsar) OrdenReproductor.MenuElegir else null
            Boton.MenuRapido -> if (pulsar) OrdenReproductor.MenuCerrar else null
            else -> null
        } else when (e.boton) {
            Boton.A -> if (pulsar) OrdenReproductor.Pausa else null
            Boton.Izquierda, Boton.LT -> OrdenReproductor.Retroceder
            Boton.Derecha, Boton.RT -> OrdenReproductor.Adelantar
            Boton.Arriba -> OrdenReproductor.SubirVolumen
            Boton.Abajo -> OrdenReproductor.BajarVolumen
            Boton.X -> if (pulsar) OrdenReproductor.Audio else null
            Boton.Y -> if (pulsar) OrdenReproductor.Subtitulos else null
            Boton.RB -> if (pulsar) OrdenReproductor.Episodios else null
            Boton.Vista -> if (pulsar) OrdenReproductor.Fuentes else null
            Boton.MenuRapido -> if (pulsar) OrdenReproductor.MenuRapido else null
            // B no está aquí: su toque (cerrar paneles) y su mantener (salir) los lleva MantenedorBotones
            else -> null
        }
        if (orden != null) motor.ordenReproductor(orden)
        true
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (alojar) motor.Reproductor(p.clave, estado.navegacion(p))
    }
}
