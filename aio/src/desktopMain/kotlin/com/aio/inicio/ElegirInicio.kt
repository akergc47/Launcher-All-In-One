package com.aio.inicio

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.accion
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.Boton
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.RejillaCss
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.alinearCss
import com.aio.ui.contornoCss
import com.aio.ui.degradadoLinealCss
import com.aio.ui.flexCss
import com.aio.ui.pesoCss
import com.aio.ui.radialCss
import com.aio.ui.tarjeta
import com.aio.ui.texto
import com.aio.ui.titulo
import kotlin.math.cos
import kotlin.math.sin

/** Los siete estilos del Inicio (sin tema). La A queda de fábrica. */
enum class EstiloInicio(val letra: String, val nombre: String, val descripcion: String) {
    Consola("A", "Consola", "Portadas arriba y fondo del juego"),
    Escritorio("B", "Escritorio", "Seguir jugando y accesos"),
    Mosaico("C", "Mosaico", "Cuadrícula con columna lateral"),
    Panel("D", "Panel", "Widgets que tú acomodas"),
    Carrusel("E", "Carrusel 3D", "Portadas que giran"),
    Minimal("F", "Minimal", "Reloj y pocos botones"),
    Columnas("G", "Columnas", "Juegos, Música, Cine y TV"),
}

/** Los ocho pasos del primer inicio (diseno/ilustraciones/PrimerInicio*.dc.html). */
val PasosPrimerInicio = listOf("Bienvenida", "Carpeta principal", "Elige tu inicio", "Color y tema", "Tiendas y horas", "Música y TV", "Control y atajos", "Listo")

/**
 * Panel izquierdo del primer inicio (300 px): AIO con «Configuración inicial · Paso N de 8», los pasos (hechos con
 * palomita, el actual marcado) y abajo «Todo se puede cambiar después en Configuración.».
 */
@Composable
fun PasosAsistente(paso: Int) {
    val acento = LocalAioTema.current.acento
    ColumnaCss(
        Modifier.flexCss(encoger = 0f, base = 300.dp).fillMaxHeight().background(Color(0xFF0E1118))
            .drawBehind { drawRect(Color(0xFF1A1F2B), Offset(size.width - 1f, 0f), Size(1f, size.height)) }
            .padding(end = 1.dp).padding(vertical = 34.dp, horizontal = 22.dp),
        separacion = 6.dp,
    ) {
        FilaCss(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 22.dp), separacion = 10.dp) {
            CajaCss(Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(acento), alineacion = Alignment.Center) {
                Texto("AIO", texto(14.sp, FontWeight.ExtraBold), sinCorte = true)
            }
            ColumnaCss {
                Texto("Configuración inicial", texto(14.sp, FontWeight.ExtraBold), sinCorte = true)
                Texto("Paso ${paso + 1} de ${PasosPrimerInicio.size}", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
            }
        }
        PasosPrimerInicio.forEachIndexed { i, nombre ->
            val hecho = i < paso
            val actual = i == paso
            FilaCss(
                Modifier.clip(RoundedCornerShape(12.dp)).background(if (actual) AioColores.Boton else Color.Transparent).padding(vertical = 10.dp, horizontal = 12.dp),
                separacion = 12.dp,
            ) {
                CajaCss(Modifier.size(28.dp).clip(CircleShape).background(if (hecho || actual) acento else AioColores.BordeTarjeta), alineacion = Alignment.Center) {
                    if (hecho) AioIcono(AioIconos.Palomita, Color.White, 15.dp)
                    else Texto("${i + 1}", texto(13.sp, FontWeight.ExtraBold, Color.White), sinCorte = true)
                }
                Texto(
                    nombre,
                    texto(14.sp, if (actual) FontWeight.Bold else FontWeight.Medium, if (hecho || actual) Color.White else AioColores.Apagado),
                    sinCorte = true,
                )
            }
        }
        Box(Modifier.pesoCss())
        Texto("Todo se puede cambiar después en Configuración.", texto(12.sp, color = AioColores.Apagado), Modifier.padding(horizontal = 12.dp))
    }
}

/** Paso 3 del primer inicio: «Elige tu inicio» (diseno/ilustraciones/PrimerInicioInicio.dc.html). */
@Composable
fun PrimerInicioInicio(
    elegido: EstiloInicio,
    modifier: Modifier = Modifier,
    enfocado: EstiloInicio? = elegido,
    alElegir: (EstiloInicio) -> Unit = {},
    alAtras: () -> Unit = {},
    alOmitir: () -> Unit = {},
    alSiguiente: () -> Unit = {},
) {
    val acento = LocalAioTema.current.acento
    FilaCss(modifier.fillMaxSize().background(AioColores.Fondo), alinear = AlinearCss.Estirar) {
        PasosAsistente(2)
        ColumnaCss(Modifier.pesoCss().fillMaxHeight().padding(start = 48.dp, end = 48.dp, top = 40.dp, bottom = 26.dp), separacion = 20.dp) {
            ColumnaCss(separacion = 8.dp) {
                Texto("Elige tu inicio", titulo(32.sp))
                Texto("Así se verá la primera pantalla de AIO. Si no eliges, se queda la A.", texto(15.sp, color = AioColores.Apagado))
            }
            RejillaEstilosInicio(elegido, enfocado, alElegir)
            AvisoTemaDeConsola("Verde, Toque, Gran Pantalla y los demás temas también cambian el Inicio. Se eligen en el paso 4.")
            Texto("Puedes cambiarlo cuando quieras en Configuración → General → Apariencia y efectos.", texto(12.sp, color = AioColores.Apagado))
            Box(Modifier.pesoCss())
            FilaCss(justificar = Justificar.Entre) {
                Boton(Modifier.accion("atras", 12.dp, alElegir = alAtras)) { Texto("Atrás", texto(14.sp), sinCorte = true) }
                FilaCss(separacion = 10.dp) {
                    Boton(Modifier.accion("omitir", 12.dp, alElegir = alOmitir), fondo = Color.Transparent) { Texto("Omitir", texto(14.sp), sinCorte = true) }
                    Boton(Modifier.accion("siguiente", 12.dp, alElegir = alSiguiente), fondo = acento, relleno = PaddingValues(vertical = 12.dp, horizontal = 28.dp)) {
                        Texto("Siguiente", texto(14.sp, FontWeight.Bold), sinCorte = true)
                    }
                }
            }
        }
    }
}

/** La tarjeta «¿Prefieres un tema de consola?» (con el ícono de capas). */
@Composable
fun AvisoTemaDeConsola(detalle: String) {
    FilaCss(Modifier.alinearCss(AlinearCss.Inicio).widthIn(max = 780.dp).tarjeta().padding(vertical = 12.dp, horizontal = 16.dp), separacion = 14.dp) {
        CajaCss(Modifier.flexCss(encoger = 0f).size(36.dp).clip(RoundedCornerShape(10.dp)).background(AioColores.Boton), alineacion = Alignment.Center) {
            AioIcono(AioIconos.i110, AioColores.Texto, 20.dp)
        }
        ColumnaCss(separacion = 2.dp) {
            Texto("¿Prefieres un tema de consola?", texto(14.sp, FontWeight.Bold))
            Texto(detalle, texto(12.sp, color = AioColores.Apagado))
        }
    }
}

/**
 * Las 7 tarjetas en una rejilla de [columnas] columnas (gap 14; 4 en el primer inicio). La elegida con borde del
 * color principal ([elegido] null: ninguna, porque el Inicio tiene un tema).
 */
@Composable
fun RejillaEstilosInicio(elegido: EstiloInicio?, enfocado: EstiloInicio?, alElegir: (EstiloInicio) -> Unit, columnas: Int = 4) {
    RejillaCss(columnas, separacion = 14.dp, estirar = true) {
        for (e in EstiloInicio.entries) TarjetaEstilo(e, e == elegido, e == enfocado) { alElegir(e) }
    }
}

@Composable
private fun TarjetaEstilo(e: EstiloInicio, elegida: Boolean, enfocada: Boolean, alElegir: () -> Unit) {
    val acento = LocalAioTema.current.acento
    val forma = RoundedCornerShape(16.dp)
    ColumnaCss(
        Modifier.let { if (enfocada) it.contornoCss(3.dp, Color.White, 16.dp, 3.dp) else it }
            .accion("estilo:$e", 16.dp, 3.dp, alElegir = alElegir)
            .clip(forma).background(if (elegida) AioColores.Boton else AioColores.Tarjeta)
            .border(2.dp, if (elegida) acento else AioColores.BordeTarjeta, forma).padding(2.dp).padding(10.dp),
        separacion = 8.dp,
    ) {
        // 232 × 130 fijos: en celdas de 250.5 se sale un poco del relleno (como en la ilustración)
        MiniEstilo(e, Modifier.alinearCss(AlinearCss.Inicio).wrapContentWidth(Alignment.Start, unbounded = true).size(232.dp, 130.dp))
        FilaCss(separacion = 8.dp) {
            Texto("${e.letra} · ${e.nombre}", texto(14.sp, FontWeight.Bold), sinCorte = true)
            if (e == EstiloInicio.Consola) {
                CajaCss(Modifier.clip(RoundedCornerShape(999.dp)).background(acento).padding(vertical = 2.dp, horizontal = 8.dp)) {
                    Texto("Recomendado", texto(12.sp, FontWeight.Bold), sinCorte = true)
                }
            }
        }
        Texto(e.descripcion, texto(12.sp, color = AioColores.Apagado))
    }
}

/** Un bloque de la miniatura (<i> con posición, tamaño, radio y color). */
@Composable
private fun B(x: Int, y: Int, w: Int, h: Int, r: Int, c: Color) {
    Box(Modifier.absolutoCss(izquierda = x.dp, arriba = y.dp, ancho = w.dp, alto = h.dp).clip(RoundedCornerShape(r.dp)).background(c))
}

private val Blanco35 = Color.White.copy(alpha = 0.35f)
private val Casilla = Color(0xFF232A39)

/** La miniatura de 232 × 130 de cada estilo. */
@Composable
fun MiniEstilo(e: EstiloInicio, modifier: Modifier = Modifier) {
    val portadas = listOf(Color(0xFF7A2E2E), Color(0xFF2E4A7A), Color(0xFF3D2E7A), Color(0xFF2E6B5A), Color(0xFF7A5A2E), Color(0xFF4A4F5C), Color(0xFF2E5F7A), Color(0xFF6B2E5A), Color(0xFF5A6B2E), Color(0xFF7A3D2E))
    CajaCss(modifier.clip(RoundedCornerShape(12.dp)).background(AioColores.Fondo)) {
        when (e) {
            EstiloInicio.Consola -> {
                Box(Modifier.absolutoCss(izquierda = 0.dp, arriba = 0.dp, ancho = 232.dp, alto = 130.dp).background(Brush.verticalGradient(listOf(Color(0xFF4A1616), AioColores.Fondo))))
                for (i in 0 until 9) B(10 + i * 24, 18, 20, 28, 3, if (i < 8) portadas[i] else AioColores.Circulo)
                B(10, 60, 110, 10, 3, Blanco35)
                B(10, 76, 40, 10, 5, Color(0xFF7C5CFF))
                for (i in 0 until 4) B(10 + i * 54, 104, 50, 16, 4, Casilla)
            }
            EstiloInicio.Escritorio -> {
                B(10, 14, 140, 54, 6, portadas[1])
                B(156, 14, 66, 54, 6, Casilla)
                for (i in 0 until 8) B(10 + i * 24, 76, 20, 28, 3, portadas[i + 2])
                for (i in 0 until 4) B(10 + i * 54, 110, 50, 12, 4, Casilla)
            }
            EstiloInicio.Mosaico -> {
                B(10, 14, 64, 72, 5, portadas[0])
                for (i in 0 until 8) B(80 + (i % 4) * 26, 14 + (i / 4) * 37, 22, 33, 3, portadas[i + 1])
                B(190, 14, 32, 100, 5, Casilla)
                for (i in 0 until 4) B(10 + i * 44, 94, 40, 24, 4, AioColores.Circulo)
            }
            EstiloInicio.Panel -> {
                Box(Modifier.absolutoCss(izquierda = 0.dp, arriba = 0.dp, ancho = 232.dp, alto = 130.dp).background(degradadoLinealCss(125f, 0f to portadas[1], 1f to portadas[2])))
                val w = Color.White.copy(alpha = 0.22f)
                B(8, 10, 110, 50, 7, w); B(122, 10, 50, 50, 7, w); B(176, 10, 48, 50, 7, w)
                for (i in 0 until 4) B(8 + i * 55, 66, 51, 30, 7, w)
                B(8, 100, 160, 24, 7, w); B(172, 100, 52, 24, 7, w)
            }
            EstiloInicio.Carrusel -> {
                Box(
                    Modifier.absolutoCss(izquierda = 0.dp, arriba = 0.dp, ancho = 232.dp, alto = 130.dp).drawBehind {
                        // radial-gradient(#3B2A6A, #0B0D12): elipse farthest-corner al centro
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val rx = size.width / 2f * kotlin.math.sqrt(2f)
                        val ry = size.height / 2f * kotlin.math.sqrt(2f)
                        radialCss(rx, ry, c, 0f to Color(0xFF3B2A6A), 1f to AioColores.Fondo)
                    },
                )
                // seis portadas con perspective(200px) rotateY(±40deg) y opacidad .7
                listOf(18 to 0, 48 to 1, 78 to 2).forEach { (x, i) -> PortadaGirada(x, 24, portadas[i], 40f) }
                listOf(148 to 3, 178 to 4, 208 to 5).forEach { (x, i) -> PortadaGirada(x, 24, portadas[i], -40f) }
                B(96, 14, 40, 62, 4, portadas[3])
                B(80, 88, 72, 8, 3, Blanco35)
                B(98, 102, 36, 10, 5, Color(0xFF7C5CFF))
            }
            EstiloInicio.Minimal -> {
                Box(Modifier.absolutoCss(izquierda = 0.dp, arriba = 0.dp, ancho = 232.dp, alto = 130.dp).background(degradadoLinealCss(140f, 0f to Color(0xFF14202E), 1f to Color(0xFF2A1E3E))))
                CajaCss(Modifier.absolutoCss(izquierda = 0.dp, derecha = 0.dp, arriba = 24.dp), alineacion = Alignment.TopCenter) {
                    Texto("7:24", texto(28.sp, FontWeight.Light, Color.White), sinCorte = true)
                }
                B(84, 68, 64, 12, 6, Color.White.copy(alpha = 0.25f))
                for (i in 0 until 6) B(46 + i * 24, 96, 18, 18, 9, Color.White.copy(alpha = 0.3f))
            }
            EstiloInicio.Columnas -> {
                Box(Modifier.absolutoCss(izquierda = 0.dp, arriba = 0.dp, ancho = 232.dp, alto = 130.dp).background(degradadoLinealCss(125f, 0f to portadas[2], 0.5f to portadas[1], 1f to portadas[3])))
                for (k in 0 until 4) {
                    B(8 + k * 56, 10, 52, 110, 7, Color.White.copy(alpha = 0.18f))
                    for (r in 0 until 4) B(13 + k * 56, 26 + r * 22, 42, 16, 4, Color.Black.copy(alpha = 0.25f))
                }
            }
        }
    }
}

/**
 * Portada de 28 × 48 (radio 3, opacidad .7) con transform: perspective(200px) rotateY([grados]) alrededor de su
 * centro: se dibuja el cuadrilátero proyectado como lo pinta el navegador.
 */
@Composable
private fun PortadaGirada(x: Int, y: Int, color: Color, grados: Float) {
    Box(
        Modifier.absolutoCss(izquierda = x.dp, arriba = y.dp, ancho = 28.dp, alto = 48.dp).drawBehind {
            val a = Math.toRadians(grados.toDouble()).toFloat()
            val d = 200.dp.toPx()
            val cx = size.width / 2f
            val cy = size.height / 2f
            fun proyectar(px: Float, py: Float): Offset {
                val dx = px - cx
                val dy = py - cy
                // rotateY: x' = x·cos a, z' = −x·sen a; perspective: dividir entre 1 − z'/d
                val xr = dx * cos(a)
                val z = -dx * sin(a)
                val w = 1f - z / d
                return Offset(cx + xr / w, cy + dy / w)
            }
            val camino = Path().apply {
                val p0 = proyectar(0f, 0f); moveTo(p0.x, p0.y)
                proyectar(size.width, 0f).let { lineTo(it.x, it.y) }
                proyectar(size.width, size.height).let { lineTo(it.x, it.y) }
                proyectar(0f, size.height).let { lineTo(it.x, it.y) }
                close()
            }
            drawPath(camino, color.copy(alpha = 0.7f))
        },
    )
}
