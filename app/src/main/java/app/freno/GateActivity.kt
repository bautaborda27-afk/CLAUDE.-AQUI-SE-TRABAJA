package app.freno

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Html
import android.text.TextUtils
import android.view.View
import android.widget.Button
import android.widget.TextView

/** "¿estás seguro que querés entrar?" + cuenta regresiva. Recién al final te deja contestar. */
class GateActivity : Activity() {
    private val h = Handler(Looper.getMainLooper())
    private var pkg = ""
    private var left = 10
    private var decided = false
    private lateinit var count: TextView

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        setContentView(R.layout.activity_gate)
        start(intent)
    }

    override fun onNewIntent(i: Intent) {
        super.onNewIntent(i); setIntent(i); start(i)
    }

    private fun start(i: Intent) {
        pkg = i.getStringExtra("pkg") ?: ""
        openFor = pkg
        decided = false
        Store.bump(this, "f")
        val app = appName(pkg)

        findViewById<TextView>(R.id.gH).text = Html.fromHtml("¿estás seguro que querés entrar a <font color='#EC5A3A'>${TextUtils.htmlEncode(app)}</font>?", Html.FROM_HTML_MODE_LEGACY)

        val top = Store.pending(this).firstOrNull()
        val p = findViewById<TextView>(R.id.gP)
        p.text = if (top != null)
            Html.fromHtml("tenés pendiente <b><font color='#FFFFFF'>«${TextUtils.htmlEncode(top.t)}»</font></b>. ¿por qué no la estás haciendo?", Html.FROM_HTML_MODE_LEGACY)
        else "no tenés ni una tarea anotada. ¿de verdad no tenés nada mejor que hacer?"

        val tries = Store.stat(this, "f")
        findViewById<TextView>(R.id.gX).text =
            if (tries > 1) "hoy ya intentaste entrar $tries veces. ${Harsh.pick(Harsh.gate)}" else Harsh.pick(Harsh.gate)

        findViewById<Button>(R.id.gNo).text = if (top != null) "no. voy a hacer «${top.t.take(36)}${if (top.t.length > 36) "…" else ""}»" else "no. me pongo con lo mío"
        findViewById<Button>(R.id.gNo).setOnClickListener { no() }
        findViewById<Button>(R.id.gSi).setOnClickListener { si() }

        findViewById<View>(R.id.gA).visibility = View.INVISIBLE
        count = findViewById(R.id.gC)
        count.setTextColor(getColor(R.color.sun))
        left = Store.waitSecs(this)
        count.text = left.toString()
        h.removeCallbacksAndMessages(null)
        h.postDelayed(::tick, 1000)
    }

    private fun tick() {
        left--
        count.text = left.coerceAtLeast(0).toString()
        if (left > 0) { h.postDelayed(::tick, 1000); return }
        count.setTextColor(getColor(R.color.acc))
        findViewById<View>(R.id.gA).apply { visibility = View.VISIBLE; alpha = 0f; animate().alpha(1f).setDuration(250).start() }
    }

    private fun no() {
        decided = true
        Store.bump(this, "no")
        FrenoService.instance?.revoke(pkg)
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
        finish()
    }

    private fun si() {
        decided = true
        Store.bump(this, "si")
        FrenoService.instance?.grant(pkg)
        packageManager.getLaunchIntentForPackage(pkg)?.let {
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(it)
        }
        finish()
    }

    @Deprecated("back = no")
    override fun onBackPressed() {
        if (left <= 0) no()   // durante la cuenta, atrás no hace nada
    }

    override fun onUserLeaveHint() {
        // apretaste inicio: lo tomamos como un "no" silencioso
        if (!decided) { decided = true; FrenoService.instance?.revoke(pkg); finish() }
    }

    override fun onDestroy() {
        h.removeCallbacksAndMessages(null)
        if (openFor == pkg) openFor = null
        super.onDestroy()
    }

    private fun appName(p: String) = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(p, 0)).toString().lowercase()
    } catch (e: Exception) { "esa app" }

    companion object { @Volatile var openFor: String? = null }
}
