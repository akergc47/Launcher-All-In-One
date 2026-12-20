package com.aio.musica

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.aio.entrada.ManejarMapa
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.accion
import com.aio.juegos.ChipJuegos
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.BarraProgreso
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.ImagenPortada
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.rellenar
import com.aio.ui.cargarImagen
import com.aio.ui.medida
import com.aio.ui.pesoCss
import com.aio.ui.texto
import com.aio.ui.titulo

/*
 * Las piezas que comparten las pantallas de Música (diseno/ilustraciones/Musica*.dc.html): la columna «Tu biblioteca»,
 * la barra de reproducción de abajo, el botón cuadrado «.ib» de otros tamaños, el deslizador y el clic derecho.
 */

/** Fondo de las columnas y del centro (#121212 en las ilustraciones). */
internal val FondoPanelMusica = Color(0xFF121212)
/** Fondo de los accesos rápidos, de la fila con el menú abierto y de los botones «.btn» de Música. */
internal val FondoGrisMusica = Color(0xFF2A2A2A)
/** Fondo del menú de clic derecho. */
internal val FondoMenuMusica = Color(0xFF282828)
internal val FondoMenuSeleccion = Color(0xFF3E3E3E)
internal val RielMusica = Color(0xFF3A3A3A)

/** Qué hay bajo cada control enfocable (para X y Menú). */
internal val LocalObjetivos = staticCompositionLocalOf<HashMap<Any, ObjetivoMenu>?> { null }

/** Un color estable por id para cuando no hay portada. */
fun colorMusica(id: String, color: Long? = null): Color {
    if (color != null) return Color(color)
    val colores = listOf(0xFF3D2E7A, 0xFF7A2E5A, 0xFF2E6A4E, 0xFF7A5A2E, 0xFF2E4A7A, 0xFF7A2E2E, 0xFF2E6A3A, 0xFF5A2E6A)
    return Color(colores[(id.hashCode() and 0x7fffffff) % colores.size])
}

/** El color de fondo para un color de portada: el mismo tono, un poco más apagado y oscuro (#2E4A7A → #2B3A5A). */
fun oscurecerMusica(c: Color): Color {
    val (h, s, l) = aHsl(c)
    return deHsl(h, s * 0.78f, l * 0.79f)
}

private fun aHsl(c: Color): Triple<Float, Float, Float> {
    val r = c.red; val g = c.green; val b = c.blue
    val mx = maxOf(r, g, b); val mn = minOf(r, g, b)
    val l = (mx + mn) / 2f
    if (mx == mn) return Triple(0f, 0f, l)
    val d = mx - mn
    val s = if (l > 0.5f) d / (2f - mx - mn) else d / (mx + mn)
    val h = when (mx) {
        r -> (g - b) / d + (if (g < b) 6f else 0f)
        g -> (b - r) / d + 2f
        else -> (r - g) / d + 4f
    } * 60f
    return Triple(h, s, l)
}

private fun deHsl(h: Float, s: Float, l: Float): Color {
    if (s == 0f) return Color(l, l, l)
    val q = if (l < 0.5f) l * (1f + s) else l + s - l * s
    val p = 2f * l - q
    fun f(t0: Float): Float {
        var t = t0
        if (t < 0f) t += 1f
        if (t > 1f) t -= 1f
        return when {
            t < 1f / 6f -> p + (q - p) * 6f * t
            t < 1f / 2f -> q
            t < 2f / 3f -> p + (q - p) * (2f / 3f - t) * 6f
            else -> p
        }
    }
    val hh = h / 360f
    return Color(f(hh + 1f / 3f), f(hh), f(hh - 1f / 3f))
}

/**
 * El color de una portada: el promedio de su imagen cuando ya se leyó (con una portada de verdad, el fondo de «Bloque»
 * y la cabecera del álbum salen de ella); mientras tanto, o sin portada, [base].
 */
@Composable
internal fun colorDePortada(portada: String?, base: Color): Color {
    var promedio by remember(portada) { mutableStateOf<Color?>(null) }
    LaunchedEffect(portada) {
        if (portada == null) return@LaunchedEffect
        val img = cargarImagen(portada) ?: return@LaunchedEffect
        promedio = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            runCatching {
                val w = img.width; val h = img.height
                val px = IntArray(w * h)
                img.readPixels(px, 0, 0, w, h)
                var r = 0L; var g = 0L; var b = 0L; var n = 0L
                var i = 0
                val paso = maxOf(1, px.size / 4000)
                while (i < px.size) {
                    val p = px[i]
                    r += (p shr 16) and 0xFF; g += (p shr 8) and 0xFF; b += p and 0xFF; n++
                    i += paso
                }
                if (n == 0L) null else Color((r / n).toInt(), (g / n).toInt(), (b / n).toInt())
            }.getOrNull()
        }
    }
    return promedio ?: base
}

/** La portada de una canción, un álbum o una playlist: un recuadro de color con su imagen (sin «.cov»: no es de tienda). */
@Composable
internal fun PortadaCaja(color: Color, imagen: String?, tamano: Dp, radio: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(tamano).clip(RoundedCornerShape(radio)).background(color)) {
        if (imagen != null) ImagenPortada(imagen, Modifier.fillMaxSize())
    }
}

/** «.ib» de [tamano] con un ícono de [tamanoIcono] (el de 40 con ícono de 20 es BotonIcono). */
@Composable
internal fun IbMusica(
    icono: ImageVector,
    modifier: Modifier = Modifier,
    tamano: Dp = 32.dp,
    tamanoIcono: Dp = 18.dp,
    color: Color = AioColores.TextoSecundario,
    fondo: Color = Color.Transparent,
    redondo: Boolean = false,
    clase: String? = "ib",
) {
    Box(
        modifier.let { if (clase != null) it.medida("caja", clase) else it }.size(tamano)
            .clip(if (redondo) CircleShape else RoundedCornerShape(12.dp)).background(fondo),
        contentAlignment = Alignment.Center,
    ) { AioIcono(icono, color, tamanoIcono) }
}

/** Un deslizador de [alto] (la barra de avance y la del volumen): clic y arrastre. [alSoltar]: solo avisa al soltar. */
@Composable
internal fun DeslizadorMusica(
    valor: Float,
    alCambiar: (Float) -> Unit,
    modifier: Modifier = Modifier,
    alto: Dp = 4.dp,
    areaAlto: Dp = 14.dp,
    riel: Color = RielMusica,
    color: Color = Color.White,
    alSoltar: Boolean = false,
) {
    var ancho by remember { mutableStateOf(1) }
    var arrastre by remember { mutableStateOf<Float?>(null) }
    val actual by androidx.compose.runtime.rememberUpdatedState(alCambiar)
    Box(
        modifier.height(areaAlto).onSizeChanged { ancho = it.width.coerceAtLeast(1) }
            .pointerInput(Unit) { detectTapGestures { actual((it.x / size.width).coerceIn(0f, 1f)) } }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { if (alSoltar) arrastre = (it.x / size.width).coerceIn(0f, 1f) },
                    onDragEnd = { arrastre?.let { v -> actual(v) }; arrastre = null },
                    onDragCancel = { arrastre = null },
                ) { cambio, _ ->
                    val v = (cambio.position.x / size.width).coerceIn(0f, 1f)
                    if (alSoltar) arrastre = v else actual(v)
                }
            },
        contentAlignment = Alignment.Center,
    ) { BarraProgreso(arrastre ?: valor, Modifier, alto, riel = riel, color = color) }
}

/**
 * Clic derecho del ratón: avisa con el punto donde se hizo (en dp, respecto a la ventana de AIO) para abrir ahí el menú.
 */
@OptIn(ExperimentalComposeUiApi::class)
internal fun Modifier.clicDerecho(alAbrir: (Offset) -> Unit): Modifier = composed {
    var origen by remember { mutableStateOf(Offset.Zero) }
    val d = LocalDensity.current.density
    val actual by androidx.compose.runtime.rememberUpdatedState(alAbrir)
    this.onGloballyPositioned { origen = it.positionInRoot() }
        .onPointerEvent(PointerEventType.Press) { ev ->
            if (ev.button == PointerButton.Secondary) {
                val p = ev.changes.firstOrNull()?.position ?: return@onPointerEvent
                actual(Offset((origen.x + p.x) / d, (origen.y + p.y) / d))
                ev.changes.forEach { it.consume() }
            }
        }
}

/** El id de lo que suena (sin volver a dibujar la pantalla cada vez que avanza la canción). */
@Composable
internal fun idSonando(motor: MotorMusica): String? {
    val id by remember(motor) { derivedStateOf(structuralEqualityPolicy()) { motor.ahora.actual?.id } }
    return id
}

@Composable
internal fun MensajeMusica(texto: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
        Texto(texto, texto(15.sp, color = AioColores.Apagado))
    }
}

/** Abre una tarjeta (lista, álbum, artista, mix) en el centro de Música. */
internal fun abrirTarjeta(t: TarjetaMusica, estado: EstadoMusica) {
    if (t.ref.tipo == TipoColeccion.Artista) estado.abrirArtista(t.ref.id, t.titulo) else estado.abrirColeccion(t.ref.copy(titulo = t.titulo))
}

/** El menú de la «+» de la biblioteca: crear una playlist o importar una. */
@Composable
internal fun MenuCrearMusica(motor: MotorMusica, estado: EstadoMusica) {
    // su propio enfoque: la cruceta o las flechas eligen, A abre, B cierra
    val mapa = remember { com.aio.entrada.MapaEnfoque().apply { enfocado = "crear:nueva" } }
    ManejarMapa(mapa) { e ->
        if (e.tipo == com.aio.entrada.TipoEvento.Pulsar && (e.boton == com.aio.entrada.Boton.B || e.boton == com.aio.entrada.Boton.Menu)) { estado.menuCrear = false; true } else false
    }
    CompositionLocalProvider(com.aio.entrada.LocalMapaEnfoque provides mapa) {
        CajaCss(Modifier.fillMaxSize().clicSuelto { estado.menuCrear = false }) {
            ColumnaCss(
                Modifier.absolutoCss(izquierda = 268.dp, arriba = 118.dp).width(230.dp).clip(RoundedCornerShape(6.dp)).background(FondoMenuMusica).padding(4.dp),
            ) {
                FilaMenuMusica("Nueva playlist", AioIconos.Mas, mapa.enfocado == "crear:nueva", "crear:nueva") {
                    estado.menuCrear = false
                    estado.nombrar = NombrarPlaylist(null, "Mi playlist ${motor.misPlaylists().size + 1}")
                }
                FilaMenuMusica("Importar playlist", AioIconos.Enlace, mapa.enfocado == "crear:importar", "crear:importar") { estado.menuCrear = false; estado.importar = "" }
            }
        }
    }
}

/** Un clic en el fondo (cierra el menú). */
internal fun Modifier.clicSuelto(alTocar: () -> Unit): Modifier = this.pointerInput(Unit) { detectTapGestures { alTocar() } }

/** Una fila de los menús de escritorio (#282828): ícono de 16, texto de 14, relleno 10 12 y radio 4; la elegida, #3E3E3E. */
@Composable
internal fun FilaMenuMusica(
    texto: String,
    icono: ImageVector?,
    elegida: Boolean,
    clave: String,
    conFlecha: Boolean = false,
    alElegir: () -> Unit,
) {
    FilaCss(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(if (elegida) FondoMenuSeleccion else Color.Transparent)
            .accion(clave, 4.dp, anillo = false, alElegir = alElegir).padding(vertical = 10.dp, horizontal = 12.dp),
        separacion = 12.dp,
    ) {
        if (icono != null) AioIcono(icono, AioColores.Texto, 16.dp)
        Texto(texto, texto(14.sp), Modifier.pesoCss(1f), lineas = 1)
        if (conFlecha) AioIcono(AioIconos.FlechaDerecha, AioColores.Texto, 14.dp)
    }
}
