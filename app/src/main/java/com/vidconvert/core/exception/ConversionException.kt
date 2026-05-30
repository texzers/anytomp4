package com.vidconvert.core.exception

/**
 * Sealed hierarchy of all conversion-related errors.
 * Each subclass carries a user-friendly message suitable for display in the UI.
 */
sealed class ConversionException(message: String) : RuntimeException(message) {

    /** Input format is not in the supported list */
    class UnsupportedFormat(format: String) :
        ConversionException("Format '$format' is not supported. Try MKV, AVI, MOV, WEBM, FLV, etc.")

    /** Device doesn't have enough free storage for the output */
    class InsufficientStorage(required: Long, available: Long) :
        ConversionException("Need ${required}MB but only ${available}MB is available. Free up storage and try again.")

    /** Input file is larger than the configured limit */
    class FileTooLarge(maxMb: Int) :
        ConversionException("File exceeds the maximum allowed size of ${maxMb}MB.")

    /** FFmpeg returned a non-zero exit code */
    class ConversionFailed(reason: String) :
        ConversionException("Conversion failed: $reason")

    /** Storage permission was not granted by the user */
    class PermissionDenied :
        ConversionException("Storage permission is required to read and save videos.")

    /** The file URI could not be resolved to an actual file */
    class FileNotFound :
        ConversionException("The selected file could not be found. It may have been moved or deleted.")

    /** Writing the output MP4 to disk failed */
    class OutputWriteFailed :
        ConversionException("Could not write output file. Please check your storage space.")

    /** Conversion was cancelled by the user */
    class Cancelled :
        ConversionException("Conversion was cancelled.")
}
