package com.aijourney.app.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.aijourney.app.ui.Dates
import com.aijourney.app.ui.components.chartDescription
import com.aijourney.app.ui.minutesText
import com.aijourney.app.ui.shortLabel
import com.aijourney.app.ui.theme.Ink
import com.aijourney.core.CategoryTime
import com.aijourney.core.EvolutionPoint
import com.aijourney.core.Percent
import com.aijourney.core.PeriodCompliance

/** Una barra por período. El carril gris es el 100 %; un período sin datos no tiene carril. */
@Composable
fun ComplianceBars(
    series: List<PeriodCompliance>,
    selected: Int,
    label: (PeriodCompliance) -> String,
    description: (PeriodCompliance) -> String,
    onSelect: (Int) -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    Row(Modifier.fillMaxWidth().height(160.dp)) {
        series.forEachIndexed { index, period ->
            val active = index == selected
            val ratio = period.ratio
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .selectable(selected = active, interactionSource = remember { MutableInteractionSource() }, indication = null) { onSelect(index) }
                    .semantics { contentDescription = description(period) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.weight(1f).widthIn(max = 24.dp).fillMaxWidth(0.72f), contentAlignment = Alignment.BottomCenter) {
                    val shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)
                    if (ratio != null) {
                        Box(Modifier.fillMaxWidth().fillMaxHeight().clip(shape).background(Ink.Surface))
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(ratio.toFloat())
                                .clip(shape)
                                .background(if (active) accent else Ink.Bar),
                        )
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(Ink.Line))
                Spacer(Modifier.height(6.dp))
                Text(
                    label(period),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (active) Ink.Text else Ink.Faint,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/** Avance acumulado contra el ritmo del plan. Se toca o arrastra para leer un día. */
@Composable
fun EvolutionChart(points: List<EvolutionPoint>) {
    var picked by remember(points) { mutableStateOf<Int?>(null) }
    val index = picked ?: points.lastIndex
    val point = points[index]
    val accent = MaterialTheme.colorScheme.primary
    val top = niceMax(points.maxOf { it.expected })

    Text(if (picked == null) "Hasta hoy" else Dates.full(point.date), style = MaterialTheme.typography.bodyMedium, color = Ink.Soft)
    Row(Modifier.padding(top = 6.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        LegendValue(accent, "Tu avance", point.actual)
        LegendValue(Ink.Bar, "Si cumplieras todo", point.expected)
    }
    val select = { x: Float, width: Int ->
        picked = ((x / width) * points.lastIndex).let { Math.round(it) }.coerceIn(points.indices)
    }
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(150.dp)
            .pointerInput(points) { detectTapGestures { select(it.x, size.width) } }
            .pointerInput(points) { detectHorizontalDragGestures { change, _ -> select(change.position.x, size.width) } }
            .chartDescription(
                "Evolución del progreso anual. ${Dates.full(point.date)}: avance ${Percent.precise(point.actual)}, " +
                    "cumpliendo todo sería ${Percent.precise(point.expected)}",
            ),
    ) {
        val inset = 5.dp.toPx()
        val plotHeight = size.height - inset * 2
        fun x(i: Int) = inset + (size.width - inset * 2) * i / points.lastIndex
        fun y(value: Double) = inset + plotHeight * (1 - value / top).toFloat()

        listOf(0.0, 0.5, 1.0).forEach {
            drawLine(Ink.Line, Offset(0f, y(top * it)), Offset(size.width, y(top * it)), 1.dp.toPx())
        }
        fun curve(value: (EvolutionPoint) -> Double) = Path().apply {
            points.forEachIndexed { i, p -> if (i == 0) moveTo(x(i), y(value(p))) else lineTo(x(i), y(value(p))) }
        }
        val stroke = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawPath(curve { it.expected }, Ink.Bar, style = stroke)
        drawPath(curve { it.actual }, accent, style = stroke)
        if (picked != null) drawLine(Ink.Faint, Offset(x(index), 0f), Offset(x(index), size.height), 1.dp.toPx())
        val center = Offset(x(index), y(point.actual))
        drawCircle(Ink.Background, 6.dp.toPx(), center)
        drawCircle(accent, 4.dp.toPx(), center)
    }
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(Dates.dayMonth(points.first().date), style = MaterialTheme.typography.labelSmall, color = Ink.Soft)
        Text("Escala: 0 a ${Percent.precise(top)}", style = MaterialTheme.typography.labelSmall, color = Ink.Soft)
        Text(Dates.dayMonth(points.last().date), style = MaterialTheme.typography.labelSmall, color = Ink.Soft)
    }
}

@Composable
private fun LegendValue(color: Color, label: String, value: Double) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 12.dp, height = 3.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(8.dp))
        Text("$label ${Percent.precise(value)}", style = MaterialTheme.typography.bodySmall, color = Ink.Text)
    }
}

/** Techo redondo para la escala: 1 %, 2 %, 5 %, 10 %, 20 %, 50 % o 100 %. */
private fun niceMax(value: Double): Double =
    listOf(0.01, 0.02, 0.05, 0.1, 0.2, 0.5).firstOrNull { it >= value } ?: 1.0

@Composable
fun CategoryBars(time: List<CategoryTime>) {
    val max = time.maxOf { it.minutes }.coerceAtLeast(1)
    val accent = MaterialTheme.colorScheme.primary
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        time.forEach { item ->
            Column(Modifier.chartDescription("${item.category.shortLabel}: ${minutesText(item.minutes)}")) {
                Row {
                    Text(item.category.shortLabel, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(minutesText(item.minutes), style = MaterialTheme.typography.bodyMedium, color = if (item.minutes == 0) Ink.Faint else Ink.Text)
                }
                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Ink.Surface)) {
                    Box(Modifier.fillMaxWidth(item.minutes.toFloat() / max).fillMaxHeight().clip(CircleShape).background(accent))
                }
            }
        }
    }
}
