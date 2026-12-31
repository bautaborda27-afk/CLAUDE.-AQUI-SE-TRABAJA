package com.aijourney.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.aijourney.core.Category
import com.aijourney.core.Entry
import com.aijourney.core.Frequency
import com.aijourney.core.Schedule
import com.aijourney.core.Weekdays
import java.time.LocalDate

/** La definición de una tarea y su frecuencia. */
@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: Category,
    val frequency: Frequency,
    val startDate: LocalDate,
    val weekdayMask: Int = 0,
    val dayOfMonth: Int = 1,
    val estimatedMinutes: Int? = null,
    val notes: String = "",
    val sortOrder: Int = 0,
    /** Último día para el que ya se crearon instancias. */
    val generatedThrough: LocalDate? = null,
    val createdAt: Long = 0,
) {
    fun schedule(): Schedule = Schedule(
        frequency = frequency,
        startDate = startDate,
        weekdays = Weekdays.fromMask(weekdayMask).ifEmpty { setOf(startDate.dayOfWeek) },
        dayOfMonth = dayOfMonth.coerceIn(1, 31),
    )
}

/**
 * Una tarea en un día concreto. Guarda su propia copia del título, la categoría y la
 * duración: editar o eliminar la tarea no cambia el historial.
 */
@Entity(
    tableName = "task_instances",
    indices = [Index(value = ["taskId", "date"], unique = true), Index("date")],
)
data class InstanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    val date: LocalDate,
    val title: String,
    val category: Category,
    val frequency: Frequency,
    val estimatedMinutes: Int?,
    /** Minutos reales, si se corrigió la estimación a mano. */
    val spentMinutes: Int? = null,
    val completedAt: Long? = null,
    val note: String = "",
    val sortOrder: Int = 0,
) {
    val isDone: Boolean get() = completedAt != null
    val minutes: Int? get() = spentMinutes ?: estimatedMinutes

    fun toEntry() = Entry(date, category, isDone, minutes)
}

@Entity(tableName = "goals")
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: Category,
    val title: String,
    val achievedAt: Long? = null,
    val sortOrder: Int = 0,
)

enum class RecordType(val category: Category) {
    COURSE(Category.ACADEMIC),
    CERTIFICATE(Category.ACADEMIC),
    ACHIEVEMENT(Category.ACADEMIC),
    UNIVERSITY(Category.UNIVERSITIES),
    SCHOLARSHIP(Category.UNIVERSITIES),
    DEADLINE(Category.UNIVERSITIES),
}

/** Cursos, certificados, logros, universidades, becas y fechas importantes. */
@Entity(tableName = "records")
data class RecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: RecordType,
    val title: String,
    val detail: String = "",
    val date: LocalDate? = null,
    val url: String = "",
)

enum class ProjectStatus { IDEA, IN_PROGRESS, PUBLISHED }

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val githubUrl: String = "",
    val status: ProjectStatus = ProjectStatus.IDEA,
    val createdAt: Long = 0,
)

@Entity(tableName = "project_logs", indices = [Index("projectId")])
data class ProjectLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val date: LocalDate,
    val text: String,
)

@Entity(tableName = "meta")
data class MetaEntity(@PrimaryKey val key: String, val value: String)
