package com.vidconvert.core.extension

import android.net.Uri
import java.io.File

/** Returns the file extension (lowercase, no dot). E.g. "mkv" */
fun String.fileExtension(): String =
    substringAfterLast('.', "").lowercase().trim()

/** Converts bytes to a human-readable string. E.g. "234.5 MB" */
fun Long.toReadableSize(): String = when {
    this >= 1_073_741_824L -> String.format("%.2f GB", this / 1_073_741_824.0)
    this >= 1_048_576L     -> String.format("%.1f MB", this / 1_048_576.0)
    this >= 1_024L         -> String.format("%.0f KB", this / 1_024.0)
    else                   -> "$this B"
}

/** Sanitizes a file name — strips all non-safe characters */
fun String.sanitizeFileName(): String =
    replace(Regex("[^a-zA-Z0-9._-]"), "_")
        .take(100)
        .trimEnd('.')
        .ifBlank { "converted_video" }

/** Returns true if the extension is in the supported video formats set */
fun String.isSupportedVideoFormat(): Boolean =
    fileExtension() in setOf(
        "mkv", "avi", "mov", "hevc", "3gp", "flv",
        "webm", "wmv", "mpeg", "mpg", "ts", "vob",
        "m4v", "rmvb", "divx", "xvid", "asf", "ogv"
    )

/** Returns just the filename part of a URI path */
fun Uri.fileName(): String =
    lastPathSegment?.substringAfterLast('/') ?: "unknown"
