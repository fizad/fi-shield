package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.TrafficBucket
import com.example.ui.theme.LocalShieldColors
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatBytes(bytes: Long): String {
    return when {
        bytes >= 1_000_000_000L -> String.format(Locale.US, "%.2f GB", bytes / 1_000_000_000.0)
        bytes >= 1_000_000L -> String.format(Locale.US, "%.1f MB", bytes / 1_000_000.0)
        bytes >= 1_000L -> String.format(Locale.US, "%.1f KB", bytes / 1_000.0)
        else -> "$bytes B"
    }
}

fun formatNumber(value: Long): String = NumberFormat.getIntegerInstance(Locale.US).format(value)

fun formatClockTime(timestampMs: Long): String {
    if (timestampMs <= 0L) return "Never"
    val fmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    return fmt.format(Date(timestampMs))
}

fun formatDateShort(timestampMs: Long): String {
    if (timestampMs <= 0L) return "Bundled"
    val fmt = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
    return fmt.format(Date(timestampMs))
}

@Composable
fun ShieldPulseIndicator(
    isVpnRunning: Boolean,
    isFilteringActive: Boolean,
    modifier: Modifier = Modifier
) {
    val shieldColors = LocalShieldColors.current
    val accentColor = when {
        isVpnRunning && isFilteringActive -> shieldColors.emeraldActive
        isVpnRunning -> shieldColors.amberPaused
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val infiniteTransition = rememberInfiniteTransition(label = "shield_pulse")
    val pulseProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_ring"
    )

    Box(
        modifier = modifier.size(64.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = size.minDimension * 0.34f
            if (isVpnRunning) {
                val expandRadius = baseRadius + (size.minDimension * 0.16f * pulseProgress)
                drawCircle(
                    color = accentColor.copy(alpha = (1f - pulseProgress) * 0.45f),
                    radius = expandRadius,
                    center = center,
                    style = Stroke(width = 2.5.dp.toPx())
                )
            }
            drawCircle(
                color = accentColor.copy(alpha = if (isVpnRunning) 0.18f else 0.10f),
                radius = baseRadius,
                center = center
            )
            drawCircle(
                color = accentColor.copy(alpha = if (isVpnRunning) 0.85f else 0.35f),
                radius = baseRadius,
                center = center,
                style = Stroke(width = 1.75.dp.toPx())
            )
        }
        Icon(
            imageVector = Icons.Rounded.Shield,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(28.dp)
        )
    }
}

@Composable
fun TrafficTelemetryChart(
    buckets: List<TrafficBucket>,
    modifier: Modifier = Modifier
) {
    val shieldColors = LocalShieldColors.current
    val blockedColor = shieldColors.crimsonBlocked
    val allowedColor = shieldColors.cyanTelemetry
    val gridColor = shieldColors.chartGrid
    val hasAnyTraffic = buckets.any { it.blockedCount > 0 || it.allowedCount > 0 }

    if (!hasAnyTraffic) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(170.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 24.dp)
            ) {
                Text(
                    text = "Awaiting DNS Telemetry",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Turn on the Protection Shield or probe a domain in Live Logs to stream real-time request & savings metrics.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    val maxTotal = buckets.maxOfOrNull { it.blockedCount + it.allowedCount }?.coerceAtLeast(1) ?: 1

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
        ) {
            val h = size.height
            val w = size.width
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

            // Horizontal dashed gridlines
            listOf(0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                val y = h * (1f - frac)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dashEffect
                )
            }

            val count = buckets.size.coerceAtLeast(1)
            val slotWidth = w / count
            val barWidth = (slotWidth * 0.52f).coerceIn(6.dp.toPx(), 22.dp.toPx())

            buckets.forEachIndexed { index, bucket ->
                val total = bucket.blockedCount + bucket.allowedCount
                if (total <= 0) return@forEachIndexed

                val x = index * slotWidth + (slotWidth - barWidth) / 2f
                val totalHeight = (total.toFloat() / maxTotal.toFloat()) * (h - 6.dp.toPx())
                val blockedHeight = (bucket.blockedCount.toFloat() / total.toFloat()) * totalHeight
                val allowedHeight = totalHeight - blockedHeight

                // Allowed segment on bottom
                if (allowedHeight > 0f) {
                    drawRoundRect(
                        color = allowedColor.copy(alpha = 0.85f),
                        topLeft = Offset(x, h - allowedHeight),
                        size = Size(barWidth, allowedHeight),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }

                // Blocked segment stacked on top
                if (blockedHeight > 0f) {
                    val gap = if (allowedHeight > 0f) 2.dp.toPx() else 0f
                    val topY = (h - totalHeight - gap).coerceAtLeast(0f)
                    drawRoundRect(
                        color = blockedColor,
                        topLeft = Offset(x, topY),
                        size = Size(barWidth, blockedHeight),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val step = if (buckets.size > 7) 2 else 1
            buckets.forEachIndexed { index, bucket ->
                if (index % step == 0 || index == buckets.lastIndex) {
                    Text(
                        text = bucket.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun ChartLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Canvas(modifier = Modifier.size(8.dp)) {
            drawCircle(color = color)
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
