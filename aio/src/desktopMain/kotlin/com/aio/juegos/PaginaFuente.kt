package com.aio.juegos

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aio.cine.tv
import com.aio.cine.tvsp
import com.aio.entrada.Boton
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.MapaEnfoque
import com.aio.entrada.TipoEvento
import com.aio.entrada.accion
import com.aio.juegos.motor.CapturaJuego
import com.aio.shell.BarraBotones
import com.aio.shell.Pista
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.ImagenPortadaEscalada
import com.aio.ui.Justificar
import com.aio.ui.Texto
import com.aio.ui.rellenar
import com.aio.ui.tapaElRaton
import com.aio.ui.texto
import com.aio.ui.titulo

/*
 * La página de un juego de tus fuentes (diseño V): de qué trata, sus datos, sus capturas y cuánto cuesta en las
 * tiendas oficiales. A la derecha, su mini tráiler: empieza solo, se ve dos veces y se queda quieto.
 */

/** Un dato de la cuadrícula. [clave]: si se puede elegir. */
data class DatoPagina(val titulo: String, val valor: String, val clave: String? = null)

/** Un renglón del panel «Similares». */
data class RenglonPanel(val id: String, val titulo: String, val detalle: String, val derecha: String? = null, val etiqueta: String? = null)

/** Lo que muestra la página. */
data class DatosPaginaFuente(
    val id: String,
    val nombre: String,
    /** En recuadros: estudio, tienda, clasificación. */
    val recuadros: List<String> = emptyList(),
    /** «Acción · Roguelike». */
    val categorias: String = "",
    val descripcion: String? = null,
    /** «Acerca de este juego», completo (A en la descripción). */
    val acerca: String? = null,
    val fuentes: Int = 0,
    /** «Comprar · $ 201 en Steam» o «Ver en Steam». */
    val comprar: String = "Ver en tienda",
    val datos: List<DatoPagina> = emptyList(),
    val capturas: List<CapturaJuego> = emptyList(),
    /** Mientras no hay capturas: «Buscando capturas…», «Steam no tiene capturas». */
    val avisoCapturas: String? = null,
    val tiendas: List<PrecioEnTienda> = emptyList(),
    val color: Color = Color(0xFF9B4F7A),
    val fondo: String? = null,
    val miniaturaTrailer: String? = null,
)

enum class PanelFuente { Ninguno, Similares, Acerca }

/** Lo que está abierto en la página. */
class EstadoPaginaFuente {
    var panel by mutableStateOf(PanelFuente.Ninguno)
    /** La captura a pantalla completa; −1: ninguna. */
    var captura by mutableIntStateOf(-1)
}

class AccionesPaginaFuente(
    /** El botón verde: la tienda oficial más barata (o la de Steam). */
    val alComprar: () -> Unit = {},
    val alFuentes: () -> Unit = {},
    val alElegirRenglon: (RenglonPanel) -> Unit = {},
    val alTienda: (PrecioEnTienda) -> Unit = {},
    val alTrailer: () -> Unit = {},
    val alPantallaCompleta: () -> Unit = {},
    /** El visor de capturas, con el mouse. */
    val alIrACaptura: (Int) -> Unit = {},
    val alCerrarCaptura: () -> Unit = {},
)

/** [mapaPanel]: el enfoque del panel abierto. [renglones]: los del panel Similares. */
@Composable
internal fun PaginaFuente(
    d: DatosPaginaFuente, estado: EstadoPaginaFuente, acciones: AccionesPaginaFuente, renglones: List<RenglonPanel> = emptyList(),
    trailers: TrailersDeJuegos? = null, mapaPanel: MapaEnfoque? = null, avisoPanel: String? = null, pausado: String? = null,
) {
    Box(Modifier.fillMaxSize().background(FondoDescubrir).tapaElRaton()) {
        FondoPagina(d.color, d.fondo)
        Column(Modifier.padding(start = 84.tv, top = 110.tv)) {
            val puntos = when { d.nombre.length > 40 -> 48; d.nombre.length > 24 -> 58; else -> 76 }
            Texto(d.nombre, titulo(puntos.tvsp).copy(lineHeight = puntos.tvsp), Modifier.widthIn(max = 1040.tv), lineas = 2)
            Row(Modifier.padding(top = 22.tv).height(34.tv), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.tv)) {
                d.recuadros.forEach { Recuadro(it) }
                if (d.categorias.isNotEmpty()) Texto(d.categorias, texto(20.tvsp, color = Color(0xFFC9D0DD)), Modifier.padding(start = if (d.recuadros.isEmpty()) 0.dp else 6.tv).widthIn(max = 560.tv), lineas = 1)
            }
            d.descripcion?.let { t ->
                val estilo = texto(23.tvsp, color = Color(0xFFE6E9F0), interlineado = 34.tvsp)
                val m = Modifier.padding(top = 24.tv).widthIn(max = 900.tv)
                Texto(t, estilo, if (d.acerca != null) m.accion("acerca", 8.dp, 5.dp) { estado.panel = PanelFuente.Acerca } else m, lineas = 2)
            }
            Row(Modifier.padding(top = 28.tv), horizontalArrangement = Arrangement.spacedBy(14.tv)) {
                BotonGrande(d.comprar, TonoBoton.Verde, false, Modifier.accion("comprar", 30.tv, 4.tv, alElegir = acciones.alComprar))
                BotonGrande("Fuentes (${d.fuentes})", TonoBoton.Vidrio, false, Modifier.accion("fuentes", 30.tv, 4.tv, alElegir = acciones.alFuentes), relleno = 26, puntos = 20)
            }
            Cuadricula(d.datos) { c -> if (c == "similares") estado.panel = PanelFuente.Similares }
            Texto("Capturas", texto(17.tvsp, color = TextoTenue), Modifier.padding(top = 20.tv, bottom = 10.tv), sinCorte = true)
            Row(Modifier.height(152.tv), horizontalArrangement = Arrangement.spacedBy(16.tv), verticalAlignment = Alignment.CenterVertically) {
                if (d.capturas.isEmpty()) Texto(d.avisoCapturas.orEmpty(), texto(18.tvsp, color = TextoTenue), sinCorte = true)
                d.capturas.take(CapturasALaVista).forEachIndexed { i, c ->
                    Box(Modifier.accion("captura:$i", 12.tv, 4.tv) { estado.captura = i }.size(270.tv, 152.tv).clip(RoundedCornerShape(12.tv)).arteDeColor(d.color)) {
                        ImagenPortadaEscalada(c.mini, 270.tv, 152.tv, Modifier.fillMaxSize())
                        // la última dice cuántas más hay (se ven con → a pantalla completa)
                        val resto = d.capturas.size - CapturasALaVista
                        if (i == CapturasALaVista - 1 && resto > 0) Box(Modifier.align(Alignment.BottomEnd).padding(8.tv).clip(CircleShape).background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 12.tv, vertical = 4.tv)) {
                            Texto("+$resto", texto(16.tvsp, FontWeight.Bold), sinCorte = true)
                        }
                    }
                }
            }
            if (d.tiendas.isNotEmpty()) Tiendas(d.tiendas, acciones.alTienda)
        }
        if (d.id.isNotEmpty()) CuadroMiniTrailer(d, trailers, Modifier.align(Alignment.TopEnd).padding(end = 84.tv, top = 130.tv), acciones.alPantallaCompleta, acciones.alTrailer)
        pausado?.let { AvisoPausado(it, Modifier.align(Alignment.TopEnd).padding(top = 48.tv, end = 84.tv)) }
        val mapa = LocalMapaEnfoque.current
        BarraPagina(listOfNotNull(PistaMoverse, Pista("A", queHaceA(mapa?.enfocado as? String)), Pista("X", "Fuentes"), Pista("Vista", "Tráiler completo").takeIf { trailers != null && trailers.clave == d.id }, Pista("≡", "Menú inicio"), Pista("B", "Descubrir")), Modifier.align(Alignment.BottomEnd))
        if (estado.panel != PanelFuente.Ninguno) CompositionLocalProvider(LocalMapaEnfoque provides mapaPanel) {
            when (estado.panel) {
                PanelFuente.Acerca -> PanelLateral("De qué trata", d.nombre) { Texto(d.acerca.orEmpty(), texto(20.tvsp, color = Color(0xFFE6E9F0), interlineado = 31.tvsp), Modifier.verticalScroll(LocalDesplazarAcerca.current ?: rememberScrollState())) }
                else -> PanelLateral("Juegos similares", "También en Descubrir") {
                    if (renglones.isEmpty()) Texto(avisoPanel.orEmpty(), texto(19.tvsp, color = TextoTenue, interlineado = 28.tvsp))
                    else Column(Modifier.verticalScroll(rememberScrollState()).padding(5.tv), verticalArrangement = Arrangement.spacedBy(8.tv)) { renglones.forEach { r -> RenglonJuego(r) { acciones.alElegirRenglon(r) } } }
                }
            }
        }
        if (estado.captura in d.capturas.indices) VisorCapturas(d.capturas, estado.captura, d.color, acciones.alIrACaptura, acciones.alCerrarCaptura)
    }
}

/** El desplazamiento de «De qué trata» (↑ ↓ lo mueven). */
internal val LocalDesplazarAcerca = androidx.compose.runtime.staticCompositionLocalOf<ScrollState?> { null }

internal const val CapturasALaVista = 5

private fun queHaceA(clave: String?): String = when {
    clave == null || clave == "comprar" -> "Ver en tienda"
    clave == "fuentes" -> "Ver fuentes"
    clave == "acerca" -> "Leer más"
    clave == "similares" -> "Ver similares"
    clave == "trailer" -> "Ver otra vez"
    clave.startsWith("captura:") -> "Ver en grande"
    clave.startsWith("tienda:") -> "Abrir la tienda"
    else -> "Elegir"
}

/** Los botones abajo a la derecha, como en el diseño V. */
@Composable
internal fun BarraPagina(pistas: List<Pista>, modifier: Modifier = Modifier) =
    BarraBotones(pistas, modifier, llenar = true, alto = AltoBarraPagina, relleno = PaddingValues(start = 200.tv, end = 64.tv), justificar = Justificar.Fin, separacion = 28.tv, reservarMenu = false, conRaton = true)

/** El arte del juego de lado a lado, oscurecido hacia la izquierda y hacia abajo. [medio] y [derecha]: cuánto queda al 66 % y al final. */
@Composable
internal fun FondoPagina(color: Color, fondo: String?, medio: Float = 0.45f, derecha: Float = 0.25f) {
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().arteDeColor(color))
        fondo?.let { androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) { ImagenPortadaEscalada(it, maxWidth, maxHeight, Modifier.fillMaxSize()) } }
        Box(
            Modifier.fillMaxSize().drawBehind {
                val f = Color(0xFF08090E)
                drawRect(Brush.verticalGradient(0.62f to f.copy(alpha = 0f), 1f to f.copy(alpha = 0.9f)))
                drawRect(Brush.horizontalGradient(0f to f.copy(alpha = 0.96f), 0.34f to f.copy(alpha = 0.88f), 0.66f to f.copy(alpha = medio), 1f to f.copy(alpha = derecha)))
            },
        )
    }
}

@Composable
internal fun Recuadro(t: String) {
    Box(Modifier.height(34.tv).border(1.5f.dp * 0.75f, Color.White.copy(alpha = 0.7f), RoundedCornerShape(10.tv)).padding(horizontal = 14.tv), contentAlignment = Alignment.Center) {
        Texto(t, texto(17.tvsp, FontWeight.SemiBold), sinCorte = true)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Cuadricula(datos: List<DatoPagina>, arriba: Int = 30, entre: Int = 14, alElegir: (String) -> Unit) {
    FlowRow(Modifier.padding(top = arriba.tv).width(1000.tv), maxItemsInEachRow = 3, verticalArrangement = Arrangement.spacedBy(entre.tv)) {
        datos.forEach { x ->
            Column(Modifier.width(330.tv)) {
                Column(if (x.clave != null) Modifier.accion(x.clave, 8.dp, 5.dp) { alElegir(x.clave) } else Modifier) {
                    Texto(x.titulo, texto(17.tvsp, color = TextoTenue), sinCorte = true)
                    Texto(x.valor, texto(21.tvsp, FontWeight.SemiBold), Modifier.padding(top = 2.tv).widthIn(max = 310.tv), lineas = 1)
                }
            }
        }
    }
}

/** El precio en cada tienda oficial; sin precio, el enlace para verlo ahí. */
@Composable
private fun Tiendas(l: List<PrecioEnTienda>, alElegir: (PrecioEnTienda) -> Unit) {
    Row(Modifier.padding(top = 18.tv), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.tv)) {
        Texto("Tiendas oficiales", texto(17.tvsp, color = TextoTenue), Modifier.padding(end = 6.tv), sinCorte = true)
        l.forEach { p ->
            Row(
                Modifier.accion("tienda:${p.tienda}", 12.tv, 4.tv) { alElegir(p) }.height(44.tv).clip(RoundedCornerShape(12.tv)).background(Color.White.copy(alpha = if (p.menor) 0.16f else 0.08f)).padding(horizontal = 16.tv),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.tv),
            ) {
                Texto(p.tienda, texto(17.tvsp, FontWeight.SemiBold), sinCorte = true)
                Texto((if (p.aprox && p.pesos != null && p.pesos > 0) "≈ " else "") + p.texto, texto(17.tvsp, FontWeight.Bold, if (p.menor) VerdeDescargar else Color(0xFFC9D0DD)), sinCorte = true)
                if (p.oferta) Texto("oferta", texto(14.tvsp, color = TextoTenue), sinCorte = true)
            }
        }
    }
}

/** El cuadro del mini tráiler: 656 × 369 con su barra; quieto, el triángulo para verlo otra vez. */
@Composable
private fun CuadroMiniTrailer(d: DatosPaginaFuente, trailers: TrailersDeJuegos?, modifier: Modifier, alPantallaCompleta: () -> Unit, alElegir: () -> Unit) {
    val puesto = trailers?.clave == d.id
    // sin tráiler ni imagen no hay cuadro que mostrar
    if (!puesto && d.miniaturaTrailer == null) return
    Box(modifier.accion("trailer", 20.tv, 4.tv, alElegir = alElegir).size(656.tv, 369.tv).clip(RoundedCornerShape(20.tv)).arteDeColor(d.color)) {
        d.miniaturaTrailer?.let { ImagenPortadaEscalada(it, 656.tv, 369.tv, Modifier.fillMaxSize()) }
        CuadroTrailerJuego(trailers, d.id)
        Box(Modifier.fillMaxSize().drawBehind { drawRect(Brush.verticalGradient(0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.6f))) })
        AioIcono(rellenar(if (puesto && trailers?.quieto == false) AioIconos.Pausa else AioIconos.Reproducir), Color.White, 30.tv, Modifier.align(Alignment.BottomStart).padding(start = 24.tv, bottom = 26.tv))
        if (puesto && trailers != null) {
            if (!trailers.quieto) EtiquetaSonido(trailers, Modifier.align(Alignment.TopEnd).padding(14.tv))
            BarraTrailer(trailers, Modifier.align(Alignment.BottomStart))
            com.aio.cine.BotonPantallaCompleta(comoCine = false, Modifier.align(Alignment.TopStart).padding(14.tv), alPantallaCompleta)
        }
    }
}

/** Un panel a la derecha sobre la página (Similares y De qué trata). */
@Composable
private fun PanelLateral(titulo: String, detalle: String, contenido: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color(0xFF08090E).copy(alpha = 0.72f)).tapaElRaton(), contentAlignment = Alignment.CenterEnd) {
        Column(Modifier.fillMaxHeight().width(760.tv).background(Color(0xFF131723)).padding(start = 40.tv, end = 40.tv, top = 56.tv)) {
            Texto(titulo, titulo(38.tvsp), sinCorte = true)
            Texto(detalle, texto(18.tvsp, color = TextoTenue), Modifier.padding(top = 6.tv, bottom = 24.tv), lineas = 1)
            Box(Modifier.weight(1f).fillMaxWidth()) { contenido() }
            BarraBotones(
                if (LocalDesplazarAcerca.current != null) listOf(Pista("↑ ↓", "Leer"), Pista("B", "Cerrar")) else listOf(Pista("↑ ↓", "Moverse"), Pista("A", "Elegir"), Pista("B", "Cerrar")),
                alto = AltoBarraPagina, relleno = PaddingValues(0.dp), separacion = 28.tv, reservarMenu = false,
            )
        }
    }
}

@Composable
private fun RenglonJuego(r: RenglonPanel, alElegir: () -> Unit) {
    Row(
        Modifier.accion("renglon:${r.id}", 14.tv, 2.tv, alElegir = alElegir).fillMaxWidth().clip(RoundedCornerShape(14.tv)).background(PastillaOscura).padding(horizontal = 20.tv, vertical = 13.tv),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.tv),
    ) {
        Column(Modifier.weight(1f)) {
            Texto(r.titulo, texto(20.tvsp, FontWeight.SemiBold), lineas = 1)
            Texto(r.detalle, texto(16.tvsp, color = TextoTenue), Modifier.padding(top = 2.tv), lineas = 1)
        }
        r.derecha?.let { Texto(it, texto(19.tvsp, FontWeight.Bold), sinCorte = true) }
        r.etiqueta?.let { EtiquetaDato(it) }
    }
}

/** Los botones del visor: ← → van a la de al lado; B (o A) lo cierra. */
@Composable
internal fun ManejarVisor(activo: Boolean, actual: Int, alIr: (Int) -> Unit, alCerrar: () -> Unit) = ManejarEntrada(activo) { ev ->
    when (ev.boton) {
        Boton.Izquierda, Boton.Derecha -> { if (ev.baja) alIr(actual + if (ev.boton == Boton.Derecha) 1 else -1); true }
        Boton.B, Boton.A -> { if (ev.tipo == TipoEvento.Pulsar) alCerrar(); true }
        Boton.Guia, Boton.Menu, Boton.Vista, Boton.L3, Boton.R3 -> false
        else -> true
    }
}

/**
 * Una captura a pantalla completa (diseño W): ← → pasan a la de al lado y B regresa. Con el mouse, un clic a los lados pasa a la
 * de al lado y en medio la cierra.
 */
@Composable
internal fun VisorCapturas(capturas: List<CapturaJuego>, i: Int, color: Color, alIr: (Int) -> Unit = {}, alCerrar: () -> Unit = {}, animar: Boolean = true) {
    Box(Modifier.fillMaxSize().background(Color.Black).tapaElRaton()) {
        AnimatedContent(
            i,
            transitionSpec = {
                val lado = if (targetState > initialState) 1 else -1
                if (!animar) EnterTransition.None togetherWith ExitTransition.None
                else (slideInHorizontally(tween(260, easing = com.aio.ui.EaseOutCss)) { lado * it / 6 } + fadeIn(tween(220))) togetherWith (slideOutHorizontally(tween(220)) { -lado * it / 6 } + fadeOut(tween(200)))
            },
        ) { n ->
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().arteDeColor(color)) {
                capturas.getOrNull(n)?.let { c ->
                    ImagenPortadaEscalada(c.mini, maxWidth, maxHeight, Modifier.fillMaxSize())
                    ImagenPortadaEscalada(c.grande, maxWidth, maxHeight, Modifier.fillMaxSize())
                }
            }
        }
        Box(Modifier.fillMaxSize().drawBehind { drawRect(Brush.verticalGradient(0.8f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.75f))) })
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxHeight().clicFicha { alIr(i - 1) })
            Box(Modifier.weight(2f).fillMaxHeight().clicFicha(alCerrar))
            Box(Modifier.weight(1f).fillMaxHeight().clicFicha { alIr(i + 1) })
        }
        Box(Modifier.align(Alignment.TopEnd).padding(top = 48.tv, end = 64.tv).height(48.tv).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 22.tv), contentAlignment = Alignment.Center) {
            Texto("${i + 1} de ${capturas.size}", texto(20.tvsp, FontWeight.SemiBold), sinCorte = true)
        }
        BarraBotones(
            listOf(Pista("← →", "Anterior / siguiente"), Pista("B", "Regresar a la página del juego")), Modifier.align(Alignment.BottomStart), alto = AltoBarraPagina,
            relleno = PaddingValues(horizontal = 64.tv), separacion = 28.tv, conRaton = true,
        )
    }
}
