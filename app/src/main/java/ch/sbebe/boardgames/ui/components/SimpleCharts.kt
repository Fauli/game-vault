package ch.sbebe.boardgames.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.material3.LocalContentColor

data class PieChartSegment(
    val value: Float,
    val color: Color,
    val label: String
)

@Composable
fun SimplePieChart(
    segments: List<PieChartSegment>,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 24.dp
) {
    val total = segments.sumOf { it.value.toDouble() }.toFloat()
    if (total == 0f) return

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(120.dp)) {
            var startAngle = -90f
            segments.forEach { segment ->
                val sweepAngle = (segment.value / total) * 360f
                drawArc(
                    color = segment.color,
                    startAngle = startAngle,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    style = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Butt),
                    topLeft = Offset(strokeWidth.toPx() / 2, strokeWidth.toPx() / 2),
                    size = Size(
                        size.width - strokeWidth.toPx(),
                        size.height - strokeWidth.toPx()
                    )
                )
                startAngle += sweepAngle
            }
        }
    }
}

@Composable
fun PieChartWithLegend(
    segments: List<PieChartSegment>,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        SimplePieChart(
            segments = segments,
            modifier = Modifier.size(120.dp)
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            segments.forEach { segment ->
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Canvas(modifier = Modifier.size(12.dp)) {
                        drawCircle(color = segment.color)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${segment.label}: ${segment.value.toInt()}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

data class BarChartItem(
    val value: Float,
    val label: String,
    val color: Color
)

@Composable
fun SimpleHorizontalBarChart(
    items: List<BarChartItem>,
    modifier: Modifier = Modifier,
    barHeight: Dp = 24.dp
) {
    val maxValue = items.maxOfOrNull { it.value } ?: 1f

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items.forEach { item ->
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = item.value.toInt().toString(),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(barHeight)
                        .clip(RoundedCornerShape(4.dp))
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        // Background
                        drawRoundRect(
                            color = item.color.copy(alpha = 0.2f),
                            size = size
                        )
                        // Filled portion
                        val filledWidth = if (maxValue > 0) (item.value / maxValue) * size.width else 0f
                        drawRoundRect(
                            color = item.color,
                            size = Size(filledWidth, size.height)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StatCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    val contentColor = LocalContentColor.current
    Column(
        modifier = modifier.padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = contentColor
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = contentColor.copy(alpha = 0.8f)
        )
        subtitle?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = contentColor.copy(alpha = 0.7f)
            )
        }
    }
}

data class LineChartPoint(
    val x: Float,
    val y: Float,
    val label: String
)

@Composable
fun SimpleLineChart(
    points: List<LineChartPoint>,
    modifier: Modifier = Modifier,
    lineColor: Color = MaterialTheme.colorScheme.primary,
    fillColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
    showLabels: Boolean = true,
    height: Dp = 120.dp
) {
    if (points.isEmpty()) return

    val maxY = points.maxOfOrNull { it.y } ?: 1f
    val minY = 0f

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
        ) {
            if (points.size < 2) return@Canvas

            val xStep = size.width / (points.size - 1).coerceAtLeast(1)
            val yRange = (maxY - minY).coerceAtLeast(1f)

            // Create path for the line
            val linePath = androidx.compose.ui.graphics.Path()
            val fillPath = androidx.compose.ui.graphics.Path()

            points.forEachIndexed { index, point ->
                val x = index * xStep
                val y = size.height - ((point.y - minY) / yRange * size.height)

                if (index == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, size.height)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }

            // Complete fill path
            fillPath.lineTo((points.size - 1) * xStep, size.height)
            fillPath.close()

            // Draw fill
            drawPath(
                path = fillPath,
                color = fillColor
            )

            // Draw line
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )

            // Draw points
            points.forEachIndexed { index, point ->
                val x = index * xStep
                val y = size.height - ((point.y - minY) / yRange * size.height)
                drawCircle(
                    color = lineColor,
                    radius = 4.dp.toPx(),
                    center = Offset(x, y)
                )
            }
        }

        // X-axis labels
        if (showLabels && points.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Show first, middle, and last labels to avoid crowding
                val labelsToShow = when {
                    points.size <= 3 -> points.indices.toList()
                    points.size <= 6 -> listOf(0, points.size / 2, points.size - 1)
                    else -> listOf(0, points.size / 4, points.size / 2, 3 * points.size / 4, points.size - 1)
                }

                points.forEachIndexed { index, point ->
                    if (index in labelsToShow) {
                        Text(
                            text = point.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CompactStatCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val contentColor = LocalContentColor.current
    Column(
        modifier = modifier.padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = contentColor
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall,
            color = contentColor.copy(alpha = 0.8f),
            maxLines = 1
        )
    }
}

/**
 * Vertical bar chart for rating distribution.
 * Shows labels on x-axis and count values above bars.
 */
@Composable
fun SimpleVerticalBarChart(
    items: List<BarChartItem>,
    modifier: Modifier = Modifier,
    height: Dp = 120.dp,
    showZeroValues: Boolean = true
) {
    val maxValue = items.maxOfOrNull { it.value }?.coerceAtLeast(1f) ?: 1f
    val displayItems = if (showZeroValues) items else items.filter { it.value > 0 }

    if (displayItems.isEmpty()) {
        Text(
            text = "No ratings yet",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(height),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom
        ) {
            items.forEach { item ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    // Count label above bar
                    if (item.value > 0) {
                        Text(
                            text = item.value.toInt().toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = item.color
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                    }

                    // Bar
                    val barHeight = if (maxValue > 0) {
                        ((item.value / maxValue) * (height.value - 20)).coerceAtLeast(if (item.value > 0) 8f else 2f)
                    } else 2f

                    Box(
                        modifier = Modifier
                            .width(20.dp)
                            .height(barHeight.dp)
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                    ) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            drawRoundRect(
                                color = if (item.value > 0) item.color else item.color.copy(alpha = 0.2f),
                                size = size
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // X-axis labels
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            items.forEach { item ->
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }
}
