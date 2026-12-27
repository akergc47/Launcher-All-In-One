package com.aio.cine

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.MapaEnfoque
import com.aio.entrada.accion
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.texto
import com.aio.ui.titulo
import com.aio.ui.tarjeta
import com.aio.ui.Sombra
import com.aio.ui.sombras
import androidx.compose.ui.zIndex

/*
 * Piezas de las páginas de lista y formularios de Cine (Colecciones, Descargas, Complementos) y de Configuración › Cine: las
 * etiquetas (.tag), los botones, los chips, las ventanas y el teclado de AIO. Lo demás de Cine está en EstiloCine,
 * FilasCine y TarjetasCine.
 */

/** Una tecla del teclado de AIO en el mapa de enfoque. */
internal data class EnTecla(val t: String)

/** «3 de 20» con el número en negritas blancas y el resto apagado (12 px). */
internal fun posicionDe(n: Int, total: Int, resto: String = "de $total"): AnnotatedString = buildAnnotatedString {
    append("$n ")
    withStyle(SpanStyle(color = AioColores.Apagado, fontWeight = FontWeight.Medium)) { append(resto) }
}

/**
 * «.tag»: etiqueta de 20 de alto, relleno 0 7, radio 6, 10 px ExtraBold con espaciado .3 (calificaciones, calidad
 * de una fuente, estado de un complemento).
 */
@Composable
internal fun EtiquetaCine(t: String, fondo: Color = AioColores.BordeTarjeta, color: Color = AioColores.TextoVidrio, modifier: Modifier = Modifier) {
    CajaCss(
        modifier.height(20.dp).clip(RoundedCornerShape(6.dp)).background(fondo).padding(horizontal = 7.dp),
        alineacion = Alignment.CenterStart,
    ) {
        Texto(t, texto(10.sp, FontWeight.ExtraBold, color, espaciado = 0.3.sp), sinCorte = true)
    }
}

/** «.btn» de Cine: 14 px, relleno 10×16, radio 12; [claro] es el principal blanco con letra oscura. */
@Composable
internal fun BotonCine(
    texto: String,
    clave: Any,
    modifier: Modifier = Modifier,
    icono: ImageVector? = null,
    tamanoIcono: Dp = 16.dp,
    fondo: Color = AioColores.Boton,
    color: Color = AioColores.Texto,
    peso: FontWeight = FontWeight.Normal,
    relleno: PaddingValues = PaddingValues(vertical = 10.dp, horizontal = 16.dp),
    /** «.focbtn»: enfocado crece a 1.06 con el anillo pegado (en lugar del anillo separado de siempre). */
    enfoqueGrande: Boolean = false,
    alElegir: () -> Unit,
) {
    val m = if (!enfoqueGrande) modifier.accion(clave, 12.dp, alElegir = alElegir)
    else modifier.accion(clave, 12.dp, anillo = false, alElegir = alElegir)
        .filaEnfocada(com.aio.entrada.LocalMapaEnfoque.current?.enfocado == clave, 12.dp, 1.06f, sombraY = 10f, sombraDesenfoque = 24f)
    com.aio.ui.Boton(m, fondo = fondo, relleno = relleno) {
        if (icono != null) AioIcono(icono, color, tamanoIcono)
        Texto(texto, texto(14.sp, peso, color), sinCorte = true)
    }
}

/** Lo que se dice cuando aún no hay nada (sin simular contenido). */
@Composable
internal fun MensajeCine(texto: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
        Texto(texto, texto(15.sp, color = AioColores.Apagado))
    }
}

/** «.sec»: título de sección en mayúsculas (12 px negritas, espaciado .6, #9AA3B5, 4 a la izquierda). */
@Composable
internal fun SeccionTitulo(t: String, modifier: Modifier = Modifier) {
    Texto(t.uppercase(), texto(12.sp, FontWeight.Bold, AioColores.Apagado, espaciado = 0.6.sp), modifier.padding(start = 4.dp), sinCorte = true)
}

/** «.card»: fondo #141821, borde de 1 #232A39, radio 16. */
internal fun Modifier.tarjetaCine(radio: Dp = 16.dp, fondo: Color = AioColores.Tarjeta): Modifier =
    this.clip(RoundedCornerShape(radio)).background(fondo).border(1.dp, AioColores.BordeTarjeta, RoundedCornerShape(radio)).padding(1.dp)

/**
 * «.focrow»: la fila enfocada crece a [escala] (1.02) con el anillo blanco de 3 y la sombra 0 14 30 al 50 %, encima
 * de las demás.
 */
internal fun Modifier.filaEnfocada(enfocada: Boolean, radio: Dp, escala: Float = 1.02f, sombraY: Float = 14f, sombraDesenfoque: Float = 30f): Modifier =
    if (!enfocada) this else this
        .zIndex(2f)
        .graphicsLayer { scaleX = escala; scaleY = escala }
        .sombras(radio.value, Sombra(Color.White, extension = 3f), Sombra(Color.Black.copy(alpha = 0.5f), y = sombraY, desenfoque = sombraDesenfoque))

/** Una ventana encima de la pantalla (oscurece lo de atrás) con su propio enfoque; B la cierra. */
@Composable
internal fun DialogoCine(
    titulo: String,
    enfoqueInicial: Any,
    alCerrar: () -> Unit,
    ancho: Dp = 400.dp,
    contenido: @Composable () -> Unit,
) {
    com.aio.entrada.VentanaAbierta()
    val mapa = androidx.compose.runtime.remember(titulo) { MapaEnfoque().apply { enfocado = enfoqueInicial } }
    com.aio.entrada.ManejarMapa(mapa) { e ->
        if (e.tipo == com.aio.entrada.TipoEvento.Pulsar && e.boton == com.aio.entrada.Boton.B) {
            if (esCampo(mapa.enfocado)) mapa.enfocado = null else alCerrar()
        }
        true
    }
    androidx.compose.runtime.CompositionLocalProvider(com.aio.entrada.LocalMapaEnfoque provides mapa) {
        CajaCss(Modifier.absolutoCss(izquierda = 0.dp, derecha = 0.dp, arriba = 0.dp, abajo = 0.dp).background(AioColores.Fondo.copy(alpha = 0.6f)), alineacion = Alignment.Center) {
            ColumnaCss(Modifier.width(ancho).tarjetaCine().padding(18.dp), separacion = 8.dp) {
                Texto(titulo, titulo(20.sp, FontWeight.Normal), lineas = 2)
                contenido()
            }
        }
    }
}

/**
 * El teclado de AIO (CineBuscar): números, letras y ñ en teclas de 30×32 y, abajo, Espacio, Borrar y [listo] con el
 * color principal. [extras]: teclas de más (p. ej. «https://», «/», «.» para una dirección).
 */
@Composable
internal fun TecladoAio(
    alEscribir: (String) -> Unit,
    alListo: () -> Unit,
    listo: String = "Buscar",
    claveListo: Any = EnTecla(listo),
    extras: List<String> = emptyList(),
) {
    val acento = LocalAioTema.current.acento
    ColumnaCss(Modifier.fillMaxWidth().tarjeta().padding(12.dp), separacion = 6.dp) {
        listOf("1234567890", "qwertyuiop", "asdfghjklñ", "zxcvbnm").forEach { fila ->
            FilaCss(Modifier.fillMaxWidth(), separacion = 5.dp, justificar = com.aio.ui.Justificar.Centro) {
                fila.forEach { c -> TeclaAio(c.toString()) { alEscribir(c.toString()) } }
            }
        }
        if (extras.isNotEmpty()) FilaCss(Modifier.fillMaxWidth(), separacion = 5.dp, justificar = com.aio.ui.Justificar.Centro, envolver = true) {
            extras.forEach { x -> ChipCine(AnnotatedString(x), false, EnTecla(x), PaddingValues(vertical = 6.dp, horizontal = 12.dp)) { alEscribir(x) } }
        }
        FilaCss(Modifier.fillMaxWidth(), separacion = 5.dp, justificar = com.aio.ui.Justificar.Centro) {
            val r = PaddingValues(vertical = 6.dp, horizontal = 12.dp)
            ChipCine(AnnotatedString("Espacio"), false, EnTecla("Espacio"), r) { alEscribir("Espacio") }
            ChipCine(AnnotatedString("Borrar"), false, EnTecla("Borrar"), r) { alEscribir("Borrar") }
            ChipCine(AnnotatedString(listo), true, claveListo, r, fondoElegido = acento, colorElegido = Color.White) { alListo() }
        }
    }
}

/** Una tecla (30×32, radio 8, 13 px seminegritas). */
@Composable
private fun TeclaAio(t: String, alElegir: () -> Unit) {
    CajaCss(
        Modifier.size(30.dp, 32.dp).accion(EnTecla(t), 8.dp, alElegir = alElegir).clip(RoundedCornerShape(8.dp)).background(AioColores.Boton),
        alineacion = Alignment.Center,
    ) { Texto(t, texto(13.sp, FontWeight.SemiBold, AioColores.TextoVidrio), sinCorte = true) }
}

/** «.chip» que se elige con A o clic (texto con partes apagadas si hace falta). */
@Composable
internal fun ChipCine(
    t: AnnotatedString,
    elegido: Boolean,
    clave: Any,
    relleno: PaddingValues = PaddingValues(vertical = 7.dp, horizontal = 13.dp),
    fondoElegido: Color = AioColores.Texto,
    colorElegido: Color = AioColores.Fondo,
    alElegir: () -> Unit,
) {
    com.aio.ui.Boton(
        Modifier.accion(clave, 999.dp, alElegir = alElegir),
        clase = "chip",
        fondo = if (elegido) fondoElegido else AioColores.Boton,
        forma = RoundedCornerShape(999.dp),
        relleno = relleno,
    ) {
        Texto(t, texto(13.sp, if (elegido) FontWeight.Bold else FontWeight.Normal, if (elegido) colorElegido else AioColores.TextoSecundario), sinCorte = true)
    }
}
