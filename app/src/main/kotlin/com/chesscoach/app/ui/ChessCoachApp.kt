package com.chesscoach.app.ui

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import com.chesscoach.app.di.AppContainer
import com.chesscoach.app.di.PendingHandoff
import com.chesscoach.app.i18n.LocalStrings
import com.chesscoach.app.ui.analyze.AnalyzeScreen
import com.chesscoach.app.ui.analyze.AnalyzeViewModel
import com.chesscoach.app.ui.history.HistoryScreen
import com.chesscoach.app.ui.history.HistoryViewModel
import com.chesscoach.app.ui.learn.LearnScreen
import com.chesscoach.app.ui.learn.LearnViewModel
import com.chesscoach.app.ui.play.PlayScreen
import com.chesscoach.app.ui.play.PlayViewModel
import com.chesscoach.app.ui.puzzles.PuzzlesScreen
import com.chesscoach.app.ui.puzzles.PuzzlesViewModel
import com.chesscoach.app.ui.settings.SettingsScreen
import com.chesscoach.core.data.settings.AppSettings

private data class NavTab(val label: String, val icon: ImageVector)

@Composable
fun ChessCoachApp(
    container: AppContainer,
    settings: AppSettings
) {
    val s = LocalStrings.current
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    val playVm = remember { PlayViewModel(container.enginePool, container.gameRepository, container.bleController) }
    val learnVm = remember {
        LearnViewModel(
            container.contentRepository,
            container.database.fsrsDao(),
            container.database.lessonProgressDao(),
            container.gameRepository
        )
    }
    val puzzlesVm = remember {
        PuzzlesViewModel(
            container.puzzlesRepository,
            container.database.puzzleAttemptDao(),
            container.settingsRepository,
            container.gameRepository
        )
    }
    val analyzeVm = remember {
        AnalyzeViewModel(
            container.enginePool,
            container.gameRepository,
            container.contentRepository,
            container.externalImportClient,
            container.bleController
        )
    }
    val historyVm = remember { HistoryViewModel(container.gameRepository) }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showSettings by remember { mutableStateOf(false) }

    // Keep analyze engine defaults synced with persisted settings.
    LaunchedEffect(settings.engineDepth, settings.engineThreads, settings.engineHashMb, settings.engineMultiPv) {
        analyzeVm.applyEngineDefaults(settings.engineDepth, settings.engineThreads, settings.engineHashMb, settings.engineMultiPv)
    }

    val pending by container.pendingHandoff.collectAsState()
    LaunchedEffect(pending) {
        val req = container.consumeHandoff() ?: return@LaunchedEffect
        showSettings = false
        when (req) {
            is PendingHandoff.OpenReview -> {
                selectedTab = 3
                analyzeVm.loadGame(req.gameId, openReview = true)
            }
            is PendingHandoff.OpenAnalysisFen -> {
                selectedTab = 3
                analyzeVm.loadFen(req.fen, req.variant)
            }
            is PendingHandoff.OpenAnalysisGame -> {
                selectedTab = 3
                analyzeVm.loadGame(req.gameId, openReview = false, jumpToPly = req.jumpToPly)
            }
            is PendingHandoff.ContinueVsAi -> {
                selectedTab = 0
                playVm.continueFromFen(req.fen, req.variant)
            }
            is PendingHandoff.SearchHistoryFen -> {
                selectedTab = 4
                historyVm.searchByFen(req.fen)
            }
        }
    }

    val tabs = listOf(
        NavTab(s.navPlay, Icons.Default.SportsEsports),
        NavTab(s.navLearn, Icons.Default.MenuBook),
        NavTab(s.navPuzzles, Icons.Default.Extension),
        NavTab(s.navAnalyze, Icons.Default.Analytics),
        NavTab(s.navHistory, Icons.Default.History)
    )

    val screenBody: @Composable () -> Unit = {
        if (showSettings) {
            SettingsScreen(
                settings = settings,
                settingsRepository = container.settingsRepository,
                bleController = container.bleController,
                onEngineDefaultsChanged = { d, t, h, pv -> analyzeVm.applyEngineDefaults(d, t, h, pv) },
                onBack = { showSettings = false }
            )
        } else {
            when (selectedTab) {
                0 -> PlayScreen(
                    viewModel = playVm,
                    settings = settings,
                    onOpenSettings = { showSettings = true },
                    onOpenReview = { container.emitHandoff(PendingHandoff.OpenReview(it)) },
                    onAnalyzeFen = { container.emitHandoff(PendingHandoff.OpenAnalysisFen(it)) }
                )
                1 -> LearnScreen(
                    viewModel = learnVm,
                    settings = settings,
                    onAnalyzeFen = { container.emitHandoff(PendingHandoff.OpenAnalysisFen(it)) }
                )
                2 -> PuzzlesScreen(
                    viewModel = puzzlesVm,
                    settings = settings,
                    onAnalyzeFen = { container.emitHandoff(PendingHandoff.OpenAnalysisFen(it)) }
                )
                3 -> AnalyzeScreen(
                    viewModel = analyzeVm,
                    settings = settings,
                    onOpenSettings = { showSettings = true },
                    onContinueVsAi = { fen, v -> container.emitHandoff(PendingHandoff.ContinueVsAi(fen, v)) },
                    onSearchFenHistory = { container.emitHandoff(PendingHandoff.SearchHistoryFen(it)) }
                )
                4 -> HistoryScreen(
                    viewModel = historyVm,
                    onOpenSettings = { showSettings = true },
                    onOpenReview = { container.emitHandoff(PendingHandoff.OpenReview(it)) },
                    onOpenAnalyze = { id, ply -> container.emitHandoff(PendingHandoff.OpenAnalysisGame(id, ply)) }
                )
            }
        }
    }

    if (isLandscape) {
        Row(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            NavigationRail {
                tabs.forEachIndexed { idx, tab ->
                    NavigationRailItem(
                        selected = !showSettings && selectedTab == idx,
                        onClick = { showSettings = false; selectedTab = idx },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label, maxLines = 1) }
                    )
                }
            }
            Box(modifier = Modifier.weight(1f)) { screenBody() }
        }
    } else {
        Scaffold(
            modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
            bottomBar = {
                NavigationBar {
                    tabs.forEachIndexed { idx, tab ->
                        NavigationBarItem(
                            selected = !showSettings && selectedTab == idx,
                            onClick = { showSettings = false; selectedTab = idx },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, maxLines = 1) }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) { screenBody() }
        }
    }
}
