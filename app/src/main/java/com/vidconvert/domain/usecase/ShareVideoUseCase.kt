package com.vidconvert.domain.usecase

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.vidconvert.core.exception.ConversionException
import dagger.hilt.android.qualifiers.ApplicationContext
import timber.log.Timber
import java.io.File
import javax.inject.Inject

/**
 * Shares the converted MP4 using Android's native share sheet.
 * Uses FileProvider to expose the file URI safely — raw paths are never sent to other apps.
 */
class ShareVideoUseCase @Inject constructor(
    @ApplicationContext private val context: Context
) {
    operator fun invoke(filePath: String) {
        try {
            val uri = if (filePath.startsWith("content://")) {
                Uri.parse(filePath)
            } else {
                val file = File(filePath)
                if (!file.exists()) throw ConversionException.FileNotFound()
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
            }

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "video/mp4"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            context.startActivity(
                Intent.createChooser(shareIntent, "Share Video via")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: ConversionException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Share failed")
            throw ConversionException.ConversionFailed("Could not share file: ${e.message}")
        }
    }
}

