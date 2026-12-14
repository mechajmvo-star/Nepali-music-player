package com.nepali.musicplayer.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Format {

    /** 3:07 or 1:02:45 */
    fun time(ms: Long): String {
        val total = ms.coerceAtLeast(0L) / 1000
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        else String.format(Locale.US, "%d:%02d", m, s)
    }

    /** 2 hr 14 min, 42 min, 35 sec */
    fun totalDuration(ms: Long): String {
        val totalMin = ms.coerceAtLeast(0L) / 60_000
        val h = totalMin / 60
        val m = totalMin % 60
        return when {
            h > 0 -> "$h hr $m min"
            m > 0 -> "$m min"
            else -> "${ms / 1000} sec"
        }
    }

    fun songCount(n: Int): String = if (n == 1) "1 song" else "$n songs"

    fun date(epochSeconds: Long): String {
        if (epochSeconds <= 0L) return "Unknown date"
        return SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(epochSeconds * 1000))
    }
}
