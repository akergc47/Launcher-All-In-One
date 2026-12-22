package com.aio.video

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.Boton
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.TipoEvento
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.Vidrio
import com.aio.ui.absolutoCss
import com.aio.ui.pesoCss
import com.aio.ui.texto
import java.io.File

/** Lo que dice el mensaje de bienvenida del video: el saludo y lo que de verdad hay (último juego, descargas listas). */
class MensajeVideo(val saludo: String, val detalle: String, val noche: Boolean)

/** Segundos que hay que mantener A para saltar el video (el anillo de «Mantén para saltar» se llena en 1.2 s). */
const val SegundosParaSaltar = 1.2f

/**
 * La pantalla del video de inicio (diseno/ilustraciones/VideoInicio.dc.html): todo negro, el [fotograma] del video,
 * el mensaje de bienvenida arriba a la derecha ([mensaje]) y abajo a la derecha el anillo «A · Mantén para saltar»
 * que se llena con [progreso] (0 a 1). [alPresionar]/[alSoltar]: el mismo gesto con el mouse o el dedo.
 * [muestra]: lo que se dibuja en lugar del video (solo las capturas de la ilustración: nunca en la app).
 */
@Composable
fun PantallaVideoInicio(
    fotograma: ImageBitmap?,
    mensaje: MensajeVideo?,
    progreso: Float,
    modifier: Modifier = Modifier,
    alCambiarTamano: (IntSize) -> Unit = {},
    alPresionar: () -> Unit = {},
    alSoltar: () -> Unit = {},
    /** 0 a 1: cuánto del negro del principio sigue encima (la ilustración empieza en negro y se aclara en 1.4 s). */
    negro: Float = 0f,
    /** 0 a 1: cómo va entrando el mensaje. */
    entradaMensaje: Float = 1f,
    muestra: (@Composable () -> Unit)? = null,
) {
    val acento = LocalAioTema.current.acento
    CajaCss(modifier.fillMaxSize().background(Color.Black).onSizeChanged(alCambiarTamano)) {
        if (muestra != null) muestra()
        else if (fotograma != null) Image(fotograma, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        if (negro > 0f) Box(Modifier.fillMaxSize().alpha(negro).background(Color.Black))
        if (mensaje != null) {
            Vidrio(
                Modifier.absolutoCss(arriba = 28.dp, derecha = 28.dp, ancho = 400.dp)
                    .graphicsLayer { alpha = entradaMensaje; translationX = (1f - entradaMensaje) * 40f; scaleX = 0.92f + 0.08f * entradaMensaje; scaleY = 0.92f + 0.08f * entradaMensaje },
                radio = 22.dp,
            ) {
                FilaCss(Modifier.padding(vertical = 14.dp, horizontal = 16.dp), separacion = 14.dp) {
                    CajaCss(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(acento), alineacion = Alignment.Center) {
                        AioIcono(if (mensaje.noche) AioIconos.Luna else AioIconos.Jugar, Color.White, 22.dp)
                    }
                    ColumnaCss(Modifier.pesoCss()) {
                        Texto(mensaje.saludo, texto(15.sp, FontWeight.ExtraBold))
                        Texto(mensaje.detalle, texto(12.sp, color = AioColores.TextoVidrio))
                    }
                }
            }
        }
        // «A · Mantén para saltar»: 34 de anillo, a 20 del borde de abajo y de la derecha
        ColumnaCss(
            Modifier.absolutoCss(abajo = 20.dp, derecha = 20.dp)
                .pointerInput(Unit) { detectTapGestures(onPress = { alPresionar(); tryAwaitRelease(); alSoltar() }) },
            separacion = 4.dp, alinear = com.aio.ui.AlinearCss.Centro,
        ) {
            CajaCss(Modifier.size(34.dp), alineacion = Alignment.Center) {
                Canvas(Modifier.size(34.dp)) {
                    // viewBox 48: r 21; fondo negro al 35 %, aro blanco al 35 % de 2 y el avance blanco de 3
                    val k = size.width / 48f
                    val r = 21f * k
                    drawCircle(Color.Black.copy(alpha = 0.35f), r, center)
                    drawCircle(Color.White.copy(alpha = 0.35f), r, center, style = Stroke(2f * k))
                    if (progreso > 0f) {
                        drawArc(
                            Color.White, -90f, 360f * progreso.coerceIn(0f, 1f), false,
                            topLeft = Offset(center.x - r, center.y - r), size = Size(r * 2, r * 2),
                            style = Stroke(3f * k, cap = StrokeCap.Round),
                        )
                    }
                }
                com.aio.shell.GlifoBoton(if (com.aio.shell.conTeclas()) "↵" else "A", lado = 18.dp)
            }
            Texto("Mantén para saltar", texto(11.sp, FontWeight.Bold, espaciado = 0.3.sp), sinCorte = true)
        }
    }
}

/**
 * El video de inicio de verdad: reproduce [archivo] con libmpv ([video]) dentro de AIO. A, Enter o Espacio (o el mouse)
 * mantenidos 1.2 s lo saltan. Si el video falla o no hay libmpv, termina enseguida y AIO sigue. [alTerminar]: se
 * acabó, se saltó o falló.
 */
@Composable
fun VideoInicioVivo(
    video: VideoMpv,
    archivo: File,
    volumen: Int,
    /** El mensaje de bienvenida, pedido cuando le toca salir (null: no se muestra). */
    mensaje: () -> MensajeVideo?,
    alTerminar: () -> Unit,
) {
    var mantenido by remember { mutableStateOf(false) }
    val avance = remember { Animatable(0f) }
    val negro = remember { Animatable(1f) }
    val entrada = remember { Animatable(0f) }
    var tamano by remember { mutableStateOf(IntSize.Zero) }
    var mostrarMensaje by remember { mutableStateOf(false) }
    var terminado by remember { mutableStateOf(false) }
    val mensajeActivo = remember { mensaje() != null }
    fun terminar() { if (!terminado) { terminado = true; alTerminar() } }

    DisposableEffect(video) { onDispose { video.cerrar() } }
    LaunchedEffect(tamano) {
        if (tamano.width > 0 && tamano.height > 0) {
            // se pide a lo más 1280 de ancho: el video se dibuja por software y el resto lo escala la tarjeta gráfica
            val k = minOf(1f, 1280f / tamano.width)
            video.tamano((tamano.width * k).toInt().coerceAtLeast(16), (tamano.height * k).toInt().coerceAtLeast(16))
        }
    }
    LaunchedEffect(archivo) {
        if (!video.abrir(archivo.absolutePath, volumen)) { terminar(); return@LaunchedEffect }
        val empezo = System.currentTimeMillis()
        while (!terminado) {
            kotlinx.coroutines.delay(100)
            when (video.estado) {
                EstadoVideo.Terminado, EstadoVideo.Fallo -> { terminar(); break }
                // un archivo que no abre en 8 s se deja: AIO sigue
                EstadoVideo.Cargando -> if (System.currentTimeMillis() - empezo > 8000) { terminar(); break }
                else -> Unit
            }
            if (!mostrarMensaje && mensajeActivo) {
                val mitad = if (video.duracionMs > 0) video.duracionMs / 2 else 3000L
                if (video.posicionMs >= minOf(mitad, 3000L).coerceAtLeast(500L)) mostrarMensaje = true
            }
        }
    }
    LaunchedEffect(video.hayImagen) { if (video.hayImagen) negro.animateTo(0f, tween(1400)) }
    LaunchedEffect(mostrarMensaje) { if (mostrarMensaje) entrada.animateTo(1f, tween(700)) }
    LaunchedEffect(mantenido) {
        if (mantenido) {
            avance.animateTo(1f, tween((SegundosParaSaltar * 1000).toInt(), easing = LinearEasing))
            if (avance.value >= 1f) terminar()
        } else avance.snapTo(0f)
    }
    ManejarEntrada { e ->
        if (e.boton != Boton.A) return@ManejarEntrada true // mientras suena el video nada más hace algo
        mantenido = e.tipo != TipoEvento.Soltar
        true
    }
    PantallaVideoInicio(
        video.fotograma, if (mostrarMensaje) mensaje() else null, avance.value,
        alCambiarTamano = { tamano = it },
        alPresionar = { mantenido = true }, alSoltar = { mantenido = false },
        negro = negro.value, entradaMensaje = entrada.value,
    )
}
