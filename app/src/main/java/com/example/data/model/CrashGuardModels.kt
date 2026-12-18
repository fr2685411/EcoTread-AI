package com.example.data.model

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Represents a potential collision / severe impact event caught by 3-axis accelerometer telemetry.
 */
data class AccidentImpactAlert(
    val alertId: String,
    val impactMagnitudeMs2: Double,
    val impactGForce: Double,
    val lat: Double,
    val lng: Double,
    val speedKmh: Double,
    val vehicleLabel: String,
    val timestampMs: Long,
    val isSimulatedTest: Boolean = false
)

object CrashGuardDetector {
    /** ~2.0G resultant linear acceleration threshold above gravity */
    const val IMPACT_MAGNITUDE_THRESHOLD_MS2 = 19.5

    /** Combined vertical shock + longitudinal deceleration signature */
    const val EXTREME_BRAKE_Y_THRESHOLD = 11.0
    const val EXTREME_SHOCK_Z_THRESHOLD = 10.5

    fun computeResultantMagnitude(xMs2: Double, yMs2: Double, zMs2: Double): Double =
        sqrt((xMs2 * xMs2) + (yMs2 * yMs2) + (zMs2 * zMs2))

    /**
     * Evaluates whether instantaneous 3-axis forces indicate a potential vehicle impact.
     * Requires [isArmed] and non-stationary motion (or extreme impact spike) to avoid pocket-drop false positives.
     */
    fun evaluateImpact(
        isArmed: Boolean,
        xMs2: Double,
        yMs2: Double,
        zMs2: Double,
        speedKmh: Double,
        hasGpsFix: Boolean
    ): Double? {
        if (!isArmed) return null
        val magnitude = computeResultantMagnitude(xMs2, yMs2, zMs2)
        val multiAxisCollision = abs(yMs2) >= EXTREME_BRAKE_Y_THRESHOLD && abs(zMs2) >= EXTREME_SHOCK_Z_THRESHOLD
        val stationaryThreshold = if (hasGpsFix && speedKmh < 3.0) IMPACT_MAGNITUDE_THRESHOLD_MS2 + 4.5 else IMPACT_MAGNITUDE_THRESHOLD_MS2

        return if (magnitude >= stationaryThreshold || multiAxisCollision) {
            magnitude
        } else {
            null
        }
    }
}
