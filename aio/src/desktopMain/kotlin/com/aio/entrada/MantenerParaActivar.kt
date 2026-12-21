package com.aio.entrada

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/*
 * «Mantener para activar»: un botón que hace algo solo si se mantiene presionado un rato (L3, R3, M, P, B en el
 * reproductor de Cine, Esc o Retroceso en el reproductor, Vista en «Mantener Vista»). Mientras se mantiene, un círculo
 * de progreso se llena (CirculoMantener, el mismo para todos); si se suelta antes, se cancela. Mientras se mantiene, el
 * botón no hace nada más: su acción de toque (si tiene) solo ocurre al soltarlo antes de tiempo, y si se llegó a
 * activar, al soltar no pasa nada. Así no hay dobles acciones.
 */

/** Lo que se está manteniendo ahora (lo que dibuja el círculo). */
data class Mantenido(
    /** Identifica el mantener (un botón de una regla, o «menuRapido» del Mantener Vista). */
    val clave: String,
    /** Lo que dice debajo del círculo («Música», «Salir de la película»). */
    val etiqueta: String,
    /** El reloj (milisegundos) cuando se empezó a mantener. */
    val desdeMs: Long,
    val duracionMs: Long,
) {
    /** De 0 a 1. */
    fun progreso(ahoraMs: Long): Float = ((ahoraMs - desdeMs).toFloat() / duracionMs.coerceAtLeast(1)).coerceIn(0f, 1f)
}

/** Una regla de «mantener para activar» de un botón. La más nueva registrada de un botón es la que vale. */
class ReglaMantener(
    val boton: Boton,
    val duracionMs: Long,
    /** Lo que dice el círculo (se lee al empezar a mantener). */
    val etiqueta: () -> String,
    /** Se activó: se mantuvo [duracionMs]. */
    val alActivar: () -> Unit,
    /** Se soltó antes de tiempo (el toque del botón); null: el toque no hace nada. */
    val alToque: (() -> Unit)? = null,
    /** false: la regla no cuenta ahora (el botón sigue su camino normal). Si se vuelve false mientras se mantiene, se cancela. */
    val habilitada: () -> Boolean = { true },
)

/**
 * Lleva las reglas y lo que se está manteniendo. Un solo [MantenedorBotones] por ventana (vive en el [Despachador]: lo
 * primero que ve cada botón). No tiene reloj propio: [paso] recibe la hora (la interfaz lo llama en cada cuadro mientras
 * [actual] no sea null), así las pruebas lo manejan sin esperar.
 */
class MantenedorBotones(private val reloj: () -> Long = System::currentTimeMillis) {
    private class Sosteniendo(val regla: ReglaMantener, val desdeMs: Long, val etiqueta: String) {
        var activada = false
    }

    private val reglas = mutableListOf<ReglaMantener>()
    private val sosteniendo = LinkedHashMap<Boton, Sosteniendo>()

    /** El mantener más nuevo que sigue llenándose (null: ninguno). Es estado de Compose: la interfaz lo dibuja. */
    var actual by mutableStateOf<Mantenido?>(null)
        private set

    /** Un mantener que no pasa por botones sueltos (Mantener Vista del mezclador): lo pone el lector de controles. */
    var externo by mutableStateOf<Mantenido?>(null)

    /** Lo que se dibuja ahora: lo de las reglas o, si no hay, lo externo. */
    val visible: Mantenido? get() = actual ?: externo

    /** true: nada se mantiene (la prueba de botones de Configuración › Controles: ahí cada botón solo se ve, no hace nada). */
    var suspendido = false
        set(v) { field = v; if (v) cancelar() }

    fun ahora(): Long = reloj()

    /** Agrega una regla; devuelve cómo quitarla. */
    fun registrar(regla: ReglaMantener): () -> Unit {
        reglas += regla
        return {
            reglas.remove(regla)
            val s = sosteniendo[regla.boton]
            if (s != null && s.regla === regla) { sosteniendo.remove(regla.boton); refrescar() }
        }
    }

    private fun reglaDe(b: Boton) = reglas.lastOrNull { it.boton == b && it.habilitada() }

    /** ¿Algo de este botón es de [MantenedorBotones]? (tiene regla ahora o se está manteniendo). */
    fun maneja(b: Boton) = b in sosteniendo || reglaDe(b) != null

    /**
     * Un botón de [e]. true: lo usó el mantenedor y nadie más debe verlo. Pulsar empieza a mantener; soltar antes de
     * tiempo cancela y hace el toque; soltar después de activar no hace nada.
     */
    fun evento(e: EventoEntrada): Boolean {
        if (suspendido) return false
        paso()
        val b = e.boton
        when (e.tipo) {
            TipoEvento.Pulsar -> {
                if (b in sosteniendo) return true
                val regla = reglaDe(b) ?: return false
                sosteniendo[b] = Sosteniendo(regla, reloj(), regla.etiqueta())
                refrescar()
                return true
            }
            TipoEvento.Repetir -> return b in sosteniendo || reglaDe(b) != null
            TipoEvento.Soltar -> {
                val s = sosteniendo.remove(b) ?: return false
                refrescar()
                if (!s.activada) s.regla.alToque?.invoke()
                return true
            }
        }
    }

    /** Pasa el tiempo: activa lo que ya se mantuvo lo suficiente y cancela lo que dejó de valer. [ahoraMs]: el reloj. */
    fun paso(ahoraMs: Long = reloj()) {
        if (sosteniendo.isEmpty()) return
        var cambio = false
        for ((b, s) in sosteniendo.entries.toList()) {
            if (s.activada) continue
            if (!s.regla.habilitada()) { sosteniendo.remove(b); cambio = true; continue }
            if (ahoraMs - s.desdeMs >= s.regla.duracionMs) {
                s.activada = true
                cambio = true
                s.regla.alActivar()
            }
        }
        if (cambio) refrescar()
    }

    /** Suelta todo sin activar ni hacer el toque (la ventana perdió el frente, se abrió otra cosa). */
    fun cancelar() {
        if (sosteniendo.isEmpty()) return
        sosteniendo.clear()
        refrescar()
    }

    private fun refrescar() {
        val s = sosteniendo.values.lastOrNull { !it.activada }
        val nuevo = s?.let { Mantenido(it.regla.boton.name, it.etiqueta, it.desdeMs, it.regla.duracionMs) }
        if (nuevo != actual) actual = nuevo
    }
}

/**
 * Cuánto hay que mantener cada cosa (milisegundos): lo corto (L3, R3, M, P) para que se sienta ágil, lo que saca de
 * algo (B en el reproductor, Esc) o abre el menú rápido (Mantener Vista) un poco más para que no sea por accidente.
 */
object TiemposMantener {
    const val Atajo = 600L
    const val Salir = 800L
    const val MenuRapido = 800L
}
