package com.aio.configuracion

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.app.FormatoHora
import com.aio.asistente.ColoresPrincipales
import com.aio.asistente.nombreDeColor
import com.aio.entrada.accion
import com.aio.ui.AioColores
import com.aio.ui.AioIconos
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.contornoCss
import com.aio.ui.pesoCss
import com.aio.ui.tarjeta
import com.aio.ui.texto

/** Lo que cambia «Color, fondo y hora». */
class AccionesAspecto(
    val alElegirColor: (Color) -> Unit = {},
    /** «Otro color»: el selector de colores de Windows. */
    val alElegirColorPropio: () -> Unit = {},
    val alElegirFondo: (negroPuro: Boolean) -> Unit = {},
    val alCambiarTextoGrande: (Boolean) -> Unit = {},
    val alCambiarFormatoHora: () -> Unit = {},
)

/**
 * Pantalla y sonido › Color, fondo y hora: el color principal (los mismos ocho del asistente y uno propio), el fondo
 * (Oscuro o Negro puro), el texto grande y cómo se escribe la hora del menú lateral. El color principal es
 * [LocalAioTema] (así la página se ve con el color elegido).
 */
@Composable
fun PaginaAspecto(negroPuro: Boolean, textoGrande: Boolean, formato: FormatoHora, horaAhora: String, a: AccionesAspecto = AccionesAspecto()) {
    val acento = LocalAioTema.current.acento
    ColumnaCss(separacion = 8.dp) {
        EtiquetaGrupo("Color principal")
        ColumnaCss(Modifier.fillMaxWidth().tarjeta().padding(vertical = 16.dp, horizontal = 18.dp), separacion = 12.dp) {
            FilaCss(separacion = 14.dp, envolver = true) {
                for ((c, nombre) in ColoresPrincipales) {
                    // el elegido lleva el anillo blanco (antes de recortar el círculo, para que se vea)
                    Box(
                        Modifier.size(44.dp).accion("color:$nombre", 22.dp, 4.dp) { a.alElegirColor(c) }
                            .let { if (c == acento) it.contornoCss(3.dp, Color.White, 22.dp, 4.dp) else it }
                            .clip(CircleShape).background(c),
                    )
                }
                val propio = ColoresPrincipales.none { it.first == acento }
                Box(
                    Modifier.size(44.dp).accion("color:propio", 22.dp, 4.dp, alElegir = a.alElegirColorPropio)
                        .let { if (propio) it.contornoCss(3.dp, Color.White, 22.dp, 4.dp) else it }
                        .clip(CircleShape)
                        .drawBehind {
                            rotate(-90f) {
                                drawCircle(Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color(0xFF00FF00), Color.Cyan, Color.Blue, Color.Magenta, Color.Red)))
                            }
                        },
                )
            }
            Texto(
                "${nombreDeColor(acento)} · se usa en los botones principales, las barras y lo elegido. El círculo de colores abre el selector de Windows.",
                texto(12.sp, color = AioColores.Apagado),
            )
        }
    }
    ColumnaCss(separacion = 8.dp) {
        EtiquetaGrupo("Fondo")
        FilaCss(Modifier.fillMaxWidth(), separacion = 10.dp) {
            for ((titulo, detalle, negro) in listOf(Triple("Oscuro", "Gris muy oscuro", false), Triple("Negro puro", "Ideal para pantallas OLED", true))) {
                val elegido = negro == negroPuro
                val forma = RoundedCornerShape(12.dp)
                ColumnaCss(
                    Modifier.pesoCss().accion("fondo:$titulo", 12.dp) { a.alElegirFondo(negro) }
                        .clip(forma).background(if (elegido) AioColores.Boton else AioColores.Tarjeta)
                        .border(2.dp, if (elegido) acento else AioColores.Circulo, forma).padding(2.dp).padding(vertical = 12.dp, horizontal = 14.dp),
                    separacion = 4.dp,
                ) {
                    Texto(titulo, texto(14.sp, FontWeight.Bold))
                    Texto(detalle, texto(12.sp, color = AioColores.Apagado))
                }
            }
        }
    }
    Grupo("Texto y hora") {
        FilaSi("textoGrande", AioIconos.Lista, "Texto grande", "Las letras de toda AIO un 15 % más grandes", textoGrande, a.alCambiarTextoGrande)
        FilaValor("formatoHora", AioIconos.Reloj, "Formato de hora", "La hora del menú lateral. Ahora se ve «$horaAhora»", formato.titulo, a.alCambiarFormatoHora)
    }
}
