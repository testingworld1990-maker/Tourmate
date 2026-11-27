package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R

class TourMateWidgetReceiver : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val stopLabel = prefs.getString(KEY_STOP, context.getString(R.string.widget_default_stop))
            ?: context.getString(R.string.widget_default_stop)
        val leaveByLabel = prefs.getString(KEY_LEAVE_BY, context.getString(R.string.widget_default_leave_by))
            ?: context.getString(R.string.widget_default_leave_by)

        for (widgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_tourmate_next_stop).apply {
                setTextViewText(R.id.widget_stop_name, stopLabel)
                setTextViewText(R.id.widget_leave_by, leaveByLabel)
                val openAppIntent = PendingIntent.getActivity(
                    context,
                    0,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                setOnClickPendingIntent(R.id.widget_root, openAppIntent)
            }
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }

    companion object {
        private const val PREFS_NAME = "tourmate_widget_prefs"
        private const val KEY_STOP = "next_stop"
        private const val KEY_LEAVE_BY = "leave_by"

        fun updateWidgetState(context: Context, nextStopText: String, leaveByText: String) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_STOP, nextStopText)
                .putString(KEY_LEAVE_BY, leaveByText)
                .apply()

            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, TourMateWidgetReceiver::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isNotEmpty()) {
                val intent = Intent(context, TourMateWidgetReceiver::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                context.sendBroadcast(intent)
            }
        }
    }
}
