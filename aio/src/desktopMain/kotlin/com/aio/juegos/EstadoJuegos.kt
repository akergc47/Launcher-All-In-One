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
    /** La edición abierta de «Agregar» (null: no hay; la pestaña no se ve). */
    internal var agregar by mutableStateOf<EdicionAgregar?>(null)
    /** El juego que se está abriendo con Start: su animación de inicio se ve encima (null: ninguno). */
    var iniciandoConStart by mutableStateOf<String?>(null)
    /** «Lossless Scaling para este juego» abierto encima (para el programa en edición). */
    var lossless by mutableStateOf(false)
    /** La página del juego abierta (id), encima de lo demás. */
    var ficha by mutableStateOf<String?>(null)
    /** La página de descarga abierta (juego del catálogo de Descubrir), encima de las pestañas. */
    var descarga by mutableStateOf<String?>(null)
    /** Buscar del menú lateral: al abrir Biblioteca o Descubrir, el enfoque va a su caja de búsqueda (una vez). */
    var pedirBusqueda by mutableStateOf(false)
    /** Aviso de algo que salió bien (abajo al centro, 5 s). */
    var aviso by mutableStateOf<String?>(null)

    fun abrirPestana(p: PestanaJuegos) {
        pestana = p
    }

    /** LT / RT: pestaña anterior o siguiente. */
    fun moverPestana(d: Int) {
        val t = PestanaJuegos.visibles(agregar != null)
        val i = t.indexOf(pestana).coerceAtLeast(0)
        pestana = t[(i + d + t.size) % t.size]
    }
}
