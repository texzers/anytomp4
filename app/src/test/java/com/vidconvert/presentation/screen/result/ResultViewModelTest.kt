package com.vidconvert.presentation.screen.result

import android.content.Context
import com.vidconvert.core.exception.ConversionException
import com.vidconvert.domain.usecase.ShareVideoUseCase
import com.vidconvert.presentation.screen.home.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mockito.Mock
import org.mockito.MockitoAnnotations
import org.mockito.kotlin.any
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class ResultViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Mock
    private lateinit var shareVideoUseCase: ShareVideoUseCase

    @Mock
    private lateinit var context: Context

    private lateinit var viewModel: ResultViewModel

    @Before
    fun setUp() {
        MockitoAnnotations.openMocks(this)
        viewModel = ResultViewModel(shareVideoUseCase)
    }

    @Test
    fun `shareVideo delegates successfully to ShareVideoUseCase`() {
        viewModel.shareVideo(context, "/path/output.mp4")

        verify(shareVideoUseCase).invoke("/path/output.mp4")
        assertNull(viewModel.uiState.value.shareError)
    }

    @Test
    fun `shareVideo captures ConversionException and updates UI state`() {
        val errorMsg = "File too large"
        whenever(shareVideoUseCase.invoke(any())).thenThrow(ConversionException.ConversionFailed(errorMsg))

        viewModel.shareVideo(context, "/path/output.mp4")

        assertEquals("Conversion failed: $errorMsg", viewModel.uiState.value.shareError)
    }

    @Test
    fun `clearError clears error from UI state`() {
        val errorMsg = "Some error"
        whenever(shareVideoUseCase.invoke(any())).thenThrow(ConversionException.ConversionFailed(errorMsg))
        viewModel.shareVideo(context, "/path/output.mp4")

        viewModel.clearError()

        assertNull(viewModel.uiState.value.shareError)
    }
}
