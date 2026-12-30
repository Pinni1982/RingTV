package com.example.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

object TimeFormatter {
    private val isoPatterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
    )

    fun parseIsoMillis(iso: String?): Long? {
        if (iso.isNullOrBlank()) return null
        for (pattern in isoPatterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }.parse(iso)?.time
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }

    fun formatRelative(iso: String?): String {
        val millis = parseIsoMillis(iso) ?: return ""
        val now = System.currentTimeMillis()
        val diffSec = (now - millis) / 1000L
        val absSec = abs(diffSec)
        return when {
            absSec < 45 -> "Just now"
            absSec < 3600 -> "${absSec / 60}m ago"
            absSec < 86400 -> "${absSec / 3600}h ago"
            absSec < 604800 -> "${absSec / 86400}d ago"
            else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(millis))
        }
    }

    fun formatExact(iso: String?): String {
        val millis = parseIsoMillis(iso) ?: return iso.orEmpty()
        return SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(millis))
    }

    fun formatClockNow(): String {
        return SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
    }

    fun formatDuration(seconds: Int): String {
        if (seconds <= 0) return ""
        val m = seconds / 60
        val s = seconds % 60
        return if (m > 0) "${m}m ${s}s" else "${s}s"
    }
}
