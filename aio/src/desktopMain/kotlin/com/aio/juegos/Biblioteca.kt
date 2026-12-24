package com.aio.juegos

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import com.aio.ui.alAcercarse
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import com.aio.entrada.marcarCampoDeTexto
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.key
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.accion
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.Boton
import com.aio.ui.BotonIcono
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.RejillaCss
import com.aio.ui.Texto
import com.aio.ui.flexCss
import com.aio.ui.absolutoCss
import com.aio.ui.margenAutoCss
import com.aio.ui.pesoCss
import com.aio.ui.texto
import com.aio.ui.titulo

/** Lo que hacen los controles de la Biblioteca (los pone la app). */
class AccionesBiblioteca(
    val alAbrir: (JuegoBiblioteca) -> Unit = {},
    val alAgregarApp: () -> Unit = {},
)

/** Clave de enfoque de la portada de un juego. */
fun claveJuego(j: JuegoBiblioteca) = "juego:${j.id}"

/**
 * Biblioteca de Juegos (lo de abajo de las pestañas). Ilustración: diseno/ilustraciones/JuegosBiblioteca.dc.html.
 * Barra (buscar, filtros, orden, tamaño, agregar juegos), la línea de lo que se está viendo, las portadas y, si está
 * abierto, el panel «Filtrar y ordenar» de 390 a la derecha.
 *
 * [visibles] ya viene filtrado y ordenado ([EstadoBiblioteca.aplicar]); [total] es cuántos hay con estos filtros.
 * [enfocadoSinMapa]: la portada enfocada cuando no hay mapa de enfoque (capturas de revisión).
 */
@Composable
fun BibliotecaJuegos(
    estado: EstadoBiblioteca,
    visibles: List<JuegoBiblioteca>,
    total: Int,
    modifier: Modifier = Modifier,
    acciones: AccionesBiblioteca = AccionesBiblioteca(),
    enfocadoSinMapa: Int? = null,
    /** Mensaje en lugar de las portadas (leyendo la biblioteca, sin juegos, nada con estos filtros). */
    aviso: String? = null,
    /** El mapa de enfoque del menú plano de orden mientras está abierto. */
    mapaMenu: com.aio.entrada.MapaEnfoque? = null,
) {
    var anclaMenu by remember { mutableStateOf(Offset.Zero) }
    CajaCss(modifier.fillMaxWidth()) {
    FilaCss(Modifier.fillMaxSize(), alinear = AlinearCss.Estirar) {
        val desplazar = rememberScrollState()
        ColumnaCss(
            Modifier.pesoCss(1f).verticalScroll(desplazar).padding(start = 32.dp, end = 32.dp, top = 6.dp, bottom = 32.dp),
            separacion = 14.dp,
        ) {
            BarraBiblioteca(estado, acciones) { anclaMenu = it }
            FilaCss(separacion = 8.dp) {
                val resumen = estado.resumen()
                Texto(
                    "$total ${if (total == 1) "juego" else "juegos"}" + if (resumen.isNotEmpty()) " · $resumen" else "",
                    texto(12.sp, color = AioColores.TextoSecundario),
                    sinCorte = true,
                )
                Texto("· la esquina dice dónde está instalado", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
            }
            if (aviso != null) Texto(aviso, texto(14.sp, color = AioColores.Apagado), Modifier.padding(top = 18.dp))
            // las primeras en el primer cuadro y las demás en los siguientes: con cientos de juegos, abrir no se detiene
            var compuestas by remember { mutableIntStateOf(PrimerasPortadas) }
            LaunchedEffect(visibles.size) { while (compuestas < visibles.size) { withFrameNanos { }; compuestas += PortadasPorCuadro } }
            val alAbrir by rememberUpdatedState(acciones.alAbrir)
            RejillaCss(1, autoLlenar = estado.tamano.ancho, separacion = 14.dp, separacionFilas = 16.dp) {
                for (i in 0 until minOf(compuestas, visibles.size)) key(visibles[i].id) { CeldaJuego(visibles[i], estado, i == enfocadoSinMapa) { alAbrir(it) } }
            }
        }
        if (estado.panelAbierto) PanelFiltrar(estado, total)
    }
    if (estado.menuOrden) {
        var origen by remember { mutableStateOf(Offset.Zero) }
        Box(Modifier.fillMaxSize().onGloballyPositioned { origen = it.positionInRoot() }) {
            CompositionLocalProvider(LocalMapaEnfoque provides mapaMenu) {
                MenuPlano(
                    "Ordenar por",
                    estado.ordenesOfrecidos().map { OpcionMenu(it.name, it.titulo, it == estado.orden) },
                    { o -> estado.orden = OrdenBiblioteca.valueOf(o.id); estado.menuOrden = false },
                    Modifier.offset { IntOffset((anclaMenu.x - origen.x).roundToInt(), (anclaMenu.y - origen.y).roundToInt() + 6) }.zIndex(5f),
                )
            }
        }
    }
    }
}

/** Cuántas veces se compuso una portada de la Biblioteca (lo lee la prueba de fluidez). */
internal object MedidorBiblioteca { @Volatile var celdas = 0 }

private const val PrimerasPortadas = 72
private const val PortadasPorCuadro = 16

/** Un juego de la Biblioteca. Su enfoque se lee aquí: al moverlo no se vuelven a componer los demás. */
@Composable
private fun CeldaJuego(j: JuegoBiblioteca, estado: EstadoBiblioteca, enfocadoSinMapa: Boolean, alAbrir: (JuegoBiblioteca) -> Unit) {
    val mapa = LocalMapaEnfoque.current
    val clave = claveJuego(j)
    val enfocada by remember(mapa, clave, enfocadoSinMapa) { derivedStateOf { if (mapa != null) mapa.enfocado == clave else enfocadoSinMapa } }
    androidx.compose.runtime.SideEffect { MedidorBiblioteca.celdas++ }
    // su imagen se lee solo si está en pantalla o a punto de entrar
    var cerca by remember { mutableStateOf(false) }
    PortadaJuego(
        j,
        estado.tamano,
        enfocada = enfocada,
        modifier = Modifier.alAcercarse { cerca = it }.accion(clave, 12.dp, anillo = false) { alAbrir(j) },
        conTienda = estado.conTienda,
        conAmigos = estado.conAmigos,
        animada = enfocada && estado.animadas,
        cargar = cerca,
    )
    LaunchedEffect(cerca, j.portada == null) { if (cerca && j.portada == null) estado.alVerSinPortada(j) }
}

/** Fila de arriba: buscar (crece), Filtros con cuántos hay, orden, S/M/L y Agregar juegos. */
@Composable
private fun BarraBiblioteca(estado: EstadoBiblioteca, acciones: AccionesBiblioteca, alAnclarMenu: (Offset) -> Unit) {
    val acento = LocalAioTema.current.acento
    FilaCss(separacion = 10.dp, envolver = true) {
        CampoBusqueda(
            estado.busqueda,
            "Buscar en tu biblioteca",
            { estado.busqueda = it },
            Modifier.flexCss(crecer = 1f, base = 260.dp, minimo = 200.dp),
        )
        Boton(Modifier.accion("filtros", 12.dp) { estado.menuOrden = false; estado.panelAbierto = !estado.panelAbierto }, fondo = acento) {
            AioIcono(AioIconos.i059, AioColores.Texto, 17.dp)
            Texto("Filtros", texto(14.sp, FontWeight.Bold), sinCorte = true)
            val n = estado.cuantosFiltros
            if (n > 0) {
                CajaCss(Modifier.clip(RoundedCornerShape(999.dp)).background(Color.White).padding(horizontal = 7.dp)) {
                    Texto("$n", texto(12.sp, FontWeight.Bold, AioColores.Fondo), sinCorte = true)
                }
            }
        }
        Boton(
            Modifier.accion("orden", 12.dp) { estado.panelAbierto = false; estado.menuOrden = !estado.menuOrden }
                .onGloballyPositioned { alAnclarMenu(it.positionInRoot() + Offset(0f, it.size.height.toFloat())) },
        ) {
            AioIcono(AioIconos.Lista, AioColores.Texto, 17.dp)
            Texto(estado.orden.titulo, texto(14.sp), sinCorte = true)
        }
        FilaCss(Modifier.clip(RoundedCornerShape(12.dp)).background(AioColores.Tarjeta).padding(4.dp), separacion = 4.dp) {
            TamanoPortadas.entries.filter { it.letra != null }.forEach { t ->
                ChipJuegos(
                    t.letra!!, estado.tamano == t,
                    Modifier.accion("tamano:${t.name}", 999.dp) { estado.tamano = t },
                    relleno = PaddingValues(vertical = 6.dp, horizontal = 10.dp),
                )
            }
        }
        Boton(Modifier.accion("agregarApp", 12.dp, alElegir = acciones.alAgregarApp)) {
            AioIcono(AioIconos.Mas, AioColores.Texto, 17.dp)
            Texto("Agregar juegos", texto(14.sp), sinCorte = true)
        }
    }
}

/**
 * Caja de búsqueda (alto 42, radio 12, fondo #141821, relleno 0 14, lupa de 18 y separación 8). Lo que se ve es un
 * Texto (en la línea base del navegador); el campo para escribir va encima, sin color, y solo pone el cursor.
 * Con la cruceta y A se empieza a escribir.
 */
@Composable
fun CampoBusqueda(
    valor: String,
    indicacion: String,
    alCambiar: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** 42 en la Biblioteca; 44 en Descubrir y Descargas. */
    alto: Dp = 42.dp,
) {
    val pedir = remember { FocusRequester() }
    FilaCss(
        modifier.accion("buscar", 12.dp) { runCatching { pedir.requestFocus() } }
            .height(alto).clip(RoundedCornerShape(12.dp)).background(AioColores.Tarjeta).padding(horizontal = 14.dp),
        separacion = 8.dp,
    ) {
        AioIcono(AioIconos.Buscar, AioColores.Apagado, 18.dp)
        val estilo = texto(14.sp, color = if (valor.isEmpty()) AioColores.Apagado else AioColores.Texto)
        CampoTexto(valor, valor.ifEmpty { indicacion }, estilo, alCambiar, Modifier.pesoCss(1f), pedir, etiquetaListo = "Buscar")
    }
}

/**
 * Caja para escribir: lo que se ve es un Texto colocado como en el navegador ([visible]: el valor o la indicación);
 * el campo de verdad va encima, del mismo tamaño y sin color, y solo pone el cursor y recibe el teclado.
 */
@Composable
fun CampoTexto(
    valor: String,
    visible: String,
    estilo: androidx.compose.ui.text.TextStyle,
    alCambiar: (String) -> Unit,
    modifier: Modifier = Modifier,
    pedir: FocusRequester? = null,
    /** Enter en el campo (null: nada). */
    alEnter: (() -> Unit)? = null,
    /** Lo que dice la tecla de confirmar del teclado en pantalla («Buscar» en una búsqueda). */
    etiquetaListo: String = "Listo",
    /** false: la pantalla ya trae su propio teclado (los de Cine) y este no se abre solo. */
    tecladoEnPantalla: Boolean = true,
    /** Una clave o contraseña: el teclado en pantalla tampoco la enseña. */
    oculto: Boolean = false,
) {
    // el teclado en pantalla escribe aquí cuando el campo recibe el foco con el control (el teclado físico no cambia)
    val teclado = com.aio.teclado.rememberCampoTeclado(valor, alCambiar, etiquetaListo, oculto = oculto, alListo = alEnter)
    CajaCss(modifier) {
        Texto(visible, estilo, sinCorte = true)
        BasicTextField(
            value = teclado.valorCampo,
            onValueChange = teclado::alCambiarCampo,
            singleLine = true,
            textStyle = estilo.copy(color = Color.Transparent),
            cursorBrush = SolidColor(AioColores.Texto),
            modifier = Modifier.absolutoCss(izquierda = 0.dp, derecha = 0.dp, arriba = 0.dp, abajo = 0.dp)
                .marcarCampoDeTexto()
                .let { if (tecladoEnPantalla) it.then(teclado.modificador) else it }
                .let { if (pedir != null) it.focusRequester(pedir) else it }
                .let { m ->
                    if (alEnter == null) m else m.onPreviewKeyEvent { ev ->
                        if (ev.type == androidx.compose.ui.input.key.KeyEventType.KeyDown && ev.key == androidx.compose.ui.input.key.Key.Enter) { alEnter(); true } else false
                    }
                },
        )
    }
}

/**
 * Panel de filtros de la Biblioteca: plano (fondo liso, sin animaciones), a la derecha; cada grupo con su título y sus
 * chips; abajo «Quitar filtros» y «Ver N juegos». El orden tiene su propio menú (botón «Orden»).
 */
@Composable
private fun PanelFiltrar(estado: EstadoBiblioteca, total: Int) {
    PanelPlano("Filtros", total, alQuitar = { estado.quitarFiltros() }, alCerrar = { estado.panelAbierto = false }) {
        GrupoPlano("Mostrar") {
            Mostrar.entries.forEach { m -> ChipPlano("f:mostrar:${m.name}", m.titulo, estado.mostrar == m) { estado.mostrar = m } }
        }
        GrupoPlano("Tienda o lanzador") {
            FiltroTienda.entries.forEach { t -> ChipPlano("f:tienda:${t.name}", t.titulo, t in estado.tiendas) { estado.tiendas = estado.tiendas.alternar(t) } }
        }
        GrupoPlano("Categoría") {
            Categoria.entries.forEach { c -> ChipPlano("f:categoria:${c.name}", c.titulo, c in estado.categorias) { estado.categorias = estado.categorias.alternar(c) } }
        }
        GrupoPlano("Tiempo jugado") {
            TiempoJugado.entries.forEach { t -> ChipPlano("f:tiempo:${t.name}", t.titulo, t in estado.tiempos) { estado.tiempos = estado.tiempos.alternar(t) } }
        }
        GrupoPlano("Calificación de la comunidad") {
            FiltroCalificacion.entries.forEach { c ->
                ChipPlano("f:calificacion:${c.name}", c.titulo, c in estado.calificaciones) { estado.calificaciones = estado.calificaciones.alternar(c) }
            }
        }
    }
}

