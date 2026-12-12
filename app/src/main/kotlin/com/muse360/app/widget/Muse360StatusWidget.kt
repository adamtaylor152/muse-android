package com.muse360.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.muse360.app.MainActivity
import com.muse360.app.R

class Muse360StatusWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            updateWidget(context, appWidgetManager, id)
        }
    }

    companion object {
        private const val PREFS = "muse360_widget_summary"

        fun saveAndRefresh(
            context: Context,
            serverName: String,
            activeDownloads: Int,
            topTitle: String?,
            topProgressPct: Int,
            droppingToday: Int,
            pendingRequests: Int,
        ) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString("server_name", serverName)
                .putInt("active_downloads", activeDownloads)
                .putString("top_title", topTitle)
                .putInt("top_progress", topProgressPct)
                .putInt("dropping_today", droppingToday)
                .putInt("pending_requests", pendingRequests)
                .apply()

            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, Muse360StatusWidget::class.java))
            for (id in ids) {
                updateWidget(context, mgr, id)
            }
        }

        private fun updateWidget(context: Context, mgr: AppWidgetManager, widgetId: Int) {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val server = prefs.getString("server_name", "Muse 360") ?: "Muse 360"
            val active = prefs.getInt("active_downloads", 0)
            val topTitle = prefs.getString("top_title", null)
            val pct = prefs.getInt("top_progress", 0)
            val drops = prefs.getInt("dropping_today", 0)
            val reqs = prefs.getInt("pending_requests", 0)

            val views = RemoteViews(context.packageName, R.layout.widget_muse360_status)
            views.setTextViewText(R.id.widget_title, "muse 360 · $server")
            views.setTextViewText(
                R.id.widget_queue,
                if (active > 0 && !topTitle.isNullOrBlank()) "$topTitle ($pct%)" else "Queue Clear",
            )
            views.setTextViewText(R.id.widget_summary, "$drops drops today · $reqs pending requests")

            val launch = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, launch)
            mgr.updateAppWidget(widgetId, views)
        }
    }
}
