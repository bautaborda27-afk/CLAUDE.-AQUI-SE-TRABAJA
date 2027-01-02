package app.algrano.datos

import android.content.Context
import androidx.core.content.edit

class Ajustes(ctx: Context) {
    private val p = ctx.getSharedPreferences("ajustes", Context.MODE_PRIVATE)

    var soloWifi: Boolean
        get() = p.getBoolean("soloWifi", true)
        set(v) = p.edit { putBoolean("soloWifi", v) }

    var modo: Modo
        get() = Modo.entries.firstOrNull { it.name == p.getString("modo", null) } ?: Modo.REUNION
        set(v) = p.edit { putString("modo", v.name) }

    var avisoBateriaVisto: Boolean
        get() = p.getBoolean("bateria", false)
        set(v) = p.edit { putBoolean("bateria", v) }
}
