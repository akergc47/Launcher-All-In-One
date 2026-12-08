package com.aio.juegos

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Lo que se ve en Juegos: el inicio de Juegos (con su tema) o las pestañas (Biblioteca, Descubrir…). */
enum class VistaJuegos { Inicio, Pestanas }

/** Estado de la sección Juegos mientras AIO está abierto. */
class EstadoJuegos {
    var vista by mutableStateOf(VistaJuegos.Inicio)
    var pestana by mutableStateOf(PestanaJuegos.Biblioteca)
    val biblioteca = EstadoBiblioteca()
    /** Cuadro enfocado en el inicio de Juegos (el último es la biblioteca). */
    var enfocadoInicio by mutableIntStateOf(0)
    /** La página del juego abierta (id), encima de lo demás. */
    var ficha by mutableStateOf<String?>(null)

    fun abrirPestana(p: PestanaJuegos) {
        pestana = p
        vista = VistaJuegos.Pestanas
    }

    /** LT / RT: pestaña anterior o siguiente. */
    fun moverPestana(d: Int) {
        val t = PestanaJuegos.entries
        pestana = t[(pestana.ordinal + d + t.size) % t.size]
    }
}
