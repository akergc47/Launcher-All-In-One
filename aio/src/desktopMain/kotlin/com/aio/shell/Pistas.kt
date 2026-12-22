package com.aio.shell

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.ui.AioColores
import com.aio.ui.FilaCss
import com.aio.ui.GlifosBotones
import com.aio.ui.pesoCss
import com.aio.ui.Justificar
import com.aio.ui.Kbd
import com.aio.ui.Texto
import com.aio.ui.texto

/**
 * Una indicación de abajo: el botón (con el nombre de Xbox: «A», «LB · RB», «↑ ↓», «Mantener L3») y lo que hace.
 * [destacada]: en negritas, lo propio de lo que está enfocado.
 */
data class Pista(val boton: String, val accion: String, val destacada: Boolean = false)

/** Pistas del Inicio con el enfoque en el carrusel, en la fila de botones del juego y en la serie por estrenarse. */
val PistasInicio = listOf(
    Pista("A", "Ver juego"), Pista("↓", "Jugar y más"), Pista("Y", "Filtros"),
)
/** Con una serie por estrenarse arriba a la derecha. */
val PistasInicioConAviso = listOf(
    Pista("A", "Ver juego"), Pista("↓", "Jugar y más"), Pista("↑", "Próximo estreno"), Pista("Y", "Filtros"),
)
val PistasInicioAviso = listOf(
    Pista("A", "Ver la serie en Cine"), Pista("↓", "Volver a los juegos"), Pista("Y", "Filtros"),
)
val PistasInicioAcciones = listOf(
    Pista("A", "Elegir"), Pista("↑", "Volver a los juegos"), Pista("↓", "Biblioteca"), Pista("Y", "Filtros"),
)
val PistasBiblioteca = listOf(
    Pista("A", "Ver juego"), Pista("X", "Jugar"), Pista("Y", "Filtros"), Pista("LB · RB", "Orden"), Pista("LT · RT", "Pestañas"),
)
val PistasEstadisticas = listOf(Pista("A", "Elegir"), Pista("LT · RT", "Pestañas"))

/**
 * Las pistas de siempre, solo para las pantallas de Cine (su diseño no cambia); lo demás usa [BarraBotones].
 * Fila de pistas: 12 px, #C9D0DD, 18 entre pistas, 6 entre botón y texto, relleno 10×32, pasa a otra línea si no cabe.
 */
@Composable
fun FilaPistas(
    pistas: List<Pista>,
    modifier: Modifier = Modifier,
    llenar: Boolean = true,
    color: Color = AioColores.TextoSecundario,
    relleno: PaddingValues = PaddingValues(vertical = 10.dp, horizontal = 32.dp),
    /** justify-content (centradas en las páginas de un juego). */
    justificar: Justificar = Justificar.Inicio,
    /** Entre pistas: 18; 10 en Agregar apps. */
    separacion: androidx.compose.ui.unit.Dp = 18.dp,
    /** Algo al final de la fila, empujado a la derecha (un span con flex:1 antes). */
    final: (@Composable () -> Unit)? = null,
    /**
     * Una fila pegada a la izquierda empieza después del acceso al menú lateral (abajo a la izquierda en toda la app)
     * para no quedar debajo de él. false: la fila no está abajo a la izquierda.
     */
    reservarMenu: Boolean = true,
) {
    val reserva = LocalReservaMenu.current
    val margen = if (reservarMenu && justificar == Justificar.Inicio && reserva > 0.dp) {
        val dir = androidx.compose.ui.unit.LayoutDirection.Ltr
        PaddingValues(
            start = maxOf(relleno.calculateStartPadding(dir), reserva), top = relleno.calculateTopPadding(),
            end = relleno.calculateEndPadding(dir), bottom = relleno.calculateBottomPadding(),
        )
    } else relleno
    FilaCss(
        modifier.let { if (llenar) it.fillMaxWidth() else it }.padding(margen),
        separacion = separacion,
        envolver = true,
        justificar = justificar,
    ) {
        pistas.forEach { p ->
            FilaCss(separacion = 6.dp) {
                Kbd(p.boton)
                Texto(GlifosBotones.texto(p.accion, GlifosBotones.Local.current), texto(12.sp, color = color), sinCorte = true)
            }
        }
        if (final != null) {
            Spacer(Modifier.pesoCss())
            final()
        }
    }
}
