package com.aijourney.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aijourney.app.R
import com.aijourney.app.data.InstanceEntity
import com.aijourney.app.ui.Dates
import com.aijourney.app.ui.components.IconAction
import com.aijourney.app.ui.theme.Ink
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/** Un mes; cuanto más completa fue la rutina del día, más intenso el color. */
@Composable
fun ActivityCalendar(byDate: Map<LocalDate, List<InstanceEntity>>, today: LocalDate, onDay: (LocalDate) -> Unit) {
    var offset by rememberSaveable { mutableIntStateOf(0) }
    val month = YearMonth.from(today).plusMonths(offset.toLong())
    val firstMonth = byDate.keys.minOrNull()?.let(YearMonth::from) ?: YearMonth.from(today)

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(Dates.month(month), style = MaterialTheme.typography.bodyMedium, color = Ink.Soft, modifier = Modifier.weight(1f))
        IconAction(R.drawable.ic_previous, "Mes anterior", enabled = month > firstMonth) { offset-- }
        IconAction(R.drawable.ic_next, "Mes siguiente", enabled = offset < 0) { offset++ }
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        DayOfWeek.entries.forEach {
            Text(
                Dates.weekdayLetter(it),
                style = MaterialTheme.typography.labelSmall,
                color = Ink.Faint,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
        }
    }
    val leading = month.atDay(1).dayOfWeek.value - 1
    val cells = List(leading) { null } + (1..month.lengthOfMonth()).map(month::atDay)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        cells.chunked(7).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(7) { index ->
                    val date = week.getOrNull(index)
                    if (date == null) Spacer(Modifier.weight(1f)) else DayCell(date, byDate[date].orEmpty(), today, onDay, Modifier.weight(1f))
                }
            }
        }
    }
    Legend()
}

@Composable
private fun DayCell(date: LocalDate, items: List<InstanceEntity>, today: LocalDate, onDay: (LocalDate) -> Unit, modifier: Modifier) {
    val done = items.count { it.isDone }
    val fill = intensity(if (items.isEmpty()) 0.0 else done.toDouble() / items.size)
    val future = date > today
    val shape = RoundedCornerShape(8.dp)
    val description = when {
        future -> Dates.long(date)
        items.isEmpty() -> "${Dates.long(date)}, sin tareas"
        else -> "${Dates.long(date)}, $done de ${items.size} completadas"
    }
    Box(
        modifier
            .height(38.dp)
            .clip(shape)
            .background(if (future || items.isEmpty()) Color.Transparent else fill)
            .then(if (date == today) Modifier.border(1.5.dp, Ink.Text, shape) else Modifier)
            .clickable { onDay(date) }
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            date.dayOfMonth.toString(),
            style = MaterialTheme.typography.bodySmall,
            color = when {
                future || items.isEmpty() -> Ink.Faint
                done * 2 > items.size -> Ink.Background
                else -> Ink.Text
            },
        )
    }
}

/** Escala de un solo tono, del gris de fondo al color de acento. */
@Composable
private fun intensity(ratio: Double): Color {
    val accent = MaterialTheme.colorScheme.primary
    return when {
        ratio == 0.0 -> Ink.Track
        ratio <= 0.5 -> accent.copy(alpha = 0.35f).compositeOver(Ink.Background)
        ratio < 1.0 -> accent.copy(alpha = 0.68f).compositeOver(Ink.Background)
        else -> accent
    }
}

@Composable
private fun Legend() {
    Row(
        Modifier.fillMaxWidth().padding(top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Nada", style = MaterialTheme.typography.labelSmall, color = Ink.Soft)
        listOf(0.0, 0.5, 0.75, 1.0).forEach {
            Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(intensity(it)))
        }
        Text("Todo", style = MaterialTheme.typography.labelSmall, color = Ink.Soft)
    }
}
