package com.aijourney.app.ui.goals

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import com.aijourney.app.data.GoalEntity
import com.aijourney.app.data.RecordEntity
import com.aijourney.app.data.RecordType
import com.aijourney.app.ui.components.EditSheet
import com.aijourney.app.ui.components.Field
import com.aijourney.app.ui.components.QuietButton
import com.aijourney.app.ui.copy
import com.aijourney.app.ui.routine.DateField
import java.time.LocalDate

@Composable
fun GoalSheet(
    goal: GoalEntity,
    onSave: (GoalEntity) -> Unit,
    onDelete: (GoalEntity) -> Unit,
    onMakeTask: (String) -> Unit,
    onClose: () -> Unit,
) {
    var title by rememberSaveable(goal.id) { mutableStateOf(goal.title) }
    val isNew = goal.id == 0L
    EditSheet(
        title = if (isNew) "Nuevo objetivo" else "Objetivo",
        canSave = title.isNotBlank(),
        onSave = { onSave(goal.copy(title = title.trim())) },
        onDelete = if (isNew) null else ({ onDelete(goal) }),
        onClose = onClose,
    ) {
        Field(title, { title = it }, "Objetivo", singleLine = false)
        if (!isNew) {
            QuietButton("Crear una tarea para este objetivo") {
                onClose()
                onMakeTask(title.trim())
            }
        }
    }
}

@Composable
fun RecordSheet(record: RecordEntity, onSave: (RecordEntity) -> Unit, onDelete: (RecordEntity) -> Unit, onClose: () -> Unit) {
    val copy = record.type.copy
    val isNew = record.id == 0L
    var title by rememberSaveable(record.id) { mutableStateOf(record.title) }
    var detail by rememberSaveable(record.id) { mutableStateOf(record.detail) }
    var url by rememberSaveable(record.id) { mutableStateOf(record.url) }
    var day by rememberSaveable(record.id) { mutableStateOf(record.date?.toEpochDay()) }
    val needsDate = record.type == RecordType.DEADLINE

    EditSheet(
        title = if (isNew) copy.add else record.title,
        canSave = title.isNotBlank() && (!needsDate || day != null),
        onSave = {
            onSave(
                record.copy(
                    title = title.trim(),
                    detail = detail.trim(),
                    url = url.trim(),
                    date = day?.let(LocalDate::ofEpochDay),
                ),
            )
        },
        onDelete = if (isNew) null else ({ onDelete(record) }),
        onClose = onClose,
    ) {
        Field(title, { title = it }, copy.titleHint)
        DateField(if (needsDate) "Fecha" else "Fecha (opcional)", day?.let(LocalDate::ofEpochDay)) { day = it.toEpochDay() }
        Field(detail, { detail = it }, copy.detailHint, singleLine = false)
        Field(url, { url = it }, "Enlace (opcional)", keyboard = KeyboardType.Uri)
    }
}
