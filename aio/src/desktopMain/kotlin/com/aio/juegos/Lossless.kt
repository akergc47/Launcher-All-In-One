package com.aio.juegos

import com.aio.shell.BarraBotones
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.configuracion.lineaAbajo
import com.aio.entrada.accion
import com.aio.shell.Pista
import com.aio.ui.AioColores
import com.aio.ui.AlinearCss
import com.aio.ui.Boton
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.cajaCss
import com.aio.ui.flexCss
import com.aio.ui.medida
import com.aio.ui.pesoCss
import com.aio.ui.tarjeta
import com.aio.ui.texto
import com.aio.ui.titulo
import androidx.compose.foundation.layout.PaddingValues
import kotlin.math.max

/** Un perfil recomendado de Lossless Scaling: su tabla de ajustes y los pasos para crearlo. */
private class PerfilLossless(val titulo: String, val etiqueta: String, val descripcion: String, val tabla: List<Pair<String, String>>, val pasos: List<String>)

private val Perfiles = listOf(
    PerfilLossless(
        "Perfil 1 · Más suavidad con generación de fotogramas", "Recomendado",
        "Para juegos que ya corren estables y quieres ver más fotogramas por segundo. La resolución del juego se queda en la nativa de tu monitor.",
        listOf(
            "Generación de fotogramas" to "LSFG 3.1 (la versión más reciente), modo Fixed, X2",
            "Escalado" to "Off (solo generación de fotogramas)",
            "Límite de FPS del juego" to "La mitad de tu refresco. Ej.: 72 FPS en 144 Hz, 60 FPS en 120 Hz.",
            "Sync Mode" to "Off (permite tearing; reduce latencia)",
            "Queue Target" to "0 o 1. Empieza en 1; prueba 0 si quieres menos latencia y no aparecen tirones.",
            "Captura" to "WGC en Windows 11 24H2 o superior. En versiones anteriores, DXGI.",
        ),
        listOf(
            "Pon el juego en ventana o sin bordes y limita sus FPS a la mitad del refresco.",
            "En Lossless Scaling elige LSFG 3.1 y X2, ajusta lo de la tabla y guarda el perfil con el nombre exacto del juego.",
            "Vuelve al juego y pulsa Ctrl+Alt+S. Revisa que el contador o el indicador aparezca antes de jugar.",
        ),
    ),
    PerfilLossless(
        "Perfil 2 · Escalado para GPU limitada", "Para equipos justos",
        "El juego se renderiza a menor resolución y Lossless Scaling lo amplía. Sube FPS sin cambiar la resolución de tu monitor.",
        listOf(
            "Escalado" to "LS1 o AMD FSR. LS1 suele verse más nítido; FSR puede rendir mejor en GPU modestas.",
            "Modo de escalado" to "Auto",
            "Generación de fotogramas" to "Off. Opcional: LSFG 3.1 Fixed X2 si aún faltan FPS.",
            "Resolución del juego" to "Menor que la de tu monitor. Ej.: 1080p en un monitor 1440p. Usa ventana.",
            "Captura" to "WGC en Windows 11 24H2 o superior. En versiones anteriores, DXGI.",
        ),
        listOf(
            "Pon el juego en ventana y baja su resolución a la de la tabla.",
            "En Lossless Scaling elige LS1 (o FSR), modo Auto, y guarda el perfil con el nombre exacto del juego.",
            "Pulsa Ctrl+Alt+S y revisa que el escalado esté activo antes de jugar.",
        ),
    ),
)

private val AvisoFondo = Color(0xFFF5A524).copy(alpha = 0.10f)
private val AvisoBorde = Color(0xFF5A4420)
private val AvisoTexto = Color(0xFFF5E3C2)

/**
 * Lossless Scaling para este juego (ilustración JuegosLossless): activarlo al abrir el juego, los requisitos y dos
 * perfiles recomendados con sus pasos. La página mide al menos lo que la pantalla; si no cabe, se desplaza.
 * [atajo]: el atajo que AIO envía («Ctrl+Alt+S»), el mismo que dicen los pasos.
 */
@Composable
fun LosslessJuego(
    activo: Boolean,
    modifier: Modifier = Modifier,
    atajo: String = "Ctrl+Alt+S",
    alCambiar: (Boolean) -> Unit = {},
    alVolver: () -> Unit = {},
    alListo: () -> Unit = {},
) {
    val acento = LocalAioTema.current.acento
    androidx.compose.foundation.layout.Column(modifier.fillMaxSize().background(AioColores.Fondo)) { BoxWithConstraints(Modifier.weight(1f)) {
        val alto = maxHeight
        ColumnaCss(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).altoAlMenos(alto).padding(vertical = 24.dp, horizontal = 32.dp),
            separacion = 16.dp,
        ) {
            FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
                ColumnaCss(separacion = 4.dp) {
                    Texto("Lossless Scaling para este juego", titulo(24.sp, FontWeight.Normal), sinCorte = true)
                    Texto(
                        "Crea el perfil una vez dentro de Lossless Scaling con el nombre del juego. AIO solo lo activa al abrir el juego.",
                        texto(12.sp, color = AioColores.Apagado),
                    )
                }
                FilaCss(Modifier.accion("activarLossless", 12.dp) { alCambiar(!activo) }, separacion = 8.dp) {
                    Texto("Activar al abrir el juego", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
                    Tog(activo, acento)
                }
            }
            FilaCss(
                Modifier.fillMaxWidth().medida("caja", "card").cajaCss(fondo = AvisoFondo, radio = 16.dp, borde = 1.dp, colorBorde = AvisoBorde)
                    .padding(vertical = 12.dp, horizontal = 16.dp),
                separacion = 12.dp,
            ) {
                Texto(
                    "Lossless Scaling es de pago en Steam. AIO solo lo usa si ya está instalado. Los ajustes de abajo son recomendaciones de guías y " +
                        "foros de usuarios; pueden variar según tu versión y tu GPU.",
                    texto(12.sp, color = AvisoTexto), Modifier.flexCss(encoger = 1f, minimo = 0.dp),
                )
            }
            ColumnaCss(Modifier.fillMaxWidth().tarjeta().padding(vertical = 14.dp, horizontal = 16.dp), separacion = 8.dp) {
                Texto("Requisitos antes de activar", texto(14.sp, FontWeight.Bold), sinCorte = true)
                Paso(1, "El juego debe estar en modo ventana o sin bordes. No funciona con pantalla completa exclusiva.")
                Paso(2, "Cierra overlays como Steam, Discord, grabación de pantalla, GPU o RTSS. Pueden causar parpadeos o pantalla negra.")
                Paso(3, "El atajo predeterminado de Lossless Scaling es Ctrl+Alt+S. Si lo cambiaste, AIO debe usar el mismo.")
            }
            FilaCss(Modifier.pesoCss(1f).fillMaxWidth(), separacion = 16.dp, alinear = AlinearCss.Estirar) {
                Perfiles.forEach { p -> TarjetaPerfil(p, atajo) }
            }
            FilaCss(Modifier.fillMaxWidth().padding(top = 4.dp), separacion = 12.dp, justificar = Justificar.Entre) {
                Texto(
                    "Si el atajo no responde, revisa en Lossless Scaling que el perfil tenga el mismo nombre que el juego.",
                    texto(12.sp, color = AioColores.Apagado), Modifier.flexCss(encoger = 1f, minimo = 0.dp),
                )
                FilaCss(separacion = 10.dp) {
                    Boton(Modifier.accion("volverLossless", 12.dp, alElegir = alVolver)) { Texto("Volver", texto(14.sp), sinCorte = true) }
                    Boton(Modifier.accion("listoLossless", 12.dp, alElegir = alListo), fondo = acento) { Texto("Listo", texto(14.sp, FontWeight.Bold), sinCorte = true) }
                }
            }
        }
    }
        BarraBotones(listOf(Pista("A", "Elegir"), Pista("B", "Atrás")))
    }
}

/** Mide al menos [alto] (min-height): si su contenido pide más, lo que pida. */
private fun Modifier.altoAlMenos(alto: Dp): Modifier = this.layout { m, c ->
    val natural = m.maxIntrinsicHeight(c.maxWidth)
    val h = max(natural, alto.roundToPx())
    val p = m.measure(Constraints.fixed(c.maxWidth, h))
    layout(p.width, p.height) { p.place(0, 0) }
}

/** «.step»: el número en un círculo de 22 (#1C2130, 12 px ExtraBold) y el texto a 8. */
@Composable
private fun Paso(n: Int, t: String) {
    FilaCss(Modifier.fillMaxWidth(), separacion = 8.dp) {
        CajaCss(Modifier.flexCss(encoger = 0f).size(22.dp).clip(CircleShape).background(AioColores.Boton), alineacion = Alignment.Center) {
            Texto("$n", texto(12.sp, FontWeight.ExtraBold), sinCorte = true)
        }
        Texto(t, texto(12.sp), Modifier.flexCss(encoger = 1f, minimo = 0.dp))
    }
}

/** Una tarjeta de perfil: título (20), para quién es, descripción, la tabla de ajustes y los tres pasos. */
@Composable
private fun TarjetaPerfil(p: PerfilLossless, atajo: String) {
    ColumnaCss(Modifier.pesoCss(1f).tarjeta().padding(16.dp), separacion = 10.dp) {
        FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
            Texto(p.titulo, titulo(20.sp, FontWeight.Normal), sinCorte = true)
            Texto(p.etiqueta, texto(12.sp, color = AioColores.Apagado), sinCorte = true)
        }
        Texto(p.descripcion, texto(12.sp, color = AioColores.Apagado), Modifier)
        ColumnaCss(Modifier.fillMaxWidth()) {
            p.tabla.forEach { (k, v) ->
                // «.tbl td»: 7 arriba y abajo, línea de 1 #1F2533; la primera columna (38 %, con 10 a la derecha) en gris
                FilaCss(Modifier.fillMaxWidth().lineaAbajo().padding(vertical = 7.dp), alinear = AlinearCss.Inicio) {
                    // (38 y 62 de lo que hay, desde 0: lo mismo que width:38% sin depender del ancho al pedir los intrínsecos)
                    Texto(k, texto(13.sp, color = AioColores.Apagado), Modifier.flexCss(crecer = 38f, encoger = 0f, base = 0.dp).padding(end = 10.dp))
                    Texto(v, texto(13.sp), Modifier.flexCss(crecer = 62f, encoger = 0f, base = 0.dp))
                }
            }
        }
        p.pasos.forEachIndexed { i, t -> Paso(i + 1, t.replace("Ctrl+Alt+S", atajo)) }
    }
}
