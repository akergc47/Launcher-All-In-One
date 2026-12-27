package com.aio.cine

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Estado de Cine mientras AIO está abierto: la pestaña (LT/RT) y la pila de lo abierto encima (ficha, fuentes,
 * reproductor). B quita lo de arriba; sin nada encima, B abre el menú lateral (lo decide la app).
 */
class EstadoCine {
    var pestana by mutableStateOf(PestanaCine.Inicio)
    val pila = mutableStateListOf<PantallaCine>()
    /** Se abrió el reproductor desde que se abrió AIO: lo que guarda del video puede estar en uso. */
    var seReprodujo by mutableStateOf(false)
        private set
    /** Lo último que se abrió (su ficha o su reproducción) fue una serie; null: todavía nada desde que se abrió AIO. */
    var ultimoFueSerie: Boolean? = null
    /** Lo escrito en Buscar. */
    var busqueda by mutableStateOf("")
    /** Temporada elegida en la ficha, por título. */
    val temporadas = androidx.compose.runtime.mutableStateMapOf<String, Int>()
    /** Un aviso de Cine (abajo al centro). */
    var aviso by mutableStateOf<String?>(null)
    /** La ventana «Importar colecciones»: null cerrada; si no, el JSON escrito. */
    var importarColecciones by mutableStateOf<String?>(null)
    /** El complemento que se está moviendo con ↑↓ (Complementos). */
    var moviendo by mutableStateOf<MovimientoComplemento?>(null)
    /** Filtros y orden de la Biblioteca (se quedan al cambiar de pestaña). */
    val biblioteca = FiltrosBiblioteca()
    /** Todo, Series o Películas en el Calendario, y el mes y el día en que está. */
    val calendario = EstadoCalendario()

    /** Lo que hace L3 (o M) sin mantenerlo: el sonido del tráiler de la tarjeta abierta; null: nada. Mantenido abre el mini reproductor. */
    var alTocarL3: (() -> Unit)? = null

    private val enfoques = HashMap<Any, EnfoqueFilas>()
    /** Lo último enfocado en las páginas de lista (Colecciones, Descargas, Complementos), que usan el mapa de enfoque de AIO. */
    internal val enfocados = HashMap<PantallaCine, Any>()

    /** El enfoque de la pestaña o de la pantalla [clave]: al volver a ella, sigue donde estaba. */
    fun enfoque(clave: Any): EnfoqueFilas = enfoques.getOrPut(clave) { EnfoqueFilas() }

    /** Se llama al quitar de la pila una pantalla de Fuentes o del reproductor (el motor libera lo suyo). */
    var alSoltar: (PantallaCine) -> Unit = {}

    /**
     * El reproductor que está en imagen en imagen: ya no está en la pila (Cine y el resto de AIO se navegan normal) pero
     * sigue vivo (AppAio lo mantiene compuesto, escondido, mientras tanto). null: ninguno.
     */
    var pip by mutableStateOf<PantallaCine.Reproductor?>(null)
        private set

    /** Cambia cada vez que algo pide ver el reproductor (volver de la imagen en imagen): AppAio lleva a Cine. */
    var verReproductor by mutableIntStateOf(0)
        private set

    val arriba: PantallaCine? get() = pila.lastOrNull()
    val enImagenEnImagen: Boolean get() = pip != null
    /** ¿Hay un reproductor abierto (en la pila aunque esté tapado, o en imagen en imagen)? */
    val reproduciendo: Boolean get() = pip != null || pila.any { it is PantallaCine.Reproductor }

    /** El reproductor que debe estar compuesto ahora: el de imagen en imagen o el de más arriba de la pila. */
    val reproductorActivo: PantallaCine.Reproductor? get() = pip ?: pila.lastOrNull { it is PantallaCine.Reproductor } as? PantallaCine.Reproductor

    /** LT / RT: pestaña anterior o siguiente (con algo encima, no cambia). */
    fun moverPestana(d: Int) {
        if (pila.isNotEmpty()) return
        val t = PestanaCine.entries
        pestana = t[(pestana.ordinal + d + t.size) % t.size]
    }

    /** Va a la pestaña [p] cerrando lo que hubiera encima. */
    fun irA(p: PestanaCine) {
        while (volver()) Unit
        pestana = p
    }

    fun abrir(p: PantallaCine) {
        if (arriba == p) return
        if (p is PantallaCine.Reproductor) { seReprodujo = true; soltarPip() }
        if (p is PantallaCine.Ficha) ultimoFueSerie = p.tipo != "movie"
        pila.add(p)
    }

    fun abrirFicha(titulo: TituloCine, temporada: Int? = null, episodio: Int? = null) =
        abrir(PantallaCine.Ficha(titulo.tipo, titulo.id, titulo, temporada, episodio))

    /** Cambia lo de arriba por [p] (p. ej. Fuentes por el reproductor con la reproducción automática). */
    fun reemplazar(p: PantallaCine) {
        if (p is PantallaCine.Reproductor) { seReprodujo = true; soltarPip() }
        val quitada = pila.removeLastOrNull()
        pila.add(p)
        quitada?.let { if (it != p) alSoltar(it) }
    }

    /** B: quita lo de arriba; false si no había nada. */
    fun volver(): Boolean {
        val quitada = pila.removeLastOrNull() ?: return false
        if (quitada !in pila) { enfoques.remove(quitada); enfocados.remove(quitada) }
        alSoltar(quitada)
        return true
    }

    /** Quita [p] de la pila (si sigue ahí) y lo que tenga encima. */
    fun cerrar(p: PantallaCine) {
        val i = pila.lastIndexOf(p)
        if (i < 0) return
        while (pila.size > i) volver()
    }

    /**
     * Reglas de reproducción: al abrir un juego se cierra la película o serie (el reproductor y las fuentes que lo
     * abrieron; la ficha se queda para volver a ella).
     */
    fun cerrarReproduccion() {
        soltarPip()
        val i = pila.indexOfFirst { it is PantallaCine.Reproductor || it is PantallaCine.Fuentes }
        if (i < 0) return
        while (pila.size > i) volver()
    }

    /**
     * La película [r] pasa a imagen en imagen: sale de la pila (queda lo que había debajo: la ficha o las fuentes) y se
     * guarda en [pip]. Así se puede navegar por todo AIO con el video en una esquina.
     */
    fun entrarImagenEnImagen(r: PantallaCine.Reproductor) {
        if (pip != null || r !in pila) return
        pila.remove(r)
        pip = r
    }

    /** La imagen en imagen terminó (se pidió volver, o se cerró su ventana): el reproductor vuelve a la pila y se pide verlo. */
    fun salirImagenEnImagen(r: PantallaCine.Reproductor) {
        if (pip != r) return
        pip = null
        pila.add(r)
        verReproductor++
    }

    /** Quita el reproductor de imagen en imagen y lo libera (se abrió otra película, un juego o se cerró). */
    private fun soltarPip() {
        val r = pip ?: return
        pip = null
        alSoltar(r)
    }

    /** La navegación que usa el motor desde Fuentes o desde el reproductor de [desde]. */
    fun navegacion(desde: PantallaCine): NavegacionCine = object : NavegacionCine {
        override fun abrirReproductor(clave: Long) {
            if (pip == desde) { soltarPip(); pila.add(PantallaCine.Reproductor(clave)); verReproductor++ }
            else if (arriba == desde) abrir(PantallaCine.Reproductor(clave))
        }

        override fun reemplazarPorReproductor(clave: Long) {
            if (pip == desde) { soltarPip(); pila.add(PantallaCine.Reproductor(clave)); verReproductor++ }
            else if (arriba == desde) reemplazar(PantallaCine.Reproductor(clave)) else abrir(PantallaCine.Reproductor(clave))
        }

        override fun reemplazarPorFuentes(clave: Long) { if (arriba == desde) reemplazar(PantallaCine.Fuentes(clave)) }

        override fun volver() {
            if (pip == desde) soltarPip()
            else if (arriba == desde) this@EstadoCine.volver() else cerrar(desde)
        }

        override fun imagenEnImagen(activa: Boolean) {
            val r = desde as? PantallaCine.Reproductor ?: return
            if (activa) entrarImagenEnImagen(r) else salirImagenEnImagen(r)
        }
    }
}

/** Orden de la Biblioteca (elegirlo otra vez le da la vuelta). */
enum class OrdenBibliotecaCine(val titulo: String) { Agregado("Agregado"), Nombre("Nombre"), Anio("Año"), Calificacion("Calificación") }

/** Cómo se agrupa la Biblioteca. */
enum class GrupoBibliotecaCine(val titulo: String) { Ninguno("Ninguno"), Tipo("Tipo"), Genero("Género"), Estado("Estado") }

/** Lo elegido en la Biblioteca de Cine. */
class FiltrosBiblioteca {
    /** «movie», «series»…; null: todos los tipos. */
    var tipo by mutableStateOf<String?>(null)
    var genero by mutableStateOf<String?>(null)
    var orden by mutableStateOf(OrdenBibliotecaCine.Agregado)
    /** De más a menos (los más nuevos primero); al revés si no. */
    var descendente by mutableStateOf(true)
    var grupo by mutableStateOf(GrupoBibliotecaCine.Ninguno)
    /** null: todos. */
    var estado by mutableStateOf<EstadoBiblioteca?>(null)

    val hayFiltros: Boolean get() = tipo != null || genero != null || estado != null

    /** Los títulos de [v] que pasan los filtros, en su orden y en sus grupos (un solo grupo sin nombre si no se agrupa). */
    fun aplicar(v: VistaBibliotecaCine): List<Pair<String, List<TituloCine>>> {
        val estadoDe = { t: TituloCine -> v.estados[t.clave] ?: EstadoBiblioteca.Pendiente }
        val lista = v.titulos.filter { (tipo == null || it.tipo == tipo) && (genero == null || genero in it.generos) && (estado == null || estadoDe(it) == estado) }
        val enOrden = when (orden) {
            // ya vienen los más nuevos primero
            OrdenBibliotecaCine.Agregado -> lista.reversed()
            OrdenBibliotecaCine.Nombre -> lista.sortedWith(compareBy(java.text.Collator.getInstance(java.util.Locale("es", "MX"))) { it.nombre })
            OrdenBibliotecaCine.Anio -> lista.sortedBy { it.anio?.take(4)?.toIntOrNull() ?: 0 }
            OrdenBibliotecaCine.Calificacion -> lista.sortedBy { it.calificacion?.toFloatOrNull() ?: 0f }
        }.let { if (descendente) it.reversed() else it }
        return when (grupo) {
            GrupoBibliotecaCine.Ninguno -> listOf("" to enOrden)
            GrupoBibliotecaCine.Tipo -> enOrden.groupBy { nombreTipo(it.tipo) }.toList()
            GrupoBibliotecaCine.Genero -> enOrden.groupBy { it.generos.firstOrNull() ?: "Sin género" }.toList().sortedBy { it.first }
            GrupoBibliotecaCine.Estado -> EstadoBiblioteca.entries.mapNotNull { e -> enOrden.filter { estadoDe(it) == e }.takeIf { it.isNotEmpty() }?.let { e.titulo to it } }
        }.filter { it.second.isNotEmpty() }
    }
}

/** «Películas», «Series»… para el «type» de Stremio. */
internal fun nombreTipo(tipo: String): String = when (tipo) {
    "movie" -> "Películas"
    "series" -> "Series"
    "tv" -> "TV"
    "anime" -> "Anime"
    "channel" -> "Canales"
    else -> tipo.replaceFirstChar { it.uppercase() }
}

/** Lo que muestra el Calendario. */
enum class FiltroCalendario(val titulo: String) { Todo("Todo"), Series("Series"), Peliculas("Películas") }

/** Dónde está el Calendario: el filtro, el mes y el día elegido (null: hoy). */
class EstadoCalendario {
    var filtro by mutableStateOf(FiltroCalendario.Todo)
    var mes by mutableStateOf<java.time.YearMonth?>(null)
    var dia by mutableStateOf<java.time.LocalDate?>(null)
}

/**
 * Un complemento que se mueve: de dónde salió y dónde va. [sostenido]: se levantó con A sostenido o con el mouse y al soltar se queda;
 * si no (con X), A lo deja. B lo regresa.
 */
data class MovimientoComplemento(val url: String, val desde: Int, val hasta: Int, val sostenido: Boolean = false)
