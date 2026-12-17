package com.example.data.network

import com.example.data.model.IndianRoadConditionsCatalog
import com.example.data.model.RoadCorridorSegment
import com.example.data.model.RoadSurfaceCondition
import com.example.data.model.RoadWeatherGripSummary
import com.example.data.model.SharpTurnType
import com.example.data.model.SharpTurnWarning
import com.example.data.model.TrafficLevel
import com.example.data.model.WebRoadOverlayState
import com.example.data.sensor.GeoPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Fetches live web road geometry, surface tags, and geometric sharp-turn curvature around any coordinate
 * via OpenStreetMap Overpass API, plus live road-grip weather from Open-Meteo, merged with curated
 * Indian traffic/blackspot corridor data.
 */
class LiveRoadConditionRepository {

    suspend fun fetchLiveRoadAndTrafficOverlay(
        centerLat: Double,
        centerLng: Double
    ): WebRoadOverlayState = withContext(Dispatchers.IO) {
        val weather = runCatching { fetchOpenMeteoGrip(centerLat, centerLng) }
            .getOrElse { RoadWeatherGripSummary() }

        val osmResult = runCatching { fetchOverpassRoadGeometry(centerLat, centerLng, weather) }

        val liveSegments = osmResult.getOrNull()?.first.orEmpty()
        val liveTurns = osmResult.getOrNull()?.second.orEmpty()
        val nodeCount = osmResult.getOrNull()?.third ?: 0

        val mergedSegments = (liveSegments + IndianRoadConditionsCatalog.segments)
            .distinctBy { it.id }
        val mergedTurns = (liveTurns + IndianRoadConditionsCatalog.sharpTurns)
            .distinctBy { it.id }

        val syncSummary = if (osmResult.isSuccess) {
            "Live OSM Web ($nodeCount nodes · ${liveSegments.size} roads · ${liveTurns.size} curves) + IN Blackspots"
        } else {
            "Curated Web Blackspots Active (Live OSM unavailable)"
        }

        WebRoadOverlayState(
            isLoading = false,
            lastSyncedLabel = syncSummary,
            errorNote = osmResult.exceptionOrNull()?.message,
            segments = mergedSegments,
            sharpTurns = mergedTurns,
            weatherGrip = weather,
            liveOsmNodesScanned = nodeCount
        )
    }

    private fun fetchOpenMeteoGrip(lat: Double, lng: Double): RoadWeatherGripSummary {
        val urlStr = String.format(
            Locale.US,
            "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current=temperature_2m,precipitation,rain,visibility&timezone=auto",
            lat,
            lng
        )
        val raw = httpGet(urlStr, timeoutMs = 6000)
        val json = JSONObject(raw)
        val current = json.optJSONObject("current") ?: return RoadWeatherGripSummary()
        val tempC = current.optDouble("temperature_2m", 28.0)
        val precipMm = max(
            current.optDouble("precipitation", 0.0),
            current.optDouble("rain", 0.0)
        )
        val visibilityMeters = current.optDouble("visibility", 10_000.0)

        val visibilityLabel = when {
            visibilityMeters < 1000.0 -> "Dense Fog (${visibilityMeters.roundToInt()}m)"
            visibilityMeters < 3000.0 -> "Haze / Low Vis (${(visibilityMeters / 1000.0).let { String.format(Locale.US, "%.1f", it) }}km)"
            else -> "Clear Visibility"
        }
        val (gripLabel, multiplier) = when {
            precipMm >= 2.5 -> "Heavy Rain / Hydroplane Risk" to 1.35
            precipMm >= 0.2 -> "Wet Slippery Surface" to 1.2
            visibilityMeters < 1000.0 -> "Foggy / Damp Surface" to 1.15
            else -> "Dry High-Grip Surface" to 1.0
        }

        return RoadWeatherGripSummary(
            temperatureC = tempC,
            precipitationMm = precipMm,
            visibilityLabel = visibilityLabel,
            gripCondition = gripLabel,
            wetSurfaceMultiplier = multiplier,
            isLiveWeather = true
        )
    }

    private fun fetchOverpassRoadGeometry(
        lat: Double,
        lng: Double,
        weather: RoadWeatherGripSummary
    ): Triple<List<RoadCorridorSegment>, List<SharpTurnWarning>, Int> {
        val radiusMeters = 2800
        val query = String.format(
            Locale.US,
            "[out:json][timeout:10];(way[\"highway\"~\"motorway|trunk|primary|secondary|tertiary\"](around:%d,%.5f,%.5f););out geom 60;",
            radiusMeters,
            lat,
            lng
        )
        val encodedQuery = URLEncoder.encode(query, StandardCharsets.UTF_8.name())
        val raw = httpGet("https://overpass-api.de/api/interpreter?data=$encodedQuery", timeoutMs = 10_000)
        return parseOverpassJson(raw, weather)
    }

    internal fun parseOverpassJson(
        rawJson: String,
        weather: RoadWeatherGripSummary
    ): Triple<List<RoadCorridorSegment>, List<SharpTurnWarning>, Int> {
        val root = JSONObject(rawJson)
        val elements = root.optJSONArray("elements") ?: return Triple(emptyList(), emptyList(), 0)

        val segments = mutableListOf<RoadCorridorSegment>()
        val sharpTurns = mutableListOf<SharpTurnWarning>()
        var totalNodes = 0

        for (i in 0 until elements.length()) {
            val el = elements.optJSONObject(i) ?: continue
            if (el.optString("type") != "way") continue
            val wayId = el.optLong("id", i.toLong())
            val tags = el.optJSONObject("tags") ?: JSONObject()
            val geom = el.optJSONArray("geometry") ?: continue
            if (geom.length() < 2) continue

            val points = ArrayList<GeoPoint>(geom.length())
            for (g in 0 until geom.length()) {
                val node = geom.optJSONObject(g) ?: continue
                val nLat = node.optDouble("lat", Double.NaN)
                val nLng = node.optDouble("lon", Double.NaN)
                if (!nLat.isNaN() && !nLng.isNaN()) {
                    points.add(GeoPoint(nLat, nLng))
                }
            }
            if (points.size < 2) continue
            totalNodes += points.size

            val tagMap = buildMap<String, String> {
                tags.keys().forEach { key -> put(key, tags.optString(key)) }
            }
            val highwayClass = tagMap["highway"].orEmpty().ifBlank { "secondary" }
            val roadName = tagMap["name"].orEmpty()
                .ifBlank { tagMap["ref"].orEmpty() }
                .ifBlank { "${highwayClass.replaceFirstChar { it.uppercase() }} Corridor" }

            val surfaceCondition = classifySurfaceCondition(tagMap, weather)
            val trafficLevel = estimateTrafficLevel(highwayClass, tagMap, weather)
            val avgSpeed = estimateAverageSpeedKmh(highwayClass, trafficLevel, surfaceCondition)
            val detectedTurns = detectGeometricSharpTurns(
                wayId = wayId,
                roadName = roadName,
                points = points,
                surfaceCondition = surfaceCondition,
                trafficLevel = trafficLevel
            )

            segments.add(
                RoadCorridorSegment(
                    id = "osm_way_$wayId",
                    roadName = roadName,
                    cityRegion = "Live OSM Area Scan",
                    points = downsamplePoints(points, maxPoints = 24),
                    trafficLevel = trafficLevel,
                    avgSpeedKmh = avgSpeed,
                    surfaceCondition = surfaceCondition,
                    surfaceMaterial = buildSurfaceMaterialLabel(tagMap),
                    hasSharpTurns = detectedTurns.isNotEmpty(),
                    sourceTag = "Live OSM Overpass"
                )
            )
            sharpTurns.addAll(detectedTurns.take(2))
        }

        return Triple(segments.take(35), sharpTurns.take(24), totalNodes)
    }

    internal fun detectGeometricSharpTurns(
        wayId: Long,
        roadName: String,
        points: List<GeoPoint>,
        surfaceCondition: RoadSurfaceCondition,
        trafficLevel: TrafficLevel
    ): List<SharpTurnWarning> {
        if (points.size < 3) return emptyList()
        val found = mutableListOf<SharpTurnWarning>()
        var lastTurnIndex = -3

        for (i in 1 until points.size - 1) {
            if (i - lastTurnIndex < 2) continue
            val a = points[i - 1]
            val b = points[i]
            val c = points[i + 1]

            val leg1Meters = haversineMeters(a, b)
            val leg2Meters = haversineMeters(b, c)
            if (leg1Meters < 8.0 || leg2Meters < 8.0) continue

            val bearing1 = bearingDegrees(a, b)
            val bearing2 = bearingDegrees(b, c)
            val signedDelta = normalizeSignedAngle(bearing2 - bearing1)
            val absAngle = abs(signedDelta)

            if (absAngle >= 40.0) {
                lastTurnIndex = i
                val turnType = when {
                    absAngle >= 95.0 -> SharpTurnType.HAIRPIN_BEND
                    signedDelta < 0 -> SharpTurnType.SHARP_LEFT
                    else -> SharpTurnType.SHARP_RIGHT
                }
                val safeSpeed = when {
                    absAngle >= 100.0 -> 20
                    absAngle >= 65.0 -> 30
                    else -> 40
                }
                found.add(
                    SharpTurnWarning(
                        id = "osm_turn_${wayId}_$i",
                        title = "${roadName} (${absAngle.roundToInt()}° ${turnType.label})",
                        corridorName = roadName,
                        lat = b.lat,
                        lng = b.lng,
                        turnType = turnType,
                        angleDegrees = absAngle.roundToInt(),
                        recommendedMaxSpeedKmh = safeSpeed,
                        surfaceCondition = surfaceCondition,
                        trafficLevel = trafficLevel,
                        hazardNote = "Live road geometry curvature ${absAngle.roundToInt()}° — brake before entry and hold steady throttle through apex to minimize tire PM.",
                        sourceTag = "Live OSM Geometry"
                    )
                )
            }
        }
        return found
    }

    internal fun classifySurfaceCondition(
        tags: Map<String, String>,
        weather: RoadWeatherGripSummary
    ): RoadSurfaceCondition {
        if (weather.precipitationMm >= 1.5) return RoadSurfaceCondition.WATERLOGGED_SLICK
        val smoothness = tags["smoothness"].orEmpty().lowercase(Locale.US)
        val surface = tags["surface"].orEmpty().lowercase(Locale.US)
        val incline = tags["incline"].orEmpty()
        return when {
            smoothness in setOf("bad", "very_bad", "horrible", "very_horrible", "impassable") ->
                RoadSurfaceCondition.ROUGH_POTHOLED
            surface in setOf("unpaved", "gravel", "dirt", "mud", "sand", "cobblestone") ->
                RoadSurfaceCondition.ROUGH_POTHOLED
            incline.contains("%") && (incline.replace("%", "").replace("-", "").toDoubleOrNull() ?: 0.0) >= 6.0 ->
                RoadSurfaceCondition.STEEP_GHAT_GRADE
            smoothness == "intermediate" || surface == "paving_stones" || tags.containsKey("construction") ->
                RoadSurfaceCondition.WORN_PATCHED
            else -> RoadSurfaceCondition.SMOOTH_PAVED
        }
    }

    internal fun estimateTrafficLevel(
        highwayClass: String,
        tags: Map<String, String>,
        weather: RoadWeatherGripSummary
    ): TrafficLevel {
        val lanes = tags["lanes"]?.toIntOrNull() ?: 2
        val maxSpeed = tags["maxspeed"]?.filter { it.isDigit() }?.toIntOrNull() ?: 50
        return when {
            tags["highway"] == "construction" || weather.precipitationMm >= 3.0 ->
                TrafficLevel.HEAVY_CONGESTION
            highwayClass in setOf("primary", "trunk") && lanes <= 2 && maxSpeed <= 50 ->
                TrafficLevel.HEAVY_CONGESTION
            highwayClass in setOf("primary", "secondary") ->
                TrafficLevel.MODERATE
            else -> TrafficLevel.FREE_FLOW
        }
    }

    private fun estimateAverageSpeedKmh(
        highwayClass: String,
        traffic: TrafficLevel,
        surface: RoadSurfaceCondition
    ): Int {
        val base = when (highwayClass) {
            "motorway" -> 80
            "trunk" -> 60
            "primary" -> 42
            "secondary" -> 34
            else -> 28
        }
        val trafficFactor = when (traffic) {
            TrafficLevel.FREE_FLOW -> 1.0
            TrafficLevel.MODERATE -> 0.72
            TrafficLevel.HEAVY_CONGESTION -> 0.45
            TrafficLevel.GRIDLOCK -> 0.28
        }
        val surfacePenalty = if (surface == RoadSurfaceCondition.ROUGH_POTHOLED) 0.75 else 1.0
        return max(12, (base * trafficFactor * surfacePenalty).roundToInt())
    }

    private fun buildSurfaceMaterialLabel(tags: Map<String, String>): String {
        val surface = tags["surface"].orEmpty().ifBlank { "paved" }
        val smooth = tags["smoothness"].orEmpty().ifBlank { "standard" }
        val lanes = tags["lanes"]?.takeIf { it.isNotBlank() }?.let { " · $it lanes" } ?: ""
        return "${surface.replaceFirstChar { it.uppercase() }} ($smooth)$lanes"
    }

    private fun downsamplePoints(points: List<GeoPoint>, maxPoints: Int): List<GeoPoint> {
        if (points.size <= maxPoints) return points
        val step = points.size.toDouble() / maxPoints
        return List(maxPoints) { idx ->
            points[(idx * step).toInt().coerceIn(0, points.lastIndex)]
        }
    }

    private fun bearingDegrees(a: GeoPoint, b: GeoPoint): Double {
        val lat1 = Math.toRadians(a.lat)
        val lat2 = Math.toRadians(b.lat)
        val dLon = Math.toRadians(b.lng - a.lng)
        val y = sin(dLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }

    private fun normalizeSignedAngle(angle: Double): Double {
        var a = (angle + 180.0) % 360.0
        if (a < 0) a += 360.0
        return a - 180.0
    }

    private fun haversineMeters(a: GeoPoint, b: GeoPoint): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLon = Math.toRadians(b.lng - a.lng)
        val sinLat = sin(dLat / 2.0)
        val sinLon = sin(dLon / 2.0)
        val h = sinLat * sinLat + cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sinLon * sinLon
        return 2.0 * r * atan2(sqrt(h), sqrt(1.0 - h))
    }

    private fun httpGet(urlStr: String, timeoutMs: Int): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            setRequestProperty("User-Agent", "EcoTreadAI-Android/1.0")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
