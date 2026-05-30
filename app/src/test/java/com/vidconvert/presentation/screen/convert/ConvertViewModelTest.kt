package com.vidconvert.presentation.screen.convert

import android.net.Uri
import com.vidconvert.domain.model.ConversionProgress
import com.vidconvert.domain.model.VideoFile
import com.vidconvert.domain.repository.ConversionRepository
import com.vidconvert.domain.usecase.ConvertVideoUseCase
import com.vidconvert.domain.usecase.GetVideoInfoUseCase
import com.vidconvert.presentation.screen.home.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mockito.Mock
import org.mockito.MockitoAnnotations
import org.mockito.kotlin.*

class ConvertViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Mock
    private lateinit var convertVideoUseCase: ConvertVideoUseCase

    @Mock
    private lateinit var getVideoInfoUseCase: GetVideoInfoUseCase

    @Mock
    private lateinit var repository: ConversionRepository

    private lateinit var viewModel: TestConvertViewModel
    private lateinit var testVideo: VideoFile
    private val testUriString = "content://media/external/video/media/1"

    // Helper subclass to expose onCleared for testing
    class TestConvertViewModel(
        convertVideo: ConvertVideoUseCase,
        getVideoInfo: GetVideoInfoUseCase,
        repository: ConversionRepository
    ) : ConvertViewModel(convertVideo, getVideoInfo, repository) {
        fun invokeOnCleared() {
            onCleared()
        }
    }

    @Before
    fun setUp() {
        MockitoAnnotations.openMocks(this)
        viewModel = TestConvertViewModel(convertVideoUseCase, getVideoInfoUseCase, repository)
        testVideo = VideoFile(
            uri = mock(),
            name = "test.avi",
            size = 5000L,
            duration = 6000L,
            format = "avi",
            resolution = "1920x1080",
            absolutePath = "/path/to/test.avi"
        )
    }

    @Test
    fun `loadVideo successfully loads video metadata`() = runTest {
        val mockUri = mock<Uri>()
        org.mockito.Mockito.mockStatic(Uri::class.java).use { mockedUri ->
            mockedUri.`when`<Uri> { Uri.parse(testUriString) }.thenReturn(mockUri)
            whenever(getVideoInfoUseCase(mockUri)).thenReturn(testVideo)

            viewModel.loadVideo(testUriString)

            assertEquals(testVideo, viewModel.videoFile.value)
        }
    }

    @Test
    fun `startConversion collects progress from usecase`() = runTest {
        val progressList = listOf(
            ConversionProgress.Converting(10, 1000L, "1x"),
            ConversionProgress.Converting(90, 5000L, "1.2x"),
            ConversionProgress.Success("/path/output.mp4")
        )
        whenever(convertVideoUseCase(testVideo)).thenReturn(flow {
            progressList.forEach { emit(it) }
        })

        viewModel.startConversion(testVideo)

        assertEquals(ConversionProgress.Success("/path/output.mp4"), viewModel.progress.value)
    }

    @Test
    fun `cancelConversion cancels job and sets progress to Cancelled`() = runTest {
        whenever(convertVideoUseCase(testVideo)).thenReturn(flow {})
        viewModel.startConversion(testVideo)
        viewModel.cancelConversion()

        verify(repository).cancelConversion()
        assertEquals(ConversionProgress.Cancelled, viewModel.progress.value)
    }

    @Test
    fun `resetProgress sets progress to Idle`() {
        viewModel.resetProgress()
        assertEquals(ConversionProgress.Idle, viewModel.progress.value)
    }

    @Test
    fun `onCleared cancels conversion if currently preparing or converting`() {
        // Set converting progress manually via startConversion mocking
        whenever(convertVideoUseCase(testVideo)).thenReturn(flow {
            emit(ConversionProgress.Converting(50, 3000L, "1x"))
        })
        viewModel.startConversion(testVideo)

        viewModel.invokeOnCleared()

        verify(repository).cancelConversion()
    }
}
