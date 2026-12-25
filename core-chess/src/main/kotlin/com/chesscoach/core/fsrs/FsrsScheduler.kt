package com.chesscoach.core.fsrs

import kotlinx.serialization.Serializable
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToLong

@Serializable
enum class FsrsState {
    NEW,
    LEARNING,
    REVIEW,
    RELEARNING
}

@Serializable
enum class FsrsRating(val value: Int) {
    AGAIN(1),
    HARD(2),
    GOOD(3),
    EASY(4)
}

@Serializable
data class FsrsCardState(
    val stability: Double = 0.0,
    val difficulty: Double = 0.0,
    val reps: Int = 0,
    val lapses: Int = 0,
    val state: FsrsState = FsrsState.NEW,
    val dueEpochDay: Long = 0L,
    val lastReviewEpochDay: Long = 0L
) {
    companion object {
        fun newCard(todayEpochDay: Long): FsrsCardState = FsrsCardState(
            stability = 0.0,
            difficulty = 0.0,
            reps = 0,
            lapses = 0,
            state = FsrsState.NEW,
            dueEpochDay = todayEpochDay,
            lastReviewEpochDay = todayEpochDay
        )
    }
}

/**
 * FSRS v5 spaced repetition scheduler with default weights (w0..w18).
 * Guarantees finite, clamped difficulty [1.0, 10.0] and stability >= 0.1.
 */
object FsrsScheduler {
    private val w = doubleArrayOf(
        0.40255, 1.18385, 3.173, 15.69105,
        7.1949, 0.5345, 1.4604, 0.0046,
        1.54575, 0.1192, 1.01925, 1.9395,
        0.11, 0.29605, 2.2698, 0.2315,
        2.9898, 0.51655, 0.6621
    )

    private const val DECAY = -0.5
    private val FACTOR = 0.9.pow(1.0 / DECAY) - 1.0
    private const val REQUEST_RETENTION = 0.9
    private const val MIN_STABILITY = 0.1
    private const val MAX_INTERVAL_DAYS = 3650L

    fun retrievability(card: FsrsCardState, todayEpochDay: Long): Double {
        if (card.state == FsrsState.NEW || card.stability <= 0.0) return 0.0
        val elapsed = max(0L, todayEpochDay - card.lastReviewEpochDay).toDouble()
        val s = clampStability(card.stability)
        return (1.0 + FACTOR * elapsed / s).pow(DECAY).coerceIn(0.0, 1.0)
    }

    fun review(card: FsrsCardState, rating: FsrsRating, todayEpochDay: Long): FsrsCardState {
        val g = rating.value
        val nextReps = card.reps + 1

        if (card.state == FsrsState.NEW) {
            val s0 = clampStability(w[g - 1])
            val d0 = clampDifficulty(w[4] - exp(w[5] * (g - 1)) + 1.0)
            val nextState = when (rating) {
                FsrsRating.AGAIN -> FsrsState.LEARNING
                FsrsRating.HARD -> FsrsState.LEARNING
                FsrsRating.GOOD, FsrsRating.EASY -> FsrsState.REVIEW
            }
            val intervalDays = when (rating) {
                FsrsRating.AGAIN -> 0L
                FsrsRating.HARD -> 1L
                FsrsRating.GOOD -> max(1L, nextIntervalDays(s0))
                FsrsRating.EASY -> max(4L, nextIntervalDays(s0))
            }
            return FsrsCardState(
                stability = s0,
                difficulty = d0,
                reps = nextReps,
                lapses = card.lapses,
                state = nextState,
                dueEpochDay = todayEpochDay + intervalDays,
                lastReviewEpochDay = todayEpochDay
            )
        }

        val elapsed = max(0L, todayEpochDay - card.lastReviewEpochDay).toDouble()
        val oldS = clampStability(card.stability)
        val oldD = clampDifficulty(card.difficulty)
        val r = (1.0 + FACTOR * elapsed / oldS).pow(DECAY).coerceIn(0.0, 1.0)

        val dZeroEasy = w[4] - exp(w[5] * 3.0) + 1.0
        val deltaD = -w[6] * (g - 3.0)
        val nextD = clampDifficulty(w[7] * dZeroEasy + (1.0 - w[7]) * (oldD + deltaD * (10.0 - oldD) / 9.0))

        return if (rating == FsrsRating.AGAIN) {
            val forgetS = clampStability(
                w[11] * nextD.pow(-w[12]) * ((oldS + 1.0).pow(w[13]) - 1.0) * exp(w[14] * (1.0 - r))
            )
            FsrsCardState(
                stability = min(forgetS, oldS).coerceAtLeast(MIN_STABILITY),
                difficulty = nextD,
                reps = nextReps,
                lapses = card.lapses + 1,
                state = FsrsState.RELEARNING,
                dueEpochDay = todayEpochDay + 1L,
                lastReviewEpochDay = todayEpochDay
            )
        } else {
            val hardPenalty = if (rating == FsrsRating.HARD) w[15] else 1.0
            val easyBonus = if (rating == FsrsRating.EASY) w[16] else 1.0
            val nextS = if (elapsed == 0.0) {
                clampStability(oldS * exp(w[17] * (g - 3.0 + w[18])))
            } else {
                clampStability(
                    oldS * (
                        exp(w[8]) *
                            (11.0 - nextD) *
                            oldS.pow(-w[9]) *
                            (exp(w[10] * (1.0 - r)) - 1.0) *
                            hardPenalty *
                            easyBonus +
                            1.0
                        )
                )
            }
            val interval = nextIntervalDays(nextS).coerceIn(1L, MAX_INTERVAL_DAYS)
            FsrsCardState(
                stability = nextS,
                difficulty = nextD,
                reps = nextReps,
                lapses = card.lapses,
                state = FsrsState.REVIEW,
                dueEpochDay = todayEpochDay + interval,
                lastReviewEpochDay = todayEpochDay
            )
        }
    }

    fun nextIntervalDays(stability: Double): Long {
        val s = clampStability(stability)
        val raw = (s / FACTOR) * (REQUEST_RETENTION.pow(1.0 / DECAY) - 1.0)
        if (!raw.isFinite()) return 1L
        return raw.roundToLong().coerceIn(1L, MAX_INTERVAL_DAYS)
    }

    fun previewIntervals(card: FsrsCardState, todayEpochDay: Long): Map<FsrsRating, Long> =
        FsrsRating.entries.associateWith { rating ->
            val next = review(card, rating, todayEpochDay)
            max(0L, next.dueEpochDay - todayEpochDay)
        }

    fun suggestRating(wrongAttempts: Int, usedHint: Boolean, solveTimeMs: Long): FsrsRating = when {
        wrongAttempts > 0 -> FsrsRating.AGAIN
        usedHint -> FsrsRating.HARD
        solveTimeMs in 1..6_000L -> FsrsRating.EASY
        else -> FsrsRating.GOOD
    }

    private fun clampDifficulty(d: Double): Double =
        if (!d.isFinite()) 5.0 else d.coerceIn(1.0, 10.0)

    private fun clampStability(s: Double): Double =
        if (!s.isFinite()) MIN_STABILITY else s.coerceIn(MIN_STABILITY, 36500.0)
}
