package com.vidconvert.data.source

import android.content.Context
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode
import com.arthenica.ffmpegkit.Statistics
import com.vidconvert.core.exception.ConversionException
import com.vidconvert.core.util.FileUtils
import com.vidconvert.domain.model.ConversionProgress
import com.vidconvert.domain.model.VideoFile
import dagger.hilt.android.qualifiers.ApplicationContext
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Low-level FFmpeg wrapper.
 * Bridges the FFmpegKit callback API into Kotlin callback style consumed by the repository.
 *
 * All conversion happens on FFmpegKit's own internal thread pool — never blocks UI.
 * Space complexity: O(1) — FFmpeg streams the file; no full-video RAM allocation.
 */
@Singleton
class FFmpegDataSource @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        const val MAX_FILE_SIZE_MB = 500
        const val OUTPUT_DIR = "VidConvert"

        val SUPPORTED_FORMATS = setOf(
            "mkv", "avi", "mov", "hevc", "3gp", "flv",
            "webm", "wmv", "mpeg", "mpg", "ts", "vob",
            "m4v", "rmvb", "divx", "xvid", "asf", "ogv"
        )
    }

    /** Duration of the current video in seconds — used for percent calculation */
    @Volatile private var totalDurationSec: Float = 0f

    /** Stores the current output cache path so it can be deleted on cancel */
    @Volatile private var currentOutputPath: String? = null

    /** Stores the active FFmpeg session so we can cancel it specifically */
    @Volatile private var activeSession: com.arthenica.ffmpegkit.FFmpegSession? = null

    /**
     * Starts async FFmpeg conversion.
     *
     * Command breakdown:
     *   -y               → overwrite output without asking
     *   -i <input>       → input file path
     *   -c:v libx264     → H.264 video codec (universally compatible)
     *   -preset fast     → good speed / quality balance
     *   -crf 23          → constant rate factor (18=best, 28=smallest)
     *   -c:a aac         → AAC audio codec
     *   -b:a 128k        → standard audio bitrate
     *   -movflags +faststart → MP4 header at front (stream-ready)
     *   -max_muxing_queue_size 1024 → prevents queue overflow on complex streams
     */
    fun convert(
        inputPath: String,
        outputPath: String,
        onProgress: (ConversionProgress.Converting) -> Unit,
        onComplete: (success: Boolean, errorMessage: String?) -> Unit
    ) {
        currentOutputPath = outputPath

        val command = arrayOf(
            "-y",
            "-i", inputPath,
            "-c:v", "mpeg4",
            "-qscale:v", "5",
            "-c:a", "aac",
            "-b:a", "128k",
            "-movflags", "+faststart",
            "-max_muxing_queue_size", "1024",
            outputPath
        )

        Timber.d("FFmpeg command: ${command.joinToString(" ")}")

        activeSession = FFmpegKit.executeWithArgumentsAsync(
            command,
            { session ->
                activeSession = null
                val rc = session.returnCode
                when {
                    ReturnCode.isSuccess(rc) -> {
                        Timber.i("FFmpeg: success")
                        onComplete(true, null)
                    }
                    ReturnCode.isCancel(rc) -> {
                        Timber.i("FFmpeg: cancelled")
                        onComplete(false, "CANCELLED")
                    }
                    else -> {
                        val logs = session.logsAsString ?: ""
                        Timber.e("FFmpeg failed:\n$logs")
                        onComplete(false, parseFFmpegError(logs))
                    }
                }
            },
            { log ->
                Timber.v("FFmpeg log: ${log.message?.trim()}")
            },
            { stats ->
                val progress = buildProgress(stats)
                onProgress(progress)
            }
        )
    }

    /** Cancels the active FFmpeg session and deletes the incomplete output file */
    fun cancelConversion() {
        val session = activeSession
        if (session != null) {
            FFmpegKit.cancel(session.sessionId)
            activeSession = null
        } else {
            FFmpegKit.cancel()
        }
        currentOutputPath?.let { FileUtils.safeDelete(it) }
        currentOutputPath = null
        Timber.i("FFmpeg: conversion cancelled and output cleaned")
    }

    /** Sets total video duration so progress percent can be calculated */
    fun setTotalDuration(durationMs: Long) {
        totalDurationSec = (durationMs / 1000f).coerceAtLeast(1f)
    }

    /**
     * Validates the file before conversion.
     * Throws [ConversionException] with a user-friendly message on failure.
     * O(1) — metadata-only checks, no file scanning.
     */
    fun validateFile(file: VideoFile) {
        // Format check
        val format = file.format.lowercase().trim()
        if (format !in SUPPORTED_FORMATS) {
            throw ConversionException.UnsupportedFormat(format)
        }

        // Size check
        val fileSizeMb = file.size / (1024L * 1024L)
        if (fileSizeMb > MAX_FILE_SIZE_MB) {
            throw ConversionException.FileTooLarge(MAX_FILE_SIZE_MB)
        }

        // Storage check (require file size + 100 MB buffer for output)
        val available = FileUtils.getAvailableStorageMb()
        val required = fileSizeMb + 100L
        if (required > available) {
            throw ConversionException.InsufficientStorage(required, available)
        }
    }

    // ── Private helpers ────────────────────────────────────────────────────────

    private fun buildProgress(stats: Statistics): ConversionProgress.Converting {
        val timeMs = stats.time.toLong().coerceAtLeast(0L)
        val speed  = if (stats.speed > 0f) String.format("%.1fx", stats.speed) else "..."
        val pct    = if (totalDurationSec > 0f) {
            ((timeMs / 1000f) / totalDurationSec * 100f).toInt().coerceIn(0, 99)
        } else 0
        return ConversionProgress.Converting(
            percent     = pct,
            timeElapsed = timeMs,
            speed       = speed
        )
    }

    private fun parseFFmpegError(logs: String): String {
        val lastLines = logs.lines().filter { it.isNotBlank() }.takeLast(3).joinToString("\n")
        val mainError = when {
            logs.contains("No such file", ignoreCase = true)       -> "Input file not found"
            logs.contains("Invalid data", ignoreCase = true)       -> "File appears to be corrupted"
            logs.contains("Permission denied", ignoreCase = true)  -> "Permission denied to read file"
            logs.contains("out of memory", ignoreCase = true)      -> "Not enough memory to convert this file"
            logs.contains("codec not found", ignoreCase = true)    -> "Required codec is not available"
            logs.contains("Invalid option", ignoreCase = true)     -> "FFmpeg configuration error"
            logs.contains("Conversion failed", ignoreCase = true)  -> "Conversion failed unexpectedly"
            else -> "Conversion failed"
        }
        return "$mainError. Details:\n$lastLines"
    }
}
