package com.aio.temas

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.shell.BarraSuperior
import com.aio.shell.RejillaTresColumnas
import com.aio.shell.Seccion
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.Boton
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.FondoCompartido
import com.aio.ui.Justificar
import com.aio.ui.Kbd
import com.aio.ui.LocalAioTema
import com.aio.ui.LocalFondoCompartido
import com.aio.ui.LocalSombraTexto
import com.aio.ui.Sombra
import com.aio.ui.Texto
import com.aio.ui.Vidrio
import com.aio.ui.absolutoCss
import com.aio.ui.alinearCss
import com.aio.ui.conGrosor
import com.aio.ui.contornoCss
import com.aio.ui.degradadoLinealCss
import com.aio.ui.flexCss
import com.aio.ui.icono
import com.aio.ui.medida
import com.aio.ui.pesoCss
import com.aio.ui.radialCss
import com.aio.ui.reflejoCss
import com.aio.ui.sombraTextoCss
import com.aio.ui.sombras
import com.aio.ui.sombrasInteriores
import com.aio.ui.texto
import com.aio.ui.titulo
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.hypot

/*
 * En esta ilustración el «.glass» no lleva los brillos ::before/::after ni las luces de los lados (Vidrio con
 * capas = false), el «.chip» es de 12 px con relleno 7 × 12 y «.cov» no fija tamaño de letra (hereda 14 px).
 *
 * Editor de temas (diseno/ilustraciones/EditorTema.dc.html, 1440 × 900): a la izquierda las 7 pestañas con sus
 * opciones; a la derecha la vista previa en vivo (860 × 520) con sus elementos, que se mueven, cambian de tamaño y
 * se quitan después de mantener presionado uno. Se recorre todo con la cruceta o las flechas y se elige con A o Enter;
 * mantener B o Esc cancela.
 */

private val ColorPanel = Color(0xFF11151D)
private val BlancoChip = Color(0xFFF2F4F8)
private val TextoOscuro = Color(0xFF0B0D12)

/** Teclas del teclado (flechas en cruz, relleno) para la pista de abajo cuando se usa el teclado. */
private val IconoFlechas: ImageVector by lazy {
    icono("?") { trazo("M12 2l4 5H8zM12 22l-4-5h8zM2 12l5-4v8zM22 12l-5 4V8z", relleno = true, linea = false) }
}

/** Corazón de «Lista de deseos» (relleno y trazo rosa). */
private val IconoCorazonDeseos: ImageVector by lazy {
    icono("?") { trazo("M12 21s-7-4.5-9.5-9A5.5 5.5 0 0 1 12 6a5.5 5.5 0 0 1 9.5 6c-2.5 4.5-9.5 9-9.5 9z", relleno = true, linea = true) }
}

@Composable
fun EditorTema(
    estado: EstadoEditorTema,
    modifier: Modifier = Modifier,
    nombre: String = "Aurora (mi versión)",
    seccion: Seccion = Seccion.Juegos,
    alCambiarTema: () -> Unit = {},
    alGuardarComoNuevo: (PersonalizacionTema) -> Unit = {},
) {
    val alcance = rememberCoroutineScope()
    var cancelacion by remember { mutableStateOf<Job?>(null) }
    val foco = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { foco.requestFocus() } }
    ColumnaCss(
        modifier.fillMaxSize().background(AioColores.Fondo).onPreviewKeyEvent { ev ->
            val abajo = ev.type == KeyEventType.KeyDown
            val arriba = ev.type == KeyEventType.KeyUp
            val tecla = ev.key
            val esB = tecla == Key.Escape || tecla == Key.Backspace
            if (esB) {
                // mantener B (Esc) 700 ms: cancelar
                if (abajo && cancelacion == null) cancelacion = alcance.launch { delay(700); estado.cancelar() }
                if (arriba) { cancelacion?.cancel(); cancelacion = null }
                estado.conControl = false
                return@onPreviewKeyEvent true
            }
            if (!abajo) return@onPreviewKeyEvent false
            val dir = when (tecla) {
                Key.DirectionUp -> 0 to -1; Key.DirectionDown -> 0 to 1
                Key.DirectionLeft -> -1 to 0; Key.DirectionRight -> 1 to 0
                else -> null
            }
            when {
                dir != null -> {
                    estado.conControl = false
                    if (estado.editando && estado.tomado.isNotEmpty()) estado.empujar(estado.tomado, dir.first * 10, dir.second * 10)
                    else estado.mover(if (dir.first + dir.second < 0) -1 else 1)
                    true
                }
                tecla == Key.Enter || tecla == Key.Spacebar || tecla == Key.NumPadEnter -> { estado.conControl = false; estado.activar(); true }
                else -> false
            }
        }.focusRequester(foco).focusable(),
    ) {
        BarraSuperior(seccion)
        FilaCss(Modifier.pesoCss().fillMaxWidth(), alinear = AlinearCss.Estirar) {
            PanelOpciones(estado, nombre, alCambiarTema)
            ColumnaCss(
                Modifier.pesoCss().fillMaxHeight().padding(vertical = 20.dp, horizontal = 26.dp),
                separacion = 12.dp,
                alinear = AlinearCss.Centro,
            ) {
                EncabezadoVista(estado)
                BotonesHistorial(estado)
                VistaPrevia(estado)
                PieEditor(estado, alGuardarComoNuevo)
            }
        }
    }
}

// ───────────────────────────── Panel de opciones ─────────────────────────────

@Composable
private fun PanelOpciones(estado: EstadoEditorTema, nombre: String, alCambiarTema: () -> Unit) {
    // aside: flex 0 0 470; padding 18 22; gap 14; borde derecho 1 #232A39; se desplaza si no cabe
    ColumnaCss(
        Modifier.flexCss(encoger = 0f, base = 470.dp).width(470.dp).fillMaxHeight().background(ColorPanel)
            .drawBehind { drawRect(AioColores.BordeTarjeta, Offset(size.width - 1f, 0f), Size(1f, size.height)) }
            .padding(end = 1.dp).verticalScroll(rememberScrollState()).padding(vertical = 18.dp, horizontal = 22.dp),
        separacion = 14.dp,
    ) {
        FilaCss(justificar = Justificar.Entre) {
            ColumnaCss {
                Texto("Editando", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
                Texto(nombre, titulo(22.sp), sinCorte = true)
            }
            Boton(Modifier.clickable(remember { MutableInteractionSource() }, null, onClick = alCambiarTema), relleno = PaddingValues(vertical = 8.dp, horizontal = 12.dp)) {
                AioIcono(AioIconos.Capas, AioColores.Texto, 16.dp)
                Texto("Cambiar tema", texto(14.sp), sinCorte = true)
            }
        }
        FilaCss(separacion = 6.dp, envolver = true) {
            OpcionesEditor.Pestanas.forEachIndexed { i, t ->
                ChipEditor(t, i == estado.pestana, estado.enfocado("pestana:$i")) { estado.elegirPestana(i) }
            }
        }
        val p = estado.actual
        ColumnaCss(separacion = 14.dp) {
            when (estado.pestana) {
                0 -> {
                    GrupoChips(estado, "tamano", "Tamaño de portadas", OpcionesEditor.Tamanos.map { it.first })
                    GrupoChips(estado, "redondeo", "Redondeo de esquinas", OpcionesEditor.Redondeos.map { it.first })
                    GrupoChips(estado, "forma", "Forma de portadas", OpcionesEditor.Formas)
                    GrupoChips(estado, "tipoPortada", "Tipo de portada", OpcionesEditor.TiposPortada, "El GIF se reproduce solo en la portada enfocada, para ahorrar batería y GPU.")
                    GrupoChips(estado, "espacio", "Espacio entre portadas", OpcionesEditor.Espacios, "Reacomoda las portadas en fila con ese espacio.")
                    GrupoChips(estado, "sombra", "Sombra de portadas", OpcionesEditor.Sombras)
                    GrupoChips(estado, "grosor", "Grosor del borde de enfoque", OpcionesEditor.Grosores)
                }
                1 -> {
                    GrupoChips(estado, "fondo", "Fondo", OpcionesEditor.Fondos)
                    GrupoChips(estado, "tipoFondo", "Fondo animado", OpcionesEditor.TiposFondo)
                    GrupoChips(estado, "oscuridad", "Oscuridad del fondo", OpcionesEditor.Oscuridades)
                    BotonCargar("Cargar mi GIF o imagen de fondo")
                }
                2 -> {
                    GrupoChips(estado, "animacion", "Animación al pulsar Jugar", OpcionesEditor.AnimacionesJugar)
                    GrupoChips(estado, "movimiento", "Movimiento de portadas", OpcionesEditor.MovimientosPortada, "Se aplica a la portada enfocada. Si usas GIF, el GIF tiene prioridad.")
                    GrupoChips(estado, "velocidad", "Velocidad de animaciones", OpcionesEditor.Velocidades)
                }
                3 -> {
                    GrupoChips(estado, "tamanoTexto", "Tamaño del texto", OpcionesEditor.TamanosTexto)
                    GrupoChips(estado, "nombres", "Nombres en las portadas", OpcionesEditor.Nombres)
                }
                4 -> {
                    GrupoChips(estado, "sonido", "Sonido al navegar", OpcionesEditor.SonidosNavegar)
                    BotonCargar("Cargar mi sonido (.wav, .ogg)")
                }
                5 -> {
                    GrupoColores(estado, "colorEnfoque", "Color de enfoque", OpcionesEditor.ColoresEnfoque, p.colorEnfoque)
                    GrupoColores(estado, "colorBoton", "Color de botones", OpcionesEditor.ColoresBoton, p.colorBoton)
                    GrupoColores(estado, "colorBarra", "Barra de navegación", OpcionesEditor.ColoresBarra, p.colorBarra)
                }
                else -> {
                    GrupoChips(
                        estado, "agregar", "Agregar a la vista previa", OpcionesEditor.Agregables.map { it.second },
                        "Después mantén presionado cualquier elemento de la vista previa para moverlo o quitarlo.",
                    )
                    GrupoChips(
                        estado, "eliminados", "Eliminados (toca para regresar)", p.eliminados.map { "+ " + estado.nombreDe(it) },
                        if (p.eliminados.isNotEmpty()) "${p.eliminados.size} eliminado(s). Tócalo para regresarlo a la vista previa." else "No hay elementos eliminados.",
                    )
                }
            }
        }
    }
}

/**
 * «.chip» del editor (en esta ilustración: 12 px, relleno 7 × 12): elegido en blanco con letra 800; si tiene el
 * enfoque, contorno blanco de 3 a 2 px.
 */
@Composable
private fun ChipEditor(
    etiqueta: String,
    elegido: Boolean,
    enfocado: Boolean,
    chico: Boolean = false,
    alElegir: () -> Unit,
) {
    Boton(
        Modifier
            .let { if (enfocado) it.contornoCss(3.dp, Color.White, 999.dp, 2.dp) else it }
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = alElegir),
        fondo = if (elegido) BlancoChip else AioColores.Boton,
        forma = RoundedCornerShape(999.dp),
        relleno = if (chico) PaddingValues(vertical = 5.dp, horizontal = 12.dp) else PaddingValues(vertical = 7.dp, horizontal = 12.dp),
        clase = "chip",
    ) {
        Texto(
            etiqueta,
            texto(12.sp, if (elegido) FontWeight.ExtraBold else FontWeight.Medium, if (elegido) TextoOscuro else AioColores.TextoSecundario),
            sinCorte = true,
        )
    }
}

/** Un grupo de opciones: nombre (12 px negritas #C9D0DD), chips que se parten en renglones y una nota opcional. */
@Composable
private fun GrupoChips(estado: EstadoEditorTema, grupo: String, nombre: String, opciones: List<String>, nota: String? = null) {
    val elegida = estado.actual.elegidaDe(grupo)
    ColumnaCss(separacion = 8.dp) {
        Texto(nombre, texto(12.sp, FontWeight.Bold, AioColores.TextoSecundario))
        FilaCss(separacion = 6.dp, envolver = true) {
            opciones.forEachIndexed { i, o ->
                ChipEditor(o, i == elegida, estado.enfocado("$grupo:$i")) { estado.elegirOpcion(grupo, i) }
            }
        }
        if (nota != null) Texto(nota, texto(12.sp, color = AioColores.Apagado))
    }
}

/** Muestras de color de 30 px: la elegida con doble anillo (oscuro de 3 y blanco de 5). */
@Composable
private fun GrupoColores(estado: EstadoEditorTema, grupo: String, nombre: String, colores: List<Color>, elegida: Int) {
    ColumnaCss(separacion = 8.dp) {
        Texto(nombre, texto(12.sp, FontWeight.Bold, AioColores.TextoSecundario))
        FilaCss(separacion = 8.dp) {
            colores.forEachIndexed { i, c ->
                val enfocado = estado.enfocado("$grupo:$i")
                var m = Modifier.size(30.dp)
                if (enfocado) m = m.contornoCss(3.dp, Color.White, 15.dp, 3.dp)
                m = if (i == elegida) m.sombras(15f, Sombra(TextoOscuro, extension = 3f), Sombra(Color.White, extension = 5f)) else m
                m = m.clickable(remember { MutableInteractionSource() }, null) { estado.elegirOpcion(grupo, i) }.clip(CircleShape)
                m = if (c == Color.Transparent) m.drawBehind {
                    // repeating-conic-gradient(#333 0 25%, #555 0 50%) en cuadros de 10 px
                    val t = 10.dp.toPx(); val h = t / 2f
                    var y = 0f
                    while (y < size.height) {
                        var x = 0f
                        while (x < size.width) {
                            drawRect(Color(0xFF555555), Offset(x, y), Size(t, t))
                            drawRect(Color(0xFF333333), Offset(x + h, y), Size(h, h))
                            drawRect(Color(0xFF333333), Offset(x, y + h), Size(h, h))
                            x += t
                        }
                        y += t
                    }
                } else m.background(c)
                if (i != elegida) m = m.sombrasInteriores(15f, Sombra(Color.White.copy(alpha = 0.2f), extension = 1f, interior = true))
                Box(m)
            }
        }
    }
}

/** «.btn» chico (padding 7 12, 12 px) con el ícono de subir, al inicio de la columna. */
@Composable
private fun BotonCargar(texto: String) {
    // align-self: flex-start
    Boton(Modifier.alinearCss(AlinearCss.Inicio), relleno = PaddingValues(vertical = 7.dp, horizontal = 12.dp)) {
        AioIcono(AioIconos.Subir, AioColores.Texto, 15.dp)
        Texto(texto, texto(12.sp), sinCorte = true)
    }
}

// ───────────────────────────── Encabezado, historial y pie ─────────────────────────────

@Composable
private fun EncabezadoVista(estado: EstadoEditorTema) {
    FilaCss(Modifier.width(OpcionesEditor.AnchoVista.dp), justificar = Justificar.Entre) {
        FilaCss(separacion = 12.dp) {
            Texto("Vista previa en vivo", texto(14.sp, FontWeight.Bold), sinCorte = true)
            FilaCss(Modifier.clip(RoundedCornerShape(999.dp)).background(AioColores.Tarjeta).padding(3.dp), separacion = 4.dp) {
                listOf("Juegos", "Inicio").forEachIndexed { i, t ->
                    ChipEditor(t, estado.vista == i, enfocado = false, chico = true) { estado.vista = i }
                }
            }
        }
        Texto(estado.ayuda, texto(12.sp, color = AioColores.Apagado), sinCorte = true)
    }
}

@Composable
private fun BotonesHistorial(estado: EstadoEditorTema) {
    val acento = LocalAioTema.current.acento
    FilaCss(separacion = 10.dp, justificar = Justificar.Centro) {
        BotonCuadrado(AioIconos.Deshacer, AioColores.TextoSecundario, AioColores.Boton, estado.enfocado("deshacer"), if (estado.puedeDeshacer) 1f else 0.35f) { estado.deshacer() }
        BotonCuadrado(AioIconos.Rehacer, AioColores.TextoSecundario, AioColores.Boton, estado.enfocado("rehacer"), if (estado.puedeRehacer) 1f else 0.35f) { estado.rehacerCambio() }
        BotonCuadrado(conGrosor(AioIconos.i086, 2.6f), Color.White, acento, estado.enfocado("aplicar"), 1f) { estado.guardar() }
    }
}

/** «.ib» de 40 × 40, radio 12, con fondo. */
@Composable
private fun BotonCuadrado(icono: ImageVector, color: Color, fondo: Color, enfocado: Boolean, opacidad: Float, alElegir: () -> Unit) {
    var m = Modifier.size(40.dp).graphicsLayer { alpha = opacidad }
    if (enfocado) m = m.contornoCss(3.dp, Color.White, 12.dp, 2.dp)
    CajaCss(
        m.medida("caja", "ib").clickable(remember { MutableInteractionSource() }, null, onClick = alElegir).clip(RoundedCornerShape(12.dp)).background(fondo),
        alineacion = Alignment.Center,
    ) { AioIcono(icono, color, 20.dp) }
}

@Composable
private fun PieEditor(estado: EstadoEditorTema, alGuardarComoNuevo: (PersonalizacionTema) -> Unit) {
    val acento = LocalAioTema.current.acento
    FilaCss(Modifier.width(OpcionesEditor.AnchoVista.dp), separacion = 10.dp, justificar = Justificar.Entre) {
        FilaCss(separacion = 12.dp, envolver = true) {
            val gris = AioColores.Apagado
            FilaCss(separacion = 6.dp) {
                if (estado.conControl) {
                    AioIcono(AioIconos.i087, gris, 16.dp)
                    Texto("Cruceta o palanca: moverse", texto(12.sp, color = gris), sinCorte = true)
                } else {
                    AioIcono(IconoFlechas, gris, 16.dp)
                    Texto("Flechas del teclado: moverse", texto(12.sp, color = gris), sinCorte = true)
                }
            }
            FilaCss(separacion = 6.dp) {
                Kbd(if (estado.conControl) "A" else "Enter")
                Texto("Elegir", texto(12.sp, color = gris), sinCorte = true)
            }
        }
        FilaCss(separacion = 10.dp) {
            BotonPie("Restablecer", estado.enfocado("restablecer"), AioColores.Boton) { estado.restablecer() }
            BotonPie("Guardar como tema nuevo", estado.enfocado("nuevo"), AioColores.Boton) { alGuardarComoNuevo(estado.actual) }
            Boton(
                Modifier.focoPie(estado.enfocado("cancelar")).clickable(remember { MutableInteractionSource() }, null) { estado.cancelar() },
                fondo = Color(0xFF3A1F24),
            ) {
                // «Cancelar <span class="sm mut">· mantén B</span>»: dos piezas del botón (inline-flex con gap 8)
                Texto("Cancelar", texto(14.sp), sinCorte = true)
                Texto("· " + if (estado.conControl) "mantén B" else "mantén Esc", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
            }
            BotonPie("Guardar", estado.enfocado("guardar"), acento, FontWeight.ExtraBold) { estado.guardar() }
        }
    }
}

private fun Modifier.focoPie(enfocado: Boolean) = if (enfocado) this.contornoCss(3.dp, Color.White, 12.dp, 2.dp) else this

@Composable
private fun BotonPie(t: String, enfocado: Boolean, fondo: Color, peso: FontWeight = FontWeight.Normal, alElegir: () -> Unit) {
    Boton(Modifier.focoPie(enfocado).clickable(remember { MutableInteractionSource() }, null, onClick = alElegir), fondo = fondo) {
        Texto(t, texto(14.sp, peso), sinCorte = true)
    }
}

// ───────────────────────────── Vista previa ─────────────────────────────

/** Fondo de la vista previa: el del tema (arte, difuminado o liso) y la oscuridad encima. */
private fun Modifier.fondoVista(p: PersonalizacionTema): Modifier = this.drawBehind {
    when (p.fondo) {
        0 -> drawRect(degradadoLinealCss(135f, 0f to Color(0xFF1D3A7A), 0.6f to Color(0xFF3D2E7A), 1f to Color(0xFF0B0D12)))
        1 -> {
            // las paradas son transparentes: debajo se ve el fondo de la página
            drawRect(AioColores.Fondo)
            radialCss(size.width * 1.2f, size.height * 0.9f, Offset(size.width * 0.2f, size.height * 0.1f),
                0f to Color(80, 110, 200).copy(alpha = 0.55f), 0.5f to Color(61, 46, 122).copy(alpha = 0.35f), 1f to Color(0xFF0B0D12))
        }
        else -> drawRect(Color(0xFF10131A))
    }
    val a = OpcionesEditor.OscuridadAlfa[p.oscuridad]
    if (a > 0f) drawRect(Color.Black.copy(alpha = a))
}

@Composable
private fun VistaPrevia(estado: EstadoEditorTema) {
    val p = estado.actual
    val densidad = LocalDensity.current
    var posicion by remember { mutableStateOf(DpOffset.Zero) }
    val forma = RoundedCornerShape(20.dp)
    // Lo que el vidrio desenfoca detrás de sí: el fondo de la vista previa y las portadas (en coordenadas de la raíz).
    BoxWithConstraints(Modifier.size(OpcionesEditor.AnchoVista.dp, OpcionesEditor.AltoVista.dp)) {
        val fondoVidrio = remember(p, posicion) {
            FondoCompartido(DpSize(posicion.x + OpcionesEditor.AnchoVista.dp, posicion.y + OpcionesEditor.AltoVista.dp)) {
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.offset(posicion.x, posicion.y).size(OpcionesEditor.AnchoVista.dp, OpcionesEditor.AltoVista.dp).clip(forma).fondoVista(p)) {
                        for (e in p.elementos) if (e.tipo == TipoElemento.Portada) {
                            val (w, h) = medidaElemento(e, p)
                            Box(
                                Modifier.offset(e.x.dp, e.y.dp).size(w.dp, h.dp)
                                    .clip(RoundedCornerShape(OpcionesEditor.Redondeos[p.redondeo].second.dp))
                                    .background(OpcionesEditor.ColoresPortadas[e.n]),
                            )
                        }
                    }
                }
            }
        }
        CompositionLocalProvider(LocalFondoCompartido provides fondoVidrio) {
            CajaCss(
                Modifier.fillMaxSize()
                    .onGloballyPositioned { c -> with(densidad) { c.positionInRoot().let { posicion = DpOffset(it.x.toDp(), it.y.toDp()) } } }
                    .clip(forma).fondoVista(p),
            ) {
                BarraVista(estado)
                // cuadrícula de edición (y tocar el fondo sale de la edición)
                Box(
                    Modifier.absolutoCss(arriba = 52.dp, derecha = 0.dp, abajo = 0.dp, izquierda = 0.dp)
                        .let { if (estado.editando) it.cuadriculaEdicion() else it }
                        .pointerInput(estado.editando) {
                            if (estado.editando) awaitEachGesture { awaitFirstDown(); estado.salirDeEdicion() }
                        },
                )
                // en el orden de la ilustración: portadas, textos, botones, deseos, amigos, relojes, seguir viendo,
                // última canción, calendarios y recientes
                val orden = listOf(
                    TipoElemento.Portada, TipoElemento.Texto, TipoElemento.Boton, TipoElemento.Deseos, TipoElemento.Amigos,
                    TipoElemento.Reloj, TipoElemento.SeguirViendo, TipoElemento.UltimaCancion, TipoElemento.Calendario, TipoElemento.Recientes,
                )
                for (t in orden) {
                    p.elementos.forEachIndexed { idx, e -> if (e.tipo == t) ElementoEnVista(estado, e, idx) }
                }
                AvisoSonido(estado)
                Lanzamiento(estado)
            }
        }
    }
}

/** outline: 2px dashed rgba(255,255,255,.55) a −10 y líneas de cuadrícula de 1 px cada 20 px al 8 %. */
private fun Modifier.cuadriculaEdicion(): Modifier = this
    .drawBehind {
        val paso = 20.dp.toPx()
        val l = Color.White.copy(alpha = 0.08f)
        var y = 0f
        while (y < size.height) { drawRect(l, Offset(0f, y), Size(size.width, 1f)); y += paso }
        var x = 0f
        while (x < size.width) { drawRect(l, Offset(x, 0f), Size(1f, size.height)); x += paso }
    }
    .contornoCss(2.dp, Color.White.copy(alpha = 0.55f), 0.dp, (-10).dp, punteado = true)

/** La barra de la vista previa: 52 de alto, rejilla 1fr auto 1fr con 10 de separación y relleno 0 18. */
@Composable
private fun BarraVista(estado: EstadoEditorTema) {
    val p = estado.actual
    val colorBoton = OpcionesEditor.ColoresBoton[p.colorBoton]
    RejillaTresColumnas(
        Modifier.absolutoCss(arriba = 0.dp, derecha = 0.dp, izquierda = 0.dp, alto = 52.dp).background(OpcionesEditor.ColoresBarra[p.colorBarra])
            .padding(horizontal = 18.dp),
        separacion = 10.dp,
        altoFijo = 52.dp,
        izquierda = {
            CajaCss(Modifier.size(26.dp).clip(RoundedCornerShape(8.dp)).background(colorBoton), alineacion = Alignment.Center) {
                Texto("AIO", texto(10.sp, FontWeight.ExtraBold), sinCorte = true)
            }
        },
        centro = {
            FilaCss(separacion = 10.dp) {
                Boton(fondo = colorBoton, forma = RoundedCornerShape(999.dp), relleno = PaddingValues(vertical = 6.dp, horizontal = 14.dp)) {
                    if (estado.vista == 0) AioIcono(AioIconos.Juegos, AioColores.Texto, 15.dp) else AioIcono(AioIconos.Inicio, AioColores.Texto, 16.dp)
                    Texto(if (estado.vista == 0) "Juegos" else "Inicio", texto(13.sp), sinCorte = true)
                }
                AioIcono(AioIconos.Musica, AioColores.Texto, 18.dp)
                AioIcono(AioIconos.Cine, AioColores.Texto, 18.dp)
                AioIcono(AioIconos.Tv, AioColores.Texto, 18.dp)
            }
        },
        derecha = { Texto("7:24 p. m.", texto(12.sp), sinCorte = true) },
    )
}

/** Ángulo del temblor de edición (wig: ±0.5° en 0.6 s, ida y vuelta, desfasado por elemento). */
@Composable
private fun temblor(idx: Int, activo: Boolean): Float {
    if (!activo) return 0f
    val t = rememberInfiniteTransition(label = "temblor")
    val v = t.animateFloat(
        -0.5f, 0.5f,
        infiniteRepeatable(
            tween(600, easing = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)),
            RepeatMode.Reverse,
            // animation-delay negativo: ya va avanzado
            initialStartOffset = androidx.compose.animation.core.StartOffset((idx % 4) * 70, androidx.compose.animation.core.StartOffsetType.FastForward),
        ),
        label = "angulo",
    )
    // los impares van al revés (alternate-reverse)
    return if (idx % 2 == 1) -v.value else v.value
}

@Composable
private fun ElementoEnVista(estado: EstadoEditorTema, e: ElementoVista, idx: Int) {
    val p = estado.actual
    val (w, h) = medidaElemento(e, p)
    val radio = when (e.tipo) {
        TipoElemento.Portada -> OpcionesEditor.Redondeos[p.redondeo].second
        TipoElemento.Texto -> 8
        TipoElemento.Boton, TipoElemento.Recientes -> 12
        TipoElemento.Deseos -> w / 2
        else -> 16
    }
    val enfocado = estado.enfocado("elemento:${e.id}")
    val tomado = estado.tomado == e.id
    val angulo = temblor(idx, estado.editando && estado.quitando != e.id)
    // quitar (delOut .32 s) y regresar (addIn .32 s)
    val escala = remember(e.id) { Animatable(1f) }
    val alfa = remember(e.id) { Animatable(1f) }
    LaunchedEffect(estado.quitando == e.id) {
        if (estado.quitando == e.id) {
            val salida = CubicBezierEasing(0f, 0f, 0.58f, 1f)
            launch { alfa.snapTo(1f); delay(112); alfa.animateTo(0f, tween(208, easing = salida)) }
            escala.animateTo(1.1f, tween(112, easing = salida))
            escala.animateTo(0.2f, tween(208, easing = salida))
            estado.terminarDeQuitar(e.id)
        }
    }
    LaunchedEffect(estado.regresando == e.id) {
        if (estado.regresando == e.id) {
            escala.snapTo(0.5f); alfa.snapTo(0f)
            launch { alfa.animateTo(1f, tween(320, easing = CubicBezierEasing(0.2f, 1.3f, 0.4f, 1f))) }
            escala.animateTo(1f, tween(320, easing = CubicBezierEasing(0.2f, 1.3f, 0.4f, 1f)))
            delay(30)
            if (estado.regresando == e.id) estado.regresando = ""
        }
    }
    val densidad = LocalDensity.current
    var contorno = Modifier.absolutoCss(izquierda = e.x.dp, arriba = e.y.dp, ancho = w.dp, alto = h.dp)
        .graphicsLayer { rotationZ = angulo; scaleX = escala.value; scaleY = escala.value; alpha = alfa.value }
    if (tomado) contorno = contorno.contornoCss(3.dp, OpcionesEditor.ColoresEnfoque[p.colorEnfoque], radio.dp, 3.dp, punteado = true)
    else if (enfocado) contorno = contorno.contornoCss(3.dp, Color.White, radio.dp, 3.dp)
    contorno = contorno.pointerInput(e.id, estado.editando) {
        awaitEachGesture {
            val abajo = awaitFirstDown(requireUnconsumed = false)
            if (!estado.editando) {
                // mantener presionado 450 ms (sin moverse más de 8) entra al modo edición
                var movido = 0f
                val soltado = withTimeoutOrNull(450) {
                    while (true) {
                        val ev = awaitPointerEvent()
                        val c = ev.changes.firstOrNull { it.id == abajo.id } ?: break
                        movido += c.positionChange().let { kotlin.math.abs(it.x) + kotlin.math.abs(it.y) } / density
                        if (!c.pressed || movido > 8f) break
                    }
                    true
                }
                if (soltado == null) estado.editando = true
                return@awaitEachGesture
            }
            // en edición: arrastrar (a una cuadrícula de 10 px) desde donde está ahora
            val antes = estado.fotoActual()
            val ahora = estado.actual.elementos.find { it.id == e.id } ?: return@awaitEachGesture
            val x0 = ahora.x
            val y0 = ahora.y
            var dx = 0f
            var dy = 0f
            var seMovio = false
            while (true) {
                val ev = awaitPointerEvent()
                val c = ev.changes.firstOrNull { it.id == abajo.id } ?: break
                if (!c.pressed) break
                val d = c.positionChange()
                dx += d.x / density; dy += d.y / density
                if (!seMovio && kotlin.math.abs(dx) + kotlin.math.abs(dy) < 3f) continue
                seMovio = true
                c.consume()
                estado.arrastrar(e.id, x0, y0, dx, dy)
            }
            if (seMovio) estado.anotarArrastre(antes)
        }
    }
    CajaCss(contorno) {
        ContenidoElemento(estado, e, w, h, radio)
        if (estado.editando) {
            // botón de tamaño (arriba a la derecha) y de quitar (arriba a la izquierda)
            BotonTamano(estado, e, w, h, densidad.density)
            BotonQuitar { estado.quitar(e.id) }
        }
    }
}

@Composable
private fun BotonQuitar(alElegir: () -> Unit) {
    CajaCss(
        Modifier.absolutoCss(arriba = (-9).dp, izquierda = (-9).dp, ancho = 24.dp, alto = 24.dp)
            .sombras(12f, Sombra(Color.Black.copy(alpha = 0.45f), 0f, 2f, 6f))
            .clip(CircleShape).background(AioColores.Rojo).border(2.dp, Color.White, CircleShape)
            .clickable(remember { MutableInteractionSource() }, null, onClick = alElegir),
        alineacion = Alignment.Center,
    ) { AioIcono(conGrosor(AioIconos.Menos, 3.5f), Color.White, 12.dp) }
}

@Composable
private fun BotonTamano(estado: EstadoEditorTema, e: ElementoVista, w: Int, h: Int, densidad: Float) {
    var origen by remember { mutableStateOf(Offset.Zero) }
    CajaCss(
        Modifier.absolutoCss(arriba = (-9).dp, derecha = (-9).dp, ancho = 24.dp, alto = 24.dp)
            .sombras(12f, Sombra(Color.Black.copy(alpha = 0.45f), 0f, 2f, 6f))
            .clip(CircleShape).background(Color.White).border(1.dp, Color.Black.copy(alpha = 0.3f), CircleShape)
            .onGloballyPositioned { origen = it.positionInRoot() }
            .pointerInput(e.id) {
                awaitEachGesture {
                    val abajo = awaitFirstDown()
                    abajo.consume()
                    // centro del elemento en la raíz: el botón empieza en (w − 15, −9) del elemento
                    val actual = estado.actual.elementos.find { it.id == e.id } ?: e
                    val (wa, ha) = medidaElemento(actual, estado.actual)
                    val centro = origen + Offset((15f - wa / 2f) * densidad, (9f + ha / 2f) * densidad)
                    val inicio = origen + abajo.position
                    val d0 = hypot(inicio.x - centro.x, inicio.y - centro.y)
                    val antes = estado.fotoActual()
                    val s0 = actual.escala
                    var movio = false
                    while (true) {
                        val ev = awaitPointerEvent()
                        val c = ev.changes.firstOrNull { it.id == abajo.id } ?: break
                        if (!c.pressed) break
                        c.consume()
                        val pos = origen + c.position
                        movio = true
                        val proporcion = if (d0 > 4f) hypot(pos.x - centro.x, pos.y - centro.y) / d0 else 1f
                        estado.escalar(e.id, s0, proporcion)
                    }
                    if (movio) estado.anotarArrastre(antes)
                }
            },
        alineacion = Alignment.Center,
    ) { AioIcono(conGrosor(AioIconos.Expandir, 2.6f), TextoOscuro, 12.dp) }
}

/** Lo de adentro de cada elemento (sin su posición ni sus botones de edición). */
@Composable
private fun ContenidoElemento(estado: EstadoEditorTema, e: ElementoVista, w: Int, h: Int, radio: Int) {
    val p = estado.actual
    val tc = estado.colorTextoDe(e)
    val s = e.escala
    val sombraTexto = sombraTextoCss(Color.Black.copy(alpha = 0.6f), 0f, 1f, 3f)
    val lleno = Modifier.absolutoCss(arriba = 0.dp, derecha = 0.dp, abajo = 0.dp, izquierda = 0.dp)
    when (e.tipo) {
        TipoElemento.Portada -> PortadaVista(estado, e, radio, tc)
        TipoElemento.Texto -> {
            val tam = redondearJs((if (e.grande) OpcionesEditor.TextoTitulo[p.tamanoTexto] else (if (e.tamanoLetra > 0) e.tamanoLetra else 14)) * s)
            CompositionLocalProvider(LocalSombraTexto provides sombraTexto) {
                CajaCss(lleno, alineacion = Alignment.CenterStart) {
                    Texto(e.texto, texto(tam.sp, if (e.grande) FontWeight.ExtraBold else FontWeight.Medium, tc), sinCorte = true)
                }
            }
        }
        TipoElemento.Boton -> {
            CajaCss(
                lleno.medida("caja", "btn").clickable(remember { MutableInteractionSource() }, null) { estado.probarBoton(e) }
                    .clip(RoundedCornerShape(12.dp)).background(OpcionesEditor.ColoresBoton[p.colorBoton]),
                alineacion = Alignment.Center,
            ) {
                val tam = redondearJs(14 * s)
                Texto(e.texto, texto(tam.sp, FontWeight.ExtraBold, tc, interlineado = tam.sp), sinCorte = true)
            }
        }
        TipoElemento.Recientes -> {
            ColumnaCss(lleno, separacion = 6.dp) {
                Texto("Jugados hace poco", texto(12.sp, FontWeight.Bold, tc), sinCorte = true)
                Box(Modifier.pesoCss().fillMaxWidth().clip(RoundedCornerShape(10.dp)).drawBehind {
                    val n = OpcionesEditor.Franja.size
                    OpcionesEditor.Franja.forEachIndexed { i, c ->
                        val x0 = size.width * i / n
                        drawRect(c, Offset(x0, 0f), Size(size.width * (i + 1) / n - x0, size.height))
                    }
                })
            }
        }
        TipoElemento.SeguirViendo, TipoElemento.UltimaCancion -> TarjetaReciente(e, tc, s, lleno)
        TipoElemento.Deseos -> {
            Vidrio(lleno, radio = (w / 2f).dp) {
                ColumnaCss(Modifier.fillMaxSize(), separacion = 1.dp, alinear = AlinearCss.Centro, justificar = Justificar.Centro) {
                    AioIcono(IconoCorazonDeseos, Color(0xFFFF4D6D), 20.dp)
                    Texto("12", texto(12.sp, FontWeight.Bold, tc), sinCorte = true)
                }
            }
        }
        TipoElemento.Amigos -> {
            val tam = redondearJs(12 * s)
            Vidrio(lleno, radio = 16.dp, capas = false) {
                ColumnaCss(Modifier.fillMaxSize().padding(vertical = 9.dp, horizontal = 12.dp), separacion = 4.dp, justificar = Justificar.Centro) {
                    Texto("Amigos conectados", texto(tam.sp, FontWeight.Bold, tc), sinCorte = true)
                    for ((t, c) in listOf("Ana · jugando Celeste" to AioColores.Verde, "Luis · en línea" to AioColores.Verde, "Mario · desconectado" to Color(0xFF6B7280))) {
                        FilaCss(separacion = 8.dp) {
                            Box(Modifier.flexCss(encoger = 0f).size(8.dp).clip(CircleShape).background(c))
                            Texto(t, texto(tam.sp, color = tc), sinCorte = true)
                        }
                    }
                }
            }
        }
        TipoElemento.Reloj -> {
            Vidrio(lleno, radio = 16.dp, capas = false) {
                ColumnaCss(Modifier.fillMaxSize().padding(vertical = 8.dp, horizontal = 14.dp), justificar = Justificar.Centro) {
                    Texto("7:24 p. m.", titulo(redondearJs(22 * s).sp, color = tc), sinCorte = true)
                    Texto("lunes 7 de diciembre", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
                }
            }
        }
        TipoElemento.Calendario -> {
            val tam = redondearJs(12 * s)
            // la ilustración fija el vidrio en 208 × 115 (no crece con el elemento)
            Vidrio(Modifier.absolutoCss(arriba = 0.dp, izquierda = 0.dp, ancho = 208.dp, alto = 115.dp), radio = 16.dp, capas = false) {
                ColumnaCss(Modifier.fillMaxSize().padding(vertical = 10.dp, horizontal = 14.dp), separacion = 6.dp, justificar = Justificar.Centro) {
                    Texto("Próximos estrenos", texto(tam.sp, FontWeight.Bold, tc), sinCorte = true)
                    for ((f, t) in listOf("11 dic" to "Serie nueva", "18 dic" to "Juego", "25 dic" to "Película")) {
                        FilaCss(separacion = 8.dp) {
                            Texto(f, texto(tam.sp, FontWeight.Bold, Color(0xFF2EC5E8)), Modifier.flexCss(base = 44.dp, encoger = 0f), sinCorte = true)
                            Texto(t, texto(tam.sp, color = tc), sinCorte = true)
                        }
                    }
                }
            }
        }
    }
}

/** «Seguir viendo» y «Última canción»: vidrio en fila (relleno 8 10, separación 10) con miniatura y tres renglones. */
@Composable
private fun TarjetaReciente(e: ElementoVista, tc: Color, s: Float, lleno: Modifier) {
    val acento = LocalAioTema.current.acento
    val tam = redondearJs(12 * s)
    val lh = tam * 1.25f
    val viendo = e.tipo == TipoElemento.SeguirViendo
    Vidrio(lleno, radio = 16.dp, capas = false) {
        FilaCss(Modifier.fillMaxSize().padding(vertical = 8.dp, horizontal = 10.dp), separacion = 10.dp, alinear = AlinearCss.Centro) {
            // alto 100 % y aspect-ratio 16/9 (o 1/1)
            BoxWithConstraints(Modifier.flexCss(encoger = 0f).fillMaxHeight()) {
                val alto = maxHeight
                val ancho = if (viendo) alto * 16f / 9f else alto
                Box(Modifier.size(ancho, alto).clip(RoundedCornerShape(10.dp)).background(if (viendo) Color(0xFF2E4A3A) else Color(0xFF3D2E7A))) {
                    if (viendo) {
                        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp).background(Color.Black.copy(alpha = 0.45f))) {
                            Box(Modifier.fillMaxWidth(0.6f).height(3.dp).background(acento))
                        }
                    }
                }
            }
            ColumnaCss(separacion = 1.dp) {
                val e1 = texto(tam.sp, FontWeight.ExtraBold, tc.copy(alpha = 0.85f), espaciado = 0.4.sp, interlineado = lh.sp)
                Texto(if (viendo) "SEGUIR VIENDO" else "ÚLTIMA CANCIÓN", e1, sinCorte = true)
                Texto(if (viendo) "The Last of Us" else "Luces de neón", texto(tam.sp, FontWeight.Bold, tc, interlineado = lh.sp), sinCorte = true)
                Texto(if (viendo) "T1 E3 · faltan 24 min" else "Los Satélites", texto(tam.sp, color = tc.copy(alpha = 0.85f), interlineado = lh.sp), sinCorte = true)
            }
        }
    }
}

/** Una portada de la vista previa («.cov» con su sombra, el anillo de enfoque en la principal y su movimiento). */
@Composable
private fun PortadaVista(estado: EstadoEditorTema, e: ElementoVista, radio: Int, tc: Color) {
    val p = estado.actual
    val principal = e.n == 0
    val gif = p.tipoPortada == 1
    val titulo = if (p.nombres == 1) "" else if (principal && gif) "HELLDIVERS 2 · GIF" else OpcionesEditor.TitulosPortadas[e.n]
    val sombra = when (p.sombra) {
        1 -> Sombra(Color.Black.copy(alpha = 0.45f), 0f, 10f, 24f)
        2 -> Sombra(Color.Black.copy(alpha = 0.7f), 0f, 18f, 40f)
        else -> null
    }
    val m = OpcionesEditor.VelocidadMul[p.velocidad]
    // movimiento de la portada enfocada (si no es GIF)
    val mov = if (principal && !gif) p.movimiento else 0
    val anim = movimientoPortada(mov, m)
    var mod = Modifier.absolutoCss(arriba = 0.dp, derecha = 0.dp, abajo = 0.dp, izquierda = 0.dp).medida("caja", "cov")
    mod = mod.graphicsLayer {
        when (mov) {
            2 -> { scaleX = anim; scaleY = anim }
            3 -> translationY = anim * density
            // perspective(600px): la cámara a 600 px (Compose la mide en pulgadas de 72 px)
            4 -> { rotationY = anim; cameraDistance = 600f / 72f * density }
        }
    }
    if (principal) mod = mod.contornoCss(OpcionesEditor.GrosoresPx[p.grosor].dp, OpcionesEditor.ColoresEnfoque[p.colorEnfoque], radio.dp, 3.dp)
    if (mov == 1) mod = mod.reflejoCss(6.dp, 0.55f, 0.4f)
    if (sombra != null) mod = mod.sombras(radio.toFloat(), sombra)
    val tam = OpcionesEditor.TextoPortada[p.tamanoTexto]
    val tamFinal = redondearJs(tam * e.escala)
    CompositionLocalProvider(LocalSombraTexto provides sombraTextoCss(Color.Black.copy(alpha = 0.6f), 0f, 1f, 3f)) {
        CajaCss(mod.clip(RoundedCornerShape(radio.dp)).background(OpcionesEditor.ColoresPortadas[e.n]).padding(10.dp), alineacion = Alignment.BottomStart) {
            if (titulo.isNotEmpty()) Texto(titulo, texto(tamFinal.sp, FontWeight.Bold, tc, interlineado = (tamFinal * 1.2f).sp))
        }
    }
}

/** Valor de la animación de la portada enfocada: latido (escala), flotar (px hacia arriba) o inclinar (grados). */
@Composable
private fun movimientoPortada(mov: Int, mul: Float): Float {
    if (mov < 2) return 0f
    val t = rememberInfiniteTransition(label = "portada")
    val (dur, de, a) = when (mov) {
        2 -> Triple(1600, 1f, 1.07f)
        3 -> Triple(2400, 0f, -9f)
        else -> Triple(3200, -14f, 14f)
    }
    val v = t.animateFloat(
        de, a,
        infiniteRepeatable(tween((dur * mul / 2f).toInt(), easing = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)), RepeatMode.Reverse),
        label = "mov",
    )
    return v.value
}

/** «Probar sonido»: aviso de vidrio arriba a la derecha con el nombre del sonido (toastIn .4 s). */
@Composable
private fun AvisoSonido(estado: EstadoEditorTema) {
    if (estado.aviso == 0) return
    val nombre = OpcionesEditor.SonidosNavegar[estado.actual.sonido]
    val avance = remember(estado.aviso) { Animatable(0f) }
    LaunchedEffect(estado.aviso) { avance.animateTo(1f, tween(400, easing = CubicBezierEasing(0.2f, 1.4f, 0.4f, 1f))) }
    Box(
        Modifier.absolutoCss(derecha = 20.dp, arriba = 64.dp).graphicsLayer {
            val v = avance.value
            alpha = v.coerceIn(0f, 1f)
            translationY = (-10f * (1f - v)) * density
            scaleX = 0.9f + 0.1f * v; scaleY = 0.9f + 0.1f * v
        },
    ) {
        Vidrio(radio = 14.dp, capas = false) {
            FilaCss(Modifier.padding(vertical = 10.dp, horizontal = 14.dp), separacion = 8.dp) {
                AioIcono(AioIconos.VolumenBajo, AioColores.Texto, 16.dp)
                Texto("♪ $nombre", texto(12.sp, FontWeight.Bold), sinCorte = true)
            }
        }
    }
}

/** Interpola keyframes con su curva por tramo (como CSS): [puntos] = (momento 0–1, valor). */
private fun keyframes(t: Float, curva: Easing, vararg puntos: Pair<Float, Float>): Float {
    if (t <= puntos.first().first) return puntos.first().second
    for (i in 1 until puntos.size) {
        val (t1, v1) = puntos[i]
        val (t0, v0) = puntos[i - 1]
        if (t <= t1) {
            val f = if (t1 > t0) curva.transform((t - t0) / (t1 - t0)) else 1f
            return v0 + (v1 - v0) * f
        }
    }
    return puntos.last().second
}

/** «Probar animación»: la animación al pulsar Jugar con la portada de ejemplo (1.6 s), sobre un velo negro. */
@Composable
private fun Lanzamiento(estado: EstadoEditorTema) {
    val p = estado.actual
    var visible by remember { mutableStateOf(false) }
    val tiempo = remember { Animatable(0f) }
    val velo = remember { Animatable(0f) }
    LaunchedEffect(estado.lanzamiento) {
        if (estado.lanzamiento == 0) return@LaunchedEffect
        visible = false
        delay(30)
        if (p.animacion == 3) return@LaunchedEffect
        visible = true
        tiempo.snapTo(0f); velo.snapTo(0f)
        launch { velo.animateTo(1f, tween(200, easing = FastOutSlowInEasing)) }
        launch { tiempo.animateTo(1f, tween(1600, easing = LinearEasing)) }
        delay(1770)
        visible = false
    }
    if (!visible) return
    val colorBoton = OpcionesEditor.ColoresBoton[p.colorBoton]
    val radio = OpcionesEditor.Redondeos[p.redondeo].second
    CajaCss(
        Modifier.absolutoCss(arriba = 0.dp, derecha = 0.dp, abajo = 0.dp, izquierda = 0.dp).graphicsLayer { alpha = velo.value }.background(Color.Black.copy(alpha = 0.6f)),
        alineacion = Alignment.Center,
    ) {
        val t = tiempo.value
        val (ty, esc, op, brillo) = when (p.animacion) {
            0 -> {
                val c = CubicBezierEasing(0.2f, 1f, 0.3f, 1f)
                listOf(
                    keyframes(t, c, 0f to 60f, 0.4f to 0f, 0.8f to 0f, 1f to -40f),
                    keyframes(t, c, 0f to 0.7f, 0.4f to 1.08f, 0.8f to 1f, 1f to 1.3f),
                    keyframes(t, c, 0f to 0f, 0.4f to 1f, 1f to 0f),
                    1f,
                )
            }
            1 -> {
                val c = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)
                listOf(0f, 1f, keyframes(t, c, 0f to 0f, 0.2f to 1f, 1f to 0f), keyframes(t, c, 0f to 1f, 0.5f to 2.2f, 1f to 4f))
            }
            else -> {
                val c = CubicBezierEasing(0.5f, 0f, 0.2f, 1f)
                listOf(0f, keyframes(t, c, 0f to 0.6f, 0.3f to 1f, 1f to 6f), keyframes(t, c, 0f to 0f, 0.3f to 1f, 1f to 0f), 1f)
            }
        }
        val filtro = if (brillo != 1f) androidx.compose.ui.graphics.ColorFilter.colorMatrix(
            androidx.compose.ui.graphics.ColorMatrix(floatArrayOf(brillo, 0f, 0f, 0f, 0f, 0f, brillo, 0f, 0f, 0f, 0f, 0f, brillo, 0f, 0f, 0f, 0f, 0f, 1f, 0f)),
        ) else null
        CompositionLocalProvider(LocalSombraTexto provides sombraTextoCss(Color.Black.copy(alpha = 0.6f), 0f, 1f, 3f)) {
            CajaCss(
                Modifier.size(170.dp, 240.dp)
                    .graphicsLayer { translationY = ty * density; scaleX = esc; scaleY = esc; alpha = op.coerceIn(0f, 1f) }
                    .let { if (filtro != null) it.filtroCapa(filtro) else it }
                    .sombras(radio.toFloat(), Sombra(colorBoton, desenfoque = 60f))
                    .clip(RoundedCornerShape(radio.dp)).background(Color(0xFF2E4A7A)).padding(10.dp),
                alineacion = Alignment.BottomStart,
            ) { Texto("HELLDIVERS 2", texto(14.sp, FontWeight.Bold, interlineado = 16.8.sp)) }
        }
    }
}

/** filter: brightness() para el elemento y lo de adentro. */
private fun Modifier.filtroCapa(filtro: androidx.compose.ui.graphics.ColorFilter): Modifier = this.drawWithContent {
    val capa = androidx.compose.ui.graphics.Paint().apply { colorFilter = filtro }
    drawContext.canvas.saveLayer(androidx.compose.ui.geometry.Rect(-size.width, -size.height, size.width * 2f, size.height * 2f), capa)
    drawContent()
    drawContext.canvas.restore()
}
