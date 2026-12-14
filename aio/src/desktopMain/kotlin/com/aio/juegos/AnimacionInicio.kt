package com.aio.juegos

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.accion
import com.aio.ui.AioColores
import com.aio.ui.AlinearCss
import com.aio.ui.Boton
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Justificar
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.cajaCss
import com.aio.ui.contornoCss
import com.aio.ui.medida
import com.aio.ui.flexCss
import com.aio.ui.pesoCss
import com.aio.ui.texto
import com.aio.ui.titulo
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sqrt

/** Una de las 9 animaciones al iniciar un juego (ilustración AjustesAnimInicio), con su sonido. */
class AnimacionInicio(val n: Int, val nombre: String, val etiqueta: String, val descripcion: String, val sonido: String)

val AnimacionesInicio = listOf(
    AnimacionInicio(1, "CD a consola", "Consola", "Un disco entra por la ranura de una consola moderna y se ilumina.", "inicio-juego-1-cd-a-consola.wav"),
    AnimacionInicio(2, "Cartucho agresivo", "Impacto", "El cartucho cae y se hunde en la ranura con un golpe seco.", "inicio-juego-2-cartucho-agresivo.wav"),
    AnimacionInicio(3, "Cartucho suave", "Calma", "El cartucho se desliza despacio hasta asentarse en la consola.", "inicio-juego-3-cartucho-suave.wav"),
    AnimacionInicio(4, "Disquete retro", "Años 90", "Un disquete se desliza a la unidad con un clic y un destello ámbar.", "inicio-juego-4-disquete-retro.wav"),
    AnimacionInicio(5, "Portal", "Fluido", "La portada se expande desde el centro con un anillo azul.", "inicio-juego-5-portal.wav"),
    AnimacionInicio(6, "Bandeja de disco", "Mecánica", "La bandeja sale, el disco cae en su sitio y la bandeja se recoge.", "inicio-juego-6-bandeja-de-disco.wav"),
    AnimacionInicio(7, "Pixeles", "Retro", "La portada aparece por bloques de píxeles, como en las consolas de antes.", "inicio-juego-7-pixeles.wav"),
    AnimacionInicio(8, "Iris", "Cine", "Un obturador se abre desde el centro y se cierra al final.", "inicio-juego-8-iris.wav"),
    AnimacionInicio(9, "Zoom cinematográfico", "Cine", "La portada crece hasta llenar la pantalla con un golpe de sonido.", "inicio-juego-9-zoom-cinematografico.wav"),
)

/** Lo que dura una vuelta de cada animación (3.6 s, como en la ilustración). */
const val DuracionAnimacionInicio = 3_600L

/** Reproduce un sonido de inicio (WAV de los recursos) sin detener la pantalla; [volumen] de 0 a 1. */
object SonidosInicio {
    fun reproducir(archivo: String, volumen: Float = 1f) {
        if (java.awt.GraphicsEnvironment.isHeadless() && System.getProperty("aio.capturas") != null) return
        Thread {
            runCatching {
                val datos = SonidosInicio::class.java.getResourceAsStream("/aio/sonidos/$archivo")?.use { it.readBytes() } ?: return@runCatching
                val entrada = javax.sound.sampled.AudioSystem.getAudioInputStream(java.io.ByteArrayInputStream(datos))
                val clip = javax.sound.sampled.AudioSystem.getClip()
                clip.open(entrada)
                runCatching {
                    val g = clip.getControl(javax.sound.sampled.FloatControl.Type.MASTER_GAIN) as javax.sound.sampled.FloatControl
                    val db = if (volumen <= 0.001f) g.minimum else (20.0 * kotlin.math.log10(volumen.toDouble())).toFloat()
                    g.value = db.coerceIn(g.minimum, g.maximum)
                }
                clip.addLineListener { e -> if (e.type == javax.sound.sampled.LineEvent.Type.STOP) clip.close() }
                clip.start()
            }
        }.apply { isDaemon = true; name = "sonido-inicio" }.start()
    }
}

// ───────────── curvas (como CSS) ─────────────

private val Ease = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)
private val EaseOut = CubicBezierEasing(0f, 0f, 0.58f, 1f)
private val CurvaCd = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
private val CurvaSuave = CubicBezierEasing(0.45f, 0f, 0.25f, 1f)
private val CurvaDisquete = CubicBezierEasing(0.5f, 0f, 0.3f, 1f)
private val CurvaPortal = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
private val CurvaIris = CubicBezierEasing(0.3f, 0.6f, 0.4f, 1f)
private val CurvaZoom = CubicBezierEasing(0.3f, 0.7f, 0.3f, 1f)

/** steps(8, end). */
private val Pasos8 = Easing { x -> floor(x * 8f) / 8f }

/** Interpola keyframes con la curva en cada tramo: [puntos] = (momento 0–1, valor). */
private fun kf(t: Float, curva: Easing, vararg puntos: Pair<Float, Float>): Float {
    if (t <= puntos.first().first) return puntos.first().second
    for (i in 1 until puntos.size) {
        val (t1, v1) = puntos[i]
        val (t0, v0) = puntos[i - 1]
        if (t <= t1) {
            val f = if (t1 > t0) curva.transform((t - t0) / (t1 - t0)) else 1f
            return v0 + (v1 - v0) * f
        }
    }
    return puntos.last().second
}

// ───────────── el escenario de 330 × 180 ─────────────

private val Consola = Color(0xFF1E232E)
private val ConsolaSombra = Color(0xFF12151C)
private val Apagado = Color(0xFF2A3142)
private val Ranura = Color(0xFF05070A)
private val Verde = Color(0xFF3FCF8E)
private val Azul = Color(0xFF2F7BFF)
private val Disco = Color(0xFF2E6B5A)
private val Hueco = Color(0xFF0B0D12)

private fun DrawScope.rr(x: Float, y: Float, w: Float, h: Float, r: Float, c: Color, alpha: Float = 1f) =
    drawRoundRect(c, Offset(x, y), Size(w, h), CornerRadius(r, r), alpha = alpha)

/** Un rectángulo redondeado desenfocado (filter: blur / box-shadow), con Skia. */
private fun DrawScope.desenfocado(x: Float, y: Float, w: Float, h: Float, r: Float, c: Color, sigma: Float) {
    drawIntoCanvas { canvas ->
        val p = org.jetbrains.skia.Paint().apply {
            color = c.toArgb()
            maskFilter = org.jetbrains.skia.MaskFilter.makeBlur(org.jetbrains.skia.FilterBlurMode.NORMAL, sigma)
            isAntiAlias = true
        }
        canvas.nativeCanvas.drawRRect(org.jetbrains.skia.RRect.makeXYWH(x, y, w, h, r), p)
    }
}

/** Degradado de 135° de un rectángulo (como linear-gradient(135deg, a, b)). */
private fun degradado135(x: Float, y: Float, w: Float, h: Float, a: Color, b: Color): Brush {
    val d = 0.70710677f
    val largo = (w + h) * d
    val cx = x + w / 2f
    val cy = y + h / 2f
    return Brush.linearGradient(listOf(a, b), Offset(cx - d * largo / 2f, cy - d * largo / 2f), Offset(cx + d * largo / 2f, cy + d * largo / 2f))
}

/** Disco con su hueco: radial-gradient(circle, hueco 0 [r0]px, color [r1]px 100%). */
private fun DrawScope.disco(cx: Float, cy: Float, radio: Float, r0: Float, r1: Float, alpha: Float = 1f) {
    drawCircle(Brush.radialGradient(0f to Hueco, r0 / radio to Hueco, r1 / radio to Disco, 1f to Disco, center = Offset(cx, cy), radius = radio), radio, Offset(cx, cy), alpha = alpha)
}

/** La consola (con su luz) donde entra el disco o el cartucho. [dx], [dy]: la sacudida. */
private fun DrawScope.consola(t: Float, dx: Float = 0f, dy: Float = 0f) {
    translate(dx, dy) {
        val forma = RoundRect(120f, 62f, 290f, 128f, CornerRadius(12f, 12f))
        rr(120f, 62f, 170f, 66f, 12f, Consola)
        clipPath(Path().apply { addRoundRect(forma) }) { drawRect(ConsolaSombra, Offset(120f, 123f), Size(170f, 5f)) }
        // la luz: se prende al final (ledOn: 60 % → 72 %). En la ilustración .led no tiene position, así que
        // right/top no cuentan y queda arriba a la izquierda de la consola
        val on = kf(t, Ease, 0f to 0f, 0.6f to 0f, 0.72f to 1f, 1f to 1f)
        if (on > 0f) desenfocado(120f, 62f, 8f, 8f, 4f, Verde.copy(alpha = on), 5f)
        drawCircle(lerp(Apagado, Verde, on), 4f, Offset(124f, 66f))
    }
}

/** La ranura que se ilumina en azul (slotA: 60 % → 66 %). */
private fun DrawScope.ranura(t: Float) {
    val on = kf(t, Ease, 0f to 0f, 0.6f to 0f, 0.66f to 1f, 1f to 1f)
    if (on > 0f) desenfocado(140f, 92f, 130f, 6f, 3f, Azul.copy(alpha = on), 4f)
    rr(140f, 92f, 130f, 6f, 3f, lerp(Ranura, Azul, on))
}

private fun lerp(a: Color, b: Color, f: Float) = Color(
    a.red + (b.red - a.red) * f, a.green + (b.green - a.green) * f, a.blue + (b.blue - a.blue) * f, a.alpha + (b.alpha - a.alpha) * f,
)

/** El brillo detrás de la consola (glowA: 60 % → 66 % → 75 %). */
private fun DrawScope.brillo(t: Float, c: Color) {
    val o = kf(t, Ease, 0f to 0f, 0.6f to 0f, 0.66f to 1f, 0.75f to 0f, 1f to 0f)
    if (o > 0f) desenfocado(120f, 62f, 170f, 66f, 12f, c.copy(alpha = c.alpha * o), 10f)
}

private fun DrawScope.cartucho(dy: Float, giro: Float, alpha: Float) {
    if (alpha <= 0f) return
    withTransform({ translate(0f, dy); rotate(giro, Offset(205f, 58f)) }) {
        val forma = Path().apply {
            addRoundRect(RoundRect(173f, 36f, 237f, 80f, CornerRadius(5f, 5f), CornerRadius(5f, 5f), CornerRadius(3f, 3f), CornerRadius(3f, 3f)))
        }
        drawPath(forma, Brush.verticalGradient(listOf(Color(0xFF6A707E), Color(0xFF4A4F5C)), 36f, 80f), alpha = alpha)
        rr(183f, 44f, 44f, 24f, 3f, Color(0xFF2E5F7A), alpha)
    }
}

/** El escenario de la animación [n] en el momento [t] (0 a 1 de su vuelta de 3.6 s). Mide 330 × 180. */
private fun DrawScope.escenario(n: Int, t: Float) {
    val k = size.width / 330f
    scale(k, k, Offset.Zero) {
        // radial-gradient(90% 90% at 50% 30%, #1C2440, #0B0D12 75%)
        withTransform({ scale(1f, 162f / 297f, Offset(165f, 54f)) }) {
            drawRect(
                Brush.radialGradient(0f to Color(0xFF1C2440), 0.75f to Hueco, 1f to Hueco, center = Offset(165f, 54f), radius = 297f),
                Offset(-200f, -400f), Size(730f, 1000f),
            )
        }
        when (n) {
            1 -> {
                brillo(t, Color(0x592F7BFF))
                // el disco (z 2) entra detrás de la consola (z 3)
                val x = kf(t, CurvaCd, 0f to 0f, 0.35f to 60f, 0.55f to 110f, 0.65f to 140f, 0.70f to 150f, 1f to 150f)
                val s = kf(t, CurvaCd, 0f to 1f, 0.35f to 1f, 0.55f to 0.92f, 0.65f to 0.7f, 0.70f to 0.6f, 1f to 0.6f)
                val gy = kf(t, CurvaCd, 0f to 0f, 0.55f to 0f, 0.65f to 75f, 0.70f to 80f, 1f to 80f)
                val o = kf(t, CurvaCd, 0f to 1f, 0.65f to 1f, 0.70f to 0f, 1f to 0f)
                if (o > 0f) withTransform({ translate(x, 0f); scale(s * cos(gy * PI.toFloat() / 180f), s, Offset(50f, 95f)) }) { disco(50f, 95f, 42f, 9f, 10f, o) }
                consola(t)
                ranura(t)
            }
            2 -> {
                val y = kf(t, LinearEasing, 0f to -170f, 0.36f to 0f, 0.40f to -8f, 0.44f to 0f, 0.72f to 0f, 0.88f to 12f, 1f to 12f)
                val g = kf(t, LinearEasing, 0f to -14f, 0.36f to 0f, 1f to 0f)
                val o = kf(t, LinearEasing, 0f to 1f, 0.72f to 1f, 0.88f to 0f, 1f to 0f)
                cartucho(y, g, o)
                val sx = kf(t, LinearEasing, 0f to 0f, 0.36f to 0f, 0.38f to -3f, 0.40f to 3f, 0.42f to -2f, 0.44f to 0f, 1f to 0f)
                val sy = kf(t, LinearEasing, 0f to 0f, 0.36f to 0f, 0.38f to 2f, 0.40f to -2f, 0.42f to 1f, 0.44f to 0f, 1f to 0f)
                consola(t, sx, sy)
                rr(165f, 66f, 80f, 5f, 3f, Ranura)
            }
            3 -> {
                val y = kf(t, CurvaSuave, 0f to -170f, 0.45f to 0f, 0.70f to 0f, 0.88f to 12f, 1f to 12f)
                val o = kf(t, CurvaSuave, 0f to 1f, 0.70f to 1f, 0.88f to 0f, 1f to 0f)
                cartucho(y, 0f, o)
                consola(t)
                rr(165f, 66f, 80f, 5f, 3f, Ranura)
            }
            4 -> {
                brillo(t, Color(0x4DF5A524))
                val x = kf(t, CurvaDisquete, 0f to 0f, 0.40f to 60f, 0.55f to 118f, 0.70f to 124f, 1f to 124f)
                val o = kf(t, CurvaDisquete, 0f to 1f, 0.55f to 1f, 0.70f to 0f, 1f to 0f)
                if (o > 0f) translate(x, 0f) {
                    rr(10f, 64f, 56f, 56f, 6f, Color(0xFF3A4256), o)
                    rr(18f, 72f, 40f, 38f, 3f, Color(0xFF3D2E7A), o)
                }
                consola(t)
                ranura(t)
            }
            5 -> {
                val s = kf(t, CurvaPortal, 0f to 0.2f, 0.35f to 1f, 0.75f to 2.6f, 1f to 3f)
                val o = kf(t, CurvaPortal, 0f to 0f, 0.35f to 1f, 0.75f to 1f, 1f to 0f)
                if (o > 0f) scale(s, s, Offset(165f, 90f)) { drawCircle(Disco, 45f, Offset(165f, 90f), alpha = o) }
                val ra = kf(t, EaseOut, 0f to 0.6f, 1f to 2.4f)
                val ro = kf(t, EaseOut, 0f to 0f, 0.30f to 1f, 1f to 0f)
                if (ro > 0f) scale(ra, ra, Offset(165f, 90f)) { drawCircle(Azul, 53.5f, Offset(165f, 90f), alpha = ro, style = Stroke(3f)) }
            }
            6 -> {
                // la bandeja (z 2) sale por la izquierda; el disco cae en ella; la consola (z 3) va encima
                val x = kf(t, CurvaCd, 0f to 0f, 0.08f to 0f, 0.25f to -130f, 0.62f to -130f, 0.80f to 0f, 1f to 0f)
                translate(x, 0f) {
                    rr(170f, 88f, 120f, 8f, 3f, Apagado)
                    val y = kf(t, Ease, 0f to -30f, 0.24f to -30f, 0.30f to 0f, 1f to 0f)
                    val o = kf(t, Ease, 0f to 0f, 0.24f to 0f, 0.30f to 1f, 0.56f to 1f, 0.62f to 0f, 1f to 0f)
                    if (o > 0f) disco(228f, 76f + y, 28f, 7f, 8f, o)
                }
                consola(t)
            }
            7 -> {
                // aparece por bloques de abajo hacia arriba (steps(8)) y se desvanece
                val arriba = kf(t, Pasos8, 0f to 1f, 0.40f to 0f, 1f to 0f)
                val o = kf(t, Pasos8, 0f to 1f, 0.70f to 1f, 0.85f to 0f, 1f to 0f)
                if (o > 0f && arriba < 1f) clipRect(104f, 50f + 80f * arriba, 224f, 130f) {
                    drawRoundRect(degradado135(104f, 50f, 120f, 80f, Color(0xFF7C5CFF), Azul), Offset(104f, 50f), Size(120f, 80f), CornerRadius(6f, 6f), alpha = o)
                    val linea = Color.Black.copy(alpha = 0.28f * o)
                    clipPath(Path().apply { addRoundRect(RoundRect(104f, 50f, 224f, 130f, CornerRadius(6f, 6f))) }) {
                        var i = 0f
                        while (i < 120f) { drawRect(linea, Offset(104f + i, 50f), Size(1f, 80f)); i += 10f }
                        var j = 0f
                        while (j < 80f) { drawRect(linea, Offset(104f, 50f + j), Size(120f, 1f)); j += 10f }
                    }
                }
            }
            8 -> {
                val r = kf(t, CurvaIris, 0f to 0f, 0.08f to 0f, 0.45f to 0.75f, 0.70f to 0.75f, 0.90f to 0f, 1f to 0f) * sqrt(330f * 330f + 180f * 180f) / sqrt(2f)
                if (r > 0f) clipPath(Path().apply { addOval(androidx.compose.ui.geometry.Rect(Offset(165f, 90f), r)) }) {
                    drawRect(degradado135(0f, 0f, 330f, 180f, Disco, Color(0xFF2E5F7A)), Offset.Zero, Size(330f, 180f))
                }
                val s = kf(t, Ease, 0f to 0.6f, 0.08f to 0.6f, 0.30f to 1f, 0.85f to 1.8f, 1f to 1.8f)
                val o = kf(t, Ease, 0f to 0f, 0.08f to 0f, 0.30f to 1f, 0.70f to 1f, 0.85f to 0f, 1f to 0f)
                if (o > 0f) scale(s, s, Offset(165f, 90f)) { drawCircle(Color.White, 73.5f, Offset(165f, 90f), alpha = o, style = Stroke(3f)) }
            }
            9 -> {
                val s = kf(t, CurvaZoom, 0f to 0.6f, 0.22f to 1f, 0.55f to 1f, 0.78f to 4.6f, 1f to 4.6f)
                val o = kf(t, CurvaZoom, 0f to 0f, 0.22f to 1f, 0.78f to 0f, 1f to 0f)
                if (o > 0f) scale(s, s, Offset(164f, 85f)) {
                    drawRoundRect(degradado135(119f, 55f, 90f, 60f, Color(0xFFF5A524), Color(0xFF7A2E5A)), Offset(119f, 55f), Size(90f, 60f), CornerRadius(8f, 8f), alpha = o)
                }
            }
        }
    }
}

/** El reloj de las animaciones: el momento de cada cuadro (ns). */
@Composable
private fun relojCuadros(): State<Long> = produceState(0L) { while (true) withFrameNanos { value = it } }

/** «.spin»: aro de 14 (borde 2 #3A4357) con el cuarto de arriba verde, girando cada 0.9 s. */
@Composable
private fun Girador(ahora: Long, modifier: Modifier = Modifier) {
    Canvas(modifier.size(14.dp)) {
        val grados = (ahora / 1_000_000L % 900L) / 900f * 360f
        rotate(grados) {
            drawCircle(Color(0xFF3A4357), 6f * size.width / 14f, style = Stroke(2f * size.width / 14f))
            drawArc(Verde, -135f, 90f, false, Offset(size.width / 14f, size.width / 14f), Size(12f * size.width / 14f, 12f * size.width / 14f), style = Stroke(2f * size.width / 14f))
        }
    }
}

/** El escenario con «Abriendo juego» abajo a la izquierda (como en la ilustración). [desde]: cuándo empezó (ns). */
@Composable
fun EscenarioAnimacion(n: Int, desde: Long, ahora: Long, modifier: Modifier = Modifier) {
    val t = if (ahora <= desde) 0f else ((ahora - desde) / 1_000_000L % DuracionAnimacionInicio) / DuracionAnimacionInicio.toFloat()
    CajaCss(modifier.clip(RoundedCornerShape(12.dp))) {
        Canvas(Modifier.fillMaxSize()) { escenario(n, t) }
        FilaCss(Modifier.absolutoCss(izquierda = 12.dp, abajo = 10.dp), separacion = 8.dp) {
            Girador(ahora)
            Texto("Abriendo juego", texto(12.sp, FontWeight.Bold, AioColores.TextoSecundario), sinCorte = true)
        }
    }
}

/** «.radio»: 16 con borde 2; elegido, azul con el punto de 4 adentro. */
@Composable
private fun Radio(elegido: Boolean) {
    CajaCss(
        Modifier.flexCss(encoger = 0f).size(16.dp).clip(CircleShape).border(2.dp, if (elegido) Azul else Color(0xFF5A6478), CircleShape),
        alineacion = Alignment.Center,
    ) {
        if (elegido) Spacer(Modifier.size(9.dp).clip(CircleShape).background(Azul))
    }
}

/**
 * Animación al iniciar un juego (ilustración AjustesAnimInicio): las 9 en tarjetas de 360 × 336 que se repiten
 * solas; «Seleccionar» la elige y «Probar con sonido» la vuelve a empezar con su sonido.
 */
@Composable
fun PaginaAnimacionInicio(
    elegida: Int,
    modifier: Modifier = Modifier,
    volumen: Float = 1f,
    alElegir: (Int) -> Unit = {},
) {
    val ahora by relojCuadros()
    val desde = remember { mutableStateMapOf<Int, Long>() }
    val inicio = remember { mutableLongStateOf(-1L) }
    LaunchedEffect(Unit) { withFrameNanos { inicio.longValue = it } }
    val base = inicio.longValue.coerceAtLeast(0L)
    ColumnaCss(
        modifier.fillMaxSize().background(AioColores.Fondo).verticalScroll(rememberScrollState()).padding(vertical = 28.dp, horizontal = 36.dp),
        separacion = 22.dp,
    ) {
        FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
            ColumnaCss(separacion = 4.dp) {
                Texto("Animación al iniciar un juego", titulo(26.sp, FontWeight.Normal), sinCorte = true)
                Texto("Se reproduce al presionar Start. Elige una y pruébala con sonido.", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
            }
            Texto("${AnimacionesInicio.size} disponibles", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
        }
        FilaCss(Modifier.fillMaxWidth(), separacion = 20.dp, justificar = Justificar.Centro, alinear = AlinearCss.Estirar, envolver = true) {
            AnimacionesInicio.forEach { a ->
                val es = a.n == elegida
                ColumnaCss(
                    Modifier.size(360.dp, 336.dp)
                        // elegida: borde azul y box-shadow 0 0 0 2px azul
                        .let { if (es) it.contornoCss(2.dp, Azul, 16.dp, 0.dp) else it }
                        .medida("caja", "card")
                        .cajaCss(fondo = AioColores.Tarjeta, radio = 16.dp, borde = 1.dp, colorBorde = if (es) Azul else AioColores.BordeTarjeta)
                        .padding(14.dp),
                    separacion = 10.dp,
                ) {
                    FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
                        Texto(a.nombre, texto(16.sp, FontWeight.Bold), sinCorte = true)
                        Texto(a.etiqueta, texto(12.sp, color = AioColores.Apagado), sinCorte = true)
                    }
                    EscenarioAnimacion(a.n, desde[a.n] ?: base, ahora, Modifier.fillMaxWidth().height(180.dp))
                    Texto(a.descripcion, texto(12.sp, color = AioColores.Apagado))
                    Spacer(Modifier.pesoCss(1f))
                    FilaCss(Modifier.fillMaxWidth(), separacion = 8.dp, justificar = Justificar.Entre) {
                        Boton(
                            Modifier.accion("elegirAnimacion:${a.n}", 10.dp) { alElegir(a.n) },
                            forma = RoundedCornerShape(10.dp), relleno = PaddingValues(vertical = 8.dp, horizontal = 12.dp),
                        ) {
                            Radio(es)
                            Texto("Seleccionar", texto(13.sp), sinCorte = true)
                        }
                        Boton(
                            Modifier.accion("probarAnimacion:${a.n}", 10.dp) { desde[a.n] = ahora; SonidosInicio.reproducir(a.sonido, volumen) },
                            forma = RoundedCornerShape(10.dp), relleno = PaddingValues(vertical = 8.dp, horizontal = 12.dp),
                        ) {
                            Texto("Probar con sonido", texto(13.sp), sinCorte = true)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Al iniciar un juego con Start: la animación elegida en grande sobre la pantalla, con su sonido, una vuelta
 * (3.6 s); luego [alTerminar].
 */
@Composable
fun AnimacionAlIniciar(n: Int, nombreJuego: String, volumen: Float, alTerminar: () -> Unit) {
    val a = AnimacionesInicio.firstOrNull { it.n == n } ?: AnimacionesInicio.first()
    val ahora by relojCuadros()
    val inicio = remember { mutableLongStateOf(-1L) }
    LaunchedEffect(a.n) {
        withFrameNanos { inicio.longValue = it }
        SonidosInicio.reproducir(a.sonido, volumen)
        kotlinx.coroutines.delay(DuracionAnimacionInicio)
        alTerminar()
    }
    CajaCss(Modifier.fillMaxSize().background(Color(0xE6070910)), alineacion = Alignment.Center) {
        ColumnaCss(separacion = 18.dp, alinear = AlinearCss.Centro) {
            EscenarioAnimacion(a.n, inicio.longValue.coerceAtLeast(0L), ahora, Modifier.size(660.dp, 360.dp))
            Texto(nombreJuego, titulo(22.sp), sinCorte = true)
        }
    }
}
