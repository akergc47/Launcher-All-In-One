package com.aio.inicio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.datos.DatosInicio
import com.aio.datos.JuegoReciente
import com.aio.datos.SeguirViendo
import com.aio.datos.UltimaCancion
import com.aio.shell.BarraSuperior
import com.aio.shell.FilaPistas
import com.aio.shell.PistasInicio
import com.aio.shell.Seccion
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.Boton
import com.aio.ui.BotonIcono
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Justificar
import com.aio.ui.FondoCompartido
import com.aio.ui.LocalAioTema
import com.aio.ui.LocalFondoCompartido
import com.aio.ui.Portada
import com.aio.ui.Texto
import com.aio.ui.Vidrio
import com.aio.ui.LocalSombraTexto
import com.aio.ui.bordePunteadoCss
import com.aio.ui.degradadoLinealCss
import com.aio.ui.filtroDesenfoque
import com.aio.ui.medida
import com.aio.ui.pesoCss
import com.aio.ui.sombraTextoCss
import com.aio.ui.texto
import com.aio.ui.titulo

/**
 * Inicio · A: Consola (de fábrica). Ilustración: diseno/ilustraciones/Main.dc.html.
 * Arriba la barra; luego los últimos juegos (el enfocado crece), la ficha del enfocado,
 * «Seguir viendo» y «Última canción» en vidrio, y las pistas del control abajo.
 */
@Composable
fun InicioConsola(datos: DatosInicio, enfocado: Int = 0, modifier: Modifier = Modifier) {
    val juego = datos.recientes.getOrNull(enfocado) ?: datos.recientes.firstOrNull()
    val colorArte = juego?.color ?: Color(0xFF7A2E2E)
    BoxWithConstraints(modifier.fillMaxSize().background(AioColores.Fondo)) {
        val tamano = DpSize(maxWidth, maxHeight)
        val fondo = FondoCompartido(tamano) { FondoInicio(colorArte) }
        CompositionLocalProvider(LocalFondoCompartido provides fondo) {
            fondo.dibujar()
            Column(Modifier.fillMaxSize()) {
                BarraSuperior(activa = Seccion.Inicio)
                // Fila de portadas: relleno 24 32 12, margin-top −10 (todo lo de abajo sube 10), separación 14
                FilaCss(
                    Modifier.offset(y = (-10).dp).padding(start = 32.dp, end = 32.dp, top = 24.dp, bottom = 12.dp),
                    separacion = 14.dp,
                ) {
                    datos.recientes.forEachIndexed { i, j ->
                        Portada(
                            nombre = j.nombre,
                            detalle = j.horas,
                            color = j.color,
                            insignia = j.tienda.insignia,
                            colorInsignia = j.tienda.color,
                            enfocada = i == enfocado,
                        )
                    }
                    MosaicoBiblioteca(datos.totalBiblioteca)
                }
                if (juego != null) FichaJuego(juego, Modifier.offset(y = (-10).dp))
                FilaCss(
                    Modifier.offset(y = (-10).dp).fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 30.dp),
                    separacion = 14.dp,
                    envolver = true,
                ) {
                    datos.seguirViendo?.let { TarjetaSeguirViendo(it) }
                    datos.ultimaCancion?.let { TarjetaUltimaCancion(it) }
                }
                Spacer(Modifier.weight(1f))
                FilaPistas(PistasInicio)
            }
        }
    }
}

/** Ficha del juego enfocado: nombre (Space Grotesk 44), datos, calificación y botones. Ancho máximo 760. */
@Composable
private fun FichaJuego(juego: JuegoReciente, modifier: Modifier = Modifier) {
    val acento = LocalAioTema.current.acento
    ColumnaCss(
        modifier.widthIn(max = 760.dp).padding(start = 32.dp, end = 32.dp, top = 26.dp),
        separacion = 10.dp,
    ) {
        Texto(juego.nombre, titulo(44.sp, espaciado = (-0.5).sp))
        FilaCss(separacion = 12.dp, envolver = true) {
            FilaCss(separacion = 6.dp) {
                CajaCss(Modifier.clip(RoundedCornerShape(6.dp)).background(juego.tienda.color).padding(horizontal = 7.dp, vertical = 2.dp)) {
                    Texto(juego.tienda.insignia, texto(11.sp, FontWeight.ExtraBold, AioColores.TextoSecundario), sinCorte = true)
                }
                Texto("${juego.tienda.nombre} · ${juego.estado}", texto(color = AioColores.TextoSecundario), sinCorte = true)
            }
            Texto(juego.horasJugadas, texto(color = AioColores.TextoSecundario), sinCorte = true)
            juego.faltan?.let { Texto(it, texto(color = AioColores.TextoSecundario), sinCorte = true) }
            FilaCss(separacion = 2.dp) {
                repeat(5) { k -> EstrellaCalificacion(llena = k < juego.estrellas) }
            }
        }
        FilaCss(Modifier.padding(top = 6.dp), separacion = 10.dp) {
            Boton(fondo = acento, relleno = PaddingValues(vertical = 12.dp, horizontal = 26.dp)) {
                AioIcono(AioIconos.Jugar, AioColores.Texto, 18.dp)
                Texto("Jugar", texto(15.sp, FontWeight.Bold), sinCorte = true)
            }
            Boton { Texto("Detalles", texto(14.sp), sinCorte = true) }
            BotonIcono(AioIconos.Corazon, fondo = AioColores.Boton)
            BotonIcono(AioIconos.MasOpciones, fondo = AioColores.Boton)
        }
    }
}

/** Fondo de la ilustración: degradado de 600 px y el arte del juego desenfocado (blur 6, escala 1.05). */
@Composable
fun FondoInicio(colorArte: Color) {
    val oscuro = Color(0xFF2A0E10)
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxWidth().height(600.dp).background(
                degradadoLinealCss(180f, 0f to Color(0xFF4A1616), 0.55f to oscuro, 1f to AioColores.Fondo),
            ),
        )
        val d = LocalDensity.current.density
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { scaleX = 1.05f; scaleY = 1.05f; renderEffect = filtroDesenfoque(6f, d) }
                .background(degradadoLinealCss(135f, 0f to colorArte, 1f to oscuro))
                .background(
                    degradadoLinealCss(
                        0f,
                        0f to AioColores.Fondo,
                        0.4f to AioColores.Fondo.copy(alpha = 0.7f),
                        1f to AioColores.Fondo.copy(alpha = 0.2f),
                    ),
                ),
        )
    }
}

@Composable
private fun EstrellaCalificacion(llena: Boolean) {
    val color = if (llena) AioColores.Amarillo else AioColores.EstrellaVacia
    Box(Modifier.size(18.dp)) {
        if (llena) AioIcono(com.aio.ui.rellenar(AioIconos.Estrella), color, 18.dp)
        else AioIcono(AioIconos.Estrella, color, 18.dp)
    }
}

/** Último mosaico de la fila: «Biblioteca · Ver los N», borde punteado de 1.5 #3A4357. */
@Composable
private fun MosaicoBiblioteca(total: Int) {
    // button.cov con font:inherit (14 px normal) pero con el text-shadow de .cov
    CompositionLocalProvider(LocalSombraTexto provides sombraTextoCss(Color.Black.copy(alpha = 0.6f), 0f, 1f, 3f)) {
        ColumnaCss(
            Modifier.medida("caja", "cov").size(132.dp, 186.dp).clip(RoundedCornerShape(12.dp)).background(AioColores.Tarjeta)
                .bordePunteadoCss(1.5.dp, AioColores.BordeTenue, 12.dp),
            separacion = 10.dp,
            alinear = Alignment.CenterHorizontally,
            justificar = Justificar.Centro,
        ) {
            AioIcono(AioIconos.Biblioteca, AioColores.Texto, 30.dp)
            Texto("Biblioteca", texto(14.sp, FontWeight.Bold), sinCorte = true)
            Texto("Ver los $total", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
        }
    }
}

private val EtiquetaVidrio = texto(11.sp, FontWeight.ExtraBold, AioColores.TextoVidrio, espaciado = 0.5.sp)

@Composable
fun TarjetaSeguirViendo(s: SeguirViendo, ancho: androidx.compose.ui.unit.Dp = 380.dp) {
    val acento = LocalAioTema.current.acento
    Vidrio(Modifier.width(ancho), radio = 18.dp) {
        FilaCss(Modifier.fillMaxWidth().padding(start = 12.dp, top = 12.dp, end = 14.dp, bottom = 12.dp), separacion = 14.dp) {
            Box(Modifier.size(120.dp, 68.dp).clip(RoundedCornerShape(10.dp)).background(s.color)) {
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(Color.Black.copy(alpha = 0.45f))) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(s.progreso).background(acento))
                }
            }
            ColumnaCss(Modifier.pesoCss(), separacion = 3.dp) {
                Texto("SEGUIR VIENDO · CINE", EtiquetaVidrio, sinCorte = true)
                Texto(s.titulo, texto(15.sp, FontWeight.Bold), lineas = 1)
                Texto("${s.episodio} · ${s.falta}", texto(12.sp, color = AioColores.TextoVidrio), lineas = 1)
            }
            BotonIcono(AioIconos.Jugar, color = Color.White, fondo = Color.White.copy(alpha = 0.18f), redondo = true, tamanoIcono = 16.dp)
        }
    }
}

@Composable
fun TarjetaUltimaCancion(c: UltimaCancion, ancho: androidx.compose.ui.unit.Dp = 380.dp) {
    Vidrio(Modifier.width(ancho), radio = 18.dp) {
        FilaCss(Modifier.fillMaxWidth().padding(start = 12.dp, top = 12.dp, end = 14.dp, bottom = 12.dp), separacion = 14.dp) {
            Box(Modifier.size(68.dp).clip(RoundedCornerShape(10.dp)).background(c.color))
            ColumnaCss(Modifier.pesoCss(), separacion = 3.dp) {
                Texto("ÚLTIMA CANCIÓN · MÚSICA", EtiquetaVidrio, sinCorte = true)
                Texto(c.titulo, texto(15.sp, FontWeight.Bold), lineas = 1)
                Texto("${c.artista} · ${c.posicion}", texto(12.sp, color = AioColores.TextoVidrio), lineas = 1)
            }
            BotonIcono(AioIconos.Jugar, color = Color.White, fondo = Color.White.copy(alpha = 0.18f), redondo = true, tamanoIcono = 16.dp)
        }
    }
}
