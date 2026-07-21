package com.ruptr.app.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews
import com.ruptr.app.R
import com.ruptr.app.ui.overlay.OverlayActivity

/** Home-screen entry point for a private, deliberate two-minute reset. */
class RuptrPanicWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, widgetIds: IntArray) {
        widgetIds.forEach { widgetId ->
            manager.updateAppWidget(widgetId, buildViews(context, widgetId))
        }
    }

    private fun buildViews(context: Context, widgetId: Int): RemoteViews {
        val launchIntent = OverlayActivity.intent(context, OverlayActivity.TRIGGER_LAYER_PANIC)
        val launchReset = PendingIntent.getActivity(
            context,
            widgetId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return RemoteViews(context.packageName, R.layout.widget_ruptr_panic).apply {
            setOnClickPendingIntent(R.id.panic_button, launchReset)
            setContentDescription(R.id.panic_button, context.getString(R.string.panic_widget_action))
        }
    }
}
