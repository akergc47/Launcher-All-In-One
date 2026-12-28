package com.aio.shell

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
 * En TODAS las pantallas van en el mismo lugar: abajo a la derecha, terminan a [MargenLeyendas] del borde y su centro queda a
 * [CentroLeyendas] del de abajo. Al final siempre están el menú de inicio y, lo último, B ([conMenuInicio]).
 *
 * Las medidas de la propuesta son de 1920 px; AIO se dibuja a 1440: ¾.
 */

/** Dónde van las indicaciones, desde la esquina de abajo a la derecha: el final de la última y el centro de todas. */
val MargenLeyendas: Dp = 48.dp
val CentroLeyendas: Dp = 28.dp

/** Alto de la barra de botones, la misma en toda AIO. */
val AltoBarraBotones: Dp = CentroLeyendas * 2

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

/** ¿Se muestran las teclas? Lo último que se usó fue el teclado o el mouse, no hay control o así se eligió en «Iconos de botones». */
@Composable
fun conTeclas(): Boolean = GlifosBotones.LocalTeclas.current?.invoke() ?: (LocalDespachador.current?.aparato == Aparato.Teclado)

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
        Pildora(GlifosBotones.etiqueta(nombre, familia), modifier, tecla = false, escala, dibujoDe(nombre, familia))
        return
    }
    val tinta = Color(0xFF0D1118)
    Box(modifier.medida("caja", "glifo").size(lado).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(lado)) {
            if (familia == FamiliaControl.PlayStation) simboloPlayStation(nombre, tinta) else letras(GlifosBotones.etiqueta(nombre, familia), tinta, size.minDimension * 0.36f)
        }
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
private fun Pildora(etiqueta: String, modifier: Modifier, tecla: Boolean, escala: Float = 1f, dibujo: Dibujo? = null) {
    val forma = RoundedCornerShape((if (tecla) 5.dp else 6.75.dp) * escala)
    Box(
        modifier.medida("caja", "glifo").height(22.5.dp * escala).widthIn(min = 22.5.dp * escala).clip(forma).background(FondoPildora)
            .let { if (tecla) it.border(1.dp, Color(0xFF59627A), forma) else it }.padding(horizontal = 7.5.dp * escala),
        contentAlignment = Alignment.Center,
    ) {
        val alto = 8.dp * escala
        when {
            dibujo != null -> Canvas(Modifier.size(22.5.dp * escala)) { dibujo(dibujo, AioColores.Texto) }
            !tecla && seDibuja(etiqueta) -> Canvas(Modifier.size(alto * anchoDe(etiqueta), alto)) { letras(etiqueta, AioColores.Texto, size.height) }
            else -> Texto(etiqueta, texto((10.5f * escala).sp, FontWeight.Bold, AioColores.Texto), sinCorte = true)
        }
    }
}

/** El dibujo de los botones que no llevan letra en la marca [f]. */
private fun dibujoDe(nombre: String, f: FamiliaControl): Dibujo? = when (nombre) {
    "Menú" -> if (f == FamiliaControl.Nintendo) Dibujo.Mas else Dibujo.Menu
    "Vista" -> when (f) { FamiliaControl.Xbox -> Dibujo.Vista; FamiliaControl.PlayStation -> Dibujo.Crear; FamiliaControl.Nintendo -> Dibujo.Menos }
    else -> null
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
 * La barra de indicaciones, abajo a la derecha. Las separan 27 dp; si no caben se juntan (hasta 14) y, si ni así, se encoge
 * entera: nunca se corta ni pasa a otra línea. [alto]: lo que ocupa abajo en su pantalla; las indicaciones quedan igual.
 */
@Composable
fun BarraBotones(
    pistas: List<Pista>,
    modifier: Modifier = Modifier,
    color: Color = ColorTextoBarra,
    alto: Dp = AltoBarraBotones,
    /** La línea de 1 px de arriba (la de la propuesta). */
    linea: Boolean = true,
    /** Un clic en una indicación de un solo botón («B Regresar») hace lo mismo que ese botón. */
    conRaton: Boolean = true,
    /** false: aquí el menú de inicio no abre (el asistente, el teclado en pantalla). */
    conMenu: Boolean = true,
    /** Para lo que no llega a los bordes de la pantalla (el teclado en pantalla): cuánto deja a la derecha. */
    margen: Dp = MargenLeyendas,
) {
    val despachador = LocalDespachador.current.takeIf { conRaton }
    val menu = LocalMenuInicio.current.takeIf { conMenu }
    val todas = remember(pistas, menu != null) { if (menu != null) conMenuYAtras(pistas) else pistas.map(::conAtras).sortedBy { it.boton == "B" } }
    // la notificación de descarga: su lugar a la izquierda y, si sobra espacio, su atajo
    val extra = LocalExtraLeyendas.current.takeIf { conMenu && margen == MargenLeyendas } ?: ExtraLeyendas()
    Box(
        modifier.fillMaxWidth().height(alto)
            .let { m -> if (linea) m.drawBehind { drawRect(Color(0xFF1B2030), size = Size(size.width, 1.dp.toPx())) } else m }
            .padding(start = extra.reserva, end = margen),
        contentAlignment = Alignment.BottomEnd,
    ) {
        Layout(
            content = {
                extra.pista?.let { Indicacion(it, color) }
                todas.forEach { p ->
                    val b = botonDe(p.boton)
                    when {
                        menu != null && p.esMenu -> Box(Modifier.clickable(remember { MutableInteractionSource() }, null, onClick = menu.alAbrir)) {
                            Indicacion(p, color)
                            if (menu.sinLeer) com.aio.avisos.PuntoSinLeer(Modifier.align(Alignment.TopStart).offset((-4).dp, (-2).dp))
                        }
                        despachador == null || b == null -> Indicacion(p, color)
                        else -> Box(Modifier.clickable(remember { MutableInteractionSource() }, null) { for (t in listOf(TipoEvento.Pulsar, TipoEvento.Soltar)) despachador.enviar(EventoEntrada(b, t, Aparato.Teclado)) }) { Indicacion(p, color) }
                    }
                }
            },
            modifier = Modifier.medida("caja", MarcaLeyendas).height(minOf(alto, AltoBarraBotones)),
        ) { medibles, limites ->
            val medidos = medibles.map { it.measure(Constraints()) }
            val cabeExtra = extra.pista != null && medidos.sumOf { it.width } + (medidos.size - 1) * 27.dp.roundToPx() <= limites.maxWidth
            val hijos = if (extra.pista != null && !cabeExtra) medidos.drop(1) else medidos
            val huecos = (hijos.size - 1).coerceAtLeast(0)
            val ancho = if (limites.hasBoundedWidth) limites.maxWidth else Int.MAX_VALUE / 4
            val suma = hijos.sumOf { it.width }
            val hueco = if (huecos == 0) 0 else ((ancho - suma) / huecos).coerceIn(14.dp.roundToPx(), 27.dp.roundToPx())
            val largo = suma + huecos * hueco
            val escala = if (largo > ancho && largo > 0) ancho.toFloat() / largo else 1f
            val real = (largo * escala).roundToInt()
            val altoFila = limites.maxHeight
            layout(real, altoFila) {
                var x = 0f
                for (h in hijos) {
                    val y = (altoFila - h.height) / 2
                    if (escala == 1f) h.place(x.roundToInt(), y)
                    else h.placeWithLayer(x.roundToInt(), y) { scaleX = escala; scaleY = escala; transformOrigin = TransformOrigin(0f, 0.5f) }
                    x += (h.width + hueco) * escala
                }
            }
        }
    }
}

/** El nombre con que las pruebas miden dónde quedaron las indicaciones (las de Cine también). */
internal const val MarcaLeyendas = "leyendas"
