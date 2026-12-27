package com.sagar.fpswire.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.widget.RemoteViews
import com.sagar.fpswire.R
import com.sagar.fpswire.data.storage.SessionStore

class LastSessionWidgetProvider : AppWidgetProvider() {
    companion object {
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, LastSessionWidgetProvider::class.java))
            LastSessionWidgetProvider().onUpdate(context, manager, ids)
        }
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        val last = SessionStore.loadSessions(context).firstOrNull()
        for (id in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_last_session)
            if (last != null) {
                val fps = last.avgFps?.let { "%.1f FPS".format(it) } ?: "N/A FPS"
                views.setTextViewText(R.id.widget_fps, fps)
                views.setTextViewText(R.id.widget_meta, "${last.packageName} · ${last.stutters} stutters")
            } else {
                views.setTextViewText(R.id.widget_fps, "N/A FPS")
                views.setTextViewText(R.id.widget_meta, "No recorded session yet")
            }
            manager.updateAppWidget(id, views)
        }
    }
}
