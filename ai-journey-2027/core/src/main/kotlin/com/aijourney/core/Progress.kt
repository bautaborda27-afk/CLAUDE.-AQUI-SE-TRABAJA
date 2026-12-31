package com.aijourney.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

enum class Category { ENGLISH, PROGRAMMING, MATH, AI_PROJECT, ACADEMIC, UNIVERSITIES }

/** Una tarea en un día concreto, reducida a lo que necesitan los cálculos. */
data class Entry(
    val date: LocalDate,
    val category: Category,
    val completed: Boolean,
    /** Minutos dedicados; null si la tarea no tiene duración cargada. */
    val minutes: Int?,
)

/** Avance sobre un total planificado (hoy, la semana o el año). */
data class Progress(val completed: Int, val planned: Int) {
    val ratio: Double get() = if (planned == 0) 0.0 else completed.toDouble() / planned
    val isComplete: Boolean get() = planned > 0 && completed == planned
}

/**
 * Cumplimiento de un período. Solo cuentan las tareas ya resueltas: completadas, o
 * vencidas en un día que ya terminó. Lo pendiente de hoy y lo futuro queda en
 * [open] y no baja el porcentaje.
 */
data class Compliance(val completed: Int, val missed: Int, val open: Int) {
    val resolved: Int get() = completed + missed

    /** null cuando todavía no hay nada que evaluar. */
    val ratio: Double? get() = if (resolved == 0) null else completed.toDouble() / resolved
}

data class DateRange(val start: LocalDate, val end: LocalDate) {
    operator fun contains(date: LocalDate) = date in start..end
}

data class PeriodCompliance(val range: DateRange, val compliance: Compliance) {
    /**
     * Un solo día se mide sobre todas sus tareas, así hoy coincide con Inicio y con el
     * widget. En semanas y meses lo pendiente no baja el porcentaje.
     */
    val ratio: Double?
        get() {
            val planned = compliance.resolved + compliance.open
            return if (range.start == range.end && planned > 0) compliance.completed.toDouble() / planned else compliance.ratio
        }
}

data class CategoryTime(
    val category: Category,
    val minutes: Int,
    val completed: Int,
    /** Completadas que no suman tiempo porque no tienen duración cargada. */
    val withoutDuration: Int,
)

data class Streak(val current: Int, val best: Int)

/** Avance acumulado del plan al cierre de [date], como fracción del total planificado. */
data class EvolutionPoint(val date: LocalDate, val actual: Double, val expected: Double)

object Periods {
    const val JOURNEY_YEAR = 2027

    fun week(date: LocalDate): DateRange {
        val monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return DateRange(monday, monday.plusDays(6))
    }

    fun month(date: LocalDate): DateRange =
        YearMonth.from(date).let { DateRange(it.atDay(1), it.atEndOfMonth()) }

    /**
     * El plan anual es 2027. Si se empieza antes, esos días previos también suman.
     * A partir de 2028 el período pasa a ser el año en curso.
     */
    fun plan(today: LocalDate, firstEntry: LocalDate?): DateRange {
        val year = maxOf(today.year, JOURNEY_YEAR)
        val january = LocalDate.of(year, 1, 1)
        val start = if (year == JOURNEY_YEAR && firstEntry != null) minOf(firstEntry, january) else january
        return DateRange(start, LocalDate.of(year, 12, 31))
    }
}

object ProgressCalculator {

    fun day(entries: List<Entry>, date: LocalDate): Progress {
        val ofDay = entries.filter { it.date == date }
        return Progress(ofDay.count { it.completed }, ofDay.size)
    }

    /**
     * Avance sobre todo lo planificado en [range]: lo ya generado hasta hoy más las
     * repeticiones futuras de las tareas activas.
     */
    fun planned(entries: List<Entry>, schedules: List<Schedule>, range: DateRange, today: LocalDate): Progress {
        val past = entries.filter { it.date in range && it.date <= today }
        val futureStart = maxOf(range.start, today.plusDays(1))
        val future = schedules.sumOf { it.occurrences(futureStart, range.end).size }
        return Progress(past.count { it.completed }, past.size + future)
    }

    fun compliance(entries: List<Entry>, range: DateRange, today: LocalDate): Compliance {
        var completed = 0
        var missed = 0
        var open = 0
        for (entry in entries) {
            if (entry.date !in range) continue
            when {
                entry.completed -> completed++
                entry.date < today -> missed++
                else -> open++
            }
        }
        return Compliance(completed, missed, open)
    }

    fun dailySeries(entries: List<Entry>, today: LocalDate, days: Int): List<PeriodCompliance> =
        (days - 1 downTo 0).map { back ->
            val date = today.minusDays(back.toLong())
            series(entries, DateRange(date, date), today)
        }

    fun weeklySeries(entries: List<Entry>, today: LocalDate, weeks: Int): List<PeriodCompliance> =
        (weeks - 1 downTo 0).map { back -> series(entries, Periods.week(today.minusWeeks(back.toLong())), today) }

    fun monthlySeries(entries: List<Entry>, today: LocalDate, months: Int): List<PeriodCompliance> =
        (months - 1 downTo 0).map { back -> series(entries, Periods.month(today.minusMonths(back.toLong())), today) }

    private fun series(entries: List<Entry>, range: DateRange, today: LocalDate) =
        PeriodCompliance(range, compliance(entries, range, today))

    /** Siempre devuelve todas las categorías, en orden fijo. */
    fun timeByCategory(entries: List<Entry>, range: DateRange?): List<CategoryTime> {
        val done = entries.filter { it.completed && (range == null || it.date in range) }.groupBy { it.category }
        return Category.entries.map { category ->
            val list = done[category].orEmpty()
            CategoryTime(
                category = category,
                minutes = list.sumOf { it.minutes ?: 0 },
                completed = list.size,
                withoutDuration = list.count { it.minutes == null },
            )
        }
    }

    /**
     * Días seguidos con al menos una tarea completada. Hoy suma si ya hubo
     * actividad y, si todavía no, no corta la racha. Los días sin tareas
     * programadas no suman ni cortan.
     */
    fun streak(entries: List<Entry>, today: LocalDate): Streak {
        val activeByDay = sortedMapOf<LocalDate, Boolean>()
        for (entry in entries) {
            if (entry.date <= today) {
                activeByDay[entry.date] = entry.completed || activeByDay[entry.date] == true
            }
        }
        var run = 0
        var best = 0
        for ((date, active) in activeByDay) {
            when {
                active -> run++
                date != today -> run = 0
            }
            best = maxOf(best, run)
        }
        return Streak(current = run, best = best)
    }

    /** Un punto por día, desde el inicio del plan hasta hoy. */
    fun evolution(entries: List<Entry>, range: DateRange, plannedTotal: Int, today: LocalDate): List<EvolutionPoint> {
        if (plannedTotal == 0) return emptyList()
        val byDay = entries.filter { it.date in range && it.date <= today }.groupBy { it.date }
        val first = byDay.keys.minOrNull() ?: return emptyList()
        var done = 0
        var due = 0
        return generateSequence(first) { it.plusDays(1) }
            .takeWhile { it <= today }
            .map { date ->
                byDay[date]?.let { list ->
                    due += list.size
                    done += list.count { it.completed }
                }
                EvolutionPoint(date, done.toDouble() / plannedTotal, due.toDouble() / plannedTotal)
            }
            .toList()
    }
}

object Percent {
    /** Porcentaje entero truncado: 100 solo aparece cuando está realmente completo. */
    fun whole(ratio: Double): Int = (ratio * 100 + EPSILON).toInt()

    /** Con un decimal por debajo de 10 %, para que los primeros avances del año se vean. */
    fun precise(ratio: Double): String {
        val tenths = (ratio * 1000 + EPSILON).toInt()
        return when {
            tenths == 0 && ratio > 0 -> "< 0,1 %"
            tenths >= 100 || tenths % 10 == 0 -> "${tenths / 10} %"
            else -> "${tenths / 10},${tenths % 10} %"
        }
    }

    private const val EPSILON = 1e-9
}
