package com.vidconvert.data.repository

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.vidconvert.core.exception.ConversionException
import com.vidconvert.core.util.FileUtils
import com.vidconvert.data.source.FFmpegDataSource
import com.vidconvert.domain.model.ConversionProgress
import com.vidconvert.domain.model.VideoFile
import com.vidconvert.domain.repository.ConversionRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Production implementation of [ConversionRepository].
 *
 * Reads video metadata via [ContentResolver], validates with [FFmpegDataSource],
 * executes FFmpeg, then moves the result to public Movies storage.
 */
@Singleton
class ConversionRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val ffmpegDataSource: FFmpegDataSource
) : ConversionRepository {

    /**
     * Full pipeline: validate → prepare output path → convert → move to Movies.
     * Emits [ConversionProgress] states as a cold Flow.
     */
    override fun validateAndConvert(video: VideoFile): Flow<ConversionProgress> =
        callbackFlow {
            // ── 1. Validate ────────────────────────────────────────────────
            try {
                ffmpegDataSource.validateFile(video)
            } catch (e: ConversionException) {
                trySend(ConversionProgress.Failed(e))
                close()
                return@callbackFlow
            }

            // ── 2. Prepare output path (cache dir — no permission needed) ──
            val outputFileName = FileUtils.generateOutputFileName(video.name)
            val cachePath = FileUtils.createOutputCacheFile(context, outputFileName)
            ffmpegDataSource.setTotalDuration(video.duration)

            // Resolve and copy the input video to cache dynamically
            val inputPath = prepareInputPath(video.uri) ?: run {
                trySend(ConversionProgress.Failed(ConversionException.FileNotFound()))
                close()
                return@callbackFlow
            }

            Timber.d("Starting conversion: ${video.name} → $cachePath")

            // ── 3. Run FFmpeg asynchronously ───────────────────────────────
            ffmpegDataSource.convert(
                inputPath  = inputPath,
                outputPath = cachePath,
                onProgress = { progress ->
                    trySend(progress)
                },
                onComplete = { success, errorMsg ->
                    // Clean up input cache copy if it was created
                    if (inputPath.startsWith(context.cacheDir.absolutePath)) {
                        FileUtils.safeDelete(inputPath)
                    }
                    if (success) {
                        // ── 4. Move from cache → Movies/VidConvert ─────────
                        try {
                            val finalPath = FileUtils.moveToPublicStorage(
                                context, cachePath, outputFileName
                            )
                            val outputSizeBytes = resolveOutputSize(finalPath)
                            trySend(ConversionProgress.Success(finalPath, outputSizeBytes))
                            Timber.i("Conversion complete → $finalPath")
                        } catch (e: Exception) {
                            Timber.e(e, "Failed to move output file")
                            trySend(
                                ConversionProgress.Failed(
                                    ConversionException.OutputWriteFailed()
                                )
                            )
                        }
                    } else {
                        when (errorMsg) {
                            "CANCELLED" -> trySend(ConversionProgress.Cancelled)
                            else -> trySend(
                                ConversionProgress.Failed(
                                    ConversionException.ConversionFailed(
                                        errorMsg ?: "Unknown FFmpeg error"
                                    )
                                )
                            )
                        }
                    }
                    close()
                }
            )

            awaitClose {
                // Flow was cancelled externally — clean up
                Timber.d("Flow closed — cancelling FFmpeg if running")
                ffmpegDataSource.cancelConversion()
                if (inputPath.startsWith(context.cacheDir.absolutePath)) {
                    FileUtils.safeDelete(inputPath)
                }
            }
        }

    override fun cancelConversion() {
        ffmpegDataSource.cancelConversion()
    }

    /**
     * Extracts video metadata from [uri] using [ContentResolver].
     * Queries MediaStore columns: name, size, duration, width, height.
     * Falls back gracefully if some columns are missing.
     */
    override suspend fun getVideoInfo(uri: Uri): VideoFile? = withContext(Dispatchers.IO) {
        try {
            val projection = arrayOf(
                OpenableColumns.DISPLAY_NAME,
                OpenableColumns.SIZE,
                MediaStore.Video.Media.DURATION,
                MediaStore.Video.Media.WIDTH,
                MediaStore.Video.Media.HEIGHT
            )

            context.contentResolver.query(uri, projection, null, null, null)
                ?.use { cursor -> extractVideoFile(cursor, uri) }
        } catch (e: Exception) {
            Timber.e(e, "Failed to query video info for $uri")
            null
        }
    }

    // ── Private helpers ────────────────────────────────────────────────────────

    private fun extractVideoFile(cursor: Cursor, uri: Uri): VideoFile? {
        if (!cursor.moveToFirst()) return null

        val name     = cursor.getStringOrNull(OpenableColumns.DISPLAY_NAME) ?: "unknown.mp4"
        val size     = cursor.getLongOrNull(OpenableColumns.SIZE) ?: 0L
        val duration = cursor.getLongOrNull(MediaStore.Video.Media.DURATION) ?: 0L
        val width    = cursor.getIntOrNull(MediaStore.Video.Media.WIDTH) ?: 0
        val height   = cursor.getIntOrNull(MediaStore.Video.Media.HEIGHT) ?: 0

        val format = name.substringAfterLast('.', "").lowercase()
        val resolution = if (width > 0 && height > 0) "${width}x${height}" else "Unknown"

        // Resolve absolute path (no cache copy here — just database resolution or fallback)
        val absolutePath = resolveLegacyPathOnly(uri) ?: uri.toString()

        return VideoFile(
            uri          = uri,
            name         = name,
            size         = size,
            duration     = duration,
            format       = format,
            resolution   = resolution,
            absolutePath = absolutePath
        )
    }

    /**
     * Resolves a content:// URI to an absolute legacy path if it exists on disk.
     * Does NOT copy to cache.
     */
    private fun resolveLegacyPathOnly(uri: Uri): String? {
        try {
            val projection = arrayOf(MediaStore.Video.Media.DATA)
            context.contentResolver.query(uri, projection, null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                        if (idx >= 0) {
                            val path = cursor.getString(idx)
                            if (!path.isNullOrBlank() && File(path).exists()) {
                                return path
                            }
                        }
                    }
                }
        } catch (e: Exception) {}
        return null
    }

    /**
     * Resolves and prepares the input video file path for FFmpeg.
     * Copies the content URI to a temporary cache file if direct reading is restricted.
     */
    private fun prepareInputPath(uri: Uri): String? {
        // If it's already a direct file path, return it
        if (uri.scheme == "file" || uri.path?.startsWith("/") == true) {
            return uri.path
        }

        // Strategy 1: MediaStore DATA column (only for API < 29)
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q) {
            val legacyPath = resolveLegacyPathOnly(uri)
            if (legacyPath != null) {
                Timber.d("Resolved path via DATA: $legacyPath")
                return legacyPath
            }
        }

        // Strategy 2: Copy to cache (scoped storage fallback)
        return try {
            val ext = uri.lastPathSegment?.substringAfterLast('.') ?: "mp4"
            val cacheFile = File(context.cacheDir, "input_${System.currentTimeMillis()}.$ext")
            context.contentResolver.openInputStream(uri)?.use { input ->
                cacheFile.outputStream().use { output -> input.copyTo(output) }
            }
            if (cacheFile.exists()) {
                Timber.d("Resolved path via cache copy: ${cacheFile.absolutePath}")
                cacheFile.absolutePath
            } else null
        } catch (e: Exception) {
            Timber.e(e, "Cache copy fallback failed")
            null
        }
    }

    private fun resolveOutputSize(path: String): Long {
        return try {
            if (path.startsWith("content://")) {
                context.contentResolver.query(
                    Uri.parse(path),
                    arrayOf(OpenableColumns.SIZE),
                    null, null, null
                )?.use { c ->
                    if (c.moveToFirst()) c.getLongOrNull(OpenableColumns.SIZE) ?: 0L else 0L
                } ?: 0L
            } else {
                File(path).length()
            }
        } catch (e: Exception) { 0L }
    }

    // ── Cursor extension helpers ───────────────────────────────────────────────

    private fun Cursor.getStringOrNull(column: String): String? {
        val idx = getColumnIndex(column)
        return if (idx >= 0) getString(idx) else null
    }

    private fun Cursor.getLongOrNull(column: String): Long? {
        val idx = getColumnIndex(column)
        return if (idx >= 0) getLong(idx) else null
    }

    private fun Cursor.getIntOrNull(column: String): Int? {
        val idx = getColumnIndex(column)
        return if (idx >= 0) getInt(idx) else null
    }
}
