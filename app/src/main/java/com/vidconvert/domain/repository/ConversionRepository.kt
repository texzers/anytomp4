package com.vidconvert.domain.repository

import com.vidconvert.domain.model.ConversionProgress
import com.vidconvert.domain.model.VideoFile
import kotlinx.coroutines.flow.Flow

/**
 * Contract for the conversion pipeline.
 * The data layer (ConversionRepositoryImpl) fulfills this interface.
 */
interface ConversionRepository {

    /**
     * Validates the [video] file, then runs FFmpeg conversion.
     * Emits [ConversionProgress] states: Preparing → Converting → Success/Failed/Cancelled.
     */
    fun validateAndConvert(video: VideoFile): Flow<ConversionProgress>

    /** Cancels any ongoing FFmpeg session immediately */
    fun cancelConversion()

    /**
     * Reads video metadata from [uri] using ContentResolver.
     * Returns null if the URI cannot be resolved.
     */
    suspend fun getVideoInfo(uri: android.net.Uri): VideoFile?
}
