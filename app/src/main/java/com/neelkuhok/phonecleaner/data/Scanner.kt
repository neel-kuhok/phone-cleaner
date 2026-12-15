package com.neelkuhok.phonecleaner.data

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import java.io.File

object Scanner {

    fun storageInfo(): StorageInfo {
        val stat = StatFs(Environment.getDataDirectory().path)
        return StorageInfo(stat.totalBytes, stat.availableBytes)
    }

    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(), context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun lastUsedMap(context: Context): Map<String, Long> {
        if (!hasUsageAccess(context)) return emptyMap()
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val stats = usm.queryUsageStats(
            UsageStatsManager.INTERVAL_YEARLY, now - 365L * 24 * 3600 * 1000, now)
        return stats.associate { it.packageName to it.lastTimeUsed }
    }

    /** ALL installed apps: user, system, hidden, disabled. */
    fun scanApps(context: Context): List<AppEntry> {
        val pm = context.packageManager
        val lastUsed = lastUsedMap(context)
        val flags = PackageManager.GET_META_DATA or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N)
                PackageManager.MATCH_DISABLED_COMPONENTS else 0
        @Suppress("DEPRECATION")
        val packages = pm.getInstalledPackages(flags)
        return packages.mapNotNull { pkg ->
            val app = pkg.applicationInfo ?: return@mapNotNull null
            if (pkg.packageName == context.packageName) return@mapNotNull null
            val isSystem = (app.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                (app.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            val apkSize = try { File(app.sourceDir).length() } catch (e: Exception) { 0L }
            AppEntry(
                name = pm.getApplicationLabel(app).toString(),
                packageName = pkg.packageName,
                icon = try { pm.getApplicationIcon(app) } catch (e: Exception) { null },
                isSystem = isSystem,
                isEnabled = app.enabled,
                apkSizeBytes = apkSize,
                lastUsedMs = lastUsed[pkg.packageName],
                firstInstallMs = pkg.firstInstallTime,
            )
        }.sortedByDescending { it.apkSizeBytes }
    }

    /**
     * Large media files via MediaStore (needs media permission).
     * Returns files >= [minBytes], biggest first.
     */
    fun scanLargeFiles(context: Context, minBytes: Long = 10L * 1024 * 1024): List<FileEntry> {
        val results = mutableListOf<FileEntry>()
        // NOTE: URIs must come from a concrete collection (Images/Video/
        // Audio/Downloads). MediaStore.Files URIs make
        // MediaStore.createDeleteRequest() throw and crash the app.
        val collections = buildList {
            add(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL))
            add(MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL))
            add(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL))
            }
        }
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
            MediaStore.Files.FileColumns.MIME_TYPE,
            MediaStore.Files.FileColumns.RELATIVE_PATH,
        )
        for (collection in collections) {
            try {
                context.contentResolver.query(
                    collection, projection,
                    "${MediaStore.Files.FileColumns.SIZE} >= ?",
                    arrayOf(minBytes.toString()),
                    "${MediaStore.Files.FileColumns.SIZE} DESC",
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                    val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                    val modCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)
                    val mimeCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.MIME_TYPE)
                    val pathCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.RELATIVE_PATH)
                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        results += FileEntry(
                            uri = android.content.ContentUris.withAppendedId(collection, id),
                            name = cursor.getString(nameCol) ?: "file-$id",
                            sizeBytes = cursor.getLong(sizeCol),
                            modifiedMs = cursor.getLong(modCol) * 1000,
                            mimeType = if (mimeCol >= 0) cursor.getString(mimeCol) else null,
                            relativePath = if (pathCol >= 0) cursor.getString(pathCol) else null,
                        )
                    }
                }
            } catch (e: SecurityException) {
                // Permission not granted yet; UI asks for it.
            }
        }
        return results.distinctBy { it.uri }.sortedByDescending { it.sizeBytes }
    }

    /** Old files sitting in Download (90+ days), any size >= 1 MB. */
    fun scanOldDownloads(context: Context): List<FileEntry> {
        val cutoff = System.currentTimeMillis() - 90L * 24 * 3600 * 1000
        return scanLargeFiles(context, minBytes = 1L * 1024 * 1024).filter {
            (it.relativePath?.contains("Download", ignoreCase = true) == true) &&
                it.modifiedMs in 1 until cutoff
        }
    }

    private val tempExtensions = listOf(
        ".tmp", ".temp", ".log", ".bak", ".part", ".crdownload", ".thumb", ".cache")

    /**
     * Junk scan (accessible files only, via MediaStore concrete
     * collections so delete-consent URIs stay valid):
     * temp/log/backup/partial files, empty (0-byte) files, old .apk
     * installers in Downloads, old downloads, duplicate extras.
     * Other apps' private cache is NOT reachable without root and is
     * never claimed as cleaned.
     */
    fun scanJunk(context: Context): JunkResult {
        val temp = mutableListOf<FileEntry>()
        val installers = mutableListOf<FileEntry>()
        val collections = buildList {
            add(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL))
            add(MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL))
            add(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL))
            }
        }
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
            MediaStore.Files.FileColumns.MIME_TYPE,
            MediaStore.Files.FileColumns.RELATIVE_PATH,
        )
        // Temp-ish names or empty files, in any concrete collection.
        val likeClauses = tempExtensions.joinToString(" OR ") {
            "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ?"
        }
        val selection = "($likeClauses) OR ${MediaStore.Files.FileColumns.SIZE} = 0" +
            " OR ${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ?"
        val args = (tempExtensions.map { "%$it" } + "%.apk").toTypedArray()
        for (collection in collections) {
            try {
                context.contentResolver.query(
                    collection, projection, selection, args,
                    "${MediaStore.Files.FileColumns.SIZE} DESC",
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                    val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                    val modCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)
                    val mimeCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.MIME_TYPE)
                    val pathCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.RELATIVE_PATH)
                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        val name = cursor.getString(nameCol) ?: "file-$id"
                        val lower = name.lowercase()
                        val path = if (pathCol >= 0) cursor.getString(pathCol) else null
                        val entry = FileEntry(
                            uri = android.content.ContentUris.withAppendedId(collection, id),
                            name = name,
                            sizeBytes = cursor.getLong(sizeCol),
                            modifiedMs = cursor.getLong(modCol) * 1000,
                            mimeType = if (mimeCol >= 0) cursor.getString(mimeCol) else null,
                            relativePath = path,
                        )
                        when {
                            lower.endsWith(".apk") &&
                                path?.contains("Download", ignoreCase = true) == true ->
                                installers += entry.copy(category = "পুরানো APK")
                            entry.sizeBytes == 0L ->
                                temp += entry.copy(category = "খালি ফাইল")
                            tempExtensions.any { lower.endsWith(it) } ->
                                temp += entry.copy(category = "Temp ফাইল")
                        }
                    }
                }
            } catch (e: SecurityException) {
                // Permission not granted yet; UI asks for it.
            } catch (e: Exception) {
                // One bad collection must not kill the whole junk scan.
            }
        }
        val large = scanLargeFiles(context)
        return JunkResult(
            tempFiles = temp.distinctBy { it.uri },
            oldInstallers = installers.distinctBy { it.uri },
            oldDownloads = scanOldDownloads(context)
                .map { it.copy(category = "পুরানো ডাউনলোড") },
            duplicateExtras = findDuplicates(large)
                .flatMap { it.drop(1) }
                .map { it.copy(category = "ডুপ্লিকেট") },
        )
    }

    /** Duplicate-ish: same size + same extension, different name. */
    fun findDuplicates(files: List<FileEntry>): List<List<FileEntry>> =
        files.groupBy { it.sizeBytes to (it.name.substringAfterLast('.', "").lowercase()) }
            .values.filter { it.size > 1 }
}
