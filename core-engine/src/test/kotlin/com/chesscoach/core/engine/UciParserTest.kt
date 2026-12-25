package com.chesscoach.core.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UciParserTest {

    @Test
    fun parsesMultiPvCpAndMateAndBounds() {
        val cpLine = "info depth 14 seldepth 20 multipv 2 score cp 45 nodes 123456 nps 500000 pv e2e4 e7e5 g1f3"
        val ev1 = UciParser.parseLine(cpLine) as UciEvent.Info
        assertEquals(14, ev1.line.depth)
        assertEquals(2, ev1.line.multiPv)
        assertEquals(45, ev1.line.scoreCp)
        assertEquals(123456L, ev1.line.nodes)
        assertEquals(500000L, ev1.line.nps)
        assertEquals(listOf("e2e4", "e7e5", "g1f3"), ev1.line.pvUci)
        assertFalse(ev1.line.isBound)

        val mateLine = "info depth 10 multipv 1 score mate -2 lowerbound pv e1e2 f8e7"
        val ev2 = UciParser.parseLine(mateLine) as UciEvent.Info
        assertEquals(-2, ev2.line.scoreMate)
        assertTrue(ev2.line.isBound)

        val best = UciParser.parseLine("bestmove e2e4 ponder e7e5") as UciEvent.BestMove
        assertEquals("e2e4", best.moveUci)
        assertEquals("e7e5", best.ponderUci)

        val id = UciParser.parseLine("id name Stockfish 19") as UciEvent.IdName
        assertEquals("Stockfish 19", id.name)
        assertNotNull(UciParser.parseLine("uciok"))
        assertNotNull(UciParser.parseLine("readyok"))
    }
}
