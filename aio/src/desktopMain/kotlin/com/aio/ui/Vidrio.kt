package com.aio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Fondo de la pantalla que el vidrio vuelve a dibujar desenfocado detrás de sí (backdrop-filter).
 * [dibujar] pinta el fondo completo de la pantalla en coordenadas de la raíz; [tamano] es el de la pantalla.
 */
class FondoCompartido(val tamano: DpSize, val dibujar: @Composable () -> Unit)

val LocalFondoCompartido = compositionLocalOf<FondoCompartido?> { null }

/** Intensidad del Liquid Glass (Configuración › Pantalla y sonido › Efecto de vidrio). */
enum class NivelVidrio(val desenfoque: Float, val saturacion: Float, val brillo: Float) {
    Suave(10f, 1.5f, 1f),
    Normal(24f, 1.9f, 1.06f),
    Intenso(40f, 2.3f, 1.12f),
}

/**
 * «.glass» de las ilustraciones (Liquid Glass): degradado blanco a 135°, borde blanco al 32 %,
 * brillos interiores (::before y ::after), sombra 0 22 50 al 42 % y el fondo desenfocado con saturación y brillo.
 * Como en CSS (box-sizing: border-box) el borde de 1 px va dentro del tamaño y el contenido empieza después del borde.
 */
@Composable
fun Vidrio(
    modifier: Modifier = Modifier,
    radio: Dp = 18.dp,
    nivel: NivelVidrio = NivelVidrio.Normal,
    /** Otro fondo en lugar del degradado blanco de 135° (p. ej. las columnas con su color arriba). */
    fondoPropio: Brush? = null,
    /** background-color debajo del degradado (p. ej. rgba(20,24,33,.45) en el Carrusel). */
    colorFondo: Color = Color.Transparent,
    /**
     * Con los brillos ::before/::after y los bordes de luz a los lados (la mayoría de las ilustraciones). Sin ellos
     * (Carrusel): solo el degradado, la luz de arriba (inset 0 1px), la de abajo (inset 0 -1px 1px) y la sombra.
     */
    capas: Boolean = true,
    contenido: @Composable () -> Unit,
) {
    val forma = RoundedCornerShape(radio)
    val r = radio.value
    var posicion by remember { mutableStateOf(Offset.Zero) }
    val fondo = LocalFondoCompartido.current
    val densidad = LocalDensity.current.density
    // CajaCss: las capas van en position:absolute (inset 0) y el contenido da el tamaño con sus medidas exactas
    CajaCss(
        modifier
            .sombras(r, Sombra(Color.Black.copy(alpha = 0.42f), y = 22f, desenfoque = 50f))
            .onGloballyPositioned { posicion = it.positionInRoot() }
            .medida("caja", "glass")
            .clip(forma),
    ) {
        FondoDesenfocado(fondo, posicion, nivel.desenfoque, nivel.saturacion, nivel.brillo)
        // fondo de 135°, las sombras «inset» del propio .glass (dentro del borde de 1 px) y el borde
        Box(
            Modifier
                .absolutoCss(arriba = 0.dp, derecha = 0.dp, abajo = 0.dp, izquierda = 0.dp)
                .background(colorFondo)
                .background(
                    fondoPropio ?: degradadoLinealCss(
                        135f,
                        0f to Color.White.copy(alpha = 0.22f),
                        0.42f to Color.White.copy(alpha = 0.07f),
                        1f to Color.White.copy(alpha = 0.05f),
                    ),
                )
                .border(1.dp, Color.White.copy(alpha = 0.32f), forma)
                .sombrasInteriores(
                    r - 1f,
                    *(
                        listOf(
                            Sombra(Color.White.copy(alpha = 0.70f), y = 1f, interior = true),
                            Sombra(Color.White.copy(alpha = 0.20f), y = -1f, desenfoque = 1f, interior = true),
                        ) + if (capas) {
                            listOf(
                                Sombra(Color.White.copy(alpha = 0.14f), x = 1f, interior = true),
                                Sombra(Color.White.copy(alpha = 0.10f), x = -1f, interior = true),
                            )
                        } else {
                            emptyList()
                        }
                        ).toTypedArray(),
                    margen = 1f,
                ),
        )
        if (capas) CapasVidrio(forma, r)
        // el contenido va dentro del borde y hereda el text-shadow 0 1px 2px rgba(0,0,0,.3) del .glass
        CompositionLocalProvider(LocalSombraTexto provides sombraTextoCss(Color.Black.copy(alpha = 0.3f), 0f, 1f, 2f)) {
            CajaCss(Modifier.padding(1.dp), contenido = contenido)
        }
    }
}

/** ::before (dos brillos radiales) y ::after (brillo arriba, sombra abajo) del «.glass». */
@Composable
private fun CapasVidrio(forma: RoundedCornerShape, r: Float) {
    // ::before: ocupa el interior del borde (radio 18) con dos brillos radiales
    Box(
        Modifier
            .absolutoCss(arriba = 0.dp, derecha = 0.dp, abajo = 0.dp, izquierda = 0.dp)
            .padding(1.dp)
            .clip(forma)
            .drawBehind {
                degradadoRadialElipse(1.4f, 0.7f, 0.12f, -0.12f, Color.White.copy(alpha = 0.42f), 0.46f)
                degradadoRadialElipse(0.9f, 0.6f, 1f, 1.25f, Color.White.copy(alpha = 0.16f), 0.52f)
            },
    )
    // ::after: 1 px más adentro (radio 18), brillo arriba y sombra abajo
    Box(
        Modifier
            .absolutoCss(arriba = 0.dp, derecha = 0.dp, abajo = 0.dp, izquierda = 0.dp)
            .padding(2.dp)
            .sombrasInteriores(
                r,
                Sombra(Color.White.copy(alpha = 0.35f), y = 10f, desenfoque = 18f, extension = -10f, interior = true),
                Sombra(Color.Black.copy(alpha = 0.30f), y = -12f, desenfoque = 20f, extension = -12f, interior = true),
            ),
    )
}


/**
 * El fondo de la pantalla desenfocado detrás de una capa (backdrop-filter: blur saturate brightness), en
 * position:absolute con inset 0 dentro de una CajaCss. [posicion]: dónde está la capa en la ventana.
 */
@Composable
internal fun FondoDesenfocado(fondo: FondoCompartido?, posicion: Offset, desenfoque: Float, saturacion: Float, brillo: Float) {
    if (fondo == null) return
    val densidad = LocalDensity.current.density
            Box(
                Modifier
                    .absolutoCss(arriba = 0.dp, derecha = 0.dp, abajo = 0.dp, izquierda = 0.dp)
                    .graphicsLayer { renderEffect = filtroFondo(desenfoque, saturacion, brillo, densidad); clip = true },
            ) {
                // El fondo completo de la pantalla, puesto de modo que su (0,0) caiga en el (0,0) de la ventana.
                // (Con requiredSize Compose lo centraría al no caber: por eso se coloca a mano.)
                Box(
                    Modifier.layout { medible, restricciones ->
                        val p = medible.measure(Constraints.fixed(fondo.tamano.width.roundToPx(), fondo.tamano.height.roundToPx()))
                        val w = if (restricciones.hasBoundedWidth) restricciones.maxWidth else restricciones.minWidth
                        val h = if (restricciones.hasBoundedHeight) restricciones.maxHeight else restricciones.minHeight
                        layout(w, h) {
                            p.place(-posicion.x.roundToInt(), -posicion.y.roundToInt())
                        }
                    },
                ) {
                    // La copia del fondo solo se ve: no se anota para la revisión (ya se anotó la de verdad), no entra
                    // al mapa de enfoque ni recibe botones del control, y el ratón no la toca (un clic en un hueco
                    // del panel no debe apretar lo que está detrás).
                    CompositionLocalProvider(
                        LocalRegistroMedidas provides null,
                        com.aio.entrada.LocalMapaEnfoque provides null,
                        com.aio.entrada.LocalDespachador provides null,
                    ) {
                        Box(Modifier.soloDibujo(), propagateMinConstraints = true) { fondo.dibujar() }
                    }
                }
            }
}

/** Efecto de las capas flotantes (Configuración › Pantalla y sonido › Efecto de vidrio). */
enum class EfectoCapas(val nombre: String, val descripcion: String) {
    LiquidGlass("Liquid Glass", "Vidrio con brillo y relieve (recomendado)"),
    Desenfoque("Desenfoque", "Fondo borroso, sin brillo"),
    Transparente("Transparente", "Se ve lo de atrás, sin desenfoque"),
    Solido("Sólido", "Sin transparencia: lo más ligero"),
}

/** Tinte de las capas con Liquid Glass. */
enum class TinteCapas(val nombre: String) { Neutro("Neutro"), ColorPrincipal("Color principal"), Oscuro("Oscuro") }

/** El degradado del tinte (Neutro = el degradado blanco de siempre: null). */
fun brochaTinte(tinte: TinteCapas, acento: Color): Brush? = when (tinte) {
    TinteCapas.Neutro -> null
    TinteCapas.ColorPrincipal -> degradadoLinealCss(135f, 0f to acento.copy(alpha = 0x66 / 255f), 1f to acento.copy(alpha = 0x1F / 255f))
    TinteCapas.Oscuro -> degradadoLinealCss(135f, 0f to Color(10, 12, 18).copy(alpha = 0.55f), 1f to Color(10, 12, 18).copy(alpha = 0.3f))
}

/**
 * Una capa flotante (aviso, mini reproductor, menú rápido…) con el efecto elegido: Liquid Glass (con su
 * [nivel] de intensidad y el [tinte], que solo cambia el vidrio), Desenfoque (fondo borroso sin brillo),
 * Transparente o Sólido. Con borde de 1 px (dentro del tamaño) y su sombra, como «.fx-blur», «.fx-clear» y «.fx-solid».
 */
@Composable
fun CapaFlotante(
    modifier: Modifier = Modifier,
    efecto: EfectoCapas = EfectoCapas.LiquidGlass,
    nivel: NivelVidrio = NivelVidrio.Normal,
    tinte: TinteCapas = TinteCapas.Neutro,
    radio: Dp = 22.dp,
    contenido: @Composable () -> Unit,
) {
    if (efecto == EfectoCapas.LiquidGlass) {
        Vidrio(modifier, radio = radio, nivel = nivel, fondoPropio = brochaTinte(tinte, LocalAioTema.current.acento), contenido = contenido)
        return
    }
    val forma = RoundedCornerShape(radio)
    var posicion by remember { mutableStateOf(Offset.Zero) }
    val (fondoColor, borde, sombra) = when (efecto) {
        EfectoCapas.Desenfoque -> Triple(Color(22, 26, 36).copy(alpha = 0.5f), Color.White.copy(alpha = 0.10f), 0.35f)
        EfectoCapas.Transparente -> Triple(Color(22, 26, 36).copy(alpha = 0.58f), Color.White.copy(alpha = 0.08f), 0.30f)
        else -> Triple(Color(0xFF1C2130), Color(0xFF2A3142), 0.45f)
    }
    val fondo = LocalFondoCompartido.current
    CajaCss(
        modifier
            .sombras(radio.value, Sombra(Color.Black.copy(alpha = sombra), y = 20f, desenfoque = 50f))
            .onGloballyPositioned { posicion = it.positionInRoot() }
            .clip(forma),
    ) {
        if (efecto == EfectoCapas.Desenfoque) FondoDesenfocado(fondo, posicion, 22f, 1.2f, 1f)
        Box(
            Modifier
                .absolutoCss(arriba = 0.dp, derecha = 0.dp, abajo = 0.dp, izquierda = 0.dp)
                .background(fondoColor)
                .border(1.dp, borde, forma),
        )
        CompositionLocalProvider(LocalSombraTexto provides null) {
            CajaCss(Modifier.padding(1.dp), contenido = contenido)
        }
    }
}

/** Lo de adentro solo se dibuja: los eventos del ratón se gastan antes de llegarle (paso Initial). */
private fun Modifier.soloDibujo(): Modifier = this.pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
    }
}
