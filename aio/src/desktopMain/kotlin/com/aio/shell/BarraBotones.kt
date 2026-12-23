package com.aio.shell

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.EventoEntrada
import com.aio.entrada.TipoEvento
import com.aio.entrada.FamiliaControl
import com.aio.entrada.LocalDespachador
import com.aio.ui.AioColores
import com.aio.ui.GlifosBotones
import com.aio.ui.Justificar
import com.aio.ui.Texto
import com.aio.ui.medida
import com.aio.ui.texto
import kotlin.math.roundToInt

/*
 * Las indicaciones de botones de toda AIO (propuesta N, «Todo en una lista»): la cruceta dibujada con las direcciones que
 * valen en blanco, A verde, B rojo, X azul e Y amarillo en círculos, y LB/RB, LT/RT, L3/R3, Vista y Menú en píldoras, cada
 * uno con lo que hace a la derecha. Las pantallas escriben los botones de Xbox («A», «LB · RB», «↑ ↓», «Mantener L3») y
 * aquí salen con los del control elegido: los símbolos y colores de PlayStation, los de Nintendo por su posición o, si lo
 * último que se usó fue el teclado o el mouse, las teclas.
 *
 * Solo Cine conserva las de antes ([FilaPistas] y Kbd): su diseño no cambia.
 *
 * Las medidas de la propuesta son de 1920 px; AIO se dibuja a 1440: ¾.
 */

/** Alto de la barra en las pantallas de AIO y en Configuración (la de la propuesta, con más aire). */
val AltoBarraBotones: Dp = 48.dp
val AltoBarraAjustes: Dp = 72.dp

/** Lo que mide un círculo de botón. */
private val LadoGlifo = 24.dp

private val ColorTextoBarra = Color(0xFFD4DAE6)
private val FondoPildora = Color(0xFF2A3042)
private val Verde = Color(0xFF3FCF8E)
private val Rojo = Color(0xFFFF6B6B)
private val Amarillo = Color(0xFFF2C14E)
private val Azul = Color(0xFF6CA8FF)
private val Rosa = Color(0xFFF08FD0)

/** Una parte de una indicación: un botón, la cruceta con unas direcciones o una palabra («Mantener»). */
internal sealed interface ParteIndicacion {
    data class BotonDe(val nombre: String) : ParteIndicacion
    data class Cruceta(val direcciones: Set<Boton>) : ParteIndicacion
    data class Palabra(val texto: String) : ParteIndicacion
}

private val Flechas = mapOf('↑' to Boton.Arriba, '↓' to Boton.Abajo, '←' to Boton.Izquierda, '→' to Boton.Derecha)
private val NombresBotones = setOf("A", "B", "X", "Y", "LB", "RB", "LT", "RT", "L3", "R3", "Vista", "View", "Menú", "Guía", "≡")

/** «Mantener L3» → la palabra y el botón; «LB · RB» → dos botones; «↑ ↓» → una cruceta con las dos encendidas. */
internal fun partesDe(boton: String): List<ParteIndicacion> {
    val partes = mutableListOf<ParteIndicacion>()
    for (t in boton.split(' ', '·', '/').filter { it.isNotBlank() }) {
        val dirs = t.mapNotNull { Flechas[it] }
        val ultima = partes.lastOrNull()
        when {
            dirs.isNotEmpty() && dirs.size == t.length ->
                if (ultima is ParteIndicacion.Cruceta) partes[partes.lastIndex] = ParteIndicacion.Cruceta(ultima.direcciones + dirs)
                else partes += ParteIndicacion.Cruceta(dirs.toSet())
            t in NombresBotones -> partes += ParteIndicacion.BotonDe(if (t == "View") "Vista" else if (t == "≡") "Menú" else t)
            t == "Mantener" || t == "y" -> partes += ParteIndicacion.Palabra(t)
            // una tecla escrita tal cual («Enter», «Ctrl+Alt+S»)
            else -> partes += ParteIndicacion.BotonDe(t)
        }
    }
    return partes
}

/** El botón de una indicación de uno solo («B»); null si son varios o una dirección. */
private fun botonDe(t: String): Boton? = when (t) { "A" -> Boton.A; "B" -> Boton.B; "X" -> Boton.X; "Y" -> Boton.Y; "≡" -> Boton.Menu; else -> null }

/** La tecla que hace lo mismo que cada botón (ver entrada/Entrada.kt). */
internal val TeclaDe = mapOf(
    "A" to "Enter", "B" to "Esc", "X" to "X", "Y" to "F", "LB" to "Q", "RB" to "E", "LT" to "RePág", "RT" to "AvPág",
    "Vista" to "V", "Menú" to "Inicio", "Guía" to "Inicio", "L3" to "M", "R3" to "P",
)

/** ¿Se muestran las teclas? (lo último que se usó fue el teclado o el mouse). */
@Composable
fun conTeclas(): Boolean = LocalDespachador.current?.aparato == Aparato.Teclado

/** El color del botón de cara [nombre] (el de Xbox) en la marca [f]; null si no es de cara. */
internal fun colorDeCara(nombre: String, f: FamiliaControl): Color? = when (f) {
    FamiliaControl.Xbox -> when (nombre) { "A" -> Verde; "B" -> Rojo; "X" -> Azul; "Y" -> Amarillo; else -> null }
    // ✕ azul, ○ rojo, □ rosa, △ verde
    FamiliaControl.PlayStation -> when (nombre) { "A" -> Azul; "B" -> Rojo; "X" -> Rosa; "Y" -> Verde; else -> null }
    // por la posición: donde Xbox tiene la A, Nintendo tiene la B (amarilla), y su A es roja
    FamiliaControl.Nintendo -> when (nombre) { "A" -> Amarillo; "B" -> Rojo; "X" -> Verde; "Y" -> Azul; else -> null }
}

/**
 * Un botón (con el nombre de Xbox) como se ve en el control elegido o su tecla. [familia]: para mostrar los de una marca en
 * particular; [comoTecla]: la tecla en lugar del botón (de fábrica, según lo último que se usó).
 */
@Composable
fun GlifoBoton(
    nombre: String,
    modifier: Modifier = Modifier,
    familia: FamiliaControl = GlifosBotones.Local.current,
    comoTecla: Boolean = conTeclas(),
    lado: Dp = LadoGlifo,
) {
    val escala = lado / LadoGlifo
    if (comoTecla || nombre !in NombresBotones) {
        Pildora(TeclaDe[nombre] ?: nombre, modifier, tecla = true, escala)
        return
    }
    val color = colorDeCara(nombre, familia)
    if (color == null) {
        val etiqueta = when {
            nombre == "Menú" && familia != FamiliaControl.Nintendo -> "≡"
            else -> GlifosBotones.etiqueta(nombre, familia)
        }
        Pildora(etiqueta, modifier, tecla = false, escala)
        return
    }
    val tinta = Color(0xFF0D1118)
    Box(modifier.medida("caja", "glifo").size(lado).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
        if (familia == FamiliaControl.PlayStation) Canvas(Modifier.size(lado)) { simboloPlayStation(nombre, tinta) }
        else Texto(GlifosBotones.etiqueta(nombre, familia), texto((11.25f * escala).sp, FontWeight.Bold, tinta), sinCorte = true)
    }
}

private fun DrawScope.simboloPlayStation(nombre: String, tinta: Color) {
    val c = center
    val r = size.minDimension * 0.24f
    val grueso = size.minDimension * 0.085f
    when (nombre) {
        "A" -> {
            drawLine(tinta, Offset(c.x - r, c.y - r), Offset(c.x + r, c.y + r), grueso, StrokeCap.Round)
            drawLine(tinta, Offset(c.x + r, c.y - r), Offset(c.x - r, c.y + r), grueso, StrokeCap.Round)
        }
        "B" -> drawCircle(tinta, r * 1.08f, c, style = Stroke(grueso))
        "X" -> drawRect(tinta, Offset(c.x - r * 0.95f, c.y - r * 0.95f), Size(r * 1.9f, r * 1.9f), style = Stroke(grueso))
        else -> {
            val p = androidx.compose.ui.graphics.Path().apply {
                moveTo(c.x, c.y - r * 1.2f); lineTo(c.x + r * 1.15f, c.y + r * 0.8f); lineTo(c.x - r * 1.15f, c.y + r * 0.8f); close()
            }
            drawPath(p, tinta, style = Stroke(grueso))
        }
    }
}

/** LB, L3, Vista…: píldora de 30 (radio 9) en gris azulado. Una [tecla] lleva además su borde, como la de un teclado. */
@Composable
private fun Pildora(etiqueta: String, modifier: Modifier, tecla: Boolean, escala: Float = 1f) {
    val forma = RoundedCornerShape((if (tecla) 5.dp else 6.75.dp) * escala)
    Box(
        modifier.medida("caja", "glifo").height(22.5.dp * escala).widthIn(min = 22.5.dp * escala).clip(forma).background(FondoPildora)
            .let { if (tecla) it.border(1.dp, Color(0xFF59627A), forma) else it }.padding(horizontal = 7.5.dp * escala),
        contentAlignment = Alignment.Center,
    ) { Texto(etiqueta, texto((10.5f * escala).sp, FontWeight.Bold, AioColores.Texto), sinCorte = true) }
}

/** Una tecla o combinación escrita tal cual («Ctrl+Alt+S», «Presiona…»). */
@Composable
fun TeclaEscrita(etiqueta: String, modifier: Modifier = Modifier) = Pildora(etiqueta, modifier, tecla = true)

/** La cruceta (o las cuatro flechas del teclado) con [activas] en blanco. */
@Composable
fun Cruceta(activas: Set<Boton>, modifier: Modifier = Modifier, comoTecla: Boolean = conTeclas(), lado: Dp = 33.dp) {
    Canvas(modifier.medida("caja", "cruceta").size(lado)) {
        val u = size.width / 56f
        fun caja(x: Float, y: Float, w: Float, h: Float, c: Color, r: Float = 0f) =
            drawRoundRect(c, Offset(x * u, y * u), Size(w * u, h * u), CornerRadius(r * u))
        fun color(b: Boton) = if (b in activas) Color.White else Color(0xFF3A4158)
        if (comoTecla) {
            caja(20f, 11f, 16f, 16f, color(Boton.Arriba), 4f)
            caja(1f, 30f, 16f, 16f, color(Boton.Izquierda), 4f)
            caja(20f, 30f, 16f, 16f, color(Boton.Abajo), 4f)
            caja(39f, 30f, 16f, 16f, color(Boton.Derecha), 4f)
            return@Canvas
        }
        val cuerpo = Color(0xFF242A3B)
        caja(20f, 4f, 16f, 48f, cuerpo)
        caja(4f, 20f, 48f, 16f, cuerpo)
        caja(23f, 7f, 10f, 11f, color(Boton.Arriba))
        caja(23f, 38f, 10f, 11f, color(Boton.Abajo))
        caja(7f, 23f, 11f, 10f, color(Boton.Izquierda))
        caja(38f, 23f, 11f, 10f, color(Boton.Derecha))
    }
}

/** Los botones de una indicación («LB · RB», «Mantener L3», «↑ ↓»). */
@Composable
fun BotonesDe(boton: String, modifier: Modifier = Modifier, familia: FamiliaControl = GlifosBotones.Local.current, comoTecla: Boolean = conTeclas()) {
    val partes = remember(boton) { partesDe(boton) }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        for (p in partes) when (p) {
            is ParteIndicacion.BotonDe -> GlifoBoton(p.nombre, familia = familia, comoTecla = comoTecla)
            is ParteIndicacion.Cruceta -> Cruceta(p.direcciones, comoTecla = comoTecla)
            is ParteIndicacion.Palabra -> Texto(p.texto, texto(12.sp, color = AioColores.Apagado), sinCorte = true)
        }
    }
}

/** Una indicación suelta: sus botones y lo que hacen. [destacada]: en negritas (lo propio de lo que está enfocado). */
@Composable
fun Indicacion(p: Pista, color: Color = ColorTextoBarra, destacada: Boolean = false) {
    Row(horizontalArrangement = Arrangement.spacedBy(7.5.dp), verticalAlignment = Alignment.CenterVertically) {
        BotonesDe(p.boton)
        Texto(
            GlifosBotones.texto(p.accion, GlifosBotones.Local.current),
            texto(14.25.sp, if (destacada || p.destacada) FontWeight.Bold else FontWeight.Normal, color), sinCorte = true,
        )
    }
}

/**
 * La barra de indicaciones. Las separa 33 dp; si no caben se juntan (hasta 14) y, si ni así, se encoge entera: nunca se
 * corta ni pasa a otra línea. [final]: algo al extremo derecho. [reservarMenu]: deja lugar al acceso al menú lateral (abajo
 * a la izquierda en toda la app); false si la barra no está abajo a la izquierda.
 */
@Composable
fun BarraBotones(
    pistas: List<Pista>,
    modifier: Modifier = Modifier,
    llenar: Boolean = true,
    color: Color = ColorTextoBarra,
    alto: Dp = AltoBarraBotones,
    relleno: PaddingValues = PaddingValues(horizontal = 32.dp),
    justificar: Justificar = Justificar.Inicio,
    separacion: Dp = 33.dp,
    final: (@Composable () -> Unit)? = null,
    reservarMenu: Boolean = true,
    /** La línea de 1 px de arriba (la de la propuesta). */
    linea: Boolean = false,
    /** Un clic en una indicación de un solo botón («B Regresar») hace lo mismo que ese botón. */
    conRaton: Boolean = false,
) {
    val despachador = LocalDespachador.current.takeIf { conRaton }
    val reserva = if (reservarMenu && justificar == Justificar.Inicio && LocalReservaMenu.current > 0.dp) AnchoAccesoMenu + 16.dp else 0.dp
    val inicio = relleno.calculateStartPadding(LayoutDirection.Ltr) + reserva
    Box(
        modifier.let { if (llenar) it.fillMaxWidth() else it }.height(alto)
            .let { m -> if (linea) m.drawBehind { drawRect(Color(0xFF1B2030), size = Size(size.width, 1.dp.toPx())) } else m }
            .padding(start = inicio, end = relleno.calculateEndPadding(LayoutDirection.Ltr)),
    ) {
        Layout(
            content = {
                pistas.forEach { p ->
                    val b = botonDe(p.boton)
                    if (despachador == null || b == null) Indicacion(p, color)
                    else Box(Modifier.clickable(remember { MutableInteractionSource() }, null) { for (t in listOf(TipoEvento.Pulsar, TipoEvento.Soltar)) despachador.enviar(EventoEntrada(b, t, Aparato.Teclado)) }) { Indicacion(p, color) }
                }
                final?.invoke()
            },
            modifier = (if (llenar) Modifier.fillMaxWidth() else Modifier).align(Alignment.CenterStart),
        ) { medibles, limites ->
            val hijos = medibles.map { it.measure(Constraints()) }
            val filas = if (final != null) hijos.dropLast(1) else hijos
            val ultimo = if (final != null) hijos.last() else null
            val huecos = (filas.size - 1).coerceAtLeast(0)
            val minimo = 14.dp.roundToPx()
            val ancho = if (limites.hasBoundedWidth) limites.maxWidth else Int.MAX_VALUE / 4
            val suma = filas.sumOf { it.width }
            var libre = ancho - (ultimo?.let { it.width + 24.dp.roundToPx() } ?: 0)
            // sin lugar para lo de la derecha, se quita antes que encoger los botones
            val conUltimo = ultimo != null && suma + huecos * minimo <= libre
            if (!conUltimo) libre = ancho
            val hueco = if (huecos == 0) 0 else ((libre - suma) / huecos).coerceIn(minimo, separacion.roundToPx())
            val largo = suma + huecos * hueco
            val escala = if (largo > libre && largo > 0) libre.toFloat() / largo else 1f
            val alto = hijos.maxOfOrNull { it.height } ?: 0
            val real = (largo * escala).roundToInt()
            layout(if (llenar) ancho else real, alto) {
                var x = when (justificar) { Justificar.Centro -> (ancho - real) / 2f; Justificar.Fin -> (ancho - real).toFloat(); else -> 0f }
                if (!llenar) x = 0f
                for (h in filas) {
                    val px = x.roundToInt()
                    if (escala == 1f) h.place(px, (alto - h.height) / 2)
                    else h.placeWithLayer(px, (alto - h.height) / 2) { scaleX = escala; scaleY = escala; transformOrigin = TransformOrigin(0f, 0.5f) }
                    x += (h.width + hueco) * escala
                }
                if (conUltimo && ultimo != null) ultimo.place(ancho - ultimo.width, (alto - ultimo.height) / 2)
            }
        }
    }
}
