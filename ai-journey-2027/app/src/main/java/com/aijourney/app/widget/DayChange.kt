package com.aijourney.app.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.aijourney.app.journey
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.launch

/** Programa el cambio de día para que el widget muestre la rutina nueva a las 00:00. */
object DayChange {
    const val ACTION = "com.aijourney.app.DAY_CHANGED"

    fun scheduleNext(context: Context) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val at = nextMidnight(LocalDate.now(), ZoneId.systemDefault())
        val intent = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, DayChangeReceiver::class.java).setAction(ACTION),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
        }
    }

    /** atStartOfDay contempla las zonas donde el cambio de hora saltea la medianoche. */
    internal fun nextMidnight(today: LocalDate, zone: ZoneId): Long =
        today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
}

/** Medianoche, reinicio del teléfono, cambio de hora o de zona, y actualización de la app. */
class DayChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.journey
        DayChange.scheduleNext(app)
        val pending = goAsync()
        app.scope.launch {
            try {
                app.repository.rollToToday()
                // Siempre, no solo si cambió algo: tras reiniciar hay que volver a dibujarlos.
                JourneyWidgets.refresh(app)
            } finally {
                pending.finish()
            }
        }
    }
}
