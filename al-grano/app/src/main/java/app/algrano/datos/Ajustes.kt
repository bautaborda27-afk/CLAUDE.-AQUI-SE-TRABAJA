package app.algrano.datos

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class Ajustes(ctx: Context) {
    private val p = ctx.getSharedPreferences("ajustes", Context.MODE_PRIVATE)

    private val _clave = MutableStateFlow(p.getString("clave", null))
    val clave: StateFlow<String?> = _clave
    fun guardarClave(v: String?) {
        p.edit { if (v == null) remove("clave") else putString("clave", v) }
        _clave.value = v
    }

    /** Modelos disponibles para esa clave, del mejor al más liviano. Los completa Gemini.modelos(). */
    var modelosBuenos: List<String>
        get() = lista("buenos") ?: listOf("gemini-flash-latest")
        set(v) = p.edit { putString("buenos", v.joinToString(",")) }
    var modelosLivianos: List<String>
        get() = lista("livianos") ?: listOf("gemini-flash-lite-latest")
        set(v) = p.edit { putString("livianos", v.joinToString(",")) }

    var modo: Modo
        get() = Modo.entries.firstOrNull { it.name == p.getString("modo", null) } ?: Modo.REUNION
        set(v) = p.edit { putString("modo", v.name) }

    var avisoBateriaVisto: Boolean
        get() = p.getBoolean("bateria", false)
        set(v) = p.edit { putBoolean("bateria", v) }

    private fun lista(k: String) = p.getString(k, null)?.split(",")?.filter { it.isNotBlank() }?.ifEmpty { null }
}
