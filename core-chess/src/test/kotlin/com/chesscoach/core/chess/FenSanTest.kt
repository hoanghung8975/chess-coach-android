package com.chesscoach.core.chess

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FenSanTest {

    @Test
    fun fenRoundTripStandardAndValidation() {
        val startFen = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
        val pos = FenCodec.parse(startFen)
        assertEquals(startFen, FenCodec.toFen(pos))
        assertTrue(FenCodec.validateEditorPosition(pos).isValid)

        val missingKing = FenCodec.parse("8/8/8/8/8/8/4P3/4K3 w - - 0 1")
        assertFalse(FenCodec.validateEditorPosition(missingKing).isValid)

        val pawnOnBackRank = FenCodec.parse("4k1P1/8/8/8/8/8/8/4K3 w - - 0 1")
        assertFalse(FenCodec.validateEditorPosition(pawnOnBackRank).isValid)
    }

    @Test
    fun sanDisambiguationAndPromotion() {
        // Two knights can reach d2: Nb1 and Nf3
        val pos = FenCodec.parse("4k3/8/8/8/8/5N2/8/1N2K3 w - - 0 1")
        val move = MoveGenerator.fromUci(pos, "b1d2")!!
        assertEquals("Nbd2", SanCodec.toSan(pos, move))
        assertEquals(move, SanCodec.parseSan(pos, "Nbd2"))

        val promo = FenCodec.parse("4k3/P7/8/8/8/8/8/4K3 w - - 0 1")
        val qMove = MoveGenerator.fromUci(promo, "a7a8q")!!
        assertEquals("a8=Q+", SanCodec.toSan(promo, qMove))
        assertEquals(qMove, SanCodec.parseSan(promo, "a8=Q+"))
    }
}
