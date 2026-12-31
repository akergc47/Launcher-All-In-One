package com.aio.musica

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.EventoEntrada
import com.aio.entrada.LocalDespachador
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.MapaEnfoque
import com.aio.entrada.TipoEvento
import com.aio.ui.SonidosNavegacion

/*
 * La sección Música. Tiene dos estilos (Configuración › Música › Aspecto): Estilo Tarjetas (EstiloTarjetas.kt) y Estilo
 * Barra (EstiloBarra.kt), con la pantalla de reproducción (Reproduciendo.kt) y el mini reproductor de toda la app
 * (MiniReproductor.kt). Todo se maneja con el control, el teclado y el mouse.
 *
 * Mapa de botones de Música (no choca con los de toda la app: Guía/Menú abren el menú lateral,
 * L3 y R3 mantenidos el mini reproductor y la imagen en imagen; LB/RB nunca cambian de sección):
 *   Cruceta / palanca: mover el enfoque (barra lateral, contenido y reproductor)
 *   A: elegir (en un deslizador de volumen o avance: entrar a ajustarlo; ←/→ lo mueven; A o B salen)
 *   B: atrás (cierra lo de encima o regresa; en el contenido sin nada atrás, va a la barra lateral; ahí, el menú lateral)
 *   X: Me gusta (la canción enfocada o la que suena)
 *   Y: Buscar (en la pantalla de reproducción: Letras)
 *   LB: la pantalla de reproducción (en ella: la Cola)
 *   RB: opciones de lo enfocado (Menú es del menú lateral)
 *   LT / RT: canción anterior / siguiente
 *   Vista: pausa o sigue
 * Teclado: flechas, Enter, Esc, X, F (Y), Q (LB), E (RB), Re Pág / Av Pág (LT / RT), mantener M (mini reproductor).
 */

/** La caja de texto de Buscar, Importar y Nombrar: B suelta el teclado. */
internal const val ClaveCampoMusica = "campoMusica"

/** Lo que identifica una pantalla de Música (cada una tiene su mapa de enfoque y recuerda dónde estaba el enfoque). */
private data class VistaMusica(val estilo: EstiloMusica, val destino: DestinoMusica, val arriba: PantallaMusica?, val letras: Boolean, val nivel: Int)

@Composable
fun SeccionMusica(
    motor: MotorMusica,
    estado: EstadoMusica,
    modifier: Modifier = Modifier,
    alSalir: () -> Unit = {},
    /** Configuración › Música. */
    alAbrirAjustes: () -> Unit = {},
    /** Lo enfocado al abrir (las capturas lo ponen para mostrar el enfoque). */
    enfoqueInicial: Any? = null,
) {
    val estilo = motor.ajustes.estilo
    val p = paletaDe(estilo)
    val vista = VistaMusica(estilo, estado.destino, estado.arriba, estado.letras && estilo == EstiloMusica.Barra, estado.pila.size)
    val mapas = remember { HashMap<VistaMusica, MapaEnfoque>() }
    val recordado = remember { HashMap<VistaMusica, Any>() }
    var inicial by remember { mutableStateOf(true) }
    val mapa = mapas.getOrPut(vista) {
        if (mapas.size > 40) mapas.clear()
        MapaEnfoque().apply {
            if (inicial) enfocado = enfoqueInicial
            // ←/→ en el reproductor de abajo se quedan en él (detrás hay contenido desplazado a la misma altura)
            permite = { desde, b, hacia ->
                val d = desde.toString(); val h = hacia.toString()
                when {
                    d.startsWith("rep:") && (b == Boton.Izquierda || b == Boton.Derecha) -> h.startsWith("rep:")
                    // ↓ en la barra lateral recorre la barra y termina en el reproductor, no en lo que está por desplazar a su derecha
                    d.startsWith("lado:") && b == Boton.Abajo -> h.startsWith("lado:") || h == ClaveCampoMusica || h.startsWith("rep:")
                    else -> true
                }
            }
            fijoAbajo = { it.toString().startsWith("rep:") }
        }
    }
    val objetivos = remember(mapa) { HashMap<Any, ObjetivoMenu>() }
    val pasos = remember { HashMap<String, (Int) -> Unit>() }
    val primero = remember(mapa) { PrimeroMusica() }
    val siguienteFoco = remember { arrayOfNulls<Any>(1) }
    val focoRaiz = com.aio.app.LocalFocoRaiz.current
    val despachador = LocalDespachador.current
    val menu = estado.menu?.takeIf { !it.enMini }
    val hayVentana = menu != null || estado.elegirPlaylist != null || estado.importar != null || estado.nombrar != null || estado.buscarLetra != null ||
        estado.menuCrear || estado.filtrar != null || estado.reproduciendo

    AnotarMapa(estado, mapa)
    // las recomendaciones del Inicio se ponen al día al abrir Música (y al volver a abrirla)
    LaunchedEffect(motor) { motor.alAbrirMusica() }
    // al llegar a otra pantalla: el enfoque vuelve a donde estaba (al regresar) o, con el control, a su primer control
    LaunchedEffect(vista) {
        withFrameNanos { }
        if (inicial) { inicial = false; return@LaunchedEffect }
        if (mapa.enfocado != null) return@LaunchedEffect
        val pedido = siguienteFoco[0].also { siguienteFoco[0] = null }
        val r = pedido ?: recordado[vista]
        when {
            r != null && mapa.tiene(r) -> mapa.enfocado = r
            despachador?.aparato == Aparato.Control -> primero.clave?.takeIf { mapa.tiene(it) }?.let { mapa.enfocado = it }
        }
    }

    // la opción que se elija puede llevar a otra pantalla («Ir a álbum»): al regresar, el enfoque vuelve a esa canción
    LaunchedEffect(menu != null) {
        val m = menu ?: return@LaunchedEffect
        val clave = if (m.ancla != null) objetivos.entries.firstOrNull { it.value == m.objetivo }?.key else mapa.enfocado
        if (clave != null && !estado.reproduciendo) recordado[vista] = clave
    }
    // al dejar Música, B ya no regresa a donde se eligió «Ir a álbum» fuera de ella
    DisposableEffect(estado) { onDispose { estado.olvidarAfuera() } }

    fun claveLado(): Any? {
        val a = estado.arriba
        val deseada = when {
            a is PantallaMusica.Coleccion && estado.pila.size == 1 -> "lado:col:${a.ref.tipo}:${a.ref.id}"
            a is PantallaMusica.Artista && estado.pila.size == 1 -> "lado:col:${TipoColeccion.Artista}:${a.id}"
            else -> "lado:${estado.destino.name}"
        }
        return deseada.takeIf { mapa.tiene(it) } ?: mapa.claves.firstOrNull { it is String && it.startsWith("lado:") && it != ClaveCampoMusica }
    }

    fun manejar(e: EventoEntrada): Boolean {
        if (e.boton == Boton.Arriba || e.boton == Boton.Abajo || e.boton == Boton.Izquierda || e.boton == Boton.Derecha) {
            if (!e.baja) return true
            if (pasoDeslizador(e.boton, estado, pasos)) return true
            if (mapa.enfocado == null) {
                val c = primero.clave?.takeIf { mapa.tiene(it) }
                if (c != null) { mapa.enfocado = c; SonidosNavegacion.mover(); return true }
            }
            if (mapa.mover(e.boton)) SonidosNavegacion.mover()
            return true
        }
        if (e.tipo != TipoEvento.Pulsar) return false
        val enfocado = mapa.enfocado
        return when (e.boton) {
            Boton.A -> {
                if (estado.ajustando != null) { estado.ajustando = null; return true }
                enfocado ?: return true
                if (enfocado is String && enfocado.startsWith("lado:")) siguienteFoco[0] = enfocado else recordado[vista] = enfocado
                if (mapa.elegir()) SonidosNavegacion.elegir()
                true
            }
            Boton.B -> {
                SonidosNavegacion.atras()
                if (enfocado == ClaveCampoMusica && despachador?.escribiendo == true) { runCatching { focoRaiz?.requestFocus() }; return true }
                if (estado.volver()) return true
                if (estilo == EstiloMusica.Barra && estado.cola && enfocado is String && enfocado.startsWith("cola:")) { estado.cola = false; return true }
                val lado = claveLado()
                if (enfocado != null && !(enfocado is String && enfocado.startsWith("lado:")) && enfocado != ClaveCampoMusica && lado != null) {
                    mapa.enfocado = lado
                    return true
                }
                alSalir()
                true
            }
            Boton.X -> {
                val c = (objetivos[enfocado] as? ObjetivoMenu.Cancion)?.cancion ?: motor.ahora.actual
                if (c != null) {
                    val antes = motor.esMeGusta(c.id)
                    motor.alternarMeGusta(c)
                    estado.aviso = if (antes) "Se quitó «${c.titulo}» de Me gusta." else "«${c.titulo}» está en Me gusta."
                }
                true
            }
            Boton.Y -> { estado.buscar(); true }
            Boton.LB -> {
                if (motor.ahora.actual != null) estado.abrirReproduciendo() else estado.aviso = "No suena nada: elige una canción."
                true
            }
            Boton.RB -> {
                val o = objetivos[enfocado]
                    ?: (enfocado as? String)?.takeIf { it.startsWith("rep:") }?.let { motor.ahora.actual?.let { c -> ObjetivoMenu.Cancion(c) } }
                if (o != null) estado.menu = MenuMusica(o)
                true
            }
            Boton.LT -> { motor.anterior(); true }
            Boton.RT -> { motor.siguiente(); true }
            Boton.Vista -> { motor.alternarPausa(); true }
            else -> false
        }
    }
    ManejarEntrada(activo = !hayVentana) { e -> manejar(e) }

    CompositionLocalProvider(
        LocalMapaEnfoque provides mapa, LocalObjetivos provides objetivos, LocalPaleta provides p,
        LocalPasosMusica provides pasos, LocalPrimeroMusica provides primero,
    ) {
        Box(modifier.fillMaxSize().background(p.fondo)) {
            // en Tarjetas la barra lateral y la foto del artista llegan al borde de arriba
            Column(Modifier.fillMaxSize().padding(top = if (estilo == EstiloMusica.Barra) com.aio.shell.MargenSuperior else 0.dp)) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (estilo == EstiloMusica.Barra) MarcoBarra(motor, estado, alAbrirAjustes) else MarcoTarjetas(motor, estado, alAbrirAjustes)
                }
                PistasMusica(estado, enReproduccion = false)
            }
            if (estado.reproduciendo) Reproduciendo(motor, estado)
            estado.filtrar?.let { PanelFiltrarMusica(estado, it, estado.totalFiltrado) }
            if (estado.menuCrear) MenuCrearMusica(motor, estado)
            menu?.let { MenuOpcionesMusica(motor, estado, it) }
            estado.elegirPlaylist?.let { ElegirPlaylistVentana(motor, estado, it) }
            estado.nombrar?.let { NombrarPlaylistVentana(motor, estado, it, focoRaiz) }
            estado.buscarLetra?.let { BuscarLetraVentana(motor, estado, it, focoRaiz) }
            estado.importar?.let { ImportarMusica(motor, estado, it, focoRaiz) }
            estado.aviso?.let { com.aio.cine.AvisoCine(it) { estado.aviso = null } }
        }
    }
}

/** El campo de búsqueda toma el foco cuando se pide (Y, el menú lateral o A sobre él). */
@Composable
internal fun PedirBusqueda(estado: EstadoMusica, pedir: FocusRequester) {
    val mapa = LocalMapaEnfoque.current
    LaunchedEffect(estado.pedirBusqueda) {
        if (!estado.pedirBusqueda) return@LaunchedEffect
        withFrameNanos { }
        estado.pedirBusqueda = false
        mapa?.enfocado = ClaveCampoMusica
        runCatching { pedir.requestFocus() }
    }
}
