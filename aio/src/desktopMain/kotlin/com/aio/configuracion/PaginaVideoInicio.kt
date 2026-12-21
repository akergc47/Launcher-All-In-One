package com.aio.configuracion

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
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
import com.aio.ui.contornoCss
import com.aio.ui.degradadoLinealCss
import com.aio.ui.flexCss
import com.aio.ui.tarjeta
import com.aio.ui.texto
import com.aio.video.VideosInicio
import com.aio.video.VistaVideo

/** Lo que muestra Configuración › Pantalla y sonido › Video de inicio. */
class DatosVideoInicio(
    val activo: Boolean,
    val aleatorio: Boolean,
    val volumen: Int,
    val mensaje: Boolean,
    /** La carpeta donde están los videos (se muestra en el título). */
    val carpeta: String,
    val videos: List<VistaVideo>,
    /** El nombre del archivo elegido. */
    val elegido: String?,
    /** Hay un control conectado: se muestra el botón del control (si no, solo el del teclado). */
    val hayLibmpv: Boolean = true,
)

class AccionesVideoInicio(
    val alCambiarActivo: (Boolean) -> Unit = {},
    val alCambiarAleatorio: (Boolean) -> Unit = {},
    val alCambiarVolumen: () -> Unit = {},
    val alCambiarMensaje: (Boolean) -> Unit = {},
    val alSubir: () -> Unit = {},
    val alProbar: () -> Unit = {},
    val alElegir: (VistaVideo) -> Unit = {},
)

/** Los degradados de las miniaturas sin imagen (los de la ilustración), según el nombre. */
private val DegradadosMiniatura = listOf(
    Color(0xFFF5A524) to Color(0xFF7A2E5A), Color(0xFF5A48C8) to Color(0xFF140E3A), Color(0xFF2EC5E8) to Color(0xFF3D2E7A),
)

/**
 * Configuración › Pantalla y sonido › Video de inicio (diseno/ilustraciones/AjustesVideoInicio.dc.html). Cambios con lo que
 * hay: en lugar de «Buscar en el navegador» (el Navegador no está en AIO) un botón «Probar» que lo reproduce ahora, y
 * «Para saltarlo» solo lleva los botones que AIO lee (Xbox y compatibles, y el teclado).
 */
@Composable
fun PaginaVideoInicio(d: DatosVideoInicio, acciones: AccionesVideoInicio = AccionesVideoInicio()) {
    val acento = LocalAioTema.current.acento
    Grupo("Video al abrir AIO") {
        FilaSi("videoActivo", AioIconos.Video, "Mostrar un video de inicio",
            when {
                !d.activo -> "Apagado de fábrica"
                d.videos.isEmpty() -> "Agrega un video abajo: sin videos no se reproduce nada"
                else -> "Se reproduce al abrir AIO"
            }, d.activo, acciones.alCambiarActivo)
        FilaSi("videoAleatorio", AioIconos.Recargar, "Uno distinto cada vez", "Elige al azar entre tus videos", d.aleatorio, acciones.alCambiarAleatorio)
        FilaAjuste(AioIconos.Volumen, "Volumen del video", "", linea = true, Modifier.accion("videoVolumen", 12.dp, alElegir = acciones.alCambiarVolumen)) {
            ValorVolumen(d.volumen)
        }
        FilaSi("videoMensaje", AioIconos.Campana, "Mensaje de bienvenida", "Aparece arriba a la derecha a mitad del video", d.mensaje, acciones.alCambiarMensaje)
    }
    ColumnaCss(separacion = 8.dp) {
        FilaCss(Modifier.padding(start = 4.dp), justificar = Justificar.Entre, separacion = 8.dp) {
            Texto("Mis videos · ${d.carpeta}".uppercase(), texto(12.sp, FontWeight.Bold, AioColores.Apagado, espaciado = 0.6.sp), Modifier.padding(start = 4.dp).flexCss(encoger = 1f))
            FilaCss(separacion = 8.dp) {
                Boton(Modifier.accion("videoSubir", 12.dp, alElegir = acciones.alSubir), relleno = androidx.compose.foundation.layout.PaddingValues(vertical = 7.dp, horizontal = 12.dp)) {
                    AioIcono(AioIconos.Subir, AioColores.Texto, 15.dp)
                    Texto("Subir mi video", texto(13.sp), sinCorte = true)
                }
                if (d.videos.isNotEmpty() && d.hayLibmpv) Boton(
                    Modifier.accion("videoProbar", 12.dp, alElegir = acciones.alProbar), fondo = acento,
                    relleno = androidx.compose.foundation.layout.PaddingValues(vertical = 7.dp, horizontal = 12.dp),
                ) {
                    AioIcono(AioIconos.Jugar, Color.White, 15.dp)
                    Texto("Probar", texto(13.sp), sinCorte = true)
                }
            }
        }
        RejillaCss(4, separacion = 14.dp) {
            for (v in d.videos) TarjetaVideo(v, v.archivo.name == d.elegido, acciones.alElegir)
            // «Agregar»: el mismo botón que «Subir mi video»
            ColumnaCss(
                Modifier.fillMaxWidth().height(110.dp).accion("videoAgregar", 12.dp, alElegir = acciones.alSubir)
                    .drawBehind {
                        drawRoundRect(
                            AioColores.BordeTenue, cornerRadius = CornerRadius(12.dp.toPx()), size = Size(size.width, size.height),
                            style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))),
                        )
                    },
                separacion = 8.dp, alinear = AlinearCss.Centro, justificar = Justificar.Centro,
            ) {
                AioIcono(AioIconos.Mas, AioColores.Texto, 20.dp)
                Texto("Agregar", texto(12.sp, FontWeight.Bold), sinCorte = true)
            }
        }
        Texto(
            if (d.videos.isEmpty()) "Todavía no hay videos. Acepta .webm y .mp4."
            else "Acepta .webm y .mp4.",
            texto(12.sp, color = AioColores.Apagado), Modifier.padding(start = 4.dp),
        )
    }
    ColumnaCss(separacion = 8.dp) {
        EtiquetaGrupo("Para saltarlo")
        FilaCss(separacion = 10.dp, envolver = true) {
            BotonDeSaltar("A", "Xbox", redondo = true)
            BotonDeSaltar("Enter", "Teclado", redondo = false)
        }
        Texto(
            "Se reproduce dentro de AIO, sin pausar ni adelantar. Mantén el botón 1 segundo. Se leen controles Xbox y compatibles.",
            texto(12.sp, color = AioColores.Apagado), Modifier.padding(start = 4.dp),
        )
    }
}

@Composable
private fun TarjetaVideo(v: VistaVideo, elegido: Boolean, alElegir: (VistaVideo) -> Unit) {
    val acento = LocalAioTema.current.acento
    val (a, b) = DegradadosMiniatura[(v.archivo.name.hashCode() and 0x7fffffff) % DegradadosMiniatura.size]
    ColumnaCss(Modifier.accion("video:${v.archivo.name}", 12.dp) { alElegir(v) }, separacion = 8.dp) {
        CajaCss(
            Modifier.fillMaxSize().height(110.dp).clip(RoundedCornerShape(12.dp))
                .let { if (v.miniatura == null) it.background(degradadoLinealCss(135f, 0f to a, 1f to b)) else it.background(Color.Black) }
                .let { if (elegido) it.contornoCss(3.dp, acento, 12.dp, 2.dp) else it },
        ) {
            v.miniatura?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            if (elegido) CajaCss(
                Modifier.absolutoCss(arriba = 8.dp, derecha = 8.dp).clip(RoundedCornerShape(999.dp)).background(acento).padding(vertical = 2.dp, horizontal = 8.dp),
            ) { Texto("Elegido", texto(11.sp, FontWeight.ExtraBold), sinCorte = true) }
            if (v.duracionMs > 0) CajaCss(
                Modifier.absolutoCss(abajo = 8.dp, izquierda = 8.dp).clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.6f)).padding(vertical = 2.dp, horizontal = 7.dp),
            ) { Texto(VideosInicio.duracionTexto(v.duracionMs), texto(11.sp), sinCorte = true) }
        }
        Texto(v.archivo.nameWithoutExtension, texto(12.sp, FontWeight.Bold))
    }
}


/** Un botón de «Para saltarlo»: el círculo (o la tecla), «Saltar intro» y el aparato. */
@Composable
private fun BotonDeSaltar(simbolo: String, aparato: String, redondo: Boolean) {
    ColumnaCss(
        Modifier.clip(RoundedCornerShape(14.dp)).background(AioColores.Tarjeta).padding(vertical = 10.dp, horizontal = 14.dp)
            .widthIn(min = 96.dp).flexCss(encoger = 0f),
        separacion = 6.dp, alinear = AlinearCss.Centro,
    ) {
        CajaCss(
            Modifier.size(38.dp).border(2.dp, AioColores.TextoSecundario, if (redondo) CircleShape else RoundedCornerShape(8.dp)),
            alineacion = Alignment.Center,
        ) { Texto(simbolo, texto(if (redondo) 16.sp else 12.sp, FontWeight.ExtraBold), sinCorte = true) }
        Texto("Saltar intro", texto(12.sp, FontWeight.Bold), sinCorte = true)
        Texto(aparato, texto(11.sp, color = AioColores.Apagado), sinCorte = true)
    }
}
