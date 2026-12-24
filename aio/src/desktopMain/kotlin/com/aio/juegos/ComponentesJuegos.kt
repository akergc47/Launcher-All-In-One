package com.aio.juegos

import com.aio.shell.GlifoBoton
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.accion
import com.aio.ui.AioColores
import com.aio.ui.Avatar
import com.aio.ui.Boton
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import com.aio.ui.pesoCss
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.PortadaBase
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.filtroFondo
import com.aio.ui.texto
import com.aio.ui.ImagenPortada
import kotlin.math.max
import kotlin.math.min

/**
 * «.chip» de Juegos: 13 px, relleno 7×13, redondo, fondo #1C2130 y letra #C9D0DD; el elegido va blanco con letra
 * oscura en negritas (pestañas, filtros, S/M/L).
 */
@Composable
fun ChipJuegos(
    texto: String,
    elegido: Boolean,
    modifier: Modifier = Modifier,
    relleno: PaddingValues = PaddingValues(vertical = 7.dp, horizontal = 13.dp),
    /** 13; 12 en los paneles de filtros de Descubrir. */
    tamano: TextUnit = 13.sp,
    /** Fondo y letra propios (p. ej. «Cancelar» rojizo o «+ Subir GIF» con el color principal); null: los del chip. */
    fondo: Color? = null,
    color: Color? = null,
    peso: FontWeight? = null,
) {
    Boton(
        modifier,
        clase = "chip",
        fondo = fondo ?: if (elegido) AioColores.Texto else AioColores.Boton,
        forma = RoundedCornerShape(999.dp),
        relleno = relleno,
    ) {
        Texto(
            texto,
            texto(
                tamano, peso ?: if (elegido) FontWeight.Bold else FontWeight.Normal,
                color ?: if (elegido) AioColores.Fondo else AioColores.TextoSecundario,
            ),
            sinCorte = true,
        )
    }
}

/** Alto de la barra de pestañas de Juegos: 20 de margen, los chips de 30 y 10 de relleno (la misma en todas las páginas). */
val AltoBarraPestanas = com.aio.shell.MargenSuperior + 30.dp + 10.dp

/**
 * La barra de pestañas de Juegos completa: su margen de arriba y su fila de chips sobre el fondo liso. La usan
 * Biblioteca, Descubrir, Descargas, Estadísticas y la página de descarga, así que son iguales en todas.
 */
@Composable
fun BarraPestanasJuegos(
    activa: PestanaJuegos,
    modifier: Modifier = Modifier,
    alElegir: (PestanaJuegos) -> Unit = {},
    conAgregar: Boolean = false,
    conGlifos: Boolean = true,
    /** La enfocada, en las pantallas que llevan su propio enfoque (Descubrir); −1: ninguna, o la lleva el mapa de la pantalla. */
    enfocada: Int = -1,
    final: (@Composable () -> Unit)? = null,
) {
    ColumnaCss(modifier.fillMaxWidth().background(AioColores.Fondo)) {
        Spacer(Modifier.height(com.aio.shell.MargenSuperior))
        PestanasJuegos(activa, alElegir = alElegir, conAgregar = conAgregar, conGlifos = conGlifos, enfocada = enfocada, final = final)
    }
}

/**
 * Fila de pestañas de Juegos (relleno 0 32 10, separación 8). Con [conGlifos] lleva los botones que las cambian
 * (LT a la izquierda, RT a la derecha); [final] va empujado al extremo derecho (en la página de un juego: pasar al
 * juego anterior y al siguiente).
 */
@Composable
fun PestanasJuegos(
    activa: PestanaJuegos,
    modifier: Modifier = Modifier,
    alElegir: (PestanaJuegos) -> Unit = {},
    /** «Agregar juegos» aparece al final mientras hay una edición abierta (se queda hasta Guardar o Cancelar). */
    conAgregar: Boolean = false,
    conGlifos: Boolean = true,
    enfocada: Int = -1,
    final: (@Composable () -> Unit)? = null,
) {
    FilaCss(modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, bottom = 10.dp), separacion = 8.dp, envolver = true) {
        if (conGlifos) GlifoBoton("LT")
        PestanaJuegos.visibles(conAgregar).forEachIndexed { i, p ->
            ChipJuegos(p.titulo, p == activa, Modifier.anilloFoco(i == enfocada, 15.dp, 2.dp, 3.dp).accion("pestana:${p.name}", 999.dp) { alElegir(p) })
        }
        if (conGlifos) GlifoBoton("RT")
        if (final != null) {
            Spacer(Modifier.pesoCss())
            final()
        }
    }
}

/**
 * «Juego anterior» y «Juego siguiente» de la barra de la página de un juego, con sus botones (LB y RB). Sin juego de ese
 * lado el botón se ve apagado y no hace nada.
 */
@Composable
fun JuegoDeAlLado(anterior: (() -> Unit)?, siguiente: (() -> Unit)?) {
    FilaCss(separacion = 8.dp) {
        BotonDeAlLado("anteriorJuego", "LB", "Juego anterior", anterior, glifoPrimero = true)
        BotonDeAlLado("siguienteJuego", "RB", "Juego siguiente", siguiente, glifoPrimero = false)
    }
}

@Composable
private fun BotonDeAlLado(clave: String, glifo: String, titulo: String, alElegir: (() -> Unit)?, glifoPrimero: Boolean) {
    val activo = alElegir != null
    Boton(
        (if (activo) Modifier.accion(clave, 999.dp, alElegir = alElegir!!) else Modifier).graphicsLayer { alpha = if (activo) 1f else 0.4f },
        clase = "chip",
        forma = RoundedCornerShape(999.dp),
        relleno = PaddingValues(vertical = 4.dp, horizontal = 10.dp),
        separacion = 8.dp,
    ) {
        if (glifoPrimero) GlifoBoton(glifo)
        Texto(titulo, texto(13.sp, color = AioColores.TextoSecundario), sinCorte = true)
        if (!glifoPrimero) GlifoBoton(glifo)
    }
}

/** Degradado de 135° que se mueve en la portada enfocada sin imagen («.anim-cov»): el color y uno un poco más cálido. */
fun degradadoPortada(color: Color): List<Pair<Float, Color>> {
    val calido = color.copy(green = min(1f, color.green + 15f / 255f))
    return listOf(0f to calido, 0.55f to color, 1f to calido)
}

/**
 * Hijo de una caja flex sin ancho propio y con padding-right [resto]: mide lo que pida su contenido, a lo más lo que
 * cabe, pero nunca menos que su palabra más larga (min-width:auto de los elementos flex), como en el navegador.
 */
fun Modifier.anchoContenidoFlex(resto: Dp): Modifier = this.layout { m, c ->
    val disponible = (c.maxWidth - resto.roundToPx()).coerceAtLeast(0)
    val alto = if (c.hasBoundedHeight) c.maxHeight else Constraints.Infinity
    val w = max(min(m.maxIntrinsicWidth(alto), disponible), m.minIntrinsicWidth(alto))
    val p = m.measure(Constraints(maxWidth = w, maxHeight = c.maxHeight))
    layout(p.width, p.height) { p.place(0, 0) }
}

/**
 * Portada de la Biblioteca («.cov»): insignia de la tienda arriba a la derecha, nombre y horas abajo a la izquierda
 * y las iniciales de hasta dos amigos que lo tienen (más «+n») abajo a la derecha. El nombre deja libre el espacio
 * de los amigos (padding-right 14 + 13 por cada círculo).
 */
@Composable
fun PortadaJuego(
    j: JuegoBiblioteca,
    tamano: TamanoPortadas,
    enfocada: Boolean,
    modifier: Modifier = Modifier,
    conTienda: Boolean = true,
    conAmigos: Boolean = true,
    ancho: Dp = tamano.ancho,
    alto: Dp = tamano.alto,
    /** Sin la línea de horas (portadas de juegos que no son tuyos, p. ej. en Similares). */
    sinDetalle: Boolean = false,
    /** La portada animada se mueve (la enfocada, con «Descargar portadas animadas»). */
    animada: Boolean = false,
    /** false: su imagen todavía no hace falta (está lejos de la vista). */
    cargar: Boolean = true,
) {
    val amigos = if (conAmigos) j.amigos else emptyList()
    val circulos = if (amigos.size <= 2) amigos.map { it.nombre.take(1).uppercase() to it.color }
    else amigos.take(2).map { it.nombre.take(1).uppercase() to it.color } + ("+${amigos.size - 2}" to AioColores.Circulo)
    PortadaBase(
        color = j.color,
        enfocada = enfocada,
        modifier = modifier,
        ancho = ancho,
        alto = alto,
        insignia = if (conTienda) j.tienda.insignia else null,
        colorInsignia = j.tienda.color,
        fondoMovil = if (enfocada && j.portada == null) degradadoPortada(j.color) else null,
        imagen = j.portada,
        animada = animada,
        cargarImagen = cargar,
    ) {
        CajaCss(Modifier.fillMaxSize().padding(10.dp), alineacion = Alignment.BottomStart) {
            val resto = if (circulos.isEmpty()) 0.dp else (14 + 13 * circulos.size).dp
            ColumnaCss(Modifier.anchoContenidoFlex(resto)) {
                Texto(j.nombre, texto(13.sp, FontWeight.Bold, Color.White, interlineado = 15.6.sp))
                // opacity .85 en CSS aplica al texto y a su sombra juntos
                if (!sinDetalle) Texto(
                    j.detalle,
                    texto(11.sp, FontWeight.Medium, Color.White, interlineado = 13.2.sp),
                    Modifier.padding(top = 3.dp).graphicsLayer { alpha = 0.85f },
                )
            }
        }
        if (circulos.isNotEmpty()) {
            FilaCss(Modifier.absolutoCss(derecha = 7.dp, abajo = 7.dp).padding(start = 7.dp)) {
                circulos.forEach { (letra, color) -> Avatar(letra, color, enPortada = true) }
            }
        }
    }
}

/**
 * Fondo grande de arriba de las páginas de un juego («.hero»): el [arte], el mismo arte desenfocado (18) y más
 * saturado (115 %) que se ve a la izquierda y se desvanece hacia la derecha (backdrop-filter con máscara), y la
 * sombra que lo funde con el fondo hacia abajo (de 38 % a 100 %).
 */
@Composable
fun FondoHeroe(modifier: Modifier, arte: @Composable (Modifier) -> Unit) {
    val densidad = LocalDensity.current.density
    CajaCss(modifier) {
        arte(Modifier.absolutoCss(arriba = 0.dp, derecha = 0.dp, abajo = 0.dp, izquierda = 0.dp))
        Box(
            Modifier.absolutoCss(arriba = 0.dp, derecha = 0.dp, abajo = 0.dp, izquierda = 0.dp)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        Brush.horizontalGradient(
                            0f to Color.Black, 0.28f to Color.Black, 0.6f to Color.Black.copy(alpha = 0.55f), 1f to Color.Transparent,
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                },
        ) {
            Box(Modifier.fillMaxSize().graphicsLayer { renderEffect = filtroFondo(18f, 1.15f, 1f, densidad); clip = true }) {
                arte(Modifier.fillMaxSize())
            }
        }
        Box(
            Modifier.absolutoCss(arriba = 0.dp, derecha = 0.dp, abajo = 0.dp, izquierda = 0.dp)
                .background(Brush.verticalGradient(0.38f to AioColores.Fondo.copy(alpha = 0f), 1f to AioColores.Fondo)),
        )
    }
}
