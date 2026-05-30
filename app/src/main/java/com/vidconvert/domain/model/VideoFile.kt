package com.vidconvert.domain.model

import android.net.Uri

/**
 * Represents a video file selected by the user.
 * All fields are extracted from MediaStore/ContentResolver — no raw file reads.
 */
data class VideoFile(
    val uri: Uri,
    val name: String,
    val size: Long,           // bytes
    val duration: Long,       // milliseconds
    val format: String,       // e.g. "mkv", "avi" (lowercase, no dot)
    val resolution: String,   // e.g. "1920x1080" (empty string if unknown)
    val absolutePath: String  // real path for FFmpeg — resolved from URI
)
