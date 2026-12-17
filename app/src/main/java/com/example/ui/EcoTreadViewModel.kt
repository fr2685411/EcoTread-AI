package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.En237AiEngine
import com.example.data.firebase.TripRepository
import com.example.data.model.CumulativeWearSummary
import com.example.data.model.DriverHazardAdvisory
import com.example.data.model.En237AnalysisReport
import com.example.data.model.HazardProximityHelper
import com.example.data.model.HazardStatus
import com.example.data.model.IndianRoadConditionsCatalog
import com.example.data.model.IndianVehicleSpec
import com.example.data.model.JaipurDemoPreset
import com.example.data.model.MunicipalHazardRecord
import com.example.data.model.TripRecord
import com.example.data.model.TripTelemetryPayload
import com.example.data.model.VehicleProfile
import com.example.data.model.WebRoadOverlayState
import com.example.data.network.LiveRoadConditionRepository
import com.example.data.prefs.AppPreferencesStore
import com.example.data.sensor.LiveTelemetryCollector
import com.example.data.sensor.LiveTelemetryState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "EcoTreadVM"
private const val STOP_TIMEOUT_MILLIS = 5000L

sealed interface CloudFeedState<out T> {
    data object Loading : CloudFeedState<Nothing>
    data class Success<T>(val data: T) : CloudFeedState<T>
    data class Error(val message: String) : CloudFeedState<Nothing>
}

sealed interface AnalysisUiState {
    data object Idle : AnalysisUiState
    data class Analyzing(val statusText: String, val payload: TripTelemetryPayload) : AnalysisUiState
    data class Error(val message: String, val lastPayload: TripTelemetryPayload) : AnalysisUiState
}

sealed interface CustomVehicleLookupState {
    data object Idle : CustomVehicleLookupState
    data object Loading : CustomVehicleLookupState
    data class Success(val spec: IndianVehicleSpec) : CustomVehicleLookupState
    data class Error(val message: String) : CustomVehicleLookupState
}

data class ReportModalData(
    val title: String,
    val subtitle: String,
    val vehicleLabel: String,
    val distanceKm: Double,
    val demoMode: Boolean,
    val report: En237AnalysisReport
)

class EcoTreadViewModel(
    private val repository: TripRepository,
    private val aiEngine: En237AiEngine,
    private val telemetryCollector: LiveTelemetryCollector,
    private val prefsStore: AppPreferencesStore,
    private val currentUserId: String,
    private val isGuestMode: Boolean,
    private val roadConditionRepository: LiveRoadConditionRepository = LiveRoadConditionRepository()
) : ViewModel() {

    private val cloudRetryTrigger = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val tripsState: StateFlow<CloudFeedState<List<TripRecord>>> =
        cloudRetryTrigger.flatMapLatest {
            (if (isGuestMode) {
                prefsStore.guestTripsFlow
            } else {
                repository.observeTrips(currentUserId)
            })
                .map<List<TripRecord>, CloudFeedState<List<TripRecord>>> { CloudFeedState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing trips", rootError)
                    emit(CloudFeedState.Error(rootError.message ?: "Failed to load saved trips."))
                }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = CloudFeedState.Loading
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val hazardsState: StateFlow<CloudFeedState<List<MunicipalHazardRecord>>> =
        cloudRetryTrigger.flatMapLatest {
            (if (isGuestMode) {
                prefsStore.guestHazardsFlow
            } else {
                repository.observeHazards(currentUserId)
            })
                .map<List<MunicipalHazardRecord>, CloudFeedState<List<MunicipalHazardRecord>>> {
                    CloudFeedState.Success(it)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing municipal hazards", rootError)
                    emit(CloudFeedState.Error(rootError.message ?: "Failed to load hazard tickets."))
                }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = CloudFeedState.Loading
        )

    val liveTelemetry: StateFlow<LiveTelemetryState> = telemetryCollector.state

    private val _vehicleProfile = MutableStateFlow(VehicleProfile())
    val vehicleProfile: StateFlow<VehicleProfile> = _vehicleProfile.asStateFlow()

    private val _customVehicles = MutableStateFlow<List<IndianVehicleSpec>>(emptyList())
    val customVehicles: StateFlow<List<IndianVehicleSpec>> = _customVehicles.asStateFlow()

    private val _customLookupState = MutableStateFlow<CustomVehicleLookupState>(CustomVehicleLookupState.Idle)
    val customLookupState: StateFlow<CustomVehicleLookupState> = _customLookupState.asStateFlow()

    private val _analysisState = MutableStateFlow<AnalysisUiState>(AnalysisUiState.Idle)
    val analysisState: StateFlow<AnalysisUiState> = _analysisState.asStateFlow()

    private val _selectedReport = MutableStateFlow<ReportModalData?>(null)
    val selectedReport: StateFlow<ReportModalData?> = _selectedReport.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _webRoadOverlay = MutableStateFlow(
        WebRoadOverlayState(
            segments = IndianRoadConditionsCatalog.segments,
            sharpTurns = IndianRoadConditionsCatalog.sharpTurns
        )
    )
    val webRoadOverlay: StateFlow<WebRoadOverlayState> = _webRoadOverlay.asStateFlow()

    val cumulativeWearState: StateFlow<CumulativeWearSummary> =
        combine(_vehicleProfile, tripsState) { profile, tripsFeed ->
            val trips = (tripsFeed as? CloudFeedState.Success)?.data.orEmpty()
            CumulativeWearSummary(
                baselineBrakeWearPercent = profile.previousCumulativeBrakeWearPercent,
                baselineTireWearPercent = profile.previousCumulativeTireWearPercent,
                loggedTripsCount = trips.size,
                addedBrakeWearPercent = trips.sumOf { it.tripBrakeWearPercent.coerceAtLeast(0.0) },
                addedTireWearPercent = trips.sumOf { it.tripTireWearPercent.coerceAtLeast(0.0) },
                totalDissipatedEnergyKj = trips.sumOf { it.dissipatedKineticEnergyKj.coerceAtLeast(0.0) }
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = CumulativeWearSummary()
        )

    val approachingHazardAdvisory: StateFlow<DriverHazardAdvisory?> =
        combine(liveTelemetry, hazardsState, webRoadOverlay) { telemetry, hazardsFeed, overlay ->
            val hazards = (hazardsFeed as? CloudFeedState.Success)?.data.orEmpty()
            HazardProximityHelper.findClosestAdvisory(
                currentLat = telemetry.currentLat,
                currentLng = telemetry.currentLng,
                hazards = hazards,
                sharpTurns = overlay.sharpTurns,
                maxRangeKm = 8.0
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    fun retryCloudSync() {
        cloudRetryTrigger.value += 1
    }

    fun updateVehicleProfile(updated: VehicleProfile) {
        _vehicleProfile.value = updated
    }

    fun lookupCustomVehicle(query: String) {
        val clean = query.trim()
        if (clean.length < 2) {
            _customLookupState.value = CustomVehicleLookupState.Error("Enter at least 2 characters (e.g., Mahindra XEV 9e or Triumph Speed 400).")
            return
        }
        viewModelScope.launch {
            _customLookupState.value = CustomVehicleLookupState.Loading
            try {
                val spec = aiEngine.lookupCustomVehicleWithSearch(clean)
                _customVehicles.value = (listOf(spec) + _customVehicles.value.filterNot { it.id == spec.id }).take(10)
                _customLookupState.value = CustomVehicleLookupState.Success(spec)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Custom vehicle lookup failed", e)
                _customLookupState.value = CustomVehicleLookupState.Error(
                    e.localizedMessage ?: "Unable to fetch grounded specs. Check connection and retry."
                )
            }
        }
    }

    fun clearCustomLookupState() {
        _customLookupState.value = CustomVehicleLookupState.Idle
    }

    fun refreshLiveLocation(hasLocationPermission: Boolean) {
        telemetryCollector.refreshLiveLocation(hasLocationPermission)
    }

    fun refreshWebRoadOverlay(lat: Double, lng: Double) {
        if (_webRoadOverlay.value.isLoading) return
        viewModelScope.launch {
            _webRoadOverlay.value = _webRoadOverlay.value.copy(isLoading = true, errorNote = null)
            val result = roadConditionRepository.fetchLiveRoadAndTrafficOverlay(lat, lng)
            _webRoadOverlay.value = result
        }
    }

    fun startLiveRecording(hasLocationPermission: Boolean, walkAndStopMode: Boolean = false) {
        telemetryCollector.startRecording(hasLocationPermission, walkAndStopMode)
    }

    fun stopAndAnalyzeLiveTrip() {
        val wearSnapshot = cumulativeWearState.value
        val calibratedProfile = _vehicleProfile.value.copy(
            previousCumulativeBrakeWearPercent = wearSnapshot.currentBrakeWearPercent,
            previousCumulativeTireWearPercent = wearSnapshot.currentTireWearPercent
        )
        val payload = telemetryCollector.stopRecordingAndBuildPayload(calibratedProfile) ?: return
        analyzePayload(payload)
    }

    fun runJaipurDemo() {
        if (_analysisState.value is AnalysisUiState.Analyzing) return
        val wearSnapshot = cumulativeWearState.value
        val calibratedProfile = _vehicleProfile.value.copy(
            previousCumulativeBrakeWearPercent = wearSnapshot.currentBrakeWearPercent,
            previousCumulativeTireWearPercent = wearSnapshot.currentTireWearPercent
        )
        val payload = JaipurDemoPreset.create(calibratedProfile)
        analyzePayload(payload)
    }

    fun retryLastAnalysis() {
        val errState = _analysisState.value as? AnalysisUiState.Error ?: return
        analyzePayload(errState.lastPayload)
    }

    fun dismissAnalysisError() {
        if (_analysisState.value is AnalysisUiState.Error) {
            _analysisState.value = AnalysisUiState.Idle
        }
    }

    private fun analyzePayload(payload: TripTelemetryPayload) {
        viewModelScope.launch {
            _analysisState.value = AnalysisUiState.Analyzing(
                statusText = "Preparing 3-axis telemetry for Gemini AI...",
                payload = payload
            )
            try {
                val report = aiEngine.analyzeTrip(payload) { status ->
                    _analysisState.value = AnalysisUiState.Analyzing(
                        statusText = status,
                        payload = payload
                    )
                }

                if (isGuestMode) {
                    prefsStore.saveGuestTrip(payload, report)
                    _snackbarMessage.value = "Guest Mode: ${report.municipalAuthorityRiskMatrix.size} ticket(s) saved locally on-device."
                } else {
                    val saveResult = repository.saveAnalyzedTrip(currentUserId, payload, report)
                    if (saveResult.isFailure) {
                        val saveErr = saveResult.exceptionOrNull()?.localizedMessage ?: "Cloud sync failed."
                        _snackbarMessage.value = "Analyzed locally, cloud save failed: $saveErr"
                    } else {
                        _snackbarMessage.value = "Trip & ${report.municipalAuthorityRiskMatrix.size} hazard ticket(s) synced to cloud."
                    }
                }

                _analysisState.value = AnalysisUiState.Idle
                _selectedReport.value = ReportModalData(
                    title = payload.corridor,
                    subtitle = payload.city,
                    vehicleLabel = "${payload.vehicleClass} • ${payload.powertrain.displayLabel} (${payload.estimatedMassKg} kg)",
                    distanceKm = payload.distanceKm,
                    demoMode = payload.demoMode,
                    report = report
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI analysis timed out", e)
                _analysisState.value = AnalysisUiState.Error(
                    message = "Gemini analysis timed out. Check connectivity and tap Retry.",
                    lastPayload = payload
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI analysis failed", e)
                _analysisState.value = AnalysisUiState.Error(
                    message = e.localizedMessage ?: "Unable to complete EN2-37 AI analysis.",
                    lastPayload = payload
                )
            }
        }
    }

    fun openSavedTripReport(trip: TripRecord, allHazards: List<MunicipalHazardRecord>) {
        val matchingHazards = allHazards.filter { it.tripId == trip.id }
        _selectedReport.value = ReportModalData(
            title = trip.corridor,
            subtitle = trip.city,
            vehicleLabel = "${trip.vehicleClass} • ${trip.powertrain} (${trip.estimatedMassKg} kg)",
            distanceKm = trip.distanceKm,
            demoMode = trip.demoMode,
            report = trip.toAnalysisReport(matchingHazards)
        )
    }

    fun closeReportModal() {
        _selectedReport.value = null
    }

    fun advanceHazardStatus(hazard: MunicipalHazardRecord) {
        val current = HazardStatus.fromRaw(hazard.status)
        val next = when (current) {
            HazardStatus.OPEN -> HazardStatus.DISPATCHED
            HazardStatus.DISPATCHED -> HazardStatus.RESOLVED
            HazardStatus.RESOLVED -> return
        }
        viewModelScope.launch {
            if (isGuestMode) {
                prefsStore.updateGuestHazardStatus(hazard.id, next)
                _snackbarMessage.value = "${hazard.hotspotId} marked ${next.label} (local)"
            } else {
                val res = repository.updateHazardStatus(currentUserId, hazard.id, next)
                _snackbarMessage.value = if (res.isSuccess) {
                    "${hazard.hotspotId} marked ${next.label}"
                } else {
                    res.exceptionOrNull()?.localizedMessage ?: "Failed to update ticket status"
                }
            }
        }
    }

    fun deleteTrip(tripId: String) {
        viewModelScope.launch {
            if (isGuestMode) {
                prefsStore.deleteGuestTrip(tripId)
                _snackbarMessage.value = "Trip removed from local guest storage"
            } else {
                val res = repository.deleteTrip(currentUserId, tripId)
                _snackbarMessage.value = if (res.isSuccess) {
                    "Trip removed from cloud history"
                } else {
                    res.exceptionOrNull()?.localizedMessage ?: "Failed to delete trip"
                }
            }
        }
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    override fun onCleared() {
        super.onCleared()
        telemetryCollector.stopListeners()
    }
}
