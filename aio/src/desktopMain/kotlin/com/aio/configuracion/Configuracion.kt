package com.aio.configuracion

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.shell.BarraSuperior
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.Boton
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.flexCss
import com.aio.ui.pesoCss
import com.aio.ui.texto
import com.aio.ui.titulo
import com.aio.entrada.accion

/*
 * Configuración (se entra con el engrane de la barra de arriba): el título con las seis secciones en chips, el menú
 * de cada sección a la izquierda (250 px) y la página a la derecha (hasta 900 px). Igual en todas las ilustraciones
 * Ajustes*.dc.html.
 */

/** Una entrada del menú de la izquierda. */
data class EntradaMenu(
    val icono: () -> ImageVector,
    val nombre: String,
    /** Título que abre un bloque del menú (Cine). */
    val grupo: String? = null,
    /** Va sangrada bajo la anterior, sin ícono (Cine). */
    val sub: Boolean = false,
)

/** Las secciones de Configuración, con su ícono y su menú (en el orden de las ilustraciones). */
enum class SeccionAjustes(val nombre: String, val icono: () -> ImageVector, val menu: List<EntradaMenu>) {
    General(
        "General", { AioIconos.Deslizadores },
        listOf(
            EntradaMenu({ AioIconos.Deslizadores }, "Apariencia y efectos"),
            EntradaMenu({ AioIconos.Navegador }, "Idioma y región"),
            EntradaMenu({ AioIconos.Apagar }, "Inicio con Windows"),
            EntradaMenu({ AioIconos.Video }, "Video de inicio"),
            EntradaMenu({ AioIconos.Carpeta }, "Carpetas y almacenamiento"),
            EntradaMenu({ AioIconos.Juegos }, "Controles"),
            EntradaMenu({ AioIconos.Teclado }, "Teclado en pantalla"),
            EntradaMenu({ AioIconos.Raton }, "Puntero con el stick"),
            EntradaMenu({ AioIconos.Campana }, "Notificaciones"),
            EntradaMenu({ AioIconos.Procesador }, "Rendimiento y ahorro"),
            EntradaMenu({ AioIconos.Sincronizar }, "Actualizaciones y respaldo"),
            EntradaMenu({ AioIconos.Llave }, "Claves de servicios"),
        ),
    ),
    Juegos(
        "Juegos", { AioIconos.Juegos },
        listOf(
            EntradaMenu({ AioIconos.Biblioteca }, "Biblioteca y portadas"),
            EntradaMenu({ AioIconos.Cuadricula }, "Tiendas y cuentas"),
            EntradaMenu({ AioIconos.Imagen }, "Tema del inicio"),
            EntradaMenu({ AioIconos.Musica }, "Sonidos, música y animaciones"),
            EntradaMenu({ AioIconos.Descargar }, "Descargas de otras fuentes"),
            EntradaMenu({ AioIconos.Teclado }, "Menú rápido y Big Picture"),
            EntradaMenu({ AioIconos.Velocimetro }, "Rendimiento en juego"),
            EntradaMenu({ AioIconos.Grafica }, "Estadísticas y calificaciones"),
        ),
    ),
    Musica(
        "Música", { AioIconos.Musica },
        listOf(
            EntradaMenu({ AioIconos.Jugar }, "Reproducción"),
            EntradaMenu({ AioIconos.Descargar }, "Descargas y espacio"),
            EntradaMenu({ AioIconos.Microfono }, "Letras"),
            EntradaMenu({ AioIconos.Carpeta }, "Música de mi PC"),
            EntradaMenu({ AioIconos.Usuario }, "Cuenta de YouTube Music"),
            EntradaMenu({ AioIconos.ImagenEnImagen }, "Mini reproductor y audio"),
        ),
    ),
    Cine(
        "Cine", { AioIconos.Cine },
        // las páginas de AjustesCine.dc.html, en su orden
        com.aio.cine.PaginaCine.entries.map { p -> EntradaMenu({ iconoDe(p) }, p.nombre, p.grupo, p.sub) },
    ),
}

/**
 * El marco de Configuración: barra de arriba (con el engrane marcado), título y secciones, menú de la [seccion] con
 * [entrada] marcada, y la página. Todo lo de abajo del título se desplaza si no cabe.
 */
@Composable
fun MarcoConfiguracion(
    seccion: SeccionAjustes,
    entrada: Int,
    modifier: Modifier = Modifier,
    alElegirSeccion: (SeccionAjustes) -> Unit = {},
    alElegirEntrada: (Int) -> Unit = {},
    pagina: @Composable () -> Unit,
) {
    val acento = LocalAioTema.current.acento
    ColumnaCss(modifier.fillMaxSize().background(AioColores.Fondo)) {
        BarraSuperior(null, enConfiguracion = true)
        FilaCss(Modifier.padding(start = 32.dp, end = 32.dp, bottom = 14.dp), separacion = 8.dp, envolver = true) {
            Texto("Configuración", titulo(26.sp), Modifier.padding(end = 14.dp), sinCorte = true)
            for (s in SeccionAjustes.entries) {
                val activa = s == seccion
                Boton(
                    Modifier.accion("seccion:$s", 999.dp) { alElegirSeccion(s) },
                    fondo = if (activa) acento else AioColores.Boton,
                    forma = RoundedCornerShape(999.dp),
                    relleno = PaddingValues(vertical = 7.dp, horizontal = 13.dp),
                    separacion = 6.dp,
                    clase = "chip",
                ) {
                    val color = if (activa) Color.White else AioColores.TextoSecundario
                    AioIcono(s.icono(), color, 15.dp)
                    Texto(s.nombre, texto(13.sp, if (activa) FontWeight.Bold else FontWeight.Normal, color), sinCorte = true)
                }
            }
        }
        // flex:1; align-items:flex-start; gap 24; padding 0 32; el menú mide 250 y la página hasta 900
        BoxWithConstraints(Modifier.pesoCss().fillMaxWidth()) {
            val anchoMenu = if (seccion == SeccionAjustes.Cine) 330.dp else 250.dp
            val anchoPagina = minOf(900.dp, maxWidth - 64.dp - anchoMenu - 24.dp)
            FilaCss(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 32.dp),
                separacion = 24.dp,
                alinear = AlinearCss.Inicio,
            ) {
                if (seccion == SeccionAjustes.Cine) {
                    MenuCine(entrada, alElegirEntrada)
                } else ColumnaCss(Modifier.flexCss(encoger = 0f, base = 250.dp).width(250.dp), separacion = 2.dp) {
                    seccion.menu.forEachIndexed { i, e ->
                        val activa = i == entrada
                        FilaCss(
                            Modifier.fillMaxWidth().accion("menu:$i", 12.dp) { alElegirEntrada(i) }
                                .clip(RoundedCornerShape(12.dp)).background(if (activa) AioColores.Boton else Color.Transparent)
                                .padding(vertical = 11.dp, horizontal = 14.dp),
                            separacion = 12.dp,
                        ) {
                            val color = if (activa) Color.White else AioColores.TextoSecundario
                            AioIcono(e.icono(), color, 18.dp)
                            // si no cabe se parte en dos renglones (como «Sonidos, música y animaciones»)
                            Texto(e.nombre, texto(14.sp, if (activa) FontWeight.Bold else FontWeight.Medium, color))
                        }
                    }
                }
                ColumnaCss(Modifier.width(anchoPagina), separacion = 18.dp) { pagina() }
            }
        }
    }
}

/** El menú de Cine (330 px): bloques con título, subpáginas sangradas y lo que se quitó de Nuvio. */
@Composable
private fun MenuCine(entrada: Int, alElegirEntrada: (Int) -> Unit) {
    ColumnaCss(Modifier.flexCss(encoger = 0f, base = 330.dp).width(330.dp), separacion = 1.dp) {
        SeccionAjustes.Cine.menu.forEachIndexed { i, e ->
            val activa = i == entrada
            e.grupo?.let {
                Texto(it.uppercase(), texto(12.sp, FontWeight.Bold, AioColores.Apagado, espaciado = 0.6.sp), Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 4.dp), sinCorte = true)
            }
            FilaCss(
                Modifier.fillMaxWidth().accion("menu:$i", 12.dp) { alElegirEntrada(i) }
                    .clip(RoundedCornerShape(12.dp)).background(if (activa) AioColores.Boton else Color.Transparent)
                    .padding(start = if (e.sub) 44.dp else 14.dp, end = 14.dp, top = if (e.sub) 7.dp else 9.dp, bottom = if (e.sub) 7.dp else 9.dp),
                separacion = 12.dp,
            ) {
                val color = if (activa) Color.White else AioColores.TextoSecundario
                if (!e.sub) AioIcono(e.icono(), color, 18.dp)
                Texto(e.nombre, texto(if (e.sub) 13.sp else 14.sp, if (activa) FontWeight.Bold else FontWeight.Medium, color))
            }
        }
        ColumnaCss(
            Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(AioColores.Tarjeta)
                .padding(vertical = 12.dp, horizontal = 14.dp),
            separacion = 4.dp,
        ) {
            Texto("Quitado de Nuvio", texto(12.sp, FontWeight.Bold))
            Texto(
                "Cuenta, Watch Party y Simkl. Apariencia, idioma y temas los maneja AIO en General. Las claves (MDBList, TMDB, Debrid) están en General › Claves de servicios.",
                texto(12.sp, color = AioColores.Apagado),
            )
        }
    }
}

/** Título de grupo: 12 px, negritas, espaciado .6, #9AA3B5, en mayúsculas y con 4 px a la izquierda. */
@Composable
fun EtiquetaGrupo(t: String) {
    Texto(t.uppercase(), texto(12.sp, FontWeight.Bold, AioColores.Apagado, espaciado = 0.6.sp), Modifier.padding(start = 4.dp), sinCorte = true)
}

/** Interruptor de 44 × 26 (encendido: color principal con la bolita a la derecha). */
@Composable
fun Interruptor(encendido: Boolean, modifier: Modifier = Modifier) {
    val acento = LocalAioTema.current.acento
    CajaCss(modifier.flexCss(encoger = 0f).size(44.dp, 26.dp).clip(RoundedCornerShape(13.dp)).background(if (encendido) acento else AioColores.BordeTenue)) {
        Box(
            Modifier.absolutoCss(arriba = 3.dp, derecha = if (encendido) 3.dp else Dp.Unspecified, izquierda = if (encendido) Dp.Unspecified else 3.dp, ancho = 20.dp, alto = 20.dp)
                .clip(CircleShape).background(Color.White),
        )
    }
}

/** El cuadro de 36 × 36 (radio 10, #1C2130) con el ícono de 19 de una fila de ajustes. */
@Composable
fun IconoFila(icono: ImageVector) {
    CajaCss(Modifier.flexCss(encoger = 0f).size(36.dp).clip(RoundedCornerShape(10.dp)).background(AioColores.Boton), alineacion = androidx.compose.ui.Alignment.Center) {
        AioIcono(icono, AioColores.Texto, 19.dp)
    }
}

/** Línea de 1 px #1F2533 abajo (border-bottom de las filas de las tarjetas). */
fun Modifier.lineaAbajo(): Modifier = this.drawBehind {
    drawRect(AioColores.Separador, Offset(0f, size.height - 1f), Size(size.width, 1f))
}.padding(bottom = 1.dp)

/**
 * Fila de una tarjeta de ajustes: ícono, título (600) con su explicación (12 px, #9AA3B5) y lo que vaya a la
 * derecha. Relleno 13 × 16, separación 14; con [linea], borde de 1 px abajo.
 */
@Composable
fun FilaAjuste(
    icono: ImageVector,
    titulo: String,
    explicacion: String,
    linea: Boolean,
    modifier: Modifier = Modifier,
    extra: (@Composable () -> Unit)? = null,
    derecha: @Composable () -> Unit = {},
) {
    FilaCss(
        modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).let { if (linea) it.lineaAbajo() else it }.padding(vertical = 13.dp, horizontal = 16.dp),
        separacion = 14.dp,
    ) {
        IconoFila(icono)
        ColumnaCss(Modifier.pesoCss(), separacion = 2.dp) {
            Texto(titulo, texto(14.sp, FontWeight.SemiBold))
            // (sin explicación, la fila solo lleva el título, como «Descargas a la vez»)
            if (explicacion.isNotEmpty()) Texto(explicacion, texto(12.sp, color = AioColores.Apagado))
            extra?.invoke()
        }
        derecha()
    }
}
