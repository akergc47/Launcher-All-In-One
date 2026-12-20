package com.aio.reproduccion

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/*
 * Reglas de reproducción (PLAN-AIO.md):
 * - Al abrir una película o serie, la música se pausa y guarda su lugar.
 * - Al abrir un juego se cierra la película o serie; la música sigue, salvo que se apague desde el menú rápido.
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
}

/** Quién manda cuando suenan o se ven varias cosas. Uno por app (lo crea AppAio). */
class ReglasReproduccion {
    var cine: ControlCine? = null
    var musica: ControlMusica? = null

    /** Cine está en pausa porque pusiste música en imagen en imagen (el mini reproductor lo dice). */
    var cinePausadoPorMusica by mutableStateOf(false)
        private set

    /** Lo que se hizo, en orden (para las pruebas y para depurar). */
    val registro = ArrayDeque<String>()

    private fun anotar(s: String) {
        registro.addLast(s)
        while (registro.size > 50) registro.removeFirst()
    }

    /** Se abrió un juego (desde AIO o desde otra tienda): se cierra la película o serie; la música sigue. */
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
        val c = cine ?: return
        if (c.reproduciendo && c.enImagenEnImagen && !cinePausadoPorMusica && c.pausar()) {
            cinePausadoPorMusica = true
            anotar("música: se pausó Cine (imagen en imagen)")
        }
    }

    /** Se pausó o se detuvo tu música: Cine sigue solo si se había pausado por ella. */
    fun alPausarMusica() {
        if (!cinePausadoPorMusica) return
        cinePausadoPorMusica = false
        val c = cine ?: return
        if (c.reproduciendo) {
            c.reanudar()
            anotar("música en pausa: Cine sigue")
        }
    }
}
