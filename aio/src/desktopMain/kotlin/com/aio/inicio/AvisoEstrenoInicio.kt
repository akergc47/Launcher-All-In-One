package com.aio.inicio

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.cine.TextoQueCabe
import com.aio.cine.calendario.AvisoEstreno
import com.aio.cine.calendario.TextosEstreno
import com.aio.ui.AioColores
import com.aio.ui.ImagenPortadaEscalada
import com.aio.ui.Texto
import com.aio.ui.hazNaranja
import com.aio.ui.medida
import com.aio.ui.texto
import com.aio.ui.titulo

/** Lo que el Inicio muestra de las series que están por estrenarse. */
class AvisoInicio(
    /** A lo más [AvisosEnInicio], la más cercana primero. */
    val avisos: List<AvisoEstreno>,
    /** Hay más de las que caben: sale «Ver más · calendario». */
    val hayMas: Boolean = false,
    /** La hora, de 0 a 24. */
    val en24: Boolean = false,
    val alAbrir: (AvisoEstreno) -> Unit = {},
    /** «Ver más»: el Calendario de Cine. */
    val alVerMas: () -> Unit = {},
)

/** El margen naranja, alrededor de la tarjeta. */
private val Marco = 3.75.dp
/** 810 × 230 en una pantalla de 1920 × 1080. */
internal val AnchoAviso = 607.5.dp
internal val AltoAviso = 172.5.dp
private val AnchoImagenAviso = 292.5.dp
private val RadioAviso = 18.dp
private val EntreAvisos = 13.5.dp
internal val MargenAvisos = 48.dp
/** Hasta dónde llega de abajo la última. */
internal val AbajoAvisos = 92.dp
/** Donde terminan a la derecha: el carrusel se centra en lo que queda. */
internal val FinAvisos = MargenAvisos + AnchoAviso

/**
 * Las series que sigues y están por estrenar episodio (hoy, mañana o pasado mañana, en México), a la izquierda del Inicio: dos a lo
 * más, una debajo de otra; si hay otras, «Ver más · calendario». [foco]: cuál tiene el enfoque (o [VerMasAvisos]); null: ninguna.
 * El margen naranja va en la enfocada y, si no hay ninguna, en la más cercana: se ve con solo entrar al Inicio.
 */
@Composable
internal fun AvisosEstreno(a: AvisoInicio, foco: Int?, modifier: Modifier = Modifier, animacion: Boolean = true) {
    // entran desde abajo, una sola vez
    val entrada = remember { Animatable(if (animacion) 0f else 1f) }
    LaunchedEffect(Unit) { entrada.animateTo(1f, tween(320, easing = FastOutSlowInEasing)) }
    Column(modifier.graphicsLayer { alpha = entrada.value; translationY = (1f - entrada.value) * 18.dp.toPx() }, verticalArrangement = Arrangement.spacedBy(EntreAvisos)) {
        a.avisos.forEachIndexed { i, x ->
            key(x.estreno.clave) { TarjetaAvisoEstreno(a, x, enfocada = foco == i, encendida = if (foco == null || foco == VerMasAvisos) i == 0 else foco == i) }
        }
        if (a.hayMas) {
            val si = foco == VerMasAvisos
            Box(
                Modifier.medida("caja", "verMasAvisos").height(39.dp).clip(CircleShape).background(if (si) Color.White else Color(0xFF1B2030))
                    .clickable(remember { MutableInteractionSource() }, null, onClick = a.alVerMas).padding(horizontal = 19.5.dp),
                contentAlignment = Alignment.Center,
            ) { Texto("Ver más · calendario", texto(15.sp, FontWeight.SemiBold, if (si) AioColores.FondoOscuro else AioColores.Texto), sinCorte = true) }
        }
    }
}

/** Una serie: su imagen a lo ancho y, a su derecha, cuándo, cuál episodio y a qué hora. */
@Composable
private fun TarjetaAvisoEstreno(a: AvisoInicio, aviso: AvisoEstreno, enfocada: Boolean, encendida: Boolean) {
    val e = aviso.estreno
    val foco by animateFloatAsState(if (enfocada) 1f else 0f, tween(160), label = "aviso")
    // sin el enfoque el margen se ve igual de claro, con el resplandor un poco más bajo
    val luz by animateFloatAsState(if (enfocada) 1f else if (encendida) 0.8f else 0f, tween(220), label = "luz")
    val forma = RoundedCornerShape(RadioAviso)
    var m = Modifier.medida("caja", "aviso").graphicsLayer { val s = 1f + 0.02f * foco; scaleX = s; scaleY = s; alpha = if (encendida) 1f else 0.85f }.size(AnchoAviso, AltoAviso)
    if (encendida || luz > 0f) m = m.hazNaranja(RadioAviso + Marco, Marco) { luz }
    Row(
        m.padding(Marco).clip(forma).background(Color(0xFF171B27)).clickable(remember { MutableInteractionSource() }, null) { a.alAbrir(aviso) },
    ) {
        Box(Modifier.width(AnchoImagenAviso).fillMaxHeight().background(com.aio.cine.colorDe(e.id))) {
            (e.imagen ?: e.fondo ?: e.poster)?.takeIf { it.isNotBlank() }?.let { ImagenPortadaEscalada(it, AnchoImagenAviso, AltoAviso - Marco * 2, Modifier.fillMaxSize()) }
        }
        Column(Modifier.fillMaxSize().padding(horizontal = 22.5.dp), verticalArrangement = Arrangement.Center) {
            val ancho = AnchoAviso - Marco * 2 - AnchoImagenAviso - 45.dp
            Texto(cuando(aviso), texto(12.sp, FontWeight.Bold, AioColores.NaranjaVivo, espaciado = 2.25.sp), sinCorte = true)
            TextoQueCabe(e.nombre, titulo(29.sp), ancho, Modifier.padding(top = 4.dp), minimo = 0.6f)
            Texto(listOfNotNull(e.codigo, e.nombreEpisodio?.takeIf { it.isNotBlank() }?.let { "«$it»" }).joinToString(" · ").ifEmpty { "Nuevo episodio" }, texto(17.sp, color = Color(0xFFE6E9F0)), Modifier.padding(top = 3.dp), lineas = 1)
            Texto(e.hora?.let { TextosEstreno.hora(it, a.en24) } ?: "Hora por confirmar", texto(15.sp, color = AioColores.Apagado), Modifier.padding(top = 7.dp), lineas = 1)
            if (enfocada) Row(Modifier.padding(top = 9.dp), horizontalArrangement = Arrangement.spacedBy(7.5.dp), verticalAlignment = Alignment.CenterVertically) {
                com.aio.shell.GlifoBoton("A")
                Texto("Ver la serie", texto(15.sp), sinCorte = true)
            }
        }
    }
}

/** «SE ESTRENA HOY», «SE ESTRENA MAÑANA», «FALTAN 2 DÍAS». */
private fun cuando(a: AvisoEstreno): String = (if (a.dias <= 1) "Se estrena ${a.cuenta.lowercase()}" else a.cuenta).uppercase()
