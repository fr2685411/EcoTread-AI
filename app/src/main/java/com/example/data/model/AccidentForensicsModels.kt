package com.example.data.model

import com.example.data.sensor.TelemetrySamplePoint
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Forensic crash reconstruction presets plus real-time black-box buffer mode.
 */
enum class AccidentScenarioPreset(
    val title: String,
    val shortBadge: String,
    val roadFeatureLabel: String,
    val description: String
) {
    LIVE_BLACK_BOX(
        title = "Last Black-Box Buffer",
        shortBadge = "LIVE SENSOR",
        roadFeatureLabel = "Live Telemetry Window",
        description = "Reconstructs physics from the device's last recorded accelerometer & GPS frames."
    ),
    FRONTAL_PANIC_BRAKE(
        title = "Frontal Impact · Late Braking",
        shortBadge = "FRONTAL 12H",
        roadFeatureLabel = "Concrete Barrier / Rear-End",
        description = "68→12 km/h emergency brake dive followed by 2.4G frontal collision and mount breakaway."
    ),
    POTHOLE_BLOWOUT_SPIN(
        title = "Deep Pothole Crater -> Yaw Spin",
        shortBadge = "CRATER SPIN",
        roadFeatureLabel = "Deep Road Crater",
        description = "High vertical Z-upthrust (+15.4 m/s²) ruptures front tire, triggering a 38° lateral skid & roll."
    ),
    SIDE_TBONE_INTERSECTION(
        title = "Intersection Broadside (T-Bone)",
        shortBadge = "SIDE 3H/9H",
        roadFeatureLabel = "Uncontrolled Junction",
        description = "Cruising 46 km/h when a 2.6G lateral broadside (+19.8 m/s² X-axis) rolls chassis and ejects cabin phone."
    )
}

enum class CameraPreset3D(
    val label: String,
    val yawDeg: Float,
    val pitchDeg: Float,
    val zoom: Float
) {
    GTA_CHASE("GTA Chase", -32f, 22f, 1.05f),
    TOP_DRONE("Drone Over", 0f, 68f, 0.92f),
    SIDE_CUTAWAY("Side Cutaway", -88f, 14f, 1.15f),
    CABIN_PHONE("Phone Focus", -18f, 16f, 1.48f)
}

/**
 * Single interpolated 3D physics frame for both vehicle chassis and in-cabin smartphone.
 */
data class AccidentForensicFrame(
    val index: Int,
    val normalizedTime: Float,
    val relativeSeconds: Float,
    val xMs2: Float,
    val yMs2: Float,
    val zMs2: Float,
    val resultantG: Float,
    val speedKmh: Float,
    val vehiclePosX: Float,
    val vehiclePosZ: Float,
    val vehicleYawDeg: Float,
    val vehiclePitchDeg: Float,
    val vehicleRollDeg: Float,
    val phoneLocalX: Float,
    val phoneLocalY: Float,
    val phoneLocalZ: Float,
    val phonePitchDeg: Float,
    val phoneRollDeg: Float,
    val phoneYawDeg: Float,
    val phoneDetached: Boolean,
    val isBraking: Boolean,
    val isImpactFrame: Boolean
)

data class ForensicCauseReport(
    val scenarioTitle: String,
    val primaryCause: String,
    val impactDirection: String,
    val peakGForce: Double,
    val peakMagnitudeMs2: Double,
    val preImpactSpeedKmh: Double,
    val postImpactSpeedKmh: Double,
    val estimatedImpactEnergyKj: Double,
    val brakingAttemptedBeforeImpact: Boolean,
    val phoneBreakawayDetected: Boolean,
    val peakImpactIndex: Int,
    val totalFrames: Int,
    val evidenceBullets: List<String>
)

data class AccidentSimulationBundle(
    val scenario: AccidentScenarioPreset,
    val frames: List<AccidentForensicFrame>,
    val causeReport: ForensicCauseReport
)

object AccidentPhysicsReconstructor {

    private const val MOUNT_BREAKAWAY_THRESHOLD_MS2 = 13.5f

    /**
     * Generates a synchronized 3D rigid-body reconstruction and forensic root-cause report.
     */
    fun buildSimulation(
        preset: AccidentScenarioPreset,
        liveBlackBox: List<TelemetrySamplePoint>,
        vehicleMassKg: Int = 1405
    ): AccidentSimulationBundle {
        val rawSamples = when (preset) {
            AccidentScenarioPreset.LIVE_BLACK_BOX -> {
                if (liveBlackBox.size >= 8) {
                    normalizeSampleWindow(liveBlackBox, 60)
                } else {
                    synthesizeScenarioSamples(AccidentScenarioPreset.FRONTAL_PANIC_BRAKE, isFallbackLive = true)
                }
            }
            else -> synthesizeScenarioSamples(preset, isFallbackLive = false)
        }

        val frameCount = rawSamples.size
        var peakIdx = 0
        var peakMag = 0f
        rawSamples.forEachIndexed { idx, s ->
            val mag = CrashGuardDetector.computeResultantMagnitude(
                s.xMs2.toDouble(),
                s.yMs2.toDouble(),
                s.zMs2.toDouble()
            ).toFloat()
            if (mag >= peakMag) {
                peakMag = mag
                peakIdx = idx
            }
        }

        var posX = 0f
        var posZ = -18f
        var yaw = 0f
        var phoneDetached = false
        var phoneOffX = 0f
        var phoneOffY = 0f
        var phoneOffZ = 0f
        var phoneVelX = 0f
        var phoneVelY = 0f
        var phoneVelZ = 0f
        var phoneRotPitch = -18f
        var phoneRotRoll = 0f
        var phoneRotYaw = 0f

        val frames = mutableListOf<AccidentForensicFrame>()
        val dt = 0.085f

        rawSamples.forEachIndexed { idx, s ->
            val normT = if (frameCount > 1) idx.toFloat() / (frameCount - 1).toFloat() else 0f
            val relSec = (idx - peakIdx) * dt
            val mag = CrashGuardDetector.computeResultantMagnitude(
                s.xMs2.toDouble(),
                s.yMs2.toDouble(),
                s.zMs2.toDouble()
            ).toFloat()
            val gForce = mag / 9.81f

            // Integrate world vehicle motion using hardware Gyroscope yaw rate when present, else lateral G estimate
            val speedMs = (s.speedKmh / 3.6f).coerceIn(0f, 45f)
            val yawDelta = if (abs(s.gyroYawDegS) > 0.5f) {
                (s.gyroYawDegS * dt).coerceIn(-12f, 12f)
            } else {
                (s.xMs2 * 0.42f).coerceIn(-4.2f, 4.2f)
            }
            yaw += yawDelta
            val rad = yaw * (PI.toFloat() / 180f)
            posZ += cos(rad) * speedMs * dt * 0.42f
            posX += sin(rad) * speedMs * dt * 0.42f

            // Use hardware 9-axis IMU pitch/roll when recorded, else derive suspension dive & roll from forces
            val pitchDeg = if (abs(s.imuPitchDeg) > 1.2f) {
                s.imuPitchDeg.coerceIn(-25f, 25f)
            } else {
                (s.yMs2 * -1.45f + s.zMs2 * 0.65f).coerceIn(-16f, 18f)
            }
            val rollDeg = if (abs(s.imuRollDeg) > 1.2f) {
                s.imuRollDeg.coerceIn(-28f, 28f)
            } else {
                (s.xMs2 * 1.55f).coerceIn(-22f, 22f)
            }

            // Dashboard smartphone mount breakaway & cabin projectile physics
            if (!phoneDetached && mag >= MOUNT_BREAKAWAY_THRESHOLD_MS2) {
                phoneDetached = true
                // Inertia throws unmounted phone opposite to vehicle deceleration/impact vector
                phoneVelX = (-s.xMs2 * 0.075f).coerceIn(-1.4f, 1.4f)
                phoneVelY = (abs(s.zMs2) * 0.055f + 0.35f).coerceIn(0.15f, 1.2f)
                phoneVelZ = (-s.yMs2 * 0.09f).coerceIn(-1.2f, 1.6f)
            }

            if (phoneDetached) {
                phoneVelY -= 9.81f * dt * 0.28f
                phoneOffX = (phoneOffX + phoneVelX * dt).coerceIn(-0.62f, 0.62f)
                phoneOffY = (phoneOffY + phoneVelY * dt).coerceIn(-0.34f, 0.45f)
                phoneOffZ = (phoneOffZ + phoneVelZ * dt).coerceIn(-0.65f, 0.85f)
                if (phoneOffY <= -0.32f) {
                    phoneVelY = -phoneVelY * 0.25f
                    phoneVelX *= 0.7f
                    phoneVelZ *= 0.7f
                }
                phoneRotPitch = (phoneRotPitch + phoneVelZ * 34f) % 360f
                phoneRotRoll = (phoneRotRoll + phoneVelX * 38f) % 360f
                phoneRotYaw = (phoneRotYaw + (s.xMs2 * 4f)) % 360f
            } else {
                phoneRotPitch = -18f + pitchDeg * 0.8f
                phoneRotRoll = rollDeg * 0.8f
                phoneRotYaw = 0f
            }

            frames += AccidentForensicFrame(
                index = idx,
                normalizedTime = normT,
                relativeSeconds = relSec,
                xMs2 = s.xMs2,
                yMs2 = s.yMs2,
                zMs2 = s.zMs2,
                resultantG = gForce,
                speedKmh = s.speedKmh,
                vehiclePosX = posX,
                vehiclePosZ = posZ,
                vehicleYawDeg = yaw,
                vehiclePitchDeg = pitchDeg,
                vehicleRollDeg = rollDeg,
                phoneLocalX = 0.08f + phoneOffX,
                phoneLocalY = 0.82f + phoneOffY,
                phoneLocalZ = 0.48f + phoneOffZ,
                phonePitchDeg = phoneRotPitch,
                phoneRollDeg = phoneRotRoll,
                phoneYawDeg = phoneRotYaw,
                phoneDetached = phoneDetached,
                isBraking = s.yMs2 <= -2.5f,
                isImpactFrame = abs(idx - peakIdx) <= 2 && mag >= 11.0f
            )
        }

        val peakSample = rawSamples[peakIdx]
        val preWindowEnd = (peakIdx - 2).coerceAtLeast(0)
        val preSamples = rawSamples.subList(0, max(1, peakIdx))
        val preSpeed = preSamples.maxOfOrNull { it.speedKmh.toDouble() } ?: peakSample.speedKmh.toDouble()
        val postSamples = rawSamples.subList(peakIdx, rawSamples.size)
        val postSpeed = postSamples.minOfOrNull { it.speedKmh.toDouble() } ?: peakSample.speedKmh.toDouble()
        val brakingAttempted = rawSamples.subList(0, max(1, preWindowEnd + 1)).any { it.yMs2 <= -2.5f }
        val deltaVMs = ((preSpeed - postSpeed).coerceAtLeast(0.0)) / 3.6
        val kineticKj = 0.5 * vehicleMassKg * (deltaVMs * deltaVMs) / 1000.0

        val absPeakX = abs(peakSample.xMs2)
        val absPeakY = abs(peakSample.yMs2)
        val absPeakZ = abs(peakSample.zMs2)

        val (primaryCause, direction) = when {
            peakMag < 10.5f -> "Minor Road Oscillation / No Severe Collision" to "Nominal Vertical Axis"
            absPeakZ >= absPeakX && absPeakZ >= absPeakY && peakSample.zMs2 > 0 ->
                "Deep Pothole / Underbody Upthrust Triggered Instability" to "Vertical Underbody Crater (+Z)"
            absPeakX > absPeakY * 1.15f -> {
                val side = if (peakSample.xMs2 >= 0f) "3 O'Clock Right Broadside (+X)" else "9 O'Clock Left Broadside (-X)"
                "Lateral Broadside Impact or Uncontrolled Side Skid" to side
            }
            peakSample.yMs2 <= -8.0f ->
                (if (brakingAttempted) "Frontal Collision After Emergency Braking Attempt" else "Sudden Frontal Impact Without Prior Braking") to "12 O'Clock Frontal (-Y)"
            else -> "Rear-End Acceleration Surge" to "6 O'Clock Rear Impact (+Y)"
        }

        val evidence = buildList {
            add(
                String.format(
                    Locale.US,
                    "Peak Impact: %.2f G (%.1f m/s²) at Frame %d (X:%+.1f Y:%+.1f Z:%+.1f m/s²)",
                    peakMag / 9.81f,
                    peakMag,
                    peakIdx + 1,
                    peakSample.xMs2,
                    peakSample.yMs2,
                    peakSample.zMs2
                )
            )
            add(
                String.format(
                    Locale.US,
                    "Speed Delta (Δv): %.0f → %.0f km/h · Dissipated Energy: %.1f kJ (%d kg vehicle)",
                    preSpeed,
                    postSpeed,
                    kineticKj,
                    vehicleMassKg
                )
            )
            add(
                if (brakingAttempted) {
                    "Pre-Impact Braking: YES — longitudinal deceleration <= -2.5 m/s² logged before peak shock."
                } else {
                    "Pre-Impact Braking: NO — little/no braking signature before peak impact frame."
                }
            )
            add(
                if (phoneDetached) {
                    "Cabin Mount Forensics: Smartphone exceeded 13.5 m/s² mount lock and ejected forward/laterally inside cabin."
                } else {
                    "Cabin Mount Forensics: Smartphone remained secured to dashboard mount throughout event."
                }
            )
        }

        val report = ForensicCauseReport(
            scenarioTitle = if (preset == AccidentScenarioPreset.LIVE_BLACK_BOX && liveBlackBox.size < 8) {
                "Live Black-Box (Standby Demo Trace)"
            } else {
                preset.title
            },
            primaryCause = primaryCause,
            impactDirection = direction,
            peakGForce = (peakMag / 9.81).let { (it * 100.0).roundToInt() / 100.0 },
            peakMagnitudeMs2 = (peakMag * 10.0).roundToInt() / 10.0,
            preImpactSpeedKmh = preSpeed,
            postImpactSpeedKmh = postSpeed,
            estimatedImpactEnergyKj = (kineticKj * 10.0).roundToInt() / 10.0,
            brakingAttemptedBeforeImpact = brakingAttempted,
            phoneBreakawayDetected = phoneDetached,
            peakImpactIndex = peakIdx,
            totalFrames = frameCount,
            evidenceBullets = evidence
        )

        return AccidentSimulationBundle(
            scenario = preset,
            frames = frames,
            causeReport = report
        )
    }

    private fun normalizeSampleWindow(
        source: List<TelemetrySamplePoint>,
        targetCount: Int
    ): List<TelemetrySamplePoint> {
        if (source.size >= targetCount) return source.takeLast(targetCount)
        val result = ArrayList<TelemetrySamplePoint>(targetCount)
        val lastIdx = source.lastIndex.coerceAtLeast(0)
        for (i in 0 until targetCount) {
            val mapped = ((i.toFloat() / (targetCount - 1).coerceAtLeast(1)) * lastIdx).roundToInt()
                .coerceIn(0, lastIdx)
            result += source[mapped]
        }
        return result
    }

    private fun synthesizeScenarioSamples(
        preset: AccidentScenarioPreset,
        isFallbackLive: Boolean
    ): List<TelemetrySamplePoint> {
        val count = 60
        val now = System.currentTimeMillis()
        return List(count) { i ->
            val speed: Float
            val x: Float
            val y: Float
            val z: Float
            when (preset) {
                AccidentScenarioPreset.POTHOLE_BLOWOUT_SPIN -> {
                    when {
                        i < 20 -> { speed = 56f; x = 0.2f; y = -0.2f; z = 0.5f }
                        i in 20..24 -> { speed = 54f - (i - 20) * 2f; x = -1.6f; y = -2.4f; z = 15.4f }
                        i in 25..36 -> { speed = 44f - (i - 25) * 2.5f; x = -11.8f; y = -5.4f; z = 4.2f }
                        else -> { speed = max(4f, 16f - (i - 36) * 0.6f); x = -2.1f; y = -1.8f; z = 0.8f }
                    }
                }
                AccidentScenarioPreset.SIDE_TBONE_INTERSECTION -> {
                    when {
                        i < 24 -> { speed = 46f; x = 0.1f; y = 0.1f; z = 0.4f }
                        i in 24..28 -> { speed = 44f - (i - 24) * 5f; x = 19.8f; y = -4.6f; z = 6.2f }
                        i in 29..40 -> { speed = max(0f, 24f - (i - 29) * 2.1f); x = 7.4f; y = -3.8f; z = 2.4f }
                        else -> { speed = 0f; x = 0.2f; y = 0.0f; z = 0.2f }
                    }
                }
                else -> {
                    // FRONTAL_PANIC_BRAKE (also fallback preview when live black-box buffer has <8 points)
                    val scale = if (isFallbackLive) 0.92f else 1.0f
                    when {
                        i < 16 -> { speed = 68f; x = 0.2f; y = -0.1f; z = 0.4f }
                        i in 16..27 -> {
                            speed = 68f - (i - 16) * 1.9f
                            x = 0.5f
                            y = -4.8f * scale
                            z = 1.4f
                        }
                        i in 28..32 -> {
                            speed = max(8f, 44f - (i - 28) * 9.5f)
                            x = 1.9f
                            y = -18.6f * scale
                            z = 9.4f * scale
                        }
                        else -> { speed = 0f; x = 0.3f; y = -0.4f; z = 0.3f }
                    }
                }
            }
            TelemetrySamplePoint(
                xMs2 = x,
                yMs2 = y,
                zMs2 = z,
                timestampMs = now + (i * 85L),
                speedKmh = speed
            )
        }
    }
}
