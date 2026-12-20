package com.aio.avisos

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.accion
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.Boton
import com.aio.ui.CajaCss
import com.aio.ui.CapaFlotante
import com.aio.ui.ColumnaCss
import com.aio.ui.DibujoControl
import com.aio.ui.EfectoCapas
import com.aio.ui.FilaCss
import com.aio.ui.Justificar
import com.aio.ui.NivelVidrio
import com.aio.ui.Texto
import com.aio.ui.TinteCapas
import com.aio.ui.absolutoCss
import com.aio.ui.pesoCss
import com.aio.ui.texto
import com.aio.ui.titulo

/*
 * Avisos y centro de notificaciones (diseno/ilustraciones/Notificaciones.dc.html): los avisos salen abajo a la
 * izquierda, encima del acceso al menú (vidrio de 400 de ancho, radio 22) y el centro es una capa de 430 a la derecha.
 */

/** El efecto de la capa (Configuración › General › Apariencia y efectos, «Se aplica a»). */
class EstiloCapa(
    val efecto: EfectoCapas = EfectoCapas.LiquidGlass,
    val nivel: NivelVidrio = NivelVidrio.Normal,
    val tinte: TinteCapas = TinteCapas.Neutro,
)

/** El ícono de cada aviso. */
private fun IconoAviso.imagen(): ImageVector = when (this) {
    IconoAviso.Control -> AioIconos.Juegos
    IconoAviso.Descarga -> AioIconos.Descargar
    IconoAviso.Error -> AioIconos.Info
    IconoAviso.Juego -> AioIconos.Juegos
    IconoAviso.Captura -> AioIconos.Camara
    IconoAviso.Info -> AioIconos.Imagen
}

/** Verde (control, descarga lista), amarillo (alerta) o gris claro. */
private fun Aviso.colorIcono(): Color = when {
    alerta -> AioColores.Naranja
    icono == IconoAviso.Control || icono == IconoAviso.Descarga -> AioColores.Verde
    else -> AioColores.TextoSecundario
}

/** «tIn»: entra desde 40 px a la izquierda, de 92 % a su tamaño y de transparente a visible (0.6 s). */
private val CurvaEntrada = CubicBezierEasing(0.2f, 1.3f, 0.4f, 1f)

/**
 * Los avisos que se ven ahora, abajo a la izquierda (left 32, bottom 30, separación 12). Cada uno se va solo a los
 * [duracion] segundos; un clic abre el centro.
 */
@Composable
fun PilaAvisos(
    avisos: List<Aviso>,
    estilo: EstiloCapa,
    modifier: Modifier = Modifier,
    duracion: Int = 6,
    alTerminar: (Aviso) -> Unit = {},
    alElegir: () -> Unit = {},
) {
    if (avisos.isEmpty()) return
    CajaCss(modifier.fillMaxSize()) {
        // encima del acceso al menú lateral (abajo a la izquierda)
        ColumnaCss(Modifier.absolutoCss(izquierda = 32.dp, abajo = 52.dp), separacion = 12.dp) {
            for (a in avisos) androidx.compose.runtime.key(a.id) {
                val t = remember { Animatable(0f) }
                LaunchedEffect(a.id) {
                    t.animateTo(1f, tween(600, easing = CurvaEntrada))
                }
                LaunchedEffect(a.id, duracion) {
                    kotlinx.coroutines.delay(duracion * 1000L)
                    alTerminar(a)
                }
                Box(
                    Modifier.graphicsLayer {
                        val v = t.value
                        alpha = v.coerceIn(0f, 1f)
                        translationX = (1f - v) * -40f * density
                        val e = 0.92f + 0.08f * v
                        scaleX = e; scaleY = e
                    }.accion("aviso:${a.id}", 22.dp) { alElegir() },
                ) { TarjetaAviso(a, estilo) }
            }
        }
    }
}

/** Un aviso: el dibujo (62 × 44, radio 12, negro al 25 %), el título (800) y el detalle (12 px, #E6E9F0). */
@Composable
private fun TarjetaAviso(a: Aviso, estilo: EstiloCapa) {
    CapaFlotante(Modifier.width(400.dp), estilo.efecto, estilo.nivel, estilo.tinte, radio = 22.dp) {
        FilaCss(Modifier.width(398.dp).padding(vertical = 12.dp, horizontal = 14.dp), separacion = 12.dp) {
            CajaCss(
                Modifier.size(62.dp, 44.dp).clip(RoundedCornerShape(12.dp)).background(Color.Black.copy(alpha = 0.25f)),
                alineacion = Alignment.Center,
            ) {
                if (a.icono == IconoAviso.Control) DibujoControl(Modifier, 52.dp, 32.dp)
                else AioIcono(a.icono.imagen(), if (a.alerta) AioColores.Naranja else Color.White, 24.dp)
            }
            ColumnaCss(Modifier.pesoCss()) {
                Texto(a.titulo, texto(14.sp, FontWeight.ExtraBold), lineas = 1)
                if (a.detalle.isNotEmpty()) Texto(a.detalle, texto(12.sp, color = AioColores.TextoVidrio), lineas = 2)
            }
        }
    }
}

/**
 * El centro de notificaciones (430 de ancho, radio 26, relleno 18, separación 10), a la derecha (se abre desde el menú lateral):
 * título, «Vaciar», los avisos de la sesión por grupo (el más nuevo arriba) y abajo el efecto de las capas.
 * [hace]: «hace 12 min». [efecto]: el nombre del efecto de Apariencia y efectos.
 */
@Composable
fun CentroNotificaciones(
    avisos: List<Aviso>,
    hace: (Aviso) -> String,
    estilo: EstiloCapa,
    modifier: Modifier = Modifier,
    alVaciar: () -> Unit = {},
    alElegir: (Aviso) -> Unit = {},
    alAbrirApariencia: () -> Unit = {},
) {
    CajaCss(modifier.fillMaxSize()) {
        CapaFlotante(
            Modifier.absolutoCss(derecha = 24.dp, arriba = 24.dp, abajo = 24.dp, ancho = 430.dp),
            estilo.efecto, estilo.nivel, estilo.tinte, radio = 26.dp,
        ) {
            ColumnaCss(Modifier.fillMaxSize().padding(18.dp), separacion = 10.dp) {
                FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
                    ColumnaCss {
                        Texto("Notificaciones", titulo(22.sp), sinCorte = true)
                        Texto("De esta sesión · se borran al cerrar AIO", texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
                    }
                    Boton(Modifier.accion("vaciar", 12.dp, alElegir = alVaciar), fondo = Color.White.copy(alpha = 0.14f)) {
                        AioIcono(AioIconos.Basura, AioColores.Texto, 16.dp)
                        Texto("Vaciar", texto(14.sp, FontWeight.Bold), sinCorte = true)
                    }
                }
                ColumnaCss(Modifier.pesoCss().fillMaxWidth().verticalScroll(rememberScrollState()), separacion = 10.dp) {
                    if (avisos.isEmpty()) {
                        Texto("No hay avisos en esta sesión.", texto(13.sp, color = AioColores.TextoSecundario), Modifier.padding(top = 4.dp))
                    }
                    for (c in CategoriaAviso.entries) {
                        val deEsta = avisos.filter { it.categoria == c }
                        if (deEsta.isEmpty()) continue
                        Texto(
                            c.titulo.uppercase(), texto(12.sp, FontWeight.ExtraBold, AioColores.TextoVidrio, espaciado = 0.6.sp),
                            Modifier.padding(top = 4.dp), sinCorte = true,
                        )
                        for (a in deEsta) FilaAvisoCentro(a, hace(a)) { alElegir(a) }
                    }
                }
                FilaCss(
                    Modifier.fillMaxWidth().accion("apariencia", 8.dp, alElegir = alAbrirApariencia),
                    separacion = 8.dp, justificar = Justificar.Centro,
                ) {
                    AioIcono(AioIconos.i040, AioColores.TextoSecundario, 14.dp)
                    Texto("Efecto: ${estilo.efecto.nombre} · se cambia en Apariencia y efectos", texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
                }
            }
        }
    }
}

/** Una fila del centro: relleno 10 × 12, radio 14, negro al 22 %; el ícono en su cuadro de 36 (radio 10, blanco al 10 %). */
@Composable
private fun FilaAvisoCentro(a: Aviso, hace: String, alElegir: () -> Unit) {
    FilaCss(
        Modifier.fillMaxWidth().accion("aviso:${a.id}", 14.dp, alElegir = alElegir)
            .clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(alpha = 0.22f)).padding(vertical = 10.dp, horizontal = 12.dp),
        separacion = 12.dp,
    ) {
        CajaCss(
            Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.1f)),
            alineacion = Alignment.Center,
        ) { AioIcono(a.icono.imagen(), a.colorIcono(), 18.dp) }
        ColumnaCss(Modifier.pesoCss()) {
            Texto(a.titulo, texto(14.sp, FontWeight.Bold), lineas = 1)
            if (a.detalle.isNotEmpty()) Texto(a.detalle, texto(12.sp, color = AioColores.TextoSecundario), lineas = 2)
        }
        Texto(hace, texto(12.sp, color = AioColores.Apagado), sinCorte = true)
    }
}

/** El punto de avisos sin ver (se dibuja sobre el acceso al menú lateral, abajo a la izquierda). */
@Composable
fun PuntoSinLeer(modifier: Modifier = Modifier) {
    Box(modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(AioColores.Rojo).border(1.dp, AioColores.Fondo, RoundedCornerShape(4.dp)))
}
