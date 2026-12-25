package com.chesscoach.core.engine

import com.chesscoach.core.chess.Chess960
import com.chesscoach.core.chess.FenCodec
import com.chesscoach.core.chess.MoveGenerator
import com.chesscoach.core.chess.Position
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

class ProcessUciEngineTest {

    private fun resolveStockfishPath(): File {
        val candidates = listOf(
            File("../.stockfish-cache/stockfish-linux-x64"),
            File(".stockfish-cache/stockfish-linux-x64")
        )
        return candidates.firstOrNull { it.exists() && it.canExecute() } ?: candidates.first()
    }

    @Test
    fun realStockfish19IdentifiesItselfAndSolvesMateIn1() = runBlocking {
        val bin = resolveStockfishPath()
        assumeTrue("Stockfish Linux x64 binary not present at ${bin.absolutePath}", bin.exists())

        ProcessUciEngine(bin.absolutePath).use { engine ->
            engine.start()
            val name = engine.engineName
            assertNotNull(name)
            assertTrue("Expected Stockfish 19, got $name", name!!.contains("Stockfish 19"))

            val matePos = "6k1/5ppp/8/8/8/8/5PPP/4R1K1 w - - 0 1"
            val result = engine.evaluatePosition(matePos, depth = 8, multiPv = 3, threads = 1, hashMb = 16)
            assertTrue(result.isFinished)
            assertEquals("e1e8", result.bestMoveUci)
            assertEquals(1, result.lines.first().scoreMate)
            assertTrue("Expected multiple PV lines", result.lines.size >= 2)
        }
    }

    @Test
    fun rapidSearchSwitchingDropsStaleResults() = runBlocking {
        val bin = resolveStockfishPath()
        assumeTrue(bin.exists())

        val fens = listOf(
            Position.INITIAL_FEN,
            "r1bqkbnr/pppp1ppp/2n5/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 2 3",
            "rnbqkb1r/pp2pppp/2p2n2/3p4/2PP4/5N2/PP2PPPP/RNBQKB1R w KQkq - 0 4",
            "6k1/5ppp/8/8/8/8/5PPP/4R1K1 w - - 0 1"
        )
        ProcessUciEngine(bin.absolutePath).use { engine ->
            engine.start()
            val lastFen = fens.last()
            for (i in 0 until fens.lastIndex) {
                // Start short rapid analysis and immediately supersede
                engine.evaluatePosition(fens[i], depth = 4, multiPv = 1, threads = 1, hashMb = 16)
            }
            val emitted = engine.analyze(
                lastFen,
                EngineConfig(depth = 6, multiPv = 2, threads = 1, hashMb = 16)
            ).toList()
            assertTrue(emitted.isNotEmpty())
            val finalItem = emitted.last()
            assertEquals(lastFen, finalItem.fen)
            assertTrue(finalItem.isFinished)
            assertTrue(emitted.all { it.fen == lastFen && it.generationId == finalItem.generationId })
            assertEquals("e1e8", finalItem.bestMoveUci)
        }
    }

    @Test
    fun chess960AndDualEnginePoolWorkConcurrently() = runBlocking {
        val bin = resolveStockfishPath()
        assumeTrue(bin.exists())

        val pos960 = Chess960.positionForId(100)
        val fen960 = FenCodec.toFen(pos960)

        EnginePool({ bin.absolutePath }).use { pool ->
            val p1 = pool.primaryEngine()
            val p2 = pool.secondaryEngine()
            val d1 = async {
                p1.bestMove(
                    fen960,
                    EngineConfig(depth = 6, multiPv = 1, threads = 1, hashMb = 16, chess960 = true)
                )
            }
            val d2 = async {
                p2.bestMove(
                    Position.INITIAL_FEN,
                    EngineConfig(depth = 6, multiPv = 1, threads = 1, hashMb = 16, chess960 = false)
                )
            }
            val r1 = d1.await()
            val r2 = d2.await()
            assertNotNull(r1.bestMoveUci)
            assertNotNull(MoveGenerator.fromUci(pos960, r1.bestMoveUci!!))
            assertNotNull(r2.bestMoveUci)
            assertNotNull(MoveGenerator.fromUci(Position.initial(), r2.bestMoveUci!!))
            pool.releaseSecondary()
        }
    }
}
