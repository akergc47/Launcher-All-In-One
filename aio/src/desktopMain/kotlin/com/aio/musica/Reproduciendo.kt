package com.aio.musica

import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.aio.entrada.verticalConDedo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.LocalDespachador
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.MapaEnfoque
import com.aio.entrada.TipoEvento
import com.aio.entrada.accion
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.SonidosNavegacion
import com.aio.ui.Texto
import com.aio.ui.texto

/*
 * La pantalla de reproducción, sobre la portada desenfocada (FondoDesenfocado). En Tarjetas: la portada grande con los
 * controles y, a su lado, las letras que se desplazan solas o la cola. En Barra: pantalla completa con la portada y el
 * título grandes abajo a la izquierda y los controles a lo ancho. También aquí: las letras de los dos estilos y la cola.
 */

/** Lo que se ve de la reproducción sin la posición (para no volver a dibujar listas 4 veces por segundo). */
@Composable
internal fun reproduccionQuieta(motor: MotorMusica): VistaReproduccion {
    val r by remember(motor) { derivedStateOf(structuralEqualityPolicy()) { motor.ahora.copy(posicionMs = 0, lineaLetra = null) } }
    return r
}

@Composable
internal fun Reproduciendo(motor: MotorMusica, estado: EstadoMusica) {
    val p = LocalPaleta.current
    val mapa = remember {
        MapaEnfoque().apply {
            // a los renglones de la letra (a la derecha de los controles) se entra con →, o desde sus ajustes de abajo; así
            // ↑/↓ en los controles no saltan a un renglón que quedó fuera de la vista
            permite = { desde, b, hacia -> !hacia.toString().startsWith(ClaveLinea) || desde.toString().startsWith("letra:") || b == Boton.Derecha }
        }
    }
    val pasos = remember { HashMap<String, (Int) -> Unit>() }
    val objetivos = remember { HashMap<Any, ObjetivoMenu>() }
    val despachador = LocalDespachador.current
    AnotarMapa(estado, mapa)
    val hayVentana = estado.menu != null || estado.elegirPlaylist != null || estado.nombrar != null || estado.importar != null ||
        estado.buscarLetra != null
    LaunchedEffect(Unit) {
        withFrameNanos { }
        if (mapa.enfocado == null && despachador?.aparato == Aparato.Control) mapa.enfocado = "rp:pausa"
    }
    ManejarEntrada(activo = !hayVentana) { e ->
        when (e.boton) {
            Boton.Arriba, Boton.Abajo, Boton.Izquierda, Boton.Derecha -> {
                if (!e.baja) return@ManejarEntrada true
                if (pasoDeslizador(e.boton, estado, pasos)) return@ManejarEntrada true
                if (mapa.enfocado == null) { mapa.enfocado = "rp:pausa"; SonidosNavegacion.mover(); return@ManejarEntrada true }
                if (mapa.mover(e.boton)) SonidosNavegacion.mover()
                return@ManejarEntrada true
            }
            Boton.Guia, Boton.Menu, Boton.L3, Boton.R3 -> return@ManejarEntrada false
            else -> Unit
        }
        if (e.tipo != TipoEvento.Pulsar) return@ManejarEntrada true
        when (e.boton) {
            Boton.A -> when {
                estado.ajustando != null -> estado.ajustando = null
                mapa.elegir() -> SonidosNavegacion.elegir()
                else -> motor.alternarPausa()
            }
            Boton.B -> { SonidosNavegacion.atras(); estado.volver() }
            Boton.X -> motor.ahora.actual?.let { motor.alternarMeGusta(it) }
            Boton.Y -> estado.alternarLetras(p.estilo)
            Boton.LB -> estado.alternarCola(p.estilo)
            Boton.RB -> (objetivos[mapa.enfocado] ?: motor.ahora.actual?.let { ObjetivoMenu.Cancion(it) })?.let { estado.menu = MenuMusica(it) }
            Boton.LT -> motor.anterior()
            Boton.RT -> motor.siguiente()
            Boton.Vista -> motor.alternarPausa()
        }
        true
    }
    val c = reproduccionQuieta(motor).actual
    CompositionLocalProvider(LocalMapaEnfoque provides mapa, LocalPasosMusica provides pasos, LocalObjetivos provides objetivos) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            FondoDesenfocado(c?.portada, colorMusica(c?.id ?: "", c?.color), oscuro = if (p.estilo == EstiloMusica.Barra) 0.5f else 0.42f)
            Column(Modifier.fillMaxSize().padding(top = com.aio.shell.MargenSuperior)) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (p.estilo == EstiloMusica.Barra) ReproduciendoBarra(motor, estado) else ReproduciendoTarjetas(motor, estado)
                }
                PistasMusica(estado, enReproduccion = true)
            }
        }
    }
}

// ───────────── Controles ─────────────

/** El avance: deslizador (A y ←/→ adelantan o atrasan 10 s; el mouse lo arrastra) con los tiempos. */
@Composable
private fun AvanceRp(motor: MotorMusica, estado: EstadoMusica, modifier: Modifier = Modifier, tiemposAbajo: Boolean = true) {
    val p = LocalPaleta.current
    val r = motor.vistaReproduccion()
    val deslizador: @Composable (Modifier) -> Unit = { m ->
        DeslizadorEnfocable(
            "rp:avance", r.progreso, estado, alPaso = { d -> motor.adelantar(10 * d) },
            alCambiar = { f -> motor.irA((f * r.duracionMs).toLong()) }, modifier = m, color = Color.White.copy(alpha = 0.85f),
            riel = Color.White.copy(alpha = 0.22f), alSoltar = true,
        )
    }
    if (tiemposAbajo) Column(modifier) {
        deslizador(Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth()) {
            Texto(formatoTiempo(r.posicionMs), tm(12, FontWeight.Medium, Color.White.copy(alpha = 0.6f)), Modifier.weight(1f), sinCorte = true)
            Texto("-" + formatoTiempo((r.duracionMs - r.posicionMs).coerceAtLeast(0)), tm(12, FontWeight.Medium, Color.White.copy(alpha = 0.6f)), sinCorte = true)
        }
    } else Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Texto(formatoTiempo(r.posicionMs), tm(12, color = p.secundario), sinCorte = true)
        deslizador(Modifier.weight(1f))
        Texto(formatoTiempo(r.duracionMs), tm(12, color = p.secundario), sinCorte = true)
    }
}

/** El volumen: bocina (silencio), deslizador (A y ←/→, de 5 en 5) y bocina alta. */
@Composable
private fun VolumenRp(motor: MotorMusica, estado: EstadoMusica, modifier: Modifier = Modifier) {
    val r = reproduccionQuieta(motor)
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        IconoMusica(AioIconos.VolumenBajo, "rp:silencio", if (r.silencio) LocalPaleta.current.acento else Color.White.copy(alpha = 0.7f), tamano = 30.dp, tamanoIcono = 16.dp) { motor.alternarSilencio() }
        DeslizadorEnfocable(
            "rp:volumen", r.volumen / 100f, estado, alPaso = { d -> motor.cambiarVolumen(motor.ahora.volumen + 5 * d) },
            alCambiar = { f -> motor.cambiarVolumen(Math.round(f * 100)) }, modifier = Modifier.weight(1f), color = Color.White.copy(alpha = 0.85f),
            riel = Color.White.copy(alpha = 0.22f),
        )
        AioIcono(AioIconos.Volumen, Color.White.copy(alpha = 0.7f), 16.dp)
    }
}

/** Aleatorio, anterior, pausa, siguiente y repetir. [grande]: el botón del centro es un círculo blanco (Barra). */
@Composable
private fun ControlesRp(motor: MotorMusica, circulo: Boolean, modifier: Modifier = Modifier) {
    val p = LocalPaleta.current
    val r = reproduccionQuieta(motor)
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (circulo) 22.dp else 30.dp)) {
        IconoMusica(AioIconos.Aleatorio, "rp:aleatorio", if (r.aleatorio) p.acento else Color.White.copy(alpha = 0.7f), tamano = 40.dp, tamanoIcono = 20.dp) { motor.alternarAleatorio() }
        IconoMusica(AioIconos.Anterior, "rp:anterior", Color.White, tamano = 48.dp, tamanoIcono = 30.dp, relleno = true) { motor.anterior() }
        if (circulo) BotonReproducir("rp:pausa", r.sonando, 64.dp, Color.White, Color.Black) { motor.alternarPausa() }
        else IconoMusica(if (r.sonando) AioIconos.Pausa else AioIconos.Jugar, "rp:pausa", Color.White, tamano = 64.dp, tamanoIcono = 42.dp, relleno = true) { motor.alternarPausa() }
        IconoMusica(AioIconos.Siguiente, "rp:siguiente", Color.White, tamano = 48.dp, tamanoIcono = 30.dp, relleno = true) { motor.siguiente() }
        Box {
            IconoMusica(AioIconos.Repetir, "rp:repetir", if (r.repetir != Repetir.No) p.acento else Color.White.copy(alpha = 0.7f), tamano = 40.dp, tamanoIcono = 20.dp) { motor.cambiarRepetir() }
            if (r.repetir == Repetir.Una) Texto("1", tm(10, FontWeight.Bold, p.acento), Modifier.align(Alignment.TopEnd).padding(top = 3.dp, end = 3.dp), sinCorte = true)
        }
    }
}

// ───────────── Tarjetas ─────────────

@Composable
private fun ReproduciendoTarjetas(motor: MotorMusica, estado: EstadoMusica) {
    val p = LocalPaleta.current
    val r = reproduccionQuieta(motor)
    val c = r.actual
    val lado = estado.letras || estado.cola
    Row(Modifier.fillMaxSize().padding(horizontal = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        // la portada con la canción y los controles
        Column(
            Modifier.width(if (lado) 440.dp else 560.dp).let { if (lado) it else it.weight(1f) }.fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            val tam = if (lado) 340.dp else 380.dp
            Column(Modifier.width(tam + 40.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconoMusica(AioIconos.FlechaIzquierda, "rp:cerrar", Color.White.copy(alpha = 0.8f), tamano = 32.dp, tamanoIcono = 18.dp) { estado.volver() }
                    r.desde?.let { Texto("Desde «${it.titulo}»", tm(12, FontWeight.Medium, Color.White.copy(alpha = 0.6f)), Modifier.padding(start = 8.dp), lineas = 1) }
                }
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    PortadaMusica(c?.portada, c?.id ?: "", c?.color, tam, 12.dp, Modifier.shadow(40.dp, RoundedCornerShape(12.dp)).opcionesDeCancion(c, estado))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Texto(c?.titulo ?: "No suena nada", tm(22, FontWeight.Bold, Color.White), lineas = 1)
                        Texto(c?.artista ?: "", tm(18, color = Color.White.copy(alpha = 0.65f)), lineas = 1)
                    }
                    if (c != null) {
                        val gusta = motor.esMeGusta(c.id)
                        IconoMusica(AioIconos.Corazon, "rp:megusta", if (gusta) p.acento else Color.White.copy(alpha = 0.75f), relleno = gusta, fondo = Color.White.copy(alpha = 0.12f)) { motor.alternarMeGusta(c) }
                        Spacer(Modifier.width(8.dp))
                        IconoMusica(AioIconos.MasOpciones, "rp:mas", Color.White.copy(alpha = 0.85f), fondo = Color.White.copy(alpha = 0.12f)) { estado.menu = MenuMusica(ObjetivoMenu.Cancion(c)) }
                    }
                }
                AvanceRp(motor, estado, Modifier.fillMaxWidth())
                ControlesRp(motor, circulo = false, Modifier.align(Alignment.CenterHorizontally))
                VolumenRp(motor, estado, Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    BotonPildoraRp("Letras", AioIconos.Microfono, "rp:letras", estado.letras) { estado.alternarLetras(EstiloMusica.Tarjetas) }
                    BotonPildoraRp("A continuación", AioIconos.Lista, "rp:cola", estado.cola) { estado.alternarCola(EstiloMusica.Tarjetas) }
                }
            }
        }
        if (lado) Box(Modifier.weight(1f).fillMaxHeight().padding(start = 50.dp, top = 30.dp, bottom = 10.dp)) {
            if (estado.letras) LetrasTarjetas(motor, estado) else ColaTarjetas(motor, estado)
        }
    }
}

/** Un botón de pastilla traslúcido (Letras, A continuación); [activo]: blanco. */
@Composable
private fun BotonPildoraRp(texto: String, icono: androidx.compose.ui.graphics.vector.ImageVector, clave: String, activo: Boolean, alElegir: () -> Unit) {
    Row(
        Modifier.accion(clave, 999.dp, alElegir = alElegir).clip(RoundedCornerShape(999.dp)).background(if (activo) Color.White else Color.White.copy(alpha = 0.14f))
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        val col = if (activo) Color.Black else Color.White
        AioIcono(icono, col, 16.dp)
        Texto(texto, tm(13, FontWeight.SemiBold, col), sinCorte = true)
    }
}

/** Las letras junto a la portada: grandes, a la izquierda, la actual blanca y las demás tenues; se desplazan solas. */
@Composable
private fun LetrasTarjetas(motor: MotorMusica, estado: EstadoMusica) {
    val v = motor.vistaLetras()
    val a = motor.ajustes
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val l = v.letra
            when {
                v.cancion == null -> AvisoLetras("No suena nada.")
                l == null -> AvisoLetras(if (v.carga == CargaMusica.Cargando) "Buscando la letra…" else v.mensaje ?: "No se encontró la letra de esta canción.")
                l.lineas.isEmpty() -> AvisoLetras("Esta canción no tiene letra.")
                else -> LetrasDesplazables(
                    v, l, a, tamano = 34f, colorActual = Color.White, colorOtras = Color.White.copy(alpha = 0.38f), desenfocar = true,
                    alElegirLinea = { i -> irALinea(motor, l, i) },
                )
            }
        }
        AjustesLetras(motor, estado, v)
    }
}

/** La cola junto a la portada: «A continuación», con aleatorio y repetir. */
@Composable
private fun ColaTarjetas(motor: MotorMusica, estado: EstadoMusica) {
    val r = reproduccionQuieta(motor)
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Texto("A continuación", tm(22, FontWeight.Bold, Color.White), Modifier.weight(1f), sinCorte = true)
            BotonPildoraRp("Aleatorio", AioIconos.Aleatorio, "cola:aleatorio", r.aleatorio) { motor.alternarAleatorio() }
            Spacer(Modifier.width(8.dp))
            BotonPildoraRp(if (r.repetir == Repetir.Una) "Repetir una" else "Repetir", AioIconos.Repetir, "cola:repetir", r.repetir != Repetir.No) { motor.cambiarRepetir() }
        }
        r.desde?.let { Texto("Desde «${it.titulo}»", tm(13, color = Color.White.copy(alpha = 0.6f)), Modifier.padding(bottom = 8.dp), lineas = 1) }
        Column(Modifier.weight(1f).verticalConDedo(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            FilasCola(motor, estado, r, oscuro = false)
        }
        if (r.siguientes.isNotEmpty()) Box(Modifier.padding(top = 10.dp)) {
            BotonPildoraRp("Quitar lo que sigue", AioIconos.Basura, "cola:limpiar", false) { motor.limpiarCola() }
        }
    }
}

// ───────────── Barra ─────────────

@Composable
private fun ReproduciendoBarra(motor: MotorMusica, estado: EstadoMusica) {
    val p = LocalPaleta.current
    val r = reproduccionQuieta(motor)
    val c = r.actual
    Column(Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Texto("REPRODUCIENDO DESDE", tm(11, FontWeight.Bold, Color.White.copy(alpha = 0.7f)), sinCorte = true)
                Texto(r.desde?.titulo ?: "Tu cola", texto(15.sp, FontWeight.Bold, Color.White, familia = p.letraTitulos), lineas = 1)
            }
            IconoMusica(AioIconos.Cerrar, "rp:cerrar", Color.White, tamano = 40.dp, tamanoIcono = 20.dp, fondo = Color.Black.copy(alpha = 0.3f)) { estado.volver() }
        }
        Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            PortadaMusica(c?.portada, c?.id ?: "", c?.color, 280.dp, 6.dp, Modifier.shadow(30.dp, RoundedCornerShape(6.dp)).opcionesDeCancion(c, estado))
            Column(Modifier.weight(1f).padding(bottom = 6.dp)) {
                Texto(c?.titulo ?: "No suena nada", tt(p, 60, FontWeight.Bold, Color.White), lineas = 2)
                Texto(c?.artista ?: "", tm(22, FontWeight.Medium, Color.White.copy(alpha = 0.75f)), lineas = 1)
            }
        }
        Spacer(Modifier.height(26.dp))
        AvanceRp(motor, estado, Modifier.fillMaxWidth(), tiemposAbajo = false)
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth()) {
            if (c != null) Row(Modifier.align(Alignment.CenterStart), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val gusta = motor.esMeGusta(c.id)
                IconoMusica(AioIconos.Corazon, "rp:megusta", if (gusta) p.acento else Color.White.copy(alpha = 0.8f), relleno = gusta) { motor.alternarMeGusta(c) }
                IconoMusica(AioIconos.MasOpciones, "rp:mas", Color.White.copy(alpha = 0.8f)) { estado.menu = MenuMusica(ObjetivoMenu.Cancion(c)) }
            }
            ControlesRp(motor, circulo = true, Modifier.align(Alignment.Center))
            Row(Modifier.align(Alignment.CenterEnd).width(300.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconoMusica(AioIconos.Microfono, "rp:letras", Color.White.copy(alpha = 0.8f)) { estado.alternarLetras(EstiloMusica.Barra) }
                IconoMusica(AioIconos.Lista, "rp:cola", Color.White.copy(alpha = 0.8f)) { estado.alternarCola(EstiloMusica.Barra) }
                VolumenRp(motor, estado, Modifier.weight(1f))
            }
        }
    }
}

// ───────────── Letras ─────────────

@Composable
private fun AvisoLetras(texto: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Texto(texto, tm(18, FontWeight.SemiBold, Color.White.copy(alpha = 0.7f))) }
}

/** La clave en el mapa de enfoque de un renglón elegible de la letra (más su número). */
private const val ClaveLinea = "letra:linea:"

/**
 * Las líneas de la letra, que se desplazan solas para dejar la actual a un tercio del alto. [colorActual] la que se canta;
 * [colorOtras] las demás (o las que vienen, si [colorCantadas] no es null); [desenfocar]: las lejanas se desenfocan un
 * poco. Con tiempos por palabra, la actual se va llenando palabra por palabra.
 *
 * Si la letra está sincronizada y hay [alElegirLinea], cada renglón se puede elegir (clic, o la cruceta y A) para llevar la
 * canción a donde empieza. Mientras la cruceta recorre los renglones, la letra deja de seguir a la canción; al elegir uno
 * (o al salir de la letra) vuelve a seguirla.
 */
@Composable
internal fun LetrasDesplazables(
    v: VistaLetrasMusica, l: LetraMusica, a: AjustesMusica, tamano: Float, colorActual: Color, colorOtras: Color,
    colorCantadas: Color? = null, desenfocar: Boolean = false, modifier: Modifier = Modifier,
    alElegirLinea: ((Int) -> Unit)? = null,
) {
    val tam = tamano * (1f + 0.1f * a.tamanoLetras)
    val scroll = rememberScrollState()
    val tops = remember(l) { HashMap<Int, Pair<Float, Int>>() }
    var alto by remember { mutableStateOf(0) }
    val mapa = LocalMapaEnfoque.current
    // ¿la cruceta anda por los renglones? (el clic no enfoca, así que con el ratón la letra siempre sigue a la canción)
    val explorando by remember(mapa) { derivedStateOf { mapa?.enfocado?.toString()?.startsWith(ClaveLinea) == true } }
    var elegida by remember { mutableStateOf<Any?>(null) }
    val siguiendo = !explorando || mapa?.enfocado == elegida
    LaunchedEffect(v.lineaActual, alto, tam, siguiendo) {
        if (!siguiendo) return@LaunchedEffect
        val t = tops[v.lineaActual.coerceAtLeast(0)] ?: return@LaunchedEffect
        scroll.animateScrollTo((t.first + t.second / 2f - alto / 3f).toInt().coerceAtLeast(0))
    }
    val elegibles = alElegirLinea != null && l.sincronizada
    Box(modifier.fillMaxSize().onSizeChanged { alto = it.height }.verticalConDedo(scroll)) {
        Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), verticalArrangement = Arrangement.spacedBy((tam * 0.55f).dp)) {
            l.lineas.forEachIndexed { i, ln ->
                val d = i - v.lineaActual
                val actual = !l.sincronizada || d == 0
                val elegir = alElegirLinea?.takeIf { elegibles && ln.inicioMs != null }
                val encima = remember { MutableInteractionSource() }
                // con el ratón encima, el renglón se aclara y deja de estar borroso: así se ve que se puede elegir
                val raton by encima.collectIsHoveredAsState()
                val sobre = elegir != null && raton
                val color = when {
                    actual -> colorActual
                    sobre -> colorActual.copy(alpha = 0.85f)
                    colorCantadas != null && d < 0 -> colorCantadas
                    else -> colorOtras
                }
                val desenfoque = if (desenfocar && l.sincronizada && d != 0 && !sobre) minOf(2.5f, 0.6f * kotlin.math.abs(d)) else 0f
                Column(
                    Modifier.fillMaxWidth().onGloballyPositioned { tops[i] = it.positionInParent().y to it.size.height }
                        .let { m ->
                            if (elegir == null) m
                            else {
                                val clave = ClaveLinea + i
                                m.accion(clave, 10.dp, separacion = 0.dp) { elegida = clave; elegir(i) }
                                    .hoverable(encima).pointerHoverIcon(PointerIcon.Hand)
                            }
                        },
                ) {
                    Box(Modifier.let { if (desenfoque > 0.05f) it.blur(desenfoque.dp) else it }) {
                        if (l.sincronizada && d == 0 && ln.palabras.isNotEmpty()) {
                            val siguiente = l.lineas.getOrNull(i + 1)?.inicioMs
                            val t = buildAnnotatedString {
                                ln.palabras.forEachIndexed { k, pa ->
                                    val av = avancePalabra(ln, k, v.posicionMs, siguiente)
                                    withStyle(SpanStyle(color = if (av > 0.5f) colorActual else colorActual.copy(alpha = 0.45f))) { append(pa.texto.trim() + if (k < ln.palabras.lastIndex) " " else "") }
                                }
                            }
                            Texto(t, tm(0, FontWeight.ExtraBold).copy(fontSize = tam.sp, lineHeight = (tam * 1.2f).sp), Modifier.fillMaxWidth())
                        } else {
                            Texto(ln.texto.ifBlank { "♪" }, tm(0, FontWeight.ExtraBold, color).copy(fontSize = tam.sp, lineHeight = (tam * 1.2f).sp), Modifier.fillMaxWidth())
                        }
                    }
                    if (a.traduccion && !ln.traduccion.isNullOrBlank()) {
                        Texto(ln.traduccion, tm(0, FontWeight.Medium, color.copy(alpha = color.alpha * 0.75f)).copy(fontSize = (tam * 0.5f).sp), Modifier.fillMaxWidth())
                    }
                }
            }
            Spacer(Modifier.height(240.dp))
        }
    }
}

/**
 * Lleva la canción a donde empieza el renglón [i] de [l] (con el ajuste de sincronía de la canción) y, si estaba en pausa o
 * detenida, la hace sonar desde ahí.
 */
internal fun irALinea(motor: MotorMusica, l: LetraMusica, i: Int) {
    val inicio = l.lineas.getOrNull(i)?.inicioMs ?: return
    motor.irA((inicio + l.desfaseMs).coerceAtLeast(0))
    if (!motor.ahora.sonando) motor.reanudar()
}

/** Los ajustes de la letra que suena: sincronía, tamaño, traducción y buscarla otra vez. */
@Composable
internal fun AjustesLetras(motor: MotorMusica, estado: EstadoMusica, v: VistaLetrasMusica, claro: Boolean = true) {
    val a = motor.ajustes
    val l = v.letra
    val despachador = com.aio.entrada.LocalDespachador.current
    val fondo = if (claro) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.25f)
    @Composable
    fun Chip(texto: String, clave: String, activo: Boolean = false, alElegir: () -> Unit) {
        Box(
            Modifier.accion(clave, 999.dp, alElegir = alElegir).clip(RoundedCornerShape(999.dp)).background(if (activo) Color.White else fondo)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) { Texto(texto, tm(12, FontWeight.SemiBold, if (activo) Color.Black else Color.White), sinCorte = true) }
    }
    // si no caben, los chips pasan al renglón de abajo
    com.aio.ui.FilaCss(Modifier.fillMaxWidth().padding(top = 10.dp), separacion = 8.dp, envolver = true) {
        if (l != null) {
            Texto(l.fuente.titulo + if (l.sincronizada) " · sincronizada" else "", tm(12, color = Color.White.copy(alpha = 0.6f)), Modifier.padding(end = 6.dp), sinCorte = true)
            if (l.sincronizada) {
                Chip("−0.5 s", "letra:sinc-") { motor.ajustarSincronia(-500) }
                Texto("%+.1f s".format(java.util.Locale.US, l.desfaseMs / 1000.0), tm(12, FontWeight.SemiBold, Color.White), sinCorte = true)
                Chip("+0.5 s", "letra:sinc+") { motor.ajustarSincronia(500) }
            }
            Chip("A−", "letra:tam-") { motor.cambiarAjustes { it.copy(tamanoLetras = (it.tamanoLetras - 1).coerceAtLeast(-2)) } }
            Chip("A+", "letra:tam+") { motor.cambiarAjustes { it.copy(tamanoLetras = (it.tamanoLetras + 1).coerceAtMost(4)) } }
            Chip("Traducción", "letra:traduccion", a.traduccion) {
                if (!a.traduccion) estado.aviso = "Al traducir, la letra se envía al traductor público de Google. Se apaga aquí mismo."
                motor.cambiarAjustes { it.copy(traduccion = !it.traduccion) }
            }
        }
        if (v.cancion != null) {
            Chip("Buscar otra vez", "letra:otra") { motor.buscarLetraOtraVez() }
            // por si la búsqueda automática no la halla (p. ej. el nombre está mal escrito): con el control, el teclado de AIO
            Chip("Buscar por nombre", "letra:nombre") {
                estado.buscarLetra = BuscarLetraMusica(conMando = despachador?.aparato == com.aio.entrada.Aparato.Control)
            }
        }
    }
}

/**
 * Las letras de Barra: ocupan el contenido sobre el color de la portada; lo ya cantado y lo que se canta en blanco, lo que
 * viene en oscuro.
 */
@Composable
internal fun LetrasBarra(motor: MotorMusica, estado: EstadoMusica) {
    val v = motor.vistaLetras()
    val a = motor.ajustes
    val c = v.cancion
    val base = colorMusica(c?.id ?: "", c?.color)
    val fondo = oscurecerMusica(colorDePortada(c?.portada, base))
    val p = LocalPaleta.current
    PrimerEnfoque("letra:tam+")
    Column(Modifier.fillMaxSize().clip(RoundedCornerShape(p.radioPanel)).background(fondo).padding(horizontal = 48.dp, vertical = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Texto("Letras", tt(p, 14, FontWeight.Bold, Color.White.copy(alpha = 0.75f)), sinCorte = true)
                Texto(c?.let { "${it.titulo} · ${it.artista}" } ?: "", tm(13, color = Color.White.copy(alpha = 0.75f)), lineas = 1)
            }
            IconoMusica(AioIconos.Cerrar, "letra:cerrar", Color.White, fondo = Color.Black.copy(alpha = 0.2f)) { estado.letras = false }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val l = v.letra
            when {
                c == null -> AvisoLetras("No suena nada.")
                l == null -> AvisoLetras(if (v.carga == CargaMusica.Cargando) "Buscando la letra…" else v.mensaje ?: "No se encontró la letra de esta canción.")
                l.lineas.isEmpty() -> AvisoLetras("Esta canción no tiene letra.")
                else -> LetrasDesplazables(
                    v, l, a, tamano = 30f, colorActual = Color.White, colorOtras = Color.Black.copy(alpha = 0.72f), colorCantadas = Color.White.copy(alpha = 0.7f),
                    alElegirLinea = { i -> irALinea(motor, l, i) },
                )
            }
        }
        AjustesLetras(motor, estado, v, claro = false)
    }
}

// ───────────── Cola ─────────────

/** Clic derecho (o el dedo quieto) sobre algo que es [c]: sus opciones. */
private fun Modifier.opcionesDeCancion(c: CancionMusica?, estado: EstadoMusica): Modifier =
    if (c == null) this else clicDerecho { pt -> estado.menu = MenuMusica(ObjetivoMenu.Cancion(c), ancla = pt) }

/** «Sonando» y «A continuación»: A pone una canción de la cola; RB o clic derecho, sus opciones. */
@Composable
internal fun FilasCola(motor: MotorMusica, estado: EstadoMusica, r: VistaReproduccion, oscuro: Boolean) {
    val p = LocalPaleta.current
    val mapa = LocalMapaEnfoque.current
    val secundario = if (oscuro) p.secundario else Color.White.copy(alpha = 0.6f)
    @Composable
    fun Fila(c: CancionMusica, i: Int, actual: Boolean) {
        val clave = "cola:$i"
        LocalObjetivos.current?.put(clave, ObjetivoMenu.Cancion(c))
        val enfocado = mapa?.enfocado == clave
        Row(
            Modifier.fillMaxWidth().height(56.dp).accion(clave, 6.dp) { motor.reproducirDeCola(i) }.clip(RoundedCornerShape(6.dp))
                .background(if (enfocado) (if (oscuro) p.foco else Color.White.copy(alpha = 0.18f)) else Color.Transparent)
                .opcionesDeCancion(c, estado)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            PortadaMusica(c.portada, c.id, c.color, 40.dp, 4.dp)
            Column(Modifier.weight(1f)) {
                // sobre la portada desenfocada el acento puede no leerse: ahí lo dice la bocina
                Texto(c.titulo, tm(14, if (actual) FontWeight.Bold else FontWeight.Medium, if (actual && oscuro) p.acento else Color.White), lineas = 1)
                Texto(c.artista, tm(12, color = secundario), lineas = 1)
            }
            if (actual) AioIcono(com.aio.ui.rellenar(AioIconos.Volumen), if (oscuro) p.acento else Color.White, 15.dp)
            Texto(if (c.duracionSeg > 0) c.duracion else "", tm(12, color = secundario), sinCorte = true)
        }
    }
    r.actual?.let {
        Texto("Sonando", tm(14, FontWeight.Bold, Color.White), Modifier.padding(top = 4.dp, bottom = 4.dp), sinCorte = true)
        Fila(it, r.indice, true)
    }
    if (r.siguientes.isNotEmpty()) {
        Texto("A continuación", tm(14, FontWeight.Bold, Color.White), Modifier.padding(top = 14.dp, bottom = 4.dp), sinCorte = true)
        r.siguientes.forEachIndexed { k, c -> Fila(c, r.indice + 1 + k, false) }
    } else Texto("No hay nada más en la cola.", tm(13, color = secundario), Modifier.padding(top = 14.dp))
}

/** El panel de la cola a la derecha (Barra). */
@Composable
internal fun PanelColaBarra(motor: MotorMusica, estado: EstadoMusica, modifier: Modifier = Modifier) {
    val p = LocalPaleta.current
    val r = reproduccionQuieta(motor)
    Column(modifier.fillMaxHeight().clip(RoundedCornerShape(p.radioPanel)).background(p.panel).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Texto("Cola", tt(p, 18), Modifier.weight(1f), sinCorte = true)
            if (r.siguientes.isNotEmpty()) Box(
                Modifier.accion("cola:limpiar", 999.dp) { motor.limpiarCola() }.clip(RoundedCornerShape(999.dp)).padding(horizontal = 10.dp, vertical = 6.dp),
            ) { Texto("Quitar lo que sigue", tm(12, FontWeight.SemiBold, p.secundario), sinCorte = true) }
            IconoMusica(AioIconos.Cerrar, "cola:cerrar", p.secundario, tamano = 32.dp, tamanoIcono = 16.dp) { estado.cola = false }
        }
        Column(Modifier.weight(1f).verticalConDedo(rememberScrollState()).padding(top = 8.dp)) { FilasCola(motor, estado, r, oscuro = true) }
    }
}
