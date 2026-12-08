package com.aio.juegos

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import com.aio.shell.BarraSuperior
import com.aio.shell.Seccion
import com.aio.ui.AioColores
import com.aio.ui.ColumnaCss
import com.aio.ui.pesoCss

/**
 * Página de Juegos con sus pestañas: la barra de arriba (Juegos activa), las pestañas y el [contenido], que llena lo
 * que queda (recibe el Modifier con ese alto).
 */
@Composable
fun PaginaJuegos(
    pestana: PestanaJuegos,
    modifier: Modifier = Modifier,
    alElegirPestana: (PestanaJuegos) -> Unit = {},
    contenido: @Composable (Modifier) -> Unit,
) {
    ColumnaCss(modifier.fillMaxSize().background(AioColores.Fondo).clipToBounds()) {
        BarraSuperior(activa = Seccion.Juegos)
        PestanasJuegos(pestana, alElegir = alElegirPestana)
        contenido(Modifier.pesoCss(1f).fillMaxWidth())
    }
}
