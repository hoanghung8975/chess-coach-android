package com.chesscoach.core.bot

import com.chesscoach.core.chess.FenCodec
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class HumanBotSelectorTest {

    @Test
    fun attackingStylePrefersChecksAndCapturesOverDefensive() {
        val pos = FenCodec.parse("4k3/4p3/8/8/2B5/8/5PPP/4R1K1 w - - 0 1")
        // Two equal moves: e1e7 (capture+check) vs h2h3 (quiet defensive pawn push)
        val candidates = listOf(
            CandidateLine("e1e7", 50, null, listOf("e1e7")),
            CandidateLine("h2h3", 50, null, listOf("h2h3")),
            CandidateLine("g1f1", 48, null, listOf("g1f1"))
        )
        val rngA = Random(42)
        val rngD = Random(42)
        var attackingAggressive = 0
        var defensiveAggressive = 0
        repeat(200) {
            if (HumanBotSelector.selectMove(pos, candidates, BotProfile(1200, BotStyle.ATTACKING), rngA) == "e1e7") {
                attackingAggressive++
            }
            if (HumanBotSelector.selectMove(pos, candidates, BotProfile(1200, BotStyle.DEFENSIVE), rngD) == "e1e7") {
                defensiveAggressive++
            }
        }
        assertTrue(
            "Expected ATTACKING ($attackingAggressive) > DEFENSIVE ($defensiveAggressive)",
            attackingAggressive > defensiveAggressive
        )
    }

    @Test
    fun grandmasterBotSelectsTopMoveNearlyAlways() {
        val pos = FenCodec.parse("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1")
        val candidates = listOf(
            CandidateLine("e2e4", 45, null, listOf("e2e4")),
            CandidateLine("d2d4", 35, null, listOf("d2d4")),
            CandidateLine("h2h4", -30, null, listOf("h2h4"))
        )
        val rng = Random(7)
        val topCount = (1..100).count {
            HumanBotSelector.selectMove(pos, candidates, BotProfile(2800, BotStyle.NATURAL), rng) == "e2e4"
        }
        assertTrue("Expected top move >95/100 times, got $topCount", topCount >= 95)
    }
}
