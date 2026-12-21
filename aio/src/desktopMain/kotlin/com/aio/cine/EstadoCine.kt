package com.aio.cine

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Estado de Cine mientras AIO está abierto: la pestaña (LT/RT) y la pila de lo abierto encima (ficha, fuentes,
 * reproductor). B quita lo de arriba; sin nada encima, B regresa al Inicio de AIO (lo decide la app).
 */
class EstadoCine {
    var pestana by mutableStateOf(PestanaCine.Inicio)
    val pila = mutableStateListOf<PantallaCine>()
    /** Lo escrito en Buscar. */
    var busqueda by mutableStateOf("")
    /** Temporada elegida en la ficha (LB/RB), por título. */
    val temporadas = mutableMapOf<String, Int>()
    /** Un aviso de Cine (abajo al centro). */
    var aviso by mutableStateOf<String?>(null)
    /** La ventana «Importar colecciones»: null cerrada; si no, el JSON escrito. */
    var importarColecciones by mutableStateOf<String?>(null)
    /** El complemento que se está moviendo con ↑↓ (Complementos). */
    var moviendo by mutableStateOf<MovimientoComplemento?>(null)
    /** Filtros, orden y vista de la Biblioteca (se quedan al cambiar de pestaña). */
    val biblioteca = FiltrosBiblioteca()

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
    val enReproductor: Boolean get() = arriba is PantallaCine.Reproductor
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
        if (p is PantallaCine.Reproductor) soltarPip()
        pila.add(p)
    }

    fun abrirFicha(titulo: TituloCine, desde: String? = null) =
        abrir(PantallaCine.Ficha(titulo.tipo, titulo.id, titulo.nombre, desde ?: (arriba as? PantallaCine.Ficha)?.nombre ?: pestana.titulo))

    /** Cambia lo de arriba por [p] (p. ej. Fuentes por el reproductor con la reproducción automática). */
    fun reemplazar(p: PantallaCine) {
        if (p is PantallaCine.Reproductor) soltarPip()
        val quitada = pila.removeLastOrNull()
        pila.add(p)
        quitada?.let { if (it != p) alSoltar(it) }
    }

    /** B: quita lo de arriba; false si no había nada. */
    fun volver(): Boolean {
        val quitada = pila.removeLastOrNull() ?: return false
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

/** Orden de la Biblioteca. */
enum class OrdenBibliotecaCine(val titulo: String) { Recientes("Añadidos recientes"), Nombre("Nombre"), Anio("Año") }

/** Lo elegido en la Biblioteca de Cine. */
class FiltrosBiblioteca {
    /** «movie», «series»…; null: todos los tipos. */
    var tipo by mutableStateOf<String?>(null)
    var orden by mutableStateOf(OrdenBibliotecaCine.Recientes)
    /** Filas por tipo en lugar de la cuadrícula. */
    var enFilas by mutableStateOf(false)
    /** null: todo. */
    var estado by mutableStateOf<EstadoBiblioteca?>(null)
}

/** Un complemento que se mueve con ↑↓: de dónde salió y dónde va (A lo suelta ahí, B lo regresa). */
data class MovimientoComplemento(val url: String, val desde: Int, val hasta: Int)
