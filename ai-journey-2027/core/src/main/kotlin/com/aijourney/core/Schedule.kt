package com.aijourney.core

import java.time.DayOfWeek
import java.time.LocalDate

enum class Frequency { DAILY, WEEKLY, MONTHLY, ONCE }

/**
 * Cuándo toca una tarea. Es la única fuente de verdad sobre recurrencias: la usan
 * la app, el widget y las estadísticas.
 *
 * - DAILY: todos los días desde [startDate].
 * - WEEKLY: los días de [weekdays].
 * - MONTHLY: el día [dayOfMonth]; en meses más cortos, el último día del mes.
 * - ONCE: solo en [startDate].
 */
data class Schedule(
    val frequency: Frequency,
    val startDate: LocalDate,
    val weekdays: Set<DayOfWeek> = emptySet(),
    val dayOfMonth: Int = startDate.dayOfMonth,
) {
    init {
        require(frequency != Frequency.WEEKLY || weekdays.isNotEmpty()) {
            "Una tarea semanal necesita al menos un día"
        }
        require(dayOfMonth in 1..31) { "Día del mes fuera de rango: $dayOfMonth" }
    }

    fun occursOn(date: LocalDate): Boolean {
        if (date < startDate) return false
        return when (frequency) {
            Frequency.DAILY -> true
            Frequency.WEEKLY -> date.dayOfWeek in weekdays
            Frequency.MONTHLY -> date.dayOfMonth == minOf(dayOfMonth, date.lengthOfMonth())
            Frequency.ONCE -> date == startDate
        }
    }

    /** Fechas en las que toca la tarea, con ambos extremos incluidos. */
    fun occurrences(from: LocalDate, to: LocalDate): List<LocalDate> {
        val first = maxOf(from, startDate)
        if (first > to) return emptyList()
        if (frequency == Frequency.ONCE) return if (first == startDate) listOf(startDate) else emptyList()
        return generateSequence(first) { it.plusDays(1) }
            .takeWhile { it <= to }
            .filter(::occursOn)
            .toList()
    }

    /**
     * Fechas que todavía no tienen instancia guardada, hasta [today] inclusive.
     * Nunca devuelve fechas futuras: una tarea futura no existe como instancia y
     * por eso no puede figurar como incumplida.
     */
    fun datesToGenerate(generatedThrough: LocalDate?, today: LocalDate): List<LocalDate> =
        occurrences(generatedThrough?.plusDays(1) ?: startDate, today)
}

/** Los días de la semana se guardan en un entero: bit 0 = lunes … bit 6 = domingo. */
object Weekdays {
    fun toMask(days: Set<DayOfWeek>): Int = days.fold(0) { mask, day -> mask or (1 shl (day.value - 1)) }

    fun fromMask(mask: Int): Set<DayOfWeek> =
        DayOfWeek.entries.filterTo(linkedSetOf()) { mask and (1 shl (it.value - 1)) != 0 }
}
