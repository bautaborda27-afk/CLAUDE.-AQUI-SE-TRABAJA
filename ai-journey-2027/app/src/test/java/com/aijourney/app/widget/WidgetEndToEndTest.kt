package com.aijourney.app.widget

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.Looper
import android.util.SizeF
import android.view.View
import android.view.View.MeasureSpec.EXACTLY
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ListView
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.impl.WorkManagerImpl
import com.aijourney.app.JourneyApplication
import com.aijourney.app.R
import com.aijourney.app.data.DayRoutine
import com.aijourney.app.data.TaskEntity
import com.aijourney.core.Category
import com.aijourney.core.Frequency
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLog

/**
 * Recorre el camino real: Glance genera las RemoteViews, se inflan como lo haría el
 * launcher, se toca la casilla y el PendingIntent llega al ActionCallback.
 */
@SuppressLint("RestrictedApi")
@RunWith(RobolectricTestRunner::class)
class WidgetEndToEndTest {
    private val app: JourneyApplication = ApplicationProvider.getApplicationContext()
    private val manager = AppWidgetManager.getInstance(app)
    private val shadow = shadowOf(manager)

    private val widgetIds = mutableListOf<Int>()

    @Before
    fun setUp() {
        ShadowLog.stream = System.out
        // En el teléfono lo hace androidx.startup; Robolectric no ejecuta ese paso.
        // Además es un singleton que sobrevive entre pruebas y hay que soltar el anterior.
        WorkManagerImpl.setDelegate(WorkManagerImpl(app, Configuration.Builder().build()))
        // Tampoco registra los receptores propios del manifiesto.
        listOf(CompactWidgetReceiver(), LargeWidgetReceiver()).forEach {
            app.registerReceiver(it, IntentFilter(AppWidgetManager.ACTION_APPWIDGET_UPDATE), Context.RECEIVER_EXPORTED)
        }
        app.registerReceiver(DayChangeReceiver(), IntentFilter(Intent.ACTION_BOOT_COMPLETED), Context.RECEIVER_EXPORTED)
    }

    /** Coloca un widget como lo hace el sistema: lo vincula, le da un tamaño y le avisa al receptor. */
    private fun place(receiver: Class<out JourneyWidgetReceiver>, width: Int = 350, height: Int): Int {
        val id = nextId++
        val component = ComponentName(app, receiver)
        val info = AppWidgetProviderInfo().apply {
            provider = component
            initialLayout = R.layout.widget_loading
        }
        shadow.addInstalledProvider(info)
        shadow.bindAppWidgetId(id, component)
        manager.updateAppWidgetOptions(id, sizeOptions(width, height))
        app.sendBroadcast(
            Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                .setComponent(component)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(id)),
        )
        widgetIds += id
        return id
    }

    private fun sizeOptions(width: Int, height: Int) = Bundle().apply {
        putParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, arrayListOf(SizeF(width.toFloat(), height.toFloat())))
        putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, width)
        putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, width)
        putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, height)
        putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, height)
    }

    private fun routine(): DayRoutine = runBlocking { app.repository.todayRoutine.first() }

    /** El widget ya medido y ubicado: las listas recién crean sus filas en ese momento. */
    private fun views(id: Int): List<View> {
        val view = shadow.getViewFor(id) ?: return emptyList()
        val size = manager.getAppWidgetOptions(id)
        val width = size.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val height = size.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
        view.measure(View.MeasureSpec.makeMeasureSpec(width, EXACTLY), View.MeasureSpec.makeMeasureSpec(height, EXACTLY))
        view.layout(0, 0, width, height)
        return view.descendants()
    }

    private fun checkBoxes(id: Int): List<CheckBox> = views(id).filterIsInstance<CheckBox>()
    private fun texts(id: Int): List<String> = views(id).filterIsInstance<TextView>().map { it.text.toString() }

    private fun View.descendants(): List<View> =
        listOf(this) + ((this as? ViewGroup)?.let { g -> (0 until g.childCount).flatMap { g.getChildAt(it).descendants() } } ?: emptyList())

    private fun waitFor(what: String, condition: () -> Boolean) {
        val limit = System.currentTimeMillis() + 12_000
        while (!condition()) {
            // Glance redibuja por cuadros: hay que adelantar el reloj simulado, no solo vaciar la cola.
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20))
            if (System.currentTimeMillis() > limit) throw AssertionError("No se cumplió a tiempo: $what. Widgets: ${widgetIds.map(::texts)}")
            Thread.sleep(20)
        }
    }

    @Test
    fun `se marca y desmarca desde el widget y se sincroniza en los dos sentidos`() {
        val compact = place(CompactWidgetReceiver::class.java, height = 180)
        val large = place(LargeWidgetReceiver::class.java, height = 380)
        waitFor("los dos widgets muestran la rutina") { checkBoxes(compact).size >= 2 && checkBoxes(large).size >= 2 }
        val total = routine().items.size

        // 1. Tocar la casilla en un widget cambia la base…
        checkBoxes(large).first().performClick()
        waitFor("la base registra la tarea") { routine().progress.completed == 1 }
        // …y los dos widgets muestran el avance nuevo.
        waitFor("el widget grande se actualiza") { checkBoxes(large).first().isChecked && texts(large).any { "${100 / total} %" in it } }
        waitFor("el widget compacto se actualiza") { checkBoxes(compact).first().isChecked }

        // 2. Desmarcar desde el otro widget.
        checkBoxes(compact).first().performClick()
        waitFor("la base la reabre") { routine().progress.completed == 0 }
        waitFor("el widget grande vuelve a cero") { !checkBoxes(large).first().isChecked && texts(large).any { "0 %" == it } }

        // 3. También se puede tocar el resto de la fila, fuera de la casilla.
        val row = generateSequence(checkBoxes(large)[1] as View) { it.parent as? View }.drop(1).first { it.hasOnClickListeners() }
        row.performClick()
        waitFor("tocar la fila marca la tarea") { routine().items[1].isDone && checkBoxes(large)[1].isChecked }
        generateSequence(checkBoxes(large)[1] as View) { it.parent as? View }.drop(1).first { it.hasOnClickListeners() }.performClick()
        waitFor("tocarla otra vez la desmarca") { !routine().items[1].isDone && !checkBoxes(large)[1].isChecked }

        // 4. Marcar desde la app se refleja en los widgets.
        runBlocking { app.repository.setCompleted(routine().items[1].id, true) }
        waitFor("el cambio de la app llega al widget") { checkBoxes(large)[1].isChecked && checkBoxes(compact)[1].isChecked }
        assertFalse(checkBoxes(large)[0].isChecked)
    }

    @Test
    fun `con muchas tareas la lista se desplaza y tambien se puede marcar`() {
        runBlocking {
            repeat(12) {
                app.repository.addTask(TaskEntity(title = "Extra $it", category = Category.PROGRAMMING, frequency = Frequency.DAILY, startDate = LocalDate.now()))
            }
        }
        val id = place(LargeWidgetReceiver::class.java, height = 380)
        waitFor("la lista muestra las filas que entran") { views(id).any { it is ListView } && checkBoxes(id).size >= 4 }
        assertTrue(checkBoxes(id).size < routine().items.size)

        // Dentro de una lista Android solo permite un PendingIntent común: Glance lo
        // resuelve con una actividad invisible que reenvía el toque.
        checkBoxes(id).first().performClick()
        val trampoline = requireNotNull(shadowOf(app).nextStartedActivity) { "El toque no salió del widget" }
        @Suppress("UNCHECKED_CAST")
        Robolectric.buildActivity(Class.forName(trampoline.component!!.className) as Class<Activity>, trampoline).create()
        waitFor("la base registra la tarea") { routine().progress.completed == 1 }
        waitFor("la lista muestra el tilde") { checkBoxes(id).first().isChecked }
    }

    @Test
    fun `la alarma del cambio de dia queda para la proxima medianoche`() {
        DayChange.scheduleNext(app)
        val alarm = shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms.last { it.type == AlarmManager.RTC_WAKEUP }
        val midnight = LocalDate.now().plusDays(1).atStartOfDay()
        assertEquals(midnight, LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(alarm.triggerAtMs), ZoneId.systemDefault()))
    }

    @Test
    fun `la medianoche existe aunque el cambio de hora la saltee`() {
        // En Santiago el reloj pasa de 23:59 a 01:00 al empezar el horario de verano.
        val zone = ZoneId.of("America/Santiago")
        val at = DayChange.nextMidnight(LocalDate.of(2027, 9, 4), zone)
        assertEquals(LocalDate.of(2027, 9, 5), java.time.Instant.ofEpochMilli(at).atZone(zone).toLocalDate())
    }

    @Test
    fun `reiniciar el telefono vuelve a dibujar el widget`() {
        val id = place(CompactWidgetReceiver::class.java, height = 180)
        waitFor("el widget aparece") { checkBoxes(id).isNotEmpty() }
        app.sendBroadcast(Intent(app, DayChangeReceiver::class.java).setAction(Intent.ACTION_BOOT_COMPLETED))
        shadowOf(Looper.getMainLooper()).idle()
        waitFor("sigue mostrando la rutina") { checkBoxes(id).isNotEmpty() }
        assertTrue(shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms.isNotEmpty())
    }

    private companion object {
        /** Glance guarda las sesiones por id de widget durante todo el proceso. */
        var nextId = 1
    }
}
