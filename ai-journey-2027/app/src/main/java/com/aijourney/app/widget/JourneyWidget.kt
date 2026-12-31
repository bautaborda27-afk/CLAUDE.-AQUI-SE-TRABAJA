package com.aijourney.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.CheckBox
import androidx.glance.appwidget.CheckboxDefaults
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.ToggleableStateKey
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.aijourney.app.MainActivity
import com.aijourney.app.R
import com.aijourney.app.data.DayRoutine
import com.aijourney.app.data.InstanceEntity
import com.aijourney.app.journey
import com.aijourney.app.ui.Dates
import com.aijourney.core.Percent
import kotlinx.coroutines.flow.first

/**
 * Widget nativo de la rutina de hoy. Es uno solo con dos diseños: el tamaño que le da el
 * usuario en la pantalla de inicio decide si se ve compacto o grande.
 */
class JourneyWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repository = context.journey.repository
        val settings = context.journey.settings
        repository.rollToToday()
        val initial = repository.todayRoutine.first()
        provideContent {
            // Mientras la sesión está activa, los cambios de la base llegan por estos flujos.
            val routine by repository.todayRoutine.collectAsState(initial)
            val accent by settings.accent.collectAsState()
            RoutineContent(routine, Color(accent.argb))
        }
    }
}

/** Marca o desmarca una tarea desde la pantalla de inicio, sin abrir la app. */
class ToggleTaskAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val instanceId = parameters[InstanceId] ?: return
        // La casilla informa su nuevo estado; el resto de la fila lo pide con [Desired].
        val checked = parameters[ToggleableStateKey] ?: parameters[Desired] ?: return
        // El repositorio guarda el cambio y después actualiza todos los widgets colocados.
        context.journey.repository.setCompletedFromWidget(instanceId, checked)
    }

    companion object {
        val InstanceId = ActionParameters.Key<Long>("instanceId")
        val Desired = ActionParameters.Key<Boolean>("desired")
    }
}

private val TextMain = ColorProvider(Color(0xFFF4F4F5))
private val TextSoft = ColorProvider(Color(0xFFA1A1AA))
private val TextDone = ColorProvider(Color(0xFF85858E))
private val Track = ColorProvider(Color(0xFF26262A))

/** Desde esta altura se usa el diseño grande si entran todas las tareas… */
private val LargeMinHeight = 270.dp
/** …y desde esta, siempre: si son muchas, la lista se desplaza. */
private val LargeAlwaysHeight = 340.dp
private val LargeHeaderHeight = 124.dp
private val LargePadding = 18.dp
private val LargeMinRow = 42.dp
/** Margen que la casilla del sistema ya trae adentro; se descuenta para alinearla con el título. */
private val CheckBoxInset = 7.dp

@Composable
internal fun RoutineContent(routine: DayRoutine, accent: Color) {
    val size = LocalSize.current
    val rows = routine.items.size.coerceAtLeast(1)
    val large = size.height >= LargeAlwaysHeight ||
        size.height >= max(LargeMinHeight, LargeHeaderHeight + LargePadding * 2 + LargeMinRow * rows)
    val padding = if (large) LargePadding else 14.dp
    val minRow = if (large) LargeMinRow else 32.dp
    // En el compacto el subtítulo aparece solo si no les quita lugar a las tareas.
    val subtitle = !large && size.height - padding * 2 - 68.dp >= minRow * rows
    val headerHeight = if (large) LargeHeaderHeight else if (subtitle) 68.dp else 48.dp
    val available = size.height - headerHeight - padding * 2
    // Las filas se achican un poco antes de recurrir al desplazamiento.
    val rowHeight = (available / rows).coerceIn(minRow, if (large) 52.dp else 42.dp)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(ImageProvider(R.drawable.widget_background))
            .padding(vertical = padding, horizontal = padding - CheckBoxInset),
    ) {
        Column(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(headerHeight)
                .padding(horizontal = CheckBoxInset)
                .clickable(actionStartActivity<MainActivity>()),
        ) {
            if (large) LargeHeader(routine, accent) else CompactHeader(routine, accent, subtitle, narrow = size.width < 200.dp)
        }
        Box(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
            TaskList(routine, accent, large, rowHeight, available)
        }
    }
}

@Composable
private fun CompactHeader(routine: DayRoutine, accent: Color, subtitle: Boolean, narrow: Boolean) {
    val progress = routine.progress
    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "AI JOURNEY 2027",
            modifier = GlanceModifier.defaultWeight(),
            style = TextStyle(color = TextSoft, fontSize = 11.sp, fontWeight = FontWeight.Medium),
            maxLines = 1,
        )
        if (!narrow) {
            Text(
                text = "${progress.completed} de ${progress.planned}   ",
                style = TextStyle(color = TextSoft, fontSize = 13.sp),
                maxLines = 1,
            )
        }
        Text(
            text = "${Percent.whole(progress.ratio)} %",
            style = TextStyle(color = TextMain, fontSize = 16.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
        )
    }
    if (subtitle) {
        Text(
            text = "MI RUTINA DE HOY",
            style = TextStyle(color = TextMain, fontSize = 13.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
        )
    }
    Spacer(GlanceModifier.height(8.dp))
    Bar(progress.ratio, accent)
}

@Composable
private fun LargeHeader(routine: DayRoutine, accent: Color) {
    val progress = routine.progress
    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "AI JOURNEY 2027",
            modifier = GlanceModifier.defaultWeight(),
            style = TextStyle(color = TextSoft, fontSize = 12.sp, fontWeight = FontWeight.Medium),
            maxLines = 1,
        )
        Text(
            text = Dates.short(routine.date),
            style = TextStyle(color = TextSoft, fontSize = 12.sp),
            maxLines = 1,
        )
    }
    Spacer(GlanceModifier.height(12.dp))
    Text(
        text = "MI RUTINA DE HOY",
        style = TextStyle(color = TextMain, fontSize = 15.sp, fontWeight = FontWeight.Bold),
        maxLines = 1,
    )
    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "${progress.completed} de ${progress.planned} completadas",
            modifier = GlanceModifier.defaultWeight(),
            style = TextStyle(color = TextSoft, fontSize = 13.sp),
            maxLines = 1,
        )
        Text(
            text = "${Percent.whole(progress.ratio)} %",
            style = TextStyle(color = TextMain, fontSize = 26.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
        )
    }
    Spacer(GlanceModifier.height(8.dp))
    Bar(progress.ratio, accent)
}

@Composable
private fun Bar(ratio: Double, accent: Color) {
    LinearProgressIndicator(
        progress = ratio.toFloat(),
        modifier = GlanceModifier.fillMaxWidth().height(4.dp),
        color = ColorProvider(accent),
        backgroundColor = Track,
    )
}

@Composable
private fun TaskList(routine: DayRoutine, accent: Color, large: Boolean, rowHeight: Dp, available: Dp) {
    val items = routine.items
    when {
        items.isEmpty() -> Text(
            text = "Hoy no hay tareas programadas",
            modifier = GlanceModifier.padding(horizontal = CheckBoxInset),
            style = TextStyle(color = TextSoft, fontSize = 14.sp),
        )
        // Si entran todas se dibujan fijas; si no, la lista se desplaza. Glance admite
        // hasta 10 elementos por columna.
        items.size <= 10 && rowHeight * items.size <= available -> Column(modifier = GlanceModifier.fillMaxWidth()) {
            items.forEach { TaskRow(it, accent, large, rowHeight) }
        }
        else -> LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
            items(items, itemId = { it.id }) { TaskRow(it, accent, large, rowHeight) }
        }
    }
}

@Composable
private fun TaskRow(item: InstanceEntity, accent: Color, large: Boolean, rowHeight: Dp) {
    // Toda la fila responde al toque, no solo la casilla.
    Row(
        modifier = GlanceModifier.fillMaxWidth().height(rowHeight).clickable(
            actionRunCallback<ToggleTaskAction>(
                actionParametersOf(ToggleTaskAction.InstanceId to item.id, ToggleTaskAction.Desired to !item.isDone),
            ),
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CheckBox(
            checked = item.isDone,
            onCheckedChange = actionRunCallback<ToggleTaskAction>(
                actionParametersOf(ToggleTaskAction.InstanceId to item.id),
            ),
            text = widgetLabel(item, large),
            style = TextStyle(
                color = if (item.isDone) TextDone else TextMain,
                fontSize = if (large) 16.sp else 14.sp,
                textDecoration = if (item.isDone) TextDecoration.LineThrough else TextDecoration.None,
            ),
            colors = CheckboxDefaults.colors(
                checkedColor = ColorProvider(accent),
                uncheckedColor = ColorProvider(Color(0xFF85858E)),
            ),
            maxLines = 1,
        )
    }
}

internal fun widgetLabel(item: InstanceEntity, large: Boolean): String {
    val minutes = item.estimatedMinutes ?: return item.title
    return if (large) "${item.title} — $minutes minutos" else "${item.title} · $minutes min"
}
