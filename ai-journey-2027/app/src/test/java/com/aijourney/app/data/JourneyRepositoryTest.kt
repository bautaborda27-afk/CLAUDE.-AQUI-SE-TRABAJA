package com.aijourney.app.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.aijourney.core.Category
import com.aijourney.core.Frequency
import com.aijourney.core.Weekdays
import java.time.DayOfWeek
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class JourneyRepositoryTest {
    // Lunes 4 de enero de 2027.
    private val clock = object : JourneyClock {
        var date: LocalDate = LocalDate.of(2027, 1, 4)
        override fun today() = date
        override fun millis() = date.toEpochDay() * 86_400_000L
    }
    private lateinit var db: JourneyDatabase
    private lateinit var repository: JourneyRepository
    private var widgetUpdates = 0

    @Before
    fun setUp() = runBlocking<Unit> {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), JourneyDatabase::class.java).build()
        repository = JourneyRepository(db, clock, onRoutineChanged = { widgetUpdates++ })
        repository.rollToToday()
    }

    @After
    fun tearDown() = db.close()

    private suspend fun today() = repository.todayRoutine.first()
    private suspend fun all() = repository.instances.first()
    private suspend fun taskNamed(title: String) = repository.tasks.first().first { it.title == title }
    private fun nextDay(days: Long = 1) { clock.date = clock.date.plusDays(days) }

    @Test
    fun `arranca con el plan cargado y ningun avance`() = runBlocking<Unit> {
        assertEquals(listOf("Inglés", "Programación", "Matemática", "Proyecto IA"), repository.tasks.first().map { it.title })
        assertEquals(24, repository.goals.first().size)
        assertEquals(listOf("Inglés", "Programación"), today().items.map { it.title })
        assertEquals(0, today().progress.completed)
        assertTrue(repository.projects.first().isEmpty())
    }

    @Test
    fun `matematica y proyecto aparecen solo cuando corresponde`() = runBlocking<Unit> {
        val seen = (0..6).associate {
            repository.rollToToday()
            val r = today()
            nextDay()
            r.date.dayOfWeek to r.items.map { i -> i.title }
        }
        assertEquals(setOf(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY), seen.filterValues { "Matemática" in it }.keys)
        assertEquals(setOf(DayOfWeek.WEDNESDAY, DayOfWeek.SATURDAY), seen.filterValues { "Proyecto IA" in it }.keys)
        assertTrue(seen.values.all { "Inglés" in it && "Programación" in it })
    }

    @Test
    fun `repetir la actualizacion del dia no duplica tareas`() = runBlocking<Unit> {
        repeat(3) { assertFalse(repository.rollToToday()) }
        assertEquals(2, all().size)
        nextDay()
        assertTrue(repository.rollToToday())
        assertFalse(repository.rollToToday())
        assertEquals(5, all().size)
    }

    @Test
    fun `al cambiar de dia empieza de cero y conserva el historial`() = runBlocking<Unit> {
        val english = today().items.first()
        repository.setCompleted(english.id, true)
        nextDay()
        repository.rollToToday()
        assertEquals(clock.date, today().date)
        assertEquals(0, today().progress.completed)
        assertTrue(all().first { it.id == english.id }.isDone)
    }

    @Test
    fun `tocar un widget que quedo en ayer lo pone al dia sin cambiar el historial`() = runBlocking<Unit> {
        val yesterday = today().items.first()
        nextDay()
        val before = widgetUpdates
        repository.setCompletedFromWidget(yesterday.id, true)
        assertFalse(all().first { it.id == yesterday.id }.isDone)
        assertEquals(clock.date, today().date)
        assertEquals(before + 1, widgetUpdates)
        repository.setCompletedFromWidget(today().items.first().id, true)
        assertEquals(1, today().progress.completed)
    }

    @Test
    fun `si no se abre la app varios dias se generan todos los que faltan`() = runBlocking<Unit> {
        nextDay(5)
        repository.rollToToday()
        assertEquals(6, all().count { it.title == "Inglés" })
        assertTrue(all().none { it.date > clock.date })
    }

    @Test
    fun `marcar y desmarcar es idempotente y avisa al widget`() = runBlocking<Unit> {
        val id = today().items.first().id
        val before = widgetUpdates
        repository.setCompleted(id, true)
        val at = today().items.first().completedAt
        clock.date = clock.date // misma fecha
        repository.setCompleted(id, true)
        assertEquals(at, today().items.first().completedAt)
        repository.setCompleted(id, false)
        assertFalse(today().items.first().isDone)
        assertEquals(before + 3, widgetUpdates)
    }

    @Test
    fun `una instancia inexistente no rompe nada`() = runBlocking<Unit> {
        repository.setCompleted(999_999, true)
        assertEquals(0, today().progress.completed)
    }

    @Test
    fun `editar una tarea no cambia los dias anteriores`() = runBlocking<Unit> {
        repository.setCompleted(today().items.first().id, true)
        nextDay()
        repository.rollToToday()
        repository.updateTask(taskNamed("Inglés").copy(title = "Inglés avanzado", estimatedMinutes = 60))
        val history = all().filter { it.taskId == 1L }
        assertEquals(listOf("Inglés", "Inglés avanzado"), history.map { it.title })
        assertEquals(listOf(40, 60), history.map { it.estimatedMinutes })
    }

    @Test
    fun `cambiar los dias saca la tarea de hoy si ya no corresponde`() = runBlocking<Unit> {
        val tuesdayOnly = taskNamed("Programación").copy(
            frequency = Frequency.WEEKLY,
            weekdayMask = Weekdays.toMask(setOf(DayOfWeek.TUESDAY)),
        )
        repository.updateTask(tuesdayOnly)
        assertEquals(listOf("Inglés"), today().items.map { it.title })
        repository.updateTask(taskNamed("Programación").copy(frequency = Frequency.DAILY))
        assertEquals(listOf("Inglés", "Programación"), today().items.map { it.title })
    }

    @Test
    fun `una tarea unica atrasada queda disponible y se puede reprogramar`() = runBlocking<Unit> {
        repository.addTask(TaskEntity(title = "Leer requisitos", category = Category.UNIVERSITIES, frequency = Frequency.ONCE, startDate = clock.date))
        assertEquals(3, today().items.size)
        nextDay(2)
        repository.rollToToday()
        val overdue = all().filter { it.title == "Leer requisitos" }
        assertEquals(listOf(LocalDate.of(2027, 1, 4)), overdue.map { it.date })
        repository.updateTask(taskNamed("Leer requisitos").copy(startDate = clock.date))
        assertEquals(listOf(clock.date), all().filter { it.title == "Leer requisitos" }.map { it.date })
    }

    @Test
    fun `una tarea futura no existe hasta su dia`() = runBlocking<Unit> {
        repository.addTask(TaskEntity(title = "Examen", category = Category.ENGLISH, frequency = Frequency.ONCE, startDate = clock.date.plusDays(1)))
        assertTrue(all().none { it.title == "Examen" })
        nextDay()
        repository.rollToToday()
        assertTrue(today().items.any { it.title == "Examen" })
    }

    @Test
    fun `eliminar conserva o borra el historial segun se elija`() = runBlocking<Unit> {
        repository.setCompleted(today().items.first().id, true)
        nextDay()
        repository.rollToToday()
        repository.deleteTask(taskNamed("Inglés").id, keepHistory = true)
        assertEquals(listOf(LocalDate.of(2027, 1, 4)), all().filter { it.title == "Inglés" }.map { it.date })
        repository.deleteTask(taskNamed("Programación").id, keepHistory = false)
        assertTrue(all().none { it.title == "Programación" })
    }

    @Test
    fun `el tiempo real reemplaza al estimado y se descarta al desmarcar`() = runBlocking<Unit> {
        val id = today().items.first().id
        repository.setCompleted(id, true)
        assertEquals(40, today().items.first().minutes)
        repository.setInstanceDetails(id, 55, "Unidad 3")
        assertEquals(55, today().items.first().minutes)
        repository.setCompleted(id, false)
        assertEquals(40, today().items.first().minutes)
        assertEquals("Unidad 3", today().items.first().note)
    }

    @Test
    fun `la copia de seguridad restaura todo`() = runBlocking<Unit> {
        repository.setCompleted(today().items.first().id, true)
        repository.saveRecord(RecordEntity(type = RecordType.DEADLINE, title = "Entrega", date = LocalDate.of(2027, 11, 1), url = "https://example.com"))
        repository.saveProject(ProjectEntity(name = "Clasificador", status = ProjectStatus.IN_PROGRESS))
        repository.saveProjectLog(ProjectLogEntity(projectId = 1, date = clock.date, text = "Primer modelo"))
        val json = repository.exportBackup()
        val before = listOf(repository.tasks.first(), all(), repository.goals.first(), repository.records.first(), repository.projects.first(), repository.projectLogs.first())

        repository.reset()
        assertEquals(0, today().progress.completed)
        assertTrue(repository.projects.first().isEmpty())

        repository.importBackup(json)
        assertEquals(before, listOf(repository.tasks.first(), all(), repository.goals.first(), repository.records.first(), repository.projects.first(), repository.projectLogs.first()))
        assertEquals(1, today().progress.completed)
    }

    @Test
    fun `una copia invalida no toca los datos`() {
        val before = runBlocking { all() }
        listOf("", "hola", "{}", """{"format":"ai-journey-2027","version":1,"tasks":[{"id":1}]}""").forEach { bad ->
            assertThrows(InvalidBackupException::class.java) { runBlocking { repository.importBackup(bad) } }
        }
        assertEquals(before, runBlocking { all() })
    }
}
