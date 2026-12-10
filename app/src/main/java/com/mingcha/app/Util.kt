package com.mingcha.app

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatDuration(ms: Long): String {
    if (ms <= 0) return "0 分钟"
    val minutes = ms / 60_000
    return when {
        minutes < 1 -> "不到 1 分钟"
        minutes < 60 -> "$minutes 分钟"
        else -> "${minutes / 60} 小时 ${minutes % 60} 分"
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val kb = bytes / 1024.0
    return when {
        kb < 1 -> "$bytes B"
        kb < 1024 -> String.format(Locale.US, "%.0f KB", kb)
        kb / 1024.0 >= 1024 -> String.format(Locale.US, "%.1f GB", kb / 1024.0 / 1024.0)
        kb / 1024.0 >= 100 -> String.format(Locale.US, "%.0f MB", kb / 1024.0)
        else -> String.format(Locale.US, "%.1f MB", kb / 1024.0)
    }
}

fun formatDate(ts: Long): String {
    if (ts <= 0) return "未知"
    return SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date(ts))
}

/** 版本号以系统记录为准，避免界面里写死一份、发版时忘了改。 */
fun appVersion(context: Context): String = try {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "—"
} catch (e: Exception) {
    "—"
}
