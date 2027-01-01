package com.turbodm.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.turbodm.app.data.db.ChunkEntity
import com.turbodm.app.ui.theme.LocalTurboColors

@Composable
fun ChunkProgressBar(
    chunks: List<ChunkEntity>,
    fallbackProgress: Float,
    isCompleted: Boolean,
    isPaused: Boolean,
    isFailed: Boolean = false,
    barHeight: Dp = 5.dp,
    modifier: Modifier = Modifier
) {
    val tc = LocalTurboColors.current
    val activeColor = when {
        isCompleted -> tc.success
        isFailed -> tc.danger
        isPaused -> tc.warning
        else -> tc.accent
    }
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    if (chunks.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(barHeight)
                .clip(RoundedCornerShape(4.dp))
                .background(trackColor)
        ) {
            val fill = fallbackProgress.coerceIn(0f, 1f)
            if (fill > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fill)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .background(activeColor)
                )
            }
        }
        return
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        chunks.forEach { chunk ->
            val chunkFill = if (chunk.completed || isCompleted) 1f else chunk.progressFraction
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(2.dp))
                    .background(trackColor)
            ) {
                if (chunkFill > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(chunkFill.coerceIn(0f, 1f))
                            .fillMaxHeight()
                            .background(
                                if (chunk.completed && !isFailed && !isPaused) activeColor
                                else activeColor.copy(alpha = 0.92f)
                            )
                    )
                }
            }
        }
    }
}

/**
 * Hero parallel-strand meter drawn 1:1 from real Room ChunkEntity progress rows.
 * Renders up to 16 crisp horizontal lanes so every byte-range connection is visible live.
 */
@Composable
fun HeroStrandVisualizer(
    chunks: List<ChunkEntity>,
    fallbackProgress: Float,
    isPaused: Boolean,
    modifier: Modifier = Modifier
) {
    val tc = LocalTurboColors.current
    val fillColor = if (isPaused) tc.warning else tc.accent
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    val lanes: List<Float> = if (chunks.isEmpty()) {
        listOf(fallbackProgress.coerceIn(0f, 1f))
    } else if (chunks.size <= 16) {
        chunks.sortedBy { it.chunkIndex }.map { if (it.completed) 1f else it.progressFraction.coerceIn(0f, 1f) }
    } else {
        // Bucket 17..32 chunks deterministically into 16 clean visual lanes
        val sorted = chunks.sortedBy { it.chunkIndex }
        val chunked = sorted.chunked((sorted.size + 15) / 16)
        chunked.map { group ->
            val total = group.sumOf { it.lengthBytes }.coerceAtLeast(1L)
            val done = group.sumOf { it.downloadedBytes }
            (done.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (lanes.size > 10) 5.dp else 7.dp)
    ) {
        lanes.forEach { progress ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (lanes.size > 10) 5.dp else 7.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(trackColor)
            ) {
                if (progress > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.coerceIn(0.015f, 1f))
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(fillColor.copy(alpha = 0.78f), fillColor)
                                )
                            )
                    )
                }
            }
        }
    }
}

/**
 * Compact 32-cell grid showing individual chunk completion for the Telemetry sheet.
 */
@Composable
fun StrandCellGrid(
    chunks: List<ChunkEntity>,
    modifier: Modifier = Modifier
) {
    val tc = LocalTurboColors.current
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val sorted = chunks.sortedBy { it.chunkIndex }
    val columns = 8
    val rows = sorted.chunked(columns)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        rows.forEach { rowChunks ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                rowChunks.forEach { chunk ->
                    val frac = if (chunk.completed) 1f else chunk.progressFraction.coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(trackColor)
                    ) {
                        if (frac > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(frac)
                                    .fillMaxHeight()
                                    .background(
                                        if (chunk.completed) tc.accent else tc.accent.copy(alpha = 0.65f)
                                    )
                            )
                        }
                    }
                }
                repeat(columns - rowChunks.size) {
                    Box(modifier = Modifier.weight(1f).height(14.dp))
                }
            }
        }
    }
}

/**
 * Real-time 60-second speed sparkline graph built from sampled speed history.
 */
@Composable
fun SpeedSparkline(
    samples: List<Long>,
    lineColor: Color? = null,
    modifier: Modifier = Modifier
) {
    val tc = LocalTurboColors.current
    val strokeColor = lineColor ?: tc.accent
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Canvas(modifier = modifier.fillMaxWidth()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Subtle baseline grid lines
        drawLine(gridColor, Offset(0f, h * 0.25f), Offset(w, h * 0.25f), strokeWidth = 1f)
        drawLine(gridColor, Offset(0f, h * 0.6f), Offset(w, h * 0.6f), strokeWidth = 1f)
        drawLine(gridColor, Offset(0f, h - 1f), Offset(w, h - 1f), strokeWidth = 1f)

        if (samples.size < 2) return@Canvas
        val maxVal = (samples.maxOrNull() ?: 1L).coerceAtLeast(1L).toFloat()
        val stepX = w / (samples.size - 1).coerceAtLeast(1)

        val linePath = Path()
        val fillPath = Path()

        samples.forEachIndexed { idx, value ->
            val x = idx * stepX
            val normalized = (value.toFloat() / maxVal).coerceIn(0f, 1f)
            val y = (h - 6f) - (normalized * (h - 14f))
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, h)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo((samples.size - 1) * stepX, h)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(strokeColor.copy(alpha = 0.22f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            color = strokeColor,
            style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
