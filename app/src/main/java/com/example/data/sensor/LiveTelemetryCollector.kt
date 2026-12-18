package com.example.data.sensor

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.os.Looper
import com.example.data.model.CrashGuardDetector
import com.example.data.model.TelemetryEvent
import com.example.data.model.TripTelemetryPayload
import com.example.data.model.VehicleProfile
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

data class GeoPoint(
    val lat: Double,
    val lng: Double
)

data class TelemetrySamplePoint(
    val xMs2: Float,
    val yMs2: Float,
    val zMs2: Float,
    val timestampMs: Long,
    val speedKmh: Float = 0f
)

data class LiveTelemetryState(
    val isRecording: Boolean = false,
    val isPaused: Boolean = false,
    val isWalkAndStopMode: Boolean = false,
    val lateralXMs2: Double = 0.0,
    val longitudinalYMs2: Double = 0.0,
    val verticalZMs2: Double = 0.0,
    val speedKmh: Double = 0.0,
    val bearingDeg: Float = 0f,
    val currentLat: Double = 26.9124,
    val currentLng: Double = 75.7873,
    val hasGpsFix: Boolean = false,
    val distanceKm: Double = 0.0,
    val elapsedSeconds: Long = 0L,
    val filteredParkedShakesCount: Int = 0,
    val capturedEvents: List<TelemetryEvent> = emptyList(),
    val routeTrack: List<GeoPoint> = emptyList(),
    val waveformHistory: List<TelemetrySamplePoint> = emptyList(),
    val blackBoxHistory: List<TelemetrySamplePoint> = emptyList(),
    val sensorSourceLabel: String = "Standby",
    val peakShockZMs2: Double = 0.0,
    val peakBrakingYMs2: Double = 0.0,
    val latestImpactMagnitudeMs2: Double? = null,
    val latestImpactTimestampMs: Long = 0L
)

class LiveTelemetryCollector(context: Context) {

    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val fusedLocationClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(appContext)

    private val _state = MutableStateFlow(LiveTelemetryState())
    val state: StateFlow<LiveTelemetryState> = _state.asStateFlow()

    private var activeAccelSensor: Sensor? = null
    private var usingRawAccelerometer = false
    private val gravity = FloatArray(3)
    private var gravityInitialized = false

    private var recordingStartMs = 0L
    private var accumulatedElapsedMs = 0L
    private var lastEventCaptureMs = 0L
    private var lastWaveSampleMs = 0L
    private var lastNoiseCountMs = 0L
    private var lastCrashTriggerMs = 0L
    private var previousSpeedKmh = 0.0
    private var lastLocation: Location? = null
    private var eventCounter = 0

    private val sensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            if (_state.value.isPaused) return
            val rawX: Double
            val rawY: Double
            val rawZ: Double

            if (usingRawAccelerometer) {
                val alpha = 0.8f
                if (!gravityInitialized) {
                    gravity[0] = event.values[0]
                    gravity[1] = event.values[1]
                    gravity[2] = event.values[2]
                    gravityInitialized = true
                } else {
                    gravity[0] = alpha * gravity[0] + (1 - alpha) * event.values[0]
                    gravity[1] = alpha * gravity[1] + (1 - alpha) * event.values[1]
                    gravity[2] = alpha * gravity[2] + (1 - alpha) * event.values[2]
                }
                rawX = (event.values[0] - gravity[0]).toDouble()
                rawY = (event.values[1] - gravity[1]).toDouble()
                rawZ = (event.values[2] - gravity[2]).toDouble()
            } else {
                rawX = event.values[0].toDouble()
                rawY = event.values[1].toDouble()
                rawZ = event.values[2].toDouble()
            }

            val x = round2(rawX)
            val y = round2(rawY)
            val z = round2(rawZ)
            val nowMs = System.currentTimeMillis()
            val elapsedSec = if (recordingStartMs > 0L) {
                (accumulatedElapsedMs + (nowMs - recordingStartMs)) / 1000L
            } else {
                accumulatedElapsedMs / 1000L
            }

            val appendWavePoint = nowMs - lastWaveSampleMs >= 120L
            if (appendWavePoint) {
                lastWaveSampleMs = nowMs
            }

            _state.update { current ->
                val rawMagnitudeSpike = abs(y) >= 1.8 || abs(x) >= 1.8 || abs(z) >= 2.2
                val isParkedFalsePositive = current.isRecording &&
                    !current.isWalkAndStopMode &&
                    current.hasGpsFix &&
                    current.speedKmh < 1.5 &&
                    rawMagnitudeSpike

                val noiseCount = if (isParkedFalsePositive && (nowMs - lastNoiseCountMs >= 1500L)) {
                    lastNoiseCountMs = nowMs
                    current.filteredParkedShakesCount + 1
                } else {
                    current.filteredParkedShakesCount
                }

                val isSignificant = if (current.isWalkAndStopMode) {
                    abs(y) >= 1.1 || abs(x) >= 1.2 || abs(z) >= 1.6
                } else {
                    !isParkedFalsePositive && (abs(y) >= 2.0 || abs(x) >= 1.8 || abs(z) >= 2.5)
                }

                val periodicIntervalMs = if (current.isWalkAndStopMode) 4500L else 10_000L
                val minCooldownMs = if (current.isWalkAndStopMode) 1400L else 1800L
                val canCapture = current.isRecording &&
                    !isParkedFalsePositive &&
                    (nowMs - lastEventCaptureMs >= minCooldownMs) &&
                    (isSignificant || (nowMs - lastEventCaptureMs >= periodicIntervalMs && current.capturedEvents.size < 16))

                var nextLat = current.currentLat
                var nextLng = current.currentLng
                var nextSpeed = current.speedKmh
                var nextDistance = current.distanceKm
                var nextTrack = current.routeTrack

                val updatedEvents = if (canCapture && current.capturedEvents.size < 25) {
                    lastEventCaptureMs = nowMs
                    eventCounter += 1

                    if (current.isWalkAndStopMode) {
                        val baseCruise = if (eventCounter % 2 == 0) 46.0 else 38.0
                        val endSpeed = if (abs(y) >= 1.4 || abs(z) >= 2.0) 8.0 else 16.0
                        val scaledY = if (abs(y) < 1.2) -3.1 else round2(-max(2.4, abs(y) * 1.6))
                        val scaledZ = round2(max(abs(z) * 1.8, if (eventCounter % 3 == 0) 4.8 else 2.2))
                        nextLat = round4(current.currentLat + 0.0012)
                        nextLng = round4(current.currentLng + 0.0009)
                        nextSpeed = endSpeed
                        nextDistance = round2(current.distanceKm + 0.24)
                        nextTrack = (current.routeTrack + GeoPoint(nextLat, nextLng)).takeLast(500)
                        val areaLabel = "Walk & Stop Sector #$eventCounter (Venue Sim)"
                        val newEvent = TelemetryEvent(
                            eventId = "WALK-${eventCounter.toString().padStart(2, '0')}",
                            lat = nextLat,
                            lng = nextLng,
                            areaHint = areaLabel,
                            speedBeforeKmh = baseCruise,
                            speedAfterKmh = endSpeed,
                            longitudinalYMs2 = scaledY,
                            lateralXMs2 = x,
                            verticalZMs2 = scaledZ
                        )
                        previousSpeedKmh = endSpeed
                        current.capturedEvents + newEvent
                    } else {
                        val areaLabel = if (current.hasGpsFix) {
                            "Live GPS (${formatCoord(current.currentLat)}, ${formatCoord(current.currentLng)})"
                        } else {
                            "Live Sensor Window #$eventCounter"
                        }
                        val newEvent = TelemetryEvent(
                            eventId = "LIVE-${eventCounter.toString().padStart(2, '0')}",
                            lat = round4(current.currentLat),
                            lng = round4(current.currentLng),
                            areaHint = areaLabel,
                            speedBeforeKmh = round1(max(previousSpeedKmh, current.speedKmh)),
                            speedAfterKmh = round1(current.speedKmh),
                            longitudinalYMs2 = y,
                            lateralXMs2 = x,
                            verticalZMs2 = abs(z)
                        )
                        previousSpeedKmh = current.speedKmh
                        current.capturedEvents + newEvent
                    }
                } else {
                    current.capturedEvents
                }

                val newSample = if (appendWavePoint) {
                    TelemetrySamplePoint(
                        xMs2 = x.toFloat(),
                        yMs2 = y.toFloat(),
                        zMs2 = z.toFloat(),
                        timestampMs = nowMs,
                        speedKmh = nextSpeed.toFloat()
                    )
                } else null

                val updatedWave = if (newSample != null) {
                    (current.waveformHistory + newSample).takeLast(44)
                } else {
                    current.waveformHistory
                }

                val updatedBlackBox = if (newSample != null) {
                    (current.blackBoxHistory + newSample).takeLast(80)
                } else {
                    current.blackBoxHistory
                }

                current.copy(
                    lateralXMs2 = x,
                    longitudinalYMs2 = y,
                    verticalZMs2 = z,
                    speedKmh = nextSpeed,
                    currentLat = nextLat,
                    currentLng = nextLng,
                    distanceKm = nextDistance,
                    routeTrack = nextTrack,
                    elapsedSeconds = elapsedSec,
                    filteredParkedShakesCount = noiseCount,
                    capturedEvents = updatedEvents,
                    waveformHistory = updatedWave,
                    blackBoxHistory = updatedBlackBox,
                    peakShockZMs2 = max(current.peakShockZMs2, abs(z)),
                    peakBrakingYMs2 = if (y < current.peakBrakingYMs2) y else current.peakBrakingYMs2,
                    latestImpactMagnitudeMs2 = run {
                        val impact = if (current.isRecording && !current.isPaused && (nowMs - lastCrashTriggerMs >= 12_000L)) {
                            CrashGuardDetector.evaluateImpact(
                                isArmed = true,
                                xMs2 = x,
                                yMs2 = y,
                                zMs2 = z,
                                speedKmh = nextSpeed,
                                hasGpsFix = current.hasGpsFix
                            )
                        } else {
                            null
                        }
                        if (impact != null) {
                            lastCrashTriggerMs = nowMs
                            impact
                        } else {
                            current.latestImpactMagnitudeMs2
                        }
                    },
                    latestImpactTimestampMs = if (lastCrashTriggerMs == nowMs) nowMs else current.latestImpactTimestampMs
                )
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val loc = result.lastLocation ?: return
            if (_state.value.isWalkAndStopMode || _state.value.isPaused) return
            val speedKmh = if (loc.hasSpeed()) loc.speed * 3.6 else 0.0
            val addedKm = lastLocation?.let { prev ->
                val meters = prev.distanceTo(loc).toDouble()
                if (meters in 1.0..1000.0) meters / 1000.0 else 0.0
            } ?: 0.0
            lastLocation = loc

            _state.update { current ->
                previousSpeedKmh = current.speedKmh
                val newPoint = GeoPoint(loc.latitude, loc.longitude)
                val updatedTrack = if (current.isRecording) {
                    val lastPt = current.routeTrack.lastOrNull()
                    if (lastPt == null || abs(lastPt.lat - newPoint.lat) > 0.00003 || abs(lastPt.lng - newPoint.lng) > 0.00003) {
                        (current.routeTrack + newPoint).takeLast(500)
                    } else {
                        current.routeTrack
                    }
                } else {
                    current.routeTrack
                }
                current.copy(
                    speedKmh = round1(speedKmh),
                    bearingDeg = if (loc.hasBearing()) loc.bearing else current.bearingDeg,
                    currentLat = loc.latitude,
                    currentLng = loc.longitude,
                    hasGpsFix = true,
                    distanceKm = round2(current.distanceKm + addedKm),
                    routeTrack = updatedTrack
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshLiveLocation(hasLocationPermission: Boolean) {
        if (!hasLocationPermission) return
        try {
            fusedLocationClient.lastLocation.addOnSuccessListener { loc ->
                if (loc != null) {
                    _state.update { current ->
                        current.copy(
                            currentLat = loc.latitude,
                            currentLng = loc.longitude,
                            hasGpsFix = true
                        )
                    }
                }
            }
            fusedLocationClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
                .addOnSuccessListener { loc ->
                    if (loc != null) {
                        _state.update { current ->
                            current.copy(
                                currentLat = loc.latitude,
                                currentLng = loc.longitude,
                                hasGpsFix = true,
                                speedKmh = if (loc.hasSpeed()) round1(loc.speed * 3.6) else current.speedKmh
                            )
                        }
                    }
                }
        } catch (_: SecurityException) {
            // Permission revoked mid-flight; ignore cleanly.
        }
    }

    @SuppressLint("MissingPermission")
    fun startRecording(hasLocationPermission: Boolean, walkAndStopMode: Boolean = false) {
        if (_state.value.isRecording) return

        val linearSensor = sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
        val fallbackSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        activeAccelSensor = linearSensor ?: fallbackSensor
        usingRawAccelerometer = (linearSensor == null && fallbackSensor != null)
        gravityInitialized = false
        recordingStartMs = System.currentTimeMillis()
        accumulatedElapsedMs = 0L
        lastEventCaptureMs = 0L
        lastWaveSampleMs = 0L
        lastNoiseCountMs = 0L
        previousSpeedKmh = if (walkAndStopMode) 36.0 else 0.0
        lastLocation = null
        eventCounter = 0

        val sensorDesc = buildActiveSensorLabel(
            walkAndStopMode = walkAndStopMode,
            hasLinear = linearSensor != null,
            hasFallback = fallbackSensor != null,
            hasLocationPermission = hasLocationPermission
        )

        val initialLat = _state.value.currentLat
        val initialLng = _state.value.currentLng
        val hadFix = _state.value.hasGpsFix

        _state.value = LiveTelemetryState(
            isRecording = true,
            isPaused = false,
            isWalkAndStopMode = walkAndStopMode,
            speedKmh = if (walkAndStopMode) 36.0 else 0.0,
            currentLat = initialLat,
            currentLng = initialLng,
            hasGpsFix = hadFix,
            routeTrack = if (hadFix || walkAndStopMode) listOf(GeoPoint(initialLat, initialLng)) else emptyList(),
            sensorSourceLabel = sensorDesc
        )

        registerActiveListeners(hasLocationPermission, walkAndStopMode)
    }

    /**
     * Pauses sensor and GPS updates while preserving the active trip buffer and elapsed duration.
     */
    fun pauseRecording() {
        val current = _state.value
        if (!current.isRecording || current.isPaused) return
        if (recordingStartMs > 0L) {
            accumulatedElapsedMs += max(0L, System.currentTimeMillis() - recordingStartMs)
            recordingStartMs = 0L
        }
        sensorManager.unregisterListener(sensorListener)
        fusedLocationClient.removeLocationUpdates(locationCallback)
        _state.update {
            it.copy(
                isPaused = true,
                elapsedSeconds = accumulatedElapsedMs / 1000L,
                sensorSourceLabel = "Paused (Tap Resume)"
            )
        }
    }

    /**
     * Resumes a paused recording without clearing captured events, distance, or route breadcrumbs.
     */
    @SuppressLint("MissingPermission")
    fun resumeRecording(hasLocationPermission: Boolean) {
        val current = _state.value
        if (!current.isRecording || !current.isPaused) return
        val linearSensor = sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
        val fallbackSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        activeAccelSensor = linearSensor ?: fallbackSensor
        usingRawAccelerometer = (linearSensor == null && fallbackSensor != null)
        gravityInitialized = false
        recordingStartMs = System.currentTimeMillis()
        lastLocation = null

        val sensorDesc = buildActiveSensorLabel(
            walkAndStopMode = current.isWalkAndStopMode,
            hasLinear = linearSensor != null,
            hasFallback = fallbackSensor != null,
            hasLocationPermission = hasLocationPermission
        )
        _state.update {
            it.copy(
                isPaused = false,
                sensorSourceLabel = sensorDesc
            )
        }
        registerActiveListeners(hasLocationPermission, current.isWalkAndStopMode)
    }

    @SuppressLint("MissingPermission")
    private fun registerActiveListeners(hasLocationPermission: Boolean, walkAndStopMode: Boolean) {
        activeAccelSensor?.let { sensor ->
            sensorManager.registerListener(sensorListener, sensor, SensorManager.SENSOR_DELAY_UI)
        }

        if (hasLocationPermission && !walkAndStopMode) {
            try {
                val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000L)
                    .setMinUpdateIntervalMillis(500L)
                    .build()
                fusedLocationClient.requestLocationUpdates(
                    request,
                    locationCallback,
                    Looper.getMainLooper()
                )
            } catch (_: SecurityException) {
                _state.update { it.copy(sensorSourceLabel = "Linear Accel Active (GPS Denied)") }
            }
        }
    }

    private fun buildActiveSensorLabel(
        walkAndStopMode: Boolean,
        hasLinear: Boolean,
        hasFallback: Boolean,
        hasLocationPermission: Boolean
    ): String = when {
        walkAndStopMode && (hasLinear || hasFallback) -> "Walk & Stop Venue Test (3-Axis + Urban Speed Sim)"
        walkAndStopMode -> "Walk & Stop Venue Test (Simulated)"
        hasLinear && hasLocationPermission -> "Linear Accel + GPS Active"
        hasLinear -> "Linear Accel Active (No GPS)"
        hasFallback && hasLocationPermission -> "Filtered Accel + GPS Active"
        hasFallback -> "Filtered Accel Active (No GPS)"
        else -> "No Hardware Accel Detected"
    }

    fun stopRecordingAndBuildPayload(profile: VehicleProfile): TripTelemetryPayload? {
        if (!_state.value.isRecording) return null
        stopListeners()

        val snapshot = _state.value
        val events = snapshot.capturedEvents.ifEmpty {
            listOf(
                TelemetryEvent(
                    eventId = if (snapshot.isWalkAndStopMode) "WALK-01" else "LIVE-01",
                    lat = round4(snapshot.currentLat),
                    lng = round4(snapshot.currentLng),
                    areaHint = when {
                        snapshot.isWalkAndStopMode -> "Venue Walk & Stop Baseline"
                        snapshot.hasGpsFix -> "Live GPS Baseline"
                        else -> "Stationary Sensor Baseline"
                    },
                    speedBeforeKmh = if (snapshot.isWalkAndStopMode) 38.0 else snapshot.speedKmh,
                    speedAfterKmh = if (snapshot.isWalkAndStopMode) 12.0 else snapshot.speedKmh,
                    longitudinalYMs2 = if (snapshot.isWalkAndStopMode) -3.2 else snapshot.longitudinalYMs2,
                    lateralXMs2 = snapshot.lateralXMs2,
                    verticalZMs2 = if (snapshot.isWalkAndStopMode) 3.4 else abs(snapshot.verticalZMs2)
                )
            )
        }

        val distanceKm = max(snapshot.distanceKm, if (snapshot.isWalkAndStopMode) 0.8 else 0.2)
        val corridorLabel = if (snapshot.isWalkAndStopMode) {
            "Walk & Stop Venue Test Corridor"
        } else {
            profile.corridor
        }
        return TripTelemetryPayload(
            city = profile.city,
            corridor = corridorLabel,
            distanceKm = round2(distanceKm),
            vehicleClass = profile.vehicleClass,
            powertrain = profile.powertrain,
            estimatedMassKg = profile.estimatedMassKg,
            previousCumulativeBrakeWearPercent = profile.previousCumulativeBrakeWearPercent,
            previousCumulativeTireWearPercent = profile.previousCumulativeTireWearPercent,
            regenBrakingFactor = profile.regenBrakingFactor,
            tireWearMultiplier = profile.tireWearMultiplier,
            telemetryEvents = events,
            demoMode = false,
            modeLabel = if (snapshot.isWalkAndStopMode) "Walk & Stop Venue Test" else "Live Sensor Drive",
            engineSpec = profile.engineSpec,
            powerLabel = profile.powerLabel,
            torqueNm = profile.torqueNm
        )
    }

    fun clearLatestImpact() {
        _state.update { it.copy(latestImpactMagnitudeMs2 = null) }
    }

    fun stopListeners() {
        sensorManager.unregisterListener(sensorListener)
        fusedLocationClient.removeLocationUpdates(locationCallback)
        recordingStartMs = 0L
        accumulatedElapsedMs = 0L
        _state.update {
            it.copy(
                isRecording = false,
                isPaused = false,
                sensorSourceLabel = "Standby"
            )
        }
    }

    private fun round1(v: Double): Double = (v * 10.0).roundToInt() / 10.0
    private fun round2(v: Double): Double = (v * 100.0).roundToInt() / 100.0
    private fun round4(v: Double): Double = (v * 10000.0).roundToInt() / 10000.0
    private fun formatCoord(v: Double): String = String.format("%.4f", v)
}
