package com.aio.juegos

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import com.aio.ui.AioColores
import com.aio.ui.ColumnaCss
import com.aio.ui.pesoCss

/**
 * Página de Juegos con sus pestañas (sin barra arriba: a 20 del borde) y el [contenido], que llena lo
 * que queda (recibe el Modifier con ese alto). La barra de pestañas es la misma de la página de un juego.
 */
@Composable
fun PaginaJuegos(
    pestana: PestanaJuegos,
    modifier: Modifier = Modifier,
    alElegirPestana: (PestanaJuegos) -> Unit = {},
    /** Con una edición abierta, la pestaña «Agregar juegos» al final. */
    conAgregar: Boolean = false,
    /** Al final de la fila de pestañas (la caja de búsqueda). */
    final: (@Composable () -> Unit)? = null,
    contenido: @Composable (Modifier) -> Unit,
) {
    ColumnaCss(modifier.fillMaxSize().background(AioColores.Fondo).clipToBounds()) {
        BarraPestanasJuegos(pestana, alElegir = alElegirPestana, conAgregar = conAgregar, final = final)
        contenido(Modifier.pesoCss(1f).fillMaxWidth())
    }
}
