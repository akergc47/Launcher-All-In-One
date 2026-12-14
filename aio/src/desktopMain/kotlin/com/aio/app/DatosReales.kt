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
import com.aio.juegos.colorAmigo
import com.aio.juegos.haceCuanto
import com.aio.juegos.motor.Friend
import com.aio.juegos.motor.FriendStatus
import com.aio.juegos.motor.HowLongToBeat
import com.aio.juegos.motor.PlaySession
import com.aio.datos.AmigoEnLinea
import java.time.LocalDate
import java.time.ZoneId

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

/**
 * El Panel con lo de verdad: continuar, fijados, amigos de Steam en línea (y quiénes juegan lo que vas a continuar) y
 * tu semana (las sesiones de juegos, sin apps). [amigosLeidos]: ya se leyó tu lista de amigos.
 */
internal fun panelReal(
    todos: List<JuegoBiblioteca>,
    sesiones: List<PlaySession> = emptyList(),
    amigos: List<Friend> = emptyList(),
    amigosLeidos: Boolean = false,
    hoy: LocalDate = LocalDate.now(),
    zona: ZoneId = ZoneId.systemDefault(),
): DatosPanel {
    val recientes = recientesDe(todos)
    val fijados = todos.filter { it.favorito }.ifEmpty { todos.sortedByDescending { it.minutos } }.take(6)
    val primero = todos.filter { it.ultimaVez != null }.maxByOrNull { it.ultimaVez!! }
    val continuar = primero?.let { p -> recientes.firstOrNull { it.id == p.id }?.let { ContinuarJugando(it, ultimaVez(p), 0) } }
        ?: recientes.firstOrNull()?.let { ContinuarJugando(it, "nunca", 0) }
        ?: MuestraPanel.panel.continuar
    val jugandolo = amigos.filter { a ->
        a.status == FriendStatus.IN_GAME && a.activity?.let { HowLongToBeat.similarity(it, continuar.juego.nombre) >= 0.8 } == true
    }
    val enLinea = amigos.filter { it.status != FriendStatus.OFFLINE }.sortedBy { it.status.rank }.take(3)
    val juegos = todos.filter { !it.esApp }.map { it.id }.toSet()
    val (alturas, resaltado, resumen) = semanaReal(sesiones.filter { it.gameId in juegos }, hoy, zona)
    return MuestraPanel.panel.copy(
        continuar = continuar.copy(amigosJugando = jugandolo.size),
        avataresJugando = jugandolo.take(3).map { it.name.take(1).uppercase() to colorAmigo(it.id) },
        amigos = enLinea.map { AmigoEnLinea(it.name, it.activity ?: it.status.label, colorAmigo(it.id), it.status == FriendStatus.IN_GAME) },
        sinAmigos = if (amigosLeidos) "Nadie en línea ahora" else "Pon tu clave de Steam en Configuración para ver a tus amigos",
        semana = alturas,
        diaResaltado = resaltado,
        resumenSemana = resumen,
        fijados = fijados.map { j -> JuegoReciente(j.nombre, "", j.color, j.tienda, portada = j.portada, id = j.id) },
    )
}

/**
 * «Tu semana»: el alto de la barra de cada día de lunes a domingo (de 4 a 74 px, el día que más jugaste es el más
 * alto), hoy resaltado, y «14.2 h esta semana · +3 h» (contra la semana anterior). Cada sesión cuenta el día que empezó.
 */
internal fun semanaReal(sesiones: List<PlaySession>, hoy: LocalDate, zona: ZoneId): Triple<List<Int>, Int, String> {
    val lunes = hoy.with(java.time.DayOfWeek.MONDAY)
    val porDia = LongArray(7)
    var anterior = 0L
    for (s in sesiones) {
        val dia = java.time.Instant.ofEpochMilli(s.startMs).atZone(zona).toLocalDate()
        val d = java.time.temporal.ChronoUnit.DAYS.between(lunes, dia)
        when (d) {
            in 0L..6L -> porDia[d.toInt()] += s.minutes
            in -7L..-1L -> anterior += s.minutes
        }
    }
    val max = porDia.maxOrNull() ?: 0L
    val alturas = porDia.map { m -> if (m <= 0 || max <= 0) 4 else (8 + 66 * m / max).toInt() }
    val total = porDia.sum()
    val horas = String.format(java.util.Locale.US, "%.1f", total / 60.0).removeSuffix(".0")
    val dif = Math.round((total - anterior) / 60.0)
    val resumen = when {
        total == 0L -> "Sin jugar esta semana"
        anterior == 0L || dif == 0L -> "$horas h esta semana"
        else -> "$horas h esta semana · ${if (dif > 0) "+" else "−"}${kotlin.math.abs(dif)} h"
    }
    return Triple(alturas, hoy.dayOfWeek.value - 1, resumen)
}

internal fun carruselReal(todos: List<JuegoBiblioteca>): List<JuegoCarrusel> =
    recientesDe(todos, cuantos = 12).map { r -> JuegoCarrusel(r.nombre, r.color, r.tienda, portada = r.portada, id = r.id) }
