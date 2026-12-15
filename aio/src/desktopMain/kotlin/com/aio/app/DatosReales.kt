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
import com.aio.datos.DescargaActiva
import com.aio.datos.Sugerencia
import java.time.LocalDate
import java.time.ZoneId

/*
 * Lo que muestra el Inicio con la biblioteca de verdad. La parte de juegos (últimos juegos, continuar, fijados,
 * cuántos hay) sale de la biblioteca; lo de Música y Cine sigue con los datos de ejemplo hasta que lleguen sus
 * secciones (bloques 4, 5 y 6).
 */

/** «ayer», «hace 3 días» (para «última vez …»). */
private fun ultimaVez(j: JuegoBiblioteca): String =
    j.ultimaVez?.let { haceCuanto(it).replaceFirstChar { c -> c.lowercase() } } ?: "nunca"

/** «Última canción» del Inicio: la que está en el reproductor (sonando o en pausa); sin ninguna, no hay tarjeta. */
internal fun ultimaCancionReal(v: com.aio.musica.VistaReproduccion): com.aio.datos.UltimaCancion? {
    val c = v.actual ?: return null
    return com.aio.datos.UltimaCancion(
        c.titulo, c.artista, "${com.aio.musica.formatoTiempo(v.posicionMs)} de ${com.aio.musica.formatoTiempo(v.duracionMs)}",
        com.aio.musica.colorMusica(c.id, c.color), v.progreso,
    )
}

/** La columna de Música del Inicio Columnas: lo que suena y lo último que abriste en Música (hasta 4). */
internal fun columnaMusicaReal(v: com.aio.musica.VistaReproduccion, recientes: List<com.aio.musica.TarjetaMusica>): List<ElementoColumna> {
    val sonando = v.actual?.let { ElementoColumna(it.titulo, (if (v.sonando) "Sonando · " else "En pausa · ") + it.artista, com.aio.musica.colorMusica(it.id, it.color)) }
    val lista = recientes.map { t ->
        ElementoColumna(t.titulo, t.detalle.ifBlank { "Música" }, com.aio.musica.colorMusica(t.ref.id, t.color), redondo = t.redonda)
    }
    return (listOfNotNull(sonando) + lista).take(4)
}

internal fun datosInicioReales(
    todos: List<JuegoBiblioteca>,
    descarga: DescargaActiva? = null,
    paraTi: List<Sugerencia> = emptyList(),
    ultimaCancion: com.aio.datos.UltimaCancion? = null,
    musica: List<ElementoColumna> = emptyList(),
): DatosInicio {
    val recientes = recientesDe(todos)
    val primero = todos.filter { it.ultimaVez != null }.maxByOrNull { it.ultimaVez!! }
    return Muestra.inicio.copy(
        descarga = descarga,
        paraTi = paraTi,
        recientes = recientes,
        totalBiblioteca = todos.size,
        instalados = todos.count { it.instalado },
        continuar = primero?.let { p -> recientes.firstOrNull { it.id == p.id }?.let { ContinuarJugando(it, ultimaVez(p), 0) } },
        // lo de Música es lo de verdad (o nada), nunca la canción de muestra
        ultimaCancion = ultimaCancion,
        columnas = Muestra.inicio.columnas?.copy(
            musica = musica,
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
    descarga: DescargaActiva? = null,
    nuevos: List<com.aio.juegos.TarjetaDescubrir> = emptyList(),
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
        descarga = descarga,
        nuevoEnFuentes = nuevos.map { it.color },
        portadasNuevas = nuevos.map { it.portada },
        idsNuevos = nuevos.map { it.id },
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

/** La descarga que va ahora (y la que sigue), para el Inicio; null si no hay ninguna en curso. [nombre]: el nombre limpio. */
internal fun descargaReal(trabajos: List<com.aio.juegos.motor.DownloadJob>, nombre: (String) -> String): DescargaActiva? {
    val activa = trabajos.firstOrNull { it.state.active } ?: return null
    val siguiente = trabajos.firstOrNull { it.state == com.aio.juegos.motor.DownloadState.QUEUED && it.id != activa.id }
    val bajando = activa.state == com.aio.juegos.motor.DownloadState.DOWNLOADING
    val mb = activa.speedBps / (1024.0 * 1024)
    val velocidad = when {
        !bajando -> activa.state.label
        mb >= 10 -> "${Math.round(mb)} MB/s"
        mb > 0 -> String.format(java.util.Locale.US, "%.1f MB/s", mb)
        else -> activa.state.label
    }
    val falta = activa.etaSeconds?.takeIf { bajando }?.let { s ->
        "faltan " + if (s >= 3600) "${s / 3600} h ${(s % 3600) / 60} min" else "${((s + 59) / 60).coerceAtLeast(1)} min"
    }
    return DescargaActiva(nombre(activa.title), (activa.progress * 100).toInt().coerceIn(0, 100), velocidad, falta, siguiente?.let { nombre(it.title) })
}

/** El nombre sin mayúsculas, espacios ni signos (para saber si un juego de Descubrir ya está en tu biblioteca). */
private fun clave(nombre: String) = nombre.lowercase(java.util.Locale.ROOT).filter { it.isLetterOrDigit() }

/**
 * «Para ti» (de Descubrir): hasta cuatro juegos de tus fuentes que aún no tienes: uno del género que más juegas, el
 * mejor valorado en Steam, el estreno más reciente (de los últimos 90 días) y uno en oferta.
 */
internal fun paraTiReal(catalogo: List<com.aio.juegos.TarjetaDescubrir>, todos: List<JuegoBiblioteca>, hoy: LocalDate = LocalDate.now()): List<Sugerencia> {
    val tuyos = todos.map { clave(it.nombre) }.toSet()
    val libres = catalogo.filter { clave(it.nombre) !in tuyos }
    val usados = HashSet<String>()
    val r = ArrayList<Sugerencia>()
    fun agregar(t: com.aio.juegos.TarjetaDescubrir?, razon: (com.aio.juegos.TarjetaDescubrir) -> String) {
        if (t == null || !usados.add(t.id)) return
        r += Sugerencia(t.nombre, razon(t), t.color, imagen = t.portada, id = t.id)
    }
    // el género que más juegas (en minutos), entre los que Descubrir conoce
    val genero = todos.filter { !it.esApp }.flatMap { j -> j.categorias.map { it.titulo to j.minutos } }
        .groupBy({ it.first }, { it.second }).mapValues { it.value.sum() }.filterValues { it > 0 }
        .entries.sortedByDescending { it.value }
        .firstNotNullOfOrNull { (t, _) -> com.aio.juegos.GeneroJuego.entries.firstOrNull { it.titulo == t } }
    if (genero != null) {
        agregar(libres.filter { genero in it.generos }.maxByOrNull { it.steam ?: -1 }) { "Por tus horas en ${genero.titulo.lowercase()}" }
    }
    agregar(libres.filter { it.id !in usados && (it.steam ?: -1) >= 0 }.maxByOrNull { it.steam ?: -1 }) { "${it.steam} % positivas en Steam" }
    agregar(
        libres.filter { it.id !in usados && it.lanzamiento != null && !it.lanzamiento.isAfter(hoy) && !it.lanzamiento.isBefore(hoy.minusDays(90)) }
            .maxByOrNull { it.lanzamiento!! },
    ) { t ->
        val dias = java.time.temporal.ChronoUnit.DAYS.between(t.lanzamiento, hoy)
        if (dias <= 7) "Salió esta semana"
        else "Salió el ${t.lanzamiento!!.dayOfMonth} ${java.time.format.DateTimeFormatter.ofPattern("MMM", java.util.Locale.forLanguageTag("es")).format(t.lanzamiento).removeSuffix(".")}"
    }
    agregar(libres.filter { it.id !in usados && it.enOferta }.minByOrNull { it.precioMxn ?: Double.MAX_VALUE }) { t ->
        listOfNotNull("En oferta", t.precio).joinToString(" · ")
    }
    return r
}
