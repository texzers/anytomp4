package com.vidconvert.domain.usecase

import android.net.Uri
import com.vidconvert.core.exception.ConversionException
import com.vidconvert.domain.model.ConversionProgress
import com.vidconvert.domain.model.VideoFile
import com.vidconvert.domain.repository.ConversionRepository
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.Mock
import org.mockito.MockitoAnnotations
import org.mockito.kotlin.whenever

class ConvertVideoUseCaseTest {

    @Mock
    private lateinit var repository: ConversionRepository

    @Mock
    private lateinit var uri: Uri

    private lateinit var convertVideoUseCase: ConvertVideoUseCase

    private lateinit var testVideo: VideoFile

    @Before
    fun setUp() {
        MockitoAnnotations.openMocks(this)
        convertVideoUseCase = ConvertVideoUseCase(repository)
        testVideo = VideoFile(
            uri = uri,
            name = "test.mkv",
            size = 2048L,
            duration = 10000L,
            format = "mkv",
            resolution = "1280x720",
            absolutePath = "/path/to/test.mkv"
        )
    }

    @Test
    fun `invoke emits Preparing, Converting, and Success when conversion succeeds`() = runTest {
        val expectedProgress = listOf(
            ConversionProgress.Converting(50, 5000L, "1.5x"),
            ConversionProgress.Success("/path/to/output.mp4")
        )

        whenever(repository.validateAndConvert(testVideo)).thenReturn(flow {
            expectedProgress.forEach { emit(it) }
        })

        val results = convertVideoUseCase(testVideo).toList()

        assertEquals(3, results.size)
        assertEquals(ConversionProgress.Preparing, results[0])
        assertEquals(expectedProgress[0], results[1])
        assertEquals(expectedProgress[1], results[2])
    }

    @Test
    fun `invoke emits Failed when repository throws a ConversionException`() = runTest {
        val error = ConversionException.FileTooLarge(500)
        whenever(repository.validateAndConvert(testVideo)).thenReturn(flow {
            throw error
        })

        val results = convertVideoUseCase(testVideo).toList()

        assertEquals(2, results.size)
        assertEquals(ConversionProgress.Preparing, results[0])
        assertTrue(results[1] is ConversionProgress.Failed)
        assertEquals(error, (results[1] as ConversionProgress.Failed).error)
    }

    @Test
    fun `invoke emits wrapped Failed when repository throws generic Exception`() = runTest {
        val errorMsg = "Something bad happened in FFmpeg"
        whenever(repository.validateAndConvert(testVideo)).thenReturn(flow {
            throw RuntimeException(errorMsg)
        })

        val results = convertVideoUseCase(testVideo).toList()

        assertEquals(2, results.size)
        assertEquals(ConversionProgress.Preparing, results[0])
        assertTrue(results[1] is ConversionProgress.Failed)
        val failedProgress = results[1] as ConversionProgress.Failed
        assertTrue(failedProgress.error is ConversionException.ConversionFailed)
        assertEquals("Conversion failed: $errorMsg", failedProgress.error.message)
    }
}
