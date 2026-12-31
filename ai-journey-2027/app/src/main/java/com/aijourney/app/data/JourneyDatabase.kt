package com.aijourney.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Update
import androidx.room.Upsert
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

class Converters {
    @TypeConverter fun fromDate(date: LocalDate?): Long? = date?.toEpochDay()
    @TypeConverter fun toDate(day: Long?): LocalDate? = day?.let(LocalDate::ofEpochDay)
}

@Dao
interface JourneyDao {
    // Tareas
    @Query("SELECT * FROM tasks ORDER BY sortOrder, id") fun tasks(): Flow<List<TaskEntity>>
    @Query("SELECT * FROM tasks ORDER BY sortOrder, id") suspend fun tasksNow(): List<TaskEntity>
    @Query("SELECT * FROM tasks WHERE id = :id") suspend fun task(id: Long): TaskEntity?
    @Query("SELECT COALESCE(MAX(sortOrder), 0) + 1 FROM tasks") suspend fun nextTaskOrder(): Int
    @Insert suspend fun insertTask(task: TaskEntity): Long
    @Update suspend fun updateTask(task: TaskEntity)
    @Query("DELETE FROM tasks WHERE id = :id") suspend fun deleteTask(id: Long)

    // Instancias
    @Query("SELECT * FROM task_instances ORDER BY date, sortOrder, id") fun instances(): Flow<List<InstanceEntity>>
    @Query("SELECT * FROM task_instances ORDER BY date, sortOrder, id") suspend fun instancesNow(): List<InstanceEntity>
    @Query("SELECT * FROM task_instances WHERE date = :date ORDER BY sortOrder, id")
    fun instancesOn(date: LocalDate): Flow<List<InstanceEntity>>
    @Query("SELECT * FROM task_instances WHERE taskId = :taskId") suspend fun instancesOf(taskId: Long): List<InstanceEntity>
    @Query("SELECT date FROM task_instances WHERE id = :id") suspend fun instanceDate(id: Long): LocalDate?
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertInstances(list: List<InstanceEntity>): List<Long>
    @Update suspend fun updateInstance(instance: InstanceEntity)
    @Query("DELETE FROM task_instances WHERE id = :id") suspend fun deleteInstance(id: Long)
    @Query("DELETE FROM task_instances WHERE taskId = :taskId") suspend fun deleteInstancesOf(taskId: Long)
    @Query("UPDATE task_instances SET completedAt = :at WHERE id = :id AND completedAt IS NULL")
    suspend fun complete(id: Long, at: Long): Int
    @Query("UPDATE task_instances SET completedAt = NULL, spentMinutes = NULL WHERE id = :id AND completedAt IS NOT NULL")
    suspend fun reopen(id: Long): Int
    @Query("UPDATE task_instances SET spentMinutes = :minutes, note = :note WHERE id = :id")
    suspend fun setDetails(id: Long, minutes: Int?, note: String)

    // Objetivos
    @Query("SELECT * FROM goals ORDER BY sortOrder, id") fun goals(): Flow<List<GoalEntity>>
    @Query("SELECT * FROM goals ORDER BY sortOrder, id") suspend fun goalsNow(): List<GoalEntity>
    @Query("SELECT COALESCE(MAX(sortOrder), 0) + 1 FROM goals") suspend fun nextGoalOrder(): Int
    @Upsert suspend fun saveGoal(goal: GoalEntity)
    @Delete suspend fun deleteGoal(goal: GoalEntity)

    // Registros
    @Query("SELECT * FROM records ORDER BY date IS NULL, date, id") fun records(): Flow<List<RecordEntity>>
    @Query("SELECT * FROM records ORDER BY id") suspend fun recordsNow(): List<RecordEntity>
    @Upsert suspend fun saveRecord(record: RecordEntity)
    @Delete suspend fun deleteRecord(record: RecordEntity)

    // Proyectos
    @Query("SELECT * FROM projects ORDER BY id DESC") fun projects(): Flow<List<ProjectEntity>>
    @Query("SELECT * FROM projects ORDER BY id") suspend fun projectsNow(): List<ProjectEntity>
    @Upsert suspend fun saveProject(project: ProjectEntity): Long
    @Query("DELETE FROM projects WHERE id = :id") suspend fun deleteProject(id: Long)
    @Query("SELECT * FROM project_logs ORDER BY date DESC, id DESC") fun projectLogs(): Flow<List<ProjectLogEntity>>
    @Query("SELECT * FROM project_logs ORDER BY id") suspend fun projectLogsNow(): List<ProjectLogEntity>
    @Upsert suspend fun saveProjectLog(log: ProjectLogEntity)
    @Delete suspend fun deleteProjectLog(log: ProjectLogEntity)
    @Query("DELETE FROM project_logs WHERE projectId = :id") suspend fun deleteLogsOf(id: Long)

    // Estado interno
    @Query("SELECT value FROM meta WHERE `key` = :key") suspend fun meta(key: String): String?
    @Upsert suspend fun setMeta(meta: MetaEntity)
}

@Database(
    entities = [
        TaskEntity::class,
        InstanceEntity::class,
        GoalEntity::class,
        RecordEntity::class,
        ProjectEntity::class,
        ProjectLogEntity::class,
        MetaEntity::class,
    ],
    version = 1,
)
@TypeConverters(Converters::class)
abstract class JourneyDatabase : RoomDatabase() {
    abstract fun dao(): JourneyDao

    companion object {
        fun open(context: Context): JourneyDatabase =
            Room.databaseBuilder(context.applicationContext, JourneyDatabase::class.java, "journey.db").build()
    }
}
