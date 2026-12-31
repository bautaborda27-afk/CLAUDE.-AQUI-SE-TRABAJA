package com.aijourney.app.ui.projects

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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aijourney.app.R
import com.aijourney.app.data.ProjectEntity
import com.aijourney.app.data.ProjectLogEntity
import com.aijourney.app.data.ProjectStatus
import com.aijourney.app.ui.Dates
import com.aijourney.app.ui.JourneyViewModel
import com.aijourney.app.ui.RoutineSnapshot
import com.aijourney.app.ui.components.AppIcon
import com.aijourney.app.ui.components.CheckRow
import com.aijourney.app.ui.components.EditSheet
import com.aijourney.app.ui.components.EmptyState
import com.aijourney.app.ui.components.Field
import com.aijourney.app.ui.components.FlushStart
import com.aijourney.app.ui.components.IconAction
import com.aijourney.app.ui.components.Panel
import com.aijourney.app.ui.components.ProgressLine
import com.aijourney.app.ui.components.QuietButton
import com.aijourney.app.ui.components.ScreenHeader
import com.aijourney.app.ui.components.ScreenPadding
import com.aijourney.app.ui.components.SectionTitle
import com.aijourney.app.ui.components.Segments
import com.aijourney.app.ui.label
import com.aijourney.app.ui.minutesText
import com.aijourney.app.ui.openLink
import com.aijourney.app.ui.routine.DateField
import com.aijourney.app.ui.theme.Ink
import com.aijourney.core.Category
import com.aijourney.core.Periods
import com.aijourney.core.ProgressCalculator
import java.time.LocalDate

/** Objetivo del plan: 3 horas por semana de proyecto. */
private const val WEEKLY_MINUTES = 180

@Composable
fun ProjectsScreen(viewModel: JourneyViewModel, onProject: (Long) -> Unit) {
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val logs by viewModel.projectLogs.collectAsStateWithLifecycle()
    val routine by viewModel.routine.collectAsStateWithLifecycle()
    var adding by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Proyectos") { QuietButton("Nuevo proyecto", icon = R.drawable.ic_add) { adding = true } }
        val list = projects ?: return@Column
        LazyColumn(
            contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            routine?.let { item { WeeklyTime(it) } }
            if (list.isEmpty()) {
                item {
                    EmptyState(
                        "Todavía no hay proyectos",
                        "Cargá el primero para documentar sus avances y enlazar el repositorio de GitHub.",
                        action = "Nuevo proyecto",
                        onAction = { adding = true },
                    )
                }
            }
            items(list, key = { it.id }) { project ->
                val own = logs.filter { it.projectId == project.id }
                Panel(onClick = { onProject(project.id) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(project.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Text(project.status.label, style = MaterialTheme.typography.bodySmall, color = Ink.Soft)
                        AppIcon(R.drawable.ic_next, tint = Ink.Faint)
                    }
                    if (project.description.isNotBlank()) {
                        Text(project.description, style = MaterialTheme.typography.bodyMedium, color = Ink.Soft, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        own.firstOrNull()?.let { "Último avance: ${Dates.full(it.date)}" } ?: "Sin avances documentados",
                        style = MaterialTheme.typography.bodySmall,
                        color = Ink.Soft,
                    )
                }
            }
        }
        if (adding) ProjectSheet(ProjectEntity(name = ""), viewModel::saveProject, null) { adding = false }
    }
}

@Composable
private fun WeeklyTime(routine: RoutineSnapshot) {
    val minutes = ProgressCalculator.timeByCategory(routine.entries, Periods.week(routine.today))
        .first { it.category == Category.AI_PROJECT }.minutes
    Column(Modifier.padding(bottom = 10.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text("Dedicado esta semana", style = MaterialTheme.typography.bodyMedium, color = Ink.Soft, modifier = Modifier.weight(1f))
            Text("${minutesText(minutes)} de ${minutesText(WEEKLY_MINUTES)}", style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(8.dp))
        ProgressLine(minutes.toDouble() / WEEKLY_MINUTES)
    }
}

@Composable
fun ProjectScreen(viewModel: JourneyViewModel, projectId: Long, onBack: () -> Unit) {
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val allLogs by viewModel.projectLogs.collectAsStateWithLifecycle()
    val routine by viewModel.routine.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    var editing by rememberSaveable { mutableStateOf(false) }
    var logId by rememberSaveable { mutableStateOf<Long?>(null) }

    val project = projects?.firstOrNull { it.id == projectId }
    LaunchedEffect(projects) { if (projects != null && project == null) onBack() } // se eliminó
    if (project == null) return
    val logs = allLogs.filter { it.projectId == projectId }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(project.name, onBack = onBack) {
            IconAction(R.drawable.ic_edit, "Editar proyecto") { editing = true }
        }
        LazyColumn(contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, bottom = 32.dp)) {
            item {
                if (project.description.isNotBlank()) {
                    Text(project.description, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 12.dp))
                }
                Segments(ProjectStatus.entries, project.status, { it.label }) { viewModel.saveProject(project.copy(status = it)) }
                if (project.githubUrl.isBlank()) {
                    QuietButton("Agregar enlace de GitHub", FlushStart.padding(top = 8.dp), icon = R.drawable.ic_link) { editing = true }
                } else {
                    QuietButton("Ver en GitHub", FlushStart.padding(top = 8.dp), icon = R.drawable.ic_link) { uriHandler.openLink(project.githubUrl) }
                }
                SectionTitle("Avances", trailing = logs.size.takeIf { it > 0 }?.toString())
                QuietButton("Documentar avance", FlushStart, icon = R.drawable.ic_add) { logId = 0L }
            }
            if (logs.isEmpty()) {
                item { Text("Anotá qué hiciste, qué aprendiste y qué sigue.", style = MaterialTheme.typography.bodyMedium, color = Ink.Soft) }
            }
            items(logs, key = { it.id }) { log ->
                CheckRow(log.text, checked = false, onCheckedChange = null, detail = Dates.full(log.date), onOpen = { logId = log.id })
                HorizontalDivider(color = Ink.Line)
            }
        }
        if (editing) {
            ProjectSheet(project, viewModel::saveProject, onDelete = { viewModel.deleteProject(project.id) }) { editing = false }
        }
        logId?.let { id ->
            val today = routine?.today ?: LocalDate.now()
            val log = logs.firstOrNull { it.id == id } ?: ProjectLogEntity(projectId = projectId, date = today, text = "")
            LogSheet(log, viewModel::saveProjectLog, viewModel::deleteProjectLog) { logId = null }
        }
    }
}

@Composable
private fun ProjectSheet(project: ProjectEntity, onSave: (ProjectEntity) -> Unit, onDelete: (() -> Unit)?, onClose: () -> Unit) {
    var name by rememberSaveable(project.id) { mutableStateOf(project.name) }
    var description by rememberSaveable(project.id) { mutableStateOf(project.description) }
    var url by rememberSaveable(project.id) { mutableStateOf(project.githubUrl) }
    EditSheet(
        title = if (project.id == 0L) "Nuevo proyecto" else project.name,
        canSave = name.isNotBlank(),
        onSave = { onSave(project.copy(name = name.trim(), description = description.trim(), githubUrl = url.trim())) },
        onDelete = onDelete,
        onClose = onClose,
    ) {
        Field(name, { name = it }, "Nombre del proyecto")
        Field(description, { description = it }, "Qué problema resuelve y cómo", singleLine = false)
        Field(url, { url = it }, "Enlace de GitHub (opcional)", keyboard = KeyboardType.Uri)
    }
}

@Composable
private fun LogSheet(log: ProjectLogEntity, onSave: (ProjectLogEntity) -> Unit, onDelete: (ProjectLogEntity) -> Unit, onClose: () -> Unit) {
    var text by rememberSaveable(log.id) { mutableStateOf(log.text) }
    var day by rememberSaveable(log.id) { mutableStateOf(log.date.toEpochDay()) }
    EditSheet(
        title = if (log.id == 0L) "Documentar avance" else "Avance del ${Dates.full(log.date)}",
        canSave = text.isNotBlank(),
        onSave = { onSave(log.copy(text = text.trim(), date = LocalDate.ofEpochDay(day))) },
        onDelete = if (log.id == 0L) null else ({ onDelete(log) }),
        onClose = onClose,
    ) {
        Field(text, { text = it }, "Qué hiciste", singleLine = false)
        DateField("Fecha", LocalDate.ofEpochDay(day)) { day = it.toEpochDay() }
    }
}
