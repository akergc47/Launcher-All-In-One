package com.aio.inicio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.datos.DatosInicio
import com.aio.shell.FilaPistas
import com.aio.shell.Pista
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.FondoCompartido
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.LocalFondoCompartido
import com.aio.ui.Texto
import com.aio.ui.Vidrio
import com.aio.ui.alinearCss
import com.aio.ui.fondoMovilCss
import com.aio.ui.pesoCss
import com.aio.ui.texto
import com.aio.ui.titulo

/** Pistas del Inicio Minimal. */
val PistasMinimal = listOf(Pista("A", "Abrir"), Pista("Y", "Buscar"), Pista("Vista + Menú", "Menú rápido"))

/** Fondo de Minimal: degradado de 140° que se mueve despacio («.anim-cov», 7 s ida y vuelta). */
@Composable
fun FondoMinimal() {
    Box(
        Modifier.fillMaxSize().background(AioColores.Fondo).fondoMovilCss(
            140f,
            0f to Color(0xFF14202E),
            0.5f to Color(0xFF2A1E3E),
            1f to Color(0xFF10151E),
        ),
    )
}

/**
 * Inicio · Minimal. Ilustración: diseno/ilustraciones/InicioMinimal.dc.html.
 * Solo la hora grande, la fecha, tres accesos en vidrio (continuar, seguir viendo, última canción) y las secciones
 * en círculos de vidrio.
 */
@Composable
fun InicioMinimal(
    datos: DatosInicio,
    modifier: Modifier = Modifier,
    hora: String = "7:24",
    fecha: String = "domingo 6 de diciembre · buenas noches",
    enfocado: Int = 0,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val fondo = FondoCompartido(DpSize(maxWidth, maxHeight)) { FondoMinimal() }
        CompositionLocalProvider(LocalFondoCompartido provides fondo) {
            fondo.dibujar()
            ColumnaCss(Modifier.fillMaxSize(), alinear = AlinearCss.Centro) {
                // arriba: AIO a la izquierda; wifi, control y batería a la derecha
                FilaCss(
                    Modifier.alinearCss(AlinearCss.Estirar).fillMaxWidth().padding(horizontal = 32.dp, vertical = 18.dp),
                    justificar = Justificar.Entre,
                ) {
                    CajaCss(
                        Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(LocalAioTema.current.acento),
                        alineacion = Alignment.Center,
                    ) { Texto("AIO", texto(12.sp, FontWeight.ExtraBold, Color.White), sinCorte = true) }
                    FilaCss(separacion = 12.dp) {
                        AioIcono(AioIconos.Wifi, AioColores.TextoSecundario, 17.dp)
                        FilaCss(separacion = 5.dp) { AioIcono(AioIconos.Juegos, AioColores.TextoSecundario, 17.dp) }
                        FilaCss(separacion = 5.dp) {
                            AioIcono(AioIconos.BateriaPc, AioColores.TextoSecundario, 17.dp)
                            Texto("82%", texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
                        }
                    }
                }
                ColumnaCss(Modifier.padding(top = 70.dp), separacion = 6.dp, alinear = AlinearCss.Centro) {
                    // weight 300 no está entre las letras cargadas: el navegador usa la de 400
                    Texto(hora, titulo(120.sp, FontWeight.Normal, espaciado = (-4).sp).copy(lineHeight = 120.sp), sinCorte = true)
                    Texto(fecha, texto(18.sp, color = AioColores.TextoSecundario), sinCorte = true)
                }
                FilaCss(Modifier.padding(top = 40.dp), separacion = 14.dp, justificar = Justificar.Centro, envolver = true) {
                    datos.continuar?.let { PildoraVidrio(it.juego.color, CircleShape, "Continuar", it.juego.nombre) }
                    datos.seguirViendo?.let { PildoraVidrio(it.color, CircleShape, "Seguir viendo", it.titulo) }
                    datos.ultimaCancion?.let { PildoraVidrio(it.color, RoundedCornerShape(10.dp), "Última canción", it.titulo) }
                }
                FilaCss(Modifier.padding(top = 70.dp), separacion = 34.dp) {
                    val secciones = listOf(
                        AioIconos.Juegos to "Juegos", AioIconos.Musica to "Música", AioIconos.Cine to "Cine",
                        AioIconos.Tv to "TV en vivo", AioIconos.Navegador to "Navegador", AioIconos.Engrane to "Ajustes",
                    )
                    secciones.forEachIndexed { i, (icono, nombre) -> CirculoSeccion(icono, nombre, i == enfocado) }
                }
                Spacer(Modifier.pesoCss())
                FilaPistas(PistasMinimal, Modifier.alinearCss(AlinearCss.Estirar))
            }
        }
    }
}

/** Acceso en vidrio: pastilla con imagen de 44, dos renglones y ▶ (relleno 10 20 10 10, separación 12). */
@Composable
private fun PildoraVidrio(color: Color, forma: Shape, etiqueta: String, titulo: String) {
    Vidrio(radio = 999.dp) {
        FilaCss(Modifier.padding(start = 10.dp, top = 10.dp, end = 20.dp, bottom = 10.dp), separacion = 12.dp) {
            Box(Modifier.size(44.dp).clip(forma).background(color))
            ColumnaCss {
                Texto(etiqueta, texto(12.sp, color = AioColores.TextoVidrio), sinCorte = true)
                Texto(titulo, texto(14.sp, FontWeight.ExtraBold, Color.White), sinCorte = true)
            }
            AioIcono(AioIconos.Jugar, Color.White, 18.dp)
        }
    }
}

/** Sección en un círculo de vidrio de 84 con su nombre abajo; la enfocada lleva contorno blanco de 3 a 4 de distancia. */
@Composable
private fun CirculoSeccion(icono: ImageVector, nombre: String, enfocado: Boolean) {
    // es un <button> sin relleno propio: el navegador le pone 1 px arriba y abajo y 6 a los lados
    ColumnaCss(Modifier.padding(horizontal = 6.dp, vertical = 1.dp), separacion = 10.dp, alinear = AlinearCss.Centro) {
        Vidrio(
            Modifier.size(84.dp).drawWithContent {
                drawContent()
                if (enfocado) {
                    // outline: 3px solid #fff; outline-offset: 4px (sigue el círculo)
                    val r = size.minDimension / 2f + 4.dp.toPx() + 1.5.dp.toPx()
                    drawCircle(Color.White, r, Offset(size.width / 2f, size.height / 2f), style = Stroke(3.dp.toPx()))
                }
            },
            radio = 42.dp,
        ) {
            CajaCss(Modifier.fillMaxSize(), alineacion = Alignment.Center) { AioIcono(icono, AioColores.Texto, 30.dp) }
        }
        Texto(nombre, texto(14.sp, FontWeight.SemiBold), sinCorte = true)
    }
}
