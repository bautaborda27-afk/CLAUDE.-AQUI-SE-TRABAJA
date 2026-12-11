package app.freno

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.UUID

/** Una tarea. Las de "mis cosas" se guardan en el celu; las de la agenda vienen de la planilla compartida. */
data class Task(
    val id: String,
    var t: String,
    var done: Boolean = false,
    var due: String = "",      // yyyy-mm-dd o vacío
    var urg: Boolean = false,
    val shared: Boolean = false,
    val at: Long = System.currentTimeMillis(),
)

object Store {
    private fun p(c: Context) = c.getSharedPreferences("freno", Context.MODE_PRIVATE)

    // ---------- ajustes ----------
    val DEFAULT_APPS = setOf(
        "com.instagram.android",
        "com.zhiliaoapp.musically",   // TikTok
        "com.ss.android.ugc.trill",   // TikTok (otras regiones)
    )

    fun blocked(c: Context): Set<String> = p(c).getStringSet("blocked", DEFAULT_APPS) ?: DEFAULT_APPS
    fun setBlocked(c: Context, s: Set<String>) = p(c).edit().putStringSet("blocked", HashSet(s)).apply()

    fun waitSecs(c: Context) = p(c).getInt("wait", 10)
    fun setWaitSecs(c: Context, v: Int) = p(c).edit().putInt("wait", v).apply()

    fun warnMin(c: Context) = p(c).getInt("warn", 10)
    fun setWarnMin(c: Context, v: Int) = p(c).edit().putInt("warn", v).apply()

    fun speak(c: Context) = p(c).getBoolean("speak", true)
    fun setSpeak(c: Context, v: Boolean) = p(c).edit().putBoolean("speak", v).apply()

    fun sheetUrl(c: Context) = p(c).getString("sheet", "") ?: ""
    fun setSheetUrl(c: Context, v: String) = p(c).edit().putString("sheet", v.trim()).apply()

    fun sheetName(c: Context) = p(c).getString("sheetName", "agenda de trabajo") ?: "agenda de trabajo"

    // ---------- mis cosas ----------
    fun mine(c: Context): MutableList<Task> {
        val arr = JSONArray(p(c).getString("mine", "[]"))
        return MutableList(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            Task(o.getString("id"), o.getString("t"), o.optBoolean("done"), o.optString("due"), o.optBoolean("urg"), false, o.optLong("at"))
        }
    }

    fun saveMine(c: Context, list: List<Task>) {
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("id", it.id).put("t", it.t).put("done", it.done).put("due", it.due).put("urg", it.urg).put("at", it.at)) }
        p(c).edit().putString("mine", arr.toString()).apply()
    }

    fun addMine(c: Context, t: String, due: String, urg: Boolean) {
        val l = mine(c); l.add(Task(UUID.randomUUID().toString(), t, false, due, urg)); saveMine(c, l)
    }

    fun updateMine(c: Context, id: String, f: (Task) -> Unit) {
        val l = mine(c); l.find { it.id == id }?.let(f); saveMine(c, l)
    }

    fun removeMine(c: Context, id: String) = saveMine(c, mine(c).filter { it.id != id })

    // ---------- agenda compartida (copia local de la planilla) ----------
    fun shared(c: Context): List<Task> {
        val arr = JSONArray(p(c).getString("sheetCache", "[]"))
        val doneHere = p(c).getStringSet("sharedDone", emptySet()) ?: emptySet()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val id = o.getString("id")
            Task(id, o.getString("t"), o.optBoolean("done") || id in doneHere, o.optString("due"), o.optBoolean("urg"), true, o.optLong("at"))
        }
    }

    fun saveSheet(c: Context, tasks: List<Task>) {
        val arr = JSONArray()
        tasks.forEach { arr.put(JSONObject().put("id", it.id).put("t", it.t).put("done", it.done).put("due", it.due).put("urg", it.urg).put("at", it.at)) }
        p(c).edit().putString("sheetCache", arr.toString()).putLong("sheetAt", System.currentTimeMillis()).apply()
    }

    fun sheetAt(c: Context) = p(c).getLong("sheetAt", 0)

    fun setSharedDone(c: Context, id: String, done: Boolean) {
        val s = HashSet(p(c).getStringSet("sharedDone", emptySet()) ?: emptySet())
        if (done) s.add(id) else s.remove(id)
        p(c).edit().putStringSet("sharedDone", s).apply()
    }

    fun toggle(c: Context, task: Task) {
        if (task.shared) setSharedDone(c, task.id, !task.done) else updateMine(c, task.id) { it.done = !it.done }
    }

    // ---------- la tarea que te tira en la cara ----------
    fun pending(c: Context): List<Task> =
        (mine(c) + shared(c)).filter { !it.done }.sortedWith(
            compareByDescending<Task> { it.urg }
                .thenBy { it.due.ifEmpty { "9999" } }
                .thenBy { it.at }
        )

    // ---------- estadísticas por día ----------
    fun today(): String {
        val k = Calendar.getInstance()
        return "%04d-%02d-%02d".format(k.get(Calendar.YEAR), k.get(Calendar.MONTH) + 1, k.get(Calendar.DAY_OF_MONTH))
    }

    fun dayKey(daysAgo: Int): String {
        val k = Calendar.getInstance(); k.add(Calendar.DAY_OF_YEAR, -daysAgo)
        return "%04d-%02d-%02d".format(k.get(Calendar.YEAR), k.get(Calendar.MONTH) + 1, k.get(Calendar.DAY_OF_MONTH))
    }

    /** kind: "f" = te frenó, "si" = cediste y entraste, "no" = resististe, "m" = aviso de tiempo */
    fun bump(c: Context, kind: String) {
        val k = "st_${today()}_$kind"
        p(c).edit().putInt(k, p(c).getInt(k, 0) + 1).apply()
    }

    fun stat(c: Context, kind: String, day: String = today()) = p(c).getInt("st_${day}_$kind", 0)
}
