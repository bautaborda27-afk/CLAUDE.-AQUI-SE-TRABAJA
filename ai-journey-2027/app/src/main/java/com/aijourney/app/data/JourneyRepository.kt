package com.aijourney.app.data

import androidx.room.withTransaction
import com.aijourney.core.Frequency
import com.aijourney.core.Progress
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

interface JourneyClock {
    fun today(): LocalDate
    fun millis(): Long

    /** Lee la zona horaria en cada llamada, así un cambio de zona se refleja enseguida. */
    object System : JourneyClock {
        override fun today(): LocalDate = LocalDate.now()
        override fun millis(): Long = java.lang.System.currentTimeMillis()
    }
}

/** Lo que muestra la rutina de un día, tanto en la app como en el widget. */
data class DayRoutine(val date: LocalDate, val items: List<InstanceEntity>) {
    val progress: Progress get() = Progress(items.count { it.isDone }, items.size)
}

/**
 * Único punto de lectura y escritura. La app y el widget usan la misma instancia y la
 * misma base, por eso nunca hay dos versiones del estado de una tarea.
 */
class JourneyRepository(
    private val db: JourneyDatabase,
    private val clock: JourneyClock = JourneyClock.System,
    /** Se llama después de cada cambio que se ve en el widget. */
    private val onRoutineChanged: suspend () -> Unit = {},
) {
    private val dao = db.dao()
    private val _today = MutableStateFlow(clock.today())

    val today: StateFlow<LocalDate> = _today.asStateFlow()
    val tasks: Flow<List<TaskEntity>> = dao.tasks()
    val instances: Flow<List<InstanceEntity>> = dao.instances()
    val goals: Flow<List<GoalEntity>> = dao.goals()
    val records: Flow<List<RecordEntity>> = dao.records()
    val projects: Flow<List<ProjectEntity>> = dao.projects()
    val projectLogs: Flow<List<ProjectLogEntity>> = dao.projectLogs()

    @OptIn(ExperimentalCoroutinesApi::class)
    val todayRoutine: Flow<DayRoutine> = today
        .flatMapLatest { date -> dao.instancesOn(date).map { DayRoutine(date, it) } }
        .distinctUntilChanged()

    /**
     * Pone todo al día: carga el contenido inicial la primera vez y crea las instancias
     * que falten hasta hoy. Se puede llamar cuantas veces haga falta.
     *
     * @return true si cambió el día o se crearon tareas nuevas.
     */
    suspend fun rollToToday(): Boolean {
        val date = clock.today()
        val created = db.withTransaction {
            if (dao.meta(SEEDED) == null) {
                InitialContent.tasks(date, clock.millis()).forEach { dao.insertTask(it) }
                InitialContent.goals().forEach { dao.saveGoal(it) }
                dao.setMeta(MetaEntity(SEEDED, "1"))
            }
            // count y no any: hay que generar las instancias de todas las tareas.
            dao.tasksNow().count { generate(it, date) } > 0
        }
        val dayChanged = _today.value != date
        // Las instancias ya existen cuando cambia la fecha: nadie ve un día vacío.
        _today.value = date
        return created || dayChanged
    }

    /** Crea las instancias pendientes de generar, hasta [date]. Requiere una transacción abierta. */
    private suspend fun generate(task: TaskEntity, date: LocalDate): Boolean {
        val dates = task.schedule().datesToGenerate(task.generatedThrough, date)
        if (dates.isNotEmpty()) dao.insertInstances(dates.map { task.instanceOn(it) })
        if (task.generatedThrough == null || task.generatedThrough < date) {
            dao.updateTask(task.copy(generatedThrough = date))
        }
        return dates.isNotEmpty()
    }

    private fun TaskEntity.instanceOn(date: LocalDate) = InstanceEntity(
        taskId = id,
        date = date,
        title = title,
        category = category,
        frequency = frequency,
        estimatedMinutes = estimatedMinutes,
        sortOrder = sortOrder,
    )

    /** Idempotente: marcar algo ya marcado no cambia nada. */
    suspend fun setCompleted(instanceId: Long, completed: Boolean) {
        if (completed) dao.complete(instanceId, clock.millis()) else dao.reopen(instanceId)
        onRoutineChanged()
    }

    /**
     * Para el widget. Si el teléfono demoró el cambio de día y todavía muestra ayer, tocar
     * una casilla no modifica el historial: solo lo pone al día.
     */
    suspend fun setCompletedFromWidget(instanceId: Long, completed: Boolean) {
        rollToToday()
        if (dao.instanceDate(instanceId) == today.value) setCompleted(instanceId, completed) else onRoutineChanged()
    }

    suspend fun setInstanceDetails(instanceId: Long, spentMinutes: Int?, note: String) {
        dao.setDetails(instanceId, spentMinutes, note.trim())
        onRoutineChanged()
    }

    suspend fun task(id: Long): TaskEntity? = dao.task(id)

    suspend fun addTask(task: TaskEntity) {
        val date = clock.today()
        db.withTransaction {
            val new = task.copy(
                id = 0,
                sortOrder = dao.nextTaskOrder(),
                generatedThrough = null,
                createdAt = clock.millis(),
            )
            generate(new.copy(id = dao.insertTask(new)), date)
        }
        onRoutineChanged()
    }

    /**
     * Guarda los cambios de una tarea existente. Se aplican de hoy en adelante; los días
     * anteriores quedan como estaban.
     */
    suspend fun updateTask(task: TaskEntity) {
        val date = clock.today()
        db.withTransaction {
            val old = dao.task(task.id) ?: return@withTransaction
            generate(old, date)
            val schedule = task.schedule()
            for (instance in dao.instancesOf(task.id)) {
                val current = instance.date >= date || (old.frequency == Frequency.ONCE && !instance.isDone)
                when {
                    !current -> Unit
                    instance.isDone || schedule.occursOn(instance.date) -> dao.updateInstance(
                        instance.copy(
                            title = task.title,
                            category = task.category,
                            frequency = task.frequency,
                            estimatedMinutes = task.estimatedMinutes,
                        ),
                    )
                    else -> dao.deleteInstance(instance.id)
                }
            }
            val generatedThrough = if (task.frequency == Frequency.ONCE) null else date.minusDays(1)
            val updated = task.copy(sortOrder = old.sortOrder, createdAt = old.createdAt, generatedThrough = generatedThrough)
            dao.updateTask(updated)
            generate(updated, date)
        }
        onRoutineChanged()
    }

    /** Elimina la tarea. Con [keepHistory] lo ya ocurrido sigue contando en las estadísticas. */
    suspend fun deleteTask(id: Long, keepHistory: Boolean) {
        val date = clock.today()
        db.withTransaction {
            if (keepHistory) {
                dao.instancesOf(id)
                    .filter { !it.isDone && (it.date >= date || it.frequency == Frequency.ONCE) }
                    .forEach { dao.deleteInstance(it.id) }
            } else {
                dao.deleteInstancesOf(id)
            }
            dao.deleteTask(id)
        }
        onRoutineChanged()
    }

    suspend fun saveGoal(goal: GoalEntity) = dao.saveGoal(
        if (goal.id == 0L) goal.copy(sortOrder = dao.nextGoalOrder()) else goal,
    )
    suspend fun setGoalAchieved(goal: GoalEntity, achieved: Boolean) =
        dao.saveGoal(goal.copy(achievedAt = if (achieved) clock.millis() else null))
    suspend fun deleteGoal(goal: GoalEntity) = dao.deleteGoal(goal)

    suspend fun saveRecord(record: RecordEntity) = dao.saveRecord(record)
    suspend fun deleteRecord(record: RecordEntity) = dao.deleteRecord(record)

    suspend fun saveProject(project: ProjectEntity) {
        dao.saveProject(if (project.id == 0L) project.copy(createdAt = clock.millis()) else project)
    }
    suspend fun deleteProject(id: Long) = db.withTransaction {
        dao.deleteLogsOf(id)
        dao.deleteProject(id)
    }
    suspend fun saveProjectLog(log: ProjectLogEntity) = dao.saveProjectLog(log)
    suspend fun deleteProjectLog(log: ProjectLogEntity) = dao.deleteProjectLog(log)

    suspend fun exportBackup(): String = db.withTransaction {
        Backup(
            tasks = dao.tasksNow(),
            instances = dao.instancesNow(),
            goals = dao.goalsNow(),
            records = dao.recordsNow(),
            projects = dao.projectsNow(),
            projectLogs = dao.projectLogsNow(),
        ).toJson()
    }

    /** Reemplaza todos los datos por los de la copia. Si la copia no es válida no cambia nada. */
    suspend fun importBackup(json: String) {
        val backup = Backup.fromJson(json)
        db.withTransaction {
            clear()
            backup.tasks.forEach { dao.insertTask(it) }
            dao.insertInstances(backup.instances)
            backup.goals.forEach { dao.saveGoal(it) }
            backup.records.forEach { dao.saveRecord(it) }
            backup.projects.forEach { dao.saveProject(it) }
            backup.projectLogs.forEach { dao.saveProjectLog(it) }
            dao.setMeta(MetaEntity(SEEDED, "1"))
        }
        rollToToday()
        onRoutineChanged()
    }

    /** Vuelve al estado inicial: la rutina del plan y ningún avance. */
    suspend fun reset() {
        db.withTransaction { clear() }
        rollToToday()
        onRoutineChanged()
    }

    private fun clear() {
        val sql = db.openHelper.writableDatabase
        TABLES.forEach { sql.execSQL("DELETE FROM $it") }
    }

    private companion object {
        const val SEEDED = "seeded"
        val TABLES = listOf("tasks", "task_instances", "goals", "records", "projects", "project_logs", "meta")
    }
}
