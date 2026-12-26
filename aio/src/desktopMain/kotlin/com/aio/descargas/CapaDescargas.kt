package com.aio.descargas

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.verticalConDedo
import com.aio.musica.clicSuelto
import com.aio.shell.BotonesDe
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.ImagenPortadaEscalada
import com.aio.ui.LocalAnimacionesVivas
import com.aio.ui.Texto
import com.aio.ui.medida
import com.aio.ui.texto
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/*
 * Cómo se ve la notificación de descarga. Nada de aquí toma el foco ni recibe botones del control o del teclado: solo clics y toques sobre
 * su propia superficie ([clicSuelto], que a diferencia de clickable no se lleva el foco). Lo demás de la pantalla sigue siendo de ella.
 */

/** Lo que hacen sus botones. */
class AccionesAviso(
    val alPausar: (String) -> Unit = {},
    val alReanudar: (String) -> Unit = {},
    /** Abre Juegos › Descargas. */
    val alVerDescargas: () -> Unit = {},
)

private val FondoAviso = Color(0xFF141922)
private val VerdeOscuro = Color(0xFF0E5C3A)
private val VerdeBarra = Color(0xFF15794A)
private val VerdeVivo = Color(0xFF3FCF8E)
private val Forma = RoundedCornerShape(14.dp)

private class ColoresBarra(val desde: Color, val hasta: Color, val vivo: Color)
private fun coloresDe(t: TonoDescarga) = when (t) {
    TonoDescarga.Avanza, TonoDescarga.Lista -> ColoresBarra(VerdeOscuro, VerdeBarra, VerdeVivo)
    // en pausa, el mismo verde apagado
    TonoDescarga.Pausa -> ColoresBarra(Color(0xFF26382F), Color(0xFF31493D), Color(0xFF7FA894))
    TonoDescarga.Fallo -> ColoresBarra(Color(0xFF4A2023), Color(0xFF6A2A2E), Color(0xFFFF8A8E))
}

/** La notificación en su [sitio]. [pistaAtajo]: «Mantener ≡» (null: sin atajo). [ayuda]: la línea de la primera vez. */
@Composable
internal fun BoxScope.CapaDescargas(e: EstadoAvisoDescargas, sitio: SitioDescarga, acciones: AccionesAviso, pistaAtajo: String?, ayuda: Boolean = false) {
    val vivas = LocalAnimacionesVivas.current
    val arriba = sitio.lugar == LugarDescarga.ArribaDerecha
    val izquierda = sitio.lugar == LugarDescarga.AbajoIzquierda
    val esquina = if (arriba) Alignment.TopEnd else if (izquierda) Alignment.BottomStart else Alignment.BottomEnd
    val borde = Modifier.align(esquina).padding(
        start = if (izquierda) sitio.lado.dp else 0.dp, end = if (izquierda) 0.dp else sitio.lado.dp,
        top = if (arriba) sitio.alto.dp else 0.dp, bottom = if (arriba) 0.dp else sitio.alto.dp,
    )
    AnimatedVisibility(
        e.hay, borde, enter = if (vivas) fadeIn(tween(180)) + scaleIn(tween(220), 0.92f) else EnterTransition.None,
        exit = if (vivas) fadeOut(tween(240)) + scaleOut(tween(240), 0.92f) else ExitTransition.None,
    ) {
        // al irse, lo último que se vio
        val visto = remember { arrayOfNulls<ResumenDescargas>(1) }
        val r = e.resumen?.also { visto[0] = it } ?: visto[0] ?: return@AnimatedVisibility
        Column(horizontalAlignment = if (izquierda) Alignment.Start else Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!arriba) { Lista(e, acciones, pistaAtajo); if (ayuda) Ayuda(pistaAtajo) }
            AnimatedContent(
                e.oculta, contentAlignment = if (izquierda) Alignment.CenterStart else Alignment.CenterEnd,
                transitionSpec = { if (vivas) (fadeIn(tween(160)) + scaleIn(tween(200), 0.85f)) togetherWith (fadeOut(tween(120)) + scaleOut(tween(160), 0.85f)) else EnterTransition.None togetherWith ExitTransition.None },
            ) { oculta -> if (oculta) Anillo(r) { e.alternar() } else Pildora(e, r) }
            if (arriba) { if (ayuda) Ayuda(pistaAtajo); Lista(e, acciones, pistaAtajo) }
        }
    }
}

// ───────────── La píldora

@Composable
private fun Pildora(e: EstadoAvisoDescargas, r: ResumenDescargas) {
    val lista = r.tono == TonoDescarga.Lista
    val c = coloresDe(r.tono)
    val avance = avanceMedido(r.avance ?: 0f, MedidasDescarga.Ancho.dp, r.tono)
    val brillo = destello(lista)
    Row(
        Modifier.medida("caja", "aviso-descarga").width(MedidasDescarga.Ancho.dp).height(MedidasDescarga.Alto.dp).shadow(14.dp, Forma).clip(Forma).background(FondoAviso)
            .drawWithContent { barra(avance.value, c); if (lista) pasada(brillo.value); drawContent() }
            .border(1.dp, if (lista) VerdeVivo.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.13f), Forma)
            .clicSuelto { if (!lista) e.desplegar() },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.padding(start = 7.dp).size(width = 32.dp, height = 32.dp), contentAlignment = Alignment.Center) {
            if (lista) Palomita(28.dp) else Miniatura(r.portada, r.tono, 24.dp, 32.dp)
            if (r.cuantas > 1) Box(Modifier.align(Alignment.BottomEnd).size(15.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                Texto("${r.cuantas}", texto(9.5.sp, FontWeight.ExtraBold, Color(0xFF0D1118)), sinCorte = true)
            }
        }
        Column(Modifier.weight(1f).padding(start = 7.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Texto(r.titulo, texto(13.sp, FontWeight.Bold, Color.White), lineas = 1)
            Texto(r.detalle, texto(11.5.sp, FontWeight.Medium, if (r.tono == TonoDescarga.Fallo) Color(0xFFFFC2C4) else Color.White.copy(alpha = 0.88f)), lineas = 1)
        }
        if (!lista) BotonAviso(if (e.terminada) AioIconos.Cerrar else null, 44.dp) { e.alternar() }
    }
}

/** La barra: se rellena sobre toda la píldora, con una raya clara donde va. */
private fun DrawScope.barra(v: Float, c: ColoresBarra) {
    val w = size.width * v.coerceIn(0f, 1f)
    if (w <= 0f) return
    drawRect(Brush.horizontalGradient(listOf(c.desde, c.hasta), startX = 0f, endX = size.width), size = Size(w, size.height))
    val raya = 2.dp.toPx()
    drawRect(c.vivo, Offset(0f, size.height - raya), Size(w, raya))
    if (v < 1f) drawRect(c.vivo.copy(alpha = 0.8f), Offset(w - raya, 0f), Size(raya, size.height))
}

/** La luz que cruza la barra llena. */
private fun DrawScope.pasada(t: Float) {
    if (t <= 0f || t >= 1f) return
    val ancho = size.width * 0.4f
    val x = -ancho + (size.width + 2 * ancho) * t
    drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.42f), Color.Transparent), startX = x - ancho / 2, endX = x + ancho / 2))
}

@Composable
private fun destello(si: Boolean): State<Float> {
    val vivas = LocalAnimacionesVivas.current
    val a = remember { Animatable(0f) }
    LaunchedEffect(si) { if (si && vivas) { a.snapTo(0f); a.animateTo(1f, tween(900, delayMillis = 250, easing = LinearEasing)) } }
    return a.asState()
}

/**
 * El avance que se dibuja: llega al nuevo en cinco pasos de una décima de segundo y solo cambia si la barra crece al menos un píxel. En una
 * descarga larga eso es dibujar unas pocas veces por minuto, no en cada cuadro.
 */
@Composable
private fun avanceMedido(objetivo: Float, ancho: Dp, tono: TonoDescarga): State<Float> {
    val vivas = LocalAnimacionesVivas.current
    val pixeles = with(LocalDensity.current) { ancho.toPx() }.coerceAtLeast(1f)
    val ver = remember { mutableFloatStateOf(objetivo) }
    LaunchedEffect(objetivo, tono, pixeles) {
        fun poner(v: Float) { val q = if (v >= 1f) 1f else (v * pixeles).roundToInt() / pixeles; if (q != ver.floatValue) ver.floatValue = q }
        val desde = ver.floatValue
        if (!vivas || objetivo <= desde || tono == TonoDescarga.Lista) { poner(objetivo); return@LaunchedEffect }
        for (i in 1..PasosBarra) { poner(desde + (objetivo - desde) * i / PasosBarra); if (i < PasosBarra) delay(100) }
    }
    return ver
}
private const val PasosBarra = 5

@Composable
private fun Miniatura(portada: String?, tono: TonoDescarga, ancho: Dp, alto: Dp) {
    Box(Modifier.size(ancho, alto).clip(RoundedCornerShape(5.dp)).background(Color.White.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
        val icono = iconoDe(tono)
        if (portada == null || tono == TonoDescarga.Fallo) AioIcono(icono, Color.White, 14.dp)
        else ImagenPortadaEscalada(portada, ancho, alto, Modifier.fillMaxSize())
    }
}

private fun iconoDe(t: TonoDescarga): ImageVector = when (t) { TonoDescarga.Avanza -> AioIconos.Descargar; TonoDescarga.Pausa -> AioIconos.Pausa; TonoDescarga.Fallo -> AioIconos.Info; TonoDescarga.Lista -> AioIconos.Palomita }

/** El círculo que se cierra y la palomita que se traza. */
@Composable
private fun Palomita(lado: Dp) {
    val vivas = LocalAnimacionesVivas.current
    val a = remember { Animatable(if (vivas) 0f else 1f) }
    LaunchedEffect(Unit) { a.animateTo(1f, tween(620)) }
    Canvas(Modifier.size(lado)) {
        val g = 2.6.dp.toPx()
        val t = a.value
        val giro = (t / 0.6f).coerceAtMost(1f)
        drawCircle(Color.White.copy(alpha = 0.16f * giro))
        drawArc(Color.White, -90f, 360f * giro, false, Offset(g / 2, g / 2), Size(size.width - g, size.height - g), style = Stroke(g, cap = StrokeCap.Round))
        val traza = ((t - 0.45f) / 0.55f).coerceIn(0f, 1f)
        if (traza > 0f) {
            val p = Path().apply { moveTo(size.width * 0.29f, size.height * 0.52f); lineTo(size.width * 0.44f, size.height * 0.67f); lineTo(size.width * 0.72f, size.height * 0.36f) }
            val m = PathMeasure().apply { setPath(p, false) }
            val hecho = Path().also { m.getSegment(0f, m.length * traza, it, true) }
            drawPath(hecho, Color.White, style = Stroke(g, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** Un botón de la notificación: [icono], o la rayita de «ocultar». Se puede tocar en todo su cuadro. */
@Composable
private fun BotonAviso(icono: ImageVector?, lado: Dp = 40.dp, alTocar: () -> Unit) {
    Box(Modifier.size(lado).clicSuelto(alTocar), contentAlignment = Alignment.Center) {
        Box(Modifier.size(26.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.28f)), contentAlignment = Alignment.Center) {
            if (icono != null) AioIcono(icono, Color.White, 13.dp) else Box(Modifier.size(11.dp, 2.dp).clip(CircleShape).background(Color.White))
        }
    }
}

// ───────────── Guardada

/** Lo que queda al ocultarla: un anillo con el avance. Un toque la regresa. */
@Composable
private fun Anillo(r: ResumenDescargas, alTocar: () -> Unit) {
    val c = coloresDe(r.tono)
    val avance = avanceMedido(r.avance ?: 0f, 120.dp, r.tono)
    val lista = r.tono == TonoDescarga.Lista
    Box(Modifier.medida("caja", "aviso-descarga-anillo").size(MedidasDescarga.Alto.dp).clicSuelto { if (!lista) alTocar() }, contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(38.dp).shadow(8.dp, CircleShape).clip(CircleShape).background(if (lista) VerdeBarra else FondoAviso).drawBehind {
                if (lista) return@drawBehind
                val g = 3.dp.toPx()
                val area = Size(size.width - g, size.height - g)
                drawArc(Color.White.copy(alpha = 0.16f), 0f, 360f, false, Offset(g / 2, g / 2), area, style = Stroke(g))
                drawArc(c.vivo, -90f, 360f * avance.value, false, Offset(g / 2, g / 2), area, style = Stroke(g, cap = StrokeCap.Round))
            },
            contentAlignment = Alignment.Center,
        ) { if (lista) Palomita(30.dp) else AioIcono(iconoDe(r.tono), if (r.tono == TonoDescarga.Fallo) c.vivo else Color.White, 15.dp) }
    }
}

/** La primera vez: cómo se guarda. No detiene nada y se va sola. */
@Composable
private fun Ayuda(pistaAtajo: String?) {
    Row(
        Modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFFF2F4F8)).padding(horizontal = 12.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        val estilo = texto(12.5.sp, FontWeight.SemiBold, Color(0xFF12161F))
        if (pistaAtajo == null) Texto("Toca «–» para ocultarla. Queda un círculo para regresarla.", estilo, sinCorte = true)
        else { Box(Modifier.clip(RoundedCornerShape(8.dp)).background(FondoAviso).padding(horizontal = 7.dp, vertical = 3.dp)) { BotonesDe(pistaAtajo) }; Texto("la oculta y la regresa", estilo, sinCorte = true) }
    }
}

// ───────────── Todas

/** Desplegada: cada descarga con su avance y sus botones. Se recoge sola a los [EsperaListaMs] sin tocarla. */
@Composable
private fun Lista(e: EstadoAvisoDescargas, acciones: AccionesAviso, pistaAtajo: String?) {
    val vivas = LocalAnimacionesVivas.current
    AnimatedVisibility(e.desplegada, enter = if (vivas) expandVertically() + fadeIn() else EnterTransition.None, exit = if (vivas) shrinkVertically() + fadeOut() else ExitTransition.None) {
        var toques by remember { mutableIntStateOf(0) }
        LaunchedEffect(toques) { delay(EsperaListaMs); e.desplegar(false) }
        Column(
            Modifier.medida("caja", "aviso-descarga-lista").width(388.dp).shadow(20.dp, Forma).clip(Forma).background(FondoAviso).border(1.dp, Color.White.copy(alpha = 0.13f), Forma)
                .clicSuelto { }.pointerInput(Unit) { awaitPointerEventScope { while (true) { awaitPointerEvent(PointerEventPass.Initial); toques++ } } }.padding(10.dp),
        ) {
            Column(Modifier.heightIn(max = 268.dp).verticalConDedo(rememberScrollState())) {
                e.filas.forEach { f -> androidx.compose.runtime.key(f.id) { Renglon(f, e, acciones) } }
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.clip(RoundedCornerShape(10.dp)).clicSuelto { e.desplegar(false); acciones.alVerDescargas() }.background(Color.White.copy(alpha = 0.1f)).padding(horizontal = 14.dp, vertical = 11.dp)) {
                    Texto("Ver descargas", texto(12.5.sp, FontWeight.Bold, Color.White), sinCorte = true)
                }
                if (pistaAtajo != null) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    BotonesDe(pistaAtajo); Texto(e.queHaceElAtajo, texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
                }
            }
        }
    }
}

internal const val EsperaListaMs = 10_000L

@Composable
private fun Renglon(f: DescargaVista, e: EstadoAvisoDescargas, a: AccionesAviso) {
    val tono = when (f.fase) { FaseDescarga.Fallo -> TonoDescarga.Fallo; FaseDescarga.Pausada, FaseDescarga.Afuera -> TonoDescarga.Pausa; else -> TonoDescarga.Avanza }
    val avance = avanceMedido(f.avance ?: 0f, 260.dp, tono)
    val c = coloresDe(tono)
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Miniatura(f.portada, tono, 30.dp, 40.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Texto(f.nombre, texto(13.sp, FontWeight.Bold, Color.White), lineas = 1)
            Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.14f)).drawBehind { drawRect(c.vivo, size = Size(size.width * avance.value, size.height)) })
            Texto(f.detalle, texto(11.5.sp, color = if (tono == TonoDescarga.Fallo) c.vivo else AioColores.TextoSecundario), lineas = 1)
        }
        when (f.fase) {
            FaseDescarga.EnCola, FaseDescarga.Preparando, FaseDescarga.Descargando -> BotonAviso(AioIconos.Pausa) { a.alPausar(f.id) }
            FaseDescarga.Pausada -> BotonAviso(AioIconos.Jugar) { a.alReanudar(f.id) }
            FaseDescarga.Fallo -> { BotonAviso(AioIconos.Rehacer) { a.alReanudar(f.id) }; BotonAviso(AioIconos.Cerrar) { e.quitar(f.id) } }
            FaseDescarga.Afuera -> BotonAviso(AioIconos.Cerrar) { e.quitar(f.id) }
            // revisar y extraer no se pueden pausar
            else -> {}
        }
    }
}
