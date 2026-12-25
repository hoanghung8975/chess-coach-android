package com.chesscoach.app.ui.play

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chesscoach.core.ble.ChessnutProtocolCodec
import com.chesscoach.core.ble.ElectronicBoardController
import com.chesscoach.core.bot.BotProfile
import com.chesscoach.core.bot.BotStyle
import com.chesscoach.core.bot.CandidateLine
import com.chesscoach.core.bot.HumanBotSelector
import com.chesscoach.core.chess.Chess960
import com.chesscoach.core.chess.Color
import com.chesscoach.core.chess.FenCodec
import com.chesscoach.core.chess.GameStatus
import com.chesscoach.core.chess.GameTree
import com.chesscoach.core.chess.Move
import com.chesscoach.core.chess.MoveGenerator
import com.chesscoach.core.chess.MoveNode
import com.chesscoach.core.chess.PgnCodec
import com.chesscoach.core.chess.Position
import com.chesscoach.core.chess.Square
import com.chesscoach.core.chess.Variant
import com.chesscoach.core.data.repository.GameRepository
import com.chesscoach.core.engine.EngineConfig
import com.chesscoach.core.engine.EnginePool
import com.chesscoach.core.review.MoveClassifier
import com.chesscoach.core.review.MoveQuality
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

enum class TimeControlPreset(
    val id: String,
    val label: String,
    val baseMinutes: Int,
    val incrementSec: Int,
    val untimed: Boolean = false
) {
    CASUAL("casual", "Casual", 0, 0, untimed = true),
    BULLET_1_0("b1", "1+0", 1, 0),
    BULLET_2_1("b2", "2+1", 2, 1),
    BLITZ_3_0("bl3", "3+0", 3, 0),
    BLITZ_3_2("bl32", "3+2", 3, 2),
    BLITZ_5_0("bl5", "5+0", 5, 0),
    RAPID_10_0("r10", "10+0", 10, 0),
    RAPID_15_10("r15", "15+10", 15, 10),
    CLASSICAL_30_0("c30", "30+0", 30, 0)
}

enum class PlayerColorChoice { WHITE, BLACK, RANDOM }

data class PlayConfig(
    val whiteIsAi: Boolean = false,
    val blackIsAi: Boolean = true,
    val botElo: Int = 1200,
    val botStyle: BotStyle = BotStyle.NATURAL,
    val chess960: Boolean = false,
    val chess960Id: Int = 518,
    val baseMinutes: Int = 10,
    val incrementSec: Int = 0,
    val untimed: Boolean = true,
    val blunderAlert: Boolean = true,
    val showEvalBar: Boolean = true,
    val showArrows: Boolean = true
)

data class PendingBlunderWarning(
    val move: Move,
    val quality: MoveQuality,
    val bestMoveUci: String,
    val winPctDrop: Double
)

data class PlayUiState(
    val config: PlayConfig = PlayConfig(),
    val position: Position = Position.initial(),
    val lastMove: Move? = null,
    val movesSan: List<String> = emptyList(),
    val status: GameStatus = GameStatus.IN_PROGRESS,
    val flipped: Boolean = false,
    val isBotThinking: Boolean = false,
    val whiteClockMs: Long? = null,
    val blackClockMs: Long? = null,
    val evalWhiteCp: Int? = 0,
    val evalWhiteMate: Int? = null,
    val hintMove: Move? = null,
    val threatMove: Move? = null,
    val lastMoveQuality: MoveQuality? = null,
    val blunderWarning: PendingBlunderWarning? = null,
    val resignedBy: Color? = null,
    val flaggedBy: Color? = null,
    val savedGameId: Long? = null,
    val showSetupSheet: Boolean = false,
    val bleOutOfSync: Boolean = false
)

class PlayViewModel(
    private val enginePool: EnginePool?,
    private val gameRepository: GameRepository?,
    private val bleController: ElectronicBoardController? = null
) : ViewModel() {

    private val _state = MutableStateFlow(PlayUiState())
    val state: StateFlow<PlayUiState> = _state.asStateFlow()

    private var tree = GameTree()
    private var currentNode: MoveNode = tree.rootNode
    private var botJob: Job? = null
    private var evalJob: Job? = null
    private var clockJob: Job? = null

    init {
        ensurePlayerHeaders()
        bleController?.let { ble ->
            viewModelScope.launch {
                ble.boardFenEvents.collect { placement ->
                    handlePhysicalBoardUpdate(placement)
                }
            }
        }
    }

    private fun ensurePlayerHeaders() {
        val cfg = _state.value.config
        val w = tree.headers["White"]
        if (w.isNullOrBlank() || w == "White") {
            tree.headers["White"] = if (cfg.whiteIsAi) "Stockfish AI (${cfg.botElo})" else "Player"
        }
        val b = tree.headers["Black"]
        if (b.isNullOrBlank() || b == "Black") {
            tree.headers["Black"] = if (cfg.blackIsAi) "Stockfish AI (${cfg.botElo})" else "Player"
        }
        if (tree.headers["Result"].isNullOrBlank()) {
            tree.headers["Result"] = "*"
        }
    }

    fun startNewGame(
        config: PlayConfig,
        colorChoice: PlayerColorChoice = PlayerColorChoice.WHITE,
        customStartFen: String? = null,
        customVariant: Variant = Variant.STANDARD
    ) {
        botJob?.cancel()
        evalJob?.cancel()
        clockJob?.cancel()

        val startPos = when {
            !customStartFen.isNullOrBlank() -> FenCodec.parse(customStartFen, customVariant)
            config.chess960 -> Chess960.positionForId(Chess960.randomId())
            else -> Position.initial()
        }

        val resolvedConfig = if (customStartFen.isNullOrBlank()) {
            when (colorChoice) {
                PlayerColorChoice.WHITE -> config
                PlayerColorChoice.BLACK -> config.copy(whiteIsAi = true, blackIsAi = false)
                PlayerColorChoice.RANDOM -> {
                    val userBlack = Random.nextBoolean()
                    if (userBlack) config.copy(whiteIsAi = true, blackIsAi = false)
                    else config.copy(whiteIsAi = false, blackIsAi = true)
                }
            }
        } else {
            config
        }

        val headers = linkedMapOf(
            "White" to if (resolvedConfig.whiteIsAi) "Stockfish AI (${resolvedConfig.botElo})" else "Player",
            "Black" to if (resolvedConfig.blackIsAi) "Stockfish AI (${resolvedConfig.botElo})" else "Player",
            "Result" to "*"
        )
        if (startPos.variant == Variant.CHESS960) headers["Variant"] = "Chess960"

        tree = GameTree(headers, startPos)
        currentNode = tree.rootNode

        val initClock = if (resolvedConfig.untimed) null else resolvedConfig.baseMinutes.coerceAtLeast(1) * 60_000L
        _state.value = PlayUiState(
            config = resolvedConfig,
            position = startPos,
            flipped = resolvedConfig.whiteIsAi && !resolvedConfig.blackIsAi,
            whiteClockMs = initClock,
            blackClockMs = initClock,
            showSetupSheet = false
        )

        startClockLoopIfNeeded()
        triggerNextAction()
    }

    fun continueFromFen(fen: String, variant: Variant, botElo: Int = _state.value.config.botElo) {
        val pos = runCatching { FenCodec.parse(fen, variant) }.getOrNull() ?: return
        val humanWhite = pos.sideToMove == Color.WHITE
        val cfg = _state.value.config.copy(
            whiteIsAi = !humanWhite,
            blackIsAi = humanWhite,
            botElo = botElo,
            chess960 = variant == Variant.CHESS960,
            untimed = true
        )
        startNewGame(cfg, customStartFen = fen, customVariant = variant)
    }

    fun openSetupSheet(open: Boolean) {
        _state.update { it.copy(showSetupSheet = open) }
    }

    fun toggleFlip() {
        _state.update { it.copy(flipped = !it.flipped) }
    }

    fun hasMoves(): Boolean = tree.mainlineNodes().isNotEmpty()

    fun currentPly(): Int = tree.pathTo(currentNode).size

    fun exportCurrentGamePgn(): String {
        ensurePlayerHeaders()
        return PgnCodec.export(tree, includeAnnotations = false)
    }

    /**
     * Mid-game hot-swap: switch White/Black control between Human and AI at exact current ply.
     */
    fun updateControl(whiteIsAi: Boolean, blackIsAi: Boolean) {
        botJob?.cancel()
        _state.update { st ->
            st.copy(
                config = st.config.copy(whiteIsAi = whiteIsAi, blackIsAi = blackIsAi),
                isBotThinking = false,
                blunderWarning = null
            )
        }
        tree.headers["White"] = if (whiteIsAi) "Stockfish AI (${_state.value.config.botElo})" else "Player"
        tree.headers["Black"] = if (blackIsAi) "Stockfish AI (${_state.value.config.botElo})" else "Player"
        triggerNextAction()
    }

    fun toggleCoachSetting(blunderAlert: Boolean? = null, showEvalBar: Boolean? = null, showArrows: Boolean? = null) {
        _state.update { st ->
            st.copy(
                config = st.config.copy(
                    blunderAlert = blunderAlert ?: st.config.blunderAlert,
                    showEvalBar = showEvalBar ?: st.config.showEvalBar,
                    showArrows = showArrows ?: st.config.showArrows
                )
            )
        }
    }

    fun onUserMove(move: Move) {
        val st = _state.value
        if (st.status != GameStatus.IN_PROGRESS || st.resignedBy != null || st.flaggedBy != null) return
        if (isAiTurn(st.position.sideToMove, st.config)) return
        if (st.blunderWarning != null) return

        val posBefore = st.position
        val needBlunderCheck = st.config.blunderAlert && enginePool != null && (st.config.whiteIsAi || st.config.blackIsAi)

        if (needBlunderCheck) {
            viewModelScope.launch {
                val pool = enginePool ?: return@launch
                val beforeEval = runCatching {
                    pool.primaryEngine().evaluatePosition(
                        FenCodec.toFen(posBefore),
                        depth = 10,
                        multiPv = 2,
                        chess960 = posBefore.variant == Variant.CHESS960,
                        threads = 1,
                        hashMb = 16
                    )
                }.getOrNull()
                val afterPos = MoveGenerator.applyMove(posBefore, move)
                val afterEval = runCatching {
                    pool.primaryEngine().evaluatePosition(
                        FenCodec.toFen(afterPos),
                        depth = 9,
                        multiPv = 1,
                        chess960 = afterPos.variant == Variant.CHESS960,
                        threads = 1,
                        hashMb = 16
                    )
                }.getOrNull()

                if (beforeEval != null && afterEval != null && beforeEval.lines.isNotEmpty() && afterEval.lines.isNotEmpty()) {
                    val best = beforeEval.lines[0]
                    val second = beforeEval.lines.getOrNull(1)
                    val opp = afterEval.lines[0]
                    val wpBest = MoveClassifier.winPercent(best.scoreCp, best.scoreMate)
                    val wpAfterUs = 100.0 - MoveClassifier.winPercent(opp.scoreCp, opp.scoreMate)
                    val drop = (wpBest - wpAfterUs).coerceAtLeast(0.0)
                    val playedUci = MoveGenerator.toUci(move, posBefore.variant)
                    val bestUci = beforeEval.bestMoveUci ?: best.pvUci.firstOrNull().orEmpty()

                    val quality = when {
                        playedUci == bestUci || drop <= 0.5 -> MoveQuality.BEST
                        drop <= 2.0 -> MoveQuality.EXCELLENT
                        drop <= 5.0 -> MoveQuality.GOOD
                        drop <= 10.0 -> MoveQuality.INACCURACY
                        drop <= 20.0 -> MoveQuality.MISTAKE
                        else -> MoveQuality.BLUNDER
                    }

                    if (quality == MoveQuality.MISTAKE || quality == MoveQuality.BLUNDER) {
                        _state.update {
                            it.copy(
                                lastMoveQuality = quality,
                                blunderWarning = PendingBlunderWarning(
                                    move = move,
                                    quality = quality,
                                    bestMoveUci = bestUci,
                                    winPctDrop = drop
                                )
                            )
                        }
                        return@launch
                    } else {
                        commitMove(move, quality)
                        return@launch
                    }
                }
                commitMove(move, null)
            }
        } else {
            commitMove(move, null)
        }
    }

    fun confirmKeepBlunderMove() {
        val warn = _state.value.blunderWarning ?: return
        _state.update { it.copy(blunderWarning = null) }
        commitMove(warn.move, warn.quality)
    }

    fun cancelBlunderTakeBack() {
        val warn = _state.value.blunderWarning ?: return
        val hint = MoveGenerator.fromUci(_state.value.position, warn.bestMoveUci)
        _state.update { it.copy(blunderWarning = null, hintMove = hint) }
    }

    private fun commitMove(move: Move, quality: MoveQuality?) {
        val prevSide = currentNode.positionAfter.sideToMove
        val cfg = _state.value.config
        val incMs = if (cfg.untimed) 0L else cfg.incrementSec * 1000L

        // Discard stale alternate lines after undo so exported PGN matches the played game exactly.
        currentNode.children.clear()
        currentNode = tree.addMove(currentNode, move)
        val newPos = currentNode.positionAfter
        val history = tree.hashHistoryTo(currentNode)
        val status = MoveGenerator.gameStatus(newPos, history)
        val sanList = tree.mainlineNodes().mapNotNull { it.san }

        _state.update { st ->
            st.copy(
                position = newPos,
                lastMove = move,
                movesSan = sanList,
                status = status,
                hintMove = null,
                threatMove = null,
                lastMoveQuality = quality,
                whiteClockMs = if (prevSide == Color.WHITE && st.whiteClockMs != null) st.whiteClockMs + incMs else st.whiteClockMs,
                blackClockMs = if (prevSide == Color.BLACK && st.blackClockMs != null) st.blackClockMs + incMs else st.blackClockMs,
                bleOutOfSync = false
            )
        }

        bleController?.highlightSquares(setOf(move.from, move.to))

        if (status != GameStatus.IN_PROGRESS) {
            finalizeGame(status)
        } else {
            triggerNextAction()
        }
    }

    fun undo() {
        botJob?.cancel()
        if (currentNode.isRoot) return
        val cfg = _state.value.config
        // In vs-Bot mode, undo both bot reply and player move if possible.
        var target = currentNode.parent ?: tree.rootNode
        if ((cfg.whiteIsAi xor cfg.blackIsAi) && !target.isRoot && isAiTurn(target.positionAfter.sideToMove, cfg)) {
            target = target.parent ?: tree.rootNode
        }
        currentNode = target
        val path = tree.pathTo(currentNode)
        _state.update {
            it.copy(
                position = currentNode.positionAfter,
                lastMove = currentNode.move,
                movesSan = path.mapNotNull { n -> n.san },
                status = GameStatus.IN_PROGRESS,
                isBotThinking = false,
                hintMove = null,
                blunderWarning = null,
                resignedBy = null,
                flaggedBy = null,
                lastMoveQuality = null
            )
        }
        refreshEvalIfEnabled()
    }

    fun requestHint() {
        val pool = enginePool ?: return
        val pos = _state.value.position
        if (_state.value.status != GameStatus.IN_PROGRESS) return
        viewModelScope.launch {
            val res = runCatching {
                pool.primaryEngine().evaluatePosition(
                    FenCodec.toFen(pos),
                    depth = 12,
                    multiPv = 1,
                    chess960 = pos.variant == Variant.CHESS960,
                    threads = 2,
                    hashMb = 32
                )
            }.getOrNull() ?: return@launch
            val best = res.bestMoveUci?.let { MoveGenerator.fromUci(pos, it) }
            val line = res.lines.firstOrNull()
            val whiteCp = line?.scoreCp?.let { if (pos.sideToMove == Color.WHITE) it else -it }
            val whiteMate = line?.scoreMate?.let { if (pos.sideToMove == Color.WHITE) it else -it }
            _state.update { it.copy(hintMove = best, evalWhiteCp = whiteCp, evalWhiteMate = whiteMate) }
            best?.let { bleController?.highlightSquares(setOf(it.from, it.to)) }
        }
    }

    fun resign() {
        val st = _state.value
        if (st.status != GameStatus.IN_PROGRESS || st.resignedBy != null || st.flaggedBy != null) return
        val loser = st.position.sideToMove
        botJob?.cancel()
        clockJob?.cancel()
        _state.update { it.copy(resignedBy = loser, isBotThinking = false) }
        val resultStr = if (loser == Color.WHITE) "0-1" else "1-0"
        saveGameWithResult(resultStr)
    }

    private fun triggerNextAction() {
        val st = _state.value
        if (st.status != GameStatus.IN_PROGRESS || st.resignedBy != null || st.flaggedBy != null) return
        if (isAiTurn(st.position.sideToMove, st.config)) {
            requestBotMove()
        } else {
            refreshEvalIfEnabled()
        }
    }

    private fun requestBotMove() {
        val pool = enginePool ?: return
        val st = _state.value
        val pos = st.position
        botJob?.cancel()
        botJob = viewModelScope.launch {
            _state.update { it.copy(isBotThinking = true) }
            delay(250) // Short natural pacing delay
            val cfg = st.config
            val searchDepth = when {
                cfg.botElo >= 2600 -> 14
                cfg.botElo >= 2000 -> 11
                cfg.botElo >= 1400 -> 8
                else -> 6
            }
            val multiPv = if (cfg.botElo >= 2600) 1 else 5
            val res = runCatching {
                pool.primaryEngine().evaluatePosition(
                    FenCodec.toFen(pos),
                    depth = searchDepth,
                    multiPv = multiPv,
                    chess960 = pos.variant == Variant.CHESS960,
                    threads = 2,
                    hashMb = 32
                )
            }.getOrNull()

            _state.update { it.copy(isBotThinking = false) }
            if (res == null || _state.value.position.zobristHash != pos.zobristHash) return@launch

            val candidates = res.lines.mapNotNull { line ->
                val mv = line.pvUci.firstOrNull() ?: return@mapNotNull null
                CandidateLine(mv, line.scoreCp, line.scoreMate, line.pvUci)
            }
            val chosenUci = HumanBotSelector.selectMove(pos, candidates, BotProfile(cfg.botElo, cfg.botStyle))
            val move = MoveGenerator.fromUci(pos, chosenUci)
                ?: res.bestMoveUci?.let { MoveGenerator.fromUci(pos, it) }
                ?: return@launch

            val topLine = res.lines.firstOrNull()
            val wCp = topLine?.scoreCp?.let { if (pos.sideToMove == Color.WHITE) it else -it }
            val wMate = topLine?.scoreMate?.let { if (pos.sideToMove == Color.WHITE) it else -it }
            _state.update { it.copy(evalWhiteCp = wCp, evalWhiteMate = wMate) }
            commitMove(move, null)
        }
    }

    private fun refreshEvalIfEnabled() {
        val pool = enginePool ?: return
        val st = _state.value
        if (!st.config.showEvalBar && !st.config.showArrows) return
        val pos = st.position
        evalJob?.cancel()
        evalJob = viewModelScope.launch {
            val res = runCatching {
                pool.primaryEngine().evaluatePosition(
                    FenCodec.toFen(pos),
                    depth = 10,
                    multiPv = 1,
                    chess960 = pos.variant == Variant.CHESS960,
                    threads = 1,
                    hashMb = 16
                )
            }.getOrNull() ?: return@launch
            if (_state.value.position.zobristHash != pos.zobristHash) return@launch
            val top = res.lines.firstOrNull()
            val wCp = top?.scoreCp?.let { if (pos.sideToMove == Color.WHITE) it else -it }
            val wMate = top?.scoreMate?.let { if (pos.sideToMove == Color.WHITE) it else -it }
            val threat = top?.pvUci?.getOrNull(1)?.let { uci ->
                val best = MoveGenerator.fromUci(pos, top.pvUci.first()) ?: return@let null
                val next = MoveGenerator.applyMove(pos, best)
                MoveGenerator.fromUci(next, uci)
            }
            _state.update { it.copy(evalWhiteCp = wCp, evalWhiteMate = wMate, threatMove = threat) }
        }
    }

    private fun startClockLoopIfNeeded() {
        clockJob?.cancel()
        if (_state.value.config.untimed) return
        clockJob = viewModelScope.launch {
            while (true) {
                delay(100)
                val st = _state.value
                if (st.status != GameStatus.IN_PROGRESS || st.resignedBy != null || st.flaggedBy != null) break
                val isWhite = st.position.sideToMove == Color.WHITE
                if (isWhite && st.whiteClockMs != null) {
                    val next = (st.whiteClockMs - 100L).coerceAtLeast(0L)
                    if (next == 0L) {
                        _state.update { it.copy(whiteClockMs = 0L, flaggedBy = Color.WHITE) }
                        saveGameWithResult("0-1")
                        break
                    } else {
                        _state.update { it.copy(whiteClockMs = next) }
                    }
                } else if (!isWhite && st.blackClockMs != null) {
                    val next = (st.blackClockMs - 100L).coerceAtLeast(0L)
                    if (next == 0L) {
                        _state.update { it.copy(blackClockMs = 0L, flaggedBy = Color.BLACK) }
                        saveGameWithResult("1-0")
                        break
                    } else {
                        _state.update { it.copy(blackClockMs = next) }
                    }
                }
            }
        }
    }

    private fun finalizeGame(status: GameStatus) {
        clockJob?.cancel()
        val resultStr = when (status) {
            GameStatus.CHECKMATE -> if (_state.value.position.sideToMove == Color.WHITE) "0-1" else "1-0"
            GameStatus.STALEMATE, GameStatus.DRAW_FIFTY_MOVE, GameStatus.DRAW_THREEFOLD, GameStatus.DRAW_INSUFFICIENT_MATERIAL -> "1/2-1/2"
            else -> "*"
        }
        saveGameWithResult(resultStr)
    }

    private fun saveGameWithResult(resultStr: String) {
        ensurePlayerHeaders()
        tree.headers["Result"] = resultStr
        val repo = gameRepository ?: return
        val tc = if (_state.value.config.untimed) "Casual" else "${_state.value.config.baseMinutes}+${_state.value.config.incrementSec}"
        viewModelScope.launch {
            val id = runCatching { repo.saveGame(tree, source = "Local", timeControl = tc) }.getOrNull()
            if (id != null) {
                _state.update { it.copy(savedGameId = id) }
            }
        }
    }

    private fun handlePhysicalBoardUpdate(placementFen: String) {
        val st = _state.value
        if (st.status != GameStatus.IN_PROGRESS) return
        if (placementFen == st.position.placementFen()) {
            _state.update { it.copy(bleOutOfSync = false) }
            return
        }
        val move = ChessnutProtocolCodec.inferLegalMove(st.position, placementFen)
        if (move != null && !isAiTurn(st.position.sideToMove, st.config)) {
            onUserMove(move)
        } else {
            _state.update { it.copy(bleOutOfSync = true) }
        }
    }

    private fun isAiTurn(side: Color, config: PlayConfig): Boolean =
        if (side == Color.WHITE) config.whiteIsAi else config.blackIsAi

    override fun onCleared() {
        botJob?.cancel()
        evalJob?.cancel()
        clockJob?.cancel()
        super.onCleared()
    }
}
