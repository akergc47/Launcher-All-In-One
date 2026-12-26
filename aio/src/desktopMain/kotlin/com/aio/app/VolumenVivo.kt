package com.aio.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.cine.EstadoCine
import com.aio.cine.MotorCine
import com.aio.entrada.Despachador
import com.aio.musica.AnchoMiniReproductor
import com.aio.musica.EstadoMusica
import com.aio.musica.MotorMusica
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.texto
import kotlinx.coroutines.flow.drop

/** Lo que muestra la barra del volumen: cuánto (0 a 200 %) y de qué es. */
class EstadoVolumen {
    var nivel by mutableIntStateOf(0)
        private set
    var esPelicula by mutableStateOf(false)
        private set
    /** Sube con cada cambio: la barra se ve [VisibleMs] desde el último. */
    var marca by mutableIntStateOf(0)
        private set
    var visible by mutableStateOf(false)
        internal set

    fun mostrar(nivel: Int, esPelicula: Boolean) { this.nivel = nivel; this.esPelicula = esPelicula; visible = true; marca++ }

    companion object { const val VisibleMs = 1_500L }
}

/**
 * Conecta el volumen de toda la app (Vista mantenida con ↑ ↓, o + y − en el teclado): cambia el de la película si se está
 * viendo o suena en imagen en imagen, y si no, el de Música. Con cualquier otro cambio del volumen de Música (el mini
 * reproductor, sus deslizadores) también sale la barra. A pantalla completa la dibuja la interfaz del reproductor.
 */
@Composable
internal fun VolumenConMando(
    volumen: EstadoVolumen, despachador: Despachador, estado: EstadoAio,
    musica: MotorMusica?, cine: MotorCine?, estadoCine: EstadoCine, bloqueado: () -> Boolean,
) {
    DisposableEffect(despachador, musica, cine) {
        despachador.volumen.alCambiar = fun(paso: Int) {
            if (bloqueado() || estado.asistente) return
            val viendo = viendoPelicula(estado, estadoCine)
            if (viendo || (estadoCine.enImagenEnImagen && musica?.ahora?.sonando != true)) {
                val n = cine?.cambiarVolumen(paso)
                if (n != null) { if (!viendo) volumen.mostrar(Math.round(n * 100), esPelicula = true); return }
            }
            val m = musica ?: return
            if (paso > 0 && m.ahora.silencio) m.alternarSilencio()
            m.cambiarVolumen(m.ahora.volumen + 5 * paso)
            volumen.mostrar(m.ahora.volumen, esPelicula = false)
        }
        onDispose { despachador.volumen.alCambiar = null }
    }
    LaunchedEffect(musica) {
        val m = musica ?: return@LaunchedEffect
        snapshotFlow { if (m.ahora.silencio) 0 else m.ahora.volumen }.drop(1).collect { if (!viendoPelicula(estado, estadoCine)) volumen.mostrar(it, esPelicula = false) }
    }
}

/**
 * La barra del volumen: chica, arriba a la derecha, debajo de la etiqueta del mini reproductor; se va sola. Con el mini
 * desplegado queda a su izquierda. No recibe clics ni enfoque.
 */
@Composable
internal fun BarraVolumen(v: EstadoVolumen, estadoMusica: EstadoMusica, modifier: Modifier = Modifier, arriba: androidx.compose.ui.unit.Dp = 26.dp) {
    LaunchedEffect(v.marca) {
        if (v.marca == 0) return@LaunchedEffect
        kotlinx.coroutines.delay(EstadoVolumen.VisibleMs)
        v.visible = false
    }
    AnimatedVisibility(v.visible, modifier.padding(top = arriba, end = 24.dp + if (estadoMusica.miniAbierto) AnchoMiniReproductor + 12.dp else 0.dp), enter = fadeIn(), exit = fadeOut()) {
        val acento = LocalAioTema.current.acento
        Row(
            Modifier.width(196.dp).height(30.dp).clip(RoundedCornerShape(999.dp)).background(Color(0xFF16181E).copy(alpha = 0.92f)).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            AioIcono(if (v.esPelicula) AioIconos.Cine else if (v.nivel == 0) AioIconos.VolumenBajo else AioIconos.Volumen, Color.White, 15.dp)
            Box(Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.2f))) {
                Box(Modifier.fillMaxWidth((v.nivel / 100f).coerceIn(0f, 1f)).height(5.dp).background(if (v.nivel > 100) Color(0xFFFF9F0A) else acento))
            }
            Box(Modifier.width(28.dp), contentAlignment = Alignment.CenterEnd) { Texto("${v.nivel}", texto(12.sp, FontWeight.Bold, Color.White), sinCorte = true) }
        }
    }
}
