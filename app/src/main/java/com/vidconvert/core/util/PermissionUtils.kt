package com.vidconvert.core.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

object PermissionUtils {

    /**
     * Returns the correct storage permission for the running Android version:
     * - API 33+ : READ_MEDIA_VIDEO
     * - API 24-32 : READ_EXTERNAL_STORAGE
     */
    fun getRequiredStoragePermission(): String = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
            Manifest.permission.READ_MEDIA_VIDEO
        else ->
            Manifest.permission.READ_EXTERNAL_STORAGE
    }

    /** Returns true if the required storage permission is already granted */
    fun hasStoragePermission(context: Context): Boolean {
        val permission = getRequiredStoragePermission()
        return ContextCompat.checkSelfPermission(context, permission) ==
                PackageManager.PERMISSION_GRANTED
    }

    /**
     * Returns true if WRITE_EXTERNAL_STORAGE is needed.
     * Only required for API <= 29; API 29+ uses MediaStore.
     */
    fun needsWritePermission(): Boolean =
        Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q

    fun hasWritePermission(context: Context): Boolean {
        if (!needsWritePermission()) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
    }
}
