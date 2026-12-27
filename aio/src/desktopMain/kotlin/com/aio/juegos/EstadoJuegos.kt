package com.aio.juegos

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** De dónde se abrió la página de un juego: su lista es la que recorren LB y RB. */
enum class OrigenFicha { Biblioteca, Carrusel, Descubrir }

/** Estado de la sección Juegos mientras AIO está abierto. Juegos abre directo en sus pestañas (Biblioteca, Descubrir…). */
class EstadoJuegos {
    var pestana by mutableStateOf(PestanaJuegos.Biblioteca)
    val biblioteca = EstadoBiblioteca()
    val descubrir = EstadoDescubrir()
    val descargas = EstadoDescargas()
    val estadisticas = EstadoEstadisticas()
    /** La edición abierta de «Agregar juegos» (null: no hay; la pestaña no se ve). */
    internal var agregar by mutableStateOf<EdicionAgregar?>(null)
    /** El juego que se está abriendo con Start: su animación de inicio se ve encima (null: ninguno). */
    var iniciandoConStart by mutableStateOf<String?>(null)
    /** «Lossless Scaling para este juego» abierto encima (para el programa en edición). */
    var lossless by mutableStateOf(false)
    /** La página del juego abierta (id), encima de lo demás. */
    var ficha by mutableStateOf<String?>(null)
    /** Se regresa a la página de este juego con su banda sonora abierta (B en el álbum que se vio desde ahí). */
    var volverABanda: String? = null
    /** La página abierta de un juego de tus fuentes (de Descubrir), encima de las pestañas. */
    var descarga by mutableStateOf<String?>(null)
    /** La lista de fuentes de ese juego (la página de descarga de siempre), encima de su página. */
    var fuentesDe by mutableStateOf<String?>(null)
    /**
     * La lista de donde se abrió la página del juego (sus ids, en el orden y con los filtros que tenía):
     * LB y RB pasan al juego de al lado sin volver a la lista.
     */
    var listaFicha by mutableStateOf<List<String>>(emptyList())
        private set
    var origenFicha by mutableStateOf(OrigenFicha.Biblioteca)
        private set

    /** Abre la página de un juego (Biblioteca o Carrusel) recordando la lista de donde salió. */
    fun abrirFicha(id: String, lista: List<String>, origen: OrigenFicha = OrigenFicha.Biblioteca) {
        listaFicha = lista; origenFicha = origen; ficha = id
    }

    /** Abre la página de un juego de Descubrir recordando la lista (con su orden y filtros). */
    fun abrirDescarga(id: String, lista: List<String>) {
        listaFicha = lista; origenFicha = OrigenFicha.Descubrir; descarga = id
    }

    /** El juego de al lado de [id] en la lista de donde se abrió ([d] = -1 el anterior, 1 el siguiente); null si no hay. */
    fun juegoAlLado(id: String?, d: Int): String? {
        val i = listaFicha.indexOf(id ?: return null)
        return if (i < 0) null else listaFicha.getOrNull(i + d)
    }

    /** Al llegar a la Biblioteca, el enfoque va a su primer juego (una vez). */
    var enfocarPrimero by mutableStateOf(false)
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
