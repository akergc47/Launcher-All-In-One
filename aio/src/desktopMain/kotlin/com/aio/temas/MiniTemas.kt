package com.aio.temas

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import com.aio.ui.esquinaMasLejana
import com.aio.ui.radialCss
import kotlin.math.floor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.ui.AlinearCss
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Sombra
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.alinearCss
import com.aio.ui.bordePunteadoCss
import com.aio.ui.contornoCss
import com.aio.ui.flexCss
import com.aio.ui.medida
import com.aio.ui.sombras
import com.aio.ui.texto

/*
 * Miniaturas de los 13 temas tal como salen en «Temas de AIO» y «Más temas» (664 × 374, radio 14). Cada una es el
 * Inicio de ese tema en chico, con los mismos colores de ejemplo de la ilustración.
 */

internal const val AnchoMini = 664
internal const val AltoMini = 374

/** Colores de ejemplo de las portadas (los mismos de las ilustraciones). */
internal object ColoresMuestra {
    val Rojo = Color(0xFF7A2E2E)
    val Azul = Color(0xFF2E4A7A)
    val Morado = Color(0xFF3D2E7A)
    val Verde = Color(0xFF2E6B5A)
    val Cafe = Color(0xFF7A5A2E)
    val Gris = Color(0xFF4A4F5C)
    val Petroleo = Color(0xFF2E5F7A)
    val Vino = Color(0xFF6B2E5A)
    val Olivo = Color(0xFF5A6B2E)
    val Ladrillo = Color(0xFF7A3D2E)
    val Pino = Color(0xFF2F6E3B)
    val Tabaco = Color(0xFF6B4F2E)
}

/** position:absolute con left/top/width/height en px de CSS (lo que no se da queda en auto). */
internal fun Modifier.en(
    x: Number? = null, y: Number? = null, w: Number? = null, h: Number? = null,
    derecha: Number? = null, abajo: Number? = null,
): Modifier = absolutoCss(
    arriba = y?.toFloat()?.dp ?: Dp.Unspecified,
    derecha = derecha?.toFloat()?.dp ?: Dp.Unspecified,
    abajo = abajo?.toFloat()?.dp ?: Dp.Unspecified,
    izquierda = x?.toFloat()?.dp ?: Dp.Unspecified,
    ancho = w?.toFloat()?.dp ?: Dp.Unspecified,
    alto = h?.toFloat()?.dp ?: Dp.Unspecified,
)

/** inset:0. */
internal fun Modifier.lleno(): Modifier = en(0, 0, derecha = 0, abajo = 0)

/** Un <div> de color liso (o con [brocha]) y radio. */
@Composable
internal fun Cuadro(modifier: Modifier, color: Color = Color.Transparent, radio: Dp = 0.dp, brocha: Brush? = null, forma: Shape = RoundedCornerShape(radio)) {
    var m = modifier.clip(forma)
    m = if (brocha != null) m.background(brocha) else m.background(color)
    Box(m)
}

/** Elemento de tamaño fijo en una fila (flex:none: no se encoge aunque no quepa). */
internal fun Modifier.fijo(w: Number, h: Number): Modifier = flexCss(encoger = 0f).size(w.toFloat().dp, h.toFloat().dp)

internal fun estilo(tamano: Number, peso: Int = 400, color: Color = Color.White, espaciado: Number = 0) =
    texto(tamano.toFloat().sp, FontWeight(peso), color, espaciado = if (espaciado.toFloat() == 0f) TextUnit.Unspecified else espaciado.toFloat().sp)

/** Las miniaturas se muestran en pantalla completa (el Inicio de un tema): sin redondeo y escaladas. */
val LocalMiniEnPantalla = androidx.compose.runtime.staticCompositionLocalOf { false }

/**
 * Marco de la miniatura: 664 × 374, radio 14, recorta lo que se sale. En pantalla completa ([LocalMiniEnPantalla])
 * llena la pantalla con su color y escala la miniatura (la misma ilustración, más grande) al centro.
 */
@Composable
internal fun MarcoMini(fondo: Color, modifier: Modifier = Modifier, contenido: @Composable () -> Unit) {
    if (LocalMiniEnPantalla.current) {
        androidx.compose.foundation.layout.BoxWithConstraints(modifier.fillMaxSize().background(fondo).clipToBounds()) {
            val k = minOf(maxWidth / AnchoMini.dp, maxHeight / AltoMini.dp)
            CajaCss(Modifier.align(Alignment.Center).requiredSize(AnchoMini.dp, AltoMini.dp).graphicsLayer { scaleX = k; scaleY = k }.background(fondo), contenido = contenido)
        }
        return
    }
    CajaCss(modifier.flexCss(encoger = 0f).size(AnchoMini.dp, AltoMini.dp).clip(RoundedCornerShape(14.dp)).background(fondo), contenido = contenido)
}

/** El Inicio de un tema que solo está dibujado en miniatura: su miniatura en pantalla completa. */
@Composable
fun InicioMiniEnPantalla(id: IdTema, modifier: Modifier = Modifier) {
    androidx.compose.runtime.CompositionLocalProvider(LocalMiniEnPantalla provides true) { MiniTema(id, modifier) }
}

/** La miniatura de un tema. */
@Composable
fun MiniTema(id: IdTema, modifier: Modifier = Modifier) {
    when (id) {
        IdTema.Aurora -> MiniAurora(modifier)
        IdTema.Verde -> MiniVerde(modifier)
        IdTema.Toque -> MiniToque(modifier)
        IdTema.GranPantalla -> MiniGranPantalla(modifier)
        IdTema.SoloLogo -> MiniSoloLogo(modifier)
        IdTema.Vitrina -> MiniVitrina(modifier)
        IdTema.BibliotecaEscritorio -> MiniBibliotecaEscritorio(modifier)
        IdTema.LateralOscuro -> MiniLateralOscuro(modifier)
        IdTema.OlaAzul -> MiniOlaAzul(modifier)
        IdTema.SesentaYCuatro -> MiniSesentaYCuatro(modifier)
        IdTema.Cubo -> MiniCubo(modifier)
        IdTema.Canales -> MiniCanales(modifier)
        IdTema.Cuchillas -> MiniCuchillas(modifier)
    }
}

// ───────────────────────────── Temas de AIO ─────────────────────────────

/** Aurora (PS5): íconos cuadrados arriba, mitad derecha más clara, título en letra delgada y Jugar blanco. */
@Composable
private fun MiniAurora(modifier: Modifier) = with(ColoresMuestra) {
    MarcoMini(Color(0xFF0E2A5C), modifier) {
        Cuadro(Modifier.lleno(), Color(0xFF0E2A5C))
        Cuadro(Modifier.absolutoCss(arriba = 0.dp, derecha = 0.dp, anchoPct = 0.6f, altoPct = 1f), Color(0xFF1B3F7A))
        FilaCss(Modifier.en(22, 16), separacion = 14.dp, alinear = AlinearCss.Estirar) {
            Texto("Juegos", estilo(11, 700, Color(0xFFE8EEF8)), sinCorte = true)
            Texto("Multimedia", estilo(11, 400, Color(0xFFE8EEF8).copy(alpha = 0.7f)), sinCorte = true)
        }
        FilaCss(Modifier.en(22, 42), separacion = 8.dp) {
            Cuadro(Modifier.fijo(62, 62).contornoCss(2.dp, Color.White, 9.dp, 2.dp), Rojo, 9.dp)
            for (c in listOf(Azul, Morado, Verde, Cafe, Gris, Petroleo, Vino)) Cuadro(Modifier.fijo(46, 46), c, 9.dp)
        }
        Texto("HELLDIVERS 2", estilo(24, 300, espaciado = 0.3), Modifier.en(22, abajo = 70), sinCorte = true)
        FilaCss(Modifier.en(22, abajo = 26), separacion = 8.dp, alinear = AlinearCss.Inicio) {
            // align-items: stretch: el botón toma el alto del círculo (30); el texto queda arriba, después del relleno
            CajaCss(Modifier.height(30.dp).clip(CircleShape).background(Color.White).padding(vertical = 6.dp, horizontal = 22.dp)) {
                Texto("Jugar", estilo(12, 600, Color(0xFF111111)), sinCorte = true)
            }
            Cuadro(Modifier.fijo(30, 30), Color.White.copy(alpha = 0.2f), forma = CircleShape)
        }
    }
}

/** Verde (Xbox Series): mosaico grande enfocado, rejilla de mosaicos horizontales y fila de fijados. */
@Composable
private fun MiniVerde(modifier: Modifier) = with(ColoresMuestra) {
    MarcoMini(Color(0xFF17191C), modifier) {
        FilaCss(Modifier.en(18, 14), separacion = 8.dp) {
            Cuadro(Modifier.fijo(22, 22), Color(0xFF3A3A3A), forma = CircleShape)
            Texto("Jugador", estilo(11), sinCorte = true)
        }
        Cuadro(Modifier.en(18, 52, 250, 150).contornoCss(2.dp, Color.White, 4.dp, 2.dp), Azul, 4.dp)
        listOf(Morado, Verde, Cafe, Gris, Petroleo, Vino).forEachIndexed { i, c ->
            Cuadro(Modifier.en(282 + (i % 3) * 118, 52 + (i / 3) * 79, 110, 71), c, 4.dp)
        }
        // seis fijados con flex:1 en 628 px (gap 8): 98 cada uno
        for (i in 0 until 6) Cuadro(Modifier.en(18 + i * 106, abajo = 22, w = 98, h = 84), Color(0xFF2A2D31), 4.dp)
        Texto("Fijados", estilo(11, 600, Color(0xFF9BE29B)), Modifier.en(18, abajo = 112), sinCorte = true)
    }
}

/** Toque (Switch): tema claro, mosaicos cuadrados grandes con anillo cian e íconos redondos abajo. */
@Composable
private fun MiniToque(modifier: Modifier) = with(ColoresMuestra) {
    MarcoMini(Color(0xFFEBEBEB), modifier) {
        Cuadro(Modifier.en(20, 16, 26, 26), Color(0xFFC9C9C9), forma = CircleShape)
        Texto("7:24 · 82%", estilo(11, 400, Color(0xFF333333)), Modifier.en(y = 20, derecha = 20), sinCorte = true)
        FilaCss(Modifier.en(40, 96), separacion = 14.dp) {
            Cuadro(Modifier.fijo(138, 138).contornoCss(3.dp, Color(0xFF2EC5E8), 10.dp, 3.dp), Verde, 10.dp)
            for (c in listOf(Cafe, Gris, Petroleo, Vino)) Cuadro(Modifier.fijo(138, 138), c, 10.dp)
        }
        FilaCss(Modifier.en(0, abajo = 34, derecha = 0), separacion = 16.dp, justificar = com.aio.ui.Justificar.Centro) {
            repeat(7) {
                Box(Modifier.fijo(38, 38).sombras(19f, Sombra(Color.Black.copy(alpha = 0.2f), 0f, 1f, 3f)).clip(CircleShape).background(Color.White))
            }
        }
        Texto("Need for Speed Heat", estilo(13, 600, Color(0xFF222222)), Modifier.en(40, 250), sinCorte = true)
    }
}

/** Gran Pantalla (Steam Big Picture): pestañas de texto, «Recientes» horizontales y la biblioteca vertical. */
@Composable
private fun MiniGranPantalla(modifier: Modifier) = with(ColoresMuestra) {
    MarcoMini(Color(0xFF10182A), modifier) {
        Cuadro(Modifier.lleno(), Color(0xFF1A2840).copy(alpha = 0.9f))
        FilaCss(Modifier.en(0, 14, derecha = 0), separacion = 18.dp, justificar = com.aio.ui.Justificar.Centro, alinear = AlinearCss.Estirar) {
            val gris = Color(0xFFC7D5E0)
            Texto("Inicio", estilo(11, 400, gris), sinCorte = true)
            // <b> con border-bottom de 2 px blanco
            CajaCss(Modifier.drawBehind {
                val g = 2.dp.toPx()
                drawRect(Color.White, topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - g), size = androidx.compose.ui.geometry.Size(size.width, g))
            }.padding(bottom = 2.dp)) { Texto("Biblioteca", estilo(11, 700), sinCorte = true) }
            Texto("Tienda", estilo(11, 400, gris), sinCorte = true)
            Texto("Amigos", estilo(11, 400, gris), sinCorte = true)
        }
        Texto("Recientes", estilo(13, 600), Modifier.en(24, 60), sinCorte = true)
        FilaCss(Modifier.en(24, 84), separacion = 10.dp) {
            Cuadro(Modifier.fijo(170, 80).contornoCss(2.dp, Color.White, 4.dp), Cafe, 4.dp)
            for (c in listOf(Gris, Petroleo, Vino)) Cuadro(Modifier.fijo(170, 80), c, 4.dp)
        }
        Texto("Tu biblioteca", estilo(13, 600), Modifier.en(24, 190), sinCorte = true)
        FilaCss(Modifier.en(24, 214), separacion = 8.dp) {
            for (c in listOf(Petroleo, Vino, Olivo, Ladrillo, Pino, Tabaco, Rojo, Azul)) Cuadro(Modifier.fijo(64, 96), c, 3.dp)
        }
    }
}

/** Solo logo (minimalista): fondo difuminado del juego, el logo al centro, Jugar y puntos de posición. */
@Composable
private fun MiniSoloLogo(modifier: Modifier) {
    MarcoMini(Color.Black, modifier) {
        // inset:-20px con blur(6px) y opacidad .85: dentro de la tarjeta queda del color liso
        Cuadro(Modifier.lleno(), ColoresMuestra.Rojo.copy(alpha = 0.85f))
        Cuadro(Modifier.lleno(), Color.Black.copy(alpha = 0.35f))
        // left:50%; top:44%; transform:translate(-50%,-50%) con 300 × 90
        CajaCss(
            Modifier.en(332 - 150, 374 * 0.44f - 45, 300, 90).bordePunteadoCss(1.5.dp, Color.White.copy(alpha = 0.6f), 10.dp),
            alineacion = Alignment.Center,
        ) { Texto("Logo del juego", estilo(12), sinCorte = true) }
        FilaCss(Modifier.en(0, abajo = 60, derecha = 0), justificar = com.aio.ui.Justificar.Centro) {
            CajaCss(Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.92f)).padding(vertical = 7.dp, horizontal = 24.dp)) {
                Texto("Jugar", estilo(12, 700, Color(0xFF111111)), sinCorte = true)
            }
        }
        FilaCss(Modifier.en(0, abajo = 26, derecha = 0), separacion = 6.dp, justificar = com.aio.ui.Justificar.Centro) {
            for (i in 0 until 7) {
                val activo = i == 2
                Cuadro(Modifier.fijo(if (activo) 18 else 6, 6), Color.White.copy(alpha = if (activo) 0.95f else 0.45f), 3.dp)
            }
        }
    }
}

/** Vitrina vertical (clásico): portadas verticales arriba sin redondeo, título en mayúsculas y dos botones rectos. */
@Composable
private fun MiniVitrina(modifier: Modifier) = with(ColoresMuestra) {
    MarcoMini(Color(0xFF0B0D12), modifier) {
        Cuadro(Modifier.lleno(), Morado.copy(alpha = 0.55f))
        Cuadro(Modifier.lleno(), Color(0xFF0A0C12).copy(alpha = 0.55f))
        FilaCss(Modifier.en(20, 18), separacion = 10.dp) {
            Cuadro(Modifier.fijo(84, 120).contornoCss(2.dp, Color.White, 0.dp, 2.dp), Rojo)
            for (c in listOf(Azul, Morado, Verde, Cafe, Gris, Petroleo)) Cuadro(Modifier.fijo(74, 106), c)
        }
        ColumnaCss(Modifier.en(20, 168), alinear = AlinearCss.Inicio) {
            Texto("RED DEAD REDEMPTION 2", estilo(22, 800, espaciado = 1), sinCorte = true)
            Texto("2.6 h · Steam", estilo(11, 400, Color.White.copy(alpha = 0.75f)), Modifier.padding(top = 4.dp), sinCorte = true)
        }
        FilaCss(Modifier.en(20, abajo = 24), separacion = 8.dp, alinear = AlinearCss.Inicio) {
            // stretch: JUGAR toma el alto de DETALLES (29 con su borde)
            CajaCss(Modifier.height(29.dp).background(Color.White).padding(vertical = 6.dp, horizontal = 18.dp)) {
                Texto("JUGAR", estilo(12, 700, Color(0xFF111111)), sinCorte = true)
            }
            CajaCss(Modifier.border(1.dp, Color.White).padding(1.dp).padding(vertical = 6.dp, horizontal = 14.dp)) {
                Texto("DETALLES", estilo(12), sinCorte = true)
            }
        }
    }
}

// ───────────────────────────── Más temas ─────────────────────────────

private val NombresBiblioteca = listOf(
    "Red Dead Redemption 2" to ColoresMuestra.Rojo, "HELLDIVERS 2" to ColoresMuestra.Azul,
    "Need for Speed Heat" to ColoresMuestra.Morado, "Bodycam" to ColoresMuestra.Verde, "ARC Raiders" to ColoresMuestra.Cafe,
    "Fortnite" to ColoresMuestra.Gris, "Hades II" to ColoresMuestra.Petroleo, "The Witcher 3" to ColoresMuestra.Vino,
    "Forza Horizon 5" to ColoresMuestra.Olivo, "Diablo IV" to ColoresMuestra.Ladrillo,
)

/** Biblioteca de escritorio (como la biblioteca de Steam): lista a la izquierda, banner, Jugar verde y recientes. */
@Composable
private fun MiniBibliotecaEscritorio(modifier: Modifier) = with(ColoresMuestra) {
    MarcoMini(Color(0xFF1B2838), modifier) {
        Cuadro(Modifier.en(0, 0, 664, 30), Color(0xFF171A21))
        // un <span> de 11 px dentro de un bloque de 14 px; «BIBLIOTECA» en blanco con borde abajo azul (padding 3)
        val pestanas = buildAnnotatedString {
            append("INICIO   ")
            val i = length
            withStyle(SpanStyle(color = Color.White)) { append("BIBLIOTECA") }
            val f = length
            append("   AMIGOS   DESCARGAS")
            addStringAnnotation("borde", "", i, f)
        }
        Texto(
            pestanas, estilo(11, 700, Color(0xFFDCDEDF), espaciado = 1), Modifier.en(16, 9), sinCorte = true, puntal = 14.sp,
            alDibujar = { r ->
                val a = pestanas.getStringAnnotations("borde", 0, pestanas.length).first()
                val x0 = r.getHorizontalPosition(a.start, true)
                // el cuadro del <span> incluye el espaciado de su última letra
                val x1 = r.getHorizontalPosition(a.end, true)
                val desc = kotlin.math.round(11f * 0.2412f) // descendente de Inter redondeado
                val y = r.firstBaseline + desc + 3f
                drawRect(Color(0xFF66C0F4), topLeft = androidx.compose.ui.geometry.Offset(x0, y), size = androidx.compose.ui.geometry.Size(x1 - x0, 2f))
            },
        )
        ColumnaCss(Modifier.en(0, 30, 180, abajo = 0).background(Color(0xFF1F232B)).padding(vertical = 8.dp, horizontal = 6.dp), separacion = 2.dp) {
            Cuadro(Modifier.padding(bottom = 6.dp).size(168.dp, 20.dp), Color(0xFF2A2F38), 3.dp)
            NombresBiblioteca.forEachIndexed { i, (nombre, color) ->
                val activo = i == 0
                FilaCss(
                    Modifier.clip(RoundedCornerShape(3.dp)).background(if (activo) Color(0xFF3D4450) else Color.Transparent).padding(vertical = 3.dp, horizontal = 6.dp),
                    separacion = 6.dp,
                ) {
                    Cuadro(Modifier.fijo(12, 12), color, 2.dp)
                    Texto(nombre, estilo(10, 400, if (activo) Color.White else Color(0xFFB8C0CC)), sinCorte = true)
                }
            }
        }
        Cuadro(Modifier.en(180, 30, 484, 170), brocha = Brush.horizontalGradient(listOf(Color(0xFF3B1C1C), Rojo)))
        CajaCss(Modifier.en(200, 118, 170, 42).bordePunteadoCss(1.dp, Color.White.copy(alpha = 0.5f), 4.dp), alineacion = Alignment.Center) {
            Texto("Logo", estilo(10), sinCorte = true)
        }
        Cuadro(Modifier.en(180, 200, 484, 46), Color(0xFF23262E))
        // ▶ JUGAR (inline-flex, 29 de alto) y el texto de 10 px sobre la misma línea base
        CajaCss(Modifier.en(196, 209)) {
            CajaCss(
                Modifier.clip(RoundedCornerShape(3.dp)).background(Brush.horizontalGradient(listOf(Color(0xFF4CAF50), Color(0xFF2E8B3A))))
                    .padding(vertical = 7.dp, horizontal = 22.dp),
            ) { Texto("▶ JUGAR", estilo(12, 800), sinCorte = true) }
            Texto("ÚLTIMA VEZ: Hoy   ·   TIEMPO: 2.6 h", estilo(10, 400, Color(0xFFB8C0CC)), Modifier.en(116, 9), sinCorte = true)
        }
        Texto("JUEGOS RECIENTES", estilo(10, 700, Color(0xFFB8C0CC), espaciado = 0.8), Modifier.en(196, 258), sinCorte = true, puntal = 14.sp)
        FilaCss(Modifier.en(196, 276), separacion = 8.dp) {
            for (c in listOf(Azul, Morado, Verde, Cafe, Gris, Petroleo, Vino)) Cuadro(Modifier.fijo(62, 88), c, 2.dp)
        }
    }
}

/** Lateral oscuro (como Hydra): menú lateral, catálogo con banner y populares, muy oscuro y plano. */
@Composable
private fun MiniLateralOscuro(modifier: Modifier) = with(ColoresMuestra) {
    MarcoMini(Color(0xFF0F0F0F), modifier) {
        ColumnaCss(
            Modifier.en(0, 0, 170, abajo = 0).background(Color(0xFF121212)).drawBehind {
                drawRect(Color(0xFF262626), topLeft = androidx.compose.ui.geometry.Offset(size.width - 1f, 0f), size = androidx.compose.ui.geometry.Size(1f, size.height))
            }.padding(end = 1.dp).padding(vertical = 12.dp, horizontal = 8.dp),
            separacion = 3.dp,
        ) {
            Cuadro(Modifier.padding(bottom = 8.dp).size(153.dp, 24.dp), Color(0xFF1E1E1E), 6.dp)
            for (nombre in listOf("Inicio", "Catálogo", "Descargas", "Ajustes")) {
                val activo = nombre == "Catálogo"
                val color = if (activo) Color.White else Color(0xFF9A9A9A)
                FilaCss(
                    Modifier.clip(RoundedCornerShape(6.dp)).background(if (activo) Color(0xFF222222) else Color.Transparent).padding(vertical = 6.dp, horizontal = 10.dp),
                    separacion = 8.dp,
                ) {
                    Box(Modifier.fijo(10, 10).border(1.5.dp, color, RoundedCornerShape(3.dp)))
                    Texto(nombre, estilo(11, 400, color), sinCorte = true)
                }
            }
            Texto("MI BIBLIOTECA", estilo(9, 700, Color(0xFF6F6F6F), espaciado = 0.8), Modifier.padding(start = 10.dp, end = 10.dp, top = 12.dp, bottom = 4.dp), sinCorte = true)
            for ((nombre, color) in NombresBiblioteca.take(6)) {
                FilaCss(Modifier.padding(vertical = 4.dp, horizontal = 10.dp), separacion = 7.dp) {
                    Cuadro(Modifier.fijo(14, 14), color, 3.dp)
                    Texto(nombre, estilo(10, 400, Color(0xFFBDBDBD)))
                }
            }
        }
        FilaCss(
            Modifier.en(170, 0, derecha = 0, h = 44).drawBehind {
                drawRect(Color(0xFF262626), topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - 1f), size = androidx.compose.ui.geometry.Size(size.width, 1f))
            }.padding(bottom = 1.dp).padding(horizontal = 16.dp),
            justificar = com.aio.ui.Justificar.Entre,
        ) {
            Texto("Catálogo", estilo(13, 700), sinCorte = true)
            Cuadro(Modifier.fijo(170, 24), Color(0xFF1E1E1E), 6.dp)
        }
        Cuadro(Modifier.en(186, 58, 462, 140), radio = 8.dp, brocha = Brush.horizontalGradient(listOf(Azul, Morado)))
        Texto("Clair Obscur: Expedition 33", estilo(18, 800), Modifier.en(202, 150), sinCorte = true, puntal = 14.sp)
        Texto("Populares en tus fuentes", estilo(11, 700), Modifier.en(186, 210), sinCorte = true, puntal = 14.sp)
        FilaCss(Modifier.en(186, 230), separacion = 10.dp) {
            for (c in listOf(Cafe, Gris, Petroleo, Vino)) Box(Modifier.fijo(118, 150).clip(RoundedCornerShape(6.dp)).background(c).border(1.dp, Color(0xFF2A2A2A), RoundedCornerShape(6.dp)))
        }
    }
}

/** Ola azul (PS4): fondo azul con ondas, fila de cuadros en la que el elegido crece, Jugar y Opciones. */
@Composable
private fun MiniOlaAzul(modifier: Modifier) = with(ColoresMuestra) {
    MarcoMini(Color(0xFF0B2E6B), modifier) {
        Box(Modifier.lleno().medida("icon", "icono-111").drawBehind {
            radialCss(size.width * 1.2f, size.height * 0.9f, androidx.compose.ui.geometry.Offset(size.width * 0.3f, size.height * 0.1f),
                    0f to Color(0xFF2D6FD1), 0.6f to Color(0xFF0B2E6B), 1f to Color(0xFF071A40))
            // las tres ondas del SVG (viewBox 664 × 374, a tamaño real)
            val ondas = listOf(
                floatArrayOf(0f, 250f, 150f, 200f, 300f, 300f, 664f, 220f) to 0.18f,
                floatArrayOf(0f, 280f, 180f, 230f, 360f, 320f, 664f, 250f) to 0.12f,
                floatArrayOf(0f, 310f, 200f, 270f, 380f, 340f, 664f, 290f) to 0.08f,
            )
            for ((p, a) in ondas) {
                val camino = androidx.compose.ui.graphics.Path().apply { moveTo(p[0], p[1]); cubicTo(p[2], p[3], p[4], p[5], p[6], p[7]) }
                drawPath(camino, Color.White.copy(alpha = a), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f))
            }
        })
        FilaCss(Modifier.en(0, 16, derecha = 0), separacion = 16.dp, justificar = com.aio.ui.Justificar.Centro) {
            repeat(9) { Cuadro(Modifier.fijo(22, 22), Color.White.copy(alpha = 0.22f), 6.dp) }
        }
        FilaCss(Modifier.en(30, 80), separacion = 10.dp, alinear = AlinearCss.Inicio) {
            Cuadro(
                Modifier.fijo(120, 120).sombras(3f, Sombra(Color.White.copy(alpha = 0.35f), desenfoque = 24f)).contornoCss(2.dp, Color.White, 3.dp),
                Rojo, 3.dp,
            )
            for (c in listOf(Azul, Morado, Verde, Cafe, Gris, Petroleo)) Cuadro(Modifier.fijo(70, 70), c, 3.dp)
        }
        Texto("Red Dead Redemption 2", estilo(17, 300), Modifier.en(30, 212), sinCorte = true, puntal = 14.sp)
        FilaCss(Modifier.en(30, 240), separacion = 8.dp, alinear = AlinearCss.Inicio) {
            // stretch: Jugar toma el alto de Opciones (26 con su borde)
            CajaCss(Modifier.height(26.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.9f)).padding(vertical = 5.dp, horizontal = 18.dp)) {
                Texto("Jugar", estilo(11, 700, Color(0xFF0B2E6B)), sinCorte = true)
            }
            CajaCss(Modifier.border(1.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(2.dp)).padding(1.dp).padding(vertical = 5.dp, horizontal = 12.dp)) {
                Texto("Opciones", estilo(11), sinCorte = true)
            }
        }
    }
}

/** Sesenta y cuatro (N64): fondo de rombos, cartuchos de colores, recuadro amarillo y botones de colores. */
@Composable
private fun MiniSesentaYCuatro(modifier: Modifier) {
    val claro = Color(0xFF1D2A8F)
    MarcoMini(Color(0xFF13207A), modifier) {
        // conic-gradient(from 45deg, claro 0 25%, oscuro 0 50%, claro 0 75%, oscuro 0) en mosaicos de 40 × 40:
        // en cada mosaico los triángulos de la izquierda y la derecha son claros
        Box(Modifier.lleno().drawBehind {
            val camino = androidx.compose.ui.graphics.Path()
            var y = 0f
            while (y < size.height) {
                var x = 0f
                while (x < size.width) {
                    camino.moveTo(x, y); camino.lineTo(x + 20f, y + 20f); camino.lineTo(x, y + 40f); camino.close()
                    camino.moveTo(x + 40f, y); camino.lineTo(x + 20f, y + 20f); camino.lineTo(x + 40f, y + 40f); camino.close()
                    x += 40f
                }
                y += 40f
            }
            drawPath(camino, claro)
        })
        FilaCss(Modifier.en(22, 16), separacion = 6.dp, alinear = AlinearCss.Inicio) {
            listOf(Color(0xFFE3262E) to -8f, Color(0xFF1E9F3E) to -3f, Color(0xFFF7C21A) to 2f, Color(0xFF1F5AE0) to 7f).forEach { (c, g) ->
                Box(Modifier.fijo(18, 18).graphicsLayer { rotationZ = g }.clip(RoundedCornerShape(4.dp)).background(c))
            }
            Texto(
                "MIS JUEGOS",
                estilo(16, 800, espaciado = 1).copy(shadow = androidx.compose.ui.graphics.Shadow(Color.Black, androidx.compose.ui.geometry.Offset(2f, 2f), 0f)),
                Modifier.padding(start = 6.dp), sinCorte = true,
            )
        }
        val cartuchos = listOf("HELLDIVERS 2" to Color(0xFFE3262E), "BODYCAM" to Color(0xFF1E9F3E), "FORZA 5" to Color(0xFFF7C21A), "HADES II" to Color(0xFF1F5AE0))
        val formaCartucho = RoundedCornerShape(10.dp, 10.dp, 4.dp, 4.dp)
        cartuchos.forEachIndexed { i, (nombre, color) ->
            CajaCss(
                Modifier.en(26 + i * 132, 64, 118, 96)
                    .drawBehind {
                        // box-shadow: 0 4px 0 #3A3A3A (abajo, afuera)
                        translate(top = 4.dp.toPx()) { drawOutline(formaCartucho.createOutline(size, layoutDirection, this), Color(0xFF3A3A3A)) }
                    }
                    .clip(formaCartucho).background(Color(0xFF6E6E6E))
                    .drawBehind { drawRect(Color(0xFF555555), topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - 6f)) },
            ) {
                CajaCss(
                    Modifier.en(10, 10, derecha = 10, h = 56).clip(RoundedCornerShape(4.dp)).background(color).padding(vertical = 4.dp, horizontal = 6.dp),
                    alineacion = Alignment.BottomStart,
                ) {
                    Texto(
                        nombre,
                        estilo(9, 800).copy(shadow = androidx.compose.ui.graphics.Shadow(Color.Black, androidx.compose.ui.geometry.Offset(1f, 1f), 0f)),
                        sinCorte = true,
                    )
                }
            }
        }
        Box(Modifier.en(150, 56, 134, 112).sombras(14f, Sombra(Color.Black, extension = 3f)).border(4.dp, Color(0xFFF7C21A), RoundedCornerShape(14.dp)))
        ColumnaCss(
            Modifier.en(26, 196, 612).sombras(12f, Sombra(Color.Black, 6f, 6f)).clip(RoundedCornerShape(12.dp)).background(Color.White)
                .border(4.dp, Color.Black, RoundedCornerShape(12.dp)).padding(4.dp).padding(vertical = 10.dp, horizontal = 16.dp),
        ) {
            Texto("BODYCAM", estilo(16, 800, Color(0xFF111111)), sinCorte = true)
            Texto("10 h jugadas · Steam · ¡Presiona A para jugar!", estilo(11, 400, Color(0xFF333333)), Modifier.padding(top = 2.dp), sinCorte = true)
        }
        FilaCss(Modifier.en(26, 300), separacion = 10.dp) {
            listOf("A" to Color(0xFF1F5AE0), "B" to Color(0xFF1E9F3E), "▲" to Color(0xFFF7C21A), "▼" to Color(0xFFF7C21A)).forEach { (l, c) ->
                CajaCss(Modifier.fijo(34, 34).sombras(17f, Sombra(Color.Black, 0f, 3f)).clip(CircleShape).background(c), alineacion = Alignment.Center) {
                    Texto(l, estilo(12, 800), sinCorte = true)
                }
            }
        }
    }
}

/** Cubo (GameCube): cubo que gira al centro, menú en cruz y discos abajo. */
@Composable
private fun MiniCubo(modifier: Modifier) = with(ColoresMuestra) {
    MarcoMini(Color(0xFF2A1E70), modifier) {
        Box(Modifier.lleno().drawBehind {
            radialCss(size.width * 0.8f, size.height * 0.8f, androidx.compose.ui.geometry.Offset(size.width * 0.5f, size.height * 0.45f),
                    0f to Color(0xFF5A48C8), 0.6f to Color(0xFF2A1E70), 1f to Color(0xFF140E3A))
        })
        CuboQueGira(Modifier.en(272, 92, 120, 120))
        @Composable
        fun Pastilla(t: String, x: Int, y: Int, activa: Boolean) {
            CajaCss(Modifier.en(x, y).clip(CircleShape).background(if (activa) Color.White else Color.White.copy(alpha = 0.12f)).padding(vertical = 8.dp, horizontal = 16.dp)) {
                Texto(t, estilo(12, 800, if (activa) Color(0xFF3A2A9A) else Color(0xFFE6E2FF), espaciado = 0.5), sinCorte = true)
            }
        }
        Pastilla("JUEGOS", 110, 70, true)
        Pastilla("MÚSICA", 450, 70, false)
        Pastilla("AJUSTES", 110, 230, false)
        Pastilla("CINE", 450, 230, false)
        FilaCss(Modifier.en(0, abajo = 22, derecha = 0), separacion = 10.dp, justificar = com.aio.ui.Justificar.Centro) {
            for (c in listOf(Rojo, Azul, Morado, Verde, Cafe, Gris)) {
                Box(Modifier.fijo(54, 54).sombras(27f, Sombra(Color.Black.copy(alpha = 0.4f), 0f, 4f, 12f)).clip(CircleShape).drawBehind {
                    // radial-gradient(circle at 35% 30%, #fff 0 6%, color 7% 60%, #222 61% 66%, color 67%)
                    val centro = androidx.compose.ui.geometry.Offset(size.width * 0.35f, size.height * 0.30f)
                    val r = esquinaMasLejana(centro)
                    drawRect(Brush.radialGradient(
                        0f to Color.White, 0.06f to Color.White, 0.07f to c, 0.60f to c, 0.61f to Color(0xFF222222), 0.66f to Color(0xFF222222), 0.67f to c, 1f to c,
                        center = centro, radius = r,
                    ))
                })
            }
        }
    }
}

/** Canales (Wii): cuadrícula de canales sobre rayas claras y la barra de abajo con el reloj grande. */
@Composable
private fun MiniCanales(modifier: Modifier) = with(ColoresMuestra) {
    MarcoMini(Color(0xFFEFEFEF), modifier) {
        // repeating-linear-gradient(0deg, #F6F6F6 0 6px, #EFEFEF 6px 12px): desde abajo
        Box(Modifier.lleno().drawBehind {
            var y = size.height
            while (y > -12f) {
                drawRect(Color(0xFFF6F6F6), topLeft = androidx.compose.ui.geometry.Offset(0f, y - 6f), size = androidx.compose.ui.geometry.Size(size.width, 6f))
                y -= 12f
            }
        })
        val degradados = listOf(Rojo to Verde, Azul to Cafe, Morado to Gris, Verde to Petroleo, Cafe to Vino, Gris to Olivo, Petroleo to Ladrillo)
        for (i in 0 until 12) {
            val forma = RoundedCornerShape(12.dp)
            val fondo: Brush = if (i < 7) com.aio.ui.degradadoLinealCss(135f, 0f to degradados[i].first, 1f to degradados[i].second) else androidx.compose.ui.graphics.SolidColor(Color(0xFFE4E4E4))
            Box(
                Modifier.en(22 + (i % 4) * 154, 20 + (i / 4) * 96, 138, 82)
                    .sombras(12f, Sombra(Color(0xFFC2C2C2), 0f, 2f))
                    .clip(forma).background(fondo)
                    .border(3.dp, if (i == 0) Color(0xFF36B6F2) else Color(0xFFD2D2D2), forma),
            )
        }
        BarraCanales(Modifier.en(0, abajo = 0, derecha = 0, h = 56))
    }
}

/** Cuchillas (Xbox 360): pestañas tipo navaja a la izquierda, panel claro con menú de lista y fondo verde. */
@Composable
private fun MiniCuchillas(modifier: Modifier) {
    MarcoMini(Color(0xFF2B5E16), modifier) {
        Box(Modifier.lleno().drawBehind {
            radialCss(size.width * 0.7f, size.height * 0.9f, androidx.compose.ui.geometry.Offset(size.width * 0.8f, size.height * 0.4f),
                    0f to Color(0xFF9FD86B), 0.55f to Color(0xFF4C9A2A), 1f to Color(0xFF2B5E16))
        })
        // pestañas (las de 108 y 138 quedan detrás del panel, que tiene z-index 3)
        Cuadro(Modifier.en(18, 24, 26, abajo = 24), Color(0xFF6BBF3B), 6.dp)
        Cuadro(Modifier.en(48, 24, 26, abajo = 24), Color(0xFF3E8E2A), 6.dp)
        Cuadro(Modifier.en(108, 24, 26, abajo = 24), Color(0xFF2F6E22), 6.dp)
        Cuadro(Modifier.en(138, 24, 26, abajo = 24), Color(0xFF205418), 6.dp)
        TextoVertical("INICIO", estilo(10, 800, espaciado = 1), Modifier.en(25, 40))
        TextoVertical("JUEGOS", estilo(10, 800, espaciado = 1), Modifier.en(55, 40))
        Box(
            Modifier.en(78, 24, 430, abajo = 24).sombras(6f, Sombra(Color.Black.copy(alpha = 0.35f), 0f, 10f, 30f))
                .clip(RoundedCornerShape(6.dp)).background(Brush.verticalGradient(listOf(Color(0xFFF4F6F4), Color(0xFFD9DEDA)))),
        )
        ColumnaCss(Modifier.en(96, 40, 400), alinear = AlinearCss.Inicio) {
            Texto("Juegos", estilo(16, 800, Color(0xFF2E5E1E)), sinCorte = true)
            FilaCss(Modifier.padding(top = 12.dp), separacion = 10.dp, alinear = AlinearCss.Estirar) {
                Cuadro(Modifier.fijo(180, 110).contornoCss(3.dp, Color(0xFFF7A000), 4.dp), ColoresMuestra.Azul, 4.dp)
                ColumnaCss(separacion = 8.dp) {
                    for (t in listOf("Jugar HELLDIVERS 2", "Biblioteca completa", "Descubrir")) {
                        FilaCss(
                            Modifier.size(200.dp, 30.dp).clip(RoundedCornerShape(4.dp)).background(Color.White)
                                .border(1.dp, Color(0xFFC9CFCA), RoundedCornerShape(4.dp)).padding(1.dp).padding(horizontal = 8.dp),
                        ) { Texto(t, estilo(10, 400, Color(0xFF333333)), sinCorte = true) }
                    }
                }
            }
            Texto("315 h · Steam · Amigos jugando: 2", estilo(10, 400, Color(0xFF555555)), Modifier.padding(top = 14.dp), sinCorte = true)
        }
        // columna derecha: cuatro cuadros con flex:1 en 294 px (gap 6): 69 cada uno
        for (i in 0 until 4) Cuadro(Modifier.en(514, 40 + i * 75, 120, 69), Color.White.copy(alpha = 0.2f), 4.dp)
    }
}

// ───────────────────────────── Piezas ─────────────────────────────

/** El cubo del tema Cubo (SVG de 120 × 120 con tres caras) girando: spin 8 s lineal sin fin, alrededor de su centro. */
@Composable
private fun CuboQueGira(modifier: Modifier) {
    val t = rememberInfiniteTransition(label = "cubo")
    val giro = t.animateFloat(0f, 360f, infiniteRepeatable(tween(8000, easing = LinearEasing)), label = "giro")
    Box(modifier.graphicsLayer { rotationZ = giro.value }.medida("icon", "icono-112").drawBehind {
        val k = size.width / 120f
        fun cara(c: Color, vararg p: Float) {
            val camino = Path().apply {
                moveTo(p[0] * k, p[1] * k)
                var i = 2
                while (i < p.size) { lineTo(p[i] * k, p[i + 1] * k); i += 2 }
                close()
            }
            drawPath(camino, c)
        }
        cara(Color(0xFF8C7BFF), 60f, 8f, 106f, 34f, 60f, 60f, 14f, 34f)
        cara(Color(0xFF5B49D6), 14f, 34f, 60f, 60f, 60f, 112f, 14f, 86f)
        cara(Color(0xFF3F2FB0), 106f, 34f, 60f, 60f, 60f, 112f, 106f, 86f)
    })
}

/**
 * Barra de abajo de Canales: 56 de alto, degradado #DCDCDC → #C4C4C4, borde de arriba de 3 px #36B6F2 y
 * border-radius: 40% 40% 0 0 / 30px 30px 0 0 (el borde se adelgaza en las curvas, como lo pinta el navegador).
 */
@Composable
private fun BarraCanales(modifier: Modifier) {
    val azul = Color(0xFF36B6F2)
    FilaCss(
        modifier.drawBehind {
            val rx = size.width * 0.4f
            val ry = 30.dp.toPx()
            val b = 3.dp.toPx()
            val exterior = RoundRect(0f, 0f, size.width, size.height, CornerRadius(rx, ry), CornerRadius(rx, ry), CornerRadius.Zero, CornerRadius.Zero)
            val interior = RoundRect(0f, b, size.width, size.height, CornerRadius(rx, ry - b), CornerRadius(rx, ry - b), CornerRadius.Zero, CornerRadius.Zero)
            drawPath(Path().apply { addRoundRect(exterior) }, Brush.verticalGradient(listOf(Color(0xFFDCDCDC), Color(0xFFC4C4C4)), startY = b, endY = size.height))
            drawPath(Path().apply { fillType = PathFillType.EvenOdd; addRoundRect(exterior); addRoundRect(interior) }, azul)
        }.padding(top = 3.dp).padding(horizontal = 40.dp),
        justificar = com.aio.ui.Justificar.Entre,
    ) {
        Box(Modifier.fijo(40, 40).clip(CircleShape).background(Color.White).border(3.dp, azul, CircleShape))
        Texto("7:24 · Dom 6/12", estilo(20, 300, Color(0xFF6A6A6A)), sinCorte = true)
        Box(Modifier.fijo(40, 40).clip(CircleShape).background(Color.White).border(3.dp, azul, CircleShape))
    }
}

/**
 * writing-mode: vertical-rl con transform: rotate(180deg): el texto se lee de abajo hacia arriba. La caja mide lo
 * que el renglón de alto y lo que el texto de largo.
 */
@Composable
private fun TextoVertical(t: String, estilo: TextStyle, modifier: Modifier) {
    Layout({ Texto(t, estilo, sinCorte = true) }, modifier) { m, _ ->
        val p = m.first().measure(Constraints())
        layout(p.height, p.width) {
            val dx = (p.height - p.width) / 2f
            val dy = (p.width - p.height) / 2f
            p.placeWithLayer(floor(dx).toInt(), floor(dy).toInt()) {
                rotationZ = -90f
                translationX = dx - floor(dx)
                translationY = dy - floor(dy)
            }
        }
    }
}
