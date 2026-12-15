package com.neelkuhok.phonecleaner.widget

import android.content.Context
import java.io.File
import java.util.Locale

/**
 * Honest junk cleaning. The widget tap clears this app's own temp/cache
 * and empty folders it can reach, then opens the app's junk scan for
 * everything else (temp files, old downloads/APKs, duplicates — deleted
 * only after the user's MediaStore confirmation). Other apps' private
 * cache cannot be deleted without root and is never claimed as cleaned.
 */
object JunkCleaner {

    /**
     * Deletes this app's own temp/cache + empty folders where accessible.
     * Returns bytes freed.
     */
    fun clearOwnJunk(context: Context): Long {
        var freed = 0L
        val dirs = listOfNotNull(
            context.cacheDir,
            context.externalCacheDir,
            context.codeCacheDir,
        )
        dirs.forEach { dir -> freed += deleteContents(dir) }
        // Empty folders we are allowed to touch (app dirs + public
        // Download/DCIM when the system lets us list them).
        val roots = buildList {
            context.getExternalFilesDirs(null).filterNotNull().forEach { add(it) }
            @Suppress("DEPRECATION")
            add(android.os.Environment.getExternalStoragePublicDirectory(
                android.os.Environment.DIRECTORY_DOWNLOADS))
            @Suppress("DEPRECATION")
            add(android.os.Environment.getExternalStoragePublicDirectory(
                android.os.Environment.DIRECTORY_DCIM))
        }
        roots.forEach { root -> runCatching { deleteEmptyFolders(root, isRoot = true) } }
        return freed
    }

    /** Deletes empty sub-folders under [dir]; never deletes [dir] itself. */
    private fun deleteEmptyFolders(dir: File, isRoot: Boolean = false) {
        val children = dir.listFiles() ?: return
        children.filter { it.isDirectory }.forEach { deleteEmptyFolders(it) }
        if (!isRoot && (dir.listFiles()?.isEmpty() == true)) dir.delete()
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
        if (time == 0L) return "এক ট্যাপেই জাঙ্ক পরিষ্কার 🧹"
        val freed = prefs.getLong(KEY_LAST_FREED, 0L)
        return "শেষ জাঙ্ক পরিষ্কার: ${formatBytes(freed)} মুক্ত ✨"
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
