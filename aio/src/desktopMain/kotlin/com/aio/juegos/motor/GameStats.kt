package com.aio.juegos.motor

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

internal data class LibraryStats(
    val totalGames: Int,
    val installedGames: Int,
    val playedGames: Int,
    val finishedGames: Int,
    val totalHours: Double,
    val hoursLast30Days: Double,
    val sessionsCount: Int,
    val averageSessionMinutes: Double,
    val longestSessionMinutes: Long,
    val currentStreakDays: Int,
    val bestStreakDays: Int,
    /** Hours left on the games being played or planned that have an estimate. */
    val backlogHours: Double,
    val topGames: List<Pair<Game, Double>>,
    val hoursBySource: List<Pair<GameSource, Double>>,
    val gamesBySource: List<Pair<GameSource, Int>>,
    val gamesByStatus: List<Pair<CompletionStatus, Int>>,
    val dailyMinutes: List<Pair<LocalDate, Long>>,
    val weekdayMinutes: List<Pair<DayOfWeek, Long>>,
    val hourOfDayMinutes: List<Long>,
    val monthlyHours: List<Pair<YearMonth, Double>>,
    val mostPlayedGenre: String?,
)

/** Numbers and series for the statistics page, from the library and Aio's own play sessions. */
internal object GameStatsCalculator {
    fun compute(games: List<Game>, sessions: List<PlaySession>, today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): LibraryStats {
        val visible = games.filter { !it.hidden }
        val played = visible.filter { it.playtimeMinutes > 0 }
        fun date(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

        // Daily minutes: a session crossing midnight is split between both days.
        val perDay = HashMap<LocalDate, Long>()
        val perHour = LongArray(24)
        sessions.forEach { s ->
            var cursor = s.startMs
            while (cursor < s.endMs) {
                val start = Instant.ofEpochMilli(cursor).atZone(zone)
                val nextHour = start.withMinute(0).withSecond(0).withNano(0).plusHours(1).toInstant().toEpochMilli()
                val end = minOf(nextHour, s.endMs)
                val minutes = (end - cursor) / 60_000L
                perDay.merge(start.toLocalDate(), minutes, Long::plus)
                perHour[start.hour] += minutes
                cursor = end
            }
        }
        val daily = (29 downTo 0).map { back -> today.minusDays(back.toLong()).let { it to (perDay[it] ?: 0L) } }
        val weekday = DayOfWeek.entries.map { day -> day to perDay.filterKeys { it.dayOfWeek == day }.values.sum() }
        val monthly = (11 downTo 0).map { back ->
            val month = YearMonth.from(today).minusMonths(back.toLong())
            month to perDay.filterKeys { YearMonth.from(it) == month }.values.sum() / 60.0
        }

        // Streaks of consecutive days with play.
        val days = perDay.filterValues { it > 0 }.keys.sorted()
        var best = 0
        var run = 0
        var previous: LocalDate? = null
        for (d in days) {
            run = if (previous != null && previous.plusDays(1) == d) run + 1 else 1
            best = maxOf(best, run)
            previous = d
        }
        var current = 0
        var check = if ((perDay[today] ?: 0L) > 0) today else today.minusDays(1)
        while ((perDay[check] ?: 0L) > 0) {
            current++
            check = check.minusDays(1)
        }

        val durations = sessions.map { it.minutes }
        val pending = setOf(CompletionStatus.PLAYING, CompletionStatus.PLAN_TO_PLAY, CompletionStatus.ON_HOLD)
        val backlog = visible.filter { it.status in pending || (it.status == CompletionStatus.NOT_PLAYED && it.installed) }
            .mapNotNull { it.remainingHours }
            .sum()
        val genreHours = HashMap<String, Double>()
        played.forEach { g -> g.genres.forEach { genre -> genreHours.merge(genre, g.playtimeHours, Double::plus) } }

        return LibraryStats(
            totalGames = visible.size,
            installedGames = visible.count { it.installed },
            playedGames = played.size,
            finishedGames = visible.count { it.status.isFinished },
            totalHours = visible.sumOf { it.playtimeHours },
            hoursLast30Days = daily.sumOf { it.second } / 60.0,
            sessionsCount = sessions.size,
            averageSessionMinutes = if (durations.isEmpty()) 0.0 else durations.average(),
            longestSessionMinutes = durations.maxOrNull() ?: 0L,
            currentStreakDays = current,
            bestStreakDays = best,
            backlogHours = backlog,
            topGames = played.sortedByDescending { it.playtimeMinutes }.take(10).map { it to it.playtimeHours },
            hoursBySource = visible.groupBy { it.source }.map { (s, list) -> s to list.sumOf { it.playtimeHours } }
                .filter { it.second > 0 }.sortedByDescending { it.second },
            gamesBySource = visible.groupBy { it.source }.map { (s, list) -> s to list.size }.sortedByDescending { it.second },
            gamesByStatus = CompletionStatus.entries.map { s -> s to visible.count { it.status == s } }.filter { it.second > 0 },
            dailyMinutes = daily,
            weekdayMinutes = weekday,
            hourOfDayMinutes = perHour.toList(),
            monthlyHours = monthly,
            mostPlayedGenre = genreHours.maxByOrNull { it.value }?.key,
        )
    }

    fun formatHours(hours: Double): String = when {
        hours <= 0.0 -> "0 h"
        hours < 1.0 -> "${(hours * 60).toInt()} min"
        hours < 10.0 -> String.format(java.util.Locale.US, "%.1f h", hours)
        else -> "${hours.toLong()} h"
    }
}
