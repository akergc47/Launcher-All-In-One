package com.aio.juegos

import com.aio.shell.BarraBotones
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.unit.IntOffset
import java.time.LocalDate
import kotlin.math.roundToInt
import com.aio.entrada.MapaEnfoque
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.accion
import com.aio.shell.Pista
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.Avatar
import com.aio.ui.Boton
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.EaseCss
import com.aio.ui.FilaCss
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.PortadaBase
import com.aio.ui.RejillaCss
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.degradadoLinealCss
import com.aio.ui.filtroDesenfoque
import com.aio.ui.filtroFondo
import com.aio.ui.flexCss
import com.aio.ui.pesoCss
import com.aio.ui.proporcionCss
import com.aio.ui.texto
import com.aio.ui.titulo

/** Lo que hacen los controles de Descubrir. */
class AccionesDescubrir(
    val alVer: (TarjetaDescubrir) -> Unit = {},
    val alDescargar: (TarjetaDescubrir) -> Unit = {},
    val alComprar: (TarjetaDescubrir) -> Unit = {},
    val alVerDestacado: () -> Unit = {},
    val alDescargarDestacado: () -> Unit = {},
    val alComprarDestacado: () -> Unit = {},
    /** Los juegos que se ven (y la fila de margen): hay que pedir sus datos a Steam, y a nadie más. */
    val alPedirDatos: (List<String>) -> Unit = {},
)

private val PistasDescubrir = listOf(
    Pista("A", "Ver juego"), Pista("X", "Descargar"), Pista("Y", "Filtros"), Pista("LB · RB", "Orden"), Pista("LT · RT", "Pestañas"), Pista("B", "Atrás"),
)

/**
 * Descubrir: catálogo tipo tienda con lo que hay en tus fuentes. Ilustración: JuegosDescubrir.dc.html. Barra (buscar,
 * filtros, orden), el destacado, la leyenda de fuentes y las portadas: 7 por fila y 10 filas por página (70 juegos);
 * al acercarse al final se agrega otra página. Solo se componen las filas que se ven (más dos de margen) y solo esas
 * (más una fila) bajan su portada; la enfocada crece desde arriba y muestra «Descargar» y dónde comprarlo.
 *
 * [todas]: todo lo que pasa la búsqueda y los filtros, ya en orden; aquí se muestran las primeras páginas.
 * [mapaPanel]: el mapa de enfoque del panel de filtros o del menú de orden, mientras alguno está abierto.
 */
@Composable
fun DescubrirJuegos(
    estado: EstadoDescubrir,
    todas: List<TarjetaDescubrir>,
    destacado: DestacadoDescubrir?,
    modifier: Modifier = Modifier,
    acciones: AccionesDescubrir = AccionesDescubrir(),
    enfocadoSinMapa: Int? = null,
    /** Mensaje en lugar de las tarjetas (sin fuentes, cargando, nada con estos filtros). */
    aviso: String? = null,
    /** Todo el catálogo (sin filtros): para saber cuántos tienen sus datos de Steam. */
    catalogo: List<TarjetaDescubrir> = todas,
    fuentesDisponibles: List<String> = emptyList(),
    ordenes: List<OpcionMenu> = emptyList(),
    alElegirOrden: (OpcionMenu) -> Unit = {},
    mapaPanel: MapaEnfoque? = null,
    hoy: LocalDate = LocalDate.now(),
) {
    val panel = estado.panelFiltros
    val menu = estado.menuOrden
    val tarjetas = estado.paginados(todas)
    val rejilla = remember { EstadoRejilla(ColumnasDescubrir) }
    val mapa = LocalMapaEnfoque.current
    // ir a un juego (volver de su página, pasar al de al lado): se carga hasta su página, se baja hasta su fila y se enfoca
    LaunchedEffect(estado.enfocarId, todas.size) {
        val id = estado.enfocarId ?: return@LaunchedEffect
        val i = todas.indexOfFirst { it.id == id }
        if (i < 0) { estado.enfocarId = null; return@LaunchedEffect }
        if (i >= estado.paginas * JuegosPorPagina) { estado.paginas = i / JuegosPorPagina + 1; return@LaunchedEffect }
        rejilla.llevarAFila(i / ColumnasDescubrir, estado.desplazamiento)
        mapa?.enfocado = "catalogo:$id"
        estado.enfocarId = null
    }
    val acento = LocalAioTema.current.acento
    FilaCss(modifier.fillMaxWidth(), alinear = AlinearCss.Estirar) {
        CajaCss(Modifier.pesoCss(1f).fillMaxHeight()) {
            ColumnaCss(Modifier.fillMaxSize()) {
                ColumnaCss(
                    Modifier.pesoCss(1f).fillMaxWidth().clipToBounds()
                        .onGloballyPositioned { rejilla.arribaVista = it.positionInRoot().y; rejilla.altoVista = it.size.height }
                        .verticalScroll(estado.desplazamiento)
                        .padding(start = 32.dp, end = 32.dp, top = 4.dp, bottom = 24.dp),
                    separacion = 14.dp,
                ) {
                    BarraDescubrir(estado, rejilla)
                    destacado?.let { Destacado(it, acciones) }
                    // la leyenda solo cuando hay tarjetas que la usen
                    if (tarjetas.isNotEmpty()) FilaCss(Modifier.fillMaxWidth(), separacion = 8.dp, justificar = Justificar.Entre, envolver = true) {
                        Box(Modifier)
                        FilaCss(separacion = 8.dp) {
                            val ejemplo = tarjetas.firstOrNull { it.fuentes.size > 1 }?.fuentes?.first()?.nombre
                                ?: tarjetas.firstNotNullOfOrNull { it.fuentes.firstOrNull() }?.nombre ?: "Fuente"
                            CajaCss(Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xFF2F7BFF)).padding(vertical = 2.dp, horizontal = 8.dp)) {
                                Texto(ejemplo, texto(11.sp, FontWeight.ExtraBold, Color.White), sinCorte = true)
                            }
                            CajaCss(Modifier.clip(RoundedCornerShape(999.dp)).background(AioColores.Boton).padding(vertical = 1.dp, horizontal = 7.dp)) {
                                Texto("+1", texto(11.sp, FontWeight.Bold, AioColores.TextoSecundario), sinCorte = true)
                            }
                            Texto("fuentes donde aparece", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
                        }
                    }
                    if (aviso != null) Texto(aviso, texto(14.sp, color = AioColores.Apagado), Modifier.padding(top = 18.dp))
                    // (las tarjetas miden lo mismo: sin estirar, así la rejilla usa el alto exacto de cada una, con decimales)
                    RejillaVirtual(
                        total = tarjetas.size, estado = rejilla, desplazamiento = estado.desplazamiento,
                        modifier = Modifier.padding(4.dp), separacion = 16.dp, separacionFilas = 18.dp,
                        clave = Triple(estado.firma(), tarjetas.size, tarjetas.firstOrNull()?.id),
                        alVentana = { v ->
                            val filasCargadas = (tarjetas.size + ColumnasDescubrir - 1) / ColumnasDescubrir
                            // cerca del final de lo cargado entra otra página (si hay más)
                            if (v.visibles.last >= filasCargadas - 3 && estado.hayMas(todas)) estado.paginas++
                            // solo los que se ven (y una fila de margen) piden sus datos a Steam
                            val desde = v.imagenes.first * ColumnasDescubrir
                            val hasta = minOf(tarjetas.size, (v.imagenes.last + 1) * ColumnasDescubrir)
                            acciones.alPedirDatos(if (desde < hasta) tarjetas.subList(desde, hasta).map { it.id } else emptyList())
                        },
                    ) { i, cargarImagen ->
                        val t = tarjetas[i]
                        val clave = "catalogo:${t.id}"
                        // con el panel abierto el enfoque está en el panel: ninguna tarjeta se ve enfocada
                        val enfocada = !panel && !menu && if (mapa != null) mapa.enfocado == clave else i == enfocadoSinMapa
                        TarjetaCatalogo(t, enfocada, clave, acciones, cargarImagen)
                    }
                    if (tarjetas.isNotEmpty()) PieDescubrir(estado, tarjetas.size, todas.size, catalogo)
                }
                BarraBotones(PistasDescubrir)
            }
            if (menu) MenuOrdenDescubrir(rejilla, ordenes, alElegirOrden, mapaPanel)
        }
        if (panel) CompositionLocalProvider(LocalMapaEnfoque provides mapaPanel) {
            PanelFiltrosDescubrir(estado, fuentesDisponibles, todas.size, { estado.panelFiltros = false }, hoy)
        }
    }
}

/** «70 de 2 431 juegos · se cargan más al bajar» y, con filtros que usan Steam, cuántos tienen sus datos. */
@Composable
private fun PieDescubrir(estado: EstadoDescubrir, vistos: Int, coinciden: Int, catalogo: List<TarjetaDescubrir>) {
    val partes = buildList {
        add("${numeroConEspacios(vistos)} de ${numeroConEspacios(coinciden)} juegos")
        if (vistos < coinciden) add("se cargan más al bajar")
        if (estado.usaSteam()) {
            val listos = catalogo.count { it.datosListos }
            add("este orden o filtro solo cuenta los juegos ya consultados en Steam ($listos de ${numeroConEspacios(catalogo.size)}); AIO consulta primero los que ves")
        }
    }
    Texto(partes.joinToString(" · "), texto(12.sp, color = AioColores.Apagado), Modifier.padding(top = 4.dp, start = 4.dp))
}

/** Buscar (alto 44, crece), filtros (solo el embudo y cuántos) y orden (abre un menú plano). */
@Composable
private fun BarraDescubrir(estado: EstadoDescubrir, rejilla: EstadoRejilla) {
    val cuantos = estado.cuantosFiltros()
    val acento = LocalAioTema.current.acento
    FilaCss(Modifier.fillMaxWidth(), separacion = 10.dp, envolver = true) {
        CampoBusqueda(estado.busqueda, "Buscar juegos", { estado.busqueda = it }, Modifier.flexCss(crecer = 1f, base = 300.dp), alto = 44.dp)
        Boton(Modifier.height(44.dp).accion("filtrosDescubrir", 12.dp) { estado.menuOrden = false; estado.panelFiltros = !estado.panelFiltros }, fondo = acento) {
            AioIcono(AioIconos.i059, AioColores.Texto, 17.dp)
            Texto("Filtros", texto(14.sp, FontWeight.Bold), sinCorte = true)
            if (cuantos > 0) CajaCss(Modifier.clip(RoundedCornerShape(999.dp)).background(Color.White).padding(horizontal = 7.dp)) {
                Texto("$cuantos", texto(12.sp, FontWeight.Bold, AioColores.Fondo), sinCorte = true)
            }
        }
        Boton(
            Modifier.height(44.dp).accion("ordenDescubrir", 12.dp) { estado.panelFiltros = false; estado.menuOrden = !estado.menuOrden }
                .onGloballyPositioned { rejilla.anclaMenu = it.positionInRoot() + Offset(0f, it.size.height.toFloat()) },
        ) {
            AioIcono(AioIconos.i093, AioColores.Texto, 17.dp)
            Texto(estado.orden.titulo, texto(14.sp), sinCorte = true)
        }
    }
}

/** El menú plano de orden, justo debajo del botón que lo abrió. */
@Composable
private fun MenuOrdenDescubrir(rejilla: EstadoRejilla, ordenes: List<OpcionMenu>, alElegir: (OpcionMenu) -> Unit, mapa: MapaEnfoque?) {
    var origen by remember { mutableStateOf(Offset.Zero) }
    Box(Modifier.fillMaxSize().onGloballyPositioned { origen = it.positionInRoot() }) {
        CompositionLocalProvider(LocalMapaEnfoque provides mapa) {
            MenuPlano(
                "Ordenar por", ordenes, alElegir,
                Modifier.offset { IntOffset((rejilla.anclaMenu.x - origen.x).roundToInt(), (rejilla.anclaMenu.y - origen.y).roundToInt() + 6) }
                    .zIndex(5f),
            )
        }
    }
}

/** El destacado: 160 de alto, radio 20, su arte desenfocado detrás, título y botones; puntos de cuál es. */
@Composable
private fun Destacado(d: DestacadoDescubrir, acciones: AccionesDescubrir) {
    val acento = LocalAioTema.current.acento
    val densidad = LocalDensity.current.density
    CajaCss(
        Modifier.fillMaxWidth().height(160.dp).accion("destacado", 20.dp, alElegir = acciones.alVerDestacado)
            .clip(RoundedCornerShape(20.dp)).background(AioColores.Fondo),
    ) {
        Box(
            Modifier.absolutoCss(arriba = (-8).dp, derecha = (-8).dp, abajo = (-8).dp, izquierda = (-8).dp)
                .graphicsLayer { scaleX = 1.04f; scaleY = 1.04f; renderEffect = filtroDesenfoque(4f, densidad) }
                .background(degradadoLinealCss(120f, *d.degradado.toTypedArray())),
        ) { d.fondo?.let { com.aio.ui.ImagenPortada(it, Modifier.fillMaxSize()) } }
        Box(
            Modifier.absolutoCss(arriba = 0.dp, derecha = 0.dp, abajo = 0.dp, izquierda = 0.dp).background(
                Brush.horizontalGradient(0f to AioColores.Fondo.copy(alpha = 0.92f), 0.55f to AioColores.Fondo.copy(alpha = 0.55f), 1f to AioColores.Fondo.copy(alpha = 0.25f)),
            ),
        )
        FilaCss(Modifier.fillMaxSize().padding(vertical = 22.dp, horizontal = 26.dp), separacion = 20.dp, alinear = AlinearCss.Fin) {
            ColumnaCss(Modifier.pesoCss(1f), separacion = 8.dp) {
                Texto(d.etiqueta, texto(12.sp, FontWeight.Bold, AioColores.TextoSecundario, espaciado = 0.8.sp), sinCorte = true)
                Texto(d.titulo, titulo(30.sp, FontWeight.Normal), lineas = 1)
                FilaCss(separacion = 10.dp) {
                    d.datos.forEachIndexed { i, x ->
                        if (i > 0) Texto("·", texto(12.sp, color = AioColores.TextoVidrio), sinCorte = true)
                        Texto(x, texto(12.sp, color = AioColores.TextoVidrio), sinCorte = true)
                    }
                }
            }
            FilaCss(separacion = 8.dp) {
                Boton(Modifier.accion("descargarDestacado", 12.dp, alElegir = acciones.alDescargarDestacado), fondo = acento, relleno = PaddingValues(vertical = 12.dp, horizontal = 20.dp)) {
                    AioIcono(AioIconos.Descargar, AioColores.Texto, 17.dp)
                    Texto("Descargar", texto(14.sp, FontWeight.ExtraBold), sinCorte = true)
                }
                d.precio?.let { p ->
                    Boton(Modifier.accion("comprarDestacado", 12.dp, alElegir = acciones.alComprarDestacado), fondo = Color.Black.copy(alpha = 0.45f)) {
                        AioIcono(AioIconos.Tienda, AioColores.Texto, 17.dp)
                        Texto(p, texto(14.sp), sinCorte = true)
                    }
                }
            }
        }
        FilaCss(Modifier.absolutoCss(derecha = 24.dp, arriba = 18.dp), separacion = 6.dp) {
            repeat(d.total) { i ->
                Box(Modifier.size(if (i == d.actual) 18.dp else 7.dp, 7.dp).clip(RoundedCornerShape(4.dp)).background(if (i == d.actual) Color.White else Color.White.copy(alpha = 0.4f)))
            }
        }
    }
}

/**
 * Tarjeta del catálogo: portada 3:4 con las fuentes arriba a la izquierda y los amigos que lo tienen arriba a la
 * derecha; debajo el nombre, género y peso, y el precio más bajo. Enfocada: crece desde arriba y muestra «Descargar»
 * y el botón de la tienda (aparecen subiendo en 0.3 s).
 */
@Composable
private fun TarjetaCatalogo(t: TarjetaDescubrir, enfocada: Boolean, clave: String, acciones: AccionesDescubrir, cargarImagen: Boolean) {
    val acento = LocalAioTema.current.acento
    ColumnaCss(Modifier.fillMaxWidth().zIndex(if (enfocada) 2f else 0f), separacion = 7.dp) {
        PortadaBase(
            color = t.color,
            enfocada = enfocada,
            modifier = Modifier.fillMaxWidth().proporcionCss(0.75f).accion(clave, 12.dp, anillo = false) { acciones.alVer(t) },
            ancho = androidx.compose.ui.unit.Dp.Unspecified,
            alto = androidx.compose.ui.unit.Dp.Unspecified,
            fondoMovil = if (enfocada && t.portada == null) t.degradado ?: degradadoPortada(t.color) else null,
            miniatura = t.portada,
            cargarMiniatura = cargarImagen,
            origenArriba = true,
        ) {
            val varias = t.fuentes.size > 1
            FilaCss(Modifier.padding(8.dp), separacion = if (varias) 4.dp else 3.dp) {
                t.fuentes.firstOrNull()?.let { f ->
                    CajaCss(
                        Modifier.clip(RoundedCornerShape(5.dp)).background(f.color)
                            .padding(vertical = if (varias) 2.dp else 1.dp, horizontal = if (varias) 7.dp else 6.dp),
                    ) { Texto(f.nombre, texto(10.sp, FontWeight.ExtraBold, Color.White, interlineado = 12.sp), sinCorte = true) }
                }
                if (varias) CajaCss(Modifier.clip(RoundedCornerShape(999.dp)).background(Color.Black.copy(alpha = 0.6f)).padding(vertical = 1.dp, horizontal = 6.dp)) {
                    Texto("+${t.fuentes.size - 1}", texto(10.sp, FontWeight.ExtraBold, Color.White, interlineado = 12.sp), sinCorte = true)
                }
            }
            if (t.amigos.isNotEmpty()) {
                val c = if (t.amigos.size <= 2) t.amigos.map { it.nombre.take(1).uppercase() to it.color }
                else t.amigos.take(2).map { it.nombre.take(1).uppercase() to it.color } + ("+${t.amigos.size - 2}" to AioColores.Circulo)
                FilaCss(Modifier.absolutoCss(derecha = 8.dp, arriba = 8.dp)) {
                    c.forEach { (l, col) -> Avatar(l, col, enPortada = true) }
                }
            }
            if (enfocada) {
                val sube = remember { Animatable(0f) }
                LaunchedEffect(Unit) { sube.animateTo(1f, tween(300, easing = EaseCss)) }
                FilaCss(
                    Modifier.absolutoCss(izquierda = 8.dp, derecha = 8.dp, abajo = 8.dp).graphicsLayer {
                        alpha = sube.value; translationY = (1f - sube.value) * 8f * density
                    },
                    separacion = 6.dp,
                ) {
                    Boton(
                        Modifier.pesoCss(1f).accion("$clave:descargar", 12.dp) { acciones.alDescargar(t) },
                        fondo = acento,
                        relleno = PaddingValues(vertical = 8.dp, horizontal = 6.dp),
                        justificar = Justificar.Centro,
                    ) {
                        AioIcono(AioIconos.Descargar, AioColores.Texto, 14.dp)
                        // .btn hereda (font: inherit) el line-height 1.2 de .cov: 12 × 1.2
                        Texto("Descargar", texto(12.sp, FontWeight.ExtraBold, interlineado = 14.4.sp), sinCorte = true)
                    }
                    Boton(
                        Modifier.accion("$clave:comprar", 12.dp) { acciones.alComprar(t) },
                        fondo = Color.Black.copy(alpha = 0.65f),
                        relleno = PaddingValues(8.dp),
                    ) { AioIcono(AioIconos.Tienda, AioColores.Texto, 15.dp) }
                }
            }
        }
        Texto(t.nombre, texto(13.sp, FontWeight.Bold), lineas = 1)
        Texto(t.detalle, texto(12.sp, color = AioColores.Apagado), lineas = 1)
        FilaCss(separacion = 5.dp) {
            if (t.precio != null) {
                AioIcono(AioIconos.Etiqueta, AioColores.Verde, 12.dp)
                Texto(t.precio, texto(12.sp, FontWeight.Bold, AioColores.Verde), sinCorte = true)
            } else {
                Texto("Precio: buscando…", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
            }
        }
    }
}
