package com.chesscoach.app.ui.learn

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chesscoach.core.chess.FenCodec
import com.chesscoach.core.chess.Move
import com.chesscoach.core.chess.MoveGenerator
import com.chesscoach.core.chess.Position
import com.chesscoach.core.data.content.ContentRepository
import com.chesscoach.core.data.content.Lesson
import com.chesscoach.core.data.content.OpeningGuide
import com.chesscoach.core.data.content.OpeningTrap
import com.chesscoach.core.data.db.FsrsCardEntity
import com.chesscoach.core.data.db.FsrsDao
import com.chesscoach.core.data.db.LessonProgressDao
import com.chesscoach.core.data.db.LessonProgressEntity
import com.chesscoach.core.data.db.OpeningStatsRow
import com.chesscoach.core.data.repository.GameRepository
import com.chesscoach.core.fsrs.FsrsCardState
import com.chesscoach.core.fsrs.FsrsRating
import com.chesscoach.core.fsrs.FsrsScheduler
import com.chesscoach.core.fsrs.FsrsState
import com.chesscoach.core.opening.EcoEntry
import com.chesscoach.core.review.MoveQuality
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class LearnUiState(
    val selectedTab: Int = 0, // 0 Lessons, 1 Openings, 2 Traps & FSRS
    val lessons: List<Lesson> = emptyList(),
    val lessonProgress: Map<String, LessonProgressEntity> = emptyMap(),
    val activeLesson: Lesson? = null,
    val activeExerciseIdx: Int = 0,
    val lessonPosition: Position? = null,
    val lessonLastMove: Move? = null,
    val lessonLastMoveQuality: MoveQuality? = null,
    val lessonFeedbackCorrect: Boolean? = null,
    val lessonShowHint: Boolean = false,
    val guides: List<OpeningGuide> = emptyList(),
    val ecoEntries: List<EcoEntry> = emptyList(),
    val ecoSearchQuery: String = "",
    val activeGuide: OpeningGuide? = null,
    val activeVariationId: String? = null, // null = main line
    val guidePly: Int = 0,
    val guidePersonalStats: OpeningStatsRow = OpeningStatsRow(0, 0, 0, 0),
    val guideAddedToast: Boolean = false,
    val traps: List<OpeningTrap> = emptyList(),
    val activeTrap: OpeningTrap? = null,
    val trapShowRefutation: Boolean = false,
    val trapPly: Int = 0,
    val dueCards: List<FsrsCardEntity> = emptyList(),
    val masteredCount: Int = 0,
    val reviewingFsrs: Boolean = false,
    val fsrsCardIndex: Int = 0,
    val fsrsPosition: Position? = null,
    val fsrsLastMove: Move? = null,
    val fsrsLastMoveQuality: MoveQuality? = null,
    val fsrsWrongAttempts: Int = 0,
    val fsrsUsedHint: Boolean = false,
    val fsrsCardSolved: Boolean = false,
    val fsrsStartTimeMs: Long = 0L
)

class LearnViewModel(
    private val contentRepository: ContentRepository,
    private val fsrsDao: FsrsDao,
    private val lessonProgressDao: LessonProgressDao,
    private val gameRepository: GameRepository
) : ViewModel() {

    private val _state = MutableStateFlow(LearnUiState())
    val state: StateFlow<LearnUiState> = _state.asStateFlow()

    private var exerciseAnimJob: Job? = null

    init {
        viewModelScope.launch {
            val lessons = runCatching { contentRepository.lessons() }.getOrDefault(emptyList())
            val guides = runCatching { contentRepository.openingGuides() }.getOrDefault(emptyList())
            val traps = runCatching { contentRepository.openingTraps() }.getOrDefault(emptyList())
            val eco = runCatching { contentRepository.ecoEntries() }.getOrDefault(emptyList())
            _state.update { it.copy(lessons = lessons, guides = guides, traps = traps, ecoEntries = eco) }
        }
        viewModelScope.launch {
            lessonProgressDao.observeAll().collect { rows ->
                _state.update { it.copy(lessonProgress = rows.associateBy { r -> r.lessonId }) }
            }
        }
        val today = LocalDate.now().toEpochDay()
        viewModelScope.launch {
            fsrsDao.observeDueCards(today).collect { cards ->
                _state.update { st ->
                    val nextCard = cards.getOrNull(st.fsrsCardIndex)
                    val nextPos = if (st.reviewingFsrs && !st.fsrsCardSolved && st.fsrsPosition == null && nextCard != null) {
                        runCatching { FenCodec.parse(nextCard.fen) }.getOrNull()
                    } else st.fsrsPosition
                    st.copy(dueCards = cards, fsrsPosition = nextPos)
                }
            }
        }
        viewModelScope.launch {
            fsrsDao.observeMasteredCount().collect { count ->
                _state.update { it.copy(masteredCount = count) }
            }
        }
    }

    fun selectTab(tab: Int) {
        exerciseAnimJob?.cancel()
        _state.update {
            it.copy(
                selectedTab = tab,
                activeLesson = null,
                lessonPosition = null,
                lessonLastMove = null,
                lessonLastMoveQuality = null,
                activeGuide = null,
                activeTrap = null,
                reviewingFsrs = false,
                fsrsPosition = null,
                fsrsLastMove = null,
                fsrsLastMoveQuality = null
            )
        }
    }

    // --- Lessons ---
    fun openLesson(lesson: Lesson) {
        exerciseAnimJob?.cancel()
        val firstEx = lesson.exercises.firstOrNull()
        val startPos = firstEx?.let { runCatching { FenCodec.parse(it.fen) }.getOrNull() }
        _state.update {
            it.copy(
                activeLesson = lesson,
                activeExerciseIdx = 0,
                lessonPosition = startPos,
                lessonLastMove = null,
                lessonLastMoveQuality = null,
                lessonFeedbackCorrect = null,
                lessonShowHint = false
            )
        }
    }

    fun closeLesson() {
        exerciseAnimJob?.cancel()
        _state.update {
            it.copy(activeLesson = null, lessonPosition = null, lessonLastMove = null, lessonLastMoveQuality = null)
        }
    }

    fun showLessonHint() = _state.update { it.copy(lessonShowHint = true) }

    fun submitLessonMove(move: Move) {
        val lesson = _state.value.activeLesson ?: return
        val ex = lesson.exercises.getOrNull(_state.value.activeExerciseIdx) ?: return
        exerciseAnimJob?.cancel()
        val basePos = FenCodec.parse(ex.fen)
        val afterPos = MoveGenerator.applyMove(basePos, move)
        val uci = MoveGenerator.toUci(move, basePos.variant)
        val ok = uci in ex.acceptedMovesUci

        if (ok) {
            _state.update {
                it.copy(
                    lessonPosition = afterPos,
                    lessonLastMove = move,
                    lessonLastMoveQuality = MoveQuality.BEST,
                    lessonFeedbackCorrect = true
                )
            }
            val doneCount = (_state.value.activeExerciseIdx + 1).coerceAtMost(lesson.exercises.size)
            viewModelScope.launch {
                val existing = _state.value.lessonProgress[lesson.id]?.completedExercises ?: 0
                val best = maxOf(existing, doneCount)
                lessonProgressDao.upsert(
                    LessonProgressEntity(
                        lessonId = lesson.id,
                        completedExercises = best,
                        totalExercises = lesson.exercises.size,
                        completedAt = if (best >= lesson.exercises.size) System.currentTimeMillis() else null
                    )
                )
            }
        } else {
            // Animate attempted wrong move, hold briefly with red badge, then smoothly glide back.
            _state.update {
                it.copy(
                    lessonPosition = afterPos,
                    lessonLastMove = move,
                    lessonLastMoveQuality = MoveQuality.BLUNDER,
                    lessonFeedbackCorrect = false
                )
            }
            exerciseAnimJob = viewModelScope.launch {
                delay(380)
                val returnMove = if (basePos.pieceAt(move.from) != null) Move(move.to, move.from) else null
                _state.update {
                    it.copy(
                        lessonPosition = basePos,
                        lessonLastMove = returnMove,
                        lessonLastMoveQuality = null
                    )
                }
                delay(230)
                _state.update { it.copy(lessonLastMove = null) }
            }
        }
    }

    fun nextLessonExercise() {
        exerciseAnimJob?.cancel()
        val lesson = _state.value.activeLesson ?: return
        val nextIdx = _state.value.activeExerciseIdx + 1
        if (nextIdx < lesson.exercises.size) {
            val nextPos = runCatching { FenCodec.parse(lesson.exercises[nextIdx].fen) }.getOrNull()
            _state.update {
                it.copy(
                    activeExerciseIdx = nextIdx,
                    lessonPosition = nextPos,
                    lessonLastMove = null,
                    lessonLastMoveQuality = null,
                    lessonFeedbackCorrect = null,
                    lessonShowHint = false
                )
            }
        } else {
            _state.update {
                it.copy(activeLesson = null, lessonPosition = null, lessonLastMove = null, lessonLastMoveQuality = null)
            }
        }
    }

    // --- Openings ---
    fun updateEcoSearch(q: String) = _state.update { it.copy(ecoSearchQuery = q) }

    fun openGuide(guide: OpeningGuide) {
        _state.update {
            it.copy(activeGuide = guide, activeVariationId = null, guidePly = 0, guideAddedToast = false)
        }
        refreshGuideStats()
    }

    fun closeGuide() = _state.update { it.copy(activeGuide = null) }

    fun selectVariation(variationId: String?) {
        val guide = _state.value.activeGuide ?: return
        val branchPly = if (variationId == null) 0 else {
            guide.alternatives.firstOrNull { it.id == variationId }?.branchFromPly ?: 0
        }
        _state.update { it.copy(activeVariationId = variationId, guidePly = branchPly) }
        refreshGuideStats()
    }

    fun stepGuide(delta: Int) {
        val guide = _state.value.activeGuide ?: return
        val maxPly = activeGuideMoves(guide, _state.value.activeVariationId).size
        val next = (_state.value.guidePly + delta).coerceIn(0, maxPly)
        _state.update { it.copy(guidePly = next) }
        refreshGuideStats()
    }

    fun activeGuideMoves(guide: OpeningGuide, variationId: String?): List<com.chesscoach.core.data.content.GuideMove> {
        if (variationId == null) return guide.mainLine
        val alt = guide.alternatives.firstOrNull { it.id == variationId } ?: return guide.mainLine
        return guide.mainLine.take(alt.branchFromPly) + alt.moves
    }

    fun positionForGuide(): Position {
        val guide = _state.value.activeGuide ?: return Position.initial()
        val moves = activeGuideMoves(guide, _state.value.activeVariationId)
        var pos = Position.initial()
        for (m in moves.take(_state.value.guidePly)) {
            val mv = MoveGenerator.fromUci(pos, m.uci) ?: break
            pos = MoveGenerator.applyMove(pos, mv)
        }
        return pos
    }

    private fun refreshGuideStats() {
        val pos = positionForGuide()
        viewModelScope.launch {
            val stats = runCatching { gameRepository.openingStatsForPosition(pos) }
                .getOrDefault(OpeningStatsRow(0, 0, 0, 0))
            _state.update { it.copy(guidePersonalStats = stats) }
        }
    }

    fun addActiveGuideToFsrs() {
        val guide = _state.value.activeGuide ?: return
        viewModelScope.launch {
            contentRepository.addOpeningGuideToFsrs(guide)
            _state.update { it.copy(guideAddedToast = true) }
        }
    }

    // --- Traps ---
    fun openTrap(trap: OpeningTrap) {
        _state.update { it.copy(activeTrap = trap, trapShowRefutation = false, trapPly = trap.setupMovesUci.size) }
    }

    fun closeTrap() = _state.update { it.copy(activeTrap = null) }

    fun toggleTrapMode(showRefutation: Boolean) {
        val trap = _state.value.activeTrap ?: return
        _state.update { it.copy(trapShowRefutation = showRefutation, trapPly = trap.setupMovesUci.size) }
    }

    fun stepTrap(delta: Int) {
        val trap = _state.value.activeTrap ?: return
        val extra = if (_state.value.trapShowRefutation) trap.refutationMoves else trap.trapMoves
        val total = trap.setupMovesUci.size + extra.size
        _state.update { it.copy(trapPly = (it.trapPly + delta).coerceIn(0, total)) }
    }

    fun addTrapToFsrs(trap: OpeningTrap) {
        viewModelScope.launch {
            contentRepository.addTrapToFsrs(trap)
        }
    }

    // --- FSRS Queue ---
    fun startFsrsReview() {
        exerciseAnimJob?.cancel()
        val firstCard = _state.value.dueCards.firstOrNull() ?: return
        val startPos = runCatching { FenCodec.parse(firstCard.fen) }.getOrNull()
        _state.update {
            it.copy(
                reviewingFsrs = true,
                fsrsCardIndex = 0,
                fsrsPosition = startPos,
                fsrsLastMove = null,
                fsrsLastMoveQuality = null,
                fsrsWrongAttempts = 0,
                fsrsUsedHint = false,
                fsrsCardSolved = false,
                fsrsStartTimeMs = System.currentTimeMillis()
            )
        }
    }

    fun closeFsrsReview() {
        exerciseAnimJob?.cancel()
        _state.update {
            it.copy(reviewingFsrs = false, fsrsPosition = null, fsrsLastMove = null, fsrsLastMoveQuality = null)
        }
    }

    fun revealFsrsHint() = _state.update { it.copy(fsrsUsedHint = true) }

    fun submitFsrsMove(move: Move) {
        val st = _state.value
        val card = st.dueCards.getOrNull(st.fsrsCardIndex) ?: return
        exerciseAnimJob?.cancel()
        val basePos = runCatching { FenCodec.parse(card.fen) }.getOrNull() ?: return
        val afterPos = MoveGenerator.applyMove(basePos, move)
        val uci = MoveGenerator.toUci(move, basePos.variant)
        val expectedFirst = card.expectedMovesUci.split(',').firstOrNull()?.trim().orEmpty()
        if (uci == expectedFirst) {
            _state.update {
                it.copy(
                    fsrsPosition = afterPos,
                    fsrsLastMove = move,
                    fsrsLastMoveQuality = MoveQuality.BEST,
                    fsrsCardSolved = true
                )
            }
        } else {
            _state.update {
                it.copy(
                    fsrsPosition = afterPos,
                    fsrsLastMove = move,
                    fsrsLastMoveQuality = MoveQuality.BLUNDER,
                    fsrsWrongAttempts = it.fsrsWrongAttempts + 1
                )
            }
            exerciseAnimJob = viewModelScope.launch {
                delay(380)
                val returnMove = if (basePos.pieceAt(move.from) != null) Move(move.to, move.from) else null
                _state.update {
                    it.copy(
                        fsrsPosition = basePos,
                        fsrsLastMove = returnMove,
                        fsrsLastMoveQuality = null
                    )
                }
                delay(230)
                _state.update { it.copy(fsrsLastMove = null) }
            }
        }
    }

    fun gradeCurrentFsrsCard(rating: FsrsRating) {
        exerciseAnimJob?.cancel()
        val st = _state.value
        val card = st.dueCards.getOrNull(st.fsrsCardIndex) ?: return
        val today = LocalDate.now().toEpochDay()
        val domainCard = FsrsCardState(
            stability = card.stability,
            difficulty = card.difficulty,
            reps = card.reps,
            lapses = card.lapses,
            state = runCatching { FsrsState.valueOf(card.state) }.getOrDefault(FsrsState.NEW),
            dueEpochDay = card.dueEpochDay,
            lastReviewEpochDay = card.lastReviewEpochDay
        )
        val updated = FsrsScheduler.review(domainCard, rating, today)
        viewModelScope.launch {
            fsrsDao.upsert(
                card.copy(
                    stability = updated.stability,
                    difficulty = updated.difficulty,
                    reps = updated.reps,
                    lapses = updated.lapses,
                    state = updated.state.name,
                    dueEpochDay = updated.dueEpochDay,
                    lastReviewEpochDay = updated.lastReviewEpochDay
                )
            )
        }
        _state.update {
            it.copy(
                fsrsCardIndex = 0, // observed dueCards flow will drop graded card automatically
                fsrsPosition = null,
                fsrsLastMove = null,
                fsrsLastMoveQuality = null,
                fsrsWrongAttempts = 0,
                fsrsUsedHint = false,
                fsrsCardSolved = false,
                fsrsStartTimeMs = System.currentTimeMillis()
            )
        }
    }
}
