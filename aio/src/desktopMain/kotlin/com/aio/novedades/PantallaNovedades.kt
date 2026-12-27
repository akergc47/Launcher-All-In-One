package com.aio.novedades

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.Boton
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.TipoEvento
import com.aio.entrada.verticalConDedo
import com.aio.shell.BarraBotones
import com.aio.shell.GlifoBoton
import com.aio.shell.Pista
import com.aio.ui.AioColores
import com.aio.ui.SonidosNavegacion
import com.aio.ui.Texto
import com.aio.ui.medida
import com.aio.ui.tapaElRaton
import com.aio.ui.texto
import com.aio.ui.titulo
import kotlinx.coroutines.launch

/** Los colores de las novedades (y de las guías): los del diseño aprobado. */
internal object ColoresNovedades {
    val Panel = Color(0xFF131723)
    val Tarjeta = Color(0xFF171B27)
    val Elegida = Color(0xFF232A44)
    val Boton = Color(0xFF242A3B)
    val Texto = Color(0xFFE6E9F0)
    val Tenue = Color(0xFFA9B2C4)
    val Azul = Color(0xFF5AA0FF)
    val Tinta = Color(0xFF0C0E14)
    val TintaNaranja = Color(0xFF1A0F00)
}

/** «NUEVO», «MEJORADO», «CORREGIDO». */
@Composable
internal fun EtiquetaNovedad(t: TipoNovedad) {
    val (fondo, tinta) = when (t) {
        TipoNovedad.NUEVO -> AioColores.Verde to Color(0xFF06130D)
        TipoNovedad.MEJORADO -> ColoresNovedades.Azul to Color(0xFF04101F)
        TipoNovedad.CORREGIDO -> AioColores.NaranjaVivo to ColoresNovedades.TintaNaranja
    }
    Box(Modifier.height(22.5.dp).clip(CircleShape).background(fondo).padding(horizontal = 10.5.dp), contentAlignment = Alignment.Center) {
        Texto(t.name, texto(11.sp, FontWeight.ExtraBold, tinta, espaciado = 0.75.sp), sinCorte = true)
    }
}

/** Un renglón: la etiqueta y qué cambió. */
@Composable
internal fun RenglonNovedad(n: Novedad, tamano: Float = 16.5f, vertical: Dp = 10.5.dp, lineas: Int = 4) {
    Row(Modifier.fillMaxWidth().padding(vertical = vertical), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        EtiquetaNovedad(n.tipo)
        Texto(n.texto, texto(tamano.sp, color = ColoresNovedades.Texto, interlineado = (tamano * 1.4f).sp), Modifier.weight(1f), lineas = lineas)
    }
}

/** Un botón de cápsula con su glifo («A Ver todas las novedades»). */
@Composable
internal fun BotonConGlifo(boton: String, t: String, claro: Boolean, modifier: Modifier = Modifier, alto: Dp = 48.dp, alTocar: () -> Unit) {
    Row(
        modifier.height(alto).clip(CircleShape).background(if (claro) Color.White else ColoresNovedades.Boton)
            .clickable(remember { MutableInteractionSource() }, null, onClick = alTocar).padding(horizontal = 25.5.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
    ) {
        GlifoBoton(boton)
        Texto(t, texto(17.sp, FontWeight.Bold, if (claro) ColoresNovedades.Tinta else AioColores.Texto), sinCorte = true)
    }
}

/**
 * Novedades: a la izquierda las versiones y a la derecha lo que trajo la elegida. ↑ ↓ cambian de versión; A o → entran a su lista (ahí
 * ↑ ↓ la recorren) y B o ← regresan.
 */
@Composable
internal fun PantallaNovedades(versiones: List<VersionNovedades>, alVolver: () -> Unit) {
    var i by remember { mutableIntStateOf(0) }
    var dentro by remember { mutableStateOf(false) }
    val alcance = rememberCoroutineScope()
    val elegida = versiones.getOrNull(i)
    val lista = remember(elegida?.id) { ScrollState(0) }
    ManejarEntrada { e ->
        if (!e.baja) return@ManejarEntrada false
        val pulsar = e.tipo == TipoEvento.Pulsar
        when (e.boton) {
            Boton.Arriba, Boton.Abajo -> {
                val d = if (e.boton == Boton.Arriba) -1 else 1
                if (dentro) alcance.launch { lista.animateScrollTo(lista.value + d * 140, tween(180)) }
                else if (i + d in versiones.indices) { i += d; SonidosNavegacion.mover() }
                true
            }
            Boton.A, Boton.Derecha -> { if (pulsar && !dentro && versiones.isNotEmpty()) { dentro = true; if (e.boton == Boton.A) SonidosNavegacion.elegir() else SonidosNavegacion.mover() }; true }
            Boton.Izquierda -> { if (dentro) { dentro = false; SonidosNavegacion.mover() }; true }
            Boton.B -> { if (pulsar) { SonidosNavegacion.atras(); if (dentro) dentro = false else alVolver() }; true }
            else -> false
        }
    }
    Box(Modifier.fillMaxSize().background(AioColores.Fondo)) {
        Row(Modifier.padding(start = 48.dp, top = 42.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Texto("Novedades", titulo(42.sp), sinCorte = true)
            Texto("Qué cambió en cada actualización", texto(18.sp, color = ColoresNovedades.Tenue), sinCorte = true)
        }
        Row(Modifier.fillMaxSize().padding(start = 48.dp, top = 142.dp, end = 48.dp, bottom = 76.dp), horizontalArrangement = Arrangement.spacedBy(42.dp)) {
            val versionesScroll = rememberScrollState()
            Column(Modifier.width(315.dp).fillMaxHeight().verticalConDedo(versionesScroll), verticalArrangement = Arrangement.spacedBy(10.5.dp)) {
                versiones.forEachIndexed { k, v ->
                    val aqui = k == i
                    Column(
                        Modifier.fillMaxWidth().height(63.dp).clip(RoundedCornerShape(15.dp)).background(if (aqui) ColoresNovedades.Elegida else ColoresNovedades.Tarjeta)
                            .aroNaranja(aqui, 15.dp, if (dentro) 0.45f else 1f)
                            .clickable(remember { MutableInteractionSource() }, null) { i = k; dentro = false; SonidosNavegacion.mover() }.padding(horizontal = 18.dp),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Texto(v.nombre, texto(19.5.sp, FontWeight.Bold), lineas = 1)
                        Texto(v.fechaCorta(), texto(13.5.sp, color = ColoresNovedades.Tenue), Modifier.padding(top = 2.dp), lineas = 1)
                    }
                }
            }
            Column(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(21.dp)).background(ColoresNovedades.Panel).aroNaranja(dentro, 21.dp, 1f)
                    .padding(horizontal = 36.dp, vertical = 30.dp),
            ) {
                if (elegida == null) { Texto("Esta versión no trae notas.", texto(16.5.sp, color = ColoresNovedades.Tenue), sinCorte = true); return@Column }
                Row(horizontalArrangement = Arrangement.spacedBy(15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Texto(elegida.nombre, titulo(39.sp), sinCorte = true)
                    Texto(elegida.fechaLarga(), texto(16.5.sp, color = ColoresNovedades.Tenue), sinCorte = true)
                }
                Column(Modifier.padding(top = 15.dp).weight(1f).fillMaxWidth().verticalConDedo(lista)) { elegida.entradas.forEach { RenglonNovedad(it) } }
            }
        }
        BarraBotones(
            if (dentro) listOf(Pista("↑ ↓", "Recorrer"), Pista("B", "Las versiones")) else listOf(Pista("↑ ↓", "Versión"), Pista("A", "Abrir versión"), Pista("B", "Volver")),
            Modifier.align(Alignment.BottomCenter), conRaton = true,
        )
    }
}

private fun Modifier.aroNaranja(si: Boolean, radio: Dp, alfa: Float): Modifier = if (!si) this else drawWithContent {
    drawContent()
    val g = 2.25.dp.toPx()
    drawRoundRect(AioColores.NaranjaVivo.copy(alpha = alfa), Offset(g / 2, g / 2), Size(size.width - g, size.height - g), CornerRadius(radio.toPx() - g / 2), style = Stroke(g))
}

/** Cuántas caben en la ventana y en el desplegable del menú. */
private const val EnVentana = 5
private const val EnMenu = 3

/** «Esto es lo nuevo»: sale una sola vez al abrir AIO después de actualizar. */
@Composable
internal fun VentanaNovedades(v: VersionNovedades, alVerTodas: () -> Unit, alCerrar: () -> Unit) {
    com.aio.entrada.VentanaAbierta()
    ManejarEntrada(encima = true) { e ->
        if (e.tipo == TipoEvento.Pulsar) when (e.boton) {
            Boton.A -> { SonidosNavegacion.elegir(); alVerTodas() }
            Boton.B -> { SonidosNavegacion.atras(); alCerrar() }
            else -> {}
        }
        // nada pasa a la pantalla de atrás; lo que se suelta, sí
        e.tipo != TipoEvento.Soltar
    }
    val entra = remember { Animatable(0f) }
    LaunchedEffect(Unit) { entra.animateTo(1f, tween(260, easing = FastOutSlowInEasing)) }
    Box(Modifier.fillMaxSize().tapaElRaton().graphicsLayer { alpha = entra.value }.background(Color(0xCC05060A)), contentAlignment = Alignment.Center) {
        Column(
            Modifier.medida("caja", "ventanaNovedades").graphicsLayer { translationY = (1f - entra.value) * 24.dp.toPx() }.width(720.dp).clip(RoundedCornerShape(25.5.dp)).background(ColoresNovedades.Tarjeta)
                .padding(horizontal = 42.dp, vertical = 36.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.height(27.dp).clip(CircleShape).background(AioColores.NaranjaVivo).padding(horizontal = 13.5.dp), contentAlignment = Alignment.Center) {
                    Texto(v.nombre.uppercase(), texto(13.5.sp, FontWeight.ExtraBold, ColoresNovedades.TintaNaranja), sinCorte = true)
                }
                Texto("AIO se actualizó", texto(15.sp, color = ColoresNovedades.Tenue), sinCorte = true)
            }
            Texto("Esto es lo nuevo", titulo(45.sp), Modifier.padding(top = 13.5.dp, bottom = 12.dp), sinCorte = true)
            v.entradas.take(EnVentana).forEach { RenglonNovedad(it, lineas = 2) }
            if (v.entradas.size > EnVentana) Texto(faltan(v.entradas.size - EnVentana), texto(14.sp, color = ColoresNovedades.Tenue), Modifier.padding(top = 4.dp), sinCorte = true)
            Row(Modifier.padding(top = 16.5.dp), horizontalArrangement = Arrangement.spacedBy(13.5.dp)) {
                BotonConGlifo("A", "Ver todas las novedades", claro = true, alTocar = alVerTodas)
                BotonConGlifo("B", "Continuar", claro = false, alTocar = alCerrar)
            }
            Texto("Aparece una sola vez por versión. Siempre puedes volver a verlo en Novedades.", texto(13.5.sp, color = Color(0xFF8892AD)), Modifier.padding(top = 13.5.dp), lineas = 1)
        }
    }
}

private fun faltan(n: Int) = if (n == 1) "Y 1 cambio más." else "Y $n cambios más."

/** Lo principal de la última versión, en el desplegable del menú lateral; el botón lo pone el menú. */
@Composable
internal fun ResumenNovedades(v: VersionNovedades?, alVerTodas: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 7.dp, vertical = 5.5.dp)) {
        if (v != null) {
            Texto("${v.nombre} · ${v.fechaCorta().substringBeforeLast(' ')}".uppercase(), texto(13.sp, FontWeight.Bold, AioColores.NaranjaVivo, espaciado = 1.5.sp), sinCorte = true)
            v.entradas.take(EnMenu).forEach { RenglonNovedad(it, tamano = 14.5f, vertical = 7.dp, lineas = 3) }
        }
        BotonConGlifo("A", "Ver todas las novedades", claro = true, Modifier.padding(top = 5.dp).fillMaxWidth(), alto = 42.dp, alTocar = alVerTodas)
    }
}
