package com.aio.app

import com.aio.datos.JuegoCarrusel
import com.aio.juegos.JuegoBiblioteca

/*
 * Lo que muestra el Inicio (el Carrusel) con la biblioteca de verdad: los últimos juegos y la canción del reproductor.
 */

/** «Última canción» del Inicio: la que está en el reproductor (sonando o en pausa); sin ninguna, no hay tarjeta. */
internal fun ultimaCancionReal(v: com.aio.musica.VistaReproduccion): com.aio.datos.UltimaCancion? {
    val c = v.actual ?: return null
    return com.aio.datos.UltimaCancion(
        c.titulo, c.artista, "${com.aio.musica.formatoTiempo(v.posicionMs)} de ${com.aio.musica.formatoTiempo(v.duracionMs)}",
        com.aio.musica.colorMusica(c.id, c.color), v.progreso,
    )
}

/** Los juegos del Carrusel: los últimos que abriste (los más recientes primero; sin abrir, los más jugados). */
internal fun carruselReal(todos: List<JuegoBiblioteca>, cuantos: Int = 12): List<JuegoCarrusel> =
    todos.sortedWith(compareByDescending<JuegoBiblioteca> { it.ultimaVez ?: 0L }.thenByDescending { it.minutos })
        .take(cuantos)
        .map { j -> JuegoCarrusel(j.nombre, j.color, j.tienda, portada = j.portada, id = j.id) }
