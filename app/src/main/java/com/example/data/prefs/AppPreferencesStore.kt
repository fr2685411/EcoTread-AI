package com.example.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.En237AnalysisReport
import com.example.data.model.HazardStatus
import com.example.data.model.MunicipalHazardRecord
import com.example.data.model.TripRecord
import com.example.data.model.TripTelemetryPayload
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date
import java.util.UUID

private val Context.ecoTreadDataStore by preferencesDataStore(name = "ecotread_prefs")

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    AMOLED("OLED"),
    LIGHT("Light"),
    SYSTEM("Auto");

    companion object {
        fun fromRaw(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: DARK
    }
}

enum class HudAccentTheme(val label: String, val tagline: String) {
    EMERALD_HUD("Emerald HUD", "Eco & Amber"),
    CYAN_PULSE("Cyan Pulse", "Telemetry & Indigo"),
    AMBER_SPORT("Amber Sport", "Track Gold & Green"),
    COBALT_EV("Cobalt EV", "Electric Blue & Teal"),
    VIOLET_TURBO("Violet Turbo", "Ultraviolet & Cyan"),
    CRIMSON_GT("Crimson GT", "Apex Red & Gold"),
    MATERIAL_YOU("Dynamic You", "Wallpaper Palette");

    companion object {
        fun fromRaw(raw: String?): HudAccentTheme =
            entries.firstOrNull { it.name == raw } ?: EMERALD_HUD
    }
}

data class SavedAccountEntry(
    val uid: String,
    val displayName: String,
    val identifier: String,
    val providerLabel: String,
    val lastUsedMs: Long
)

data class AppPreferencesState(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentTheme: HudAccentTheme = HudAccentTheme.EMERALD_HUD,
    val selectedVehicleId: String = "tata_nexon_petrol",
    val savedAccounts: List<SavedAccountEntry> = emptyList(),
    val isGuestMode: Boolean = false,
    val guestDisplayName: String = "Guest Driver",
    val voiceCoachEnabled: Boolean = false,
    val crashGuardEnabled: Boolean = true,
    val emergencyContactName: String = "",
    val emergencyContactPhone: String = ""
)

class AppPreferencesStore(private val context: Context) {

    private val appContext = context.applicationContext

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_THEME = stringPreferencesKey("accent_theme")
        val SELECTED_VEHICLE_ID = stringPreferencesKey("selected_vehicle_id")
        val SAVED_ACCOUNTS_JSON = stringPreferencesKey("saved_accounts_json")
        val IS_GUEST_MODE = booleanPreferencesKey("is_guest_mode")
        val GUEST_DISPLAY_NAME = stringPreferencesKey("guest_display_name")
        val GUEST_TRIPS_JSON = stringPreferencesKey("guest_trips_json")
        val GUEST_HAZARDS_JSON = stringPreferencesKey("guest_hazards_json")
        val VOICE_COACH_ENABLED = booleanPreferencesKey("voice_coach_enabled")
        val CRASH_GUARD_ENABLED = booleanPreferencesKey("crash_guard_enabled")
        val EMERGENCY_CONTACT_NAME = stringPreferencesKey("emergency_contact_name")
        val EMERGENCY_CONTACT_PHONE = stringPreferencesKey("emergency_contact_phone")
    }

    val preferencesFlow: Flow<AppPreferencesState> = appContext.ecoTreadDataStore.data.map { prefs ->
        AppPreferencesState(
            themeMode = ThemeMode.fromRaw(prefs[Keys.THEME_MODE]),
            accentTheme = HudAccentTheme.fromRaw(prefs[Keys.ACCENT_THEME]),
            selectedVehicleId = prefs[Keys.SELECTED_VEHICLE_ID] ?: "tata_nexon_petrol",
            savedAccounts = decodeAccounts(prefs[Keys.SAVED_ACCOUNTS_JSON]),
            isGuestMode = prefs[Keys.IS_GUEST_MODE] ?: false,
            guestDisplayName = prefs[Keys.GUEST_DISPLAY_NAME]?.takeIf { it.isNotBlank() } ?: "Guest Driver",
            voiceCoachEnabled = prefs[Keys.VOICE_COACH_ENABLED] ?: false,
            crashGuardEnabled = prefs[Keys.CRASH_GUARD_ENABLED] ?: true,
            emergencyContactName = prefs[Keys.EMERGENCY_CONTACT_NAME].orEmpty(),
            emergencyContactPhone = prefs[Keys.EMERGENCY_CONTACT_PHONE].orEmpty()
        )
    }

    val guestTripsFlow: Flow<List<TripRecord>> = appContext.ecoTreadDataStore.data.map { prefs ->
        decodeGuestTrips(prefs[Keys.GUEST_TRIPS_JSON])
    }

    val guestHazardsFlow: Flow<List<MunicipalHazardRecord>> = appContext.ecoTreadDataStore.data.map { prefs ->
        decodeGuestHazards(prefs[Keys.GUEST_HAZARDS_JSON])
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        appContext.ecoTreadDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setAccentTheme(accent: HudAccentTheme) {
        appContext.ecoTreadDataStore.edit { prefs ->
            prefs[Keys.ACCENT_THEME] = accent.name
        }
    }

    suspend fun setSelectedVehicleId(vehicleId: String) {
        appContext.ecoTreadDataStore.edit { prefs ->
            prefs[Keys.SELECTED_VEHICLE_ID] = vehicleId
        }
    }

    suspend fun setVoiceCoachEnabled(enabled: Boolean) {
        appContext.ecoTreadDataStore.edit { prefs ->
            prefs[Keys.VOICE_COACH_ENABLED] = enabled
        }
    }

    suspend fun setCrashGuardEnabled(enabled: Boolean) {
        appContext.ecoTreadDataStore.edit { prefs ->
            prefs[Keys.CRASH_GUARD_ENABLED] = enabled
        }
    }

    suspend fun setEmergencyContact(name: String, phone: String) {
        appContext.ecoTreadDataStore.edit { prefs ->
            prefs[Keys.EMERGENCY_CONTACT_NAME] = name.trim().take(48)
            prefs[Keys.EMERGENCY_CONTACT_PHONE] = phone.trim().take(24)
        }
    }

    suspend fun setGuestMode(enabled: Boolean, displayName: String? = null) {
        appContext.ecoTreadDataStore.edit { prefs ->
            prefs[Keys.IS_GUEST_MODE] = enabled
            if (!displayName.isNullOrBlank()) {
                prefs[Keys.GUEST_DISPLAY_NAME] = displayName.trim().take(32)
            }
        }
    }

    suspend fun setGuestDisplayName(displayName: String) {
        val clean = displayName.trim().ifBlank { "Guest Driver" }.take(32)
        appContext.ecoTreadDataStore.edit { prefs ->
            prefs[Keys.GUEST_DISPLAY_NAME] = clean
        }
    }

    suspend fun saveGuestTrip(
        payload: TripTelemetryPayload,
        report: En237AnalysisReport
    ): String {
        val tripId = "guest_trip_${UUID.randomUUID().toString().take(8)}"
        val nowMs = System.currentTimeMillis()
        val aqi = report.localAqiContext
        val tripRecord = TripRecord(
            id = tripId,
            userId = "guest_local",
            city = payload.city.trim().ifBlank { "Unknown City" }.take(80),
            corridor = payload.corridor.trim().ifBlank { "Urban Corridor" }.take(140),
            distanceKm = payload.distanceKm.coerceIn(0.0, 5000.0),
            vehicleClass = payload.vehicleClass.trim().ifBlank { "Sedan" }.take(60),
            powertrain = payload.powertrain.apiValue,
            estimatedMassKg = payload.estimatedMassKg.toLong().coerceIn(100L, 40000L),
            demoMode = payload.demoMode,
            ecoDrivingScore = report.tripSummary.ecoDrivingScore.toLong().coerceIn(0L, 100L),
            roadQualityIndex = report.tripSummary.roadQualityIndex.toLong().coerceIn(0L, 100L),
            filteredFalsePositivesCount = report.tripSummary.filteredFalsePositivesCount.toLong().coerceAtLeast(0L),
            brakePm25Mg = report.nonExhaustEmissionsMg.brakePm25Mg.coerceAtLeast(0.0),
            brakePm10Mg = report.nonExhaustEmissionsMg.brakePm10Mg.coerceAtLeast(0.0),
            tirePm25Mg = report.nonExhaustEmissionsMg.tirePm25Mg.coerceAtLeast(0.0),
            tirePm10Mg = report.nonExhaustEmissionsMg.tirePm10Mg.coerceAtLeast(0.0),
            resuspendedDustPm10Mg = report.nonExhaustEmissionsMg.resuspendedDustPm10Mg.coerceAtLeast(0.0),
            totalPmMg = report.nonExhaustEmissionsMg.totalPmMg.coerceAtLeast(0.0),
            evVsIceComparisonNote = report.nonExhaustEmissionsMg.evVsIceComparisonNote.take(600),
            tripBrakeWearPercent = report.vehicleWearAndMaintenance.tripBrakeWearPercent.coerceIn(0.0, 100.0),
            tripTireWearPercent = report.vehicleWearAndMaintenance.tripTireWearPercent.coerceIn(0.0, 100.0),
            inspectionRequired = report.vehicleWearAndMaintenance.inspectionRequired,
            safeMaintenanceAdvisory = report.vehicleWearAndMaintenance.safeMaintenanceAdvisory.take(600),
            ecoSpeedRecommendations = report.driverCoachAndHazardAlerts.ecoSpeedRecommendations.take(10),
            upcomingRoadHazardWarnings = report.driverCoachAndHazardAlerts.upcomingRoadHazardWarnings.take(20),
            hotspotCount = report.municipalAuthorityRiskMatrix.size.toLong(),
            dissipatedKineticEnergyKj = report.dissipatedKineticEnergyKj.coerceAtLeast(0.0),
            aqiValue = (aqi?.aqiValue ?: 0).toLong(),
            aqiCategory = aqi?.categoryLabel.orEmpty(),
            ambientPm25UgM3 = aqi?.ambientPm25UgM3 ?: 0.0,
            aqiWeatherSummary = aqi?.weatherSummary.orEmpty(),
            aqiHealthImpactNote = aqi?.healthImpactNote.orEmpty(),
            aqiSourceAttribution = aqi?.sourceAttribution.orEmpty(),
            createdAt = Timestamp(Date(nowMs)),
            updatedAt = Timestamp(Date(nowMs))
        )

        val newHazards = report.municipalAuthorityRiskMatrix.mapIndexed { idx, ticket ->
            MunicipalHazardRecord(
                id = "guest_haz_${tripId.takeLast(6)}_$idx",
                userId = "guest_local",
                tripId = tripId,
                corridor = tripRecord.corridor,
                hotspotId = ticket.hotspotId.ifBlank { "HS-${idx + 1}" },
                lat = ticket.lat,
                lng = ticket.lng,
                locationLabel = ticket.locationLabel,
                riskPriority = ticket.riskPriority,
                detectedDefectType = ticket.detectedDefectType,
                estimatedPm10SpikeMg = ticket.estimatedPm10SpikeMg,
                recommendedAuthorityAction = ticket.recommendedAuthorityAction,
                jurisdictionAgency = ticket.jurisdictionAgency,
                status = HazardStatus.OPEN.name,
                createdAt = Timestamp(Date(nowMs)),
                updatedAt = Timestamp(Date(nowMs))
            )
        }

        appContext.ecoTreadDataStore.edit { prefs ->
            val currentTrips = decodeGuestTrips(prefs[Keys.GUEST_TRIPS_JSON]).toMutableList()
            currentTrips.add(0, tripRecord)
            prefs[Keys.GUEST_TRIPS_JSON] = encodeGuestTrips(currentTrips.take(30))

            val currentHazards = decodeGuestHazards(prefs[Keys.GUEST_HAZARDS_JSON]).toMutableList()
            currentHazards.addAll(0, newHazards)
            prefs[Keys.GUEST_HAZARDS_JSON] = encodeGuestHazards(currentHazards.take(100))
        }

        return tripId
    }

    suspend fun updateGuestHazardStatus(hazardId: String, newStatus: HazardStatus) {
        appContext.ecoTreadDataStore.edit { prefs ->
            val updated = decodeGuestHazards(prefs[Keys.GUEST_HAZARDS_JSON]).map { h ->
                if (h.id == hazardId) h.copy(status = newStatus.name) else h
            }
            prefs[Keys.GUEST_HAZARDS_JSON] = encodeGuestHazards(updated)
        }
    }

    suspend fun saveGuestHazard(hazard: MunicipalHazardRecord) {
        val dated = if (hazard.createdAt == null) {
            val now = Timestamp(Date())
            hazard.copy(createdAt = now, updatedAt = now)
        } else {
            hazard
        }
        appContext.ecoTreadDataStore.edit { prefs ->
            val currentHazards = decodeGuestHazards(prefs[Keys.GUEST_HAZARDS_JSON]).toMutableList()
            currentHazards.add(0, dated)
            prefs[Keys.GUEST_HAZARDS_JSON] = encodeGuestHazards(currentHazards.take(100))
        }
    }

    suspend fun deleteGuestTrip(tripId: String) {
        appContext.ecoTreadDataStore.edit { prefs ->
            val updatedTrips = decodeGuestTrips(prefs[Keys.GUEST_TRIPS_JSON])
                .filterNot { it.id == tripId }
            prefs[Keys.GUEST_TRIPS_JSON] = encodeGuestTrips(updatedTrips)

            val updatedHazards = decodeGuestHazards(prefs[Keys.GUEST_HAZARDS_JSON])
                .filterNot { it.tripId == tripId }
            prefs[Keys.GUEST_HAZARDS_JSON] = encodeGuestHazards(updatedHazards)
        }
    }

    suspend fun readGuestSnapshot(): Pair<List<TripRecord>, List<MunicipalHazardRecord>> {
        val prefs = appContext.ecoTreadDataStore.data.firstOrNull()
            ?: return emptyList<TripRecord>() to emptyList()
        return decodeGuestTrips(prefs[Keys.GUEST_TRIPS_JSON]) to decodeGuestHazards(prefs[Keys.GUEST_HAZARDS_JSON])
    }

    suspend fun removeMigratedGuestTrips(migratedTripIds: Set<String>) {
        if (migratedTripIds.isEmpty()) return
        appContext.ecoTreadDataStore.edit { prefs ->
            val remainingTrips = decodeGuestTrips(prefs[Keys.GUEST_TRIPS_JSON])
                .filterNot { it.id in migratedTripIds }
            prefs[Keys.GUEST_TRIPS_JSON] = encodeGuestTrips(remainingTrips)

            val remainingHazards = decodeGuestHazards(prefs[Keys.GUEST_HAZARDS_JSON])
                .filterNot { it.tripId in migratedTripIds }
            prefs[Keys.GUEST_HAZARDS_JSON] = encodeGuestHazards(remainingHazards)
        }
    }

    suspend fun upsertSavedAccount(entry: SavedAccountEntry) {
        appContext.ecoTreadDataStore.edit { prefs ->
            val current = decodeAccounts(prefs[Keys.SAVED_ACCOUNTS_JSON]).toMutableList()
            current.removeAll { it.uid == entry.uid }
            current.add(0, entry)
            prefs[Keys.SAVED_ACCOUNTS_JSON] = encodeAccounts(current.take(6))
        }
    }

    suspend fun removeSavedAccount(uid: String) {
        appContext.ecoTreadDataStore.edit { prefs ->
            val current = decodeAccounts(prefs[Keys.SAVED_ACCOUNTS_JSON])
                .filterNot { it.uid == uid }
            prefs[Keys.SAVED_ACCOUNTS_JSON] = encodeAccounts(current)
        }
    }

    private fun decodeAccounts(raw: String?): List<SavedAccountEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { idx ->
                val obj = array.optJSONObject(idx) ?: return@mapNotNull null
                val uid = obj.optString("uid")
                if (uid.isBlank()) return@mapNotNull null
                SavedAccountEntry(
                    uid = uid,
                    displayName = obj.optString("displayName", "Driver"),
                    identifier = obj.optString("identifier", ""),
                    providerLabel = obj.optString("providerLabel", "Google"),
                    lastUsedMs = obj.optLong("lastUsedMs", 0L)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeAccounts(list: List<SavedAccountEntry>): String {
        val array = JSONArray()
        list.forEach { item ->
            array.put(
                JSONObject().apply {
                    put("uid", item.uid)
                    put("displayName", item.displayName)
                    put("identifier", item.identifier)
                    put("providerLabel", item.providerLabel)
                    put("lastUsedMs", item.lastUsedMs)
                }
            )
        }
        return array.toString()
    }

    private fun decodeGuestTrips(raw: String?): List<TripRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { idx ->
                val o = array.optJSONObject(idx) ?: return@mapNotNull null
                val createdMs = o.optLong("createdAtMs", System.currentTimeMillis())
                TripRecord(
                    id = o.optString("id"),
                    userId = "guest_local",
                    city = o.optString("city"),
                    corridor = o.optString("corridor"),
                    distanceKm = o.optDouble("distanceKm", 0.0),
                    vehicleClass = o.optString("vehicleClass"),
                    powertrain = o.optString("powertrain"),
                    estimatedMassKg = o.optLong("estimatedMassKg", 1405L),
                    demoMode = o.optBoolean("demoMode", false),
                    ecoDrivingScore = o.optLong("ecoDrivingScore", 0L),
                    roadQualityIndex = o.optLong("roadQualityIndex", 0L),
                    filteredFalsePositivesCount = o.optLong("filteredFalsePositivesCount", 0L),
                    brakePm25Mg = o.optDouble("brakePm25Mg", 0.0),
                    brakePm10Mg = o.optDouble("brakePm10Mg", 0.0),
                    tirePm25Mg = o.optDouble("tirePm25Mg", 0.0),
                    tirePm10Mg = o.optDouble("tirePm10Mg", 0.0),
                    resuspendedDustPm10Mg = o.optDouble("resuspendedDustPm10Mg", 0.0),
                    totalPmMg = o.optDouble("totalPmMg", 0.0),
                    evVsIceComparisonNote = o.optString("evVsIceComparisonNote"),
                    tripBrakeWearPercent = o.optDouble("tripBrakeWearPercent", 0.0),
                    tripTireWearPercent = o.optDouble("tripTireWearPercent", 0.0),
                    inspectionRequired = o.optBoolean("inspectionRequired", false),
                    safeMaintenanceAdvisory = o.optString("safeMaintenanceAdvisory"),
                    ecoSpeedRecommendations = jsonArrayToList(o.optJSONArray("ecoSpeedRecommendations")),
                    upcomingRoadHazardWarnings = jsonArrayToList(o.optJSONArray("upcomingRoadHazardWarnings")),
                    hotspotCount = o.optLong("hotspotCount", 0L),
                    dissipatedKineticEnergyKj = o.optDouble("dissipatedKineticEnergyKj", 0.0),
                    aqiValue = o.optLong("aqiValue", 0L),
                    aqiCategory = o.optString("aqiCategory"),
                    ambientPm25UgM3 = o.optDouble("ambientPm25UgM3", 0.0),
                    aqiWeatherSummary = o.optString("aqiWeatherSummary"),
                    aqiHealthImpactNote = o.optString("aqiHealthImpactNote"),
                    aqiSourceAttribution = o.optString("aqiSourceAttribution"),
                    createdAt = Timestamp(Date(createdMs)),
                    updatedAt = Timestamp(Date(createdMs))
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeGuestTrips(trips: List<TripRecord>): String {
        val array = JSONArray()
        trips.forEach { t ->
            array.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("city", t.city)
                    put("corridor", t.corridor)
                    put("distanceKm", t.distanceKm)
                    put("vehicleClass", t.vehicleClass)
                    put("powertrain", t.powertrain)
                    put("estimatedMassKg", t.estimatedMassKg)
                    put("demoMode", t.demoMode)
                    put("ecoDrivingScore", t.ecoDrivingScore)
                    put("roadQualityIndex", t.roadQualityIndex)
                    put("filteredFalsePositivesCount", t.filteredFalsePositivesCount)
                    put("brakePm25Mg", t.brakePm25Mg)
                    put("brakePm10Mg", t.brakePm10Mg)
                    put("tirePm25Mg", t.tirePm25Mg)
                    put("tirePm10Mg", t.tirePm10Mg)
                    put("resuspendedDustPm10Mg", t.resuspendedDustPm10Mg)
                    put("totalPmMg", t.totalPmMg)
                    put("evVsIceComparisonNote", t.evVsIceComparisonNote)
                    put("tripBrakeWearPercent", t.tripBrakeWearPercent)
                    put("tripTireWearPercent", t.tripTireWearPercent)
                    put("inspectionRequired", t.inspectionRequired)
                    put("safeMaintenanceAdvisory", t.safeMaintenanceAdvisory)
                    put("ecoSpeedRecommendations", JSONArray(t.ecoSpeedRecommendations))
                    put("upcomingRoadHazardWarnings", JSONArray(t.upcomingRoadHazardWarnings))
                    put("hotspotCount", t.hotspotCount)
                    put("dissipatedKineticEnergyKj", t.dissipatedKineticEnergyKj)
                    put("aqiValue", t.aqiValue)
                    put("aqiCategory", t.aqiCategory)
                    put("ambientPm25UgM3", t.ambientPm25UgM3)
                    put("aqiWeatherSummary", t.aqiWeatherSummary)
                    put("aqiHealthImpactNote", t.aqiHealthImpactNote)
                    put("aqiSourceAttribution", t.aqiSourceAttribution)
                    put("createdAtMs", t.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                }
            )
        }
        return array.toString()
    }

    private fun decodeGuestHazards(raw: String?): List<MunicipalHazardRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { idx ->
                val o = array.optJSONObject(idx) ?: return@mapNotNull null
                val createdMs = o.optLong("createdAtMs", System.currentTimeMillis())
                MunicipalHazardRecord(
                    id = o.optString("id"),
                    userId = "guest_local",
                    tripId = o.optString("tripId"),
                    corridor = o.optString("corridor"),
                    hotspotId = o.optString("hotspotId"),
                    lat = o.optDouble("lat", 0.0),
                    lng = o.optDouble("lng", 0.0),
                    locationLabel = o.optString("locationLabel"),
                    riskPriority = o.optString("riskPriority", "LOW (P4)"),
                    detectedDefectType = o.optString("detectedDefectType"),
                    estimatedPm10SpikeMg = o.optDouble("estimatedPm10SpikeMg", 0.0),
                    recommendedAuthorityAction = o.optString("recommendedAuthorityAction"),
                    jurisdictionAgency = o.optString("jurisdictionAgency"),
                    status = o.optString("status", HazardStatus.OPEN.name),
                    createdAt = Timestamp(Date(createdMs)),
                    updatedAt = Timestamp(Date(createdMs))
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeGuestHazards(list: List<MunicipalHazardRecord>): String {
        val array = JSONArray()
        list.forEach { h ->
            array.put(
                JSONObject().apply {
                    put("id", h.id)
                    put("tripId", h.tripId)
                    put("corridor", h.corridor)
                    put("hotspotId", h.hotspotId)
                    put("lat", h.lat)
                    put("lng", h.lng)
                    put("locationLabel", h.locationLabel)
                    put("riskPriority", h.riskPriority)
                    put("detectedDefectType", h.detectedDefectType)
                    put("estimatedPm10SpikeMg", h.estimatedPm10SpikeMg)
                    put("recommendedAuthorityAction", h.recommendedAuthorityAction)
                    put("jurisdictionAgency", h.jurisdictionAgency)
                    put("status", h.status)
                    put("createdAtMs", h.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                }
            )
        }
        return array.toString()
    }

    private fun jsonArrayToList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { idx ->
            arr.optString(idx).takeIf { it.isNotBlank() }
        }
    }
}
