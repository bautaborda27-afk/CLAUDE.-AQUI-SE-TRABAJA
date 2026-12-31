package com.aijourney.app.ui.goals

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aijourney.app.R
import com.aijourney.app.data.GoalEntity
import com.aijourney.app.data.RecordEntity
import com.aijourney.app.data.RecordType
import com.aijourney.app.ui.Dates
import com.aijourney.app.ui.JourneyViewModel
import com.aijourney.app.ui.RoutineSnapshot
import com.aijourney.app.ui.components.AppIcon
import com.aijourney.app.ui.components.CheckRow
import com.aijourney.app.ui.components.FlushStart
import com.aijourney.app.ui.components.IconAction
import com.aijourney.app.ui.components.Panel
import com.aijourney.app.ui.components.ProgressLine
import com.aijourney.app.ui.components.QuietButton
import com.aijourney.app.ui.components.ScreenHeader
import com.aijourney.app.ui.components.ScreenPadding
import com.aijourney.app.ui.components.SectionTitle
import com.aijourney.app.ui.copy
import com.aijourney.app.ui.label
import com.aijourney.app.ui.minutesText
import com.aijourney.app.ui.openLink
import com.aijourney.app.ui.scheduleText
import com.aijourney.app.ui.theme.Ink
import com.aijourney.core.Category
import com.aijourney.core.Percent
import com.aijourney.core.Progress
import com.aijourney.core.ProgressCalculator

/** Avance de una categoría sobre todo su plan del año. */
private fun RoutineSnapshot.planFor(category: Category): Progress = ProgressCalculator.planned(
    entries.filter { it.category == category },
    tasks.filter { it.category == category }.map { it.schedule() },
    planRange,
    today,
)

private fun planText(progress: Progress, minutes: Int): String = when {
    progress.planned == 0 -> "Sin tareas programadas"
    minutes == 0 -> "${progress.completed} de ${progress.planned} tareas"
    else -> "${progress.completed} de ${progress.planned} tareas · ${minutesText(minutes)}"
}

@Composable
fun GoalsScreen(viewModel: JourneyViewModel, onCategory: (Category) -> Unit) {
    val state by viewModel.routine.collectAsStateWithLifecycle()
    val goals by viewModel.goals.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Objetivos")
        val routine = state ?: return@Column
        val time = ProgressCalculator.timeByCategory(routine.entries, routine.planRange).associateBy { it.category }
        LazyColumn(
            contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(Category.entries, key = { it.name }) { category ->
                val plan = routine.planFor(category)
                val own = goals.filter { it.category == category }
                Panel(onClick = { onCategory(category) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(category.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        AppIcon(R.drawable.ic_next, tint = Ink.Faint)
                    }
                    Text(
                        "${own.count { it.achievedAt != null }} de ${own.size} objetivos logrados",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Ink.Soft,
                    )
                    if (plan.planned > 0) {
                        Spacer(Modifier.height(12.dp))
                        ProgressLine(plan.ratio)
                        Spacer(Modifier.height(6.dp))
                    }
                    Text(planText(plan, time.getValue(category).minutes), style = MaterialTheme.typography.bodySmall, color = Ink.Soft)
                }
            }
        }
    }
}

@Composable
fun CategoryScreen(
    viewModel: JourneyViewModel,
    category: Category,
    onBack: () -> Unit,
    onNewTask: (Category, String) -> Unit,
    onEditTask: (Long) -> Unit,
    onProjects: () -> Unit,
) {
    val state by viewModel.routine.collectAsStateWithLifecycle()
    val allGoals by viewModel.goals.collectAsStateWithLifecycle()
    val allRecords by viewModel.records.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    var goalId by rememberSaveable { mutableStateOf<Long?>(null) }
    var recordType by rememberSaveable { mutableStateOf<RecordType?>(null) }
    var recordId by rememberSaveable { mutableStateOf(0L) }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(category.label, onBack = onBack)
        val routine = state ?: return@Column
        val goals = allGoals.filter { it.category == category }
        val tasks = routine.tasks.filter { it.category == category }
        val plan = routine.planFor(category)
        val minutes = ProgressCalculator.timeByCategory(routine.entries, routine.planRange).first { it.category == category }.minutes

        LazyColumn(contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, bottom = 32.dp)) {
            if (plan.planned > 0) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(Percent.precise(plan.ratio), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                        Text(planText(plan, minutes), style = MaterialTheme.typography.bodyMedium, color = Ink.Soft)
                    }
                    Spacer(Modifier.height(10.dp))
                    ProgressLine(plan.ratio)
                }
            }

            item { SectionTitle("Objetivos", trailing = "${goals.count { it.achievedAt != null }} de ${goals.size}") }
            items(goals, key = { "goal-${it.id}" }) { goal ->
                CheckRow(
                    title = goal.title,
                    checked = goal.achievedAt != null,
                    onCheckedChange = { viewModel.setGoalAchieved(goal, it) },
                    onOpen = { goalId = goal.id },
                )
            }
            item { QuietButton("Agregar objetivo", FlushStart, icon = R.drawable.ic_add) { goalId = 0L } }

            item { SectionTitle("Tareas") }
            if (tasks.isEmpty()) {
                item { Text("No hay tareas en esta categoría.", style = MaterialTheme.typography.bodyMedium, color = Ink.Soft) }
            }
            items(tasks, key = { "task-${it.id}" }) { task ->
                CheckRow(
                    title = task.title,
                    checked = false,
                    onCheckedChange = null,
                    detail = task.scheduleText(),
                    trailing = task.estimatedMinutes?.let(::minutesText),
                    onOpen = { onEditTask(task.id) },
                )
            }
            item { QuietButton("Agregar tarea", FlushStart, icon = R.drawable.ic_add) { onNewTask(category, "") } }

            RecordType.entries.filter { it.category == category }.forEach { type ->
                val records = allRecords.filter { it.type == type }
                item(key = type.name) { SectionTitle(type.copy.plural, trailing = records.size.takeIf { it > 0 }?.toString()) }
                if (records.isEmpty()) {
                    item { Text(type.copy.empty, style = MaterialTheme.typography.bodyMedium, color = Ink.Soft) }
                }
                items(records, key = { "record-${it.id}" }) { record ->
                    RecordRow(record, onLink = { uriHandler.openLink(record.url) }) {
                        recordId = record.id
                        recordType = type
                    }
                }
                item {
                    QuietButton(type.copy.add, FlushStart, icon = R.drawable.ic_add) {
                        recordId = 0L
                        recordType = type
                    }
                }
            }
            if (category == Category.ACADEMIC) {
                item {
                    SectionTitle("Portfolio")
                    Text("Tu portfolio son los proyectos que documentás en la sección Proyectos.", style = MaterialTheme.typography.bodyMedium, color = Ink.Soft)
                    QuietButton("Ir a Proyectos", FlushStart, icon = R.drawable.ic_projects, onClick = onProjects)
                }
            }
        }

        goalId?.let { id ->
            val goal = goals.firstOrNull { it.id == id } ?: GoalEntity(category = category, title = "")
            GoalSheet(
                goal = goal,
                onSave = viewModel::saveGoal,
                onDelete = viewModel::deleteGoal,
                onMakeTask = { onNewTask(category, it) },
                onClose = { goalId = null },
            )
        }
        recordType?.let { type ->
            val record = allRecords.firstOrNull { it.id == recordId } ?: RecordEntity(type = type, title = "")
            RecordSheet(record, viewModel::saveRecord, viewModel::deleteRecord) { recordType = null }
        }
    }
}

@Composable
private fun RecordRow(record: RecordEntity, onLink: () -> Unit, onOpen: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        CheckRow(
            title = record.title,
            checked = false,
            onCheckedChange = null,
            detail = record.detail,
            trailing = record.date?.let(Dates::full),
            onOpen = onOpen,
            modifier = Modifier.weight(1f),
        )
        if (record.url.isNotBlank()) IconAction(R.drawable.ic_link, "Abrir enlace de ${record.title}", onClick = onLink)
    }
    HorizontalDivider(color = Ink.Line)
}
