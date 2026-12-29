package com.aio.cine

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.aio.entrada.verticalConDedo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aio.entrada.Boton
import com.aio.entrada.TipoEvento
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.Texto
import com.aio.ui.conGrosor

/** Una opción de un menú de Cine: su nombre, su ícono y lo que hace. [elegida]: lleva la palomita. */
internal class OpcionMenu(val texto: String, val icono: ImageVector? = null, val elegida: Boolean = false, val roja: Boolean = false, val hacer: () -> Unit)

/** Un menú de Cine: los de los filtros y el de «más opciones» (X) de un título. */
internal class OpcionesMenu(val titulo: String?, val opciones: List<OpcionMenu>, val detalle: String? = null, /** Con la misma, es el mismo menú aunque le lleguen más opciones. */ val clave: Any? = null)

/**
 * El menú, encima de la pantalla (que se oscurece): una lista de vidrio; la opción enfocada es blanca, como en tvOS. Empieza
 * en la elegida. A la usa y cierra; B, X o un clic afuera, cierran.
 */
@Composable
internal fun MenuCine(m: OpcionesMenu, alCerrar: () -> Unit) {
    val foco = remember(m.clave ?: m) { EnfoqueFilas().apply { recordar("menu", m.opciones.indexOfFirst { it.elegida }.coerceAtLeast(0)) } }
    PonerFilas(foco, remember(m) { listOf(FilaFoco("menu", m.opciones.size, columnas = 1)) })
    fun usar(i: Int) { alCerrar(); m.opciones.getOrNull(i)?.hacer?.invoke() }
    ManejarFilas(foco, alElegir = { _, i -> usar(i) }) { e ->
        if (e.tipo == TipoEvento.Pulsar && (e.boton == Boton.B || e.boton == Boton.X)) alCerrar()
        // Guía y Menú siguen siendo de la app
        e.boton != Boton.Guia && e.boton != Boton.Menu
    }
    val i = foco.indice("menu")
    // si llegan más opciones con el menú abierto, el enfoque sigue en la misma
    val nombres = m.opciones.map { it.texto }
    val antes = remember(m.clave ?: m) { arrayOf(nombres) }
    androidx.compose.runtime.SideEffect {
        if (antes[0] != nombres) { nombres.indexOf(antes[0].getOrNull(foco.indice("menu"))).takeIf { it >= 0 }?.let { foco.recordar("menu", it) }; antes[0] = nombres }
    }
    val lista = rememberScrollState()
    val d = LocalDensity.current
    LaunchedEffect(i) { if (!foco.porRaton) lista.animateScrollTo(with(d) { (66.tv * (i - 4).coerceAtLeast(0)).roundToPx() }) }
    com.aio.entrada.VentanaAbierta()
    val nada = remember { MutableInteractionSource() }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)).clickable(nada, null, onClick = alCerrar), contentAlignment = Alignment.Center) {
        val forma = RoundedCornerShape(32.tv)
        Column(
            Modifier.width(620.tv).clip(forma).background(Color(0xFF24272E).copy(alpha = 0.97f))
                .drawBehind { drawRoundRect(Color.White.copy(alpha = 0.16f), cornerRadius = CornerRadius(32.tv.toPx()), style = Stroke(1.dp.toPx())) }
                .clickable(remember { MutableInteractionSource() }, null) {}.padding(18.tv),
            verticalArrangement = Arrangement.spacedBy(6.tv),
        ) {
            m.titulo?.let { Texto(it, letra(28, FontWeight.Bold), Modifier.padding(start = 20.tv, end = 20.tv, top = 10.tv, bottom = if (m.detalle == null) 10.tv else 0.dp), lineas = 2) }
            m.detalle?.let { Texto(it, letra(20, color = Color.White.copy(alpha = 0.6f)), Modifier.padding(start = 20.tv, end = 20.tv, bottom = 10.tv), lineas = 3) }
            Column(Modifier.heightIn(max = 660.tv).verticalConDedo(lista), verticalArrangement = Arrangement.spacedBy(6.tv)) {
                m.opciones.forEachIndexed { k, o ->
                    val aqui = i == k
                    val tinta = if (aqui) Color.Black else if (o.roja) Color(0xFFFF6B6B) else Color.White
                    Row(
                        Modifier.fillMaxWidth().height(60.tv).clip(RoundedCornerShape(18.tv)).background(if (aqui) Color.White else Color.Transparent)
                            .controlRaton(foco, "menu", k) { usar(k) }.padding(horizontal = 20.tv),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.tv),
                    ) {
                        if (o.icono != null) AioIcono(o.icono, tinta, 26.tv)
                        Texto(o.texto, letra(25, FontWeight.Medium, tinta), Modifier.weight(1f), lineas = 1)
                        if (o.elegida) AioIcono(conGrosor(AioIconos.Palomita, 3f), tinta, 24.tv) else Box(Modifier.size(24.tv))
                    }
                }
            }
        }
    }
}

/**
 * «Más opciones» (X) de un título, como el menú de dejar presionado en la app de Apple TV: ver la ficha, reproducir, elegir la
 * fuente, la biblioteca y el calendario; en Continuar viendo, además, empezar de nuevo y quitarlo de la fila.
 */
internal fun menuDeTitulo(c: ContextoCine, t: TituloCine, seguir: SeguirViendoCine? = null): OpcionesMenu {
    val ep = seguir?.temporada?.let { EpisodioCine(seguir.videoId, it, seguir.episodio ?: 0, seguir.tituloEpisodio ?: "") }
    val sigue = c.calendario.sigue(if (t.esSerie) "series" else "movie", t.id)
    return OpcionesMenu(
        t.nombre,
        listOfNotNull(
            OpcionMenu("Ver la ficha", AioIconos.Info) { c.estado.abrirFicha(t) },
            if (t.esSerie && seguir == null) null else OpcionMenu(if (seguir != null) "Seguir viendo" else "Reproducir", AioIconos.Reproducir) {
                if (seguir != null) c.reanudar(seguir.copy(abrirFicha = false)) else c.reproducir(PedidoReproduccion(t))
            },
            if (t.esSerie && seguir == null) null else OpcionMenu("Elegir la fuente", AioIconos.Lista) { c.reproducir(PedidoReproduccion(t, ep, seguir?.posicionMs?.takeIf { it > 0 }, elegirFuente = true)) },
            seguir?.takeIf { it.posicionMs > 0 }?.let { OpcionMenu("Ver desde el principio", AioIconos.Reiniciar) { c.reproducir(PedidoReproduccion(t, ep, desdeElPrincipio = true)) } },
            c.motor.enBiblioteca(t).let { esta -> OpcionMenu(if (esta) "Quitar de la biblioteca" else "Agregar a la biblioteca", if (esta) AioIconos.Menos else AioIconos.Mas) { c.motor.alternarBiblioteca(t) } },
            OpcionMenu(if (sigue) "Quitar del calendario" else "Agregar al calendario", if (sigue) IconosCine.CalendarioListo else IconosCine.CalendarioMas) { c.alternarCalendario(t) },
            seguir?.let { OpcionMenu("Quitar de Continuar viendo", AioIconos.Basura, roja = true) { c.motor.quitarDeSeguirViendo(it) } },
        ),
    )
}
