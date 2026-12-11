package app.freno

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Elegí qué apps frena. Arriba las que ya están frenadas. */
class AppsActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val dp = resources.displayMetrics.density
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding((18 * dp).toInt(), (18 * dp).toInt(), (18 * dp).toInt(), (40 * dp).toInt()) }
        col.addView(TextView(this).apply {
            text = "apps que frena"; textSize = 28f; setTextColor(getColor(R.color.ink))
            typeface = android.graphics.Typeface.create("sans-serif-black", android.graphics.Typeface.NORMAL)
        })
        col.addView(TextView(this).apply {
            text = "marcá las que te comen el tiempo. cuando las abras, freno te va a frenar."
            textSize = 15f; setTextColor(getColor(R.color.mut)); setPadding(0, (6 * dp).toInt(), 0, (12 * dp).toInt())
        })

        val blocked = HashSet(Store.blocked(this))
        val pm = packageManager
        val apps = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .filter { it.first != packageName }
            .distinctBy { it.first }
            .sortedWith(compareByDescending<Pair<String, String>> { it.first in blocked }.thenBy { it.second.lowercase() })

        apps.forEach { (pkg, label) ->
            col.addView(CheckBox(this).apply {
                text = label; textSize = 17f; setTextColor(getColor(R.color.ink))
                minHeight = (52 * dp).toInt(); isChecked = pkg in blocked
                setOnCheckedChangeListener { _, on -> if (on) blocked.add(pkg) else blocked.remove(pkg); Store.setBlocked(this@AppsActivity, blocked) }
            })
        }
        setContentView(ScrollView(this).apply { fitsSystemWindows = true; addView(col) })
    }
}
