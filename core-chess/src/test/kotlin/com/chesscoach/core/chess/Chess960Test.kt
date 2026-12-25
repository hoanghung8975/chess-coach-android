package com.chesscoach.core.chess

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Chess960Test {

    @Test
    fun position518EqualsStandardInitialPosition() {
        val pos518 = Chess960.positionForId(518)
        val std = Position.initial()
        assertEquals(std.normalizedFenKey().substringBefore(' '), pos518.normalizedFenKey().substringBefore(' '))
        assertEquals(Piece(Color.WHITE, PieceType.ROOK), pos518.pieceAt(Square.fromAlgebraic("a1")!!))
        assertEquals(Piece(Color.WHITE, PieceType.KING), pos518.pieceAt(Square.fromAlgebraic("e1")!!))
    }

    @Test
    fun all960PositionsSatisfyFischerRules() {
        val seenPlacements = mutableSetOf<String>()
        for (id in 0..959) {
            val pos = Chess960.positionForId(id)
            val whiteBack = (0..7).map { pos.pieceAt(Square.of(it, 0)) }
            val blackBack = (0..7).map { pos.pieceAt(Square.of(it, 7)) }
            assertEquals("Mirrored back rank for id=$id", whiteBack.map { it?.type }, blackBack.map { it?.type })
            assertEquals(1, whiteBack.count { it?.type == PieceType.KING })
            assertEquals(1, whiteBack.count { it?.type == PieceType.QUEEN })
            assertEquals(2, whiteBack.count { it?.type == PieceType.ROOK })
            assertEquals(2, whiteBack.count { it?.type == PieceType.BISHOP })
            assertEquals(2, whiteBack.count { it?.type == PieceType.KNIGHT })

            val bishopFiles = whiteBack.mapIndexedNotNull { idx, p -> if (p?.type == PieceType.BISHOP) idx else null }
            assertTrue("Opposite bishops for id=$id", (bishopFiles[0] % 2) != (bishopFiles[1] % 2))

            val kingFile = whiteBack.indexOfFirst { it?.type == PieceType.KING }
            val rookFiles = whiteBack.mapIndexedNotNull { idx, p -> if (p?.type == PieceType.ROOK) idx else null }
            assertTrue("King between rooks for id=$id", kingFile in (rookFiles[0] + 1) until rookFiles[1])

            seenPlacements.add(pos.normalizedFenKey().substringBefore(' '))
        }
        assertEquals(960, seenPlacements.size)
    }

    @Test
    fun chess960TrickyCastlingKingOnF1RookOnG1() {
        val fen = "4k3/8/8/8/8/8/8/5KR1 w G - 0 1"
        val pos = FenCodec.parse(fen, Variant.CHESS960)
        val legal = MoveGenerator.generateLegalMoves(pos)
        val castle = legal.firstOrNull { it.isCastle && it.castleRookFrom == Square.fromAlgebraic("g1") }
        assertNotNull("Expected O-O castling move for King f1 / Rook g1", castle)
        assertEquals("O-O", SanCodec.toSan(pos, castle!!))
        assertEquals("f1g1", MoveGenerator.toUci(castle, Variant.CHESS960))
        val after = MoveGenerator.applyMove(pos, castle)
        assertEquals(Piece(Color.WHITE, PieceType.KING), after.pieceAt(Square.fromAlgebraic("g1")!!))
        assertEquals(Piece(Color.WHITE, PieceType.ROOK), after.pieceAt(Square.fromAlgebraic("f1")!!))
        assertEquals(fen, FenCodec.toFen(pos))
    }

    @Test
    fun chess960QueensideKingOnB1RookOnA1() {
        val fen = "rk6/8/8/8/8/8/8/RK6 w Aa - 0 1"
        val pos = FenCodec.parse(fen, Variant.CHESS960)
        val legal = MoveGenerator.generateLegalMoves(pos)
        val castle = legal.firstOrNull { it.isCastle && it.castleRookFrom == Square.fromAlgebraic("a1") }
        assertNotNull("Expected O-O-O castling move for King b1 / Rook a1", castle)
        assertEquals("O-O-O", SanCodec.toSan(pos, castle!!))
        val after = MoveGenerator.applyMove(pos, castle)
        assertEquals(Piece(Color.WHITE, PieceType.KING), after.pieceAt(Square.fromAlgebraic("c1")!!))
        assertEquals(Piece(Color.WHITE, PieceType.ROOK), after.pieceAt(Square.fromAlgebraic("d1")!!))
    }

    @Test
    fun chess960CannotCastleWhenRookPinExposesKingAlongRank1() {
        // White King on e1, White Rook on f1, Black Rook on h1 -> f1 rook is pinned to e1 along rank 1!
        val fen = "4k3/8/8/8/8/8/8/4KR1r w F - 0 1"
        val pos = FenCodec.parse(fen, Variant.CHESS960)
        val castles = MoveGenerator.generateLegalMoves(pos).filter { it.isCastle }
        assertFalse("Pinned rook on rank 1 must not allow castling into check", castles.isNotEmpty())
    }
}
