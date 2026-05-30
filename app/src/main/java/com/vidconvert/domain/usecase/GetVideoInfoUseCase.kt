package com.vidconvert.domain.usecase

import android.net.Uri
import com.vidconvert.domain.model.VideoFile
import com.vidconvert.domain.repository.ConversionRepository
import timber.log.Timber
import javax.inject.Inject

/**
 * Reads video metadata from a URI without loading the file into memory.
 * Returns null if metadata cannot be extracted (corrupted / removed file).
 *
 * Time complexity : O(1) — single ContentResolver query
 * Space complexity: O(1) — metadata only, no video data
 */
class GetVideoInfoUseCase @Inject constructor(
    private val repository: ConversionRepository
) {
    suspend operator fun invoke(uri: Uri): VideoFile? {
        return try {
            repository.getVideoInfo(uri)
        } catch (e: Exception) {
            Timber.e(e, "Failed to get video info for $uri")
            null
        }
    }
}
