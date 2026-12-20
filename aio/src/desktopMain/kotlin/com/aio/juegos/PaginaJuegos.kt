package com.aio.juegos

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.aio.ui.CajaCss
import com.aio.ui.FondoCompartido
import com.aio.ui.LocalFondoCompartido
import com.aio.ui.absolutoCss
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import com.aio.shell.Seccion
import com.aio.ui.AioColores
import com.aio.ui.ColumnaCss
import com.aio.ui.pesoCss

/**
 * Página de Juegos con sus pestañas (sin barra arriba: a 20 del borde) y el [contenido], que llena lo
 * que queda (recibe el Modifier con ese alto).
 *
 * [encima]: una capa sobre toda la página (p. ej. el panel de filtros de Descubrir, que tapa también las
 * pestañas); su vidrio desenfoca una copia de la página.
 */
@Composable
fun PaginaJuegos(
    pestana: PestanaJuegos,
    modifier: Modifier = Modifier,
    alElegirPestana: (PestanaJuegos) -> Unit = {},
    encima: (@Composable () -> Unit)? = null,
    /** Con una edición abierta, la pestaña «Agregar» al final. */
    conAgregar: Boolean = false,
    contenido: @Composable (Modifier) -> Unit,
) {
    val pagina: @Composable () -> Unit = {
        ColumnaCss(Modifier.fillMaxSize().background(AioColores.Fondo).clipToBounds()) {
            Spacer(Modifier.height(com.aio.shell.MargenSuperior))
            PestanasJuegos(pestana, alElegir = alElegirPestana, conAgregar = conAgregar)
            contenido(Modifier.pesoCss(1f).fillMaxWidth())
        }
    }
    // La página va siempre en el mismo lugar (abrir o cerrar la capa no la vuelve a crear ni pierde lo desplazado).
    CajaCss(modifier.fillMaxSize()) {
        pagina()
        if (encima != null) {
            BoxWithConstraints(Modifier.absolutoCss(arriba = 0.dp, derecha = 0.dp, abajo = 0.dp, izquierda = 0.dp)) {
                CompositionLocalProvider(LocalFondoCompartido provides FondoCompartido(DpSize(maxWidth, maxHeight), pagina)) {
                    CajaCss(Modifier.fillMaxSize()) { encima() }
                }
            }
        }
    }
}
