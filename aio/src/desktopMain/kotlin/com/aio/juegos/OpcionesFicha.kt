package com.aio.juegos

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aio.cine.tv
import com.aio.cine.tvsp
import com.aio.configuracion.ColoresAjustes
import com.aio.configuracion.ns
import com.aio.entrada.LocalMapaEnfoque
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.CajaCss
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.clavesCss
import com.aio.ui.conGrosor
import com.aio.ui.medida
import com.aio.ui.rellenar
import com.aio.ui.texto
import com.aio.ui.titulo

/*
 * «Opciones» de la página de un juego (X): lo que no lleva botón propio en el diseño U. Es el mismo panel de la derecha de la
 * página de Descubrir. Editar, Partidas y Similares se abren encima y, al cerrarlos, se regresa aquí.
 */

/** Las filas del panel, en su orden, y lo que hace A en cada una. */
internal enum class OpcionFicha(val clave: String, val titulo: String, val conA: String) {
    Favorito("favorito", "Favorito", "Marcar o quitar"),
    Calificar("calificar", "Tu calificación", "Una más"),
    Similares("similares", "Juegos similares", "Ver"),
    Partidas("partidas", "Partidas guardadas", "Abrir"),
    Editar("editar", "Editar datos", "Editar"),
    Ocultar("ocultar", "Ocultar del inicio", "Cambiar");

    companion object { fun de(clave: Any?) = entries.firstOrNull { it.clave == clave } }
}

@Composable
internal fun OpcionesFicha(d: FichaDatos, estado: EstadoFicha, acciones: AccionesFicha, cerrar: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        // un clic fuera del panel lo cierra
        Box(Modifier.fillMaxSize().clicFicha(cerrar))
        Column(Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(760.tv).background(Color(0xFF131723)).clicFicha {}.padding(start = 40.tv, end = 40.tv, top = 56.tv)) {
            Texto("Opciones", titulo(38.tvsp), sinCorte = true)
            Texto(d.nombre, texto(18.tvsp, color = TextoTenue), Modifier.padding(top = 6.tv, bottom = 24.tv), lineas = 1)
            Column(verticalArrangement = Arrangement.spacedBy(10.tv)) {
                Fila(OpcionFicha.Favorito, AioIconos.Corazon, { estado.alternarFavorito(); acciones.alFavorito(estado.favorito) }) {
                    Texto(if (estado.favorito) "Sí" else "No", texto(19.tvsp, FontWeight.SemiBold, ColoresAjustes.Valor), sinCorte = true)
                    CorazonFavorito(estado)
                }
                Fila(OpcionFicha.Calificar, AioIconos.Estrella, { val r = if (estado.calificacion >= 5) 1 else estado.calificacion + 1; estado.calificar(r); acciones.alCalificar(r) }) { Estrellas(estado, acciones) }
                Fila(OpcionFicha.Similares, AioIconos.Capas, { estado.panel = PanelFicha.Similares }) { Flecha() }
                Fila(OpcionFicha.Partidas, AioIconos.Sincronizar, { estado.panel = PanelFicha.Partidas }) { Flecha() }
                Fila(OpcionFicha.Editar, AioIconos.Editar, { estado.panel = PanelFicha.Editar }) { Flecha() }
                Fila(
                    OpcionFicha.Ocultar, AioIconos.Inicio, { estado.oculto = !estado.oculto; acciones.alOcultar(estado.oculto) },
                    detalle = if (estado.oculto) "Oculto: no aparece en el inicio" else "Aparece en el inicio",
                ) { InterruptorFicha(estado.oculto) }
            }
            Spacer(Modifier.height(32.tv))
            // lo que antes llenaba media página: en renglones
            Column(verticalArrangement = Arrangement.spacedBy(12.tv)) {
                d.extras.forEach { x ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 20.tv), horizontalArrangement = Arrangement.spacedBy(20.tv)) {
                        Texto(x.titulo, texto(18.tvsp, color = TextoTenue), sinCorte = true)
                        Texto(x.valor, texto(18.tvsp, FontWeight.SemiBold).copy(textAlign = androidx.compose.ui.text.style.TextAlign.End), Modifier.weight(1f), lineas = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun Flecha() = Texto("›", texto(26.tvsp, FontWeight.SemiBold, ColoresAjustes.Valor.copy(alpha = 0.7f)), sinCorte = true)

/** El interruptor del diseño (48 × 28): verde encendido. */
@Composable
private fun InterruptorFicha(si: Boolean) {
    Box(
        Modifier.medida("caja", "interruptor").size(48.dp, 28.dp).clip(CircleShape).background(if (si) Color(0xFF8BD13F) else Color(0xFF3A4158)).padding(3.dp),
        contentAlignment = if (si) Alignment.CenterEnd else Alignment.CenterStart,
    ) { Box(Modifier.size(22.dp).clip(CircleShape).background(if (si) Color(0xFF12200A) else Color(0xFFF2F4F8))) }
}

/** Una fila de 72 de alto; enfocada, como las pistas de la banda sonora: con el fondo y el borde lilas. */
@Composable
private fun Fila(o: OpcionFicha, icono: ImageVector, alElegir: () -> Unit, detalle: String? = null, valor: @Composable () -> Unit) {
    Row(
        Modifier.medida("caja", "opcion").filaLila(o.clave, 72, alElegir).padding(horizontal = 20.tv),
        horizontalArrangement = Arrangement.spacedBy(16.tv), verticalAlignment = Alignment.CenterVertically,
    ) {
        AioIcono(icono, if (enfocada(o.clave)) Color.White else TextoTenue, 24.tv)
        Column(Modifier.weight(1f)) {
            Texto(o.titulo, texto(21.tvsp, FontWeight.Medium), lineas = 1)
            detalle?.let { Texto(it, texto(16.tvsp, color = TextoTenue), Modifier.padding(top = 2.tv), lineas = 1) }
        }
        valor()
    }
}

/** El fondo de una fila que se elige: gris oscuro y, enfocada, lila con borde de 2 (diseño X). */
@Composable
internal fun Modifier.filaLila(clave: String, alto: Int, alElegir: () -> Unit): Modifier {
    val si = enfocada(clave)
    val forma = RoundedCornerShape(14.tv)
    return this.fillMaxWidth().height(alto.tv).accionFicha(clave, 14.tv, alElegir = alElegir).clip(forma).background(if (si) FocoLila else TarjetaOscura)
        .let { if (si) it.bordeLila(forma) else it }
}

/** Cinco estrellas (un clic pone esa calificación) con su nombre, que rebota cada vez que cambia. */
@Composable
internal fun Estrellas(estado: EstadoFicha, acciones: AccionesFicha) {
    val r = estado.calificacion
    val color = colorCalificacion(r)
    val pop = remember { Animatable(1f) }
    LaunchedEffect(estado.giro) {
        if (estado.giro == 0) return@LaunchedEffect
        pop.snapTo(0f)
        pop.animateTo(1f, tween(400, easing = CubicBezierEasing(0.2f, 1.6f, 0.4f, 1f)))
    }
    val mapa = LocalMapaEnfoque.current
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Texto(
            nombreCalificacion(r), texto(20.ns, FontWeight.SemiBold, if (r == 0) ColoresAjustes.Tenue else color),
            Modifier.graphicsLayer { val e = 0.7f + 0.3f * pop.value; scaleX = e; scaleY = e; alpha = pop.value.coerceIn(0f, 1f) }, sinCorte = true,
        )
        Row {
            for (n in 1..5) {
                val llena = n <= r
                Box(Modifier.medida("caja", "estrella").clicFicha { mapa?.enfocado = OpcionFicha.Calificar.clave; estado.calificar(n); acciones.alCalificar(n) }.padding(horizontal = 2.dp, vertical = 6.dp)) {
                    AioIcono(conGrosor(if (llena) rellenar(AioIconos.Estrella) else AioIconos.Estrella, 1.6f), if (llena) color else AioColores.EstrellaVacia, 22.dp)
                }
            }
        }
    }
}

/** Colores de las chispas del corazón y hacia dónde salen. */
private val Chispas = listOf(
    Triple(Color(0xFFFF4D6D), 0f, -26f), Triple(Color(0xFFFFD34D), 22f, -14f), Triple(Color(0xFFFF4D6D), 24f, 10f),
    Triple(Color(0xFF7C5CFF), 0f, 26f), Triple(Color(0xFFFFD34D), -24f, 10f), Triple(Color(0xFFFF4D6D), -22f, -14f),
)

/** El corazón de Favorito: al marcarlo se llena de rojo con un rebote y suelta seis chispas. */
@Composable
internal fun CorazonFavorito(estado: EstadoFicha) {
    val golpe = remember { Animatable(1f) }
    LaunchedEffect(estado.golpesFavorito) {
        if (estado.golpesFavorito == 0) return@LaunchedEffect
        golpe.snapTo(0f)
        golpe.animateTo(1f, tween(600, easing = LinearEasing))
    }
    CajaCss(Modifier.medida("caja", "fav").size(26.dp), alineacion = Alignment.Center) {
        if (estado.favorito) {
            val rojo = Color(0xFFFF4D6D)
            // heartPop: .3 → 1.35 (55 %) → 1 en 0.55 s
            val t = (golpe.value * 600f / 550f).coerceAtMost(1f)
            val e = clavesCss(t, CubicBezierEasing(0.2f, 1.8f, 0.4f, 1f), 0f to 0.3f, 0.55f to 1.35f, 1f to 1f)
            AioIcono(rellenar(AioIconos.Corazon), rojo, 22.dp, Modifier.graphicsLayer { scaleX = e; scaleY = e })
            if (golpe.value < 1f && estado.chispas) {
                // burst: cada chispa de 6 se va a su lugar, se encoge a .2 y se apaga (0.6 s, ease-out)
                val c = com.aio.ui.EaseOutCss.transform(golpe.value)
                Chispas.forEach { (color, dx, dy) ->
                    Box(
                        Modifier.absolutoCss(izquierda = 10.dp, arriba = 10.dp, ancho = 6.dp, alto = 6.dp)
                            .graphicsLayer {
                                translationX = dx * c * density; translationY = dy * c * density
                                val s = 1f - 0.8f * c
                                scaleX = s; scaleY = s
                                alpha = 1f - c
                            }
                            .clip(CircleShape).background(color),
                    )
                }
            }
        } else {
            AioIcono(AioIconos.Corazon, AioColores.TextoSecundario, 22.dp)
        }
    }
}
