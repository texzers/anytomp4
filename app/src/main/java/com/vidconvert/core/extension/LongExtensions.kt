package com.vidconvert.core.extension

import java.util.concurrent.TimeUnit

/** Formats milliseconds as "HH:MM:SS" or "MM:SS" */
fun Long.formatDuration(): String {
    val hours   = TimeUnit.MILLISECONDS.toHours(this)
    val minutes = TimeUnit.MILLISECONDS.toMinutes(this) % 60
    val seconds = TimeUnit.MILLISECONDS.toSeconds(this) % 60
    return if (hours > 0) {
        String.format("%02d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%02d:%02d", minutes, seconds)
    }
}

/** Formats milliseconds as a short human string. E.g. "2h 34m" or "45s" */
fun Long.formatDurationShort(): String {
    val hours   = TimeUnit.MILLISECONDS.toHours(this)
    val minutes = TimeUnit.MILLISECONDS.toMinutes(this) % 60
    val seconds = TimeUnit.MILLISECONDS.toSeconds(this) % 60
    return when {
        hours > 0   -> "${hours}h ${minutes}m"
        minutes > 0 -> "${minutes}m ${seconds}s"
        else        -> "${seconds}s"
    }
}

/** Returns estimated remaining time string given percent done and elapsed ms */
fun estimatedRemainingTime(percentDone: Int, elapsedMs: Long): String {
    if (percentDone <= 0) return "Calculating..."
    val totalEstimated = elapsedMs * 100L / percentDone
    val remaining = (totalEstimated - elapsedMs).coerceAtLeast(0)
    return remaining.formatDurationShort() + " remaining"
}
