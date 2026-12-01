package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object FormatUtils {

    private val turkishLocale = Locale.forLanguageTag("tr-TR")

    fun formatDuration(durationMs: Long): String {
        val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatFileSize(bytes: Long): String {
        val safeBytes = bytes.coerceAtLeast(0L)
        return when {
            safeBytes < 1024L -> "$safeBytes B"
            safeBytes < 1024L * 1024L -> String.format(turkishLocale, "%.1f KB", safeBytes / 1024.0)
            else -> String.format(turkishLocale, "%.2f MB", safeBytes / (1024.0 * 1024.0))
        }
    }

    fun formatRelativeDate(timestampMs: Long): String {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply { timeInMillis = timestampMs }
        val timeFormat = SimpleDateFormat("HH:mm", turkishLocale)
        val dateFormat = SimpleDateFormat("d MMM, HH:mm", turkishLocale)

        val sameYear = now.get(Calendar.YEAR) == target.get(Calendar.YEAR)
        val dayDiff = now.get(Calendar.DAY_OF_YEAR) - target.get(Calendar.DAY_OF_YEAR)

        return when {
            sameYear && dayDiff == 0 -> "Bugün, ${timeFormat.format(Date(timestampMs))}"
            sameYear && dayDiff == 1 -> "Dün, ${timeFormat.format(Date(timestampMs))}"
            else -> dateFormat.format(Date(timestampMs))
        }
    }

    fun formatFileTimestamp(timestampMs: Long): String {
        return SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(timestampMs))
    }

    fun formatDefaultTitle(directionLabel: String, timestampMs: Long): String {
        val clock = SimpleDateFormat("HH:mm", turkishLocale).format(Date(timestampMs))
        return "$directionLabel • $clock"
    }
}
