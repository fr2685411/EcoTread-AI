package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max

enum class PowertrainType(
    val apiValue: String,
    val displayLabel: String,
    val defaultMassKg: Int,
    val defaultRegenFactor: Double,
    val defaultTireMultiplier: Double
) {
    ICE_PETROL("ICE_PETROL", "ICE Petrol", 1620, 0.0, 1.0),
    ICE_DIESEL("ICE_DIESEL", "ICE Diesel", 1780, 0.0, 1.05),
    HYBRID("HYBRID", "Hybrid", 1740, 0.65, 1.06),
    EV("EV", "Electric (EV)", 1960, 0.72, 1.20);

    companion object {
        fun fromRaw(raw: String?): PowertrainType =
            entries.firstOrNull { it.apiValue == raw || it.name == raw } ?: ICE_PETROL
    }
}

enum class HazardStatus(val label: String) {
    OPEN("Open"),
    DISPATCHED("Dispatched"),
    RESOLVED("Resolved");

    companion object {
        fun fromRaw(raw: String?): HazardStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

data class VehicleProfile(
    val vehicleId: String = "tata_nexon_petrol",
    val city: String = "Jaipur, Rajasthan",
    val corridor: String = "Live Urban Corridor",
    val vehicleClass: String = "Tata Nexon Fearless 1.2L Turbo",
    val powertrain: PowertrainType = PowertrainType.ICE_PETROL,
    val kerbWeightKg: Int = 1285,
    val passengerCargoKg: Int = 120,
    val estimatedMassKg: Int = 1405,
    val engineSpec: String = "1199 cc Turbocharged Revotron",
    val powerLabel: String = "118 bhp @ 5500 rpm",
    val torqueNm: Int = 170,
    val regenBrakingFactor: Double = 0.0,
    val tireWearMultiplier: Double = 1.0,
    val previousCumulativeBrakeWearPercent: Double = 42.0,
    val previousCumulativeTireWearPercent: Double = 36.0
)

data class TelemetryEvent(
    val eventId: String,
    val lat: Double,
    val lng: Double,
    val areaHint: String,
    val speedBeforeKmh: Double,
    val speedAfterKmh: Double,
    val longitudinalYMs2: Double,
    val lateralXMs2: Double,
    val verticalZMs2: Double
) {
    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("event_id", eventId)
        put("lat", lat)
        put("lng", lng)
        put("area_hint", areaHint)
        put("speed_before_kmh", speedBeforeKmh)
        put("speed_after_kmh", speedAfterKmh)
        put("longitudinal_y_ms2", longitudinalYMs2)
        put("lateral_x_ms2", lateralXMs2)
        put("vertical_z_ms2", verticalZMs2)
    }
}

object PhysicsEmissionMath {
    private const val GRAVITY_MS2 = 9.80665

    /**
     * Computes dissipated braking kinetic energy in kilojoules:
     * E = 0.5 * m * (v_start^2 - v_end^2) + downhill potential energy contribution (-m * g * deltaH),
     * where v is converted from km/h to m/s and downhill descents (deltaH < 0) increase brake heat load.
     */
    fun computeBrakingEnergyDropKj(
        massKg: Int,
        speedBeforeKmh: Double,
        speedAfterKmh: Double,
        elevationDeltaM: Double = 0.0
    ): Double {
        if (speedBeforeKmh <= speedAfterKmh && elevationDeltaM >= 0.0) return 0.0
        val vStartMs = speedBeforeKmh / 3.6
        val vEndMs = max(0.0, speedAfterKmh) / 3.6
        val kineticJ = if (speedBeforeKmh > speedAfterKmh) {
            0.5 * massKg * ((vStartMs * vStartMs) - (vEndMs * vEndMs))
        } else 0.0
        // Downhill descent (elevationDeltaM < 0) converts potential energy into braking dissipation
        val slopeBrakingJ = if (elevationDeltaM < 0.0) {
            massKg * GRAVITY_MS2 * (-elevationDeltaM) * 0.25
        } else 0.0
        return max(0.0, (kineticJ + slopeBrakingJ) / 1000.0)
    }

    fun computeTotalTripDissipatedKj(payload: TripTelemetryPayload): Double {
        val perEventElevation = if (payload.telemetryEvents.isNotEmpty()) {
            payload.elevationDeltaM / payload.telemetryEvents.size.toDouble()
        } else 0.0
        return payload.telemetryEvents.sumOf { evt ->
            computeBrakingEnergyDropKj(
                massKg = payload.estimatedMassKg,
                speedBeforeKmh = evt.speedBeforeKmh,
                speedAfterKmh = evt.speedAfterKmh,
                elevationDeltaM = perEventElevation
            )
        }
    }
}

data class TripTelemetryPayload(
    val city: String,
    val corridor: String,
    val distanceKm: Double,
    val vehicleClass: String,
    val powertrain: PowertrainType,
    val estimatedMassKg: Int,
    val previousCumulativeBrakeWearPercent: Double,
    val telemetryEvents: List<TelemetryEvent>,
    val demoMode: Boolean,
    val engineSpec: String = "",
    val powerLabel: String = "",
    val torqueNm: Int = 0,
    val regenBrakingFactor: Double = powertrain.defaultRegenFactor,
    val tireWearMultiplier: Double = powertrain.defaultTireMultiplier,
    val previousCumulativeTireWearPercent: Double = 36.0,
    val elevationDeltaM: Double = 0.0,
    val slopeGradePercent: Double = 0.0,
    val activeSensorsSummary: String = "Accel + GPS",
    val modeLabel: String = if (demoMode) "Jaipur Corridor Replay" else "Live Sensor Drive"
) {
    val totalDissipatedKineticEnergyKj: Double
        get() = PhysicsEmissionMath.computeTotalTripDissipatedKj(this)

    fun toPromptJson(): String {
        val metadata = JSONObject().apply {
            put("city", city)
            put("corridor", corridor)
            put("mode", modeLabel)
            put("distance_km", distanceKm)
            put("vehicle_class", vehicleClass)
            put("powertrain", powertrain.apiValue)
            put("estimated_mass_kg", estimatedMassKg)
            put("regen_braking_factor", regenBrakingFactor)
            put("tire_wear_multiplier", tireWearMultiplier)
            put("dissipated_kinetic_energy_kj", String.format(java.util.Locale.US, "%.2f", totalDissipatedKineticEnergyKj).toDouble())
            put("elevation_delta_m", String.format(java.util.Locale.US, "%.1f", elevationDeltaM).toDouble())
            put("slope_grade_percent", String.format(java.util.Locale.US, "%.1f", slopeGradePercent).toDouble())
            put("sensors_used", activeSensorsSummary)
            if (engineSpec.isNotBlank()) put("engine_or_battery", engineSpec)
            if (powerLabel.isNotBlank()) put("power_output", powerLabel)
            if (torqueNm > 0) put("torque_nm", torqueNm)
            put("previous_cumulative_brake_wear_percent", previousCumulativeBrakeWearPercent)
            put("previous_cumulative_tire_wear_percent", previousCumulativeTireWearPercent)
        }
        val eventsArray = JSONArray().apply {
            telemetryEvents.forEach { put(it.toJsonObject()) }
        }
        return JSONObject().apply {
            put("trip_metadata", metadata)
            put("telemetry_events", eventsArray)
        }.toString(2)
    }
}

object JaipurDemoPreset {
    fun create(profile: VehicleProfile = VehicleProfile()): TripTelemetryPayload =
        TripTelemetryPayload(
            city = "Jaipur, Rajasthan",
            corridor = "Tonk Road to JLN Marg via Malviya Nagar",
            distanceKm = 8.4,
            vehicleClass = profile.vehicleClass,
            powertrain = profile.powertrain,
            estimatedMassKg = profile.estimatedMassKg,
            previousCumulativeBrakeWearPercent = profile.previousCumulativeBrakeWearPercent,
            previousCumulativeTireWearPercent = profile.previousCumulativeTireWearPercent,
            regenBrakingFactor = profile.regenBrakingFactor,
            tireWearMultiplier = profile.tireWearMultiplier,
            demoMode = true,
            modeLabel = "Jaipur Corridor Replay",
            engineSpec = profile.engineSpec,
            powerLabel = profile.powerLabel,
            torqueNm = profile.torqueNm,
            telemetryEvents = listOf(
                TelemetryEvent(
                    eventId = "EVT-01",
                    lat = 26.8549,
                    lng = 75.7945,
                    areaHint = "Durgapura Flyover Approach, Tonk Road",
                    speedBeforeKmh = 58.0,
                    speedAfterKmh = 14.0,
                    longitudinalYMs2 = -4.8,
                    lateralXMs2 = 0.6,
                    verticalZMs2 = 6.7
                ),
                TelemetryEvent(
                    eventId = "EVT-02",
                    lat = 26.8518,
                    lng = 75.8055,
                    areaHint = "Malviya Nagar Sector 4 Junction",
                    speedBeforeKmh = 42.0,
                    speedAfterKmh = 18.0,
                    longitudinalYMs2 = -2.1,
                    lateralXMs2 = 2.9,
                    verticalZMs2 = 4.5
                ),
                TelemetryEvent(
                    eventId = "EVT-03",
                    lat = 26.8682,
                    lng = 75.8112,
                    areaHint = "JLN Marg near World Trade Park",
                    speedBeforeKmh = 0.0,
                    speedAfterKmh = 0.0,
                    longitudinalYMs2 = 1.2,
                    lateralXMs2 = 3.4,
                    verticalZMs2 = 5.9
                ),
                TelemetryEvent(
                    eventId = "EVT-04",
                    lat = 26.8821,
                    lng = 75.8140,
                    areaHint = "Gandhi Nagar Mod, JLN Marg",
                    speedBeforeKmh = 48.0,
                    speedAfterKmh = 8.0,
                    longitudinalYMs2 = -4.2,
                    lateralXMs2 = 0.4,
                    verticalZMs2 = 1.4
                )
            )
        )
}

data class TripSummary(
    val ecoDrivingScore: Int,
    val roadQualityIndex: Int,
    val filteredFalsePositivesCount: Int
)

data class NonExhaustEmissionsMg(
    val brakePm25Mg: Double,
    val brakePm10Mg: Double,
    val tirePm25Mg: Double,
    val tirePm10Mg: Double,
    val resuspendedDustPm10Mg: Double,
    val totalPmMg: Double,
    val evVsIceComparisonNote: String
)

data class VehicleWearAndMaintenance(
    val tripBrakeWearPercent: Double,
    val tripTireWearPercent: Double,
    val inspectionRequired: Boolean,
    val safeMaintenanceAdvisory: String
)

data class DriverCoachAndHazardAlerts(
    val ecoSpeedRecommendations: List<String>,
    val upcomingRoadHazardWarnings: List<String>
)

data class MunicipalRiskTicket(
    val hotspotId: String,
    val lat: Double,
    val lng: Double,
    val locationLabel: String,
    val riskPriority: String,
    val detectedDefectType: String,
    val estimatedPm10SpikeMg: Double,
    val recommendedAuthorityAction: String,
    val jurisdictionAgency: String = inferCivicJurisdictionAgency(locationLabel)
)

data class LocalAqiContext(
    val city: String = "Jaipur, Rajasthan",
    val aqiValue: Int = 0,
    val categoryLabel: String = "Unavailable",
    val ambientPm25UgM3: Double = 0.0,
    val weatherSummary: String = "",
    val healthImpactNote: String = "",
    val sourceAttribution: String = "Google Search Grounding"
)

data class CumulativeWearSummary(
    val baselineBrakeWearPercent: Double = 42.0,
    val baselineTireWearPercent: Double = 36.0,
    val loggedTripsCount: Int = 0,
    val addedBrakeWearPercent: Double = 0.0,
    val addedTireWearPercent: Double = 0.0,
    val totalDissipatedEnergyKj: Double = 0.0
) {
    val currentBrakeWearPercent: Double
        get() = (baselineBrakeWearPercent + addedBrakeWearPercent).coerceIn(0.0, 100.0)
    val currentTireWearPercent: Double
        get() = (baselineTireWearPercent + addedTireWearPercent).coerceIn(0.0, 100.0)
    val inspectionAlertActive: Boolean
        get() = currentBrakeWearPercent >= 75.0 || currentTireWearPercent >= 70.0
}

data class En237AnalysisReport(
    val tripSummary: TripSummary,
    val nonExhaustEmissionsMg: NonExhaustEmissionsMg,
    val vehicleWearAndMaintenance: VehicleWearAndMaintenance,
    val driverCoachAndHazardAlerts: DriverCoachAndHazardAlerts,
    val municipalAuthorityRiskMatrix: List<MunicipalRiskTicket>,
    val dissipatedKineticEnergyKj: Double = 0.0,
    val localAqiContext: LocalAqiContext? = null
)

fun inferCivicJurisdictionAgency(locationOrCorridor: String): String {
    val lower = locationOrCorridor.lowercase(java.util.Locale.US)
    return when {
        "nh-" in lower || "nh48" in lower || "highway" in lower || "expressway" in lower || "bypass" in lower || "bhankrota" in lower ->
            "NHAI"
        "tonk road" in lower || "jln" in lower || "flyover" in lower || "arterial" in lower || "durgapura" in lower || "ring road" in lower || "mod" in lower ->
            "JDA"
        "sector" in lower || "ward" in lower || "colony" in lower || "nagar" in lower || "market" in lower || "bazar" in lower ->
            "JMC"
        else -> "JDA / JMC"
    }
}

fun parseEn237Report(rawJson: String): En237AnalysisReport {
    val root = JSONObject(rawJson)

    val summaryJson = root.getJSONObject("trip_summary")
    val tripSummary = TripSummary(
        ecoDrivingScore = summaryJson.optInt("eco_driving_score", 0).coerceIn(0, 100),
        roadQualityIndex = summaryJson.optInt("road_quality_index", 0).coerceIn(0, 100),
        filteredFalsePositivesCount = summaryJson.optInt("filtered_false_positives_count", 0).coerceAtLeast(0)
    )

    val emissionsJson = root.getJSONObject("non_exhaust_emissions_mg")
    val emissions = NonExhaustEmissionsMg(
        brakePm25Mg = emissionsJson.optDouble("brake_pm2_5_mg", 0.0).coerceAtLeast(0.0),
        brakePm10Mg = emissionsJson.optDouble("brake_pm10_mg", 0.0).coerceAtLeast(0.0),
        tirePm25Mg = emissionsJson.optDouble("tire_pm2_5_mg", 0.0).coerceAtLeast(0.0),
        tirePm10Mg = emissionsJson.optDouble("tire_pm10_mg", 0.0).coerceAtLeast(0.0),
        resuspendedDustPm10Mg = emissionsJson.optDouble("resuspended_dust_pm10_mg", 0.0).coerceAtLeast(0.0),
        totalPmMg = emissionsJson.optDouble("total_pm_mg", 0.0).coerceAtLeast(0.0),
        evVsIceComparisonNote = emissionsJson.optString("ev_vs_ice_comparison_note", "No comparison available.")
            .ifBlank { "No comparison available." }
            .take(580)
    )

    val wearJson = root.getJSONObject("vehicle_wear_and_maintenance")
    val wear = VehicleWearAndMaintenance(
        tripBrakeWearPercent = wearJson.optDouble("trip_brake_wear_percent", 0.0).coerceIn(0.0, 100.0),
        tripTireWearPercent = wearJson.optDouble("trip_tire_wear_percent", 0.0).coerceIn(0.0, 100.0),
        inspectionRequired = wearJson.optBoolean("inspection_required", false),
        safeMaintenanceAdvisory = wearJson.optString(
            "safe_maintenance_advisory",
            "Schedule routine inspection at a certified service center."
        ).ifBlank { "Schedule routine inspection at a certified service center." }.take(580)
    )

    val coachJson = root.getJSONObject("driver_coach_and_hazard_alerts")
    val ecoArray = coachJson.optJSONArray("eco_speed_recommendations") ?: JSONArray()
    val ecoTips = (0 until ecoArray.length()).mapNotNull { idx ->
        ecoArray.optString(idx).takeIf { it.isNotBlank() }
    }.take(10)

    val hazardArray = coachJson.optJSONArray("upcoming_road_hazard_warnings") ?: JSONArray()
    val hazardWarnings = (0 until hazardArray.length()).mapNotNull { idx ->
        hazardArray.optString(idx).takeIf { it.isNotBlank() }
    }.take(20)

    val matrixArray = root.optJSONArray("municipal_authority_risk_matrix") ?: JSONArray()
    val tickets = (0 until matrixArray.length()).map { idx ->
        val item = matrixArray.getJSONObject(idx)
        val rawPriority = item.optString("risk_priority", "LOW (P4)")
        val normalizedPriority = when {
            rawPriority.contains("P1") -> "CRITICAL (P1)"
            rawPriority.contains("P2") -> "HIGH (P2)"
            rawPriority.contains("P3") -> "MODERATE (P3)"
            else -> "LOW (P4)"
        }
        val locLabel = item.optString("location_label", "Corridor Segment").ifBlank { "Corridor Segment" }.take(150)
        val rawAgency = item.optString("jurisdiction_agency", "").trim()
        val agency = rawAgency.ifBlank { inferCivicJurisdictionAgency(locLabel) }.take(24)
        MunicipalRiskTicket(
            hotspotId = item.optString("hotspot_id", "HS-${idx + 1}").ifBlank { "HS-${idx + 1}" }.take(60),
            lat = item.optDouble("lat", 0.0).coerceIn(-90.0, 90.0),
            lng = item.optDouble("lng", 0.0).coerceIn(-180.0, 180.0),
            locationLabel = locLabel,
            riskPriority = normalizedPriority,
            detectedDefectType = item.optString("detected_defect_type", "Road Surface Anomaly").ifBlank { "Road Surface Anomaly" }.take(150),
            estimatedPm10SpikeMg = item.optDouble("estimated_pm10_spike_mg", 0.0).coerceAtLeast(0.0),
            recommendedAuthorityAction = item.optString("recommended_authority_action", "Inspect segment").ifBlank { "Inspect segment" }.take(380),
            jurisdictionAgency = agency
        )
    }

    return En237AnalysisReport(
        tripSummary = tripSummary,
        nonExhaustEmissionsMg = emissions,
        vehicleWearAndMaintenance = wear,
        driverCoachAndHazardAlerts = DriverCoachAndHazardAlerts(ecoTips, hazardWarnings),
        municipalAuthorityRiskMatrix = tickets
    )
}

@Keep
@IgnoreExtraProperties
data class TripRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val city: String = "",
    val corridor: String = "",
    val distanceKm: Double = 0.0,
    val vehicleClass: String = "",
    val powertrain: String = PowertrainType.ICE_PETROL.apiValue,
    val estimatedMassKg: Long = 1620L,
    val demoMode: Boolean = false,
    val ecoDrivingScore: Long = 0L,
    val roadQualityIndex: Long = 0L,
    val filteredFalsePositivesCount: Long = 0L,
    val brakePm25Mg: Double = 0.0,
    val brakePm10Mg: Double = 0.0,
    val tirePm25Mg: Double = 0.0,
    val tirePm10Mg: Double = 0.0,
    val resuspendedDustPm10Mg: Double = 0.0,
    val totalPmMg: Double = 0.0,
    val evVsIceComparisonNote: String = "",
    val tripBrakeWearPercent: Double = 0.0,
    val tripTireWearPercent: Double = 0.0,
    val inspectionRequired: Boolean = false,
    val safeMaintenanceAdvisory: String = "",
    val ecoSpeedRecommendations: List<String> = emptyList(),
    val upcomingRoadHazardWarnings: List<String> = emptyList(),
    val hotspotCount: Long = 0L,
    val dissipatedKineticEnergyKj: Double = 0.0,
    val aqiValue: Long = 0L,
    val aqiCategory: String = "",
    val ambientPm25UgM3: Double = 0.0,
    val aqiWeatherSummary: String = "",
    val aqiHealthImpactNote: String = "",
    val aqiSourceAttribution: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toAnalysisReport(tickets: List<MunicipalHazardRecord> = emptyList()): En237AnalysisReport =
        En237AnalysisReport(
            tripSummary = TripSummary(
                ecoDrivingScore = ecoDrivingScore.toInt(),
                roadQualityIndex = roadQualityIndex.toInt(),
                filteredFalsePositivesCount = filteredFalsePositivesCount.toInt()
            ),
            nonExhaustEmissionsMg = NonExhaustEmissionsMg(
                brakePm25Mg = brakePm25Mg,
                brakePm10Mg = brakePm10Mg,
                tirePm25Mg = tirePm25Mg,
                tirePm10Mg = tirePm10Mg,
                resuspendedDustPm10Mg = resuspendedDustPm10Mg,
                totalPmMg = totalPmMg,
                evVsIceComparisonNote = evVsIceComparisonNote
            ),
            vehicleWearAndMaintenance = VehicleWearAndMaintenance(
                tripBrakeWearPercent = tripBrakeWearPercent,
                tripTireWearPercent = tripTireWearPercent,
                inspectionRequired = inspectionRequired,
                safeMaintenanceAdvisory = safeMaintenanceAdvisory
            ),
            driverCoachAndHazardAlerts = DriverCoachAndHazardAlerts(
                ecoSpeedRecommendations = ecoSpeedRecommendations,
                upcomingRoadHazardWarnings = upcomingRoadHazardWarnings
            ),
            municipalAuthorityRiskMatrix = tickets.map {
                MunicipalRiskTicket(
                    hotspotId = it.hotspotId,
                    lat = it.lat,
                    lng = it.lng,
                    locationLabel = it.locationLabel,
                    riskPriority = it.riskPriority,
                    detectedDefectType = it.detectedDefectType,
                    estimatedPm10SpikeMg = it.estimatedPm10SpikeMg,
                    recommendedAuthorityAction = it.recommendedAuthorityAction,
                    jurisdictionAgency = it.jurisdictionAgency.ifBlank { inferCivicJurisdictionAgency(it.locationLabel) }
                )
            },
            dissipatedKineticEnergyKj = dissipatedKineticEnergyKj,
            localAqiContext = if (aqiCategory.isNotBlank() || aqiValue > 0L) {
                LocalAqiContext(
                    city = city,
                    aqiValue = aqiValue.toInt(),
                    categoryLabel = aqiCategory.ifBlank { "Live Local AQI" },
                    ambientPm25UgM3 = ambientPm25UgM3,
                    weatherSummary = aqiWeatherSummary,
                    healthImpactNote = aqiHealthImpactNote,
                    sourceAttribution = aqiSourceAttribution.ifBlank { "Google Search Grounding" }
                )
            } else null
        )
}

@Keep
@IgnoreExtraProperties
data class MunicipalHazardRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val tripId: String = "",
    val corridor: String = "",
    val hotspotId: String = "",
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    val locationLabel: String = "",
    val riskPriority: String = "LOW (P4)",
    val detectedDefectType: String = "",
    val estimatedPm10SpikeMg: Double = 0.0,
    val recommendedAuthorityAction: String = "",
    val jurisdictionAgency: String = "",
    val status: String = HazardStatus.OPEN.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserProfileRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Driver",
    val email: String? = null,
    val phoneNumber: String? = null,
    val selectedVehicleId: String = "tata_nexon_petrol",
    val vehicleClass: String = "Tata Nexon Fearless 1.2L Turbo",
    val powertrain: String = PowertrainType.ICE_PETROL.apiValue,
    val kerbWeightKg: Long = 1285L,
    val passengerCargoKg: Long = 120L,
    val city: String = "Jaipur, Rajasthan",
    val corridor: String = "Live Urban Corridor",
    val priorBrakeWearPercent: Double = 42.0,
    val priorTireWearPercent: Double = 36.0,
    val customVehiclesJson: String = "[]",
    val themeMode: String = "DARK",
    val accentTheme: String = "EMERALD_HUD",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

fun encodeCustomVehiclesJson(specs: List<IndianVehicleSpec>): String {
    val array = JSONArray()
    specs.take(10).forEach { v ->
        array.put(
            JSONObject().apply {
                put("id", v.id.take(48))
                put("brand", v.brand.take(36))
                put("model", v.model.take(44))
                put("variant", v.variant.take(40))
                put("segment", v.segment.name)
                put("powertrain", v.powertrain.apiValue)
                put("kerbWeightKg", v.kerbWeightKg)
                put("engineOrBatterySpec", v.engineOrBatterySpec.take(64))
                put("powerOutput", v.powerOutput.take(44))
                put("torqueNm", v.torqueNm)
                put("tireSpec", v.tireSpec.take(40))
                put("regenNote", v.regenNote.take(220))
                put("regenEfficiencyFactor", v.regenEfficiencyFactor)
                put("tireWearMultiplier", v.tireWearMultiplier)
            }
        )
    }
    return array.toString().take(15000)
}

fun decodeCustomVehiclesJson(raw: String?): List<IndianVehicleSpec> {
    if (raw.isNullOrBlank()) return emptyList()
    return try {
        val array = JSONArray(raw)
        (0 until array.length()).mapNotNull { idx ->
            val o = array.optJSONObject(idx) ?: return@mapNotNull null
            val id = o.optString("id")
            if (id.isBlank()) return@mapNotNull null
            val segment = VehicleSegment.entries.firstOrNull { it.name == o.optString("segment") }
                ?: VehicleSegment.SEDAN
            val powertrain = PowertrainType.fromRaw(o.optString("powertrain"))
            IndianVehicleSpec(
                id = id.take(48),
                brand = o.optString("brand", "Custom").ifBlank { "Custom" },
                model = o.optString("model", "Vehicle").ifBlank { "Vehicle" },
                variant = o.optString("variant", "Web Verified").ifBlank { "Web Verified" },
                segment = segment,
                powertrain = powertrain,
                kerbWeightKg = o.optInt("kerbWeightKg", powertrain.defaultMassKg).coerceIn(75, 40000),
                engineOrBatterySpec = o.optString("engineOrBatterySpec", powertrain.displayLabel),
                powerOutput = o.optString("powerOutput", "Standard Output"),
                torqueNm = o.optInt("torqueNm", 140).coerceIn(10, 3000),
                tireSpec = o.optString("tireSpec", "Standard Radial"),
                regenNote = o.optString("regenNote", "Synced custom vehicle spec."),
                regenEfficiencyFactor = o.optDouble("regenEfficiencyFactor", powertrain.defaultRegenFactor).coerceIn(0.0, 0.85),
                tireWearMultiplier = o.optDouble("tireWearMultiplier", powertrain.defaultTireMultiplier).coerceIn(0.6, 1.6),
                isCustomGrounded = true
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
}

