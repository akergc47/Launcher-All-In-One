package com.aio.asistente

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.configuracion.lineaAbajo
import com.aio.entrada.accion
import com.aio.shell.Pista
import com.aio.ui.AioColores
import com.aio.ui.AlinearCss
import com.aio.ui.Boton
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.pesoCss
import com.aio.ui.texto
import com.aio.ui.titulo

/*
 * El asistente de primer inicio (7 pasos): el marco común de PrimerInicio*.dc.html. Panel de pasos a la izquierda
 * (300 px) y a la derecha el título, el contenido del paso y abajo Atrás, Omitir y Siguiente.
 */

/** Los botones de abajo de cada paso. [alAtras] null: no hay paso anterior (el primero) y el botón no se dibuja. */
class NavegacionPaso(
    val alAtras: (() -> Unit)? = {},
    val alOmitir: (() -> Unit)? = {},
    val alSiguiente: () -> Unit = {},
)

private val PistasPaso = listOf(Pista("↑ ↓ ← →", "Moverse"), Pista("A", "Elegir"), Pista("B", "Atrás"))

/** El panel de los pasos y lo del paso, con la barra de botones de AIO abajo. */
@Composable
private fun ConBarra(pistas: List<Pista>, modifier: Modifier, contenido: @Composable () -> Unit) {
    androidx.compose.foundation.layout.Column(modifier.fillMaxSize().background(AioColores.Fondo)) {
        FilaCss(Modifier.weight(1f).fillMaxWidth(), alinear = AlinearCss.Estirar, contenido = contenido)
        com.aio.shell.BarraBotones(pistas, linea = true, reservarMenu = false, relleno = PaddingValues(horizontal = 34.dp))
    }
}

/** El marco de un paso: título de 32 px, subtítulo de 15 px, lo del paso y los botones de abajo. */
@Composable
fun MarcoPaso(
    paso: Int,
    encabezado: String,
    subtitulo: String,
    nav: NavegacionPaso,
    modifier: Modifier = Modifier,
    pistas: List<Pista> = PistasPaso,
    contenido: @Composable () -> Unit,
) {
    val acento = LocalAioTema.current.acento
    ConBarra(if (nav.alAtras != null) pistas else pistas.filter { it.boton != "B" }, modifier) {
        PasosAsistente(paso)
        ColumnaCss(Modifier.pesoCss().fillMaxHeight().padding(start = 48.dp, end = 48.dp, top = 34.dp, bottom = 16.dp), separacion = 20.dp) {
            ColumnaCss(separacion = 8.dp) {
                Texto(encabezado, titulo(32.sp))
                Texto(subtitulo, texto(15.sp, color = AioColores.Apagado))
            }
            contenido()
            Box(Modifier.pesoCss())
            FilaCss(justificar = if (nav.alAtras != null) Justificar.Entre else Justificar.Fin) {
                nav.alAtras?.let { atras ->
                    Boton(Modifier.accion("atras", 12.dp, alElegir = atras)) { Texto("Atrás", texto(14.sp), sinCorte = true) }
                }
                FilaCss(separacion = 10.dp) {
                    nav.alOmitir?.let { omitir ->
                        Boton(Modifier.accion("omitir", 12.dp, alElegir = omitir), fondo = Color.Transparent) { Texto("Omitir", texto(14.sp), sinCorte = true) }
                    }
                    Boton(Modifier.accion("siguiente", 12.dp, alElegir = nav.alSiguiente), fondo = acento, relleno = PaddingValues(vertical = 12.dp, horizontal = 28.dp)) {
                        Texto("Siguiente", texto(14.sp, FontWeight.Bold), sinCorte = true)
                    }
                }
            }
        }
    }
}

/** El marco del último paso: solo «Atrás» abajo (el botón de entrar va dentro). */
@Composable
fun MarcoPasoFinal(paso: Int, encabezado: String, subtitulo: String, alAtras: () -> Unit, modifier: Modifier = Modifier, contenido: @Composable () -> Unit) {
    ConBarra(PistasPaso, modifier) {
        PasosAsistente(paso)
        ColumnaCss(Modifier.pesoCss().fillMaxHeight().padding(start = 48.dp, end = 48.dp, top = 34.dp, bottom = 16.dp), separacion = 20.dp) {
            ColumnaCss(separacion = 8.dp) {
                Texto(encabezado, titulo(32.sp))
                Texto(subtitulo, texto(15.sp, color = AioColores.Apagado))
            }
            contenido()
            Box(Modifier.pesoCss())
            FilaCss(justificar = Justificar.Entre) {
                Boton(Modifier.accion("atras", 12.dp, alElegir = alAtras)) { Texto("Atrás", texto(14.sp), sinCorte = true) }
            }
        }
    }
}

/**
 * Una fila de las tarjetas del asistente: título (700) con su explicación (12 px, #9AA3B5) y lo de la derecha; relleno
 * 12 × 14, separación 14 y línea de 1 px abajo.
 */
@Composable
internal fun FilaPlana(nombre: String, detalle: String, modifier: Modifier = Modifier, derecha: @Composable () -> Unit = {}) {
    FilaCss(modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).lineaAbajo().padding(vertical = 12.dp, horizontal = 14.dp), separacion = 14.dp) {
        ColumnaCss(Modifier.pesoCss()) {
            Texto(nombre, texto(14.sp, FontWeight.Bold))
            if (detalle.isNotEmpty()) Texto(detalle, texto(12.sp, color = AioColores.Apagado))
        }
        derecha()
    }
}

/** El botón chico de las filas (relleno 7 × 12, 13 px). */
@Composable
internal fun BotonFila(etiqueta: String, clave: String, alElegir: () -> Unit) {
    Boton(Modifier.accion(clave, 12.dp, alElegir = alElegir), relleno = PaddingValues(vertical = 7.dp, horizontal = 12.dp)) {
        Texto(etiqueta, texto(13.sp), sinCorte = true)
    }
}
