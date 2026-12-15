package com.aio.shell

import androidx.compose.foundation.layout.PaddingValues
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

/** Una pista de abajo: el botón del control y lo que hace. */
data class Pista(val boton: String, val accion: String)

val PistasInicio = listOf(
    Pista("A", "Elegir"), Pista("B", "Atrás"), Pista("Y", "Buscar"),
    Pista("Vista + Menú", "Menú rápido"), Pista("Guía", "Menú principal"),
)

/** Fila de pistas: 12 px, #C9D0DD, 18 entre pistas, 6 entre botón y texto, relleno 10×32, pasa a otra línea si no cabe. */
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
) {
    FilaCss(
        modifier.let { if (llenar) it.fillMaxWidth() else it }.padding(relleno),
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
