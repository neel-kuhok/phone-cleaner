package com.neelkuhok.phonecleaner.data

import android.graphics.drawable.Drawable
import android.net.Uri

data class AppEntry(
    val name: String,
    val packageName: String,
    val icon: Drawable?,
    val isSystem: Boolean,
    val isEnabled: Boolean,
    val apkSizeBytes: Long,
    val lastUsedMs: Long?,          // null if Usage Access not granted
    val firstInstallMs: Long,
) {
    /** Heuristic: preinstalled, never/rarely used, not a core component. */
    val looksLikeBloat: Boolean
        get() = isSystem && (lastUsedMs == null || lastUsedMs == 0L) &&
            !packageName.startsWith("com.android.") &&
            !packageName.startsWith("com.google.android.gms")
}

data class FileEntry(
    val uri: Uri,
    val name: String,
    val sizeBytes: Long,
    val modifiedMs: Long,
    val mimeType: String?,
    val relativePath: String?,
)

data class StorageInfo(val totalBytes: Long, val freeBytes: Long) {
    val usedBytes: Long get() = totalBytes - freeBytes
    val usedFraction: Float
        get() = if (totalBytes == 0L) 0f else usedBytes.toFloat() / totalBytes
}

fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val units = listOf("KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var i = -1
    while (value >= 1024 && i < units.lastIndex) { value /= 1024; i++ }
    return if (value >= 100) "%.0f %s".format(value, units[i])
    else "%.1f %s".format(value, units[i])
}
