package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.service.RecordingStatus
import com.example.ui.theme.LocalMumuColors
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun StudioWaveformVisualizer(
    amplitudes: List<Float>,
    status: RecordingStatus,
    isAutoReady: Boolean,
    modifier: Modifier = Modifier
) {
    val mumuColors = LocalMumuColors.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val idleBarColor = MaterialTheme.colorScheme.outlineVariant

    val infiniteTransition = rememberInfiniteTransition(label = "studio_wave")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    val activeStartColor = when (status) {
        RecordingStatus.RECORDING -> mumuColors.recordActive
        RecordingStatus.PAUSED -> primaryColor
        RecordingStatus.IDLE -> if (isAutoReady) primaryColor else idleBarColor
    }
    val activeEndColor = when (status) {
        RecordingStatus.RECORDING -> primaryColor
        RecordingStatus.PAUSED -> primaryColor.copy(alpha = 0.55f)
        RecordingStatus.IDLE -> if (isAutoReady) mumuColors.readyAccent.copy(alpha = 0.75f) else idleBarColor
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(104.dp)
    ) {
        val barCount = amplitudes.size.coerceAtLeast(1)
        val totalWidth = size.width
        val centerY = size.height / 2f
        val spacing = totalWidth / barCount
        val barWidth = (spacing * 0.52f).coerceIn(3f, 12f)
        val maxBarHeight = size.height * 0.88f

        // Subtle atmospheric studio glow behind the center line
        val glowRadius = size.width * 0.42f
        val glowColor = when (status) {
            RecordingStatus.RECORDING -> mumuColors.recordActive.copy(alpha = 0.16f)
            RecordingStatus.PAUSED -> primaryColor.copy(alpha = 0.12f)
            RecordingStatus.IDLE -> if (isAutoReady) primaryColor.copy(alpha = 0.09f) else Color.Transparent
        }
        if (glowColor != Color.Transparent) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowColor, Color.Transparent),
                    center = Offset(size.width / 2f, centerY),
                    radius = glowRadius
                ),
                radius = glowRadius,
                center = Offset(size.width / 2f, centerY)
            )
        }

        val barBrush = Brush.horizontalGradient(
            colors = listOf(
                activeEndColor.copy(alpha = 0.65f),
                activeStartColor,
                activeEndColor.copy(alpha = 0.65f)
            )
        )

        for (index in 0 until barCount) {
            val normalizedPos = index.toFloat() / (barCount - 1).coerceAtLeast(1)
            val edgeEnvelope = sin(normalizedPos * PI).toFloat().coerceIn(0.22f, 1f)

            val barFraction = when (status) {
                RecordingStatus.RECORDING -> {
                    val sample = amplitudes.getOrElse(index) { 0.1f }
                    (sample * edgeEnvelope).coerceIn(0.10f, 1f)
                }

                RecordingStatus.PAUSED -> {
                    val sample = amplitudes.getOrElse(index) { 0.1f }
                    (sample * 0.45f * edgeEnvelope).coerceIn(0.09f, 0.55f)
                }

                RecordingStatus.IDLE -> {
                    val wave = (sin(phase + index * 0.35f) * 0.5f + 0.5f)
                    val idleScale = if (isAutoReady) 0.28f else 0.16f
                    (0.08f + wave * idleScale * edgeEnvelope)
                }
            }

            val barHeight = (maxBarHeight * barFraction).coerceAtLeast(barWidth)
            val left = index * spacing + (spacing - barWidth) / 2f
            val top = centerY - barHeight / 2f

            drawRoundRect(
                brush = barBrush,
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
