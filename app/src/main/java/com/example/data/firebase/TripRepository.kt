package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.En237AnalysisReport
import com.example.data.model.HazardStatus
import com.example.data.model.IndianVehicleSpec
import com.example.data.model.MunicipalHazardRecord
import com.example.data.model.PowertrainType
import com.example.data.model.TripRecord
import com.example.data.model.TripTelemetryPayload
import com.example.data.model.UserProfileRecord
import com.example.data.model.VehicleProfile
import com.example.data.model.encodeCustomVehiclesJson
import com.example.data.prefs.HudAccentTheme
import com.example.data.prefs.ThemeMode
import com.example.ui.auth.authStateFlow
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.tasks.await

private const val MAX_BATCH_DELETE_OPS = 450

class TripRepository(
    private val db: FirebaseFirestore?,
    private val auth: FirebaseAuth? = runCatching { Firebase.auth }.getOrNull()
) {
    constructor(context: Context) : this(
        if (com.google.firebase.FirebaseApp.getApps(context).isNotEmpty()) {
            FirebaseFirestore.getInstance(
                context.applicationContext.getString(R.string.firestore_database_id)
            )
        } else {
            null
        }
    )

    private fun requireDb(): FirebaseFirestore =
        db ?: throw IllegalStateException("Firestore is unavailable locally (add app/google-services.json).")

    private fun requireAuthorizedUserId(expectedUserId: String): String {
        val cleanExpected = expectedUserId.trim()
        require(cleanExpected.isNotBlank()) { "Authenticated user ID must not be blank." }
        val activeAuth = auth
            ?: throw IllegalStateException("Firebase Auth is unavailable locally (add app/google-services.json).")
        val uid = activeAuth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing Firestore.")
        check(uid == cleanExpected) { "Signed-in user changed; refusing cross-user operation." }
        return uid
    }

    private fun Double.safeFiniteNonNegative(maxVal: Double? = null): Double {
        val finite = if (isFinite()) coerceAtLeast(0.0) else 0.0
        return if (maxVal != null) finite.coerceAtMost(maxVal) else finite
    }

    private fun normalizeRiskPriority(raw: String): String = when {
        raw.contains("P1") -> "CRITICAL (P1)"
        raw.contains("P2") -> "HIGH (P2)"
        raw.contains("P3") -> "MODERATE (P3)"
        else -> "LOW (P4)"
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeUserProfile(userId: String): Flow<UserProfileRecord?> {
        val activeAuth = auth ?: return emptyFlow()
        val activeDb = db ?: return emptyFlow()
        if (userId.isBlank()) return emptyFlow()
        val path = "users/$userId"
        return activeAuth.authStateFlow()
            .map { it?.uid == userId }
            .distinctUntilChanged()
            .flatMapLatest { isActiveOwner ->
                if (!isActiveOwner) {
                    emptyFlow()
                } else {
                    flow {
                        val uid = requireAuthorizedUserId(userId)
                        emitAll(
                            activeDb.collection("users").document(uid)
                                .snapshots()
                                .map { snapshot ->
                                    if (!snapshot.exists()) null
                                    else snapshot.toObject(
                                        UserProfileRecord::class.java,
                                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                                    )
                                }
                        )
                    }.catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val exceptionToLog = firestoreError ?: (error as? Exception)
                        if (exceptionToLog != null && activeAuth.currentUser?.uid == userId) {
                            handleFirestoreError(exceptionToLog, OperationType.GET, path)
                        }
                        throw error
                    }
                }
            }
    }

    suspend fun syncUserProfile(
        userId: String,
        displayName: String,
        email: String?,
        phoneNumber: String?,
        vehicleProfile: VehicleProfile,
        customVehicles: List<IndianVehicleSpec>,
        themeMode: ThemeMode,
        accentTheme: HudAccentTheme
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireAuthorizedUserId(userId)
            val docRef = requireDb().collection("users").document(uid)
            val existingSnap = docRef.get().await()

            val commonFields = buildMap<String, Any> {
                put("displayName", displayName.trim().ifBlank { "Driver" }.take(80))
                email?.trim()?.takeIf { it.isNotBlank() }?.let { put("email", it.take(160)) }
                phoneNumber?.trim()?.takeIf { it.isNotBlank() }?.let { put("phoneNumber", it.take(32)) }
                put("selectedVehicleId", vehicleProfile.vehicleId.trim().ifBlank { "tata_nexon_petrol" }.take(64))
                put("vehicleClass", vehicleProfile.vehicleClass.trim().ifBlank { "Sedan" }.take(60))
                put("powertrain", vehicleProfile.powertrain.apiValue)
                put("kerbWeightKg", vehicleProfile.kerbWeightKg.coerceIn(75, 40000))
                put("passengerCargoKg", vehicleProfile.passengerCargoKg.coerceIn(0, 2000))
                put("city", vehicleProfile.city.trim().ifBlank { "Jaipur, Rajasthan" }.take(80))
                put("corridor", vehicleProfile.corridor.trim().ifBlank { "Live Urban Corridor" }.take(140))
                put("priorBrakeWearPercent", vehicleProfile.previousCumulativeBrakeWearPercent.safeFiniteNonNegative(100.0))
                put("priorTireWearPercent", vehicleProfile.previousCumulativeTireWearPercent.safeFiniteNonNegative(100.0))
                put("customVehiclesJson", encodeCustomVehiclesJson(customVehicles))
                put("themeMode", themeMode.name)
                put("accentTheme", accentTheme.name)
                put("updatedAt", FieldValue.serverTimestamp())
            }

            if (!existingSnap.exists()) {
                val createFields = commonFields.toMutableMap().apply {
                    put("userId", uid)
                    put("createdAt", FieldValue.serverTimestamp())
                }
                docRef.set(createFields).await()
            } else {
                docRef.update(commonFields).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeTrips(userId: String): Flow<List<TripRecord>> {
        val activeAuth = auth ?: return emptyFlow()
        val activeDb = db ?: return emptyFlow()
        if (userId.isBlank()) return emptyFlow()
        val path = "users/$userId/trips"
        return activeAuth.authStateFlow()
            .map { it?.uid == userId }
            .distinctUntilChanged()
            .flatMapLatest { isActiveOwner ->
                if (!isActiveOwner) {
                    emptyFlow()
                } else {
                    flow {
                        val uid = requireAuthorizedUserId(userId)
                        emitAll(
                            activeDb.collection("users").document(uid).collection("trips")
                                .orderBy("createdAt", Query.Direction.DESCENDING)
                                .snapshots()
                                .map { snapshot ->
                                    snapshot.toObjects(
                                        TripRecord::class.java,
                                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                                    )
                                }
                        )
                    }.catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val exceptionToLog = firestoreError ?: (error as? Exception)
                        if (exceptionToLog != null && activeAuth.currentUser?.uid == userId) {
                            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                        }
                        throw error
                    }
                }
            }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeHazards(userId: String): Flow<List<MunicipalHazardRecord>> {
        val activeAuth = auth ?: return emptyFlow()
        val activeDb = db ?: return emptyFlow()
        if (userId.isBlank()) return emptyFlow()
        val path = "users/$userId/hazards"
        return activeAuth.authStateFlow()
            .map { it?.uid == userId }
            .distinctUntilChanged()
            .flatMapLatest { isActiveOwner ->
                if (!isActiveOwner) {
                    emptyFlow()
                } else {
                    flow {
                        val uid = requireAuthorizedUserId(userId)
                        emitAll(
                            activeDb.collection("users").document(uid).collection("hazards")
                                .orderBy("createdAt", Query.Direction.DESCENDING)
                                .snapshots()
                                .map { snapshot ->
                                    snapshot.toObjects(
                                        MunicipalHazardRecord::class.java,
                                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                                    )
                                }
                        )
                    }.catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val exceptionToLog = firestoreError ?: (error as? Exception)
                        if (exceptionToLog != null && activeAuth.currentUser?.uid == userId) {
                            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                        }
                        throw error
                    }
                }
            }
    }

    suspend fun saveAnalyzedTrip(
        userId: String,
        payload: TripTelemetryPayload,
        report: En237AnalysisReport
    ): Result<String> {
        var docPath = "users/$userId/trips"
        return try {
            val uid = requireAuthorizedUserId(userId)
            val activeDb = requireDb()
            val tripRef = activeDb.collection("users").document(uid).collection("trips").document()
            docPath = tripRef.path

            val sanitizedCity = payload.city.trim().ifBlank { "Unknown City" }.take(80)
            val sanitizedCorridor = payload.corridor.trim().ifBlank { "Urban Corridor" }.take(140)
            val sanitizedVehicleClass = payload.vehicleClass.trim().ifBlank { "Sedan" }.take(60)
            val sanitizedMassKg = payload.estimatedMassKg.coerceIn(100, 40000)
            val sanitizedDistanceKm = payload.distanceKm.safeFiniteNonNegative(5000.0)
            val sanitizedEcoTips = report.driverCoachAndHazardAlerts.ecoSpeedRecommendations
                .mapNotNull { it.trim().take(280).takeIf(String::isNotBlank) }
                .take(10)
            val sanitizedWarnings = report.driverCoachAndHazardAlerts.upcomingRoadHazardWarnings
                .mapNotNull { it.trim().take(280).takeIf(String::isNotBlank) }
                .take(20)
            val tickets = report.municipalAuthorityRiskMatrix.take(100)
            val aqi = report.localAqiContext

            val tripData = buildMap<String, Any> {
                put("userId", uid)
                put("city", sanitizedCity)
                put("corridor", sanitizedCorridor)
                put("distanceKm", sanitizedDistanceKm)
                put("vehicleClass", sanitizedVehicleClass)
                put("powertrain", payload.powertrain.apiValue)
                put("estimatedMassKg", sanitizedMassKg)
                put("demoMode", payload.demoMode)
                put("ecoDrivingScore", report.tripSummary.ecoDrivingScore.coerceIn(0, 100))
                put("roadQualityIndex", report.tripSummary.roadQualityIndex.coerceIn(0, 100))
                put("filteredFalsePositivesCount", report.tripSummary.filteredFalsePositivesCount.coerceIn(0, 10000))
                put("brakePm25Mg", report.nonExhaustEmissionsMg.brakePm25Mg.safeFiniteNonNegative())
                put("brakePm10Mg", report.nonExhaustEmissionsMg.brakePm10Mg.safeFiniteNonNegative())
                put("tirePm25Mg", report.nonExhaustEmissionsMg.tirePm25Mg.safeFiniteNonNegative())
                put("tirePm10Mg", report.nonExhaustEmissionsMg.tirePm10Mg.safeFiniteNonNegative())
                put("resuspendedDustPm10Mg", report.nonExhaustEmissionsMg.resuspendedDustPm10Mg.safeFiniteNonNegative())
                put("totalPmMg", report.nonExhaustEmissionsMg.totalPmMg.safeFiniteNonNegative())
                put("evVsIceComparisonNote", report.nonExhaustEmissionsMg.evVsIceComparisonNote.trim().ifBlank { "No comparison available." }.take(600))
                put("tripBrakeWearPercent", report.vehicleWearAndMaintenance.tripBrakeWearPercent.safeFiniteNonNegative(100.0))
                put("tripTireWearPercent", report.vehicleWearAndMaintenance.tripTireWearPercent.safeFiniteNonNegative(100.0))
                put("inspectionRequired", report.vehicleWearAndMaintenance.inspectionRequired)
                put("safeMaintenanceAdvisory", report.vehicleWearAndMaintenance.safeMaintenanceAdvisory.trim().ifBlank { "Schedule inspection at a certified service center." }.take(600))
                put("ecoSpeedRecommendations", sanitizedEcoTips)
                put("upcomingRoadHazardWarnings", sanitizedWarnings)
                put("hotspotCount", tickets.size)
                put("dissipatedKineticEnergyKj", report.dissipatedKineticEnergyKj.safeFiniteNonNegative())
                if (aqi != null) {
                    put("aqiValue", aqi.aqiValue.coerceIn(0, 2000))
                    put("aqiCategory", aqi.categoryLabel.trim().take(80))
                    put("ambientPm25UgM3", aqi.ambientPm25UgM3.safeFiniteNonNegative())
                    put("aqiWeatherSummary", aqi.weatherSummary.trim().take(240))
                    put("aqiHealthImpactNote", aqi.healthImpactNote.trim().take(600))
                    put("aqiSourceAttribution", aqi.sourceAttribution.trim().take(240))
                }
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

            val batch = activeDb.batch()
            batch.set(tripRef, tripData)

            tickets.forEach { ticket ->
                val hazardRef = activeDb.collection("users").document(uid).collection("hazards").document()
                val lat = if (ticket.lat.isFinite()) ticket.lat.coerceIn(-90.0, 90.0) else 0.0
                val lng = if (ticket.lng.isFinite()) ticket.lng.coerceIn(-180.0, 180.0) else 0.0
                val hazardData = mapOf(
                    "userId" to uid,
                    "tripId" to tripRef.id,
                    "corridor" to sanitizedCorridor,
                    "hotspotId" to ticket.hotspotId.trim().ifBlank { "HS-1" }.take(64),
                    "lat" to lat,
                    "lng" to lng,
                    "locationLabel" to ticket.locationLabel.trim().ifBlank { "Road Segment" }.take(160),
                    "riskPriority" to normalizeRiskPriority(ticket.riskPriority),
                    "detectedDefectType" to ticket.detectedDefectType.trim().ifBlank { "Surface Defect" }.take(160),
                    "estimatedPm10SpikeMg" to ticket.estimatedPm10SpikeMg.safeFiniteNonNegative(),
                    "recommendedAuthorityAction" to ticket.recommendedAuthorityAction.trim().ifBlank { "Inspect road segment." }.take(400),
                    "jurisdictionAgency" to ticket.jurisdictionAgency.trim().ifBlank { "JDA / JMC" }.take(32),
                    "status" to HazardStatus.OPEN.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(hazardRef, hazardData)
            }

            batch.commit().await()
            Result.success(tripRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateHazardStatus(
        userId: String,
        hazardId: String,
        newStatus: HazardStatus
    ): Result<Unit> {
        var docPath = "users/$userId/hazards/$hazardId"
        return try {
            val uid = requireAuthorizedUserId(userId)
            require(hazardId.isNotBlank()) { "Hazard ID must not be blank." }
            val docRef = requireDb().collection("users").document(uid).collection("hazards").document(hazardId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to newStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTrip(userId: String, tripId: String): Result<Unit> {
        var docPath = "users/$userId/trips/$tripId"
        return try {
            val uid = requireAuthorizedUserId(userId)
            require(tripId.isNotBlank()) { "Trip ID must not be blank." }
            val userDoc = requireDb().collection("users").document(uid)
            val tripRef = userDoc.collection("trips").document(tripId)
            docPath = tripRef.path

            val linkedHazards = userDoc.collection("hazards")
                .whereEqualTo("tripId", tripId)
                .get()
                .await()
                .documents
                .map { it.reference }

            val allRefsToDelete = listOf(tripRef) + linkedHazards
            allRefsToDelete.chunked(MAX_BATCH_DELETE_OPS).forEach { chunk ->
                val batch = requireDb().batch()
                chunk.forEach { ref -> batch.delete(ref) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun migrateGuestTrip(
        userId: String,
        guestTrip: TripRecord,
        linkedHazards: List<MunicipalHazardRecord>
    ): Result<String> {
        var docPath = "users/$userId/trips"
        return try {
            val uid = requireAuthorizedUserId(userId)
            val activeDb = requireDb()
            val tripRef = activeDb.collection("users").document(uid).collection("trips").document()
            docPath = tripRef.path

            val sanitizedCorridor = guestTrip.corridor.trim().ifBlank { "Urban Corridor" }.take(140)
            val sanitizedPowertrain = PowertrainType.fromRaw(guestTrip.powertrain).apiValue
            val sanitizedHazards = linkedHazards.take(100)

            val tripData = buildMap<String, Any> {
                put("userId", uid)
                put("city", guestTrip.city.trim().ifBlank { "Unknown City" }.take(80))
                put("corridor", sanitizedCorridor)
                put("distanceKm", guestTrip.distanceKm.safeFiniteNonNegative(5000.0))
                put("vehicleClass", guestTrip.vehicleClass.trim().ifBlank { "Sedan" }.take(60))
                put("powertrain", sanitizedPowertrain)
                put("estimatedMassKg", guestTrip.estimatedMassKg.toInt().coerceIn(100, 40000))
                put("demoMode", guestTrip.demoMode)
                put("ecoDrivingScore", guestTrip.ecoDrivingScore.toInt().coerceIn(0, 100))
                put("roadQualityIndex", guestTrip.roadQualityIndex.toInt().coerceIn(0, 100))
                put("filteredFalsePositivesCount", guestTrip.filteredFalsePositivesCount.toInt().coerceIn(0, 10000))
                put("brakePm25Mg", guestTrip.brakePm25Mg.safeFiniteNonNegative())
                put("brakePm10Mg", guestTrip.brakePm10Mg.safeFiniteNonNegative())
                put("tirePm25Mg", guestTrip.tirePm25Mg.safeFiniteNonNegative())
                put("tirePm10Mg", guestTrip.tirePm10Mg.safeFiniteNonNegative())
                put("resuspendedDustPm10Mg", guestTrip.resuspendedDustPm10Mg.safeFiniteNonNegative())
                put("totalPmMg", guestTrip.totalPmMg.safeFiniteNonNegative())
                put("evVsIceComparisonNote", guestTrip.evVsIceComparisonNote.trim().ifBlank { "No comparison available." }.take(600))
                put("tripBrakeWearPercent", guestTrip.tripBrakeWearPercent.safeFiniteNonNegative(100.0))
                put("tripTireWearPercent", guestTrip.tripTireWearPercent.safeFiniteNonNegative(100.0))
                put("inspectionRequired", guestTrip.inspectionRequired)
                put("safeMaintenanceAdvisory", guestTrip.safeMaintenanceAdvisory.trim().ifBlank { "Schedule inspection at a certified service center." }.take(600))
                put("ecoSpeedRecommendations", guestTrip.ecoSpeedRecommendations.mapNotNull { it.trim().take(280).takeIf(String::isNotBlank) }.take(10))
                put("upcomingRoadHazardWarnings", guestTrip.upcomingRoadHazardWarnings.mapNotNull { it.trim().take(280).takeIf(String::isNotBlank) }.take(20))
                put("hotspotCount", sanitizedHazards.size)
                put("dissipatedKineticEnergyKj", guestTrip.dissipatedKineticEnergyKj.safeFiniteNonNegative())
                if (guestTrip.aqiCategory.isNotBlank() || guestTrip.aqiValue > 0L) {
                    put("aqiValue", guestTrip.aqiValue.toInt().coerceIn(0, 2000))
                    put("aqiCategory", guestTrip.aqiCategory.trim().ifBlank { "Moderate" }.take(80))
                    put("ambientPm25UgM3", guestTrip.ambientPm25UgM3.safeFiniteNonNegative())
                    put("aqiWeatherSummary", guestTrip.aqiWeatherSummary.trim().take(240))
                    put("aqiHealthImpactNote", guestTrip.aqiHealthImpactNote.trim().take(600))
                    put("aqiSourceAttribution", guestTrip.aqiSourceAttribution.trim().take(240))
                }
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

            val batch = activeDb.batch()
            batch.set(tripRef, tripData)

            sanitizedHazards.forEachIndexed { idx, h ->
                val hazardRef = activeDb.collection("users").document(uid).collection("hazards").document()
                val lat = if (h.lat.isFinite()) h.lat.coerceIn(-90.0, 90.0) else 0.0
                val lng = if (h.lng.isFinite()) h.lng.coerceIn(-180.0, 180.0) else 0.0
                val safePriority = normalizeRiskPriority(h.riskPriority)
                val hazardData = mapOf(
                    "userId" to uid,
                    "tripId" to tripRef.id,
                    "corridor" to sanitizedCorridor,
                    "hotspotId" to h.hotspotId.trim().ifBlank { "HS-${idx + 1}" }.take(64),
                    "lat" to lat,
                    "lng" to lng,
                    "locationLabel" to h.locationLabel.trim().ifBlank { "Road Segment" }.take(160),
                    "riskPriority" to safePriority,
                    "detectedDefectType" to h.detectedDefectType.trim().ifBlank { "Surface Defect" }.take(160),
                    "estimatedPm10SpikeMg" to h.estimatedPm10SpikeMg.safeFiniteNonNegative(),
                    "recommendedAuthorityAction" to h.recommendedAuthorityAction.trim().ifBlank { "Inspect road segment." }.take(400),
                    "jurisdictionAgency" to h.jurisdictionAgency.trim().ifBlank { "JDA / JMC" }.take(32),
                    "status" to HazardStatus.fromRaw(h.status).name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(hazardRef, hazardData)
            }

            batch.commit().await()
            Result.success(tripRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveQuickHazardReport(
        userId: String,
        hazard: MunicipalHazardRecord
    ): Result<String> {
        var docPath = "users/$userId/hazards"
        return try {
            val uid = requireAuthorizedUserId(userId)
            val activeDb = requireDb()
            val hazardRef = activeDb.collection("users").document(uid).collection("hazards").document()
            docPath = hazardRef.path
            val lat = if (hazard.lat.isFinite()) hazard.lat.coerceIn(-90.0, 90.0) else 0.0
            val lng = if (hazard.lng.isFinite()) hazard.lng.coerceIn(-180.0, 180.0) else 0.0
            val hazardData = mapOf(
                "userId" to uid,
                "tripId" to hazard.tripId.trim().ifBlank { "quick_report" }.take(64),
                "corridor" to hazard.corridor.trim().ifBlank { "Live Reported Corridor" }.take(140),
                "hotspotId" to hazard.hotspotId.trim().ifBlank { "USR-1001" }.take(64),
                "lat" to lat,
                "lng" to lng,
                "locationLabel" to hazard.locationLabel.trim().ifBlank { "Road Hazard" }.take(160),
                "riskPriority" to normalizeRiskPriority(hazard.riskPriority),
                "detectedDefectType" to hazard.detectedDefectType.trim().ifBlank { "Surface Defect" }.take(160),
                "estimatedPm10SpikeMg" to hazard.estimatedPm10SpikeMg.safeFiniteNonNegative(),
                "recommendedAuthorityAction" to hazard.recommendedAuthorityAction.trim().ifBlank { "Inspect road segment." }.take(400),
                "jurisdictionAgency" to hazard.jurisdictionAgency.trim().ifBlank { "JDA / JMC" }.take(32),
                "status" to HazardStatus.OPEN.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            hazardRef.set(hazardData).await()
            Result.success(hazardRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
