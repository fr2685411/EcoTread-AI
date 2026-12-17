package com.example.data.sensor

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.os.Looper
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
    val timestampMs: Long
)

data class LiveTelemetryState(
    val isRecording: Boolean = false,
    val lateralXMs2: Double = 0.0,
    val longitudinalYMs2: Double = 0.0,
    val verticalZMs2: Double = 0.0,
    val speedKmh: Double = 0.0,
    val currentLat: Double = 26.9124,
    val currentLng: Double = 75.7873,
    val hasGpsFix: Boolean = false,
    val distanceKm: Double = 0.0,
    val elapsedSeconds: Long = 0L,
    val capturedEvents: List<TelemetryEvent> = emptyList(),
    val routeTrack: List<GeoPoint> = emptyList(),
    val waveformHistory: List<TelemetrySamplePoint> = emptyList(),
    val sensorSourceLabel: String = "Standby",
    val peakShockZMs2: Double = 0.0,
    val peakBrakingYMs2: Double = 0.0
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
    private var lastEventCaptureMs = 0L
    private var lastWaveSampleMs = 0L
    private var previousSpeedKmh = 0.0
    private var lastLocation: Location? = null
    private var eventCounter = 0

    private val sensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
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
            val elapsedSec = if (recordingStartMs > 0L) (nowMs - recordingStartMs) / 1000L else 0L

            val appendWavePoint = nowMs - lastWaveSampleMs >= 120L
            if (appendWavePoint) {
                lastWaveSampleMs = nowMs
            }

            _state.update { current ->
                val isSignificant = abs(y) >= 2.0 || abs(x) >= 1.8 || abs(z) >= 2.5
                val canCapture = current.isRecording &&
                    (nowMs - lastEventCaptureMs >= 1800L) &&
                    (isSignificant || (nowMs - lastEventCaptureMs >= 10_000L && current.capturedEvents.size < 16))

                val updatedEvents = if (canCapture && current.capturedEvents.size < 25) {
                    lastEventCaptureMs = nowMs
                    eventCounter += 1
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
                } else {
                    current.capturedEvents
                }

                val updatedWave = if (appendWavePoint) {
                    (current.waveformHistory + TelemetrySamplePoint(
                        xMs2 = x.toFloat(),
                        yMs2 = y.toFloat(),
                        zMs2 = z.toFloat(),
                        timestampMs = nowMs
                    )).takeLast(44)
                } else {
                    current.waveformHistory
                }

                current.copy(
                    lateralXMs2 = x,
                    longitudinalYMs2 = y,
                    verticalZMs2 = z,
                    elapsedSeconds = elapsedSec,
                    capturedEvents = updatedEvents,
                    waveformHistory = updatedWave,
                    peakShockZMs2 = max(current.peakShockZMs2, abs(z)),
                    peakBrakingYMs2 = if (y < current.peakBrakingYMs2) y else current.peakBrakingYMs2
                )
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val loc = result.lastLocation ?: return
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
    fun startRecording(hasLocationPermission: Boolean) {
        if (_state.value.isRecording) return

        val linearSensor = sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
        val fallbackSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        activeAccelSensor = linearSensor ?: fallbackSensor
        usingRawAccelerometer = (linearSensor == null && fallbackSensor != null)
        gravityInitialized = false
        recordingStartMs = System.currentTimeMillis()
        lastEventCaptureMs = 0L
        lastWaveSampleMs = 0L
        previousSpeedKmh = 0.0
        lastLocation = null
        eventCounter = 0

        val sensorDesc = when {
            linearSensor != null && hasLocationPermission -> "Linear Accel + GPS Active"
            linearSensor != null -> "Linear Accel Active (No GPS)"
            fallbackSensor != null && hasLocationPermission -> "Filtered Accel + GPS Active"
            fallbackSensor != null -> "Filtered Accel Active (No GPS)"
            else -> "No Hardware Accel Detected"
        }

        val initialLat = _state.value.currentLat
        val initialLng = _state.value.currentLng
        val hadFix = _state.value.hasGpsFix

        _state.value = LiveTelemetryState(
            isRecording = true,
            currentLat = initialLat,
            currentLng = initialLng,
            hasGpsFix = hadFix,
            routeTrack = if (hadFix) listOf(GeoPoint(initialLat, initialLng)) else emptyList(),
            sensorSourceLabel = sensorDesc
        )

        activeAccelSensor?.let { sensor ->
            sensorManager.registerListener(sensorListener, sensor, SensorManager.SENSOR_DELAY_UI)
        }

        if (hasLocationPermission) {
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

    fun stopRecordingAndBuildPayload(profile: VehicleProfile): TripTelemetryPayload? {
        if (!_state.value.isRecording) return null
        stopListeners()

        val snapshot = _state.value
        val events = snapshot.capturedEvents.ifEmpty {
            listOf(
                TelemetryEvent(
                    eventId = "LIVE-01",
                    lat = round4(snapshot.currentLat),
                    lng = round4(snapshot.currentLng),
                    areaHint = if (snapshot.hasGpsFix) "Live GPS Baseline" else "Stationary Sensor Baseline",
                    speedBeforeKmh = snapshot.speedKmh,
                    speedAfterKmh = snapshot.speedKmh,
                    longitudinalYMs2 = snapshot.longitudinalYMs2,
                    lateralXMs2 = snapshot.lateralXMs2,
                    verticalZMs2 = abs(snapshot.verticalZMs2)
                )
            )
        }

        val distanceKm = max(snapshot.distanceKm, 0.2)
        return TripTelemetryPayload(
            city = profile.city,
            corridor = profile.corridor,
            distanceKm = round2(distanceKm),
            vehicleClass = profile.vehicleClass,
            powertrain = profile.powertrain,
            estimatedMassKg = profile.estimatedMassKg,
            previousCumulativeBrakeWearPercent = profile.previousCumulativeBrakeWearPercent,
            telemetryEvents = events,
            demoMode = false,
            engineSpec = profile.engineSpec,
            powerLabel = profile.powerLabel,
            torqueNm = profile.torqueNm
        )
    }

    fun stopListeners() {
        sensorManager.unregisterListener(sensorListener)
        fusedLocationClient.removeLocationUpdates(locationCallback)
        _state.update { it.copy(isRecording = false, sensorSourceLabel = "Standby") }
    }

    private fun round1(v: Double): Double = (v * 10.0).roundToInt() / 10.0
    private fun round2(v: Double): Double = (v * 100.0).roundToInt() / 100.0
    private fun round4(v: Double): Double = (v * 10000.0).roundToInt() / 10000.0
    private fun formatCoord(v: Double): String = String.format("%.4f", v)
}
