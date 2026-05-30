package com.vidconvert.presentation.screen.convert

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.vidconvert.core.extension.formatDuration
import com.vidconvert.core.extension.toReadableSize
import com.vidconvert.core.extension.estimatedRemainingTime
import com.vidconvert.domain.model.ConversionProgress
import com.vidconvert.presentation.component.ErrorDialog
import com.vidconvert.presentation.component.VideoPreviewCard

@Composable
fun ConvertScreen(
    uriString: String,
    onConvertDone: (outputPath: String, sizeBytes: Long) -> Unit,
    onBack: () -> Unit,
    viewModel: ConvertViewModel = hiltViewModel()
) {
    val progress  by viewModel.progress.collectAsState()
    val videoFile by viewModel.videoFile.collectAsState()

    LaunchedEffect(uriString) { viewModel.loadVideo(uriString) }

    // Navigate on success
    LaunchedEffect(progress) {
        if (progress is ConversionProgress.Success) {
            val s = progress as ConversionProgress.Success
            onConvertDone(s.outputPath, s.outputSizeBytes)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Convert to MP4", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = {
                        if (progress is ConversionProgress.Converting ||
                            progress is ConversionProgress.Preparing) {
                            viewModel.cancelConversion()
                        }
                        onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ── Video preview card (thumbnail + metadata) ────────────────
            if (videoFile != null) {
                VideoPreviewCard(video = videoFile!!)
            } else {
                // Skeleton loader while metadata is being read
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
            }

            // ── Format conversion arrow ──────────────────────────────────
            videoFile?.let { video ->
                FormatArrowRow(
                    from = video.format.uppercase(),
                    to   = "MP4"
                )
            }

            Spacer(Modifier.height(8.dp))

            // ── Conversion state UI ──────────────────────────────────────
            AnimatedContent(
                targetState = progress,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "progressContent"
            ) { state ->
                when (state) {
                    is ConversionProgress.Idle -> {
                        videoFile?.let { video ->
                            ConvertButton(
                                enabled = true,
                                onClick  = { viewModel.startConversion(video) }
                            )
                        }
                    }
                    is ConversionProgress.Preparing -> {
                        PreparingSection()
                    }
                    is ConversionProgress.Converting -> {
                        ConvertingSection(
                            percent     = state.percent,
                            speed       = state.speed,
                            timeElapsed = state.timeElapsed,
                            onCancel    = viewModel::cancelConversion
                        )
                    }
                    is ConversionProgress.Success -> {
                        // Handled by LaunchedEffect above
                        SuccessIndicator()
                    }
                    is ConversionProgress.Failed -> {
                        ErrorDialog(
                            title    = "Conversion Failed",
                            message  = state.error.message ?: "Something went wrong",
                            onDismiss = viewModel::resetProgress,
                            onRetry   = {
                                viewModel.resetProgress()
                                videoFile?.let { viewModel.startConversion(it) }
                            }
                        )
                    }
                    is ConversionProgress.Cancelled -> {
                        CancelledSection(onRetry = viewModel::resetProgress)
                    }
                }
            }
        }
    }
}

@Composable
private fun FormatArrowRow(from: String, to: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        FormatBadge(label = from, color = MaterialTheme.colorScheme.secondary)
        Text(
            text = "  →  ",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
        )
        FormatBadge(label = to, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun FormatBadge(label: String, color: Color) {
    Surface(
        shape  = RoundedCornerShape(8.dp),
        color  = color.copy(alpha = 0.15f),
        border = ButtonDefaults.outlinedButtonBorder
    ) {
        Text(
            text     = label,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            style    = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color    = color
        )
    }
}

@Composable
private fun ConvertButton(enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick  = onClick,
        enabled  = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary
        )
    ) {
        Icon(Icons.Filled.PlayArrow, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(
            text  = "Start Conversion",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun PreparingSection() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(48.dp),
            color    = MaterialTheme.colorScheme.primary,
            strokeWidth = 3.dp
        )
        Text(
            text  = "Preparing conversion…",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
        )
    }
}

@Composable
private fun ConvertingSection(
    percent: Int,
    speed: String,
    timeElapsed: Long,
    onCancel: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Animated progress bar with gradient
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(percent / 100f)
                    .clip(RoundedCornerShape(50))
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.secondary
                            )
                        )
                    )
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text  = "$percent%",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text  = "Speed: $speed",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                )
                Text(
                    text  = estimatedRemainingTime(percent, timeElapsed),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                )
            }
        }

        OutlinedButton(
            onClick   = onCancel,
            modifier  = Modifier.fillMaxWidth().height(48.dp),
            shape     = RoundedCornerShape(12.dp),
            colors    = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.error
            )
        ) {
            Icon(Icons.Filled.Cancel, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Cancel", fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun SuccessIndicator() {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun CancelledSection(onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text  = "Conversion cancelled",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
        )
        OutlinedButton(onClick = onRetry) {
            Text("Try Again")
        }
    }
}
