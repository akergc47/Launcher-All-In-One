package com.aio.juegos

import com.aio.juegos.motor.Game
import com.aio.juegos.motor.GameSource
import com.aio.juegos.motor.PlaySession
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * Las estadísticas de tu biblioteca: el tiempo de «Todo el tiempo» junta el de las tiendas y el de AIO; los demás
 * periodos solo pueden contar lo que jugaste con AIO (las tiendas no dicen cuándo jugaste).
 */
internal fun estadisticasDe(
    todos: List<Game>,
    sesiones: List<PlaySession>,
    e: EstadoEstadisticas,
    hoy: LocalDate = LocalDate.now(),
    zona: ZoneId = ZoneId.systemDefault(),
    ahora: Long = System.currentTimeMillis(),
): DatosEstadisticas {
    val visibles = todos.filter { !it.hidden }
    val juegos = visibles.filter { e.tienda == null || tiendaDe(it.source).nombre == e.tienda }
    // las apps (como Discord) no cuentan en nada
    val noApps = juegos.filter { !it.esApp }
    val ids = noApps.map { it.id }.toSet()
    fun fecha(ms: Long) = Instant.ofEpochMilli(ms).atZone(zona).toLocalDate()
    val desde: LocalDate? = when (e.periodo) {
        PeriodoStats.Todo -> null
        PeriodoStats.Anio -> hoy.withDayOfYear(1)
        PeriodoStats.Mes -> hoy.minusDays(29)
        PeriodoStats.Semana -> hoy.minusDays(6)
    }
    val enPeriodo = sesiones.filter { it.gameId in ids && (desde == null || !fecha(it.startMs).isBefore(desde)) }
    val minutosPeriodo: Map<String, Long> = enPeriodo.groupBy { it.gameId }.mapValues { (_, l) -> l.sumOf { it.minutes } }
    fun minutos(g: Game): Long = if (desde == null) g.playtimeMinutes else minutosPeriodo[g.id] ?: 0L

    // ---- cifras
    val total = noApps.sumOf { minutos(it) } / 60.0
    val origen = if (desde == null) {
        val tiendas = noApps.filter { it.importedMinutes > 0 }.map { tiendaDe(it.source).nombre }.distinct()
        val conAio = noApps.any { it.trackedMinutes > 0 } || sesiones.any { it.gameId in ids }
        listaY(tiendas + listOfNotNull("AIO".takeIf { conAio })).let { if (it.isEmpty()) "sin horas todavía" else "de $it" }
    } else "jugadas con AIO"
    val terminados = noApps.count { it.status.isFinished }
    val activos = noApps.filter { g ->
        !g.status.isFinished && (g.lastPlayedMs ?: 0L) > ahora - 30L * 86_400_000L && g.remainingHours != null
    }
    val falta = activos.sumOf { it.remainingHours ?: 0.0 }
    val instalados = noApps.filter { it.installed && (it.sizeBytes ?: 0L) > 0 }
    val bytes = instalados.sumOf { it.sizeBytes ?: 0L }
    val unidades = instalados.mapNotNull { it.installDir?.takeIf { d -> d.length >= 2 && d[1] == ':' }?.substring(0, 2)?.uppercase(Locale.ROOT) }.distinct().sorted()
    val cifras = listOf(
        CifraStats("Tiempo total", "${miles(Math.round(total))} h", origen),
        CifraStats("Juegos", miles(noApps.size.toLong()), "${miles(noApps.count { it.installed }.toLong())} instalados"),
        CifraStats("Terminados", miles(terminados.toLong()), if (noApps.isEmpty()) "0 %" else "${Math.round(terminados * 100.0 / noApps.size)} %"),
        CifraStats(
            "Para terminar los que juegas", if (activos.isEmpty()) "—" else "~${Math.round(falta)} h",
            "${activos.size} ${if (activos.size == 1) "juego activo" else "juegos activos"}",
        ),
        CifraStats("Espacio usado", if (bytes > 0) espacio(bytes) else "—", listaY(unidades).ifEmpty { "sin datos" }),
    )

    // ---- horas (o sesiones) por semana: las últimas 12, de lunes a domingo
    val lunes = hoy.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val valores = (11 downTo 0).map { atras ->
        val ini = lunes.minusWeeks(atras.toLong())
        val fin = ini.plusDays(7)
        val s = sesiones.filter { it.gameId in ids && fecha(it.startMs).let { f -> !f.isBefore(ini) && f.isBefore(fin) } }
        if (e.sesiones) s.size.toDouble() else s.sumOf { it.minutes } / 60.0
    }
    val maximo = valores.maxOrNull()?.takeIf { it > 0 } ?: 1.0
    val semanas = valores.mapIndexed { i, v -> BarraSemana("S${i + 1}", (v / maximo).toFloat()) }

    // ---- más jugados
    val sesionesPorJuego = enPeriodo.groupingBy { it.gameId }.eachCount()
    val jugados = noApps.filter { minutos(it) > 0 }
    val ordenados = when (e.orden) {
        OrdenStats.Horas -> jugados.sortedByDescending { minutos(it) }
        OrdenStats.Sesiones -> jugados.sortedByDescending { sesionesPorJuego[it.id] ?: 0 }
        OrdenStats.Reciente -> jugados.sortedByDescending { it.lastPlayedMs ?: 0L }
    }.let { if (e.menosJugados) it.reversed() else it }.take(5)
    val mayorMin = jugados.maxOfOrNull { minutos(it) }?.takeIf { it > 0 } ?: 1L
    val masJugados = ordenados.map { g ->
        val valor = if (e.orden == OrdenStats.Sesiones) "${sesionesPorJuego[g.id] ?: 0} sesiones" else horas(minutos(g) / 60.0)
        FilaStats(g.title, valor, minutos(g).toFloat() / mayorMin)
    }

    // ---- te falta para terminar
    val pendientes = noApps.filter { !it.status.isFinished && it.playtimeMinutes > 0 && it.remainingHours != null && it.targetHours != null }
        .sortedBy { it.remainingHours }.let { if (e.masFalta) it.reversed() else it }.take(4)
    val faltan = pendientes.map { g ->
        FilaStats(g.title, "faltan ~${Math.round(g.remainingHours ?: 0.0)} h", (g.playtimeHours / (g.targetHours ?: 1.0)).toFloat().coerceIn(0f, 1f))
    }

    // ---- comunidad: la fuente elegida primero; si un juego no la tiene, la que tenga
    val biblio = noApps.map { it to it.aBiblioteca() }
    val comunidad = biblio.mapNotNull { (g, j) ->
        val opciones = listOfNotNull(
            j.calificacionSteam?.let { Triple(0, "Steam $it %", it / 100f) },
            j.calificacionGog?.let { Triple(1, "GOG ${"%.1f".format(Locale.US, it)} ★", it / 5f) },
            j.calificacionOpenCritic?.let { Triple(2, "OpenCritic $it", it / 100f) },
        )
        val elegida = opciones.firstOrNull { it.first == e.comunidad } ?: opciones.firstOrNull() ?: return@mapNotNull null
        Triple(elegida.first == e.comunidad, FilaStats(g.title, elegida.second, elegida.third), elegida.third)
    }.sortedWith(compareByDescending<Triple<Boolean, FilaStats, Float>> { it.first }.thenByDescending { it.third }).take(4).map { it.second }

    // ---- tus calificaciones
    val tuyos = noApps.filter { it.userRating != null }
        .sortedWith(if (e.peorTuyos) compareBy { it.userRating } else compareByDescending { it.userRating })
        .take(5).map { FilaEstrellas(it.title, it.userRating ?: 0) }

    // ---- espacio por tienda (o por juego): las cuatro partes más grandes y «Otros»
    val grupos = if (e.porJuego) instalados.map { it.title to (it.sizeBytes ?: 0L) }
    else instalados.groupBy { tiendaDe(it.source).nombre }.map { (t, l) -> t to l.sumOf { it.sizeBytes ?: 0L } }
    val orden = grupos.sortedByDescending { it.second }
    val partes = if (bytes <= 0) emptyList() else {
        val top = if (orden.size > 5) orden.take(4) else orden
        val resto = orden.drop(top.size).sumOf { it.second }
        top.map { ParteEspacio(it.first, it.second.toFloat() / bytes) } + listOfNotNull(resto.takeIf { it > 0 }?.let { ParteEspacio("Otros", it.toFloat() / bytes) })
    }
    return DatosEstadisticas(cifras, semanas, masJugados, faltan, comunidad, tuyos, partes, if (bytes > 0) espacio(bytes) else "—")
}

/** «Steam, Xbox, Epic y AIO». */
private fun listaY(l: List<String>): String = when (l.size) {
    0 -> ""
    1 -> l[0]
    else -> l.dropLast(1).joinToString(", ") + " y " + l.last()
}

/** «1 248». */
private fun miles(n: Long): String = "%,d".format(Locale.US, n).replace(',', ' ')

/** «315 h», «4.5 h», «40 min». */
private fun horas(h: Double): String = when {
    h <= 0.0 -> "0 h"
    h < 1.0 -> "${Math.round(h * 60)} min"
    h < 10.0 -> "%.1f h".format(Locale.US, h)
    else -> "${miles(Math.round(h))} h"
}

/** «1.4 TB», «850 GB». */
private fun espacio(bytes: Long): String {
    val gb = bytes / 1e9
    return if (gb >= 1000) "%.1f TB".format(Locale.US, gb / 1000) else "${Math.round(gb)} GB"
}
