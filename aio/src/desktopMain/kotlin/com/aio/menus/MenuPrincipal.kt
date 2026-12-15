package com.aio.menus

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.Boton
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.TipoEvento
import com.aio.shell.FilaPistas
import com.aio.shell.Pista
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.LocalAioTema
import com.aio.ui.Sombra
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.pesoCss
import com.aio.ui.sombras
import com.aio.ui.texto

/*
 * Menú principal (botón Guía o la tecla Inicio; diseno/ilustraciones/MenuPrincipal.dc.html): una barra de 340 a la
 * izquierda sobre AIO oscurecida, con tu nombre, las secciones, Configuración y Energía; las dos últimas abren un
 * menú al lado. Lo que apaga, reinicia o cierra se confirma eligiéndolo otra vez.
 */

/** Una entrada del menú principal. [sub]: abre un menú al lado. [confirmar]: se elige dos veces (con este texto). */
class EntradaPrincipal(
    val clave: String,
    val nombre: String,
    val icono: () -> ImageVector,
    val sub: List<EntradaPrincipal>? = null,
    val confirmar: String? = null,
    val accion: () -> Unit = {},
)

/** Dónde está el enfoque del menú principal. */
class EstadoMenuPrincipal {
    var foco by mutableIntStateOf(0)
    /** La entrada con su menú abierto al lado. */
    var abierto by mutableStateOf<Int?>(null)
    var subFoco by mutableIntStateOf(0)
    /** La clave de lo que espera confirmación. */
    var confirmando by mutableStateOf<String?>(null)
}

/** El perfil de arriba: la inicial, el nombre y el estado (verde si hay conexión). */
class PerfilMenu(val nombre: String, val estado: String, val enLinea: Boolean)

/** Elige [e]: abre su menú, pide confirmación o hace lo suyo. */
private fun EstadoMenuPrincipal.elegir(e: EntradaPrincipal, indice: Int, esSub: Boolean) {
    if (!esSub && e.sub != null) {
        foco = indice
        abierto = if (abierto == indice) null else indice
        subFoco = 0
        confirmando = null
        return
    }
    if (e.confirmar != null && confirmando != e.clave) { confirmando = e.clave; return }
    confirmando = null
    e.accion()
}

/** La barra de 340 (relleno 24 16, separación 4), el menú de al lado (380, relleno 10) y las pistas de abajo. */
@Composable
fun MenuPrincipal(
    perfil: PerfilMenu,
    entradas: List<EntradaPrincipal>,
    estado: EstadoMenuPrincipal,
    modifier: Modifier = Modifier,
    alCerrar: () -> Unit = {},
) {
    val acento = LocalAioTema.current.acento
    BoxWithConstraints(modifier.fillMaxSize()) {
        val altoPantalla = maxHeight.value
        CajaCss(Modifier.fillMaxSize()) {
            // AIO detrás, oscurecida (rgba(5,7,10,.55)); un clic fuera cierra
            Box(
                Modifier.absolutoCss(arriba = 0.dp, derecha = 0.dp, abajo = 0.dp, izquierda = 0.dp).background(Color(5, 7, 10).copy(alpha = 0.55f))
                    .clickable(remember { MutableInteractionSource() }, null, onClick = alCerrar),
            )
            val posiciones = remember { androidx.compose.runtime.mutableStateMapOf<Int, Float>() }
            var altoSub by remember { mutableStateOf(0f) }
            val densidad = LocalDensity.current.density
            ColumnaCss(
                Modifier.absolutoCss(izquierda = 0.dp, arriba = 0.dp, abajo = 0.dp, ancho = 340.dp).background(Color(0xFF0F131A))
                    .bordeDerecho().padding(vertical = 24.dp, horizontal = 16.dp)
                    .clickable(remember { MutableInteractionSource() }, null) { },
                separacion = 4.dp,
            ) {
                FilaCss(Modifier.padding(start = 8.dp, end = 8.dp, bottom = 18.dp), separacion = 12.dp) {
                    CajaCss(Modifier.size(42.dp).clip(CircleShape).background(acento), alineacion = Alignment.Center) {
                        Texto(perfil.nombre.take(1).uppercase(), texto(14.sp, FontWeight.ExtraBold), sinCorte = true)
                    }
                    ColumnaCss {
                        Texto(perfil.nombre, texto(14.sp, FontWeight.Bold), lineas = 1)
                        Texto(perfil.estado, texto(12.sp, color = if (perfil.enLinea) AioColores.Verde else AioColores.Apagado), sinCorte = true)
                    }
                }
                entradas.forEachIndexed { i, e ->
                    val marcada = estado.foco == i
                    FilaCss(
                        Modifier.fillMaxWidth()
                            .onGloballyPositioned { posiciones[i] = it.positionInRoot().y / densidad }
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (marcada) AioColores.Texto else Color.Transparent)
                            .clickable(remember { MutableInteractionSource() }, null) { estado.elegir(e, i, false) }
                            .padding(vertical = 12.dp, horizontal = 16.dp),
                        separacion = 14.dp,
                    ) {
                        val color = if (marcada) AioColores.FondoOscuro else AioColores.Texto
                        AioIcono(e.icono(), color, 21.dp)
                        Texto(e.nombre, texto(16.sp, if (marcada) FontWeight.Bold else FontWeight.Normal, color), Modifier.pesoCss(), sinCorte = true)
                        if (e.sub != null) AioIcono(AioIconos.FlechaDerecha, color, 16.dp)
                    }
                }
            }
            val abierto = estado.abierto
            val sub = abierto?.let { entradas.getOrNull(it)?.sub }
            if (abierto != null && sub != null) {
                // junto a su entrada, sin bajar de 100 antes del borde de abajo (como en la ilustración)
                val arriba = minOf(posiciones[abierto] ?: 0f, altoPantalla - 100f - altoSub).coerceAtLeast(24f)
                ColumnaCss(
                    Modifier.absolutoCss(izquierda = 356.dp, arriba = arriba.dp, ancho = 380.dp)
                        .onGloballyPositioned { altoSub = it.size.height / densidad }
                        .sombras(16f, Sombra(Color.Black.copy(alpha = 0.5f), y = 20f, desenfoque = 40f))
                        .clip(RoundedCornerShape(16.dp)).background(AioColores.Tarjeta)
                        .border(1.dp, AioColores.BordeTarjeta, RoundedCornerShape(16.dp)).padding(11.dp),
                    separacion = 2.dp,
                ) {
                    sub.forEachIndexed { j, e ->
                        val marcada = estado.subFoco == j
                        val confirmando = estado.confirmando == e.clave
                        FilaCss(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                .background(if (confirmando) AioColores.Rojo.copy(alpha = 0.85f) else if (marcada) AioColores.Boton else Color.Transparent)
                                .clickable(remember { MutableInteractionSource() }, null) { estado.subFoco = j; estado.elegir(e, j, true) }
                                .padding(vertical = 12.dp, horizontal = 16.dp),
                            separacion = 12.dp,
                        ) {
                            AioIcono(e.icono(), AioColores.Texto, 19.dp)
                            Texto(
                                if (confirmando) "${e.confirmar} Elige otra vez" else e.nombre,
                                texto(15.sp), Modifier.pesoCss(), lineas = 2,
                            )
                        }
                    }
                }
            }
            FilaPistas(
                listOf(Pista("A", "Elegir"), Pista("B", "Cerrar menú"), Pista("Guía", "Abrir / cerrar")),
                Modifier.absolutoCss(izquierda = 340.dp, derecha = 0.dp, abajo = 0.dp),
            )
        }
    }
}

/** border-right: 1px #232A39 (dentro del ancho, como box-sizing: border-box). */
private fun Modifier.bordeDerecho(): Modifier =
    this.drawBehind { drawRect(AioColores.BordeTarjeta, Offset(size.width - 1f, 0f), Size(1f, size.height)) }.padding(end = 1.dp)

/**
 * Los botones del menú principal: ↑↓ recorren, → o A abren el menú de al lado, ← o B lo cierran, A elige; B o Guía
 * cierran el menú. Todo botón se queda aquí.
 */
@Composable
fun ManejarMenuPrincipal(entradas: List<EntradaPrincipal>, estado: EstadoMenuPrincipal, alCerrar: () -> Unit) {
    ManejarEntrada { e ->
        if (!e.baja) return@ManejarEntrada true
        val pulsar = e.tipo == TipoEvento.Pulsar
        val abierto = estado.abierto
        val sub = abierto?.let { entradas.getOrNull(it)?.sub }
        when (e.boton) {
            Boton.Arriba, Boton.Abajo -> {
                val d = if (e.boton == Boton.Arriba) -1 else 1
                estado.confirmando = null
                if (sub != null) estado.subFoco = (estado.subFoco + d).coerceIn(0, sub.lastIndex)
                else estado.foco = (estado.foco + d).coerceIn(0, entradas.lastIndex)
                com.aio.ui.SonidosNavegacion.mover()
            }
            Boton.Derecha -> if (sub == null && entradas.getOrNull(estado.foco)?.sub != null) {
                estado.abierto = estado.foco
                estado.subFoco = 0
                com.aio.ui.SonidosNavegacion.mover()
            }
            Boton.Izquierda -> if (sub != null) { estado.abierto = null; estado.confirmando = null }
            Boton.A -> if (pulsar) {
                com.aio.ui.SonidosNavegacion.elegir()
                if (sub != null) sub.getOrNull(estado.subFoco)?.let { estado.elegir(it, estado.subFoco, true) }
                else entradas.getOrNull(estado.foco)?.let { estado.elegir(it, estado.foco, false) }
            }
            Boton.B -> if (pulsar) {
                com.aio.ui.SonidosNavegacion.atras()
                when {
                    estado.confirmando != null -> estado.confirmando = null
                    sub != null -> estado.abierto = null
                    else -> alCerrar()
                }
            }
            Boton.Guia -> if (pulsar) alCerrar()
            else -> {}
        }
        true
    }
}
