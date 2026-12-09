package com.aio.juegos

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.accion
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.Boton
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.RejillaCss
import com.aio.ui.Texto
import com.aio.ui.Vidrio
import com.aio.ui.absolutoCss
import com.aio.ui.clavesCss
import com.aio.ui.degradadoLinealCss
import com.aio.ui.medida
import com.aio.ui.pesoCss
import com.aio.ui.texto
import com.aio.ui.titulo
import java.time.LocalDate

/** Fondo del panel: degradado de 135° de rgba(36,42,58,.82) a rgba(18,22,30,.8) (en lugar del blanco del vidrio). */
private val FondoFiltros = degradadoLinealCss(135f, 0f to Color(36, 42, 58).copy(alpha = 0.82f), 1f to Color(18, 22, 30).copy(alpha = 0.8f))

/**
 * Panel «Filtrar y ordenar» de Descubrir (ilustración: JuegosDescubrirFiltros.dc.html): vidrio de 560 a la derecha,
 * a 16 de los bordes de la ventana, que entra deslizándose (0.45 s). Seis grupos en dos columnas, luego precio,
 * saga y orden, y abajo «Quitar filtros» y «Ver N juegos». [fuentesDisponibles]: los nombres de tus fuentes.
 * [total]: cuántos juegos hay con lo elegido.
 */
@Composable
fun PanelFiltrosDescubrir(
    estado: EstadoDescubrir,
    fuentesDisponibles: List<String>,
    total: Int,
    alCerrar: () -> Unit,
    hoy: LocalDate = LocalDate.now(),
) {
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, tween(450, easing = LinearEasing)) }
    val curva = CubicBezierEasing(0.2f, 1.1f, 0.3f, 1f)
    val acento = LocalAioTema.current.acento
    Vidrio(
        Modifier.absolutoCss(derecha = 16.dp, arriba = 16.dp, abajo = 16.dp, ancho = 560.dp).graphicsLayer {
            val v = t.value
            alpha = clavesCss(v, curva, 0f to 0f, 1f to 1f).coerceIn(0f, 1f)
            translationX = clavesCss(v, curva, 0f to 60f, 1f to 0f) * density
        },
        radio = 24.dp,
        fondoPropio = FondoFiltros,
    ) {
        // los grupos se desplazan si la ventana es más baja que el panel; «Quitar filtros» y «Ver N juegos» quedan
        // siempre abajo (con espacio de sobra quedan donde los pone margin-top:auto en la ilustración)
        ColumnaCss(Modifier.fillMaxSize()) {
            ColumnaCss(
                Modifier.pesoCss(1f).fillMaxWidth().clipToBounds().verticalScroll(rememberScrollState())
                    .padding(start = 22.dp, end = 22.dp, top = 20.dp),
                separacion = 12.dp,
            ) {
                FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
                    FilaCss(separacion = 10.dp) {
                        AioIcono(AioIconos.i059, AioColores.Texto, 20.dp)
                        Texto("Filtrar y ordenar", titulo(22.sp), sinCorte = true)
                    }
                    CajaCss(
                        Modifier.medida("caja", "ib").size(40.dp).accion("cerrarFiltros", 12.dp, alElegir = alCerrar)
                            .clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.08f)),
                        alineacion = Alignment.Center,
                    ) { AioIcono(AioIconos.Cerrar, AioColores.TextoSecundario, 18.dp) }
                }
                RejillaCss(2, separacion = 18.dp, separacionFilas = 14.dp) {
                    Grupo(AioIconos.i095, "Fuentes") {
                        fuentesDisponibles.forEach { f ->
                            Chip("fuente:$f", f, f in estado.fuentes) { estado.fuentes = estado.fuentes.alternar(f) }
                        }
                        Chip("fuente:tiendas", "Solo tiendas", estado.soloTiendas) { estado.soloTiendas = !estado.soloTiendas }
                    }
                    Grupo(AioIconos.i057, "Tipo de juego") {
                        TipoJuego.entries.forEach { x -> Chip("tipo:${x.name}", x.titulo, x in estado.tipos) { estado.tipos = estado.tipos.alternar(x) } }
                    }
                    Grupo(AioIconos.i034, "Categoría") {
                        GeneroJuego.entries.forEach { x -> Chip("genero:${x.name}", x.titulo, x in estado.generos) { estado.generos = estado.generos.alternar(x) } }
                    }
                    Grupo(AioIconos.i096, "Peso") {
                        PesoJuego.entries.forEach { x -> Chip("peso:${x.name}", x.titulo, x in estado.pesos) { estado.pesos = estado.pesos.alternar(x) } }
                    }
                    Grupo(AioIconos.i045, "Calificación") {
                        CalificacionDescubrir.entries.forEach { x ->
                            Chip("calif:${x.name}", x.titulo, x in estado.calificaciones) { estado.calificaciones = estado.calificaciones.alternar(x) }
                        }
                    }
                    Grupo(AioIconos.i061, "Lanzamiento") {
                        LanzamientoJuego.entries.forEach { x ->
                            Chip("lanz:${x.name}", x.titulo(hoy), x in estado.lanzamientos) { estado.lanzamientos = estado.lanzamientos.alternar(x) }
                        }
                    }
                }
                Grupo(
                    AioIconos.i097, "Precio (MXN)", tamanoIcono = 15.dp,
                    nota = "· Steam, GOG, Fanatical y Humble",
                ) {
                    PrecioJuego.entries.forEach { x -> Chip("precio:${x.name}", x.titulo, x in estado.precios) { estado.precios = estado.precios.alternar(x) } }
                }
                ColumnaCss(separacion = 7.dp) {
                    TituloGrupo(AioIconos.i056, "Saga", 14.dp, null)
                    val pedir = remember { FocusRequester() }
                    FilaCss(
                        Modifier.fillMaxWidth().accion("saga", 10.dp) { runCatching { pedir.requestFocus() } }
                            .height(38.dp).clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.3f))
                            .padding(horizontal = 12.dp),
                        separacion = 8.dp,
                    ) {
                        AioIcono(AioIconos.Buscar, AioColores.Apagado, 15.dp)
                        val estilo = texto(12.sp, color = if (estado.sagaEscrita.isEmpty()) AioColores.Apagado else AioColores.Texto)
                        CampoTexto(
                            estado.sagaEscrita, estado.sagaEscrita.ifEmpty { "Escribe una saga…" }, estilo,
                            { estado.sagaEscrita = it }, Modifier.pesoCss(1f), pedir,
                        )
                    }
                    FilaCss(separacion = 6.dp, envolver = true) {
                        SagasSugeridas.forEach { x -> Chip("saga:$x", x, x in estado.sagas) { estado.sagas = estado.sagas.alternar(x) } }
                    }
                }
                Grupo(AioIconos.i093, "Ordenar por") {
                    OrdenDescubrir.entries.forEach { x -> Chip("orden:${x.name}", x.titulo, estado.orden == x) { estado.orden = x } }
                }
            }
            FilaCss(Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 12.dp, bottom = 20.dp), separacion = 8.dp) {
                Boton(
                    Modifier.pesoCss(1f).accion("quitarFiltros", 12.dp) { estado.quitarFiltros() },
                    fondo = Color.White.copy(alpha = 0.1f),
                    justificar = Justificar.Centro,
                ) { Texto("Quitar filtros", texto(14.sp), sinCorte = true) }
                Boton(
                    Modifier.pesoCss(1f).accion("verJuegos", 12.dp, alElegir = alCerrar),
                    fondo = acento,
                    justificar = Justificar.Centro,
                ) {
                    Texto("Ver ${numeroConEspacios(total)} ${if (total == 1) "juego" else "juegos"}", texto(14.sp, FontWeight.ExtraBold), sinCorte = true)
                }
            }
        }
    }
}

/** Un grupo: su título (ícono de 14, 12 negritas) y sus chips, que pasan a otra línea si no caben. */
@Composable
private fun Grupo(
    icono: ImageVector,
    titulo: String,
    tamanoIcono: Dp = 14.dp,
    nota: String? = null,
    chips: @Composable () -> Unit,
) {
    ColumnaCss(separacion = 7.dp) {
        TituloGrupo(icono, titulo, tamanoIcono, nota)
        FilaCss(separacion = 6.dp, envolver = true, contenido = chips)
    }
}

@Composable
private fun TituloGrupo(icono: ImageVector, titulo: String, tamanoIcono: Dp, nota: String?) {
    FilaCss(separacion = 6.dp) {
        AioIcono(icono, AioColores.TextoSecundario, tamanoIcono)
        Texto(titulo, texto(12.sp, FontWeight.Bold, AioColores.TextoSecundario), sinCorte = true)
        if (nota != null) Texto(nota, texto(12.sp, FontWeight.Medium, AioColores.Apagado), sinCorte = true)
    }
}

/** Chip del panel: 12 px, relleno 6×11. */
@Composable
private fun Chip(clave: String, titulo: String, elegido: Boolean, alElegir: () -> Unit) {
    ChipJuegos(
        titulo, elegido,
        Modifier.accion(clave, 999.dp, alElegir = alElegir),
        relleno = PaddingValues(vertical = 6.dp, horizontal = 11.dp),
        tamano = 12.sp,
    )
}

private fun <T> Set<T>.alternar(x: T): Set<T> = if (x in this) this - x else this + x
