package com.example.data.model

import java.util.Locale

enum class AssistantActionId(val label: String) {
    OPEN_DRIVE_HUD("Open Drive HUD"),
    OPEN_LIVE_MAP("Open Live Map"),
    OPEN_TRIPS("View Trips"),
    OPEN_MATRIX("Open Risk Matrix"),
    OPEN_GARAGE("Open Garage"),
    RUN_JAIPUR_DEMO("Run Jaipur Demo"),
    OPEN_ACCOUNT_SYNC("Account & Theme");

    companion object {
        fun fromRaw(raw: String?): AssistantActionId? =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
    }
}

data class AssistantMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val actions: List<AssistantActionId> = emptyList(),
    val isCloudAi: Boolean = true,
    val timestampMs: Long = System.currentTimeMillis()
)

data class AssistantReply(
    val text: String,
    val actions: List<AssistantActionId>,
    val isCloudAi: Boolean
)

data class AppAssistantContext(
    val currentRoute: String,
    val isGuestMode: Boolean,
    val vehicleClass: String,
    val powertrainLabel: String,
    val estimatedMassKg: Int,
    val brakeWearPercent: Double,
    val tireWearPercent: Double,
    val inspectionAlertActive: Boolean,
    val loggedTripsCount: Int,
    val totalDissipatedEnergyKj: Double,
    val isRecording: Boolean,
    val speedKmh: Double,
    val capturedEventsCount: Int,
    val hasGpsFix: Boolean,
    val openHazardsCount: Int,
    val criticalP1Count: Int,
    val topHazardLabel: String?,
    val latestTripSummary: String?,
    val weatherGripSummary: String,
    val sharpTurnsCount: Int
) {
    fun toContextJson(): String = buildString {
        append("{\n")
        append("  \"current_tab_route\": \"${jsonEscape(currentRoute)}\",\n")
        append("  \"mode\": \"${if (isGuestMode) "Guest Local-Only" else "Firebase Cloud Synced"}\",\n")
        append("  \"active_vehicle\": \"${jsonEscape(vehicleClass)}\",\n")
        append("  \"powertrain\": \"${jsonEscape(powertrainLabel)}\",\n")
        append("  \"estimated_mass_kg\": $estimatedMassKg,\n")
        append("  \"brake_wear_percent\": ${String.format(Locale.US, "%.1f", brakeWearPercent)},\n")
        append("  \"tire_wear_percent\": ${String.format(Locale.US, "%.1f", tireWearPercent)},\n")
        append("  \"inspection_alert_active\": $inspectionAlertActive,\n")
        append("  \"logged_trips_count\": $loggedTripsCount,\n")
        append("  \"total_dissipated_energy_kj\": ${String.format(Locale.US, "%.1f", totalDissipatedEnergyKj)},\n")
        append("  \"live_recording_active\": $isRecording,\n")
        append("  \"live_speed_kmh\": ${String.format(Locale.US, "%.0f", speedKmh)},\n")
        append("  \"live_captured_events\": $capturedEventsCount,\n")
        append("  \"has_gps_fix\": $hasGpsFix,\n")
        append("  \"open_hazards_count\": $openHazardsCount,\n")
        append("  \"critical_p1_hazards_count\": $criticalP1Count,\n")
        if (!topHazardLabel.isNullOrBlank()) {
            append("  \"top_open_hazard\": \"${jsonEscape(topHazardLabel)}\",\n")
        }
        if (!latestTripSummary.isNullOrBlank()) {
            append("  \"latest_trip\": \"${jsonEscape(latestTripSummary)}\",\n")
        }
        append("  \"road_weather_grip\": \"${jsonEscape(weatherGripSummary)}\",\n")
        append("  \"detected_sharp_turns_nearby\": $sharpTurnsCount\n")
        append("}")
    }
}

private fun jsonEscape(raw: String): String = buildString(raw.length) {
    raw.forEach { ch ->
        when (ch) {
            '\\' -> append("\\\\")
            '"' -> append("\\\"")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> append(ch)
        }
    }
}

fun buildLocalAssistantGuidance(
    question: String,
    ctx: AppAssistantContext,
    cloudUnavailableNote: Boolean = false
): AssistantReply {
    val q = question.lowercase(Locale.US)
    val actions = mutableListOf<AssistantActionId>()
    val body = buildString {
        when {
            "wear" in q || "brake" in q || "tire" in q || "pad" in q || "health" in q -> {
                append(
                    String.format(
                        Locale.US,
                        "Your %s (%s, %d kg) is currently at %.1f%% brake pad wear and %.1f%% tire tread stress across %d logged trip(s) (%.0f kJ dissipated).",
                        ctx.vehicleClass,
                        ctx.powertrainLabel,
                        ctx.estimatedMassKg,
                        ctx.brakeWearPercent,
                        ctx.tireWearPercent,
                        ctx.loggedTripsCount,
                        ctx.totalDissipatedEnergyKj
                    )
                )
                if (ctx.inspectionAlertActive) {
                    append(" Wear has crossed the inspection threshold — please schedule a check at a certified service center.")
                } else {
                    append(" Inspection alerts trigger at 75% brake wear or 70% tire wear. You can adjust your vehicle or baseline wear in Garage.")
                }
                actions += AssistantActionId.OPEN_DRIVE_HUD
                actions += AssistantActionId.OPEN_GARAGE
            }

            "map" in q || "osm" in q || "corridor" in q || "turn" in q || "traffic" in q || "navigate" in q -> {
                append(
                    "The Live Map tab uses OpenStreetMap (osmdroid) with no API key required. " +
                        "Right now it shows ${ctx.weatherGripSummary} and ${ctx.sharpTurnsCount} nearby sharp-turn alerts. " +
                        "Tap the search pill to jump to Indian ghat/highway corridors (like Nahargarh or Tonk Rd), tap the Layers button (top-right) to switch Adaptive/Street/OpenTopo/Night Invert tiles, or tap any road/pin to Share or Navigate."
                )
                actions += AssistantActionId.OPEN_LIVE_MAP
            }

            "record" in q || "live" in q || "trip" in q || "walk" in q || "sensor" in q || "oscilloscope" in q -> {
                if (ctx.isRecording) {
                    append(
                        String.format(
                            Locale.US,
                            "Recording is active now (%.0f km/h, %d captured event(s)). Tap 'Stop & Analyze' in Drive HUD or Live Map to run Gemini EN2-37 emissions & hazard modeling.",
                            ctx.speedKmh,
                            ctx.capturedEventsCount
                        )
                    )
                } else {
                    append(
                        "On Drive HUD, keep the 'Live Drive' tab selected and tap 'Start Live Trip' (with GPS) while driving, or tap 'Walk & Stop Indoor Test (3-Axis)' to test braking/jolt capture indoors. " +
                            "You can also expand 'Live 3-Axis Waveform & Forces' inside the Cockpit to watch X/Y/Z forces in real time."
                    )
                }
                actions += AssistantActionId.OPEN_DRIVE_HUD
                actions += AssistantActionId.OPEN_TRIPS
            }

            "demo" in q || "jaipur" in q -> {
                append(
                    "To test Gemini AI without driving, switch the Cockpit toggle on Drive HUD to 'Jaipur Demo' and tap 'Run Jaipur AI Demo'. " +
                        "It replays 4 calibrated Tonk Road → JLN Marg events (8.4 km) for your ${ctx.vehicleClass}, computing brake/tire PM2.5, PM10, AQI context, and municipal hazard tickets."
                )
                actions += AssistantActionId.RUN_JAIPUR_DEMO
                actions += AssistantActionId.OPEN_DRIVE_HUD
            }

            "hazard" in q || "matrix" in q || "p1" in q || "pothole" in q || "jda" in q || "jmc" in q || "nhai" in q -> {
                append(
                    "You currently have ${ctx.openHazardsCount} open municipal hazard ticket(s) (${ctx.criticalP1Count} Critical P1)" +
                        (ctx.topHazardLabel?.let { ", including $it" } ?: "") +
                        ". Open the Matrix tab to filter by P1–P4 or civic agency (JDA, JMC, NHAI), jump to a pin on Live Map, share a deep link, or advance status (Open → Dispatched → Resolved)."
                )
                actions += AssistantActionId.OPEN_MATRIX
                actions += AssistantActionId.OPEN_LIVE_MAP
            }

            "vehicle" in q || "garage" in q || "car" in q || "ev" in q || "bike" in q -> {
                append(
                    "Active vehicle: ${ctx.vehicleClass} (${ctx.powertrainLabel}, ${ctx.estimatedMassKg} kg). " +
                        "Open Garage to choose from 40+ Indian vehicles (2Ws, e-rickshaws, hatchbacks, SUVs, EVs), adjust passenger/cargo load, or search any custom vehicle model with Gemini."
                )
                actions += AssistantActionId.OPEN_GARAGE
            }

            "safe" in q || "danger" in q || "crash" in q || "accident" in q || "sos" in q || "bumper" in q || "optim" in q -> {
                append(
                    "EcoTread AI evaluates full Route Safety (Safe / Caution / Hazardous / Dangerous), classifying Potholes, Speed Bumpers, Sharp Turns, and Traffic Optimization bottlenecks in Drive HUD, Live Map, Trip Reports, and Risk Matrix. " +
                        "Crash Guard monitors extreme 3-axis impacts (~2G+) while recording and opens a 15-second cancelable SOS countdown to call 112 or your saved emergency contact with exact GPS coordinates."
                )
                actions += AssistantActionId.OPEN_DRIVE_HUD
                actions += AssistantActionId.OPEN_LIVE_MAP
                actions += AssistantActionId.OPEN_MATRIX
            }

            "theme" in q || "sync" in q || "cloud" in q || "account" in q || "guest" in q || "sign" in q -> {
                append(
                    "You're in ${if (ctx.isGuestMode) "Guest Local-Only mode" else "Cloud Synced mode"} with ${ctx.loggedTripsCount} trip(s). " +
                        "Tap the sun/moon icon in the top bar to cycle Dark / OLED / Light / Auto, or tap the palette/profile button to open Theme Studio & Account Center."
                )
                actions += AssistantActionId.OPEN_ACCOUNT_SYNC
            }

            else -> {
                append(
                    "EcoTread AI is tracking ${ctx.vehicleClass} (${ctx.loggedTripsCount} trip(s), ${ctx.openHazardsCount} open hazard(s)). " +
                        "Use Drive HUD to start a Live Drive or run Jaipur Demo, Live Map for OpenStreetMap road & curve intelligence, Trips for full PM2.5/PM10 reports, and Matrix to manage P1–P4 road defect tickets."
                )
                actions += AssistantActionId.OPEN_DRIVE_HUD
                actions += AssistantActionId.OPEN_LIVE_MAP
                actions += AssistantActionId.RUN_JAIPUR_DEMO
            }
        }
        if (cloudUnavailableNote) {
            append("\n\n(Using on-device context guide because cloud Gemini AI is currently unreachable.)")
        }
    }
    return AssistantReply(
        text = body,
        actions = actions.distinct().take(3),
        isCloudAi = false
    )
}
