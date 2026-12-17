package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.NonExhaustEmissionsMg
import kotlin.math.abs

@Composable
fun ScoreArcGauge(
    score: Int,
    label: String,
    modifier: Modifier = Modifier
) {
    val clamped = score.coerceIn(0, 100)
    val animatedSweep by animateFloatAsState(
        targetValue = (clamped / 100f) * 240f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 220f),
        label = "ScoreSweep"
    )
    val accentColor = when {
        clamped >= 75 -> MaterialTheme.colorScheme.primary
        clamped >= 50 -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.error
    }
    val trackColor = MaterialTheme.colorScheme.outline

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier.size(112.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(104.dp)) {
                val strokeWidth = 10.dp.toPx()
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)

                drawArc(
                    color = trackColor,
                    startAngle = 150f,
                    sweepAngle = 240f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                drawArc(
                    color = accentColor,
                    startAngle = 150f,
                    sweepAngle = animatedSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "$clamped",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
                Text(
                    text = "/ 100",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun AxisTelemetryBar(
    axisLabel: String,
    axisMeaning: String,
    valueMs2: Double,
    maxScaleMs2: Double = 8.0,
    highlightThresholdMs2: Double = 3.0
) {
    val ratio = (abs(valueMs2) / maxScaleMs2).coerceIn(0.0, 1.0).toFloat()
    val animatedRatio by animateFloatAsState(
        targetValue = ratio,
        animationSpec = spring(stiffness = 400f),
        label = "AxisRatio"
    )
    val barColor = when {
        abs(valueMs2) >= highlightThresholdMs2 * 1.5 -> MaterialTheme.colorScheme.error
        abs(valueMs2) >= highlightThresholdMs2 -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.primary
    }
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$axisLabel · $axisMeaning",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = String.format("%+.2f m/s²", valueMs2),
                style = MaterialTheme.typography.labelMedium,
                color = barColor
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
        ) {
            val radius = CornerRadius(size.height / 2f, size.height / 2f)
            drawRoundRect(
                color = trackColor,
                size = size,
                cornerRadius = radius
            )
            if (animatedRatio > 0.01f) {
                drawRoundRect(
                    color = barColor,
                    size = Size(size.width * animatedRatio, size.height),
                    cornerRadius = radius
                )
            }
        }
    }
}

@Composable
fun EmissionsBreakdownChart(emissions: NonExhaustEmissionsMg) {
    val brakeTotal = (emissions.brakePm25Mg + emissions.brakePm10Mg).coerceAtLeast(0.0)
    val tireTotal = (emissions.tirePm25Mg + emissions.tirePm10Mg).coerceAtLeast(0.0)
    val dustTotal = emissions.resuspendedDustPm10Mg.coerceAtLeast(0.0)
    val sum = (brakeTotal + tireTotal + dustTotal).coerceAtLeast(0.001)

    val brakeFraction = (brakeTotal / sum).toFloat()
    val tireFraction = (tireTotal / sum).toFloat()
    val dustFraction = (dustTotal / sum).toFloat()

    val brakeColor = MaterialTheme.colorScheme.error
    val tireColor = MaterialTheme.colorScheme.secondary
    val dustColor = MaterialTheme.colorScheme.tertiary

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
        ) {
            val r = CornerRadius(7.dp.toPx(), 7.dp.toPx())
            drawRoundRect(color = Color.Transparent, size = size, cornerRadius = r)

            var currentX = 0f
            val brakeW = size.width * brakeFraction
            val tireW = size.width * tireFraction
            val dustW = size.width * dustFraction

            if (brakeW > 0f) {
                drawRoundRect(
                    color = brakeColor,
                    topLeft = Offset(currentX, 0f),
                    size = Size(brakeW, size.height),
                    cornerRadius = r
                )
                currentX += brakeW
            }
            if (tireW > 0f) {
                drawRoundRect(
                    color = tireColor,
                    topLeft = Offset(currentX, 0f),
                    size = Size(tireW, size.height),
                    cornerRadius = r
                )
                currentX += tireW
            }
            if (dustW > 0f) {
                drawRoundRect(
                    color = dustColor,
                    topLeft = Offset(currentX, 0f),
                    size = Size(dustW, size.height),
                    cornerRadius = r
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EmissionMetricTile(
                label = "Brake Wear",
                pm25 = emissions.brakePm25Mg,
                pm10 = emissions.brakePm10Mg,
                accent = brakeColor,
                modifier = Modifier.weight(1f)
            )
            EmissionMetricTile(
                label = "Tire Wear",
                pm25 = emissions.tirePm25Mg,
                pm10 = emissions.tirePm10Mg,
                accent = tireColor,
                modifier = Modifier.weight(1f)
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, dustColor.copy(alpha = 0.45f)),
                modifier = Modifier.weight(1f)
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Road Dust",
                        style = MaterialTheme.typography.labelSmall,
                        color = dustColor
                    )
                    Text(
                        text = String.format("%.1f mg", dustTotal),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "PM10 resusp.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun EmissionMetricTile(
    label: String,
    pm25: Double,
    pm10: Double,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = accent
            )
            Text(
                text = String.format("%.1f mg", pm25 + pm10),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = String.format("2.5: %.1f · 10: %.1f", pm25, pm10),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun PriorityBadge(priority: String) {
    val (bg, fg) = when {
        priority.contains("P1") -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
        priority.contains("P2") -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.secondary
        priority.contains("P3") -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        color = bg,
        shape = MaterialTheme.shapes.extraSmall,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.5f))
    ) {
        Text(
            text = priority,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
