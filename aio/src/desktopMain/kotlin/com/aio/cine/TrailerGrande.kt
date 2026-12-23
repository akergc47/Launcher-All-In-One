package com.aio.cine

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.aio.entrada.Boton
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.TipoEvento
import com.aio.shell.BarraBotones
import com.aio.shell.FilaPistas
import com.aio.shell.GlifoBoton
import com.aio.shell.Pista
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.ImagenPortadaEscalada
import com.aio.ui.Kbd
import com.aio.ui.SonidosNavegacion
import com.aio.ui.Texto
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/*
 * El tráiler a pantalla completa, para los de Cine y los de los juegos. No abre otro video: agranda el que ya corre en la
 * portada. Por eso al volver sigue en el mismo segundo, y la portada sigue abierta y enfocada porque su pantalla nunca se quitó
 * (esta capa va encima de toda la app).
 */

enum class FaseTrailerGrande { Buscando, Viendo, NoHay }

@Stable
class TrailerGrande(
    /** De 0 a 100. A pantalla completa se oye aunque los de las portadas estén sin sonido: lo pediste tú. */
    internal val nivel: () -> Int = { 50 },
    /** Los de Cine: la música y la película en la ventanita se pausan mientras tanto (los de juegos ya lo hacen solos). */
    internal val alEmpezar: () -> Unit = {},
    internal val alTerminar: () -> Unit = {},
    /** ¿Se pausó algo que va a seguir al terminar? */
    internal val pausoAlgo: () -> Boolean = { false },
    /** ↑ ↓: el volumen de los tráileres (el de Configuración). */
    internal val alVolumen: (paso: Int) -> Unit = {},
) {
    /** De qué título o juego es; null: no está abierto. */
    var clave by mutableStateOf<String?>(null)
        private set
    var titulo by mutableStateOf("")
        private set
    var fondo by mutableStateOf<String?>(null)
        private set
    /** Con las indicaciones de Cine; false: con la barra de botones de AIO. */
    var comoCine by mutableStateOf(false)
        private set
    var fase by mutableStateOf(FaseTrailerGrande.Buscando)
        private set
    var video by mutableStateOf<VideoTarjeta?>(null)
        private set
    var pausado by mutableStateOf(false)
        private set
    var callado by mutableStateOf(false)
        private set
    /** Sube cada vez que se pide uno que no está corriendo (todavía no abre, o ya terminó): su pantalla lo abre desde el principio. */
    internal var intento by mutableIntStateOf(0)
        private set

    val abierto: Boolean get() = clave != null
    fun esta(c: String?): Boolean = c != null && clave == c

    /** Abre el de [clave]; [corriendo]: el video que ya se ve en su portada (null: hay que buscarlo).
     * [callado]: empieza sin sonido porque se lo quitaste en la portada; [alCallar]: lo quitaste o lo pusiste aquí. */
    internal fun abrir(clave: String, titulo: String, fondo: String?, comoCine: Boolean, corriendo: VideoTarjeta?, callado: Boolean = false, alCallar: (Boolean) -> Unit = {}) {
        this.alCallar = alCallar
        this.titulo = titulo; this.fondo = fondo; this.comoCine = comoCine
        pausado = false; this.callado = callado
        fase = FaseTrailerGrande.Buscando
        this.clave = clave
        if (corriendo != null) poner(clave, corriendo) else intento++
    }

    /** El video de [c] ya se ve (lo dice quien lo reproduce). */
    internal fun poner(c: String, v: VideoTarjeta) {
        if (!esta(c)) return
        v.agrandar(AnchoGrande, AltoGrande)
        video = v
        fase = FaseTrailerGrande.Viendo
    }

    /** No hay tráiler de [c] o no se pudo abrir: lo dice y se queda esperando B. */
    internal fun noHay(c: String) { if (esta(c)) { video = null; fase = FaseTrailerGrande.NoHay } }

    /** El video de [c] llegó al final o se cerró. */
    internal fun termino(c: String) { if (esta(c) && video != null) cerrar() }

    /** Vuelve a la portada: el video sigue ahí, en el segundo en que iba. */
    fun cerrar() {
        val v = video
        clave = null; video = null
        if (v != null) { v.achicar(); if (pausado) v.correr() }
        pausado = false
    }

    fun alternarPausa() { val v = video ?: return; pausado = !pausado; if (pausado) v.pausar() else v.correr() }
    fun saltar(segundos: Int) { video?.saltar(segundos * 1000L) }
    fun alternarSonido() { callado = !callado; alCallar(callado) }
    private var alCallar: (Boolean) -> Unit = {}

    internal fun volumen() = if (callado) 0 else nivel()

    companion object {
        /** El tráiler es de 720p: pedir los cuadros más grandes solo gastaría procesador. */
        internal const val AnchoGrande = 1280
        internal const val AltoGrande = 720
    }
}

/** El de toda la app (lo pone AppAio); null: no se ofrece. */
val LocalTrailerGrande = staticCompositionLocalOf<TrailerGrande?> { null }

private const val SaltoS = 10
/** Cuánto se quedan los controles a la vista sin tocar nada. */
private const val ControlesMs = 3_500L

/**
 * La capa del tráiler a pantalla completa. A pausa, ← → saltan 10 s, ↑ ↓ el volumen, X quita el sonido y B (o Vista, o un clic en «Volver»)
 * regresa. Ningún botón pasa a lo de atrás.
 */
@Composable
internal fun CapaTrailerGrande(g: TrailerGrande) {
    if (!g.abierto) return
    var movimiento by remember { mutableIntStateOf(0) }
    var controles by remember { mutableStateOf(true) }
    LaunchedEffect(movimiento, g.pausado, g.fase) { controles = true; delay(ControlesMs); if (!g.pausado && g.fase == FaseTrailerGrande.Viendo) controles = false }
    fun volver() { SonidosNavegacion.atras(); g.cerrar() }
    ManejarEntrada { e ->
        movimiento++
        if (e.baja) when (e.boton) {
            Boton.Izquierda -> g.saltar(-SaltoS)
            Boton.Derecha -> g.saltar(SaltoS)
            Boton.Arriba, Boton.Abajo -> { if (g.callado) g.alternarSonido(); g.alVolumen(if (e.boton == Boton.Arriba) 1 else -1) }
            else -> if (e.tipo == TipoEvento.Pulsar) when (e.boton) {
                Boton.B, Boton.Vista -> volver()
                Boton.A -> g.alternarPausa()
                Boton.X -> g.alternarSonido()
                else -> Unit
            }
        }
        true
    }
    val entrada = remember { Animatable(0f) }
    LaunchedEffect(Unit) { entrada.animateTo(1f, tween(220, easing = MovimientoCine.EaseOut)) }
    val a by animateFloatAsState(if (controles) 1f else 0f, tween(250), label = "controles")
    BoxWithConstraints(
        Modifier.fillMaxSize().graphicsLayer { alpha = entrada.value }.background(Color.Black)
            .pointerInput(Unit) { awaitPointerEventScope { while (true) { val e = awaitPointerEvent(); if (e.type == PointerEventType.Move || e.type == PointerEventType.Press) movimiento++ } } }
            .clickable(remember { MutableInteractionSource() }, null) { g.alternarPausa() },
    ) {
        // mientras se busca, su imagen
        if (g.fase != FaseTrailerGrande.Viendo) {
            g.fondo?.takeIf { it.isNotBlank() }?.let { ImagenPortadaEscalada(it, maxWidth, maxHeight, Modifier.fillMaxSize().graphicsLayer { alpha = 0.35f }) }
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.tv)) {
                Texto(if (g.fase == FaseTrailerGrande.NoHay) "No encontramos un tráiler que se pueda ver" else "Buscando el tráiler…", letra(34, FontWeight.SemiBold), sinCorte = true)
                if (g.fase == FaseTrailerGrande.NoHay) Texto("Revisa tu internet o vuelve a intentar más tarde.", letra(23, color = Color.White.copy(alpha = 0.7f)), sinCorte = true)
            }
        }
        // 16:9 entero; lo que sobre de la pantalla, en negro
        Box(Modifier.fillMaxSize().drawBehind {
            val c = g.video?.cuadro ?: return@drawBehind
            val w = minOf(size.width, size.height * 16f / 9f); val h = w * 9f / 16f
            drawImage(c, dstOffset = IntOffset(((size.width - w) / 2).roundToInt(), ((size.height - h) / 2).roundToInt()), dstSize = IntSize(w.roundToInt(), h.roundToInt()), filterQuality = FilterQuality.Medium)
        })
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = a }.drawBehind {
            drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.6f), 0.2f to Color.Transparent, 0.75f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.8f)))
        }) {
            Row(Modifier.align(Alignment.TopStart).padding(start = 64.tv, top = 44.tv), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.tv)) {
                Row(
                    Modifier.height(56.tv).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)).clickable(remember { MutableInteractionSource() }, null) { volver() }.padding(horizontal = 22.tv),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.tv),
                ) { if (g.comoCine) Kbd("B") else GlifoBoton("B"); Texto("Volver", letra(22, FontWeight.SemiBold), sinCorte = true) }
                Texto(g.titulo, letra(30, FontWeight.Bold), lineas = 1)
            }
            if (g.pausado) AioIcono(AioIconos.Pausa, Color.White, 110.tv, Modifier.align(Alignment.Center))
            Column(Modifier.align(Alignment.BottomStart).fillMaxWidth()) {
                if (g.fase == FaseTrailerGrande.Viendo) Row(Modifier.padding(horizontal = 64.tv), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.tv)) {
                    Box(Modifier.weight(1f).height(8.tv).clip(CircleShape).drawBehind {
                        val v = g.video
                        drawRect(Color.White.copy(alpha = 0.3f))
                        if (v != null && v.duracionMs > 0) drawRect(Color.White, size = size.copy(width = size.width * (v.posicionMs.toFloat() / v.duracionMs).coerceIn(0f, 1f)))
                    })
                    Tiempo(g)
                }
                val pistas = if (g.fase == FaseTrailerGrande.Viendo) listOf(Pista("A", if (g.pausado) "Seguir" else "Pausar"), Pista("← →", "10 segundos"), Pista("↑ ↓", "Volumen ${if (g.callado) 0 else g.nivel()}"), Pista("X", if (g.callado) "Activar sonido" else "Quitar sonido"), Pista("B", "Volver"))
                else listOf(Pista("B", "Volver"))
                if (g.comoCine) FilaPistas(pistas, conMenu = false)
                else BarraBotones(pistas, conMenu = false)
            }
        }
    }
}

/** «0:42 / 1:58»: aparte, para que solo este texto cambie cada segundo. */
@Composable
private fun Tiempo(g: TrailerGrande) {
    val v = g.video ?: return
    val t by remember(v) { androidx.compose.runtime.derivedStateOf { reloj(v.posicionMs) + if (v.duracionMs > 0) " / ${reloj(v.duracionMs)}" else "" } }
    Texto(t, letra(20, FontWeight.Medium), sinCorte = true)
}

private fun reloj(ms: Long): String = "%d:%02d".format(ms / 60_000, ms / 1000 % 60)

/**
 * El botón «Pantalla completa» de una portada abierta: Vista en el control, V en el teclado, un clic o un toque. Con [comoCine],
 * las indicaciones de Cine.
 */
@Composable
internal fun BotonPantallaCompleta(comoCine: Boolean, modifier: Modifier = Modifier, alElegir: () -> Unit) {
    Row(
        modifier.height(40.tv).clip(CircleShape).background(Color.Black.copy(alpha = 0.62f)).clickable(remember { MutableInteractionSource() }, null, onClick = alElegir).padding(start = 8.tv, end = 16.tv),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.tv),
    ) {
        if (comoCine) Kbd("Vista") else GlifoBoton("Vista", lado = 26.tv)
        AioIcono(AioIconos.PantallaCompleta, Color.White, 18.tv)
        Texto("Pantalla completa", letra(17, FontWeight.SemiBold), sinCorte = true)
    }
}

/** El sonido del tráiler de una tarjeta de Cine: L3 en el control (sin mantenerlo), M en el teclado, un clic o un toque. */
@Composable
internal fun BotonSonidoTrailer(suena: Boolean, modifier: Modifier = Modifier, alElegir: () -> Unit) {
    Row(
        modifier.height(40.tv).clip(CircleShape).background(Color.Black.copy(alpha = 0.62f)).clickable(remember { MutableInteractionSource() }, null, onClick = alElegir).padding(start = 8.tv, end = 16.tv),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.tv),
    ) {
        Kbd("L3")
        AioIcono(if (suena) AioIconos.Volumen else IconosCine.SinSonido, Color.White, 18.tv)
        Texto(if (suena) "Quitar sonido" else "Activar sonido", letra(17, FontWeight.SemiBold), sinCorte = true)
    }
}
