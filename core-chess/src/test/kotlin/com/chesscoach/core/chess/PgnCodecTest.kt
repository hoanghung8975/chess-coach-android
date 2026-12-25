package com.chesscoach.core.chess

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PgnCodecTest {

    @Test
    fun roundTripAnnotatedPgnWithNestedVariations() {
        val input = """
            [Event "Coach Test"]
            [Site "Local"]
            [Date "2026.12.25"]
            [Round "1"]
            [White "Alice"]
            [Black "Bob"]
            [Result "*"]

            1. e4 e5 (1... c5 2. Nf3 {Sicilian defense}) 2. Nf3 $1 {[%eval 0.25] Good developing move} *
        """.trimIndent()

        val result = PgnCodec.parseSingle(input)
        assertTrue("Expected PGN parse success: ${result.exceptionOrNull()}", result.isSuccess)
        val tree = result.getOrThrow()
        val main = tree.mainlineNodes()
        assertEquals(listOf("e4", "e5", "Nf3"), main.map { it.san })
        assertEquals(2, main[0].children.size)
        assertEquals("c5", main[0].children[1].san)
        assertEquals("Nf3", main[0].children[1].children[0].san)
        assertEquals("Sicilian defense", main[0].children[1].children[0].comment)
        assertEquals(listOf(1), main[2].nags)
        assertEquals(25, main[2].evalCp)
        assertTrue(main[2].comment.orEmpty().contains("Good developing move"))

        val exported = PgnCodec.export(tree, includeAnnotations = true)
        assertTrue(exported.contains("(1... c5 2. Nf3 {Sicilian defense})"))
        assertTrue(exported.contains("$1"))
        assertTrue(exported.contains("[%eval 0.25]"))

        val reparsed = PgnCodec.parseSingle(exported).getOrThrow()
        assertEquals(listOf("e4", "e5", "Nf3"), reparsed.mainlineNodes().map { it.san })
        assertEquals("Sicilian defense", reparsed.mainlineNodes()[0].children[1].children[0].comment)
    }

    @Test
    fun chess960PgnHeaderRoundTrip() {
        val pos = Chess960.positionForId(0)
        val fen = FenCodec.toFen(pos)
        val pgn = """
            [Event "Chess960 Match"]
            [Variant "Chess960"]
            [SetUp "1"]
            [FEN "$fen"]
            [Result "*"]

            1. e4 e5 *
        """.trimIndent()
        val tree = PgnCodec.parseSingle(pgn).getOrThrow()
        assertEquals(Variant.CHESS960, tree.rootPosition.variant)
        assertEquals(2, tree.mainlineNodes().size)
        val exported = PgnCodec.export(tree)
        assertTrue(exported.contains("""[Variant "Chess960"]"""))
        assertTrue(exported.contains("""[FEN "$fen"]"""))
    }

    @Test
    fun malformedPgnReturnsFailureGracefully() {
        val bad = "[Event \"Broken\"]\n1. e4 e5 2. IllegalMove999 * "
        val res = PgnCodec.parseSingle(bad)
        assertTrue(res.isFailure)

        val unclosed = "[Event \"Unclosed\"]\n1. e4 {unterminated comment"
        val res2 = PgnCodec.parseSingle(unclosed)
        assertTrue(res2.isFailure)

        val empty = "   "
        assertTrue(PgnCodec.parseSingle(empty).isFailure)
        assertNotNull(PgnCodec.parseMany("invalid garbage without moves"))
    }
}
