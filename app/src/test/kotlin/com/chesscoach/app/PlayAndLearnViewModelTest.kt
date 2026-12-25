package com.chesscoach.app

import com.chesscoach.app.ui.analyze.ReviewSideFilter
import com.chesscoach.app.ui.analyze.applyEditorDrag
import com.chesscoach.app.ui.analyze.detectReviewSide
import com.chesscoach.app.ui.analyze.filterEvaluationsBySide
import com.chesscoach.app.ui.analyze.selectKeyMomentsForSide
import com.chesscoach.app.ui.play.PlayConfig
import com.chesscoach.app.ui.play.PlayViewModel
import com.chesscoach.core.chess.Color
import com.chesscoach.core.chess.FenCodec
import com.chesscoach.core.chess.MoveGenerator
import com.chesscoach.core.chess.PgnCodec
import com.chesscoach.core.chess.Position
import com.chesscoach.core.chess.Square
import com.chesscoach.core.chess.Variant
import com.chesscoach.core.data.puzzles.PuzzlesRepository
import com.chesscoach.core.fsrs.FsrsCardState
import com.chesscoach.core.fsrs.FsrsRating
import com.chesscoach.core.fsrs.FsrsScheduler
import com.chesscoach.core.review.GamePhase
import com.chesscoach.core.review.MoveEvaluation
import com.chesscoach.core.review.MoveQuality
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlayAndLearnViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun midGameHotSwapUndoResignAndContinueFromFen() {
        val vm = PlayViewModel(enginePool = null, gameRepository = null)
        vm.startNewGame(PlayConfig(whiteIsAi = false, blackIsAi = false, untimed = true, blunderAlert = false))

        val e4 = MoveGenerator.fromUci(vm.state.value.position, "e2e4")!!
        vm.onUserMove(e4)
        assertEquals(listOf("e4"), vm.state.value.movesSan)
        assertEquals(Color.BLACK, vm.state.value.position.sideToMove)

        // Hot-swap mid-game: hand Black over to AI without resetting board
        vm.updateControl(whiteIsAi = false, blackIsAi = true)
        assertFalse(vm.state.value.config.whiteIsAi)
        assertTrue(vm.state.value.config.blackIsAi)
        assertEquals(listOf("e4"), vm.state.value.movesSan)

        // Undo returns to start
        vm.undo()
        assertTrue(vm.state.value.movesSan.isEmpty())

        // Resign marks game ended
        vm.resign()
        assertEquals(Color.WHITE, vm.state.value.resignedBy)

        // Continue from custom FEN sets side & position
        val customFen = "rnbqkbnr/pppp1ppp/8/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R b KQkq - 1 2"
        vm.continueFromFen(customFen, Variant.STANDARD)
        assertEquals(Color.BLACK, vm.state.value.position.sideToMove)
        assertEquals(FenCodec.parse(customFen).normalizedFenKey(), vm.state.value.position.normalizedFenKey())
    }

    @Test
    fun undoAndNewMoveClearsStaleBranchAndExportsRoundTripPgn() {
        val vm = PlayViewModel(enginePool = null, gameRepository = null)
        vm.startNewGame(PlayConfig(whiteIsAi = false, blackIsAi = false, untimed = true, blunderAlert = false))

        vm.onUserMove(MoveGenerator.fromUci(vm.state.value.position, "e2e4")!!)
        vm.onUserMove(MoveGenerator.fromUci(vm.state.value.position, "e7e5")!!)
        vm.undo() // back to after 1.e4
        vm.onUserMove(MoveGenerator.fromUci(vm.state.value.position, "c7c5")!!)
        vm.onUserMove(MoveGenerator.fromUci(vm.state.value.position, "g1f3")!!)

        assertEquals(listOf("e4", "c5", "Nf3"), vm.state.value.movesSan)
        assertTrue(vm.hasMoves())
        assertEquals(3, vm.currentPly())

        val pgn = vm.exportCurrentGamePgn()
        val parsed = PgnCodec.parseSingle(pgn).getOrNull()
        assertNotNull(parsed)
        assertEquals(listOf("e4", "c5", "Nf3"), parsed!!.mainlineNodes().mapNotNull { it.san })
    }

    @Test
    fun defaultPlayGameExportsPlayerVsStockfishHeaders() {
        val vm = PlayViewModel(enginePool = null, gameRepository = null)
        val pgn = vm.exportCurrentGamePgn()
        val parsed = PgnCodec.parseSingle(pgn).getOrNull()
        assertNotNull(parsed)
        assertEquals("Player", parsed!!.headers["White"])
        assertEquals("Stockfish AI (1200)", parsed.headers["Black"])
    }

    @Test
    fun reviewSideDetectionAndKeyMomentFilteringSeparatePlayerFromAi() {
        assertEquals(ReviewSideFilter.WHITE, detectReviewSide("Player", "Stockfish AI (1200)"))
        assertEquals(ReviewSideFilter.BLACK, detectReviewSide("Stockfish AI (1500)", "Player"))
        assertEquals(ReviewSideFilter.BOTH, detectReviewSide("Alice", "Bob"))
        assertEquals(ReviewSideFilter.BOTH, detectReviewSide("Stockfish White", "Stockfish Black"))

        val evals = listOf(
            MoveEvaluation(
                ply = 1, san = "e4", playedMoveUci = "e2e4", bestMoveUci = "e2e4",
                quality = MoveQuality.BEST, winPctBefore = 50.0, winPctAfter = 50.0, winPctDrop = 0.0,
                evalAfterCp = 20, evalAfterMate = null, phase = GamePhase.OPENING,
                refutationPvUci = emptyList(), bestPvUci = emptyList(), isWhiteMove = true
            ),
            MoveEvaluation(
                ply = 2, san = "f6", playedMoveUci = "f7f6", bestMoveUci = "e7e5",
                quality = MoveQuality.BLUNDER, winPctBefore = 50.0, winPctAfter = 20.0, winPctDrop = 30.0,
                evalAfterCp = 300, evalAfterMate = null, phase = GamePhase.OPENING,
                refutationPvUci = emptyList(), bestPvUci = emptyList(), isWhiteMove = false
            ),
            MoveEvaluation(
                ply = 3, san = "a3", playedMoveUci = "a2a3", bestMoveUci = "d2d4",
                quality = MoveQuality.MISTAKE, winPctBefore = 80.0, winPctAfter = 62.0, winPctDrop = 18.0,
                evalAfterCp = 90, evalAfterMate = null, phase = GamePhase.OPENING,
                refutationPvUci = emptyList(), bestPvUci = emptyList(), isWhiteMove = true
            )
        )

        val whiteOnly = filterEvaluationsBySide(evals, ReviewSideFilter.WHITE)
        assertEquals(listOf(1, 3), whiteOnly.map { it.ply })

        val whiteMoments = selectKeyMomentsForSide(evals, ReviewSideFilter.WHITE)
        assertEquals(listOf(3), whiteMoments.map { it.ply })

        val blackMoments = selectKeyMomentsForSide(evals, ReviewSideFilter.BLACK)
        assertEquals(listOf(2), blackMoments.map { it.ply })

        val bothMoments = selectKeyMomentsForSide(evals, ReviewSideFilter.BOTH)
        assertEquals(listOf(2, 3), bothMoments.map { it.ply })
    }

    @Test
    fun editorDragMovesAndOffBoardDeletesPiece() {
        val board = Position.initial().boardCopy()
        val e2 = Square.fromAlgebraic("e2")!!
        val e4 = Square.fromAlgebraic("e4")!!
        val pawnCode = board[e2.index]
        assertTrue(pawnCode != 0)

        val moved = applyEditorDrag(board, e2, e4)
        assertNotNull(moved)
        assertEquals(0, moved!![e2.index])
        assertEquals(pawnCode, moved[e4.index])

        val deleted = applyEditorDrag(moved, e4, null)
        assertNotNull(deleted)
        assertEquals(0, deleted!![e4.index])
    }

    @Test
    fun puzzleEloAndFsrsGradingHelpersAreConsistent() {
        assertTrue(PuzzlesRepository.computeEloDelta(1200, 1400, solved = true) > 12)
        assertTrue(PuzzlesRepository.computeEloDelta(1200, 1400, solved = false) < 0)

        val today = 20_100L
        val card = FsrsCardState.newCard(today)
        val preview = FsrsScheduler.previewIntervals(card, today)
        assertTrue((preview[FsrsRating.EASY] ?: 0L) >= (preview[FsrsRating.GOOD] ?: 0L))
    }
}
