package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.En237AnalysisReport
import com.example.data.model.HazardStatus
import com.example.data.model.MunicipalHazardRecord
import com.example.data.model.TripRecord
import com.example.data.model.TripTelemetryPayload
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class TripRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireAuthorizedUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user operation." }
        return uid
    }

    fun observeTrips(userId: String): Flow<List<TripRecord>> =
        db.collection("users").document(userId).collection("trips")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    TripRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }

    fun observeHazards(userId: String): Flow<List<MunicipalHazardRecord>> =
        db.collection("users").document(userId).collection("hazards")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    MunicipalHazardRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }

    suspend fun saveAnalyzedTrip(
        userId: String,
        payload: TripTelemetryPayload,
        report: En237AnalysisReport
    ): Result<String> {
        var docPath = "users/$userId/trips"
        return try {
            val uid = requireAuthorizedUserId(userId)
            val tripRef = db.collection("users").document(uid).collection("trips").document()
            docPath = tripRef.path

            val sanitizedCity = payload.city.trim().ifBlank { "Unknown City" }.take(80)
            val sanitizedCorridor = payload.corridor.trim().ifBlank { "Urban Corridor" }.take(140)
            val sanitizedVehicleClass = payload.vehicleClass.trim().ifBlank { "Sedan" }.take(60)
            val sanitizedMassKg = payload.estimatedMassKg.coerceIn(400, 40000)
            val sanitizedDistanceKm = payload.distanceKm.coerceIn(0.0, 5000.0)
            val sanitizedEcoTips = report.driverCoachAndHazardAlerts.ecoSpeedRecommendations.take(10)
            val sanitizedWarnings = report.driverCoachAndHazardAlerts.upcomingRoadHazardWarnings.take(20)
            val tickets = report.municipalAuthorityRiskMatrix.take(100)

            val tripData = mapOf(
                "userId" to uid,
                "city" to sanitizedCity,
                "corridor" to sanitizedCorridor,
                "distanceKm" to sanitizedDistanceKm,
                "vehicleClass" to sanitizedVehicleClass,
                "powertrain" to payload.powertrain.apiValue,
                "estimatedMassKg" to sanitizedMassKg,
                "demoMode" to payload.demoMode,
                "ecoDrivingScore" to report.tripSummary.ecoDrivingScore.coerceIn(0, 100),
                "roadQualityIndex" to report.tripSummary.roadQualityIndex.coerceIn(0, 100),
                "filteredFalsePositivesCount" to report.tripSummary.filteredFalsePositivesCount.coerceIn(0, 10000),
                "brakePm25Mg" to report.nonExhaustEmissionsMg.brakePm25Mg.coerceAtLeast(0.0),
                "brakePm10Mg" to report.nonExhaustEmissionsMg.brakePm10Mg.coerceAtLeast(0.0),
                "tirePm25Mg" to report.nonExhaustEmissionsMg.tirePm25Mg.coerceAtLeast(0.0),
                "tirePm10Mg" to report.nonExhaustEmissionsMg.tirePm10Mg.coerceAtLeast(0.0),
                "resuspendedDustPm10Mg" to report.nonExhaustEmissionsMg.resuspendedDustPm10Mg.coerceAtLeast(0.0),
                "totalPmMg" to report.nonExhaustEmissionsMg.totalPmMg.coerceAtLeast(0.0),
                "evVsIceComparisonNote" to report.nonExhaustEmissionsMg.evVsIceComparisonNote.ifBlank { "No comparison available." }.take(600),
                "tripBrakeWearPercent" to report.vehicleWearAndMaintenance.tripBrakeWearPercent.coerceIn(0.0, 100.0),
                "tripTireWearPercent" to report.vehicleWearAndMaintenance.tripTireWearPercent.coerceIn(0.0, 100.0),
                "inspectionRequired" to report.vehicleWearAndMaintenance.inspectionRequired,
                "safeMaintenanceAdvisory" to report.vehicleWearAndMaintenance.safeMaintenanceAdvisory.ifBlank { "Schedule inspection at a certified service center." }.take(600),
                "ecoSpeedRecommendations" to sanitizedEcoTips,
                "upcomingRoadHazardWarnings" to sanitizedWarnings,
                "hotspotCount" to tickets.size,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(tripRef, tripData)

            tickets.forEach { ticket ->
                val hazardRef = db.collection("users").document(uid).collection("hazards").document()
                val hazardData = mapOf(
                    "userId" to uid,
                    "tripId" to tripRef.id,
                    "corridor" to sanitizedCorridor,
                    "hotspotId" to ticket.hotspotId.ifBlank { "HS-1" }.take(64),
                    "lat" to ticket.lat.coerceIn(-90.0, 90.0),
                    "lng" to ticket.lng.coerceIn(-180.0, 180.0),
                    "locationLabel" to ticket.locationLabel.ifBlank { "Road Segment" }.take(160),
                    "riskPriority" to ticket.riskPriority,
                    "detectedDefectType" to ticket.detectedDefectType.ifBlank { "Surface Defect" }.take(160),
                    "estimatedPm10SpikeMg" to ticket.estimatedPm10SpikeMg.coerceAtLeast(0.0),
                    "recommendedAuthorityAction" to ticket.recommendedAuthorityAction.ifBlank { "Inspect road segment." }.take(400),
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
            val docRef = db.collection("users").document(uid).collection("hazards").document(hazardId)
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
            val docRef = db.collection("users").document(uid).collection("trips").document(tripId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
