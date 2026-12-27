package com.aio.musica

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.Boton
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.MapaEnfoque
import com.aio.entrada.TipoEvento
import com.aio.entrada.accion
import com.aio.entrada.verticalConDedo
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.SonidosNavegacion
import com.aio.ui.Texto
import kotlin.math.roundToInt

/*
 * El mini reproductor acompaña por toda la app, siempre en el mismo lugar (arriba a la derecha):
 *
 * - Guardado, solo se asoma una etiqueta con la canción y una línea de avance ([EtiquetaMini]): cuelga del borde de arriba.
 *   No toma el enfoque: se navega como si no estuviera.
 * - Desplegado (L3 o M mantenidos con su círculo, o un clic en la etiqueta), una píldora de una sola fila. En reposo trae lo
 *   de siempre a mano; con el primer paso de la cruceta (o al pasarle el mouse o tocarla) se ensancha y salen los demás:
 *   −10 s, +10 s, volumen − y +, me gusta y abrir Música ([EstadoMusica.miniEnsanchado]). Mientras está así, el control solo se
 *   mueve entre sus botones: A, B y la cruceta no llegan a la pantalla de atrás. Se guarda solo a los [EsperaMiniMs] sin
 *   tocarlo, con B, manteniendo L3 otra vez o con un clic fuera. Su ✕ quita también la etiqueta, hasta volver a abrirlo.
 *   «Cola» despliega debajo lo que sigue.
 */

/** Cuánto se queda desplegado sin tocarlo (con la cola abierta no se guarda solo). */
const val EsperaMiniMs = 8_000L

/** Alto de la etiqueta asomada. */
internal val AltoEtiquetaMini = 28.dp

private val FondoMini = Color(0xFF16181E).copy(alpha = 0.97f)
private val BordeMini = Color.White.copy(alpha = 0.1f)
private val AcentoEtiqueta = Color(0xFF8F74FF)
private val GrisMini = Color(0xFFA9B2C4)

/**
 * Lo que se asoma del mini reproductor guardado: la canción, con qué se abre (L3, o la tecla M) y cuánto lleva. En pausa se
 * ve apagada.
 */
@Composable
fun EtiquetaMini(motor: MotorMusica, modifier: Modifier = Modifier, alAbrir: () -> Unit) {
    val r = reproduccionQuieta(motor)
    val c = r.actual ?: return
    val forma = RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp)
    val opacidad = remember { Animatable(0f) }
    LaunchedEffect(r.sonando) { opacidad.animateTo(if (r.sonando) 1f else 0.62f, tween(AnimacionMiniMs)) }
    Box(
        modifier.padding(end = 24.dp).graphicsLayer { alpha = opacidad.value }.height(AltoEtiquetaMini).widthIn(max = 320.dp).clip(forma).background(FondoMini)
            .drawBehind {
                // el borde, sin el lado de arriba (queda fuera de la etiqueta)
                val g = 1.dp.toPx(); val sobra = 20.dp.toPx(); val radio = 14.dp.toPx() - g / 2
                drawRoundRect(BordeMini, Offset(g / 2, -sobra), Size(size.width - g, size.height + sobra - g / 2), CornerRadius(radio), Stroke(g))
            }
            .clicSuelto(alAbrir),
    ) {
        Row(
            Modifier.fillMaxHeight().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            AioIcono(AioIconos.Musica, Color(0xFFF2F4F8), 12.dp)
            Texto("${c.titulo} · ${c.artista}", tm(12, FontWeight.SemiBold, Color(0xFFF2F4F8)), Modifier.weight(1f, fill = false), lineas = 1)
            com.aio.shell.GlifoBoton("L3", lado = 16.dp)
        }
        LineaAvance(motor, AcentoEtiqueta, Color.White.copy(alpha = 0.12f), Modifier.matchParentSize().wrapContentHeight(Alignment.Bottom).height(3.dp))
    }
}

/** Ancho de la píldora en reposo, y con los demás botones a la vista. */
val AnchoMiniReproductor = 620.dp
val AnchoMiniEnsanchado = 870.dp

/** Cuánto ocupa ahora el mini reproductor desplegado (0: guardado); la barra del volumen y las descargas se ponen a su lado. */
val EstadoMusica.anchoMini: Dp get() = if (!miniAbierto) 0.dp else if (miniEnsanchado) AnchoMiniEnsanchado else AnchoMiniReproductor

private const val AnimacionMiniMs = 170

/**
 * El mini reproductor con su entrada y su salida: al guardarse se desvanece, ya sin recibir botones ni clics. [enMusica]: está sobre
 * la pantalla de Música. [alIrAMusica]: una opción de una canción lleva a Música; da cómo volver a donde se estaba.
 */
@Composable
fun MiniDesplegable(motor: MotorMusica, estado: EstadoMusica, cinePausado: Boolean, enMusica: Boolean = true, alIrAMusica: () -> (() -> Unit)? = { null }, alAbrirMusica: () -> Unit) {
    val aparicion = remember { Animatable(0f) }
    LaunchedEffect(estado.miniAbierto) { aparicion.animateTo(if (estado.miniAbierto) 1f else 0f, tween(AnimacionMiniMs)) }
    val presente by remember(estado) { derivedStateOf { estado.miniAbierto || aparicion.value > 0.01f } }
    // cada vez que se abre empieza de cero (en reposo y con el enfoque en pausa)
    if (presente) key(estado.vecesMini) { MiniReproductor(motor, estado, cinePausado, alAbrirMusica, enMusica, alIrAMusica) { aparicion.value } }
}

/**
 * [cinePausado]: Cine se detuvo por la música (en imagen en imagen) y sigue solo al pausarla. [alAbrirMusica]: lleva a la
 * sección Música con la pantalla de reproducción. [aparicion]: 0 guardado, 1 a la vista.
 */
@Composable
private fun MiniReproductor(motor: MotorMusica, estado: EstadoMusica, cinePausado: Boolean, alAbrirMusica: () -> Unit, enMusica: Boolean, alIrAMusica: () -> (() -> Unit)?, aparicion: () -> Float) {
    val r = reproduccionQuieta(motor)
    val c = r.actual
    // sin nada cargado (se detuvo o se vació la cola) se cierra solo
    LaunchedEffect(c == null) { if (c == null) estado.cerrarMini() }
    c ?: return
    val activo = estado.miniAbierto
    val p = paletaDe(motor.ajustes.estilo)
    val mapa = remember { MapaEnfoque().apply { enfocado = "mini:pausa" } }
    // se guarda solo: cada botón, clic o movimiento del mouse sobre él vuelve a contar
    var toques by remember { mutableIntStateOf(0) }
    val menu = estado.menu?.takeIf { it.enMini }
    LaunchedEffect(toques, estado.miniCola, menu != null, activo) {
        if (estado.miniCola || menu != null || !activo) return@LaunchedEffect
        kotlinx.coroutines.delay(EsperaMiniMs)
        estado.cerrarMini()
    }
    if (activo) AnotarMapa(estado, mapa)
    ManejarEntrada(activo, encima = true) { e ->
        toques++
        when (e.boton) {
            // el menú lateral se sigue abriendo (al abrirlo, AIO guarda el mini)
            Boton.Guia, Boton.Menu -> return@ManejarEntrada false
            Boton.Arriba, Boton.Abajo, Boton.Izquierda, Boton.Derecha -> {
                if (e.baja) { estado.ensancharMini(); if (mapa.mover(e.boton)) SonidosNavegacion.mover() }
                return@ManejarEntrada true
            }
            else -> Unit
        }
        if (e.tipo != TipoEvento.Pulsar) return@ManejarEntrada true
        when (e.boton) {
            Boton.A -> if (mapa.elegir()) SonidosNavegacion.elegir()
            Boton.B -> {
                SonidosNavegacion.atras()
                if (estado.miniCola) { estado.miniCola = false; mapa.enfocado = "mini:cola" } else estado.cerrarMini()
            }
            Boton.LT -> motor.anterior()
            Boton.RT -> motor.siguiente()
            Boton.Vista -> motor.alternarPausa()
            // se ensancha para que se vea el corazón encendido
            // las opciones de la canción de la cola que está enfocada, o de la que suena
            Boton.RB -> {
                val i = (mapa.enfocado as? String)?.takeIf { it.startsWith("mini:cola:") }?.substringAfterLast(':')?.toIntOrNull()
                (i?.let { motor.ahora.cola.getOrNull(it) } ?: motor.ahora.actual)?.let { estado.menu = MenuMusica(ObjetivoMenu.Cancion(it), enMini = true) }
            }
            Boton.X -> motor.ahora.actual?.let { estado.ensancharMini(); motor.alternarMeGusta(it) }
            else -> Unit
        }
        true
    }
    val ensanche = animateFloatAsState(if (estado.miniEnsanchado) 1f else 0f, tween(AnimacionMiniMs))
    CompositionLocalProvider(LocalMapaEnfoque provides mapa, LocalPaleta provides p) {
        // un clic fuera lo guarda (sin tocar lo de atrás)
        Box(if (activo) Modifier.fillMaxSize().ensancharConMouseODedo(estado).clicSuelto { estado.cerrarMini() } else Modifier.fillMaxSize()) {
            Column(
                // el margen va dentro de la capa: así no recorta la sombra mientras aparece
                Modifier.align(Alignment.TopEnd).graphicsLayer { val a = aparicion(); alpha = a; translationY = (a - 1f) * 14.dp.toPx() }
                    .padding(top = 20.dp, end = 24.dp, start = 40.dp, bottom = 40.dp),
                horizontalAlignment = Alignment.End,
            ) {
                val vigilar = Modifier.pointerInput(Unit) { awaitPointerEventScope { while (true) { awaitPointerEvent(PointerEventPass.Initial); toques++ } } }
                Row(
                    Modifier.anchoAnimado { AnchoMiniReproductor.toPx() + (AnchoMiniEnsanchado - AnchoMiniReproductor).toPx() * ensanche.value }
                        .height(76.dp).cajaMini(RoundedCornerShape(38.dp)).then(vigilar).padding(start = 10.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilaMini(motor, estado, r, c, p.acento, { ensanche.value }, alAbrirMusica)
                }
                if (cinePausado) Texto(
                    "Cine en pausa: sigue al pausar la música", tm(12, FontWeight.SemiBold, GrisMini),
                    Modifier.padding(top = 8.dp, end = 12.dp).clip(RoundedCornerShape(999.dp)).background(FondoMini).padding(horizontal = 14.dp, vertical = 7.dp), sinCorte = true,
                )
                AnimatedVisibility(estado.miniCola, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                    Box(Modifier.padding(top = 10.dp).width(452.dp).cajaMini(RoundedCornerShape(20.dp)).then(vigilar)) { ColaMini(motor, r, estado) }
                }
            }
            menu?.takeIf { activo }?.let { m ->
                MenuOpcionesMusica(motor, estado, m) { op ->
                    // estas se ven en Música: el mini se guarda y se va para allá
                    if (op !in OpcionesQueVanAMusica) null else { estado.cerrarMini(); alIrAMusica() }
                }
            }
            if (!enMusica) estado.aviso?.let { com.aio.cine.AvisoCine(it) { estado.aviso = null } }
        }
    }
}

private val OpcionesQueVanAMusica = setOf(OpcionMenuMusica.IrAlAlbum, OpcionMenuMusica.IrAlArtista, OpcionMenuMusica.Buscar, OpcionMenuMusica.AgregarAPlaylist)

/** Clic derecho (o el dedo quieto) sobre una canción del mini: sus opciones. */
private fun Modifier.opcionesEnMini(c: CancionMusica, estado: EstadoMusica): Modifier = clicDerecho { pt -> estado.menu = MenuMusica(ObjetivoMenu.Cancion(c), ancla = pt, enMini = true) }

/** El fondo oscuro con borde y sombra de la píldora y de su cola; los clics no pasan a lo de atrás. */
private fun Modifier.cajaMini(forma: RoundedCornerShape): Modifier =
    shadow(28.dp, forma).clip(forma).background(FondoMini).border(1.dp, BordeMini, forma).clicSuelto { }

/** El ancho se lee al medir: animarlo no vuelve a componer nada. */
private fun Modifier.anchoAnimado(ancho: Density.() -> Float): Modifier = layout { m, k ->
    val w = ancho().roundToInt()
    val h = m.measure(k.copy(minWidth = w, maxWidth = w))
    layout(w, h.height) { h.place(0, 0) }
}

/**
 * El mouse que se mueve sobre la píldora, o un toque en ella, la ensanchan. Un mouse quieto no (AIO vuelve a avisar de él cada
 * vez que algo cambia debajo). Con un clic o un toque es al soltar: si no, los botones se correrían bajo el dedo.
 */
private fun Modifier.ensancharConMouseODedo(estado: EstadoMusica): Modifier = pointerInput(estado) {
    awaitPointerEventScope {
        var antes: Offset? = null
        while (true) {
            val e = awaitPointerEvent(PointerEventPass.Initial)
            val q = e.changes.firstOrNull() ?: continue
            val derecha = size.width - 24.dp.toPx()
            val encima = q.position.x in (derecha - estado.anchoMini.toPx())..derecha && q.position.y in 20.dp.toPx()..96.dp.toPx()
            val seMovio = q.type == PointerType.Mouse && !q.pressed && antes != null && antes != q.position
            antes = q.position
            if (encima && (seMovio || e.type == PointerEventType.Release)) estado.ensancharMini()
        }
    }
}

/** Lo que va en la píldora, de izquierda a derecha. [ensanche]: 0 en reposo, 1 con todos los botones. */
@Composable
private fun RowScope.FilaMini(motor: MotorMusica, estado: EstadoMusica, r: VistaReproduccion, c: CancionMusica, acento: Color, ensanche: () -> Float, alAbrirMusica: () -> Unit) {
    PortadaMusica(c.portada, c.id, c.color, 56.dp, 28.dp, Modifier.opcionesEnMini(c, estado))
    Column(Modifier.opcionesEnMini(c, estado).padding(start = 12.dp, end = 8.dp).width(150.dp)) {
        Texto(c.titulo, tm(14, FontWeight.Bold, Color.White), lineas = 1)
        Texto(c.artista, tm(12, color = GrisMini), lineas = 1)
    }
    BotonMini(AioIconos.Anterior, "mini:anterior", relleno = true) { motor.anterior() }
    BotonOculto(ensanche, estado) { BotonMini(AioIconos.Deshacer, "mini:atrasar", it, texto = "10") { motor.adelantar(-10) } }
    Box(
        Modifier.padding(horizontal = 5.dp).size(44.dp).accion("mini:pausa", 22.dp) { motor.alternarPausa() }.clip(CircleShape).background(Color.White),
        contentAlignment = Alignment.Center,
    ) { AioIcono(com.aio.ui.rellenar(if (r.sonando) AioIconos.Pausa else AioIconos.Jugar), Color.Black, 18.dp) }
    BotonOculto(ensanche, estado) { BotonMini(AioIconos.Rehacer, "mini:adelantar", it, texto = "10") { motor.adelantar(10) } }
    BotonMini(AioIconos.Siguiente, "mini:siguiente", relleno = true) { motor.siguiente() }
    Column(Modifier.weight(1f).padding(horizontal = 9.dp)) {
        LineaAvance(motor, Color.White, Color.White.copy(alpha = 0.22f), Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(4.dp)))
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Box(Modifier.weight(1f)) { TiempoMini(motor) }
            if (estado.miniEnsanchado) Texto(
                if (r.silencio) "Silenciado" else "Volumen ${r.volumen} %", tm(11, color = GrisMini), Modifier.graphicsLayer { alpha = ensanche() }, sinCorte = true,
            )
        }
    }
    BotonOculto(ensanche, estado) { BotonMini(AioIconos.VolumenBajo, "mini:bajar", it, texto = "−") { motor.cambiarVolumen(motor.ahora.volumen - 10) } }
    BotonMini(AioIconos.Volumen, "mini:silencio", color = if (r.silencio) acento else Color.White, tachado = r.silencio) { motor.alternarSilencio() }
    BotonOculto(ensanche, estado) { BotonMini(AioIconos.Volumen, "mini:subir", it, texto = "+") { motor.cambiarVolumen(motor.ahora.volumen + 10) } }
    BotonMini(AioIconos.Lista, "mini:cola", color = if (estado.miniCola) Color.Black else Color.White, fondo = if (estado.miniCola) Color.White else Color.Transparent) { estado.miniCola = !estado.miniCola }
    val gusta = motor.esMeGusta(c.id)
    BotonOculto(ensanche, estado) { BotonMini(AioIconos.Corazon, "mini:gusta", it, color = if (gusta) acento else Color.White, relleno = gusta) { motor.alternarMeGusta(c) } }
    BotonOculto(ensanche, estado) { BotonMini(AioIconos.PantallaCompleta, "mini:abrir", it, tamanoIcono = 16.dp) { estado.cerrarMini(); alAbrirMusica() } }
    BotonMini(AioIconos.Cerrar, "mini:cerrar", tamanoIcono = 16.dp) { estado.quitarMini() }
}

/** «1:42 / 3:58» (cambia cada segundo: aparte, para no volver a componer todo). */
@Composable
private fun TiempoMini(motor: MotorMusica) {
    val t by remember(motor) { derivedStateOf { "${formatoTiempo(motor.ahora.posicionMs)} / ${formatoTiempo(motor.ahora.duracionMs)}" } }
    Texto(t, tm(11, color = GrisMini), lineas = 1)
}

/** La línea de cuánto lleva la canción: no se compone de nuevo, solo se redibuja cuando avanza un píxel entero. */
@Composable
private fun LineaAvance(motor: MotorMusica, color: Color, pista: Color, modifier: Modifier) {
    val ancho = remember { mutableIntStateOf(0) }
    val lleno = remember(motor) { derivedStateOf { (motor.ahora.progreso * ancho.intValue).roundToInt() } }
    Box(
        modifier.onSizeChanged { ancho.intValue = it.width }.drawBehind {
            drawRect(pista)
            drawRect(color, size = Size(lleno.value.toFloat(), size.height))
        },
    )
}

/**
 * Un botón que en reposo no se ve (ocupa 2 dp, para que la cruceta sepa cuál va antes) y crece con la píldora. Sigue en el
 * mapa de enfoque, entre sus vecinos: así el primer paso de la cruceta ya cae en él. Con el mouse o el dedo no cuenta hasta
 * que se ve.
 */
@Composable
private fun BotonOculto(ensanche: () -> Float, estado: EstadoMusica, boton: @Composable (Modifier) -> Unit) {
    Box(
        Modifier.graphicsLayer { val f = ensanche(); alpha = f; clip = f < 1f }
            .anchoAnimado { 2.dp.toPx() + (AnchoBotonMini - 2.dp).toPx() * ensanche() },
        contentAlignment = Alignment.Center,
    ) { boton(if (estado.miniEnsanchado) Modifier else SinPuntero) }
}

/** Se queda con los clics antes de que lleguen al botón. */
private val SinPuntero: Modifier = Modifier.pointerInput(Unit) {
    awaitPointerEventScope { while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() } }
}

/** Lo que ocupa cada botón en la fila (el botón mide 34). */
private val AnchoBotonMini = 36.dp

/** Un botón del mini: ícono (con un número o signo chico debajo si hace falta). */
@Composable
private fun BotonMini(
    icono: ImageVector, clave: String, modifier: Modifier = Modifier, color: Color = Color.White, tamanoIcono: Dp = 18.dp, texto: String? = null,
    relleno: Boolean = false, tachado: Boolean = false, fondo: Color = Color.Transparent, alElegir: () -> Unit,
) {
    Box(
        modifier.padding(horizontal = 1.dp).size(34.dp).accion(clave, 17.dp, alElegir = alElegir).clip(CircleShape).background(fondo), contentAlignment = Alignment.Center,
    ) {
        // mide lo suyo aunque el botón todavía esté creciendo
        Column(Modifier.requiredSize(34.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            AioIcono(if (relleno) com.aio.ui.rellenar(icono) else icono, color, if (texto != null) 16.dp else tamanoIcono)
            if (texto != null) Texto(texto, tm(9, FontWeight.ExtraBold, color).copy(lineHeight = 10.sp), sinCorte = true)
        }
        if (tachado) Box(Modifier.rotate(45f).width(22.dp).height(2.dp).background(color))
    }
}

/** La cola desplegada: lo que suena y lo que sigue; A pone una. */
@Composable
private fun ColaMini(motor: MotorMusica, r: VistaReproduccion, estado: EstadoMusica) {
    val p = LocalPaleta.current
    val mapa = LocalMapaEnfoque.current
    LaunchedEffect(Unit) { if (r.siguientes.isNotEmpty()) mapa?.enfocado = "mini:cola:${r.indice + 1}" }
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp)) {
        Row(Modifier.padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Texto("A continuación", tm(13, FontWeight.Bold, Color.White), Modifier.weight(1f), sinCorte = true)
            Texto("${r.siguientes.size} ${if (r.siguientes.size == 1) "canción" else "canciones"}", tm(11, color = Color.White.copy(alpha = 0.5f)), sinCorte = true)
        }
        Column(Modifier.heightIn(max = 300.dp).verticalConDedo(rememberScrollState())) {
            if (r.siguientes.isEmpty()) Texto("No hay nada más en la cola.", tm(12, color = Color.White.copy(alpha = 0.5f)), Modifier.padding(8.dp))
            r.siguientes.forEachIndexed { k, s ->
                val i = r.indice + 1 + k
                val clave = "mini:cola:$i"
                val enfocado = mapa?.enfocado == clave
                Row(
                    Modifier.fillMaxWidth().height(48.dp).accion(clave, 8.dp, anillo = false) { motor.reproducirDeCola(i); estado.miniCola = false; mapa?.enfocado = "mini:pausa" }.clip(RoundedCornerShape(8.dp)).background(if (enfocado) Color.White.copy(alpha = 0.14f) else Color.Transparent)
                        .opcionesEnMini(s, estado)
                        .padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    PortadaMusica(s.portada, s.id, s.color, 34.dp, 5.dp)
                    Column(Modifier.weight(1f)) {
                        Texto(s.titulo, tm(13, FontWeight.SemiBold, if (enfocado) p.acento else Color.White), lineas = 1)
                        Texto(s.artista, tm(11, color = Color.White.copy(alpha = 0.55f)), lineas = 1)
                    }
                    Texto(if (s.duracionSeg > 0) s.duracion else "", tm(11, color = Color.White.copy(alpha = 0.5f)), sinCorte = true)
                }
            }
        }
        Spacer(Modifier.height(2.dp))
    }
}
