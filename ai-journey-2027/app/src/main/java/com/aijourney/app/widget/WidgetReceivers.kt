package com.aijourney.app.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.updateAll
import com.aijourney.app.journey
import kotlinx.coroutines.launch

/** Dos entradas en el selector de widgets; ambas usan el mismo widget y se pueden agrandar o achicar. */
class CompactWidgetReceiver : JourneyWidgetReceiver()

class LargeWidgetReceiver : JourneyWidgetReceiver()

abstract class JourneyWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = JourneyWidget()

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        // El sistema llama acá cada 30 minutos. Es la red de seguridad por si el
        // fabricante del teléfono frenó la alarma de medianoche.
        DayChange.scheduleNext(context)
        context.journey.scope.launch { context.journey.refreshDay() }
    }
}

object JourneyWidgets {
    /** Actualiza todos los widgets colocados, de los dos tamaños. */
    suspend fun refresh(context: Context) = JourneyWidget().updateAll(context)

    /** Le pide al launcher que ofrezca agregar el widget. Devuelve false si no lo permite. */
    fun requestPin(context: Context, large: Boolean): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        if (!manager.isRequestPinAppWidgetSupported) return false
        val receiver = if (large) LargeWidgetReceiver::class.java else CompactWidgetReceiver::class.java
        return manager.requestPinAppWidget(ComponentName(context, receiver), null, null)
    }
}
