package com.aijourney.core

import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProgressTest {
    private val monday = LocalDate.of(2027, 1, 4)
    private val calc = ProgressCalculator

    private fun entry(date: LocalDate, done: Boolean, category: Category = Category.ENGLISH, minutes: Int? = 40) =
        Entry(date, category, done, minutes)

    @Test
    fun `sin tareas el avance es cero`() {
        assertEquals(0.0, calc.day(emptyList(), monday).ratio, 0.0)
        assertEquals(0.0, calc.planned(emptyList(), emptyList(), Periods.plan(monday, null), monday).ratio, 0.0)
    }

    @Test
    fun `el avance anual divide por todo el plan incluyendo lo futuro`() {
        val start = LocalDate.of(2027, 1, 1)
        val daily = Schedule(Frequency.DAILY, start)
        val entries = listOf(entry(start, true), entry(start.plusDays(1), false))
        val p = calc.planned(entries, listOf(daily), Periods.plan(start.plusDays(1), start), start.plusDays(1))
        assertEquals(Progress(1, 365), p)
    }

    @Test
    fun `completar todo el anio da exactamente cien`() {
        val start = LocalDate.of(2027, 1, 1)
        val end = LocalDate.of(2027, 12, 31)
        val daily = Schedule(Frequency.DAILY, start)
        val entries = daily.occurrences(start, end).map { entry(it, true) }
        assertEquals(100, Percent.whole(calc.planned(entries, listOf(daily), Periods.plan(end, start), end).ratio))
    }

    @Test
    fun `los dias previos a 2027 suman al plan y 2028 empieza de nuevo`() {
        val dec30 = LocalDate.of(2026, 12, 30)
        assertEquals(DateRange(dec30, LocalDate.of(2027, 12, 31)), Periods.plan(dec30, dec30))
        assertEquals(
            DateRange(LocalDate.of(2028, 1, 1), LocalDate.of(2028, 12, 31)),
            Periods.plan(LocalDate.of(2028, 3, 1), dec30),
        )
    }

    @Test
    fun `lo pendiente de hoy y lo futuro no cuenta como incumplido`() {
        val today = monday.plusDays(2)
        val entries = listOf(
            entry(monday, true),
            entry(monday.plusDays(1), false),
            entry(today, false),
            entry(today.plusDays(1), false),
        )
        val c = calc.compliance(entries, Periods.week(today), today)
        assertEquals(Compliance(completed = 1, missed = 1, open = 2), c)
        assertEquals(0.5, c.ratio!!, 0.0)
    }

    @Test
    fun `sin nada resuelto no hay porcentaje de cumplimiento`() {
        assertNull(calc.compliance(listOf(entry(monday, false)), Periods.week(monday), monday).ratio)
    }

    @Test
    fun `el dia en curso se mide sobre todas sus tareas y la semana solo sobre lo resuelto`() {
        val today = monday.plusDays(1)
        val entries = listOf(entry(monday, true), entry(today, true), entry(today, false), entry(today, false), entry(today, false))
        assertEquals(0.25, calc.dailySeries(entries, today, 2).last().ratio!!, 0.0)
        assertEquals(1.0, calc.weeklySeries(entries, today, 1).last().ratio!!, 0.0)
        assertNull(calc.dailySeries(entries, today.plusDays(3), 1).last().ratio)
    }

    @Test
    fun `la semana va de lunes a domingo`() {
        val sunday = LocalDate.of(2027, 1, 10)
        assertEquals(DateRange(monday, sunday), Periods.week(sunday))
        assertEquals(DayOfWeek.MONDAY, Periods.week(sunday).start.dayOfWeek)
    }

    @Test
    fun `la racha cuenta dias seguidos y hoy pendiente no la corta`() {
        val today = monday.plusDays(3)
        val base = listOf(
            entry(monday, false),
            entry(monday.plusDays(1), true),
            entry(monday.plusDays(2), true),
            entry(monday.plusDays(2), false),
        )
        assertEquals(Streak(2, 2), calc.streak(base + entry(today, false), today))
        assertEquals(Streak(3, 3), calc.streak(base + entry(today, true), today))
        // Al día siguiente, ese día sin actividad ya terminó y corta la racha.
        assertEquals(Streak(0, 2), calc.streak(base + entry(today, false), today.plusDays(1)))
    }

    @Test
    fun `un dia sin tareas programadas no corta la racha`() {
        val entries = listOf(entry(monday, true), entry(monday.plusDays(2), true))
        assertEquals(Streak(2, 2), calc.streak(entries, monday.plusDays(2)))
    }

    @Test
    fun `las horas salen solo de lo completado`() {
        val entries = listOf(
            entry(monday, true, Category.ENGLISH, 40),
            entry(monday.plusDays(1), true, Category.ENGLISH, 25),
            entry(monday.plusDays(2), false, Category.ENGLISH, 40),
            entry(monday, true, Category.PROGRAMMING, null),
        )
        val time = calc.timeByCategory(entries, null).associateBy { it.category }
        assertEquals(Category.entries.size, time.size)
        assertEquals(CategoryTime(Category.ENGLISH, 65, 2, 0), time[Category.ENGLISH])
        assertEquals(CategoryTime(Category.PROGRAMMING, 0, 1, 1), time[Category.PROGRAMMING])
        assertEquals(40, calc.timeByCategory(entries, DateRange(monday, monday))[0].minutes)
    }

    @Test
    fun `la evolucion acumula sin retroceder`() {
        val entries = listOf(entry(monday, true), entry(monday.plusDays(1), false), entry(monday.plusDays(3), true))
        val points = calc.evolution(entries, Periods.plan(monday, monday), 100, monday.plusDays(3))
        assertEquals(listOf(0.01, 0.01, 0.01, 0.02), points.map { it.actual })
        assertEquals(listOf(0.01, 0.02, 0.02, 0.03), points.map { it.expected })
    }

    @Test
    fun `las series marcan sin datos los periodos anteriores al inicio`() {
        val series = calc.weeklySeries(listOf(entry(monday, true)), monday, 3)
        assertEquals(listOf(null, null, 1.0), series.map { it.compliance.ratio })
        assertEquals(6, calc.monthlySeries(emptyList(), LocalDate.of(2027, 3, 31), 6).map { it.range.start }.toSet().size)
    }

    @Test
    fun `los porcentajes no se redondean hacia arriba`() {
        assertEquals(99, Percent.whole(0.999))
        assertEquals(100, Percent.whole(1.0))
        assertEquals(29, Percent.whole(0.29))
        assertEquals("0 %", Percent.precise(0.0))
        assertEquals("< 0,1 %", Percent.precise(0.0004))
        assertEquals("3,2 %", Percent.precise(0.0321))
        assertEquals("4 %", Percent.precise(0.04))
        assertEquals("47 %", Percent.precise(0.478))
    }
}
