package com.aio.teclado

import com.aio.shell.BarraBotones
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.Boton
import com.aio.entrada.LocalDespachador
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.MapaEnfoque
import com.aio.entrada.ManejarMapa
import com.aio.entrada.TipoEvento
import com.aio.entrada.accion
import com.aio.entrada.rememberMapaEnfoque
import com.aio.shell.Pista
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.Sombra
import com.aio.ui.Texto
import com.aio.ui.medida
import com.aio.ui.flexCss
import com.aio.ui.pesoCss
import com.aio.ui.sombras
import com.aio.ui.texto

/*
 * El teclado en pantalla de AIO (Teclado.dc.html): una hoja de 1000 de ancho abajo (o arriba, para no tapar el campo)
 * con números, letras con ñ y ´, mayúsculas, símbolos, borrar, espacio, cursor y la tecla de confirmar. Se maneja con la
 * cruceta y A, y con los botones de las pistas de abajo. Las teclas del teclado físico y el ratón siguen funcionando.
 */

private val FondoTecla = Color(0xFF1C2130)
private val FondoEspecial = Color(0xFF2A3142)

/** Lo que pasa con cada botón del control mientras el teclado está abierto (A y la cruceta las maneja el mapa de enfoque). */
internal fun TecladoPantallaBoton(t: EstadoTeclado, e: com.aio.entrada.EventoEntrada): Boolean {
    // Guía y Menú siguen abriendo el menú lateral
    if (e.boton == Boton.Guia || e.boton == Boton.Menu) return false
    if (e.tipo != TipoEvento.Pulsar) return true
    when (e.boton) {
        Boton.B -> t.cerrar(true)
        Boton.X -> t.borrar()
        Boton.Y -> t.espacio()
        Boton.LT -> t.alternarMayusculas()
        Boton.RT -> t.alternarSimbolos()
        Boton.LB -> t.moverCursor(-1)
        Boton.RB -> t.moverCursor(1)
        // Vista: confirmar (antes era Menú, que ahora abre el menú lateral)
        Boton.Vista -> t.confirmar()
        else -> {}
    }
    return true
}

/**
 * El teclado abierto sobre toda la pantalla (no hace nada si no hay un campo elegido). [mapa] y [probando] son para las
 * pruebas: el mapa de enfoque y si se dibuja sin animación de entrada.
 */
@Composable
fun TecladoPantalla(
    t: EstadoTeclado,
    modifier: Modifier = Modifier,
    mapa: MapaEnfoque = rememberMapaEnfoque(),
    sinAnimacion: Boolean = false,
) {
    val objetivo = t.objetivo ?: return
    // al escribir con un teclado de verdad, el de la pantalla se va (el campo sigue enfocado). Los clics y los toques no lo quitan:
    // antes sí, y como un toque llega como clic, se cerraba al tocar la primera tecla
    val despachador = LocalDespachador.current
    if (despachador != null) {
        val alAbrir = remember(objetivo) { despachador.teclasFisicas }
        LaunchedEffect(despachador.teclasFisicas) { if (despachador.teclasFisicas != alAbrir) t.cerrar(false) }
    }
    androidx.compose.runtime.DisposableEffect(t) { onDispose { t.zonaTeclado = null } }
    ManejarMapa(mapa) { e -> TecladoPantallaBoton(t, e) }
    val entrada = remember { Animatable(if (sinAnimacion) 1f else 0f) }
    LaunchedEffect(Unit) { if (!sinAnimacion) entrada.animateTo(1f, tween(300, easing = CubicBezierEasing(0.2f, 0.9f, 0.3f, 1f))) }
    CompositionLocalProvider(LocalMapaEnfoque provides mapa) {
        BoxWithConstraints(modifier.fillMaxSize()) {
            val altoPx = constraints.maxHeight.toFloat()
            val arriba = t.arriba(altoPx)
            // lo de atrás se oscurece un poco; un toque ahí cierra el teclado (o pasa a otro campo)
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)))
            // las indicaciones, donde van siempre; tapan las de la pantalla de atrás
            BarraBotones(
                listOf(
                    Pista("X", "Borrar"), Pista("Y", "Espacio"), Pista("LT", "Mayúsculas"), Pista("RT", "Símbolos"),
                    Pista("LB · RB", "Mover cursor"), Pista("Vista", objetivo.etiquetaListo), Pista("B", "Cerrar"),
                ),
                Modifier.align(Alignment.BottomCenter).background(AioColores.Fondo), conMenu = false,
            )
            val forma = if (arriba) RoundedCornerShape(0.dp, 0.dp, 22.dp, 22.dp) else RoundedCornerShape(22.dp, 22.dp, 0.dp, 0.dp)
            ColumnaCss(
                Modifier.align(if (arriba) Alignment.TopCenter else Alignment.BottomCenter).padding(bottom = if (arriba) 0.dp else com.aio.shell.AltoBarraBotones)
                    // antes de la entrada: donde se va a quedar
                    .onGloballyPositioned { t.zonaTeclado = it.boundsInWindow() }
                    .graphicsLayer { translationY = (1f - entrada.value) * 40.dp.toPx() * (if (arriba) -1 else 1); alpha = entrada.value }
                    .width(1000.dp)
                    // los huecos entre teclas son del teclado: no tocan lo de atrás
                    .focusProperties { canFocus = false }.clickable(remember { MutableInteractionSource() }, null) {}
                    .sombras(22f, Sombra(Color.Black.copy(alpha = 0.6f), y = if (arriba) 20f else -20f, desenfoque = 60f))
                    .clip(forma).background(Color(0xF711141C))
                    .padding(top = 16.dp, start = 18.dp, end = 18.dp, bottom = 12.dp),
                separacion = 10.dp,
            ) {
                Cabecera(t, objetivo)
                FilaNumeros(t)
                val filas = if (t.simbolos) EstadoTeclado.Simbolos else EstadoTeclado.Letras
                FilaCss(Modifier.fillMaxWidthCss(), separacion = 8.dp) { filas[0].forEach { Tecla(t, it) } }
                FilaCss(Modifier.fillMaxWidthCss(), separacion = 8.dp) {
                    filas[1].forEach { Tecla(t, it) }
                    TeclaGrande("confirmar", objetivo.etiquetaListo, 1.8f, LocalAioTema.current.acento, 14.sp, Color.White) { t.confirmar() }
                }
                FilaCss(Modifier.fillMaxWidthCss(), separacion = 8.dp) {
                    TeclaGrande("mayus", "⇧", 1.4f, FondoEspecial, 18.sp, activa = t.mayusculas != Mayusculas.No && !t.simbolos) { t.alternarMayusculas() }
                    filas[2].forEach { Tecla(t, it) }
                }
                FilaCss(Modifier.fillMaxWidthCss(), separacion = 8.dp) {
                    TeclaGrande("simbolos", if (t.simbolos) "abc" else "&123", 1.4f, FondoEspecial, 14.sp) { t.alternarSimbolos() }
                    TeclaGrande("@", "@", 1f, FondoEspecial, 18.sp) { t.escribir("@") }
                    TeclaGrande("espacio", "espacio", 5f, FondoTecla, 14.sp) { t.espacio() }
                    TeclaGrande(".com", ".com", 1.3f, FondoEspecial, 14.sp) { t.escribir(".com") }
                    TeclaGrande("izq", "←", 1f, FondoEspecial, 18.sp) { t.moverCursor(-1) }
                    TeclaGrande("der", "→", 1f, FondoEspecial, 18.sp) { t.moverCursor(1) }
                    TeclaGrande("ocultar", "Ocultar", 1.6f, FondoEspecial, 14.sp) { t.cerrar(true) }
                }
            }
        }
    }
}

private fun Modifier.fillMaxWidthCss(): Modifier = this.then(Modifier.width(964.dp))

/** Arriba: lo que llevas escrito (con el cursor) y «Mover teclado». */
@Composable
private fun Cabecera(t: EstadoTeclado, o: ObjetivoTexto) {
    FilaCss(Modifier.width(964.dp), separacion = 8.dp) {
        val texto = o.texto
        val visible = if (o.oculto) "•".repeat(texto.length) else texto
        val i = o.cursor.coerceIn(0, visible.length)
        val linea = if (texto.isEmpty() && !o.oculto) "|" else visible.substring(0, i) + "|" + visible.substring(i)
        // lo que escribes, para verlo aunque el campo quede detrás del teclado
        CajaCss(Modifier.pesoCss(1f).height(40.dp), alineacion = Alignment.CenterStart) {
            Texto(
                linea, texto(14.sp, FontWeight.Bold, AioColores.Texto),
                Modifier.clip(RoundedCornerShape(999.dp)).background(FondoEspecial).padding(horizontal = 14.dp, vertical = 8.dp), lineas = 1,
            )
        }
        CajaCss(
            Modifier.width(40.dp).height(40.dp).medida("caja", "ib").focusProperties { canFocus = false }.accion("mover", 12.dp) { t.alternarPosicion() }
                .clip(RoundedCornerShape(12.dp)).background(FondoTecla),
            alineacion = Alignment.Center,
        ) { AioIcono(AioIconos.Cuadricula, AioColores.TextoSecundario, 18.dp) }
    }
}

@Composable
private fun FilaNumeros(t: EstadoTeclado) {
    FilaCss(Modifier.width(964.dp), separacion = 8.dp) {
        EstadoTeclado.Numeros.forEach { Tecla(t, it) }
        TeclaGrande("borrar", "⌫", 1.4f, FondoEspecial, 18.sp) { t.borrar() }
    }
}

@Composable
private fun Tecla(t: EstadoTeclado, c: String) {
    val mostrar = if (t.mayusculas != Mayusculas.No && !t.simbolos && c.length == 1 && c[0].isLetter()) c.uppercase() else c
    TeclaGrande("t:$c", mostrar, 1f, FondoTecla, 18.sp, activa = c == "´" && t.acentoPendiente) { t.escribir(c) }
}

/** Una tecla (alto 52, radio 12): enfocada, se llena de blanco y crece un poco, como la «d» de la ilustración. */
@Composable
private fun TeclaGrande(
    clave: String,
    etiqueta: String,
    peso: Float,
    fondo: Color,
    tamano: TextUnit,
    colorTexto: Color = Color(0xFFF2F4F8),
    activa: Boolean = false,
    alElegir: () -> Unit,
) {
    val mapa = LocalMapaEnfoque.current
    val enfocada = mapa?.enfocado == clave
    CajaCss(
        // «flex: peso 1 0» de un <button>: la base es 0, pero el relleno de 6 px de cada lado cuenta (por eso 12 dp de base)
        Modifier.flexCss(crecer = peso, base = 12.dp, minimo = 12.dp).height(52.dp)
            .graphicsLayer { val s = if (enfocada) 1.06f else 1f; scaleX = s; scaleY = s }
            // el foco se queda en el campo: si se lo llevara la tecla, el campo dejaría de escribir
            .focusProperties { canFocus = false }
            .accion(clave, 12.dp, alElegir = alElegir)
            .clip(RoundedCornerShape(12.dp)).background(if (enfocada) Color(0xFFF2F4F8) else if (activa) Color(0xFF3B4560) else fondo),
        alineacion = Alignment.Center,
    ) {
        Texto(etiqueta, texto(tamano, FontWeight.SemiBold, if (enfocada) Color(0xFF0B0D12) else colorTexto), sinCorte = true)
    }
}
