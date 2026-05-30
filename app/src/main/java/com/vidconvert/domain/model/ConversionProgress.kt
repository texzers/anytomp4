package com.vidconvert.domain.model

import com.vidconvert.core.exception.ConversionException

/**
 * Sealed class representing all possible states of a video conversion.
 * Used as the Flow emission type from ConvertVideoUseCase.
 */
sealed class ConversionProgress {

    /** No conversion in progress — initial state */
    object Idle : ConversionProgress()

    /** Validating file + setting up FFmpeg — usually <1 second */
    object Preparing : ConversionProgress()

    /**
     * FFmpeg is actively encoding.
     * @param percent    Progress 0–99 (100 is only emitted via Success)
     * @param timeElapsed Milliseconds of video processed so far
     * @param speed      Encoding speed relative to real-time (e.g. "2.5x")
     */
    data class Converting(
        val percent: Int,
        val timeElapsed: Long,
        val speed: String
    ) : ConversionProgress()

    /**
     * Conversion completed successfully.
     * @param outputPath  Absolute path or content URI string of the output MP4
     * @param outputSizeBytes  File size of the result
     */
    data class Success(
        val outputPath: String,
        val outputSizeBytes: Long = 0L
    ) : ConversionProgress()

    /** Conversion failed with a typed exception containing a user-friendly message */
    data class Failed(val error: ConversionException) : ConversionProgress()

    /** User pressed Cancel — output file has been deleted */
    object Cancelled : ConversionProgress()
}
