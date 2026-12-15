package com.aio.reproduccion

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/*
 * Reglas de reproducción (PLAN-AIO.md):
 * - Al abrir una película o serie, la música se pausa y guarda su lugar.
 * - Al abrir un juego se cierra la película o serie; la música sigue, salvo que se apague desde el menú rápido.
 * - Si Cine está en imagen en imagen y pones música, Cine se pausa; al pausar la música, Cine sigue solo.
 * - La música de fondo de cada juego se pausa cuando escuchas música, ves Cine o abres un juego (según «Se pausa sola
 *   cuando» de Configuración › Juegos); tu música siempre tiene prioridad.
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

/** La música de fondo de los juegos (el tema del juego enfocado en la Biblioteca). */
interface ControlMusicaFondo {
    fun pausar()
    fun reanudar()
}

/**
 * Quién manda cuando suenan o se ven varias cosas. Uno por app (lo crea AppAio). [pausaFondo] dice si la música de
 * fondo de los juegos se pausa sola en cada caso (Configuración › Juegos › «Se pausa sola cuando»).
 */
class ReglasReproduccion(
    private val pausaFondo: (MotivoPausaFondo) -> Boolean = { true },
) {
    var cine: ControlCine? = null
    var musica: ControlMusica? = null
    var musicaFondo: ControlMusicaFondo? = null

    /** Cine está en pausa porque pusiste música en imagen en imagen (el mini reproductor lo dice). */
    var cinePausadoPorMusica by mutableStateOf(false)
        private set

    /** Por qué está pausada la música de fondo de los juegos (vacío: suena si debe). */
    private val pausasFondo = mutableSetOf<MotivoPausaFondo>()

    /** Lo que se hizo, en orden (para las pruebas y para depurar). */
    val registro = ArrayDeque<String>()

    private fun anotar(s: String) {
        registro.addLast(s)
        while (registro.size > 50) registro.removeFirst()
    }

    private fun pausarFondo(m: MotivoPausaFondo) {
        if (!pausaFondo(m)) return
        val antes = pausasFondo.isEmpty()
        pausasFondo += m
        if (antes) musicaFondo?.let { it.pausar(); anotar("fondo: en pausa (${m.name})") }
    }

    private fun soltarFondo(m: MotivoPausaFondo) {
        if (!pausasFondo.remove(m)) return
        if (pausasFondo.isEmpty()) musicaFondo?.let { it.reanudar(); anotar("fondo: sigue") }
    }

    /** Se abrió un juego (desde AIO o desde otra tienda): se cierra la película o serie; la música sigue. */
    fun alAbrirJuego() {
        pausarFondo(MotivoPausaFondo.Juego)
        val c = cine ?: return
        if (c.reproduciendo) {
            c.cerrarReproduccion()
            cinePausadoPorMusica = false
            anotar("juego: se cerró Cine")
        }
    }

    /** Se cerró el último juego abierto. */
    fun alCerrarJuego() = soltarFondo(MotivoPausaFondo.Juego)

    /** Empezó una película o serie: la música se pausa y guarda su lugar. */
    fun alEmpezarCine() {
        pausarFondo(MotivoPausaFondo.Cine)
        cinePausadoPorMusica = false
        val m = musica ?: return
        if (m.sonando) {
            m.pausarGuardando()
            anotar("cine: se pausó la música")
        }
    }

    /** Se cerró la película o serie. */
    fun alTerminarCine() {
        soltarFondo(MotivoPausaFondo.Cine)
        cinePausadoPorMusica = false
    }

    /**
     * Empezó (o siguió) a sonar tu música: si Cine está en imagen en imagen, se pausa (y sigue solo al pausar la
     * música); la música de fondo de los juegos se pausa.
     */
    fun alEmpezarMusica() {
        pausarFondo(MotivoPausaFondo.Musica)
        val c = cine ?: return
        if (c.reproduciendo && c.enImagenEnImagen && !cinePausadoPorMusica && c.pausar()) {
            cinePausadoPorMusica = true
            anotar("música: se pausó Cine (imagen en imagen)")
        }
    }

    /** Se pausó o se detuvo tu música: Cine sigue solo si se había pausado por ella; vuelve la música de fondo. */
    fun alPausarMusica() {
        soltarFondo(MotivoPausaFondo.Musica)
        if (!cinePausadoPorMusica) return
        cinePausadoPorMusica = false
        val c = cine ?: return
        if (c.reproduciendo) {
            c.reanudar()
            anotar("música en pausa: Cine sigue")
        }
    }
}

/** Por qué se pausa la música de fondo de los juegos (las casillas de «Se pausa sola cuando»). */
enum class MotivoPausaFondo { Musica, Cine, Juego }
