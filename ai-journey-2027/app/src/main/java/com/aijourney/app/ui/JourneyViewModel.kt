package com.aijourney.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aijourney.app.data.Accent
import com.aijourney.app.data.GoalEntity
import com.aijourney.app.data.InstanceEntity
import com.aijourney.app.data.InvalidBackupException
import com.aijourney.app.data.ProjectEntity
import com.aijourney.app.data.ProjectLogEntity
import com.aijourney.app.data.RecordEntity
import com.aijourney.app.data.TaskEntity
import com.aijourney.app.journey
import com.aijourney.app.widget.JourneyWidgets
import com.aijourney.core.DateRange
import com.aijourney.core.Entry
import com.aijourney.core.Frequency
import com.aijourney.core.Periods
import com.aijourney.core.Progress
import com.aijourney.core.ProgressCalculator
import com.aijourney.core.Streak
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Foto completa de la rutina. Todas las pantallas calculan desde acá. */
data class RoutineSnapshot(
    val today: LocalDate,
    val tasks: List<TaskEntity>,
    val instances: List<InstanceEntity>,
) {
    val byDate: Map<LocalDate, List<InstanceEntity>> = instances.groupBy { it.date }
    val entries: List<Entry> = instances.map { it.toEntry() }

    private val todayItems = byDate[today].orEmpty()
    val pending: List<InstanceEntity> = todayItems.filter { !it.isDone }
    val done: List<InstanceEntity> = todayItems.filter { it.isDone }
    val day: Progress = Progress(done.size, todayItems.size)

    /** Tareas únicas que quedaron sin hacer: siguen a la vista hasta completarlas o eliminarlas. */
    val overdue: List<InstanceEntity> = instances.filter { it.frequency == Frequency.ONCE && !it.isDone && it.date < today }

    private val schedules = tasks.map { it.schedule() }
    val planRange: DateRange = Periods.plan(today, instances.firstOrNull()?.date)
    val week: Progress = ProgressCalculator.planned(entries, schedules, Periods.week(today), today)
    val plan: Progress = ProgressCalculator.planned(entries, schedules, planRange, today)
    val streak: Streak = ProgressCalculator.streak(entries, today)
}

class JourneyViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application.journey
    private val repository = app.repository

    val accent: StateFlow<Accent> = app.settings.accent

    val routine: StateFlow<RoutineSnapshot?> =
        combine(repository.today, repository.tasks, repository.instances, ::RoutineSnapshot)
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val goals = repository.goals.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val records = repository.records.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val projects = repository.projects.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val projectLogs = repository.projectLogs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Las escrituras usan el alcance de la app: terminan aunque se cierre la pantalla.
    private fun write(block: suspend () -> Unit) {
        app.scope.launch { block() }
    }

    fun setCompleted(item: InstanceEntity, completed: Boolean) = write { repository.setCompleted(item.id, completed) }
    fun saveDetails(item: InstanceEntity, minutes: Int?, note: String) = write { repository.setInstanceDetails(item.id, minutes, note) }
    fun saveTask(task: TaskEntity) = write { if (task.id == 0L) repository.addTask(task) else repository.updateTask(task) }
    fun deleteTask(id: Long, keepHistory: Boolean) = write { repository.deleteTask(id, keepHistory) }
    suspend fun task(id: Long): TaskEntity? = repository.task(id)

    fun saveGoal(goal: GoalEntity) = write { repository.saveGoal(goal) }
    fun setGoalAchieved(goal: GoalEntity, achieved: Boolean) = write { repository.setGoalAchieved(goal, achieved) }
    fun deleteGoal(goal: GoalEntity) = write { repository.deleteGoal(goal) }
    fun saveRecord(record: RecordEntity) = write { repository.saveRecord(record) }
    fun deleteRecord(record: RecordEntity) = write { repository.deleteRecord(record) }
    fun saveProject(project: ProjectEntity) = write { repository.saveProject(project) }
    fun deleteProject(id: Long) = write { repository.deleteProject(id) }
    fun saveProjectLog(log: ProjectLogEntity) = write { repository.saveProjectLog(log) }
    fun deleteProjectLog(log: ProjectLogEntity) = write { repository.deleteProjectLog(log) }

    fun setAccent(accent: Accent) {
        app.settings.setAccent(accent)
        write { JourneyWidgets.refresh(app) }
    }

    fun requestWidget(large: Boolean): Boolean = JourneyWidgets.requestPin(app, large)

    fun reset() = write { repository.reset() }

    /** Devuelve el mensaje para mostrar. */
    suspend fun exportTo(uri: android.net.Uri): String = withContext(Dispatchers.IO) {
        try {
            val json = repository.exportBackup()
            val stream = app.contentResolver.openOutputStream(uri, "wt") ?: throw IOException()
            stream.bufferedWriter().use { it.write(json) }
            "Copia guardada"
        } catch (_: IOException) {
            "No se pudo escribir el archivo. Probá con otra carpeta."
        }
    }

    suspend fun importFrom(uri: android.net.Uri): String = withContext(Dispatchers.IO) {
        try {
            val stream = app.contentResolver.openInputStream(uri) ?: throw IOException()
            repository.importBackup(stream.bufferedReader().use { it.readText() })
            "Copia restaurada"
        } catch (_: IOException) {
            "No se pudo leer el archivo."
        } catch (_: InvalidBackupException) {
            "Ese archivo no es una copia de AI Journey. Tus datos no cambiaron."
        }
    }
}
