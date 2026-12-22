package com.aio.cine

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.cine.calendario.CalendarioCine
import com.aio.cine.calendario.CalendarioCinePantalla
import com.aio.entrada.Boton
import com.aio.entrada.EventoEntrada
import com.aio.entrada.LocalDespachador
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.ManejarMapa
import com.aio.entrada.MapaEnfoque
import com.aio.entrada.ReglaMantener
import com.aio.entrada.TiemposMantener
import com.aio.entrada.TipoEvento
import com.aio.shell.FilaPistas
import com.aio.shell.Pista
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.CajaCss
import com.aio.ui.FilaCss
import com.aio.ui.Kbd
import com.aio.ui.SonidosNavegacion
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.texto

/**
 * La densidad de la ventana (sin la escala de 1440 de AIO): la usa el motor para lo que dibuja Nuvio (el
 * reproductor y sus diálogos). La pone AppAio.
 */
val LocalDensidadVentana = staticCompositionLocalOf<Density?> { null }

/** La clave de la fila de pestañas en el enfoque de cada pantalla. */
internal const val FilaPestanas = "pestanas"

/** Dónde empieza lo de cada pantalla con título (debajo de las pestañas), como en la app de Apple TV. */
internal val ArribaContenido = 200.tv

/** Lo que las pantallas de Cine comparten: el motor, el estado y el calendario. */
internal class ContextoCine(val motor: MotorCine, val estado: EstadoCine, val calendario: CalendarioCine, val abrirAjustes: () -> Unit, val abrirClaves: () -> Unit) {
    fun reproducir(p: PedidoReproduccion) = estado.abrir(PantallaCine.Fuentes(motor.pedirFuentes(p)))

    /** Sigue viendo donde te quedaste (o abre la ficha, si así está en Configuración › Cine › Seguir viendo). */
    fun reanudar(s: SeguirViendoCine) {
        if (s.abrirFicha) { estado.abrirFicha(s.titulo); return }
        val ep = s.temporada?.let { t -> EpisodioCine(s.videoId, t, s.episodio ?: 0, s.tituloEpisodio ?: "") }
        reproducir(PedidoReproduccion(s.titulo, ep, s.posicionMs.takeIf { it > 0 }))
    }

    /** «Seguir» / «Quitar del calendario», y lo dice abajo. */
    fun alternarCalendario(t: TituloCine) {
        val quedo = calendario.alternar(t)
        estado.aviso = if (quedo) "«${t.nombre}» está en tu calendario" else "«${t.nombre}» ya no está en tu calendario"
    }
}

/**
 * La sección Cine, con el aspecto y el comportamiento de NuvioTVOS (la app de Apple TV): las pestañas arriba (LT/RT, la
 * cruceta o el ratón) y lo de la pestaña o, encima, una ficha, una persona, las fuentes o el reproductor (B regresa).
 *
 * [alSalir]: B en la raíz de una pestaña (la app abre el menú lateral). [reproductorAfuera]: el reproductor lo compone quien
 * llama (AppAio lo mantiene vivo aunque cambies de sección, para la imagen en imagen) y aquí solo se atienden sus botones.
 * [hora]: la hora de arriba a la derecha.
 */
@Composable
fun SeccionCine(
    motor: MotorCine,
    estado: EstadoCine,
    calendario: CalendarioCine,
    modifier: Modifier = Modifier,
    alSalir: () -> Unit = {},
    abrirAjustes: () -> Unit = {},
    abrirClaves: () -> Unit = {},
    hora: String? = null,
    reproductorAfuera: Boolean = false,
) {
    val arriba = estado.arriba
    if (arriba is PantallaCine.Reproductor) {
        ReproductorCine(motor, estado, arriba, alojar = !reproductorAfuera)
        return
    }
    val c = androidx.compose.runtime.remember(motor, estado, calendario, abrirAjustes, abrirClaves) { ContextoCine(motor, estado, calendario, abrirAjustes, abrirClaves) }
    // atrás de cada pantalla: LT/RT pestañas, B regresa, Y busca. LB y RB nunca sacan de donde estás.
    ManejarEntrada { e -> manejarCine(e, estado, alSalir) }
    BoxWithConstraints(modifier.fillMaxSize().background(FondoCine).clipToBounds()) {
        CompositionLocalProvider(LocalAnchoCine provides maxWidth) {
            when (arriba) {
                null -> {
                    val foco = estado.enfoque(estado.pestana)
                    when (estado.pestana) {
                        PestanaCine.Inicio -> InicioCine(c, foco)
                        PestanaCine.Buscar -> BuscarCine(c, foco)
                        PestanaCine.Biblioteca -> BibliotecaCine(c, foco)
                        PestanaCine.Calendario -> CalendarioCinePantalla(c, foco)
                    }
                    PestanasCine(c, foco, hora, Modifier.align(Alignment.TopCenter))
                }
                is PantallaCine.Ficha -> FichaTituloCine(c, arriba, estado.enfoque(arriba))
                is PantallaCine.Persona -> PaginaPersona(c, arriba.persona, estado.enfoque(arriba))
                is PantallaCine.Compania -> PaginaCompania(c, arriba.compania, estado.enfoque(arriba))
                is PantallaCine.Carpeta -> PaginaCarpeta(c, arriba, estado.enfoque(arriba))
                PantallaCine.Sugerencias -> PaginaSugerencias(c, estado.enfoque(arriba))
                PantallaCine.Colecciones -> PaginaConMapa("Colecciones", estado, arriba) { ColeccionesCine(motor, estado, it) }
                PantallaCine.Descargas -> PaginaConMapa("Descargas", estado, arriba) { DescargasCine(motor, estado, it) }
                PantallaCine.Complementos -> PaginaConMapa("Complementos", estado, arriba) { ComplementosCine(motor, estado, it) }
                is PantallaCine.Fuentes -> motor.Fuentes(arriba.clave, estado.navegacion(arriba)) { v, a -> FuentesCine(v, a, estado.enfoque(arriba)) }
                is PantallaCine.Reproductor -> Unit
            }
        }
        estado.aviso?.let { AvisoCine(it) { estado.aviso = null } }
    }
}

/** Los botones de Cine que ninguna pantalla usó: LT/RT pestañas, B atrás (o el menú lateral) e Y Buscar. */
private fun manejarCine(e: EventoEntrada, estado: EstadoCine, alSalir: () -> Unit): Boolean {
    if (e.tipo != TipoEvento.Pulsar) return false
    return when (e.boton) {
        Boton.LT, Boton.RT -> {
            if (estado.pila.isEmpty()) { estado.moverPestana(if (e.boton == Boton.LT) -1 else 1); SonidosNavegacion.mover() }
            true
        }
        Boton.B -> {
            SonidosNavegacion.atrasSuave()
            if (!estado.volver()) alSalir()
            true
        }
        Boton.Y -> {
            if (estado.pila.isEmpty() && estado.pestana != PestanaCine.Buscar) { estado.pestana = PestanaCine.Buscar; SonidosNavegacion.elegirSuave(); true } else false
        }
        // LB y RB no hacen nada que saque de aquí
        Boton.LB, Boton.RB -> true
        else -> false
    }
}

private val PestanaCine.icono: ImageVector get() = when (this) {
    PestanaCine.Inicio -> IconosCine.Casa
    PestanaCine.Buscar -> AioIconos.Buscar
    PestanaCine.Biblioteca -> IconosCine.Monton
    PestanaCine.Calendario -> IconosCine.Calendario
}

/** Las pestañas como fila de enfoque (la primera de cada pantalla): se entra a la elegida. */
internal fun filaPestanas(estado: EstadoCine) = FilaFoco(FilaPestanas, PestanaCine.entries.size + 1, entrada = estado.pestana.ordinal, siempreEntrada = true)

/** A en las pestañas: Configuración se abre; en las demás, el enfoque baja a lo de la pestaña. */
internal fun elegirPestana(c: ContextoCine, foco: EnfoqueFilas, i: Int) {
    if (i == PestanaCine.entries.size) c.abrirAjustes() else foco.mover(Boton.Abajo)
}

/**
 * Las pestañas: una cápsula de vidrio arriba al centro; la elegida, más clara, y con el enfoque, blanca. Al pasar el enfoque
 * por ellas cambia la pantalla de atrás, como en tvOS. A sus lados, LT y RT; a la derecha de todo, la hora. «Configuración»
 * es la última: abre Configuración › Cine de AIO (LT/RT no llegan a ella).
 */
@Composable
private fun PestanasCine(c: ContextoCine, foco: EnfoqueFilas, hora: String?, modifier: Modifier = Modifier) {
    val estado = c.estado
    val enfocada = foco.fila == FilaPestanas
    val i = foco.indice(FilaPestanas)
    // pasar por una pestaña la elige; su pantalla se queda con el enfoque en las pestañas
    LaunchedEffect(enfocada, i) {
        val p = PestanaCine.entries.getOrNull(i)
        if (enfocada && !foco.porRaton && p != null && p != estado.pestana) irAPestana(estado, p)
    }
    Box(modifier.fillMaxWidth().padding(top = 46.tv).height(68.tv)) {
        Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.tv)) {
            Kbd("LT")
            Row(
                Modifier.height(68.tv).clip(CircleShape).background(Color(0xFF3A3F4A).copy(alpha = 0.62f))
                    .drawBehind { drawRoundRect(Color.White.copy(alpha = 0.18f), cornerRadius = CornerRadius(size.height / 2), style = Stroke(1.dp.toPx())) }
                    .padding(horizontal = 7.tv),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PestanaCine.entries.forEachIndexed { k, p ->
                    Pestana(p.titulo, p.icono, elegida = p == estado.pestana, enfocada = enfocada && i == k, Modifier.pestanaRaton(foco, k) { if (p != estado.pestana) irAPestana(estado, p) else foco.mover(Boton.Abajo) })
                }
                Pestana("Configuración", AioIconos.Engrane, elegida = false, enfocada = enfocada && i == PestanaCine.entries.size, Modifier.pestanaRaton(foco, PestanaCine.entries.size) { c.abrirAjustes() })
            }
            Kbd("RT")
        }
        if (hora != null) Texto(hora, letra(26, FontWeight.SemiBold, Color.White.copy(alpha = 0.92f)), Modifier.align(Alignment.CenterEnd).padding(end = 80.tv), sinCorte = true)
    }
}

/** Cambia de pestaña con el enfoque en las pestañas (el de la otra pantalla se queda donde estaba al bajar). */
private fun irAPestana(estado: EstadoCine, p: PestanaCine) {
    estado.enfoque(p).enfocar(FilaPestanas, p.ordinal)
    estado.pestana = p
}

@Composable
private fun Modifier.pestanaRaton(foco: EnfoqueFilas, i: Int, alElegir: () -> Unit): Modifier = this.controlRaton(foco, FilaPestanas, i, alElegir)

@Composable
private fun Pestana(t: String, icono: ImageVector, elegida: Boolean, enfocada: Boolean, modifier: Modifier) {
    val a by animateFloatAsState(if (enfocada) 1f else 0f, MovimientoCine.foco(), label = "pestana")
    val b by animateFloatAsState(if (elegida) 1f else 0f, MovimientoCine.foco(), label = "elegida")
    val tinta = androidx.compose.ui.graphics.lerp(Color.White, Color(0xFF20242E), a)
    Row(
        modifier.height(54.tv).clip(CircleShape).drawBehind {
            if (b > 0f) drawRect(Color.White.copy(alpha = 0.26f * b))
            if (a > 0f) drawRect(Color.White.copy(alpha = a))
        }.padding(horizontal = 26.tv),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.tv),
    ) {
        AioIcono(icono, tinta, 27.tv)
        Texto(t, letra(26, FontWeight.SemiBold, tinta), sinCorte = true)
    }
}

/**
 * Las páginas de lista y formularios (Colecciones, Descargas, Complementos): su título como los de Cine y, debajo, lo suyo, que
 * se recorre con el mapa de enfoque de AIO. En una caja de texto, B primero sale de ella.
 */
@Composable
private fun PaginaConMapa(titulo: String, estado: EstadoCine, pantalla: PantallaCine, contenido: @Composable (MapaEnfoque) -> Unit) {
    // al volver de lo que se abrió desde aquí, el enfoque sigue donde estaba (el mapa lo olvida al quitarse la página)
    val mapa = androidx.compose.runtime.remember { MapaEnfoque().apply { enfocado = estado.enfocados[pantalla] } }
    val enfocado = mapa.enfocado
    androidx.compose.runtime.SideEffect { if (enfocado != null) estado.enfocados[pantalla] = enfocado }
    val focoRaiz = com.aio.app.LocalFocoRaiz.current
    ManejarMapa(mapa) { e ->
        if (e.tipo == TipoEvento.Pulsar && e.boton == Boton.B && esCampo(mapa.enfocado)) { runCatching { focoRaiz?.requestFocus() }; mapa.enfocado = null; true } else false
    }
    CompositionLocalProvider(LocalMapaEnfoque provides mapa) {
        androidx.compose.foundation.layout.Column(Modifier.fillMaxSize()) {
            Texto(titulo, letra(46, FontWeight.Bold), Modifier.padding(start = 32.dp, top = 40.tv, bottom = 16.tv), sinCorte = true)
            Box(Modifier.weight(1f)) { contenido(mapa) }
        }
    }
}

/** El campo de texto (Complementos, Colecciones): B lo deja. */
internal const val ClaveCampo = "campoCine"

/** ¿Es una caja de texto? (ClaveCampo o otra que empiece con «campo»). */
internal fun esCampo(clave: Any?): Boolean = (clave as? String)?.startsWith("campo") == true

/** Las pistas de los botones, abajo, sobre un degradado (dejan lugar al acceso al menú lateral). */
@Composable
internal fun androidx.compose.foundation.layout.BoxScope.PistasCine(pistas: List<Pista>, velo: Boolean = true) {
    Box(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth().drawBehind {
            if (velo) drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(0f to Color.Transparent, 0.55f to FondoCine.copy(alpha = 0.82f), 1f to FondoCine.copy(alpha = 0.95f)))
        }.padding(top = 14.dp),
    ) { FilaPistas(pistas) }
}

/** Las pistas al pie de Colecciones, Descargas y Complementos (dentro de una CajaCss). */
@Composable
internal fun CapasCine(pistas: List<Pista>) {
    Box(
        Modifier.absolutoCss(izquierda = 0.dp, derecha = 0.dp, abajo = 0.dp).drawBehind {
            drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(0f to Color.Transparent, 0.4f to FondoCine))
        },
    ) { FilaPistas(pistas) }
}

@Composable
internal fun AvisoCine(texto: String, alCerrar: () -> Unit) {
    LaunchedEffect(texto) { kotlinx.coroutines.delay(5000); alCerrar() }
    CajaCss(Modifier.fillMaxSize().padding(bottom = 58.dp), alineacion = Alignment.BottomCenter) {
        com.aio.ui.Vidrio(radio = 18.dp) {
            FilaCss(Modifier.padding(vertical = 12.dp, horizontal = 18.dp), separacion = 12.dp) {
                AioIcono(AioIconos.Info, AioColores.Naranja, 20.dp)
                Texto(texto, texto(14.sp, FontWeight.Bold))
            }
        }
    }
}

/**
 * El reproductor a pantalla completa. Con el control: A pausa, ←→ y LT/RT 10 s, ↑↓ volumen, X audio, Y subtítulos,
 * RB episodios, Vista fuentes, R3 mantenido imagen en imagen y Vista + Menú (Alt + Q) el menú rápido; con el menú abierto
 * la cruceta, A y B lo recorren. Todo botón se queda aquí: LB no hace nada, y Guía y Menú no abren el menú lateral
 * mientras se ve algo (un botón apretado por accidente no saca de la película).
 *
 * Salir: solo manteniendo B (o Esc, o Retroceso) casi un segundo, con un círculo que se llena encima del video. Un toque
 * de B solo cierra el menú rápido o el panel que esté abierto (al soltarlo); si se mantiene, no cierra nada.
 */
@Composable
private fun ReproductorCine(motor: MotorCine, estado: EstadoCine, p: PantallaCine.Reproductor, alojar: Boolean) {
    val despachador = LocalDespachador.current
    DisposableEffect(despachador, motor, estado, p) {
        val quitar = despachador?.mantenedor?.registrar(
            ReglaMantener(
                Boton.B, TiemposMantener.Salir, { "Salir de la película" },
                alActivar = { if (!motor.ordenReproductor(OrdenReproductor.Salir)) estado.volver() },
                alToque = { motor.ordenReproductor(OrdenReproductor.CerrarPanel) },
            ),
        )
        onDispose { quitar?.invoke() }
    }
    // el círculo se dibuja encima del video (la interfaz del reproductor es una ventana nativa: Compose queda debajo)
    val manteniendo = despachador?.mantenedor?.visible
    LaunchedEffect(manteniendo, motor) { motor.indicarMantener(manteniendo) }
    DisposableEffect(motor) { onDispose { motor.indicarMantener(null) } }
    ManejarEntrada { e ->
        if (!e.baja) return@ManejarEntrada true
        val pulsar = e.tipo == TipoEvento.Pulsar
        val orden: OrdenReproductor? = if (motor.menuRapidoAbierto) when (e.boton) {
            Boton.Arriba -> OrdenReproductor.MenuArriba
            Boton.Abajo -> OrdenReproductor.MenuAbajo
            Boton.Izquierda -> OrdenReproductor.MenuIzquierda
            Boton.Derecha -> OrdenReproductor.MenuDerecha
            Boton.A -> if (pulsar) OrdenReproductor.MenuElegir else null
            Boton.MenuRapido -> if (pulsar) OrdenReproductor.MenuCerrar else null
            else -> null
        } else when (e.boton) {
            Boton.A -> if (pulsar) OrdenReproductor.Pausa else null
            Boton.Izquierda, Boton.LT -> OrdenReproductor.Retroceder
            Boton.Derecha, Boton.RT -> OrdenReproductor.Adelantar
            Boton.Arriba -> OrdenReproductor.SubirVolumen
            Boton.Abajo -> OrdenReproductor.BajarVolumen
            Boton.X -> if (pulsar) OrdenReproductor.Audio else null
            Boton.Y -> if (pulsar) OrdenReproductor.Subtitulos else null
            Boton.RB -> if (pulsar) OrdenReproductor.Episodios else null
            Boton.Vista -> if (pulsar) OrdenReproductor.Fuentes else null
            Boton.MenuRapido -> if (pulsar) OrdenReproductor.MenuRapido else null
            // B no está aquí: su toque (cerrar paneles) y su mantener (salir) los lleva MantenedorBotones
            else -> null
        }
        if (orden != null) motor.ordenReproductor(orden)
        true
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (alojar) motor.Reproductor(p.clave, estado.navegacion(p))
    }
}
