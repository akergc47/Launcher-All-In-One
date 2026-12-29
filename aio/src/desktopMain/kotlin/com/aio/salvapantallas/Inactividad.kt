package com.aio.salvapantallas

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.EventoEntrada
import com.aio.entrada.RatonDeVerdad
import com.aio.entrada.TipoEvento
import com.aio.entrada.Toque
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

enum class FaseSalva {
    /** Se está usando AIO (o hace poco que se dejó). */
    Quieto,
    /** Faltan menos de [EstadoSalvapantallas.PrevioMs]: se elige qué mostrar y se leen sus imágenes. */
    Preparando,
    /** Se ve el salvapantallas. */
    Activo,
}

/**
 * Cuánto hace que nadie toca AIO y si toca mostrar el salvapantallas. Usar AIO solo anota la hora: no compone nada ni despierta a
 * nadie. [vigilar] es el único temporizador y despierta un par de veces por espera, no por cuadro.
 *
 * Con el salvapantallas a la vista, lo primero que se use (botón, tecla, clic, rueda, toque o ratón que se mueve de verdad) solo lo
 * cierra: ni eso ni lo que le sigue (repetirse, soltarse) llega a la pantalla de atrás. [reloj]: en ms (las pruebas ponen el suyo).
 */
class EstadoSalvapantallas(private val reloj: () -> Long = { System.nanoTime() / 1_000_000L }) {
    var fase by mutableStateOf(FaseSalva.Quieto)
        private set

    /** Se pidió con «Probar ahora»: no espera ni mira si hay algo que lo impida. */
    var prueba by mutableStateOf(false)
        private set

    /** Cuántas veces se ha pedido «Probar ahora»: cada una muestra el que sigue. */
    var pruebas = 0
        private set

    /** Ya cubre toda la ventana: lo de atrás no se dibuja ni se mueve (lo pone la capa). */
    var tapaTodo by mutableStateOf(false)
        internal set

    val activo: Boolean get() = fase == FaseSalva.Activo

    @Volatile private var ultima = reloj()

    // ───────────── Tiempo ─────────────

    /** Se usó AIO, o pasó algo que cuenta como usarla (terminó la película, se cerró un juego). */
    fun actividad() {
        ultima = reloj()
        if (!prueba && fase == FaseSalva.Preparando) fase = FaseSalva.Quieto
    }

    /** Hace lo que toque ahora y dice cuántos ms faltan para volver a mirar. */
    internal fun paso(esperaMs: Long, bloqueado: () -> Boolean): Long {
        val antes = esperaMs - minOf(PrevioMs, esperaMs / 2)
        val quieto = reloj() - ultima
        if (quieto < antes) return antes - quieto
        // lo que lo impide cuenta como uso: la espera empieza de nuevo cuando termina
        if (bloqueado()) { actividad(); return antes }
        if (quieto < esperaMs) { fase = FaseSalva.Preparando; return esperaMs - quieto }
        activar()
        return 0L
    }

    /** El temporizador. Se cancela al apagar el salvapantallas en Configuración o al cambiar la espera. */
    suspend fun vigilar(esperaMs: Long, bloqueado: () -> Boolean) {
        actividad()
        while (true) {
            if (activo || prueba) snapshotFlow { !activo && !prueba }.first { it }
            com.aio.sistema.Jugando.esperar()
            val falta = paso(esperaMs, bloqueado)
            // nunca sin descanso, pase lo que pase con el reloj
            if (!activo) delay(falta.coerceAtLeast(20))
        }
    }

    /** «Probar ahora»: primero se prepara y la capa llama a [activar] en cuanto tiene qué mostrar. */
    fun probar() { pruebas++; prueba = true; if (!activo) fase = FaseSalva.Preparando }

    fun activar() {
        apoyo = donde
        fase = FaseSalva.Activo
    }

    fun cerrar() {
        com.aio.ui.Reposo.usar()
        tapaTodo = false
        fase = FaseSalva.Quieto
        prueba = false
        ultima = reloj()
        // el ratón no le quita el enfoque a nadie hasta que se mueva otra vez de verdad
        RatonDeVerdad.reposar(donde)
    }

    // ───────────── Lo que se usa ─────────────

    /** Los botones que lo cerraron: lo que les falta (repetirse, soltarse) también se queda aquí. */
    private val botonesTragados = mutableSetOf<Pair<Aparato, Boton>>()
    private val teclasAbajo = mutableSetOf<Long>()
    private val teclasTragadas = mutableSetOf<Long>()
    private var punteroTragado = false
    private var ruedaHasta = Long.MIN_VALUE

    /** Dónde está el puntero y desde dónde se mide si se movió de verdad. */
    private var donde: Offset? = null
    private var apoyo: Offset? = null

    /** Alguien la usó de verdad. */
    private fun usada() { com.aio.ui.Reposo.usar(); actividad() }

    /** Un botón, antes que nadie. true: no pasa. Soltar el que ya venía presionado («Probar ahora») no lo cierra. */
    fun boton(e: EventoEntrada): Boolean {
        val b = e.aparato to e.boton
        return when (e.tipo) {
            TipoEvento.Pulsar -> if (activo) { botonesTragados += b; cerrar(); true } else { botonesTragados -= b; usada(); false }
            TipoEvento.Repetir -> if (activo || b in botonesTragados) true else { usada(); false }
            TipoEvento.Soltar -> { if (!activo) usada(); botonesTragados.remove(b) }
        }
    }

    /** La palanca derecha (que no es un botón) se inclinó. */
    fun palanca() { if (activo) cerrar() else usada() }

    /** Una tecla cualquiera, sea o no de AIO, antes que nadie. true: no pasa. */
    fun tecla(ev: KeyEvent): Boolean {
        val k = ev.key.keyCode
        return when (ev.type) {
            KeyEventType.KeyDown -> {
                val nueva = teclasAbajo.add(k)
                when {
                    activo -> { if (nueva) { teclasTragadas += k; cerrar() }; true }
                    k in teclasTragadas -> true
                    else -> { usada(); false }
                }
            }
            KeyEventType.KeyUp -> { teclasAbajo -= k; if (!activo) usada(); teclasTragadas.remove(k) }
            // la letra que escribe la tecla que lo cerró
            else -> activo || teclasTragadas.isNotEmpty()
        }
    }

    /** La ventana dejó de estar al frente: lo que se suelte en otra parte no llega. */
    fun olvidarPresionado() { teclasAbajo.clear(); teclasTragadas.clear(); botonesTragados.clear(); punteroTragado = false }

    /** Lo que hace el puntero, antes que nadie. true: no pasa. */
    fun puntero(ev: PointerEvent): Boolean {
        val p = ev.changes.firstOrNull()?.position ?: return false
        if (punteroTragado) {
            donde = p
            if (ev.changes.none { it.pressed }) punteroTragado = false
            return true
        }
        return when (ev.type) {
            PointerEventType.Press -> {
                donde = p
                if (activo) { punteroTragado = true; cerrar(); true } else { apoyo = p; usada(); false }
            }
            PointerEventType.Scroll -> when {
                activo -> { ruedaHasta = reloj() + RuedaMs; cerrar(); true }
                // las vueltas que ya venían (un panel táctil manda muchas)
                reloj() < ruedaHasta -> true
                else -> { usada(); false }
            }
            PointerEventType.Move -> {
                donde = p
                val desde = apoyo ?: p.also { apoyo = it }
                // un ratón apoyado tiembla, y Compose repite su lugar cuando la pantalla cambia debajo
                if (!Toque.es(ev) && (p - desde).getDistance() <= RatonDeVerdad.Umbral) false
                else if (activo) { cerrar(); true }
                else { apoyo = p; usada(); false }
            }
            PointerEventType.Release -> { if (!activo) usada(); false }
            else -> false
        }
    }

    companion object {
        /** Cuánto antes se elige qué mostrar y se cargan sus imágenes. */
        const val PrevioMs = 10_000L
        private const val RuedaMs = 350L
    }
}

/** Va antes que todo lo demás en la raíz de AIO: ve cada tecla y cada movimiento del puntero primero. */
internal fun Modifier.vigilarInactividad(s: EstadoSalvapantallas): Modifier =
    this.onPreviewKeyEvent { s.tecla(it) }
        .pointerInput(s) {
            awaitPointerEventScope {
                while (true) {
                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                    if (s.puntero(ev)) ev.changes.forEach { it.consume() }
                }
            }
        }
