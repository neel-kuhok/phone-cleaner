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
 * Home-screen widget: storage free % + one-tap "ক্যাশ পরিষ্কার".
 *
 * Honest Android behaviour: an app can only delete its OWN cache/temp files.
 * Other apps' cache cannot be cleared without root or special permission,
 * so after cleaning its own cache the widget opens the app's cache-guide
 * screen, which explains (in Bengali) how to clear other apps' cache from
 * Settings. Nothing here fakes a bigger cleanup than really happened.
 */
class CleanerWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { id ->
            appWidgetManager.updateAppWidget(id, buildViews(context, CacheCleaner.lastCleanedText(context)))
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_CLEAR_CACHE) {
            val freed = CacheCleaner.clearOwnCache(context)
            CacheCleaner.saveLastCleaned(context, freed)
            Toast.makeText(
                context,
                if (freed > 0) "ক্যাশ পরিষ্কার হইছে ✨ ${CacheCleaner.formatBytes(freed)} মুক্ত"
                else "ক্যাশ আগেই পরিষ্কার ছিল ✨",
                Toast.LENGTH_LONG,
            ).show()
            refreshAll(context)
            // Open the app on the cache-guide screen for other apps' cache.
            val open = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_OPEN_CACHE_GUIDE, true)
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
            "খালি জায়গা • ${CacheCleaner.formatBytes(free)} free",
        )
        views.setProgressBar(R.id.widget_storage_bar, 100, freePct, false)
        views.setTextViewText(R.id.widget_status, statusText)

        // Tap -> edge-lighting glow activity, which cleans then opens the app.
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
            manager.updateAppWidget(id, buildViews(context, CacheCleaner.lastCleanedText(context)))
        }
    }

    companion object {
        const val ACTION_CLEAR_CACHE =
            "com.neelkuhok.phonecleaner.widget.ACTION_CLEAR_CACHE"
    }
}
