package com.chesscoach.app

import com.chesscoach.app.ui.play.PlayConfig
import com.chesscoach.app.ui.play.PlayViewModel
import com.chesscoach.core.chess.Color
import com.chesscoach.core.chess.FenCodec
import com.chesscoach.core.chess.MoveGenerator
import com.chesscoach.core.chess.Variant
import com.chesscoach.core.data.puzzles.PuzzlesRepository
import com.chesscoach.core.fsrs.FsrsCardState
import com.chesscoach.core.fsrs.FsrsRating
import com.chesscoach.core.fsrs.FsrsScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun puzzleEloAndFsrsGradingHelpersAreConsistent() {
        assertTrue(PuzzlesRepository.computeEloDelta(1200, 1400, solved = true) > 12)
        assertTrue(PuzzlesRepository.computeEloDelta(1200, 1400, solved = false) < 0)

        val today = 20_100L
        val card = FsrsCardState.newCard(today)
        val preview = FsrsScheduler.previewIntervals(card, today)
        assertTrue((preview[FsrsRating.EASY] ?: 0L) >= (preview[FsrsRating.GOOD] ?: 0L))
    }
}
