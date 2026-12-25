package com.chesscoach.core.fsrs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FsrsSchedulerTest {

    @Test
    fun newCardSchedulesOrderedIntervals() {
        val today = 20_000L
        val card = FsrsCardState.newCard(today)
        val again = FsrsScheduler.review(card, FsrsRating.AGAIN, today)
        val hard = FsrsScheduler.review(card, FsrsRating.HARD, today)
        val good = FsrsScheduler.review(card, FsrsRating.GOOD, today)
        val easy = FsrsScheduler.review(card, FsrsRating.EASY, today)

        assertTrue(good.dueEpochDay > today)
        assertTrue(easy.dueEpochDay >= good.dueEpochDay)
        assertTrue(good.dueEpochDay >= hard.dueEpochDay)
        assertTrue(hard.dueEpochDay >= again.dueEpochDay)
        assertEquals(FsrsState.REVIEW, easy.state)
        assertEquals(FsrsState.LEARNING, again.state)
    }

    @Test
    fun repeatedLapsesRemainNumericallyStableAndClamped() {
        var card = FsrsCardState.newCard(20_000L)
        var day = 20_000L
        card = FsrsScheduler.review(card, FsrsRating.GOOD, day)
        day = card.dueEpochDay

        repeat(25) {
            card = FsrsScheduler.review(card, FsrsRating.AGAIN, day)
            assertTrue("Difficulty must stay finite", card.difficulty.isFinite())
            assertTrue("Stability must stay finite", card.stability.isFinite())
            assertTrue("Difficulty clamped >= 1.0", card.difficulty >= 1.0)
            assertTrue("Difficulty clamped <= 10.0", card.difficulty <= 10.0)
            assertTrue("Stability clamped >= 0.1", card.stability >= 0.1)
            val r = FsrsScheduler.retrievability(card, day + 1)
            assertTrue("Retrievability finite in [0,1]", r.isFinite() && r in 0.0..1.0)
            day += 1
        }
        assertTrue(card.lapses >= 20)
    }

    @Test
    fun suggestRatingReflectsMistakesAndHints() {
        assertEquals(FsrsRating.AGAIN, FsrsScheduler.suggestRating(wrongAttempts = 1, usedHint = false, solveTimeMs = 2000))
        assertEquals(FsrsRating.HARD, FsrsScheduler.suggestRating(wrongAttempts = 0, usedHint = true, solveTimeMs = 3000))
        assertEquals(FsrsRating.EASY, FsrsScheduler.suggestRating(wrongAttempts = 0, usedHint = false, solveTimeMs = 3000))
        assertEquals(FsrsRating.GOOD, FsrsScheduler.suggestRating(wrongAttempts = 0, usedHint = false, solveTimeMs = 15_000))
    }
}
