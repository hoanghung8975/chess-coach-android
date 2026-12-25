package com.chesscoach.core.chess

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PerftTest {

    private fun perft(pos: Position, depth: Int): Long {
        if (depth == 0) return 1L
        val moves = MoveGenerator.generateLegalMoves(pos)
        if (depth == 1) return moves.size.toLong()
        var nodes = 0L
        for (move in moves) {
            nodes += perft(MoveGenerator.applyMove(pos, move), depth - 1)
        }
        return nodes
    }

    @Test
    fun initialPositionPerftDepth1to4() {
        val start = Position.initial()
        assertEquals(20L, perft(start, 1))
        assertEquals(400L, perft(start, 2))
        assertEquals(8902L, perft(start, 3))
        assertEquals(197281L, perft(start, 4))
    }

    @Test
    fun kiwipetePerftDepth1to3() {
        val pos = FenCodec.parse("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1")
        assertEquals(48L, perft(pos, 1))
        assertEquals(2039L, perft(pos, 2))
        assertEquals(97862L, perft(pos, 3))
    }

    @Test
    fun enPassantPinPositionPerftDepth1to4() {
        val pos = FenCodec.parse("8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1")
        assertEquals(14L, perft(pos, 1))
        assertEquals(191L, perft(pos, 2))
        assertEquals(2812L, perft(pos, 3))
        assertEquals(43238L, perft(pos, 4))
    }

    @Test
    fun drawDetectionAndCheckmate() {
        val scholarsMate = FenCodec.parse("r1bqkb1r/pppp1Qpp/2n2n2/4p3/2B1P3/8/PPPP1PPP/RNB1K1NR b KQkq - 0 4")
        assertEquals(GameStatus.CHECKMATE, MoveGenerator.gameStatus(scholarsMate))

        val stalemate = FenCodec.parse("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1")
        assertEquals(GameStatus.STALEMATE, MoveGenerator.gameStatus(stalemate))

        val fiftyMove = FenCodec.parse("8/8/4k3/8/8/4K3/4R3/8 w - - 100 60")
        assertEquals(GameStatus.DRAW_FIFTY_MOVE, MoveGenerator.gameStatus(fiftyMove))

        val kbVsK = FenCodec.parse("8/8/4k3/8/8/4K3/4B3/8 w - - 0 1")
        assertTrue(kbVsK.isInsufficientMaterial())
        assertEquals(GameStatus.DRAW_INSUFFICIENT_MATERIAL, MoveGenerator.gameStatus(kbVsK))

        val knVsK = FenCodec.parse("8/8/4k3/8/8/4K3/4N3/8 w - - 0 1")
        assertTrue(knVsK.isInsufficientMaterial())

        val krVsK = FenCodec.parse("8/8/4k3/8/8/4K3/4R3/8 w - - 0 1")
        assertFalse(krVsK.isInsufficientMaterial())

        val h = Position.initial().zobristHash
        assertEquals(GameStatus.DRAW_THREEFOLD, MoveGenerator.gameStatus(Position.initial(), listOf(h, 123L, h, 456L, h)))
    }
}
