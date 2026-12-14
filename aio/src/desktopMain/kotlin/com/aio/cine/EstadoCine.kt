package com.aio.cine

import androidx.compose.runtime.getValue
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

    /** Se llama al quitar de la pila una pantalla de Fuentes o del reproductor (el motor libera lo suyo). */
    var alSoltar: (PantallaCine) -> Unit = {}

    val arriba: PantallaCine? get() = pila.lastOrNull()
    val enReproductor: Boolean get() = arriba is PantallaCine.Reproductor
    /** ¿Hay un reproductor en la pila (aunque esté tapado)? */
    val reproduciendo: Boolean get() = pila.any { it is PantallaCine.Reproductor }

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
        pila.add(p)
    }

    fun abrirFicha(titulo: TituloCine) = abrir(PantallaCine.Ficha(titulo.tipo, titulo.id, titulo.nombre))

    /** Cambia lo de arriba por [p] (p. ej. Fuentes por el reproductor con la reproducción automática). */
    fun reemplazar(p: PantallaCine) {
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
        val i = pila.indexOfFirst { it is PantallaCine.Reproductor || it is PantallaCine.Fuentes }
        if (i < 0) return
        while (pila.size > i) volver()
    }

    /** La navegación que usa el motor desde Fuentes o desde el reproductor de [desde]. */
    fun navegacion(desde: PantallaCine): NavegacionCine = object : NavegacionCine {
        override fun abrirReproductor(clave: Long) {
            if (arriba == desde) abrir(PantallaCine.Reproductor(clave))
        }

        override fun reemplazarPorReproductor(clave: Long) {
            if (arriba == desde) reemplazar(PantallaCine.Reproductor(clave)) else abrir(PantallaCine.Reproductor(clave))
        }

        override fun volver() {
            if (arriba == desde) this@EstadoCine.volver() else cerrar(desde)
        }
    }
}
