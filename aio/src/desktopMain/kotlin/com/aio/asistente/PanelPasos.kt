package com.aio.asistente

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.flexCss
import com.aio.ui.pesoCss
import com.aio.ui.texto

/** Los ocho pasos del primer inicio (diseno/ilustraciones/PrimerInicio*.dc.html; sin «Elige tu inicio»: el Inicio es solo el Carrusel). */
val PasosPrimerInicio = listOf("Bienvenida", "Carpeta principal", "Color y fondo", "Tiendas y horas", "Música", "Cine", "Control y atajos", "Listo")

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
