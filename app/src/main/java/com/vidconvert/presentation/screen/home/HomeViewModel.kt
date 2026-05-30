package com.vidconvert.presentation.screen.home

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vidconvert.domain.model.VideoFile
import com.vidconvert.domain.usecase.GetVideoInfoUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

data class HomeUiState(
    val isLoading: Boolean  = false,
    val error: String?      = null,
    val selectedVideo: VideoFile? = null
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val getVideoInfo: GetVideoInfoUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    /** Called when the user picks a video from the system picker */
    fun onVideoSelected(uri: Uri, onReady: (VideoFile) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            val video = getVideoInfo(uri)
            if (video != null) {
                _uiState.update { it.copy(isLoading = false, selectedVideo = video) }
                onReady(video)
            } else {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = "Could not read video metadata. Please try another file."
                    )
                }
                Timber.e("Failed to load video info for $uri")
            }
        }
    }

    fun onPermissionDenied() {
        _uiState.update {
            it.copy(error = "Storage permission is required to select videos.")
        }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }
}
