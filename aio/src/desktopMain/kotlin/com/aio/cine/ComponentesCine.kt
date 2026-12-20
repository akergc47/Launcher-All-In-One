package com.aio.cine

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.MapaEnfoque
import com.aio.entrada.accion
import com.aio.shell.FilaPistas
import com.aio.shell.Pista
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.LocalAioTema
import com.aio.ui.PortadaBase
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.medida
import com.aio.ui.datosCss
import com.aio.ui.texto
import com.aio.ui.titulo
import com.aio.ui.tarjeta
import com.aio.ui.Sombra
import com.aio.ui.sombras
import androidx.compose.ui.zIndex

/*
 * Piezas que comparten las pantallas de Cine (Cine*.dc.html): portadas, encabezados de fila, el «dónde estás»
 * (.where), el riel de filas (.rail), las etiquetas (.tag), las pistas de abajo con su degradado y los botones.
 */

/** Dónde empieza el contenido de la pantalla (debajo de las pestañas), en px de la ventana. Lo pone SeccionCine. */
internal val LocalArribaContenidoCine = staticCompositionLocalOf { 112.dp - com.aio.shell.AltoQuitado }

/** Un color estable por título para cuando no hay imagen (o el de la muestra). */
internal fun colorDe(id: String, propio: Long? = null): Color {
    if (propio != null) return Color(propio)
    val colores = listOf(0xFF7A2E2E, 0xFF2E4A7A, 0xFF3D2E7A, 0xFF2E6A4E, 0xFF7A5A2E, 0xFF4A4F5A, 0xFF2E5A7A, 0xFF5A2E6A)
    return Color(colores[(id.hashCode() and 0x7fffffff) % colores.size])
}

internal val TituloCine.colorFondo: Color get() = colorDe(id, color)

/** Lo que se enfoca dentro de una fila: la fila (su clave) y la posición. */
internal data class EnFila(val fila: String, val i: Int)

/** «52 min», «1 h 3 min». */
internal fun duracionTexto(min: Int): String = if (min >= 60) "${min / 60} h ${min % 60} min" else "$min min"

/** El nombre corto de una fila para el «dónde estás» («Populares · Películas» → «Populares»). */
internal fun nombreCorto(t: String): String = t.substringBefore(" · ")

/** «3 de 20» con el número en negritas blancas y el resto apagado (12 px). */
internal fun posicionDe(n: Int, total: Int, resto: String = "de $total"): AnnotatedString = buildAnnotatedString {
    append("$n ")
    withStyle(SpanStyle(color = AioColores.Apagado, fontWeight = FontWeight.Medium)) { append(resto) }
}

/** Encabezado de fila: título «.h» 18 a la izquierda y, a la derecha, «N títulos» o la posición del enfocado. */
@Composable
internal fun EncabezadoFila(
    titulo: String,
    derecha: AnnotatedString,
    modifier: Modifier = Modifier,
    complemento: String = "",
    derechaFuerte: Boolean = false,
) {
    FilaCss(modifier.fillMaxWidth(), justificar = com.aio.ui.Justificar.Entre) {
        if (complemento.isBlank()) Texto(titulo, titulo(18.sp, FontWeight.Normal), sinCorte = true)
        else Texto(
            buildAnnotatedString {
                append("$titulo ")
                withStyle(SpanStyle(fontFamily = com.aio.ui.AioLetras.Inter, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = AioColores.Apagado)) { append("de $complemento") }
            },
            titulo(18.sp, FontWeight.Normal), sinCorte = true,
        )
        Texto(
            derecha,
            texto(12.sp, if (derechaFuerte) FontWeight.Bold else FontWeight.Normal, if (derechaFuerte) Color.White else AioColores.Apagado),
            sinCorte = true,
        )
    }
}

/** Una portada de título (póster 2:3 o apaisada) que abre su ficha; la clave va en el mapa de enfoque. */
@Composable
internal fun PortadaTitulo(
    t: TituloCine,
    clave: Any,
    mapa: MapaEnfoque?,
    ancho: Dp = 116.dp,
    alto: Dp = if (t.apaisado) ancho * 9f / 16f else 164.dp,
    detalle: String? = t.anio?.takeIf { it.isNotBlank() },
    insignia: String? = t.calificacion?.let { "IMDb $it" }?.takeIf { mapa?.enfocado == clave },
    enfocadaSinMapa: Boolean = false,
    alAbrir: () -> Unit,
) {
    com.aio.ui.Portada(
        nombre = t.nombre,
        detalle = detalle,
        color = t.colorFondo,
        insignia = insignia,
        colorInsignia = Color.Black.copy(alpha = 0.72f),
        enfocada = enfocadaSinMapa || mapa?.enfocado == clave,
        modifier = Modifier.accion(clave, 12.dp, anillo = false, alElegir = alAbrir),
        ancho = ancho,
        alto = alto,
        imagen = if (t.apaisado) t.fondo ?: t.poster else t.poster,
    )
}

/** «.pbar»: barra de 4 abajo de la portada (10 de los lados, 8 de abajo), fondo blanco al 25 % y el avance. */
@Composable
internal fun BarraPortada(progreso: Float, color: Color = LocalAioTema.current.acento) {
    Box(
        Modifier.absolutoCss(izquierda = 10.dp, derecha = 10.dp, abajo = 8.dp, alto = 4.dp)
            .clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.25f)),
    ) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(progreso.coerceIn(0f, 1f)).background(color))
    }
}

/**
 * «.cov» con nombre y detalle abajo (relleno 10; con barra, 18 abajo) y, si hay, la barra de avance: Seguir viendo,
 * episodios.
 */
@Composable
internal fun PortadaConAvance(
    nombre: String,
    detalle: String?,
    color: Color,
    clave: Any,
    enfocada: Boolean,
    ancho: Dp,
    alto: Dp,
    progreso: Float?,
    imagen: String? = null,
    insignia: (@Composable () -> Unit)? = null,
    desenfocada: Boolean = false,
    alElegir: () -> Unit,
) {
    PortadaBase(
        color, enfocada, Modifier.accion(clave, 12.dp, anillo = false, alElegir = alElegir),
        ancho = ancho, alto = alto, imagen = imagen, desenfocada = desenfocada,
    ) {
        CajaCss(Modifier.fillMaxSize().padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = if (progreso != null) 18.dp else 10.dp), alineacion = Alignment.BottomStart) {
            ColumnaCss {
                Texto(nombre, texto(13.sp, FontWeight.Bold, Color.White, interlineado = 15.6.sp))
                if (detalle != null) Texto(
                    detalle,
                    texto(11.sp, FontWeight.Medium, Color.White, interlineado = 13.2.sp),
                    Modifier.padding(top = 3.dp).graphicsLayer { alpha = 0.85f },
                )
            }
        }
        if (progreso != null) CajaCss(Modifier.fillMaxSize()) { BarraPortada(progreso) }
        if (insignia != null) CajaCss(Modifier.fillMaxSize().padding(6.dp), alineacion = Alignment.TopEnd) { insignia() }
    }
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

/** Etiquetas de calificación con los colores de cada servicio (IMDb, TMDB, RT…). */
internal fun coloresCalificacion(fuente: String): Pair<Color, Color> = when (fuente.lowercase()) {
    "imdb" -> AioColores.Amarillo to Color.Black
    "tmdb" -> Color(0xFF01B4E4) to Color(0xFF04121A)
    "rt", "tomatoes", "rottentomatoes" -> Color(0xFFFA320A) to Color.White
    "metacritic", "mc" -> Color(0xFF66CC33) to Color(0xFF0B0D12)
    else -> AioColores.BordeTarjeta to AioColores.TextoVidrio
}

/**
 * Un renglón de texto con etiquetas en línea (como «2024 · 2 h · <tag>»): todo alineado por la línea base, como en
 * el navegador (la etiqueta de 20 sube el renglón a 20 y su texto queda en la misma línea base). Entre el texto y la
 * primera etiqueta queda el espacio de la letra (el del final del texto, que el navegador no quita).
 */
@Composable
internal fun RenglonConEtiquetas(
    texto: String,
    estilo: androidx.compose.ui.text.TextStyle,
    modifier: Modifier = Modifier,
    separacion: Dp = 0.dp,
    contenido: @Composable () -> Unit,
) {
    // línea base del renglón: la de la etiqueta (4 + 10) contra la del texto (su ascendente redondeado)
    val tam = estilo.fontSize.value
    val asc = kotlin.math.round(tam * 1984f / 2048f)
    val arriba = (14f - asc).coerceAtLeast(0f)
    FilaCss(modifier, separacion = separacion, alinear = AlinearCss.Inicio) {
        if (texto.isNotEmpty()) {
            Texto(texto, estilo, Modifier.padding(top = arriba.dp), sinCorte = true)
            EspacioCss(anchoEspacio(tam, estilo.fontWeight ?: FontWeight.Normal))
        }
        contenido()
    }
}

/** Lo que mide un espacio de Inter (en px) con ese tamaño y peso. */
internal fun anchoEspacio(tamano: Float, peso: FontWeight): Float = tamano * when {
    peso.weight >= 700 -> 485f
    peso.weight >= 600 -> 516f
    peso.weight >= 500 -> 546f
    else -> 576f
} / 2048f

/** Un hueco de [ancho] px exactos (con decimales) en una FilaCss. */
@Composable
internal fun EspacioCss(ancho: Float) {
    val datos = androidx.compose.runtime.remember { com.aio.ui.DatosCss() }
    androidx.compose.ui.layout.Layout({}, Modifier.datosCss(datos)) { _, _ ->
        val w = kotlin.math.ceil(ancho).toInt()
        datos.sobraAncho = w - ancho
        layout(w, 0) {}
    }
}

/** «.where»: dónde estás (abajo a la derecha): ícono, cada parte con › apagado entre ellas y la última en negritas. */
@Composable
internal fun UbicacionCine(partes: List<String>, modifier: Modifier = Modifier) {
    if (partes.isEmpty()) return
    FilaCss(
        modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color(20, 24, 33).copy(alpha = 0.92f))
            .border(1.dp, AioColores.Circulo, RoundedCornerShape(999.dp))
            .padding(vertical = 7.dp, horizontal = 13.dp),
        separacion = 8.dp,
    ) {
        AioIcono(AioIconos.Ubicacion, AioColores.TextoVidrio, 14.dp)
        partes.forEachIndexed { i, p ->
            if (i > 0) Texto("›", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
            if (i == partes.lastIndex) Texto(p, texto(12.sp, FontWeight.Bold, Color.White), sinCorte = true)
            else Texto(p, texto(12.sp, color = AioColores.TextoVidrio), sinCorte = true)
        }
    }
}

/** «.rail»: puntos de las filas (la actual más alta y blanca) y «Fila n de m» en vertical, a la derecha. */
@Composable
internal fun RielCine(actual: Int, total: Int, modifier: Modifier = Modifier) {
    if (total <= 1) return
    ColumnaCss(modifier, separacion = 6.dp, alinear = AlinearCss.Centro) {
        for (i in 1..total) {
            Box(
                Modifier.size(6.dp, if (i == actual) 22.dp else 6.dp).clip(RoundedCornerShape(3.dp))
                    .background(if (i == actual) Color.White else Color.White.copy(alpha = 0.28f)),
            )
        }
        TextoVertical("Fila $actual de $total", texto(11.sp, color = AioColores.Apagado), Modifier.padding(top = 6.dp))
    }
}

/** Texto en vertical (writing-mode: vertical-rl): girado 90° a la derecha; ocupa su alto de línea de ancho. */
@Composable
internal fun TextoVertical(t: String, estilo: androidx.compose.ui.text.TextStyle, modifier: Modifier = Modifier) {
    Box(
        modifier.layout { m, c ->
            val p = m.measure(Constraints())
            layout(p.height, p.width) {
                p.placeWithLayer(0, 0) {
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                    rotationZ = 90f
                    translationX = p.height.toFloat()
                }
            }
        },
    ) { Texto(t, estilo, sinCorte = true) }
}

/**
 * Lo que va encima de la pantalla: las pistas de abajo (sobre un degradado al fondo), el «dónde estás» a 32 de la
 * derecha y 52 de abajo y el riel de filas a 12 de la derecha (en [rielArriba] desde arriba de la ventana).
 * Va dentro de una CajaCss que llena el contenido (que llega hasta abajo de la ventana).
 */
@Composable
internal fun CapasCine(
    pistas: List<Pista>,
    ubicacion: List<String> = emptyList(),
    riel: Pair<Int, Int>? = null,
    rielArriba: Dp = 0.dp,
) {
    val arribaContenido = LocalArribaContenidoCine.current
    if (riel != null) RielCine(riel.first, riel.second, Modifier.absolutoCss(derecha = 12.dp, arriba = rielArriba - com.aio.shell.AltoQuitado - arribaContenido))
    UbicacionCine(ubicacion, Modifier.absolutoCss(derecha = 32.dp, abajo = 52.dp))
    Box(
        Modifier.absolutoCss(izquierda = 0.dp, derecha = 0.dp, abajo = 0.dp).drawBehind {
            drawRect(Brush.verticalGradient(0f to Color.Transparent, 0.4f to AioColores.Fondo))
        },
    ) { FilaPistas(pistas) }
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

/** Círculo de una persona (foto o color) con nombre y papel debajo, centrados (Reparto, Personas). */
@Composable
internal fun PersonaCirculo(p: PersonaCine, clave: Any, ancho: Dp = 92.dp, alElegir: () -> Unit) {
    ColumnaCss(Modifier.width(ancho).accion(clave, 12.dp, alElegir = alElegir), separacion = 6.dp, alinear = AlinearCss.Centro) {
        Box(Modifier.size(72.dp).clip(CircleShape).background(colorDe(p.nombre, p.color))) {
            p.foto?.let { com.aio.ui.ImagenPortada(it, Modifier.fillMaxSize()) }
        }
        TextoCentrado(p.nombre, texto(12.sp, FontWeight.SemiBold), ancho)
        p.papel?.let { TextoCentrado(it, texto(12.sp, color = AioColores.Apagado), ancho) }
    }
}

/**
 * «Más acciones» (X) de un título: ver la ficha, reproducir, elegir la fuente y agregarlo o quitarlo de tu biblioteca.
 * Tiene su propio enfoque; B la cierra.
 */
@Composable
internal fun MenuAccionesTitulo(t: TituloCine, motor: MotorCine, estado: EstadoCine, alCerrar: () -> Unit) {
    val mapa = androidx.compose.runtime.remember(t) { MapaEnfoque().apply { enfocado = "menu:ficha" } }
    com.aio.entrada.ManejarMapa(mapa) { e ->
        if (e.tipo == com.aio.entrada.TipoEvento.Pulsar && e.boton == com.aio.entrada.Boton.B) alCerrar()
        true
    }
    val enBiblioteca = motor.vistaBiblioteca().titulos.any { it.id == t.id }
    androidx.compose.runtime.CompositionLocalProvider(com.aio.entrada.LocalMapaEnfoque provides mapa) {
        CajaCss(Modifier.absolutoCss(izquierda = 0.dp, derecha = 0.dp, arriba = 0.dp, abajo = 0.dp).background(AioColores.Fondo.copy(alpha = 0.6f)), alineacion = Alignment.Center) {
            ColumnaCss(Modifier.width(360.dp).tarjetaCine().padding(18.dp), separacion = 8.dp) {
                Texto(t.nombre, titulo(20.sp, FontWeight.Normal), lineas = 2)
                t.anio?.takeIf { it.isNotBlank() }?.let { Texto(it, texto(12.sp, color = AioColores.Apagado)) }
                Box(Modifier.height(4.dp))
                BotonCine("Ver detalles", "menu:ficha", Modifier.fillMaxWidth(), icono = AioIconos.Info) { alCerrar(); estado.abrirFicha(t) }
                BotonCine("Reproducir", "menu:reproducir", Modifier.fillMaxWidth(), icono = AioIconos.Reproducir) {
                    alCerrar(); estado.abrir(PantallaCine.Fuentes(motor.pedirFuentes(PedidoReproduccion(t))))
                }
                BotonCine("Elegir fuente", "menu:fuente", Modifier.fillMaxWidth(), icono = AioIconos.Enlace) {
                    alCerrar(); estado.abrir(PantallaCine.Fuentes(motor.pedirFuentes(PedidoReproduccion(t, elegirFuente = true))))
                }
                BotonCine(
                    if (enBiblioteca) "Quitar de tu biblioteca" else "Agregar a tu biblioteca", "menu:biblioteca", Modifier.fillMaxWidth(),
                    icono = if (enBiblioteca) AioIconos.Menos else AioIconos.Mas,
                ) { alCerrar(); motor.alternarBiblioteca(t) }
                BotonCine("Cerrar", "menu:cerrar", Modifier.fillMaxWidth()) { alCerrar() }
            }
        }
    }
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

/**
 * Texto centrado (text-align:center) que puede ocupar varias líneas en [anchoMax]: mide lo que ocupa su línea más
 * larga (como la caja que da el navegador) para que la caja quede centrada igual. En una línea, el texto normal.
 */
@Composable
internal fun TextoCentrado(t: String, estilo: androidx.compose.ui.text.TextStyle, anchoMax: Dp, modifier: Modifier = Modifier) {
    val medidor = androidx.compose.ui.text.rememberTextMeasurer()
    val d = androidx.compose.ui.platform.LocalDensity.current
    val (lineas, ancho) = androidx.compose.runtime.remember(t, estilo, anchoMax) {
        val r = medidor.measure(t, estilo, constraints = Constraints(maxWidth = with(d) { anchoMax.roundToPx() }))
        r.lineCount to (0 until r.lineCount).maxOf { r.getLineRight(it) - r.getLineLeft(it) }
    }
    val centrado = estilo.copy(textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    if (lineas <= 1) Texto(t, centrado, modifier)
    else Texto(t, centrado, modifier.width(with(d) { kotlin.math.ceil(ancho).toDp() }))
}

/** Una ventana encima de la pantalla (oscurece lo de atrás) con su propio enfoque; B la cierra. */
@Composable
internal fun DialogoCine(
    titulo: String,
    enfoqueInicial: Any,
    alCerrar: () -> Unit,
    ancho: Dp = 400.dp,
    contenido: @Composable () -> Unit,
) {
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
