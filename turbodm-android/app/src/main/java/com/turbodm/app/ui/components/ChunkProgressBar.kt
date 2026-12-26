package com.turbodm.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.turbodm.app.data.db.ChunkEntity

@Composable
fun ChunkProgressBar(
    chunks: List<ChunkEntity>,
    fallbackProgress: Float,
    isCompleted: Boolean,
    isPaused: Boolean,
    modifier: Modifier = Modifier
) {
    val activeColor = when {
        isCompleted -> Color(0xFF16A34A)
        isPaused -> Color(0xFFD97706)
        else -> MaterialTheme.colorScheme.primary
    }
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    if (chunks.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(trackColor)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fallbackProgress.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .background(activeColor)
            )
        }
        return
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp),
        horizontalArrangement = Arrangement.spacedBy(1.5.dp)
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
                            .fillMaxWidth(chunkFill)
                            .fillMaxHeight()
                            .background(if (chunk.completed) Color(0xFF16A34A) else activeColor)
                    )
                }
            }
        }
    }
}
