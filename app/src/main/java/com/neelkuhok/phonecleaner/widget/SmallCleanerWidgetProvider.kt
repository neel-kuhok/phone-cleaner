package com.neelkuhok.phonecleaner.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Environment
import android.os.StatFs
import android.widget.RemoteViews
import com.neelkuhok.phonecleaner.R

/**
 * Small (2x1) home-screen widget: round gradient sparkle button +
 * "পরিষ্কার" label + tiny free-space %.
 *
 * Tap anywhere -> same EdgeGlowActivity edge-lighting + cache clean
 * as the big widget. Honest behaviour is unchanged: only this app's
 * own cache is deleted; other apps' cache needs Settings (the app
 * opens with a Bengali guide after cleaning).
 */
class SmallCleanerWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { id ->
            appWidgetManager.updateAppWidget(id, buildViews(context))
        }
    }

    private fun buildViews(context: Context): RemoteViews {
        val stat = StatFs(Environment.getDataDirectory().path)
        val total = stat.totalBytes.coerceAtLeast(1)
        val freePct = (stat.availableBytes * 100 / total).toInt().coerceIn(0, 100)

        val views = RemoteViews(context.packageName, R.layout.widget_cleaner_small)
        views.setTextViewText(R.id.widget_small_free_pct, "$freePct% খালি")

        val clearIntent = Intent(context, EdgeGlowActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val clearPending = PendingIntent.getActivity(
            context, 3, clearIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_small_root, clearPending)
        return views
    }
}
