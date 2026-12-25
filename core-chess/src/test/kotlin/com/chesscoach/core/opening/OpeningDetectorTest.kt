package com.chesscoach.core.opening

import com.chesscoach.core.chess.GameTree
import com.chesscoach.core.chess.MoveGenerator
import com.chesscoach.core.chess.Position
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class OpeningDetectorTest {

    @Test
    fun detectsExactAndTransposedOpenings() {
        val entries = listOf(
            EcoEntry("C20", "King's Pawn Game", "1. e4 e5"),
            EcoEntry("C40", "King's Knight Opening", "1. e4 e5 2. Nf3"),
            EcoEntry("C50", "Italian Game", "1. e4 e5 2. Nf3 Nc6 3. Bc4"),
            EcoEntry("D02", "London System", "1. d4 d5 2. Nf3 Nf6 3. Bf4")
        )
        val detector = OpeningDetector.fromEntries(entries)
        val italian = detector.detectByUci(listOf("e2e4", "e7e5", "g1f3", "b8c6", "f1c4", "g8f6"))
        assertNotNull(italian)
        assertEquals("C50", italian!!.eco)
        assertEquals("Italian Game", italian.name)

        // Transposition into London System (1. d4 Nf6 2. Bf4 d5 3. Nf3)
        val londonTransposed = detector.detectByUci(listOf("d2d4", "g8f6", "c1f4", "d7d5", "g1f3"))
        assertNotNull(londonTransposed)
        assertEquals("D02", londonTransposed!!.eco)

        val tree = GameTree.fromUciMoves(listOf("e2e4", "e7e5", "g1f3"))
        assertEquals("C40", detector.detect(tree.mainlineNodes())?.eco)
    }
}
