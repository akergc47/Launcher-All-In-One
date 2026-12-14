package com.aio.inicio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.datos.DatosPanel
import com.aio.datos.LocalAbrirJuego
import com.aio.shell.BarraSuperior
import com.aio.shell.FilaPistas
import com.aio.shell.Pista
import com.aio.shell.Seccion
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.Avatar
import com.aio.ui.BarraProgreso
import com.aio.ui.Boton
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.DibujoControl
import com.aio.ui.FilaCss
import com.aio.ui.FondoCompartido
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.LocalFondoCompartido
import com.aio.ui.MiniaturaVideo
import com.aio.ui.Portada
import com.aio.ui.PortadaBase
import com.aio.ui.RejillaCss
import com.aio.ui.Texto
import com.aio.ui.Vidrio
import com.aio.ui.absolutoCss
import com.aio.ui.alinearCss
import com.aio.ui.columnasCss
import com.aio.ui.degradadoLinealCss
import com.aio.ui.fondoMovilCss
import com.aio.ui.pesoCss
import com.aio.ui.texto
import com.aio.ui.titulo

/** Pistas del Inicio Panel. */
val PistasPanel = listOf(
    Pista("A", "Abrir"), Pista("Mantener A", "Mover o quitar widgets"), Pista("Y", "Buscar"), Pista("Vista + Menú", "Menú rápido"),
)

/** Fondo del Panel: degradado de 125° que se mueve despacio y un velo oscuro de arriba (20 %) a abajo (70 %). */
@Composable
fun FondoPanel() {
    Box(
        Modifier.fillMaxSize().background(AioColores.Fondo).fondoMovilCss(
            125f,
            0f to Color(0xFF2E4A7A),
            0.45f to Color(0xFF3D2E7A),
            0.8f to Color(0xFF7A2E5A),
            1f to Color(0xFF2E4A7A),
        ).background(degradadoLinealCss(180f, 0f to AioColores.Fondo.copy(alpha = 0.2f), 1f to AioColores.Fondo.copy(alpha = 0.7f))),
    )
}

private val TextoClaro = AioColores.TextoVidrio

/**
 * Inicio · Panel. Ilustración: diseno/ilustraciones/InicioPanel.dc.html.
 * Widgets de vidrio en una rejilla de 4 columnas (Seguir jugando y Fijados ocupan 2). Mantener A mueve o quita
 * widgets; «Editar panel» abajo a la derecha.
 */
@Composable
fun InicioPanel(p: DatosPanel, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val fondo = FondoCompartido(DpSize(maxWidth, maxHeight)) { FondoPanel() }
        CompositionLocalProvider(LocalFondoCompartido provides fondo) {
            fondo.dibujar()
            ColumnaCss(Modifier.fillMaxSize()) {
                BarraSuperior(activa = Seccion.Inicio)
                RejillaCss(
                    4,
                    Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 4.dp, bottom = 10.dp),
                    separacion = 14.dp,
                    estirar = true,
                ) {
                    Widget("SEGUIR JUGANDO", Modifier.columnasCss(2)) { SeguirJugando(p) }
                    Widget("SONANDO AHORA") { SonandoAhora(p) }
                    Widget("DESCARGAS") { Descargas(p) }
                    Widget("AMIGOS EN LÍNEA") { Amigos(p) }
                    Widget("TU SEMANA") { TuSemana(p) }
                    Widget("TV AHORA") { TvAhora(p) }
                    Widget("NUEVO EN TUS FUENTES") {
                        FilaCss(separacion = 8.dp) {
                            val abrir = com.aio.datos.LocalAbrirSugerencia.current
                            p.nuevoEnFuentes.forEachIndexed { i, c ->
                                PortadaBase(
                                    c, false, ancho = 62.dp, alto = 88.dp, radio = 8.dp, imagen = p.portadasNuevas.getOrNull(i),
                                    alTocar = p.idsNuevos.getOrNull(i)?.let { id -> abrir?.let { a -> { a(id) } } },
                                ) {}
                            }
                            if (p.nuevoEnFuentes.isEmpty()) Texto("Agrega tus fuentes para ver lo nuevo", texto(12.sp, color = TextoClaro))
                        }
                    }
                    Widget("FIJADOS", Modifier.columnasCss(2)) {
                        // overflow:hidden: lo que no cabe se corta
                        FilaCss(Modifier.clipToBounds(), separacion = 10.dp) {
                            p.fijados.forEach { j ->
                                Portada(
                                    j.nombre, null, j.color, j.tienda.insignia, j.tienda.color, false, ancho = 150.dp, alto = 84.dp,
                                    imagen = j.portada, alTocar = LocalAbrirJuego.current?.let { abrir -> { abrir(j) } },
                                )
                            }
                        }
                    }
                    Widget("SEGUIR VIENDO") {
                        FilaCss(separacion = 12.dp) {
                            MiniaturaVideo(p.seguirViendo.color, p.seguirViendo.progreso, ancho = 112.dp, alto = 63.dp)
                            ColumnaCss(separacion = 2.dp) {
                                Texto(p.seguirViendo.titulo, texto(14.sp, FontWeight.ExtraBold), sinCorte = true)
                                Texto("${p.seguirViendo.episodio} · ${p.seguirViendo.falta}", texto(12.sp, color = TextoClaro), sinCorte = true)
                            }
                        }
                    }
                    Widget("CONTROL") {
                        FilaCss(separacion = 12.dp) {
                            DibujoControl()
                            ColumnaCss {
                                Texto(p.control, texto(14.sp, FontWeight.ExtraBold), sinCorte = true)
                                Texto(p.estadoControl, texto(12.sp, color = TextoClaro), sinCorte = true)
                            }
                        }
                    }
                }
                Spacer(Modifier.pesoCss())
                FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
                    FilaPistas(PistasPanel, Modifier.alinearCss(AlinearCss.Centro), llenar = false)
                    Boton(Modifier.padding(end = 32.dp), fondo = Color.White.copy(alpha = 0.12f)) {
                        AioIcono(AioIconos.Editar, AioColores.Texto, 16.dp)
                        Texto("Editar panel", texto(14.sp), sinCorte = true)
                    }
                }
            }
        }
    }
}

/** Widget de vidrio: relleno 16, separación 10, radio 22 y su título (12, ExtraBold, #E6E9F0, espaciado .4). */
@Composable
private fun Widget(titulo: String, modifier: Modifier = Modifier, contenido: @Composable () -> Unit) {
    Vidrio(modifier, radio = 22.dp) {
        ColumnaCss(Modifier.fillMaxSize().padding(16.dp), separacion = 10.dp) {
            Texto(titulo, texto(12.sp, FontWeight.ExtraBold, TextoClaro, espaciado = 0.4.sp), sinCorte = true)
            contenido()
        }
    }
}

@Composable
private fun SeguirJugando(p: DatosPanel) {
    val j = p.continuar.juego
    val acento = LocalAioTema.current.acento
    FilaCss(Modifier.pesoCss(), separacion = 16.dp, alinear = AlinearCss.Fin) {
        PortadaBase(
            j.color, false, ancho = 124.dp, alto = 174.dp,
            insignia = j.tienda.insignia, colorInsignia = j.tienda.color,
            fondoMovil = listOf(0f to Color(0xFF2E4A7A), 0.55f to Color(0xFF7A5A2E), 1f to Color(0xFF2E4A7A)),
            imagen = j.portada,
            alTocar = LocalAbrirJuego.current?.let { abrir -> { abrir(j) } },
        ) {
            CajaCss(Modifier.fillMaxSize().padding(10.dp), alineacion = Alignment.BottomStart) {
                Texto(j.nombre, texto(13.sp, FontWeight.Bold, Color.White, interlineado = 15.6.sp))
            }
        }
        ColumnaCss(separacion = 8.dp) {
            Texto(j.nombre, titulo(28.sp, FontWeight.Normal), sinCorte = true)
            Texto(
                listOfNotNull(
                    j.horas, "última vez ${p.continuar.ultimaVez}",
                    p.continuar.amigosJugando.takeIf { it > 0 }?.let { n -> "$n ${if (n == 1) "amigo" else "amigos"} jugando" },
                ).joinToString(" · "),
                texto(12.sp, color = TextoClaro), sinCorte = true,
            )
            FilaCss {
                p.avataresJugando.forEach { (letra, color) -> Avatar(letra, color, tamano = 24.dp, borde = AioColores.Circulo) }
            }
            FilaCss(separacion = 8.dp) {
                Boton(fondo = acento) {
                    AioIcono(AioIconos.Jugar, AioColores.Texto, 16.dp)
                    Texto("Jugar", texto(14.sp, FontWeight.ExtraBold), sinCorte = true)
                }
                Boton(fondo = Color.Black.copy(alpha = 0.3f)) { Texto("Detalles", texto(14.sp), sinCorte = true) }
            }
        }
    }
}

@Composable
private fun SonandoAhora(p: DatosPanel) {
    FilaCss(separacion = 12.dp) {
        Box(Modifier.size(58.dp).clip(RoundedCornerShape(10.dp)).background(p.sonando.color))
        ColumnaCss {
            Texto(p.sonando.titulo, texto(14.sp, FontWeight.ExtraBold), sinCorte = true)
            Texto(p.sonando.artista, texto(12.sp, color = TextoClaro), sinCorte = true)
        }
    }
    BarraProgreso(p.sonando.progreso, riel = Color.White.copy(alpha = 0.2f), color = Color.White)
    FilaCss(separacion = 16.dp, justificar = Justificar.Centro) {
        AioIcono(AioIconos.Anterior, AioColores.Texto, 18.dp)
        AioIcono(AioIconos.Pausa, AioColores.Texto, 20.dp)
        AioIcono(AioIconos.Siguiente, AioColores.Texto, 18.dp)
    }
}

@Composable
private fun Descargas(p: DatosPanel) {
    val d = p.descarga ?: run {
        Texto("Nada descargando", texto(12.sp, color = TextoClaro), sinCorte = true)
        return
    }
    ColumnaCss(separacion = 6.dp) {
        FilaCss(justificar = Justificar.Entre) {
            Texto(d.nombre, texto(12.sp, FontWeight.Bold), sinCorte = true)
            Texto("${d.porcentaje} %", texto(12.sp), sinCorte = true)
        }
        BarraProgreso(d.porcentaje / 100f, alto = 6.dp, riel = Color.White.copy(alpha = 0.18f))
        Texto(listOfNotNull(d.velocidad, d.falta).joinToString(" · "), texto(12.sp, color = TextoClaro), sinCorte = true)
    }
    d.siguiente?.let { Texto("Siguiente: $it", texto(12.sp, color = TextoClaro), sinCorte = true) }
}

@Composable
private fun Amigos(p: DatosPanel) {
    if (p.amigos.isEmpty()) Texto(p.sinAmigos, texto(12.sp, color = TextoClaro))
    p.amigos.forEach { a ->
        FilaCss(separacion = 10.dp) {
            Avatar(a.nombre.take(1), a.color, tamano = 30.dp, borde = null, encimar = false)
            ColumnaCss {
                Texto(a.nombre, texto(12.sp, FontWeight.Bold), sinCorte = true)
                Texto(a.estado, texto(12.sp, color = if (a.jugando) AioColores.Verde else TextoClaro), sinCorte = true)
            }
        }
    }
}

@Composable
private fun TuSemana(p: DatosPanel) {
    val acento = LocalAioTema.current.acento
    val dias = listOf("L", "M", "M", "J", "V", "S", "D")
    FilaCss(Modifier.height(92.dp), separacion = 6.dp, alinear = AlinearCss.Fin) {
        p.semana.forEachIndexed { i, alto ->
            ColumnaCss(Modifier.pesoCss(), separacion = 4.dp, alinear = AlinearCss.Centro) {
                Box(
                    Modifier.fillMaxWidth().height(alto.dp).clip(RoundedCornerShape(5.dp))
                        .background(if (i == p.diaResaltado) acento else Color.White.copy(alpha = 0.3f)),
                )
                Texto(dias[i], texto(10.sp, color = TextoClaro), sinCorte = true)
            }
        }
    }
    Texto(p.resumenSemana, texto(12.sp, color = TextoClaro), sinCorte = true)
}

@Composable
private fun TvAhora(p: DatosPanel) {
    CajaCss(
        Modifier.fillMaxWidth().height(92.dp).clip(RoundedCornerShape(12.dp))
            .background(degradadoLinealCss(135f, 0f to Color(0xFF1E3A2A), 1f to Color(0xFF2A3D1E))),
    ) {
        CajaCss(
            Modifier.absolutoCss(izquierda = 8.dp, arriba = 8.dp).clip(RoundedCornerShape(6.dp)).background(AioColores.Rojo)
                .padding(PaddingValues(horizontal = 7.dp, vertical = 2.dp)),
        ) { Texto("EN VIVO", texto(10.sp, FontWeight.ExtraBold), sinCorte = true) }
    }
    Texto(
        buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(p.tvPartido) }
            append(" · ${p.tvCanal}")
        },
        texto(12.sp),
        sinCorte = true,
    )
}
