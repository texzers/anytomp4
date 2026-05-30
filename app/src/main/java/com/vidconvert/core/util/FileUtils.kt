package com.vidconvert.core.util

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import com.vidconvert.core.exception.StorageException
import com.vidconvert.data.source.FFmpegDataSource
import timber.log.Timber
import java.io.File
import java.io.InputStream
import java.io.OutputStream

object FileUtils {

    /**
     * Creates the output MP4 file path inside the app's cache dir.
     * Cache dir is app-private — no permission needed on any API level.
     * Returns absolute path string for FFmpeg to write to.
     */
    fun createOutputCacheFile(context: Context, fileName: String): String {
        val dir = File(context.cacheDir, FFmpegDataSource.OUTPUT_DIR).apply { mkdirs() }
        val outputFile = File(dir, fileName)
        // Remove stale file if it exists
        if (outputFile.exists()) outputFile.delete()
        return outputFile.absolutePath
    }

    /**
     * Moves completed MP4 from cache to Movies/VidConvert using the right API:
     * - API 29+: MediaStore (scoped storage)
     * - API < 29: Direct file copy to public Movies directory
     *
     * Returns the final Uri or absolute path as a String.
     */
    fun moveToPublicStorage(
        context: Context,
        cacheFilePath: String,
        outputFileName: String
    ): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            moveViaMediaStore(context, cacheFilePath, outputFileName)
        } else {
            moveToLegacyMovies(cacheFilePath, outputFileName)
        }
    }

    private fun moveViaMediaStore(
        context: Context,
        cacheFilePath: String,
        outputFileName: String
    ): String {
        val contentValues = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, outputFileName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/${FFmpegDataSource.OUTPUT_DIR}")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }

        val uri: Uri = context.contentResolver.insert(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI, contentValues
        ) ?: throw StorageException.MediaStoreInsertFailed()

        try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                File(cacheFilePath).inputStream().use { it.copyTo(out) }
            } ?: throw StorageException.OutputStreamFailed()

            contentValues.clear()
            contentValues.put(MediaStore.Video.Media.IS_PENDING, 0)
            context.contentResolver.update(uri, contentValues, null, null)

            Timber.d("Moved to MediaStore: $uri")
            return uri.toString()
        } catch (e: Exception) {
            // Rollback the MediaStore entry on failure
            context.contentResolver.delete(uri, null, null)
            throw e
        } finally {
            File(cacheFilePath).delete()
        }
    }

    private fun moveToLegacyMovies(cacheFilePath: String, outputFileName: String): String {
        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
            FFmpegDataSource.OUTPUT_DIR
        ).apply { mkdirs() }

        val dest = File(dir, outputFileName)
        File(cacheFilePath).copyTo(dest, overwrite = true)
        File(cacheFilePath).delete()
        Timber.d("Moved to legacy path: ${dest.absolutePath}")
        return dest.absolutePath
    }

    /** Returns available storage in MB */
    fun getAvailableStorageMb(): Long {
        val stat = StatFs(Environment.getExternalStorageDirectory().path)
        return stat.availableBlocksLong * stat.blockSizeLong / (1024L * 1024L)
    }

    /** Generates a safe unique output filename */
    fun generateOutputFileName(inputName: String): String {
        val baseName = inputName.substringBeforeLast(".")
        val sanitized = baseName
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .take(80)
            .trimEnd('.')
            .ifBlank { "video" }
        val timestamp = System.currentTimeMillis()
        return "${sanitized}_${timestamp}.mp4"
    }

    /** Safely deletes a file, logging any error without throwing */
    fun safeDelete(path: String) {
        try {
            val f = File(path)
            if (f.exists()) {
                f.delete()
                Timber.d("Deleted: $path")
            }
        } catch (e: Exception) {
            Timber.w(e, "Could not delete: $path")
        }
    }

    /** Cleans up all stale files in cache/VidConvert older than 24 hours */
    fun cleanOldCacheFiles(context: Context) {
        val dir = File(context.cacheDir, FFmpegDataSource.OUTPUT_DIR)
        if (!dir.exists()) return
        val cutoff = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
        dir.listFiles()?.forEach { f ->
            if (f.lastModified() < cutoff) {
                f.delete()
                Timber.d("Cleaned stale cache: ${f.name}")
            }
        }
    }
}
