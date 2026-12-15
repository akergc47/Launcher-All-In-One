package com.aio.entrada

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
 * Re Pág / Av Pág = LT / RT; Alt + Q = menú rápido (Vista + Menú); Inicio = Guía; F10 = Menú.
 */

/** Botones de AIO (los de un control de Xbox). */
enum class Boton { Arriba, Abajo, Izquierda, Derecha, A, B, X, Y, LB, RB, LT, RT, Vista, Menu, Guia, MenuRapido }

/** Con qué se pulsó (las pistas de abajo muestran los botones del último aparato usado). */
enum class Aparato { Control, Teclado }

enum class TipoEvento { Pulsar, Repetir, Soltar }

data class EventoEntrada(val boton: Boton, val tipo: TipoEvento, val aparato: Aparato) {
    /** Pulsar o repetir (mantener presionada una dirección). */
    val baja get() = tipo != TipoEvento.Soltar
}

/** Recibe los botones y se los pasa a la pantalla activa, de la más nueva a la más vieja. */
class Despachador {
    private val pila = mutableListOf<(EventoEntrada) -> Boolean>()

    /** Último aparato usado. */
    var aparato by mutableStateOf(Aparato.Control)
        private set

    /** ¿Hay un control conectado? (cambia el modo Big Picture / escritorio). */
    var hayControl by mutableStateOf(false)
        internal set

    fun agregar(m: (EventoEntrada) -> Boolean) { pila.add(m) }
    fun quitar(m: (EventoEntrada) -> Boolean) { pila.remove(m) }

    /**
     * ¿Los botones son para AIO? (lo pone AppAio: una ventana de AIO está al frente o el menú rápido está abierto). El
     * control se lee aunque AIO esté detrás de un juego: entonces solo pasa Vista + Menú, que va a [menuRapidoFuera].
     * En las pruebas, siempre.
     */
    var paraAio: () -> Boolean = { true }

    /** Lo que hace Vista + Menú (o Alt + Q en todo Windows) mientras AIO está detrás (de un juego, del escritorio). */
    var menuRapidoFuera: ((Aparato) -> Unit)? = null

    /**
     * Botón físico → botón que AIO entiende (A, B, X e Y que el usuario cambió en Configuración › General › Controles).
     * Solo cuenta para el control, no para el teclado.
     */
    var remapeo: () -> Map<Boton, Boton> = { emptyMap() }

    /**
     * Mientras no sea null recibe cada botón físico del control que se pulsa (antes de cambiarlo de lugar) y se lo come:
     * es la espera de «Presiona el botón…» de Configuración › General › Controles.
     */
    var captura: ((Boton) -> Unit)? = null

    /** Antes de la pantalla activa: el puntero con la palanca se come A, LT y RT mientras se usa. true: ya se usó. */
    var interceptor: ((EventoEntrada) -> Boolean)? = null

    /** Un botón del control que alguna pantalla usó (para la vibración al navegar). */
    var alUsarControl: ((EventoEntrada) -> Unit)? = null

    fun enviar(original: EventoEntrada): Boolean {
        var e = original
        if (e.aparato == Aparato.Control) {
            val c = captura
            if (c != null) {
                if (e.tipo == TipoEvento.Pulsar && e.boton in AjustesControles.Reasignables) c(e.boton)
                return true
            }
            remapeo()[e.boton]?.let { e = e.copy(boton = it) }
        }
        if (!paraAio()) {
            val fuera = menuRapidoFuera
            if (e.boton != Boton.MenuRapido || fuera == null) return false
            if (e.tipo == TipoEvento.Pulsar) { aparato = e.aparato; fuera(e.aparato) }
            return true
        }
        aparato = e.aparato
        if (e.aparato == Aparato.Control && interceptor?.invoke(e) == true) return true
        for (m in pila.asReversed().toList()) if (m(e)) {
            if (e.aparato == Aparato.Control && e.baja) alUsarControl?.invoke(e)
            return true
        }
        return false
    }

    /** Se usó una tecla cualquiera: los botones que se muestran pasan a ser los del teclado. */
    fun usoTecladoORaton() { aparato = Aparato.Teclado }

    /** Hasta cuándo un clic del ratón es del puntero de la palanca (no del ratón de verdad). */
    @Volatile var ratonPropioHasta = 0L

    /** Un clic o la rueda del ratón de verdad (los del puntero de la palanca no cuentan). */
    fun raton() { if (System.currentTimeMillis() > ratonPropioHasta) aparato = Aparato.Teclado }

    /** Traduce una tecla a botón y la envía; true si alguien la usó. */
    fun tecla(ev: KeyEvent): Boolean {
        val tipo = when (ev.type) {
            KeyEventType.KeyDown -> TipoEvento.Pulsar
            KeyEventType.KeyUp -> TipoEvento.Soltar
            else -> return false
        }
        if (ev.isCtrlPressed) return false
        val boton = when (ev.key) {
            Key.DirectionUp -> Boton.Arriba
            Key.DirectionDown -> Boton.Abajo
            Key.DirectionLeft -> Boton.Izquierda
            Key.DirectionRight -> Boton.Derecha
            Key.Enter, Key.NumPadEnter, Key.Spacebar -> Boton.A
            Key.Escape, Key.Backspace -> Boton.B
            Key.X -> Boton.X
            Key.F -> Boton.Y
            Key.Q -> if (ev.isAltPressed) Boton.MenuRapido else Boton.LB
            Key.E -> Boton.RB
            Key.PageUp -> Boton.LT
            Key.PageDown -> Boton.RT
            Key.MoveHome -> Boton.Guia
            Key.F10 -> Boton.Menu
            else -> return false
        }
        // mantener una tecla repite el KeyDown: se manda como Repetir
        val t = if (tipo == TipoEvento.Pulsar && boton in teclasAbajo) TipoEvento.Repetir else tipo
        if (tipo == TipoEvento.Pulsar) teclasAbajo.add(boton) else teclasAbajo.remove(boton)
        return enviar(EventoEntrada(boton, t, Aparato.Teclado))
    }

    private val teclasAbajo = mutableSetOf<Boton>()
}

val LocalDespachador = staticCompositionLocalOf<Despachador?> { null }

/**
 * La pantalla que llama esto recibe los botones mientras esté [activo] (antes que las de atrás). [manejar] devuelve
 * true si usó el botón.
 */
@Composable
fun ManejarEntrada(activo: Boolean = true, manejar: (EventoEntrada) -> Boolean) {
    val d = LocalDespachador.current ?: return
    val actual by rememberUpdatedState(manejar)
    DisposableEffect(d, activo) {
        if (!activo) return@DisposableEffect onDispose { }
        val m: (EventoEntrada) -> Boolean = { actual(it) }
        d.agregar(m)
        onDispose { d.quitar(m) }
    }
}
