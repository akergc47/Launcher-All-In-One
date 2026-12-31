package com.aio.shell

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.FamiliaControl
import com.aio.ui.AioColores
import com.aio.ui.CajaCss
import com.aio.ui.FilaCss
import com.aio.ui.GlifosBotones
import com.aio.ui.Kbd
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.medida
import com.aio.ui.texto
import kotlin.math.roundToInt

/**
 * Una indicación de abajo: el botón (con el nombre de Xbox: «A», «LB · RB», «↑ ↓», «Mantener L3») y lo que hace.
 * [destacada]: en negritas, lo propio de lo que está enfocado.
 */
data class Pista(val boton: String, val accion: String, val destacada: Boolean = false)

/**
 * Lo que las indicaciones de abajo comparten con la notificación de descarga: el lugar que ocupa a la izquierda ([reserva]) y su atajo, que
 * solo sale donde sobra espacio (nunca encoge las de la pantalla).
 */
data class ExtraLeyendas(val reserva: androidx.compose.ui.unit.Dp = 0.dp, val pista: Pista? = null)

val LocalExtraLeyendas = androidx.compose.runtime.compositionLocalOf { ExtraLeyendas() }

/** Es la del menú de inicio. */
internal val Pista.esMenu: Boolean get() = boton.startsWith("≡")

private const val TextoMenuInicio = "Menú inicio"

/** Lo que dice B donde solo regresa o cierra: en toda AIO, lo mismo. */
private val Regresos = listOf("Regresar", "Volver", "Salir", "Cerrar", "Atrás", "Inicio", "Juegos", "Menú")

/** «B Regresar», «B Cerrar (sube)»… → «B Atrás». Lo que hace otra cosa («Cancelar», «Subir», «Omitir guía») sigue diciéndolo. */
internal fun conAtras(p: Pista): Pista = if (p.boton == "B" && Regresos.any { p.accion == it || p.accion.startsWith("$it ") } && !p.accion.startsWith("Regresarlo")) p.copy(accion = "Atrás") else p

/** Las de toda AIO menos Cine: lo propio de la pantalla y, siempre al final, «Menú» y «Atrás». */
internal fun conMenuYAtras(pistas: List<Pista>): List<Pista> {
    val menu = pistas.firstOrNull { it.esMenu && it.accion == "Cerrar menú" } ?: Pista("≡", "Menú")
    return pistas.filter { it.boton != "B" && !it.esMenu } + menu + conAtras(pistas.lastOrNull { it.boton == "B" } ?: Pista("B", "Atrás"))
}

/**
 * Las de Cine: [pistas] con el menú de inicio, siempre en el mismo orden: lo propio de la pantalla, el menú y, al final, B. Donde B
 * también abre el menú (la raíz de una sección: sin pista de B, o «B Menú»), los dos botones van juntos.
 */
internal fun conMenuInicio(pistas: List<Pista>): List<Pista> {
    val propias = pistas.filter { it.boton != "B" && !it.esMenu }
    val b = pistas.lastOrNull { it.boton == "B" }?.takeIf { it.accion != "Menú" }
    return if (b == null) propias + Pista("≡ · B", TextoMenuInicio) else propias + Pista("≡", TextoMenuInicio) + b
}

/** LB y RB recorren las pestañas de Juegos (Inicio, Biblioteca, Descubrir, Descargas y Estadísticas). */
val PistaPestanas = Pista("LB · RB", "Pestañas")

/**
 * Pistas del Inicio con el enfoque en los juegos, en la fila de botones y en la serie por estrenarse. [arriba]: los botones están
 * encima de los juegos (el tema Brasa), no debajo (Órbita). [conAviso]: hay series por estrenarse al lado de los botones.
 */
fun pistasInicio(arriba: Boolean) = listOf(Pista("A", "Ver juego"), Pista("X", "Más acciones"), Pista(if (arriba) "↑" else "↓", "Jugar y más"), Pista("Y", "Filtros"), PistaPestanas)
fun pistasInicioAcciones(arriba: Boolean, conAviso: Boolean, seriesDerecha: Boolean = arriba) = listOfNotNull(
    Pista("A", "Elegir"), Pista(if (seriesDerecha) "→" else "←", "Próximos estrenos").takeIf { conAviso }, Pista(if (arriba) "↓" else "↑", "Volver a los juegos"), Pista("Y", "Filtros"), PistaPestanas,
)
fun pistasInicioAviso(arriba: Boolean) = listOf(Pista("A", "Ver la serie en Cine"), Pista("↑ ↓", "Próximos estrenos"), Pista(if (arriba) "←" else "→", "Jugar y más"), Pista("Y", "Filtros"), PistaPestanas)
fun pistasInicioVerMas(arriba: Boolean) = listOf(Pista("A", "Abrir el calendario"), Pista("↑", "Las series"), Pista(if (arriba) "←" else "→", "Jugar y más"), Pista("Y", "Filtros"), PistaPestanas)
/** Con el panel de filtros abierto. */
val PistasFiltros = listOf(Pista("↑ ↓ ← →", "Moverse"), Pista("A", "Elegir"), Pista("B", "Cerrar"))

val PistasBiblioteca = listOf(Pista("A", "Abrir"), Pista("X", "Jugar"), Pista("Y", "Buscar"), PistaPestanas)
val PistasDescubrir = listOf(Pista("A", "Abrir juego"), Pista("X", "Categorías"), Pista("Y", "Buscar"), PistaPestanas)
val PistasDescargas = listOf(Pista("A", "Abrir carpeta"), Pista("X", "Eliminar archivo"), Pista("Y", "Buscar"), PistaPestanas)
val PistasEstadisticas = listOf(Pista("A", "Elegir"), PistaPestanas)

/**
 * Las pistas de Cine (su diseño no cambia); lo demás usa [BarraBotones]. 12 px, #C9D0DD, 18 entre pistas y 6 entre botón y texto, en
 * el mismo lugar que las de toda AIO: abajo a la derecha. Si no caben se encogen, nunca pasan a otra línea.
 */
@Composable
fun FilaPistas(pistas: List<Pista>, modifier: Modifier = Modifier, color: Color = AioColores.TextoSecundario, /** false: aquí el menú de inicio no abre. */ conMenu: Boolean = true) {
    val menu = LocalMenuInicio.current.takeIf { conMenu }
    val todas = remember(pistas, menu != null) { if (menu != null) conMenuInicio(pistas) else pistas.sortedBy { it.boton == "B" } }
    val familia = GlifosBotones.Local.current
    val teclado = conTeclas()
    val extra = LocalExtraLeyendas.current.takeIf { conMenu } ?: ExtraLeyendas()
    Box(modifier.fillMaxWidth().height(AltoBarraBotones).padding(start = maxOf(MargenLeyendas, extra.reserva), end = MargenLeyendas), contentAlignment = Alignment.CenterEnd) {
        Layout(
            content = {
                FilaCss(separacion = 18.dp) {
                    todas.forEach { p ->
                        FilaCss(if (p.esMenu && menu != null) Modifier.clickable(remember { MutableInteractionSource() }, null, onClick = menu.alAbrir) else Modifier, separacion = 6.dp) {
                            p.boton.split(" · ").forEach { b ->
                                CajaCss {
                                    Kbd(if (b != "≡") b else if (teclado) "Inicio" else if (familia == FamiliaControl.Xbox) "≡" else "Menú")
                                    if (b == "≡" && menu?.sinLeer == true) com.aio.avisos.PuntoSinLeer(Modifier.absolutoCss(arriba = (-3).dp, derecha = (-3).dp))
                                }
                            }
                            Texto(GlifosBotones.texto(p.accion, familia), texto(12.sp, color = color), sinCorte = true)
                        }
                    }
                }
                extra.pista?.let { p ->
                    FilaCss(Modifier.padding(end = 18.dp), separacion = 6.dp) {
                        val b = p.boton.removePrefix("Mantener ")
                        Texto("Mantener", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
                        Kbd(if (b != "≡") b else if (teclado) "Inicio" else if (familia == FamiliaControl.Xbox) "≡" else "Menú")
                        Texto(p.accion, texto(12.sp, color = color), sinCorte = true)
                    }
                }
            },
            modifier = Modifier.medida("caja", MarcaLeyendas),
        ) { medibles, limites ->
            val f = medibles.first().measure(Constraints())
            val e = if (limites.hasBoundedWidth && f.width > limites.maxWidth) limites.maxWidth.toFloat() / f.width else 1f
            // el atajo de la descarga, delante de todas y solo si sobra lugar
            val x = medibles.getOrNull(1)?.measure(Constraints())?.takeIf { e == 1f && it.width + f.width <= limites.maxWidth }
            val antes = x?.width ?: 0
            layout(antes + (f.width * e).roundToInt(), f.height) {
                x?.place(0, (f.height - x.height) / 2)
                f.placeWithLayer(antes, 0) { scaleX = e; scaleY = e; transformOrigin = TransformOrigin(0f, 0.5f) }
            }
        }
    }
}
