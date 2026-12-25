package com.chesscoach.core.data.puzzles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.sql.DriverManager
import java.util.zip.GZIPInputStream

class PuzzlesDbIntegrityTest {

    private fun resolvePuzzlesGz(): File {
        val candidates = listOf(
            File("../app/src/main/assets/puzzles.db.gz"),
            File("app/src/main/assets/puzzles.db.gz")
        )
        return candidates.firstOrNull { it.exists() } ?: candidates.first()
    }

    @Test
    fun verifies50kPuzzlesSpreadMotifsAndFastIndexedQueries() {
        val gz = resolvePuzzlesGz()
        assumeTrue("puzzles.db.gz not generated yet at ${gz.absolutePath}", gz.exists())

        val tmp = File.createTempFile("puzzles_verify", ".db")
        try {
            GZIPInputStream(gz.inputStream()).use { input ->
                tmp.outputStream().use { out -> input.copyTo(out) }
            }
            Class.forName("org.sqlite.JDBC")
            DriverManager.getConnection("jdbc:sqlite:${tmp.absolutePath}").use { conn ->
                conn.createStatement().use { st ->
                    val count = st.executeQuery("SELECT COUNT(*) FROM puzzles").use { rs ->
                        rs.next(); rs.getInt(1)
                    }
                    assertTrue("Expected >= 50,000 puzzles, got $count", count >= 50_000)

                    st.executeQuery("SELECT MIN(rating), MAX(rating) FROM puzzles").use { rs ->
                        rs.next()
                        val minR = rs.getInt(1)
                        val maxR = rs.getInt(2)
                        assertTrue("Expected min rating <= 850, got $minR", minR <= 850)
                        assertTrue("Expected max rating >= 2700, got $maxR", maxR >= 2700)
                    }

                    val requiredMotifs = listOf(
                        PuzzleMotif.FORK,
                        PuzzleMotif.PIN,
                        PuzzleMotif.SKEWER,
                        PuzzleMotif.DISCOVERED_ATTACK,
                        PuzzleMotif.MATE_IN_1,
                        PuzzleMotif.MATE_IN_2,
                        PuzzleMotif.MATE_IN_3,
                        PuzzleMotif.BACK_RANK,
                        PuzzleMotif.SACRIFICE,
                        PuzzleMotif.DEFLECTION,
                        PuzzleMotif.TRAPPED_PIECE,
                        PuzzleMotif.ENDGAME
                    )
                    for (motif in requiredMotifs) {
                        val mCount = st.executeQuery(
                            "SELECT COUNT(*) FROM puzzles WHERE (theme_mask & ${motif.bit}) != 0"
                        ).use { rs -> rs.next(); rs.getInt(1) }
                        assertTrue("Expected >= 250 puzzles for ${motif.key}, got $mCount", mCount >= 250)
                    }
                }

                // Measure indexed query latency
                val startNs = System.nanoTime()
                conn.prepareStatement(
                    "SELECT id, fen, moves, rating FROM puzzles WHERE rating BETWEEN ? AND ? AND (theme_mask & ?) != 0 LIMIT 20"
                ).use { ps ->
                    ps.setInt(1, 1400)
                    ps.setInt(2, 1800)
                    ps.setInt(3, PuzzleMotif.FORK.bit)
                    ps.executeQuery().use { rs ->
                        var rows = 0
                        while (rs.next()) rows++
                        assertEquals(20, rows)
                    }
                }
                val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0
                assertTrue("Expected indexed query < 50ms, took ${elapsedMs}ms", elapsedMs < 50.0)
            }
        } finally {
            tmp.delete()
        }
    }

    @Test
    fun eloDeltaMovesCorrectly() {
        val win = PuzzlesRepository.computeEloDelta(1200, 1200, solved = true)
        val loss = PuzzlesRepository.computeEloDelta(1200, 1200, solved = false)
        assertEquals(12, win)
        assertEquals(-12, loss)
    }
}
