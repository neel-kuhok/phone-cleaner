package com.neelkuhok.phonecleaner.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Environment
import android.os.StatFs
import android.widget.RemoteViews
import android.widget.Toast
import com.neelkuhok.phonecleaner.MainActivity
import com.neelkuhok.phonecleaner.R

/**
 * Home-screen widget: storage free % + one-tap "জাঙ্ক পরিষ্কার".
 *
 * Tap -> edge-lighting glow -> own temp/empty-folder junk cleared ->
 * app opens straight into the junk scan (temp files, old downloads/APKs,
 * duplicates), deleted only after user confirmation. Other apps'
 * private cache is unreachable without root and never faked as cleaned.
 */
class CleanerWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { id ->
            appWidgetManager.updateAppWidget(id, buildViews(context, JunkCleaner.lastCleanedText(context)))
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_CLEAN_JUNK) {
            val freed = JunkCleaner.clearOwnJunk(context)
            JunkCleaner.saveLastCleaned(context, freed)
            Toast.makeText(
                context,
                if (freed > 0) "জাঙ্ক পরিষ্কার হইছে ✨ ${JunkCleaner.formatBytes(freed)} মুক্ত"
                else "জাঙ্ক খুঁজতেছি 🧹",
                Toast.LENGTH_LONG,
            ).show()
            refreshAll(context)
            // Open the app straight into the junk scan.
            val open = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_START_JUNK_SCAN, true)
                putExtra(MainActivity.EXTRA_FREED_BYTES, freed)
            }
            context.startActivity(open)
        }
    }

    private fun buildViews(context: Context, statusText: String): RemoteViews {
        val stat = StatFs(Environment.getDataDirectory().path)
        val total = stat.totalBytes.coerceAtLeast(1)
        val free = stat.availableBytes
        val freePct = (free * 100 / total).toInt().coerceIn(0, 100)

        val views = RemoteViews(context.packageName, R.layout.widget_cleaner)
        views.setTextViewText(R.id.widget_free_pct, "$freePct%")
        views.setTextViewText(
            R.id.widget_free_label,
            "খালি জায়গা • ${JunkCleaner.formatBytes(free)} free",
        )
        views.setProgressBar(R.id.widget_storage_bar, 100, freePct, false)
        views.setTextViewText(R.id.widget_status, statusText)

        // Tap -> edge-lighting glow, then junk scan in the app.
        val clearIntent = Intent(context, EdgeGlowActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val clearPending = PendingIntent.getActivity(
            context, 1, clearIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_clear_button, clearPending)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context, 2, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_root, openPending)
        return views
    }

    private fun refreshAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(
            ComponentName(context, CleanerWidgetProvider::class.java),
        )
        ids.forEach { id ->
            manager.updateAppWidget(id, buildViews(context, JunkCleaner.lastCleanedText(context)))
        }
    }

    companion object {
        const val ACTION_CLEAN_JUNK =
            "com.neelkuhok.phonecleaner.widget.ACTION_CLEAN_JUNK"
    }
}
