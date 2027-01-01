package com.aio.menus

import com.aio.shell.BarraBotones
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import com.aio.entrada.verticalConDedo
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.graphicsLayer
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
import com.aio.shell.Pista
import com.aio.shell.Seguir
import com.aio.shell.lugarDe
import com.aio.shell.tintar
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
 * El menú lateral de AIO (el «Menú principal» de diseno/ilustraciones/MenuPrincipal.dc.html, como el de Steam Big
 * Picture): una barra de 340 que entra desde la izquierda sobre AIO oscurecida, con tu nombre, las secciones, Buscar,
 * Notificaciones (se leen ahí mismo), Conexiones rápidas, Configuración y Energía, y abajo la hora y la batería. Es la única forma de cambiar de
 * sección (no hay barra arriba). Se abre con Guía, con Menú (≡) solo, con la tecla Inicio o con el acceso de abajo a la
 * izquierda. Buscar, Notificaciones, Configuración y Energía abren un menú al lado; lo que apaga, reinicia o cierra se confirma
 * eligiéndolo otra vez.
 */

/**
 * Una entrada del menú lateral. [sub]: abre un menú al lado. [confirmar]: se elige dos veces (con este texto).
 * [insignia]: un número a la derecha (avisos sin ver; 0 = nada).
 */
class EntradaPrincipal(
    val clave: String,
    val nombre: String,
    val icono: () -> ImageVector,
    val sub: List<EntradaPrincipal>? = null,
    val confirmar: String? = null,
    val insignia: Int = 0,
    /** Con cuál de [sub] enfocada se abre su menú (donde ya estás). */
    val subInicial: Int = 0,
    /** Un segundo renglón y algo chico a la derecha (las notificaciones: qué pasó y hace cuánto). */
    val detalle: String = "",
    val derecha: String = "",
    val colorIcono: Color? = null,
    /** Una insignia de texto en naranja («NUEVO · 5»). */
    val aviso: String? = null,
    /** En lugar de la lista de [sub], su menú es esta tarjeta; A hace lo primero de [sub]. */
    val tarjeta: (@Composable () -> Unit)? = null,
    /** Lo hace también X con su menú abierto; va fija abajo de la lista. */
    val enX: Boolean = false,
    /** En lugar de la lista, un espacio con lo suyo y sus propios botones (Conexiones rápidas). */
    val panel: PanelMenu? = null,
    val accion: () -> Unit = {},
)

/**
 * Un espacio de alto completo junto al menú lateral. [pistas]: sus indicaciones de abajo. [contenido] maneja sus botones y recibe cómo
 * cerrarse (B: regresar al menú).
 */
class PanelMenu(val ancho: androidx.compose.ui.unit.Dp, val pistas: () -> List<Pista>, val contenido: @Composable (alCerrar: () -> Unit) -> Unit)

/** Dónde está el enfoque del menú lateral. */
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

/** La hora y la batería de la PC (null: no tiene o no se sabe), abajo del menú lateral. */
data class EstadoSistema(val bateriaPc: Int? = 82, val hora: String = "7:24 p. m.")

/** Elige [e]: abre su menú, pide confirmación o hace lo suyo. */
private fun EstadoMenuPrincipal.elegir(e: EntradaPrincipal, indice: Int, esSub: Boolean) {
    if (!esSub && e.sub != null) {
        foco = indice
        abierto = if (abierto == indice) null else indice
        subFoco = e.subInicial
        confirmando = null
        return
    }
    if (e.confirmar != null && confirmando != e.clave) { confirmando = e.clave; return }
    confirmando = null
    e.accion()
}

/**
 * La barra de 340 (relleno 24 16, separación 4), el menú de al lado (380, relleno 10) y las pistas de abajo.
 * [actual]: la clave de la entrada de donde estás (lleva una marca del color principal). [animar]: entra deslizándose
 * desde la izquierda (las capturas la dibujan quieta).
 */
@Composable
fun MenuPrincipal(
    perfil: PerfilMenu,
    entradas: List<EntradaPrincipal>,
    estado: EstadoMenuPrincipal,
    modifier: Modifier = Modifier,
    sistema: EstadoSistema? = null,
    actual: String? = null,
    animar: Boolean = false,
    alCerrar: () -> Unit = {},
) {
    val acento = LocalAioTema.current.acento
    val entrada = remember { androidx.compose.animation.core.Animatable(if (animar) 0f else 1f) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        entrada.animateTo(1f, androidx.compose.animation.core.tween(200, easing = androidx.compose.animation.core.FastOutSlowInEasing))
    }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val altoPantalla = maxHeight.value
        CajaCss(Modifier.fillMaxSize()) {
            // AIO detrás, oscurecida (rgba(5,7,10,.55)); un clic fuera cierra
            Box(
                Modifier.absolutoCss(arriba = 0.dp, derecha = 0.dp, abajo = 0.dp, izquierda = 0.dp)
                    .graphicsLayer { alpha = entrada.value }
                    .background(Color(5, 7, 10).copy(alpha = 0.55f))
                    .clickable(remember { MutableInteractionSource() }, null, onClick = alCerrar),
            )
            val posiciones = remember { androidx.compose.runtime.mutableStateMapOf<Int, Float>() }
            // el blanco de la marcada se desliza de una entrada a otra
            val resaltado = remember { com.aio.shell.IndicadorPestanas() }
            val foco = estado.foco
            resaltado.Seguir(foco)
            var altoSub by remember { mutableStateOf(0f) }
            val densidad = LocalDensity.current.density
            ColumnaCss(
                Modifier.absolutoCss(izquierda = 0.dp, arriba = 0.dp, abajo = 0.dp, ancho = 340.dp)
                    .graphicsLayer { translationX = -(1f - entrada.value) * size.width }
                    .background(Color(0xFF0F131A))
                    .bordeDerecho().padding(vertical = 24.dp, horizontal = 16.dp)
                    .clickable(remember { MutableInteractionSource() }, null) { }
                    .drawBehind {
                        resaltado.barra(foco)?.let {
                            drawRoundRect(AioColores.Texto, Offset(0f, it.centro - it.ancho / 2), Size(size.width, it.ancho), androidx.compose.ui.geometry.CornerRadius(12.dp.toPx()), alpha = resaltado.alfa(foco))
                        }
                    },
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
                        Modifier.fillMaxWidth().lugarDe(resaltado, i)
                            .onGloballyPositioned { posiciones[i] = it.positionInRoot().y / densidad }
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(remember { MutableInteractionSource() }, null) { estado.elegir(e, i, false) }
                            .let { if (e.clave == actual && !marcada) it.marcaActual(acento) else it }
                            .padding(vertical = 12.dp, horizontal = 16.dp),
                        separacion = 14.dp,
                    ) {
                        // el ícono y el nombre se oscurecen conforme llega el blanco
                        val tapada = { resaltado.cobertura(i, foco) }
                        val color = if (e.clave == actual) acento else AioColores.Texto
                        val tinta = Modifier.tintar { tapada().takeIf { it > 0f }?.let { androidx.compose.ui.graphics.lerp(color, AioColores.FondoOscuro, it) } }
                        AioIcono(e.icono(), color, 21.dp, tinta)
                        com.aio.shell.TextoFundido(
                            e.nombre, marcada, texto(16.sp, FontWeight.Bold, AioColores.FondoOscuro), texto(16.sp, FontWeight.Normal, AioColores.Texto),
                            tapada, Modifier.pesoCss(), sinCorte = true,
                        )
                        if (e.insignia > 0) CajaCss(
                            Modifier.clip(RoundedCornerShape(999.dp)).background(AioColores.Rojo).padding(horizontal = 7.dp, vertical = 1.dp),
                            alineacion = Alignment.Center,
                        ) { Texto(if (e.insignia > 99) "99+" else "${e.insignia}", texto(11.sp, FontWeight.Bold, Color.White), sinCorte = true) }
                        if (e.aviso != null) CajaCss(
                            Modifier.clip(RoundedCornerShape(999.dp)).background(AioColores.NaranjaVivo).padding(horizontal = 9.dp, vertical = 3.dp), alineacion = Alignment.Center,
                        ) { Texto(e.aviso, texto(11.sp, FontWeight.ExtraBold, Color(0xFF1A0F00)), sinCorte = true) }
                        if (e.sub != null) AioIcono(AioIconos.FlechaDerecha, color, 16.dp, tinta)
                    }
                }
                if (sistema != null) {
                    Box(Modifier.pesoCss(1f))
                    PieSistema(sistema)
                }
            }
            val abierto = estado.abierto
            val panel = abierto?.let { entradas.getOrNull(it)?.panel }
            val sub = abierto?.let { entradas.getOrNull(it)?.sub }
            if (panel != null) Box(
                Modifier.absolutoCss(izquierda = 356.dp, arriba = 24.dp, abajo = 72.dp, ancho = panel.ancho)
                    .sombras(16f, Sombra(Color.Black.copy(alpha = 0.5f), y = 20f, desenfoque = 40f))
                    .clip(RoundedCornerShape(16.dp)).background(AioColores.Tarjeta).border(1.dp, AioColores.BordeTarjeta, RoundedCornerShape(16.dp))
                    .clickable(remember { MutableInteractionSource() }, null) { },
            ) { panel.contenido { estado.abierto = null } }
            else if (abierto != null && sub != null) {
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
                    val tarjeta = entradas[abierto].tarjeta
                    if (tarjeta != null) { tarjeta(); return@ColumnaCss }
                    // la lista se desplaza si no cabe; lo de X queda siempre a la vista, abajo
                    val fijas = sub.count { it.enX }
                    androidx.compose.foundation.layout.Column(
                        Modifier.heightIn(max = (altoPantalla - 124f - 22f - fijas * 46f).dp).verticalConDedo(rememberScrollState()),
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(2.dp),
                    ) { sub.forEachIndexed { j, e -> if (!e.enX) FilaSub(e, j, estado) } }
                    sub.forEachIndexed { j, e -> if (e.enX) FilaSub(e, j, estado) }
                }
            }
            BarraBotones(
                if (panel != null) panel.pistas() + Pista("≡", "Cerrar menú") else listOfNotNull(Pista("A", "Elegir"), sub?.firstOrNull { it.enX }?.let { Pista("X", it.nombre) }, Pista("≡", "Cerrar menú"), Pista("B", if (sub != null) "Regresar" else "Cerrar menú")),
                Modifier.absolutoCss(izquierda = 340.dp, derecha = 0.dp, abajo = 0.dp).graphicsLayer { alpha = entrada.value }
                    // tapa la barra de la pantalla de atrás: solo se leen los botones del menú
                    .background(AioColores.Fondo),
                conMenu = false,
            )
        }
    }
}

/** Un renglón del menú de al lado. Al enfocarlo se acomoda a la vista. */
@Composable
private fun FilaSub(e: EntradaPrincipal, j: Int, estado: EstadoMenuPrincipal) {
    val marcada = estado.subFoco == j
    val confirmando = estado.confirmando == e.clave
    val aLaVista = remember { BringIntoViewRequester() }
    LaunchedEffect(marcada) { if (marcada) aLaVista.bringIntoView() }
    FilaCss(
        Modifier.bringIntoViewRequester(aLaVista).fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(if (confirmando) AioColores.Rojo.copy(alpha = 0.85f) else if (marcada) AioColores.Boton else Color.Transparent)
            .clickable(remember { MutableInteractionSource() }, null) { estado.subFoco = j; estado.elegir(e, j, true) }
            .padding(vertical = 12.dp, horizontal = 16.dp),
        separacion = 12.dp,
    ) {
        AioIcono(e.icono(), e.colorIcono ?: AioColores.Texto, 19.dp)
        ColumnaCss(Modifier.pesoCss()) {
            Texto(if (confirmando) "${e.confirmar} Elige otra vez" else e.nombre, texto(15.sp), lineas = 2)
            if (e.detalle.isNotEmpty()) Texto(e.detalle, texto(12.sp, color = AioColores.Apagado), lineas = 2)
        }
        if (e.derecha.isNotEmpty()) Texto(e.derecha, texto(12.sp, color = AioColores.Apagado), sinCorte = true)
    }
}

/** La marca de la sección donde estás: una rayita del color principal a la izquierda. */
private fun Modifier.marcaActual(acento: Color): Modifier = this.drawBehind {
    val alto = 20.dp.toPx()
    drawRoundRect(
        acento, Offset(4.dp.toPx(), (size.height - alto) / 2f), Size(3.dp.toPx(), alto),
        androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()),
    )
}

/** Abajo del menú lateral: la hora y la batería de la PC (si tiene). */
@Composable
private fun PieSistema(s: EstadoSistema) {
    FilaCss(
        Modifier.fillMaxWidth().drawBehind { drawRect(AioColores.BordeTarjeta, Offset.Zero, Size(size.width, 1f)) }
            .padding(start = 16.dp, end = 16.dp, top = 14.dp),
        separacion = 10.dp,
    ) {
        AioIcono(AioIconos.Reloj, AioColores.TextoSecundario, 18.dp)
        Texto(s.hora, texto(15.sp, FontWeight.SemiBold), Modifier.pesoCss(), sinCorte = true)
        if (s.bateriaPc != null) {
            AioIcono(AioIconos.BateriaPc, AioColores.TextoSecundario, 18.dp)
            Texto("${s.bateriaPc}%", texto(13.sp, color = AioColores.TextoSecundario), sinCorte = true)
        }
    }
}

/** border-right: 1px #232A39 (dentro del ancho, como box-sizing: border-box). */
private fun Modifier.bordeDerecho(): Modifier =
    this.drawBehind { drawRect(AioColores.BordeTarjeta, Offset(size.width - 1f, 0f), Size(1f, size.height)) }.padding(end = 1.dp)

/**
 * Los botones del menú lateral: ↑↓ recorren, → o A abren el menú de al lado, ← o B lo cierran, A elige; B, Guía o
 * Menú cierran el menú. Todo botón se queda aquí (LB/RB, LT/RT y los demás no hacen nada mientras está abierto).
 */
@Composable
fun ManejarMenuPrincipal(
    entradas: List<EntradaPrincipal>, estado: EstadoMenuPrincipal, alCerrar: () -> Unit,
    /** Configuración › Control › Dar la vuelta en el menú lateral. */
    darVuelta: () -> Boolean = { true },
) {
    ManejarEntrada { e ->
        if (!e.baja) return@ManejarEntrada true
        val pulsar = e.tipo == TipoEvento.Pulsar
        val abierto = estado.abierto
        val sub = abierto?.let { entradas.getOrNull(it)?.sub }
        when (e.boton) {
            Boton.Arriba, Boton.Abajo -> {
                val d = if (e.boton == Boton.Arriba) -1 else 1
                estado.confirmando = null
                val vuelta = darVuelta()
                if (sub != null) estado.subFoco = if (sub.isEmpty()) 0 else moverEnMenu(estado.subFoco, d, sub.size, vuelta, pulsar)
                else estado.foco = moverEnMenu(estado.foco, d, entradas.size, vuelta, pulsar)
                com.aio.ui.SonidosNavegacion.mover()
            }
            Boton.Derecha -> if (sub == null && entradas.getOrNull(estado.foco)?.sub != null) {
                estado.abierto = estado.foco
                estado.subFoco = entradas[estado.foco].subInicial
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
            Boton.X -> if (pulsar) sub?.indexOfFirst { it.enX }?.takeIf { it >= 0 }?.let { estado.elegir(sub[it], it, true); estado.subFoco = 0; com.aio.ui.SonidosNavegacion.elegir() }
            Boton.Guia, Boton.Menu -> if (pulsar) alCerrar()
            else -> {}
        }
        true
    }
}

/**
 * A dónde pasa el enfoque de una lista de [total] renglones al moverse [d] (−1 arriba, +1 abajo) desde [actual].
 * Con [vuelta], del último se pasa al primero y del primero al último, pero solo con un toque nuevo ([pulsar]):
 * mantener la palanca o la flecha (repetición) se detiene en la orilla, para no dar vueltas sin querer.
 */
internal fun moverEnMenu(actual: Int, d: Int, total: Int, vuelta: Boolean, pulsar: Boolean): Int {
    if (total <= 0) return 0
    val ultimo = total - 1
    val siguiente = actual.coerceIn(0, ultimo) + d
    return when {
        siguiente in 0..ultimo -> siguiente
        vuelta && pulsar && total > 1 -> if (siguiente < 0) ultimo else 0
        else -> siguiente.coerceIn(0, ultimo)
    }
}
