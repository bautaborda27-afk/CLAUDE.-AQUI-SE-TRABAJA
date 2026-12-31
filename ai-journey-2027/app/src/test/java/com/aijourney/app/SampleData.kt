package com.aijourney.app

import com.aijourney.app.data.Backup
import com.aijourney.app.data.InitialContent
import com.aijourney.app.data.InstanceEntity
import com.aijourney.app.data.ProjectEntity
import com.aijourney.app.data.ProjectLogEntity
import com.aijourney.app.data.ProjectStatus
import com.aijourney.app.data.RecordEntity
import com.aijourney.app.data.RecordType
import java.time.LocalDate
import kotlin.random.Random

/** Historial ficticio para ver las pantallas con contenido. Solo existe en las pruebas. */
object SampleData {
    fun backup(today: LocalDate = LocalDate.now(), days: Long = 75): Backup {
        val random = Random(7)
        val start = today.minusDays(days)
        val tasks = InitialContent.tasks(start, 0).mapIndexed { i, t -> t.copy(id = i + 1L, generatedThrough = today) }
        val instances = tasks.flatMap { task ->
            task.schedule().occurrences(start, today).map { date ->
                val done = if (date == today) task.id == 1L else random.nextFloat() < 0.55f + 0.4f * (days - (today.toEpochDay() - date.toEpochDay())) / days
                InstanceEntity(
                    taskId = task.id, date = date, title = task.title, category = task.category, frequency = task.frequency,
                    estimatedMinutes = task.estimatedMinutes ?: 30.takeIf { task.id == 2L }, sortOrder = task.sortOrder,
                    completedAt = if (done) date.toEpochDay() * 86_400_000 else null,
                )
            }
        }.sortedBy { it.date }.mapIndexed { i, it -> it.copy(id = i + 1L) }
        return Backup(
            tasks = tasks,
            instances = instances,
            goals = InitialContent.goals().mapIndexed { i, g -> g.copy(id = i + 1L, achievedAt = if (i % 6 == 1) 1L else null) },
            records = listOf(
                RecordEntity(1, RecordType.UNIVERSITY, "Universidad de ejemplo", "Pide examen de inglés y dos cartas de recomendación", null, "https://example.edu"),
                RecordEntity(2, RecordType.DEADLINE, "Cierre de inscripción temprana", "", today.plusDays(200)),
            ),
            projects = listOf(ProjectEntity(1, "Clasificador de imágenes", "Reconoce residuos reciclables con una red pequeña.", "github.com/ejemplo/repo", ProjectStatus.IN_PROGRESS)),
            projectLogs = listOf(ProjectLogEntity(1, 1, today.minusDays(3), "Armé el conjunto de datos y entrené el primer modelo.")),
        )
    }
}
