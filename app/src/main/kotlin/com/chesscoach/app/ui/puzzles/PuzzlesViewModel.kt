package com.chesscoach.app.ui.puzzles

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chesscoach.core.chess.FenCodec
import com.chesscoach.core.chess.Move
import com.chesscoach.core.chess.MoveGenerator
import com.chesscoach.core.chess.Position
import com.chesscoach.core.data.db.PuzzleAttemptDao
import com.chesscoach.core.data.db.PuzzleAttemptEntity
import com.chesscoach.core.data.puzzles.Puzzle
import com.chesscoach.core.data.puzzles.PuzzleFilter
import com.chesscoach.core.data.puzzles.PuzzlesRepository
import com.chesscoach.core.data.repository.GameRepository
import com.chesscoach.core.data.settings.SettingsRepository
import com.chesscoach.core.review.MoveQuality
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class PuzzlePlayStatus { LOADING, PLAYING, WRONG_TRY, SOLVED, EMPTY }

data class PuzzlesUiState(
    val status: PuzzlePlayStatus = PuzzlePlayStatus.LOADING,
    val totalInDb: Int = 0,
    val filter: PuzzleFilter = PuzzleFilter(minRating = 800, maxRating = 3200),
    val currentPuzzle: Puzzle? = null,
    val position: Position = Position.initial(),
    val lastMove: Move? = null,
    val lastMoveQuality: MoveQuality? = null,
    val solutionStep: Int = 1, // move[0] is opponent's blunder setup move
    val userFlipped: Boolean = false,
    val hintLevel: Int = 0, // 0 none, 1 highlight from square, 2 show full arrow
    val hadWrongAttempt: Boolean = false,
    val savedToFsrs: Boolean = false,
    val lastDelta: Int? = null,
    val rating: Int = 1200,
    val streak: Int = 0
)

class PuzzlesViewModel(
    private val puzzlesRepository: PuzzlesRepository,
    private val attemptDao: PuzzleAttemptDao,
    private val settingsRepository: SettingsRepository,
    private val gameRepository: GameRepository
) : ViewModel() {

    private val _state = MutableStateFlow(PuzzlesUiState())
    val state: StateFlow<PuzzlesUiState> = _state.asStateFlow()

    private val sessionSeenIds = mutableSetOf<String>()
    private var animJob: Job? = null

    init {
        viewModelScope.launch {
            val settings = settingsRepository.settingsFlow.first()
            val total = runCatching { puzzlesRepository.totalCount() }.getOrDefault(0)
            _state.update {
                it.copy(
                    totalInDb = total,
                    rating = settings.puzzleRating,
                    streak = settings.puzzleStreak
                )
            }
            loadNextPuzzle()
        }
    }

    fun applyFilter(filter: PuzzleFilter) {
        _state.update { it.copy(filter = filter) }
        loadNextPuzzle()
    }

    fun loadNextPuzzle() {
        animJob?.cancel()
        viewModelScope.launch {
            _state.update {
                it.copy(
                    status = PuzzlePlayStatus.LOADING,
                    hintLevel = 0,
                    hadWrongAttempt = false,
                    savedToFsrs = false,
                    lastDelta = null,
                    lastMoveQuality = null
                )
            }
            val puzzle = runCatching {
                puzzlesRepository.queryRandomPuzzle(_state.value.filter, sessionSeenIds)
            }.getOrNull()
            if (puzzle == null || puzzle.movesUci.size < 2) {
                _state.update { it.copy(status = PuzzlePlayStatus.EMPTY, currentPuzzle = null) }
                return@launch
            }
            sessionSeenIds.add(puzzle.id)
            val basePos = FenCodec.parse(puzzle.fen)
            val setupMove = MoveGenerator.fromUci(basePos, puzzle.movesUci[0])
            val startPos = if (setupMove != null) MoveGenerator.applyMove(basePos, setupMove) else basePos
            val playerPlaysBlack = startPos.sideToMove == com.chesscoach.core.chess.Color.BLACK

            // Show position before opponent's blunder briefly, then smoothly animate the blunder.
            _state.update {
                it.copy(
                    status = PuzzlePlayStatus.PLAYING,
                    currentPuzzle = puzzle,
                    position = basePos,
                    lastMove = null,
                    lastMoveQuality = null,
                    solutionStep = 1,
                    userFlipped = playerPlaysBlack
                )
            }
            if (setupMove != null) {
                animJob = viewModelScope.launch {
                    delay(180)
                    _state.update { it.copy(position = startPos, lastMove = setupMove) }
                }
            }
        }
    }

    fun submitMove(move: Move) {
        val st = _state.value
        val puzzle = st.currentPuzzle ?: return
        if (st.status != PuzzlePlayStatus.PLAYING && st.status != PuzzlePlayStatus.WRONG_TRY) return
        val expectedUci = puzzle.movesUci.getOrNull(st.solutionStep) ?: return
        val playedUci = MoveGenerator.toUci(move, st.position.variant)
        animJob?.cancel()

        if (playedUci == expectedUci) {
            val afterUser = MoveGenerator.applyMove(st.position, move)
            val nextStep = st.solutionStep + 1
            if (nextStep >= puzzle.movesUci.size) {
                _state.update {
                    it.copy(
                        position = afterUser,
                        lastMove = move,
                        lastMoveQuality = MoveQuality.BEST,
                        solutionStep = nextStep,
                        status = PuzzlePlayStatus.SOLVED,
                        hintLevel = 0
                    )
                }
                recordResult(puzzle, solved = !st.hadWrongAttempt, usedHint = st.hintLevel > 0)
            } else {
                _state.update {
                    it.copy(
                        position = afterUser,
                        lastMove = move,
                        lastMoveQuality = MoveQuality.BEST,
                        solutionStep = nextStep,
                        status = PuzzlePlayStatus.PLAYING,
                        hintLevel = 0
                    )
                }
                animJob = viewModelScope.launch {
                    delay(350)
                    val oppUci = puzzle.movesUci.getOrNull(nextStep) ?: return@launch
                    val oppMove = MoveGenerator.fromUci(afterUser, oppUci) ?: return@launch
                    val afterOpp = MoveGenerator.applyMove(afterUser, oppMove)
                    _state.update {
                        it.copy(
                            position = afterOpp,
                            lastMove = oppMove,
                            lastMoveQuality = null,
                            solutionStep = nextStep + 1
                        )
                    }
                }
            }
        } else {
            val prevPos = st.position
            val prevLastMove = st.lastMove
            val afterWrong = MoveGenerator.applyMove(prevPos, move)
            _state.update {
                it.copy(
                    position = afterWrong,
                    lastMove = move,
                    lastMoveQuality = MoveQuality.BLUNDER,
                    status = PuzzlePlayStatus.WRONG_TRY,
                    hadWrongAttempt = true
                )
            }
            animJob = viewModelScope.launch {
                delay(380)
                val returnMove = if (prevPos.pieceAt(move.from) != null) Move(move.to, move.from) else null
                _state.update {
                    it.copy(
                        position = prevPos,
                        lastMove = returnMove,
                        lastMoveQuality = null
                    )
                }
                delay(230)
                _state.update { it.copy(lastMove = prevLastMove) }
            }
        }
    }

    fun requestHint() {
        _state.update { it.copy(hintLevel = (it.hintLevel + 1).coerceAtMost(2)) }
    }

    fun saveCurrentPuzzleToFsrs() {
        val st = _state.value
        val puzzle = st.currentPuzzle ?: return
        val basePos = FenCodec.parse(puzzle.fen)
        val setup = MoveGenerator.fromUci(basePos, puzzle.movesUci.firstOrNull().orEmpty())
        val afterSetupFen = if (setup != null) FenCodec.toFen(MoveGenerator.applyMove(basePos, setup)) else puzzle.fen
        viewModelScope.launch {
            gameRepository.savePuzzleMissToFsrs(
                puzzleId = puzzle.id,
                fen = afterSetupFen,
                solutionUci = puzzle.movesUci.drop(1),
                themes = puzzle.themes
            )
            _state.update { it.copy(savedToFsrs = true) }
        }
    }

    private fun recordResult(puzzle: Puzzle, solved: Boolean, usedHint: Boolean) {
        val st = _state.value
        val delta = PuzzlesRepository.computeEloDelta(st.rating, puzzle.rating, solved = solved && !usedHint)
        val newRating = (st.rating + delta).coerceIn(400, 3200)
        val today = LocalDate.now().toEpochDay()
        viewModelScope.launch {
            attemptDao.insert(
                PuzzleAttemptEntity(
                    puzzleId = puzzle.id,
                    rating = puzzle.rating,
                    solved = solved,
                    usedHint = usedHint,
                    timestamp = System.currentTimeMillis()
                )
            )
            settingsRepository.updatePuzzleStats(newRating, solved = solved, todayEpochDay = today)
            val updated = settingsRepository.settingsFlow.first()
            _state.update { it.copy(rating = updated.puzzleRating, streak = updated.puzzleStreak, lastDelta = delta) }
        }
    }
}
