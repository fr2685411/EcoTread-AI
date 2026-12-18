package com.example.data.model

import com.example.data.sensor.LiveTelemetryState
import com.example.data.sensor.TelemetrySamplePoint
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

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
        title = "Live Device Position & IMU",
        shortBadge = "LIVE SENSOR",
        roadFeatureLabel = "Real-Time Hand / Vehicle IMU",
        description = "Uses the device's current position, 9-axis orientation, gyroscope & linear accel so moving your phone drives the 3D scene live."
    ),
    FREE_DRIVE(
        title = "Free Test Drive · Speed & Steer",
        shortBadge = "FREE DRIVE",
        roadFeatureLabel = "EcoTread 3D Test Circuit",
        description = "Drive freely around the 3D test city with interactive gas, brake, reverse & steering controls over speed bumps and craters."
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

/**
 * Real-time integration state for driving the 3D Lab directly from handheld or in-vehicle device movement.
 */
data class LiveDevicePoseState(
    val frameCounter: Int = 0,
    val zeroYawDeg: Float = 0f,
    val zeroPitchDeg: Float = 0f,
    val zeroRollDeg: Float = 0f,
    val isZeroCalibrated: Boolean = false,
    val originLat: Double? = null,
    val originLng: Double? = null,
    val gpsOffsetX: Float = 0f,
    val gpsOffsetZ: Float = 0f,
    val handPosX: Float = 0f,
    val handPosZ: Float = 0f,
    val handVelX: Float = 0f,
    val handVelZ: Float = 0f,
    val phoneDetached: Boolean = false,
    val phoneOffX: Float = 0f,
    val phoneOffY: Float = 0f,
    val phoneOffZ: Float = 0f,
    val phoneVelX: Float = 0f,
    val phoneVelY: Float = 0f,
    val phoneVelZ: Float = 0f,
    val peakLiveMagnitudeMs2: Float = 0f
)

data class FreeDriveControlInput(
    val throttle: Float = 0f,
    val brake: Float = 0f,
    val reverse: Float = 0f,
    val steerInput: Float = 0f,
    val targetCruiseKmh: Float? = null
)

data class FreeDriveState(
    val frameCounter: Int = 0,
    val posX: Float = 0f,
    val posZ: Float = -18f,
    val yawDeg: Float = 0f,
    val speedMs: Float = 0f,
    val smoothedSteer: Float = 0f,
    val phoneDetached: Boolean = false,
    val phoneOffX: Float = 0f,
    val phoneOffY: Float = 0f,
    val phoneOffZ: Float = 0f,
    val phoneVelX: Float = 0f,
    val phoneVelY: Float = 0f,
    val phoneVelZ: Float = 0f,
    val peakGForce: Float = 0f,
    val hazardAlertLabel: String = "Open Test Circuit"
)

object AccidentPhysicsReconstructor {

    private const val MOUNT_BREAKAWAY_THRESHOLD_MS2 = 13.5f

    fun wrapAngleDeg(deg: Float): Float {
        var wrapped = (deg + 180f) % 360f
        if (wrapped < 0f) wrapped += 360f
        return wrapped - 180f
    }

    /**
     * Advances the real-time 3D car + cabin phone pose using the phone's current IMU orientation,
     * linear acceleration, gyroscope, and GPS displacement (zero canned 68 km/h replay).
     */
    fun stepLiveDevicePose(
        prev: LiveDevicePoseState,
        live: LiveTelemetryState,
        dtSeconds: Float = 0.033f
    ): Pair<LiveDevicePoseState, AccidentForensicFrame> {
        val dt = dtSeconds.coerceIn(0.01f, 0.1f)
        val rawYaw = live.imuYawDeg.toFloat()
        val rawPitch = live.imuPitchDeg.toFloat()
        val rawRoll = live.imuRollDeg.toFloat()

        // Latch current phone angle as zero reference when valid IMU angles arrive
        val zeroYaw = if (prev.isZeroCalibrated) prev.zeroYawDeg else rawYaw
        val zeroPitch = if (prev.isZeroCalibrated) prev.zeroPitchDeg else rawPitch
        val zeroRoll = if (prev.isZeroCalibrated) prev.zeroRollDeg else rawRoll
        val hasOrientationSignal =
            prev.isZeroCalibrated || abs(rawYaw) > 0.05f || abs(rawPitch) > 0.05f || abs(rawRoll) > 0.05f

        val relYawDeg = -wrapAngleDeg(rawYaw - zeroYaw)
        val relPitchDeg = wrapAngleDeg(rawPitch - zeroPitch).coerceIn(-38f, 38f)
        val relRollDeg = wrapAngleDeg(rawRoll - zeroRoll).coerceIn(-40f, 40f)

        val ax = live.lateralXMs2.toFloat()
        val ay = live.longitudinalYMs2.toFloat()
        val az = live.verticalZMs2.toFloat()
        val mag = CrashGuardDetector.computeResultantMagnitude(
            ax.toDouble(),
            ay.toDouble(),
            az.toDouble()
        ).toFloat()
        val gForce = mag / 9.81f

        // Real GPS metric displacement when genuinely moving (>= 1.2 km/h) to prevent indoor static GPS wander
        val nextOriginLat = prev.originLat ?: if (live.hasGpsFix) live.currentLat else null
        val nextOriginLng = prev.originLng ?: if (live.hasGpsFix) live.currentLng else null
        val (gpsX, gpsZ) = if (live.hasGpsFix && live.speedKmh >= 1.2 && nextOriginLat != null && nextOriginLng != null) {
            val dzNorth = ((live.currentLat - nextOriginLat) * 111_320.0).toFloat()
            val cosLat = cos(Math.toRadians(nextOriginLat)).coerceAtLeast(0.1)
            val dxEast = ((live.currentLng - nextOriginLng) * 111_320.0 * cosLat).toFloat()
            dxEast.coerceIn(-120f, 120f) to dzNorth.coerceIn(-120f, 120f)
        } else {
            prev.gpsOffsetX to prev.gpsOffsetZ
        }

        // Damped linear acceleration integration so moving/pushing mobile in hand slides the 3D car
        val deadzoneAx = if (abs(ax) > 0.35f) ax else 0f
        val deadzoneAy = if (abs(ay) > 0.35f) ay else 0f
        val yawRad = relYawDeg * (PI.toFloat() / 180f)
        val worldAx = deadzoneAx * cos(yawRad) + deadzoneAy * sin(yawRad)
        val worldAz = -deadzoneAx * sin(yawRad) + deadzoneAy * cos(yawRad)

        val damping = 0.85f
        val vx = ((prev.handVelX + worldAx * dt * 1.4f) * damping).let { if (abs(it) < 0.02f) 0f else it.coerceIn(-12f, 12f) }
        val vz = ((prev.handVelZ + worldAz * dt * 1.4f) * damping).let { if (abs(it) < 0.02f) 0f else it.coerceIn(-12f, 12f) }
        val nextHandX = (prev.handPosX + vx * dt).coerceIn(-25f, 25f)
        val nextHandZ = (prev.handPosZ + vz * dt).coerceIn(-45f, 45f)

        val worldX = gpsX + nextHandX
        val worldZ = -18f + gpsZ + nextHandZ

        val handSpeedKmh = hypot(vx, vz) * 3.6f
        val effectiveSpeedKmh = max(live.speedKmh.toFloat(), handSpeedKmh)

        var detached = prev.phoneDetached
        var pOffX = prev.phoneOffX
        var pOffY = prev.phoneOffY
        var pOffZ = prev.phoneOffZ
        var pVx = prev.phoneVelX
        var pVy = prev.phoneVelY
        var pVz = prev.phoneVelZ

        if (!detached && mag >= MOUNT_BREAKAWAY_THRESHOLD_MS2) {
            detached = true
            pVx = (-ax * 0.075f).coerceIn(-1.4f, 1.4f)
            pVy = (abs(az) * 0.055f + 0.35f).coerceIn(0.15f, 1.2f)
            pVz = (-ay * 0.09f).coerceIn(-1.2f, 1.6f)
        }
        if (detached) {
            pVy -= 9.81f * dt * 0.28f
            pOffX = (pOffX + pVx * dt).coerceIn(-0.62f, 0.62f)
            pOffY = (pOffY + pVy * dt).coerceIn(-0.34f, 0.45f)
            pOffZ = (pOffZ + pVz * dt).coerceIn(-0.65f, 0.85f)
            if (pOffY <= -0.32f) {
                pVy = -pVy * 0.25f
                pVx *= 0.7f
                pVz *= 0.7f
            }
        }

        val nextIdx = prev.frameCounter + 1
        val nextState = prev.copy(
            frameCounter = nextIdx,
            zeroYawDeg = zeroYaw,
            zeroPitchDeg = zeroPitch,
            zeroRollDeg = zeroRoll,
            isZeroCalibrated = hasOrientationSignal,
            originLat = nextOriginLat,
            originLng = nextOriginLng,
            gpsOffsetX = gpsX,
            gpsOffsetZ = gpsZ,
            handPosX = nextHandX,
            handPosZ = nextHandZ,
            handVelX = vx,
            handVelZ = vz,
            phoneDetached = detached,
            phoneOffX = pOffX,
            phoneOffY = pOffY,
            phoneOffZ = pOffZ,
            phoneVelX = pVx,
            phoneVelY = pVy,
            phoneVelZ = pVz,
            peakLiveMagnitudeMs2 = max(prev.peakLiveMagnitudeMs2, mag)
        )

        val frame = AccidentForensicFrame(
            index = nextIdx,
            normalizedTime = 1f,
            relativeSeconds = 0f,
            xMs2 = ax,
            yMs2 = ay,
            zMs2 = az,
            resultantG = gForce,
            speedKmh = effectiveSpeedKmh,
            vehiclePosX = worldX,
            vehiclePosZ = worldZ,
            vehicleYawDeg = relYawDeg,
            vehiclePitchDeg = relPitchDeg,
            vehicleRollDeg = relRollDeg,
            phoneLocalX = 0.08f + pOffX,
            phoneLocalY = 0.82f + pOffY,
            phoneLocalZ = 0.48f + pOffZ,
            phonePitchDeg = if (detached) (relPitchDeg * 1.4f + 22f) else (-18f + relPitchDeg * 0.85f),
            phoneRollDeg = if (detached) (relRollDeg * 1.4f) else (relRollDeg * 0.85f),
            phoneYawDeg = 0f,
            phoneDetached = detached,
            isBraking = ay <= -2.5f,
            isImpactFrame = mag >= MOUNT_BREAKAWAY_THRESHOLD_MS2
        )
        return nextState to frame
    }

    /**
     * Steps bicycle + rigid-body vehicle physics for the interactive Free Test Drive mode.
     * steerInput: -1 = Steer Left, 0 = Straight, +1 = Steer Right.
     */
    fun stepFreeDrive(
        prev: FreeDriveState,
        input: FreeDriveControlInput,
        dtSeconds: Float = 0.033f
    ): Pair<FreeDriveState, AccidentForensicFrame> {
        val dt = dtSeconds.coerceIn(0.01f, 0.08f)
        val throttle = input.throttle.coerceIn(0f, 1f)
        val brake = input.brake.coerceIn(0f, 1f)
        val reverse = input.reverse.coerceIn(0f, 1f)
        val targetSteer = input.steerInput.coerceIn(-1f, 1f)
        val smoothSteer = prev.smoothedSteer + (targetSteer - prev.smoothedSteer) * (dt * 10f).coerceAtMost(1f)

        var longAccel = 0f
        var speed = prev.speedMs
        when {
            brake > 0.05f -> {
                val sign = if (speed >= 0f) 1f else -1f
                val decel = brake * 12.2f
                val nextAbs = max(0f, abs(speed) - decel * dt)
                longAccel = if (abs(speed) > 0.25f) -sign * decel else 0f
                speed = sign * nextAbs
            }
            throttle > 0.05f -> {
                longAccel = throttle * 6.8f
                speed = (speed + longAccel * dt).coerceIn(-12f, 34f)
            }
            reverse > 0.05f -> {
                longAccel = -reverse * 4.8f
                speed = (speed + longAccel * dt).coerceIn(-11f, 34f)
            }
            input.targetCruiseKmh != null -> {
                val targetMs = (input.targetCruiseKmh / 3.6f).coerceIn(0f, 33.4f)
                val diff = targetMs - speed
                val accelCmd = (diff * 2.2f).coerceIn(-8.5f, 5.8f)
                longAccel = if (abs(diff) < 0.08f) 0f else accelCmd
                speed = (speed + accelCmd * dt).coerceIn(-11f, 34f)
                if (targetMs == 0f && abs(speed) < 0.2f) {
                    speed = 0f
                    longAccel = 0f
                }
            }
            else -> {
                val drag = 1.45f
                if (abs(speed) > 0.05f) {
                    val sign = if (speed > 0f) 1f else -1f
                    longAccel = -sign * drag * 0.45f
                    speed = sign * max(0f, abs(speed) - drag * dt)
                } else {
                    speed = 0f
                    longAccel = 0f
                }
            }
        }

        // Speed-dependent bicycle turning rate
        val speedFactor = (abs(speed) / 5.5f).coerceIn(0f, 1.35f) * if (speed >= 0f) 1f else -1f
        val yawRateDegS = -smoothSteer * 58f * speedFactor
        val nextYaw = prev.yawDeg + yawRateDegS * dt
        val yawRad = nextYaw * (PI.toFloat() / 180f)

        val nextPosX = (prev.posX + sin(yawRad) * speed * dt).coerceIn(-52f, 52f)
        val nextPosZ = (prev.posZ + cos(yawRad) * speed * dt).coerceIn(-85f, 85f)

        // Circuit surface hazards: speed hump at z~4.5, deep crater at (x~-0.9, z~25.4)
        var vertZ = 0f
        var impactSpike = false
        var hazardText = "Open 4-Way City Circuit"
        val onRoadHalfWidth = abs(nextPosX) <= 5.2f

        if (onRoadHalfWidth && nextPosZ in 3.8f..5.3f && abs(speed) > 2f) {
            vertZ = (abs(speed) * 0.65f).coerceIn(2.0f, 8.8f)
            hazardText = "Speed Breaker Strip"
        } else if (nextPosX in -2.4f..0.6f && nextPosZ in 24.0f..26.9f && abs(speed) > 2f) {
            vertZ = (abs(speed) * 1.18f).coerceIn(4.5f, 16.5f)
            impactSpike = vertZ >= 12.0f
            if (impactSpike) {
                longAccel -= 5.8f
                speed *= 0.86f
            }
            hazardText = if (impactSpike) "CRATER HIT! Suspension Shock" else "Pothole Hazard Zone"
        } else if (abs(nextPosX) > 6.0f && abs(nextPosZ - 15f) > 5.8f) {
            vertZ = (abs(speed) * 0.35f).coerceIn(0.8f, 4.2f)
            hazardText = "Off-Road / Sidewalk Curb"
        }

        // Lateral cornering G-force v * omega
        val yawRateRadS = yawRateDegS * (PI.toFloat() / 180f)
        val latAccel = (speed * -yawRateRadS).coerceIn(-14f, 14f)

        val mag = CrashGuardDetector.computeResultantMagnitude(
            latAccel.toDouble(),
            longAccel.toDouble(),
            vertZ.toDouble()
        ).toFloat()
        val gForce = mag / 9.81f

        val pitchDeg = (longAccel * -1.15f + vertZ * 0.42f).coerceIn(-14f, 15f)
        val rollDeg = (latAccel * 1.35f).coerceIn(-18f, 18f)

        var detached = prev.phoneDetached
        var pOffX = prev.phoneOffX
        var pOffY = prev.phoneOffY
        var pOffZ = prev.phoneOffZ
        var pVx = prev.phoneVelX
        var pVy = prev.phoneVelY
        var pVz = prev.phoneVelZ

        if (!detached && mag >= MOUNT_BREAKAWAY_THRESHOLD_MS2) {
            detached = true
            pVx = (-latAccel * 0.075f).coerceIn(-1.4f, 1.4f)
            pVy = (abs(vertZ) * 0.055f + 0.35f).coerceIn(0.15f, 1.2f)
            pVz = (-longAccel * 0.09f).coerceIn(-1.2f, 1.6f)
        }
        if (detached) {
            pVy -= 9.81f * dt * 0.28f
            pOffX = (pOffX + pVx * dt).coerceIn(-0.62f, 0.62f)
            pOffY = (pOffY + pVy * dt).coerceIn(-0.34f, 0.45f)
            pOffZ = (pOffZ + pVz * dt).coerceIn(-0.65f, 0.85f)
            if (pOffY <= -0.32f) {
                pVy = -pVy * 0.25f
                pVx *= 0.7f
                pVz *= 0.7f
            }
        }

        val nextIdx = prev.frameCounter + 1
        val nextState = prev.copy(
            frameCounter = nextIdx,
            posX = nextPosX,
            posZ = nextPosZ,
            yawDeg = nextYaw,
            speedMs = speed,
            smoothedSteer = smoothSteer,
            phoneDetached = detached,
            phoneOffX = pOffX,
            phoneOffY = pOffY,
            phoneOffZ = pOffZ,
            phoneVelX = pVx,
            phoneVelY = pVy,
            phoneVelZ = pVz,
            peakGForce = max(prev.peakGForce, gForce),
            hazardAlertLabel = hazardText
        )

        val frame = AccidentForensicFrame(
            index = nextIdx,
            normalizedTime = 1f,
            relativeSeconds = 0f,
            xMs2 = latAccel,
            yMs2 = longAccel,
            zMs2 = vertZ,
            resultantG = gForce,
            speedKmh = abs(speed) * 3.6f,
            vehiclePosX = nextPosX,
            vehiclePosZ = nextPosZ,
            vehicleYawDeg = nextYaw,
            vehiclePitchDeg = pitchDeg,
            vehicleRollDeg = rollDeg,
            phoneLocalX = 0.08f + pOffX,
            phoneLocalY = 0.82f + pOffY,
            phoneLocalZ = 0.48f + pOffZ,
            phonePitchDeg = if (detached) (pitchDeg * 1.4f + 24f) else (-18f + pitchDeg * 0.8f),
            phoneRollDeg = if (detached) (rollDeg * 1.4f) else (rollDeg * 0.8f),
            phoneYawDeg = 0f,
            phoneDetached = detached,
            isBraking = brake > 0.1f || longAccel <= -2.2f,
            isImpactFrame = impactSpike || mag >= MOUNT_BREAKAWAY_THRESHOLD_MS2
        )
        return nextState to frame
    }

    /**
     * Generates a synchronized 3D rigid-body reconstruction and forensic root-cause report.
     */
    fun buildSimulation(
        preset: AccidentScenarioPreset,
        liveBlackBox: List<TelemetrySamplePoint>,
        vehicleMassKg: Int = 1405
    ): AccidentSimulationBundle {
        val rawSamples = when (preset) {
            AccidentScenarioPreset.LIVE_BLACK_BOX,
            AccidentScenarioPreset.FREE_DRIVE -> {
                if (preset == AccidentScenarioPreset.LIVE_BLACK_BOX && liveBlackBox.size >= 2) {
                    normalizeSampleWindow(liveBlackBox, 60)
                } else {
                    val now = System.currentTimeMillis()
                    List(60) { i ->
                        TelemetrySamplePoint(
                            xMs2 = 0f,
                            yMs2 = 0f,
                            zMs2 = 0f,
                            timestampMs = now + i * 85L,
                            speedKmh = 0f
                        )
                    }
                }
            }
            else -> synthesizeScenarioSamples(preset)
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
            preset == AccidentScenarioPreset.LIVE_BLACK_BOX && peakMag < 10.5f ->
                "Real-Time Device Pose & Sensor Stream Active" to "Handheld / Cabin 9-Axis IMU"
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
            scenarioTitle = preset.title,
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
        preset: AccidentScenarioPreset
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
                    // FRONTAL_PANIC_BRAKE
                    when {
                        i < 16 -> { speed = 68f; x = 0.2f; y = -0.1f; z = 0.4f }
                        i in 16..27 -> {
                            speed = 68f - (i - 16) * 1.9f
                            x = 0.5f
                            y = -4.8f
                            z = 1.4f
                        }
                        i in 28..32 -> {
                            speed = max(8f, 44f - (i - 28) * 9.5f)
                            x = 1.9f
                            y = -18.6f
                            z = 9.4f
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
