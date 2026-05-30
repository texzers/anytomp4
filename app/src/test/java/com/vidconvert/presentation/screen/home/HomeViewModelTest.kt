package com.vidconvert.presentation.screen.home

import android.net.Uri
import com.vidconvert.domain.model.VideoFile
import com.vidconvert.domain.usecase.GetVideoInfoUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.mockito.Mock
import org.mockito.MockitoAnnotations
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    val testDispatcher: TestDispatcher = UnconfinedTestDispatcher()
) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(testDispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}

class HomeViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Mock
    private lateinit var getVideoInfoUseCase: GetVideoInfoUseCase

    @Mock
    private lateinit var uri: Uri

    private lateinit var viewModel: HomeViewModel

    @Before
    fun setUp() {
        MockitoAnnotations.openMocks(this)
        viewModel = HomeViewModel(getVideoInfoUseCase)
    }

    @Test
    fun `onVideoSelected succeeds and updates UI state`() = runTest {
        val expectedVideo = VideoFile(
            uri = uri,
            name = "test.mp4",
            size = 100L,
            duration = 2000L,
            format = "mp4",
            resolution = "640x480",
            absolutePath = "/path/to/test.mp4"
        )
        whenever(getVideoInfoUseCase(uri)).thenReturn(expectedVideo)

        var callbackCalled = false
        viewModel.onVideoSelected(uri) { video ->
            callbackCalled = true
            assertEquals(expectedVideo, video)
        }

        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals(expectedVideo, viewModel.uiState.value.selectedVideo)
        assertNull(viewModel.uiState.value.error)
        assertTrue(callbackCalled)
    }

    @Test
    fun `onVideoSelected fails and updates UI state error`() = runTest {
        whenever(getVideoInfoUseCase(uri)).thenReturn(null)

        var callbackCalled = false
        viewModel.onVideoSelected(uri) {
            callbackCalled = true
        }

        assertFalse(viewModel.uiState.value.isLoading)
        assertNull(viewModel.uiState.value.selectedVideo)
        assertEquals("Could not read video metadata. Please try another file.", viewModel.uiState.value.error)
        assertFalse(callbackCalled)
    }

    @Test
    fun `onPermissionDenied sets expected error`() {
        viewModel.onPermissionDenied()
        assertEquals("Storage permission is required to select videos.", viewModel.uiState.value.error)
    }

    @Test
    fun `clearError clears error from UI state`() {
        viewModel.onPermissionDenied()
        assertNotNull(viewModel.uiState.value.error)

        viewModel.clearError()
        assertNull(viewModel.uiState.value.error)
    }
}
