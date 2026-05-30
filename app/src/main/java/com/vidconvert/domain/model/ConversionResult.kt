package com.vidconvert.domain.model

/**
 * Simple wrapper for a completed conversion result.
 * Passed between ConvertScreen → ResultScreen via navigation.
 */
data class ConversionResult(
    val outputPath: String,
    val outputSizeBytes: Long,
    val durationMs: Long,
    val originalFormat: String
)
