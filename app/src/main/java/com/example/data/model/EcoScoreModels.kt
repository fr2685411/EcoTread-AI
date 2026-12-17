package com.example.data.model

import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Achievement badges unlocked through smooth braking, low non-exhaust PM2.5/PM10, and distance.
 */
enum class EcoBadge(
    val title: String,
    val description: String,
    val thresholdLabel: String
) {
    FIRST_DRIVE(
        title = "First Telemetry",
        description = "Completed your first EcoTread AI trip analysis.",
        thresholdLabel = "1+ trips"
    ),
    SMOOTH_STREAK_3(
        title = "Smooth 3-Streak",
        description = "3 consecutive trips scoring 75+ Eco-Tread Score.",
        thresholdLabel = "3-trip streak"
    ),
    FEATHERFOOT_PRO(
        title = "Featherfoot Pro",
        description = "Completed a trip with under 45 mg non-exhaust PM.",
        thresholdLabel = "< 45 mg PM"
    ),
    CORRIDOR_GUARDIAN(
        title = "Corridor Guardian",
        description = "Logged 25+ km of non-exhaust road telemetry.",
        thresholdLabel = "25+ km"
    ),
    GRIP_SAVVY(
        title = "Road Veteran",
        description = "Logged 5+ eco-analyzed drives across city corridors.",
        thresholdLabel = "5+ trips"
    )
}

/**
 * Aggregated Eco-Tread driving score, streaks, wear savings, and unlocked badges.
 */
data class EcoGamificationSummary(
    val currentEcoScore: Int = 75,
    val averageEcoScore: Int = 75,
    val ecoTierLabel: String = "Smooth Driver",
    val smoothStreakCount: Int = 0,
    val bestStreakCount: Int = 0,
    val totalDistanceKm: Double = 0.0,
    val estimatedPadLifeRemainingKm: Int = 24_360,
    val estimatedSavingsInr: Int = 0,
    val unlockedBadges: List<EcoBadge> = emptyList()
)

object EcoScoreCalculator {

    private const val SMOOTH_THRESHOLD = 75

    /**
     * Computes deterministic Eco-Tread gamification metrics from trips (newest-first) and cumulative wear.
     */
    fun computeSummary(
        trips: List<TripRecord>,
        cumulativeWear: CumulativeWearSummary
    ): EcoGamificationSummary {
        val currentPadRemainingPct = (100.0 - cumulativeWear.currentBrakeWearPercent).coerceIn(0.0, 100.0)
        val padLifeKm = (currentPadRemainingPct * 420.0).roundToInt()

        if (trips.isEmpty()) {
            return EcoGamificationSummary(
                currentEcoScore = 75,
                averageEcoScore = 75,
                ecoTierLabel = scoreTierLabel(75),
                smoothStreakCount = 0,
                bestStreakCount = 0,
                totalDistanceKm = 0.0,
                estimatedPadLifeRemainingKm = padLifeKm,
                estimatedSavingsInr = 0,
                unlockedBadges = emptyList()
            )
        }

        val currentScore = trips.first().ecoDrivingScore.toInt().coerceIn(0, 100)
        val averageScore = trips.map { it.ecoDrivingScore }.average().roundToInt().coerceIn(0, 100)
        val totalDistance = trips.sumOf { it.distanceKm.coerceAtLeast(0.0) }

        val currentStreak = trips.takeWhile { it.ecoDrivingScore >= SMOOTH_THRESHOLD }.size
        var bestStreak = 0
        var runningStreak = 0
        trips.forEach { trip ->
            if (trip.ecoDrivingScore >= SMOOTH_THRESHOLD) {
                runningStreak += 1
                bestStreak = max(bestStreak, runningStreak)
            } else {
                runningStreak = 0
            }
        }

        val badges = buildList {
            if (trips.isNotEmpty()) add(EcoBadge.FIRST_DRIVE)
            if (bestStreak >= 3) add(EcoBadge.SMOOTH_STREAK_3)
            if (trips.any { it.totalPmMg in 0.1..45.0 }) add(EcoBadge.FEATHERFOOT_PRO)
            if (totalDistance >= 25.0) add(EcoBadge.CORRIDOR_GUARDIAN)
            if (trips.size >= 5) add(EcoBadge.GRIP_SAVVY)
        }

        return EcoGamificationSummary(
            currentEcoScore = currentScore,
            averageEcoScore = averageScore,
            ecoTierLabel = scoreTierLabel(currentScore),
            smoothStreakCount = currentStreak,
            bestStreakCount = bestStreak,
            totalDistanceKm = totalDistance,
            estimatedPadLifeRemainingKm = padLifeKm,
            estimatedSavingsInr = estimateSavingsInr(trips),
            unlockedBadges = badges
        )
    }

    fun scoreTierLabel(score: Int): String = when {
        score >= 88 -> "Eco Master"
        score >= 75 -> "Smooth Driver"
        score >= 58 -> "Balanced"
        else -> "Heavy Braking"
    }

    /**
     * Estimates INR brake pad & tire wear savings across logged trips relative to an aggressive
     * urban baseline (score 60). Smooth driving reduces pad/tire replacement cost per km.
     */
    fun estimateSavingsInr(trips: List<TripRecord>): Int {
        val raw = trips.sumOf { trip ->
            val scoreDelta = (trip.ecoDrivingScore - 60L).coerceAtLeast(0L)
            val km = trip.distanceKm.coerceAtLeast(0.5)
            // ~Rs 0.12 saved per km per point above 60
            scoreDelta * km * 0.12
        }
        return raw.roundToInt().coerceAtLeast(0)
    }
}
