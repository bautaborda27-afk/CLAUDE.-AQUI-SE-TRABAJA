package com.aijourney.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.aijourney.app.MainActivity
import com.aijourney.app.SampleData
import com.aijourney.app.data.JourneyRepository
import com.aijourney.app.journey
import com.aijourney.core.Percent
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Abre cada sección, hace lo principal de cada una y deja una imagen en build/screens. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w392dp-h850dp-xhdpi")
class ScreensTest {
    @get:Rule
    val ui = createAndroidComposeRule<MainActivity>()

    private fun waitForText(text: String) = ui.waitUntil(10_000) { ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    private fun shot(name: String) {
        ui.waitForIdle()
        ui.runOnUiThread {
            val view = ui.activity.window.decorView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            File("build/screens").apply { mkdirs() }.resolve("$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    /**
     * Espera sin bloquear el hilo principal: Room vuelve a él para seguir una transacción
     * que empezó ahí, y con runBlocking quedarían esperándose.
     */
    private fun <T> await(block: suspend (JourneyRepository) -> T): T {
        val repository = ui.activity.journey.repository
        val result = CoroutineScope(Dispatchers.IO).async { block(repository) }
        ui.waitUntil(20_000) { result.isCompleted }
        return runBlocking { result.await() }
    }

    private fun loadSample() = await { it.importBackup(SampleData.backup().toJson()) }

    @Test
    fun `la primera vez muestra la rutina sin avances y se puede marcar`() {
        waitForText("Pendientes")
        shot("home-first-day")
        ui.onAllNodesWithText("0 %", useUnmergedTree = true).assertCountEquals(3)
        ui.onNode(hasContentDescription("Inglés") and isToggleable()).assertIsOff().performClick()
        waitForText("Completadas · 1")
        ui.onNode(hasContentDescription("Inglés") and isToggleable()).assertIsOn()
        assertEquals(1, await { it.todayRoutine.first().progress.completed })
    }

    @Test
    fun `inicio con historial`() {
        loadSample()
        waitForText("Completadas · 1")
        shot("home")
        ui.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Todo"))
        shot("home-calendar")
    }

    @Test
    fun `se crea una tarea nueva desde mi rutina`() {
        waitForText("Pendientes")
        ui.onNodeWithText("Mi rutina").performClick()
        waitForText("Todas las tareas")
        shot("routine")
        ui.onNodeWithText("Nueva tarea").performClick()
        waitForText("Qué vas a hacer")
        ui.onNodeWithText("Crear tarea").performClick()
        ui.onNodeWithText("Escribí un nombre para la tarea").assertExists()
        ui.onNodeWithText("Qué vas a hacer").performTextInput("Repasar vocabulario")
        ui.onNodeWithText("Semanal").performClick()
        ui.onNodeWithContentDescription("Lunes").performClick()
        shot("editor")
        ui.onNodeWithText("Diaria").performClick()
        ui.onNodeWithText("Crear tarea").performClick()
        waitForText("Todas las tareas")
        await { it.tasks.first { list -> list.size == 5 } }
        // Es diaria: aparece hoy mismo y en la lista completa.
        waitForText("Repasar vocabulario")
        ui.onNodeWithText("Todas las tareas").performClick()
        waitForText("Sin duración")
        waitForText("Repasar vocabulario")
        shot("routine-all")
    }

    @Test
    fun `objetivos por categoria`() {
        loadSample()
        ui.onNodeWithText("Objetivos").performClick()
        waitForText("objetivos logrados")
        shot("goals")
        ui.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Universidades y becas"))
        ui.onNodeWithText("Universidades y becas").performClick()
        waitForText("Investigar requisitos de admisión")
        shot("category")
        ui.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Agregar fecha"))
        shot("category-records")
    }

    @Test
    fun `estadisticas e historial`() {
        loadSample()
        ui.onNodeWithText("Estadísticas").performClick()
        waitForText("Evolución")
        // Mismo porcentaje que Inicio y el widget: 1 de 3 (o 1 de 2 si hoy no toca otra tarea).
        val day = await { it.todayRoutine.first().progress }
        ui.onNodeWithText("${Percent.whole(day.ratio)} %").assertExists()
        shot("stats-day")
        ui.onNodeWithText("Semanal").performClick()
        waitForText("Esta semana")
        shot("stats-week")
        ui.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Ver todo el historial"))
        shot("stats-time")
        ui.onNodeWithText("Ver todo el historial").performClick()
        ui.onNodeWithContentDescription("Volver").assertIsDisplayed()
        shot("history")
    }

    @Test
    fun `proyectos y configuracion`() {
        waitForText("Pendientes")
        ui.onNodeWithText("Proyectos").performClick()
        waitForText("Todavía no hay proyectos")
        shot("projects-empty")
        loadSample()
        waitForText("Clasificador de imágenes")
        ui.onNodeWithText("Clasificador de imágenes").performClick()
        waitForText("Documentar avance")
        shot("project")
        ui.onNodeWithContentDescription("Volver").performClick()
        ui.onNodeWithText("Inicio").performClick()
        ui.onNodeWithContentDescription("Configuración").performClick()
        waitForText("Color de acento")
        shot("settings")
        ui.onAllNodesWithText("Ámbar").onFirst().performClick()
        shot("settings-amber")
    }
}
