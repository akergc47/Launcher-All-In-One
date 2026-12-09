package com.aio.juegos

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Estado de la sección Juegos mientras AIO está abierto. Juegos abre directo en sus pestañas (Biblioteca, Descubrir…). */
class EstadoJuegos {
    var pestana by mutableStateOf(PestanaJuegos.Biblioteca)
    val biblioteca = EstadoBiblioteca()
    val descubrir = EstadoDescubrir()
    val descargas = EstadoDescargas()
    val estadisticas = EstadoEstadisticas()
    /** La página del juego abierta (id), encima de lo demás. */
    var ficha by mutableStateOf<String?>(null)
    /** La página de descarga abierta (juego del catálogo de Descubrir), encima de las pestañas. */
    var descarga by mutableStateOf<String?>(null)
    /** Aviso de algo que salió bien (abajo al centro, 5 s). */
    var aviso by mutableStateOf<String?>(null)

    fun abrirPestana(p: PestanaJuegos) {
        pestana = p
    }

    /** LT / RT: pestaña anterior o siguiente. */
    fun moverPestana(d: Int) {
        val t = PestanaJuegos.entries
        pestana = t[(pestana.ordinal + d + t.size) % t.size]
    }
}
