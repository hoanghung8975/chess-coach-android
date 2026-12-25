package com.chesscoach.app.ui.analyze

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chesscoach.core.ble.ChessnutProtocolCodec
import com.chesscoach.core.ble.ElectronicBoardController
import com.chesscoach.core.bot.BotProfile
import com.chesscoach.core.bot.BotStyle
import com.chesscoach.core.bot.CandidateLine
import com.chesscoach.core.bot.HumanBotSelector
import com.chesscoach.core.chess.Color
import com.chesscoach.core.chess.FenCodec
import com.chesscoach.core.chess.GameStatus
import com.chesscoach.core.chess.GameTree
import com.chesscoach.core.chess.Move
import com.chesscoach.core.chess.MoveGenerator
import com.chesscoach.core.chess.MoveNode
import com.chesscoach.core.chess.PgnCodec
import com.chesscoach.core.chess.Piece
import com.chesscoach.core.chess.Position
import com.chesscoach.core.chess.PositionValidationResult
import com.chesscoach.core.chess.SanCodec
import com.chesscoach.core.chess.Square
import com.chesscoach.core.chess.Variant
import com.chesscoach.core.data.content.ContentRepository
import com.chesscoach.core.data.remote.ExternalImportClient
import com.chesscoach.core.data.remote.ImportErrorType
import com.chesscoach.core.data.remote.ImportResult
import com.chesscoach.core.data.repository.GameRepository
import com.chesscoach.core.engine.EngineConfig
import com.chesscoach.core.engine.EngineLine
import com.chesscoach.core.engine.EnginePool
import com.chesscoach.core.review.GameReviewReport
import com.chesscoach.core.review.MoveClassifier
import com.chesscoach.core.review.MoveEvaluation
import com.chesscoach.core.review.MoveQuality
import com.chesscoach.core.review.PlyEvalInput
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AnalyzeMode { LIVE, REVIEW, TOOLS }
enum class ToolMode { BOARD_EDITOR, ENGINE_MATCH, IMPORT }

data class EngineMatchConfig(
    val whiteElo: Int = 2200,
    val whiteDepth: Int = 8,
    val whiteStyle: BotStyle = BotStyle.ATTACKING,
    val blackElo: Int = 2200,
    val blackDepth: Int = 8,
    val blackStyle: BotStyle = BotStyle.POSITIONAL,
    val chess960: Boolean = false
)

internal fun applyEditorDrag(board: IntArray, from: Square, to: Square?): IntArray? {
    val code = board[from.index]
    if (code == 0) return null
    val next = board.copyOf()
    next[from.index] = 0
    if (to != null) next[to.index] = code
    return next
}

enum class ReviewSideFilter { WHITE, BLACK, BOTH }

internal fun isAiPlayerName(name: String): Boolean {
    val trimmed = name.trim()
    return trimmed.contains("stockfish", ignoreCase = true) ||
        trimmed.startsWith("AI", ignoreCase = true) ||
        trimmed.contains("bot", ignoreCase = true)
}

internal fun detectReviewSide(whiteName: String, blackName: String): ReviewSideFilter {
    val whiteIsAi = isAiPlayerName(whiteName)
    val blackIsAi = isAiPlayerName(blackName)
    return when {
        !whiteIsAi && blackIsAi -> ReviewSideFilter.WHITE
        whiteIsAi && !blackIsAi -> ReviewSideFilter.BLACK
        else -> ReviewSideFilter.BOTH
    }
}

internal fun filterEvaluationsBySide(
    evals: List<MoveEvaluation>,
    side: ReviewSideFilter
): List<MoveEvaluation> = when (side) {
    ReviewSideFilter.WHITE -> evals.filter { it.isWhiteMove }
    ReviewSideFilter.BLACK -> evals.filter { !it.isWhiteMove }
    ReviewSideFilter.BOTH -> evals
}

internal fun selectKeyMomentsForSide(
    evals: List<MoveEvaluation>,
    side: ReviewSideFilter
): List<MoveEvaluation> =
    filterEvaluationsBySide(evals, side)
        .filter {
            it.quality in setOf(
                MoveQuality.BRILLIANT,
                MoveQuality.GREAT,
                MoveQuality.BLUNDER,
                MoveQuality.MISS,
                MoveQuality.MISTAKE
            )
        }
        .sortedByDescending {
            when (it.quality) {
                MoveQuality.BRILLIANT -> 25.0 + it.winPctDrop
                MoveQuality.GREAT -> 18.0 + it.winPctDrop
                else -> it.winPctDrop
            }
        }
        .take(8)
        .sortedBy { it.ply }

data class AnalyzeUiState(
    val mode: AnalyzeMode = AnalyzeMode.LIVE,
    val toolMode: ToolMode = ToolMode.BOARD_EDITOR,
    val position: Position = Position.initial(),
    val currentNodeId: Long = 0L,
    val lastMove: Move? = null,
    val flipped: Boolean = false,
    val openingName: String? = null,
    val mainlineNodes: List<MoveNode> = emptyList(),
    val currentChildren: List<MoveNode> = emptyList(),
    val activeBranchSan: List<Pair<Long, String>> = emptyList(),
    // Live engine settings
    val engineEnabled: Boolean = true,
    val depth: Int = 14,
    val threads: Int = 2,
    val hashMb: Int = 32,
    val multiPv: Int = 3,
    val currentDepth: Int = 0,
    val evalWhiteCp: Int? = 0,
    val evalWhiteMate: Int? = null,
    val lines: List<EngineLine> = emptyList(),
    val bestMoveArrow: Move? = null,
    val threatArrow: Move? = null,
    val bleOutOfSync: Boolean = false,
    // Coach Review
    val activeGameId: Long? = null,
    val whitePlayerName: String = "",
    val blackPlayerName: String = "",
    val reviewFocusSide: ReviewSideFilter = ReviewSideFilter.BOTH,
    val isReviewing: Boolean = false,
    val reviewCompletedPlies: Int = 0,
    val reviewTotalPlies: Int = 0,
    val reviewReport: GameReviewReport? = null,
    val whyBlunderEval: MoveEvaluation? = null,
    val whyBlunderStep: Int = 0,
    val retryQueue: List<MoveEvaluation> = emptyList(),
    val retryIndex: Int = 0,
    val retrySolved: Boolean = false,
    val retryWrong: Boolean = false,
    val retryClearedAll: Boolean = false,
    val savedFsrsPlies: Set<Int> = emptySet(),
    // Board Editor
    val editorBoard: IntArray = Position.initial().boardCopy(),
    val editorSide: Color = Color.WHITE,
    val editorWK: Boolean = true,
    val editorWQ: Boolean = true,
    val editorBK: Boolean = true,
    val editorBQ: Boolean = true,
    val editorSelectedPiece: Piece? = Piece(Color.WHITE, com.chesscoach.core.chess.PieceType.PAWN),
    val editorFenText: String = Position.INITIAL_FEN,
    val editorValidation: PositionValidationResult = PositionValidationResult(true),
    val editorEvalWhiteCp: Int? = 0,
    val editorEvalWhiteMate: Int? = null,
    // Engine vs Engine
    val matchConfig: EngineMatchConfig = EngineMatchConfig(),
    val matchRunning: Boolean = false,
    val matchPosition: Position = Position.initial(),
    val matchLastMove: Move? = null,
    val matchMovesSan: List<String> = emptyList(),
    val matchStatus: GameStatus = GameStatus.IN_PROGRESS,
    val matchEvalWhiteCp: Int? = 0,
    val matchEvalWhiteMate: Int? = null,
    // Import
    val isImporting: Boolean = false,
    val importMessage: String? = null,
    val importError: ImportErrorType? = null
) {
    override fun equals(other: Any?): Boolean = super.equals(other)
    override fun hashCode(): Int = super.hashCode()
}

class AnalyzeViewModel(
    private val enginePool: EnginePool?,
    private val gameRepository: GameRepository,
    private val contentRepository: ContentRepository,
    private val importClient: ExternalImportClient,
    private val bleController: ElectronicBoardController? = null
) : ViewModel() {

    private val _state = MutableStateFlow(AnalyzeUiState())
    val state: StateFlow<AnalyzeUiState> = _state.asStateFlow()

    private var tree = GameTree()
    private var currentNode: MoveNode = tree.rootNode
    private var analysisJob: Job? = null
    private var reviewJob: Job? = null
    private var editorEvalJob: Job? = null
    private var matchJob: Job? = null
    private var matchTree = GameTree()

    init {
        bleController?.let { ble ->
            viewModelScope.launch {
                ble.boardFenEvents.collect { placement ->
                    if (_state.value.mode == AnalyzeMode.LIVE) {
                        if (placement == _state.value.position.placementFen()) {
                            _state.update { it.copy(bleOutOfSync = false) }
                        } else {
                            val mv = ChessnutProtocolCodec.inferLegalMove(_state.value.position, placement)
                            if (mv != null) playMove(mv)
                            else _state.update { it.copy(bleOutOfSync = true) }
                        }
                    }
                }
            }
        }
        syncTreeState()
    }

    fun applyEngineDefaults(depth: Int, threads: Int, hashMb: Int, multiPv: Int) {
        _state.update { it.copy(depth = depth, threads = threads, hashMb = hashMb, multiPv = multiPv) }
    }

    fun setMode(mode: AnalyzeMode) {
        if (mode != AnalyzeMode.TOOLS) stopEngineMatch()
        _state.update { it.copy(mode = mode) }
        when (mode) {
            AnalyzeMode.LIVE -> startLiveAnalysisIfEnabled()
            AnalyzeMode.TOOLS -> {
                analysisJob?.cancel()
                if (_state.value.toolMode == ToolMode.BOARD_EDITOR) refreshEditorEval()
            }
            AnalyzeMode.REVIEW -> analysisJob?.cancel()
        }
    }

    fun setToolMode(tool: ToolMode) {
        if (tool != ToolMode.ENGINE_MATCH) stopEngineMatch()
        _state.update { it.copy(toolMode = tool) }
        if (tool == ToolMode.BOARD_EDITOR) refreshEditorEval()
    }

    fun toggleFlip() = _state.update { it.copy(flipped = !it.flipped) }

    fun toggleEngine() {
        val next = !_state.value.engineEnabled
        _state.update { it.copy(engineEnabled = next) }
        if (next) startLiveAnalysisIfEnabled() else {
            analysisJob?.cancel()
            viewModelScope.launch { enginePool?.stopAll() }
        }
    }

    fun updateLiveEngineConfig(depth: Int? = null, threads: Int? = null, hashMb: Int? = null, multiPv: Int? = null) {
        _state.update {
            it.copy(
                depth = depth ?: it.depth,
                threads = threads ?: it.threads,
                hashMb = hashMb ?: it.hashMb,
                multiPv = multiPv ?: it.multiPv
            )
        }
        if (_state.value.mode == AnalyzeMode.LIVE) startLiveAnalysisIfEnabled()
    }

    fun loadFen(fen: String, variant: Variant = Variant.STANDARD) {
        val pos = runCatching { FenCodec.parse(fen, variant) }.getOrNull() ?: return
        tree = GameTree(rootPosition = pos)
        currentNode = tree.rootNode
        _state.update {
            it.copy(
                mode = AnalyzeMode.LIVE,
                activeGameId = null,
                whitePlayerName = "",
                blackPlayerName = "",
                reviewFocusSide = ReviewSideFilter.BOTH,
                reviewReport = null,
                whyBlunderEval = null,
                retryQueue = emptyList(),
                savedFsrsPlies = emptySet(),
                bleOutOfSync = false
            )
        }
        syncTreeState()
        startLiveAnalysisIfEnabled()
    }

    fun loadGame(gameId: Long, openReview: Boolean, jumpToPly: Int? = null) {
        viewModelScope.launch {
            val entity = gameRepository.getGameById(gameId) ?: return@launch
            val parsed = PgnCodec.parseSingle(entity.annotatedPgn ?: entity.pgn).getOrNull() ?: return@launch
            val savedReview = gameRepository.getSavedReview(gameId)
            analysisJob?.cancel()
            reviewJob?.cancel()
            tree = parsed
            val main = tree.mainlineNodes()
            currentNode = if (jumpToPly != null) {
                main.firstOrNull { it.ply == jumpToPly } ?: main.lastOrNull() ?: tree.rootNode
            } else {
                main.lastOrNull() ?: tree.rootNode
            }
            val whiteName = parsed.headers["White"]?.takeIf { it.isNotBlank() } ?: entity.white
            val blackName = parsed.headers["Black"]?.takeIf { it.isNotBlank() } ?: entity.black
            val detectedSide = detectReviewSide(whiteName, blackName)
            _state.update {
                it.copy(
                    mode = if (openReview) AnalyzeMode.REVIEW else AnalyzeMode.LIVE,
                    activeGameId = gameId,
                    whitePlayerName = whiteName,
                    blackPlayerName = blackName,
                    reviewFocusSide = detectedSide,
                    flipped = detectedSide == ReviewSideFilter.BLACK,
                    reviewReport = savedReview,
                    reviewCompletedPlies = savedReview?.evaluations?.size ?: 0,
                    reviewTotalPlies = main.size,
                    whyBlunderEval = null,
                    retryQueue = emptyList(),
                    retryClearedAll = false,
                    savedFsrsPlies = emptySet()
                )
            }
            syncTreeState()
            if (openReview && savedReview == null && main.isNotEmpty()) {
                runCoachReview()
            } else if (!openReview) {
                startLiveAnalysisIfEnabled()
            }
        }
    }

    fun loadPgn(
        pgn: String,
        openReview: Boolean,
        jumpToPly: Int? = null,
        gameId: Long? = null,
        autoRunReview: Boolean = false
    ) {
        analysisJob?.cancel()
        reviewJob?.cancel()
        val parsed = PgnCodec.parseSingle(pgn).getOrNull() ?: return
        tree = parsed
        val main = tree.mainlineNodes()
        currentNode = if (jumpToPly != null) {
            main.firstOrNull { it.ply == jumpToPly } ?: main.lastOrNull() ?: tree.rootNode
        } else {
            main.lastOrNull() ?: tree.rootNode
        }
        val whiteName = parsed.headers["White"].orEmpty()
        val blackName = parsed.headers["Black"].orEmpty()
        val detectedSide = detectReviewSide(whiteName, blackName)
        _state.update {
            it.copy(
                mode = if (openReview) AnalyzeMode.REVIEW else AnalyzeMode.LIVE,
                activeGameId = gameId,
                whitePlayerName = whiteName,
                blackPlayerName = blackName,
                reviewFocusSide = detectedSide,
                flipped = detectedSide == ReviewSideFilter.BLACK,
                reviewReport = null,
                reviewCompletedPlies = 0,
                reviewTotalPlies = main.size,
                whyBlunderEval = null,
                retryQueue = emptyList(),
                retryClearedAll = false,
                savedFsrsPlies = emptySet(),
                bleOutOfSync = false
            )
        }
        syncTreeState()
        if (openReview && autoRunReview && main.isNotEmpty()) {
            runCoachReview()
        } else if (!openReview) {
            startLiveAnalysisIfEnabled()
        }
    }

    fun setReviewFocusSide(side: ReviewSideFilter) {
        _state.update { st ->
            st.copy(
                reviewFocusSide = side,
                retryClearedAll = false,
                flipped = when (side) {
                    ReviewSideFilter.WHITE -> false
                    ReviewSideFilter.BLACK -> true
                    ReviewSideFilter.BOTH -> st.flipped
                }
            )
        }
    }

    fun playMove(move: Move) {
        currentNode = tree.addMove(currentNode, move)
        syncTreeState()
        if (_state.value.mode == AnalyzeMode.LIVE) startLiveAnalysisIfEnabled()
    }

    fun playPvMove(pvUci: List<String>, upToIndex: Int) {
        var node = currentNode
        for (uci in pvUci.take(upToIndex + 1)) {
            val mv = MoveGenerator.fromUci(node.positionAfter, uci) ?: break
            node = tree.addMove(node, mv)
        }
        currentNode = node
        syncTreeState()
        if (_state.value.mode == AnalyzeMode.LIVE) startLiveAnalysisIfEnabled()
    }

    fun stepBack() {
        currentNode = currentNode.parent ?: tree.rootNode
        syncTreeState()
        if (_state.value.mode == AnalyzeMode.LIVE) startLiveAnalysisIfEnabled()
    }

    fun stepForward() {
        currentNode.mainChild?.let {
            currentNode = it
            syncTreeState()
            if (_state.value.mode == AnalyzeMode.LIVE) startLiveAnalysisIfEnabled()
        }
    }

    fun jumpToNodeId(nodeId: Long) {
        tree.findNodeById(nodeId)?.let {
            currentNode = it
            syncTreeState()
            if (_state.value.mode == AnalyzeMode.LIVE) startLiveAnalysisIfEnabled()
        }
    }

    fun jumpToPly(ply: Int) {
        val target = if (ply <= 0) tree.rootNode else tree.mainlineNodes().firstOrNull { it.ply == ply } ?: return
        currentNode = target
        syncTreeState()
        if (_state.value.mode == AnalyzeMode.LIVE) startLiveAnalysisIfEnabled()
    }

    fun promoteCurrentVariation() {
        tree.promoteVariation(currentNode)
        syncTreeState()
    }

    fun deleteCurrentVariation() {
        if (currentNode.isRoot) return
        currentNode = tree.deleteVariation(currentNode) ?: tree.rootNode
        syncTreeState()
        if (_state.value.mode == AnalyzeMode.LIVE) startLiveAnalysisIfEnabled()
    }

    private fun syncTreeState() {
        val pos = currentNode.positionAfter
        val path = tree.pathTo(currentNode)
        val main = tree.mainlineNodes()
        _state.update {
            it.copy(
                position = pos,
                currentNodeId = currentNode.id,
                lastMove = currentNode.move,
                mainlineNodes = main,
                currentChildren = currentNode.children.toList(),
                activeBranchSan = path.mapNotNull { n -> n.san?.let { san -> n.id to san } }
            )
        }
        viewModelScope.launch {
            val det = runCatching { contentRepository.openingDetector() }.getOrNull()
            val eco = det?.detect(path)
            _state.update { it.copy(openingName = eco?.let { e -> "${e.eco} • ${e.name}" }) }
        }
    }

    private fun startLiveAnalysisIfEnabled() {
        analysisJob?.cancel()
        val pool = enginePool ?: return
        val st = _state.value
        if (!st.engineEnabled || st.mode != AnalyzeMode.LIVE) return
        val pos = st.position
        val fen = FenCodec.toFen(pos)
        val cfg = EngineConfig(
            depth = st.depth,
            multiPv = st.multiPv,
            threads = st.threads,
            hashMb = st.hashMb,
            chess960 = pos.variant == Variant.CHESS960
        )
        analysisJob = viewModelScope.launch {
            runCatching {
                pool.primaryEngine().analyze(fen, cfg).collect { res ->
                    if (res.fen != fen || _state.value.position.zobristHash != pos.zobristHash) return@collect
                    val top = res.lines.firstOrNull()
                    val wCp = top?.scoreCp?.let { if (pos.sideToMove == Color.WHITE) it else -it }
                    val wMate = top?.scoreMate?.let { if (pos.sideToMove == Color.WHITE) it else -it }
                    val best = top?.pvUci?.firstOrNull()?.let { MoveGenerator.fromUci(pos, it) }
                    val threat = top?.pvUci?.getOrNull(1)?.let { rep ->
                        val b = best ?: return@let null
                        val next = MoveGenerator.applyMove(pos, b)
                        MoveGenerator.fromUci(next, rep)
                    }
                    _state.update {
                        it.copy(
                            currentDepth = res.depth,
                            evalWhiteCp = wCp,
                            evalWhiteMate = wMate,
                            lines = res.lines,
                            bestMoveArrow = best,
                            threatArrow = threat
                        )
                    }
                }
            }
        }
    }

    // --- Coach Game Review (Incremental & Persistable) ---
    fun runCoachReview() {
        val pool = enginePool ?: return
        val mainNodes = tree.mainlineNodes()
        if (mainNodes.isEmpty()) return
        reviewJob?.cancel()
        analysisJob?.cancel()

        val reviewDepth = _state.value.depth.coerceIn(10, 20)
        val threads = _state.value.threads
        val hash = _state.value.hashMb
        val is960 = tree.rootPosition.variant == Variant.CHESS960

        reviewJob = viewModelScope.launch {
            val gameId = _state.value.activeGameId ?: gameRepository.saveGame(tree, source = "Local").also { id ->
                _state.update { it.copy(activeGameId = id) }
            }
            _state.update {
                it.copy(
                    isReviewing = true,
                    reviewCompletedPlies = 0,
                    reviewTotalPlies = mainNodes.size,
                    mode = AnalyzeMode.REVIEW
                )
            }
            val detector = runCatching { contentRepository.openingDetector() }.getOrNull()
            val inputs = mutableListOf<PlyEvalInput>()

            var prevPos = tree.rootPosition
            var prevEval = runCatching {
                pool.primaryEngine().evaluatePosition(FenCodec.toFen(prevPos), reviewDepth, 2, is960, threads, hash)
            }.getOrNull()

            for ((idx, node) in mainNodes.withIndex()) {
                val move = node.move ?: break
                val afterPos = node.positionAfter
                val afterEval = runCatching {
                    pool.primaryEngine().evaluatePosition(FenCodec.toFen(afterPos), reviewDepth, 2, is960, threads, hash)
                }.getOrNull() ?: break

                val b1 = prevEval?.lines?.firstOrNull()
                val b2 = prevEval?.lines?.getOrNull(1)
                val opp = afterEval.lines.firstOrNull()
                val isBook = idx < 12 && detector?.isBookPosition(afterPos) == true

                val input = PlyEvalInput(
                    ply = node.ply,
                    positionBefore = prevPos,
                    playedMove = move,
                    positionAfter = afterPos,
                    evalBeforeBestCp = b1?.scoreCp,
                    evalBeforeBestMate = b1?.scoreMate,
                    evalBeforeSecondBestCp = b2?.scoreCp,
                    evalBeforeSecondBestMate = b2?.scoreMate,
                    bestMoveUci = prevEval?.bestMoveUci ?: b1?.pvUci?.firstOrNull().orEmpty(),
                    bestPvUci = b1?.pvUci.orEmpty(),
                    evalAfterCp = opp?.scoreCp?.let { -it },
                    evalAfterMate = opp?.scoreMate?.let { -it },
                    refutationPvUci = opp?.pvUci.orEmpty(),
                    isBookMove = isBook
                )
                inputs.add(input)
                val partialReport = MoveClassifier.buildReport(inputs)
                _state.update {
                    it.copy(
                        reviewCompletedPlies = idx + 1,
                        reviewReport = partialReport
                    )
                }
                gameRepository.saveReviewProgress(
                    gameId = gameId,
                    depth = reviewDepth,
                    completedPlies = idx + 1,
                    totalPlies = mainNodes.size,
                    report = partialReport,
                    originalTree = tree
                )
                prevPos = afterPos
                prevEval = afterEval
            }
            _state.update { it.copy(isReviewing = false) }
        }
    }

    fun cancelCoachReview() {
        reviewJob?.cancel()
        viewModelScope.launch { enginePool?.stopAll() }
        _state.update { it.copy(isReviewing = false) }
    }

    fun openWhyBlunder(ev: MoveEvaluation) {
        _state.update { it.copy(whyBlunderEval = ev, whyBlunderStep = 0) }
    }

    fun stepWhyBlunder(delta: Int) {
        val ev = _state.value.whyBlunderEval ?: return
        val maxStep = ev.refutationPvUci.size.coerceAtMost(6)
        _state.update { it.copy(whyBlunderStep = (it.whyBlunderStep + delta).coerceIn(0, maxStep)) }
    }

    fun closeWhyBlunder() = _state.update { it.copy(whyBlunderEval = null, whyBlunderStep = 0) }

    fun startRetryMistakes() {
        val report = _state.value.reviewReport ?: return
        val sideEvals = filterEvaluationsBySide(report.evaluations, _state.value.reviewFocusSide)
        val bad = sideEvals.filter {
            it.quality in setOf(MoveQuality.BLUNDER, MoveQuality.MISS, MoveQuality.MISTAKE)
        }
        if (bad.isEmpty()) {
            _state.update { it.copy(retryClearedAll = true) }
            return
        }
        _state.update {
            it.copy(retryQueue = bad, retryIndex = 0, retrySolved = false, retryWrong = false, retryClearedAll = false)
        }
    }

    fun submitRetryMove(move: Move) {
        val st = _state.value
        val cur = st.retryQueue.getOrNull(st.retryIndex) ?: return
        val pos = FenCodec.parse(cur.fenBefore)
        val uci = MoveGenerator.toUci(move, pos.variant)
        if (uci == cur.bestMoveUci) {
            _state.update { it.copy(retrySolved = true, retryWrong = false) }
        } else {
            _state.update { it.copy(retryWrong = true) }
        }
    }

    fun nextRetryMistake() {
        val st = _state.value
        if (st.retryIndex + 1 < st.retryQueue.size) {
            _state.update { it.copy(retryIndex = it.retryIndex + 1, retrySolved = false, retryWrong = false) }
        } else {
            _state.update { it.copy(retryQueue = emptyList(), retryClearedAll = true) }
        }
    }

    fun closeRetryMistakes() = _state.update { it.copy(retryQueue = emptyList()) }

    fun saveMistakeToFsrs(ev: MoveEvaluation) {
        val gameId = _state.value.activeGameId ?: 0L
        viewModelScope.launch {
            gameRepository.saveMistakeToFsrs(gameId, ev)
            _state.update { it.copy(savedFsrsPlies = it.savedFsrsPlies + ev.ply) }
        }
    }

    // --- Board Editor ---
    fun selectEditorPiece(piece: Piece?) = _state.update { it.copy(editorSelectedPiece = piece) }

    fun onEditorSquareTap(sq: Square) {
        val next = _state.value.editorBoard.copyOf()
        val sel = _state.value.editorSelectedPiece
        if (sel == null) {
            next[sq.index] = 0
        } else {
            val encoded = sel.encode()
            next[sq.index] = if (next[sq.index] == encoded) 0 else encoded
        }
        updateEditorPosition(board = next)
    }

    fun onEditorDragMove(from: Square, to: Square?) {
        val next = applyEditorDrag(_state.value.editorBoard, from, to) ?: return
        updateEditorPosition(board = next)
    }

    fun setEditorSide(side: Color) = updateEditorPosition(side = side)

    fun setEditorCastling(wk: Boolean? = null, wq: Boolean? = null, bk: Boolean? = null, bq: Boolean? = null) =
        updateEditorPosition(
            wk = wk ?: _state.value.editorWK,
            wq = wq ?: _state.value.editorWQ,
            bk = bk ?: _state.value.editorBK,
            bq = bq ?: _state.value.editorBQ
        )

    fun setEditorPreset(clear: Boolean) {
        val board = if (clear) IntArray(64) else Position.initial().boardCopy()
        updateEditorPosition(board = board, side = Color.WHITE, wk = !clear, wq = !clear, bk = !clear, bq = !clear)
    }

    fun applyEditorFenText(fen: String) {
        val parsed = runCatching { FenCodec.parse(fen) }.getOrNull() ?: run {
            _state.update { it.copy(editorValidation = PositionValidationResult(false, listOf("INVALID_FEN"))) }
            return
        }
        updateEditorPosition(
            board = parsed.boardCopy(),
            side = parsed.sideToMove,
            wk = parsed.castling.whiteKingsideFile != null,
            wq = parsed.castling.whiteQueensideFile != null,
            bk = parsed.castling.blackKingsideFile != null,
            bq = parsed.castling.blackQueensideFile != null
        )
    }

    private fun updateEditorPosition(
        board: IntArray = _state.value.editorBoard,
        side: Color = _state.value.editorSide,
        wk: Boolean = _state.value.editorWK,
        wq: Boolean = _state.value.editorWQ,
        bk: Boolean = _state.value.editorBK,
        bq: Boolean = _state.value.editorBQ
    ) {
        val rights = com.chesscoach.core.chess.CastlingRights(
            whiteKingsideFile = if (wk) 7 else null,
            whiteQueensideFile = if (wq) 0 else null,
            blackKingsideFile = if (bk) 7 else null,
            blackQueensideFile = if (bq) 0 else null
        )
        val pos = Position(board, side, rights, null, 0, 1)
        val valid = FenCodec.validateEditorPosition(pos)
        _state.update {
            it.copy(
                editorBoard = board,
                editorSide = side,
                editorWK = wk,
                editorWQ = wq,
                editorBK = bk,
                editorBQ = bq,
                editorFenText = FenCodec.toFen(pos),
                editorValidation = valid
            )
        }
        if (valid.isValid) refreshEditorEval()
    }

    private fun refreshEditorEval() {
        val pool = enginePool ?: return
        val fen = _state.value.editorFenText
        if (!_state.value.editorValidation.isValid) return
        editorEvalJob?.cancel()
        editorEvalJob = viewModelScope.launch {
            val res = runCatching {
                pool.primaryEngine().evaluatePosition(fen, depth = 10, multiPv = 1, threads = 1, hashMb = 16)
            }.getOrNull() ?: return@launch
            val top = res.lines.firstOrNull()
            val side = _state.value.editorSide
            _state.update {
                it.copy(
                    editorEvalWhiteCp = top?.scoreCp?.let { cp -> if (side == Color.WHITE) cp else -cp },
                    editorEvalWhiteMate = top?.scoreMate?.let { m -> if (side == Color.WHITE) m else -m }
                )
            }
        }
    }

    // --- Engine vs Engine ---
    fun updateMatchConfig(cfg: EngineMatchConfig) = _state.update { it.copy(matchConfig = cfg) }

    fun resetEngineMatch() {
        stopEngineMatch()
        val start = if (_state.value.matchConfig.chess960) {
            com.chesscoach.core.chess.Chess960.positionForId(com.chesscoach.core.chess.Chess960.randomId())
        } else {
            Position.initial()
        }
        matchTree = GameTree(rootPosition = start)
        _state.update {
            it.copy(
                matchPosition = start,
                matchLastMove = null,
                matchMovesSan = emptyList(),
                matchStatus = GameStatus.IN_PROGRESS,
                matchEvalWhiteCp = 0,
                matchEvalWhiteMate = null
            )
        }
    }

    fun startEngineMatch() {
        val pool = enginePool ?: return
        if (_state.value.matchRunning) return
        if (_state.value.matchStatus != GameStatus.IN_PROGRESS) resetEngineMatch()
        _state.update { it.copy(matchRunning = true) }
        matchJob = viewModelScope.launch {
            var curNode = matchTree.mainlineNodes().lastOrNull() ?: matchTree.rootNode
            while (_state.value.matchRunning) {
                val pos = curNode.positionAfter
                val status = MoveGenerator.gameStatus(pos, matchTree.hashHistoryTo(curNode))
                if (status != GameStatus.IN_PROGRESS) {
                    _state.update { it.copy(matchStatus = status, matchRunning = false) }
                    break
                }
                val cfg = _state.value.matchConfig
                val isWhite = pos.sideToMove == Color.WHITE
                val eng = if (isWhite) pool.primaryEngine() else pool.secondaryEngine()
                val depth = if (isWhite) cfg.whiteDepth else cfg.blackDepth
                val elo = if (isWhite) cfg.whiteElo else cfg.blackElo
                val style = if (isWhite) cfg.whiteStyle else cfg.blackStyle
                val res = runCatching {
                    eng.evaluatePosition(
                        FenCodec.toFen(pos),
                        depth = depth,
                        multiPv = if (elo >= 2600) 1 else 4,
                        chess960 = pos.variant == Variant.CHESS960,
                        threads = 1,
                        hashMb = 16
                    )
                }.getOrNull() ?: break

                val candidates = res.lines.mapNotNull { l ->
                    val mv = l.pvUci.firstOrNull() ?: return@mapNotNull null
                    CandidateLine(mv, l.scoreCp, l.scoreMate, l.pvUci)
                }
                val chosenUci = HumanBotSelector.selectMove(pos, candidates, BotProfile(elo, style))
                val move = MoveGenerator.fromUci(pos, chosenUci)
                    ?: res.bestMoveUci?.let { MoveGenerator.fromUci(pos, it) }
                    ?: break
                curNode = matchTree.addMove(curNode, move)
                val top = res.lines.firstOrNull()
                _state.update {
                    it.copy(
                        matchPosition = curNode.positionAfter,
                        matchLastMove = move,
                        matchMovesSan = matchTree.mainlineNodes().mapNotNull { n -> n.san },
                        matchEvalWhiteCp = top?.scoreCp?.let { cp -> if (isWhite) cp else -cp },
                        matchEvalWhiteMate = top?.scoreMate?.let { m -> if (isWhite) m else -m }
                    )
                }
                delay(350)
            }
            pool.releaseSecondary()
        }
    }

    fun stopEngineMatch() {
        matchJob?.cancel()
        _state.update { it.copy(matchRunning = false) }
        viewModelScope.launch {
            enginePool?.releaseSecondary()
        }
    }

    // --- Imports ---
    fun importFromChessCom(username: String) = viewModelScope.launch {
        _state.update { it.copy(isImporting = true, importMessage = null, importError = null) }
        when (val res = importClient.fetchChessComGames(username)) {
            is ImportResult.Success -> {
                res.games.forEach { gameRepository.saveGame(it, source = res.source) }
                _state.update { it.copy(isImporting = false, importMessage = "${res.games.size} (${res.source})") }
            }
            is ImportResult.Error -> _state.update { it.copy(isImporting = false, importError = res.type) }
        }
    }

    fun importFromLichess(username: String) = viewModelScope.launch {
        _state.update { it.copy(isImporting = true, importMessage = null, importError = null) }
        when (val res = importClient.fetchLichessGames(username)) {
            is ImportResult.Success -> {
                res.games.forEach { gameRepository.saveGame(it, source = res.source) }
                _state.update { it.copy(isImporting = false, importMessage = "${res.games.size} (${res.source})") }
            }
            is ImportResult.Error -> _state.update { it.copy(isImporting = false, importError = res.type) }
        }
    }

    fun importRawPgn(pgn: String) = viewModelScope.launch {
        _state.update { it.copy(isImporting = true, importMessage = null, importError = null) }
        val games = PgnCodec.parseMany(pgn)
        if (games.isEmpty()) {
            _state.update { it.copy(isImporting = false, importError = ImportErrorType.PARSE_ERROR) }
        } else {
            games.forEach { gameRepository.saveGame(it, source = "PGN") }
            _state.update { it.copy(isImporting = false, importMessage = "${games.size} (PGN)") }
        }
    }

    override fun onCleared() {
        analysisJob?.cancel()
        reviewJob?.cancel()
        editorEvalJob?.cancel()
        matchJob?.cancel()
        super.onCleared()
    }
}
