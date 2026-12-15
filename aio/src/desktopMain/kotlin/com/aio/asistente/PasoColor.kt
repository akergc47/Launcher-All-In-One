package com.aio.asistente

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.configuracion.EtiquetaGrupo
import com.aio.configuracion.Interruptor
import com.aio.datos.Tienda
import com.aio.entrada.accion
import com.aio.temas.IdTema
import com.aio.ui.AioColores
import com.aio.ui.medida
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.Boton
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.LocalAioTema
import com.aio.ui.Portada
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.alinearCss
import com.aio.ui.contornoCss
import com.aio.ui.flexCss
import com.aio.ui.pesoCss
import com.aio.ui.tarjeta
import com.aio.ui.texto
import com.aio.ui.titulo

/** Los colores principales del paso 4 y cómo se llaman (lo que dice «Todo listo»). */
val ColoresPrincipales = listOf(
    Color(0xFF7C5CFF) to "Morado", Color(0xFF2F7BFF) to "Azul", Color(0xFF00B8D9) to "Turquesa", Color(0xFF3FCF8E) to "Verde",
    Color(0xFFF5A524) to "Ámbar", Color(0xFFFF7A45) to "Naranja", Color(0xFFE5484D) to "Rojo", Color(0xFFEC4899) to "Rosa",
)

/** El nombre del color principal ([acento]): el de la lista o «Personalizado». */
fun nombreDeColor(acento: Color): String = ColoresPrincipales.firstOrNull { it.first == acento }?.second ?: "Personalizado"

/** Una portada de la vista previa del paso 4 (de tus juegos si ya se encontraron). */
class PortadaVistaPrevia(val nombre: String, val tienda: Tienda, val color: Color)

/** Lo que cambia el paso 4. */
class AccionesColor(
    val alElegirColor: (Color) -> Unit = {},
    val alElegirColorPropio: () -> Unit = {},
    val alElegirFondo: (negroPuro: Boolean) -> Unit = {},
    val alElegirTema: (IdTema) -> Unit = {},
    val alVerTemas: () -> Unit = {},
    val alCambiarSonidos: (Boolean) -> Unit = {},
    val alCambiarAnimaciones: (Boolean) -> Unit = {},
    val alCambiarTextoGrande: (Boolean) -> Unit = {},
)

/**
 * Paso 4: «Hazlo tuyo» (PrimerInicioColor): color principal, fondo (Oscuro o Negro puro), tema del Inicio y de Juegos,
 * tres interruptores y la vista previa. [tema]: el tema que tiene el Inicio (null: un estilo A–G, sin tema).
 */
@Composable
fun PrimerInicioColor(
    negroPuro: Boolean,
    tema: IdTema?,
    sonidos: Boolean,
    animaciones: Boolean,
    textoGrande: Boolean,
    portadas: List<PortadaVistaPrevia>,
    modifier: Modifier = Modifier,
    acciones: AccionesColor = AccionesColor(),
    nav: NavegacionPaso = NavegacionPaso(),
) {
    val acento = LocalAioTema.current.acento
    MarcoPaso(3, "Hazlo tuyo", "Elige el color principal, el fondo y el tema del Inicio y de Juegos.", nav, modifier) {
        FilaCss(separacion = 28.dp, alinear = AlinearCss.Inicio) {
            ColumnaCss(Modifier.pesoCss(), separacion = 20.dp) {
                ColumnaCss(separacion = 10.dp) {
                    Texto("Color principal", texto(14.sp, FontWeight.Bold))
                    FilaCss(separacion = 14.dp, envolver = true) {
                        for ((c, nombre) in ColoresPrincipales) {
                            val elegido = c == acento
                            Box(
                                Modifier.size(52.dp).accion("color:$nombre", 26.dp, 4.dp) { acciones.alElegirColor(c) }
                                    .clip(CircleShape).background(c)
                                    .let { if (elegido) it.contornoCss(3.dp, Color.White, 26.dp, 4.dp) else it },
                            )
                        }
                        val personalizado = ColoresPrincipales.none { it.first == acento }
                        Box(
                            Modifier.size(52.dp).medida("caja", "ib").accion("color:propio", 26.dp, 4.dp) { acciones.alElegirColorPropio() }
                                .clip(CircleShape)
                                .drawBehind {
                                    // conic-gradient(red, yellow, lime, cyan, blue, magenta, red): arranca arriba
                                    rotate(-90f) {
                                        drawCircle(
                                            Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color(0xFF00FF00), Color.Cyan, Color.Blue, Color.Magenta, Color.Red)),
                                        )
                                    }
                                }
                                .let { if (personalizado) it.contornoCss(3.dp, Color.White, 26.dp, 4.dp) else it },
                        )
                    }
                }
                ColumnaCss(separacion = 10.dp) {
                    Texto("Fondo", texto(14.sp, FontWeight.Bold))
                    FilaCss(separacion = 10.dp) {
                        for ((titulo, detalle, negro) in listOf(Triple("Oscuro", "Gris muy oscuro", false), Triple("Negro puro", "Ideal para OLED", true))) {
                            val elegido = negro == negroPuro
                            val forma = RoundedCornerShape(12.dp)
                            ColumnaCss(
                                Modifier.pesoCss().accion("fondo:$titulo", 12.dp) { acciones.alElegirFondo(negro) }
                                    .clip(forma).background(if (elegido) AioColores.Boton else Color.Transparent)
                                    .border(2.dp, if (elegido) acento else AioColores.Circulo, forma).padding(2.dp).padding(vertical = 10.dp, horizontal = 12.dp),
                                separacion = 4.dp,
                            ) {
                                Texto(titulo, texto(14.sp, FontWeight.Bold))
                                Texto(detalle, texto(12.sp, color = AioColores.Apagado))
                            }
                        }
                    }
                }
                ColumnaCss(separacion = 10.dp) {
                    Texto("Tema de AIO · Inicio y Juegos", texto(14.sp, FontWeight.Bold))
                    FilaCss(separacion = 10.dp) {
                        for (t in IdTema.Principales) MiniaturaTema(t, t == tema) { acciones.alElegirTema(t) }
                    }
                    Boton(
                        Modifier.alinearCss(AlinearCss.Inicio).accion("verTemas", 12.dp, alElegir = acciones.alVerTemas),
                        relleno = PaddingValues(vertical = 7.dp, horizontal = 12.dp),
                    ) {
                        AioIcono(AioIconos.Capas, AioColores.Texto, 15.dp)
                        Texto("Ver los 12 temas", texto(13.sp), sinCorte = true)
                    }
                }
                FilaCss(separacion = 24.dp) {
                    InterruptorConTexto("Sonidos al navegar", sonidos, "sonidos") { acciones.alCambiarSonidos(it) }
                    InterruptorConTexto("Animaciones completas", animaciones, "animaciones") { acciones.alCambiarAnimaciones(it) }
                    InterruptorConTexto("Texto grande", textoGrande, "textoGrande") { acciones.alCambiarTextoGrande(it) }
                }
            }
            VistaPreviaColor(portadas)
        }
    }
}

/** Un interruptor con su texto al lado (14 px, separación 10). */
@Composable
internal fun InterruptorConTexto(texto: String, encendido: Boolean, clave: String, cambiar: (Boolean) -> Unit) {
    FilaCss(Modifier.accion(clave, 12.dp) { cambiar(!encendido) }, separacion = 10.dp) {
        Interruptor(encendido)
        Texto(texto, texto(14.sp), sinCorte = true)
    }
}

/** La miniatura de un tema (98 × 62, radio 10) con su nombre: fondo y bloques como en PrimerInicioColor. */
@Composable
private fun MiniaturaTema(t: IdTema, elegida: Boolean, alElegir: () -> Unit) {
    val acento = LocalAioTema.current.acento
    val (fondo, bloques) = when (t) {
        IdTema.Verde -> Color(0xFF1A1D21) to Bloques(8, 10, 3, 30, 18, 2)
        IdTema.Toque -> Color(0xFFE8E8E8) to Bloques(8, 22, 4, 22, 22, 5)
        IdTema.GranPantalla -> Color(0xFF16233A) to Bloques(8, 26, 3, 26, 14, 2)
        IdTema.SoloLogo -> Color(0xFF4A1E1E) to Bloques(8, 28, 1, 40, 12, 3)
        else -> Color(0xFF191630) to Bloques(8, 8, 6, 14, 22, 2) // Vitrina
    }
    ColumnaCss(Modifier.accion("tema:$t", 12.dp, alElegir = alElegir), separacion = 6.dp) {
        val forma = RoundedCornerShape(10.dp)
        CajaCss(Modifier.size(98.dp, 62.dp).clip(forma).background(fondo).border(2.dp, if (elegida) acento else AioColores.Circulo, forma)) {
            // «left:8px; top:…» dentro del borde de 2: el contenido empieza después del borde
            FilaCss(Modifier.absolutoCss(izquierda = bloques.x.dp, arriba = bloques.y.dp), separacion = 4.dp) {
                repeat(bloques.n) { Box(Modifier.size(bloques.w.dp, bloques.h.dp).clip(RoundedCornerShape(bloques.r.dp)).background(Color.White.copy(alpha = 0.35f))) }
            }
        }
        Texto(t.nombre, texto(12.sp, if (elegida) FontWeight.Bold else FontWeight.Medium), sinCorte = true)
    }
}

private class Bloques(val x: Int, val y: Int, val n: Int, val w: Int, val h: Int, val r: Int)

/** «VISTA PREVIA»: la barra, tres portadas, Jugar y un interruptor, con el color principal. Nada de esto es de tu biblioteca salvo los nombres. */
@Composable
private fun VistaPreviaColor(portadas: List<PortadaVistaPrevia>) {
    val acento = LocalAioTema.current.acento
    ColumnaCss(Modifier.flexCss(encoger = 0f, base = 360.dp).tarjeta().padding(14.dp), separacion = 12.dp) {
        Texto("VISTA PREVIA", texto(12.sp, FontWeight.Bold, AioColores.Apagado), sinCorte = true)
        FilaCss(separacion = 8.dp) {
            CajaCss(Modifier.size(26.dp).clip(RoundedCornerShape(8.dp)).background(acento), alineacion = Alignment.Center) {
                Texto("AIO", texto(10.sp, FontWeight.ExtraBold), sinCorte = true)
            }
            Boton(Modifier, fondo = acento, forma = RoundedCornerShape(999.dp), relleno = PaddingValues(vertical = 6.dp, horizontal = 12.dp)) {
                AioIcono(AioIconos.Juegos, Color.White, 14.dp)
                Texto("Juegos", texto(12.sp), sinCorte = true)
            }
            AioIcono(AioIconos.Musica, AioColores.TextoSecundario, 16.dp)
            AioIcono(AioIconos.Cine, AioColores.TextoSecundario, 16.dp)
        }
        if (portadas.isNotEmpty()) FilaCss(separacion = 8.dp) {
            portadas.take(3).forEachIndexed { i, p ->
                Portada(p.nombre, null, p.color, p.tienda.insignia, p.tienda.color, enfocada = i == 0, ancho = 80.dp, alto = 112.dp)
            }
        }
        FilaCss(separacion = 10.dp) {
            Boton(Modifier, fondo = acento, relleno = PaddingValues(vertical = 10.dp, horizontal = 16.dp), separacion = 8.dp) {
                AioIcono(AioIconos.Jugar, Color.White, 14.dp)
                Texto("Jugar", texto(13.sp, FontWeight.Bold), sinCorte = true)
            }
            Interruptor(true)
            Texto("Activado", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
        }
    }
}
