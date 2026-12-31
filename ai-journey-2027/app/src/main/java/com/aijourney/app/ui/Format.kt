package com.aijourney.app.ui

import com.aijourney.app.data.ProjectStatus
import com.aijourney.app.data.RecordType
import com.aijourney.app.data.TaskEntity
import com.aijourney.core.Category
import com.aijourney.core.DateRange
import com.aijourney.core.Frequency
import com.aijourney.core.Weekdays
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val Spanish: Locale = Locale.forLanguageTag("es-AR")

object Dates {
    private val shortFormat = DateTimeFormatter.ofPattern("EEE d MMM", Spanish)
    private val longFormat = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Spanish)
    private val fullFormat = DateTimeFormatter.ofPattern("d MMM yyyy", Spanish)
    private val dayMonthFormat = DateTimeFormatter.ofPattern("d MMM", Spanish)
    private val monthFormat = DateTimeFormatter.ofPattern("LLLL yyyy", Spanish)
    private val monthShortFormat = DateTimeFormatter.ofPattern("LLL", Spanish)

    /** "mié 30 dic" */
    fun short(date: LocalDate): String = shortFormat.format(date).clean()
    /** "Miércoles 30 de diciembre" */
    fun long(date: LocalDate): String = longFormat.format(date).capitalized()
    /** "30 dic 2026" */
    fun full(date: LocalDate): String = fullFormat.format(date).clean()
    fun dayMonth(date: LocalDate): String = dayMonthFormat.format(date).clean()
    fun month(month: YearMonth): String = monthFormat.format(month).capitalized()
    fun monthShort(date: LocalDate): String = monthShortFormat.format(date).clean()
    fun range(range: DateRange): String = "${dayMonth(range.start)} – ${dayMonth(range.end)}"
    fun weekdayLetter(day: DayOfWeek): String = weekday(day).take(1).uppercase(Spanish)
    fun weekday(day: DayOfWeek): String = day.getDisplayName(TextStyle.FULL, Spanish)
    fun weekdayShort(day: DayOfWeek): String = weekday(day).take(3)

    // Según la versión de Android, las abreviaturas en español vienen con o sin punto.
    private fun String.clean() = replace(".", "").replace(",", "")
}

fun String.capitalized(): String = replaceFirstChar { it.titlecase(Spanish) }

val Category.label: String
    get() = when (this) {
        Category.ENGLISH -> "Inglés"
        Category.PROGRAMMING -> "Programación"
        Category.MATH -> "Matemática"
        Category.AI_PROJECT -> "Proyecto de inteligencia artificial"
        Category.ACADEMIC -> "Perfil académico"
        Category.UNIVERSITIES -> "Universidades y becas"
    }

val Category.shortLabel: String
    get() = when (this) {
        Category.AI_PROJECT -> "Proyecto IA"
        Category.UNIVERSITIES -> "Universidades"
        else -> label
    }

val Frequency.label: String
    get() = when (this) {
        Frequency.DAILY -> "Diaria"
        Frequency.WEEKLY -> "Semanal"
        Frequency.MONTHLY -> "Mensual"
        Frequency.ONCE -> "Única"
    }

fun TaskEntity.scheduleText(): String = when (frequency) {
    Frequency.DAILY -> "Todos los días"
    Frequency.WEEKLY -> {
        val days = Weekdays.fromMask(weekdayMask)
        if (days.size == 7) "Todos los días" else days.joinToString(", ") { Dates.weekdayShort(it) }.capitalized()
    }
    Frequency.MONTHLY -> "El día $dayOfMonth de cada mes"
    Frequency.ONCE -> "Una vez, ${Dates.short(startDate)}"
}

fun minutesText(minutes: Int): String {
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        hours == 0 -> "$rest min"
        rest == 0 -> "$hours h"
        else -> "$hours h $rest min"
    }
}

class RecordCopy(val plural: String, val add: String, val titleHint: String, val detailHint: String, val empty: String)

val RecordType.copy: RecordCopy
    get() = when (this) {
        RecordType.COURSE -> RecordCopy("Cursos", "Agregar curso", "Nombre del curso", "Institución, estado, notas", "Todavía no cargaste cursos.")
        RecordType.CERTIFICATE -> RecordCopy("Certificados", "Agregar certificado", "Nombre del certificado", "Quién lo emite, notas", "Todavía no cargaste certificados.")
        RecordType.ACHIEVEMENT -> RecordCopy("Competencias y logros", "Agregar logro", "Competencia o logro", "Resultado, notas", "Todavía no cargaste competencias ni logros.")
        RecordType.UNIVERSITY -> RecordCopy("Universidades", "Agregar universidad", "Nombre de la universidad", "Requisitos de admisión, notas", "Todavía no cargaste universidades.")
        RecordType.SCHOLARSHIP -> RecordCopy("Becas y ayuda financiera", "Agregar beca", "Nombre de la beca", "Cobertura, requisitos, notas", "Todavía no cargaste becas.")
        RecordType.DEADLINE -> RecordCopy("Fechas importantes", "Agregar fecha", "Qué vence o qué pasa ese día", "Notas", "Todavía no cargaste fechas.")
    }

val ProjectStatus.label: String
    get() = when (this) {
        ProjectStatus.IDEA -> "Idea"
        ProjectStatus.IN_PROGRESS -> "En curso"
        ProjectStatus.PUBLISHED -> "Publicado"
    }
