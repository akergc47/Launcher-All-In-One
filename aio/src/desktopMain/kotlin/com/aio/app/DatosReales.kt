package com.aio.app

import com.aio.datos.JuegoCarrusel
import com.aio.juegos.JuegoBiblioteca

/*
 * Lo que muestra el Inicio (el Carrusel) con la biblioteca de verdad: los últimos juegos.
 */

/**
 * Los juegos del Carrusel: los de la biblioteca con los filtros y el orden del panel (de fábrica, todos, los que abriste
 * más recientemente primero; sin abrir, los más jugados). Solo se dibujan las portadas cercanas al enfoque.
 */
internal fun carruselReal(visibles: List<JuegoBiblioteca>): List<JuegoCarrusel> =
    visibles.map { j ->
        JuegoCarrusel(
            j.nombre, j.color, j.tienda, portada = j.portada, id = j.id, favorito = j.favorito,
            fondo = j.fondo, ultimaVez = j.ultimaVez, tamanoBytes = j.tamanoBytes, instalado = j.instalado, oculto = j.oculto, logo = j.logo,
            generos = com.aio.juegos.Categoria.entries.filter { it in j.categorias }.take(3).joinToString(" · ") { it.titulo },
        )
    }
