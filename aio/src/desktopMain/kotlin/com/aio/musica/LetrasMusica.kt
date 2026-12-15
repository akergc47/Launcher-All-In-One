package com.aio.musica

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.accion
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.Boton
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.Sombra
import com.aio.ui.Texto
import com.aio.ui.pesoCss
import com.aio.ui.sombras
import com.aio.ui.tarjeta
import com.aio.ui.texto
import com.aio.ui.titulo

/*
 * MusicaLetras.dc.html: la letra de lo que suena en 4 estilos (Brillo, Bloque, Karaoke, Minimal), con la portada, los
 * ajustes de sincronía y tamaño y la traducción. El fondo cambia con el estilo.
 */

/** El fondo de toda la pantalla (también detrás de la barra de arriba) según el estilo. */
internal fun Modifier.fondoLetras(e: EstiloLetras): Modifier = when (e) {
    EstiloLetras.Brillo -> this.background(Color(0xFF121527)).drawBehind {
        val d = size
        fun circulo(cx: Float, cy: Float, color: Color, parada: Float) {
            val lejos = maxOf(
                Offset(cx, cy).minus(Offset(0f, 0f)).getDistance(), Offset(cx, cy).minus(Offset(d.width, 0f)).getDistance(),
                Offset(cx, cy).minus(Offset(0f, d.height)).getDistance(), Offset(cx, cy).minus(Offset(d.width, d.height)).getDistance(),
            )
            drawRect(Brush.radialGradient(0f to color, parada to color.copy(alpha = 0f), 1f to color.copy(alpha = 0f), center = Offset(cx, cy), radius = lejos))
        }
        circulo(d.width * 0.85f, d.height * 0.75f, Color(0xFF6B2E5A), 0.5f)
        circulo(d.width * 0.18f, d.height * 0.22f, Color(0xFF3B4F8A), 0.55f)
    }
    EstiloLetras.Minimal -> this.background(Color.Black)
    else -> this.background(Color(0xFF0B0D12))
}

private val SinCantar = Color(0xFF0E1424)

/** Un interruptor de 44×26. */
@Composable
internal fun InterruptorMusica(activo: Boolean, modifier: Modifier = Modifier) {
    val acento = LocalAioTema.current.acento
    val x by animateFloatAsState(if (activo) 21f else 3f)
    Box(modifier.size(width = 44.dp, height = 26.dp).clip(RoundedCornerShape(13.dp)).background(if (activo) acento else Color(0xFF3A4357))) {
        Box(Modifier.padding(start = x.dp, top = 3.dp).size(20.dp).clip(CircleShape).background(Color.White))
    }
}

/** Un chip de 13 px de los ajustes de la letra (−0.5 s, A−…). */
@Composable
private fun ChipAjuste(texto: String, clave: String, alElegir: () -> Unit) {
    Boton(
        Modifier.accion(clave, 999.dp, alElegir = alElegir), forma = RoundedCornerShape(999.dp), clase = "chip",
        relleno = PaddingValues(vertical = 7.dp, horizontal = 13.dp),
    ) { Texto(texto, texto(13.sp, color = AioColores.TextoSecundario), sinCorte = true) }
}

/** La columna de la izquierda: portada, título, etiquetas y los ajustes. */
@Composable
private fun ColumnaIzquierdaLetras(motor: MotorMusica, estado: EstadoMusica, v: VistaLetrasMusica, a: AjustesMusica) {
    val c = v.cancion ?: return
    val letra = v.letra
    ColumnaCss(Modifier.width(380.dp).fillMaxHeight().padding(top = 22.dp, start = 32.dp), separacion = 16.dp) {
        Box(Modifier.sombras(10f, Sombra(Color.Black.copy(alpha = 0.5f), y = 20f, desenfoque = 50f))) {
            PortadaCaja(colorMusica(c.id, c.color), c.portada, 320.dp, 10.dp)
        }
        ColumnaCss {
            Texto(c.titulo, texto(24.sp, FontWeight.ExtraBold), lineas = 1)
            Texto(listOfNotNull(c.artista, c.album).joinToString(" · "), texto(14.sp, color = AioColores.Apagado), lineas = 1)
        }
        FilaCss(separacion = 8.dp) {
            if (letra?.fuente == FuenteLetra.Guardada) Boton(
                Modifier, fondo = AioColores.Verde.copy(alpha = 0.15f), forma = RoundedCornerShape(999.dp), clase = "chip",
                relleno = PaddingValues(vertical = 7.dp, horizontal = 13.dp), separacion = 6.dp,
            ) {
                AioIcono(AioIconos.Descargar, AioColores.Verde, 14.dp)
                Texto("Guardada sin conexión", texto(13.sp, color = AioColores.Verde), sinCorte = true)
            }
            if (letra?.sincronizada == true) Boton(
                Modifier, forma = RoundedCornerShape(999.dp), clase = "chip", relleno = PaddingValues(vertical = 7.dp, horizontal = 13.dp),
            ) { Texto("Sincronizada", texto(13.sp, color = AioColores.TextoSecundario), sinCorte = true) }
        }
        ColumnaCss(Modifier.width(348.dp).tarjeta(16.dp, Color.Black.copy(alpha = 0.35f)).padding(vertical = 12.dp, horizontal = 14.dp), separacion = 10.dp) {
            if (letra?.sincronizada == true) FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
                Texto("Ajustar sincronía", texto(12.sp, FontWeight.SemiBold), sinCorte = true)
                FilaCss(separacion = 6.dp) {
                    ChipAjuste("−0.5 s", "sinc:-") { motor.ajustarSincronia(-500) }
                    CajaCss(Modifier.width(48.dp), alineacion = Alignment.Center) {
                        Texto("%.1f s".format(java.util.Locale.US, (letra.desfaseMs) / 1000.0), texto(12.sp), sinCorte = true)
                    }
                    ChipAjuste("+0.5 s", "sinc:+") { motor.ajustarSincronia(500) }
                }
            }
            FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
                Texto("Tamaño del texto", texto(12.sp, FontWeight.SemiBold), sinCorte = true)
                FilaCss(separacion = 6.dp) {
                    ChipAjuste("A−", "tam:-") { motor.cambiarAjustes { it.copy(tamanoLetras = (it.tamanoLetras - 1).coerceAtLeast(-2)) } }
                    ChipAjuste("A+", "tam:+") { motor.cambiarAjustes { it.copy(tamanoLetras = (it.tamanoLetras + 1).coerceAtMost(4)) } }
                }
            }
            FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
                Texto("Traducción debajo", texto(12.sp, FontWeight.SemiBold), sinCorte = true)
                InterruptorMusica(a.traduccion, Modifier.accion("traduccion", 13.dp) {
                    motor.cambiarAjustes { it.copy(traduccion = !it.traduccion) }
                    if (!a.traduccion) estado.aviso = "Al traducir, la letra se envía al traductor público de Google. Se apaga aquí mismo."
                })
            }
        }
    }
}

// ───────────── Los estilos ─────────────

private fun factor(a: AjustesMusica) = 1f + 0.1f * a.tamanoLetras

/** El renglón con su traducción debajo (si hay y está encendida). */
@Composable
private fun Traduccion(ln: LineaLetra, a: AjustesMusica, color: Color, tam: Float, centrado: Boolean = false) {
    if (a.traduccion && !ln.traduccion.isNullOrBlank()) {
        Texto(ln.traduccion, texto((tam * 0.55f).sp, FontWeight.Medium, color), if (centrado) Modifier.fillMaxWidth() else Modifier)
    }
}

/** Brillo: líneas grandes; la actual brilla y las demás se desenfocan. */
@Composable
private fun EstiloBrillo(v: VistaLetrasMusica, l: LetraMusica, a: AjustesMusica) {
    val tam = 34f * factor(a)
    val scroll = rememberScrollState()
    val tops = remember { HashMap<Int, Pair<Float, Int>>() }
    var alto by remember { mutableStateOf(0) }
    LaunchedEffect(v.lineaActual, alto, tam) {
        val t = tops[v.lineaActual.coerceAtLeast(0)] ?: return@LaunchedEffect
        scroll.animateScrollTo((t.first + t.second / 2f - alto / 2f).toInt().coerceAtLeast(0))
    }
    Box(Modifier.fillMaxSize().onSizeChanged { alto = it.height }.verticalScroll(scroll)) {
        ColumnaCss(Modifier.fillMaxWidth().padding(vertical = 30.dp, horizontal = 40.dp), separacion = 22.dp) {
            l.lineas.forEachIndexed { i, ln ->
                val d = i - v.lineaActual
                val (opacidad, desenfoque) = when {
                    !l.sincronizada || d == 0 -> 1f to 0f
                    d < 0 -> 0.32f to 0.6f * -d
                    else -> maxOf(0.18f, 0.55f - 0.08f * d) to minOf(3f, 0.7f * d)
                }
                ColumnaCss(Modifier.fillMaxWidth().onGloballyPositioned { tops[i] = it.positionInParent().y to it.size.height }) {
                    Box(Modifier.graphicsLayer { alpha = opacidad }.let { if (desenfoque > 0.05f) it.blur(desenfoque.dp) else it }) {
                        Texto(ln.texto.ifBlank { "♪" }, texto(tam.sp, FontWeight.ExtraBold, espaciado = (-0.4f).sp, interlineado = (tam * 1.18f).sp), Modifier.fillMaxWidth())
                    }
                    Traduccion(ln, a, AioColores.TextoSecundario, tam)
                }
            }
        }
    }
}

/** Bloque: fondo del color de la portada; lo cantado en blanco y lo que viene, oscuro. */
@Composable
private fun EstiloBloque(v: VistaLetrasMusica, l: LetraMusica, a: AjustesMusica, fondo: Color) {
    val tam = 30f * factor(a)
    val scroll = rememberScrollState()
    val tops = remember { HashMap<Int, Pair<Float, Int>>() }
    var alto by remember { mutableStateOf(0) }
    LaunchedEffect(v.lineaActual, alto, tam) {
        val t = tops[v.lineaActual.coerceAtLeast(0)] ?: return@LaunchedEffect
        scroll.animateScrollTo((t.first + t.second / 2f - alto / 2f).toInt().coerceAtLeast(0))
    }
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)).background(fondo).onSizeChanged { alto = it.height }.verticalScroll(scroll)) {
        ColumnaCss(Modifier.fillMaxWidth().padding(vertical = 30.dp, horizontal = 40.dp), separacion = 16.dp) {
            l.lineas.forEachIndexed { i, ln ->
                val cantada = !l.sincronizada || i <= v.lineaActual
                ColumnaCss(Modifier.fillMaxWidth().onGloballyPositioned { tops[i] = it.positionInParent().y to it.size.height }) {
                    Texto(ln.texto.ifBlank { "♪" }, texto(tam.sp, FontWeight.ExtraBold, if (cantada) Color.White else SinCantar, interlineado = (tam * 1.2f).sp), Modifier.fillMaxWidth())
                    Traduccion(ln, a, if (cantada) Color.White.copy(alpha = 0.7f) else SinCantar, tam)
                }
            }
        }
    }
}

/** Las palabras de un renglón con sus tiempos (los de la letra, o repartidos parejo si la letra no los trae). */
private fun palabrasDe(ln: LineaLetra, siguienteMs: Long?): List<PalabraLetra> {
    if (ln.palabras.isNotEmpty()) return ln.palabras
    val inicio = ln.inicioMs ?: return emptyList()
    val trozos = ln.texto.split(" ").filter { it.isNotEmpty() }
    if (trozos.isEmpty()) return emptyList()
    val fin = siguienteMs ?: (inicio + 4000)
    val paso = (fin - inicio).coerceAtLeast(1) / trozos.size
    return trozos.mapIndexed { i, t -> PalabraLetra(inicio + paso * i, t + if (i < trozos.lastIndex) " " else "") }
}

/** Karaoke: la línea actual se llena palabra por palabra (la palabra en curso, letra por letra). */
@Composable
private fun EstiloKaraoke(v: VistaLetrasMusica, l: LetraMusica, a: AjustesMusica) {
    val acento = LocalAioTema.current.acento
    val f = factor(a)
    val i = v.lineaActual.coerceAtLeast(0)
    val apagado = Color.White.copy(alpha = 0.35f)
    ColumnaCss(Modifier.fillMaxSize(), separacion = 26.dp, alinear = AlinearCss.Centro, justificar = Justificar.Centro) {
        l.lineas.getOrNull(i - 1)?.let { Texto(it.texto, texto((22 * f).sp, FontWeight.Bold, apagado), lineas = 1) }
        l.lineas.getOrNull(i)?.let { ln ->
            val siguiente = l.lineas.getOrNull(i + 1)?.inicioMs
            val palabras = palabrasDe(ln, siguiente)
            val texto = remember(ln, v.posicionMs, acento, apagado) {
                if (palabras.isEmpty() || !l.sincronizada) buildAnnotatedString { withStyle(SpanStyle(color = acento)) { append(ln.texto) } }
                else buildAnnotatedString {
                    val lin = LineaLetra(ln.inicioMs, ln.texto, palabras)
                    palabras.forEachIndexed { k, p ->
                        val av = avancePalabra(lin, k, v.posicionMs, siguiente)
                        val t = p.texto.trim() + if (k < palabras.lastIndex) " " else ""
                        val n = Math.round(av * t.trimEnd().length)
                        val cantado = t.take(n)
                        val resto = t.drop(n)
                        if (cantado.isNotEmpty()) withStyle(SpanStyle(color = acento)) { append(cantado) }
                        if (resto.isNotEmpty()) withStyle(SpanStyle(color = apagado)) { append(resto) }
                    }
                }
            }
            Texto(texto, texto((38 * f).sp, FontWeight.ExtraBold, interlineado = (38 * f * 1.2f).sp).copy(textAlign = TextAlign.Center), Modifier.fillMaxWidth().padding(horizontal = 40.dp))
            Traduccion(ln, a, Color.White.copy(alpha = 0.6f), 38f * f, centrado = true)
        }
        l.lineas.getOrNull(i + 1)?.let { Texto(it.texto, texto((22 * f).sp, FontWeight.Bold, Color.White.copy(alpha = 0.55f)), lineas = 1) }
        l.lineas.getOrNull(i + 2)?.let { Texto(it.texto, texto((22 * f).sp, FontWeight.Bold, Color.White.copy(alpha = 0.3f)), lineas = 1) }
        FilaCss(Modifier.padding(top = 8.dp), separacion = 6.dp) {
            AioIcono(AioIconos.Microfono, AioColores.Apagado, 14.dp)
            Texto(
                if (l.porPalabra) "Resaltado palabra por palabra cuando la letra lo permite" else "Esta letra no trae tiempos por palabra: se reparte parejo en cada línea",
                texto(12.sp, color = AioColores.Apagado), sinCorte = true,
            )
        }
    }
}

/** Minimal: texto centrado y pequeño, solo la línea actual con el color principal. */
@Composable
private fun EstiloMinimal(v: VistaLetrasMusica, l: LetraMusica, a: AjustesMusica) {
    val acento = LocalAioTema.current.acento
    val f = factor(a)
    val i = v.lineaActual.coerceAtLeast(0)
    ColumnaCss(Modifier.fillMaxSize(), separacion = 18.dp, alinear = AlinearCss.Centro, justificar = Justificar.Centro) {
        for (k in (i - 2)..(i + 4)) {
            val ln = l.lineas.getOrNull(k) ?: continue
            if (k == i) {
                FilaCss(separacion = 10.dp) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(acento))
                    Texto(ln.texto.ifBlank { "♪" }, texto((22 * f).sp, FontWeight.SemiBold, acento), sinCorte = true)
                }
            } else Texto(ln.texto.ifBlank { "♪" }, texto((20 * f).sp, FontWeight.Medium, Color.White.copy(alpha = if (k < i) 0.3f else 0.6f)), lineas = 1)
            if (k == i) Traduccion(ln, a, Color.White.copy(alpha = 0.6f), 22f * f, centrado = true)
        }
    }
}

/** La letra de lo que suena. Ocupa todo el centro (con su columna de la izquierda). */
@Composable
internal fun LetrasMusica(motor: MotorMusica, estado: EstadoMusica, modifier: Modifier = Modifier) {
    val v = motor.vistaLetras()
    val a = motor.ajustes
    val c = v.cancion
    val base = colorMusica(c?.id ?: "", c?.color)
    val fondoBloque = oscurecerMusica(colorDePortada(c?.portada, base))
    FilaCss(modifier.fillMaxSize(), alinear = AlinearCss.Estirar) {
        if (!estado.letrasCompletas) ColumnaIzquierdaLetras(motor, estado, v, a)
        ColumnaCss(
            Modifier.pesoCss(1f).fillMaxHeight().padding(top = 18.dp, bottom = 16.dp, end = 32.dp, start = if (estado.letrasCompletas) 32.dp else 10.dp),
            separacion = 12.dp,
        ) {
            FilaCss(Modifier.fillMaxWidth(), separacion = 8.dp) {
                Texto("Estilo de letras", texto(12.sp, color = AioColores.Apagado), Modifier.padding(end = 4.dp), sinCorte = true)
                EstiloLetras.entries.forEach { e ->
                    val el = e == a.estiloLetras
                    Boton(
                        Modifier.accion("estilo:${e.name}", 999.dp) { motor.cambiarAjustes { it.copy(estiloLetras = e) } },
                        fondo = if (el) Color.White else Color.White.copy(alpha = 0.1f), forma = RoundedCornerShape(999.dp), clase = "chip",
                        relleno = PaddingValues(vertical = 8.dp, horizontal = 16.dp),
                    ) { Texto(e.titulo, texto(13.sp, FontWeight.Bold, if (el) AioColores.Fondo else AioColores.Texto), sinCorte = true) }
                }
                Box(Modifier.pesoCss(1f))
                IbMusica(
                    if (estado.letrasCompletas) AioIconos.PantallaCompleta else AioIconos.Monitor,
                    Modifier.accion("letras:completa", 12.dp) { estado.letrasCompletas = !estado.letrasCompletas },
                    tamano = 40.dp, tamanoIcono = 18.dp, fondo = Color.Black.copy(alpha = 0.35f),
                )
            }
            Texto(a.estiloLetras.descripcion, texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
            Box(Modifier.pesoCss(1f).fillMaxWidth().clipToBounds()) {
                val l = v.letra
                when {
                    c == null -> MensajeMusica("No suena nada.")
                    l == null -> MensajeMusica(if (v.carga == CargaMusica.Cargando) "Buscando la letra…" else v.mensaje ?: "No se encontró la letra de esta canción.")
                    l.lineas.isEmpty() -> MensajeMusica("Esta canción no tiene letra.")
                    else -> when (a.estiloLetras) {
                        EstiloLetras.Brillo -> EstiloBrillo(v, l, a)
                        EstiloLetras.Bloque -> EstiloBloque(v, l, a, fondoBloque)
                        EstiloLetras.Karaoke -> EstiloKaraoke(v, l, a)
                        EstiloLetras.Minimal -> EstiloMinimal(v, l, a)
                    }
                }
            }
        }
    }
}
