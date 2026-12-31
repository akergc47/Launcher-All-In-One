package com.aio.inicio

import com.aio.ui.velo
import com.aio.ui.sombraHorneada
import com.aio.ui.fondoHorneado
import androidx.compose.foundation.layout.widthIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.CoroutineStart
import com.aio.entrada.arrastrable
import com.aio.entrada.Toque
import com.aio.entrada.Arrastre
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.gestures.Orientation
import com.aio.shell.BarraBotones
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import com.aio.entrada.verticalConDedo
import com.aio.guias.anclaGuia
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.datos.EstiloFiltro
import com.aio.datos.GrupoFiltro
import com.aio.datos.JuegoCarrusel
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.accion
import com.aio.shell.AltoQuitado
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.Avatar
import com.aio.ui.Boton
import com.aio.ui.BotonIcono
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.EaseInOutCss
import com.aio.ui.FilaCss
import com.aio.ui.Insignia
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.LocalSombraTexto
import com.aio.ui.Sombra
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.contornoCss
import com.aio.ui.degradadoRadialElipse
import com.aio.ui.medida
import com.aio.ui.reflejoCss
import com.aio.ui.rellenar
import com.aio.ui.sombraTextoCss
import com.aio.ui.texto
import com.aio.ui.titulo
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/** Fondo del Carrusel: radial-gradient(80% 60% at 50% 40%, #3B2A6A, #0B0D12 70%). */
@Composable
fun FondoCarrusel() {
    Box(
        Modifier.fillMaxSize().fondoHorneado {
            drawRect(AioColores.Fondo)
            degradadoRadialElipse(0.8f, 0.6f, 0.5f, 0.4f, Color(0xFF3B2A6A), 0.7f)
        },
    )
}

/** Lo que hacen el mouse y los botones del Inicio (los pone la app; en las capturas no hacen nada). */
class AccionesCarrusel(
    /** Clic en una portada que no es la enfocada: la enfoca. */
    val alEnfocar: (Int) -> Unit = {},
    /** Clic en la enfocada o «Detalles»: la página del juego. */
    val alDetalles: () -> Unit = {},
    val alJugar: () -> Unit = {},
    val alFavorito: () -> Unit = {},
    /** El botón de filtro: abre o cierra el panel. */
    val alFiltro: () -> Unit = {},
    /** Elegir o quitar una opción de un grupo del panel. */
    val alAlternar: (grupo: String, opcion: String) -> Unit = { _, _ -> },
    val alQuitarFiltros: () -> Unit = {},
    /** «Aplicar»: cierra el panel (los filtros ya se ven aplicados detrás). */
    val alAplicar: () -> Unit = {},
    /** La rueda del mouse sobre el carrusel: −1 a la izquierda, 1 a la derecha. */
    val alRueda: (Int) -> Unit = {},
)

/** Hasta dónde quedan las portadas de los lados: más allá de ±8 del enfoque no se componen (no se ven). */
private const val Alcance = 8

/**
 * Inicio · Carrusel. Ilustración: diseno/ilustraciones/InicioCarrusel.dc.html, sin la barra de arriba (todo sube 50 y,
 * en pantallas más altas que 810, el carrusel y su ficha se centran). Portadas grandes en carrusel con reflejo (las de
 * los lados más chicas y oscuras), el enfocado al centro;
 * abajo a la izquierda, junto a los botones, las series que están por estrenarse ([aviso]). El panel de filtros de la derecha está escondido hasta que se
 * pulsa el botón de filtro; mientras está abierto el carrusel se corre a la izquierda.
 *
 * Fluidez: el carrusel se desliza a su lugar con un resorte (también al mantener una dirección); la posición se lee
 * solo al acomodar y dibujar, así que moverse no vuelve a componer las portadas (solo las dos que cambian de enfoque).
 * [animar]: false en las capturas (todo queda en su lugar desde el primer cuadro). [comoIlustracion]: solo para la
 * revisión con medir.py: todo en el lugar de la ilustración (con el hueco de la barra de antes y sin correr el carrusel
 * al abrir el panel), para comprobar que portadas, ficha y panel siguen midiendo lo mismo.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun InicioCarrusel(
    juegos: List<JuegoCarrusel>,
    enfocado: Int,
    filtros: List<GrupoFiltro>,
    modifier: Modifier = Modifier,
    estado: EstadoCarrusel = remember { EstadoCarrusel() },
    acciones: AccionesCarrusel = AccionesCarrusel(),
    animar: Boolean = true,
    comoIlustracion: Boolean = false,
    /** Las series que están por estrenarse (abajo a la izquierda); null: no hay nada que avisar. */
    aviso: AvisoInicio? = null,
    /** La barra de pestañas de Juegos, arriba (null: sin ella, en las capturas sueltas). */
    barra: (@Composable () -> Unit)? = null,
) {
    // la posición del carrusel (en portadas): sigue al enfocado con un resorte, sin saltos aunque cambie a medio camino
    val posicion = remember { Animatable(enfocado.toFloat()) }
    val dedo = remember { DedoCarrusel() }
    LaunchedEffect(enfocado, animar) {
        if (!animar) posicion.snapTo(enfocado.toFloat())
        // el enfoque lo está moviendo el dedo: las portadas ya van con él
        else if (dedo.moviendo && dedo.puesto == enfocado) Unit
        else posicion.animateTo(enfocado.toFloat(), spring(dampingRatio = 0.92f, stiffness = 420f))
    }
    // con el panel abierto el carrusel se centra en lo que queda a su izquierda
    val corrimiento = remember { Animatable(0f) }
    // con series por estrenarse a la izquierda, en lo que queda a su derecha
    LaunchedEffect(estado.panelAbierto, aviso != null, animar) {
        val destino = if (comoIlustracion) 0f else if (estado.panelAbierto) -(340f + 32f) / 2f else if (aviso != null) FinAvisos.value / 2f else 0f
        if (!animar) corrimiento.snapTo(destino) else corrimiento.animateTo(destino, tween(260, easing = EaseInOutCss))
    }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val ancho = maxWidth
        // la ilustración mide 810 de alto; sin la barra de arriba todo sube 50 y, si sobra alto, el bloque se centra
        // (con la barra de pestañas sube menos: las portadas quedan debajo de ella)
        val quitado = if (comoIlustracion) 0.dp else if (barra != null) 14.dp else AltoQuitado
        val dy = if (comoIlustracion) 0.dp else ((maxHeight.value - 810f) / 2f).coerceAtLeast(0f).dp - quitado
        // lo que sobra de alto a cada lado de la ilustración: el velo de las orillas también lo cubre, para que no se le vea el corte
        val sobra = if (comoIlustracion) 0f else ((maxHeight.value - 810f) / 2f).coerceAtLeast(0f)
        val lugarCarrusel = Modifier.absolutoCss(izquierda = 0.dp, derecha = 0.dp, arriba = 115.dp + dy, alto = 560.dp)
        run {
            CajaCss(Modifier.fillMaxSize()) {
                FondoCarrusel()
                Carrusel(
                    juegos, enfocado, ancho.value, posicion, corrimiento,
                    lugarCarrusel.arrastrable(arrastreCarrusel(dedo, posicion, juegos.lastIndex, alEnfocar = acciones.alEnfocar)).onPointerEvent(PointerEventType.Scroll) { ev ->
                        // en Windows el arrastre del dedo también llega como vueltas de la rueda
                        if (Toque.reciente(150)) return@onPointerEvent
                        val d = ev.changes.firstOrNull()?.scrollDelta ?: return@onPointerEvent
                        val paso = if (abs(d.y) >= abs(d.x)) d.y else d.x
                        if (paso != 0f) acciones.alRueda(if (paso > 0) 1 else -1)
                    },
                    acciones, sobra,
                )
                if (juegos.isEmpty()) {
                    CajaCss(Modifier.absolutoCss(izquierda = 0.dp, derecha = 0.dp, arriba = 330.dp + dy), alineacion = Alignment.Center) { SinJuegos(estado) }
                }
                val conAvisos = aviso != null && !estado.panelAbierto
                // las portadas de la izquierda se apagan detrás de las series
                if (conAvisos) Box(
                    Modifier.absolutoCss(arriba = 0.dp, izquierda = 0.dp, abajo = 0.dp, ancho = FinAvisos + 150.dp)
                        .velo(0f to AioColores.Fondo.copy(alpha = 0.96f), 0.6f to AioColores.Fondo.copy(alpha = 0.88f), 1f to AioColores.Fondo.copy(alpha = 0f)),
                )
                FichaCarrusel(
                    juegos.getOrNull(enfocado), estado, acciones, corrimiento,
                    Modifier.absolutoCss(izquierda = 0.dp, derecha = 0.dp, arriba = 616.dp + dy), if (conAvisos) (ancho - FinAvisos - MargenAvisos).coerceAtLeast(320.dp) else null,
                )
                barra?.let { Box(Modifier.absolutoCss(izquierda = 0.dp, derecha = 0.dp, arriba = 0.dp)) { it() } }
                BarraBotones(
                    pistasDe(estado, arriba = false, conAviso = aviso != null),
                    Modifier.absolutoCss(izquierda = 0.dp, derecha = 0.dp, abajo = 0.dp),
                )
                // con el panel de filtros los botones se corren hacia ahí
                if (aviso != null && conAvisos) AvisosEstreno(
                    aviso, if (estado.zona == ZonaCarrusel.Aviso) estado.aviso else null, Modifier.absolutoCss(izquierda = MargenAvisos, abajo = AbajoAvisos), animacion = animar,
                )
                PanelFiltros(
                    filtros, estado.panelAbierto, acciones,
                    Modifier.absolutoCss(derecha = 32.dp, arriba = if (comoIlustracion) 66.dp else if (barra != null) ArribaPanel else 24.dp, ancho = 340.dp),
                    altoMaximo = maxHeight - ArribaPanel - com.aio.shell.AltoBarraBotones - 8.dp,
                )
            }
        }
    }
}

/** Lo que el dedo le está haciendo al carrusel. */
internal class DedoCarrusel {
    /** Lo arrastra o sigue con su inercia. */
    var moviendo = false
    /** El juego al que llevó el enfoque. */
    var puesto = -1
    /** El último impulso (uno nuevo no lo apaga el que se cortó). */
    var gesto: Any? = null
}

/** Cuánto se separan los centros de dos portadas. */
private const val PasoPortadas = 105f

/** El carrusel con el dedo (o el ratón apretado): las portadas lo siguen, el enfoque va con la del centro y al soltarlo sigue con su inercia hasta una portada. */
@Composable
internal fun arrastreCarrusel(
    dedo: DedoCarrusel, posicion: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>, ultimo: Int,
    /** Cuánto (dp) separa a una de la siguiente. */
    paso: Float = PasoPortadas,
    alEnfocar: (Int) -> Unit,
): Arrastre {
    val alcance = rememberCoroutineScope()
    val pasoPx by rememberUpdatedState(paso * androidx.compose.ui.platform.LocalDensity.current.density)
    val fin by rememberUpdatedState(ultimo)
    val enfocar by rememberUpdatedState(alEnfocar)
    return remember(dedo, posicion) {
        var inercia: Job? = null
        var desde = 0f
        fun seguir() {
            val k = posicion.value.roundToInt().coerceIn(0, fin.coerceAtLeast(0))
            if (k != dedo.puesto) { dedo.puesto = k; enfocar(k) }
        }
        fun mover(x: Float) { alcance.launch(start = CoroutineStart.UNDISPATCHED) { posicion.snapTo(x) } }
        fun tomar() { dedo.gesto = null; dedo.moviendo = true; dedo.puesto = posicion.value.roundToInt(); desde = posicion.value; mover(desde) }
        Arrastre(Orientation.Horizontal).apply {
            alTocar = { (inercia?.isActive == true).also { if (it) tomar() } }
            alEmpezar = { tomar() }
            alMover = { px ->
                val d = -px / pasoPx
                mover(posicion.value + if (posicion.value + d in 0f..fin.toFloat()) d else d * 0.3f)
                seguir()
            }
            alSoltar = { vPx ->
                val v = -vPx / pasoPx
                val k = com.aio.cine.dondeQueda(FloatArray(fin + 2) { it.toFloat() }, posicion.value, v, desde, empujon = 2.5f)
                val esta = Any().also { dedo.gesto = it }
                inercia = alcance.launch(start = CoroutineStart.UNDISPATCHED) {
                    try { posicion.animateTo(k.toFloat(), spring(dampingRatio = 1f, stiffness = 130f), initialVelocity = v) { seguir() } }
                    finally { if (dedo.gesto === esta) dedo.moviendo = false }
                }
            }
        }
    }
}

/** Escala de cada portada según su distancia al centro (la del centro 1.14). */
private val Escalas = listOf(1.14f, 0.9f, 0.8f, 0.7f, 0.6f, 0.5f, 0.42f)

/** La escala a [d] portadas del centro, sin saltos entre una y otra (d puede ser 0.37 a medio camino). */
private fun escalaA(d: Float): Float {
    val i = floor(d).toInt().coerceIn(0, Escalas.lastIndex)
    val j = (i + 1).coerceAtMost(Escalas.lastIndex)
    val t = (d - i).coerceIn(0f, 1f)
    return Escalas[i] + (Escalas[j] - Escalas[i]) * t
}

/**
 * El carrusel: portadas de 240×340 a 105 de distancia (left: calc(50% + 105·k − 120)), más chicas y oscuras hacia
 * los lados, y un velo que oscurece las orillas entre las de los lados y la del centro. k es la distancia a la
 * [posicion] animada (no al enfocado): cada cuadro solo se vuelve a acomodar y dibujar.
 */
@Composable
private fun Carrusel(
    juegos: List<JuegoCarrusel>,
    enfocado: Int,
    anchoPantalla: Float,
    posicion: Animatable<Float, *>,
    corrimiento: Animatable<Float, *>,
    modifier: Modifier,
    acciones: AccionesCarrusel? = null,
    /** Cuántos dp más, arriba y abajo, cubre el velo de las orillas. */
    sobra: Float = 0f,
) {
    SideEffect { MedidorCarrusel.composiciones++ }
    val pos = posicion.asState()
    val corre = corrimiento.asState()
    // de cuáles portadas hay que dibujar: las de ±Alcance alrededor del enfocado (al moverse, el rango cambia una a la vez)
    val desde = (enfocado - Alcance).coerceAtLeast(0)
    val hasta = (enfocado + Alcance).coerceAtMost(juegos.lastIndex)
    val indices = if (juegos.isEmpty()) IntRange.EMPTY else desde..hasta
    // las imágenes de las que siguen se decodifican antes de que entren
    PrecargarPortadas(juegos, enfocado)
    val densidad = androidx.compose.ui.platform.LocalDensity.current
    // el clic se arma una vez por portada (con lo más nuevo leído al tocar): así moverse no cambia el Modifier de las
    // portadas que no cambian de enfoque y no se vuelven a componer
    val accionesAhora by rememberUpdatedState(acciones)
    val enfocadoAhora by rememberUpdatedState(enfocado)
    Layout(
        content = {
            for (i in indices) key(juegos[i].id ?: juegos[i].nombre, i) {
                val clic = remember(acciones == null) {
                    if (acciones == null) Modifier
                    else Modifier.clickable(MutableInteractionSource(), null) {
                        val a = accionesAhora ?: return@clickable
                        if (i == enfocadoAhora) a.alDetalles() else a.alEnfocar(i)
                    }
                }
                PortadaCarrusel(juegos[i], i, pos, enfocada = i == enfocado, modifier = clic)
            }
            // velo de las orillas (z-index 7: encima de las de los lados, debajo de la del centro)
            Box(
                Modifier.velo(
                    0f to AioColores.Fondo.copy(alpha = 0.9f), 0.35f to AioColores.Fondo.copy(alpha = 0f),
                    0.65f to AioColores.Fondo.copy(alpha = 0f), 1f to AioColores.Fondo.copy(alpha = 0.9f),
                ),
            )
        },
        modifier = modifier,
    ) { medibles, restr ->
        val anchoPortada = (240 * densidad.density).roundToInt()
        val altoPortada = (340 * densidad.density).roundToInt()
        val portadas = medibles.dropLast(1).map { it.measure(Constraints.fixed(anchoPortada, altoPortada)) }
        val sobraPx = (sobra * densidad.density).roundToInt()
        val velo = medibles.last().measure(Constraints.fixed(restr.maxWidth, restr.maxHeight + 2 * sobraPx))
        layout(restr.maxWidth, restr.maxHeight) {
            // la posición se lee aquí: al animarse solo se vuelven a colocar (no a componer)
            val p = pos.value
            val centro = (anchoPantalla / 2f + corre.value) * densidad.density
            val arriba = (120 * densidad.density).roundToInt()
            portadas.forEachIndexed { n, pl ->
                val i = indices.first + n
                val k = i - p
                val x = centro + PasoPortadas * densidad.density * k - anchoPortada / 2f
                val z = if (abs(k) < 0.5f) 10f else 7f - abs(k)
                pl.place(x.roundToInt(), arriba, z)
            }
            // con las series a la izquierda, las orillas son las de lo que queda
            velo.place((corre.value.coerceAtLeast(0f) * densidad.density).roundToInt(), -sobraPx, 7f)
        }
    }
}

/** Decodifica antes de tiempo las portadas de ±12 alrededor del enfocado (al tamaño en que se dibujan). */
@Composable
private fun PrecargarPortadas(juegos: List<JuegoCarrusel>, enfocado: Int) {
    val densidad = androidx.compose.ui.platform.LocalDensity.current
    val (w, h) = with(densidad) { AnchoImagen.roundToPx() to AltoImagen.roundToPx() }
    LaunchedEffect(juegos, enfocado, w, h) {
        val cerca = ((enfocado - 12).coerceAtLeast(0)..(enfocado + 12).coerceAtMost(juegos.lastIndex))
            .sortedBy { abs(it - enfocado) }
        for (i in cerca) juegos[i].portada?.let { com.aio.ui.cargarImagenEscalada(it, w, h) }
    }
}

/** Las portadas se decodifican al tamaño de la enfocada (240×340 a 1.14). */
private val AnchoImagen: Dp = (240 * 1.14f).dp
private val AltoImagen: Dp = (340 * 1.14f).dp

/**
 * Portada del carrusel (radio 16, reflejo de 8 abajo). La que llega al centro crece a 1.14 y toma el contorno blanco de
 * 4 a 4 de distancia (que se enciende y apaga según qué tan cerca está); la enfocada lleva la sombra 0 30 60 al 60 % y
 * no lleva nombre; en reposo no se mueve nada. Las de los lados, brillo al 60 %. Escala, contorno y brillo se leen de [pos] al dibujar.
 */
@Composable
private fun PortadaCarrusel(j: JuegoCarrusel, indice: Int, pos: State<Float>, enfocada: Boolean, modifier: Modifier) {
    SideEffect { MedidorCarrusel.portadas++ }
    val forma = RoundedCornerShape(16.dp)
    var m = modifier
        .graphicsLayer {
            val e = escalaA(abs(indice - pos.value))
            scaleX = e; scaleY = e
        }
        .medida("caja", "cov")
        .drawWithContent {
            drawContent()
            // outline: 4px solid #fff; outline-offset: 4px (sigue el radio); se enciende al llegar al centro
            val a = (1f - abs(indice - pos.value) * 1.6f).coerceIn(0f, 1f)
            if (a > 0f) {
                val g = 4.dp.toPx()
                val o = 4.dp.toPx() + g / 2
                drawRoundRect(
                    Color.White.copy(alpha = a), Offset(-o, -o), Size(size.width + 2 * o, size.height + 2 * o),
                    CornerRadius(16.dp.toPx() + o), style = Stroke(g),
                )
            }
        }
    if (enfocada) m = m.sombraHorneada(16f, 130f, Sombra(Color.Black.copy(alpha = 0.6f), y = 30f, desenfoque = 60f))
    m = m.reflejoCss(8.dp, 0.7f, 0.18f, 16.dp) { 1f - 0.4f * abs(indice - pos.value).coerceAtMost(1f) }.clip(forma)
    m = m.background(j.color)
    CompositionLocalProvider(LocalSombraTexto provides sombraTextoCss(Color.Black.copy(alpha = 0.6f), 0f, 1f, 3f)) {
        CajaCss(m) {
            j.portada?.let { com.aio.ui.ImagenPortadaEscalada(it, AnchoImagen, AltoImagen, Modifier.fillMaxSize(), seEncoge = true) }
            if (!enfocada) {
                CajaCss(Modifier.fillMaxSize().padding(10.dp), alineacion = Alignment.BottomStart) {
                    Texto(j.nombre, texto(13.sp, FontWeight.Bold, Color.White, interlineado = 15.6.sp))
                }
            }
            if (j.oculto) EtiquetaOculto(Modifier.absolutoCss(izquierda = 6.dp, arriba = 6.dp))
            CajaCss(Modifier.fillMaxSize().padding(6.dp), alineacion = Alignment.TopEnd) {
                Insignia(j.tienda.insignia, j.tienda.color)
            }
            if (j.amigos.isNotEmpty()) {
                FilaCss(Modifier.absolutoCss(derecha = 8.dp, abajo = 8.dp).padding(start = 7.dp)) {
                    j.amigos.forEach { (letras, color) -> Avatar(letras, color, cursiva = true, enPortada = true) }
                }
            }
        }
    }
}

/**
 * Nombre del enfocado (Space Grotesk 40), géneros, modos y la fila de botones: filtro, Jugar, Detalles y favorito.
 * Con el enfoque en la fila (↓ desde el carrusel) el botón elegido lleva el anillo blanco.
 */
@Composable
private fun FichaCarrusel(j: JuegoCarrusel?, estado: EstadoCarrusel, acciones: AccionesCarrusel, corrimiento: Animatable<Float, *>, modifier: Modifier, anchoMax: Dp? = null) {
    val acento = LocalAioTema.current.acento
    val corre = corrimiento.asState()
    ColumnaCss(modifier.graphicsLayer { translationX = corre.value * density }, separacion = 6.dp, alinear = AlinearCss.Centro) {
        if (j != null) {
            val nombre = titulo(40.sp, espaciado = (-0.5).sp)
            // con las series a la izquierda hay menos lugar: un nombre largo se hace más chico
            if (anchoMax == null) Texto(j.nombre, nombre, sinCorte = true) else com.aio.cine.TextoQueCabe(j.nombre, nombre, anchoMax, minimo = 0.55f)
            FilaCss(if (anchoMax == null) Modifier else Modifier.widthIn(max = anchoMax), separacion = 12.dp, justificar = Justificar.Centro, envolver = true) {
                if (j.generos.isNotBlank()) Texto(j.generos, texto(14.sp, color = AioColores.Apagado), sinCorte = true)
                if (j.modos.isNotBlank()) {
                    CajaCss(Modifier.clip(RoundedCornerShape(999.dp)).background(AioColores.Boton).padding(horizontal = 10.dp, vertical = 4.dp)) {
                        Texto(j.modos, texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
                    }
                }
            }
        }
        val enFila = estado.zona == ZonaCarrusel.Acciones
        fun Modifier.anillo(a: AccionCarrusel, radio: Dp) = if (enFila && estado.accion == a) this.contornoCss(3.dp, Color.White, radio, 2.dp) else this
        fun Modifier.tocar(a: AccionCarrusel, hacer: () -> Unit) = this.composed {
            clickable(remember { MutableInteractionSource() }, null) {
                estado.accion = a
                hacer()
            }
        }
        FilaCss(Modifier.padding(top = 10.dp), separacion = 10.dp) {
            BotonFiltro(
                estado, Modifier.anillo(AccionCarrusel.Filtro, 12.dp).tocar(AccionCarrusel.Filtro, acciones.alFiltro),
                fondo = if (estado.panelAbierto || estado.hayFiltros) acento.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.12f),
            )
            Boton(
                Modifier.anillo(AccionCarrusel.Jugar, 12.dp).tocar(AccionCarrusel.Jugar, acciones.alJugar),
                fondo = acento, relleno = PaddingValues(vertical = 12.dp, horizontal = 26.dp),
            ) {
                AioIcono(AioIconos.Jugar, AioColores.Texto, 18.dp)
                Texto("Jugar", texto(15.sp, FontWeight.Bold), sinCorte = true)
            }
            Boton(Modifier.anillo(AccionCarrusel.Detalles, 12.dp).tocar(AccionCarrusel.Detalles, acciones.alDetalles)) {
                Texto("Detalles", texto(14.sp), sinCorte = true)
            }
            val fav = j?.favorito == true
            BotonIcono(
                if (fav) rellenar(AioIconos.Corazon) else AioIconos.Corazon,
                Modifier.anillo(AccionCarrusel.Favorito, 12.dp).tocar(AccionCarrusel.Favorito, acciones.alFavorito),
                color = if (fav) AioColores.Rojo else AioColores.TextoSecundario,
                fondo = AioColores.Boton,
            )
        }
    }
}

/** Las indicaciones de abajo según dónde está el enfoque. [arriba]: los botones del juego están encima de la fila (Brasa). */
internal fun pistasDe(estado: EstadoCarrusel, arriba: Boolean, conAviso: Boolean, /** Las series por estrenarse quedan a la derecha de los botones. */ seriesDerecha: Boolean = arriba): List<com.aio.shell.Pista> = when {
    estado.panelAbierto -> com.aio.shell.PistasFiltros
    estado.zona == ZonaCarrusel.Acciones -> com.aio.shell.pistasInicioAcciones(arriba, conAviso, seriesDerecha)
    estado.zona == ZonaCarrusel.Aviso -> if (estado.aviso == VerMasAvisos) com.aio.shell.pistasInicioVerMas(seriesDerecha) else com.aio.shell.pistasInicioAviso(seriesDerecha)
    else -> com.aio.shell.pistasInicio(arriba)
}

/** Dónde empieza el panel de filtros: debajo de la barra de pestañas. */
internal val ArribaPanel = 80.dp

/** El botón de filtro: con algo puesto dice qué («Instalados», «Steam +1»), para que se note que no se ven todos. */
@Composable
internal fun BotonFiltro(estado: EstadoCarrusel, modifier: Modifier, fondo: Color, forma: RoundedCornerShape = RoundedCornerShape(12.dp), alto: Dp = 40.dp) {
    val m = modifier.anclaGuia(com.aio.guias.Guias.AnclaFiltro)
    val resumen = estado.resumenFiltros
    if (resumen == null) { Box(m.medida("caja", "ib").size(alto).clip(forma).background(fondo), contentAlignment = Alignment.Center) { AioIcono(AioIconos.Filtro, AioColores.Texto, 20.dp) }; return }
    Boton(m.height(alto), fondo = fondo, forma = forma, relleno = PaddingValues(horizontal = 13.dp)) {
        AioIcono(AioIconos.Filtro, AioColores.Texto, 20.dp)
        Texto(resumen, texto(14.sp, FontWeight.SemiBold), sinCorte = true)
    }
}

/** Lo que se dice cuando los filtros no dejan ningún juego. */
@Composable
internal fun SinJuegos(estado: EstadoCarrusel) = Texto(
    if (estado.filtrosPuestos == listOf(MostrarCarrusel.Instalados.titulo)) "No tienes juegos instalados. En Filtros puedes ver todos." else "Ningún juego coincide con estos filtros.",
    texto(16.sp, color = AioColores.TextoSecundario), sinCorte = true,
)

/** La etiqueta de un juego que ocultaste del Inicio (solo se ve con el filtro «Ocultos»). */
@Composable
internal fun EtiquetaOculto(modifier: Modifier = Modifier) = Box(modifier.clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.72f)).padding(horizontal = 8.dp, vertical = 3.dp)) {
    Texto("Oculto", texto(11.sp, FontWeight.Bold, AioColores.TextoSecundario), sinCorte = true)
}

/**
 * Panel de filtros (plano, 340 de ancho, radio 18, relleno 16, separación 14): escondido hasta que se pulsa el botón de
 * filtro; sin vidrio ni animación (aparece y desaparece). Los chips se eligen con la cruceta y A o con clic (el carrusel
 * de atrás cambia al momento); abajo, «Quitar filtros» y «Aplicar», que lo cierra (B también).
 */
@Composable
internal fun PanelFiltros(grupos: List<GrupoFiltro>, abierto: Boolean, acciones: AccionesCarrusel, modifier: Modifier, /** Si no cabe, se desplaza. */ altoMaximo: Dp = Dp.Infinity) {
    if (!abierto) return
    val mapa = LocalMapaEnfoque.current
    CajaCss(modifier.clip(RoundedCornerShape(18.dp)).background(Color(0xFF141821))) {
        ColumnaCss(Modifier.fillMaxWidth().then(if (altoMaximo == Dp.Infinity) Modifier else Modifier.heightIn(max = altoMaximo).verticalConDedo(rememberScrollState())).padding(16.dp), separacion = 14.dp) {
            grupos.forEach { g ->
                ColumnaCss(separacion = 8.dp) {
                    Texto(g.titulo.uppercase(), texto(11.sp, FontWeight.Bold, AioColores.Apagado, espaciado = 0.6.sp), sinCorte = true)
                    FilaCss(separacion = 6.dp, envolver = true) {
                        g.opciones.forEach { o ->
                            Chip(o, o in g.elegidos, g.estilo, Modifier.accion("filtro:${g.titulo}:$o", 8.dp) { acciones.alAlternar(g.titulo, o) })
                        }
                    }
                }
            }
            // (en las capturas de revisión no hay mapa de enfoque: el panel queda como en la ilustración, sin estos botones)
            if (mapa != null) FilaCss(Modifier.fillMaxWidth().padding(top = 2.dp), separacion = 8.dp, justificar = Justificar.Fin) {
                Boton(Modifier.accion("filtro:quitar", 12.dp, alElegir = acciones.alQuitarFiltros)) {
                    Texto("Quitar filtros", texto(14.sp), sinCorte = true)
                }
                Boton(Modifier.accion("filtro:aplicar", 12.dp, alElegir = acciones.alAplicar), fondo = LocalAioTema.current.acento) {
                    Texto("Aplicar", texto(14.sp, FontWeight.Bold), sinCorte = true)
                }
            }
        }
    }
}

/** Un filtro: plano, de borde fino; el elegido lleva el borde y un tinte del color principal (y ✓ según el estilo del grupo). */
@Composable
fun Chip(texto: String, elegido: Boolean, estilo: EstiloFiltro = EstiloFiltro.Palomita, modifier: Modifier = Modifier) {
    val acento = LocalAioTema.current.acento
    val fondo = if (elegido) acento.copy(alpha = 0.16f) else Color.Transparent
    val forma = RoundedCornerShape(8.dp)
    val etiqueta = if (elegido && estilo == EstiloFiltro.Palomita) "✓ $texto" else texto
    Boton(
        modifier.border(1.dp, if (elegido) acento else com.aio.shell.BordePlano, forma),
        clase = "chip",
        fondo = fondo,
        forma = forma,
        relleno = PaddingValues(vertical = 7.dp, horizontal = 13.dp),
        separacion = 6.dp,
    ) {
        Texto(etiqueta, texto(13.sp, color = if (elegido) Color.White else AioColores.TextoSecundario), sinCorte = true)
    }
}

/** Cuántas veces se volvió a componer el carrusel y sus portadas (lo lee la prueba de fluidez). */
internal object MedidorCarrusel {
    @Volatile var composiciones = 0
    @Volatile var portadas = 0
    fun reiniciar() { composiciones = 0; portadas = 0 }
}
