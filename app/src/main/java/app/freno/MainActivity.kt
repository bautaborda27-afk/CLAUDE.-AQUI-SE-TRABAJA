package app.freno

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.content.Intent
import android.graphics.Paint
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.Html
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.util.Calendar

class MainActivity : Activity() {
    private var tab = "mine"
    private var showDone = false
    private var addDue = ""
    private var addUrg = false
    private val MES = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic")

    private fun <T : View> v(id: Int): T = findViewById(id)

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        setContentView(R.layout.activity_main)
        v<TextView>(R.id.mark).text = Html.fromHtml("freno<font color='#EC5A3A'>.</font>", Html.FROM_HTML_MODE_LEGACY)

        v<Button>(R.id.setupBtn).setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        v<Button>(R.id.nowDone).setOnClickListener { Store.pending(this).firstOrNull()?.let { Store.toggle(this, it); render() } }

        v<TextView>(R.id.tabMine).setOnClickListener { tab = "mine"; render() }
        v<TextView>(R.id.tabShared).setOnClickListener { tab = "shared"; render(); refreshSheet(false) }

        // agregar
        val addT = v<EditText>(R.id.addT)
        v<TextView>(R.id.addD).setOnClickListener { pickDate(addDue) { addDue = it; renderAdd() } }
        v<TextView>(R.id.addU).setOnClickListener { addUrg = !addUrg; renderAdd() }
        v<Button>(R.id.addBtn).setOnClickListener { add() }
        addT.setOnEditorActionListener { _, a, _ -> if (a == EditorInfo.IME_ACTION_DONE) { add(); true } else false }

        // agenda compartida
        v<Button>(R.id.sharedRefresh).setOnClickListener { refreshSheet(true) }
        v<Button>(R.id.sharedOpen).setOnClickListener {
            val u = Store.sheetUrl(this)
            if (u.startsWith("https://")) startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)))
            else { Toast.makeText(this, "primero pegá el link de la planilla en ajustes", Toast.LENGTH_SHORT).show(); v<View>(R.id.sheet).requestFocus() }
        }
        v<TextView>(R.id.showDone).setOnClickListener { showDone = !showDone; renderList() }

        // ajustes
        v<TextView>(R.id.setApps).setOnClickListener { startActivity(Intent(this, AppsActivity::class.java)) }
        v<TextView>(R.id.setWait).setOnClickListener {
            choose("segundos de espera", listOf(5, 10, 15, 20, 30), Store.waitSecs(this), "s") { Store.setWaitSecs(this, it); renderSettings() }
        }
        v<TextView>(R.id.setWarn).setOnClickListener {
            choose("avisarme cada", listOf(5, 10, 15, 20, 30), Store.warnMin(this), " min") { Store.setWarnMin(this, it); renderSettings() }
        }
        v<TextView>(R.id.setSpeak).setOnClickListener { Store.setSpeak(this, !Store.speak(this)); renderSettings() }
        val sheet = v<EditText>(R.id.sheet)
        sheet.setText(Store.sheetUrl(this))
        sheet.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { Store.setSheetUrl(this@MainActivity, s.toString()) }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        sheet.setOnEditorActionListener { _, _, _ -> refreshSheet(true); false }
    }

    override fun onResume() {
        super.onResume()
        render()
        if (System.currentTimeMillis() - Store.sheetAt(this) > 5 * 60_000) refreshSheet(false)
    }

    private fun refreshSheet(loud: Boolean) {
        if (Store.sheetUrl(this).isEmpty()) { if (loud) Toast.makeText(this, "pegá el link de la planilla en ajustes", Toast.LENGTH_SHORT).show(); render(); return }
        Sheet.refresh(this) { ok, msg -> if (loud || !ok) Toast.makeText(this, msg, Toast.LENGTH_SHORT).show(); render() }
    }

    private fun add() {
        val e = v<EditText>(R.id.addT)
        val t = e.text.toString().trim()
        if (t.isEmpty()) return
        Store.addMine(this, t, addDue, addUrg)
        e.setText(""); addDue = ""; addUrg = false
        render()
    }

    // ---------- render ----------
    private fun render() {
        val on = FrenoService.isEnabled(this)
        v<View>(R.id.setup).visibility = if (on) View.GONE else View.VISIBLE
        v<TextView>(R.id.svc).apply {
            text = if (on) "frenando" else "apagado"
            setTextColor(getColor(if (on) R.color.bg else R.color.acc))
            setBackgroundResource(if (on) R.drawable.chip_on else R.drawable.chip_off)
        }
        renderHero(); renderTabs(); renderAdd(); renderList(); renderSettings()
    }

    private fun renderHero() {
        val top = Store.pending(this).firstOrNull()
        v<TextView>(R.id.nowT).text = top?.t ?: "nada pendiente. ¿entonces qué hacés scrolleando?"
        v<TextView>(R.id.nowM).text = top?.let { meta(it) } ?: "anotá algo abajo y el freno te lo va a tirar en la cara."
        v<View>(R.id.nowDone).visibility = if (top != null) View.VISIBLE else View.INVISIBLE

        val days = v<LinearLayout>(R.id.days); days.removeAllViews()
        val vals = (6 downTo 0).map { Store.stat(this, "f", Store.dayKey(it)) }
        val mx = maxOf(3, vals.maxOrNull() ?: 0)
        vals.forEachIndexed { i, n ->
            days.addView(View(this).apply {
                setBackgroundColor(if (i == 6) getColor(R.color.acc) else 0x8CF2CF94.toInt())
                layoutParams = LinearLayout.LayoutParams(dp(9), maxOf(dp(2), dp(40) * n / mx)).apply { marginStart = dp(4) }
            })
        }
        val f = Store.stat(this, "f"); val si = Store.stat(this, "si")
        v<TextView>(R.id.dlbl).text = "hoy: $f intentos de entrar" + if (si > 0) " · cediste $si" else ""
    }

    private fun renderTabs() {
        listOf(R.id.tabMine to "mine", R.id.tabShared to "shared").forEach { (id, k) ->
            v<TextView>(id).apply {
                val on = tab == k
                setBackgroundResource(if (on) R.drawable.chip_on else R.drawable.chip_off)
                setTextColor(getColor(if (on) R.color.bg else R.color.ink))
            }
        }
        val n = Store.shared(this).count { !it.done }
        v<TextView>(R.id.tabShared).text = Store.sheetName(this) + if (n > 0) "  $n" else ""
        v<View>(R.id.addBox).visibility = if (tab == "mine") View.VISIBLE else View.GONE
        v<View>(R.id.sharedBox).visibility = if (tab == "shared") View.VISIBLE else View.GONE
        val at = Store.sheetAt(this)
        v<TextView>(R.id.sharedInfo).text = when {
            Store.sheetUrl(this).isEmpty() -> "todavía no conectaste la planilla compartida. pegá el link en ajustes, abajo de todo. tu jefe agrega filas desde la app de google sheets y te aparecen acá."
            at == 0L -> "conectando con la planilla…"
            else -> "lo que agregan en la planilla aparece acá. última actualización: " + ago(at) + "."
        }
    }

    private fun renderAdd() {
        v<TextView>(R.id.addD).apply {
            text = if (addDue.isEmpty()) "sin fecha" else "vence " + fmt(addDue)
            setTextColor(getColor(if (addDue.isEmpty()) R.color.mut else R.color.ink))
        }
        v<TextView>(R.id.addU).apply {
            setBackgroundResource(if (addUrg) R.drawable.chip_acc else R.drawable.field)
            setTextColor(if (addUrg) 0xFFFFFFFF.toInt() else getColor(R.color.mut))
        }
    }

    private fun renderList() {
        val all = if (tab == "mine") Store.mine(this) else Store.shared(this)
        val done = all.count { it.done }
        val shown = all.filter { showDone || !it.done }.sortedWith(
            compareBy<Task> { it.done }.thenByDescending { it.urg }.thenBy { it.due.ifEmpty { "9999" } }.thenBy { it.at })
        val list = v<LinearLayout>(R.id.list); list.removeAllViews()
        if (shown.isEmpty()) {
            list.addView(TextView(this).apply {
                text = if (tab == "mine") "no tenés nada cargado." else if (all.isEmpty()) "la agenda está vacía." else "todo hecho en la agenda."
                setTextColor(getColor(R.color.mut)); textSize = 15f; setPadding(0, dp(22), 0, dp(22))
            })
        }
        val inf = LayoutInflater.from(this)
        shown.forEach { t ->
            val row = inf.inflate(R.layout.item_task, list, false)
            val tx = row.findViewById<TextView>(R.id.tx)
            tx.text = t.t
            if (t.done) { tx.paintFlags = tx.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG; tx.setTextColor(getColor(R.color.mut)) }
            row.findViewById<View>(R.id.ckDot).setBackgroundResource(if (t.done) R.drawable.check_on else R.drawable.check_off)
            row.findViewById<TextView>(R.id.mt).apply {
                val m = meta(t, withList = false)
                text = Html.fromHtml(m, Html.FROM_HTML_MODE_LEGACY); visibility = if (m.isEmpty()) View.GONE else View.VISIBLE
            }
            row.findViewById<View>(R.id.ck).setOnClickListener { Store.toggle(this, t); render() }
            val rm = row.findViewById<View>(R.id.rm)
            if (t.shared) rm.visibility = View.INVISIBLE
            else rm.setOnClickListener {
                AlertDialog.Builder(this).setMessage("¿borrar «${t.t.take(60)}»?")
                    .setPositiveButton("borrar") { _, _ -> Store.removeMine(this, t.id); render() }
                    .setNegativeButton("no", null).show()
            }
            row.findViewById<View>(R.id.body).setOnClickListener { if (!t.shared) edit(t) }
            list.addView(row)
        }
        v<TextView>(R.id.showDone).apply {
            visibility = if (done > 0) View.VISIBLE else View.GONE
            text = (if (showDone) "ocultar hechas" else "ver hechas") + " ($done)"
        }
    }

    private fun renderSettings() {
        val names = Store.blocked(this).map { pkgName(it) }.filter { it.isNotEmpty() }
        row(R.id.setApps, "apps que frena", if (names.isEmpty()) "ninguna" else names.joinToString(", "))
        row(R.id.setWait, "segundos de espera", "${Store.waitSecs(this)} s")
        row(R.id.setWarn, "avisarme cada", "${Store.warnMin(this)} min")
        row(R.id.setSpeak, "decir el aviso en voz alta", if (Store.speak(this)) "sí" else "no")
    }

    private fun row(id: Int, label: String, value: String) {
        v<TextView>(id).text = Html.fromHtml("$label<br><font color='#9B9386'><small>${android.text.TextUtils.htmlEncode(value)}</small></font>", Html.FROM_HTML_MODE_LEGACY)
    }

    // ---------- helpers ----------
    private fun meta(t: Task, withList: Boolean = true): String {
        val bits = ArrayList<String>()
        if (withList) bits.add(if (t.shared) Store.sheetName(this) else "mis cosas")
        if (t.urg) bits.add(if (withList) "urgente" else "<font color='#EC5A3A'><b>urgente</b></font>")
        due(t.due)?.let { (txt, late) -> bits.add(if (late && !t.done && !withList) "<font color='#EC5A3A'>$txt</font>" else txt) }
        return bits.joinToString(" · ")
    }

    private fun due(d: String): Pair<String, Boolean>? {
        if (d.isEmpty()) return null
        val p = d.split("-").map { it.toInt() }
        val k = Calendar.getInstance().apply { set(p[0], p[1] - 1, p[2], 0, 0, 0); set(Calendar.MILLISECOND, 0) }
        val now = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
        val n = Math.round((k.timeInMillis - now.timeInMillis) / 86_400_000.0).toInt()
        return when {
            n < 0 -> "vencida hace ${-n} ${if (n == -1) "día" else "días"}" to true
            n == 0 -> "vence hoy" to true
            n == 1 -> "vence mañana" to false
            else -> "vence ${fmt(d)}" to false
        }
    }

    private fun fmt(d: String): String { val p = d.split("-"); return "${p[2].toInt()} ${MES[p[1].toInt() - 1]}" }

    private fun ago(t: Long): String {
        val m = ((System.currentTimeMillis() - t) / 60_000).toInt()
        return when { m < 1 -> "recién"; m < 60 -> "hace $m min"; m < 1440 -> "hace ${m / 60} h"; else -> "hace ${m / 1440} días" }
    }

    private fun pickDate(cur: String, done: (String) -> Unit) {
        val k = Calendar.getInstance()
        if (cur.isNotEmpty()) { val p = cur.split("-").map { it.toInt() }; k.set(p[0], p[1] - 1, p[2]) }
        DatePickerDialog(this, { _, y, m, d -> done("%04d-%02d-%02d".format(y, m + 1, d)) }, k.get(Calendar.YEAR), k.get(Calendar.MONTH), k.get(Calendar.DAY_OF_MONTH)).apply {
            setButton(android.content.DialogInterface.BUTTON_NEUTRAL, "sin fecha") { _, _ -> done("") }
        }.show()
    }

    private fun edit(t: Task) {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), 0) }
        val e = EditText(this).apply { setText(t.t); setSelection(t.t.length); setTextColor(getColor(R.color.ink)) }
        box.addView(e)
        var due = t.due; var urg = t.urg
        val d = TextView(this).apply { setPadding(0, dp(14), 0, dp(6)); setTextColor(getColor(R.color.mut)) }
        val u = TextView(this).apply { setPadding(0, dp(10), 0, dp(6)); setTextColor(getColor(R.color.mut)) }
        fun upd() { d.text = if (due.isEmpty()) "sin fecha (tocá para poner)" else "vence ${fmt(due)} (tocá para cambiar)"; u.text = if (urg) "urgente: sí" else "urgente: no" }
        d.setOnClickListener { pickDate(due) { due = it; upd() } }
        u.setOnClickListener { urg = !urg; upd() }
        upd(); box.addView(d); box.addView(u)
        AlertDialog.Builder(this).setTitle("editar tarea").setView(box)
            .setPositiveButton("guardar") { _, _ ->
                val v = e.text.toString().trim()
                if (v.isNotEmpty()) Store.updateMine(this, t.id) { it.t = v; it.due = due; it.urg = urg }
                render()
            }
            .setNeutralButton("borrar") { _, _ -> Store.removeMine(this, t.id); render() }
            .setNegativeButton("cancelar", null).show()
    }

    private fun choose(title: String, opts: List<Int>, cur: Int, unit: String, done: (Int) -> Unit) {
        AlertDialog.Builder(this).setTitle(title)
            .setSingleChoiceItems(opts.map { "$it$unit" }.toTypedArray(), opts.indexOf(cur)) { d, i -> done(opts[i]); d.dismiss() }
            .show()
    }

    private fun pkgName(p: String) = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(p, 0)).toString().lowercase()
    } catch (e: Exception) { "" }

    private fun dp(x: Int) = (x * resources.displayMetrics.density).toInt()
}
