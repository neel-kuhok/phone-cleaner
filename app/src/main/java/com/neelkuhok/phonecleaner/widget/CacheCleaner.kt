package com.neelkuhok.phonecleaner.widget

import android.content.Context
import java.io.File
import java.util.Locale

/**
 * Honest cache cleaning: only this app's own cache/temp files can be
 * deleted by the app itself. Other apps' cache needs Settings (or root),
 * and the UI says so plainly instead of faking a bigger cleanup.
 */
object CacheCleaner {

    /** Deletes this app's own cache + temp files. Returns bytes freed. */
    fun clearOwnCache(context: Context): Long {
        var freed = 0L
        val dirs = listOfNotNull(
            context.cacheDir,
            context.externalCacheDir,
            context.codeCacheDir,
        )
        dirs.forEach { dir -> freed += deleteContents(dir) }
        return freed
    }

    private fun deleteContents(dir: File): Long {
        var freed = 0L
        dir.listFiles()?.forEach { file ->
            freed += if (file.isDirectory) {
                val inner = deleteContents(file)
                file.delete()
                inner
            } else {
                val size = file.length()
                if (file.delete()) size else 0L
            }
        }
        return freed
    }

    fun saveLastCleaned(context: Context, freed: Long) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_FREED, freed)
            .putLong(KEY_LAST_TIME, System.currentTimeMillis())
            .apply()
    }

    fun lastCleanedText(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val time = prefs.getLong(KEY_LAST_TIME, 0L)
        if (time == 0L) return "এক ট্যাপেই ক্যাশ পরিষ্কার 🧹"
        val freed = prefs.getLong(KEY_LAST_FREED, 0L)
        return "শেষ পরিষ্কার: ${formatBytes(freed)} মুক্ত ✨"
    }

    fun formatBytes(bytes: Long): String = when {
        bytes >= 1_000_000_000 -> String.format(Locale.ENGLISH, "%.1f GB", bytes / 1e9)
        bytes >= 1_000_000 -> String.format(Locale.ENGLISH, "%.1f MB", bytes / 1e6)
        bytes >= 1_000 -> String.format(Locale.ENGLISH, "%.1f KB", bytes / 1e3)
        else -> "$bytes B"
    }

    private const val PREFS = "cleaner_widget"
    private const val KEY_LAST_FREED = "last_freed_bytes"
    private const val KEY_LAST_TIME = "last_clean_time"
}
