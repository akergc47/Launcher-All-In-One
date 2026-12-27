package com.aio.configuracion

import com.aio.entrada.arrastrarConDedo
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.cine.FilaBarra
import com.aio.cine.FilaBoton
import com.aio.cine.FilaCampo
import com.aio.cine.FilaCineAjuste
import com.aio.cine.FilaDato
import com.aio.cine.FilaElemento
import com.aio.cine.FilaInterruptor
import com.aio.cine.FilaIr
import com.aio.cine.FilaMando
import com.aio.cine.FilaMarca
import com.aio.cine.FilaOpciones
import com.aio.cine.FilaPanel
import com.aio.cine.FilaTexto
import com.aio.cine.FilaVarias
import com.aio.cine.GrupoCineAjustes
import com.aio.cine.TonoFila
import com.aio.entrada.Aparato
import com.aio.entrada.LocalDespachador
import com.aio.entrada.marcarCampoDeTexto
import com.aio.juegos.CampoTexto
import com.aio.shell.BarraBotones
import com.aio.shell.BotonesDe
import com.aio.shell.GlifoBoton
import com.aio.shell.Pista
import com.aio.teclado.LocalTeclado
import com.aio.teclado.rememberCampoTeclado
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.medida
import com.aio.ui.texto
import com.aio.ui.titulo
import kotlin.math.roundToInt

/*
 * Configuración con el diseño «N · Todo en una lista»: arriba el título y el buscador (Y); a la izquierda el índice de
 * secciones (LB/RB saltan de una a otra); en medio, una sola lista larga con todos los ajustes; a la derecha, la ayuda del
 * ajuste enfocado con su vista previa; abajo, la barra de botones, que cambia según lo enfocado. Lo que lleva más pasos se
 * abre encima en un panel con las mismas filas. El enfoque y los botones los lleva [NavegacionAjustes].
 *
 * Es ligera a propósito (Legion Go): la lista solo compone las filas que se ven, el enfoque no se anima y no hay desenfoques.
 */

/** Una medida de la propuesta (dibujada a 1920) en el diseño de AIO (1440). */
internal val Int.n: Dp get() = (this * 0.75f).dp
internal val Int.ns: TextUnit get() = (this * 0.75f).sp

internal object ColoresAjustes {
    val Panel = Color(0xFF131723)
    val Caja = Color(0xFF171B27)
    val Riel = Color(0xFF3A4158)
    val Apagado = Color(0xFF2E3446)
    val Bolita = Color(0xFFB6BED0)
    val Tenue = Color(0xFF8A94A8)
    val Detalle = Color(0xFFA9B2C4)
    val Valor = Color(0xFFE6E9F0)
    val Ayuda = Color(0xFFC9D0DD)

    /** El color principal un poco más claro: el morado de fábrica da el #8F74FF de la propuesta. */
    val acento: Color @Composable get() = lerp(LocalAioTema.current.acento, Color.White, 0.15f)

    /** El fondo de lo enfocado: con el morado, el #232A44 de la propuesta. */
    val foco: Color @Composable get() = lerp(Color(0xFF152226), LocalAioTema.current.acento, 0.14f)
}

/** Textos que se repiten. */
private fun tituloFila(): TextStyle = texto(22.ns)
private fun etiqueta(): TextStyle = texto(15.ns, color = ColoresAjustes.Tenue, espaciado = (15 * 0.75f * 0.12f).sp)

@Composable
private fun Modifier.clic(alTocar: () -> Unit): Modifier {
    val accion by rememberUpdatedState(alTocar)
    return this.clickable(remember { MutableInteractionSource() }, null) { accion() }
}

/** Configuración entera con [nav]. [soltarFoco]: quita el cursor de las cajas de texto. */
@Composable
fun PantallaAjustes(nav: NavegacionAjustes, modifier: Modifier = Modifier, soltarFoco: () -> Unit = {}) {
    Column(modifier.fillMaxSize().background(AioColores.Fondo)) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Column(Modifier.fillMaxSize()) {
                Cabecera(nav, soltarFoco)
                Row(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 64.n), horizontalArrangement = Arrangement.spacedBy(40.n)) {
                    Indice(nav, Modifier.width(250.n).fillMaxHeight())
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        if (nav.buscando) Resultados(nav) else Column(Modifier.fillMaxSize()) { Migas(nav); Box(Modifier.weight(1f)) { Lista(nav) } }
                        // lo último se desvanece hacia abajo
                        val fondo = AioColores.Fondo
                        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(60.n).drawBehind { drawRect(Brush.verticalGradient(listOf(fondo.copy(alpha = 0f), fondo))) })
                    }
                    Ayuda(nav, Modifier.padding(top = 24.n).width(560.n))
                }
            }
            if (nav.indiceAbierto) IndiceCompleto(nav) else if (nav.desplegable != null) Desplegable(nav) else if (nav.paneles.isNotEmpty()) Panel(nav, soltarFoco)
        }
        Barra(nav)
    }
}

/** La barra de abajo (aparte: cambia con cada movimiento y lo demás no). */
@Composable
private fun Barra(nav: NavegacionAjustes) = BarraBotones(
    pistasDe(nav, com.aio.shell.conTeclas()), linea = true,
)

/** Lo que dice la barra de abajo según lo enfocado. */
internal fun pistasDe(nav: NavegacionAjustes, teclado: Boolean = false): List<Pista> {
    fun de(f: FilaCineAjuste?): List<Pista> = buildList {
        val cambia = when (f) {
            is FilaOpciones -> !f.desplegable
            is FilaBarra -> true
            is FilaInterruptor -> true
            else -> false
        }
        if (f?.activa == false) return@buildList
        if (cambia) add(Pista("← →", "Cambiar valor", destacada = true))
        if (f is FilaElemento) {
            if (f.abierta != null) add(Pista("← →", if (f.abierta) "Cerrar" else "Ver lo que tiene", destacada = true))
            add(Pista("A", if (f.encendido) "Apagar" else "Encender"))
            if (f.movible) add(if (teclado) Pista("Alt ↑ ↓", "Mover") else Pista("Mantener A", "Mover"))
            if (f.conOpciones) add(Pista("X", "Opciones"))
            return@buildList
        }
        val a = when (f) {
            is FilaInterruptor -> if (f.valor) "Apagar" else "Encender"
            is FilaOpciones, is FilaVarias -> "Ver opciones"
            is FilaBarra -> null
            is FilaMarca -> if (f.unica) "Elegir" else if (f.marcada) "Desmarcar" else "Marcar"
            is FilaTexto, is FilaCampo -> "Escribir"
            is FilaMando -> if (f.hacer != null) "Cambiar" else null
            is FilaBoton -> f.boton.trimEnd('…', '.').ifEmpty { "Elegir" }.takeIf { it.length <= 16 } ?: "Elegir"
            is FilaPanel, is FilaIr -> "Abrir"
            is FilaElemento, is FilaDato, null -> null
        }
        if (a != null) add(Pista("A", a))
    }
    val subir = Pista("↑ ↓", "Subir y bajar")
    return when {
        nav.indiceAbierto -> listOf(Pista("↑ ↓ ← →", "Moverse"), Pista("LB · RB", "Sección"), Pista("A", "Ir ahí"), Pista("B", "Cerrar el índice"))
        nav.llevando != null -> listOf(Pista("↑ ↓", "Mover", destacada = true), Pista(if (teclado) "Enter" else "A", "Suelta para dejarlo aquí"), Pista("B", "Regresarlo a su lugar"))
        nav.buscando -> listOf(Pista("↑ ↓", "Resultados"), Pista("A", if (nav.resultado < 0) "Escribir" else "Ir al ajuste"), Pista("Y", "Escribir"), Pista("B", "Cerrar la búsqueda"))
        nav.paneles.isNotEmpty() -> listOf(subir) + de(nav.focoDelPanel()) + Pista("B", "Regresar")
        else -> listOf(subir) + de(nav.enfocada?.fila) + Pista("LT · RT", "Apartado") + Pista("Vista", "Índice") + Pista("B", "Salir")
    }
}

// ───────────── Arriba ─────────────

@Composable
private fun Cabecera(nav: NavegacionAjustes, soltarFoco: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(112.n).padding(horizontal = 64.n),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
    ) {
        Texto("Configuración", titulo(46.ns), sinCorte = true)
        CajaBuscar(nav, soltarFoco)
    }
}

/** La caja del buscador: un clic o Y empiezan a escribir en ella (con el control, con el teclado en pantalla). */
@Composable
private fun CajaBuscar(nav: NavegacionAjustes, soltarFoco: () -> Unit) {
    val forma = RoundedCornerShape(28.n)
    val enCaja = nav.buscando && nav.resultado < 0
    Row(
        Modifier.medida("caja", "buscar").width(460.n).height(56.n).clip(forma).background(if (enCaja) ColoresAjustes.foco else ColoresAjustes.Caja)
            .let { if (enCaja) it.border(1.5.dp, ColoresAjustes.acento, forma) else it }
            .clic { nav.abrirBusquedaOEscribir() }.padding(horizontal = 22.n),
        horizontalArrangement = Arrangement.spacedBy(12.n), verticalAlignment = Alignment.CenterVertically,
    ) {
        AioIcono(AioIconos.Buscar, ColoresAjustes.Detalle, 22.n)
        if (!nav.buscando) {
            Texto("Buscar", texto(19.ns, color = ColoresAjustes.Detalle), sinCorte = true)
            GlifoBoton("Y")
        } else CampoBuscar(nav, soltarFoco, Modifier.weight(1f))
    }
}

private fun NavegacionAjustes.abrirBusquedaOEscribir() { if (!buscando) abrirBusqueda() else { resultado = -1; escribir() } }

@Composable
private fun CampoBuscar(nav: NavegacionAjustes, soltarFoco: () -> Unit, modifier: Modifier) {
    val teclado = LocalTeclado.current
    val despachador = LocalDespachador.current
    val pedir = remember { FocusRequester() }
    fun aResultados() {
        soltarFoco()
        if (nav.resultados.isNotEmpty()) nav.resultado = 0
    }
    val campo = rememberCampoTeclado(nav.consulta, { nav.consulta = it; nav.resultado = -1 }, "Buscar", alListo = ::aResultados)
    LaunchedEffect(nav.pedirEscribir) {
        nav.resultado = -1
        runCatching { pedir.requestFocus() }
        if (despachador?.aparato == Aparato.Control) teclado?.abrir(campo)
    }
    Box(modifier, contentAlignment = Alignment.CenterStart) {
        Texto(
            nav.consulta.ifEmpty { "Nombre de un ajuste o una palabra" },
            texto(19.ns, color = if (nav.consulta.isEmpty()) ColoresAjustes.Tenue else AioColores.Texto), lineas = 1,
        )
        BasicTextField(
            value = campo.valorCampo, onValueChange = campo::alCambiarCampo, singleLine = true,
            textStyle = texto(19.ns, color = Color.Transparent), cursorBrush = SolidColor(AioColores.Texto),
            modifier = Modifier.fillMaxWidth().marcarCampoDeTexto(escSigue = true).then(campo.modificador).focusRequester(pedir)
                .onPreviewKeyEvent { ev ->
                    if (ev.type != KeyEventType.KeyDown) false
                    else when (ev.key) {
                        Key.Enter, Key.NumPadEnter, Key.DirectionDown -> { aResultados(); true }
                        else -> false
                    }
                },
        )
    }
}

// ───────────── El índice ─────────────

/** Las secciones y, debajo de la que estás viendo, sus apartados. Siempre a la vista: un clic salta a cualquiera. */
@Composable
private fun Indice(nav: NavegacionAjustes, modifier: Modifier) {
    val actual = nav.apartado.seccionDeAjustes
    fun ir(hacer: () -> Unit) { if (nav.buscando) nav.cerrarBusqueda(); hacer() }
    Column(modifier.padding(top = 24.n), verticalArrangement = Arrangement.spacedBy(16.n)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.n), verticalAlignment = Alignment.CenterVertically) {
            BotonesDe("LB · RB")
            Texto("saltar de sección", texto(15.ns, color = ColoresAjustes.Detalle), sinCorte = true)
        }
        for (g in nav.grupos) {
            val si = g == actual
            Row(
                Modifier.fillMaxWidth().clic { ir { nav.irASeccion(g) } },
                horizontalArrangement = Arrangement.spacedBy(12.n), verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(if (si) 18.n else 8.n, 8.n).clip(RoundedCornerShape(4.n)).background(if (si) ColoresAjustes.acento else ColoresAjustes.Riel))
                Texto(g.nombre, texto(18.ns, if (si) FontWeight.Bold else FontWeight.Normal, if (si) Color.White else ColoresAjustes.Tenue), sinCorte = true)
            }
            val apartados = if (si) nav.lugaresDe(g).filter { !it.esGrupo } else emptyList()
            if (apartados.size > 1) Column(Modifier.padding(start = 9.n)) {
                for (a in apartados) {
                    val aqui = a.clave.pagina == nav.apartado
                    val riel = if (aqui) ColoresAjustes.acento else ColoresAjustes.Riel
                    Texto(
                        a.nombre, texto(15.ns, if (aqui) FontWeight.SemiBold else FontWeight.Normal, if (aqui) Color.White else ColoresAjustes.Detalle), lineas = 1,
                        modifier = Modifier.medida("caja", "apartado").fillMaxWidth().clic { ir { nav.irALugar(a) } }
                            .drawBehind { drawRect(riel, size = Size((if (aqui) 3 else 1) * density, size.height)) }.padding(start = 20.n, top = 5.n, bottom = 5.n),
                    )
                }
            }
        }
    }
}

/** «Juegos › Descargas de otras fuentes › Notificación», siempre arriba de la lista: dónde estás. Un clic abre el índice. */
@Composable
private fun Migas(nav: NavegacionAjustes) {
    val (va, de) = nav.lugarEnApartado
    Row(
        Modifier.medida("caja", "migas").fillMaxWidth().padding(top = 14.n, bottom = 6.n).height(48.n).clip(RoundedCornerShape(14.n)).background(ColoresAjustes.Panel)
            .clic { nav.abrirIndice() }.padding(horizontal = 24.n),
        horizontalArrangement = Arrangement.spacedBy(10.n), verticalAlignment = Alignment.CenterVertically,
    ) {
        AioIcono(nav.apartado.seccionDeAjustes.icono(), ColoresAjustes.acento, 20.n)
        val partes = listOfNotNull(nav.apartado.seccionDeAjustes.nombre, nav.apartado.nombreDeApartado, nav.grupoDelApartado)
        Texto(
            androidx.compose.ui.text.buildAnnotatedString {
                partes.forEachIndexed { i, p ->
                    if (i > 0) { pushStyle(androidx.compose.ui.text.SpanStyle(ColoresAjustes.Tenue)); append("  ›  "); pop() }
                    pushStyle(androidx.compose.ui.text.SpanStyle(if (i == partes.lastIndex) Color.White else ColoresAjustes.Detalle, fontWeight = if (i == partes.lastIndex) FontWeight.Bold else FontWeight.Normal)); append(p); pop()
                }
            },
            texto(17.ns), Modifier.weight(1f), lineas = 1,
        )
        if (va > 0) Texto("$va de $de", texto(15.ns, color = ColoresAjustes.Tenue), sinCorte = true)
        GlifoBoton("Vista")
    }
}

/** El índice completo: a la izquierda las secciones y a la derecha sus apartados con sus grupos; A (o un clic) salta ahí. */
@Composable
private fun IndiceCompleto(nav: NavegacionAjustes) {
    val g = nav.indiceSeccion
    val lugares = nav.lugaresDe(g)
    Box(Modifier.fillMaxSize().background(AioColores.Fondo.copy(alpha = 0.82f)).clic { nav.cerrarIndice() }, contentAlignment = Alignment.Center) {
        Column(
            Modifier.medida("caja", "indice").width(1180.n).padding(vertical = 30.n).clip(RoundedCornerShape(28.n)).background(ColoresAjustes.Panel)
                .border(1.dp, Color(0xFF232A3C), RoundedCornerShape(28.n)).clic {}.padding(34.n),
            verticalArrangement = Arrangement.spacedBy(16.n),
        ) {
            Texto("Ir a…", titulo(28.ns), sinCorte = true)
            Row(Modifier.weight(1f, fill = false), horizontalArrangement = Arrangement.spacedBy(28.n)) {
                Column(Modifier.width(400.n), verticalArrangement = Arrangement.spacedBy(4.n)) {
                    for (s in nav.grupos) {
                        val elegida = s == g
                        RenglonIndice(elegida && nav.indiceLugar < 0, { nav.verEnIndice(s) }, resaltado = elegida) {
                            AioIcono(s.icono(), if (elegida) ColoresAjustes.acento else ColoresAjustes.Detalle, 22.n)
                            Texto(s.nombre, texto(20.ns, if (elegida) FontWeight.Bold else FontWeight.Normal, if (elegida) Color.White else ColoresAjustes.Valor), Modifier.weight(1f), lineas = 1)
                            if (elegida) Texto("›", texto(20.ns, color = ColoresAjustes.Detalle), sinCorte = true)
                        }
                    }
                }
                val estado = rememberLazyListState()
                LaunchedEffect(g, nav.indiceLugar) { if (nav.indiceLugar <= 3) estado.requestScrollToItem(0) else estado.animateScrollToItem((nav.indiceLugar - 5).coerceAtLeast(0)) }
                LazyColumn(Modifier.weight(1f).height(660.n).arrastrarConDedo(estado, Orientation.Vertical), estado) {
                    itemsIndexed(lugares) { i, l ->
                        RenglonIndice(i == nav.indiceLugar, { nav.irALugar(l) }, sangria = l.esGrupo) {
                            Texto(l.nombre, if (l.esGrupo) texto(17.ns, color = ColoresAjustes.Ayuda) else texto(20.ns, FontWeight.SemiBold), Modifier.weight(1f), lineas = 1)
                            Texto(if (l.ajustes == 1) "1 ajuste" else "${l.ajustes} ajustes", texto(14.ns, color = ColoresAjustes.Tenue), sinCorte = true)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RenglonIndice(enfocado: Boolean, alTocar: () -> Unit, resaltado: Boolean = false, sangria: Boolean = false, contenido: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    val forma = RoundedCornerShape(14.n)
    Row(
        Modifier.padding(start = if (sangria) 26.n else 0.n).fillMaxWidth().height(if (sangria) 46.n else 56.n).clip(forma).background(if (enfocado) ColoresAjustes.foco else if (resaltado) ColoresAjustes.Caja else Color.Transparent)
            .let { if (enfocado) it.border(1.5.dp, ColoresAjustes.acento, forma) else it }.clic(alTocar).padding(horizontal = 18.n),
        horizontalArrangement = Arrangement.spacedBy(14.n), verticalAlignment = Alignment.CenterVertically, content = contenido,
    )
}

// ───────────── La lista ─────────────

@Composable
private fun Lista(nav: NavegacionAjustes) {
    val estado = rememberLazyListState()
    val elementos = nav.elementos
    SeguirEnfoque(nav, estado)
    val arrastre = remember { Arrastre() }
    AlSostenerA(nav)
    SeguirArrastre(nav, estado, arrastre)
    val moviendo = nav.llevando != null || nav.acomodando != null
    // al moverla con el dedo o la rueda, el índice y las migas dicen lo que se está viendo aunque el enfoque siga atrás
    LaunchedEffect(estado) {
        androidx.compose.runtime.snapshotFlow {
            val v = estado.layoutInfo.visibleItemsInfo
            if (v.isEmpty() || v.any { it.key == nav.claveEnfocada }) null else v.firstOrNull { it.offset + it.size > 60 }?.index
        }.collect { i -> nav.paginaALaVista = i?.let { nav.elementos.getOrNull(it)?.pagina } }
    }
    LazyColumn(state = estado, modifier = Modifier.fillMaxSize().arrastrarFilas(nav, estado, arrastre).arrastrarConDedo(estado, Orientation.Vertical), contentPadding = PaddingValues(bottom = 90.n)) {
        items(elementos, key = { it.llave }, contentType = { it.javaClass }) { e ->
            when (e) {
                is ElementoLista.Titulo -> TituloApartado(e)
                is ElementoLista.Grupo -> Texto(e.nombre, texto(18.ns, FontWeight.SemiBold, ColoresAjustes.acento), Modifier.padding(start = 24.n, top = 18.n, bottom = 4.n), lineas = 1)
                is ElementoLista.Fila -> {
                    val enfocada by remember(e.clave) { derivedStateOf { nav.claveEnfocada == e.clave } }
                    LaunchedEffect(e.pagina) { nav.marcarVisto(e.pagina) }
                    val levantada = nav.llevando?.clave == e.clave
                    val flota = levantada && nav.llevando?.mouse == true
                    // las que se hacen a un lado se deslizan; la que lleva el mouse lo sigue
                    val lugar = if (moviendo && !flota) Modifier.animateItem(fadeInSpec = null, placementSpec = tween(150), fadeOutSpec = null) else Modifier
                    val ancla = if (enfocada && (e.fila as? FilaOpciones)?.desplegable == true) Modifier.onGloballyPositioned { nav.anclaDesplegable = it.boundsInWindow() } else Modifier
                    if (levantada) FilaLevantada(e, lugar, if (flota) arrastre else null, estado)
                    else FilaAjusteN(
                        e.fila, enfocada, lugar.then(ancla), resaltada = nav.resaltado == e.clave,
                        alOpciones = { nav.enfocar(e.clave); nav.abrirPanel(e.fila.clave) },
                        alTocar = { nav.enfocar(e.clave); nav.elegir(e.fila) },
                        alCambiar = { d -> nav.enfocar(e.clave); nav.cambiarValor(e.fila, d) },
                        alPoner = { v -> nav.enfocar(e.clave); (e.fila as? FilaBarra)?.let { if (v != it.valor) it.cambiar(v) } },
                    )
                }
            }
        }
    }
}

/** El título de un apartado: su nombre en grande, de qué sección es y una raya que lo separa del anterior. */
@Composable
private fun TituloApartado(e: ElementoLista.Titulo) {
    val raya = ColoresAjustes.Riel
    Column(Modifier.fillMaxWidth().padding(start = 24.n, end = 24.n, top = if (e.primera) 12.n else 30.n, bottom = 6.n).let { m -> if (e.primera) m else m.drawBehind { drawRect(raya.copy(alpha = 0.6f), size = Size(size.width, 1.dp.toPx())) }.padding(top = 18.n) }) {
        Texto(e.seccion.nombre.uppercase(), etiqueta(), lineas = 1)
        Texto(e.nombre, titulo(25.ns), lineas = 1)
    }
}

/**
 * La lista acompaña al enfoque: al moverse, se corre lo justo para dejar dos filas de margen; al saltar (por nombre, de
 * sección o de apartado) pone arriba el título del apartado o, si el ajuste queda más abajo, el ajuste a un tercio.
 */
@Composable
private fun SeguirEnfoque(nav: NavegacionAjustes, estado: LazyListState) {
    var salto by remember { mutableIntStateOf(-1) }
    /** A dónde se saltó: mientras el enfoque siga ahí, los apartados que van llegando arriba no lo sacan de la vista. */
    var claveSalto by remember { mutableStateOf<ClaveAjuste?>(null) }
    val cuando = remember { LongArray(1) }
    val clave = nav.enfocada?.clave
    val cuantos = nav.elementos.size
    LaunchedEffect(clave, nav.saltos, nav.llevando?.hasta, if (clave == claveSalto) cuantos else 0) {
        clave ?: return@LaunchedEffect
        val elementos = nav.elementos
        val i = elementos.indexOfFirst { it is ElementoLista.Fila && it.clave == clave }
        if (i < 0) return@LaunchedEffect
        val seFue = clave == claveSalto && System.nanoTime() - cuando[0] < 2_000_000_000L && nav.llevando == null && estado.layoutInfo.visibleItemsInfo.none { it.key == clave }
        if (salto != nav.saltos || seFue) {
            if (salto != nav.saltos) cuando[0] = System.nanoTime()
            salto = nav.saltos
            claveSalto = clave
            val inicio = elementos.indexOfFirst { it.pagina == clave.pagina }.coerceAtLeast(0)
            // hasta 6 filas más abajo, el ajuste y el título de su apartado se ven juntos
            if (i - inicio <= 7) estado.requestScrollToItem(inicio) else estado.requestScrollToItem((i - 4).coerceAtLeast(0))
            return@LaunchedEffect
        }
        if (clave == claveSalto && nav.llevando == null) return@LaunchedEffect
        claveSalto = null
        // con el mouse, la lista solo se mueve cerca de las orillas
        if (nav.llevando?.mouse == true) return@LaunchedEffect
        val info = estado.layoutInfo
        val visible = info.visibleItemsInfo.firstOrNull { it.index == i }
        if (visible == null) { estado.requestScrollToItem((i - 4).coerceAtLeast(0)); return@LaunchedEffect }
        val margen = (visible.size * 1.9f)
        val abajo = info.viewportEndOffset - info.afterContentPadding
        val corre = when {
            visible.offset < margen -> visible.offset - margen
            visible.offset + visible.size > abajo - margen * 0.55f -> visible.offset + visible.size - (abajo - margen * 0.55f)
            else -> 0f
        }
        if (corre != 0f) estado.animateScrollBy(corre, tween(130))
    }
}

/** El valor de una fila, como texto (para el buscador y las listas). */
internal fun valorDe(f: FilaCineAjuste): String = when (f) {
    is FilaInterruptor -> if (f.valor) "Encendido" else "Apagado"
    is FilaElemento -> f.valor.ifEmpty { if (f.encendido) "Encendido" else "Apagado" }
    is FilaOpciones -> f.opciones.getOrNull(f.elegida) ?: "—"
    is FilaVarias -> f.resumen
    is FilaBarra -> "${f.valor}"
    is FilaBoton -> f.boton
    is FilaTexto -> if (f.valor.isEmpty()) "Sin definir" else if (f.secreto) "••••" + f.valor.takeLast(4) else f.valor
    is FilaDato -> f.valor
    is FilaPanel -> f.valor
    is FilaMarca -> f.valor
    is FilaMando -> f.accion
    is FilaIr, is FilaCampo -> ""
}

/**
 * Una fila de 78 (radio 16): el nombre a la izquierda y su valor a la derecha. La enfocada lleva el fondo y el borde del color
 * principal y, debajo del nombre, su explicación en una línea. En un panel ([enPanel]) la explicación siempre se ve.
 */
@Composable
internal fun FilaAjusteN(
    f: FilaCineAjuste,
    enfocada: Boolean,
    modifier: Modifier = Modifier,
    resaltada: Boolean = false,
    enPanel: Boolean = false,
    subtitulo: String? = null,
    alTocar: () -> Unit = {},
    alCambiar: (Int) -> Unit = {},
    alPoner: (Int) -> Unit = {},
    alOpciones: () -> Unit = {},
    derecha: (@Composable () -> Unit)? = null,
) {
    val elemento = f as? FilaElemento
    val forma = RoundedCornerShape(16.n)
    val acento = ColoresAjustes.acento
    val fondo = when { enfocada -> ColoresAjustes.foco; resaltada -> acento.copy(alpha = 0.22f); else -> Color.Transparent }
    Row(
        modifier.medida("caja", "fila").fillMaxWidth().heightIn(min = 78.n).clip(forma).background(fondo)
            .let { if (enfocada) it.border(1.5.dp, acento, forma) else it }
            .clic(alTocar).let { if (f.activa) it else it.alpha(0.42f) }.padding(horizontal = 24.n, vertical = 6.n),
        horizontalArrangement = Arrangement.spacedBy(20.n), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (elemento != null) {
            if (elemento.nivel > 0) Box(Modifier.width((elemento.nivel * 34 - 20).n))
            if (elemento.movible) AioIcono(AioIconos.Arrastrar, if (enfocada) ColoresAjustes.Valor else ColoresAjustes.Riel, 22.n)
            if (elemento.abierta != null) Texto(
                if (elemento.abierta) "▾" else "▸", texto(24.ns, FontWeight.Bold, ColoresAjustes.Detalle).copy(textAlign = TextAlign.Center),
                Modifier.width(30.n).clic { elemento.abrir?.invoke(!elemento.abierta) }, sinCorte = true,
            )
        }
        if (enPanel && f.icono != null) AioIcono(f.icono!!, ColoresAjustes.Detalle, 24.n)
        Column(Modifier.weight(1f)) {
            Texto(f.titulo, tituloFila(), lineas = if (enPanel) 2 else 1)
            val debajo = subtitulo ?: f.explicacion.takeIf { it.isNotEmpty() && (enPanel || enfocada || elemento?.bloque != null) }
            if (debajo != null) Texto(debajo, texto(15.ns, color = ColoresAjustes.Detalle), lineas = if (enPanel) 4 else 1)
        }
        if (derecha != null) derecha() else ValorFila(f, alCambiar, alPoner)
        // con el mouse; con el control es X
        if (elemento?.conOpciones == true) Texto("···", texto(22.ns, FontWeight.Bold, ColoresAjustes.Detalle), Modifier.medida("caja", "opciones").clic(alOpciones).padding(horizontal = 6.n, vertical = 8.n), sinCorte = true)
    }
}

@Composable
private fun ValorFila(f: FilaCineAjuste, alCambiar: (Int) -> Unit, alPoner: (Int) -> Unit) {
    when (f) {
        is FilaInterruptor -> InterruptorN(f.valor)
        is FilaElemento -> {
            if (f.valor.isNotEmpty()) Texto(f.valor, texto(17.ns, color = ColoresAjustes.Detalle), sinCorte = true)
            InterruptorN(f.encendido, f.parcial)
        }
        is FilaOpciones -> if (f.desplegable) ValorDesplegable(f.opciones.getOrNull(f.elegida) ?: "—") else Selector(f.opciones.getOrNull(f.elegida) ?: "—", alCambiar)
        is FilaBarra -> BarraN(f, alCambiar, alPoner)
        is FilaMarca -> {
            if (f.valor.isNotEmpty()) ValorTexto(f.valor)
            Marca(f.marcada, f.unica)
        }
        is FilaMando -> Row(horizontalArrangement = Arrangement.spacedBy(14.n), verticalAlignment = Alignment.CenterVertically) {
            if (f.accion.isNotEmpty()) ValorTexto(f.accion)
            BotonesDe(f.botones, comoTecla = false)
        }
        is FilaDato -> if (f.valor.isNotEmpty()) ValorTexto(f.valor)
        is FilaPanel -> ValorTexto(f.valor, f.tono, flecha = true)
        is FilaBoton -> if (f.boton.isNotEmpty()) ValorTexto(f.boton, flecha = f.confirmar != null)
        is FilaTexto, is FilaVarias, is FilaIr -> ValorTexto(valorDe(f), flecha = true)
        is FilaCampo -> {}
    }
}

@Composable
private fun ValorTexto(t: String, tono: TonoFila = TonoFila.Normal, flecha: Boolean = false) {
    val color = when (tono) {
        TonoFila.Normal -> ColoresAjustes.Valor
        TonoFila.Bien -> AioColores.Verde
        TonoFila.Mal -> Color(0xFFFF6B6B)
        TonoFila.Aviso -> AioColores.Naranja
    }
    Row(horizontalArrangement = Arrangement.spacedBy(14.n), verticalAlignment = Alignment.CenterVertically) {
        if (t.isNotEmpty()) Texto(t, texto(20.ns, FontWeight.SemiBold, color).copy(textAlign = TextAlign.End), Modifier.widthIn(max = 420.n), lineas = 1)
        if (flecha) Texto("›", texto(20.ns, FontWeight.SemiBold, ColoresAjustes.Valor.copy(alpha = 0.7f)), sinCorte = true)
    }
}

/** La caja de un menú desplegable: el valor y su flecha hacia abajo. */
@Composable
private fun ValorDesplegable(valor: String) {
    val forma = RoundedCornerShape(12.n)
    Row(
        Modifier.medida("caja", "desplegable").widthIn(min = 200.n, max = 420.n).clip(forma).background(ColoresAjustes.Caja).border(1.dp, ColoresAjustes.Riel, forma).padding(horizontal = 18.n, vertical = 10.n),
        horizontalArrangement = Arrangement.spacedBy(14.n), verticalAlignment = Alignment.CenterVertically,
    ) {
        Texto(valor, texto(20.ns, FontWeight.SemiBold, ColoresAjustes.Valor), Modifier.weight(1f, fill = false).widthIn(min = 130.n), lineas = 1)
        Texto("▾", texto(18.ns, FontWeight.Bold, ColoresAjustes.Detalle), sinCorte = true)
    }
}

/**
 * El menú de una fila desplegable: pegado a ella, del lado del valor, con seis o siete opciones a la vista (las demás, bajando).
 * Si abajo no cabe se abre hacia arriba. Los botones son los de un panel; un clic afuera lo cierra.
 */
@Composable
private fun Desplegable(nav: NavegacionAjustes) {
    val panel = nav.paneles.last()
    val grupos = nav.gruposDelPanel()
    val opciones = grupos.flatMap { it.filas }.filterIsInstance<FilaMarca>()
    val foco = nav.focoDelPanel(grupos)
    val i = opciones.indexOfFirst { it.clave == foco?.clave }.coerceAtLeast(0)
    var origen by remember { mutableStateOf(Offset.Zero) }
    val d = LocalDensity.current
    // solo se tapa lo necesario: lo de atrás se sigue viendo
    BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { origen = it.positionInWindow() }.clic { nav.cerrarPanel() }) {
        // con más de siete, la última se ve a medias: hay más abajo
        val alto = (if (opciones.size <= 7) 56 * opciones.size + 16 else 56 * 6 + 36).n
        val ancho = 440.n
        val fila = nav.anclaDesplegable.translate(-origen)
        val (abajo, arriba, derecha) = with(d) { Triple(fila.bottom.toDp() + 6.n, fila.top.toDp() - 6.n - alto, fila.right.toDp()) }
        val y = (if (abajo + alto <= maxHeight - 12.n || arriba < 0.dp) abajo else arriba).coerceIn(0.dp, (maxHeight - alto).coerceAtLeast(0.dp))
        val forma = RoundedCornerShape(18.n)
        val estado = rememberLazyListState((i - 3).coerceAtLeast(0))
        LaunchedEffect(i) {
            val x = estado.layoutInfo.visibleItemsInfo.firstOrNull { it.index == i }
            val info = estado.layoutInfo
            when {
                info.visibleItemsInfo.isEmpty() -> Unit
                x == null -> estado.requestScrollToItem((i - 3).coerceAtLeast(0))
                x.offset < 0 -> estado.scrollToItem(i)
                x.offset + x.size > info.viewportEndOffset - info.afterContentPadding -> estado.scrollBy((x.offset + x.size - info.viewportEndOffset + info.afterContentPadding).toFloat())
            }
        }
        LazyColumn(
            state = estado, contentPadding = PaddingValues(8.n),
            modifier = Modifier.offset(derecha - ancho - 12.n, y).size(ancho, alto).medida("caja", "menuDesplegable")
                .shadow(24.n, forma).clip(forma).background(ColoresAjustes.Panel).border(1.5.dp, ColoresAjustes.Riel, forma).clic {}.arrastrarConDedo(estado, Orientation.Vertical),
        ) {
            itemsIndexed(opciones, key = { _, o -> o.clave }) { n, o ->
                val enfocada = n == i
                val f = RoundedCornerShape(12.n)
                Row(
                    Modifier.fillMaxWidth().height(56.n).clip(f).background(if (enfocada) ColoresAjustes.foco else Color.Transparent)
                        .let { if (enfocada) it.border(1.5.dp, ColoresAjustes.acento, f) else it }.clic { panel.foco = o.clave; nav.elegir(o) }.padding(horizontal = 18.n),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.n),
                ) {
                    Texto(o.titulo, texto(20.ns, if (o.marcada) FontWeight.Bold else FontWeight.Normal, ColoresAjustes.Valor), Modifier.weight(1f), lineas = 1)
                    if (o.marcada) AioIcono(AioIconos.Palomita, ColoresAjustes.acento, 22.n)
                }
            }
        }
    }
}

/** «‹ Morado ›». */
@Composable
private fun Selector(valor: String, alCambiar: (Int) -> Unit) {
    val estilo = texto(20.ns, FontWeight.SemiBold, ColoresAjustes.Valor)
    val suave = estilo.copy(color = ColoresAjustes.Valor.copy(alpha = 0.7f))
    Row(Modifier.medida("caja", "selector"), verticalAlignment = Alignment.CenterVertically) {
        Texto("‹", suave, Modifier.clic { alCambiar(-1) }.padding(horizontal = 14.n, vertical = 8.n), sinCorte = true)
        Texto(valor, estilo.copy(textAlign = TextAlign.Center), Modifier.widthIn(min = 110.n, max = 380.n), lineas = 1)
        Texto("›", suave, Modifier.clic { alCambiar(1) }.padding(horizontal = 14.n, vertical = 8.n), sinCorte = true)
    }
}

/** La barra de 240 × 8 entre ‹ ›, y el número. Un clic o arrastrar ponen el valor. */
@Composable
private fun BarraN(f: FilaBarra, alCambiar: (Int) -> Unit, alPoner: (Int) -> Unit) {
    val poner by rememberUpdatedState(alPoner)
    val fila by rememberUpdatedState(f)
    val suave = texto(16.ns, color = AioColores.Texto.copy(alpha = 0.6f))
    val parte = ((f.valor - f.minimo).toFloat() / (f.maximo - f.minimo).coerceAtLeast(1)).coerceIn(0f, 1f)
    Row(Modifier.medida("caja", "barra"), verticalAlignment = Alignment.CenterVertically) {
        Texto("‹", suave, Modifier.clic { alCambiar(-1) }.padding(horizontal = 14.n, vertical = 8.n), sinCorte = true)
        Box(
            Modifier.width(240.n).height(32.n).pointerInput(Unit) {
                fun poner(x: Float) {
                    val g = fila
                    val pasos = ((x / size.width).coerceIn(0f, 1f) * (g.maximo - g.minimo) / g.paso).roundToInt()
                    poner((g.minimo + pasos * g.paso).coerceAtMost(g.maximo))
                }
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent()
                        val c = ev.changes.first()
                        if (c.pressed && fila.activa) { poner(c.position.x); c.consume() }
                        // al soltar tampoco cuenta como un clic en la fila
                        else if (c.previousPressed) c.consume()
                    }
                }
            },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(Modifier.fillMaxWidth().height(8.n).clip(RoundedCornerShape(4.n)).background(ColoresAjustes.Riel)) {
                Box(Modifier.fillMaxWidth(parte).height(8.n).clip(RoundedCornerShape(4.n)).background(Color.White))
            }
        }
        Texto("›", suave, Modifier.clic { alCambiar(1) }.padding(horizontal = 14.n, vertical = 8.n), sinCorte = true)
        Texto("${f.valor}", texto(20.ns, FontWeight.SemiBold).copy(textAlign = TextAlign.End), Modifier.width(40.n), sinCorte = true)
    }
}

/** El interruptor de 64 × 36: encendido, del color principal con la bolita blanca a la derecha. */
@Composable
internal fun InterruptorN(si: Boolean, parcial: Boolean = false) {
    Box(Modifier.medida("caja", "interruptor").size(64.n, 36.n).clip(RoundedCornerShape(18.n)).background(if (si) ColoresAjustes.acento else if (parcial) ColoresAjustes.acento.copy(alpha = 0.45f) else ColoresAjustes.Apagado)) {
        Box(Modifier.offset(x = if (si) 32.n else if (parcial) 18.n else 4.n, y = 4.n).size(28.n).clip(CircleShape).background(if (si || parcial) Color.White else ColoresAjustes.Bolita))
    }
}

@Composable
private fun Marca(si: Boolean, redonda: Boolean) {
    val forma = if (redonda) CircleShape else RoundedCornerShape(8.n)
    Box(
        Modifier.size(30.n).clip(forma).background(if (si) ColoresAjustes.acento else Color.Transparent).let { if (si) it else it.border(1.5.dp, ColoresAjustes.Riel, forma) },
        contentAlignment = Alignment.Center,
    ) { if (si) AioIcono(AioIconos.Palomita, Color.White, 20.n) }
}

// ───────────── La ayuda ─────────────

/** El panel de la derecha: el nombre del ajuste enfocado (o del resultado), su explicación completa y su vista previa. */
@Composable
private fun Ayuda(nav: NavegacionAjustes, modifier: Modifier) {
    val r = if (nav.buscando) nav.resultados.getOrNull(nav.resultado.coerceAtLeast(0)) else null
    val e = if (nav.buscando) r?.fila else nav.enfocada
    Column(modifier.clip(RoundedCornerShape(28.n)).background(ColoresAjustes.Panel).padding(36.n), verticalArrangement = Arrangement.spacedBy(22.n)) {
        Texto(if (nav.buscando) "BUSCAR EN CONFIGURACIÓN" else "AYUDA DEL AJUSTE", etiqueta(), sinCorte = true)
        if (e == null) {
            Texto(r?.titulo ?: "Escribe qué quieres cambiar", titulo(28.ns), lineas = 2)
            Texto(
                if (r != null) "Lleva a este apartado de ${r.donde}." else "Por ejemplo: «color», «vibración», «subtítulos», «Lossless» o «respaldo». También encuentra apartados, como «Notificaciones».",
                textoAyuda(),
            )
            return@Column
        }
        Texto(e.fila.titulo, titulo(28.ns), lineas = 3)
        val f = e.fila
        val explicacion = f.explicacion.ifEmpty { explicacionCorta(f) }
        Texto(explicacion, textoAyuda())
        val opcion = (f as? FilaOpciones)?.let { o -> o.detalles.getOrNull(o.elegida)?.takeIf { it.isNotEmpty() }?.let { "${o.opciones[o.elegida]}: ${it.replaceFirstChar(Char::lowercase)}." } }
        if (opcion != null) Texto(opcion, textoAyuda().copy(color = AioColores.Texto))
        val contenido = nav.contenido(e.pagina)
        val vista = contenido?.vistas?.get(f.clave) ?: contenido?.vista
        if (vista != null) CajaVista { vista(null) }
        if (e.nota != null) Texto(e.nota, texto(16.ns, color = ColoresAjustes.Detalle, interlineado = 24.ns))
    }
}

private fun textoAyuda() = texto(19.ns, color = ColoresAjustes.Ayuda, interlineado = (19 * 1.5f * 0.75f).sp)

/** Lo que se dice de un ajuste sin explicación propia. */
private fun explicacionCorta(f: FilaCineAjuste): String = when (f) {
    is FilaInterruptor -> if (f.valor) "Está encendido." else "Está apagado."
    is FilaOpciones -> "Elige una de ${f.opciones.size} opciones."
    is FilaVarias -> "Puedes marcar varias."
    is FilaElemento -> if (f.abierta != null) "${f.valor} en el Inicio. Ábrela para elegir uno por uno, o enciéndela o apágala entera." else if (f.movible) "Se enciende, se apaga y se puede cambiar de lugar." else if (f.encendido) "Está encendido." else "Está apagado."
    is FilaBarra -> "De ${f.minimo} a ${f.maximo}."
    else -> "Se abre con el botón de elegir."
}

@Composable
internal fun CajaVista(modifier: Modifier = Modifier, contenido: @Composable () -> Unit) {
    Box(modifier.fillMaxWidth().height(200.n).clip(RoundedCornerShape(20.n)).background(AioColores.Fondo), contentAlignment = Alignment.Center) { contenido() }
}

// ───────────── Los resultados del buscador ─────────────

@Composable
private fun Resultados(nav: NavegacionAjustes) {
    val lista = nav.resultados
    val estado = rememberLazyListState()
    LaunchedEffect(nav.resultado, nav.consulta) { if (nav.resultado <= 0) estado.requestScrollToItem(0) else estado.animateScrollToItem((nav.resultado - 3).coerceAtLeast(0)) }
    Column(Modifier.fillMaxSize()) {
        val encabezado = when {
            nav.consulta.isBlank() -> "Resultados"
            lista.isEmpty() -> "Sin resultados"
            lista.size == 1 -> "1 resultado"
            else -> "${lista.size} resultados"
        }
        Texto(encabezado.uppercase(), etiqueta(), Modifier.padding(start = 24.n, top = 22.n, bottom = 8.n), sinCorte = true)
        if (lista.isEmpty()) Texto(
            if (nav.consulta.isBlank()) "Lo que encuentres sale aquí mientras escribes." else "No hay ningún ajuste con «${nav.consulta.trim()}».",
            texto(19.ns, color = ColoresAjustes.Detalle), Modifier.padding(horizontal = 24.n, vertical = 12.n),
        )
        LazyColumn(state = estado, modifier = Modifier.weight(1f).fillMaxWidth().arrastrarConDedo(estado, Orientation.Vertical), contentPadding = PaddingValues(bottom = 90.n)) {
            itemsIndexed(lista) { i, r ->
                val f = r.fila?.fila ?: FilaIr("apartado", r.titulo, "")
                FilaAjusteN(FilaDato(f.clave, r.titulo, r.donde), i == nav.resultado, subtitulo = r.donde, alTocar = { nav.ir(r) }) {
                    ValorTexto(if (r.fila == null) "Apartado" else valorDe(f), flecha = true)
                }
            }
        }
    }
}

// ───────────── Los paneles ─────────────

/** El panel abierto encima de la lista: título, explicación, lo suyo y sus filas. Un clic afuera lo cierra. */
@Composable
private fun Panel(nav: NavegacionAjustes, soltarFoco: () -> Unit) {
    val n = nav.paneles.lastIndex
    val panel = nav.paneles[n]
    val f = nav.filaDePanel(n)
    // la fila que lo abrió ya no existe (se quitó la fuente): se cierra
    LaunchedEffect(f == null) { if (f == null && nav.indice >= 0) nav.cerrarPanel() }
    f ?: return
    val grupos = nav.gruposDelPanel()
    val foco = nav.focoDelPanel(grupos)
    val contenido = nav.contenido(nav.claveEnfocada.pagina)
    val vista = if (n == 0 && f is FilaOpciones) contenido?.vistas?.get(f.clave) else null
    Box(Modifier.fillMaxSize().background(AioColores.Fondo.copy(alpha = 0.78f)).clic { soltarFoco(); nav.cerrarPanel() }, contentAlignment = Alignment.Center) {
        Column(
            Modifier.medida("caja", "panel").width(if (vista != null) 1240.n else 1000.n).padding(vertical = 40.n).clip(RoundedCornerShape(28.n)).background(ColoresAjustes.Panel)
                .border(1.dp, Color(0xFF232A3C), RoundedCornerShape(28.n)).clic {}.padding(36.n),
            verticalArrangement = Arrangement.spacedBy(18.n),
        ) {
            Texto(nav.paneles.indices.mapNotNull { nav.filaDePanel(it)?.titulo }.dropLast(1).joinToString(" › ").ifEmpty { nav.claveEnfocada.pagina.nombreDeApartado }.uppercase(), etiqueta(), lineas = 1)
            Texto(f.titulo, titulo(28.ns), lineas = 2)
            val explicacion = if (f is FilaBoton) f.confirmar.orEmpty() else f.explicacion
            if (explicacion.isNotEmpty()) Texto(explicacion, textoAyuda())
            (f as? FilaPanel)?.cuerpo?.invoke()
            Row(Modifier.weight(1f, fill = false), horizontalArrangement = Arrangement.spacedBy(28.n)) {
                ListaDePanel(nav, panel, grupos, foco, Modifier.weight(1f), soltarFoco)
                if (vista != null) CajaVista(Modifier.width(420.n)) { vista((foco?.clave)?.removePrefix("op:")?.toIntOrNull()) }
            }
            grupos.firstNotNullOfOrNull { it.nota }?.let { Texto(it, texto(16.ns, color = ColoresAjustes.Detalle, interlineado = 24.ns)) }
        }
    }
}

@Composable
private fun ListaDePanel(nav: NavegacionAjustes, panel: PanelAbierto, grupos: List<GrupoCineAjustes>, foco: FilaCineAjuste?, modifier: Modifier, soltarFoco: () -> Unit) {
    val estado = remember(panel) { LazyListState() }
    val piezas: List<Any> = buildList { for (g in grupos) { if (g.titulo.isNotEmpty() && grupos.size > 1) add(g.titulo); addAll(g.filas) } }
    val i = foco?.let { piezas.indexOf(it) } ?: -1
    LaunchedEffect(panel, i) {
        if (i < 0) return@LaunchedEffect
        val v = estado.layoutInfo.visibleItemsInfo
        val x = v.firstOrNull { it.index == i }
        val fin = estado.layoutInfo.viewportEndOffset
        when {
            v.isEmpty() || x == null -> estado.requestScrollToItem((i - 2).coerceAtLeast(0))
            x.offset < 0 -> estado.animateScrollBy(x.offset - x.size.toFloat(), tween(130))
            x.offset + x.size > fin -> estado.animateScrollBy((x.offset + x.size - fin) + x.size * 0.6f, tween(130))
        }
    }
    LazyColumn(modifier.arrastrarConDedo(estado, Orientation.Vertical), state = estado) {
        items(piezas, key = { (it as? FilaCineAjuste)?.clave ?: "grupo:$it" }) { p ->
            if (p !is FilaCineAjuste) { Texto((p as String).uppercase(), etiqueta(), Modifier.padding(start = 24.n, top = 16.n, bottom = 6.n), lineas = 1); return@items }
            val enfocada = p.clave == foco?.clave
            if (p is FilaCampo) FilaCampoN(nav, panel, p, enfocada, soltarFoco)
            else FilaAjusteN(
                p, enfocada, enPanel = true,
                alTocar = { soltarFoco(); panel.foco = p.clave; nav.elegir(p) },
                alCambiar = { d -> panel.foco = p.clave; nav.cambiarValor(p, d) },
                alPoner = { v -> panel.foco = p.clave; (p as? FilaBarra)?.let { if (v != it.valor) it.cambiar(v) } },
            )
        }
    }
}

/** La caja para escribir de un panel: A (o un clic) pone el cursor y, con el control, abre el teclado en pantalla. */
@Composable
private fun FilaCampoN(nav: NavegacionAjustes, panel: PanelAbierto, f: FilaCampo, enfocada: Boolean, soltarFoco: () -> Unit) {
    val pedir = remember { FocusRequester() }
    val alAbrir = remember { nav.pedirCampo }
    LaunchedEffect(nav.pedirCampo) { if (enfocada && nav.pedirCampo != alAbrir) runCatching { pedir.requestFocus() } }
    val forma = RoundedCornerShape(16.n)
    val acento = ColoresAjustes.acento
    Row(
        Modifier.medida("caja", "campo").fillMaxWidth().padding(bottom = 8.n).height(72.n).clip(forma).background(if (enfocada) ColoresAjustes.foco else AioColores.Fondo)
            .border(1.5.dp, if (enfocada) acento else ColoresAjustes.Riel, forma)
            .clic { panel.foco = f.clave; runCatching { pedir.requestFocus() } }.padding(horizontal = 24.n),
        horizontalArrangement = Arrangement.spacedBy(14.n), verticalAlignment = Alignment.CenterVertically,
    ) {
        val visto = if (f.contrasena) "•".repeat(f.valor.length) else if (f.secreto) "•".repeat((f.valor.length - 4).coerceAtLeast(0)) + f.valor.takeLast(4) else f.valor
        CampoTexto(
            f.valor, visto.ifEmpty { f.ejemplo.ifEmpty { "Escribe aquí" } }, texto(20.ns, color = if (f.valor.isEmpty()) ColoresAjustes.Tenue else AioColores.Texto),
            f.escribir, Modifier.weight(1f), pedir, oculto = f.contrasena,
            alEnter = {
                soltarFoco()
                val todas = nav.gruposDelPanel().flatMap { it.filas }
                todas.getOrNull(todas.indexOfFirst { it.clave == f.clave } + 1)?.let { panel.foco = it.clave }
            },
        )
        if (enfocada) GlifoBoton("A")
    }
}

// ───────────── Lo que también usan otras pantallas ─────────────

/** Título de grupo de las tarjetas del primer inicio: 12 px, negritas, espaciado .6, en mayúsculas y con 4 px a la izquierda. */
@Composable
fun EtiquetaGrupo(t: String) {
    Texto(t.uppercase(), texto(12.sp, FontWeight.Bold, AioColores.Apagado, espaciado = 0.6.sp), Modifier.padding(start = 4.dp), sinCorte = true)
}

/** Interruptor de 44 × 26 (encendido: color principal con la bolita a la derecha), el del primer inicio. */
@Composable
fun Interruptor(encendido: Boolean, modifier: Modifier = Modifier) {
    val acento = LocalAioTema.current.acento
    Box(modifier.size(44.dp, 26.dp).clip(RoundedCornerShape(13.dp)).background(if (encendido) acento else AioColores.BordeTenue)) {
        Box(Modifier.offset(x = if (encendido) 21.dp else 3.dp, y = 3.dp).size(20.dp).clip(CircleShape).background(Color.White))
    }
}

/** Línea de 1 px #1F2533 abajo (border-bottom de las filas de las tarjetas). */
fun Modifier.lineaAbajo(): Modifier = this.drawBehind {
    drawRect(AioColores.Separador, Offset(0f, size.height - 1f), Size(size.width, 1f))
}.padding(bottom = 1.dp)

internal fun <E : Enum<E>> siguiente(e: E, todos: List<E>): E = todos[(todos.indexOf(e) + 1) % todos.size]
