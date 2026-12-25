package com.chesscoach.core.review

import com.chesscoach.core.chess.FenCodec
import com.chesscoach.core.chess.MoveGenerator
import org.junit.Assert.assertTrue
import org.junit.Test

class CoachNarratorTest {

    @Test
    fun explainsHangingQueenAndMissedMateInBothLanguages() {
        // White hangs queen on h5 where Black knight/pawn takes it
        val fen = "4k3/8/6p1/7Q/8/8/8/4K3 w - - 0 1"
        val pos = FenCodec.parse(fen)
        val badMove = MoveGenerator.fromUci(pos, "h5h6")!!
        val after = MoveGenerator.applyMove(pos, badMove)
        val eval = MoveEvaluation(
            ply = 21,
            san = "Qh6",
            playedMoveUci = "h5h6",
            bestMoveUci = "h5e5",
            quality = MoveQuality.BLUNDER,
            winPctBefore = 95.0,
            winPctAfter = 45.0,
            winPctDrop = 50.0,
            evalAfterCp = -30,
            evalAfterMate = null,
            phase = GamePhase.ENDGAME,
            refutationPvUci = listOf("g6h5"),
            bestPvUci = listOf("h5e5")
        )
        val hangingExp = CoachNarrator.explain(pos, badMove, after, eval)
        assertTrue(hangingExp.titleVi.isNotBlank() && hangingExp.titleEn.isNotBlank())
        assertTrue(hangingExp.explanationVi.isNotBlank() && hangingExp.explanationEn.isNotBlank())

        // Missed mate-in-1
        val mateFen = "6k1/5ppp/8/8/8/8/5PPP/4R1K1 w - - 0 1"
        val mPos = FenCodec.parse(mateFen)
        val missMove = MoveGenerator.fromUci(mPos, "e1e2")!!
        val mAfter = MoveGenerator.applyMove(mPos, missMove)
        val mEval = MoveEvaluation(
            ply = 41,
            san = "Re2",
            playedMoveUci = "e1e2",
            bestMoveUci = "e1e8",
            quality = MoveQuality.MISS,
            winPctBefore = 100.0,
            winPctAfter = 55.0,
            winPctDrop = 45.0,
            evalAfterCp = 30,
            evalAfterMate = null,
            phase = GamePhase.ENDGAME,
            refutationPvUci = listOf("g8f8"),
            bestPvUci = listOf("e1e8"),
            missedMate = 1
        )
        val mateExp = CoachNarrator.explain(mPos, missMove, mAfter, mEval)
        assertTrue(mateExp.explanationVi.contains("chiếu hết", ignoreCase = true))
        assertTrue(mateExp.explanationEn.contains("mate", ignoreCase = true))
    }
}
