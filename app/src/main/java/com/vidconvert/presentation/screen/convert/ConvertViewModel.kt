package com.vidconvert.presentation.screen.convert

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vidconvert.domain.model.ConversionProgress
import com.vidconvert.domain.model.VideoFile
import com.vidconvert.domain.repository.ConversionRepository
import com.vidconvert.domain.usecase.ConvertVideoUseCase
import com.vidconvert.domain.usecase.GetVideoInfoUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
open class ConvertViewModel @Inject constructor(
    private val convertVideo: ConvertVideoUseCase,
    private val getVideoInfo: GetVideoInfoUseCase,
    private val repository: ConversionRepository
) : ViewModel() {

    private val _progress  = MutableStateFlow<ConversionProgress>(ConversionProgress.Idle)
    val progress: StateFlow<ConversionProgress> = _progress.asStateFlow()

    private val _videoFile = MutableStateFlow<VideoFile?>(null)
    val videoFile: StateFlow<VideoFile?> = _videoFile.asStateFlow()

    private var conversionJob: Job? = null

    /** Load video metadata from URI string (passed from navigation) */
    fun loadVideo(uriString: String) {
        if (_videoFile.value != null) return   // already loaded
        viewModelScope.launch {
            val uri   = Uri.parse(uriString)
            val video = getVideoInfo(uri)
            _videoFile.value = video
            if (video == null) {
                Timber.e("Failed to load video from $uriString")
            }
        }
    }

    /** Starts the conversion pipeline */
    fun startConversion(video: VideoFile) {
        if (conversionJob?.isActive == true) return
        _progress.value = ConversionProgress.Preparing

        conversionJob = viewModelScope.launch {
            convertVideo(video).collect { progress ->
                _progress.value = progress
                Timber.d("Conversion progress: $progress")
            }
        }
    }

    /** Cancels active conversion and cleans up */
    fun cancelConversion() {
        repository.cancelConversion()
        conversionJob?.cancel()
        conversionJob = null
        _progress.value = ConversionProgress.Cancelled
    }

    /** Resets progress back to Idle so user can retry */
    fun resetProgress() {
        _progress.value = ConversionProgress.Idle
    }

    override fun onCleared() {
        super.onCleared()
        // Safety net: cancel FFmpeg if ViewModel is destroyed mid-conversion
        if (_progress.value is ConversionProgress.Converting ||
            _progress.value is ConversionProgress.Preparing) {
            repository.cancelConversion()
        }
    }
}
