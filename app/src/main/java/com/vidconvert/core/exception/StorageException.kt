package com.vidconvert.core.exception

/**
 * Storage-specific exceptions separate from conversion errors.
 */
sealed class StorageException(message: String) : RuntimeException(message) {

    /** MediaStore insert returned null URI */
    class MediaStoreInsertFailed :
        StorageException("Failed to create output file in MediaStore.")

    /** Could not open output stream to write converted file */
    class OutputStreamFailed :
        StorageException("Failed to open output stream. Storage may be full.")

    /** Source file disappeared between validation and conversion start */
    class SourceFileDisappeared :
        StorageException("Source file disappeared before conversion could start.")
}
