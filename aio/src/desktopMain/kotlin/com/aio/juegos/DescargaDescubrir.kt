package com.aio.juegos

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.MapaEnfoque
import com.aio.entrada.accion
import com.aio.shell.FilaPistas
import com.aio.shell.Pista
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.Boton
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.FondoCompartido
import com.aio.ui.ImagenPortada
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.LocalFondoCompartido
import com.aio.ui.LocalSombraTexto
import com.aio.ui.Sombra
import com.aio.ui.Texto
import com.aio.ui.Vidrio
import com.aio.ui.absolutoCss
import com.aio.ui.alinearCss
import com.aio.ui.cajaCss
import com.aio.ui.degradadoLinealCss
import com.aio.ui.medida
import com.aio.ui.pesoCss
import com.aio.ui.sombraTextoCss
import com.aio.ui.sombras
import com.aio.ui.tarjeta
import com.aio.ui.texto
import com.aio.ui.titulo
import kotlinx.coroutines.launch

/** Cómo está una fuente para este juego (la pastilla de su renglón). */
enum class EstadoFuente(val titulo: String, val fondo: Color, val color: Color) {
    Favorita("✓ Favorita", Color(63, 207, 142).copy(alpha = 0.15f), AioColores.Verde),
    Disponible("Disponible", Color.White.copy(alpha = 0.08f), AioColores.TextoSecundario),
    SinVerificar("Sin verificar", Color(245, 165, 36).copy(alpha = 0.15f), AioColores.Naranja),
}

/** Una fuente que tiene el juego: su versión y lo que trae. */
data class OpcionDescarga(
    val id: String,
    val fuente: String,
    /** «Versión completa · v1.0.4». */
    val titulo: String,
    /** «46 GB · Español, Inglés · Confiable · Actualizado hace 2 días». */
    val detalle: String,
    val estado: EstadoFuente,
    val pesoGb: Double? = null,
    val espanol: Boolean = false,
    val preinstalada: Boolean = false,
    /** Enlace directo o por un servicio de descarga (sin torrent). */
    val rapida: Boolean = false,
    val enCola: Boolean = false,
    val despues: Boolean = false,
    /** Más alto, más confiable (la fuente favorita y las verificadas primero). */
    val confianza: Int = 0,
    val enlaces: List<String> = emptyList(),
)

/** La descarga que va ahora (de cualquier juego). */
data class DescargaEnCurso(val titulo: String, val avance: Float, val estado: String, val pausada: Boolean = false)

/** Un renglón de la cola. */
data class EnColaResumen(val titulo: String, val peso: String)

/** Todo lo que muestra la página de descarga de un juego de Descubrir. */
data class DatosDescarga(
    val id: String,
    val nombre: String,
    val etiqueta: String,
    val datos: List<String>,
    val descripcion: String?,
    val carpeta: String,
    val degradadoPortada: List<Pair<Float, Color>>,
    val portada: String? = null,
    val degradadoFondo: List<Pair<Float, Color>>,
    val fondo: String? = null,
    val opciones: List<OpcionDescarga>,
    val descargando: DescargaEnCurso? = null,
    val cola: List<EnColaResumen> = emptyList(),
)

/** Lo que se puede elegir en «Filtrar por fuente» (los de [estado] van en el grupo «Estado»). */
enum class FiltroFuente(val titulo: String, val estado: Boolean = false) {
    Confiables("Más confiables"), Favoritas("Favoritas"), Preinstaladas("Versiones preinstaladas"),
    Rapidas("Más rápidas"), MenorTamano("Menor tamaño"), Espanol("Español"),
    Verificadas("Verificadas", true), EnCola("En cola", true), Despues("Descargar después", true),
}

/** Lo que se elige en la página de descarga. */
class EstadoDescarga {
    var filtros by mutableStateOf(setOf(FiltroFuente.Confiables))
    var panelFiltro by mutableStateOf(false)
    /** Lo desplazado de la lista de fuentes (lo comparte la copia que se ve detrás del vidrio). */
    val desplazamiento = ScrollState(0)

    fun alternar(f: FiltroFuente) {
        filtros = if (f in filtros) filtros - f else filtros + f
    }

    /** Las fuentes que se ven, en orden: por confianza, velocidad o tamaño según lo elegido. */
    fun aplicar(opciones: List<OpcionDescarga>): List<OpcionDescarga> {
        val f = filtros
        val vistas = opciones.filter { o ->
            (FiltroFuente.Favoritas !in f || o.estado == EstadoFuente.Favorita) &&
                (FiltroFuente.Preinstaladas !in f || o.preinstalada) &&
                (FiltroFuente.Espanol !in f || o.espanol) &&
                (FiltroFuente.Verificadas !in f || o.estado != EstadoFuente.SinVerificar) &&
                (FiltroFuente.EnCola !in f || o.enCola) &&
                (FiltroFuente.Despues !in f || o.despues)
        }
        var orden: Comparator<OpcionDescarga> = compareBy { 0 }
        if (FiltroFuente.Rapidas in f) orden = orden.thenByDescending { it.rapida }
        if (FiltroFuente.MenorTamano in f) orden = orden.thenBy { it.pesoGb ?: Double.MAX_VALUE }
        if (FiltroFuente.Confiables in f) orden = orden.thenByDescending { it.confianza }
        return vistas.sortedWith(orden)
    }

    /** «ordenadas por confianza» (o velocidad, o tamaño). */
    fun ordenadasPor(): String? = when {
        FiltroFuente.Confiables in filtros -> "ordenadas por confianza"
        FiltroFuente.Rapidas in filtros -> "ordenadas por velocidad"
        FiltroFuente.MenorTamano in filtros -> "ordenadas por tamaño"
        else -> null
    }

    /** «Filtro: Más confiables». */
    fun textoFiltro(): String =
        if (filtros.isEmpty()) "Sin filtro" else "Filtro: " + FiltroFuente.entries.filter { it in filtros }.joinToString(", ") { it.titulo }
}

/** Lo que hacen los botones de la página de descarga. */
class AccionesDescarga(
    val alVolver: () -> Unit = {},
    val alDescargar: (OpcionDescarga) -> Unit = {},
    val alEnCola: (OpcionDescarga) -> Unit = {},
    val alDespues: (OpcionDescarga) -> Unit = {},
    val alDetalles: () -> Unit = {},
    val alSimilares: () -> Unit = {},
    val alFavorito: () -> Unit = {},
    val alPausar: () -> Unit = {},
    val alCancelar: () -> Unit = {},
    val alVerCola: () -> Unit = {},
    /** Pasar al juego de al lado de la lista de Descubrir (null: no hay uno de ese lado). */
    val alAnterior: (() -> Unit)? = null,
    val alSiguiente: (() -> Unit)? = null,
    /** Un clic en una pestaña de la barra de arriba: cierra la página y va a esa pestaña de Juegos. */
    val alIrAPestana: (PestanaJuegos) -> Unit = {},
)

private val PistasDescarga = listOf(
    Pista("A", "Descargar"), Pista("↑ ↓", "Navegar fuentes"), Pista("X", "En cola"), Pista("Y", "Después"),
    Pista("LB · RB", "Juego anterior / siguiente"), Pista("B", "Atrás"),
)

/** Clave de enfoque del renglón de una fuente. */
fun claveOpcion(o: OpcionDescarga) = "opcion:${o.id}"

/**
 * Página de descarga de un juego de Descubrir (ilustración: JuegosDescargaDescubrir.dc.html): el fondo grande, la
 * portada y los datos del juego, lo que se está descargando y la cola (arriba a la derecha) y la lista de fuentes
 * que lo tienen, con «Después», «En cola» y «Descargar» en cada una. El renglón enfocado se ve resaltado.
 * [seleccionSinMapa]: el renglón resaltado cuando no hay mapa de enfoque (capturas de revisión).
 */
@Composable
fun DescargaDescubrir(
    d: DatosDescarga,
    estado: EstadoDescarga,
    modifier: Modifier = Modifier,
    acciones: AccionesDescarga = AccionesDescarga(),
    seleccionSinMapa: Int? = null,
    /** Marcado con «Favorito» (el botón lo dice). */
    favorito: Boolean = false,
    /** Mapa de enfoque del panel «Filtrar por fuente» (cuando está abierto, la cruceta se mueve ahí). */
    mapaFiltro: MapaEnfoque? = null,
    /** Hacia dónde se llegó: -1 vino del anterior (la página entra desde la izquierda), 1 del siguiente, 0 se abrió. */
    direccion: Int = 0,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        // la lista mide 340 en la ventana de la ilustración (900 de alto); en una más baja se encoge
        val altoLista = (maxHeight - 560.dp).coerceIn(120.dp, 340.dp)
        val tamano = DpSize(maxWidth, maxHeight)
        val copia: @Composable () -> Unit = { PaginaDescarga(d, estado, acciones, seleccionSinMapa, altoLista, conVidrio = false, favorito, null, 0) }
        CompositionLocalProvider(LocalFondoCompartido provides FondoCompartido(tamano, copia)) {
            PaginaDescarga(d, estado, acciones, seleccionSinMapa, altoLista, conVidrio = true, favorito, mapaFiltro, direccion)
        }
    }
}

/** La página; sin [conVidrio] es la copia que el vidrio desenfoca (sin las capas de vidrio ni lo que va encima). */
@Composable
private fun PaginaDescarga(
    d: DatosDescarga,
    estado: EstadoDescarga,
    acciones: AccionesDescarga,
    seleccionSinMapa: Int?,
    altoLista: androidx.compose.ui.unit.Dp,
    conVidrio: Boolean,
    favorito: Boolean,
    mapaFiltro: MapaEnfoque?,
    direccion: Int,
) {
    val entrada = remember { androidx.compose.animation.core.Animatable(if (direccion == 0) 1f else 0f) }
    LaunchedEffect(Unit) { if (direccion != 0) entrada.animateTo(1f, androidx.compose.animation.core.tween(240, easing = com.aio.ui.EaseOutCss)) }
    CajaCss(Modifier.fillMaxSize().background(AioColores.Fondo)) {
        FondoHeroe(Modifier.absolutoCss(arriba = 0.dp, derecha = 0.dp, izquierda = 0.dp, alto = 330.dp)) { m ->
            if (d.fondo != null) Box(m.background(d.degradadoFondo.first().second)) { ImagenPortada(d.fondo, Modifier.fillMaxSize()) }
            else Box(m.background(degradadoLinealCss(120f, *d.degradadoFondo.toTypedArray())))
        }
        ColumnaCss(
            Modifier.fillMaxSize().graphicsLayer {
                val v = entrada.value
                alpha = v
                translationX = (1f - v) * direccion * 36.dp.toPx()
            },
        ) {
            // el sitio de la barra de arriba (la dibuja la página encima, igual a la de Biblioteca y Descubrir)
            Spacer(Modifier.height(AltoBarraPestanas))
            CajaCss(Modifier.fillMaxWidth()) {
                FilaCss(Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 8.dp), separacion = 30.dp, alinear = AlinearCss.Inicio) {
                    PortadaDescarga(d)
                    ColumnaCss(Modifier.pesoCss(1f).padding(top = 4.dp), separacion = 10.dp) {
                        Texto(d.etiqueta, texto(12.sp, FontWeight.Bold, AioColores.TextoSecundario, espaciado = 0.8.sp), sinCorte = true)
                        Box(Modifier) // (la fila de la ilustración que solo tiene los datos, que van aparte)
                        Texto(d.carpeta, texto(11.sp, color = AioColores.Apagado), sinCorte = true)
                    }
                }
                DatosJuego(d, acciones, favorito, Modifier.absolutoCss(izquierda = 262.dp, arriba = 101.dp))
                if (conVidrio) ColumnaCss(Modifier.absolutoCss(izquierda = 1040.dp, arriba = 40.dp, ancho = 400.dp), separacion = 10.dp) {
                    d.descargando?.let { DescargandoAhora(it, acciones) }
                    Cola(d.cola, acciones)
                }
            }
            // (la tarjeta de la ilustración mide 1377 de ancho fijo: no se estira)
            CajaCss(Modifier.alinearCss(AlinearCss.Inicio).padding(start = 32.dp, top = 26.dp).width(1377.dp)) {
                ListaFuentes(d, estado, acciones, seleccionSinMapa, altoLista)
                if (conVidrio && estado.panelFiltro) {
                    CompositionLocalProvider(LocalMapaEnfoque provides mapaFiltro) {
                        FiltroFuentes(estado, Modifier.absolutoCss(izquierda = 1046.dp, arriba = 61.dp, ancho = 330.dp))
                    }
                }
            }
            Spacer(Modifier.pesoCss(1f))
            FilaPistas(PistasDescarga, relleno = PaddingValues(start = 32.dp, end = 32.dp, top = 10.dp, bottom = 16.dp), justificar = Justificar.Centro)
        }
        // la misma barra de pestañas de Juegos (con «Descubrir» marcada) y, a la derecha, pasar al juego anterior o al siguiente
        if (conVidrio) BarraPestanasJuegos(
            PestanaJuegos.Descubrir, Modifier.zIndex(6f), alElegir = acciones.alIrAPestana, conGlifos = false,
            final = { JuegoDeAlLado(acciones.alAnterior, acciones.alSiguiente) },
        )
    }
}

/** Portada de 200×280 (radio 14, sombra 0 24 50 al 50 %) con el nombre abajo. */
@Composable
private fun PortadaDescarga(d: DatosDescarga) {
    CajaCss(
        Modifier.size(200.dp, 280.dp)
            .sombras(14f, Sombra(Color.Black.copy(alpha = 0.5f), y = 24f, desenfoque = 50f))
            .clip(RoundedCornerShape(14.dp))
            .background(degradadoLinealCss(135f, *d.degradadoPortada.toTypedArray())),
        alineacion = Alignment.BottomStart,
    ) {
        d.portada?.let { ImagenPortada(it, Modifier.absolutoCss(arriba = 0.dp, derecha = 0.dp, abajo = 0.dp, izquierda = 0.dp)) }
        CompositionLocalProvider(LocalSombraTexto provides sombraTextoCss(Color.Black.copy(alpha = 0.6f), 0f, 1f, 3f)) {
            Texto(d.nombre, texto(14.sp, FontWeight.Bold, Color.White), Modifier.padding(12.dp))
        }
    }
}

/** Datos, título de 40, descripción (hasta 520 de ancho, interlineado 1.5) y Detalles · Similares · Favorito. */
@Composable
private fun DatosJuego(d: DatosDescarga, acciones: AccionesDescarga, favorito: Boolean, modifier: Modifier) {
    ColumnaCss(modifier, separacion = 8.dp) {
        FilaCss(separacion = 10.dp) {
            d.datos.forEachIndexed { i, x ->
                if (i > 0) Texto("·", texto(12.sp, color = AioColores.TextoVidrio), sinCorte = true)
                Texto(x, texto(12.sp, color = AioColores.TextoVidrio), sinCorte = true)
            }
        }
        Texto(d.nombre, titulo(40.sp))
        d.descripcion?.let { Texto(it, texto(14.sp, color = AioColores.TextoSecundario, interlineado = 21.sp), Modifier.widthIn(max = 520.dp)) }
        FilaCss(Modifier.padding(top = 6.dp), separacion = 8.dp) {
            BotonChico("Detalles", Modifier.accion("detalles", 10.dp, alElegir = acciones.alDetalles))
            BotonChico("Similares", Modifier.accion("similares", 10.dp, alElegir = acciones.alSimilares))
            BotonChico(if (favorito) "★ Favorito" else "Favorito", Modifier.accion("favoritoDescarga", 10.dp, alElegir = acciones.alFavorito))
        }
    }
}

/** «.smb»: 12 px, radio 10, relleno 7×11, fondo #1C2130, letra #E6E9F0. */
@Composable
private fun BotonChico(t: String, modifier: Modifier = Modifier, fondo: Color = AioColores.Boton, color: Color = AioColores.TextoVidrio) {
    Boton(modifier, fondo = fondo, forma = RoundedCornerShape(10.dp), relleno = PaddingValues(vertical = 7.dp, horizontal = 11.dp), clase = "smb") {
        Texto(t, texto(12.sp, color = color), sinCorte = true)
    }
}

/** «.lbl»: 11 px negritas en mayúsculas, espaciado .6, #9AA3B5. */
@Composable
private fun Etiqueta(t: String, modifier: Modifier = Modifier) {
    Texto(t.uppercase(), texto(11.sp, FontWeight.Bold, AioColores.Apagado, espaciado = 0.6.sp), modifier, sinCorte = true)
}

/** «Descargando ahora»: vidrio (fondo rgba(20,24,33,.55)) con el avance y Pausar / Cancelar. */
@Composable
private fun DescargandoAhora(x: DescargaEnCurso, acciones: AccionesDescarga) {
    Vidrio(Modifier.fillMaxWidth(), radio = 16.dp, colorFondo = Color(20, 24, 33).copy(alpha = 0.55f)) {
        ColumnaCss(Modifier.fillMaxWidth().padding(16.dp), separacion = 10.dp) {
            FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
                Etiqueta("Descargando ahora")
                Texto(x.estado, texto(12.sp, color = AioColores.Apagado), sinCorte = true)
            }
            Texto(x.titulo, texto(14.sp, FontWeight.Bold))
            Box(
                Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(AioColores.Circulo).drawBehind {
                    val w = size.width * x.avance.coerceIn(0f, 1f)
                    if (w > 0f) drawRoundRect(
                        Brush.horizontalGradient(listOf(Color(0xFF2F7BFF), Color(0xFF7C5CFF)), startX = 0f, endX = w),
                        size = Size(w, size.height), cornerRadius = CornerRadius(4.dp.toPx()),
                    )
                },
            )
            FilaCss(Modifier.fillMaxWidth(), separacion = 8.dp, justificar = Justificar.Fin) {
                BotonChico(if (x.pausada) "Reanudar" else "Pausar", Modifier.accion("pausar", 10.dp, alElegir = acciones.alPausar))
                BotonChico(
                    "Cancelar", Modifier.accion("cancelar", 10.dp, alElegir = acciones.alCancelar),
                    fondo = Color(229, 72, 77).copy(alpha = 0.18f), color = Color(0xFFFF8A8E),
                )
            }
        }
    }
}

/** «En cola · N» con los primeros de la cola y «Ver cola». */
@Composable
private fun Cola(cola: List<EnColaResumen>, acciones: AccionesDescarga) {
    ColumnaCss(Modifier.fillMaxWidth().tarjeta().padding(14.dp), separacion = 8.dp) {
        FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
            Etiqueta("En cola · ${cola.size}")
            BotonChico("Ver cola", Modifier.accion("verCola", 10.dp, alElegir = acciones.alVerCola))
        }
        if (cola.isEmpty()) Texto("No hay nada en la cola.", texto(12.sp, color = AioColores.Apagado))
        cola.take(3).forEachIndexed { i, c ->
            FilaCss(Modifier.fillMaxWidth(), separacion = 8.dp) {
                Box(Modifier.width(14.dp)) { Texto("${i + 1}", texto(12.sp, color = AioColores.Apagado), sinCorte = true) }
                Texto(c.titulo, texto(12.sp), Modifier.pesoCss(1f), lineas = 1)
                Texto(c.peso, texto(12.sp, color = AioColores.Apagado), sinCorte = true)
            }
        }
    }
}

/** «Fuentes disponibles»: encabezado con el filtro y la lista (hasta [altoLista], con su barra de desplazamiento). */
@Composable
private fun ListaFuentes(d: DatosDescarga, estado: EstadoDescarga, acciones: AccionesDescarga, seleccionSinMapa: Int?, altoLista: androidx.compose.ui.unit.Dp) {
    val vistas = estado.aplicar(d.opciones)
    ColumnaCss(Modifier.fillMaxWidth().tarjeta().padding(vertical = 20.dp, horizontal = 22.dp), separacion = 12.dp) {
        FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
            FilaCss(separacion = 10.dp) {
                Texto("Fuentes disponibles", titulo(18.sp, FontWeight.Normal), sinCorte = true)
                val n = vistas.size
                Texto(
                    "$n ${if (n == 1) "fuente" else "fuentes"}" + (estado.ordenadasPor()?.let { " · $it" } ?: ""),
                    texto(12.sp, color = AioColores.Apagado), sinCorte = true,
                )
            }
            FilaCss(separacion = 8.dp) {
                Texto(estado.textoFiltro(), texto(12.sp, color = AioColores.Apagado), sinCorte = true)
                CajaCss(
                    Modifier.medida("caja", "ib").size(40.dp).accion("filtroFuentes", 12.dp) { estado.panelFiltro = !estado.panelFiltro }
                        .clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.14f)),
                    alineacion = Alignment.Center,
                ) { AioIcono(AioIconos.i090, AioColores.Texto, 18.dp) }
            }
        }
        CajaCss(Modifier.fillMaxWidth().heightIn(max = altoLista).clipToBounds()) {
            val mapa = LocalMapaEnfoque.current
            ColumnaCss(Modifier.fillMaxWidth().verticalScroll(estado.desplazamiento).padding(end = 26.dp), separacion = 10.dp) {
                if (vistas.isEmpty()) Texto("Ninguna fuente coincide con este filtro.", texto(14.sp, color = AioColores.Apagado), Modifier.padding(vertical = 12.dp))
                vistas.forEachIndexed { i, o ->
                    val clave = claveOpcion(o)
                    val k = mapa?.enfocado as? String
                    RenglonFuente(o, if (mapa != null) k == clave || k?.startsWith("$clave:") == true else i == seleccionSinMapa, clave, acciones)
                }
            }
            BarraDesplazamiento(estado.desplazamiento, Modifier.absolutoCss(derecha = 4.dp, arriba = 0.dp, abajo = 0.dp, ancho = 12.dp))
        }
    }
}

/** Renglón de una fuente; el elegido va con fondo #1B2236, borde azul, su etiqueta azul y «Descargar» del color principal. */
@Composable
private fun RenglonFuente(o: OpcionDescarga, elegido: Boolean, clave: String, acciones: AccionesDescarga) {
    val acento = LocalAioTema.current.acento
    FilaCss(
        Modifier.fillMaxWidth().accion(clave, 16.dp, anillo = false) { acciones.alDescargar(o) }
            .medida("caja", "card")
            .cajaCss(
                fondo = if (elegido) Color(0xFF1B2236) else AioColores.Tarjeta, radio = 16.dp, borde = 1.dp,
                colorBorde = if (elegido) Color(0xFF2F7BFF) else AioColores.BordeTarjeta,
            )
            .padding(vertical = 14.dp, horizontal = 16.dp),
        separacion = 14.dp,
    ) {
        CajaCss(
            Modifier.clip(RoundedCornerShape(6.dp)).background(if (elegido) Color(0xFF2F7BFF) else AioColores.Boton)
                .padding(vertical = 4.dp, horizontal = 10.dp),
        ) { Texto(o.fuente, texto(12.sp, FontWeight.ExtraBold, if (elegido) Color.White else AioColores.TextoSecundario), sinCorte = true) }
        ColumnaCss(Modifier.pesoCss(1f), separacion = 2.dp) {
            Texto(o.titulo, texto(14.sp, FontWeight.Bold))
            Texto(o.detalle, texto(12.sp, color = AioColores.Apagado))
        }
        CajaCss(Modifier.clip(RoundedCornerShape(999.dp)).background(o.estado.fondo).padding(vertical = 4.dp, horizontal = 10.dp)) {
            Texto(o.estado.titulo, texto(12.sp, FontWeight.Bold, o.estado.color), sinCorte = true)
        }
        BotonChico("Después", Modifier.accion("$clave:despues", 10.dp) { acciones.alDespues(o) })
        BotonChico("En cola", Modifier.accion("$clave:cola", 10.dp) { acciones.alEnCola(o) })
        Boton(
            Modifier.accion("$clave:descargar", 12.dp) { acciones.alDescargar(o) },
            fondo = if (elegido) acento else AioColores.Boton,
            relleno = PaddingValues(vertical = 10.dp, horizontal = 18.dp),
        ) {
            if (elegido) AioIcono(AioIconos.Descargar, AioColores.Texto, 16.dp)
            Texto("Descargar", texto(14.sp, if (elegido) FontWeight.ExtraBold else FontWeight.Bold), sinCorte = true)
        }
    }
}

/** Barra de desplazamiento de la ilustración: ▲, el riel de 6 (#232A39) con la parte visible (#C9D0DD) y ▼. */
@Composable
private fun BarraDesplazamiento(s: ScrollState, modifier: Modifier) {
    ColumnaCss(modifier, alinear = AlinearCss.Centro, justificar = Justificar.Entre) {
        val alcance = rememberCoroutineScope()
        // (con el ratón: suben o bajan la lista; con el control se navega con la cruceta)
        Texto("▲", texto(9.sp, color = AioColores.Apagado), Modifier.clickable { alcance.launch { s.animateScrollBy(-140f) } }, sinCorte = true)
        Box(
            Modifier.pesoCss(1f).width(6.dp).padding(vertical = 4.dp).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(AioColores.BordeTarjeta)
                .drawBehind {
                    val vista = size.height
                    val total = vista + s.maxValue.toFloat() * (vista / maxOf(1f, s.viewportSize.toFloat()))
                    val alto = if (s.maxValue == 0) vista else vista * (vista / total)
                    val y = if (s.maxValue == 0) 0f else (vista - alto) * (s.value.toFloat() / s.maxValue)
                    drawRoundRect(AioColores.TextoSecundario, Offset(0f, y), Size(size.width, alto), CornerRadius(3.dp.toPx()))
                },
        )
        Texto("▼", texto(9.sp, color = AioColores.Apagado), Modifier.clickable { alcance.launch { s.animateScrollBy(140f) } }, sinCorte = true)
    }
}

/** «Filtrar por fuente»: panel plano de 330 (sin vidrio) con los filtros y el estado. */
@Composable
private fun FiltroFuentes(estado: EstadoDescarga, modifier: Modifier) {
    val acento = LocalAioTema.current.acento
    CajaCss(modifier.clip(RoundedCornerShape(18.dp)).background(Color(0xFF141821))) {
        ColumnaCss(Modifier.fillMaxWidth().padding(16.dp), separacion = 12.dp) {
            @Composable
            fun Chips(lista: List<FiltroFuente>) = FilaCss(separacion = 6.dp, envolver = true) {
                lista.forEach { f ->
                    val elegido = f in estado.filtros
                    Boton(
                        Modifier.accion("filtroFuente:${f.name}", 999.dp) { estado.alternar(f) },
                        clase = "chip",
                        fondo = if (elegido) acento else Color.White.copy(alpha = 0.1f),
                        forma = RoundedCornerShape(999.dp),
                        relleno = PaddingValues(vertical = 6.dp, horizontal = 12.dp),
                    ) { Texto(if (elegido) "✓ ${f.titulo}" else f.titulo, texto(12.sp, color = if (elegido) Color.White else AioColores.TextoVidrio), sinCorte = true) }
                }
            }
            Etiqueta("Filtrar por fuente")
            val generales = FiltroFuente.entries.filter { !it.estado }
            Chips(generales.take(3))
            Chips(generales.drop(3))
            Etiqueta("Estado", Modifier.padding(top = 4.dp))
            Chips(FiltroFuente.entries.filter { it.estado })
        }
    }
}
