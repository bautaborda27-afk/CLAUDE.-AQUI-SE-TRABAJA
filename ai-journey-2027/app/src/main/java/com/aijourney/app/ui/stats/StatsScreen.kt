package com.aijourney.app.ui.stats

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aijourney.app.ui.Dates
import com.aijourney.app.ui.JourneyViewModel
import com.aijourney.app.ui.RoutineSnapshot
import com.aijourney.app.ui.capitalized
import com.aijourney.app.ui.components.CheckRow
import com.aijourney.app.ui.components.EmptyState
import com.aijourney.app.ui.components.FlushStart
import com.aijourney.app.ui.components.QuietButton
import com.aijourney.app.ui.components.ScreenHeader
import com.aijourney.app.ui.components.ScreenPadding
import com.aijourney.app.ui.components.SectionTitle
import com.aijourney.app.ui.components.Segments
import com.aijourney.app.ui.minutesText
import com.aijourney.app.ui.routine.InstanceSheet
import com.aijourney.app.ui.theme.Ink
import com.aijourney.core.Compliance
import com.aijourney.core.DateRange
import com.aijourney.core.Percent
import com.aijourney.core.PeriodCompliance
import com.aijourney.core.Periods
import com.aijourney.core.ProgressCalculator
import java.time.YearMonth

private enum class Grain(val label: String) { DAY("Diario"), WEEK("Semanal"), MONTH("Mensual") }

private enum class Span(val label: String) { WEEK("Semana"), MONTH("Mes"), ALL("Todo") }

@Composable
fun StatsScreen(viewModel: JourneyViewModel, onHistory: () -> Unit) {
    val state by viewModel.routine.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Estadísticas")
        val routine = state ?: return@Column
        LazyColumn(contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, bottom = 32.dp)) {
            item { ComplianceSection(routine) }
            item { EvolutionSection(routine) }
            item { TimeSection(routine) }
            item { SectionTitle("Historial") }
            val recent = routine.instances.filter { it.isDone }.sortedByDescending { it.completedAt }.take(5)
            if (recent.isEmpty()) {
                item { Text("Acá van a aparecer las tareas que completes.", style = MaterialTheme.typography.bodyMedium, color = Ink.Soft) }
            } else {
                items(recent, key = { it.id }) {
                    CheckRow(it.title, checked = false, onCheckedChange = null, detail = Dates.short(it.date).capitalized(), trailing = it.minutes?.let(::minutesText))
                }
                item { QuietButton("Ver todo el historial", FlushStart, onClick = onHistory) }
            }
        }
    }
}

@Composable
private fun ComplianceSection(routine: RoutineSnapshot) {
    var grain by rememberSaveable { mutableStateOf(Grain.DAY) }
    val series = remember(routine, grain) {
        when (grain) {
            Grain.DAY -> ProgressCalculator.dailySeries(routine.entries, routine.today, 14)
            Grain.WEEK -> ProgressCalculator.weeklySeries(routine.entries, routine.today, 8)
            Grain.MONTH -> ProgressCalculator.monthlySeries(routine.entries, routine.today, 6)
        }
    }
    // Se guarda por granularidad: al cambiarla vuelve al período actual.
    var selected by rememberSaveable(grain) { mutableStateOf(series.lastIndex) }
    val period = series[selected.coerceIn(series.indices)]

    Segments(Grain.entries, grain, { it.label }) { grain = it }
    Spacer(Modifier.height(20.dp))
    Text(periodName(grain, period.range, routine), style = MaterialTheme.typography.bodyMedium, color = Ink.Soft)
    Text(
        period.ratio?.let { "${Percent.whole(it)} %" } ?: "Sin datos",
        style = MaterialTheme.typography.displayMedium,
        color = if (period.ratio == null) Ink.Soft else Ink.Text,
    )
    Text(complianceText(grain, period.compliance), style = MaterialTheme.typography.bodyMedium, color = Ink.Soft)
    Spacer(Modifier.height(20.dp))
    ComplianceBars(
        series = series,
        selected = selected,
        label = { barLabel(grain, it) },
        description = { "${periodName(grain, it.range, routine)}: ${it.ratio?.let { r -> "${Percent.whole(r)} %" } ?: "sin datos"}" },
        onSelect = { selected = it },
    )
}

private fun periodName(grain: Grain, range: DateRange, routine: RoutineSnapshot): String = when (grain) {
    Grain.DAY -> if (range.start == routine.today) "Hoy" else Dates.long(range.start)
    Grain.WEEK -> if (routine.today in range) "Esta semana, hasta ahora" else "Semana del ${Dates.range(range)}"
    Grain.MONTH -> if (routine.today in range) "Este mes, hasta ahora" else Dates.month(YearMonth.from(range.start))
}

private fun barLabel(grain: Grain, period: PeriodCompliance): String = when (grain) {
    Grain.DAY -> period.range.start.dayOfMonth.toString()
    Grain.WEEK -> period.range.start.let { "${it.dayOfMonth}/${it.monthValue}" }
    Grain.MONTH -> Dates.monthShort(period.range.start)
}

private fun complianceText(grain: Grain, c: Compliance): String = buildList {
    val measured = if (grain == Grain.DAY) c.resolved + c.open else c.resolved
    if (measured > 0) add("${c.completed} de $measured cumplidas")
    // En la semana y el mes lo pendiente de hoy se informa aparte, sin restar.
    if (c.open > 0) add((if (c.open == 1) "1 pendiente" else "${c.open} pendientes") + if (grain == Grain.DAY) "" else " hoy")
    if (isEmpty()) add("No hubo tareas en este período")
}.joinToString(" · ")

@Composable
private fun EvolutionSection(routine: RoutineSnapshot) {
    SectionTitle("Evolución del progreso anual")
    val points = remember(routine) {
        ProgressCalculator.evolution(routine.entries, routine.planRange, routine.plan.planned, routine.today)
    }
    if (points.size < 2) {
        Text(
            "La curva aparece a partir del segundo día de registro.",
            style = MaterialTheme.typography.bodyMedium,
            color = Ink.Soft,
        )
    } else {
        EvolutionChart(points)
    }
}

@Composable
private fun TimeSection(routine: RoutineSnapshot) {
    var span by rememberSaveable { mutableStateOf(Span.WEEK) }
    val range = when (span) {
        Span.WEEK -> Periods.week(routine.today)
        Span.MONTH -> Periods.month(routine.today)
        Span.ALL -> null
    }
    val time = remember(routine, span) { ProgressCalculator.timeByCategory(routine.entries, range) }
    SectionTitle("Horas por categoría", trailing = "Total ${minutesText(time.sumOf { it.minutes })}")
    Segments(Span.entries, span, { it.label }) { span = it }
    Spacer(Modifier.height(16.dp))
    CategoryBars(time)
    val without = time.sumOf { it.withoutDuration }
    if (without > 0) {
        Text(
            if (without == 1) {
                "1 tarea completada no suma horas porque no tiene duración. Podés agregarla al editar la tarea."
            } else {
                "$without tareas completadas no suman horas porque no tienen duración. Podés agregarla al editar cada tarea."
            },
            style = MaterialTheme.typography.bodySmall,
            color = Ink.Soft,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

@Composable
fun HistoryScreen(viewModel: JourneyViewModel, onBack: () -> Unit, onEditTask: (Long) -> Unit) {
    val state by viewModel.routine.collectAsStateWithLifecycle()
    var openId by rememberSaveable { mutableStateOf<Long?>(null) }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Historial", onBack = onBack)
        val routine = state ?: return@Column
        val days = remember(routine) { routine.instances.filter { it.isDone }.groupBy { it.date }.toSortedMap(reverseOrder()) }
        LazyColumn(contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, bottom = 32.dp)) {
            if (days.isEmpty()) item { EmptyState("Todavía no hay historial", "Acá van a aparecer las tareas que completes.") }
            days.forEach { (date, list) ->
                item(key = "day-$date") { SectionTitle(Dates.long(date), trailing = list.size.toString()) }
                items(list, key = { it.id }) { item ->
                    CheckRow(
                        title = item.title,
                        checked = false,
                        onCheckedChange = null,
                        detail = item.note,
                        trailing = item.minutes?.let(::minutesText),
                        onOpen = { openId = item.id },
                    )
                }
                item(key = "line-$date") { HorizontalDivider(Modifier.fillMaxWidth(), color = Ink.Line) }
            }
        }
        routine.instances.firstOrNull { it.id == openId }?.let { item ->
            InstanceSheet(item, routine.tasks.firstOrNull { it.id == item.taskId }, viewModel, onEditTask) { openId = null }
        }
    }
}
