package com.aio.musica

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.accion
import com.aio.ui.rellenar
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.Vidrio
import com.aio.ui.absolutoCss
import com.aio.ui.pesoCss
import com.aio.ui.sombras
import com.aio.ui.Sombra
import com.aio.ui.texto

/*
 * MiniReproductor.dc.html: la tarjeta de vidrio de 380 en una esquina mientras estás en otra sección. La canción, el
 * renglón de la letra, el avance, Me gusta, anterior, pausa, siguiente y letras; «Abrir Música» y cerrar (detiene la
 * música). Si Cine está en pausa por la música lo dice con una tarjeta aparte (solo el aviso: no hay video aquí).
 */

/**
 * [esquina]: 0 arriba izquierda, 1 arriba derecha, 2 abajo izquierda, 3 abajo derecha (Configuración › Música ›
 * Mini reproductor). [cinePausado]: Cine se detuvo por la música y se reanuda solo.
 */
@Composable
fun MiniReproductor(
    motor: MotorMusica,
    estado: EstadoMusica,
    cinePausado: Boolean,
    esquina: Int,
    alAbrirMusica: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val r = motor.vistaReproduccion()
    val c = r.actual ?: return
    if (estado.miniCerrado) return
    val acento = LocalAioTema.current.acento
    val alinear = when (esquina) { 0 -> Alignment.TopStart; 1 -> Alignment.TopEnd; 2 -> Alignment.BottomStart; else -> Alignment.BottomEnd }
    val gusta = motor.esMeGusta(c.id)
    // abajo queda encima de la fila de pistas y del acceso al menú lateral (abajo a la izquierda)
    CajaCss(modifier.fillMaxSize().padding(start = 28.dp, top = 28.dp, end = 28.dp, bottom = if (esquina >= 2) 52.dp else 28.dp), alineacion = alinear) {
        Vidrio(Modifier.width(380.dp), radio = 26.dp) {
            ColumnaCss(Modifier.fillMaxWidth().padding(14.dp), separacion = 10.dp) {
                FilaCss(Modifier.fillMaxWidth(), separacion = 12.dp) {
                    PortadaCaja(colorMusica(c.id, c.color), c.portada, 58.dp, 8.dp)
                    ColumnaCss(Modifier.pesoCss(1f)) {
                        Texto(c.titulo, texto(14.sp, FontWeight.Bold), lineas = 1)
                        Texto(c.artista, texto(12.sp, color = AioColores.TextoSecundario), lineas = 1)
                    }
                    IbMusica(AioIconos.PantallaCompleta, Modifier.accion("mini:abrir", 12.dp) { alAbrirMusica() }, tamanoIcono = 16.dp, color = AioColores.TextoSecundario)
                    IbMusica(AioIconos.Cerrar, Modifier.accion("mini:cerrar", 12.dp) { motor.detener(); estado.miniCerrado = true }, tamanoIcono = 16.dp, color = AioColores.TextoSecundario)
                }
                r.lineaLetra?.let { Texto("“$it”", texto(12.sp, color = AioColores.TextoSecundario.copy(alpha = 1f)), lineas = 1) }
                FilaCss(Modifier.fillMaxWidth(), separacion = 8.dp, alinear = AlinearCss.Centro) {
                    Texto(formatoTiempo(r.posicionMs), texto(11.sp, color = AioColores.Apagado), sinCorte = true)
                    DeslizadorMusica(r.progreso, { f -> motor.irA((f * r.duracionMs).toLong()) }, Modifier.pesoCss(1f), alto = 4.dp, areaAlto = 14.dp, riel = RielMusica, color = acento, alSoltar = true)
                    Texto(formatoTiempo(r.duracionMs), texto(11.sp, color = AioColores.Apagado), sinCorte = true)
                }
                FilaCss(Modifier.fillMaxWidth(), separacion = 14.dp, justificar = Justificar.Centro, alinear = AlinearCss.Centro) {
                    IbMusica(
                        if (gusta) rellenar(AioIconos.Corazon) else AioIconos.Corazon, Modifier.accion("mini:megusta", 12.dp) { motor.alternarMeGusta(c) },
                        tamano = 40.dp, tamanoIcono = 18.dp, color = if (gusta) AioColores.Verde else AioColores.TextoSecundario,
                    )
                    IbMusica(AioIconos.Anterior, Modifier.accion("mini:anterior", 12.dp) { motor.anterior() }, tamano = 40.dp, tamanoIcono = 20.dp)
                    Box(
                        Modifier.size(44.dp).clip(CircleShape).background(Color.White).accion("mini:pausa", 22.dp) { motor.alternarPausa() },
                        contentAlignment = Alignment.Center,
                    ) { AioIcono(if (r.sonando) AioIconos.Pausa else AioIconos.Jugar, Color.Black, 20.dp) }
                    IbMusica(AioIconos.Siguiente, Modifier.accion("mini:siguiente", 12.dp) { motor.siguiente() }, tamano = 40.dp, tamanoIcono = 20.dp)
                    IbMusica(AioIconos.Microfono, Modifier.accion("mini:letras", 12.dp) { estado.irA(PestanaMusica.Letras); alAbrirMusica() }, tamano = 40.dp, tamanoIcono = 18.dp)
                }
            }
        }
    }
    if (cinePausado) CajaCss(modifier.fillMaxSize().padding(28.dp), alineacion = if (esquina == 0 || esquina == 2) Alignment.BottomEnd else Alignment.BottomStart) {
        AvisoCinePausado()
    }
}

/** La tarjeta de Cine pausada por la música: solo el aviso (la reanudación es automática, no hay botón). */
@Composable
private fun AvisoCinePausado() {
    ColumnaCss(
        Modifier.width(300.dp).height(170.dp).sombras(14f, Sombra(Color.Black.copy(alpha = 0.55f), 0f, 20f, 50f, 0f)).clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF1D2B44), Color(0xFF3B2141)))).padding(10.dp),
        alinear = AlinearCss.Inicio, justificar = Justificar.Entre,
    ) {
        Texto(
            "Cine · en pausa por la música", texto(12.sp, FontWeight.SemiBold, AioColores.Texto),
            Modifier.clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.6f)).padding(vertical = 4.dp, horizontal = 8.dp), sinCorte = true,
        )
        Texto("Se reanuda solo cuando pausas o cierras la música", texto(11.sp, color = AioColores.TextoSecundario), lineas = 1)
    }
}
