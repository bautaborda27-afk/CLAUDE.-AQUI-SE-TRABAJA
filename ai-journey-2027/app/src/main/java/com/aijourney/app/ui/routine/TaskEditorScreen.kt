package com.aijourney.app.ui.routine

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aijourney.app.R
import com.aijourney.app.data.TaskEntity
import com.aijourney.app.ui.Dates
import com.aijourney.app.ui.JourneyViewModel
import com.aijourney.app.ui.capitalized
import com.aijourney.app.ui.components.Choice
import com.aijourney.app.ui.components.Field
import com.aijourney.app.ui.components.IconAction
import com.aijourney.app.ui.components.Panel
import com.aijourney.app.ui.components.PrimaryButton
import com.aijourney.app.ui.components.ScreenHeader
import com.aijourney.app.ui.components.ScreenPadding
import com.aijourney.app.ui.components.SectionTitle
import com.aijourney.app.ui.components.Segments
import com.aijourney.app.ui.label
import com.aijourney.app.ui.shortLabel
import com.aijourney.app.ui.theme.Ink
import com.aijourney.core.Category
import com.aijourney.core.Frequency
import com.aijourney.core.Weekdays
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskEditorScreen(
    viewModel: JourneyViewModel,
    taskId: Long,
    presetCategory: Category?,
    presetTitle: String,
    onClose: () -> Unit,
) {
    val routine by viewModel.routine.collectAsStateWithLifecycle()
    val today = routine?.today ?: LocalDate.now()

    var original by remember { mutableStateOf<TaskEntity?>(null) }
    var loaded by rememberSaveable { mutableStateOf(taskId == 0L) }
    var title by rememberSaveable { mutableStateOf(presetTitle) }
    var category by rememberSaveable { mutableStateOf(presetCategory ?: Category.ENGLISH) }
    var frequency by rememberSaveable { mutableStateOf(if (presetTitle.isEmpty()) Frequency.DAILY else Frequency.ONCE) }
    var weekdays by rememberSaveable { mutableIntStateOf(0) }
    var dayOfMonth by rememberSaveable { mutableStateOf(today.dayOfMonth.toString()) }
    var onceDate by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    var minutes by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var showErrors by rememberSaveable { mutableStateOf(false) }
    var askDelete by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(taskId) {
        if (taskId == 0L) return@LaunchedEffect
        val task = viewModel.task(taskId) ?: return@LaunchedEffect onClose()
        original = task
        if (loaded) return@LaunchedEffect // tras girar la pantalla se conserva lo que se estaba escribiendo
        title = task.title
        category = task.category
        frequency = task.frequency
        weekdays = task.weekdayMask
        dayOfMonth = task.dayOfMonth.toString()
        if (task.frequency == Frequency.ONCE) onceDate = task.startDate.toEpochDay()
        minutes = task.estimatedMinutes?.toString().orEmpty()
        notes = task.notes
        loaded = true
    }

    val monthDay = dayOfMonth.toIntOrNull()?.takeIf { it in 1..31 }
    val valid = title.isNotBlank() &&
        (frequency != Frequency.WEEKLY || weekdays != 0) &&
        (frequency != Frequency.MONTHLY || monthDay != null)

    fun save() {
        if (!valid) {
            showErrors = true
            return
        }
        val old = original
        val startDate = when {
            frequency == Frequency.ONCE -> LocalDate.ofEpochDay(onceDate)
            old != null && old.frequency != Frequency.ONCE -> old.startDate
            else -> today
        }
        viewModel.saveTask(
            (old ?: TaskEntity(title = "", category = category, frequency = frequency, startDate = startDate)).copy(
                title = title.trim(),
                category = category,
                frequency = frequency,
                startDate = startDate,
                weekdayMask = weekdays,
                dayOfMonth = monthDay ?: startDate.dayOfMonth,
                estimatedMinutes = minutes.toIntOrNull()?.takeIf { it > 0 },
                notes = notes.trim(),
            ),
        )
        onClose()
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenHeader(if (taskId == 0L) "Nueva tarea" else "Editar tarea", onBack = onClose) {
            if (taskId != 0L) IconAction(R.drawable.ic_delete, "Eliminar tarea") { askDelete = true }
        }
        if (!loaded) return@Column
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding)) {
            Field(
                title,
                { title = it },
                "Qué vas a hacer",
                error = if (showErrors && title.isBlank()) "Escribí un nombre para la tarea" else null,
            )

            SectionTitle("Categoría")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Category.entries.forEach { Choice(it.shortLabel, it == category) { category = it } }
            }

            SectionTitle("Frecuencia")
            Segments(Frequency.entries, frequency, { it.label }) { frequency = it }
            when (frequency) {
                Frequency.DAILY -> Unit
                Frequency.WEEKLY -> {
                    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DayOfWeek.entries.forEach { day ->
                            val bit = Weekdays.toMask(setOf(day))
                            Choice(
                                Dates.weekdayLetter(day),
                                selected = weekdays and bit != 0,
                                modifier = Modifier.weight(1f),
                                multiple = true,
                                description = Dates.weekday(day).capitalized(),
                            ) { weekdays = weekdays xor bit }
                        }
                    }
                    if (showErrors && weekdays == 0) ErrorText("Elegí al menos un día")
                }
                Frequency.MONTHLY -> Field(
                    dayOfMonth,
                    { dayOfMonth = it.filter(Char::isDigit).take(2) },
                    "Día del mes",
                    Modifier.padding(top = 8.dp),
                    keyboard = KeyboardType.Number,
                    error = if (showErrors && monthDay == null) "Usá un número del 1 al 31" else null,
                )
                Frequency.ONCE -> DateField("Fecha", LocalDate.ofEpochDay(onceDate), Modifier.padding(top = 12.dp), from = today) {
                    onceDate = it.toEpochDay()
                }
            }
            if (frequency == Frequency.MONTHLY && (monthDay ?: 0) > 28) {
                Text(
                    "En los meses más cortos toca el último día.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Ink.Soft,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            SectionTitle("Duración estimada en minutos")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15, 30, 40, 60, 90, 120).forEach { option ->
                    Choice("$option", minutes == option.toString()) {
                        minutes = if (minutes == option.toString()) "" else option.toString()
                    }
                }
            }
            Field(
                minutes,
                { minutes = it.filter(Char::isDigit).take(4) },
                "Otra duración",
                Modifier.padding(top = 8.dp),
                keyboard = KeyboardType.Number,
                suffix = "minutos",
            )

            SectionTitle("Notas")
            Field(notes, { notes = it }, "Material, enlaces, qué practicar", Modifier.padding(bottom = 24.dp), singleLine = false)
        }
        PrimaryButton(
            if (taskId == 0L) "Crear tarea" else "Guardar cambios",
            Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 12.dp).navigationBarsPadding(),
            onClick = ::save,
        )
    }

    if (askDelete) {
        DeleteTaskDialog(
            title = original?.title.orEmpty(),
            onDismiss = { askDelete = false },
            onDelete = { keepHistory ->
                viewModel.deleteTask(taskId, keepHistory)
                onClose()
            },
        )
    }
}

@Composable
private fun ErrorText(text: String) =
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 6.dp))

@Composable
private fun DeleteTaskDialog(title: String, onDismiss: () -> Unit, onDelete: (keepHistory: Boolean) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Eliminar “$title”", style = MaterialTheme.typography.titleMedium) },
        text = {
            Text(
                "La tarea deja de aparecer desde hoy. Podés conservar lo que ya registraste o borrarlo también de las estadísticas.",
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            Column {
                TextButton(onClick = { onDelete(true) }) { Text("Eliminar y conservar historial", color = Ink.Text) }
                TextButton(onClick = { onDelete(false) }) { Text("Eliminar también el historial", color = Ink.Danger) }
                TextButton(onClick = onDismiss) { Text("Cancelar", color = Ink.Soft) }
            }
        },
        containerColor = Ink.Raised,
    )
}

/** Campo de fecha con el selector de Material. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(label: String, date: LocalDate?, modifier: Modifier = Modifier, from: LocalDate? = null, onPick: (LocalDate) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Panel(modifier, onClick = { open = true }) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = Ink.Soft)
        Text(date?.let { Dates.full(it) } ?: "Elegir fecha", style = MaterialTheme.typography.bodyLarge)
    }
    if (!open) return
    // El selector trabaja con milisegundos en UTC, no en la zona del teléfono.
    val picker = rememberDatePickerState(
        initialSelectedDateMillis = date?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = from == null || toDate(utcTimeMillis) >= from
        },
    )
    DatePickerDialog(
        onDismissRequest = { open = false },
        confirmButton = {
            TextButton(onClick = {
                picker.selectedDateMillis?.let { onPick(toDate(it)) }
                open = false
            }) { Text("Aceptar") }
        },
        dismissButton = { TextButton(onClick = { open = false }) { Text("Cancelar", color = Ink.Soft) } },
    ) { DatePicker(picker) }
}

private fun toDate(utcMillis: Long): LocalDate = Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()
