package com.aio.reproduccion

/*
 * Reglas de reproducción (PLAN-AIO.md):
 * - Al abrir una película o serie, la música se pausa y guarda su lugar.
 * - Al abrir un juego se cierra la película o serie; la música sigue, salvo que se apague desde el menú rápido.
 * - Si Cine está en imagen en imagen y pones música, Cine se pausa; al pausar la música, Cine sigue solo.
 * - La música de fondo de cada juego se pausa cuando escuchas música, ves Cine o abres un juego.
 *
 * Música llega en el bloque 5: aquí solo queda su enganche ([ControlMusica]), sin simular nada.
 */

/** Lo que las reglas pueden pedirle a Cine (lo pone la sección Cine). */
interface ControlCine {
    /** ¿Hay una película o serie abierta en el reproductor? */
    val reproduciendo: Boolean

    /** Cierra el reproductor (y las fuentes que lo abrieron). */
    fun cerrarReproduccion()
}

/** Lo que las reglas pueden pedirle a Música (bloque 5). */
interface ControlMusica {
    val sonando: Boolean

    /** Pausa y guarda el lugar de la canción. */
    fun pausarGuardando()
}

/** Quién manda cuando suenan o se ven varias cosas. Uno por app (lo crea AppAio). */
class ReglasReproduccion {
    var cine: ControlCine? = null
    var musica: ControlMusica? = null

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
            anotar("juego: se cerró Cine")
        }
    }

    /** Empezó una película o serie: la música se pausa y guarda su lugar. */
    fun alEmpezarCine() {
        val m = musica ?: return
        if (m.sonando) {
            m.pausarGuardando()
            anotar("cine: se pausó la música")
        }
    }
}
