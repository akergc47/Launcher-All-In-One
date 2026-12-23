package com.aio.juegos

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aio.cine.FilaFoco
import com.aio.cine.ManejarFilas
import com.aio.cine.PonerFilas
import com.aio.cine.RejillaCine
import com.aio.cine.controlRaton
import com.aio.cine.ruedaCine
import com.aio.cine.tv
import com.aio.cine.tvsp
import com.aio.entrada.Boton
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.MapaEnfoque
import com.aio.entrada.TipoEvento
import com.aio.shell.BarraBotones
import com.aio.shell.GlifoBoton
import com.aio.shell.Pista
import com.aio.ui.ImagenMiniatura
import com.aio.ui.SonidosNavegacion
import com.aio.ui.Texto
import com.aio.ui.texto
import com.aio.ui.titulo
import java.time.LocalDate

/*
 * «Ver más» de Descubrir (diseño R): todo el catálogo de tus fuentes en tarjetas, para buscar y filtrar, y a la derecha lo
 * que cuesta el juego enfocado en las tiendas oficiales. X lleva el enfoque a esa comparación.
 */

internal const val FilaBarra = "barra"
internal const val FilaTarjetas = "tarjetas"
internal const val FilaTiendas = "tiendas"
internal const val FilaVerJuego = "verjuego"

/** Lo que hacen los controles de «Ver más». */
internal class AccionesVerMas(
    val alVer: (TarjetaDescubrir) -> Unit = {},
    /** A en una tienda de la comparación: su página. */
    val alTienda: (PrecioEnTienda) -> Unit = {},
    val alVolver: () -> Unit = {},
    val alCambiarPestana: (Int) -> Unit = {},
    val alIrAPestana: (PestanaJuegos) -> Unit = {},
    val alSoltarTexto: () -> Unit = {},
    val alPedirDatos: (List<String>) -> Unit = {},
)

@Composable
internal fun VerMasDescubrir(
    estado: EstadoDescubrir,
    /** Lo que pasa la búsqueda y los filtros, ya en orden. */
    todas: List<TarjetaDescubrir>,
    comparar: (TarjetaDescubrir) -> List<PrecioEnTienda>,
    acciones: AccionesVerMas,
    activa: Boolean = true,
    aviso: String? = null,
    catalogo: List<TarjetaDescubrir> = todas,
    fuentesDisponibles: List<String> = emptyList(),
    mapaPanel: MapaEnfoque? = null,
    hoy: LocalDate = LocalDate.now(),
    conAgregar: Boolean = false,
) {
    val foco = estado.focoVerMas
    val lado = estado.focoComparar
    val tarjetas = estado.paginados(todas)
    val pestanas = PestanaJuegos.visibles(conAgregar)
    val pedirCampo = remember { FocusRequester() }
    PonerFilas(
        foco, listOf(
            FilaFoco(FilaPestanasJuegos, pestanas.size, entrada = pestanas.indexOf(PestanaJuegos.Descubrir), siempreEntrada = true),
            FilaFoco(FilaBarra, 6), FilaFoco(FilaTarjetas, tarjetas.size, columnas = ColumnasVerMas),
        ), inicial = FilaTarjetas,
    )
    val i = foco.indice(FilaTarjetas)
    val elegida = tarjetas.getOrNull(i) ?: tarjetas.firstOrNull()
    val precios = elegida?.let(comparar).orEmpty()
    PonerFilas(lado, listOf(FilaFoco(FilaTiendas, precios.size, columnas = 1), FilaFoco(FilaVerJuego, if (elegida != null) 1 else 0)), inicial = FilaTiendas)
    // otra búsqueda, otro filtro u otro orden: desde el principio
    val firma = estado.firma()
    val anterior = remember { intArrayOf(firma) }
    LaunchedEffect(firma) { if (anterior[0] != firma) { anterior[0] = firma; estado.paginas = 1; foco.recordar(FilaTarjetas, 0) } }
    // Buscar (Y) desde la pantalla principal o el menú: directo a escribir
    LaunchedEffect(estado.pedirBusqueda, activa) {
        if (estado.pedirBusqueda && activa) { estado.comparando = false; foco.enfocar(FilaBarra, 0); runCatching { pedirCampo.requestFocus() }; estado.pedirBusqueda = false }
    }
    LaunchedEffect(estado.enfocarId, todas.size) {
        val id = estado.enfocarId ?: return@LaunchedEffect
        val j = todas.indexOfFirst { it.id == id }
        if (j >= estado.paginas * JuegosPorPagina) { estado.paginas = j / JuegosPorPagina + 1; return@LaunchedEffect }
        if (j >= 0) foco.enfocar(FilaTarjetas, j)
        estado.enfocarId = null
    }
    fun abrirMenu(m: MenuVerMas) { estado.panelFiltros = false; estado.menu = if (estado.menu == m) null else m }
    fun elegir(fila: String, n: Int) {
        when (fila) {
            FilaPestanasJuegos -> pestanas.getOrNull(n)?.let { if (it == PestanaJuegos.Descubrir) foco.mover(Boton.Abajo) else acciones.alIrAPestana(it) }
            FilaBarra -> when (n) {
                0 -> runCatching { pedirCampo.requestFocus() }
                1 -> abrirMenu(MenuVerMas.Fuente); 2 -> abrirMenu(MenuVerMas.Tamano); 3 -> abrirMenu(MenuVerMas.Orden)
                5 -> estado.moverGenero(1)
                else -> { estado.menu = null; estado.panelFiltros = true }
            }
            FilaTarjetas -> tarjetas.getOrNull(n)?.let(acciones.alVer)
        }
    }
    fun elegirLado(fila: String, n: Int) {
        val t = elegida ?: return
        if (fila == FilaVerJuego) acciones.alVer(t) else precios.getOrNull(n)?.let(acciones.alTienda)
    }
    fun comparando(si: Boolean) { if (si && (precios.isEmpty() || elegida == null)) return; estado.comparando = si; if (si) lado.enfocar(FilaTiendas, 0) }
    val sinCapas = activa && estado.menu == null && !estado.panelFiltros
    ManejarFilas(foco, sinCapas && !estado.comparando, ::elegir) { e ->
        if (e.tipo != TipoEvento.Pulsar) return@ManejarFilas false
        when (e.boton) {
            // a la derecha de la última columna está la comparación
            Boton.Derecha -> if (foco.fila == FilaTarjetas && elegida != null) { comparando(true); SonidosNavegacion.mover(); true } else false
            Boton.LB, Boton.RB -> { estado.moverGenero(if (e.boton == Boton.LB) -1 else 1); SonidosNavegacion.mover(); true }
            Boton.LT, Boton.RT -> { acciones.alCambiarPestana(if (e.boton == Boton.LT) -1 else 1); true }
            Boton.X -> { comparando(true); SonidosNavegacion.elegir(); true }
            Boton.Y -> { foco.enfocar(FilaBarra, 0); runCatching { pedirCampo.requestFocus() }; true }
            Boton.B -> { acciones.alSoltarTexto(); acciones.alVolver(); true }
            else -> false
        }
    }
    ManejarFilas(lado, sinCapas && estado.comparando, ::elegirLado) { e ->
        if (e.tipo != TipoEvento.Pulsar) return@ManejarFilas false
        when (e.boton) {
            Boton.Izquierda, Boton.B, Boton.X -> { comparando(false); if (e.boton != Boton.B) SonidosNavegacion.mover(); true }
            Boton.LB, Boton.RB -> true
            else -> false
        }
    }
    // el ratón encima de un lado o del otro lleva el enfoque ahí
    LaunchedEffect(foco.fila, i, foco.porRaton) { if (foco.porRaton) estado.comparando = false }
    LaunchedEffect(lado.fila, lado.fila?.let { lado.indice(it) }, lado.porRaton) { if (lado.porRaton) estado.comparando = true }
    // los datos de Steam, de lo que se ve
    val pedir by rememberUpdatedState(acciones.alPedirDatos)
    val desde = (i / ColumnasVerMas - 2).coerceAtLeast(0) * ColumnasVerMas
    LaunchedEffect(todas, desde, tarjetas.size) { pedir(tarjetas.drop(desde).take(ColumnasVerMas * 7).map { it.id }) }

    Box(Modifier.fillMaxSize().background(FondoDescubrir)) {
        Column(Modifier.fillMaxSize()) {
            BarraPestanasJuegos(
                PestanaJuegos.Descubrir, alElegir = { if (it != PestanaJuegos.Descubrir) acciones.alIrAPestana(it) }, conAgregar = conAgregar,
                enfocada = if (foco.fila == FilaPestanasJuegos && !estado.comparando) foco.indice(FilaPestanasJuegos) else -1,
            )
            Spacer(Modifier.height(10.tv))
            Row(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 64.tv), horizontalArrangement = Arrangement.spacedBy(32.tv)) {
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    BarraBuscar(estado, foco, pedirCampo, ::elegir)
                    Spacer(Modifier.height(8.tv))
                    if (tarjetas.isEmpty()) Texto(aviso ?: "Ningún juego coincide con estos filtros.", texto(20.tvsp, color = TextoTenue, interlineado = 30.tvsp), Modifier.padding(top = 24.tv))
                    else androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().ruedaCine { if (sinCapas && !estado.comparando && foco.mover(it)) SonidosNavegacion.mover() }) {
                        // el aire de la rejilla deja ver el borde de lo enfocado
                        val aire = 6.tv
                        val ancho = (maxWidth - aire * 2 - 16.tv * (ColumnasVerMas - 1)) / ColumnasVerMas
                        RejillaCine(
                            tarjetas.size, ColumnasVerMas, i, foco.fila == FilaTarjetas, ancho, 168.tv, Modifier.fillMaxSize(), margen = aire, separacion = 16.tv, aireArriba = 8.tv, aireAbajo = 40.tv,
                            seguir = !foco.porRaton, clave = { tarjetas[it].id }, alFinal = { if (estado.hayMas(todas)) estado.paginas++ },
                        ) { n ->
                            val t = tarjetas[n]
                            TarjetaVerMas(t, foco.esta(FilaTarjetas, n), Modifier.controlRaton(foco, FilaTarjetas, n) { estado.comparando = false; elegir(FilaTarjetas, n) })
                        }
                    }
                    if (tarjetas.isNotEmpty()) Texto(pie(estado, tarjetas.size, todas.size, catalogo), texto(15.tvsp, color = TextoTenue), Modifier.padding(vertical = 8.tv), lineas = 1)
                }
                if (elegida != null) PanelComparar(elegida, precios, lado, estado.comparando, ::elegirLado) { estado.comparando = true }
            }
            val enTarjeta = foco.fila == FilaTarjetas
            BarraBotones(
                when {
                    estado.comparando -> listOf(PistaMoverse, Pista("A", if (lado.fila == FilaVerJuego) "Ver juego" else "Abrir la tienda"), Pista("B", "Volver a los juegos"))
                    else -> listOf(PistaMoverse, Pista("A", if (enTarjeta) "Ver juego" else "Elegir"), Pista("X", "Comparar"), Pista("Y", "Buscar"), Pista("LB · RB", "Categoría"), Pista("LT · RT", "Pestañas"), Pista("B", "Atrás"))
                },
                alto = AltoBarraDescubrir, linea = true, separacion = 40.tv, relleno = PaddingValues(horizontal = 64.tv),
            )
        }
        CompositionLocalProvider(LocalMapaEnfoque provides mapaPanel) { MenusVerMas(estado, catalogo, fuentesDisponibles, todas.size, hoy) }
    }
}

private fun pie(e: EstadoDescubrir, vistos: Int, coinciden: Int, catalogo: List<TarjetaDescubrir>): String = buildList {
    add("${numeroConEspacios(coinciden)} juegos")
    if (vistos < coinciden) add("se cargan más al bajar")
    if (e.usaSteam()) add("este filtro u orden solo cuenta los ${numeroConEspacios(catalogo.count { it.datosListos })} de ${numeroConEspacios(catalogo.size)} ya consultados en Steam; AIO sigue consultando")
}.joinToString(" · ")

/** La caja de buscar y los filtros. */
@Composable
private fun BarraBuscar(estado: EstadoDescubrir, foco: com.aio.cine.EnfoqueFilas, pedir: FocusRequester, alElegir: (String, Int) -> Unit) {
    val aca = !estado.comparando
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.tv)) {
        Row(
            Modifier.weight(1f).controlRaton(foco, FilaBarra, 0) { alElegir(FilaBarra, 0) }.anilloFoco(aca && foco.esta(FilaBarra, 0), 24.tv, separacion = 2.tv)
                .height(48.tv).clip(CircleShape).background(TarjetaOscura).padding(horizontal = 22.tv),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.tv),
        ) {
            val vacia = estado.busqueda.isEmpty()
            CampoTexto(
                estado.busqueda, estado.busqueda.ifEmpty { "Buscar en tus fuentes" }, texto(19.tvsp, color = if (vacia) TextoTenue else Color.White), { estado.busqueda = it },
                Modifier.weight(1f), pedir, etiquetaListo = "Buscar",
            )
            GlifoBoton("Y")
        }
        val pesos = estado.pesos
        val chips = listOf(
            "Fuente: ${when (estado.fuentes.size) { 0 -> "todas"; 1 -> estado.fuentes.first(); else -> "${estado.fuentes.size}" }} ▾",
            (if (pesos.isEmpty()) "Tamaño" else if (pesos.size == 1) pesos.first().titulo else "Tamaño: ${pesos.size}") + " ▾",
            "Ordenar ▾",
            // precio, lanzamiento, calificación y tipo de juego: los filtros de siempre
            "Más filtros" + (estado.cuantosFiltros() - listOf(estado.fuentes.isNotEmpty(), pesos.isNotEmpty(), estado.generos.isNotEmpty()).count { it }).let { if (it > 0) " ($it)" else "" } + " ▾",
        )
        chips.forEachIndexed { n, t ->
            EtiquetaDato(t, Modifier.controlRaton(foco, FilaBarra, n + 1) { estado.comparando = false; alElegir(FilaBarra, n + 1) }.anilloFoco(aca && foco.esta(FilaBarra, n + 1), 8.tv, separacion = 2.tv))
        }
        SelectorConBotones(
            when (estado.generos.size) { 0 -> "Todo"; 1 -> estado.generos.first().titulo; else -> "${estado.generos.size} categorías" }, aca && foco.esta(FilaBarra, 5),
            Modifier.controlRaton(foco, FilaBarra, 5) { estado.comparando = false; alElegir(FilaBarra, 5) },
        ) { estado.moverGenero(it); SonidosNavegacion.mover() }
    }
}

@Composable
private fun TarjetaVerMas(t: TarjetaDescubrir, enfocada: Boolean, modifier: Modifier) {
    Row(
        modifier.fillMaxSize().clip(RoundedCornerShape(18.tv)).background(if (enfocada) Color(0xFF232A44) else TarjetaOscura)
            .drawBehind { if (enfocada) { val g = 2.tv.toPx(); drawRoundRect(Lila, Offset(g / 2, g / 2), Size(size.width - g, size.height - g), CornerRadius(18.tv.toPx()), style = Stroke(g)) } }
            .padding(14.tv),
        horizontalArrangement = Arrangement.spacedBy(16.tv),
    ) {
        PortadaChica(t, 104.tv, 140.tv, 10.tv)
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Texto(t.nombre, texto(21.tvsp, FontWeight.Bold), lineas = 1)
            Texto(t.generoCorto.ifEmpty { if (t.datosListos) "Sin datos en Steam" else "" }, texto(16.tvsp, color = TextoTenue), Modifier.padding(top = 2.tv), lineas = 1)
            t.precio?.let { Texto("Desde $it", texto(15.tvsp, color = TextoTenue), Modifier.padding(top = 4.tv), lineas = 1) }
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.tv)) {
                EtiquetaDato(if (t.fuentes.size == 1) "1 fuente" else "${t.fuentes.size} fuentes")
                t.pesoTexto?.let { EtiquetaDato(it) }
            }
        }
    }
}

private fun detalleTienda(p: PrecioEnTienda): String = when {
    p.pesos == null -> "Precio en su página"
    else -> listOfNotNull("El más bajo".takeIf { p.menor }, "En oferta".takeIf { p.oferta }, "Aprox.".takeIf { p.aprox }).joinToString(" · ").ifEmpty { "Precio en pesos" }
}

@Composable
internal fun PortadaChica(t: TarjetaDescubrir, ancho: Dp, alto: Dp, radio: Dp) {
    Box(Modifier.size(ancho, alto).clip(RoundedCornerShape(radio)).arteDeColor(t.color)) { t.portada?.let { ImagenMiniatura(it, cargar = true, Modifier.fillMaxSize()) } }
}

/** «Comparar precios»: el juego enfocado en cada tienda oficial, con la más barata marcada. */
@Composable
private fun PanelComparar(t: TarjetaDescubrir, precios: List<PrecioEnTienda>, foco: com.aio.cine.EnfoqueFilas, activo: Boolean, alElegir: (String, Int) -> Unit, alEntrar: () -> Unit) {
    Column(Modifier.width(420.tv).clip(RoundedCornerShape(22.tv)).background(Color(0xFF131723)).padding(24.tv)) {
        Texto("COMPARAR PRECIOS", texto(15.tvsp, color = TextoTenue, espaciado = 1.tvsp), sinCorte = true)
        Row(Modifier.padding(top = 14.tv, bottom = 18.tv), horizontalArrangement = Arrangement.spacedBy(16.tv)) {
            PortadaChica(t, 110.tv, 146.tv, 12.tv)
            Column(Modifier.weight(1f)) {
                Texto(t.nombre, titulo(30.tvsp).copy(lineHeight = 34.tvsp), lineas = 3)
                Texto(t.generoCorto, texto(17.tvsp, color = TextoTenue), Modifier.padding(top = 4.tv), lineas = 1)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.tv)) {
            precios.forEachIndexed { n, p ->
                Row(
                    Modifier.controlRaton(foco, FilaTiendas, n) { alEntrar(); alElegir(FilaTiendas, n) }.anilloFoco(activo && foco.esta(FilaTiendas, n), 14.tv, separacion = 0.dp)
                        .fillMaxWidth().height(64.tv).clip(RoundedCornerShape(14.tv)).background(if (p.menor) Color(0xFF2A3150) else PastillaOscura).padding(horizontal = 16.tv),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.tv),
                ) {
                    Column(Modifier.weight(1f)) {
                        Texto(p.tienda, texto(19.tvsp, FontWeight.SemiBold), lineas = 1)
                        Texto(detalleTienda(p), texto(15.tvsp, color = TextoTenue), lineas = 1)
                    }
                    Texto(p.texto, texto((if (p.pesos == null) 16 else 19).tvsp, FontWeight.Bold), sinCorte = true)
                }
            }
        }
        Box(
            Modifier.padding(top = 18.tv).controlRaton(foco, FilaVerJuego, 0) { alEntrar(); alElegir(FilaVerJuego, 0) }.anilloFoco(activo && foco.esta(FilaVerJuego, 0), 28.tv)
                .fillMaxWidth().height(56.tv).clip(CircleShape).background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.tv)) {
                GlifoBoton("A")
                Texto("Ver juego", texto(20.tvsp, FontWeight.Bold, Color(0xFF0C0E14)), sinCorte = true)
            }
        }
    }
}

/** El menú abierto (Fuente, Tamaño u Ordenar) debajo de sus botones, o el panel con todos los filtros. */
@Composable
private fun BoxScope.MenusVerMas(estado: EstadoDescubrir, catalogo: List<TarjetaDescubrir>, fuentes: List<String>, total: Int, hoy: LocalDate) {
    val lugar = Modifier.align(Alignment.TopEnd).padding(top = 170.tv, end = 516.tv)
    when (estado.menu) {
        null -> {}
        MenuVerMas.Fuente -> MenuPlano("Fuente", listOf(OpcionMenu("", "Todas", estado.fuentes.isEmpty())) + fuentes.map { OpcionMenu(it, it, it in estado.fuentes) }, { o ->
            estado.fuentes = if (o.id.isEmpty()) emptySet() else setOf(o.id); estado.menu = null
        }, lugar)
        MenuVerMas.Tamano -> MenuPlano("Tamaño", listOf(OpcionMenu("", "Cualquiera", estado.pesos.isEmpty())) + PesoJuego.entries.map { OpcionMenu(it.name, it.titulo, it in estado.pesos) }, { o ->
            estado.pesos = if (o.id.isEmpty()) emptySet() else setOf(PesoJuego.valueOf(o.id)); estado.menu = null
        }, lugar)
        MenuVerMas.Orden -> {
            val puesto = estado.ordenEfectivo(catalogo)
            MenuPlano("Ordenar por", estado.ordenesOfrecidos(catalogo).map { OpcionMenu(it.name, it.titulo, it == puesto) }, { o -> estado.orden = OrdenDescubrir.valueOf(o.id); estado.menu = null }, lugar)
        }
    }
    if (estado.panelFiltros) Row(Modifier.align(Alignment.CenterEnd).fillMaxHeight()) { PanelFiltrosDescubrir(estado, fuentes, total, { estado.panelFiltros = false }, hoy) }
}

/** La opción puesta del menú abierto (ahí empieza el enfoque). */
internal fun opcionPuesta(e: EstadoDescubrir, catalogo: List<TarjetaDescubrir>): String? = when (e.menu) {
    null -> null
    MenuVerMas.Fuente -> claveOpcionMenu(e.fuentes.firstOrNull().orEmpty())
    MenuVerMas.Tamano -> claveOpcionMenu(e.pesos.firstOrNull()?.name.orEmpty())
    MenuVerMas.Orden -> claveOpcionMenu(e.ordenEfectivo(catalogo).name)
}
