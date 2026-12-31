package com.aijourney.app

import android.app.Application
import android.content.Context
import com.aijourney.app.data.JourneyDatabase
import com.aijourney.app.data.JourneyRepository
import com.aijourney.app.data.SettingsStore
import com.aijourney.app.widget.DayChange
import com.aijourney.app.widget.JourneyWidgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class JourneyApplication : Application() {
    /** Para trabajo que tiene que terminar aunque se cierre la pantalla. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val settings: SettingsStore by lazy { SettingsStore(this) }

    val repository: JourneyRepository by lazy {
        JourneyRepository(
            db = JourneyDatabase.open(this),
            onRoutineChanged = { JourneyWidgets.refresh(this) },
        )
    }

    override fun onCreate() {
        super.onCreate()
        DayChange.scheduleNext(this)
    }

    /** Pasa al día actual y, si algo cambió, actualiza los widgets. */
    suspend fun refreshDay() {
        if (repository.rollToToday()) JourneyWidgets.refresh(this)
    }
}

val Context.journey: JourneyApplication get() = applicationContext as JourneyApplication
