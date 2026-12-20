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
        com.aio.musica.colorMusica(c.id, c.color), v.progreso, sonando = v.sonando,
    )
}

/**
 * Los juegos del Carrusel: los de la biblioteca con los filtros y el orden del panel (de fábrica, todos, los que abriste
 * más recientemente primero; sin abrir, los más jugados). Solo se dibujan las portadas cercanas al enfoque.
 */
internal fun carruselReal(visibles: List<JuegoBiblioteca>): List<JuegoCarrusel> =
    visibles.map { j ->
        JuegoCarrusel(
            j.nombre, j.color, j.tienda, portada = j.portada, id = j.id, favorito = j.favorito,
            generos = com.aio.juegos.Categoria.entries.filter { it in j.categorias }.take(3).joinToString(" · ") { it.titulo },
        )
    }
