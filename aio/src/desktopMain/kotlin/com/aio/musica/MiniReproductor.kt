package com.aio.musica

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.Boton
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.MapaEnfoque
import com.aio.entrada.TipoEvento
import com.aio.entrada.accion
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.SonidosNavegacion
import com.aio.ui.Texto

/*
 * El mini reproductor acompaña por toda la app, siempre en el mismo lugar (arriba a la derecha):
 *
 * - Guardado, solo se asoma una etiqueta con la canción ([EtiquetaMini]): cuelga del borde de arriba y mide lo que todas
 *   las páginas dejan libre ahí, así que no tapa nada. No toma el enfoque: se navega como si no estuviera.
 * - Desplegado (L3 o M mantenidos con su círculo, o un clic en la etiqueta), una ventanita horizontal del tamaño de un
 *   aviso. Mientras está así, el control solo se mueve entre sus botones: A, B y la cruceta no llegan a la pantalla de
 *   atrás. Se guarda solo a los [EsperaMiniMs] sin tocarlo, con B, manteniendo L3 otra vez o con un clic fuera. Su ✕ quita
 *   también la etiqueta, hasta volver a abrirlo. «Ver cola» despliega hacia abajo lo que sigue.
 */

/** Cuánto se queda desplegado sin tocarlo (con la cola abierta no se guarda solo). */
const val EsperaMiniMs = 8_000L

/** Alto de la etiqueta asomada: lo que las páginas dejan libre arriba (MargenSuperior). */
private val AltoEtiquetaMini = 20.dp

/**
 * Lo que se asoma del mini reproductor guardado: si suena, la canción y con qué se abre. [boton]: «L3» o «M».
 */
@Composable
fun EtiquetaMini(motor: MotorMusica, boton: String, modifier: Modifier = Modifier, alAbrir: () -> Unit) {
    val r = reproduccionQuieta(motor)
    val c = r.actual ?: return
    val p = paletaDe(motor.ajustes.estilo)
    val forma = RoundedCornerShape(bottomStart = 10.dp, bottomEnd = 10.dp)
    Row(
        modifier.padding(end = 24.dp).height(AltoEtiquetaMini).widthIn(max = 300.dp).clip(forma).background(Color(0xFF16181E).copy(alpha = 0.94f))
            .clicSuelto(alAbrir).padding(horizontal = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        AioIcono(if (r.sonando) AioIconos.Musica else AioIconos.Pausa, if (r.sonando) p.acento else Color.White.copy(alpha = 0.6f), 11.dp)
        Texto("${c.titulo} · ${c.artista}", tm(11, FontWeight.SemiBold, Color.White.copy(alpha = 0.88f)), Modifier.weight(1f, fill = false), lineas = 1)
        Texto(boton, tm(9, FontWeight.ExtraBold, Color.White.copy(alpha = 0.55f)), sinCorte = true)
    }
}

/** Ancho del mini reproductor (un poco más que un aviso, para que quepan sus botones en una fila). */
val AnchoMiniReproductor = 452.dp

/**
 * [cinePausado]: Cine se detuvo por la música (en imagen en imagen) y sigue solo al pausarla. [alAbrirMusica]: lleva a la
 * sección Música con la pantalla de reproducción.
 */
@Composable
fun MiniReproductor(
    motor: MotorMusica,
    estado: EstadoMusica,
    cinePausado: Boolean,
    alAbrirMusica: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val r = reproduccionQuieta(motor)
    val c = r.actual
    // sin nada cargado (se detuvo o se vació la cola) se cierra solo
    LaunchedEffect(c == null) { if (c == null) estado.cerrarMini() }
    c ?: return
    val p = paletaDe(motor.ajustes.estilo)
    val mapa = remember { MapaEnfoque().apply { enfocado = "mini:pausa" } }
    // se guarda solo: cada botón, clic o movimiento del mouse sobre él vuelve a contar
    var toques by remember { mutableIntStateOf(0) }
    LaunchedEffect(toques, estado.miniCola) {
        if (estado.miniCola) return@LaunchedEffect
        kotlinx.coroutines.delay(EsperaMiniMs)
        estado.cerrarMini()
    }
    AnotarMapa(estado, mapa)
    ManejarEntrada(encima = true) { e ->
        toques++
        when (e.boton) {
            // el menú lateral se sigue abriendo (al abrirlo, AIO guarda el mini)
            Boton.Guia, Boton.Menu -> return@ManejarEntrada false
            Boton.Arriba, Boton.Abajo, Boton.Izquierda, Boton.Derecha -> {
                if (e.baja && mapa.mover(e.boton)) SonidosNavegacion.mover()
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
            Boton.X -> motor.ahora.actual?.let { motor.alternarMeGusta(it) }
            else -> Unit
        }
        true
    }
    CompositionLocalProvider(LocalMapaEnfoque provides mapa, LocalPaleta provides p) {
        // un clic fuera lo guarda (sin tocar lo de atrás)
        Box(modifier.fillMaxSize().clicSuelto { estado.cerrarMini() }) {
            val forma = RoundedCornerShape(20.dp)
            Column(
                Modifier.align(Alignment.TopEnd).padding(top = 20.dp, end = 24.dp).width(AnchoMiniReproductor)
                    .shadow(28.dp, forma).clip(forma).background(Color(0xFF16181E).copy(alpha = 0.97f)).border(1.dp, Color.White.copy(alpha = 0.1f), forma)
                    .clicSuelto { }
                    .pointerInput(Unit) { awaitPointerEventScope { while (true) { awaitPointerEvent(PointerEventPass.Initial); toques++ } } },
            ) {
                Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PortadaMusica(c.portada, c.id, c.color, 46.dp, 8.dp)
                        Column(Modifier.weight(1f)) {
                            Texto(c.titulo, tm(14, FontWeight.Bold, Color.White), lineas = 1)
                            Texto(
                                if (cinePausado) "${c.artista} · Cine en pausa: sigue al pausar la música" else c.artista,
                                tm(12, color = Color.White.copy(alpha = 0.6f)), lineas = 1,
                            )
                        }
                        TiempoMini(motor)
                        BotonMini(AioIconos.PantallaCompleta, "mini:abrir", tamanoIcono = 15.dp) { estado.cerrarMini(); alAbrirMusica() }
                        BotonMini(AioIconos.Cerrar, "mini:cerrar", tamanoIcono = 15.dp) { estado.quitarMini() }
                    }
                    AvanceMini(motor, p.acento)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        BotonMini(AioIconos.Anterior, "mini:anterior", relleno = true) { motor.anterior() }
                        BotonMini(AioIconos.Deshacer, "mini:atrasar", texto = "10") { motor.adelantar(-10) }
                        Box(
                            Modifier.size(40.dp).accion("mini:pausa", 20.dp) { motor.alternarPausa() }.clip(CircleShape).background(Color.White),
                            contentAlignment = Alignment.Center,
                        ) { AioIcono(com.aio.ui.rellenar(if (r.sonando) AioIconos.Pausa else AioIconos.Jugar), Color.Black, 18.dp) }
                        BotonMini(AioIconos.Rehacer, "mini:adelantar", texto = "10") { motor.adelantar(10) }
                        BotonMini(AioIconos.Siguiente, "mini:siguiente", relleno = true) { motor.siguiente() }
                        Box(Modifier.width(1.dp).height(22.dp).background(Color.White.copy(alpha = 0.15f)))
                        BotonMini(AioIconos.VolumenBajo, "mini:bajar", texto = "−") { motor.cambiarVolumen(motor.ahora.volumen - 10) }
                        BotonMini(AioIconos.Volumen, "mini:subir", texto = "+") { motor.cambiarVolumen(motor.ahora.volumen + 10) }
                        BotonMini(AioIconos.Volumen, "mini:silencio", color = if (r.silencio) p.acento else Color.White, tachado = true) { motor.alternarSilencio() }
                        Box(Modifier.width(1.dp).height(22.dp).background(Color.White.copy(alpha = 0.15f)))
                        Row(
                            Modifier.accion("mini:cola", 999.dp) { estado.miniCola = !estado.miniCola }.clip(RoundedCornerShape(999.dp)).background(if (estado.miniCola) Color.White else Color.White.copy(alpha = 0.1f))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val col = if (estado.miniCola) Color.Black else Color.White
                            AioIcono(AioIconos.Lista, col, 15.dp)
                            Texto("Cola", tm(12, FontWeight.Bold, col), sinCorte = true)
                        }
                    }
                    Texto(
                        if (r.silencio) "Silenciado" else "Volumen ${r.volumen} %",
                        tm(11, color = Color.White.copy(alpha = 0.45f)), Modifier.align(Alignment.End), sinCorte = true,
                    )
                }
                AnimatedVisibility(estado.miniCola, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                    ColaMini(motor, r, estado)
                }
            }
        }
    }
}

/** «1:42 / 3:58» (lo único que cambia cada segundo: aparte, para no volver a dibujar todo). */
@Composable
private fun TiempoMini(motor: MotorMusica) {
    val r = motor.vistaReproduccion()
    Texto("${formatoTiempo(r.posicionMs)} / ${formatoTiempo(r.duracionMs)}", tm(11, color = Color.White.copy(alpha = 0.55f)), sinCorte = true)
}

@Composable
private fun AvanceMini(motor: MotorMusica, acento: Color) {
    val r = motor.vistaReproduccion()
    Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.15f))) {
        Box(Modifier.fillMaxWidth(r.progreso).height(3.dp).background(acento))
    }
}

/** Un botón del mini: ícono (con un número o signo chico debajo si hace falta). */
@Composable
private fun BotonMini(
    icono: ImageVector, clave: String, color: Color = Color.White, tamanoIcono: Dp = 18.dp, texto: String? = null,
    relleno: Boolean = false, tachado: Boolean = false, alElegir: () -> Unit,
) {
    Box(Modifier.size(34.dp).accion(clave, 17.dp, alElegir = alElegir).clip(CircleShape), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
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
    Column(Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.25f)).padding(horizontal = 8.dp, vertical = 8.dp)) {
        Row(Modifier.padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Texto("A continuación", tm(13, FontWeight.Bold, Color.White), Modifier.weight(1f), sinCorte = true)
            Texto("${r.siguientes.size} ${if (r.siguientes.size == 1) "canción" else "canciones"}", tm(11, color = Color.White.copy(alpha = 0.5f)), sinCorte = true)
        }
        Column(Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState())) {
            if (r.siguientes.isEmpty()) Texto("No hay nada más en la cola.", tm(12, color = Color.White.copy(alpha = 0.5f)), Modifier.padding(8.dp))
            r.siguientes.forEachIndexed { k, s ->
                val i = r.indice + 1 + k
                val clave = "mini:cola:$i"
                val enfocado = mapa?.enfocado == clave
                Row(
                    Modifier.fillMaxWidth().height(48.dp).accion(clave, 8.dp, anillo = false) { motor.reproducirDeCola(i); estado.miniCola = false; mapa?.enfocado = "mini:pausa" }.clip(RoundedCornerShape(8.dp)).background(if (enfocado) Color.White.copy(alpha = 0.14f) else Color.Transparent)
                        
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
