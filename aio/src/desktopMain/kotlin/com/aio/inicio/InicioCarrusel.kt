package com.aio.inicio

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.aio.datos.DatosInicio
import com.aio.datos.EstiloFiltro
import com.aio.datos.GrupoFiltro
import com.aio.datos.JuegoCarrusel
import com.aio.shell.BarraSuperior
import com.aio.shell.PistasInicio
import com.aio.shell.Seccion
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.Avatar
import com.aio.ui.Boton
import com.aio.ui.BotonIcono
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.EaseInOutCss
import com.aio.ui.FilaCss
import com.aio.ui.FondoCompartido
import com.aio.ui.Insignia
import com.aio.ui.Kbd
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.LocalFondoCompartido
import com.aio.ui.LocalSombraTexto
import com.aio.ui.MiniaturaVideo
import com.aio.ui.Sombra
import com.aio.ui.Texto
import com.aio.ui.Vidrio
import com.aio.ui.absolutoCss
import com.aio.ui.degradadoLinealCss
import com.aio.ui.degradadoRadialElipse
import com.aio.ui.fondoMovilCss
import com.aio.ui.medida
import com.aio.ui.pesoCss
import com.aio.ui.reflejoCss
import com.aio.ui.sombraTextoCss
import com.aio.ui.sombras
import com.aio.ui.texto
import com.aio.ui.titulo

/** Fondo del Carrusel: radial-gradient(80% 60% at 50% 40%, #3B2A6A, #0B0D12 70%). */
@Composable
fun FondoCarrusel() {
    Box(
        Modifier.fillMaxSize().background(AioColores.Fondo).drawBehind {
            degradadoRadialElipse(0.8f, 0.6f, 0.5f, 0.4f, Color(0xFF3B2A6A), 0.7f)
        },
    )
}

/**
 * Inicio · Carrusel. Ilustración: diseno/ilustraciones/InicioCarrusel.dc.html.
 * Portadas grandes en carrusel con reflejo (las de los lados más chicas y oscuras), el enfocado al centro con su
 * brillo que pasa y la barra de «listo para jugar»; «Seguir viendo» y «Última canción» arriba a la izquierda y el
 * panel de filtros a la derecha.
 */
@Composable
fun InicioCarrusel(
    datos: DatosInicio,
    juegos: List<JuegoCarrusel>,
    enfocado: Int,
    filtros: List<GrupoFiltro>,
    modifier: Modifier = Modifier,
    mostrarFiltros: Boolean = true,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val ancho = maxWidth
        // Lo que queda detrás del vidrio: el fondo y el carrusel (el panel de filtros tapa portadas)
        val fondo = FondoCompartido(DpSize(maxWidth, maxHeight)) {
            CajaCss(Modifier.fillMaxSize()) {
                FondoCarrusel()
                Carrusel(juegos, enfocado, ancho.value, Modifier.absolutoCss(izquierda = 0.dp, derecha = 0.dp, arriba = 115.dp, alto = 560.dp))
            }
        }
        CompositionLocalProvider(LocalFondoCompartido provides fondo) {
            CajaCss(Modifier.fillMaxSize()) {
                FondoCarrusel()
                ColumnaCss(Modifier.fillMaxWidth()) { BarraSuperior(activa = Seccion.Inicio, ladosIguales = true) }
                Carrusel(juegos, enfocado, ancho.value, Modifier.absolutoCss(izquierda = 0.dp, derecha = 0.dp, arriba = 115.dp, alto = 560.dp))
                juegos.getOrNull(enfocado)?.let { FichaCarrusel(it, Modifier.absolutoCss(izquierda = 0.dp, derecha = 0.dp, arriba = 616.dp)) }
                FilaCss(
                    Modifier.absolutoCss(izquierda = 0.dp, derecha = 0.dp, abajo = 0.dp).padding(horizontal = 32.dp, vertical = 10.dp),
                    separacion = 18.dp,
                    justificar = Justificar.Centro,
                    envolver = true,
                ) {
                    PistasInicio.forEach { p ->
                        FilaCss(separacion = 6.dp) {
                            Kbd(p.boton)
                            Texto(p.accion, texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
                        }
                    }
                }
                ColumnaCss(Modifier.absolutoCss(izquierda = 32.dp, arriba = 78.dp, ancho = 330.dp), separacion = 10.dp) {
                    datos.seguirViendo?.let { s ->
                        TarjetaCarrusel("SEGUIR VIENDO · CINE", s.titulo, "${s.episodio} · ${s.falta}") {
                            MiniaturaVideo(s.color, s.progreso, ancho = 96.dp, alto = 54.dp)
                        }
                    }
                    datos.ultimaCancion?.let { c ->
                        TarjetaCarrusel("ÚLTIMA CANCIÓN · MÚSICA", c.titulo, "${c.artista} · ${c.posicion}") {
                            Box(Modifier.size(54.dp).clip(RoundedCornerShape(10.dp)).background(c.color))
                        }
                    }
                }
                if (mostrarFiltros) PanelFiltros(filtros, Modifier.absolutoCss(derecha = 32.dp, arriba = 66.dp, ancho = 340.dp))
            }
        }
    }
}

/** Escala de cada portada según su distancia al centro (la del centro 1.14). */
private val Escalas = listOf(1.14f, 0.9f, 0.8f, 0.7f, 0.6f, 0.5f, 0.42f)

/**
 * El carrusel: portadas de 240×340 a 105 de distancia (left: calc(50% + 105·k − 120)), más chicas y oscuras hacia
 * los lados, y un velo que oscurece las orillas entre las de los lados y la del centro.
 */
@Composable
private fun Carrusel(juegos: List<JuegoCarrusel>, enfocado: Int, anchoPantalla: Float, modifier: Modifier) {
    CajaCss(modifier) {
        juegos.forEachIndexed { i, j ->
            val k = i - enfocado
            val d = kotlin.math.abs(k).coerceAtMost(Escalas.lastIndex)
            val izquierda = anchoPantalla / 2f + 105f * k - 120f
            PortadaCarrusel(
                j, escala = Escalas[d], enfocada = k == 0,
                modifier = Modifier
                    .absolutoCss(izquierda = izquierda.dp, arriba = 120.dp, ancho = 240.dp, alto = 340.dp)
                    .zIndex(if (k == 0) 10f else (7 - d).toFloat()),
            )
        }
        // velo de las orillas (z-index 7: encima de las de los lados, debajo de la del centro)
        Box(
            Modifier.absolutoCss(arriba = 0.dp, derecha = 0.dp, abajo = 0.dp, izquierda = 0.dp).zIndex(7f).background(
                degradadoLinealCss(
                    90f,
                    0f to AioColores.Fondo.copy(alpha = 0.9f), 0.35f to AioColores.Fondo.copy(alpha = 0f),
                    0.65f to AioColores.Fondo.copy(alpha = 0f), 1f to AioColores.Fondo.copy(alpha = 0.9f),
                ),
            ),
        )
    }
}

/**
 * Portada del carrusel (radio 16, reflejo de 8 abajo). La enfocada: crece a 1.14, contorno blanco de 4 a 4 de
 * distancia, sombra 0 30 60 al 60 %, fondo que se mueve, brillo que la cruza cada 3.6 s y la barra blanca de abajo;
 * no lleva nombre. Las demás: brillo al 60 %.
 */
@Composable
private fun PortadaCarrusel(j: JuegoCarrusel, escala: Float, enfocada: Boolean, modifier: Modifier) {
    val forma = RoundedCornerShape(16.dp)
    var m = modifier.graphicsLayer { scaleX = escala; scaleY = escala }.medida("caja", "cov")
    if (enfocada) {
        m = m
            .drawWithContent {
                drawContent()
                // outline: 4px solid #fff; outline-offset: 4px (sigue el radio)
                val g = 4.dp.toPx()
                val o = 4.dp.toPx() + g / 2
                drawRoundRect(
                    Color.White, Offset(-o, -o), Size(size.width + 2 * o, size.height + 2 * o),
                    CornerRadius(16.dp.toPx() + o), style = Stroke(g),
                )
            }
            .sombras(16f, Sombra(Color.Black.copy(alpha = 0.6f), y = 30f, desenfoque = 60f))
    }
    m = m.reflejoCss(8.dp, 0.7f, 0.18f, brillo = if (enfocada) 1f else 0.6f).clip(forma)
    m = if (j.fondoMovil != null && enfocada && j.portada == null) m.fondoMovilCss(135f, *j.fondoMovil.toTypedArray()) else m.background(j.color)
    CompositionLocalProvider(LocalSombraTexto provides sombraTextoCss(Color.Black.copy(alpha = 0.6f), 0f, 1f, 3f)) {
        CajaCss(m) {
            j.portada?.let { com.aio.ui.ImagenPortada(it, Modifier.fillMaxSize()) }
            if (!enfocada) {
                CajaCss(Modifier.fillMaxSize().padding(10.dp), alineacion = Alignment.BottomStart) {
                    Texto(j.nombre, texto(13.sp, FontWeight.Bold, Color.White, interlineado = 15.6.sp))
                }
            }
            CajaCss(Modifier.fillMaxSize().padding(6.dp), alineacion = Alignment.TopEnd) {
                Insignia(j.tienda.insignia, j.tienda.color)
            }
            if (j.amigos.isNotEmpty()) {
                FilaCss(Modifier.absolutoCss(derecha = 8.dp, abajo = 8.dp).padding(start = 7.dp)) {
                    j.amigos.forEach { (letras, color) -> Avatar(letras, color, cursiva = true, enPortada = true) }
                }
            }
            if (enfocada) {
                Brillo(Modifier.absolutoCss(arriba = 0.dp, derecha = 0.dp, abajo = 0.dp, izquierda = 0.dp))
                BarraLanzamiento(Modifier.absolutoCss(izquierda = 0.dp, derecha = 0.dp, abajo = 0.dp, alto = 4.dp))
            }
        }
    }
}

/** «.glint»: franja de luz a 135° que cruza la portada (0 → 55 % de 3.6 s, ease-in-out). */
@Composable
private fun Brillo(modifier: Modifier) {
    val t = rememberInfiniteTransition(label = "brillo")
    val p = t.animateFloat(
        -1f, 1f,
        infiniteRepeatable(
            keyframes {
                durationMillis = 3600
                -1f at 0 using EaseInOutCss
                1f at 1980
                1f at 3600
            },
        ),
        label = "p",
    )
    Box(
        modifier.graphicsLayer { translationX = p.value * size.width; translationY = p.value * size.height }.background(
            degradadoLinealCss(
                135f,
                0.4f to Color.Transparent, 0.5f to Color.White.copy(alpha = 0.32f), 0.6f to Color.Transparent,
            ),
        ),
    )
}

/** «.launch::after»: barra de 4 abajo con un destello blanco que corre de izquierda a derecha cada 1.4 s. */
@Composable
private fun BarraLanzamiento(modifier: Modifier) {
    val t = rememberInfiniteTransition(label = "barra")
    val p = t.animateFloat(-1f, 1f, infiniteRepeatable(tween(1400, easing = EaseInOutCss), RepeatMode.Restart), label = "p")
    Box(
        modifier.graphicsLayer { translationX = p.value * size.width }.background(
            degradadoLinealCss(90f, 0f to Color.Transparent, 0.5f to Color.White, 1f to Color.Transparent),
        ),
    )
}

/** Nombre del enfocado (Space Grotesk 40), géneros, modos y los botones. */
@Composable
private fun FichaCarrusel(j: JuegoCarrusel, modifier: Modifier) {
    val acento = LocalAioTema.current.acento
    ColumnaCss(modifier, separacion = 6.dp, alinear = AlinearCss.Centro) {
        Texto(j.nombre, titulo(40.sp, espaciado = (-0.5).sp), sinCorte = true)
        FilaCss(separacion = 12.dp, justificar = Justificar.Centro, envolver = true) {
            Texto(j.generos, texto(14.sp, color = AioColores.Apagado), sinCorte = true)
            CajaCss(Modifier.clip(RoundedCornerShape(999.dp)).background(AioColores.Boton).padding(horizontal = 10.dp, vertical = 4.dp)) {
                Texto(j.modos, texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
            }
        }
        FilaCss(Modifier.padding(top = 10.dp), separacion = 10.dp) {
            BotonIcono(AioIconos.Filtro, color = AioColores.Texto, fondo = Color.White.copy(alpha = 0.12f))
            Boton(fondo = acento, relleno = PaddingValues(vertical = 12.dp, horizontal = 26.dp)) {
                AioIcono(AioIconos.Jugar, AioColores.Texto, 18.dp)
                Texto("Jugar", texto(15.sp, FontWeight.Bold), sinCorte = true)
            }
            Boton { Texto("Detalles", texto(14.sp), sinCorte = true) }
            BotonIcono(AioIconos.Corazon, fondo = AioColores.Boton)
        }
    }
}

/** Tarjeta de vidrio de arriba a la izquierda (330 de ancho, radio 16, relleno 10 12 10 10). */
@Composable
private fun TarjetaCarrusel(etiqueta: String, titulo: String, detalle: String, imagen: @Composable () -> Unit) {
    Vidrio(Modifier.width(330.dp), radio = 16.dp, colorFondo = Color(0xFF141821).copy(alpha = 0.45f), capas = false) {
        FilaCss(Modifier.fillMaxWidth().padding(start = 10.dp, top = 10.dp, end = 12.dp, bottom = 10.dp), separacion = 14.dp) {
            imagen()
            ColumnaCss(Modifier.pesoCss(), separacion = 3.dp) {
                Texto(etiqueta, texto(11.sp, FontWeight.ExtraBold, AioColores.TextoVidrio, espaciado = 0.5.sp), sinCorte = true)
                Texto(titulo, texto(15.sp, FontWeight.Bold), lineas = 1)
                Texto(detalle, texto(12.sp, color = AioColores.TextoVidrio), lineas = 1)
            }
            BotonIcono(AioIconos.Jugar, color = Color.White, fondo = Color.White.copy(alpha = 0.18f), redondo = true, tamanoIcono = 16.dp)
        }
    }
}

/** Panel de filtros (vidrio de 340, radio 18, relleno 16, separación 14). */
@Composable
private fun PanelFiltros(grupos: List<GrupoFiltro>, modifier: Modifier) {
    Vidrio(modifier, radio = 18.dp, colorFondo = Color(0xFF141821).copy(alpha = 0.55f), capas = false) {
        ColumnaCss(Modifier.fillMaxWidth().padding(16.dp), separacion = 14.dp) {
            grupos.forEach { g ->
                ColumnaCss(separacion = 8.dp) {
                    Texto(g.titulo.uppercase(), texto(11.sp, FontWeight.Bold, AioColores.Apagado, espaciado = 0.6.sp), sinCorte = true)
                    FilaCss(separacion = 6.dp, envolver = true) {
                        g.opciones.forEach { o -> Chip(o, o in g.elegidos, g.estilo) }
                    }
                }
            }
        }
    }
}

/** «.chip»: 13 px, relleno 7×13, redondo, fondo #1C2130 y letra #C9D0DD; elegido según el estilo del grupo. */
@Composable
fun Chip(texto: String, elegido: Boolean, estilo: EstiloFiltro = EstiloFiltro.Palomita, modifier: Modifier = Modifier) {
    val acento = LocalAioTema.current.acento
    val fondo = when {
        !elegido -> AioColores.Boton
        estilo == EstiloFiltro.Acento -> acento
        else -> Color.White.copy(alpha = 0.18f)
    }
    val etiqueta = if (elegido && estilo == EstiloFiltro.Palomita) "✓ $texto" else texto
    Boton(
        modifier,
        clase = "chip",
        fondo = fondo,
        forma = RoundedCornerShape(999.dp),
        relleno = PaddingValues(vertical = 7.dp, horizontal = 13.dp),
        separacion = 6.dp,
    ) {
        Texto(etiqueta, texto(13.sp, color = if (elegido) Color.White else AioColores.TextoSecundario), sinCorte = true)
    }
}
