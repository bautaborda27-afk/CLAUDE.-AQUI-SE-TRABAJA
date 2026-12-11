package app.freno

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent

/**
 * El corazón de freno. Android le avisa cada vez que cambia la app en pantalla.
 * - Si abrís una app frenada sin "pase", te tapa con la pantalla de 10 segundos.
 * - Si dijiste que sí, cuenta el tiempo y cada X minutos te tira el aviso.
 * - Si salís de la app más de 1 minuto, el pase se vence y la próxima vez te vuelve a frenar.
 */
class FrenoService : AccessibilityService() {

    private class Pass(val since: Long) {
        var leftAt = 0L
        var warned = 0
    }

    private val h = Handler(Looper.getMainLooper())
    private val passes = HashMap<String, Pass>()
    private var current = ""
    private var warnFor = ""

    private val warnTick = Runnable { fireWarn() }

    override fun onServiceConnected() {
        instance = this
    }

    override fun onDestroy() {
        instance = null
        h.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    override fun onInterrupt() {}

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        val ev = e ?: return
        if (ev.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = ev.packageName?.toString() ?: return
        if (ignored(pkg)) return
        onForeground(pkg)
    }

    private fun ignored(pkg: String) =
        pkg == packageName || pkg == "com.android.systemui" || pkg == "android" ||
            pkg.contains("inputmethod") || pkg.contains("keyboard") || pkg.contains("honeyboard")

    private fun onForeground(pkg: String) {
        val now = System.currentTimeMillis()
        val blocked = Store.blocked(this)

        // saliste de una app frenada
        if (current != pkg && current in blocked) {
            passes[current]?.leftAt = now
            if (warnFor == current) { h.removeCallbacks(warnTick); warnFor = "" }
        }
        current = pkg

        if (pkg !in blocked) return

        val pass = passes[pkg]
        if (pass == null || (pass.leftAt > 0 && now - pass.leftAt > GRACE_MS)) {
            passes.remove(pkg)
            showGate(pkg)
            return
        }
        pass.leftAt = 0
        scheduleWarn(pkg, pass)

        // de paso, refrescamos la agenda compartida cada 15 minutos
        if (now - Store.sheetAt(this) > 15 * 60_000) Sheet.refresh(this)
    }

    private fun showGate(pkg: String) {
        if (GateActivity.openFor == pkg) return
        GateActivity.openFor = pkg
        startActivity(Intent(this, GateActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            putExtra("pkg", pkg)
        })
    }

    private fun scheduleWarn(pkg: String, pass: Pass) {
        val every = Store.warnMin(this) * 60_000L
        val next = pass.since + every * (pass.warned + 1)
        h.removeCallbacks(warnTick)
        warnFor = pkg
        h.postDelayed(warnTick, (next - System.currentTimeMillis()).coerceAtLeast(3_000))
    }

    private fun fireWarn() {
        val pkg = warnFor
        val pass = passes[pkg] ?: return
        if (current != pkg) return
        pass.warned++
        val mins = ((System.currentTimeMillis() - pass.since) / 60_000).toInt().coerceAtLeast(1)
        Store.bump(this, "m")
        startActivity(Intent(this, WarnActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra("pkg", pkg); putExtra("mins", mins)
        })
    }

    // llamados desde las pantallas
    fun grant(pkg: String) { passes[pkg] = Pass(System.currentTimeMillis()) }
    fun keep(pkg: String) { passes[pkg]?.leftAt = 0 }
    fun revoke(pkg: String) { passes.remove(pkg); if (warnFor == pkg) { h.removeCallbacks(warnTick); warnFor = "" } }

    companion object {
        const val GRACE_MS = 60_000L
        var instance: FrenoService? = null

        fun isEnabled(c: Context): Boolean {
            val flat = Settings.Secure.getString(c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
            val me = ComponentName(c, FrenoService::class.java)
            return flat.split(':').any { ComponentName.unflattenFromString(it) == me }
        }
    }
}
