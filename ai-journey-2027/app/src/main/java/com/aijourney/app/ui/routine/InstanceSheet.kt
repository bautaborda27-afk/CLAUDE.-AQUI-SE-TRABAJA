package com.aijourney.app.ui.routine

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.aijourney.app.data.InstanceEntity
import com.aijourney.app.data.TaskEntity
import com.aijourney.app.ui.Dates
import com.aijourney.app.ui.JourneyViewModel
import com.aijourney.app.ui.components.Field
import com.aijourney.app.ui.components.PrimaryButton
import com.aijourney.app.ui.components.QuietButton
import com.aijourney.app.ui.components.ScreenPadding
import com.aijourney.app.ui.label
import com.aijourney.app.ui.scheduleText
import com.aijourney.app.ui.theme.Ink

/** Detalle de una tarea en un día: tiempo real y nota. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstanceSheet(
    item: InstanceEntity,
    task: TaskEntity?,
    viewModel: JourneyViewModel,
    onEdit: (Long) -> Unit,
    onClose: () -> Unit,
) {
    var minutes by rememberSaveable(item.id) { mutableStateOf(item.minutes?.toString().orEmpty()) }
    var note by rememberSaveable(item.id) { mutableStateOf(item.note) }

    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Ink.Surface,
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding)
                .padding(bottom = 16.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column {
                Text(item.title, style = MaterialTheme.typography.headlineSmall)
                Text(
                    listOfNotNull(item.category.label.takeIf { it != item.title }, Dates.long(item.date), task?.scheduleText())
                        .joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Ink.Soft,
                )
            }
            if (task != null && task.notes.isNotBlank()) Text(task.notes, style = MaterialTheme.typography.bodyMedium)
            if (item.isDone) {
                Field(
                    value = minutes,
                    onValueChange = { minutes = it.filter(Char::isDigit).take(4) },
                    label = "Tiempo dedicado",
                    keyboard = KeyboardType.Number,
                    suffix = "minutos",
                )
            }
            Field(note, { note = it }, "Nota de este día", singleLine = false)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                if (task != null) QuietButton("Editar tarea") { onClose(); onEdit(task.id) }
                PrimaryButton("Guardar") {
                    val typed = minutes.toIntOrNull()
                    // Solo se guarda como tiempo real si difiere de la duración estimada.
                    val spent = if (item.isDone) typed.takeIf { it != item.estimatedMinutes } else item.spentMinutes
                    viewModel.saveDetails(item, spent, note)
                    onClose()
                }
            }
        }
    }
}
