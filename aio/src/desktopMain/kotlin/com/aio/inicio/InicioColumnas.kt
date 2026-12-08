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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.datos.DatosInicio
import com.aio.datos.ElementoColumna
import com.aio.shell.BarraSuperior
import com.aio.shell.FilaPistas
import com.aio.shell.Pista
import com.aio.shell.Seccion
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.Boton
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.FondoCompartido
import com.aio.ui.Justificar
import com.aio.ui.LocalFondoCompartido
import com.aio.ui.Texto
import com.aio.ui.Vidrio
import com.aio.ui.degradadoLinealCss
import com.aio.ui.fondoMovilCss
import com.aio.ui.pesoCss
import com.aio.ui.texto
import com.aio.ui.titulo

/** Pistas del Inicio Columnas. */
val PistasColumnas = listOf(
    Pista("Izq. · Der.", "Columna"), Pista("A", "Abrir"), Pista("Y", "Buscar"), Pista("Vista + Menú", "Menú rápido"),
)

/** Fondo de Columnas: degradado de 125° que se mueve despacio, oscurecido al 45 %. */
@Composable
fun FondoColumnas() {
    Box(
        Modifier.fillMaxSize().background(AioColores.Fondo).fondoMovilCss(
            125f,
            0f to Color(0xFF3D2E7A),
            0.4f to Color(0xFF2E4A7A),
            0.75f to Color(0xFF2E6B5A),
            1f to Color(0xFF3D2E7A),
        ).background(AioColores.Fondo.copy(alpha = 0.45f)),
    )
}

/**
 * Inicio · Columnas. Ilustración: diseno/ilustraciones/InicioColumnas.dc.html.
 * Cuatro columnas de vidrio (Juegos, Música, Cine, TV en vivo), cada una con su color arriba, cuatro renglones y
 * «Ver todo». Izquierda/derecha cambia de columna.
 */
@Composable
fun InicioColumnas(datos: DatosInicio, modifier: Modifier = Modifier, columna: Int = 0, renglon: Int = 0) {
    val c = datos.columnas ?: return
    BoxWithConstraints(modifier.fillMaxSize()) {
        val fondo = FondoCompartido(DpSize(maxWidth, maxHeight)) { FondoColumnas() }
        CompositionLocalProvider(LocalFondoCompartido provides fondo) {
            fondo.dibujar()
            ColumnaCss(Modifier.fillMaxSize()) {
                BarraSuperior(activa = Seccion.Inicio)
                FilaCss(
                    Modifier.pesoCss().fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 6.dp, bottom = 8.dp),
                    separacion = 16.dp,
                    alinear = AlinearCss.Estirar,
                ) {
                    ColumnaVidrio(AioIconos.Juegos, "Juegos", Color(0xFF7C5CFF).copy(alpha = 0.25f), c.juegos, altoImagen = 72, enfocado = if (columna == 0) renglon else -1)
                    ColumnaVidrio(AioIconos.Musica, "Música", Color(0xFF3FCF8E).copy(alpha = 0.2f), c.musica, enfocado = if (columna == 1) renglon else -1)
                    ColumnaVidrio(AioIconos.Cine, "Cine", Color(0xFFE5484D).copy(alpha = 0.2f), c.cine, enfocado = if (columna == 2) renglon else -1)
                    ColumnaVidrio(AioIconos.Tv, "TV en vivo", Color(0xFF2F7BFF).copy(alpha = 0.22f), c.tv, enfocado = if (columna == 3) renglon else -1)
                }
                FilaPistas(PistasColumnas)
            }
        }
    }
}

/** Una columna de vidrio (radio 26, relleno 18, separación 10) con su degradado de color hacia abajo. */
@Composable
private fun ColumnaVidrio(
    icono: ImageVector,
    nombre: String,
    color: Color,
    elementos: List<ElementoColumna>,
    altoImagen: Int = 54,
    enfocado: Int = -1,
) {
    Vidrio(
        Modifier.pesoCss(),
        radio = 26.dp,
        fondoPropio = degradadoLinealCss(180f, 0f to color, 1f to Color.White.copy(alpha = 0.04f)),
    ) {
        ColumnaCss(Modifier.fillMaxSize().padding(18.dp), separacion = 10.dp) {
            // «span.row.h»: Space Grotesk 22 sin negritas
            FilaCss(separacion = 10.dp) {
                AioIcono(icono, AioColores.Texto, 22.dp)
                Texto(nombre, titulo(22.sp, FontWeight.Normal), sinCorte = true)
            }
            elementos.forEachIndexed { i, e -> RenglonColumna(e, altoImagen, i == enfocado) }
            Spacer(Modifier.pesoCss())
            Boton(fondo = Color.White.copy(alpha = 0.12f), justificar = Justificar.Centro) {
                Texto("Ver todo", texto(14.sp), sinCorte = true)
            }
        }
    }
}

/** Renglón: imagen de 54 (los juegos 54×72), nombre en negritas que se corta con «…» y detalle. */
@Composable
private fun RenglonColumna(e: ElementoColumna, altoImagen: Int, enfocado: Boolean) {
    val fondo = if (enfocado) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.18f)
    FilaCss(
        Modifier
            .drawWithContent {
                drawContent()
                if (enfocado) {
                    // outline: 3px solid #fff; outline-offset: -3px (por dentro del borde, con el radio de 14)
                    val g = 3.dp.toPx()
                    drawRoundRect(
                        Color.White, Offset(g / 2, g / 2), Size(size.width - g, size.height - g),
                        CornerRadius(14.dp.toPx() - g / 2), style = Stroke(g),
                    )
                }
            }
            .clip(RoundedCornerShape(14.dp)).background(fondo).padding(10.dp),
        separacion = 12.dp,
    ) {
        Box(Modifier.size(54.dp, altoImagen.dp).clip(if (e.redondo) CircleShape else RoundedCornerShape(10.dp)).background(e.color))
        // min-width:0: la fila le deja lo que sobra y el nombre se corta con «…»
        ColumnaCss {
            Texto(e.titulo, texto(14.sp, FontWeight.Bold), lineas = 1)
            Texto(e.detalle, texto(12.sp, color = AioColores.TextoVidrio), sinCorte = true)
        }
    }
}
