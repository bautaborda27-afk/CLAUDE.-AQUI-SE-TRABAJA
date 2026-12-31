package com.aijourney.app.data

import com.aijourney.core.Category
import com.aijourney.core.Frequency
import com.aijourney.core.Weekdays
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Rutina y objetivos con los que arranca la app. No incluye ningún avance: todo empieza
 * en cero. Programación y Matemática no traen duración porque el plan original no la
 * define; se carga desde el editor de la tarea.
 */
object InitialContent {

    fun tasks(today: LocalDate, now: Long): List<TaskEntity> = listOf(
        TaskEntity(
            title = "Inglés",
            category = Category.ENGLISH,
            frequency = Frequency.DAILY,
            startDate = today,
            estimatedMinutes = 40,
        ),
        TaskEntity(
            title = "Programación",
            category = Category.PROGRAMMING,
            frequency = Frequency.DAILY,
            startDate = today,
        ),
        TaskEntity(
            title = "Matemática",
            category = Category.MATH,
            frequency = Frequency.WEEKLY,
            startDate = today,
            weekdayMask = Weekdays.toMask(setOf(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY)),
        ),
        // 3 horas semanales repartidas en dos sesiones de 90 minutos.
        TaskEntity(
            title = "Proyecto IA",
            category = Category.AI_PROJECT,
            frequency = Frequency.WEEKLY,
            startDate = today,
            weekdayMask = Weekdays.toMask(setOf(DayOfWeek.WEDNESDAY, DayOfWeek.SATURDAY)),
            estimatedMinutes = 90,
        ),
    ).mapIndexed { index, task -> task.copy(sortOrder = index + 1, createdAt = now) }

    fun goals(): List<GoalEntity> = listOf(
        Category.ENGLISH to listOf(
            "Practicar 40 minutos diarios",
            "Mejorar gramática",
            "Mejorar comprensión auditiva",
            "Mejorar conversación",
            "Aprender vocabulario",
        ),
        Category.PROGRAMMING to listOf(
            "Estudiar Python",
            "Resolver ejercicios",
            "Aprender Git y GitHub",
            "Crear proyectos",
        ),
        Category.MATH to listOf(
            "Dos sesiones semanales",
            "Practicar resolución de problemas",
            "Fortalecer álgebra y fundamentos matemáticos",
        ),
        Category.AI_PROJECT to listOf(
            "Dedicar 3 horas semanales",
            "Desarrollar un proyecto tecnológico real",
            "Documentar avances",
            "Publicar resultados en GitHub",
        ),
        Category.ACADEMIC to listOf(
            "Registrar cursos",
            "Registrar certificados",
            "Registrar competencias y logros",
            "Mantener un portfolio",
        ),
        Category.UNIVERSITIES to listOf(
            "Investigar universidades estadounidenses",
            "Investigar requisitos de admisión",
            "Investigar becas y ayuda financiera",
            "Registrar fechas importantes",
        ),
    ).flatMap { (category, titles) -> titles.map { category to it } }
        .mapIndexed { index, (category, title) -> GoalEntity(category = category, title = title, sortOrder = index + 1) }
}
