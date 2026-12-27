package com.aio.salvapantallas

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.ui.AlinearCss
import com.aio.ui.ColumnaCss
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.cargarImagenSuelta
import com.aio.ui.texto
import com.aio.ui.titulo
import com.aio.ui.velo
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.time.Instant
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Los cuatro salvapantallas que eligió el usuario (Película 1, Película 2, Serie 1 y Videojuegos 3) y el neutro. Todo lo que se mueve
 * es una capa que solo cambia de lugar o de tamaño: nada se vuelve a componer ni a preparar por cuadro, y las imágenes ya vienen a su
 * medida, con sus esquinas y su sombra puestas. Los textos y la hora se corren despacio unos puntos para no marcar la pantalla.
 *
 * Los diseños están a 1920 × 1080 y AIO dibuja a 1440 × 810: [px] pasa de uno a otro.
 */

private val Int.px: Dp get() = (this * 0.75f).dp
private val Int.pxs get() = (this * 0.75f).sp
private val Fondo = Color(0xFF0C0E14)
private val Claro = Color(0xFFE6E9F0)
private val Gris = Color(0xFFC9D0DD)

/** El tiempo de las animaciones. [ms] corre a unos 30 cuadros por segundo; [lento] es para lo que solo se corre un poco. */
@Stable
class RelojSalva(ms: Long = 0L) {
    val mov = mutableLongStateOf(ms)
    val lento = mutableLongStateOf(ms)

    /**
     * Corre hasta que se cancela. Entre un cuadro y otro descansa: pedir uno por refresco (144 por segundo en la Legion Go) costaría
     * varias veces más y, a esta velocidad, no se nota. Sin animaciones ([vivas]) solo se corre lo de la hora, una vez por minuto.
     */
    suspend fun correr(vivas: Boolean) {
        val inicio = System.nanoTime() / 1_000_000L - lento.longValue
        if (!vivas) while (true) { delay(60_000); lento.longValue = System.nanoTime() / 1_000_000L - inicio }
        while (true) {
            withFrameNanos { }
            val t = System.nanoTime() / 1_000_000L - inicio
            mov.longValue = t
            lento.longValue = t
            delay(DescansoMs)
        }
    }

    private companion object { const val DescansoMs = 22L }
}

/** Las imágenes del salvapantallas: se sueltan todas al cerrarlo. */
@Stable
class ImagenesSalva {
    private val listas = mutableStateMapOf<String, ImageBitmap>()

    operator fun get(p: PedidoImagen?): ImageBitmap? = p?.let { listas[it.clave] }
    val hay: Boolean get() = listas.isNotEmpty()

    /** Lee [pedidos], en orden y de tres en tres. Los que ya están no se repiten. */
    suspend fun cargar(pedidos: List<PedidoImagen>, conRed: Boolean) = coroutineScope {
        val turno = Semaphore(3)
        for (p in pedidos.distinctBy { it.clave }) if (p.clave !in listas) launch {
            turno.withPermit { cargarImagenSuelta(p.ubicacion, p.ancho, p.alto, p.radio, p.velo, conRed)?.let { listas[p.clave] = it } }
        }
    }
}

data class PedidoImagen(val ubicacion: String, val ancho: Int, val alto: Int, val radio: Float, val velo: Boolean) {
    val clave: String get() = "$ubicacion@${ancho}x$alto@$radio"
}

/** Los tamaños de cada imagen en una ventana de [anchoPx] × [altoPx] con [escala] píxeles por punto del diseño. */
class MedidasSalva(val anchoPx: Int, val altoPx: Int, val escala: Float) {
    private fun pedido(u: String, w: Int, h: Int, r: Int) = PedidoImagen(u, (w * 0.75f * escala).roundToInt(), (h * 0.75f * escala).roundToInt(), r * 0.75f * escala, r > 0)
    /** De fondo basta con 1920 de ancho: va detrás de un velo, y a 2560 pesaría casi el doble. */
    fun pantalla(u: String): PedidoImagen { val k = minOf(1f, 1920f / anchoPx); return PedidoImagen(u, (anchoPx * k).roundToInt(), (altoPx * k).roundToInt(), 0f, false) }
    fun cartel(u: String) = pedido(u, 300, 450, 14)
    fun captura(u: String) = pedido(u, 520, 292, 18)
    fun grande(u: String) = pedido(u, 1100, 619, 22)

    /** Lo que necesita [e], lo más importante primero. */
    fun de(e: EscenaSalva): List<PedidoImagen> = when (e) {
        is EscenaSalva.Pelicula1 -> e.peliculas.mapNotNull { it.fondo }.map(::pantalla)
        is EscenaSalva.Pelicula2 -> e.carteles.map(::cartel)
        is EscenaSalva.ProximoEpisodio -> listOfNotNull(e.serie.imagen).map(::pantalla)
        is EscenaSalva.Videojuegos -> { val g = e.juegos.map { grande(it.imagenes.first()) }; g.take(1) + capturasDe(e.juegos).map(::captura) + g.drop(1) }
        EscenaSalva.Neutra -> emptyList()
    }
}

/** Las capturas de las tres filas, sin dos seguidas del mismo juego: primero una de cada uno, luego la segunda… */
internal fun capturasDe(juegos: List<JuegoSalva>): List<String> {
    val l = juegos.map { it.imagenes }
    return (0 until (l.maxOfOrNull { it.size } ?: 0)).flatMap { i -> l.mapNotNull { it.getOrNull(i) } }.distinct().take(CapturasDistintas)
}

private const val CapturasDistintas = 16

/** La hora y la fecha como se escriben, y el instante (para lo que falta de un estreno). */
data class HoraSalva(val hora: String, val fecha: String, val ahora: Instant, val en24: Boolean)

/** [turno]: cuál de las películas o de los juegos va; [vivas]: false, todo quieto. [leyendaAparte]: cuánto se corre la indicación para no tapar la notificación de descarga. */
@Composable
internal fun DibujoSalvapantallas(e: EscenaSalva, imagenes: ImagenesSalva, medidas: MedidasSalva, reloj: RelojSalva, hora: HoraSalva, turno: Int, vivas: Boolean, conControl: Boolean, leyendaAparte: Dp = 0.dp) {
    Box(Modifier.fillMaxSize().background(Fondo).clipToBounds()) {
        when (e) {
            is EscenaSalva.Pelicula1 -> Pelicula1(e, imagenes, medidas, reloj, hora, turno, vivas)
            is EscenaSalva.Pelicula2 -> Pelicula2(e, imagenes, medidas, reloj, hora)
            is EscenaSalva.ProximoEpisodio -> ProximoEpisodio(e.serie, imagenes, medidas, reloj, hora)
            is EscenaSalva.Videojuegos -> Videojuegos(e, imagenes, medidas, reloj, hora, turno, vivas)
            EscenaSalva.Neutra -> Neutra(reloj, hora)
        }
        // el diseño decía además «A Continuar»: el primer botón solo cierra, así que no se promete
        Row(
            Modifier.align(Alignment.BottomEnd).padding(end = 64.px + leyendaAparte, bottom = 34.px).seCorre(reloj, 1),
            horizontalArrangement = Arrangement.spacedBy(10.px), verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.height(30.px).clip(RoundedCornerShape(9.px)).background(Color(0xFF2A3042)).padding(horizontal = 10.px), contentAlignment = Alignment.Center) {
                Texto(if (conControl) "Cualquier botón" else "Cualquier tecla", texto(14.pxs, FontWeight.Bold, Color.White), sinCorte = true)
            }
            Texto("Volver", texto(20.pxs, color = Color(0xFFD4DAE6)), sinCorte = true)
        }
    }
}

/** Unos puntos para allá y para acá, en minuto y medio: ningún punto de la pantalla queda siempre con la misma letra. */
private fun Modifier.seCorre(r: RelojSalva, n: Int): Modifier = graphicsLayer {
    val t = r.lento.longValue
    translationX = 12.dp.toPx() * onda(t, 97_000f + n * 9_000f)
    translationY = 9.dp.toPx() * onda(t, 71_000f + n * 7_000f)
}

private fun onda(t: Long, periodo: Float): Float = sin(2 * PI * (t % periodo.toLong()) / periodo).toFloat()

/** «zoom» del diseño: de 1 a 1.14 en 40 s y de regreso, sin tirones en las puntas. */
private fun Modifier.zoomLento(r: RelojSalva): Modifier = graphicsLayer {
    val f = (0.5 - 0.5 * cos(PI * (r.mov.longValue % 80_000L) / 40_000.0)).toFloat()
    scaleX = 1f + 0.14f * f
    scaleY = scaleX
}

@Composable
private fun <T> Relevo(valor: T, vivas: Boolean, contenido: @Composable (T) -> Unit) = Crossfade(valor, Modifier, tween(if (vivas) 1_400 else 0), "relevo") { contenido(it) }

/** Lo que se ve mientras no hay imagen: el degradado morado del diseño. */
private fun Modifier.degradado(): Modifier = drawBehind {
    drawRect(Brush.radialGradient(listOf(Color(0xFF6D4AFF), Color(0xFF1B1140)), Offset(size.width * 0.85f, size.height * 0.1f), size.width * 0.75f), alpha = 0.55f)
}

@Composable
private fun Imagen(i: ImageBitmap?, modifier: Modifier) = Box(modifier.drawBehind { if (i != null) drawImage(i, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = FilterQuality.Low) })

@Composable
private fun Pelicula1(e: EscenaSalva.Pelicula1, imagenes: ImagenesSalva, m: MedidasSalva, reloj: RelojSalva, hora: HoraSalva, turno: Int, vivas: Boolean) {
    // solo se turnan las que ya tienen su imagen
    val listas = e.peliculas.filter { p -> imagenes[p.fondo?.let(m::pantalla)] != null }
    val p = if (listas.isEmpty()) e.peliculas.first() else listas[turno.mod(listas.size)]
    Relevo(p, vivas) { x -> Imagen(imagenes[x.fondo?.let(m::pantalla)], Modifier.fillMaxSize().then(if (listas.isEmpty()) Modifier.degradado() else Modifier).zoomLento(reloj)) }
    Box(Modifier.fillMaxSize().velo(0f to Color.Black.copy(alpha = 0.1f), 1f to Color.Black.copy(alpha = 0.85f), vertical = true))
    Box(Modifier.fillMaxWidth().height(110.px).background(Color.Black))
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomStart) { Box(Modifier.fillMaxWidth().height(110.px).background(Color.Black)) }
    Box(Modifier.fillMaxSize().seCorre(reloj, 0), contentAlignment = Alignment.BottomStart) {
        Relevo(p, vivas) { x ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomStart) {
                ColumnaCss(Modifier.padding(start = 96.px, bottom = 190.px).widthIn(max = 1300.px), alinear = AlinearCss.Inicio) {
                    Texto(x.antetitulo, texto(22.pxs, color = Gris, espaciado = 6.pxs), sinCorte = true)
                    Texto(x.titulo, titulo(104.pxs).copy(lineHeight = 104.pxs), Modifier.padding(top = 14.px), lineas = 2)
                    if (x.detalle.isNotEmpty()) Texto(x.detalle, texto(26.pxs, color = Claro), Modifier.padding(top = 18.px), lineas = 1)
                }
            }
        }
    }
    // con una sombra: arriba la imagen puede ser clara
    val sombra = Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 2f), 14f)
    Box(Modifier.fillMaxSize().padding(end = 96.px, top = 150.px).seCorre(reloj, 2), contentAlignment = Alignment.TopEnd) {
        ColumnaCss(alinear = AlinearCss.Fin) {
            Texto(hora.hora, titulo(84.pxs, color = Color.White).copy(lineHeight = 84.pxs, shadow = sombra), sinCorte = true)
            Texto(hora.fecha, texto(26.pxs, color = Claro).copy(shadow = sombra), sinCorte = true)
        }
    }
}

@Composable
private fun Pelicula2(e: EscenaSalva.Pelicula2, imagenes: ImagenesSalva, m: MedidasSalva, reloj: RelojSalva, hora: HoraSalva) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val agrandar = maxOf(1f, maxWidth.value / 1440f)
        // el muro del diseño: 2600 × 1700, girado −12° y con su centro 40 y 10 a la derecha y abajo del de la pantalla
        Box(
            Modifier.wrapContentSize(Alignment.Center, unbounded = true).offset(40.px, 10.px).size(2600.px, 1700.px)
                .graphicsLayer { rotationZ = -12f; scaleX = agrandar; scaleY = agrandar },
        ) {
            FilaDeImagenes(e.carteles, 0, 10, imagenes, m::cartel, 300, 450, 24, 0, 1f, 0.9f, 120_000f, haciaIzquierda = true, reloj)
            FilaDeImagenes(e.carteles, 7, 10, imagenes, m::cartel, 300, 450, 24, 480, 1f, 0.9f, 150_000f, haciaIzquierda = false, reloj)
            FilaDeImagenes(e.carteles, 14, 10, imagenes, m::cartel, 300, 450, 24, 960, 1f, 0.9f, 130_000f, haciaIzquierda = true, reloj)
            FilaDeImagenes(e.carteles, 21, 10, imagenes, m::cartel, 300, 450, 24, 1440, 1f, 0.9f, 160_000f, haciaIzquierda = false, reloj)
        }
    }
    Box(
        Modifier.fillMaxSize().drawBehind {
            val k = size.height / size.width
            scale(1f, k, center) {
                drawRect(
                    Brush.radialGradient(0.28f to Fondo.copy(alpha = 0.92f), 0.75f to Fondo.copy(alpha = 0.45f), center = center, radius = size.width * 0.7071f),
                    Offset(0f, center.y - size.width / 2), Size(size.width, size.width),
                )
            }
        },
    )
    // en el diseño queda un poco arriba del centro
    Box(Modifier.fillMaxSize().offset(y = (-45).px).seCorre(reloj, 0), contentAlignment = Alignment.Center) {
        ColumnaCss(alinear = AlinearCss.Centro) {
            Texto(hora.hora, titulo(220.pxs, color = Color.White).copy(lineHeight = 220.pxs), sinCorte = true)
            Texto(hora.fecha, texto(34.pxs, color = Claro), Modifier.padding(top = 10.px), sinCorte = true)
        }
    }
}

/**
 * Una fila que da la vuelta sin fin: [cuantas] imágenes de [w] × [h] que empiezan en la [desde], dibujadas dos veces y corridas hasta
 * que la segunda queda donde empezó la primera. La capa se graba una vez; por cuadro solo cambia de lugar. [luz]: lo que en el diseño
 * es opacidad; aquí se oscurecen, para que una fila tape a la que tiene detrás.
 */
@Composable
private fun FilaDeImagenes(
    lista: List<String>, desde: Int, cuantas: Int, imagenes: ImagenesSalva, pedido: (String) -> PedidoImagen,
    w: Int, h: Int, hueco: Int, arriba: Int, escala: Float, luz: Float, vueltaMs: Float, haciaIzquierda: Boolean, reloj: RelojSalva,
) {
    val vuelta = (w + hueco) * cuantas
    val radio = if (w == 300) 14 else 18
    // mezclada con el fondo (con un velo encima se le vería un filo claro en las orillas)
    val oscuro = remember(luz) { ColorFilter.lighting(Color(luz, luz, luz), Color(Fondo.red * (1 - luz), Fondo.green * (1 - luz), Fondo.blue * (1 - luz))) }
    Box(
        Modifier.wrapContentSize(Alignment.TopStart, unbounded = true).offset(y = arriba.px).size((vuelta * 2).px, h.px)
            .graphicsLayer {
                transformOrigin = TransformOrigin(0f, 0f)
                scaleX = escala; scaleY = escala
                val t = (reloj.mov.longValue % vueltaMs.toLong()) / vueltaMs
                translationX = -vuelta.px.toPx() * escala * (if (haciaIzquierda) t else 1f - t)
            }
            .drawBehind {
                val medida = Size(w.px.toPx(), h.px.toPx())
                val esquina = CornerRadius(radio.px.toPx())
                for (k in 0 until cuantas * 2) {
                    val x = k * (w + hueco).px.toPx()
                    val i = imagenes[pedido(lista[(desde + k % cuantas).mod(lista.size)])]
                    if (i == null) drawRoundRect(Color(0xFF171B27), Offset(x, 0f), medida, esquina, alpha = 0.5f + luz / 2)
                    else drawImage(i, dstOffset = IntOffset(x.roundToInt(), 0), dstSize = IntSize(medida.width.roundToInt(), medida.height.roundToInt()), colorFilter = oscuro, filterQuality = FilterQuality.Low)
                }
            },
    )
}

@Composable
private fun ProximoEpisodio(s: SerieSalva, imagenes: ImagenesSalva, m: MedidasSalva, reloj: RelojSalva, hora: HoraSalva) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val ancho = maxWidth
        val imagen = imagenes[s.imagen?.let(m::pantalla)]
        Box(Modifier.fillMaxHeight().width(ancho * (1100f / 1920)).clipToBounds()) {
            // la imagen entera es de la pantalla: aquí se ve su centro, que es donde suele estar lo importante
            Box(Modifier.fillMaxSize().then(if (imagen == null) Modifier.degradado() else Modifier).zoomLento(reloj).drawBehind {
                if (imagen != null) {
                    val w = size.height * imagen.width / imagen.height
                    drawImage(imagen, dstOffset = IntOffset(((size.width - w) / 2).roundToInt(), 0), dstSize = IntSize(w.roundToInt(), size.height.roundToInt()), filterQuality = FilterQuality.Low)
                }
            })
            Box(Modifier.fillMaxSize().velo(0f to Fondo.copy(alpha = 0f), 1f to Fondo))
        }
        val c = cuentaDe(s, hora.ahora, hora.en24)
        ColumnaCss(Modifier.offset(ancho * (1000f / 1920), maxHeight * (200f / 1080)).width(820.px).seCorre(reloj, 0)) {
            Texto(c.antetitulo, texto(22.pxs, color = LocalAioTema.current.acento.let { if (it == com.aio.ui.AioColores.AcentoDeFabrica) Color(0xFF8F74FF) else it }, espaciado = 6.pxs), sinCorte = true)
            Texto(s.titulo, titulo(84.pxs).copy(lineHeight = 88.pxs), Modifier.padding(top = 18.px), lineas = 2)
            s.episodio?.let { Texto(it, texto(34.pxs, color = Claro), Modifier.padding(top = 12.px), lineas = 2) }
            Row(
                Modifier.padding(top = 44.px).fillMaxWidth().clip(RoundedCornerShape(22.px)).background(Color(0xFF171B27)).padding(horizontal = 32.px, vertical = 28.px),
                horizontalArrangement = Arrangement.spacedBy(28.px), verticalAlignment = Alignment.CenterVertically,
            ) {
                Texto(c.grande, titulo(64.pxs, color = Color(0xFF3FCF8E)), sinCorte = true)
                Texto("${c.linea1}\n${c.linea2}", texto(22.pxs, color = Gris, interlineado = 31.pxs), lineas = 2)
            }
            Row(Modifier.padding(top = 34.px), horizontalArrangement = Arrangement.spacedBy(20.px), verticalAlignment = Alignment.CenterVertically) {
                Texto(hora.hora, titulo(46.pxs, color = Color.White).copy(lineHeight = 46.pxs), sinCorte = true)
                Texto(hora.fecha, texto(22.pxs, color = Gris), sinCorte = true)
            }
        }
    }
}

@Composable
private fun Videojuegos(e: EscenaSalva.Videojuegos, imagenes: ImagenesSalva, m: MedidasSalva, reloj: RelojSalva, hora: HoraSalva, turno: Int, vivas: Boolean) {
    val capturas = remember(e) { capturasDe(e.juegos) }
    fun grande(j: JuegoSalva) = m.grande(j.imagenes.first())
    val listos = e.juegos.filter { imagenes[grande(it)] != null }
    val j = if (listos.isEmpty()) e.juegos.first() else listos[turno.mod(listos.size)]
    BoxWithConstraints(
        Modifier.fillMaxSize().drawBehind { drawRect(Brush.radialGradient(0f to Color(0xFF1B1840), 0.75f to Color(0xFF07080D), center = Offset(size.width / 2, size.height * 0.4f), radius = size.width * 0.6f)) },
    ) {
        val agrandar = maxOf(1f, maxWidth.value / 1440f)
        // de la más lejana (chica, oscura y lenta) a la más cercana
        Box(Modifier.offset(y = (maxHeight - 1080.px) / 2).fillMaxSize().graphicsLayer { transformOrigin = TransformOrigin(0f, 0.5f); scaleX = agrandar; scaleY = agrandar }) {
            FilaDeImagenes(capturas, 5, 8, imagenes, m::captura, 520, 292, 30, 80, 0.7f, 0.2f, 100_000f, haciaIzquierda = false, reloj)
            FilaDeImagenes(capturas, 0, 8, imagenes, m::captura, 520, 292, 30, 200, 0.8f, 0.35f, 80_000f, haciaIzquierda = true, reloj)
            FilaDeImagenes(capturas, 2, 8, imagenes, m::captura, 520, 292, 30, 560, 0.9f, 0.55f, 60_000f, haciaIzquierda = false, reloj)
        }
        val sombra = remember { sombraHorneada() }
        Box(Modifier.fillMaxSize().padding(top = 100.px + 99.px), contentAlignment = Alignment.Center) {
            Box(Modifier.size(1100.px, 619.px).seCorre(reloj, 3)) {
                Box(Modifier.fillMaxSize().drawBehind {
                    // la sombra mide 1/8 y se estira: 100 de margen y 20 hacia abajo
                    val x = 100.px.toPx()
                    drawImage(sombra, dstOffset = IntOffset(-x.roundToInt(), (20.px.toPx() - x).roundToInt()), dstSize = IntSize((size.width + 2 * x).roundToInt(), (size.height + 2 * x).roundToInt()), filterQuality = FilterQuality.Low)
                })
                Relevo(j, vivas) { x -> Imagen(imagenes[grande(x)], Modifier.fillMaxSize().then(if (listos.isEmpty()) Modifier.clip(RoundedCornerShape(22.px)).degradado() else Modifier)) }
            }
        }
        // el nombre cruza el borde de abajo de la captura, como en el diseño
        Box(Modifier.fillMaxSize().padding(top = 100.px + 99.px), contentAlignment = Alignment.Center) {
            Box(Modifier.offset(y = 310.px).seCorre(reloj, 3)) {
                Relevo(j, vivas) { x ->
                    Texto(
                        x.nombre, titulo(54.pxs).copy(textAlign = TextAlign.Center, shadow = Shadow(Color.Black.copy(alpha = 0.85f), Offset(0f, 3f), 18f)),
                        Modifier.width(1300.px), lineas = 1,
                    )
                }
            }
        }
        Box(Modifier.padding(start = 96.px, top = 96.px).seCorre(reloj, 0)) { Texto(hora.hora, titulo(56.pxs, color = Color.White).copy(lineHeight = 56.pxs), sinCorte = true) }
    }
}

/** La sombra de la captura grande (drop-shadow de 40 px), una sola vez y a un octavo. */
private fun sombraHorneada(): ImageBitmap {
    val s = org.jetbrains.skia.Surface.makeRasterN32Premul(1300 / 8, 819 / 8)
    org.jetbrains.skia.Paint().use { p ->
        p.color = 0xFF000000.toInt()
        p.maskFilter = org.jetbrains.skia.MaskFilter.makeBlur(org.jetbrains.skia.FilterBlurMode.NORMAL, 5f)
        s.canvas.drawRRect(org.jetbrains.skia.RRect.makeXYWH(12.5f, 12.5f, 137.5f, 77.4f, 2.75f), p)
    }
    val i = s.makeImageSnapshot()
    s.close()
    return i.toComposeImageBitmap().also { i.close() }
}

/** Sin nada que mostrar: el logo de AIO y la hora, paseando despacio. */
@Composable
private fun BoxScope.Neutra(reloj: RelojSalva, hora: HoraSalva) {
    Box(Modifier.matchParentSize().drawBehind { drawRect(Brush.radialGradient(0f to Color(0xFF1B1840), 0.75f to Color(0xFF07080D), center = Offset(size.width / 2, size.height * 0.4f), radius = size.width * 0.6f)) })
    ColumnaCss(
        Modifier.align(Alignment.Center).graphicsLayer {
            val t = reloj.lento.longValue
            translationX = 150.dp.toPx() * onda(t, 143_000f)
            translationY = 80.dp.toPx() * onda(t, 97_000f)
        },
        alinear = AlinearCss.Centro,
    ) {
        Box(Modifier.size(150.dp).clip(RoundedCornerShape(42.dp)).background(LocalAioTema.current.acento), contentAlignment = Alignment.Center) {
            Texto("AIO", titulo(52.sp, FontWeight.ExtraBold, color = Color.White), sinCorte = true)
        }
        Texto(hora.hora, titulo(84.pxs, color = Color.White).copy(lineHeight = 84.pxs), Modifier.padding(top = 44.px), sinCorte = true)
        Texto(hora.fecha, texto(26.pxs, color = Gris), Modifier.padding(top = 6.px), sinCorte = true)
    }
}

/** Cada cuánto cambia la película o el juego. */
private const val TurnoPeliculaMs = 40_000L
private const val TurnoJuegoMs = 14_000L

/** Cuál va. Empieza en la primera y cambia sola mientras se vea. */
@Composable
internal fun rememberTurno(e: EscenaSalva): Int {
    var n by remember(e) { mutableIntStateOf(0) }
    LaunchedEffect(e) {
        val cada = when (e) { is EscenaSalva.Pelicula1 -> TurnoPeliculaMs; is EscenaSalva.Videojuegos -> TurnoJuegoMs; else -> return@LaunchedEffect }
        while (true) { delay(cada); n++ }
    }
    return n
}
