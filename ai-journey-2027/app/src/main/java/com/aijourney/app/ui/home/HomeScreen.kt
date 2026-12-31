package com.aijourney.app.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aijourney.app.R
import com.aijourney.app.data.InstanceEntity
import com.aijourney.app.ui.Dates
import com.aijourney.app.ui.JourneyViewModel
import com.aijourney.app.ui.components.CheckRow
import com.aijourney.app.ui.components.EmptyState
import com.aijourney.app.ui.components.IconAction
import com.aijourney.app.ui.components.ProgressLine
import com.aijourney.app.ui.components.ScreenPadding
import com.aijourney.app.ui.components.SectionTitle
import com.aijourney.app.ui.minutesText
import com.aijourney.app.ui.routine.InstanceSheet
import com.aijourney.app.ui.theme.Ink
import com.aijourney.core.Percent
import com.aijourney.core.Progress
import com.aijourney.core.Streak
import java.time.LocalDate

const val YEAR_GOAL = "Prepararme para ingresar a una universidad estadounidense y estudiar inteligencia artificial"

@Composable
fun HomeScreen(
    viewModel: JourneyViewModel,
    onSettings: () -> Unit,
    onDay: (LocalDate) -> Unit,
    onNewTask: () -> Unit,
    onEditTask: (Long) -> Unit,
) {
    val state by viewModel.routine.collectAsStateWithLifecycle()
    var openId by rememberSaveable { mutableStateOf<Long?>(null) }
    val routine = state ?: return

    LazyColumn(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, bottom = 32.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "AI JOURNEY 2027",
                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 2.sp),
                    color = Ink.Soft,
                    modifier = Modifier.weight(1f),
                )
                IconAction(R.drawable.ic_settings, "Configuración", onClick = onSettings)
            }
        }
        item { YearGoal(routine.plan) }
        item { TodayHeader(routine.today, routine.day) }

        if (routine.day.planned == 0) {
            item {
                EmptyState(
                    title = "Hoy no hay tareas programadas",
                    body = "Agregá una tarea o aprovechá para descansar.",
                    action = "Nueva tarea",
                    onAction = onNewTask,
                )
            }
        }
        taskGroup("Pendientes", routine.pending, viewModel) { openId = it }
        taskGroup("Completadas", routine.done, viewModel) { openId = it }
        taskGroup("Atrasadas", routine.overdue, viewModel, showDate = true) { openId = it }

        item { WeekAndStreak(routine.week, routine.streak) }
        item {
            SectionTitle("Calendario de actividad")
            ActivityCalendar(routine.byDate, routine.today, onDay)
        }
    }

    routine.instances.firstOrNull { it.id == openId }?.let { item ->
        InstanceSheet(
            item = item,
            task = routine.tasks.firstOrNull { it.id == item.taskId },
            viewModel = viewModel,
            onEdit = onEditTask,
            onClose = { openId = null },
        )
    }
}

private fun LazyListScope.taskGroup(
    title: String,
    list: List<InstanceEntity>,
    viewModel: JourneyViewModel,
    showDate: Boolean = false,
    onOpen: (Long) -> Unit,
) {
    if (list.isEmpty()) return
    item(key = title) {
        Text(
            "$title · ${list.size}",
            style = MaterialTheme.typography.labelMedium,
            color = Ink.Soft,
            modifier = Modifier.padding(top = 16.dp, bottom = 2.dp).animateItem().semantics { heading() },
        )
    }
    items(list, key = { it.id }) { item ->
        CheckRow(
            title = item.title,
            checked = item.isDone,
            onCheckedChange = { viewModel.setCompleted(item, it) },
            detail = if (showDate) "Era para el ${Dates.short(item.date)}" else null,
            trailing = item.minutes?.let(::minutesText),
            onOpen = { onOpen(item.id) },
            modifier = Modifier.animateItem(),
        )
    }
}

@Composable
private fun YearGoal(plan: Progress) {
    Column(Modifier.padding(top = 4.dp)) {
        Text("Objetivo anual", style = MaterialTheme.typography.labelMedium, color = Ink.Soft)
        Spacer(Modifier.height(4.dp))
        Text(YEAR_GOAL, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProgressLine(plan.ratio, Modifier.weight(1f))
            Spacer(Modifier.width(14.dp))
            Text(Percent.precise(plan.ratio), style = MaterialTheme.typography.titleSmall)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "${plan.completed} de ${plan.planned} tareas del plan",
            style = MaterialTheme.typography.bodySmall,
            color = Ink.Soft,
        )
    }
}

@Composable
private fun TodayHeader(today: LocalDate, day: Progress) {
    Column(Modifier.padding(top = 32.dp)) {
        HorizontalDivider(color = Ink.Line)
        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text("Hoy", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
                Text(Dates.long(today), style = MaterialTheme.typography.bodyMedium, color = Ink.Soft)
            }
            if (day.planned > 0) {
                Column(horizontalAlignment = Alignment.End) {
                    Text("${Percent.whole(day.ratio)} %", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        if (day.isComplete) "Rutina completa" else "${day.completed} de ${day.planned}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Ink.Soft,
                    )
                }
            }
        }
        if (day.planned > 0) {
            Spacer(Modifier.height(14.dp))
            ProgressLine(day.ratio, height = 6)
        }
    }
}

@Composable
private fun WeekAndStreak(week: Progress, streak: Streak) {
    Column(Modifier.padding(top = 28.dp)) {
        HorizontalDivider(color = Ink.Line)
        Row(Modifier.height(IntrinsicSize.Min).padding(vertical = 20.dp)) {
            Column(Modifier.weight(1f)) {
                Text("Esta semana", style = MaterialTheme.typography.labelMedium, color = Ink.Soft)
                Text("${Percent.whole(week.ratio)} %", style = MaterialTheme.typography.headlineSmall)
                Text("${week.completed} de ${week.planned} tareas", style = MaterialTheme.typography.bodySmall, color = Ink.Soft)
                Spacer(Modifier.height(10.dp))
                ProgressLine(week.ratio)
            }
            VerticalDivider(Modifier.padding(horizontal = 20.dp), color = Ink.Line)
            Column(Modifier.weight(1f)) {
                Text("Racha", style = MaterialTheme.typography.labelMedium, color = Ink.Soft)
                Text(if (streak.current == 1) "1 día" else "${streak.current} días", style = MaterialTheme.typography.headlineSmall)
                Text("Mejor racha: ${streak.best}", style = MaterialTheme.typography.bodySmall, color = Ink.Soft)
            }
        }
        HorizontalDivider(color = Ink.Line)
    }
}
