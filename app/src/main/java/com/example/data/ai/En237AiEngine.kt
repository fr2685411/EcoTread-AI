package com.example.data.ai

import android.util.Log
import com.example.data.model.AppAssistantContext
import com.example.data.model.AssistantActionId
import com.example.data.model.AssistantMessage
import com.example.data.model.AssistantReply
import com.example.data.model.En237AnalysisReport
import com.example.data.model.IndianVehicleSpec
import com.example.data.model.LocalAqiContext
import com.example.data.model.PowertrainType
import com.example.data.model.TripTelemetryPayload
import com.example.data.model.VehicleSegment
import com.example.data.model.buildLocalAssistantGuidance
import com.example.data.model.parseEn237Report
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "En237AiEngine"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val SEARCH_TIMEOUT_MS = 20_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|500|502|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val AUTH_OR_APPCHECK_STATUS_REGEX = Regex("\\b(?:401|403)\\b")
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
           - Brake Wear PM: Proportional to kinetic energy dissipated during friction braking: E = 0.5 * mass_kg * (v_start² - v_end²). Apply higher emission multipliers for hard braking (> 3.0 m/s²). If powertrain is EV or Hybrid, reduce friction brake PM by 65–75% due to regenerative braking (`regen_braking_factor`).
           - Tire Wear PM: Scales with vehicle mass, trip distance, `tire_wear_multiplier`, lateral cornering forces (|X-axis| > 2.0 m/s²), and rough road surface friction (Z-axis roughness). Increase tire PM by ~20% for EVs due to higher battery curb weight.
           - Resuspended Road Dust: Scales with speed and road surface roughness index.

        3. Cumulative Brake & Tire Wear Estimation (Safety-First):
           - Estimate incremental brake pad and tire wear percentage for this trip based on dissipated energy and distance.
           - Consider `previous_cumulative_brake_wear_percent` and `previous_cumulative_tire_wear_percent`: flag `inspection_required = true` when thresholds approach inspection limits (>= 70%).
           - NEVER claim brakes are guaranteed safe and NEVER provide DIY mechanical repair steps. Always advise professional inspection at a certified service center when wear thresholds or braking efficiency drift are detected.

        4. Driver Hazard Advisories & Municipal Authority Risk Matrix:
           - Identify geo-tagged heavy-braking and rough-road hotspots.
           - Assign a 4-tier municipal repair priority using this exact Risk Matrix:
             * CRITICAL (P1): Severe Z-axis impact (> 6.0 m/s²) + Hard braking (> 4.0 m/s²) at high speed (> 40 km/h) -> Immediate 48-hour patch repair & warning signage.
             * HIGH (P2): Repeated moderate Z-axis jolts (4.0–6.0 m/s²) or severe chronic braking spikes -> Scheduled resurfacing within 7–14 days.
             * MODERATE (P3): Minor surface roughness (2.5–4.0 m/s²) on lower-speed roads -> Routine quarterly maintenance queue.
             * LOW (P4): Single isolated bump or unconfirmed anomaly -> Monitor until crowd-verified by multiple trips.

        5. Automated Civic Jurisdiction Routing (`jurisdiction_agency`):
           - Route repair tickets directly to the responsible agency based on corridor/location:
             * "JDA" for arterial corridors, main avenues, flyovers, ring roads (e.g., Tonk Road, JLN Marg, Durgapura Flyover).
             * "JMC" for internal ward streets, residential sectors, colonies, local markets (e.g., Malviya Nagar Sector, ward lanes).
             * "NHAI" for national highways, bypasses, expressways (e.g., NH-48, Bhankrota bypass).
             * "JDA / JMC" when unclassified municipal road.

        6. Tone & Localization:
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
                    "jurisdiction_agency" to Schema.enumeration(
                        values = listOf("JDA", "JMC", "NHAI", "JDA / JMC")
                    ),
                    "detected_defect_type" to Schema.string(),
                    "estimated_pm10_spike_mg" to Schema.double(),
                    "recommended_authority_action" to Schema.string()
                )
            )
        )
    )
)

private val ASSISTANT_SYSTEM_INSTRUCTION = content {
    text(
        """
        You are the in-app EcoTread AI Copilot guiding drivers through EcoTread AI (ENIGMA 2.0 EN2-37).
        You always receive a live `app_context` JSON snapshot describing the user's current tab, active vehicle, brake/tire wear %, logged trips, open hazards, and weather/road grip.

        ### APP FEATURES & NAVIGATION
        - **Drive HUD (`ROUTE_HUD`)**: Shows live speed, 3-axis accelerometer waveform & X/Y/Z forces, `Live Drive` vs `Jaipur Demo` mode switcher, `Walk & Stop Indoor Test (3-Axis)`, `Cumulative Pad & Tire Health` bars (inspection alerts at >=75% brake or >=70% tire wear), and `Garage` button.
        - **Live Map (`ROUTE_LIVE_MAP`)**: Interactive OpenStreetMap (`osmdroid`) with zero API key needed. Shows live vehicle marker, recorded route polylines, Overpass road surface & traffic overlays, sharp-turn alerts, P1–P4 hazard circles/pins, Corridor quick-jump presets, Map Style Layers (Adaptive, OSM Street, OpenTopo, Night Invert), Share Link, and external Navigate.
        - **Trips (`ROUTE_TRIPS`)**: Emissions trend chart, total PM2.5/PM10 & eco-score stats, tap any trip to open full EN2-37 AI report & local AQI context, or delete trips.
        - **Matrix (`ROUTE_MATRIX`)**: Municipal Risk Matrix tickets routed to JDA, JMC, or NHAI with P1–P4 priority filters, jump-to-map, share deep links, and workflow status advancement (`OPEN` -> `DISPATCHED` -> `RESOLVED`).
        - **Vehicle Garage**: 40+ Indian vehicles (2Ws, e-rickshaws, cars, SUVs, EVs), passenger/cargo mass adjustment, and custom Search-grounded vehicle spec lookup.
        - **Account & Theme Studio**: Google Sign-In / Mobile OTP cloud sync (or Guest local-only mode with automatic migration on sign-in), Dark / OLED / Light / Auto display modes, and 7 HUD accent palettes.

        ### RESPONSE RULES
        1. Be concise, friendly, practical, and directly reference numbers or items from `app_context` when relevant.
        2. Never claim brakes/tires are guaranteed safe and never provide DIY brake/mechanical repair instructions; advise certified service center inspection when wear is high.
        3. Suggest 1 to 3 relevant `suggested_actions` from the enum so the user can tap directly to jump to that feature.
        """.trimIndent()
    )
}

private val ASSISTANT_RESPONSE_SCHEMA = Schema.obj(
    properties = mapOf(
        "reply" to Schema.string("Concise, helpful answer guiding the user in plain language (2-4 sentences)."),
        "suggested_actions" to Schema.array(
            items = Schema.enumeration(values = AssistantActionId.entries.map { it.name }),
            description = "1 to 3 relevant in-app navigation/action buttons."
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

    private fun buildSearchConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 1536
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun buildPlainJsonConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        maxOutputTokens = 1536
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

    private fun createSearchModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = buildSearchConfig(level),
            tools = listOf(Tool.googleSearch())
        )

    private fun createPlainJsonModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = buildPlainJsonConfig(level)
        )

    private fun createAssistantModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = ASSISTANT_RESPONSE_SCHEMA
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = ASSISTANT_SYSTEM_INSTRUCTION
        )

    private val primaryModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val primarySearchModel by lazy {
        createSearchModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackSearchModel by lazy {
        createSearchModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val primaryLookupFallbackModel by lazy {
        createPlainJsonModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val secondaryLookupFallbackModel by lazy {
        createPlainJsonModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val primaryAssistantModel by lazy {
        createAssistantModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackAssistantModel by lazy {
        createAssistantModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isAppCheckOrAuthFailure(e: Exception): Boolean {
        val message = e.message.orEmpty().lowercase()
        return "app check" in message || AUTH_OR_APPCHECK_STATUS_REGEX.containsMatchIn(message)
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
        primary: GenerativeModel = primaryModel,
        fallback: GenerativeModel = fallbackModel,
        primaryTimeoutMs: Long = PRIMARY_TIMEOUT_MS,
        fallbackTimeoutMs: Long = FALLBACK_TIMEOUT_MS,
        block: suspend (GenerativeModel, Boolean) -> T
    ): T {
        try {
            return withTimeout(primaryTimeoutMs) { block(primary, false) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${primaryTimeoutMs}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(fallbackTimeoutMs) { block(fallback, true) }
    }

    suspend fun analyzeTrip(
        payload: TripTelemetryPayload,
        onStatusUpdate: (String) -> Unit
    ): En237AnalysisReport = coroutineScope {
        val promptText = payload.toPromptJson()
        val aqiDeferred = async {
            fetchGroundedCityAqi(
                city = payload.city,
                corridor = payload.corridor,
                dissipatedEnergyKj = payload.totalDissipatedKineticEnergyKj
            )
        }

        val jsonString = runWithFallback { model, isFallback ->
            onStatusUpdate(
                if (isFallback) "Failover model active: computing PM2.5, AQI & road risk matrix..."
                else "Running EN2-37 physics, particulate dispersion & live AQI lookup..."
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

        val parsed = parseEn237Report(jsonString)
        val aqiContext = aqiDeferred.await()
        parsed.copy(
            dissipatedKineticEnergyKj = payload.totalDissipatedKineticEnergyKj,
            localAqiContext = aqiContext
        )
    }

    suspend fun askAppAssistant(
        question: String,
        appContext: AppAssistantContext,
        recentHistory: List<AssistantMessage> = emptyList()
    ): AssistantReply {
        val cleanQuestion = question.trim()
        if (cleanQuestion.isBlank()) {
            return buildLocalAssistantGuidance("", appContext, cloudUnavailableNote = false)
        }

        val historyText = recentHistory.takeLast(6).joinToString("\n") { msg ->
            val role = if (msg.isUser) "User" else "Assistant"
            "$role: ${msg.text.take(260)}"
        }
        val prompt = buildString {
            append("app_context:\n")
            append(appContext.toContextJson())
            if (historyText.isNotBlank()) {
                append("\n\nrecent_conversation:\n")
                append(historyText)
            }
            append("\n\nuser_question:\n")
            append(cleanQuestion)
        }

        return try {
            val response = runWithFallback(
                primary = primaryAssistantModel,
                fallback = fallbackAssistantModel,
                primaryTimeoutMs = 15_000L,
                fallbackTimeoutMs = 18_000L
            ) { model, _ ->
                model.generateContent(prompt)
            }
            val json = extractJsonObject(response.text.orEmpty())
            val replyText = json.optString("reply").trim()
            if (replyText.isBlank()) {
                return buildLocalAssistantGuidance(cleanQuestion, appContext, cloudUnavailableNote = true)
            }
            val actionsArray = json.optJSONArray("suggested_actions")
            val actions = buildList {
                if (actionsArray != null) {
                    for (i in 0 until actionsArray.length()) {
                        AssistantActionId.fromRaw(actionsArray.optString(i))?.let { add(it) }
                    }
                }
            }.distinct().take(3)

            AssistantReply(
                text = replyText,
                actions = actions,
                isCloudAi = true
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Cloud AI assistant unavailable; falling back to local context guide", e)
            buildLocalAssistantGuidance(cleanQuestion, appContext, cloudUnavailableNote = true)
        }
    }

    suspend fun lookupCustomVehicleWithSearch(query: String): IndianVehicleSpec {
        val cleanQuery = query.trim()
        require(cleanQuery.length >= 2) { "Enter a valid vehicle model name to search." }

        val prompt = """
            Use Google Search to find the real technical specifications for this vehicle (Indian or global spec, preferring Indian market specs if available): "$cleanQuery".
            Return ONLY a valid JSON object (no markdown fences, no commentary) with these exact keys:
            {
              "brand": "string",
              "model": "string",
              "variant": "string",
              "segment": "HATCHBACK | SEDAN | SUV | MPV | EV | TWO_WHEELER | E_RICKSHAW",
              "powertrain": "ICE_PETROL | ICE_DIESEL | HYBRID | EV",
              "kerb_weight_kg": integer,
              "engine_or_battery_spec": "string",
              "power_output": "string",
              "torque_nm": integer,
              "tire_spec": "string",
              "regen_efficiency_factor": number (0.0 for ICE, 0.55 to 0.80 for Hybrid/EV),
              "tire_wear_multiplier": number (0.75 to 1.35 based on mass/vehicle type),
              "regen_note": "short 1-sentence note on braking/tire wear physics for this model"
            }
        """.trimIndent()

        var usedSearchGrounding = true
        val (json, groundingSources) = try {
            val response = runWithFallback(
                primary = primarySearchModel,
                fallback = fallbackSearchModel,
                primaryTimeoutMs = SEARCH_TIMEOUT_MS,
                fallbackTimeoutMs = PRIMARY_TIMEOUT_MS
            ) { model, _ ->
                model.generateContent(prompt)
            }
            val parsedJson = extractJsonObject(response.text.orEmpty())
            parsedJson to extractGroundingSources(response)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isAppCheckOrAuthFailure(e)) {
                throw e
            }
            Log.w(TAG, "Search-grounded vehicle lookup unavailable; falling back to calibrated Gemini JSON", e)
            usedSearchGrounding = false
            val fallbackPrompt = prompt.replace(
                "Use Google Search to find the real technical specifications for this vehicle",
                "Provide accurate technical specifications for this vehicle"
            )
            val fallbackResponse = runWithFallback(
                primary = primaryLookupFallbackModel,
                fallback = secondaryLookupFallbackModel,
                primaryTimeoutMs = SEARCH_TIMEOUT_MS,
                fallbackTimeoutMs = PRIMARY_TIMEOUT_MS
            ) { model, _ ->
                model.generateContent(fallbackPrompt)
            }
            extractJsonObject(fallbackResponse.text.orEmpty()) to emptyList()
        }

        val brand = json.optString("brand", cleanQuery.substringBefore(" ")).ifBlank { "Custom" }
        val model = json.optString("model", cleanQuery).ifBlank { cleanQuery }
        val variant = json.optString("variant", if (usedSearchGrounding) "Web Verified" else "AI Spec Verified")
            .ifBlank { if (usedSearchGrounding) "Web Verified" else "AI Spec Verified" }
        val segmentRaw = json.optString("segment", "SEDAN").uppercase()
        val segment = VehicleSegment.entries.firstOrNull { it.name == segmentRaw } ?: VehicleSegment.SEDAN
        val ptRaw = json.optString("powertrain", "ICE_PETROL").uppercase()
        val powertrain = PowertrainType.fromRaw(ptRaw)
        val defaultMass = when (segment) {
            VehicleSegment.TWO_WHEELER -> 135
            VehicleSegment.E_RICKSHAW -> 340
            VehicleSegment.HATCHBACK -> 960
            else -> powertrain.defaultMassKg
        }
        val kerbWeight = json.optInt("kerb_weight_kg", defaultMass).coerceIn(75, 18000)
        val regenFactor = json.optDouble("regen_efficiency_factor", powertrain.defaultRegenFactor).coerceIn(0.0, 0.85)
        val tireMult = json.optDouble("tire_wear_multiplier", powertrain.defaultTireMultiplier).coerceIn(0.6, 1.6)
        val sourceNote = when {
            groundingSources.isNotEmpty() -> " • Grounded via ${groundingSources.take(2).joinToString(", ")}"
            usedSearchGrounding -> " • Google Search Grounded"
            else -> " • AI Spec Calibrated"
        }

        return IndianVehicleSpec(
            id = "custom_${(brand + "_" + model).lowercase().replace(Regex("[^a-z0-9]+"), "_").take(36)}",
            brand = brand.take(36),
            model = model.take(44),
            variant = variant.take(40),
            segment = segment,
            powertrain = powertrain,
            kerbWeightKg = kerbWeight,
            engineOrBatterySpec = json.optString("engine_or_battery_spec", powertrain.displayLabel).ifBlank { powertrain.displayLabel }.take(64),
            powerOutput = json.optString("power_output", "Standard Output").ifBlank { "Standard Output" }.take(44),
            torqueNm = json.optInt("torque_nm", 140).coerceIn(10, 3000),
            tireSpec = json.optString("tire_spec", "Standard Radial").ifBlank { "Standard Radial" }.take(40),
            regenNote = (json.optString("regen_note", "Physics-calibrated non-exhaust telemetry profile.") + sourceNote).take(220),
            regenEfficiencyFactor = regenFactor,
            tireWearMultiplier = tireMult,
            isCustomGrounded = true
        )
    }

    private suspend fun fetchGroundedCityAqi(
        city: String,
        corridor: String,
        dissipatedEnergyKj: Double
    ): LocalAqiContext? {
        return try {
            val cleanCity = city.ifBlank { "Jaipur, Rajasthan" }
            val prompt = """
                Use Google Search to check the latest live Air Quality Index (AQI), PM2.5 concentration (µg/m³), and current weather conditions in $cleanCity today.
                Also give one concise sentence connecting a trip along "$corridor" (${String.format(java.util.Locale.US, "%.1f", dissipatedEnergyKj)} kJ braking energy dissipated) to local particulate pollution.
                Return ONLY a valid JSON object (no markdown fences) with keys:
                {
                  "aqi_value": integer,
                  "category": "Good | Satisfactory | Moderate | Poor | Very Poor | Severe",
                  "ambient_pm25_ug_m3": number,
                  "weather_summary": "short temperature/wind/humidity summary",
                  "health_impact_note": "short 1-2 sentence local AQI & non-exhaust PM health impact note"
                }
            """.trimIndent()

            var usedSearch = true
            val (json, sources) = try {
                val response = runWithFallback(
                    primary = primarySearchModel,
                    fallback = fallbackSearchModel,
                    primaryTimeoutMs = SEARCH_TIMEOUT_MS,
                    fallbackTimeoutMs = SEARCH_TIMEOUT_MS
                ) { model, _ ->
                    model.generateContent(prompt)
                }
                extractJsonObject(response.text.orEmpty()) to extractGroundingSources(response)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isAppCheckOrAuthFailure(e)) {
                    throw e
                }
                Log.w(TAG, "Search-grounded AQI unavailable; falling back to regional AQI estimate", e)
                usedSearch = false
                val fallbackPrompt = prompt.replace(
                    "Use Google Search to check the latest live",
                    "Provide a realistic regional baseline estimate for"
                )
                val fallbackResponse = runWithFallback(
                    primary = primaryLookupFallbackModel,
                    fallback = secondaryLookupFallbackModel,
                    primaryTimeoutMs = SEARCH_TIMEOUT_MS,
                    fallbackTimeoutMs = SEARCH_TIMEOUT_MS
                ) { model, _ ->
                    model.generateContent(fallbackPrompt)
                }
                extractJsonObject(fallbackResponse.text.orEmpty()) to emptyList()
            }

            val attribution = when {
                sources.isNotEmpty() -> sources.take(2).joinToString(" · ")
                usedSearch -> "Google Search Grounding"
                else -> "Gemini Regional AQI Baseline"
            }

            LocalAqiContext(
                city = cleanCity,
                aqiValue = json.optInt("aqi_value", 0).coerceIn(0, 2000),
                categoryLabel = json.optString("category", "Moderate").ifBlank { "Moderate" }.take(60),
                ambientPm25UgM3 = json.optDouble("ambient_pm25_ug_m3", 0.0).coerceAtLeast(0.0),
                weatherSummary = json.optString("weather_summary", "").take(180),
                healthImpactNote = json.optString("health_impact_note", "").take(480),
                sourceAttribution = attribution.take(180)
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Grounded local AQI lookup skipped due to transient error", e)
            null
        }
    }

    private fun extractGroundingSources(response: com.google.firebase.ai.type.GenerateContentResponse): List<String> {
        val candidate = response.candidates.firstOrNull() ?: return emptyList()
        val metadata = candidate.groundingMetadata ?: return emptyList()
        return metadata.groundingChunks
            .mapNotNull { chunk ->
                chunk.web?.title?.takeIf { it.isNotBlank() }
                    ?: chunk.web?.domain?.takeIf { it.isNotBlank() }
            }
            .distinct()
    }

    private fun extractJsonObject(raw: String): JSONObject {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) {
            throw IllegalStateException("Search-grounded response did not contain valid structured specifications.")
        }
        return JSONObject(raw.substring(start, end + 1))
    }
}
