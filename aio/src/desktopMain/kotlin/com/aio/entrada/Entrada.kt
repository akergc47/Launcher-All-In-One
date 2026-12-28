package com.aio.entrada

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type

/*
 * Entrada de AIO: el control (XInput: Xbox, Legion Go y compatibles) y el teclado llegan como los mismos botones.
 * La pantalla activa los recibe primero (ver [ManejarEntrada]); lo que no usa pasa a la de atrás (p. ej. LB/RB, que
 * cambian de sección desde cualquier lugar).
 *
 * Teclado: flechas = cruceta; Enter o Espacio = A; Esc o Retroceso = B; X = X; F = Y (buscar); Q / E = LB / RB;
 * Re Pág / Av Pág = LT / RT; V = Vista; Inicio = Guía; F10 = Menú; M = L3 y P = R3 (se usan
 * mantenidos: ver MantenerParaActivar); + y − suben y bajan el volumen (como Vista mantenida con ↑ ↓). Con una caja de
 * texto enfocada, las letras, el Espacio e Inicio son del texto: no llegan como botones. De la caja se sale con Esc (se
 * suelta y ya) o con ↑ ↓ (se suelta y el enfoque se mueve).
 *
 * Las teclas las ve AIO antes que lo que tenga el foco de Compose ([Despachador.teclaAntes]): si no, después de un clic
 * Enter volvería a elegir lo que se tocó con el mouse.
 */

/** Botones de AIO (los de un control de Xbox). */
enum class Boton {
    Arriba, Abajo, Izquierda, Derecha, A, B, X, Y, LB, RB, LT, RT, Vista, Menu, Guia,

    /** El clic de la palanca izquierda (L3) y el de la derecha (R3). Se usan solo mantenidos (ver MantenerParaActivar). */
    L3, R3,
}

/** Con qué se pulsó (las pistas de abajo muestran los botones del último aparato usado). */
enum class Aparato { Control, Teclado }

enum class TipoEvento { Pulsar, Repetir, Soltar }

data class EventoEntrada(val boton: Boton, val tipo: TipoEvento, val aparato: Aparato, /** Con Alt presionado (solo teclado). */ val alt: Boolean = false) {
    /** Pulsar o repetir (mantener presionada una dirección). */
    val baja get() = tipo != TipoEvento.Soltar
}

/** Recibe los botones y se los pasa a la pantalla activa, de la más nueva a la más vieja. */
class Despachador(reloj: () -> Long = System::currentTimeMillis) {
    /** Las pantallas y capas que reciben botones, por [NivelEntrada]: los de un nivel van antes que los de abajo, sin importar cuándo se registraron. */
    private val pilas = List(NivelEntrada.entries.size) { mutableListOf<(EventoEntrada) -> Boolean>() }

    /**
     * La salida de seguridad: el botón del menú abre (o cierra) el menú lateral aunque la capa que esté encima se haya comido el
     * botón. [menuAbierto]: null donde no se puede abrir (el asistente, una película…).
     */
    var menuAbierto: () -> Boolean? = { null }
    var alternarMenu: () -> Unit = {}

    /**
     * Los botones que solo valen mantenidos (L3, R3, B en el reproductor…): ven cada botón antes que las pantallas.
     * Sus reglas las registra quien las usa ([MantenedorBotones.registrar]).
     */
    val mantenedor = MantenedorBotones(reloj)

    /** Vista mantenida y ↑ ↓: el volumen (ver [CombinacionVolumen]). */
    val volumen = CombinacionVolumen()

    /** Las cajas de texto con el foco. */
    private val camposConFoco = mutableMapOf<Any, CampoConFoco>()

    /** [variasLineas]: ↑ ↓ mueven el cursor. [escSigue]: Esc, además de soltarla, llega a la pantalla (el buscador se cierra). */
    private class CampoConFoco(val variasLineas: Boolean, val escSigue: Boolean)

    /** Hay una caja de texto con el foco: el teclado escribe, no navega (M, P, Inicio… son del texto). */
    val escribiendo: Boolean get() = camposConFoco.isNotEmpty()

    /** Una caja de texto ([campo]) ganó o perdió el foco (ver [marcarCampoDeTexto]). */
    fun campoConFoco(campo: Any, tiene: Boolean, variasLineas: Boolean = false, escSigue: Boolean = false) { if (tiene) camposConFoco[campo] = CampoConFoco(variasLineas, escSigue) else camposConFoco.remove(campo) }

    /** Último aparato usado. */
    var aparato by mutableStateOf(Aparato.Control)
        private set

    /** ¿Hay un control conectado? */
    var hayControl by mutableStateOf(false)
        internal set

    /** Ya se buscó y no hay ningún control conectado (falso donde no se pueden leer: no se sabe). */
    var sinControl by mutableStateOf(false)
        internal set

    fun agregar(nivel: NivelEntrada = NivelEntrada.Pantalla, m: (EventoEntrada) -> Boolean) { pilas[nivel.ordinal].add(m) }
    fun quitar(m: (EventoEntrada) -> Boolean) { pilas.forEach { it.remove(m) } }

    /**
     * ¿Los botones son para AIO? (lo pone AppAio: una ventana de AIO está al frente). El control se lee aunque AIO esté
     * detrás de un juego: entonces no pasa ninguno. En las pruebas, siempre.
     */
    var paraAio: () -> Boolean = { true }

    /**
     * Botón físico → botón que AIO entiende (A, B, X e Y que el usuario cambió en Configuración › Control › Control y botones).
     * Solo cuenta para el control, no para el teclado.
     */
    var remapeo: () -> Map<Boton, Boton> = { emptyMap() }

    /**
     * Mientras no sea null recibe cada botón físico del control que se pulsa (antes de cambiarlo de lugar) y se lo come:
     * es la espera de «Presiona el botón…» de Configuración › Control › Control y botones.
     */
    var captura: ((Boton) -> Unit)? = null

    /** Ve cada botón antes que nadie, también la espera de [captura]. true: no pasa a ninguna parte (cerró el salvapantallas). */
    var vigia: ((EventoEntrada) -> Boolean)? = null

    /** La palanca derecha se está inclinando (no es un botón, pero cuenta como usar AIO). */
    var alMoverPalanca: (() -> Unit)? = null

    /** Cuántas ventanas hay encima de la pantalla (ver [VentanaAbierta]). */
    var ventanasAbiertas by androidx.compose.runtime.mutableIntStateOf(0)
        internal set

    /** Antes de la pantalla activa: el puntero con la palanca se come A, LT y RT mientras se usa. true: ya se usó. */
    var interceptor: ((EventoEntrada) -> Boolean)? = null

    /** Un botón del control que alguna pantalla usó (para la vibración al navegar). */
    var alUsarControl: ((EventoEntrada) -> Unit)? = null

    fun enviar(original: EventoEntrada): Boolean {
        val v = vigia
        if (v != null && paraAio() && v(original)) return true
        var e = original
        if (e.aparato == Aparato.Control) {
            val c = captura
            if (c != null) {
                if (e.tipo == TipoEvento.Pulsar && e.boton in AjustesControles.Reasignables) c(e.boton)
                // el menú se abre también mientras se espera (y la espera termina)
                if (e.boton != Boton.Menu && e.boton != Boton.Guia) return true
            }
            remapeo()[e.boton]?.let { e = e.copy(boton = it) }
        }
        if (!paraAio()) {
            mantenedor.cancelar() // lo que se mantenía en AIO no se completa si AIO ya no está al frente
            volumen.cancelar()
            return false
        }
        aparato = e.aparato
        if (e.aparato == Aparato.Control) conDedo = false
        if (!mantenedor.suspendido) volumen.evento(e) { repartir(it) }?.let { return it }
        return repartir(e)
    }

    private fun repartir(e: EventoEntrada): Boolean {
        if (mantenedor.evento(e)) return true
        return aPantallas(e)
    }

    /** El toque de un botón que también se puede mantener ([ReglaMantener.alToque]): llega a las pantallas como si no se mantuviera. */
    fun toque(b: Boton) { for (t in listOf(TipoEvento.Pulsar, TipoEvento.Soltar)) aPantallas(EventoEntrada(b, t, aparato)) }

    private fun aPantallas(e: EventoEntrada): Boolean {
        if (e.aparato == Aparato.Control && interceptor?.invoke(e) == true) return true
        // desde aquí manda el control o el teclado: un puntero quieto ya no le quita el enfoque a nadie
        if (e.baja) RatonDeVerdad.alNavegar()
        val esMenu = e.tipo == TipoEvento.Pulsar && (e.boton == Boton.Menu || e.boton == Boton.Guia)
        val antes = if (esMenu) menuAbierto() else null
        var usado = false
        for (m in pilas.asReversed().flatMap { it.asReversed() }) if (m(e)) { usado = true; break }
        // alguna capa se lo comió sin abrirlo ni cerrarlo: se hace aquí
        if (antes != null && menuAbierto() == antes) { alternarMenu(); usado = true }
        if (usado && e.aparato == Aparato.Control && e.baja) alUsarControl?.invoke(e)
        return usado
    }

    /** Se usó una tecla cualquiera: los botones que se muestran pasan a ser los del teclado. */
    fun usoTecladoORaton() { aparato = Aparato.Teclado; conDedo = false; teclasFisicas++ }

    /** Lo último que se usó fue un dedo en la pantalla (no hay teclado a la mano: al tocar un campo se abre el de AIO). */
    var conDedo = false
        private set

    /** Cuántas teclas de un teclado de verdad van: al escribir con él, el teclado en pantalla se quita. */
    var teclasFisicas by androidx.compose.runtime.mutableIntStateOf(0)
        private set

    /** Un toque en la pantalla. Los botones que se muestran no cambian: en una consola portátil el control sigue en las manos. */
    fun dedo() { conDedo = true }

    /** Hasta cuándo un clic del ratón es del puntero de la palanca (no del ratón de verdad). */
    @Volatile var ratonPropioHasta = 0L

    /** Un clic o la rueda del ratón de verdad (los del puntero de la palanca no cuentan). */
    fun raton() { if (System.currentTimeMillis() > ratonPropioHasta) { aparato = Aparato.Teclado; conDedo = false } }

    /** El botón que hace [ev] (null: ninguno). */
    private fun botonDe(ev: KeyEvent): Boton? {
        if (ev.isCtrlPressed) return null
        return when (ev.key) {
            Key.DirectionUp -> Boton.Arriba
            Key.DirectionDown -> Boton.Abajo
            Key.DirectionLeft -> Boton.Izquierda
            Key.DirectionRight -> Boton.Derecha
            Key.Enter, Key.NumPadEnter, Key.Spacebar -> Boton.A
            Key.Escape, Key.Backspace -> Boton.B
            Key.X -> Boton.X
            Key.F -> Boton.Y
            Key.Q -> Boton.LB
            Key.E -> Boton.RB
            Key.PageUp -> Boton.LT
            Key.PageDown -> Boton.RT
            Key.V -> Boton.Vista
            Key.MoveHome -> Boton.Guia
            Key.F10 -> Boton.Menu
            // los clics de las palancas, con el teclado: M = L3 (música) y P = R3 (imagen en imagen), mantenidos
            Key.M -> if (ev.isAltPressed) null else Boton.L3
            Key.P -> if (ev.isAltPressed) null else Boton.R3
            else -> null
        }
    }

    /**
     * Una tecla antes de que la vea lo que tenga el foco de Compose. true: ya se usó (o es de AIO y nadie más debe verla).
     * Sin una caja de texto enfocada, toda tecla que es un botón es de AIO. Escribiendo, la caja recibe todo menos Esc (la
     * suelta con [soltarTexto]) y ↑ ↓ (la sueltan y mueven el enfoque). [tecladoEnPantalla]: está abierto y es suyo lo demás.
     */
    fun teclaAntes(ev: KeyEvent, tecladoEnPantalla: Boolean = false, soltarTexto: () -> Unit = {}): Boolean {
        val b = botonDe(ev)
        // lo que se presionó antes de llegar a la caja termina de soltarse (F enfoca la búsqueda y se suelta ya en ella)
        if (ev.type == KeyEventType.KeyUp && b != null && b in teclasAbajo) { tecla(ev); return true }
        if (!escribiendo) {
            if (ev.type == KeyEventType.KeyDown && !ev.isCtrlPressed) {
                val d = when (ev.key) { Key.Plus, Key.Equals, Key.NumPadAdd -> 1; Key.Minus, Key.NumPadSubtract -> -1; else -> 0 }
                if (d != 0 && paraAio()) { volumen.alCambiar?.invoke(d); return true }
            }
            if (b == null) return false
            tecla(ev)
            return true
        }
        if (tecladoEnPantalla || ev.type != KeyEventType.KeyDown) return false
        if (ev.key == Key.Escape) {
            val sigue = camposConFoco.values.any { it.escSigue }
            soltarTexto()
            if (sigue) tecla(ev) else teclasAbajo.add(Boton.B) // si se deja presionada, repetirse no regresa otro paso
            return true
        }
        if ((b == Boton.Arriba || b == Boton.Abajo) && camposConFoco.values.none { it.variasLineas }) {
            soltarTexto()
            tecla(ev)
            return true
        }
        return false
    }

    /** Una tecla que la caja de texto enfocada no usó. */
    fun teclaDespues(ev: KeyEvent): Boolean = escribiendo && tecla(ev)

    /** Traduce una tecla a botón y la envía; true si alguien la usó. */
    fun tecla(ev: KeyEvent): Boolean {
        val tipo = when (ev.type) {
            KeyEventType.KeyDown -> TipoEvento.Pulsar
            KeyEventType.KeyUp -> TipoEvento.Soltar
            else -> return false
        }
        val boton = botonDe(ev) ?: return false
        // con el cursor en una caja de texto, esas teclas son del texto (Inicio lleva el cursor al principio)
        if (escribiendo && ev.key in TeclasDelTexto && !(tipo == TipoEvento.Soltar && boton in teclasAbajo)) return false
        // mantener una tecla repite el KeyDown: se manda como Repetir
        val t = if (tipo == TipoEvento.Pulsar && boton in teclasAbajo) TipoEvento.Repetir else tipo
        if (tipo == TipoEvento.Pulsar) teclasAbajo.add(boton) else teclasAbajo.remove(boton)
        return enviar(EventoEntrada(boton, t, Aparato.Teclado, ev.isAltPressed))
    }

    private val teclasAbajo = mutableSetOf<Boton>()

    /** La ventana perdió el frente: lo que estaba presionado se suelta en otra parte y AIO no se entera. */
    fun olvidarTeclas() { teclasAbajo.clear(); mantenedor.cancelar(); volumen.cancelar() }

    private companion object {
        /** Las teclas que escriben o mueven el cursor: con una caja de texto enfocada no son botones. */
        val TeclasDelTexto = setOf(Key.M, Key.P, Key.Q, Key.E, Key.X, Key.F, Key.V, Key.Spacebar, Key.MoveHome)
    }
}

/**
 * Se pone en cada caja de texto (BasicTextField): mientras tiene el foco, el [Despachador] deja el teclado para escribir
 * (la tecla Inicio mueve el cursor en lugar de abrir el menú lateral; M y P escriben en lugar de mantenerse).
 * [variasLineas]: ↑ ↓ mueven el cursor entre líneas (se sale con Esc). [escSigue]: Esc la suelta y además regresa.
 */
@Composable
fun Modifier.marcarCampoDeTexto(variasLineas: Boolean = false, escSigue: Boolean = false): Modifier {
    val d = LocalDespachador.current ?: return this
    val clave = remember { Any() }
    DisposableEffect(d, clave) { onDispose { d.campoConFoco(clave, false) } }
    return this.onFocusChanged { d.campoConFoco(clave, it.isFocused, variasLineas, escSigue) }
}

val LocalDespachador = staticCompositionLocalOf<Despachador?> { null }

/** Quién recibe primero los botones, de abajo hacia arriba. */
enum class NivelEntrada {
    /** Las pantallas y lo que abren. */
    Pantalla,

    /** El menú lateral: una pantalla de atrás que cambie mientras está abierto no se lo quita. */
    Menu,

    /** Lo que va sobre toda la app: el mini reproductor, las guías, «Esto es lo nuevo». */
    Encima,

    /** El teclado en pantalla. */
    Teclado,
}

/** El nivel de lo que está dentro (lo ponen el menú lateral y el teclado en pantalla). */
val LocalNivelEntrada = staticCompositionLocalOf { NivelEntrada.Pantalla }

/**
 * La pantalla que llama esto recibe los botones mientras esté [activo] (antes que las de atrás). [manejar] devuelve
 * true si usó el botón. [encima]: es una capa sobre toda la app (el mini reproductor): recibe los botones antes que
 * cualquier pantalla, aunque esta se haya registrado después.
 */
@Composable
fun ManejarEntrada(activo: Boolean = true, encima: Boolean = false, manejar: (EventoEntrada) -> Boolean) {
    val d = LocalDespachador.current ?: return
    val actual by rememberUpdatedState(manejar)
    val nivel = if (encima) NivelEntrada.Encima else LocalNivelEntrada.current
    DisposableEffect(d, activo, nivel) {
        if (!activo) return@DisposableEffect onDispose { }
        val m: (EventoEntrada) -> Boolean = { actual(it) }
        d.agregar(nivel, m)
        onDispose { d.quitar(m) }
    }
}

/** Lo que llama esto es una ventana encima de la pantalla: mientras esté, el salvapantallas no sale. */
@Composable
internal fun VentanaAbierta() {
    val d = LocalDespachador.current ?: return
    DisposableEffect(d) { d.ventanasAbiertas++; onDispose { d.ventanasAbiertas-- } }
}
