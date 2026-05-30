package com.vidconvert.presentation.screen.result

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import com.vidconvert.core.exception.ConversionException
import com.vidconvert.domain.usecase.ShareVideoUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import timber.log.Timber
import java.io.File
import javax.inject.Inject

data class ResultUiState(
    val shareError: String? = null
)

@HiltViewModel
class ResultViewModel @Inject constructor(
    private val shareVideoUseCase: ShareVideoUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(ResultUiState())
    val uiState: StateFlow<ResultUiState> = _uiState.asStateFlow()

    fun shareVideo(context: Context, outputPath: String) {
        try {
            shareVideoUseCase(outputPath)
        } catch (e: ConversionException) {
            _uiState.value = ResultUiState(shareError = e.message)
            Timber.e(e, "Share failed")
        }
    }

    fun openVideo(context: Context, outputPath: String) {
        try {
            val uri = if (outputPath.startsWith("content://")) {
                Uri.parse(outputPath)
            } else {
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    File(outputPath)
                )
            }
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "video/mp4")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            _uiState.value = ResultUiState(shareError = "No video player found on this device.")
            Timber.e(e, "Open video failed")
        }
    }

    fun clearError() {
        _uiState.value = ResultUiState()
    }
}
