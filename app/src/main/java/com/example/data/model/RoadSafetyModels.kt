package com.example.data.model

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Classifies road and traffic events detected via 3-axis accelerometer + GPS speed drops.
 */
enum class RoadAnomalyType(val label: String) {
    POTHOLE("Pothole"),
    SPEED_BUMPER("Speed Bumper"),
    SHARP_TURN("Sharp Turn"),
    TRAFFIC_BOTTLENECK("Traffic Optimization Spot")
}

enum class RouteSafetyTier(val label: String, val driverAdvice: String) {
    SAFE("Safe Route", "Smooth surface and steady traffic flow. Maintain eco-coasting."),
    MODERATE("Moderate Caution", "Minor bumpers or congestion ahead. Anticipate stops smoothly."),
    HAZARDOUS("Hazardous Route", "Multiple potholes, sharp bends, or braking bottlenecks. Reduce speed early."),
    DANGEROUS("Dangerous Route", "Severe road defects or critical P1 hotspots detected. Drive with high caution.")
}

data class ClassifiedRoadEvent(
    val eventId: String,
    val type: RoadAnomalyType,
    val areaHint: String,
    val lat: Double,
    val lng: Double,
    val severityScore: Int,
    val guidanceNote: String
)

data class TrafficOptimizationSpot(
    val spotId: String,
    val locationLabel: String,
    val lat: Double,
    val lng: Double,
    val issueSummary: String,
    val recommendedTrafficFix: String,
    val agency: String
)

data class RouteSafetyAssessment(
    val safetyScore: Int,
    val tier: RouteSafetyTier,
    val potholeCount: Int,
    val bumperCount: Int,
    val sharpTurnCount: Int,
    val trafficOptimizationCount: Int,
    val optimizationSpots: List<TrafficOptimizationSpot>,
    val repairSummaryForAuthorities: String
)

object RouteSafetyAnalyzer {

    /**
     * Classifies a single telemetry event into Pothole, Speed Bumper, Sharp Turn, or Traffic Bottleneck.
     */
    fun classifyEvent(event: TelemetryEvent): ClassifiedRoadEvent {
        val absX = abs(event.lateralXMs2)
        val absZ = abs(event.verticalZMs2)
        val brakingDrop = event.speedBeforeKmh - event.speedAfterKmh
        val isHarshBrake = event.longitudinalYMs2 <= -2.6 || brakingDrop >= 20.0

        val type = when {
            absZ >= 4.2 -> RoadAnomalyType.POTHOLE
            absX >= 2.5 -> RoadAnomalyType.SHARP_TURN
            absZ >= 2.2 -> RoadAnomalyType.SPEED_BUMPER
            isHarshBrake -> RoadAnomalyType.TRAFFIC_BOTTLENECK
            else -> RoadAnomalyType.SPEED_BUMPER
        }

        val severity = when (type) {
            RoadAnomalyType.POTHOLE -> (absZ * 14.0).roundToInt().coerceIn(40, 100)
            RoadAnomalyType.SHARP_TURN -> (absX * 20.0).roundToInt().coerceIn(35, 95)
            RoadAnomalyType.SPEED_BUMPER -> (absZ * 16.0).roundToInt().coerceIn(25, 80)
            RoadAnomalyType.TRAFFIC_BOTTLENECK -> (abs(event.longitudinalYMs2) * 16.0).roundToInt().coerceIn(30, 95)
        }

        val note = when (type) {
            RoadAnomalyType.POTHOLE -> "Slow down smoothly before impact zone; report for patching."
            RoadAnomalyType.SPEED_BUMPER -> "Speed breaker / undulation ahead — brake gently ahead of bump."
            RoadAnomalyType.SHARP_TURN -> "High cornering load (${String.format(java.util.Locale.US, "%.1f", absX)} m/s²) — reduce entry speed."
            RoadAnomalyType.TRAFFIC_BOTTLENECK -> "Abrupt stop-start queue (${event.speedBeforeKmh.roundToInt()}→${event.speedAfterKmh.roundToInt()} km/h) — needs signal/flow tuning."
        }

        return ClassifiedRoadEvent(
            eventId = event.eventId,
            type = type,
            areaHint = event.areaHint,
            lat = event.lat,
            lng = event.lng,
            severityScore = severity,
            guidanceNote = note
        )
    }

    /**
     * Evaluates overall route safety and detects spots needing municipal repair or traffic optimization.
     */
    fun assessRoute(
        events: List<TelemetryEvent>,
        hazards: List<MunicipalRiskTicket>,
        roadQualityIndex: Int,
        sharpTurns: List<SharpTurnWarning> = emptyList(),
        roadSegments: List<RoadCorridorSegment> = emptyList()
    ): RouteSafetyAssessment {
        val classified = events.map { classifyEvent(it) }
        val potholeFromEvents = events.count { abs(it.verticalZMs2) >= 4.2 }
        val bumperFromEvents = events.count { abs(it.verticalZMs2) in 2.2..4.19 }
        val turnFromEvents = events.count { abs(it.lateralXMs2) >= 2.5 }
        val bottleneckFromEvents = events.count {
            it.longitudinalYMs2 <= -2.6 || (it.speedBeforeKmh - it.speedAfterKmh) >= 20.0
        }

        val activeP1Count = hazards.count { it.riskPriority.contains("P1") }
        val activeP2Count = hazards.count { it.riskPriority.contains("P2") }
        val bumperHazards = hazards.count {
            val lower = it.detectedDefectType.lowercase(java.util.Locale.US)
            "breaker" in lower || "hump" in lower || "bump" in lower
        }
        val potholeHazards = hazards.count {
            val lower = it.detectedDefectType.lowercase(java.util.Locale.US)
            "pothole" in lower || "crater" in lower || "ponding" in lower || "undulat" in lower
        }
        val trafficHazards = hazards.filter {
            val lower = (it.detectedDefectType + " " + it.recommendedAuthorityAction).lowercase(java.util.Locale.US)
            "traffic" in lower || "congestion" in lower || "signal" in lower || "stop" in lower || "braking" in lower
        }

        val eventBottlenecks = classified
            .filter { it.type == RoadAnomalyType.TRAFFIC_BOTTLENECK }
            .mapIndexed { idx, evt ->
                TrafficOptimizationSpot(
                    spotId = "OPT-E${idx + 1}",
                    locationLabel = evt.areaHint,
                    lat = evt.lat,
                    lng = evt.lng,
                    issueSummary = evt.guidanceNote,
                    recommendedTrafficFix = "Adjust signal cycle / add advance braking warning & merge channelization.",
                    agency = inferCivicJurisdictionAgency(evt.areaHint)
                )
            }

        val hazardBottlenecks = trafficHazards.mapIndexed { idx, ticket ->
            TrafficOptimizationSpot(
                spotId = "OPT-H${idx + 1}",
                locationLabel = ticket.locationLabel,
                lat = ticket.lat,
                lng = ticket.lng,
                issueSummary = "${ticket.detectedDefectType} (+${String.format(java.util.Locale.US, "%.1f", ticket.estimatedPm10SpikeMg)} mg PM10)",
                recommendedTrafficFix = ticket.recommendedAuthorityAction,
                agency = ticket.jurisdictionAgency
            )
        }

        val segmentBottlenecks = roadSegments
            .filter { it.trafficLevel == TrafficLevel.HEAVY_CONGESTION || it.trafficLevel == TrafficLevel.GRIDLOCK }
            .mapIndexed { idx, seg ->
                TrafficOptimizationSpot(
                    spotId = "OPT-S${idx + 1}",
                    locationLabel = seg.roadName,
                    lat = seg.points.firstOrNull()?.lat ?: 26.9124,
                    lng = seg.points.firstOrNull()?.lng ?: 75.7873,
                    issueSummary = "${seg.trafficLevel.label} · ${seg.surfaceCondition.label}",
                    recommendedTrafficFix = "Optimize green-wave signal timing and clear curb bottlenecks.",
                    agency = inferCivicJurisdictionAgency(seg.roadName)
                )
            }

        val allOptimizationSpots = (eventBottlenecks + hazardBottlenecks + segmentBottlenecks)
            .distinctBy { it.locationLabel }
            .take(8)

        val totalPotholes = max(potholeFromEvents, potholeHazards)
        val totalBumpers = max(bumperFromEvents, bumperHazards)
        val totalTurns = max(turnFromEvents, sharpTurns.size.coerceAtMost(4))
        val totalTrafficSpots = allOptimizationSpots.size

        val baseScore = roadQualityIndex.coerceIn(0, 100)
        val penalty = (activeP1Count * 14) +
            (activeP2Count * 7) +
            (totalTrafficSpots * 4) +
            (bottleneckFromEvents * 3)
        val safetyScore = (baseScore - penalty).coerceIn(12, 100)

        val tier = when {
            activeP1Count >= 2 || safetyScore < 42 -> RouteSafetyTier.DANGEROUS
            activeP1Count >= 1 || safetyScore < 62 -> RouteSafetyTier.HAZARDOUS
            safetyScore < 80 -> RouteSafetyTier.MODERATE
            else -> RouteSafetyTier.SAFE
        }

        val authoritySummary = when {
            activeP1Count > 0 && totalTrafficSpots > 0 ->
                "$activeP1Count P1 road repair hotspot(s) + $totalTrafficSpots traffic optimization zone(s) flagged for civic dispatch."
            activeP1Count > 0 ->
                "$activeP1Count critical P1 pothole/surface defect(s) require 48-hour municipal repair."
            totalTrafficSpots > 0 ->
                "$totalTrafficSpots stop-and-go congestion bottleneck(s) identified for signal timing optimization."
            else ->
                "Route meets baseline structural safety; continue routine crowd-verified monitoring."
        }

        return RouteSafetyAssessment(
            safetyScore = safetyScore,
            tier = tier,
            potholeCount = totalPotholes,
            bumperCount = totalBumpers,
            sharpTurnCount = totalTurns,
            trafficOptimizationCount = totalTrafficSpots,
            optimizationSpots = allOptimizationSpots,
            repairSummaryForAuthorities = authoritySummary
        )
    }

    /**
     * Live map & HUD snapshot assessment from currently observed hazards, turns, and road segments.
     */
    fun assessLiveCorridor(
        hazards: List<MunicipalHazardRecord>,
        sharpTurns: List<SharpTurnWarning>,
        roadSegments: List<RoadCorridorSegment>
    ): RouteSafetyAssessment {
        val openHazards = hazards.filter { HazardStatus.fromRaw(it.status) != HazardStatus.RESOLVED }
        val tickets = openHazards.map {
            MunicipalRiskTicket(
                hotspotId = it.hotspotId,
                lat = it.lat,
                lng = it.lng,
                locationLabel = it.locationLabel,
                riskPriority = it.riskPriority,
                detectedDefectType = it.detectedDefectType,
                estimatedPm10SpikeMg = it.estimatedPm10SpikeMg,
                recommendedAuthorityAction = it.recommendedAuthorityAction,
                jurisdictionAgency = it.jurisdictionAgency
            )
        }
        val roughCount = roadSegments.count { it.surfaceCondition == RoadSurfaceCondition.ROUGH_POTHOLED }
        val estimatedRoadIndex = (90 - (roughCount * 10) - (tickets.size * 5)).coerceIn(25, 96)
        return assessRoute(
            events = emptyList(),
            hazards = tickets,
            roadQualityIndex = estimatedRoadIndex,
            sharpTurns = sharpTurns,
            roadSegments = roadSegments
        )
    }
}
