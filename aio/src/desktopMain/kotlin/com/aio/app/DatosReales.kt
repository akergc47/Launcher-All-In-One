package com.aio.app

import com.aio.datos.ContinuarJugando
import com.aio.datos.DatosInicio
import com.aio.datos.DatosPanel
import com.aio.datos.ElementoColumna
import com.aio.datos.JuegoCarrusel
import com.aio.datos.JuegoReciente
import com.aio.datos.Muestra
import com.aio.datos.MuestraPanel
import com.aio.juegos.JuegoBiblioteca
import com.aio.juegos.haceCuanto

/*
 * Lo que muestra el Inicio con la biblioteca de verdad. La parte de juegos (últimos juegos, continuar, fijados,
 * cuántos hay) sale de la biblioteca; lo de Música, Cine y TV sigue con los datos de ejemplo hasta que lleguen sus
 * secciones (bloques 4, 5 y 6).
 */

/** «ayer», «hace 3 días» (para «última vez …»). */
private fun ultimaVez(j: JuegoBiblioteca): String =
    j.ultimaVez?.let { haceCuanto(it).replaceFirstChar { c -> c.lowercase() } } ?: "nunca"

internal fun datosInicioReales(todos: List<JuegoBiblioteca>): DatosInicio {
    val recientes = recientesDe(todos)
    val primero = todos.filter { it.ultimaVez != null }.maxByOrNull { it.ultimaVez!! }
    return Muestra.inicio.copy(
        recientes = recientes,
        totalBiblioteca = todos.size,
        instalados = todos.count { it.instalado },
        continuar = primero?.let { p -> recientes.firstOrNull { it.id == p.id }?.let { ContinuarJugando(it, ultimaVez(p), 0) } },
        columnas = Muestra.inicio.columnas?.copy(
            juegos = todos.sortedByDescending { it.ultimaVez ?: 0L }.take(4).map { j ->
                ElementoColumna(j.nombre, if (j.ultimaVez != null) "${j.detalle} · ${ultimaVez(j)}" else j.detalle, j.color)
            },
        ),
    )
}

internal fun panelReal(todos: List<JuegoBiblioteca>): DatosPanel {
    val recientes = recientesDe(todos)
    val fijados = todos.filter { it.favorito }.ifEmpty { todos.sortedByDescending { it.minutos } }.take(6)
    val primero = todos.filter { it.ultimaVez != null }.maxByOrNull { it.ultimaVez!! }
    val continuar = primero?.let { p -> recientes.firstOrNull { it.id == p.id }?.let { ContinuarJugando(it, ultimaVez(p), 0) } }
        ?: recientes.firstOrNull()?.let { ContinuarJugando(it, "nunca", 0) }
        ?: MuestraPanel.panel.continuar
    return MuestraPanel.panel.copy(
        continuar = continuar,
        fijados = fijados.map { j -> JuegoReciente(j.nombre, "", j.color, j.tienda, portada = j.portada, id = j.id) },
    )
}

internal fun carruselReal(todos: List<JuegoBiblioteca>): List<JuegoCarrusel> =
    recientesDe(todos, cuantos = 12).map { r -> JuegoCarrusel(r.nombre, r.color, r.tienda, portada = r.portada, id = r.id) }
