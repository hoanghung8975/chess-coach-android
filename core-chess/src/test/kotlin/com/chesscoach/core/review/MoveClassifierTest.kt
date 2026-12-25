package com.chesscoach.core.review

import com.chesscoach.core.chess.FenCodec
import com.chesscoach.core.chess.MoveGenerator
import com.chesscoach.core.chess.Position
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MoveClassifierTest {

    private fun makeInput(
        ply: Int = 10,
        fen: String = Position.INITIAL_FEN,
        playedUci: String = "e2e4",
        bestUci: String = "e2e4",
        bestCp: Int? = 50,
        bestMate: Int? = null,
        secondCp: Int? = 40,
        secondMate: Int? = null,
        afterCp: Int? = 50,
        afterMate: Int? = null,
        isBook: Boolean = false
    ): PlyEvalInput {
        val pos = FenCodec.parse(fen)
        val move = MoveGenerator.fromUci(pos, playedUci)!!
        val after = MoveGenerator.applyMove(pos, move)
        return PlyEvalInput(
            ply = ply,
            positionBefore = pos,
            playedMove = move,
            positionAfter = after,
            evalBeforeBestCp = bestCp,
            evalBeforeBestMate = bestMate,
            evalBeforeSecondBestCp = secondCp,
            evalBeforeSecondBestMate = secondMate,
            bestMoveUci = bestUci,
            bestPvUci = listOf(bestUci),
            evalAfterCp = afterCp,
            evalAfterMate = afterMate,
            refutationPvUci = listOf(),
            isBookMove = isBook
        )
    }

    @Test
    fun classifiesAllTenMoveQualities() {
        assertEquals(MoveQuality.BOOK, MoveClassifier.classifyPly(makeInput(isBook = true)).quality)
        assertEquals(MoveQuality.BEST, MoveClassifier.classifyPly(makeInput(playedUci = "e2e4", bestUci = "e2e4", bestCp = 40, secondCp = 30, afterCp = 40)).quality)
        assertEquals(MoveQuality.EXCELLENT, MoveClassifier.classifyPly(makeInput(playedUci = "d2d4", bestUci = "e2e4", bestCp = 50, secondCp = 30, afterCp = 35)).quality)
        assertEquals(MoveQuality.GOOD, MoveClassifier.classifyPly(makeInput(playedUci = "g1f3", bestUci = "e2e4", bestCp = 80, secondCp = 40, afterCp = 40)).quality)
        assertEquals(MoveQuality.INACCURACY, MoveClassifier.classifyPly(makeInput(playedUci = "h2h3", bestUci = "e2e4", bestCp = 100, secondCp = 60, afterCp = 20)).quality)
        assertEquals(MoveQuality.MISTAKE, MoveClassifier.classifyPly(makeInput(playedUci = "a2a3", bestUci = "e2e4", bestCp = 150, secondCp = 80, afterCp = -20)).quality)
        assertEquals(MoveQuality.BLUNDER, MoveClassifier.classifyPly(makeInput(playedUci = "f2f3", bestUci = "e2e4", bestCp = 100, secondCp = 50, afterCp = -450)).quality)

        // GREAT: only move maintaining a big advantage over 2nd best
        assertEquals(
            MoveQuality.GREAT,
            MoveClassifier.classifyPly(makeInput(playedUci = "e2e4", bestUci = "e2e4", bestCp = 350, secondCp = 10, afterCp = 350)).quality
        )

        // MISS: failed to convert forced mate or huge advantage while staying roughly ok
        assertEquals(
            MoveQuality.MISS,
            MoveClassifier.classifyPly(makeInput(playedUci = "d2d4", bestUci = "e2e4", bestCp = null, bestMate = 2, secondCp = 150, afterCp = 120)).quality
        )

        // BRILLIANT: tactical sacrifice (Rxf7) that is best and wins
        val sacFen2 = "5rk1/5ppp/8/8/8/8/5RPP/6K1 w - - 0 1"
        val sPos2 = FenCodec.parse(sacFen2)
        val sMove2 = MoveGenerator.fromUci(sPos2, "f2f7")!!
        val sAfter2 = MoveGenerator.applyMove(sPos2, sMove2)
        val brilliantInput = PlyEvalInput(
            ply = 31,
            positionBefore = sPos2,
            playedMove = sMove2,
            positionAfter = sAfter2,
            evalBeforeBestCp = 450,
            evalBeforeBestMate = null,
            evalBeforeSecondBestCp = 0,
            evalBeforeSecondBestMate = null,
            bestMoveUci = "f2f7",
            bestPvUci = listOf("f2f7", "f8f7"),
            evalAfterCp = 450,
            evalAfterMate = null,
            refutationPvUci = emptyList(),
            isBookMove = false
        )
        assertEquals(MoveQuality.BRILLIANT, MoveClassifier.classifyPly(brilliantInput).quality)
    }

    @Test
    fun buildsReportWithAccuracyEloAndPhaseBreakdown() {
        val inputs = listOf(
            makeInput(ply = 1, isBook = true),
            makeInput(ply = 2, bestCp = -40, afterCp = -40),
            makeInput(ply = 15, bestCp = 120, afterCp = -250), // White blunder in middlegame
            makeInput(ply = 16, bestCp = 250, afterCp = 250),   // Black best
            makeInput(ply = 41, fen = "8/8/4k3/8/8/4K3/4R3/8 w - - 0 21", playedUci = "e2d2", bestUci = "e2d2", bestCp = 500, afterCp = 500)
        )
        val report = MoveClassifier.buildReport(inputs)
        assertTrue(report.whiteAccuracy in 0.0..100.0)
        assertTrue(report.blackAccuracy in 0.0..100.0)
        assertTrue("Black played accurately so should exceed White", report.blackAccuracy > report.whiteAccuracy)
        assertTrue(report.whiteEstElo in 400..2800)
        assertTrue(report.blackEstElo in 400..2800)
        assertEquals(3, report.phaseStats.size)
        assertTrue(report.keyMoments.isNotEmpty())
    }
}
