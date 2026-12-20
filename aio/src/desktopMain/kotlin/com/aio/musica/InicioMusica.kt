package com.aio.musica

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.accion
import com.aio.juegos.ChipJuegos
import com.aio.ui.AioColores
import com.aio.ui.AlinearCss
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.LocalAioTema
import com.aio.ui.RejillaCss
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.degradadoLinealCss
import com.aio.ui.pesoCss
import com.aio.ui.texto
import com.aio.ui.titulo

/* Las tarjetas de una fila y las secciones de tarjetas (Buscar y el Inicio de Música). */

/** Una tarjeta de una fila (148 de ancho, relleno 10, portada de 128, título 14 y detalle 12). */
@Composable
internal fun TarjetaFila(t: TarjetaMusica, clave: String, estado: EstadoMusica, modifier: Modifier = Modifier) {
    val objetivo = ObjetivoMenu.Lista(t, conEnlace = t.ref.tipo in setOf(TipoColeccion.Album, TipoColeccion.PlaylistInternet))
    LocalObjetivos.current?.put(clave, objetivo)
    ColumnaCss(
        modifier.width(148.dp).clip(RoundedCornerShape(8.dp))
            .accion(clave, 8.dp) { abrirTarjeta(t, estado) }
            .clicDerecho { p -> estado.menu = MenuMusica(objetivo, ancla = p) }
            .padding(10.dp),
        separacion = 6.dp,
        alinear = AlinearCss.Estirar,
    ) {
        PortadaCaja(colorMusica(t.ref.id, t.color), t.portada, 128.dp, if (t.redonda) 64.dp else 6.dp)
        Texto(t.titulo, texto(14.sp, FontWeight.Bold, Color.White), lineas = 1)
        if (t.detalle.isNotBlank()) Texto(t.detalle, texto(12.sp, color = AioColores.Apagado, interlineado = 15.6.sp), lineas = 2)
    }
}

/** Un título de sección (h2 de 20) y su fila de tarjetas (con margen izquierdo de −10 para alinear las portadas). */
@Composable
internal fun SeccionTarjetas(titulo: String, tarjetas: List<TarjetaMusica>, prefijo: String, estado: EstadoMusica, modifier: Modifier = Modifier) {
    if (tarjetas.isEmpty()) return
    ColumnaCss(modifier.fillMaxWidth(), separacion = 2.dp) {
        Texto(titulo, titulo(20.sp), sinCorte = true)
        Box(
            Modifier.fillMaxWidth().clipToBounds().layout { m, c ->
                val d = 10.dp.roundToPx()
                val p = m.measure(c.copy(minWidth = c.maxWidth + d, maxWidth = c.maxWidth + d))
                layout(c.maxWidth, p.height) { p.place(-d, 0) }
            },
        ) {
            FilaCss(
                Modifier.horizontalScroll(rememberScrollState()).padding(start = 0.dp),
                separacion = 4.dp, alinear = AlinearCss.Inicio,
            ) {
                tarjetas.forEachIndexed { i, t -> TarjetaFila(t, "$prefijo:$i:${t.ref.id}", estado) }
            }
        }
    }
}
