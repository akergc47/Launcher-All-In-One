package com.aio.juegos

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.accion
import com.aio.shell.FilaPistas
import com.aio.shell.Pista
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.Avatar
import com.aio.ui.Boton
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.EaseCss
import com.aio.ui.FilaCss
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.PortadaBase
import com.aio.ui.RejillaCss
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.degradadoLinealCss
import com.aio.ui.filtroDesenfoque
import com.aio.ui.filtroFondo
import com.aio.ui.flexCss
import com.aio.ui.pesoCss
import com.aio.ui.proporcionCss
import com.aio.ui.texto
import com.aio.ui.titulo

/** Columnas del catálogo según el tamaño de las portadas. */
private fun columnasDe(t: TamanoPortadas) = when (t) {
    TamanoPortadas.Chica -> 10
    TamanoPortadas.Mediana -> 8
    TamanoPortadas.Grande -> 6
    TamanoPortadas.Enorme -> 5
}

/** Lo que hacen los controles de Descubrir. */
class AccionesDescubrir(
    val alVer: (TarjetaDescubrir) -> Unit = {},
    val alDescargar: (TarjetaDescubrir) -> Unit = {},
    val alComprar: (TarjetaDescubrir) -> Unit = {},
    val alVerDestacado: () -> Unit = {},
    val alDescargarDestacado: () -> Unit = {},
    val alComprarDestacado: () -> Unit = {},
)

private val PistasDescubrir = listOf(
    Pista("A", "Ver juego"), Pista("X", "Descargar"), Pista("Y", "Filtros"), Pista("LT · RT", "Ordenar"), Pista("B", "Atrás"),
)

/**
 * Descubrir: catálogo tipo tienda con lo que hay en tus fuentes. Ilustración: JuegosDescubrir.dc.html. Barra (buscar,
 * filtros, orden, tamaño), el destacado, la leyenda de fuentes y las tarjetas; la enfocada crece desde arriba y
 * muestra «Descargar» y dónde comprarlo.
 */
@Composable
fun DescubrirJuegos(
    estado: EstadoDescubrir,
    tarjetas: List<TarjetaDescubrir>,
    destacado: DestacadoDescubrir?,
    modifier: Modifier = Modifier,
    acciones: AccionesDescubrir = AccionesDescubrir(),
    enfocadoSinMapa: Int? = null,
    /** Mensaje en lugar de las tarjetas (sin fuentes, cargando, nada con estos filtros). */
    aviso: String? = null,
) {
    val panel = estado.panelFiltros
    val densidad = LocalDensity.current.density
    ColumnaCss(modifier) {
        ColumnaCss(
            Modifier.pesoCss(1f).fillMaxWidth()
                // con el panel de filtros abierto lo de atrás se oscurece (filter: brightness(.55))
                .graphicsLayer { if (panel) renderEffect = filtroFondo(0f, brillo = 0.55f, densidad = densidad) }
                .clipToBounds().verticalScroll(estado.desplazamiento)
                .padding(start = 32.dp, end = 32.dp, top = 4.dp, bottom = 24.dp),
            separacion = 14.dp,
        ) {
            BarraDescubrir(estado)
            destacado?.let { Destacado(it, acciones) }
            // la leyenda solo cuando hay tarjetas que la usen
            if (tarjetas.isNotEmpty()) FilaCss(Modifier.fillMaxWidth(), separacion = 8.dp, justificar = Justificar.Entre, envolver = true) {
                Box(Modifier)
                FilaCss(separacion = 8.dp) {
                    val ejemplo = tarjetas.firstOrNull { it.fuentes.size > 1 }?.fuentes?.first()?.nombre
                        ?: tarjetas.firstNotNullOfOrNull { it.fuentes.firstOrNull() }?.nombre ?: "Fuente"
                    CajaCss(Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xFF2F7BFF)).padding(vertical = 2.dp, horizontal = 8.dp)) {
                        Texto(ejemplo, texto(11.sp, FontWeight.ExtraBold, Color.White), sinCorte = true)
                    }
                    CajaCss(Modifier.clip(RoundedCornerShape(999.dp)).background(AioColores.Boton).padding(vertical = 1.dp, horizontal = 7.dp)) {
                        Texto("+1", texto(11.sp, FontWeight.Bold, AioColores.TextoSecundario), sinCorte = true)
                    }
                    Texto("fuentes donde aparece", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
                }
            }
            if (aviso != null) Texto(aviso, texto(14.sp, color = AioColores.Apagado), Modifier.padding(top = 18.dp))
            val mapa = LocalMapaEnfoque.current
            // (las tarjetas miden lo mismo: sin estirar, así la rejilla usa el alto exacto de cada una, con decimales)
            RejillaCss(columnasDe(estado.tamano), Modifier.padding(4.dp), separacion = 16.dp, separacionFilas = 18.dp) {
                tarjetas.forEachIndexed { i, t ->
                    val clave = "catalogo:${t.id}"
                    // con el panel abierto el enfoque está en el panel: ninguna tarjeta se ve enfocada
                    val enfocada = !panel && if (mapa != null) mapa.enfocado == clave else i == enfocadoSinMapa
                    TarjetaCatalogo(t, enfocada, clave, acciones)
                }
            }
        }
        // con el panel abierto no hay pistas abajo (las del panel son las de siempre: A elige, B cierra)
        if (!panel) FilaPistas(PistasDescubrir)
    }
}

/** Buscar (alto 44, crece), filtros (solo el embudo y cuántos), orden y S/M/L. */
@Composable
private fun BarraDescubrir(estado: EstadoDescubrir) {
    val cuantos = estado.cuantosFiltros()
    val acento = LocalAioTema.current.acento
    FilaCss(Modifier.fillMaxWidth(), separacion = 10.dp, envolver = true) {
        CampoBusqueda(estado.busqueda, "Buscar juegos", { estado.busqueda = it }, Modifier.flexCss(crecer = 1f, base = 300.dp), alto = 44.dp)
        Boton(Modifier.height(44.dp).accion("filtrosDescubrir", 12.dp) { estado.panelFiltros = !estado.panelFiltros }, fondo = acento) {
            AioIcono(AioIconos.i059, AioColores.Texto, 17.dp)
            if (cuantos > 0) CajaCss(Modifier.clip(RoundedCornerShape(999.dp)).background(Color.White).padding(horizontal = 7.dp)) {
                Texto("$cuantos", texto(12.sp, FontWeight.Bold, AioColores.Fondo), sinCorte = true)
            }
        }
        Boton(Modifier.height(44.dp).accion("ordenDescubrir", 12.dp) { estado.moverOrden(1) }) {
            AioIcono(AioIconos.i093, AioColores.Texto, 17.dp)
            Texto(estado.orden.titulo, texto(14.sp), sinCorte = true)
        }
        FilaCss(Modifier.clip(RoundedCornerShape(12.dp)).background(AioColores.Tarjeta).padding(4.dp), separacion = 4.dp) {
            TamanoPortadas.entries.filter { it.letra != null }.forEach { t ->
                ChipJuegos(
                    t.letra!!, estado.tamano == t,
                    Modifier.accion("tamanoDescubrir:${t.name}", 999.dp) { estado.tamano = t },
                    relleno = PaddingValues(vertical = 6.dp, horizontal = 10.dp),
                )
            }
        }
    }
}

/** El destacado: 160 de alto, radio 20, su arte desenfocado detrás, título y botones; puntos de cuál es. */
@Composable
private fun Destacado(d: DestacadoDescubrir, acciones: AccionesDescubrir) {
    val acento = LocalAioTema.current.acento
    val densidad = LocalDensity.current.density
    CajaCss(
        Modifier.fillMaxWidth().height(160.dp).accion("destacado", 20.dp, alElegir = acciones.alVerDestacado)
            .clip(RoundedCornerShape(20.dp)).background(AioColores.Fondo),
    ) {
        Box(
            Modifier.absolutoCss(arriba = (-8).dp, derecha = (-8).dp, abajo = (-8).dp, izquierda = (-8).dp)
                .graphicsLayer { scaleX = 1.04f; scaleY = 1.04f; renderEffect = filtroDesenfoque(4f, densidad) }
                .background(degradadoLinealCss(120f, *d.degradado.toTypedArray())),
        ) { d.fondo?.let { com.aio.ui.ImagenPortada(it, Modifier.fillMaxSize()) } }
        Box(
            Modifier.absolutoCss(arriba = 0.dp, derecha = 0.dp, abajo = 0.dp, izquierda = 0.dp).background(
                Brush.horizontalGradient(0f to AioColores.Fondo.copy(alpha = 0.92f), 0.55f to AioColores.Fondo.copy(alpha = 0.55f), 1f to AioColores.Fondo.copy(alpha = 0.25f)),
            ),
        )
        FilaCss(Modifier.fillMaxSize().padding(vertical = 22.dp, horizontal = 26.dp), separacion = 20.dp, alinear = AlinearCss.Fin) {
            ColumnaCss(Modifier.pesoCss(1f), separacion = 8.dp) {
                Texto(d.etiqueta, texto(12.sp, FontWeight.Bold, AioColores.TextoSecundario, espaciado = 0.8.sp), sinCorte = true)
                Texto(d.titulo, titulo(30.sp, FontWeight.Normal), lineas = 1)
                FilaCss(separacion = 10.dp) {
                    d.datos.forEachIndexed { i, x ->
                        if (i > 0) Texto("·", texto(12.sp, color = AioColores.TextoVidrio), sinCorte = true)
                        Texto(x, texto(12.sp, color = AioColores.TextoVidrio), sinCorte = true)
                    }
                }
            }
            FilaCss(separacion = 8.dp) {
                Boton(Modifier.accion("descargarDestacado", 12.dp, alElegir = acciones.alDescargarDestacado), fondo = acento, relleno = PaddingValues(vertical = 12.dp, horizontal = 20.dp)) {
                    AioIcono(AioIconos.Descargar, AioColores.Texto, 17.dp)
                    Texto("Descargar", texto(14.sp, FontWeight.ExtraBold), sinCorte = true)
                }
                d.precio?.let { p ->
                    Boton(Modifier.accion("comprarDestacado", 12.dp, alElegir = acciones.alComprarDestacado), fondo = Color.Black.copy(alpha = 0.45f)) {
                        AioIcono(AioIconos.Tienda, AioColores.Texto, 17.dp)
                        Texto(p, texto(14.sp), sinCorte = true)
                    }
                }
            }
        }
        FilaCss(Modifier.absolutoCss(derecha = 24.dp, arriba = 18.dp), separacion = 6.dp) {
            repeat(d.total) { i ->
                Box(Modifier.size(if (i == d.actual) 18.dp else 7.dp, 7.dp).clip(RoundedCornerShape(4.dp)).background(if (i == d.actual) Color.White else Color.White.copy(alpha = 0.4f)))
            }
        }
    }
}

/**
 * Tarjeta del catálogo: portada 3:4 con las fuentes arriba a la izquierda y los amigos que lo tienen arriba a la
 * derecha; debajo el nombre, género y peso, y el precio más bajo. Enfocada: crece desde arriba y muestra «Descargar»
 * y el botón de la tienda (aparecen subiendo en 0.3 s).
 */
@Composable
private fun TarjetaCatalogo(t: TarjetaDescubrir, enfocada: Boolean, clave: String, acciones: AccionesDescubrir) {
    val acento = LocalAioTema.current.acento
    ColumnaCss(Modifier.fillMaxWidth().zIndex(if (enfocada) 2f else 0f), separacion = 7.dp) {
        PortadaBase(
            color = t.color,
            enfocada = enfocada,
            modifier = Modifier.fillMaxWidth().proporcionCss(0.75f).accion(clave, 12.dp, anillo = false) { acciones.alVer(t) },
            ancho = androidx.compose.ui.unit.Dp.Unspecified,
            alto = androidx.compose.ui.unit.Dp.Unspecified,
            fondoMovil = if (enfocada && t.portada == null) t.degradado ?: degradadoPortada(t.color) else null,
            imagen = t.portada,
            origenArriba = true,
        ) {
            val varias = t.fuentes.size > 1
            FilaCss(Modifier.padding(8.dp), separacion = if (varias) 4.dp else 3.dp) {
                t.fuentes.firstOrNull()?.let { f ->
                    CajaCss(
                        Modifier.clip(RoundedCornerShape(5.dp)).background(f.color)
                            .padding(vertical = if (varias) 2.dp else 1.dp, horizontal = if (varias) 7.dp else 6.dp),
                    ) { Texto(f.nombre, texto(10.sp, FontWeight.ExtraBold, Color.White, interlineado = 12.sp), sinCorte = true) }
                }
                if (varias) CajaCss(Modifier.clip(RoundedCornerShape(999.dp)).background(Color.Black.copy(alpha = 0.6f)).padding(vertical = 1.dp, horizontal = 6.dp)) {
                    Texto("+${t.fuentes.size - 1}", texto(10.sp, FontWeight.ExtraBold, Color.White, interlineado = 12.sp), sinCorte = true)
                }
            }
            if (t.amigos.isNotEmpty()) {
                val c = if (t.amigos.size <= 2) t.amigos.map { it.nombre.take(1).uppercase() to it.color }
                else t.amigos.take(2).map { it.nombre.take(1).uppercase() to it.color } + ("+${t.amigos.size - 2}" to AioColores.Circulo)
                FilaCss(Modifier.absolutoCss(derecha = 8.dp, arriba = 8.dp)) {
                    c.forEach { (l, col) -> Avatar(l, col, enPortada = true) }
                }
            }
            if (enfocada) {
                val sube = remember { Animatable(0f) }
                LaunchedEffect(Unit) { sube.animateTo(1f, tween(300, easing = EaseCss)) }
                FilaCss(
                    Modifier.absolutoCss(izquierda = 8.dp, derecha = 8.dp, abajo = 8.dp).graphicsLayer {
                        alpha = sube.value; translationY = (1f - sube.value) * 8f * density
                    },
                    separacion = 6.dp,
                ) {
                    Boton(
                        Modifier.pesoCss(1f).accion("$clave:descargar", 12.dp) { acciones.alDescargar(t) },
                        fondo = acento,
                        relleno = PaddingValues(vertical = 8.dp, horizontal = 6.dp),
                        justificar = Justificar.Centro,
                    ) {
                        AioIcono(AioIconos.Descargar, AioColores.Texto, 14.dp)
                        // .btn hereda (font: inherit) el line-height 1.2 de .cov: 12 × 1.2
                        Texto("Descargar", texto(12.sp, FontWeight.ExtraBold, interlineado = 14.4.sp), sinCorte = true)
                    }
                    Boton(
                        Modifier.accion("$clave:comprar", 12.dp) { acciones.alComprar(t) },
                        fondo = Color.Black.copy(alpha = 0.65f),
                        relleno = PaddingValues(8.dp),
                    ) { AioIcono(AioIconos.Tienda, AioColores.Texto, 15.dp) }
                }
            }
        }
        Texto(t.nombre, texto(13.sp, FontWeight.Bold), lineas = 1)
        Texto(t.detalle, texto(12.sp, color = AioColores.Apagado), lineas = 1)
        FilaCss(separacion = 5.dp) {
            if (t.precio != null) {
                AioIcono(AioIconos.Etiqueta, AioColores.Verde, 12.dp)
                Texto(t.precio, texto(12.sp, FontWeight.Bold, AioColores.Verde), sinCorte = true)
            } else {
                Texto("Precio: buscando…", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
            }
        }
    }
}
