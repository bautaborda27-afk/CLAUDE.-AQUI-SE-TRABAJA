package com.aijourney.app.data

import com.aijourney.core.Category
import com.aijourney.core.Frequency
import java.time.LocalDate
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

class InvalidBackupException(cause: Throwable? = null) : Exception("El archivo no es una copia válida", cause)

/** Copia completa de los datos en un archivo JSON legible. */
data class Backup(
    val tasks: List<TaskEntity>,
    val instances: List<InstanceEntity>,
    val goals: List<GoalEntity>,
    val records: List<RecordEntity>,
    val projects: List<ProjectEntity>,
    val projectLogs: List<ProjectLogEntity>,
) {
    fun toJson(): String = JSONObject()
        .put("format", FORMAT)
        .put("version", 1)
        .put("tasks", tasks.toArray {
            put("id", it.id).put("title", it.title).put("category", it.category.name)
            put("frequency", it.frequency.name).put("startDate", it.startDate.toString())
            put("weekdayMask", it.weekdayMask).put("dayOfMonth", it.dayOfMonth)
            putOpt("estimatedMinutes", it.estimatedMinutes).put("notes", it.notes)
            put("sortOrder", it.sortOrder).putOpt("generatedThrough", it.generatedThrough?.toString())
            put("createdAt", it.createdAt)
        })
        .put("instances", instances.toArray {
            put("id", it.id).put("taskId", it.taskId).put("date", it.date.toString()).put("title", it.title)
            put("category", it.category.name).put("frequency", it.frequency.name)
            putOpt("estimatedMinutes", it.estimatedMinutes).putOpt("spentMinutes", it.spentMinutes)
            putOpt("completedAt", it.completedAt).put("note", it.note).put("sortOrder", it.sortOrder)
        })
        .put("goals", goals.toArray {
            put("id", it.id).put("category", it.category.name).put("title", it.title)
            putOpt("achievedAt", it.achievedAt).put("sortOrder", it.sortOrder)
        })
        .put("records", records.toArray {
            put("id", it.id).put("type", it.type.name).put("title", it.title).put("detail", it.detail)
            putOpt("date", it.date?.toString()).put("url", it.url)
        })
        .put("projects", projects.toArray {
            put("id", it.id).put("name", it.name).put("description", it.description)
            put("githubUrl", it.githubUrl).put("status", it.status.name).put("createdAt", it.createdAt)
        })
        .put("projectLogs", projectLogs.toArray {
            put("id", it.id).put("projectId", it.projectId).put("date", it.date.toString()).put("text", it.text)
        })
        .toString(2)

    companion object {
        private const val FORMAT = "ai-journey-2027"

        fun fromJson(json: String): Backup = try {
            val root = JSONObject(json)
            if (root.optString("format") != FORMAT) throw InvalidBackupException()
            Backup(
                tasks = root.read("tasks") {
                    TaskEntity(
                        id = getLong("id"),
                        title = getString("title"),
                        category = Category.valueOf(getString("category")),
                        frequency = Frequency.valueOf(getString("frequency")),
                        startDate = LocalDate.parse(getString("startDate")),
                        weekdayMask = getInt("weekdayMask"),
                        dayOfMonth = getInt("dayOfMonth"),
                        estimatedMinutes = intOrNull("estimatedMinutes"),
                        notes = getString("notes"),
                        sortOrder = getInt("sortOrder"),
                        generatedThrough = dateOrNull("generatedThrough"),
                        createdAt = getLong("createdAt"),
                    )
                },
                instances = root.read("instances") {
                    InstanceEntity(
                        id = getLong("id"),
                        taskId = getLong("taskId"),
                        date = LocalDate.parse(getString("date")),
                        title = getString("title"),
                        category = Category.valueOf(getString("category")),
                        frequency = Frequency.valueOf(getString("frequency")),
                        estimatedMinutes = intOrNull("estimatedMinutes"),
                        spentMinutes = intOrNull("spentMinutes"),
                        completedAt = longOrNull("completedAt"),
                        note = getString("note"),
                        sortOrder = getInt("sortOrder"),
                    )
                },
                goals = root.read("goals") {
                    GoalEntity(
                        id = getLong("id"),
                        category = Category.valueOf(getString("category")),
                        title = getString("title"),
                        achievedAt = longOrNull("achievedAt"),
                        sortOrder = getInt("sortOrder"),
                    )
                },
                records = root.read("records") {
                    RecordEntity(
                        id = getLong("id"),
                        type = RecordType.valueOf(getString("type")),
                        title = getString("title"),
                        detail = getString("detail"),
                        date = dateOrNull("date"),
                        url = getString("url"),
                    )
                },
                projects = root.read("projects") {
                    ProjectEntity(
                        id = getLong("id"),
                        name = getString("name"),
                        description = getString("description"),
                        githubUrl = getString("githubUrl"),
                        status = ProjectStatus.valueOf(getString("status")),
                        createdAt = getLong("createdAt"),
                    )
                },
                projectLogs = root.read("projectLogs") {
                    ProjectLogEntity(
                        id = getLong("id"),
                        projectId = getLong("projectId"),
                        date = LocalDate.parse(getString("date")),
                        text = getString("text"),
                    )
                },
            )
        } catch (e: JSONException) {
            throw InvalidBackupException(e)
        } catch (e: IllegalArgumentException) {
            throw InvalidBackupException(e)
        } catch (e: java.time.DateTimeException) {
            throw InvalidBackupException(e)
        }

        private fun <T> List<T>.toArray(write: JSONObject.(T) -> Unit) =
            JSONArray().also { array -> forEach { item -> array.put(JSONObject().apply { write(item) }) } }

        private fun <T> JSONObject.read(key: String, read: JSONObject.() -> T): List<T> =
            getJSONArray(key).let { array -> List(array.length()) { array.getJSONObject(it).read() } }

        private fun JSONObject.intOrNull(key: String) = if (isNull(key)) null else getInt(key)
        private fun JSONObject.longOrNull(key: String) = if (isNull(key)) null else getLong(key)
        private fun JSONObject.dateOrNull(key: String) = if (isNull(key)) null else LocalDate.parse(getString(key))
    }
}
