package com.aio.entrada

/**
 * El volumen con el control en toda AIO: Vista mantenida y ↑ ↓ (cruceta o palanca). Vista sola sigue haciendo lo suyo
 * (pausar o seguir), pero al soltarla: mientras está presionada no se sabe si viene ↑ o ↓. Con el teclado, + y − lo hacen
 * directo. Qué volumen es (la película o la Música) lo decide [alCambiar], que lo pone la app.
 */
class CombinacionVolumen {
    /** Un paso arriba (1) o abajo (−1). null: nadie lo atiende y Vista es un botón normal. */
    var alCambiar: ((paso: Int) -> Unit)? = null

    private var abajo = false
    private var usada = false

    /**
     * null: el evento no es de la combinación. [seguir] manda un botón a las pantallas (el toque de Vista que se guardó).
     */
    fun evento(e: EventoEntrada, seguir: (EventoEntrada) -> Boolean): Boolean? {
        val cambiar = alCambiar ?: return null
        when (e.boton) {
            Boton.Vista -> when (e.tipo) {
                TipoEvento.Pulsar -> { abajo = true; usada = false }
                TipoEvento.Repetir -> if (!abajo) return null
                TipoEvento.Soltar -> {
                    if (!abajo) return null
                    abajo = false
                    if (!usada) { seguir(e.copy(tipo = TipoEvento.Pulsar)); seguir(e) }
                }
            }
            Boton.Arriba, Boton.Abajo -> {
                if (!abajo) return null
                if (e.baja) { usada = true; cambiar(if (e.boton == Boton.Arriba) 1 else -1) } else if (!usada) return null
            }
            else -> return null
        }
        return true
    }

    fun cancelar() { abajo = false; usada = false }
}
