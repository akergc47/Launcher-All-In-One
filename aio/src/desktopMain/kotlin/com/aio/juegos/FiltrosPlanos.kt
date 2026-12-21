package com.aio.juegos

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.accion
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.Boton
import com.aio.ui.BotonIcono
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.tarjeta
import com.aio.ui.pesoCss
import com.aio.ui.texto
import com.aio.ui.titulo

/*
 * Filtros y orden de Juegos, sin efectos: un panel de fondo liso a la derecha que aparece al momento (sin vidrio, sin
 * brillos, sin desliz ni desenfoque de lo de atrás) con grupos de chips, y un menú de orden que es una lista plana con
 * la opción activa marcada. Se manejan con el control igual que todo: la cruceta mueve, A elige y B cierra.
 */

/** Ancho del panel de filtros. */
val AnchoPanelFiltros = 390.dp

/**
 * El panel plano de filtros: título, cerrar (X) arriba; los grupos ([contenido]) con su desplazamiento; y abajo
 * «Quitar filtros» y «Ver N juegos» (o lo que diga [unidad]). Fondo #11151D con una raya a la izquierda; sin animación.
 */
@Composable
fun PanelPlano(
    titulo: String,
    total: Int,
    alQuitar: () -> Unit,
    alCerrar: () -> Unit,
    modifier: Modifier = Modifier,
    /** Cómo se llama lo que se cuenta en «Ver N …» (singular y plural). */
    unidad: Pair<String, String> = "juego" to "juegos",
    contenido: @Composable () -> Unit,
) {
    val acento = LocalAioTema.current.acento
    ColumnaCss(
        modifier.width(AnchoPanelFiltros).fillMaxHeight().clipToBounds()
            .background(Color(0xFF11151D))
            .drawBehind { drawRect(AioColores.BordeTarjeta, size = Size(1.dp.toPx(), size.height)) }
            .padding(start = 1.dp),
    ) {
        FilaCss(Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 16.dp, bottom = 8.dp), justificar = Justificar.Entre) {
            Texto(titulo, titulo(20.sp), sinCorte = true)
            BotonIcono(AioIconos.Cerrar, Modifier.accion("cerrarFiltros", 12.dp, alElegir = alCerrar))
        }
        ColumnaCss(
            Modifier.pesoCss(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 4.dp),
            separacion = 12.dp,
        ) { contenido() }
        FilaCss(Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 10.dp, bottom = 16.dp), separacion = 8.dp) {
            Boton(Modifier.pesoCss(1f).accion("quitarFiltros", 12.dp, alElegir = alQuitar), justificar = Justificar.Centro) {
                Texto("Quitar filtros", texto(14.sp), sinCorte = true)
            }
            Boton(Modifier.pesoCss(1f).accion("verJuegos", 12.dp, alElegir = alCerrar), fondo = acento, justificar = Justificar.Centro) {
                Texto("Ver ${numeroConEspacios(total)} ${if (total == 1) unidad.first else unidad.second}", texto(14.sp, FontWeight.Bold), sinCorte = true)
            }
        }
    }
}

/** Un grupo del panel: su título (y una nota chica si hace falta) y sus chips, que pasan a otra línea si no caben. */
@Composable
fun GrupoPlano(titulo: String, nota: String? = null, chips: @Composable () -> Unit) {
    ColumnaCss(separacion = 7.dp) {
        FilaCss(separacion = 6.dp) {
            Texto(titulo, texto(12.sp, FontWeight.Bold, AioColores.TextoSecundario), sinCorte = true)
            if (nota != null) Texto(nota, texto(11.sp, color = AioColores.Apagado), sinCorte = true)
        }
        FilaCss(separacion = 6.dp, envolver = true, contenido = chips)
    }
}

/** Un chip del panel: el elegido va blanco con ✓ (la opción activa se ve marcada sin color ni brillo extra). */
@Composable
fun ChipPlano(clave: String, titulo: String, elegido: Boolean, alElegir: () -> Unit) {
    ChipJuegos(
        titulo, elegido,
        Modifier.accion(clave, 999.dp, alElegir = alElegir),
        relleno = PaddingValues(vertical = 6.dp, horizontal = 11.dp),
        tamano = 12.sp,
    )
}

/** Una opción del menú plano. */
data class OpcionMenu(val id: String, val titulo: String, val activa: Boolean)

/** La clave de enfoque de una opción del menú plano (el que lo abre pone ahí el enfoque). */
fun claveOpcionMenu(id: String) = "menu:$id"

/**
 * El menú plano de una lista de opciones (orden): una caja de fondo liso con un renglón por opción y la activa marcada
 * con ✓ y en negritas. Sin animaciones. A elige, B cierra (lo manejan quienes lo abren con su mapa de enfoque).
 */
@Composable
fun MenuPlano(titulo: String, opciones: List<OpcionMenu>, alElegir: (OpcionMenu) -> Unit, modifier: Modifier = Modifier, ancho: Dp = 320.dp) {
    ColumnaCss(
        modifier.width(ancho).tarjeta(14.dp, Color(0xFF11151D)).padding(8.dp),
        separacion = 2.dp,
    ) {
        Texto(titulo, texto(12.sp, FontWeight.Bold, AioColores.Apagado), Modifier.padding(start = 10.dp, top = 6.dp, bottom = 4.dp), sinCorte = true)
        opciones.forEach { o ->
            FilaCss(
                Modifier.fillMaxWidth().accion(claveOpcionMenu(o.id), 10.dp) { alElegir(o) }
                    .clip(RoundedCornerShape(10.dp)).background(if (o.activa) Color.White.copy(alpha = 0.08f) else Color.Transparent)
                    .padding(vertical = 10.dp, horizontal = 10.dp),
                separacion = 10.dp,
            ) {
                CajaCss(Modifier.width(16.dp)) { if (o.activa) AioIcono(AioIconos.Palomita, AioColores.Texto, 16.dp) }
                Texto(o.titulo, texto(14.sp, if (o.activa) FontWeight.Bold else FontWeight.Normal, if (o.activa) AioColores.Texto else AioColores.TextoSecundario), sinCorte = true)
            }
        }
    }
}

internal fun <T> Set<T>.alternar(x: T): Set<T> = if (x in this) this - x else this + x
