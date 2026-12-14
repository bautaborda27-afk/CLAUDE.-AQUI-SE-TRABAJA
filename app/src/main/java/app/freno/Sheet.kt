package app.freno

import android.content.Context
import android.os.Handler
import android.os.Looper
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar

/**
 * La agenda compartida es una planilla de Google Sheets.
 * Tu jefe (o quien sea) agrega filas desde la app de Google Sheets y freno las lee.
 * Columnas: A = tarea · B = fecha (opcional, 24/12 o 24/12/2026) · C = urgente (sí / x) · D = hecha (sí / x)
 * La planilla tiene que estar compartida como "cualquier persona con el enlace puede ver".
 */
object Sheet {
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var busy = false

    /** Convierte el link normal de la planilla en el link de descarga CSV. */
    fun csvUrl(link: String): String? = csvUrls(link).firstOrNull()

    /**
     * Links a probar, en orden. Si el link no trae gid, no se inventa gid=0:
     * muchas planillas tienen la primera hoja con otro número y Google responde 400.
     */
    fun csvUrls(link: String): List<String> {
        val id = Regex("/spreadsheets/d/([a-zA-Z0-9_-]+)").find(link.trim())?.groupValues?.get(1) ?: return emptyList()
        val gid = Regex("[#&?]gid=([0-9]+)").find(link)?.groupValues?.get(1)
        val base = "https://docs.google.com/spreadsheets/d/$id"
        val out = ArrayList<String>()
        if (gid != null) out.add("$base/export?format=csv&gid=$gid")
        out.add("$base/export?format=csv")
        out.add("$base/gviz/tq?tqx=out:csv" + (if (gid != null) "&gid=$gid" else ""))
        out.add("$base/gviz/tq?tqx=out:csv")
        return out.distinct()
    }

    private fun get(url: String): Pair<Int, String> {
        var u = url
        repeat(5) {
            val con = URL(u).openConnection() as HttpURLConnection
            con.connectTimeout = 10000; con.readTimeout = 10000; con.instanceFollowRedirects = false
            con.setRequestProperty("User-Agent", "Mozilla/5.0 (Android) freno")
            val code = con.responseCode
            if (code in 300..399) {
                val loc = con.getHeaderField("Location") ?: return code to ""
                u = URL(URL(u), loc).toString(); con.disconnect(); return@repeat
            }
            if (code != 200) { con.disconnect(); return code to "" }
            return code to con.inputStream.bufferedReader(Charsets.UTF_8).readText()
        }
        return 310 to ""
    }

    fun refresh(c: Context, done: ((ok: Boolean, msg: String) -> Unit)? = null) {
        val app = c.applicationContext
        val urls = csvUrls(Store.sheetUrl(app))
        if (urls.isEmpty()) { done?.invoke(false, "pegá el link de la planilla en ajustes"); return }
        if (busy) return
        busy = true
        Thread {
            var ok = false; var msg: String
            try {
                var text: String? = null; var last = 0; var html = false
                for (u in urls) {
                    val (code, body) = get(u)
                    last = code
                    if (code != 200) continue
                    if (body.trimStart().startsWith("<")) { html = true; continue }
                    text = body; break
                }
                if (text == null) {
                    if (html || last == 401 || last == 403) throw Exception("la planilla no es pública: compartila como \"cualquier persona con el enlace\"")
                    if (last == 404) throw Exception("no encuentro la planilla: revisá el link en ajustes")
                    throw Exception("la planilla respondió $last: revisá el link en ajustes")
                }
                val tasks = parse(text)
                Store.saveSheet(app, tasks)
                ok = true; msg = "${tasks.count { !it.done }} pendientes en la agenda"
            } catch (e: Exception) {
                msg = e.message ?: "no se pudo leer la planilla"
            }
            busy = false
            main.post { done?.invoke(ok, msg) }
        }.start()
    }

    fun parse(csv: String): List<Task> {
        val rows = rows(csv)
        val out = ArrayList<Task>()
        rows.forEachIndexed { i, r ->
            val t = r.getOrNull(0)?.trim().orEmpty()
            if (t.isEmpty()) return@forEachIndexed
            if (i == 0 && t.lowercase() in setOf("tarea", "tareas", "task", "qué", "que")) return@forEachIndexed
            val due = date(r.getOrNull(1).orEmpty())
            val urg = yes(r.getOrNull(2))
            val done = yes(r.getOrNull(3))
            val id = "s" + (t + "|" + due).hashCode().toUInt().toString(36)
            out.add(Task(id, t, done, due, urg, true, i.toLong()))
        }
        return out
    }

    private fun yes(s: String?) = s?.trim()?.lowercase() in setOf("sí", "si", "x", "true", "verdadero", "1", "yes", "urgente", "hecha", "listo")

    /** Acepta 24/12, 24/12/2026, 24-12-26 o 2026-12-24. Devuelve yyyy-mm-dd o vacío. */
    fun date(s: String): String {
        val v = s.trim()
        Regex("^(\\d{4})-(\\d{1,2})-(\\d{1,2})").find(v)?.let { m ->
            return "%04d-%02d-%02d".format(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
        }
        Regex("^(\\d{1,2})[/.-](\\d{1,2})(?:[/.-](\\d{2,4}))?").find(v)?.let { m ->
            var y = m.groupValues[3].toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
            if (y < 100) y += 2000
            val d = m.groupValues[1].toInt(); val mo = m.groupValues[2].toInt()
            if (d in 1..31 && mo in 1..12) return "%04d-%02d-%02d".format(y, mo, d)
        }
        return ""
    }

    /** CSV con comillas, comas y saltos de línea dentro de celdas. */
    private fun rows(s: String): List<List<String>> {
        val out = ArrayList<List<String>>(); var row = ArrayList<String>(); val cell = StringBuilder()
        var q = false; var i = 0
        while (i < s.length) {
            val ch = s[i]
            if (q) {
                if (ch == '"') { if (i + 1 < s.length && s[i + 1] == '"') { cell.append('"'); i++ } else q = false }
                else cell.append(ch)
            } else when (ch) {
                '"' -> q = true
                ',' -> { row.add(cell.toString()); cell.clear() }
                '\n' -> { row.add(cell.toString()); cell.clear(); out.add(row); row = ArrayList() }
                '\r' -> {}
                else -> cell.append(ch)
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) { row.add(cell.toString()); out.add(row) }
        return out
    }
}
