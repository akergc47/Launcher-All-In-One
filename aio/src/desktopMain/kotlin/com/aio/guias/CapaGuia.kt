package com.aio.guias

import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.Boton
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.TipoEvento
import com.aio.novedades.BotonConGlifo
import com.aio.novedades.ColoresNovedades
import com.aio.shell.BarraBotones
import com.aio.shell.Pista
import com.aio.ui.AioColores
import com.aio.ui.LocalAnimacionesVivas
import com.aio.ui.SonidosNavegacion
import com.aio.ui.Texto
import com.aio.ui.cicloInfinito
import com.aio.ui.medida
import com.aio.ui.texto
import com.aio.ui.titulo
import kotlin.math.PI
import kotlin.math.sin

private val Velo = Color(0xCC05060A)
private val AnchoBurbuja = 540.dp
/** Cuánto aire deja el recorte alrededor del control. */
private val Aire = 10.5.dp
private val Separacion = 27.dp

/** «texto **en negritas**» con estilos. */
internal fun conNegritas(t: String): AnnotatedString = buildAnnotatedString {
    t.split("**").forEachIndexed { i, x -> if (i % 2 == 0) append(x) else withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color.White)) { append(x) } }
}

/**
 * La guía que se está viendo, encima de toda AIO: todo se oscurece menos el control del paso, con un aro naranja que late, y una burbuja
 * con flecha dice qué es. A (o un toque en la burbuja o en el control) sigue y B la omite; lo demás no hace nada mientras tanto.
 */
@Composable
internal fun CapaGuia(g: EstadoGuias) {
    val guia = g.actual ?: return
    val p = g.pasoActual ?: return
    val ultimo = g.paso == guia.pasos.lastIndex
    fun seguir() { SonidosNavegacion.elegir(); g.siguiente() }
    fun cerrar() { SonidosNavegacion.atras(); g.cerrar() }
    ManejarEntrada(encima = true) { e ->
        if (e.tipo == TipoEvento.Pulsar) when (e.boton) { Boton.A -> seguir(); Boton.B -> cerrar(); else -> {} }
        e.tipo != TipoEvento.Soltar
    }
    val entra = remember { Animatable(0f) }
    LaunchedEffect(Unit) { entra.animateTo(1f, tween(280)) }
    val vivas = LocalAnimacionesVivas.current
    // un solo reloj: el aro late dos veces por cada subida y bajada de la burbuja
    val ciclo = cicloInfinito(3200)
    val densidad = LocalDensity.current
    val yo = remember { arrayOfNulls<LayoutCoordinates>(1) }
    BoxWithConstraints(Modifier.fillMaxSize().onPlaced { yo[0] = it }.graphicsLayer { alpha = entra.value }) {
        val aire = with(densidad) { Aire.toPx() }
        val origen = yo[0]?.takeIf { it.isAttached }?.localToRootOrZero() ?: Offset.Zero
        val hueco = p.ancla?.let { g.anclas[it] }?.translate(-origen)?.inflate(aire)
        // al pasar de un control a otro el recorte se desliza
        val mueve = remember { Animatable(1f) }
        val desde = remember { arrayOfNulls<Rect>(2) }
        LaunchedEffect(p) { desde[0] = desde[1]; desde[1] = hueco; if (desde[0] != null && hueco != null) { mueve.snapTo(0f); mueve.animateTo(1f, tween(280)) } else mueve.snapTo(1f) }
        fun donde(): Rect? {
            val b = hueco ?: return null
            val a = desde[0] ?: return b
            val f = if (desde[1] == null) 1f else mueve.value
            return Rect(a.left + (b.left - a.left) * f, a.top + (b.top - a.top) * f, a.right + (b.right - a.right) * f, a.bottom + (b.bottom - a.bottom) * f)
        }
        Box(
            Modifier.fillMaxSize()
                .pointerInput(p) {
                    // el dedo o el ratón: en el control señalado sigue; en lo demás, nada (y nada llega a la pantalla de atrás)
                    awaitPointerEventScope {
                        while (true) {
                            val c = awaitPointerEvent().changes.firstOrNull() ?: continue
                            if (c.previousPressed && !c.pressed && !c.isConsumed && hueco?.contains(c.position) == true) seguir()
                            c.consume()
                        }
                    }
                }
                .drawBehind {
                    val r = donde()
                    if (r == null) { drawRect(Velo); return@drawBehind }
                    val radio = CornerRadius(minOf(r.height / 2, 37.5.dp.toPx()))
                    drawPath(Path().apply { fillType = PathFillType.EvenOdd; addRect(Rect(Offset.Zero, size)); addRoundRect(RoundRect(r, radio)) }, Velo)
                    val g1 = 2.25.dp.toPx()
                    drawRoundRect(AioColores.NaranjaVivo, r.topLeft, r.size, radio, style = Stroke(g1))
                    if (vivas) {
                        // el aro que se abre y se apaga
                        val t = (ciclo.value * 2f) % 1f
                        val e = 1f - (1f - t) * (1f - t)
                        val dx = r.height * 0.32f * e
                        drawRoundRect(AioColores.NaranjaVivo.copy(alpha = 0.9f * (1f - e)), Offset(r.left - dx, r.top - dx), Size(r.width + 2 * dx, r.height + 2 * dx), CornerRadius(radio.x + dx), style = Stroke(g1))
                    }
                },
        )
        if (hueco == null) Cierre(p, g.paso, guia.pasos.size, ultimo, ::seguir, Modifier.align(Alignment.Center))
        else {
            var alto by remember { mutableFloatStateOf(with(densidad) { 200.dp.toPx() }) }
            val ancho = with(densidad) { AnchoBurbuja.toPx() }
            val anchoTotal = constraints.maxWidth.toFloat(); val altoTotal = constraints.maxHeight.toFloat()
            val orilla = with(densidad) { 24.dp.toPx() }
            val sep = with(densidad) { Separacion.toPx() }
            val barra = with(densidad) { 60.dp.toPx() }
            // debajo del control; si no cabe, arriba
            val abajo = hueco.bottom + sep + alto <= altoTotal - barra || hueco.top - sep - alto < orilla
            val x = (hueco.left + aire).coerceIn(orilla, (anchoTotal - ancho - orilla).coerceAtLeast(orilla))
            val y = if (abajo) hueco.bottom + sep else hueco.top - sep - alto
            val flecha = ((minOf(hueco.center.x, hueco.left + with(densidad) { 110.dp.toPx() })) - x).coerceIn(with(densidad) { 40.dp.toPx() }, ancho - with(densidad) { 40.dp.toPx() })
            Column(
                Modifier.offset(with(densidad) { x.toDp() }, with(densidad) { y.toDp() }).graphicsLayer { translationY = if (vivas) sin(ciclo.value * 2f * PI.toFloat()) * 4.dp.toPx() else 0f }
                    .width(AnchoBurbuja).onSizeChanged { alto = it.height.toFloat() }.medida("caja", "burbujaGuia")
                    .drawBehind {
                        val l = 21.dp.toPx()
                        val c = Offset(flecha, if (abajo) 0f else size.height)
                        rotate(45f, c) { drawRoundRect(ColoresNovedades.Tarjeta, Offset(c.x - l / 2, c.y - l / 2), Size(l, l), CornerRadius(4.5.dp.toPx())) }
                        drawRoundRect(ColoresNovedades.Tarjeta, cornerRadius = CornerRadius(19.5.dp.toPx()))
                    }
                    .clickable(remember { MutableInteractionSource() }, null, onClick = ::seguir).padding(horizontal = 25.5.dp, vertical = 22.5.dp),
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    PasoDe(g.paso, guia.pasos.size)
                    Puntos(g.paso, guia.pasos.size)
                }
                Texto(p.titulo, titulo(30.sp), Modifier.padding(top = 10.5.dp), sinCorte = true)
                TextoGuia(p.texto, texto(19.5.sp, color = ColoresNovedades.Texto, interlineado = 28.sp), Modifier.padding(top = 7.5.dp))
            }
        }
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Brush.verticalGradient(0f to Color.Transparent, 0.3f to Color(0xFF05060A)))) {
            BarraBotones(listOf(Pista("A", if (ultimo) "Entendido" else "Siguiente"), Pista("B", if (ultimo) "Cerrar" else "Omitir guía")), conRaton = true, conMenu = false)
        }
    }
}

private fun LayoutCoordinates.localToRootOrZero(): Offset = runCatching { localToRoot(Offset.Zero) }.getOrDefault(Offset.Zero)

@Composable
private fun TextoGuia(t: String, estilo: TextStyle, modifier: Modifier = Modifier) = Texto(remember(t) { conNegritas(t) }, estilo, modifier)

/** El último paso, al centro: «¡Listo!». */
@Composable
private fun Cierre(p: PasoGuia, paso: Int, total: Int, ultimo: Boolean, alSeguir: () -> Unit, modifier: Modifier) {
    Column(
        modifier.offset(y = (-21).dp).width(600.dp).medida("caja", "cierreGuia").clip(RoundedCornerShape(24.dp)).background(ColoresNovedades.Tarjeta).clickable(remember { MutableInteractionSource() }, null) { }.padding(horizontal = 42.dp, vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PasoDe(paso, total)
        Texto(p.titulo, titulo(42.sp), Modifier.padding(top = 10.5.dp), sinCorte = true)
        TextoGuia(p.texto, texto(19.5.sp, color = ColoresNovedades.Texto, interlineado = 29.sp).copy(textAlign = TextAlign.Center), Modifier.padding(top = 10.5.dp, bottom = 18.dp))
        Puntos(paso, total)
        BotonConGlifo("A", if (ultimo) "Entendido" else "Siguiente", claro = true, Modifier.padding(top = 21.dp), alTocar = alSeguir)
    }
}

@Composable
private fun PasoDe(paso: Int, total: Int) = Texto("PASO ${paso + 1} DE $total", texto(13.5.sp, FontWeight.Bold, AioColores.NaranjaVivo, espaciado = 3.sp), sinCorte = true)

@Composable
private fun Puntos(paso: Int, total: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(7.5.dp)) {
        repeat(total) { i -> Box(if (i == paso) Modifier.size(22.5.dp, 9.dp).clip(CircleShape).background(AioColores.NaranjaVivo) else Modifier.size(9.dp).clip(CircleShape).background(Color(0xFF3A4158))) }
    }
}
