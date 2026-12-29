package com.aio.juegos

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** De dónde se abrió la página de un juego: su lista es la que recorren LB y RB. */
enum class OrigenFicha { Biblioteca, Carrusel, Descubrir }

/** Estado de la sección Juegos mientras AIO está abierto. Juegos abre directo en sus pestañas. */
class EstadoJuegos {
    var pestana by mutableStateOf(PestanaJuegos.Biblioteca)
    /** Lo escrito en «Buscar en tus juegos». */
    var busqueda by mutableStateOf("")
    /** Cuántas portadas de la Biblioteca hay puestas: crecen de [JuegosPorTanda] en [JuegosPorTanda] al bajar. */
    internal var puestas by androidx.compose.runtime.mutableIntStateOf(JuegosPorTanda)
    val estadisticas = EstadoEstadisticas()
    internal val descubrir = EstadoTienda()
    internal val descargas = EstadoDescargas()
    /** El juego de la tienda (que no está en tu biblioteca) cuya página está abierta. */
    internal var tienda by mutableStateOf<com.aio.juegos.motor.JuegoTienda?>(null)
    /** Hay una página abierta encima de las pestañas. */
    val conPagina: Boolean get() = ficha != null || tienda != null
    /** La edición abierta de «Agregar juegos» (null: no hay; la pestaña no se ve). */
    internal var agregar by mutableStateOf<EdicionAgregar?>(null)
    /** El juego que se está abriendo con Start: su animación de inicio se ve encima (null: ninguno). */
    var iniciandoConStart by mutableStateOf<String?>(null)
    /** «Lossless Scaling para este juego» abierto encima (para el programa en edición). */
    var lossless by mutableStateOf(false)
    /** La página del juego abierta (id), encima de lo demás. */
    var ficha by mutableStateOf<String?>(null)
    /** Cierra lo que Juegos pone encima de todo: la página de un juego (con sus paneles), Lossless Scaling y la animación al abrir uno. */
    fun cerrarPaginas() { ficha = null; tienda = null; lossless = false; iniciandoConStart = null }

    /** Se regresa a la página de este juego con su banda sonora abierta (B en el álbum que se vio desde ahí). */
    var volverABanda: String? = null
    /**
     * La lista de donde se abrió la página del juego (sus ids, en el orden y con los filtros que tenía):
     * LB y RB pasan al juego de al lado sin volver a la lista.
     */
    var listaFicha by mutableStateOf<List<String>>(emptyList())
        private set
    var origenFicha by mutableStateOf(OrigenFicha.Biblioteca)
        private set

    /** La página que se está abriendo empieza con su panel «Opciones» (X en el Inicio); se usa una vez. */
    var conOpciones = false

    /** Abre la página de un juego (Biblioteca o Inicio) recordando la lista de donde salió. [opciones]: ya con «Opciones» abierto. */
    fun abrirFicha(id: String, lista: List<String>, origen: OrigenFicha = OrigenFicha.Biblioteca, opciones: Boolean = false) {
        listaFicha = lista; origenFicha = origen; conOpciones = opciones; ficha = id
    }

    /** El juego de al lado de [id] en la lista de donde se abrió ([d] = -1 el anterior, 1 el siguiente); null si no hay. */
    fun juegoAlLado(id: String?, d: Int): String? {
        val i = listaFicha.indexOf(id ?: return null)
        return if (i < 0) null else listaFicha.getOrNull(i + d)
    }

    /** Al llegar a Juegos, el enfoque va al primer juego (una vez). */
    var enfocarPrimero by mutableStateOf(false)
    /** Buscar del menú lateral: al abrir Juegos, el enfoque va a la caja de búsqueda (una vez). */
    var pedirBusqueda by mutableStateOf(false)
    /** Aviso de algo que salió bien (abajo al centro, 5 s). */
    var aviso by mutableStateOf<String?>(null)

    fun abrirPestana(p: PestanaJuegos) {
        pestana = p
    }

}
