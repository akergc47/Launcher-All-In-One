package com.aio.juegos

import androidx.compose.foundation.layout.Spacer
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.aio.entrada.accion
import com.aio.shell.Seccion
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.Boton
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.EaseCss
import com.aio.ui.EaseInOutCss
import com.aio.ui.FilaCss
import com.aio.ui.FondoCompartido
import com.aio.ui.ImagenPortada
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.LocalFondoCompartido
import com.aio.ui.PortadaBase
import com.aio.ui.RejillaCss
import com.aio.ui.Sombra
import com.aio.ui.Texto
import com.aio.ui.Vidrio
import com.aio.ui.absolutoCss
import com.aio.ui.clavesCss
import com.aio.ui.degradadoLinealCss
import com.aio.ui.filtroDesenfoque
import com.aio.ui.flexCss
import com.aio.ui.fondoMovilCss
import com.aio.ui.medida
import com.aio.ui.pesoCss
import com.aio.ui.sombras
import com.aio.ui.texto
import com.aio.ui.titulo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Fondo de los paneles de vidrio de la página del juego. */
private val FondoPanel = degradadoLinealCss(135f, 0f to Color(40, 46, 62).copy(alpha = 0.75f), 1f to Color(20, 24, 33).copy(alpha = 0.7f))
private val FondoSimilares = degradadoLinealCss(135f, 0f to Color(40, 46, 62).copy(alpha = 0.78f), 1f to Color(20, 24, 33).copy(alpha = 0.72f))
private val FondoAviso = degradadoLinealCss(135f, 0f to Color(40, 46, 62).copy(alpha = 0.7f), 1f to Color(20, 24, 33).copy(alpha = 0.6f))

/** Paneles, banda sonora, aviso y animación de inicio, encima de la página (con la página desenfocada detrás). */
@Composable
internal fun CapasFicha(d: FichaDatos, estado: EstadoFicha, acciones: AccionesFicha) {
    BoxWithConstraints(Modifier.absolutoCss(arriba = 0.dp, derecha = 0.dp, abajo = 0.dp, izquierda = 0.dp)) {
        val fondo = remember(d) { FondoCompartido(DpSize(maxWidth, maxHeight)) { PaginaFicha(d, estado, acciones, Modifier.fillMaxSize()) } }
        CompositionLocalProvider(LocalFondoCompartido provides FondoCompartido(DpSize(maxWidth, maxHeight), fondo.dibujar)) {
            CajaCss(Modifier.fillMaxSize()) {
                when (estado.panel) {
                    PanelFicha.Editar -> PanelCentrado(estado, 640.dp) { PanelEditar(d, estado, acciones) }
                    PanelFicha.Portadas -> PanelCentrado(estado, 680.dp) { PanelPortadas(d, estado) }
                    PanelFicha.Partidas -> PanelCentrado(estado, 620.dp) { PanelPartidas(d, estado) }
                    PanelFicha.Similares -> PanelSimilares(d, estado, acciones)
                    PanelFicha.Ninguno -> {}
                }
                if (estado.musica) BandaSonoraFicha(d, estado)
                if (estado.avisoCarpeta) AvisoCarpeta(d, estado)
                if (estado.iniciando) AnimacionInicio(d, estado)
            }
        }
    }
}

/** Velo oscuro que aparece en 0.25 s; tocarlo cierra el panel. */
@Composable
private fun Velo(alfa: Float, alTocar: () -> Unit) {
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, tween(250, easing = EaseCss)) }
    Box(
        Modifier.absolutoCss(arriba = 0.dp, derecha = 0.dp, abajo = 0.dp, izquierda = 0.dp)
            .graphicsLayer { alpha = t.value }
            .background(Color(5, 6, 10).copy(alpha = alfa))
            .clickable(remember { MutableInteractionSource() }, null, onClick = alTocar),
    )
}

/**
 * Panel de vidrio centrado (radio 24, relleno 22, separación 14) que entra subiendo y creciendo desde arriba a la
 * izquierda (sheetIn, 0.42 s).
 */
@Composable
private fun PanelCentrado(estado: EstadoFicha, ancho: Dp, contenido: @Composable () -> Unit) {
    Velo(0.55f) { estado.panel = PanelFicha.Ninguno }
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, tween(420, easing = LinearEasing)) }
    val curva = CubicBezierEasing(0.2f, 1.2f, 0.35f, 1f)
    // (max-width:92% nunca aplica: la pantalla siempre mide 1440 de diseño de ancho)
    CajaCss(Modifier.absolutoCss(arriba = 0.dp, derecha = 0.dp, abajo = 0.dp, izquierda = 0.dp), alineacion = Alignment.Center) {
        val a = ancho
        run {
            Vidrio(
                Modifier.width(a).graphicsLayer {
                    val v = t.value
                    alpha = clavesCss(v, curva, 0f to 0f, 1f to 1f).coerceIn(0f, 1f)
                    val e = clavesCss(v, curva, 0f to 0.9f, 1f to 1f)
                    scaleX = e; scaleY = e
                    translationY = clavesCss(v, curva, 0f to 24f, 1f to 0f) * density
                    transformOrigin = TransformOrigin(0.3f, 0f)
                },
                radio = 24.dp,
                fondoPropio = FondoPanel,
            ) {
                ColumnaCss(Modifier.width(a - 2.dp).padding(22.dp), separacion = 14.dp, contenido = contenido)
            }
        }
    }
}

/** Título del panel (Space Grotesk 22) y el botón de cerrar (40, fondo blanco al 8 %). */
@Composable
private fun EncabezadoPanel(titulo: String, alCerrar: () -> Unit, debajo: String? = null) {
    FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
        if (debajo == null) Texto(titulo, titulo(22.sp), sinCorte = true)
        else ColumnaCss {
            Texto(titulo, titulo(22.sp), sinCorte = true)
            Texto(debajo, texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
        }
        CajaCss(
            Modifier.medida("caja", "ib").size(40.dp).accion("cerrarPanel", 12.dp, alElegir = alCerrar)
                .clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.08f)),
            alineacion = Alignment.Center,
        ) { AioIcono(AioIconos.Cerrar, AioColores.TextoSecundario, 18.dp) }
    }
}

/** Un campo del panel Editar datos: etiqueta y caja de 42 (radio 12, fondo negro al 30 %, borde blanco al 12 %). */
@Composable
private fun Campo(etiqueta: String, valor: String, alCambiar: (String) -> Unit, modifier: Modifier) {
    ColumnaCss(modifier, separacion = 5.dp) {
        Texto(etiqueta, texto(12.sp, color = AioColores.Apagado), sinCorte = true)
        val forma = RoundedCornerShape(12.dp)
        FilaCss(
            Modifier.fillMaxWidth().height(42.dp).clip(forma).background(Color.Black.copy(alpha = 0.3f))
                .border(1.dp, Color.White.copy(alpha = 0.12f), forma).padding(1.dp).padding(horizontal = 12.dp),
        ) {
            CampoTexto(valor, valor.ifEmpty { "—" }, texto(14.sp), alCambiar, Modifier.pesoCss(1f))
        }
    }
}

@Composable
private fun PanelEditar(d: FichaDatos, estado: EstadoFicha, acciones: AccionesFicha) {
    var x by remember(d.editables) { mutableStateOf(d.editables) }
    val acento = LocalAioTema.current.acento
    EncabezadoPanel("Editar datos", { estado.panel = PanelFicha.Ninguno })
    FilaCss(Modifier.fillMaxWidth(), separacion = 12.dp, envolver = true) {
        val m = Modifier.flexCss(crecer = 1f, base = 220.dp)
        Campo("Nombre", x.nombre, { x = x.copy(nombre = it) }, m)
        Campo("Saga", x.saga, { x = x.copy(saga = it) }, m)
        Campo("Género", x.genero, { x = x.copy(genero = it) }, m)
        Campo("Lanzamiento", x.lanzamiento, { x = x.copy(lanzamiento = it) }, m)
    }
    FilaCss(Modifier.fillMaxWidth(), separacion = 12.dp, envolver = true) {
        val m = Modifier.flexCss(crecer = 1f, base = 220.dp)
        Campo("Ejecutable", x.ejecutable, { x = x.copy(ejecutable = it) }, m)
        Campo("Argumentos", x.argumentos, { x = x.copy(argumentos = it) }, m)
    }
    FilaCss(Modifier.fillMaxWidth(), separacion = 8.dp, justificar = Justificar.Fin) {
        Boton(Modifier.accion("cancelarDatos", 12.dp) { estado.panel = PanelFicha.Ninguno }) { Texto("Cancelar", texto(14.sp), sinCorte = true) }
        Boton(Modifier.accion("guardarDatos", 12.dp) { acciones.alGuardarDatos(x); estado.panel = PanelFicha.Ninguno }, fondo = acento) {
            Texto("Guardar", texto(14.sp, FontWeight.Bold), sinCorte = true)
        }
    }
}

/** Chip claro de los paneles de vidrio (fondo blanco al 10 %). */
@Composable
private fun ChipVidrio(t: String, modifier: Modifier = Modifier, elegido: Boolean = false) {
    Boton(
        modifier,
        clase = "chip",
        fondo = if (elegido) AioColores.Texto else Color.White.copy(alpha = 0.1f),
        forma = RoundedCornerShape(999.dp),
        relleno = PaddingValues(vertical = 7.dp, horizontal = 13.dp),
    ) {
        Texto(
            t,
            texto(13.sp, if (elegido) FontWeight.Bold else FontWeight.Normal, if (elegido) AioColores.Fondo else AioColores.TextoSecundario),
            sinCorte = true,
        )
    }
}

@Composable
private fun PanelPortadas(d: FichaDatos, estado: EstadoFicha) {
    EncabezadoPanel("Portadas", { estado.panel = PanelFicha.Ninguno })
    FilaCss(Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 4.dp), separacion = 16.dp) {
        d.opcionesPortada.forEachIndexed { i, o ->
            ColumnaCss(separacion = 12.dp, alinear = AlinearCss.Centro) {
                PortadaBase(
                    color = o.color,
                    enfocada = o.elegida,
                    ancho = 92.dp,
                    alto = 130.dp,
                    radio = 10.dp,
                    fondoMovil = o.degradado,
                    modifier = Modifier.accion("opcionPortada:$i", 10.dp, anillo = false) {},
                ) {
                    o.ubicacion?.let { ImagenPortada(it, Modifier.fillMaxSize()) }
                }
                Texto(o.etiqueta, texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
            }
        }
    }
    FilaCss(Modifier.fillMaxWidth(), separacion = 8.dp, envolver = true) {
        d.formatosPortada.forEach { ChipVidrio(it) }
    }
    Texto(
        "Cada portada se descarga en todos los formatos para que se vea bien en cualquier pantalla. Animadas en WebP ligero (≈ 1–3 MB).",
        texto(12.sp, color = AioColores.TextoSecundario),
    )
}

@Composable
private fun PanelPartidas(d: FichaDatos, estado: EstadoFicha) {
    val acento = LocalAioTema.current.acento
    EncabezadoPanel("Partidas guardadas", { estado.panel = PanelFicha.Ninguno })
    ColumnaCss(separacion = 8.dp) {
        if (d.partidas.isEmpty()) {
            Texto("Aún no hay respaldos de este juego.", texto(12.sp, color = AioColores.Apagado))
        }
        d.partidas.forEachIndexed { i, p ->
            FilaCss(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.Black.copy(alpha = 0.25f)).padding(vertical = 10.dp, horizontal = 12.dp),
                separacion = 12.dp,
            ) {
                AioIcono(AioIconos.Carpeta, AioColores.Texto, 18.dp)
                ColumnaCss(Modifier.pesoCss(1f)) {
                    Texto(p.titulo, texto(14.sp, FontWeight.SemiBold), lineas = 1)
                    Texto(p.detalle, texto(12.sp, color = AioColores.Apagado), lineas = 1)
                }
                ChipVidrio("Restaurar", Modifier.accion("restaurar:$i", 999.dp) {})
            }
        }
    }
    FilaCss(separacion = 8.dp) {
        Boton(Modifier.accion("respaldar", 12.dp) {}, fondo = acento) {
            AioIcono(AioIconos.Sincronizar, AioColores.Texto, 16.dp)
            Texto("Respaldar ahora", texto(14.sp, FontWeight.Bold), sinCorte = true)
        }
        Boton(Modifier.accion("carpetaPartidas", 12.dp) {}) {
            AioIcono(AioIconos.Carpeta, AioColores.Texto, 16.dp)
            Texto("Abrir carpeta de partidas", texto(14.sp), sinCorte = true)
        }
    }
}

/** Juegos similares: panel de vidrio de 470 a la derecha (16 de los bordes) que entra deslizándose (0.45 s). */
@Composable
private fun PanelSimilares(d: FichaDatos, estado: EstadoFicha, acciones: AccionesFicha) {
    Velo(0.45f) { estado.panel = PanelFicha.Ninguno }
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, tween(450, easing = LinearEasing)) }
    val curva = CubicBezierEasing(0.2f, 1.1f, 0.3f, 1f)
    Vidrio(
        Modifier.absolutoCss(derecha = 16.dp, arriba = 16.dp, abajo = 16.dp, ancho = 470.dp).graphicsLayer {
            val v = t.value
            alpha = clavesCss(v, curva, 0f to 0f, 1f to 1f).coerceIn(0f, 1f)
            translationX = clavesCss(v, curva, 0f to 60f, 1f to 0f) * density
        },
        radio = 24.dp,
        fondoPropio = FondoSimilares,
    ) {
        ColumnaCss(Modifier.fillMaxSize().padding(22.dp), separacion = 14.dp) {
            EncabezadoPanel("Juegos similares", { estado.panel = PanelFicha.Ninguno }, debajo = d.temaSimilares)
            var filtro by remember { mutableStateOf(0) }
            FilaCss(separacion = 8.dp, envolver = true) {
                listOf("Todos", "En mi biblioteca", "En mis fuentes", "En oferta").forEachIndexed { i, c ->
                    ChipVidrio(c, Modifier.accion("filtroSimilar:$i", 999.dp) { filtro = i }, elegido = filtro == i)
                }
            }
            RejillaCss(3, separacion = 14.dp) {
                d.similares.forEach { j ->
                    CajaCss(Modifier.fillMaxWidth(), alineacion = Alignment.TopCenter) {
                        PortadaJuego(
                            j.copy(minutos = 0, esApp = false),
                            TamanoPortadas.Mediana,
                            enfocada = false,
                            modifier = Modifier.accion("similar:${j.id}", 12.dp, anillo = false) { acciones.alAbrirSimilar(j) },
                            ancho = 120.dp,
                            alto = 170.dp,
                            sinDetalle = true,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Banda sonora: pantalla negra de Música que baja desde arriba (0.75 s, con rebote) y sube al volver al juego
 * (0.48 s); la música sigue sonando.
 */
@Composable
private fun BandaSonoraFicha(d: FichaDatos, estado: EstadoFicha) {
    val acento = LocalAioTema.current.acento
    val t = remember { Animatable(0f) }
    LaunchedEffect(estado.musicaSaliendo) {
        // «Transiciones entre páginas»: Completas (con rebote), Sencillas (sin rebote y más rápidas) o Ninguna
        if (!estado.musicaSaliendo) {
            t.snapTo(0f)
            when (estado.transiciones) {
                Transiciones.Completas -> t.animateTo(1f, tween(750, easing = CubicBezierEasing(0.2f, 1.15f, 0.3f, 1f)))
                Transiciones.Sencillas -> t.animateTo(1f, tween(300, easing = LinearOutSlowInEasing))
                Transiciones.Ninguna -> t.snapTo(1f)
            }
        } else {
            when (estado.transiciones) {
                Transiciones.Completas -> t.animateTo(0f, tween(480, easing = CubicBezierEasing(0.5f, 0f, 0.75f, 0f)))
                Transiciones.Sencillas -> t.animateTo(0f, tween(220, easing = FastOutLinearInEasing))
                Transiciones.Ninguna -> t.snapTo(0f)
            }
            estado.musica = false
            estado.musicaSaliendo = false
        }
    }
    val b = d.bandaSonora
    ColumnaCss(
        Modifier.absolutoCss(arriba = 0.dp, derecha = 0.dp, abajo = 0.dp, izquierda = 0.dp).zIndex(55f)
            .graphicsLayer { translationY = -(1f - t.value) * size.height }
            .sombras(0f, Sombra(Color.Black.copy(alpha = 0.6f), y = 30f, desenfoque = 60f))
            .background(Color.Black),
    ) {
        Spacer(Modifier.height(com.aio.shell.MargenSuperior))
        FilaCss(
            Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xFF5A1A1A), Color.Black)))
                .padding(start = 32.dp, end = 32.dp, top = 10.dp, bottom = 18.dp),
            separacion = 22.dp,
            alinear = AlinearCss.Fin,
        ) {
            Box(
                Modifier.size(170.dp).clip(RoundedCornerShape(8.dp))
                    .let { m -> if (b?.portada == null) m.fondoMovilCss(135f, *(b?.degradado ?: d.degradadoPortada).toTypedArray()) else m },
            ) { b?.portada?.let { ImagenPortada(it, Modifier.fillMaxSize()) } }
            ColumnaCss(separacion = 6.dp) {
                Texto("Banda sonora", texto(12.sp, FontWeight.SemiBold), sinCorte = true)
                Texto(d.nombre, titulo(44.sp), lineas = 1)
                Texto(b?.detalle ?: "", texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
            }
        }
        FilaCss(Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, bottom = 10.dp), separacion = 12.dp) {
            CajaCss(Modifier.size(52.dp).clip(CircleShape).background(AioColores.Verde), alineacion = Alignment.Center) {
                AioIcono(AioIconos.Pausa, Color.Black, 22.dp)
            }
            Boton(Modifier.accion("descargarBanda", 12.dp) {}) {
                AioIcono(AioIconos.Descargar, AioColores.Texto, 16.dp)
                Texto("Descargar", texto(14.sp), sinCorte = true)
            }
            Box(Modifier.pesoCss(1f))
            Boton(Modifier.accion("volverAlJuego", 12.dp) { estado.musicaSaliendo = true }, fondo = acento) {
                AioIcono(AioIconos.FlechaIzquierda, AioColores.Texto, 16.dp, Modifier.graphicsLayer { rotationZ = 90f })
                Texto("Volver al juego", texto(14.sp, FontWeight.Bold), sinCorte = true)
            }
        }
        ColumnaCss(Modifier.fillMaxWidth().padding(horizontal = 20.dp), separacion = 2.dp) {
            if (b == null || b.pistas.isEmpty()) {
                Texto(b?.aviso ?: "Buscando la banda sonora…", texto(14.sp, color = AioColores.Apagado), Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
            }
            b?.pistas?.forEachIndexed { i, p ->
                FilaCss(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(if (i == 0) Color.White.copy(alpha = 0.08f) else Color.Transparent)
                        .padding(vertical = 8.dp, horizontal = 12.dp),
                    separacion = 14.dp,
                ) {
                    CajaCss(Modifier.width(18.dp), alineacion = Alignment.CenterEnd) {
                        Texto("${i + 1}", texto(14.sp, color = AioColores.Apagado), sinCorte = true)
                    }
                    Texto(p.titulo, texto(14.sp, FontWeight.SemiBold, if (i == 0) AioColores.Verde else AioColores.Texto), Modifier.pesoCss(1f), lineas = 1)
                    Texto(p.duracion, texto(12.sp, color = AioColores.Apagado), sinCorte = true)
                }
            }
        }
    }
}

/** «Abriendo la carpeta del juego»: aviso de vidrio abajo al centro (toastIn 0.45 s) que se va a los 2.8 s. */
@Composable
private fun AvisoCarpeta(d: FichaDatos, estado: EstadoFicha) {
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { t.animateTo(1f, tween(450, easing = LinearEasing)) }
        delay(2800)
        estado.avisoCarpeta = false
    }
    val curva = CubicBezierEasing(0.2f, 1.3f, 0.4f, 1f)
    CajaCss(Modifier.absolutoCss(izquierda = 0.dp, derecha = 0.dp, abajo = 58.dp).zIndex(45f), alineacion = Alignment.BottomCenter) {
        Vidrio(
            Modifier.graphicsLayer {
                val v = t.value
                alpha = clavesCss(v, curva, 0f to 0f, 1f to 1f).coerceIn(0f, 1f)
                translationY = clavesCss(v, curva, 0f to 24f, 1f to 0f) * density
                val e = clavesCss(v, curva, 0f to 0.9f, 1f to 1f)
                scaleX = e; scaleY = e
            },
            radio = 18.dp,
            fondoPropio = FondoAviso,
        ) {
            FilaCss(Modifier.padding(vertical = 12.dp, horizontal = 18.dp), separacion = 12.dp) {
                AioIcono(AioIconos.Carpeta, AioColores.Naranja, 20.dp)
                ColumnaCss {
                    Texto("Abriendo la carpeta del juego", texto(14.sp, FontWeight.Bold), sinCorte = true)
                    Texto(d.carpeta, texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
                }
            }
        }
    }
}

/**
 * Animación de inicio (3.4 s): el fondo se oscurece y desenfoca, la portada viaja al centro y crece (con un brillo
 * que la cruza dos veces) y abajo el anillo de carga con «Iniciando …». Tocar la cierra.
 */
@Composable
private fun AnimacionInicio(d: FichaDatos, estado: EstadoFicha) {
    val acento = LocalAioTema.current.acento
    val ms = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        ms.animateTo(3600f, tween(3600, easing = LinearEasing))
        estado.iniciando = false
    }
    val densidad = LocalDensity.current.density
    CajaCss(
        Modifier.absolutoCss(arriba = 0.dp, derecha = 0.dp, abajo = 0.dp, izquierda = 0.dp).zIndex(60f)
            .clickable(remember { MutableInteractionSource() }, null) { estado.iniciando = false },
        alineacion = Alignment.Center,
    ) {
        // launchBg: velo y desenfoque del fondo (ease por tramo)
        val tb = (ms.value / 3400f).coerceIn(0f, 1f)
        val veloAlfa = clavesCss(tb, EaseCss, 0f to 0f, 0.15f to 0.82f, 0.85f to 0.9f, 1f to 1f)
        val desenfoque = clavesCss(tb, EaseCss, 0f to 0f, 0.15f to 10f, 1f to 10f)
        LocalFondoCompartido.current?.let { f ->
            if (desenfoque > 0.05f) Box(Modifier.absolutoCss(arriba = 0.dp, derecha = 0.dp, abajo = 0.dp, izquierda = 0.dp).graphicsLayer {
                renderEffect = filtroDesenfoque(desenfoque, densidad); clip = true
            }) { f.dibujar() }
        }
        Box(
            Modifier.absolutoCss(arriba = 0.dp, derecha = 0.dp, abajo = 0.dp, izquierda = 0.dp)
                .background(if (tb >= 1f) Color.Black else Color(5, 6, 10).copy(alpha = veloAlfa)),
        )
        ColumnaCss(separacion = 22.dp, alinear = AlinearCss.Centro) {
            val curvaPortada = CubicBezierEasing(0.2f, 0.9f, 0.25f, 1f)
            Box(
                Modifier.graphicsLayer {
                    val v = tb
                    translationX = clavesCss(v, curvaPortada, 0f to -470f, 0.35f to 0f, 1f to 0f) * density
                    translationY = clavesCss(v, curvaPortada, 0f to 90f, 0.35f to 0f, 1f to 0f) * density
                    val e = clavesCss(v, curvaPortada, 0f to 0.8f, 0.35f to 1.08f, 0.5f to 1f, 0.85f to 1.02f, 1f to 1.25f)
                    scaleX = e; scaleY = e
                    alpha = clavesCss(v, curvaPortada, 0f to 1f, 0.85f to 1f, 1f to 0f).coerceIn(0f, 1f)
                },
            ) {
                Box(
                    Modifier.sombras(
                        18f,
                        Sombra(Color.White.copy(alpha = 0.9f), extension = 3f),
                        Sombra(acento, desenfoque = 80f),
                    ),
                ) {
                    PortadaBase(
                        color = d.degradadoPortada.first().second,
                        enfocada = false,
                        ancho = 230.dp,
                        alto = 324.dp,
                        radio = 18.dp,
                        fondoMovil = if (d.portada == null) d.degradadoInicio else null,
                    ) {
                        d.portada?.let { ImagenPortada(it, Modifier.fillMaxSize()) }
                        CajaCss(Modifier.fillMaxSize().padding(10.dp), alineacion = Alignment.BottomStart) {
                            Texto(d.nombre, texto(13.sp, FontWeight.Bold, Color.White, interlineado = 15.6.sp))
                        }
                    }
                }
                // sweep: franja de luz de 60 % que cruza dos veces (1.4 s cada una, desde los 0.3 s)
                Box(Modifier.size(230.dp, 324.dp).clip(RoundedCornerShape(18.dp)).drawBehind {
                    val pasada = ((ms.value - 300f) / 1400f)
                    if (pasada in 0f..2f) {
                        val p = EaseInOutCss.transform(pasada - kotlin.math.floor(pasada))
                        val x = size.width * (-0.7f + 1.9f * p)
                        val w = size.width * 0.6f
                        drawRect(
                            degradadoLinealCss(100f, 0f to Color.Transparent, 0.5f to Color.White.copy(alpha = 0.45f), 1f to Color.Transparent),
                            topLeft = Offset(x, 0f),
                            size = Size(w, size.height),
                        )
                    }
                })
            }
            // fadeUp 0.5 s desde los 0.5 s
            val f = ((ms.value - 500f) / 500f).coerceIn(0f, 1f)
            val fv = EaseCss.transform(f)
            FilaCss(Modifier.graphicsLayer { alpha = fv; translationY = (1f - fv) * 10f * density }, separacion = 12.dp) {
                // anillo: 2.6 s desde los 0.4 s (ease), girado -90°
                val anillo = EaseCss.transform(((ms.value - 400f) / 2600f).coerceIn(0f, 1f))
                Box(Modifier.size(34.dp).medida("icon", "icono-098").drawBehind {
                    val r = 16f / 40f * size.width
                    val g = 4f / 40f * size.width
                    drawCircle(Color.White.copy(alpha = 0.15f), r, style = Stroke(g))
                    rotate(-90f) {
                        drawArc(
                            acento, 0f, 360f * anillo, false,
                            topLeft = Offset(center.x - r, center.y - r), size = Size(2 * r, 2 * r),
                            style = Stroke(g, cap = StrokeCap.Round),
                        )
                    }
                })
                ColumnaCss {
                    Texto("Iniciando ${d.nombre}…", texto(20.sp, FontWeight.ExtraBold), sinCorte = true)
                    Texto(com.aio.ui.GlifosBotones.texto(d.notaInicio, com.aio.ui.GlifosBotones.Local.current, com.aio.ui.GlifosBotones.Combinacion.current), texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
                }
            }
        }
    }
}

