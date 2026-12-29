package com.aio.reproduccion

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/*
 * Reglas de reproducción (PLAN-AIO.md):
 * - Al abrir una película o serie, la música se pausa y guarda su lugar.
 * - Al abrir un juego se cierra la película o serie; la música se pausa si así se pide en Mientras juegas (lo hace ModoJuego).
 * - El tráiler de un juego (con sonido) pausa la música y la película en imagen en imagen; al salir de él siguen solas.
 * - Si Cine está en imagen en imagen y pones música, Cine se pausa; al pausar la música, Cine sigue solo.
 */

/** Lo que las reglas pueden pedirle a Cine (lo pone la sección Cine). */
interface ControlCine {
    /** ¿Hay una película o serie abierta en el reproductor? */
    val reproduciendo: Boolean

    /** Cierra el reproductor (y las fuentes que lo abrieron). */
    fun cerrarReproduccion()

    /** ¿El reproductor está en imagen en imagen? */
    val enImagenEnImagen: Boolean get() = false

    /** Pausa la película o serie; true si estaba sonando (y se pausó). */
    fun pausar(): Boolean = false

    /** Sigue la película o serie. */
    fun reanudar() = Unit
}

/** Lo que las reglas pueden pedirle a Música. */
interface ControlMusica {
    val sonando: Boolean

    /** Pausa y guarda el lugar de la canción. */
    fun pausarGuardando()

    /** Sigue donde iba. */
    fun reanudar() = Unit
}

/** Quién manda cuando suenan o se ven varias cosas. Uno por app (lo crea AppAio). */
class ReglasReproduccion {
    var cine: ControlCine? = null
    var musica: ControlMusica? = null

    /** Cine está en pausa porque pusiste música en imagen en imagen (el mini reproductor lo dice). */
    var cinePausadoPorMusica by mutableStateOf(false)
        private set

    /** Lo que se pausó por el tráiler de un juego («Música», «Película»); vacío: nada. */
    var pausadoPorTrailer by mutableStateOf<Set<String>>(emptySet())
        private set
    /** Se está oyendo el tráiler de un juego. */
    var enTrailer = false
        private set

    /** Empieza a oírse el tráiler de un juego: la música y la película en imagen en imagen se pausan. */
    fun alEmpezarTrailer() {
        if (enTrailer) return
        enTrailer = true
        val que = LinkedHashSet<String>()
        musica?.let { if (it.sonando) { it.pausarGuardando(); que += "Música" } }
        cine?.let { if (it.reproduciendo && it.enImagenEnImagen && !cinePausadoPorMusica && it.pausar()) que += "Película" }
        pausadoPorTrailer = que
        if (que.isNotEmpty()) anotar("tráiler: se pausó ${que.joinToString(" y ")}")
    }

    /** Se salió del tráiler: sigue lo que se pausó por él (y nada más). */
    fun alTerminarTrailer() {
        if (!enTrailer) return
        enTrailer = false
        val que = pausadoPorTrailer
        pausadoPorTrailer = emptySet()
        if ("Música" in que) musica?.let { if (!it.sonando) it.reanudar() }
        if ("Película" in que) cine?.let { if (it.reproduciendo && it.enImagenEnImagen) it.reanudar() }
        if (que.isNotEmpty()) anotar("fin del tráiler: sigue ${que.joinToString(" y ")}")
    }

    /** Lo que se hizo, en orden (para las pruebas y para depurar). */
    val registro = ArrayDeque<String>()

    private fun anotar(s: String) {
        registro.addLast(s)
        while (registro.size > 50) registro.removeFirst()
    }

    /** Se abrió un juego (desde AIO o desde otra tienda): se cierra la película o serie. La música es de ModoJuego. */
    fun alAbrirJuego() {
        val c = cine ?: return
        if (c.reproduciendo) {
            c.cerrarReproduccion()
            cinePausadoPorMusica = false
            anotar("juego: se cerró Cine")
        }
    }

    /** Empezó una película o serie: la música se pausa y guarda su lugar. */
    fun alEmpezarCine() {
        cinePausadoPorMusica = false
        val m = musica ?: return
        if (m.sonando) {
            m.pausarGuardando()
            anotar("cine: se pausó la música")
        }
    }

    /** Se cerró la película o serie. */
    fun alTerminarCine() {
        cinePausadoPorMusica = false
    }

    /**
     * Empezó (o siguió) a sonar tu música: si Cine está en imagen en imagen, se pausa (y sigue solo al pausar la
     * música).
     */
    fun alEmpezarMusica() {
        // la pusiste tú a la mitad de un tráiler: ya no hay que reanudarla
        if (enTrailer) {
            // y la película que estaba en la ventanita espera ahora a la música
            if ("Película" in pausadoPorTrailer) cinePausadoPorMusica = true
            pausadoPorTrailer = emptySet()
        }
        val c = cine ?: return
        if (c.reproduciendo && c.enImagenEnImagen && !cinePausadoPorMusica && c.pausar()) {
            cinePausadoPorMusica = true
            anotar("música: se pausó Cine (imagen en imagen)")
        }
    }

    /** Se pausó o se detuvo tu música: Cine sigue solo si se había pausado por ella. */
    fun alPausarMusica() {
        // la pausó un tráiler, no tú: la película sigue esperando a la música
        if (!cinePausadoPorMusica || enTrailer) return
        cinePausadoPorMusica = false
        val c = cine ?: return
        if (c.reproduciendo) {
            c.reanudar()
            anotar("música en pausa: Cine sigue")
        }
    }
}
