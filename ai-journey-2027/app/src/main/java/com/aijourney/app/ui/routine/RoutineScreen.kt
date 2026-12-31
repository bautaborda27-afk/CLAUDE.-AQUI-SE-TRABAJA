package com.aijourney.app.ui.routine

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aijourney.app.R
import com.aijourney.app.ui.Dates
import com.aijourney.app.ui.JourneyViewModel
import com.aijourney.app.ui.RoutineSnapshot
import com.aijourney.app.ui.components.CheckRow
import com.aijourney.app.ui.components.EmptyState
import com.aijourney.app.ui.components.IconAction
import com.aijourney.app.ui.components.QuietButton
import com.aijourney.app.ui.components.ScreenHeader
import com.aijourney.app.ui.components.ScreenPadding
import com.aijourney.app.ui.components.Segments
import com.aijourney.app.ui.label
import com.aijourney.app.ui.minutesText
import com.aijourney.app.ui.scheduleText
import com.aijourney.app.ui.theme.Ink
import com.aijourney.core.Periods
import java.time.LocalDate

private enum class Mode(val label: String) { DAY("Por día"), ALL("Todas las tareas") }

@Composable
fun RoutineScreen(viewModel: JourneyViewModel, initialDate: LocalDate?, onNewTask: () -> Unit, onEditTask: (Long) -> Unit) {
    val state by viewModel.routine.collectAsStateWithLifecycle()
    var mode by rememberSaveable { mutableStateOf(Mode.DAY) }
    // null sigue siempre al día actual, también si cambia con la pantalla abierta.
    var chosenDay by rememberSaveable { mutableStateOf(initialDate?.toEpochDay()) }
    var openId by rememberSaveable { mutableStateOf<Long?>(null) }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Mi rutina") { QuietButton("Nueva tarea", icon = R.drawable.ic_add, onClick = onNewTask) }
        Segments(Mode.entries, mode, { it.label }, Modifier.padding(horizontal = ScreenPadding)) { mode = it }
        val routine = state ?: return@Column
        val date = chosenDay?.let(LocalDate::ofEpochDay) ?: routine.today
        if (mode == Mode.DAY) {
            WeekStrip(routine, date) { chosenDay = if (it == routine.today) null else it.toEpochDay() }
            DayList(routine, date, viewModel, onNewTask, onEditTask) { openId = it }
        } else {
            AllTasks(routine, onNewTask, onEditTask)
        }
        routine.instances.firstOrNull { it.id == openId }?.let { item ->
            InstanceSheet(item, routine.tasks.firstOrNull { it.id == item.taskId }, viewModel, onEditTask) { openId = null }
        }
    }
}

@Composable
private fun WeekStrip(routine: RoutineSnapshot, selected: LocalDate, onSelect: (LocalDate) -> Unit) {
    val week = Periods.week(selected)
    Column(Modifier.padding(top = 12.dp)) {
        Row(Modifier.padding(start = ScreenPadding, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(Dates.range(week), style = MaterialTheme.typography.bodyMedium, color = Ink.Soft, modifier = Modifier.weight(1f))
            if (selected != routine.today) QuietButton("Ir a hoy") { onSelect(routine.today) }
            IconAction(R.drawable.ic_previous, "Semana anterior") { onSelect(selected.minusWeeks(1)) }
            IconAction(R.drawable.ic_next, "Semana siguiente") { onSelect(selected.plusWeeks(1)) }
        }
        Row(Modifier.padding(horizontal = ScreenPadding - 4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            (0L..6L).map(week.start::plusDays).forEach { date ->
                WeekDay(routine, date, date == selected, Modifier.weight(1f)) { onSelect(date) }
            }
        }
        HorizontalDivider(Modifier.padding(top = 12.dp), color = Ink.Line)
    }
}

@Composable
private fun WeekDay(routine: RoutineSnapshot, date: LocalDate, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val items = routine.byDate[date].orEmpty()
    val done = items.count { it.isDone }
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier
            .clip(shape)
            .background(if (selected) Ink.Raised else Color.Transparent)
            .selectable(selected = selected, onClick = onClick)
            .semantics { contentDescription = Dates.long(date) + if (items.isEmpty()) "" else ", $done de ${items.size} completadas" }
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(Dates.weekdayLetter(date.dayOfWeek), style = MaterialTheme.typography.labelSmall, color = Ink.Faint)
        Text(
            date.dayOfMonth.toString(),
            style = MaterialTheme.typography.titleMedium,
            color = if (selected || date == routine.today) Ink.Text else Ink.Soft,
        )
        // Punto lleno: día completo. Contorno: hubo avance. Gris: sin avance.
        val accent = MaterialTheme.colorScheme.primary
        val dot = Modifier.size(6.dp).clip(CircleShape)
        Box(
            when {
                items.isEmpty() -> dot
                done == items.size -> dot.background(accent)
                done > 0 -> dot.border(1.5.dp, accent, CircleShape)
                else -> dot.background(Ink.Bar)
            },
        )
    }
}

@Composable
private fun DayList(
    routine: RoutineSnapshot,
    date: LocalDate,
    viewModel: JourneyViewModel,
    onNewTask: () -> Unit,
    onEditTask: (Long) -> Unit,
    onOpen: (Long) -> Unit,
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = ScreenPadding, vertical = 16.dp)) {
        if (date <= routine.today) {
            val items = routine.byDate[date].orEmpty()
            item { DayTitle(date, if (items.isEmpty()) null else "${items.count { it.isDone }} de ${items.size}") }
            if (items.isEmpty()) {
                item {
                    if (date == routine.today) {
                        EmptyState("Hoy no hay tareas programadas", "Agregá una tarea para empezar.", action = "Nueva tarea", onAction = onNewTask)
                    } else {
                        EmptyState("Sin tareas", "Ese día no había nada programado.")
                    }
                }
            }
            items(items, key = { it.id }) { item ->
                CheckRow(
                    title = item.title,
                    checked = item.isDone,
                    onCheckedChange = { viewModel.setCompleted(item, it) },
                    detail = item.note,
                    trailing = item.minutes?.let(::minutesText),
                    onOpen = { onOpen(item.id) },
                )
            }
        } else {
            val upcoming = routine.tasks.filter { it.schedule().occursOn(date) }
            item { DayTitle(date, "Programado") }
            if (upcoming.isEmpty()) item { EmptyState("Sin tareas", "No hay nada programado para ese día.") }
            items(upcoming, key = { it.id }) { task ->
                CheckRow(
                    title = task.title,
                    checked = false,
                    onCheckedChange = null,
                    trailing = task.estimatedMinutes?.let(::minutesText),
                    onOpen = { onEditTask(task.id) },
                )
            }
        }
    }
}

@Composable
private fun DayTitle(date: LocalDate, trailing: String?) {
    Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(Dates.long(date), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (trailing != null) Text(trailing, style = MaterialTheme.typography.bodyMedium, color = Ink.Soft)
    }
}

@Composable
private fun AllTasks(routine: RoutineSnapshot, onNewTask: () -> Unit, onEditTask: (Long) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = ScreenPadding, vertical = 16.dp)) {
        if (routine.tasks.isEmpty()) {
            item { EmptyState("No tenés tareas", "Creá la primera y elegí cada cuánto se repite.", action = "Nueva tarea", onAction = onNewTask) }
        }
        items(routine.tasks, key = { it.id }) { task ->
            CheckRow(
                title = task.title,
                checked = false,
                onCheckedChange = null,
                detail = listOfNotNull(task.category.label.takeIf { it != task.title }, task.scheduleText()).joinToString(" · "),
                trailing = task.estimatedMinutes?.let(::minutesText) ?: "Sin duración",
                onOpen = { onEditTask(task.id) },
            )
            HorizontalDivider(color = Ink.Line)
        }
    }
}
