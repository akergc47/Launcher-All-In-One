package com.aio.inicio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.aio.datos.DatosInicio
import com.aio.datos.LocalAbrirJuego
import com.aio.shell.BarraSuperior
import com.aio.shell.FilaPistas
import com.aio.shell.PistasInicio
import com.aio.shell.Seccion
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.BarraProgreso
import com.aio.ui.Boton
import com.aio.ui.BotonIcono
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.MiniaturaVideo
import com.aio.ui.MosaicoBiblioteca
import com.aio.ui.Portada
import com.aio.ui.Punto
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.alinearCss
import com.aio.ui.anchoMaximoPct
import com.aio.ui.bordeArribaCss
import com.aio.ui.bordePunteadoCss
import com.aio.ui.flexCss
import com.aio.ui.pesoCss
import com.aio.ui.tarjeta
import com.aio.ui.texto
import com.aio.ui.titulo

/**
 * Inicio · Escritorio. Ilustración: diseno/ilustraciones/InicioEscritorio.dc.html.
 * Arriba «Continuar jugando» (con el arte del juego) y «Ahora» (música y descarga); luego los instalados con su
 * filtro, la fila de portadas y «Seguir viendo».
 */
@Composable
fun InicioEscritorio(datos: DatosInicio, enfocado: Int = 1, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().background(AioColores.Fondo)) {
        BarraSuperior(activa = Seccion.Inicio)
        FilaCss(
            Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 6.dp),
            separacion = 20.dp,
            alinear = AlinearCss.Estirar,
            envolver = true,
        ) {
            datos.continuar?.let { TarjetaContinuar(datos) }
            TarjetaAhora(datos)
        }
        // Instalados: filtro, título y cuántos
        FilaCss(Modifier.padding(start = 32.dp, end = 32.dp, top = 20.dp, bottom = 10.dp), separacion = 10.dp) {
            BotonIcono(AioIconos.Filtro, color = AioColores.Texto, fondo = Color.White.copy(alpha = 0.12f), tamanoIcono = 18.dp)
            Texto("Instalados", titulo(18.sp))
            Texto(
                "${datos.recientes.size} de ${datos.instalados} · ordenados por último jugado",
                texto(12.sp, color = AioColores.Apagado),
                sinCorte = true,
            )
        }
        // z-index 2 de la portada enfocada: su sombra queda encima de lo de abajo
        FilaCss(Modifier.zIndex(2f).padding(horizontal = 32.dp, vertical = 26.dp), separacion = 14.dp) {
            datos.recientes.forEachIndexed { i, j ->
                Portada(
                    nombre = j.nombre, detalle = j.horas, color = j.color,
                    insignia = j.tienda.insignia, colorInsignia = j.tienda.color,
                    enfocada = i == enfocado, ancho = 118.dp, alto = 166.dp,
                    imagen = j.portada, alTocar = LocalAbrirJuego.current?.let { abrir -> { abrir(j) } },
                )
            }
            MosaicoBiblioteca("Ver todos", "${datos.totalBiblioteca} juegos", ancho = 118.dp, alto = 166.dp, separacion = 8.dp, tamanoIcono = 26.dp)
        }
        FilaCss(Modifier.fillMaxWidth().padding(horizontal = 32.dp), separacion = 14.dp, envolver = true) {
            datos.seguirViendo?.let { s ->
                FilaCss(
                    Modifier.width(520.dp).tarjeta().padding(start = 12.dp, top = 12.dp, end = 14.dp, bottom = 12.dp),
                    separacion = 16.dp,
                ) {
                    MiniaturaVideo(s.color, s.progreso)
                    ColumnaCss(Modifier.pesoCss(), separacion = 3.dp) {
                        Texto("SEGUIR VIENDO · CINE", texto(12.sp, FontWeight.Bold, AioColores.Apagado, espaciado = 0.5.sp), sinCorte = true)
                        Texto(s.titulo, texto(15.sp, FontWeight.Bold), lineas = 1)
                        Texto(
                            listOfNotNull(s.episodio, s.capitulo, s.falta).joinToString(" · "),
                            texto(12.sp, color = AioColores.Apagado),
                            sinCorte = true,
                        )
                    }
                    Boton(fondo = Color.White.copy(alpha = 0.12f)) {
                        AioIcono(AioIconos.Jugar, AioColores.Texto, 16.dp)
                        Texto("Reanudar", texto(14.sp), sinCorte = true)
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        FilaPistas(PistasInicio)
    }
}

/** «Continuar jugando»: tarjeta azul de 250 de alto con el arte del juego (recuadro punteado) a la derecha. */
@Composable
private fun TarjetaContinuar(datos: DatosInicio) {
    val c = datos.continuar ?: return
    val acento = LocalAioTema.current.acento
    CajaCss(Modifier.flexCss(crecer = 1f, encoger = 1f, base = 640.dp, minimo = 0.dp).height(250.dp).tarjeta(fondo = Color(0xFF1E2A44))) {
        CajaCss(
            Modifier.absolutoCss(arriba = 18.dp, derecha = 18.dp, abajo = 18.dp, anchoPct = 0.46f)
                .bordePunteadoCss(1.dp, Color.White.copy(alpha = 0.25f), 14.dp),
            alineacion = Alignment.Center,
        ) {
            Texto("Arte del juego", texto(12.sp, color = Color.White.copy(alpha = 0.55f)), sinCorte = true)
        }
        FilaCss(Modifier.fillMaxSize().padding(26.dp), alinear = AlinearCss.Fin) {
            ColumnaCss(Modifier.anchoMaximoPct(0.48f), separacion = 8.dp) {
                Texto("CONTINUAR JUGANDO", texto(12.sp, FontWeight.SemiBold, AioColores.TextoSecundario, espaciado = 0.5.sp), sinCorte = true)
                Texto(c.juego.nombre, titulo(34.sp))
                Texto(
                    "${c.juego.horas} · última vez ${c.ultimaVez} · ${c.juego.tienda.nombre}",
                    texto(12.sp, color = AioColores.TextoSecundario),
                )
                FilaCss(Modifier.padding(top = 6.dp), separacion = 10.dp) {
                    Boton(fondo = acento) {
                        AioIcono(AioIconos.Jugar, AioColores.Texto, 16.dp)
                        Texto("Jugar", texto(14.sp, FontWeight.Bold), sinCorte = true)
                    }
                    Boton(fondo = Color.White.copy(alpha = 0.12f)) { Texto("Detalles", texto(14.sp), sinCorte = true) }
                }
            }
        }
    }
}

/** «Ahora»: lo que suena, sus controles y la descarga en curso. */
@Composable
private fun TarjetaAhora(datos: DatosInicio) {
    ColumnaCss(
        Modifier.flexCss(crecer = 0f, encoger = 1f, base = 380.dp, minimo = 280.dp).height(250.dp).tarjeta().padding(18.dp),
        separacion = 12.dp,
    ) {
        Texto("AHORA", texto(12.sp, FontWeight.Bold, AioColores.Apagado, espaciado = 0.5.sp), sinCorte = true)
        datos.ultimaCancion?.let { m ->
            FilaCss(separacion = 12.dp) {
                Box(Modifier.size(58.dp).clip(RoundedCornerShape(10.dp)).background(m.color))
                ColumnaCss(separacion = 2.dp) {
                    Texto(m.titulo, texto(14.sp, FontWeight.Bold), sinCorte = true)
                    Texto(m.artista, texto(12.sp, color = AioColores.Apagado), sinCorte = true)
                    BarraProgreso(m.progreso, Modifier.alinearCss(AlinearCss.Estirar).padding(top = 6.dp))
                }
            }
        }
        FilaCss(separacion = 6.dp, justificar = Justificar.Centro) {
            BotonIcono(AioIconos.Anterior)
            BotonIcono(AioIconos.Pausa, color = AioColores.Fondo, fondo = AioColores.Texto, redondo = true)
            BotonIcono(AioIconos.Siguiente)
        }
        datos.descarga?.let { d ->
            FilaCss(Modifier.bordeArribaCss(1.dp, AioColores.BordeTarjeta).padding(top = 8.dp), separacion = 10.dp) {
                Punto(AioColores.Verde)
                Texto("Descargando: ${d.nombre} · ${d.porcentaje}% · ${d.velocidad}", texto(12.sp), sinCorte = true)
            }
        }
    }
}
