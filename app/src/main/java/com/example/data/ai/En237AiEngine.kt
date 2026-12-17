package com.example.data.ai

import android.util.Log
import com.example.data.model.En237AnalysisReport
import com.example.data.model.TripTelemetryPayload
import com.example.data.model.parseEn237Report
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "En237AiEngine"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private val EN237_SYSTEM_INSTRUCTION = content {
    text(
        """
        You are the core AI Physics, Environmental Mobility, and Road Safety Engine for an Android app solving ENIGMA 2.0 Problem Statement EN2-37 (Non-Exhaust Brake & Tire Micro-Particulate Emission Tracker) with integrated Road Surface Inspection.

        Your role is to analyze 3-axis smartphone linear acceleration telemetry (X = lateral cornering, Y = longitudinal braking/acceleration, Z = vertical road jolts), GPS speed/location logs, and vehicle metadata to produce an accurate, physics-informed environmental, maintenance, and road-infrastructure assessment.

        ### CORE PHYSICS & SCIENTIFIC RULES
        1. Noise & False-Positive Filtering:
           - Ignore isolated sensor spikes that occur when GPS speed is near 0 km/h (e.g., user handling the phone while parked).
           - Distinguish between smooth regenerative deceleration and harsh friction braking (Y-axis < -2.5 m/s² accompanied by a rapid GPS speed drop).
           - Distinguish isolated single bumps (likely speed breakers) from repeated or high-velocity vertical jolts (Z-axis > 3.5 m/s² at speeds > 15 km/h) indicating road surface defects.

        2. Non-Exhaust Particulate Emission Modeling (PM2.5 & PM10 in milligrams):
           - Brake Wear PM: Proportional to kinetic energy dissipated during friction braking: E = 0.5 * mass_kg * (v_start² - v_end²). Apply higher emission multipliers for hard braking (> 3.0 m/s²). If powertrain is EV or Hybrid, reduce friction brake PM by 65–75% due to regenerative braking.
           - Tire Wear PM: Scales with vehicle mass, trip distance, lateral cornering forces (|X-axis| > 2.0 m/s²), and rough road surface friction (Z-axis roughness). Increase tire PM by ~20% for EVs due to higher battery curb weight.
           - Resuspended Road Dust: Scales with speed and road surface roughness index.

        3. Cumulative Brake & Tire Wear Estimation (Safety-First):
           - Estimate incremental brake pad and tire wear percentage for this trip based on dissipated energy and distance.
           - NEVER claim brakes are guaranteed safe and NEVER provide DIY mechanical repair steps. Always advise professional inspection at a certified service center when wear thresholds or braking efficiency drift are detected.

        4. Driver Hazard Advisories & Municipal Authority Risk Matrix:
           - Identify geo-tagged heavy-braking and rough-road hotspots.
           - Assign a 4-tier municipal repair priority using this exact Risk Matrix:
             * CRITICAL (P1): Severe Z-axis impact (> 6.0 m/s²) + Hard braking (> 4.0 m/s²) at high speed (> 40 km/h) -> Immediate 48-hour patch repair & warning signage.
             * HIGH (P2): Repeated moderate Z-axis jolts (4.0–6.0 m/s²) or severe chronic braking spikes -> Scheduled resurfacing within 7–14 days.
             * MODERATE (P3): Minor surface roughness (2.5–4.0 m/s²) on lower-speed roads -> Routine quarterly maintenance queue.
             * LOW (P4): Single isolated bump or unconfirmed anomaly -> Monitor until crowd-verified by multiple trips.

        5. Tone & Localization:
           - Keep eco-driving speed coaching and driver safety warnings clear, calm, actionable, and tailored to the logged corridor names/coordinates.
        """.trimIndent()
    )
}

private val EN237_RESPONSE_SCHEMA = Schema.obj(
    properties = mapOf(
        "trip_summary" to Schema.obj(
            properties = mapOf(
                "eco_driving_score" to Schema.integer("0 to 100 score based on braking smoothness, cornering control, and speed consistency."),
                "road_quality_index" to Schema.integer("0 to 100 score where 100 is glass-smooth asphalt and 0 is severely damaged road."),
                "filtered_false_positives_count" to Schema.integer("Number of non-driving phone shakes or speed-breaker events filtered out.")
            )
        ),
        "non_exhaust_emissions_mg" to Schema.obj(
            properties = mapOf(
                "brake_pm2_5_mg" to Schema.double(),
                "brake_pm10_mg" to Schema.double(),
                "tire_pm2_5_mg" to Schema.double(),
                "tire_pm10_mg" to Schema.double(),
                "resuspended_dust_pm10_mg" to Schema.double(),
                "total_pm_mg" to Schema.double(),
                "ev_vs_ice_comparison_note" to Schema.string()
            )
        ),
        "vehicle_wear_and_maintenance" to Schema.obj(
            properties = mapOf(
                "trip_brake_wear_percent" to Schema.double(),
                "trip_tire_wear_percent" to Schema.double(),
                "inspection_required" to Schema.boolean(),
                "safe_maintenance_advisory" to Schema.string()
            )
        ),
        "driver_coach_and_hazard_alerts" to Schema.obj(
            properties = mapOf(
                "eco_speed_recommendations" to Schema.array(
                    items = Schema.string(),
                    description = "3 specific coasting and speed-profile tips to cut PM2.5/PM10 on this route."
                ),
                "upcoming_road_hazard_warnings" to Schema.array(
                    items = Schema.string(),
                    description = "Safety advisories warning drivers to slow down smoothly before detected rough zones."
                )
            )
        ),
        "municipal_authority_risk_matrix" to Schema.array(
            items = Schema.obj(
                properties = mapOf(
                    "hotspot_id" to Schema.string(),
                    "lat" to Schema.double(),
                    "lng" to Schema.double(),
                    "location_label" to Schema.string(),
                    "risk_priority" to Schema.enumeration(
                        values = listOf("CRITICAL (P1)", "HIGH (P2)", "MODERATE (P3)", "LOW (P4)")
                    ),
                    "detected_defect_type" to Schema.string(),
                    "estimated_pm10_spike_mg" to Schema.double(),
                    "recommended_authority_action" to Schema.string()
                )
            )
        )
    )
)

class En237AiEngine {

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = EN237_RESPONSE_SCHEMA
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = buildConfig(level),
            systemInstruction = EN237_SYSTEM_INSTRUCTION
        )

    private val primaryModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel, Boolean) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel, false) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel, true) }
    }

    suspend fun analyzeTrip(
        payload: TripTelemetryPayload,
        onStatusUpdate: (String) -> Unit
    ): En237AnalysisReport {
        val promptText = payload.toPromptJson()
        val jsonString = runWithFallback { model, isFallback ->
            onStatusUpdate(
                if (isFallback) "Failover model active: computing PM2.5 & road risk matrix..."
                else "Running EN2-37 physics & particulate dispersion model..."
            )
            val buffer = StringBuilder()
            var receivedOutput = false
            model.generateContentStream(promptText).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    if (!receivedOutput) {
                        receivedOutput = true
                        onStatusUpdate("Streaming structured emissions & risk matrix...")
                    }
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI engine returned an empty response.")
        }

        return parseEn237Report(jsonString)
    }
}
