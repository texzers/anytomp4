package com.vidconvert.domain.usecase

import com.vidconvert.core.exception.ConversionException
import com.vidconvert.domain.model.ConversionProgress
import com.vidconvert.domain.model.VideoFile
import com.vidconvert.domain.repository.ConversionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import timber.log.Timber
import javax.inject.Inject

/**
 * Core use case: validates and converts a video file to MP4.
 *
 * Emission order:
 *   Preparing → Converting(0..99) → Success
 *                                 ↘ Failed
 *                                 ↘ Cancelled
 *
 * Time complexity : O(n) — n = video duration (FFmpeg encodes linearly)
 * Space complexity: O(1) — FFmpeg streams; no full-file RAM load
 */
class ConvertVideoUseCase @Inject constructor(
    private val repository: ConversionRepository
) {
    operator fun invoke(video: VideoFile): Flow<ConversionProgress> = flow {
        emit(ConversionProgress.Preparing)
        repository.validateAndConvert(video).collect { progress ->
            emit(progress)
        }
    }.catch { e ->
        Timber.e(e, "Unexpected error in ConvertVideoUseCase")
        val wrapped = when (e) {
            is ConversionException -> e
            else -> ConversionException.ConversionFailed(
                e.message ?: "Unexpected error occurred"
            )
        }
        emit(ConversionProgress.Failed(wrapped))
    }.flowOn(Dispatchers.IO)
}
