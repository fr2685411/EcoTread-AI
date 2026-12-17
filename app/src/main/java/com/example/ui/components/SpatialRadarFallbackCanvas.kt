package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import com.example.data.model.MunicipalHazardRecord
import com.example.data.model.RoadCorridorSegment
import com.example.data.model.RoadSurfaceCondition
import com.example.data.model.SharpTurnWarning
import com.example.data.model.TelemetryEvent
import com.example.data.model.TrafficLevel
import com.example.data.sensor.GeoPoint
import com.example.data.sensor.LiveTelemetryState
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

data class SpatialPinHit(
    val title: String,
    val subtitle: String,
    val lat: Double,
    val lng: Double,
    val priorityBadge: String? = null,
    val hotspotId: String? = null,
    val trafficBadge: String? = null,
    val roadConditionBadge: String? = null,
    val turnBadge: String? = null
)

@Composable
fun SpatialRadarFallbackCanvas(
    liveTelemetry: LiveTelemetryState,
    hazards: List<MunicipalHazardRecord>,
    roadSegments: List<RoadCorridorSegment>,
    sharpTurns: List<SharpTurnWarning>,
    showTrafficLayer: Boolean,
    showRoadConditionLayer: Boolean,
    showSharpTurnsLayer: Boolean,
    demoEvents: List<TelemetryEvent>,
    showDemoOverlay: Boolean,
    focusCenterLat: Double,
    focusCenterLng: Double,
    focusedLat: Double?,
    focusedLng: Double?,
    focusedLabel: String?,
    onSelectPin: (SpatialPinHit) -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val errorColor = MaterialTheme.colorScheme.error
    val onSurface = MaterialTheme.colorScheme.onSurface

    // Filter segments/turns near the active viewport focus (within ~0.25 degrees ~27 km)
    val localSegments = remember(roadSegments, focusCenterLat, focusCenterLng) {
        roadSegments.filter { seg ->
            seg.points.any { pt ->
                abs(pt.lat - focusCenterLat) < 0.25 && abs(pt.lng - focusCenterLng) < 0.25
            }
        }.ifEmpty { roadSegments.take(4) }
    }

    val localTurns = remember(sharpTurns, focusCenterLat, focusCenterLng) {
        sharpTurns.filter { turn ->
            abs(turn.lat - focusCenterLat) < 0.25 && abs(turn.lng - focusCenterLng) < 0.25
        }
    }

    val allLatLngs = remember(
        focusCenterLat,
        focusCenterLng,
        liveTelemetry.routeTrack,
        liveTelemetry.capturedEvents,
        hazards,
        localSegments,
        localTurns,
        demoEvents,
        showDemoOverlay,
        focusedLat,
        focusedLng
    ) {
        buildList {
            add(GeoPoint(focusCenterLat, focusCenterLng))
            addAll(liveTelemetry.routeTrack)
            liveTelemetry.capturedEvents.forEach { add(GeoPoint(it.lat, it.lng)) }
            hazards.filter { abs(it.lat - focusCenterLat) < 0.25 && abs(it.lng - focusCenterLng) < 0.25 }
                .forEach { add(GeoPoint(it.lat, it.lng)) }
            localSegments.forEach { addAll(it.points) }
            localTurns.forEach { add(GeoPoint(it.lat, it.lng)) }
            if (showDemoOverlay) {
                demoEvents.forEach { add(GeoPoint(it.lat, it.lng)) }
            }
            if (focusedLat != null && focusedLng != null) {
                add(GeoPoint(focusedLat, focusedLng))
            }
        }
    }

    val minLat = allLatLngs.minOfOrNull { it.lat } ?: (focusCenterLat - 0.02)
    val maxLat = allLatLngs.maxOfOrNull { it.lat } ?: (focusCenterLat + 0.02)
    val minLng = allLatLngs.minOfOrNull { it.lng } ?: (focusCenterLng - 0.02)
    val maxLng = allLatLngs.maxOfOrNull { it.lng } ?: (focusCenterLng + 0.02)

    val latSpan = max(0.018, (maxLat - minLat) * 1.35)
    val lngSpan = max(0.018, (maxLng - minLng) * 1.35)
    val centerLat = (minLat + maxLat) / 2.0
    val centerLng = (minLng + maxLng) / 2.0

    fun toScreenOffset(lat: Double, lng: Double, width: Float, height: Float): Offset {
        val normX = ((lng - (centerLng - lngSpan / 2.0)) / lngSpan).toFloat().coerceIn(0.07f, 0.93f)
        val normY = (1.0 - ((lat - (centerLat - latSpan / 2.0)) / latSpan)).toFloat().coerceIn(0.24f, 0.70f)
        return Offset(x = normX * width, y = normY * height)
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .pointerInput(
                hazards,
                localSegments,
                localTurns,
                liveTelemetry.capturedEvents,
                demoEvents,
                showDemoOverlay,
                centerLat,
                centerLng
            ) {
                detectTapGestures { tap ->
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    val hitCandidates = buildList {
                        localTurns.forEach { turn ->
                            add(
                                toScreenOffset(turn.lat, turn.lng, w, h) to SpatialPinHit(
                                    title = turn.title,
                                    subtitle = turn.hazardNote,
                                    lat = turn.lat,
                                    lng = turn.lng,
                                    hotspotId = turn.id,
                                    trafficBadge = turn.trafficLevel.label,
                                    roadConditionBadge = turn.surfaceCondition.label,
                                    turnBadge = "${turn.angleDegrees}° ${turn.turnType.label} · ≤${turn.recommendedMaxSpeedKmh} km/h"
                                )
                            )
                        }
                        localSegments.forEach { seg ->
                            val mid = seg.points[seg.points.size / 2]
                            add(
                                toScreenOffset(mid.lat, mid.lng, w, h) to SpatialPinHit(
                                    title = seg.roadName,
                                    subtitle = "${seg.surfaceMaterial} · ${seg.sourceTag}",
                                    lat = mid.lat,
                                    lng = mid.lng,
                                    trafficBadge = "${seg.trafficLevel.label} (${seg.avgSpeedKmh} km/h)",
                                    roadConditionBadge = seg.surfaceCondition.label,
                                    turnBadge = if (seg.hasSharpTurns) "Sharp Curves Present" else null
                                )
                            )
                        }
                        hazards.filter { it.lat != 0.0 || it.lng != 0.0 }.forEach { hazard ->
                            add(
                                toScreenOffset(hazard.lat, hazard.lng, w, h) to SpatialPinHit(
                                    title = hazard.locationLabel,
                                    subtitle = "${hazard.detectedDefectType} · +${String.format("%.1f", hazard.estimatedPm10SpikeMg)} mg PM10",
                                    lat = hazard.lat,
                                    lng = hazard.lng,
                                    priorityBadge = hazard.riskPriority,
                                    hotspotId = hazard.hotspotId,
                                    roadConditionBadge = hazard.detectedDefectType
                                )
                            )
                        }
                        liveTelemetry.capturedEvents.forEach { evt ->
                            add(
                                toScreenOffset(evt.lat, evt.lng, w, h) to SpatialPinHit(
                                    title = evt.areaHint,
                                    subtitle = "Live Event ${evt.eventId} · Z:${String.format("%.1f", evt.verticalZMs2)} m/s²",
                                    lat = evt.lat,
                                    lng = evt.lng,
                                    hotspotId = evt.eventId
                                )
                            )
                        }
                        if (showDemoOverlay) {
                            demoEvents.forEach { evt ->
                                add(
                                    toScreenOffset(evt.lat, evt.lng, w, h) to SpatialPinHit(
                                        title = evt.areaHint,
                                        subtitle = "Reference Corridor ${evt.eventId} · Z:${String.format("%.1f", evt.verticalZMs2)} m/s²",
                                        lat = evt.lat,
                                        lng = evt.lng,
                                        hotspotId = evt.eventId
                                    )
                                )
                            }
                        }
                    }

                    val nearest = hitCandidates.minByOrNull { (pt, _) -> hypot(pt.x - tap.x, pt.y - tap.y) }
                    if (nearest != null && hypot(nearest.first.x - tap.x, nearest.first.y - tap.y) <= 78f) {
                        onSelectPin(nearest.second)
                    } else {
                        val tappedLng = (centerLng - lngSpan / 2.0) + (tap.x / w) * lngSpan
                        val tappedLat = (centerLat - latSpan / 2.0) + (1.0 - (tap.y / h)) * latSpan
                        onSelectPin(
                            SpatialPinHit(
                                title = "Selected Road Coordinate",
                                subtitle = "Tap Sharp Turn or Corridor segment to inspect traffic & surface",
                                lat = tappedLat,
                                lng = tappedLng
                            )
                        )
                    }
                }
            }
    ) {
        val cols = 8
        val rows = 12
        for (c in 1 until cols) {
            val x = size.width * (c / cols.toFloat())
            drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
        }
        for (r in 1 until rows) {
            val y = size.height * (r / rows.toFloat())
            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        }

        // Dual-ribbon Road Surface Condition (outer casing) + Traffic State (inner flow)
        localSegments.forEach { seg ->
            if (seg.points.size >= 2) {
                val path = Path()
                seg.points.forEachIndexed { idx, pt ->
                    val offset = toScreenOffset(pt.lat, pt.lng, size.width, size.height)
                    if (idx == 0) path.moveTo(offset.x, offset.y) else path.lineTo(offset.x, offset.y)
                }

                if (showRoadConditionLayer) {
                    val surfaceColor = when (seg.surfaceCondition) {
                        RoadSurfaceCondition.SMOOTH_PAVED -> primaryColor.copy(alpha = 0.55f)
                        RoadSurfaceCondition.WORN_PATCHED -> secondaryColor.copy(alpha = 0.65f)
                        RoadSurfaceCondition.ROUGH_POTHOLED,
                        RoadSurfaceCondition.WATERLOGGED_SLICK,
                        RoadSurfaceCondition.STEEP_GHAT_GRADE -> errorColor.copy(alpha = 0.62f)
                    }
                    drawPath(
                        path = path,
                        color = surfaceColor,
                        style = Stroke(width = 18f, cap = StrokeCap.Round)
                    )
                }

                if (showTrafficLayer) {
                    val trafficColor = when (seg.trafficLevel) {
                        TrafficLevel.FREE_FLOW -> primaryColor
                        TrafficLevel.MODERATE -> secondaryColor
                        TrafficLevel.HEAVY_CONGESTION -> tertiaryColor
                        TrafficLevel.GRIDLOCK -> errorColor
                    }
                    drawPath(
                        path = path,
                        color = trafficColor,
                        style = Stroke(width = 7f, cap = StrokeCap.Round)
                    )
                }
            }
        }

        // Demo overlay route polyline
        if (showDemoOverlay && demoEvents.size >= 2) {
            val demoPath = Path()
            demoEvents.forEachIndexed { index, evt ->
                val pt = toScreenOffset(evt.lat, evt.lng, size.width, size.height)
                if (index == 0) demoPath.moveTo(pt.x, pt.y) else demoPath.lineTo(pt.x, pt.y)
            }
            drawPath(
                path = demoPath,
                color = secondaryColor.copy(alpha = 0.7f),
                style = Stroke(width = 5f, cap = StrokeCap.Round)
            )
        }

        // Live recorded GPS route track
        if (liveTelemetry.routeTrack.size >= 2) {
            val trackPath = Path()
            liveTelemetry.routeTrack.forEachIndexed { index, geo ->
                val pt = toScreenOffset(geo.lat, geo.lng, size.width, size.height)
                if (index == 0) trackPath.moveTo(pt.x, pt.y) else trackPath.lineTo(pt.x, pt.y)
            }
            drawPath(
                path = trackPath,
                color = primaryColor,
                style = Stroke(width = 8f, cap = StrokeCap.Round)
            )
        }

        // Sharp Turn diamond/ring markers
        if (showSharpTurnsLayer) {
            localTurns.forEach { turn ->
                val pt = toScreenOffset(turn.lat, turn.lng, size.width, size.height)
                drawCircle(color = secondaryColor.copy(alpha = 0.25f), radius = 32f, center = pt)
                drawCircle(color = secondaryColor, radius = 12f, center = pt)
                drawCircle(color = onSurface, radius = 14f, center = pt, style = Stroke(width = 2.5f))
            }
        }

        // Municipal hazard markers
        hazards.filter { it.lat != 0.0 || it.lng != 0.0 }.forEach { hazard ->
            val pt = toScreenOffset(hazard.lat, hazard.lng, size.width, size.height)
            val pinColor = when {
                hazard.riskPriority.contains("P1") -> errorColor
                hazard.riskPriority.contains("P2") -> secondaryColor
                hazard.riskPriority.contains("P3") -> tertiaryColor
                else -> primaryColor
            }
            drawCircle(color = pinColor.copy(alpha = 0.18f), radius = 30f, center = pt)
            drawCircle(color = pinColor, radius = 11f, center = pt)
        }

        // Live sensor event markers
        liveTelemetry.capturedEvents.forEach { evt ->
            val pt = toScreenOffset(evt.lat, evt.lng, size.width, size.height)
            val isSpike = abs(evt.verticalZMs2) > 4.0 || evt.longitudinalYMs2 < -3.0
            drawCircle(
                color = if (isSpike) errorColor else tertiaryColor,
                radius = 9f,
                center = pt
            )
        }

        // Deep-linked focal point
        if (focusedLat != null && focusedLng != null && focusedLabel != null) {
            val pt = toScreenOffset(focusedLat, focusedLng, size.width, size.height)
            drawCircle(color = tertiaryColor.copy(alpha = 0.25f), radius = 38f, center = pt)
            drawCircle(color = tertiaryColor, radius = 12f, center = pt)
        }

        // Live vehicle position indicator
        val vehiclePt = toScreenOffset(liveTelemetry.currentLat, liveTelemetry.currentLng, size.width, size.height)
        drawCircle(color = primaryColor.copy(alpha = 0.22f), radius = 32f, center = vehiclePt)
        drawCircle(color = primaryColor, radius = 12f, center = vehiclePt)
        drawCircle(color = onSurface, radius = 12f, center = vehiclePt, style = Stroke(width = 3f))
    }
}
