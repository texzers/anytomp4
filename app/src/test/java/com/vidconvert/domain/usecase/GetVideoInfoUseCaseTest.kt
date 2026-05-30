package com.vidconvert.domain.usecase

import android.net.Uri
import com.vidconvert.domain.model.VideoFile
import com.vidconvert.domain.repository.ConversionRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.mockito.Mock
import org.mockito.MockitoAnnotations
import org.mockito.kotlin.whenever

class GetVideoInfoUseCaseTest {

    @Mock
    private lateinit var repository: ConversionRepository

    @Mock
    private lateinit var uri: Uri

    private lateinit var getVideoInfoUseCase: GetVideoInfoUseCase

    @Before
    fun setUp() {
        MockitoAnnotations.openMocks(this)
        getVideoInfoUseCase = GetVideoInfoUseCase(repository)
    }

    @Test
    fun `invoke returns VideoFile when repository succeeds`() = runTest {
        val expectedVideo = VideoFile(
            uri = uri,
            name = "test.mp4",
            size = 1024L,
            duration = 5000L,
            format = "mp4",
            resolution = "1920x1080",
            absolutePath = "/path/to/test.mp4"
        )
        whenever(repository.getVideoInfo(uri)).thenReturn(expectedVideo)

        val result = getVideoInfoUseCase(uri)

        assertEquals(expectedVideo, result)
    }

    @Test
    fun `invoke returns null when repository throws exception`() = runTest {
        whenever(repository.getVideoInfo(uri)).thenThrow(RuntimeException("Metadata extraction failed"))

        val result = getVideoInfoUseCase(uri)

        assertNull(result)
    }
}
