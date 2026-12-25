package com.chesscoach.app.ui

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesscoach.app.di.AppContainer
import com.chesscoach.app.di.PendingHandoff
import com.chesscoach.app.i18n.LocalStrings
import com.chesscoach.app.ui.analyze.AnalyzeScreen
import com.chesscoach.app.ui.analyze.AnalyzeViewModel
import com.chesscoach.app.ui.components.MoveQualityLegendDialog
import com.chesscoach.app.ui.components.OnboardingDialog
import com.chesscoach.app.ui.components.ScreenHelpDialog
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
import kotlinx.coroutines.launch

private data class NavTab(val label: String, val icon: ImageVector)

@Composable
fun ChessCoachApp(
    container: AppContainer,
    settings: AppSettings,
    settingsLoaded: Boolean = true
) {
    val s = LocalStrings.current
    val scope = rememberCoroutineScope()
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

    val playState by playVm.state.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showSettings by remember { mutableStateOf(false) }
    var showOnboarding by remember { mutableStateOf(false) }
    var checkedAutoOnboarding by remember { mutableStateOf(false) }
    var helpTabIndex by remember { mutableStateOf<Int?>(null) }
    var showSymbolLegend by remember { mutableStateOf(false) }

    LaunchedEffect(settingsLoaded, settings.hasSeenOnboarding) {
        if (settingsLoaded && !checkedAutoOnboarding) {
            checkedAutoOnboarding = true
            if (!settings.hasSeenOnboarding) {
                showOnboarding = true
            }
        }
    }

    fun selectTabWithCarryOver(idx: Int) {
        showSettings = false
        if (idx == 3 && analyzeVm.state.value.mainlineNodes.isEmpty() && playVm.hasMoves()) {
            analyzeVm.loadPgn(
                pgn = playVm.exportCurrentGamePgn(),
                openReview = false,
                jumpToPly = playVm.currentPly(),
                gameId = playVm.state.value.savedGameId
            )
        }
        selectedTab = idx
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
            is PendingHandoff.OpenAnalysisPgn -> {
                selectedTab = 3
                analyzeVm.loadPgn(
                    pgn = req.pgn,
                    openReview = req.openReview,
                    jumpToPly = req.jumpToPly,
                    gameId = req.gameId,
                    autoRunReview = req.autoRunReview
                )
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
        NavTab(s.navLearn, Icons.AutoMirrored.Filled.MenuBook),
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
                onReplayOnboarding = {
                    showSettings = false
                    showOnboarding = true
                },
                onOpenSymbolLegend = { showSymbolLegend = true },
                onBack = { showSettings = false }
            )
        } else {
            when (selectedTab) {
                0 -> PlayScreen(
                    viewModel = playVm,
                    settings = settings,
                    onOpenSettings = { showSettings = true },
                    onOpenHelp = { helpTabIndex = 0 },
                    onOpenSymbolLegend = { showSymbolLegend = true },
                    onOpenReview = { container.emitHandoff(PendingHandoff.OpenReview(it)) },
                    onAnalyzeGame = { pgn, openReview, ply, gameId ->
                        container.emitHandoff(
                            PendingHandoff.OpenAnalysisPgn(
                                pgn = pgn,
                                openReview = openReview,
                                jumpToPly = ply,
                                gameId = gameId,
                                autoRunReview = openReview
                            )
                        )
                    }
                )
                1 -> LearnScreen(
                    viewModel = learnVm,
                    settings = settings,
                    onOpenHelp = { helpTabIndex = 1 },
                    onOpenSettings = { showSettings = true },
                    onAnalyzeFen = { container.emitHandoff(PendingHandoff.OpenAnalysisFen(it)) }
                )
                2 -> PuzzlesScreen(
                    viewModel = puzzlesVm,
                    settings = settings,
                    onOpenHelp = { helpTabIndex = 2 },
                    onOpenSettings = { showSettings = true },
                    onAnalyzeFen = { container.emitHandoff(PendingHandoff.OpenAnalysisFen(it)) }
                )
                3 -> AnalyzeScreen(
                    viewModel = analyzeVm,
                    settings = settings,
                    hasActivePlayGame = playState.movesSan.isNotEmpty(),
                    onLoadActivePlayGame = { openReview ->
                        analyzeVm.loadPgn(
                            pgn = playVm.exportCurrentGamePgn(),
                            openReview = openReview,
                            jumpToPly = playVm.currentPly(),
                            gameId = playVm.state.value.savedGameId,
                            autoRunReview = openReview
                        )
                    },
                    onOpenHistory = { selectTabWithCarryOver(4) },
                    onOpenSettings = { showSettings = true },
                    onOpenHelp = { helpTabIndex = 3 },
                    onOpenSymbolLegend = { showSymbolLegend = true },
                    onContinueVsAi = { fen, v -> container.emitHandoff(PendingHandoff.ContinueVsAi(fen, v)) },
                    onSearchFenHistory = { container.emitHandoff(PendingHandoff.SearchHistoryFen(it)) }
                )
                4 -> HistoryScreen(
                    viewModel = historyVm,
                    onOpenSettings = { showSettings = true },
                    onOpenHelp = { helpTabIndex = 4 },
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
                        onClick = { selectTabWithCarryOver(idx) },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = {
                            Text(
                                tab.label,
                                fontSize = 10.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }
            Box(modifier = Modifier.weight(1f)) { screenBody() }
        }
    } else {
        Scaffold(
            modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
            bottomBar = {
                CompactBottomNavBar(
                    tabs = tabs,
                    selectedIndex = if (showSettings) -1 else selectedTab,
                    onSelect = { idx -> selectTabWithCarryOver(idx) }
                )
            }
        ) { innerPadding ->
            Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) { screenBody() }
        }
    }

    if (showOnboarding) {
        OnboardingDialog(
            onFinish = {
                showOnboarding = false
                scope.launch { container.settingsRepository.setHasSeenOnboarding(true) }
            }
        )
    }

    helpTabIndex?.let { tab ->
        ScreenHelpDialog(
            tabIndex = tab,
            onDismiss = { helpTabIndex = null },
            onOpenSymbolGuide = { showSymbolLegend = true },
            onReplayOnboarding = { showOnboarding = true }
        )
    }

    if (showSymbolLegend) {
        MoveQualityLegendDialog(onDismiss = { showSymbolLegend = false })
    }
}

@Composable
private fun CompactBottomNavBar(
    tabs: List<NavTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    Surface(
        tonalElevation = 3.dp,
        shadowElevation = 6.dp,
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { idx, tab ->
                val selected = idx == selectedIndex
                val fgColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                val pillBg = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(idx) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(46.dp)
                            .height(26.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(pillBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else fgColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        color = fgColor,
                        fontSize = 10.sp,
                        letterSpacing = (-0.2).sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
