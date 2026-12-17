package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.En237AnalysisReport
import com.example.data.model.MunicipalHazardRecord
import com.example.data.model.NonExhaustEmissionsMg
import com.example.data.model.TelemetryEvent
import com.example.data.model.TripRecord
import com.example.data.sensor.TelemetrySamplePoint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max

@Composable
fun LiveWaveformChart(
    samples: List<TelemetrySamplePoint>,
    isLiveRecording: Boolean,
    modifier: Modifier = Modifier
) {
    var showX by remember { mutableStateOf(true) }
    var showY by remember { mutableStateOf(true) }
    var showZ by remember { mutableStateOf(true) }

    val xColor = MaterialTheme.colorScheme.tertiary
    val yColor = MaterialTheme.colorScheme.error
    val zColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    // Use real captured samples when available; otherwise show static Jaipur calibration preview points
    val displayPoints = remember(samples, isLiveRecording) {
        if (samples.size >= 2) {
            samples
        } else {
            val previewZ = listOf(0.4f, 0.8f, 1.5f, 6.7f, 2.3f, 0.9f, 4.5f, 1.2f, 5.9f, 0.6f, 1.4f, 0.5f)
            val previewY = listOf(-0.2f, -0.5f, -1.8f, -4.8f, -1.2f, 0.6f, -2.1f, 0.4f, 1.2f, -2.9f, -4.2f, -0.3f)
            val previewX = listOf(0.1f, 0.3f, 0.6f, 0.6f, -0.4f, 1.1f, 2.9f, 0.8f, 3.4f, -0.5f, 0.4f, 0.1f)
            previewZ.indices.map { idx ->
                TelemetrySamplePoint(
                    xMs2 = previewX[idx],
                    yMs2 = previewY[idx],
                    zMs2 = previewZ[idx],
                    timestampMs = idx.toLong()
                )
            }
        }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (samples.size >= 2) "Live 3-Axis Oscilloscope (±8 m/s²)" else "Telemetry Waveform Preview (±8 m/s²)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AxisToggleChip(label = "X", selected = showX, accent = xColor, onClick = { showX = !showX })
                AxisToggleChip(label = "Y", selected = showY, accent = yColor, onClick = { showY = !showY })
                AxisToggleChip(label = "Z", selected = showZ, accent = zColor, onClick = { showZ = !showZ })
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            ) {
                val midY = size.height / 2f
                val maxAmp = 8.0f

                // Zero and +/-4 m/s2 grid lines
                val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, midY),
                    end = Offset(size.width, midY),
                    strokeWidth = 1.5f
                )
                drawLine(
                    color = gridColor.copy(alpha = 0.55f),
                    start = Offset(0f, size.height * 0.25f),
                    end = Offset(size.width, size.height * 0.25f),
                    strokeWidth = 1f,
                    pathEffect = dash
                )
                drawLine(
                    color = gridColor.copy(alpha = 0.55f),
                    start = Offset(0f, size.height * 0.75f),
                    end = Offset(size.width, size.height * 0.75f),
                    strokeWidth = 1f,
                    pathEffect = dash
                )

                fun buildPath(selector: (TelemetrySamplePoint) -> Float): Path {
                    val path = Path()
                    val count = displayPoints.size
                    val stepX = if (count > 1) size.width / (count - 1).toFloat() else size.width
                    displayPoints.forEachIndexed { idx, pt ->
                        val clamped = selector(pt).coerceIn(-maxAmp, maxAmp)
                        val xPos = idx * stepX
                        val yPos = midY - (clamped / maxAmp) * (size.height * 0.45f)
                        if (idx == 0) path.moveTo(xPos, yPos) else path.lineTo(xPos, yPos)
                    }
                    return path
                }

                if (showX) {
                    drawPath(
                        path = buildPath { it.xMs2 },
                        color = xColor,
                        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
                if (showY) {
                    drawPath(
                        path = buildPath { it.yMs2 },
                        color = yColor,
                        style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
                if (showZ) {
                    drawPath(
                        path = buildPath { it.zMs2 },
                        color = zColor,
                        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }
        }
    }
}

@Composable
private fun AxisToggleChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        leadingIcon = {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (selected) accent else MaterialTheme.colorScheme.outline)
            )
        },
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = accent.copy(alpha = 0.16f),
            selectedLabelColor = accent
        ),
        modifier = Modifier.height(48.dp)
    )
}

private data class DonutSlice(
    val label: String,
    val detail: String,
    val valueMg: Double,
    val color: Color
)

@Composable
fun ParticulateDonutChart(
    emissions: NonExhaustEmissionsMg,
    modifier: Modifier = Modifier
) {
    val brakeTotal = (emissions.brakePm25Mg + emissions.brakePm10Mg).coerceAtLeast(0.0)
    val tireTotal = (emissions.tirePm25Mg + emissions.tirePm10Mg).coerceAtLeast(0.0)
    val dustTotal = emissions.resuspendedDustPm10Mg.coerceAtLeast(0.0)

    val brakeColor = MaterialTheme.colorScheme.error
    val tireColor = MaterialTheme.colorScheme.secondary
    val dustColor = MaterialTheme.colorScheme.tertiary

    val slices = remember(brakeTotal, tireTotal, dustTotal, brakeColor, tireColor, dustColor) {
        listOf(
            DonutSlice(
                label = "Brake Wear PM",
                detail = String.format("PM2.5: %.1f · PM10: %.1f mg", emissions.brakePm25Mg, emissions.brakePm10Mg),
                valueMg = brakeTotal,
                color = brakeColor
            ),
            DonutSlice(
                label = "Tire Abrasion PM",
                detail = String.format("PM2.5: %.1f · PM10: %.1f mg", emissions.tirePm25Mg, emissions.tirePm10Mg),
                valueMg = tireTotal,
                color = tireColor
            ),
            DonutSlice(
                label = "Road Dust PM10",
                detail = "Resuspended surface particulates",
                valueMg = dustTotal,
                color = dustColor
            )
        )
    }

    val totalSum = slices.sumOf { it.valueMg }.coerceAtLeast(0.001)
    var selectedIdx by remember { mutableIntStateOf(0) }
    val selectedSlice = slices.getOrElse(selectedIdx) { slices.first() }
    val selectedShare = (selectedSlice.valueMg / totalSum) * 100.0

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier.size(144.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .size(140.dp)
                        .pointerInput(slices) {
                            detectTapGestures { tap ->
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val dx = tap.x - cx
                                val dy = tap.y - cy
                                val dist = hypot(dx, dy)
                                if (dist >= size.width * 0.22f) {
                                    val rawDeg = ((atan2(dy, dx) * 180.0 / PI) + 90.0 + 360.0) % 360.0
                                    var acc = 0.0
                                    slices.forEachIndexed { idx, slice ->
                                        val sweep = (slice.valueMg / totalSum) * 360.0
                                        if (rawDeg >= acc && rawDeg <= acc + sweep) {
                                            selectedIdx = idx
                                            return@detectTapGestures
                                        }
                                        acc += sweep
                                    }
                                }
                            }
                        }
                ) {
                    val baseStroke = 22.dp.toPx()
                    var startAngle = -90f
                    slices.forEachIndexed { idx, slice ->
                        val sweep = ((slice.valueMg / totalSum) * 360.0).toFloat()
                        val strokeW = if (idx == selectedIdx) baseStroke + 6.dp.toPx() else baseStroke
                        val inset = strokeW / 2f
                        if (sweep > 0.5f) {
                            drawArc(
                                color = slice.color,
                                startAngle = startAngle,
                                sweepAngle = (sweep - 2.5f).coerceAtLeast(1f),
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = Size(size.width - strokeW, size.height - strokeW),
                                style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                            )
                        }
                        startAngle += sweep
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = String.format("%.0f%%", selectedShare),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = selectedSlice.color
                    )
                    Text(
                        text = String.format("%.1f mg", selectedSlice.valueMg),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Tap slice or row to inspect",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                slices.forEachIndexed { idx, slice ->
                    val isSelected = idx == selectedIdx
                    Surface(
                        color = if (isSelected) slice.color.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) slice.color else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedIdx = idx }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(slice.color)
                                )
                                Column {
                                    Text(
                                        text = slice.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = slice.detail,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = String.format("%.1f", slice.valueMg),
                                style = MaterialTheme.typography.labelLarge,
                                color = slice.color
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EmissionsTrendBarChart(
    trips: List<TripRecord>,
    onInspectTrip: (TripRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val chartTrips = remember(trips) { trips.take(8).reversed() }
    if (chartTrips.isEmpty()) return

    var selectedIdx by remember(chartTrips) { mutableIntStateOf(chartTrips.lastIndex) }
    val selectedTrip = chartTrips.getOrElse(selectedIdx) { chartTrips.last() }

    val brakeColor = MaterialTheme.colorScheme.error
    val tireColor = MaterialTheme.colorScheme.secondary
    val dustColor = MaterialTheme.colorScheme.tertiary
    val ecoColor = MaterialTheme.colorScheme.primary
    val highlightColor = MaterialTheme.colorScheme.primary

    val maxPm = remember(chartTrips) {
        chartTrips.maxOf { max(it.totalPmMg, it.brakePm25Mg + it.brakePm10Mg + it.tirePm25Mg + it.tirePm10Mg + it.resuspendedDustPm10Mg) }
            .coerceAtLeast(10.0)
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Trip Emissions & Eco-Score Trend",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Tap any bar to compare Brake, Tire & Road Dust PM",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .pointerInput(chartTrips) {
                        detectTapGestures { tap ->
                            val count = chartTrips.size
                            if (count > 0) {
                                val slotW = size.width / count.toFloat()
                                val tapped = (tap.x / slotW).toInt().coerceIn(0, count - 1)
                                selectedIdx = tapped
                            }
                        }
                    }
            ) {
                val count = chartTrips.size
                val slotW = size.width / count.toFloat()
                val barW = (slotW * 0.56f).coerceAtMost(38.dp.toPx())
                val chartH = size.height - 16.dp.toPx()

                // Guide line
                drawLine(
                    color = highlightColor.copy(alpha = 0.25f),
                    start = Offset(0f, chartH),
                    end = Offset(size.width, chartH),
                    strokeWidth = 1.5f
                )

                val ecoPoints = mutableListOf<Offset>()

                chartTrips.forEachIndexed { idx, trip ->
                    val centerX = idx * slotW + slotW / 2f
                    val leftX = centerX - barW / 2f

                    if (idx == selectedIdx) {
                        drawRoundRect(
                            color = highlightColor.copy(alpha = 0.14f),
                            topLeft = Offset(idx * slotW + 2.dp.toPx(), 0f),
                            size = Size(slotW - 4.dp.toPx(), chartH),
                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                        )
                    }

                    val brake = (trip.brakePm25Mg + trip.brakePm10Mg).coerceAtLeast(0.0)
                    val tire = (trip.tirePm25Mg + trip.tirePm10Mg).coerceAtLeast(0.0)
                    val dust = trip.resuspendedDustPm10Mg.coerceAtLeast(0.0)

                    val brakeH = ((brake / maxPm) * (chartH * 0.9f)).toFloat()
                    val tireH = ((tire / maxPm) * (chartH * 0.9f)).toFloat()
                    val dustH = ((dust / maxPm) * (chartH * 0.9f)).toFloat()

                    var curBottom = chartH
                    if (brakeH > 1f) {
                        drawRect(
                            color = brakeColor,
                            topLeft = Offset(leftX, curBottom - brakeH),
                            size = Size(barW, brakeH)
                        )
                        curBottom -= brakeH
                    }
                    if (tireH > 1f) {
                        drawRect(
                            color = tireColor,
                            topLeft = Offset(leftX, curBottom - tireH),
                            size = Size(barW, tireH)
                        )
                        curBottom -= tireH
                    }
                    if (dustH > 1f) {
                        drawRect(
                            color = dustColor,
                            topLeft = Offset(leftX, curBottom - dustH),
                            size = Size(barW, dustH)
                        )
                    }

                    val ecoY = chartH - (trip.ecoDrivingScore.coerceIn(0L, 100L) / 100f) * (chartH * 0.85f)
                    ecoPoints += Offset(centerX, ecoY)
                }

                if (ecoPoints.size >= 2) {
                    val ecoPath = Path().apply {
                        ecoPoints.forEachIndexed { idx, offset ->
                            if (idx == 0) moveTo(offset.x, offset.y) else lineTo(offset.x, offset.y)
                        }
                    }
                    drawPath(
                        path = ecoPath,
                        color = ecoColor,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
                ecoPoints.forEachIndexed { idx, pt ->
                    drawCircle(
                        color = ecoColor,
                        radius = if (idx == selectedIdx) 5.dp.toPx() else 3.2.dp.toPx(),
                        center = pt
                    )
                }
            }

            // Legend
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ChartLegendDot(color = brakeColor, label = "Brake")
                ChartLegendDot(color = tireColor, label = "Tire")
                ChartLegendDot(color = dustColor, label = "Dust")
                ChartLegendDot(color = ecoColor, label = "Eco Line")
            }

            // Selected Bar Readout
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedTrip.corridor,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = String.format(
                                "Eco %d · %.1f mg PM (%.1f km)",
                                selectedTrip.ecoDrivingScore,
                                selectedTrip.totalPmMg,
                                selectedTrip.distanceKm
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = { onInspectTrip(selectedTrip) },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Inspect")
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun RiskDistributionChart(
    hazards: List<MunicipalHazardRecord>,
    selectedFilter: String,
    onSelectFilter: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tiers = listOf(
        Triple("P1", "Critical", MaterialTheme.colorScheme.error),
        Triple("P2", "High", MaterialTheme.colorScheme.secondary),
        Triple("P3", "Moderate", MaterialTheme.colorScheme.tertiary),
        Triple("P4", "Low", MaterialTheme.colorScheme.primary)
    )
    val counts = remember(hazards) {
        tiers.map { (tag, _, _) -> hazards.count { it.riskPriority.contains(tag) } }
    }
    val maxCount = (counts.maxOrNull() ?: 1).coerceAtLeast(1)

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Risk Tier Distribution",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Tap a tier to filter",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            tiers.forEachIndexed { idx, (tag, title, color) ->
                val count = counts[idx]
                val fraction = (count.toFloat() / maxCount.toFloat()).coerceIn(0f, 1f)
                val animatedFraction by animateFloatAsState(
                    targetValue = fraction,
                    animationSpec = spring(stiffness = 320f),
                    label = "RiskBar$tag"
                )
                val isSelected = selectedFilter == tag

                Surface(
                    color = if (isSelected) color.copy(alpha = 0.14f) else Color.Transparent,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onSelectFilter(if (isSelected) "ALL" else tag)
                        }
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "$tag · $title",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) color else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "$count ticket(s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = color
                            )
                        }
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                        ) {
                            val radius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                            drawRoundRect(
                                color = color.copy(alpha = 0.18f),
                                size = size,
                                cornerRadius = radius
                            )
                            if (count > 0) {
                                drawRoundRect(
                                    color = color,
                                    size = Size(max(size.width * animatedFraction, 8.dp.toPx()), size.height),
                                    cornerRadius = radius
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Interactive speed vs. braking/pothole intensity sparkline rendered inside [TripReportModalSheet].
 */
@Composable
fun TripSparklineChart(
    events: List<TelemetryEvent>,
    report: En237AnalysisReport,
    modifier: Modifier = Modifier
) {
    val chartPoints = remember(events, report) {
        if (events.isNotEmpty()) {
            events.mapIndexed { idx, evt ->
                Triple(
                    evt.eventId.ifBlank { "E${idx + 1}" },
                    evt.speedBeforeKmh.toFloat().coerceAtLeast(evt.speedAfterKmh.toFloat()),
                    max(abs(evt.longitudinalYMs2), abs(evt.verticalZMs2)).toFloat()
                )
            }
        } else {
            val tickets = report.municipalAuthorityRiskMatrix
            if (tickets.isNotEmpty()) {
                tickets.mapIndexed { idx, ticket ->
                    Triple(
                        ticket.hotspotId.ifBlank { "HS-${idx + 1}" },
                        (report.tripSummary.ecoDrivingScore * 0.6f).coerceIn(22f, 68f),
                        (ticket.estimatedPm10SpikeMg.toFloat() / 3.2f).coerceIn(1.5f, 8.0f)
                    )
                }
            } else {
                listOf(
                    Triple("Start", 28f, 1.2f),
                    Triple("Cruise", 48f, 1.5f),
                    Triple("Stop", 12f, 3.2f)
                )
            }
        }
    }

    var selectedIdx by remember(chartPoints) { mutableIntStateOf(0) }
    val speedColor = MaterialTheme.colorScheme.primary
    val forceColor = MaterialTheme.colorScheme.error
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val maxSpeed = remember(chartPoints) { chartPoints.maxOfOrNull { it.second }?.coerceAtLeast(40f) ?: 60f }
    val maxForce = remember(chartPoints) { chartPoints.maxOfOrNull { it.third }?.coerceAtLeast(4f) ?: 8f }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Speed vs. Braking & Jolt Timeline",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${chartPoints.size} sample(s)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .pointerInput(chartPoints) {
                            detectTapGestures { offset ->
                                if (chartPoints.isNotEmpty() && size.width > 0) {
                                    val ratio = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                    val nearest = ((chartPoints.size - 1) * ratio).toInt()
                                        .coerceIn(0, chartPoints.lastIndex)
                                    selectedIdx = nearest
                                }
                            }
                        }
                ) {
                    drawLine(
                        color = gridColor.copy(alpha = 0.5f),
                        start = Offset(0f, size.height * 0.5f),
                        end = Offset(size.width, size.height * 0.5f),
                        strokeWidth = 1f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                    )

                    val count = chartPoints.size
                    val barW = if (count > 1) (size.width / count.toFloat()) * 0.34f else 20.dp.toPx()
                    val stepX = if (count > 1) size.width / (count - 1).toFloat() else size.width * 0.5f
                    val speedPath = Path()

                    chartPoints.forEachIndexed { idx, (_, speed, force) ->
                        val x = if (count > 1) idx * stepX else size.width * 0.5f
                        val barH = ((force / maxForce).coerceIn(0.05f, 1f)) * (size.height * 0.72f)
                        drawRoundRect(
                            color = forceColor.copy(alpha = if (idx == selectedIdx) 0.85f else 0.42f),
                            topLeft = Offset((x - barW / 2f).coerceIn(0f, size.width - barW), size.height - barH),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                        val speedY = size.height - ((speed / maxSpeed).coerceIn(0.05f, 1f)) * (size.height * 0.85f)
                        if (idx == 0) speedPath.moveTo(x, speedY) else speedPath.lineTo(x, speedY)
                    }

                    if (count > 1) {
                        drawPath(
                            path = speedPath,
                            color = speedColor,
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }

                    chartPoints.forEachIndexed { idx, (_, speed, _) ->
                        val x = if (count > 1) idx * stepX else size.width * 0.5f
                        val speedY = size.height - ((speed / maxSpeed).coerceIn(0.05f, 1f)) * (size.height * 0.85f)
                        drawCircle(
                            color = speedColor,
                            radius = if (idx == selectedIdx) 6.dp.toPx() else 3.5.dp.toPx(),
                            center = Offset(x, speedY)
                        )
                    }
                }
            }

            val selected = chartPoints.getOrNull(selectedIdx)
            if (selected != null) {
                Text(
                    text = String.format(
                        java.util.Locale.US,
                        "Selected [%s]: Speed ~%.0f km/h · Force/Spike %.1f m/s² (tap chart to inspect)",
                        selected.first,
                        selected.second,
                        selected.third
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
