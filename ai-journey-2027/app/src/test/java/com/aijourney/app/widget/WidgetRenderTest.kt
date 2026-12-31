package com.aijourney.app.widget

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.view.View
import android.view.View.MeasureSpec.EXACTLY
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.test.core.app.ApplicationProvider
import com.aijourney.app.data.DayRoutine
import com.aijourney.app.data.InstanceEntity
import com.aijourney.core.Category
import com.aijourney.core.Frequency
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Dibuja el widget en los tamaños habituales de una pantalla de inicio. */
@SuppressLint("RestrictedApi")
@OptIn(ExperimentalGlanceRemoteViewsApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w392dp-h850dp-xhdpi")
class WidgetRenderTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun routine(done: Int, count: Int = 4): DayRoutine {
        val names = listOf(
            Triple("Inglés", Category.ENGLISH, 40), Triple("Programación", Category.PROGRAMMING, null),
            Triple("Matemática", Category.MATH, null), Triple("Proyecto IA", Category.AI_PROJECT, 90),
        )
        val date = LocalDate.of(2027, 1, 6)
        return DayRoutine(date, List(count) { i ->
            val (title, category, minutes) = names[i % names.size]
            InstanceEntity(i + 1L, i + 1L, date, title, category, Frequency.DAILY, minutes, completedAt = if (i < done) 1L else null)
        })
    }

    private fun remoteViews(width: Int, height: Int, routine: DayRoutine): RemoteViews = runBlocking {
        GlanceRemoteViews().compose(context, DpSize(width.dp, height.dp)) {
            RoutineContent(routine, androidx.compose.ui.graphics.Color(0xFF9CC9E8))
        }.remoteViews
    }

    private fun render(name: String, width: Int, height: Int, routine: DayRoutine): List<View> {
        val views = remoteViews(width, height, routine)
        val density = context.resources.displayMetrics.density
        val (w, h) = (width * density).toInt() to (height * density).toInt()
        val root = FrameLayout(context)
        root.addView(views.apply(context, root), FrameLayout.LayoutParams(w, h))
        root.measure(View.MeasureSpec.makeMeasureSpec(w, EXACTLY), View.MeasureSpec.makeMeasureSpec(h, EXACTLY))
        root.layout(0, 0, w, h)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bitmap))
        File("build/screens").apply { mkdirs() }.resolve("widget-$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return root.descendants()
    }

    @Test
    @Config(sdk = [26, 28, 31, 33, 34, 35, 36])
    fun `cada fila muestra su propio texto en todas las versiones de Android`() {
        listOf("large" to 380, "compact" to 180).forEach { (name, height) ->
            val rows = render("$name-api${Build.VERSION.SDK_INT}", 350, height, routine(done = 1, count = 3)).taskRows()
            val english = if (name == "large") "Inglés — 40 minutos" else "Inglés · 40 min"
            assertEquals(listOf(english, "Programación", "Matemática"), rows.map { it.text })
            assertEquals(listOf(true, false, false), rows.map { it.isDone })
        }
    }

    /**
     * En un teléfono real (al parecer, un OnePlus) los textos de las casillas de Glance se
     * escribían todos en la primera fila.
     * Pasaba con las piezas armadas con `ViewStub`; desde Android 13 el resto ya no los usa.
     */
    @Test
    @Config(sdk = [33, 34, 35, 36])
    fun `el widget no depende de ViewStub`() {
        listOf(380, 180).forEach { height ->
            val methods = remoteViews(350, height, routine(done = 1, count = 3)).reflectedMethods()
            assertTrue("No se pudieron leer las acciones", "setText" in methods)
            assertFalse("Usa ViewStub: $methods", "setInflatedId" in methods || "setLayoutResource" in methods)
        }
    }

    /** Nombres de los métodos que el launcher va a llamar sobre las vistas del widget. */
    private fun RemoteViews.reflectedMethods(): Set<String> {
        val actions = RemoteViews::class.java.getDeclaredField("mActions").apply { isAccessible = true }.get(this) as? List<*>
        return actions.orEmpty().filterNotNull().mapNotNull { action ->
            generateSequence<Class<*>>(action.javaClass) { it.superclass }
                .flatMap { it.declaredFields.asSequence() }
                .firstOrNull { it.name == "mMethodName" || it.name == "methodName" }
                ?.apply { isAccessible = true }?.get(action) as? String
        }.toSet()
    }

    @Test
    fun `grande muestra todo lo pedido`() {
        val views = render("large", 350, 380, routine(done = 2))
        val texts = views.texts()
        listOf("AI JOURNEY 2027", "MI RUTINA DE HOY", "2 de 4 completadas", "50 %", "Inglés — 40 minutos", "Programación", "Matemática", "Proyecto IA — 90 minutos")
            .forEach { assertTrue("Falta $it en $texts", it in texts) }
        assertEquals(listOf(true, true, false, false), views.taskRows().map { it.isDone })
    }

    @Test
    fun `compacto muestra titulo, avance y tareas`() {
        val texts = render("compact", 350, 204, routine(done = 1)).texts()
        listOf("AI JOURNEY 2027", "25 %", "Inglés · 40 min", "Programación", "Matemática", "Proyecto IA · 90 min")
            .forEach { assertTrue("Falta $it en $texts", it in texts) }
        assertTrue("MI RUTINA DE HOY" in render("compact-title", 350, 204, routine(done = 1, count = 3)).texts())
        render("compact-3", 350, 180, routine(done = 1, count = 3))
        render("small", 170, 180, routine(done = 3, count = 3))
        render("short", 350, 110, routine(done = 0, count = 3))
    }

    @Test
    fun `el dia sin tareas se explica`() {
        assertTrue("Hoy no hay tareas programadas" in render("empty", 350, 204, DayRoutine(LocalDate.of(2027, 1, 6), emptyList())).texts())
        // Son las vistas previas del selector de widgets (res/drawable-nodpi).
        render("preview-large", 350, 336, routine(done = 2))
        render("preview-compact", 270, 190, routine(done = 1, count = 3))
        // Altura intermedia: con cuatro tareas usa el compacto para que se vean todas sin desplazar.
        assertEquals(4, render("full", 350, 300, routine(done = 4)).taskRows().size)
    }
}
