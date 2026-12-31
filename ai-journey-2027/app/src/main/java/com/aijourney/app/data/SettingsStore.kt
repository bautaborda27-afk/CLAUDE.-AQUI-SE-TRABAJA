package com.aijourney.app.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class Accent(val label: String, val argb: Long) {
    ICE("Hielo", 0xFF9CC9E8),
    MINT("Menta", 0xFF8FD6B5),
    AMBER("Ámbar", 0xFFE3B76B),
    WHITE("Blanco", 0xFFF4F4F5),
}

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _accent = MutableStateFlow(
        Accent.entries.firstOrNull { it.name == prefs.getString(ACCENT, null) } ?: Accent.ICE,
    )
    val accent: StateFlow<Accent> = _accent.asStateFlow()

    fun setAccent(accent: Accent) {
        prefs.edit { putString(ACCENT, accent.name) }
        _accent.value = accent
    }

    private companion object {
        const val ACCENT = "accent"
    }
}
