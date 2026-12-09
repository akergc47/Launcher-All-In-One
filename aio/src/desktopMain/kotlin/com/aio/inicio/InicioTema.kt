package com.aio.inicio

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.aio.datos.DatosInicio
import com.aio.datos.LocalAbrirJuego
import com.aio.datos.JuegoReciente
import com.aio.shell.FilaPistas
import com.aio.shell.PistasInicio
import com.aio.shell.Seccion
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.ImagenPortada
import com.aio.ui.AioIconos
import com.aio.ui.Boton
import com.aio.ui.BotonIcono
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Insignia
import com.aio.ui.Justificar
import com.aio.ui.Kbd
import com.aio.ui.MiniaturaVideo
import com.aio.ui.Sombra
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.cajaCss
import com.aio.ui.degradadoLinealCss
import com.aio.ui.degradadoRadialElipse
import com.aio.ui.margenIzquierdoCss
import com.aio.ui.medida
import com.aio.ui.pesoCss
import com.aio.ui.sombras
import com.aio.ui.texto

private val TextoAurora = Color(0xFFC9D6F0)
private val TextoAuroraClaro = Color(0xFFDDE6FA)

/** Fondo del tema Aurora: azul a 135°, un resplandor del color del juego a la derecha y velos oscuros. */
@Composable
fun FondoAurora(colorJuego: Color = Color(0xFF7A2E2E)) {
    CajaCss(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().background(
                degradadoLinealCss(135f, 0f to Color(0xFF1D3A7A), 0.45f to Color(0xFF16306A), 1f to Color(0xFF0B1B3E)),
            ),
        )
        // right:0; top:0; bottom:0; width:64%; radial-gradient(110% 80% at 68% 28%, color al 75 %, transparente 62%)
        Box(
            Modifier.absolutoCss(derecha = 0.dp, arriba = 0.dp, abajo = 0.dp, anchoPct = 0.64f).drawBehind {
                degradadoRadialElipse(1.1f, 0.8f, 0.68f, 0.28f, colorJuego.copy(alpha = 0.75f), 0.62f)
            },
        )
        val velo = Color(0xFF081028)
        Box(
            Modifier.fillMaxSize()
                .background(degradadoLinealCss(0f, 0f to velo.copy(alpha = 0.85f), 0.4f to velo.copy(alpha = 0f)))
                .background(degradadoLinealCss(90f, 0f to velo.copy(alpha = 0.9f), 0.42f to velo.copy(alpha = 0.45f), 0.7f to velo.copy(alpha = 0f))),
        )
    }
}

/**
 * Inicio del tema Aurora (estilo consola de pestañas). Ilustración: diseno/ilustraciones/InicioTema.dc.html.
 * Pestañas arriba, portadas cuadradas, el juego enfocado en letras delgadas y grandes, «Multimedia» abajo.
 */
@Composable
fun InicioTema(
    datos: DatosInicio,
    modifier: Modifier = Modifier,
    enfocado: Int = 0,
    nombreTema: String = "Aurora",
    /** El cuadro de la biblioteca (al final de la fila): abre Juegos › Biblioteca. */
    alAbrirBiblioteca: (() -> Unit)? = null,
) {
    // el último cuadro (biblioteca) también se enfoca: entonces la ficha habla de la biblioteca
    val enBiblioteca = enfocado == datos.recientes.size
    val juego = if (enBiblioteca) null else datos.recientes.getOrNull(enfocado) ?: datos.recientes.firstOrNull()
    CajaCss(modifier.fillMaxSize().background(AioColores.Fondo)) {
        FondoAurora(juego?.color ?: Color(0xFF7A2E2E))
        ColumnaCss(Modifier.fillMaxSize()) {
            BarraAurora(Seccion.Inicio)
            // portadas cuadradas: la enfocada de 118 con anillo blanco, las demás de 96
            FilaCss(Modifier.zIndex(2f).padding(start = 48.dp, end = 48.dp, top = 34.dp), separacion = 12.dp) {
                datos.recientes.forEachIndexed { i, j -> Cuadro(j, i == enfocado) }
                val lado: Dp = if (enBiblioteca) 118.dp else 96.dp
                var m = Modifier.medida("caja", "sq").size(lado)
                if (enBiblioteca) m = m.sombras(14f, Sombra(Color.White, extension = 3f), Sombra(Color.Black.copy(alpha = 0.45f), y = 16f, desenfoque = 30f))
                if (alAbrirBiblioteca != null) m = m.clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null, onClick = alAbrirBiblioteca)
                CajaCss(m.clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.1f)), alineacion = Alignment.Center) {
                    AioIcono(AioIconos.Biblioteca, TextoAuroraClaro, 30.dp)
                }
            }
            if (juego != null) FichaAurora(juego)
            else if (enBiblioteca) FichaBibliotecaAurora(datos.totalBiblioteca, datos.instalados)
            Spacer(Modifier.pesoCss())
            ColumnaCss(Modifier.padding(start = 48.dp, end = 48.dp, bottom = 14.dp), separacion = 10.dp) {
                Texto("Multimedia", texto(12.sp, FontWeight.Medium, TextoAurora, espaciado = 0.3.sp), sinCorte = true)
                FilaCss(separacion = 14.dp, envolver = true) {
                    datos.seguirViendo?.let { s ->
                        TarjetaAurora("SEGUIR VIENDO · CINE", s.titulo, "${s.episodio} · ${s.falta}") {
                            MiniaturaVideo(s.color, s.progreso, colorAvance = Color.White)
                        }
                    }
                    datos.ultimaCancion?.let { c ->
                        TarjetaAurora("ÚLTIMA CANCIÓN · MÚSICA", c.titulo, "${c.artista} · ${c.posicion}") {
                            Box(Modifier.size(68.dp).clip(RoundedCornerShape(10.dp)).background(c.color))
                        }
                    }
                }
            }
            FilaPistas(
                PistasInicio,
                color = TextoAurora,
                relleno = PaddingValues(start = 48.dp, end = 48.dp, top = 8.dp, bottom = 14.dp),
            ) {
                Texto(
                    "Tema: $nombreTema · se cambia en Configuración › General › Apariencia y efectos",
                    texto(12.sp, color = TextoAuroraClaro),
                    sinCorte = true,
                )
            }
        }
    }
}

/** Barra del tema: pestañas de texto (17, delgadas) entre LB y RB; a la derecha íconos, baterías, hora y perfil. */
@Composable
private fun BarraAurora(seccion: Seccion) {
    FilaCss(Modifier.fillMaxWidth().padding(start = 48.dp, end = 48.dp, top = 22.dp), separacion = 18.dp, justificar = Justificar.Entre) {
        FilaCss(separacion = 22.dp) {
            Kbd("LB")
            Seccion.entries.forEach { s ->
                val activa = s == seccion
                Texto(
                    s.titulo,
                    texto(17.sp, if (activa) FontWeight.SemiBold else FontWeight.Light, if (activa) Color.White else TextoAurora),
                    Modifier.padding(horizontal = 2.dp, vertical = 6.dp),
                    sinCorte = true,
                )
            }
            Kbd("RB")
        }
        FilaCss(separacion = 6.dp) {
            BotonIcono(AioIconos.Buscar)
            BotonIcono(AioIconos.Campana)
            BotonIcono(AioIconos.Engrane)
            FilaCss(Modifier.margenIzquierdoCss(6.dp), separacion = 6.dp) {
                AioIcono(AioIconos.Juegos, AioColores.Verde, 18.dp)
                Texto("70 %", texto(12.sp, color = TextoAuroraClaro), sinCorte = true)
            }
            FilaCss(Modifier.margenIzquierdoCss(10.dp), separacion = 6.dp) {
                AioIcono(AioIconos.BateriaPc, TextoAuroraClaro, 17.dp)
                Texto("82 %", texto(12.sp, color = TextoAuroraClaro), sinCorte = true)
            }
            Texto("7:24 p. m.", texto(17.sp, FontWeight.Light, TextoAuroraClaro), Modifier.margenIzquierdoCss(12.dp), sinCorte = true)
            CajaCss(
                Modifier.margenIzquierdoCss(8.dp).size(34.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)),
                alineacion = Alignment.Center,
            ) { AioIcono(AioIconos.Usuario, TextoAuroraClaro, 18.dp) }
        }
    }
}

/** «.sq»: portada cuadrada (radio 14) con su insignia; la enfocada mide 118 y lleva anillo blanco de 3 y sombra. */
@Composable
private fun Cuadro(j: JuegoReciente, enfocado: Boolean) {
    val lado: Dp = if (enfocado) 118.dp else 96.dp
    var m = Modifier.medida("caja", "sq").size(lado)
    if (enfocado) m = m.sombras(14f, Sombra(Color.White, extension = 3f), Sombra(Color.Black.copy(alpha = 0.45f), y = 16f, desenfoque = 30f))
    val abrir = LocalAbrirJuego.current
    if (abrir != null) m = m.clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) { abrir(j) }
    CajaCss(m.clip(RoundedCornerShape(14.dp)).background(j.color)) {
        j.portada?.let { ImagenPortada(it, Modifier.fillMaxSize()) }
        CajaCss(Modifier.fillMaxSize().padding(6.dp), alineacion = Alignment.TopEnd) { Insignia(j.tienda.insignia, j.tienda.color) }
    }
}

/** Con el cuadro de la biblioteca enfocado: «Tu biblioteca», cuántos juegos hay y «Abrir». */
@Composable
private fun FichaBibliotecaAurora(total: Int, instalados: Int) {
    ColumnaCss(Modifier.widthIn(max = 760.dp).padding(start = 48.dp, end = 48.dp, top = 40.dp), separacion = 12.dp) {
        Texto("Biblioteca y pestañas de Juegos", texto(12.sp, color = TextoAurora), sinCorte = true)
        Texto("Tu biblioteca", texto(58.sp, FontWeight.Light, espaciado = (-0.5).sp, interlineado = 60.9.sp))
        Texto("$total ${if (total == 1) "juego" else "juegos"} · $instalados instalados", texto(15.sp, FontWeight.Light, TextoAurora), sinCorte = true)
        FilaCss(Modifier.padding(top = 8.dp), separacion = 12.dp) {
            Boton(
                fondo = Color.White,
                forma = RoundedCornerShape(999.dp),
                relleno = PaddingValues(vertical = 12.dp, horizontal = 44.dp),
            ) { Texto("Abrir", texto(15.sp, FontWeight.SemiBold, AioColores.Fondo), sinCorte = true) }
        }
    }
}

/** Nombre del juego en Inter 58 delgada, tienda arriba, horas abajo, «Jugar» blanco y más opciones. */
@Composable
private fun FichaAurora(j: JuegoReciente) {
    ColumnaCss(Modifier.widthIn(max = 760.dp).padding(start = 48.dp, end = 48.dp, top = 40.dp), separacion = 12.dp) {
        FilaCss(separacion = 8.dp) {
            CajaCss(Modifier.clip(RoundedCornerShape(6.dp)).background(j.tienda.color).padding(horizontal = 7.dp, vertical = 2.dp)) {
                Texto(j.tienda.insignia, texto(11.sp, FontWeight.ExtraBold, Color.White), sinCorte = true)
            }
            Texto("${j.tienda.nombre} · ${j.estado}", texto(12.sp, color = TextoAurora), sinCorte = true)
        }
        Texto(j.nombre, texto(58.sp, FontWeight.Light, espaciado = (-0.5).sp, interlineado = 60.9.sp))
        Texto(listOfNotNull(j.horasJugadas, j.faltan).joinToString(" · "), texto(15.sp, FontWeight.Light, TextoAurora), sinCorte = true)
        FilaCss(Modifier.padding(top = 8.dp), separacion = 12.dp) {
            Boton(
                fondo = Color.White,
                forma = RoundedCornerShape(999.dp),
                relleno = PaddingValues(vertical = 12.dp, horizontal = 44.dp),
            ) { Texto("Jugar", texto(15.sp, FontWeight.SemiBold, AioColores.Fondo), sinCorte = true) }
            CajaCss(
                Modifier.medida("caja", "ib").size(44.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)),
                alineacion = Alignment.Center,
            ) { AioIcono(AioIconos.MasOpciones, Color.White, 20.dp) }
        }
    }
}

/** «.mc»: tarjeta azul translúcida (borde blanco al 14 %, radio 16) de 380 de ancho. */
@Composable
private fun TarjetaAurora(etiqueta: String, titulo: String, detalle: String, imagen: @Composable () -> Unit) {
    FilaCss(
        Modifier.width(380.dp).medida("caja", "mc")
            .cajaCss(Color(0xFF08122C).copy(alpha = 0.55f), 16.dp, 1.dp, Color.White.copy(alpha = 0.14f))
            .padding(start = 12.dp, top = 12.dp, end = 14.dp, bottom = 12.dp),
        separacion = 14.dp,
    ) {
        imagen()
        ColumnaCss(Modifier.pesoCss(), separacion = 3.dp) {
            Texto(etiqueta, texto(11.sp, FontWeight.Bold, TextoAurora, espaciado = 0.5.sp), sinCorte = true)
            Texto(titulo, texto(15.sp, FontWeight.SemiBold), lineas = 1)
            Texto(detalle, texto(12.sp, color = TextoAurora), lineas = 1)
        }
        BotonIcono(AioIconos.Jugar, color = AioColores.Fondo, fondo = Color.White, redondo = true, tamanoIcono = 16.dp)
    }
}
