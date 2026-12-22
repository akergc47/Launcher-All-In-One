package com.aio.configuracion

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.cine.PaginaCine
import com.aio.shell.FilaPistas
import com.aio.shell.Pista
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Kbd
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.contornoCss
import com.aio.ui.flexCss
import com.aio.ui.pesoCss
import com.aio.ui.texto
import com.aio.ui.titulo

/*
 * Configuración (se entra desde el menú lateral). No hay ilustración de esta estructura: sigue la de las páginas de
 * ajustes de siempre (fondo #0B0D12, menú de 14 px con el elegido en #1C2130, tarjetas con filas). Arriba el camino
 * («Configuración › Controles y atajos › Teclado en pantalla») y el buscador; abajo, en tres columnas: la barra de grupos (210),
 * la lista de páginas del grupo (250; Cine 300, con sus bloques) y la página (hasta 900, se desplaza sola). Abajo, las
 * pistas del nivel donde está el enfoque. El enfoque lo lleva [NavegacionAjustes].
 */

/** Ancho de la barra de grupos y de la lista de páginas. */
private val AnchoBarra = 210.dp
private fun anchoLista(g: GrupoAjustes) = if (g == GrupoAjustes.Cine) 300.dp else 250.dp

/**
 * El marco de Configuración con [nav] (grupo, página, nivel y buscador). [grupos]: los que se ven (sin Música o Cine
 * si no están en esta compilación). [busqueda]: lo que va en lugar de la lista y la página mientras se busca.
 * [encima]: lo que va sobre todo (las ventanas de Cine).
 */
@Composable
fun MarcoConfiguracion(
    nav: NavegacionAjustes,
    grupos: List<GrupoAjustes>,
    modifier: Modifier = Modifier,
    busqueda: @Composable () -> Unit = {},
    encima: @Composable () -> Unit = {},
    pagina: @Composable () -> Unit,
) {
    CajaCss(modifier.fillMaxSize().background(AioColores.Fondo)) {
        ColumnaCss(Modifier.fillMaxSize()) {
            Cabecera(nav)
            BoxWithConstraints(Modifier.pesoCss().fillMaxWidth()) {
                val anchoPagina = minOf(900.dp, maxWidth - 64.dp - AnchoBarra - 16.dp - anchoLista(nav.grupo) - 28.dp)
                FilaCss(Modifier.fillMaxSize().padding(horizontal = 32.dp), separacion = 16.dp, alinear = AlinearCss.Inicio) {
                    BarraGrupos(nav, grupos, Modifier.width(AnchoBarra).fillMaxHeight())
                    if (nav.buscando) {
                        CajaCss(Modifier.pesoCss().fillMaxHeight()) { busqueda() }
                    } else {
                        ListaPaginas(nav, Modifier.width(anchoLista(nav.grupo)).fillMaxHeight())
                        ColumnaPagina(nav, Modifier.padding(start = 12.dp).width(anchoPagina).fillMaxHeight(), pagina)
                    }
                }
            }
            FilaPistas(pistasDe(nav))
        }
        encima()
    }
}

/** Lo que dicen las pistas de abajo según dónde está el enfoque. */
internal fun pistasDe(nav: NavegacionAjustes): List<Pista> = when {
    nav.buscando -> listOf(Pista("A", "Ir al ajuste"), Pista("↑ ↓", "Resultados"), Pista("Y", "Escribir"), Pista("B", "Cerrar la búsqueda"))
    nav.nivel == NivelAjustes.Grupos -> listOf(Pista("A", "Entrar"), Pista("↑ ↓", "Grupos"), Pista("Y", "Buscar"), Pista("B", "Salir de Configuración"))
    nav.nivel == NivelAjustes.Paginas -> listOf(Pista("A", "Entrar"), Pista("↑ ↓", "Páginas"), Pista("LT · RT", "Grupo"), Pista("Y", "Buscar"), Pista("B", "Volver a los grupos"))
    else -> listOf(Pista("A", "Elegir"), Pista("LT · RT", "Grupo"), Pista("Y", "Buscar"), Pista("B", "Volver a la lista"))
}

/** Arriba: el camino (dónde estás) y la caja del buscador. */
@Composable
private fun Cabecera(nav: NavegacionAjustes) {
    FilaCss(
        Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = com.aio.shell.MargenSuperior, bottom = 16.dp),
        separacion = 16.dp, alinear = AlinearCss.Centro,
    ) {
        Camino(nav, Modifier.pesoCss())
        CajaBuscar(nav)
    }
}

/** «Configuración › Grupo › Página»: lo último en blanco, lo de en medio en gris. */
@Composable
private fun Camino(nav: NavegacionAjustes, modifier: Modifier) {
    val partes = if (nav.buscando) listOf("Buscar") else listOf(nav.grupo.nombre, nav.nombrePagina)
    FilaCss(modifier, separacion = 10.dp, alinear = AlinearCss.Fin) {
        Texto("Configuración", titulo(26.sp), sinCorte = true)
        partes.forEachIndexed { i, p ->
            Texto("›", texto(18.sp, color = AioColores.Apagado), sinCorte = true)
            val ultima = i == partes.lastIndex
            Texto(p, texto(18.sp, if (ultima) FontWeight.SemiBold else FontWeight.Normal, if (ultima) AioColores.Texto else AioColores.TextoSecundario), lineas = 1, sinCorte = true)
        }
    }
}

/** La caja «Buscar un ajuste» (clic o Y). */
@Composable
private fun CajaBuscar(nav: NavegacionAjustes) {
    val acento = LocalAioTema.current.acento
    val forma = RoundedCornerShape(999.dp)
    FilaCss(
        Modifier.flexCss(encoger = 0f).width(300.dp).height(40.dp).clip(forma).background(AioColores.Tarjeta)
            .border(if (nav.buscando) 2.dp else 1.dp, if (nav.buscando) acento else AioColores.BordeTarjeta, forma)
            .clickable(remember { MutableInteractionSource() }, null) { if (!nav.buscando) nav.abrirBusqueda() }
            .padding(start = 14.dp, end = 8.dp),
        separacion = 10.dp, alinear = AlinearCss.Centro,
    ) {
        AioIcono(AioIconos.Buscar, AioColores.Apagado, 17.dp)
        Texto(if (nav.buscando) "Buscando…" else "Buscar un ajuste", texto(13.sp, color = AioColores.Apagado), Modifier.pesoCss(), sinCorte = true)
        Kbd("Y")
    }
}

/** El anillo blanco del enfoque (3 px a 2 px), como en el resto de AIO. */
private fun Modifier.anillo(si: Boolean, radio: Dp = 12.dp): Modifier = if (si) contornoCss(3.dp, Color.White, radio, 2.dp) else this

/** Lleva a la vista lo que está enfocado o elegido (en listas que se desplazan). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.traerSi(si: Boolean): Modifier {
    val traer = remember { BringIntoViewRequester() }
    LaunchedEffect(si) { if (si) runCatching { traer.bringIntoView() } }
    return this.bringIntoViewRequester(traer)
}

/** La barra de grupos: ícono y nombre; el elegido en #1C2130 con la rayita del color principal. */
@Composable
private fun BarraGrupos(nav: NavegacionAjustes, grupos: List<GrupoAjustes>, modifier: Modifier) {
    val acento = LocalAioTema.current.acento
    // (con 6 de relleno para que el anillo del enfoque no se corte arriba)
    ColumnaCss(modifier.verticalScroll(rememberScrollState()).padding(top = 6.dp, bottom = 6.dp), separacion = 4.dp) {
        for (g in grupos) {
            val elegido = g == nav.grupo
            val enfocado = elegido && nav.nivel == NivelAjustes.Grupos && !nav.buscando
            FilaCss(
                Modifier.fillMaxWidth().traerSi(enfocado).anillo(enfocado)
                    .clickable(remember { MutableInteractionSource() }, null) {
                        nav.cerrarBusqueda(); nav.elegirGrupo(g); nav.nivel = NivelAjustes.Grupos
                    }
                    .clip(RoundedCornerShape(12.dp)).background(if (elegido) AioColores.Boton else Color.Transparent)
                    .drawBehind { if (elegido) drawRect(acento, Offset(0f, size.height * 0.25f), Size(3.dp.toPx(), size.height * 0.5f)) }
                    .padding(vertical = 12.dp, horizontal = 14.dp),
                separacion = 12.dp,
            ) {
                val color = if (elegido) Color.White else AioColores.TextoSecundario
                AioIcono(g.icono(), color, 18.dp)
                Texto(g.nombre, texto(14.sp, if (elegido) FontWeight.Bold else FontWeight.Medium, color))
            }
        }
    }
}

/** La lista de páginas del grupo, con lo que contiene el grupo arriba. Cine lleva sus bloques. */
@Composable
private fun ListaPaginas(nav: NavegacionAjustes, modifier: Modifier) {
    val enLista = nav.nivel == NivelAjustes.Paginas
    ColumnaCss(modifier.verticalScroll(rememberScrollState()).padding(top = 6.dp, bottom = 6.dp), separacion = 2.dp) {
        Texto(nav.grupo.descripcion, texto(12.sp, color = AioColores.Apagado), Modifier.padding(start = 14.dp, end = 8.dp, top = 2.dp, bottom = 10.dp))
        if (nav.grupo == GrupoAjustes.Cine) ListaCine(nav, enLista)
        else for (p in PaginaAjustes.de(nav.grupo)) {
            ItemLista(p.icono(), p.nombre, p == nav.pagina, enLista) { nav.elegirPagina(p); nav.nivel = NivelAjustes.Paginas }
        }
    }
}

/** Una página de la lista (ícono de 18 y nombre de 14; [sub]: sangrada y sin ícono, como las de Cine). */
@Composable
private fun ItemLista(icono: ImageVector, nombre: String, elegida: Boolean, enLista: Boolean, sub: Boolean = false, alElegir: () -> Unit) {
    val enfocada = elegida && enLista
    FilaCss(
        Modifier.fillMaxWidth().traerSi(elegida).anillo(enfocada)
            .clickable(remember { MutableInteractionSource() }, null, onClick = alElegir)
            .clip(RoundedCornerShape(12.dp)).background(if (elegida) AioColores.Boton else Color.Transparent)
            .padding(start = if (sub) 44.dp else 14.dp, end = 14.dp, top = if (sub) 7.dp else 11.dp, bottom = if (sub) 7.dp else 11.dp),
        separacion = 12.dp,
    ) {
        val color = if (elegida) Color.White else AioColores.TextoSecundario
        if (!sub) AioIcono(icono, color, 18.dp)
        Texto(nombre, texto(if (sub) 13.sp else 14.sp, if (elegida) FontWeight.Bold else FontWeight.Medium, color))
    }
}

/** Las páginas de Cine: bloques con título, subpáginas sangradas y lo que se quitó de Nuvio. */
@Composable
private fun ListaCine(nav: NavegacionAjustes, enLista: Boolean) {
    for (p in PaginaCine.entries) {
        p.grupo?.let {
            Texto(it.uppercase(), texto(12.sp, FontWeight.Bold, AioColores.Apagado, espaciado = 0.6.sp), Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 4.dp), sinCorte = true)
        }
        ItemLista(iconoDe(p), p.nombre, p == nav.paginaCine, enLista, sub = p.sub) { nav.elegirPaginaCine(p); nav.nivel = NivelAjustes.Paginas }
    }
    ColumnaCss(
        Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(AioColores.Tarjeta)
            .padding(vertical = 12.dp, horizontal = 14.dp),
        separacion = 4.dp,
    ) {
        Texto("Quitado de Nuvio", texto(12.sp, FontWeight.Bold))
        Texto(
            "Cuenta, Watch Party y Simkl. El color y el efecto los maneja AIO en Pantalla y sonido. Las claves (MDBList, TMDB, Debrid) están en Cuentas y claves.",
            texto(12.sp, color = AioColores.Apagado),
        )
    }
}

/**
 * La columna de la página: se desplaza sola (vuelve arriba al cambiar de página). Un clic adentro pasa el enfoque a la
 * página (así B regresa a la lista, como con el control).
 */
@Composable
private fun ColumnaPagina(nav: NavegacionAjustes, modifier: Modifier, pagina: @Composable () -> Unit) {
    key(nav.grupo, nav.pagina, nav.paginaCine) {
        ColumnaCss(
            modifier.pointerInput(nav) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        if (ev.type == PointerEventType.Press) nav.nivel = NivelAjustes.Pagina
                    }
                }
            }.verticalScroll(rememberScrollState()).padding(top = 6.dp),
            separacion = 18.dp,
        ) {
            pagina()
            // que lo último no quede pegado a las pistas
            Box(Modifier.height(24.dp))
        }
    }
}

/** Título de grupo: 12 px, negritas, espaciado .6, #9AA3B5, en mayúsculas y con 4 px a la izquierda. */
@Composable
fun EtiquetaGrupo(t: String) {
    Texto(t.uppercase(), texto(12.sp, FontWeight.Bold, AioColores.Apagado, espaciado = 0.6.sp), Modifier.padding(start = 4.dp), sinCorte = true)
}

/** Interruptor de 44 × 26 (encendido: color principal con la bolita a la derecha). */
@Composable
fun Interruptor(encendido: Boolean, modifier: Modifier = Modifier) {
    val acento = LocalAioTema.current.acento
    CajaCss(modifier.flexCss(encoger = 0f).size(44.dp, 26.dp).clip(RoundedCornerShape(13.dp)).background(if (encendido) acento else AioColores.BordeTenue)) {
        Box(
            Modifier.absolutoCss(arriba = 3.dp, derecha = if (encendido) 3.dp else Dp.Unspecified, izquierda = if (encendido) Dp.Unspecified else 3.dp, ancho = 20.dp, alto = 20.dp)
                .clip(CircleShape).background(Color.White),
        )
    }
}

/** El cuadro de 36 × 36 (radio 10, #1C2130) con el ícono de 19 de una fila de ajustes. */
@Composable
fun IconoFila(icono: ImageVector) {
    CajaCss(Modifier.flexCss(encoger = 0f).size(36.dp).clip(RoundedCornerShape(10.dp)).background(AioColores.Boton), alineacion = androidx.compose.ui.Alignment.Center) {
        AioIcono(icono, AioColores.Texto, 19.dp)
    }
}

/** Línea de 1 px #1F2533 abajo (border-bottom de las filas de las tarjetas). */
fun Modifier.lineaAbajo(): Modifier = this.drawBehind {
    drawRect(AioColores.Separador, Offset(0f, size.height - 1f), Size(size.width, 1f))
}.padding(bottom = 1.dp)

/**
 * Fila de una tarjeta de ajustes: ícono, título (600) con su explicación (12 px, #9AA3B5) y lo que vaya a la
 * derecha. Relleno 13 × 16, separación 14; con [linea], borde de 1 px abajo.
 */
@Composable
fun FilaAjuste(
    icono: ImageVector,
    titulo: String,
    explicacion: String,
    linea: Boolean,
    modifier: Modifier = Modifier,
    extra: (@Composable () -> Unit)? = null,
    derecha: @Composable () -> Unit = {},
) {
    FilaCss(
        modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).let { if (linea) it.lineaAbajo() else it }.padding(vertical = 13.dp, horizontal = 16.dp),
        separacion = 14.dp,
    ) {
        IconoFila(icono)
        ColumnaCss(Modifier.pesoCss(), separacion = 2.dp) {
            Texto(titulo, texto(14.sp, FontWeight.SemiBold))
            // (sin explicación, la fila solo lleva el título, como «Descargas a la vez»)
            if (explicacion.isNotEmpty()) Texto(explicacion, texto(12.sp, color = AioColores.Apagado))
            extra?.invoke()
        }
        derecha()
    }
}
