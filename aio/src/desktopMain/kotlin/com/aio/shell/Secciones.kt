package com.aio.shell

import androidx.compose.foundation.layout.padding
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.FamiliaControl
import com.aio.ui.AioColores
import com.aio.ui.AioIconos
import com.aio.ui.CajaCss
import com.aio.ui.FilaCss
import com.aio.ui.GlifosBotones
import com.aio.ui.Kbd
import com.aio.ui.Texto
import com.aio.ui.texto
import com.aio.ui.absolutoCss

/**
 * Secciones de AIO. No hay barra arriba ni se cambia de sección con LB/RB: se va de una a otra con el menú lateral
 * (menus/MenuPrincipal.kt), que se abre con Guía, Menú (≡), la tecla Inicio o el acceso de abajo a la izquierda.
 */
enum class Seccion(val titulo: String, val icono: () -> ImageVector) {
    Inicio("Inicio", { AioIconos.Inicio }),
    Juegos("Juegos", { AioIconos.Juegos }),
    Musica("Música", { AioIconos.Musica }),
    Cine("Cine", { AioIconos.Cine }),
}

/**
 * Lo que ocupaba la barra de arriba: el margen de arriba de las páginas que empezaban debajo de ella (la barra medía 70;
 * las pestañas o el título quedan a 20 del borde). Las medidas que antes contaban la barra restan [AltoQuitado].
 */
val MargenSuperior: Dp = 20.dp

/** Cuánto bajaba la barra de arriba lo que estaba debajo (70) menos el margen que queda: lo que todo sube. */
val AltoQuitado: Dp = 50.dp

/** Ancho que deja libre una fila de pistas pegada a la izquierda para el acceso al menú (0: no hay acceso, como en las capturas). */
val LocalReservaMenu = staticCompositionLocalOf { 0.dp }

/** Ancho de la caja del acceso al menú (cabe la tecla «Inicio» y la palabra «Menú»). */
val AnchoAccesoMenu: Dp = 104.dp

/** Lo que reserva una fila de pistas de Cine a la izquierda cuando está el acceso: 32 de margen, el acceso y 18 de separación. */
val ReservaAccesoMenu: Dp = 32.dp + AnchoAccesoMenu + 18.dp

/**
 * El acceso discreto al menú lateral, abajo a la izquierda de todas las pantallas (como «☰ Menú» de Steam): el botón que
 * lo abre (≡ en Xbox y PlayStation, + en Nintendo; Inicio con el teclado) y «Menú», dentro de la barra de botones (de
 * [alto]). Un clic también lo abre. [sinLeer]: un punto rojo si hay avisos sin ver. [comoCine]: el de siempre, para las
 * pantallas de Cine.
 */
@Composable
fun AccesoMenu(
    familia: FamiliaControl, conTeclado: Boolean, sinLeer: Boolean, modifier: Modifier = Modifier,
    comoCine: Boolean = false, alto: Dp = AltoBarraBotones, alAbrir: () -> Unit = {},
) {
    val punto: @Composable () -> Unit = { if (sinLeer) com.aio.avisos.PuntoSinLeer(Modifier.absolutoCss(arriba = (-3).dp, derecha = (-3).dp)) }
    if (!comoCine) {
        CajaCss(modifier.padding(start = if (alto > AltoBarraBotones) 48.dp else 32.dp).width(AnchoAccesoMenu).height(alto), alineacion = Alignment.CenterStart) {
            FilaCss(Modifier.clickable(remember { MutableInteractionSource() }, null, onClick = alAbrir), separacion = 7.5.dp) {
                CajaCss {
                    GlifoBoton("Menú", familia = familia, comoTecla = conTeclado)
                    punto()
                }
                Texto("Menú", texto(14.25.sp, color = Color(0xFFD4DAE6)), sinCorte = true)
            }
        }
        return
    }
    val boton = when {
        conTeclado -> "Inicio"
        familia == FamiliaControl.Xbox -> "≡"
        else -> "Menú"
    }
    CajaCss(modifier.padding(start = 32.dp, bottom = 10.dp).width(AnchoAccesoMenu).height(22.dp)) {
        FilaCss(
            Modifier.clickable(remember { MutableInteractionSource() }, null, onClick = alAbrir),
            separacion = 6.dp,
        ) {
            CajaCss {
                Kbd(boton)
                punto()
            }
            Texto(GlifosBotones.texto("Menú", familia), texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
        }
    }
}
