package com.aio.inicio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.aio.datos.DatosInicio
import com.aio.datos.LocalAbrirJuego
import com.aio.datos.JuegoReciente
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
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.MosaicoBiblioteca
import com.aio.ui.Portada
import com.aio.ui.PortadaBase
import com.aio.ui.RejillaCss
import com.aio.ui.Texto
import com.aio.ui.flexCss
import com.aio.ui.pesoCss
import com.aio.ui.tarjeta
import com.aio.ui.texto
import com.aio.ui.titulo

/**
 * Inicio · Mosaico. Ilustración: diseno/ilustraciones/InicioMosaico.dc.html.
 * El juego enfocado en grande (316×316) junto a una rejilla de 4 columnas con los demás; «Para ti» abajo y,
 * a la derecha, «Ir a» las otras secciones y la descarga en curso.
 */
@Composable
fun InicioMosaico(datos: DatosInicio, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().background(AioColores.Fondo)) {
        BarraSuperior(activa = Seccion.Inicio)
        FilaCss(
            Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 6.dp),
            separacion = 22.dp,
            alinear = AlinearCss.Inicio,
            envolver = true,
        ) {
            ColumnaCss(Modifier.flexCss(crecer = 1f, encoger = 1f, base = 820.dp, minimo = 0.dp), separacion = 14.dp) {
                // z-index: la sombra de la portada enfocada queda encima de «Para ti», como en CSS (z-index 2)
                FilaCss(Modifier.zIndex(2f), separacion = 14.dp, alinear = AlinearCss.Inicio, envolver = true) {
                    datos.recientes.firstOrNull()?.let { PortadaGrande(it) }
                    RejillaCss(4, Modifier.pesoCss(), separacion = 14.dp) {
                        datos.recientes.drop(1).forEach { j ->
                            Portada(
                                nombre = j.nombre, detalle = j.horas, color = j.color,
                                insignia = j.tienda.insignia, colorInsignia = j.tienda.color,
                                enfocada = false, ancho = 150.dp, alto = 150.dp,
                                imagen = j.portada, alTocar = LocalAbrirJuego.current?.let { abrir -> { abrir(j) } },
                            )
                        }
                        MosaicoBiblioteca("Biblioteca", "${datos.totalBiblioteca} juegos", ancho = 150.dp, alto = 150.dp, separacion = 8.dp, tamanoIcono = 26.dp)
                    }
                }
                FilaCss(Modifier.padding(top = 6.dp), separacion = 10.dp) {
                    Texto("Para ti", titulo(18.sp))
                    Texto("de la pestaña Descubrir", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
                }
                FilaCss(separacion = 14.dp) {
                    val abrir = com.aio.datos.LocalAbrirSugerencia.current
                    datos.paraTi.forEach { s ->
                        Portada(
                            s.titulo, s.detalle, s.color, null, Color.Transparent, false, ancho = 210.dp, alto = 118.dp,
                            imagen = s.imagen, alTocar = s.id?.let { id -> abrir?.let { a -> { a(id) } } },
                        )
                    }
                    if (datos.paraTi.isEmpty()) {
                        Texto("Agrega tus fuentes en Juegos › Descargas para ver sugerencias.", texto(12.sp, color = AioColores.Apagado))
                    }
                }
            }
            ColumnaCss(Modifier.flexCss(crecer = 0f, encoger = 1f, base = 300.dp, minimo = 260.dp), separacion = 12.dp) {
                Texto("IR A", texto(12.sp, FontWeight.Bold, AioColores.Apagado, espaciado = 0.5.sp), sinCorte = true)
                AccesoSeccion(AioIconos.Musica, "Música", datos.ultimaCancion?.let { "Sonando: ${it.titulo}" } ?: "Nada sonando")
                AccesoSeccion(
                    AioIconos.Cine, "Cine",
                    datos.seguirViendo?.let { "Seguir viendo: ${it.titulo} · ${it.episodio}" } ?: "Películas y series",
                )
                AccesoSeccion(AioIconos.Tv, "TV en vivo", "${datos.canalesTv} canales")
                AccesoSeccion(AioIconos.Navegador, "Navegador", "${datos.pestanasNavegador} pestañas abiertas")
                datos.descarga?.let { d ->
                    ColumnaCss(Modifier.tarjeta().padding(14.dp), separacion = 8.dp) {
                        Texto("DESCARGAS", texto(12.sp, FontWeight.Bold, AioColores.Apagado), sinCorte = true)
                        Texto("${d.nombre} · ${d.porcentaje}%", texto(12.sp), sinCorte = true)
                        BarraProgreso(d.porcentaje / 100f)
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        FilaPistas(PistasInicio)
    }
}

/** El juego enfocado en grande: nombre de 22, detalle y «Jugar» abajo a la izquierda (relleno 18, separación 8). */
@Composable
private fun PortadaGrande(j: JuegoReciente) {
    val acento = LocalAioTema.current.acento
    PortadaBase(
        j.color, enfocada = true, ancho = 316.dp, alto = 316.dp, insignia = j.tienda.insignia, colorInsignia = j.tienda.color,
        imagen = j.portada, alTocar = LocalAbrirJuego.current?.let { abrir -> { abrir(j) } },
    ) {
        ColumnaCss(
            Modifier.fillMaxSize().padding(18.dp),
            separacion = 8.dp,
            alinear = AlinearCss.Inicio,
            justificar = Justificar.Fin,
        ) {
            Texto(j.nombre, texto(22.sp, FontWeight.Bold, Color.White, interlineado = 26.4.sp))
            Texto(
                listOfNotNull(j.horas, j.faltanCorto).joinToString(" · "),
                texto(12.sp, FontWeight.Medium, Color.White, interlineado = 14.4.sp),
            )
            // .btn con font:inherit dentro de la portada: 13 px negritas, interlineado 1.2
            Boton(fondo = acento, relleno = PaddingValues(vertical = 8.dp, horizontal = 16.dp)) {
                AioIcono(AioIconos.Jugar, AioColores.Texto, 14.dp)
                Texto("Jugar", texto(13.sp, FontWeight.Bold, AioColores.Texto, interlineado = 15.6.sp), sinCorte = true)
            }
        }
    }
}

/** «Ir a»: tarjeta con el ícono de la sección en un cuadro de 42 y dos renglones. */
@Composable
private fun AccesoSeccion(icono: ImageVector, titulo: String, detalle: String) {
    FilaCss(Modifier.tarjeta().padding(14.dp), separacion = 12.dp) {
        CajaCss(Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).background(AioColores.Boton), alineacion = Alignment.Center) {
            AioIcono(icono, AioColores.Texto, 21.dp)
        }
        ColumnaCss {
            Texto(titulo, texto(14.sp, FontWeight.Bold), sinCorte = true)
            Texto(detalle, texto(12.sp, color = AioColores.Apagado), sinCorte = true)
        }
    }
}
