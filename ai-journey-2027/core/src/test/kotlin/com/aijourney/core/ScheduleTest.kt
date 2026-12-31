package com.aijourney.core

import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleTest {
    private val monday = LocalDate.of(2027, 1, 4)

    @Test
    fun `diaria toca todos los dias desde el inicio`() {
        val s = Schedule(Frequency.DAILY, monday)
        assertFalse(s.occursOn(monday.minusDays(1)))
        assertEquals(365 - 3, s.occurrences(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 12, 31)).size)
    }

    @Test
    fun `semanal respeta los dias elegidos`() {
        val s = Schedule(Frequency.WEEKLY, monday, setOf(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY))
        assertEquals(
            listOf(LocalDate.of(2027, 1, 5), LocalDate.of(2027, 1, 7)),
            s.occurrences(monday, monday.plusDays(6)),
        )
    }

    @Test
    fun `semanal sin dias no es valida`() {
        assertThrows(IllegalArgumentException::class.java) { Schedule(Frequency.WEEKLY, monday) }
    }

    @Test
    fun `mensual del dia 31 cae en el ultimo dia de los meses cortos`() {
        val s = Schedule(Frequency.MONTHLY, LocalDate.of(2027, 1, 31), dayOfMonth = 31)
        val dates = s.occurrences(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 12, 31))
        assertEquals(12, dates.size)
        assertEquals(LocalDate.of(2027, 2, 28), dates[1])
        assertEquals(LocalDate.of(2027, 4, 30), dates[3])
    }

    @Test
    fun `mensual del 29 usa el 29 en febrero bisiesto`() {
        val s = Schedule(Frequency.MONTHLY, LocalDate.of(2028, 1, 1), dayOfMonth = 30)
        assertTrue(s.occursOn(LocalDate.of(2028, 2, 29)))
        assertFalse(s.occursOn(LocalDate.of(2028, 2, 28)))
    }

    @Test
    fun `unica toca una sola vez`() {
        val s = Schedule(Frequency.ONCE, monday)
        assertEquals(listOf(monday), s.occurrences(monday.minusDays(30), monday.plusDays(30)))
        assertEquals(emptyList<LocalDate>(), s.occurrences(monday.plusDays(1), monday.plusDays(30)))
    }

    @Test
    fun `genera solo lo que falta y nunca fechas futuras`() {
        val s = Schedule(Frequency.DAILY, monday)
        assertEquals(listOf(monday), s.datesToGenerate(null, monday))
        assertEquals(emptyList<LocalDate>(), s.datesToGenerate(monday, monday))
        assertEquals(
            listOf(monday.plusDays(1), monday.plusDays(2)),
            s.datesToGenerate(monday, monday.plusDays(2)),
        )
        assertEquals(emptyList<LocalDate>(), s.datesToGenerate(null, monday.minusDays(1)))
        // Si el reloj retrocede no se repite ni se rompe nada.
        assertEquals(emptyList<LocalDate>(), s.datesToGenerate(monday.plusDays(5), monday))
    }

    @Test
    fun `la mascara de dias va y vuelve`() {
        val days = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.SUNDAY)
        assertEquals(0b1000101, Weekdays.toMask(days))
        assertEquals(days, Weekdays.fromMask(Weekdays.toMask(days)))
    }
}
