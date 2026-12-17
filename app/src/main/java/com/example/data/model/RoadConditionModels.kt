package com.example.data.model

import com.example.data.sensor.GeoPoint

enum class TrafficLevel(val label: String) {
    FREE_FLOW("Free Flow"),
    MODERATE("Moderate Traffic"),
    HEAVY_CONGESTION("Heavy Congestion"),
    GRIDLOCK("Gridlock / Chokepoint")
}

enum class RoadSurfaceCondition(val label: String) {
    SMOOTH_PAVED("Smooth Paved"),
    WORN_PATCHED("Worn / Patched"),
    ROUGH_POTHOLED("Rough / Potholed"),
    WATERLOGGED_SLICK("Slick / Waterlogged"),
    STEEP_GHAT_GRADE("Steep Ghat / Undulating")
}

enum class SharpTurnType(val label: String) {
    MODERATE_CURVE("Curve"),
    SHARP_LEFT("Sharp Left Turn"),
    SHARP_RIGHT("Sharp Right Turn"),
    HAIRPIN_BEND("Hairpin Bend"),
    S_CURVE("Reverse S-Curve")
}

data class RoadCorridorSegment(
    val id: String,
    val roadName: String,
    val cityRegion: String,
    val points: List<GeoPoint>,
    val trafficLevel: TrafficLevel,
    val avgSpeedKmh: Int,
    val surfaceCondition: RoadSurfaceCondition,
    val surfaceMaterial: String,
    val hasSharpTurns: Boolean = false,
    val sourceTag: String = "Web Corridor Intel"
)

data class SharpTurnWarning(
    val id: String,
    val title: String,
    val corridorName: String,
    val lat: Double,
    val lng: Double,
    val turnType: SharpTurnType,
    val angleDegrees: Int,
    val recommendedMaxSpeedKmh: Int,
    val surfaceCondition: RoadSurfaceCondition,
    val trafficLevel: TrafficLevel,
    val hazardNote: String,
    val sourceTag: String = "Web Blackspot Data"
)

data class RoadWeatherGripSummary(
    val temperatureC: Double = 28.0,
    val precipitationMm: Double = 0.0,
    val visibilityLabel: String = "Clear Visibility",
    val gripCondition: String = "Dry High-Grip Asphalt",
    val wetSurfaceMultiplier: Double = 1.0,
    val isLiveWeather: Boolean = false
)

data class WebRoadOverlayState(
    val isLoading: Boolean = false,
    val lastSyncedLabel: String = "Web Reference Active",
    val errorNote: String? = null,
    val segments: List<RoadCorridorSegment> = emptyList(),
    val sharpTurns: List<SharpTurnWarning> = emptyList(),
    val weatherGrip: RoadWeatherGripSummary = RoadWeatherGripSummary(),
    val liveOsmNodesScanned: Int = 0
)

/**
 * Curated Indian road-condition, traffic congestion, and sharp-turn blackspot dataset
 * compiled from MoRTH blackspot frameworks, Jaipur traffic/ghat reports, and major highway passes.
 */
object IndianRoadConditionsCatalog {

    val segments: List<RoadCorridorSegment> = listOf(
        RoadCorridorSegment(
            id = "seg_jaipur_nahargarh",
            roadName = "Nahargarh Fort Ghat Approach Rd",
            cityRegion = "Jaipur, Rajasthan",
            points = listOf(
                GeoPoint(26.9398, 75.8256),
                GeoPoint(26.9424, 75.8208),
                GeoPoint(26.9389, 75.8184),
                GeoPoint(26.9409, 75.8142),
                GeoPoint(26.9372, 75.8155)
            ),
            trafficLevel = TrafficLevel.MODERATE,
            avgSpeedKmh = 22,
            surfaceCondition = RoadSurfaceCondition.STEEP_GHAT_GRADE,
            surfaceMaterial = "Hill Asphalt · Steep 1:10 Incline",
            hasSharpTurns = true,
            sourceTag = "MoRTH / Aravalli Ghat Survey"
        ),
        RoadCorridorSegment(
            id = "seg_jaipur_tonk_rd",
            roadName = "Tonk Road (Durgapura – Sanganer)",
            cityRegion = "Jaipur, Rajasthan",
            points = listOf(
                GeoPoint(26.8682, 75.7985),
                GeoPoint(26.8615, 75.8004),
                GeoPoint(26.8543, 75.8031),
                GeoPoint(26.8428, 75.8054)
            ),
            trafficLevel = TrafficLevel.HEAVY_CONGESTION,
            avgSpeedKmh = 18,
            surfaceCondition = RoadSurfaceCondition.WORN_PATCHED,
            surfaceMaterial = "Sealed Median Cuts · Patched Underpass",
            hasSharpTurns = false,
            sourceTag = "Jaipur Traffic Arterial Feed"
        ),
        RoadCorridorSegment(
            id = "seg_jaipur_jln_marg",
            roadName = "JLN Marg (Trimurti Circle – Tonk Puliya)",
            cityRegion = "Jaipur, Rajasthan",
            points = listOf(
                GeoPoint(26.8975, 75.8103),
                GeoPoint(26.8921, 75.8065),
                GeoPoint(26.8812, 75.8041),
                GeoPoint(26.8695, 75.8025)
            ),
            trafficLevel = TrafficLevel.HEAVY_CONGESTION,
            avgSpeedKmh = 21,
            surfaceCondition = RoadSurfaceCondition.ROUGH_POTHOLED,
            surfaceMaterial = "Asphalt Shear Zones · Signal Approaches",
            hasSharpTurns = false,
            sourceTag = "Jaipur Civic Blackspot Log"
        ),
        RoadCorridorSegment(
            id = "seg_jaipur_nh48_bhankrota",
            roadName = "NH-48 Bhankrota Bypass Interface",
            cityRegion = "Jaipur, Rajasthan",
            points = listOf(
                GeoPoint(26.8842, 75.7120),
                GeoPoint(26.8808, 75.6940),
                GeoPoint(26.8780, 75.6760),
                GeoPoint(26.8732, 75.6580)
            ),
            trafficLevel = TrafficLevel.GRIDLOCK,
            avgSpeedKmh = 15,
            surfaceCondition = RoadSurfaceCondition.WORN_PATCHED,
            surfaceMaterial = "Heavy Freight Concrete / Rutted Asphalt",
            hasSharpTurns = false,
            sourceTag = "NHAI / MoRTH Blackspot"
        ),
        RoadCorridorSegment(
            id = "seg_khandala_bor_ghat",
            roadName = "Khandala – Bor Ghat Pass (NH-48 / Expy)",
            cityRegion = "Maharashtra",
            points = listOf(
                GeoPoint(18.7745, 73.3412),
                GeoPoint(18.7681, 73.3568),
                GeoPoint(18.7615, 73.3724),
                GeoPoint(18.7557, 73.3845)
            ),
            trafficLevel = TrafficLevel.MODERATE,
            avgSpeedKmh = 34,
            surfaceCondition = RoadSurfaceCondition.STEEP_GHAT_GRADE,
            surfaceMaterial = "Concrete / High-Shear Mountain Curve",
            hasSharpTurns = true,
            sourceTag = "MoRTH Western Ghats"
        ),
        RoadCorridorSegment(
            id = "seg_kalhatty_ooty_ghat",
            roadName = "Kalhatty Sigur Ghat (36 Hairpin Corridor)",
            cityRegion = "Nilgiris, Tamil Nadu",
            points = listOf(
                GeoPoint(11.4982, 76.6705),
                GeoPoint(11.4840, 76.6780),
                GeoPoint(11.4712, 76.6845),
                GeoPoint(11.4565, 76.6910)
            ),
            trafficLevel = TrafficLevel.MODERATE,
            avgSpeedKmh = 19,
            surfaceCondition = RoadSurfaceCondition.STEEP_GHAT_GRADE,
            surfaceMaterial = "1:8 Gradient Asphalt · Engine-Brake Mandatory",
            hasSharpTurns = true,
            sourceTag = "Nilgiris Hill Highway Authority"
        ),
        RoadCorridorSegment(
            id = "seg_nandi_hills_karnataka",
            roadName = "Nandi Hills Winding Ascent Rd",
            cityRegion = "Bengaluru Rural, Karnataka",
            points = listOf(
                GeoPoint(13.3854, 77.6745),
                GeoPoint(13.3782, 77.6798),
                GeoPoint(13.3735, 77.6852),
                GeoPoint(13.3702, 77.6835)
            ),
            trafficLevel = TrafficLevel.HEAVY_CONGESTION,
            avgSpeedKmh = 20,
            surfaceCondition = RoadSurfaceCondition.SMOOTH_PAVED,
            surfaceMaterial = "Paved Hairpin Loops · Speed-Breaker Checks",
            hasSharpTurns = true,
            sourceTag = "Karnataka Traffic Police Data"
        )
    )

    val sharpTurns: List<SharpTurnWarning> = listOf(
        SharpTurnWarning(
            id = "turn_nahargarh_1",
            title = "Nahargarh Hairpin #1 (Aravalli Switchback)",
            corridorName = "Nahargarh Fort Road, Jaipur",
            lat = 26.9424,
            lng = 75.8208,
            turnType = SharpTurnType.HAIRPIN_BEND,
            angleDegrees = 132,
            recommendedMaxSpeedKmh = 20,
            surfaceCondition = RoadSurfaceCondition.STEEP_GHAT_GRADE,
            trafficLevel = TrafficLevel.MODERATE,
            hazardNote = "Blind uphill hairpin bend with steep cliff drop, high tire shoulder scrub, and heavy brake heat on descent.",
            sourceTag = "Jaipur Ghat Hazard Map"
        ),
        SharpTurnWarning(
            id = "turn_nahargarh_2",
            title = "Nahargarh Reverse S-Curve (Padao Ridge)",
            corridorName = "Nahargarh Fort Road, Jaipur",
            lat = 26.9409,
            lng = 75.8142,
            turnType = SharpTurnType.S_CURVE,
            angleDegrees = 96,
            recommendedMaxSpeedKmh = 25,
            surfaceCondition = RoadSurfaceCondition.WORN_PATCHED,
            trafficLevel = TrafficLevel.MODERATE,
            hazardNote = "Rapid left-right lateral weight transfer; avoid sudden mid-corner braking to cut PM10 brake/tire wear.",
            sourceTag = "Jaipur Ghat Hazard Map"
        ),
        SharpTurnWarning(
            id = "turn_jln_trimurti",
            title = "Trimurti Circle Acute Merge",
            corridorName = "JLN Marg, Jaipur",
            lat = 26.8975,
            lng = 75.8103,
            turnType = SharpTurnType.SHARP_LEFT,
            angleDegrees = 72,
            recommendedMaxSpeedKmh = 25,
            surfaceCondition = RoadSurfaceCondition.ROUGH_POTHOLED,
            trafficLevel = TrafficLevel.HEAVY_CONGESTION,
            hazardNote = "High pedestrian volume & stop-and-go queuing causing recurring minor collisions and heavy friction braking.",
            sourceTag = "Jaipur Road Safety Record"
        ),
        SharpTurnWarning(
            id = "turn_bhankrota_nh48",
            title = "Bhankrota Flyover Ramp Curve",
            corridorName = "NH-48 Jaipur–Ajmer Hwy",
            lat = 26.8780,
            lng = 75.6760,
            turnType = SharpTurnType.SHARP_RIGHT,
            angleDegrees = 68,
            recommendedMaxSpeedKmh = 35,
            surfaceCondition = RoadSurfaceCondition.WORN_PATCHED,
            trafficLevel = TrafficLevel.GRIDLOCK,
            hazardNote = "MoRTH highway blackspot: heavy commercial truck merging causes sudden emergency deceleration.",
            sourceTag = "MoRTH Blackspot Registry"
        ),
        SharpTurnWarning(
            id = "turn_khandala_waksai",
            title = "Khandala Bor Ghat Reverse Bend",
            corridorName = "NH-48 / Mumbai-Pune Bor Ghat",
            lat = 18.7615,
            lng = 73.3724,
            turnType = SharpTurnType.HAIRPIN_BEND,
            angleDegrees = 118,
            recommendedMaxSpeedKmh = 30,
            surfaceCondition = RoadSurfaceCondition.WATERLOGGED_SLICK,
            trafficLevel = TrafficLevel.MODERATE,
            hazardNote = "Steep gradient + mist/oil sheen risk; downshift early instead of riding friction brakes.",
            sourceTag = "MoRTH Bor Ghat Safety"
        ),
        SharpTurnWarning(
            id = "turn_kalhatty_hairpin_18",
            title = "Kalhatty 36-Hairpin Tight Bend #18",
            corridorName = "SH-700 Kalhatty Ghat, Nilgiris",
            lat = 11.4840,
            lng = 76.6780,
            turnType = SharpTurnType.HAIRPIN_BEND,
            angleDegrees = 148,
            recommendedMaxSpeedKmh = 15,
            surfaceCondition = RoadSurfaceCondition.STEEP_GHAT_GRADE,
            trafficLevel = TrafficLevel.MODERATE,
            hazardNote = "Extreme 1:8 slope hairpin bend; high brake fade risk for heavy vehicles.",
            sourceTag = "Nilgiris Hill Safety"
        ),
        SharpTurnWarning(
            id = "turn_nandi_top",
            title = "Nandi Hills Summit Hairpin Loop",
            corridorName = "Nandi Hills Rd, Karnataka",
            lat = 13.3735,
            lng = 77.6852,
            turnType = SharpTurnType.HAIRPIN_BEND,
            angleDegrees = 136,
            recommendedMaxSpeedKmh = 20,
            surfaceCondition = RoadSurfaceCondition.SMOOTH_PAVED,
            trafficLevel = TrafficLevel.HEAVY_CONGESTION,
            hazardNote = "Dense weekend 2-wheeler / car traffic and early morning fog blind spots.",
            sourceTag = "Karnataka Traffic Feed"
        )
    )
}

data class DriverHazardAdvisory(
    val title: String,
    val subtitle: String,
    val distanceKm: Double,
    val severityBadge: String,
    val isCritical: Boolean
)

object HazardProximityHelper {
    fun distanceKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val earthRadiusKm = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = kotlin.math.sin(dLat / 2) * kotlin.math.sin(dLat / 2) +
            kotlin.math.cos(Math.toRadians(lat1)) * kotlin.math.cos(Math.toRadians(lat2)) *
            kotlin.math.sin(dLng / 2) * kotlin.math.sin(dLng / 2)
        val c = 2 * kotlin.math.atan2(kotlin.math.sqrt(a), kotlin.math.sqrt(1 - a))
        return earthRadiusKm * c
    }

    fun findClosestAdvisory(
        currentLat: Double,
        currentLng: Double,
        hazards: List<MunicipalHazardRecord>,
        sharpTurns: List<SharpTurnWarning>,
        maxRangeKm: Double = 8.0
    ): DriverHazardAdvisory? {
        val activeHazardMatch = hazards
            .filter { it.status != HazardStatus.RESOLVED.name && (it.lat != 0.0 || it.lng != 0.0) }
            .map { h -> h to distanceKm(currentLat, currentLng, h.lat, h.lng) }
            .filter { (_, dist) -> dist <= maxRangeKm }
            .minByOrNull { (_, dist) -> dist }

        val sharpTurnMatch = sharpTurns
            .map { t -> t to distanceKm(currentLat, currentLng, t.lat, t.lng) }
            .filter { (_, dist) -> dist <= maxRangeKm }
            .minByOrNull { (_, dist) -> dist }

        val hazardAdvisory = activeHazardMatch?.let { (h, dist) ->
            val isCrit = h.riskPriority.contains("P1") || h.riskPriority.contains("P2")
            DriverHazardAdvisory(
                title = "Slow down smoothly: ${h.detectedDefectType} ahead",
                subtitle = "${h.locationLabel} (${String.format(java.util.Locale.US, "%.1f", dist)} km) • ${h.jurisdictionAgency.ifBlank { inferCivicJurisdictionAgency(h.locationLabel) }}",
                distanceKm = dist,
                severityBadge = h.riskPriority,
                isCritical = isCrit
            )
        }

        val turnAdvisory = sharpTurnMatch?.let { (t, dist) ->
            DriverHazardAdvisory(
                title = "${t.turnType.label} (${t.angleDegrees}°): Target ≤ ${t.recommendedMaxSpeedKmh} km/h",
                subtitle = "${t.title} (${String.format(java.util.Locale.US, "%.1f", dist)} km) • ${t.surfaceCondition.label}",
                distanceKm = dist,
                severityBadge = t.trafficLevel.label,
                isCritical = t.angleDegrees >= 100 || t.surfaceCondition == RoadSurfaceCondition.ROUGH_POTHOLED
            )
        }

        return when {
            hazardAdvisory != null && turnAdvisory != null ->
                if (hazardAdvisory.distanceKm <= turnAdvisory.distanceKm) hazardAdvisory else turnAdvisory
            hazardAdvisory != null -> hazardAdvisory
            else -> turnAdvisory
        }
    }
}

/**
 * 1-tap Waze-style quick hazard report presets for [LiveMapScreen].
 */
enum class QuickHazardPreset(
    val shortLabel: String,
    val title: String,
    val riskPriority: String,
    val defectType: String,
    val pm10SpikeMg: Double,
    val recommendedAction: String
) {
    POTHOLE(
        shortLabel = "Pothole",
        title = "Reported Pothole Crater",
        riskPriority = "CRITICAL (P1)",
        defectType = "Severe Pothole Crater",
        pm10SpikeMg = 18.5,
        recommendedAction = "Emergency cold-mix asphalt patching & warning cones."
    ),
    WATERLOGGING(
        shortLabel = "Waterlog",
        title = "Reported Stormwater Ponding",
        riskPriority = "HIGH (P2)",
        defectType = "Stormwater Ponding / Hydroplaning",
        pm10SpikeMg = 14.0,
        recommendedAction = "Clear storm drains and inspect surface drainage."
    ),
    SPEED_BREAKER(
        shortLabel = "Breaker",
        title = "Unmarked Speed Breaker",
        riskPriority = "HIGH (P2)",
        defectType = "Unpainted High-Profile Speed Hump",
        pm10SpikeMg = 12.2,
        recommendedAction = "Paint retroreflective warning stripes and add sign."
    ),
    CONGESTION(
        shortLabel = "Traffic",
        title = "Stop-Start Congestion Zone",
        riskPriority = "MEDIUM (P3)",
        defectType = "Dense Stop-Start Brake Dust Corridor",
        pm10SpikeMg = 9.6,
        recommendedAction = "Retiming intersection cycle to curb braking bursts."
    );

    fun toHazardRecord(
        userId: String,
        lat: Double,
        lng: Double,
        corridor: String
    ): MunicipalHazardRecord {
        val nowMs = System.currentTimeMillis()
        val safeLat = if (lat.isFinite()) lat.coerceIn(-90.0, 90.0) else 26.9124
        val safeLng = if (lng.isFinite()) lng.coerceIn(-180.0, 180.0) else 75.7873
        val cleanCorridor = corridor.trim().ifBlank { "Live Reported Corridor" }.take(140)
        return MunicipalHazardRecord(
            id = "rep_${nowMs}",
            userId = userId,
            tripId = "quick_report",
            corridor = cleanCorridor,
            hotspotId = "USR-${(nowMs % 9000L) + 1000L}",
            lat = safeLat,
            lng = safeLng,
            locationLabel = "${title} (${String.format(java.util.Locale.US, "%.4f, %.4f", safeLat, safeLng)})",
            riskPriority = riskPriority,
            detectedDefectType = defectType,
            estimatedPm10SpikeMg = pm10SpikeMg,
            recommendedAuthorityAction = recommendedAction,
            jurisdictionAgency = inferCivicJurisdictionAgency(cleanCorridor),
            status = HazardStatus.OPEN.name
        )
    }
}

