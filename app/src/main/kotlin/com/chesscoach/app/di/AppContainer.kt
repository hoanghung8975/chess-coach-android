package com.chesscoach.app.di

import android.content.Context
import com.chesscoach.core.ble.ChessnutBleManager
import com.chesscoach.core.ble.ElectronicBoardController
import com.chesscoach.core.chess.Variant
import com.chesscoach.core.data.content.ContentRepository
import com.chesscoach.core.data.db.ChessCoachDatabase
import com.chesscoach.core.data.puzzles.PuzzlesRepository
import com.chesscoach.core.data.remote.ExternalImportClient
import com.chesscoach.core.data.repository.GameRepository
import com.chesscoach.core.data.settings.SettingsRepository
import com.chesscoach.core.engine.EnginePool
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

sealed interface PendingHandoff {
    data class OpenReview(val gameId: Long) : PendingHandoff
    data class OpenAnalysisFen(val fen: String, val variant: Variant = Variant.STANDARD) : PendingHandoff
    data class OpenAnalysisGame(val gameId: Long, val jumpToPly: Int? = null) : PendingHandoff
    data class OpenAnalysisPgn(
        val pgn: String,
        val openReview: Boolean = false,
        val jumpToPly: Int? = null,
        val gameId: Long? = null,
        val autoRunReview: Boolean = false
    ) : PendingHandoff
    data class ContinueVsAi(val fen: String, val variant: Variant = Variant.STANDARD) : PendingHandoff
    data class SearchHistoryFen(val fen: String) : PendingHandoff
}

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: ChessCoachDatabase = ChessCoachDatabase.build(appContext)
    val settingsRepository: SettingsRepository = SettingsRepository(appContext)
    val puzzlesRepository: PuzzlesRepository = PuzzlesRepository(appContext)
    val contentRepository: ContentRepository = ContentRepository(appContext, database.fsrsDao())
    val gameRepository: GameRepository = GameRepository(
        gameDao = database.gameDao(),
        reviewDao = database.gameReviewDao(),
        fsrsDao = database.fsrsDao(),
        contentRepository = contentRepository
    )
    val externalImportClient: ExternalImportClient = ExternalImportClient()
    val bleController: ElectronicBoardController = ChessnutBleManager(appContext)

    val stockfishPath: String
        get() = File(appContext.applicationInfo.nativeLibraryDir, "libstockfish.so").absolutePath

    val enginePool: EnginePool = EnginePool(executablePathProvider = { stockfishPath })

    private val _pendingHandoff = MutableStateFlow<PendingHandoff?>(null)
    val pendingHandoff: StateFlow<PendingHandoff?> = _pendingHandoff.asStateFlow()

    fun emitHandoff(handoff: PendingHandoff) {
        _pendingHandoff.value = handoff
    }

    fun consumeHandoff(): PendingHandoff? {
        val v = _pendingHandoff.value
        _pendingHandoff.value = null
        return v
    }
}
