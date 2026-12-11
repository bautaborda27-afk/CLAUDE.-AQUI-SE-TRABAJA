package app.freno

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.speech.tts.TextToSpeech
import android.text.Html
import android.text.TextUtils
import android.util.TypedValue
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Locale

/** "ya hace 10 minutos que estás. ¿vas a seguir perdiendo el tiempo?" — con voz y vibración. */
class WarnActivity : Activity() {
    private var tts: TextToSpeech? = null
    private var pkg = ""

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        setContentView(R.layout.activity_warn)
        show(intent)
    }

    override fun onNewIntent(i: Intent) { super.onNewIntent(i); setIntent(i); show(i) }

    private fun show(i: Intent) {
        pkg = i.getStringExtra("pkg") ?: ""
        val mins = i.getIntExtra("mins", Store.warnMin(this))
        val app = try { packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString().lowercase() } catch (e: Exception) { "esa app" }

        findViewById<TextView>(R.id.wH).text = Html.fromHtml(
            "ya hace $mins minutos que estás en ${TextUtils.htmlEncode(app)}. <font color='#EC5A3A'>¿vas a seguir perdiendo el tiempo?</font>",
            Html.FROM_HTML_MODE_LEGACY)

        val pend = Store.pending(this).take(3)
        findViewById<TextView>(R.id.wP).text =
            if (pend.isEmpty()) "$mins minutos que no vuelven. y ni siquiera tenés tareas anotadas."
            else "$mins minutos que no vuelven. mientras tanto, esto sigue sin hacerse:"
        val list = findViewById<LinearLayout>(R.id.wL)
        list.removeAllViews()
        pend.forEach { t ->
            list.addView(TextView(this).apply {
                text = "—  ${t.t}"
                setTextColor(getColor(R.color.ink)); setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                setPadding(0, dp(10), 0, dp(10))
            })
        }
        findViewById<TextView>(R.id.wX).text = Harsh.pick(Harsh.time)

        findViewById<Button>(R.id.wGo).setOnClickListener {
            FrenoService.instance?.revoke(pkg)
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
            finish()
        }
        findViewById<Button>(R.id.wSi).setOnClickListener {
            FrenoService.instance?.keep(pkg)
            packageManager.getLaunchIntentForPackage(pkg)?.let { it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(it) }
            finish()
        }

        vibrate()
        if (Store.speak(this)) say("ya hace $mins minutos que estás en $app. ¿vas a seguir perdiendo el tiempo?")
    }

    private fun vibrate() {
        val v = getSystemService(Vibrator::class.java) ?: return
        v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 300, 120, 300, 120, 600), -1))
    }

    private fun say(text: String) {
        tts?.shutdown()
        tts = TextToSpeech(this) { st ->
            if (st == TextToSpeech.SUCCESS) {
                val r = tts?.setLanguage(Locale("es", "AR"))
                if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) tts?.setLanguage(Locale("es"))
                tts?.setSpeechRate(0.95f)
                tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "freno")
            }
        }
    }

    @Deprecated("back = sigo")
    override fun onBackPressed() { findViewById<Button>(R.id.wSi).performClick() }

    override fun onDestroy() { tts?.shutdown(); super.onDestroy() }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
