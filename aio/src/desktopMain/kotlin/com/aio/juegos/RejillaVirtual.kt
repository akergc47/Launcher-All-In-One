package com.aio.juegos

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aio.ui.ColumnaCss
import com.aio.ui.RejillaCss
import kotlin.math.ceil
import kotlin.math.floor

/** Qué filas de una rejilla grande se ven, cuáles se componen y cuáles pueden bajar su imagen. */
data class VentanaFilas(val visibles: IntRange, val compuestas: IntRange, val imagenes: IntRange)

/**
 * La ventana de filas de una rejilla de [filas] filas de [altoFila] px (con su separación) que empieza [arriba] px
 * adentro de lo que se desplaza, cuando se han desplazado [desplazado] px y se ven [altoVista] px. Se componen
 * [margenComposicion] filas más allá de las visibles y se bajan imágenes de [margenImagenes] más. Sin medidas todavía
 * (altoFila 0), las primeras filas.
 */
fun calcularVentana(
    desplazado: Float, arriba: Float, altoVista: Float, altoFila: Float, filas: Int,
    margenComposicion: Int = 2, margenImagenes: Int = 1,
): VentanaFilas {
    if (filas <= 0) return VentanaFilas(IntRange.EMPTY, IntRange.EMPTY, IntRange.EMPTY)
    val ultima = filas - 1
    if (altoFila <= 0f || altoVista <= 0f) {
        return VentanaFilas(0..minOf(ultima, 3), 0..minOf(ultima, 2 + margenComposicion + 2), 0..minOf(ultima, 3 + margenImagenes))
    }
    val primeraV = floor((desplazado - arriba) / altoFila).toInt().coerceIn(0, ultima)
    val ultimaV = (ceil((desplazado + altoVista - arriba) / altoFila).toInt() - 1).coerceIn(primeraV, ultima)
    fun con(m: Int) = maxOf(0, primeraV - m)..minOf(ultima, ultimaV + m)
    return VentanaFilas(primeraV..ultimaV, con(margenComposicion), con(margenImagenes))
}

/** Lo que mide y dónde está una rejilla virtual (lo llena ella; lo lee quien la pone para llevar la vista a una fila). */
class EstadoRejilla(val columnas: Int) {
    /** Alto de una fila con su separación (0: aún no se mide). */
    var altoFila by mutableFloatStateOf(0f)
    /** Dónde empieza la rejilla adentro de lo que se desplaza. */
    var arriba by mutableFloatStateOf(0f)
    /** Dónde empieza (en la ventana) y cuánto mide lo que se ve de lo desplazable. */
    var arribaVista by mutableFloatStateOf(0f)
    var altoVista by mutableIntStateOf(0)
    var filas by mutableIntStateOf(0)
    /** Debajo de qué punto de la ventana se abre un menú anclado (el botón de orden). */
    var anclaMenu by mutableStateOf(Offset.Zero)

    /** Baja o sube hasta que la fila [fila] quede a la vista (centrada si se puede). */
    suspend fun llevarAFila(fila: Int, desplazamiento: ScrollState) {
        if (altoFila <= 0f) return
        val centro = arriba + fila * altoFila - (altoVista - altoFila) / 2f
        desplazamiento.animateScrollTo(centro.coerceAtLeast(0f).toInt())
    }
}

/**
 * Una rejilla de muchas portadas dentro de algo que se desplaza: solo compone las filas que se ven (más 2 de margen); lo
 * demás son huecos del alto exacto de las filas que faltan, así la barra y la posición se comportan como con todas.
 * [contenido] recibe el índice y si ya puede bajar su imagen (la fila está en pantalla o a una fila de estarlo).
 * [alVentana] avisa cada vez que cambian las filas que se ven (o el total).
 */
@Composable
fun RejillaVirtual(
    total: Int,
    estado: EstadoRejilla,
    desplazamiento: ScrollState,
    modifier: Modifier = Modifier,
    separacion: Dp = 0.dp,
    separacionFilas: Dp = separacion,
    /** Lo que, al cambiar, vuelve a avisar la ventana aunque las filas sean las mismas (otro orden, otros filtros). */
    clave: Any? = null,
    alVentana: (VentanaFilas) -> Unit = {},
    contenido: @Composable (indice: Int, cargarImagen: Boolean) -> Unit,
) {
    val columnas = estado.columnas
    val filas = (total + columnas - 1) / columnas
    SideEffect { estado.filas = filas }
    val densidad = LocalDensity.current
    val ventana by remember(estado, desplazamiento, filas) {
        derivedStateOf { calcularVentana(desplazamiento.value.toFloat(), estado.arriba, estado.altoVista.toFloat(), estado.altoFila, filas) }
    }
    val avisar by rememberUpdatedState(alVentana)
    LaunchedEffect(ventana, total, clave) { avisar(ventana) }
    val gap = with(densidad) { separacionFilas.toPx() }
    val primera = ventana.compuestas.first
    val ultima = ventana.compuestas.last
    val filasCompuestas = if (filas == 0) 0 else ultima - primera + 1
    ColumnaCss(
        modifier.onGloballyPositioned { estado.arriba = it.positionInRoot().y - estado.arribaVista + desplazamiento.value },
    ) {
        Spacer(Modifier.height(with(densidad) { (primera * estado.altoFila).toDp() }))
        RejillaCss(
            columnas,
            Modifier.onSizeChanged { if (filasCompuestas > 0) estado.altoFila = (it.height + gap) / filasCompuestas },
            separacion = separacion, separacionFilas = separacionFilas,
        ) {
            if (filas > 0) for (i in primera * columnas until minOf(total, (ultima + 1) * columnas)) {
                key(i) { contenido(i, i / columnas in ventana.imagenes) }
            }
        }
        Spacer(Modifier.height(with(densidad) { (maxOf(0, filas - 1 - ultima) * estado.altoFila).toDp() }))
    }
}
