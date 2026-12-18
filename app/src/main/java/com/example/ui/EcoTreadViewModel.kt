package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.En237AiEngine
import com.example.data.firebase.TripRepository
import com.example.data.model.AccidentImpactAlert
import com.example.data.model.AppAssistantContext
import com.example.data.model.AssistantActionId
import com.example.data.model.AssistantMessage
import com.example.data.model.CumulativeWearSummary
import com.example.data.model.DriverHazardAdvisory
import com.example.data.model.EcoGamificationSummary
import com.example.data.model.EcoScoreCalculator
import com.example.data.model.En237AnalysisReport
import com.example.data.model.HazardProximityHelper
import com.example.data.model.HazardStatus
import com.example.data.model.IndianRoadConditionsCatalog
import com.example.data.model.IndianVehicleCatalog
import com.example.data.model.IndianVehicleSpec
import com.example.data.model.JaipurDemoPreset
import com.example.data.model.MunicipalHazardRecord
import com.example.data.model.PowertrainType
import com.example.data.model.QuickHazardPreset
import com.example.data.model.RouteSafetyAnalyzer
import com.example.data.model.RouteSafetyAssessment
import com.example.data.model.TelemetryEvent
import com.example.data.model.TripRecord
import com.example.data.model.TripTelemetryPayload
import com.example.data.model.UserProfileRecord
import com.example.data.model.VehicleProfile
import com.example.data.model.VehicleSegment
import com.example.data.model.WebRoadOverlayState
import com.example.data.model.decodeCustomVehiclesJson
import com.example.data.network.LiveRoadConditionRepository
import com.example.data.prefs.AppPreferencesStore
import com.example.data.prefs.HudAccentTheme
import com.example.data.prefs.ThemeMode
import com.example.data.sensor.DriveNotificationState
import com.example.data.sensor.DriveServiceBridge
import com.example.data.sensor.DriveServiceCommand
import com.example.data.sensor.DriveServiceController
import com.example.data.sensor.LiveTelemetryCollector
import com.example.data.sensor.LiveTelemetryState
import com.example.data.sensor.NoOpDriveServiceController
import com.example.data.sensor.TelemetrySamplePoint
import com.example.widget.EcoWidgetSnapshot
import com.example.widget.NoOpWidgetSyncController
import com.example.widget.WidgetSyncController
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
import kotlinx.coroutines.flow.flowOf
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

sealed interface ServerSyncState {
    data object Syncing : ServerSyncState
    data class CloudSynced(
        val userId: String,
        val profileSynced: Boolean,
        val tripsCount: Int,
        val pendingRetryCount: Int = 0
    ) : ServerSyncState
    data class LocalGuestOnly(val localTripsCount: Int = 0) : ServerSyncState
    data class CloudError(val message: String, val pendingRetryCount: Int = 0) : ServerSyncState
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
    val report: En237AnalysisReport,
    val events: List<TelemetryEvent> = emptyList()
)

class EcoTreadViewModel(
    private val repository: TripRepository,
    private val aiEngine: En237AiEngine,
    private val telemetryCollector: LiveTelemetryCollector,
    private val prefsStore: AppPreferencesStore,
    private val currentUserId: String,
    private val isGuestMode: Boolean,
    private var accountDisplayName: String = "Driver",
    private var accountEmail: String? = null,
    private var accountPhoneNumber: String? = null,
    initialVehicleId: String = "tata_nexon_petrol",
    initialThemeMode: ThemeMode = ThemeMode.DARK,
    initialAccentTheme: HudAccentTheme = HudAccentTheme.EMERALD_HUD,
    private val roadConditionRepository: LiveRoadConditionRepository = LiveRoadConditionRepository(),
    private val driveServiceController: DriveServiceController = NoOpDriveServiceController,
    private val widgetSyncController: WidgetSyncController = NoOpWidgetSyncController
) : ViewModel() {

    private val cloudRetryTrigger = MutableStateFlow(0)
    private var currentThemeMode: ThemeMode = initialThemeMode
    private var currentAccentTheme: HudAccentTheme = initialAccentTheme
    private var hasAppliedRemoteProfile = false
    private var lastHasLocationPermission = false
    private var crashGuardEnabled = true

    private val _activeAccidentAlert = MutableStateFlow<AccidentImpactAlert?>(null)
    val activeAccidentAlert: StateFlow<AccidentImpactAlert?> = _activeAccidentAlert.asStateFlow()

    private val _capturedBlackBoxTrace = MutableStateFlow<List<TelemetrySamplePoint>>(emptyList())
    val capturedBlackBoxTrace: StateFlow<List<TelemetrySamplePoint>> = _capturedBlackBoxTrace.asStateFlow()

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

    @OptIn(ExperimentalCoroutinesApi::class)
    private val userProfileCloudState: StateFlow<CloudFeedState<UserProfileRecord?>> =
        cloudRetryTrigger.flatMapLatest {
            if (isGuestMode) {
                flowOf(CloudFeedState.Success(null))
            } else {
                repository.observeUserProfile(currentUserId)
                    .map<UserProfileRecord?, CloudFeedState<UserProfileRecord?>> { CloudFeedState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing user profile", rootError)
                        emit(CloudFeedState.Error(rootError.message ?: "Unable to connect to user profile database."))
                    }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = CloudFeedState.Loading
        )

    val liveTelemetry: StateFlow<LiveTelemetryState> = telemetryCollector.state

    private val _vehicleProfile = MutableStateFlow(
        IndianVehicleCatalog.findById(initialVehicleId).toVehicleProfile()
    )
    val vehicleProfile: StateFlow<VehicleProfile> = _vehicleProfile.asStateFlow()

    private val _customVehicles = MutableStateFlow<List<IndianVehicleSpec>>(emptyList())
    val customVehicles: StateFlow<List<IndianVehicleSpec>> = _customVehicles.asStateFlow()

    private val _customLookupState = MutableStateFlow<CustomVehicleLookupState>(CustomVehicleLookupState.Idle)
    val customLookupState: StateFlow<CustomVehicleLookupState> = _customLookupState.asStateFlow()

    private val _analysisState = MutableStateFlow<AnalysisUiState>(AnalysisUiState.Idle)
    val analysisState: StateFlow<AnalysisUiState> = _analysisState.asStateFlow()

    private val _selectedReport = MutableStateFlow<ReportModalData?>(null)
    val selectedReport: StateFlow<ReportModalData?> = _selectedReport.asStateFlow()

    private val _assistantMessages = MutableStateFlow(
        listOf(initialAssistantGreeting(initialVehicleId))
    )
    val assistantMessages: StateFlow<List<AssistantMessage>> = _assistantMessages.asStateFlow()

    private val _assistantLoading = MutableStateFlow(false)
    val assistantLoading: StateFlow<Boolean> = _assistantLoading.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _lastSyncWriteError = MutableStateFlow<String?>(null)
    private val _isSyncingNow = MutableStateFlow(false)
    private val _pendingCloudUploads = MutableStateFlow<List<Pair<TripTelemetryPayload, En237AnalysisReport>>>(emptyList())

    val serverSyncState: StateFlow<ServerSyncState> =
        combine(
            tripsState,
            userProfileCloudState,
            _lastSyncWriteError,
            _isSyncingNow,
            prefsStore.guestTripsFlow
        ) { tripsFeed, profileFeed, writeError, syncingNow, queuedLocalTrips ->
            when {
                isGuestMode -> {
                    val guestTripsCount = (tripsFeed as? CloudFeedState.Success)?.data?.size ?: 0
                    ServerSyncState.LocalGuestOnly(localTripsCount = guestTripsCount)
                }
                syncingNow -> ServerSyncState.Syncing
                writeError != null -> ServerSyncState.CloudError(
                    message = writeError,
                    pendingRetryCount = queuedLocalTrips.size
                )
                profileFeed is CloudFeedState.Error -> ServerSyncState.CloudError(
                    message = profileFeed.message,
                    pendingRetryCount = queuedLocalTrips.size
                )
                tripsFeed is CloudFeedState.Error -> ServerSyncState.CloudError(
                    message = tripsFeed.message,
                    pendingRetryCount = queuedLocalTrips.size
                )
                tripsFeed is CloudFeedState.Loading || profileFeed is CloudFeedState.Loading ->
                    ServerSyncState.Syncing
                else -> {
                    val profile = (profileFeed as? CloudFeedState.Success)?.data
                    val tripsCount = (tripsFeed as? CloudFeedState.Success)?.data?.size ?: 0
                    ServerSyncState.CloudSynced(
                        userId = currentUserId,
                        profileSynced = profile != null,
                        tripsCount = tripsCount,
                        pendingRetryCount = queuedLocalTrips.size
                    )
                }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = if (isGuestMode) ServerSyncState.LocalGuestOnly(0) else ServerSyncState.Syncing
        )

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

    val ecoSummaryState: StateFlow<EcoGamificationSummary> =
        combine(tripsState, cumulativeWearState) { tripsFeed, wear ->
            val trips = (tripsFeed as? CloudFeedState.Success)?.data.orEmpty()
            EcoScoreCalculator.computeSummary(trips, wear)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = EcoGamificationSummary()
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

    val liveRouteSafetyState: StateFlow<RouteSafetyAssessment> =
        combine(hazardsState, webRoadOverlay) { hazardsFeed, overlay ->
            val hazards = (hazardsFeed as? CloudFeedState.Success)?.data.orEmpty()
            RouteSafetyAnalyzer.assessLiveCorridor(
                hazards = hazards,
                sharpTurns = overlay.sharpTurns,
                roadSegments = overlay.segments
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = RouteSafetyAnalyzer.assessLiveCorridor(
                hazards = emptyList(),
                sharpTurns = IndianRoadConditionsCatalog.sharpTurns,
                roadSegments = IndianRoadConditionsCatalog.segments
            )
        )

    init {
        if (!isGuestMode) {
            observeAndBootstrapCloudProfile()
            migratePendingGuestTrips()
        }
        observeDriveForegroundSync()
        observeDriveServiceCommands()
        observeWidgetSnapshotSync()
        observeCrashImpactEvents()
    }

    private fun observeCrashImpactEvents() {
        viewModelScope.launch {
            liveTelemetry.collect { telemetry ->
                val magnitude = telemetry.latestImpactMagnitudeMs2 ?: return@collect
                telemetryCollector.clearLatestImpact()
                if (telemetry.blackBoxHistory.isNotEmpty()) {
                    _capturedBlackBoxTrace.value = telemetry.blackBoxHistory
                }
                if (!crashGuardEnabled) return@collect
                _activeAccidentAlert.value = AccidentImpactAlert(
                    alertId = "sos_${telemetry.latestImpactTimestampMs}",
                    impactMagnitudeMs2 = magnitude,
                    impactGForce = magnitude / 9.81,
                    lat = telemetry.currentLat,
                    lng = telemetry.currentLng,
                    speedKmh = telemetry.speedKmh,
                    vehicleLabel = _vehicleProfile.value.vehicleClass,
                    timestampMs = telemetry.latestImpactTimestampMs,
                    isSimulatedTest = false
                )
            }
        }
    }

    fun updateCrashGuardEnabled(enabled: Boolean) {
        crashGuardEnabled = enabled
    }

    fun triggerManualSos(simulated: Boolean = false) {
        val telemetry = liveTelemetry.value
        if (telemetry.blackBoxHistory.isNotEmpty()) {
            _capturedBlackBoxTrace.value = telemetry.blackBoxHistory
        }
        val magnitude = if (simulated) 24.5 else 0.0
        _activeAccidentAlert.value = AccidentImpactAlert(
            alertId = "sos_${System.currentTimeMillis()}",
            impactMagnitudeMs2 = magnitude,
            impactGForce = if (simulated) 2.5 else 0.0,
            lat = telemetry.currentLat,
            lng = telemetry.currentLng,
            speedKmh = telemetry.speedKmh,
            vehicleLabel = _vehicleProfile.value.vehicleClass,
            timestampMs = System.currentTimeMillis(),
            isSimulatedTest = simulated
        )
    }

    fun dismissAccidentAlert() {
        _activeAccidentAlert.value = null
    }

    private fun observeWidgetSnapshotSync() {
        viewModelScope.launch {
            combine(_vehicleProfile, cumulativeWearState, ecoSummaryState) { profile, wear, eco ->
                EcoWidgetSnapshot(
                    vehicleLabel = profile.vehicleClass,
                    ecoScore = eco.currentEcoScore,
                    smoothStreak = eco.smoothStreakCount,
                    brakeWearPercent = wear.currentBrakeWearPercent,
                    tireWearPercent = wear.currentTireWearPercent,
                    savingsInr = eco.estimatedSavingsInr
                )
            }.collect { snapshot ->
                widgetSyncController.updateSnapshot(snapshot)
            }
        }
    }

    private fun observeDriveForegroundSync() {
        viewModelScope.launch {
            combine(liveTelemetry, _vehicleProfile, cumulativeWearState) { telemetry, profile, wear ->
                if (!telemetry.isRecording) {
                    DriveNotificationState(isActive = false)
                } else {
                    DriveNotificationState(
                        isActive = true,
                        isPaused = telemetry.isPaused,
                        isWalkAndStopMode = telemetry.isWalkAndStopMode,
                        vehicleLabel = profile.vehicleClass,
                        speedKmh = telemetry.speedKmh,
                        distanceKm = telemetry.distanceKm,
                        elapsedSeconds = telemetry.elapsedSeconds,
                        capturedEventsCount = telemetry.capturedEvents.size,
                        estimatedBrakeWearPercent = wear.currentBrakeWearPercent,
                        estimatedTireWearPercent = wear.currentTireWearPercent
                    )
                }
            }.collect { notificationState ->
                if (notificationState.isActive) {
                    driveServiceController.syncState(notificationState)
                } else {
                    driveServiceController.stop()
                }
            }
        }
    }

    private fun observeDriveServiceCommands() {
        viewModelScope.launch {
            DriveServiceBridge.commands.collect { command ->
                when (command) {
                    DriveServiceCommand.PauseResume -> pauseOrResumeLiveRecording(lastHasLocationPermission)
                    DriveServiceCommand.StopAndAnalyze -> stopAndAnalyzeLiveTrip()
                }
            }
        }
    }

    private fun observeAndBootstrapCloudProfile() {
        viewModelScope.launch {
            userProfileCloudState.collect { feed ->
                if (feed is CloudFeedState.Success) {
                    val remote = feed.data
                    if (remote == null) {
                        // First time on cloud for this user: write initial /users/{uid} record
                        if (!hasAppliedRemoteProfile) {
                            hasAppliedRemoteProfile = true
                            syncProfileToCloud(silent = true)
                        }
                    } else if (!hasAppliedRemoteProfile) {
                        hasAppliedRemoteProfile = true
                        applyRemoteUserProfile(remote)
                    }
                }
            }
        }
    }

    private suspend fun applyRemoteUserProfile(remote: UserProfileRecord) {
        val decodedCustoms = decodeCustomVehiclesJson(remote.customVehiclesJson)
        if (decodedCustoms.isNotEmpty()) {
            _customVehicles.value = (decodedCustoms + _customVehicles.value).distinctBy { it.id }.take(10)
        }
        val catalogMatch = (_customVehicles.value + IndianVehicleCatalog.vehicles)
            .firstOrNull { it.id == remote.selectedVehicleId }
        val updatedProfile = if (catalogMatch != null) {
            catalogMatch.toVehicleProfile(
                passengerCargoKg = remote.passengerCargoKg.toInt(),
                city = remote.city.ifBlank { "Jaipur, Rajasthan" },
                corridor = remote.corridor.ifBlank { "Live Urban Corridor" },
                priorBrakeWearPercent = remote.priorBrakeWearPercent,
                priorTireWearPercent = remote.priorTireWearPercent
            )
        } else {
            val pt = PowertrainType.fromRaw(remote.powertrain)
            val customSpec = IndianVehicleSpec(
                id = remote.selectedVehicleId.ifBlank { "custom_synced" },
                brand = remote.vehicleClass.substringBefore(" ").ifBlank { "Synced" },
                model = remote.vehicleClass.substringAfter(" ", remote.vehicleClass).ifBlank { "Vehicle" },
                variant = "Cloud Synced",
                segment = VehicleSegment.SEDAN,
                powertrain = pt,
                kerbWeightKg = remote.kerbWeightKg.toInt().coerceIn(75, 40000),
                engineOrBatterySpec = pt.displayLabel,
                powerOutput = "Cloud Calibrated",
                torqueNm = 160,
                tireSpec = "Standard Radial",
                regenNote = "Synced from Firebase user profile.",
                isCustomGrounded = true
            )
            customSpec.toVehicleProfile(
                passengerCargoKg = remote.passengerCargoKg.toInt(),
                city = remote.city.ifBlank { "Jaipur, Rajasthan" },
                corridor = remote.corridor.ifBlank { "Live Urban Corridor" },
                priorBrakeWearPercent = remote.priorBrakeWearPercent,
                priorTireWearPercent = remote.priorTireWearPercent
            )
        }
        _vehicleProfile.value = updatedProfile
        prefsStore.setSelectedVehicleId(updatedProfile.vehicleId)
        val remoteTheme = ThemeMode.fromRaw(remote.themeMode)
        val remoteAccent = HudAccentTheme.fromRaw(remote.accentTheme)
        currentThemeMode = remoteTheme
        currentAccentTheme = remoteAccent
        prefsStore.setThemeMode(remoteTheme)
        prefsStore.setAccentTheme(remoteAccent)
    }

    private fun migratePendingGuestTrips() {
        viewModelScope.launch {
            if (isGuestMode) return@launch
            try {
                val (guestTrips, guestHazards) = prefsStore.readGuestSnapshot()
                if (guestTrips.isEmpty()) return@launch

                _isSyncingNow.value = true
                val migratedIds = mutableSetOf<String>()
                var lastErr: String? = null
                for (trip in guestTrips) {
                    val linked = guestHazards.filter { it.tripId == trip.id }
                    val res = repository.migrateGuestTrip(currentUserId, trip, linked)
                    if (res.isSuccess) {
                        migratedIds += trip.id
                    } else {
                        lastErr = res.exceptionOrNull()?.localizedMessage ?: "Guest migration failed"
                    }
                }
                if (migratedIds.isNotEmpty()) {
                    prefsStore.removeMigratedGuestTrips(migratedIds)
                    _lastSyncWriteError.value = null
                    _snackbarMessage.value = "Synced ${migratedIds.size} offline trip(s) to cloud database."
                } else if (lastErr != null) {
                    _lastSyncWriteError.value = lastErr
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Guest trip migration failed", e)
            } finally {
                _isSyncingNow.value = false
            }
        }
    }

    fun updateAccountAndThemeMetadata(
        displayName: String,
        email: String?,
        phoneNumber: String?,
        themeMode: ThemeMode,
        accentTheme: HudAccentTheme
    ) {
        val changed = accountDisplayName != displayName ||
            accountEmail != email ||
            accountPhoneNumber != phoneNumber ||
            currentThemeMode != themeMode ||
            currentAccentTheme != accentTheme

        accountDisplayName = displayName
        accountEmail = email
        accountPhoneNumber = phoneNumber
        currentThemeMode = themeMode
        currentAccentTheme = accentTheme

        if (!isGuestMode && changed && hasAppliedRemoteProfile) {
            viewModelScope.launch { syncProfileToCloud(silent = true) }
        }
    }

    private suspend fun syncProfileToCloud(silent: Boolean): Boolean {
        if (isGuestMode) return false
        val res = repository.syncUserProfile(
            userId = currentUserId,
            displayName = accountDisplayName,
            email = accountEmail,
            phoneNumber = accountPhoneNumber,
            vehicleProfile = _vehicleProfile.value,
            customVehicles = _customVehicles.value,
            themeMode = currentThemeMode,
            accentTheme = currentAccentTheme
        )
        return if (res.isSuccess) {
            _lastSyncWriteError.value = null
            if (!silent) {
                _snackbarMessage.value = "Driver profile & garage synced to server."
            }
            true
        } else {
            val err = res.exceptionOrNull()?.localizedMessage ?: "Failed to save user profile to Firestore."
            _lastSyncWriteError.value = err
            if (!silent) {
                _snackbarMessage.value = "Database sync failed: $err"
            }
            false
        }
    }

    fun retryCloudSync() {
        cloudRetryTrigger.value += 1
        if (isGuestMode) return
        viewModelScope.launch {
            _isSyncingNow.value = true
            try {
                syncProfileToCloud(silent = true)
                val pending = _pendingCloudUploads.value
                if (pending.isNotEmpty()) {
                    val remaining = mutableListOf<Pair<TripTelemetryPayload, En237AnalysisReport>>()
                    var syncedCount = 0
                    for ((payload, report) in pending) {
                        val res = repository.saveAnalyzedTrip(currentUserId, payload, report)
                        if (res.isSuccess) {
                            syncedCount++
                        } else {
                            remaining += (payload to report)
                            _lastSyncWriteError.value = res.exceptionOrNull()?.localizedMessage ?: "Cloud save error"
                        }
                    }
                    _pendingCloudUploads.value = remaining
                    if (remaining.isEmpty()) {
                        _lastSyncWriteError.value = null
                    }
                    if (syncedCount > 0) {
                        _snackbarMessage.value = "Synced $syncedCount queued trip(s) to server."
                    }
                }
                migratePendingGuestTrips()
            } finally {
                _isSyncingNow.value = false
            }
        }
    }

    fun updateVehicleProfile(updated: VehicleProfile) {
        _vehicleProfile.value = updated
        if (!isGuestMode) {
            viewModelScope.launch {
                prefsStore.setSelectedVehicleId(updated.vehicleId)
                syncProfileToCloud(silent = false)
            }
        }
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
                if (!isGuestMode) {
                    syncProfileToCloud(silent = true)
                }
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
        lastHasLocationPermission = hasLocationPermission
        telemetryCollector.startRecording(hasLocationPermission, walkAndStopMode)
    }

    fun setForensicLivePreview(enabled: Boolean, hasLocationPermission: Boolean = lastHasLocationPermission) {
        lastHasLocationPermission = hasLocationPermission
        if (enabled) {
            telemetryCollector.startPreviewStreaming(hasLocationPermission)
        } else {
            telemetryCollector.stopPreviewStreaming()
        }
    }

    fun pauseOrResumeLiveRecording(hasLocationPermission: Boolean = lastHasLocationPermission) {
        lastHasLocationPermission = hasLocationPermission
        val current = telemetryCollector.state.value
        if (!current.isRecording) return
        if (current.isPaused) {
            telemetryCollector.resumeRecording(hasLocationPermission)
        } else {
            telemetryCollector.pauseRecording()
        }
    }

    fun stopAndAnalyzeLiveTrip() {
        driveServiceController.stop()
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
                    _snackbarMessage.value = "Guest Mode (local): ${report.municipalAuthorityRiskMatrix.size} ticket(s) saved on device."
                } else {
                    _isSyncingNow.value = true
                    val saveResult = repository.saveAnalyzedTrip(currentUserId, payload, report)
                    if (saveResult.isFailure) {
                        val saveErr = saveResult.exceptionOrNull()?.localizedMessage ?: "Cloud sync failed."
                        prefsStore.saveGuestTrip(payload, report)
                        _lastSyncWriteError.value = saveErr
                        _snackbarMessage.value = "Analyzed & persisted in offline queue — will auto-sync when online."
                    } else {
                        _lastSyncWriteError.value = null
                        syncProfileToCloud(silent = true)
                        _snackbarMessage.value = "Saved to server: Trip & ${report.municipalAuthorityRiskMatrix.size} hazard ticket(s)."
                    }
                    _isSyncingNow.value = false
                }

                _analysisState.value = AnalysisUiState.Idle
                _selectedReport.value = ReportModalData(
                    title = payload.corridor,
                    subtitle = payload.city,
                    vehicleLabel = "${payload.vehicleClass} • ${payload.powertrain.displayLabel} (${payload.estimatedMassKg} kg)",
                    distanceKm = payload.distanceKm,
                    demoMode = payload.demoMode,
                    report = report,
                    events = payload.telemetryEvents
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
                if (res.isSuccess) {
                    _lastSyncWriteError.value = null
                    _snackbarMessage.value = "${hazard.hotspotId} marked ${next.label}"
                } else {
                    val err = res.exceptionOrNull()?.localizedMessage ?: "Failed to update ticket status"
                    _lastSyncWriteError.value = err
                    _snackbarMessage.value = err
                }
            }
        }
    }

    fun reportQuickHazard(
        lat: Double,
        lng: Double,
        corridor: String,
        preset: QuickHazardPreset
    ) {
        val hazard = preset.toHazardRecord(
            userId = currentUserId,
            lat = lat,
            lng = lng,
            corridor = corridor
        )
        viewModelScope.launch {
            if (isGuestMode) {
                prefsStore.saveGuestHazard(hazard)
                _snackbarMessage.value = "Reported ${preset.shortLabel} (${hazard.hotspotId}) locally."
            } else {
                val res = repository.saveQuickHazardReport(currentUserId, hazard)
                if (res.isSuccess) {
                    _lastSyncWriteError.value = null
                    _snackbarMessage.value = "Reported ${preset.shortLabel} (${hazard.hotspotId}) to Risk Matrix."
                } else {
                    val err = res.exceptionOrNull()?.localizedMessage ?: "Failed to save hazard report."
                    _lastSyncWriteError.value = err
                    _snackbarMessage.value = err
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
                if (res.isSuccess) {
                    _lastSyncWriteError.value = null
                    _snackbarMessage.value = "Trip removed from cloud history"
                } else {
                    val err = res.exceptionOrNull()?.localizedMessage ?: "Failed to delete trip"
                    _lastSyncWriteError.value = err
                    _snackbarMessage.value = err
                }
            }
        }
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun sendAssistantQuery(question: String, currentRoute: String) {
        val clean = question.trim()
        if (clean.isBlank() || _assistantLoading.value) return
        val userMsg = AssistantMessage(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = clean
        )
        val historySnapshot = _assistantMessages.value
        _assistantMessages.value = historySnapshot + userMsg
        _assistantLoading.value = true

        viewModelScope.launch {
            try {
                val contextSnapshot = buildAssistantContext(currentRoute)
                val reply = aiEngine.askAppAssistant(
                    question = clean,
                    appContext = contextSnapshot,
                    recentHistory = historySnapshot
                )
                val botMsg = AssistantMessage(
                    id = "a_${System.currentTimeMillis()}",
                    isUser = false,
                    text = reply.text,
                    actions = reply.actions,
                    isCloudAi = reply.isCloudAi
                )
                _assistantMessages.value = _assistantMessages.value + botMsg
            } catch (e: CancellationException) {
                throw e
            } finally {
                _assistantLoading.value = false
            }
        }
    }

    fun clearAssistantChat() {
        _assistantMessages.value = listOf(initialAssistantGreeting(_vehicleProfile.value.vehicleId))
    }

    private fun buildAssistantContext(currentRoute: String): AppAssistantContext {
        val profile = _vehicleProfile.value
        val wear = cumulativeWearState.value
        val telemetry = liveTelemetry.value
        val trips = (tripsState.value as? CloudFeedState.Success)?.data.orEmpty()
        val hazards = (hazardsState.value as? CloudFeedState.Success)?.data.orEmpty()
        val openHazards = hazards.filter { HazardStatus.fromRaw(it.status) != HazardStatus.RESOLVED }
        val p1Count = openHazards.count { it.riskPriority.contains("P1") }
        val latestTrip = trips.firstOrNull()?.let {
            "${it.corridor} (Eco ${it.ecoDrivingScore}/100, Road ${it.roadQualityIndex}/100, ${String.format(java.util.Locale.US, "%.1f", it.totalPmMg)} mg PM)"
        }
        val overlay = _webRoadOverlay.value
        return AppAssistantContext(
            currentRoute = currentRoute,
            isGuestMode = isGuestMode,
            vehicleClass = profile.vehicleClass,
            powertrainLabel = profile.powertrain.displayLabel,
            estimatedMassKg = profile.estimatedMassKg,
            brakeWearPercent = wear.currentBrakeWearPercent,
            tireWearPercent = wear.currentTireWearPercent,
            inspectionAlertActive = wear.inspectionAlertActive,
            loggedTripsCount = trips.size,
            totalDissipatedEnergyKj = wear.totalDissipatedEnergyKj,
            isRecording = telemetry.isRecording,
            speedKmh = telemetry.speedKmh,
            capturedEventsCount = telemetry.capturedEvents.size,
            hasGpsFix = telemetry.hasGpsFix,
            openHazardsCount = openHazards.size,
            criticalP1Count = p1Count,
            topHazardLabel = openHazards.firstOrNull()?.locationLabel,
            latestTripSummary = latestTrip,
            weatherGripSummary = overlay.weatherGrip.gripCondition,
            sharpTurnsCount = overlay.sharpTurns.size
        )
    }

    private fun initialAssistantGreeting(vehicleId: String): AssistantMessage {
        val spec = IndianVehicleCatalog.findById(vehicleId)
        return AssistantMessage(
            id = "welcome_assistant",
            isUser = false,
            text = "Hi! I'm your EcoTread AI Guide. I can see your ${spec.brand} ${spec.model} setup, brake/tire wear, OpenStreetMap road overlays, and trip hazards. Ask me how any feature works or tap a quick prompt below!",
            actions = listOf(
                AssistantActionId.RUN_JAIPUR_DEMO,
                AssistantActionId.OPEN_LIVE_MAP,
                AssistantActionId.OPEN_GARAGE
            ),
            isCloudAi = true
        )
    }

    override fun onCleared() {
        super.onCleared()
        // Keep active background drive tracking & foreground notification alive if Activity rotates or closes while recording.
        if (!telemetryCollector.state.value.isRecording) {
            driveServiceController.stop()
            telemetryCollector.stopListeners()
        }
    }
}

