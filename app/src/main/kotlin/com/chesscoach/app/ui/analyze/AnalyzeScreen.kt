package com.chesscoach.app.ui.analyze

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesscoach.app.i18n.LocalStrings
import com.chesscoach.app.ui.components.AdvantageGraph
import com.chesscoach.app.ui.components.BoardArrow
import com.chesscoach.app.ui.components.ChessBoard
import com.chesscoach.app.ui.components.EvalBar
import com.chesscoach.app.ui.components.SquareBadge
import com.chesscoach.app.ui.components.formatEval
import com.chesscoach.app.ui.theme.qualityColor
import com.chesscoach.core.chess.Color as ChessColor
import com.chesscoach.core.chess.FenCodec
import com.chesscoach.core.chess.MoveGenerator
import com.chesscoach.core.chess.SanCodec
import com.chesscoach.core.chess.Variant
import com.chesscoach.core.data.settings.AppLanguage
import com.chesscoach.core.data.settings.AppSettings
import com.chesscoach.core.review.MoveQuality
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnalyzeScreen(
    viewModel: AnalyzeViewModel,
    settings: AppSettings,
    onOpenSettings: () -> Unit,
    onContinueVsAi: (String, Variant) -> Unit,
    onSearchFenHistory: (String) -> Unit
) {
    val s = LocalStrings.current
    val state by viewModel.state.collectAsState()
    val isVi = settings.language == AppLanguage.VI
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    var showEngineSettings by remember { mutableStateOf(false) }

    val evalByPly = remember(state.reviewReport) {
        state.reviewReport?.evaluations?.associateBy { it.ply }.orEmpty()
    }
    val curEval = evalByPly[state.mainlineNodes.firstOrNull { it.id == state.currentNodeId }?.ply ?: -1]

    val arrows = remember(state.bestMoveArrow, state.threatArrow, state.mode) {
        buildList {
            if (state.mode == AnalyzeMode.LIVE) {
                state.bestMoveArrow?.let { add(BoardArrow(it.from, it.to, Color(0xFF22C55E))) }
                state.threatArrow?.let { add(BoardArrow(it.from, it.to, Color(0xFFEF4444))) }
            }
        }
    }

    val panelContent: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.bleOutOfSync) {
                Text(
                    s.syncBoardHint,
                    color = Color(0xFFF59E0B),
                    fontSize = 12.sp,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color(0x33F59E0B)).padding(8.dp)
                )
            }
            state.openingName?.let {
                Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
            }

            // Navigation controls
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { viewModel.stepBack() }) { Icon(Icons.Default.ChevronLeft, contentDescription = s.prev) }
                IconButton(onClick = { viewModel.stepForward() }) { Icon(Icons.Default.ChevronRight, contentDescription = s.next) }
                IconButton(onClick = { viewModel.toggleFlip() }) { Icon(Icons.Default.ScreenRotation, contentDescription = s.flip) }
                IconButton(onClick = { viewModel.toggleEngine() }) {
                    Icon(if (state.engineEnabled) Icons.Default.Stop else Icons.Default.PlayArrow, contentDescription = "Engine")
                }
                TextButton(onClick = { onContinueVsAi(FenCodec.toFen(state.position), state.position.variant) }) {
                    Text(s.continueVsAi, fontSize = 12.sp)
                }
            }

            // Active variation / move list chips
            if (state.activeBranchSan.isNotEmpty() || state.mainlineNodes.isNotEmpty()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .horizontalScroll(rememberScrollState())
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    state.mainlineNodes.forEach { node ->
                        val selected = node.id == state.currentNodeId
                        val ev = evalByPly[node.ply]
                        val qColor = ev?.let { qualityColor(it.quality) }
                        Text(
                            text = "${if (node.ply % 2 == 1) "${(node.ply + 1) / 2}." else ""}${node.san ?: ""}${ev?.quality?.takeIf { it != MoveQuality.GOOD && it != MoveQuality.EXCELLENT && it != MoveQuality.BOOK && it != MoveQuality.BEST }?.symbol ?: ""}",
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = when {
                                selected -> MaterialTheme.colorScheme.onPrimary
                                qColor != null && ev.quality in setOf(MoveQuality.BLUNDER, MoveQuality.MISTAKE, MoveQuality.BRILLIANT, MoveQuality.GREAT) -> qColor
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                .clickable { viewModel.jumpToNodeId(node.id) }
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }
                if (state.currentChildren.size > 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { viewModel.promoteCurrentVariation() }) { Text(s.promoteVariation, fontSize = 11.sp) }
                        OutlinedButton(onClick = { viewModel.deleteCurrentVariation() }) { Text(s.deleteVariation, fontSize = 11.sp) }
                    }
                }
            }

            if (state.mode == AnalyzeMode.LIVE) {
                // MultiPV interactive lines
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Stockfish 19 • ${s.depth} ${state.currentDepth}/${state.depth}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            TextButton(onClick = { showEngineSettings = true }) { Text("${s.depth}/${s.threads}/${s.multiPv}", fontSize = 11.sp) }
                        }
                        if (!state.engineEnabled) {
                            Text(s.engineOff, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            state.lines.forEach { line ->
                                val wCp = line.scoreCp?.let { if (state.position.sideToMove == ChessColor.WHITE) it else -it }
                                val wMate = line.scoreMate?.let { if (state.position.sideToMove == ChessColor.WHITE) it else -it }
                                val scoreStr = formatEval(wCp, wMate)
                                Row(
                                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        scoreStr,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    var walkPos = state.position
                                    line.pvUci.take(8).forEachIndexed { idx, uci ->
                                        val mv = MoveGenerator.fromUci(walkPos, uci)
                                        val san = if (mv != null) {
                                            val txt = SanCodec.toSan(walkPos, mv)
                                            walkPos = MoveGenerator.applyMove(walkPos, mv)
                                            txt
                                        } else uci
                                        Text(
                                            san,
                                            fontSize = 12.sp,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                                .clickable { viewModel.playPvMove(line.pvUci, idx) }
                                                .padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (state.mode == AnalyzeMode.REVIEW) {
                // Coach Game Review summary & actions
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.isReviewing) {
                        OutlinedButton(onClick = { viewModel.cancelCoachReview() }) { Text(s.cancel) }
                    } else {
                        Button(
                            onClick = { viewModel.runCoachReview() },
                            enabled = state.mainlineNodes.isNotEmpty()
                        ) { Text(if (state.reviewReport == null) s.runCoachReview else s.resumeReview) }
                    }
                    if (state.reviewReport != null && !state.isReviewing) {
                        OutlinedButton(onClick = { viewModel.startRetryMistakes() }) { Text(s.retryMistakes) }
                    }
                }
                if (state.isReviewing && state.reviewTotalPlies > 0) {
                    Text("${s.runningReview} ${state.reviewCompletedPlies}/${state.reviewTotalPlies}", fontSize = 12.sp)
                    LinearProgressIndicator(
                        progress = { state.reviewCompletedPlies.toFloat() / state.reviewTotalPlies },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                state.reviewReport?.let { report ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text(s.white, fontWeight = FontWeight.Bold)
                                    Text("${s.accuracy}: ${"%.1f".format(report.whiteAccuracy)}%", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                                    Text("${s.estElo}: ${report.whiteEstElo}", fontSize = 11.sp)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(s.black, fontWeight = FontWeight.Bold)
                                    Text("${s.accuracy}: ${"%.1f".format(report.blackAccuracy)}%", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                                    Text("${s.estElo}: ${report.blackEstElo}", fontSize = 11.sp)
                                }
                            }
                            report.phaseStats.filter { it.moveCount > 0 }.forEach { ph ->
                                Text(
                                    "${s.phaseLabel(ph.phase)}: W ${"%.0f".format(ph.whiteAccuracy)}% • B ${"%.0f".format(ph.blackAccuracy)}% (${ph.moveCount})",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    AdvantageGraph(
                        evaluations = report.evaluations,
                        currentPly = state.mainlineNodes.firstOrNull { it.id == state.currentNodeId }?.ply ?: 0,
                        onSelectPly = { viewModel.jumpToPly(it) }
                    )

                    if (report.keyMoments.isNotEmpty()) {
                        Text(s.keyMoments, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                        report.keyMoments.forEach { km ->
                            val ev = report.evaluations.firstOrNull { it.ply == km.ply }
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable { viewModel.jumpToPly(km.ply) },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            "${s.plyLabel} ${km.ply}: ${if (isVi) km.titleVi else km.titleEn}",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = qualityColor(km.quality),
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(km.quality.symbol, color = qualityColor(km.quality), fontWeight = FontWeight.Bold)
                                    }
                                    Text(if (isVi) km.explanationVi else km.explanationEn, fontSize = 12.sp)
                                    if (ev != null) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (ev.quality in setOf(MoveQuality.BLUNDER, MoveQuality.MISTAKE, MoveQuality.MISS)) {
                                                TextButton(onClick = { viewModel.openWhyBlunder(ev) }) { Text(s.whyBlunder, fontSize = 12.sp) }
                                                val saved = ev.ply in state.savedFsrsPlies
                                                TextButton(onClick = { viewModel.saveMistakeToFsrs(ev) }, enabled = !saved) {
                                                    Text(if (saved) s.savedToFsrs else s.saveToFsrs, fontSize = 12.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (state.retryClearedAll) {
                    Text(s.allMistakesCleared, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(s.navAnalyze, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            IconButton(onClick = onOpenSettings) { Icon(Icons.Default.Settings, contentDescription = s.settings) }
        }

        TabRow(selectedTabIndex = state.mode.ordinal) {
            Tab(selected = state.mode == AnalyzeMode.LIVE, onClick = { viewModel.setMode(AnalyzeMode.LIVE) }, text = { Text(s.modeLiveAnalysis) })
            Tab(selected = state.mode == AnalyzeMode.REVIEW, onClick = { viewModel.setMode(AnalyzeMode.REVIEW) }, text = { Text(s.modeCoachReview) })
            Tab(selected = state.mode == AnalyzeMode.TOOLS, onClick = { viewModel.setMode(AnalyzeMode.TOOLS) }, text = { Text(s.modeTools) })
        }

        if (state.mode == AnalyzeMode.TOOLS) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = state.toolMode == ToolMode.BOARD_EDITOR, onClick = { viewModel.setToolMode(ToolMode.BOARD_EDITOR) }, label = { Text(s.toolBoardEditor) })
                    FilterChip(selected = state.toolMode == ToolMode.ENGINE_MATCH, onClick = { viewModel.setToolMode(ToolMode.ENGINE_MATCH) }, label = { Text(s.toolEngineMatch) })
                    FilterChip(selected = state.toolMode == ToolMode.IMPORT, onClick = { viewModel.setToolMode(ToolMode.IMPORT) }, label = { Text(s.toolImport) })
                }
                when (state.toolMode) {
                    ToolMode.BOARD_EDITOR -> BoardEditorPanel(
                        state = state,
                        viewModel = viewModel,
                        settings = settings,
                        onAnalyzeFen = { viewModel.loadFen(it) },
                        onPlayFen = { onContinueVsAi(it, Variant.STANDARD) },
                        onSearchFen = onSearchFenHistory
                    )
                    ToolMode.ENGINE_MATCH -> EngineMatchPanel(
                        state = state,
                        viewModel = viewModel,
                        settings = settings,
                        onTakeOver = onContinueVsAi
                    )
                    ToolMode.IMPORT -> ImportGamesPanel(state = state, viewModel = viewModel)
                }
            }
        } else if (isLandscape) {
            Row(Modifier.weight(1f).fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                EvalBar(whiteCp = state.evalWhiteCp, whiteMate = state.evalWhiteMate, vertical = true, flipped = state.flipped, modifier = Modifier.fillMaxHeight())
                Box(Modifier.fillMaxHeight(), contentAlignment = Alignment.Center) {
                    ChessBoard(
                        position = state.position,
                        boardTheme = settings.boardTheme,
                        pieceSet = settings.pieceSet,
                        flipped = state.flipped,
                        lastMove = state.lastMove,
                        arrows = arrows,
                        badge = state.lastMove?.let { mv -> curEval?.let { SquareBadge(mv.to, it.quality) } },
                        onMove = { viewModel.playMove(it) },
                        modifier = Modifier.fillMaxHeight()
                    )
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    panelContent()
                }
            }
        } else {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                EvalBar(whiteCp = state.evalWhiteCp, whiteMate = state.evalWhiteMate, vertical = false)
                ChessBoard(
                    position = state.position,
                    boardTheme = settings.boardTheme,
                    pieceSet = settings.pieceSet,
                    flipped = state.flipped,
                    lastMove = state.lastMove,
                    arrows = arrows,
                    badge = state.lastMove?.let { mv -> curEval?.let { SquareBadge(mv.to, it.quality) } },
                    onMove = { viewModel.playMove(it) },
                    modifier = Modifier.fillMaxWidth()
                )
                panelContent()
            }
        }
    }

    // Engine Config Dialog
    if (showEngineSettings) {
        var d by remember { mutableStateOf(state.depth.toFloat()) }
        var th by remember { mutableStateOf(state.threads.toFloat()) }
        var pv by remember { mutableStateOf(state.multiPv.toFloat()) }
        var hash by remember { mutableStateOf(state.hashMb.toFloat()) }
        AlertDialog(
            onDismissRequest = { showEngineSettings = false },
            title = { Text("Stockfish 19") },
            text = {
                Column {
                    Text("${s.depth}: ${d.roundToInt()}")
                    Slider(value = d, onValueChange = { d = it }, valueRange = 8f..24f)
                    Text("${s.threads}: ${th.roundToInt()}")
                    Slider(value = th, onValueChange = { th = it }, valueRange = 1f..4f)
                    Text("${s.multiPv}: ${pv.roundToInt()}")
                    Slider(value = pv, onValueChange = { pv = it }, valueRange = 1f..5f)
                    Text("${s.hashMb}: ${hash.roundToInt()}")
                    Slider(value = hash, onValueChange = { hash = it }, valueRange = 16f..128f)
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.updateLiveEngineConfig(d.roundToInt(), th.roundToInt(), hash.roundToInt(), pv.roundToInt())
                    showEngineSettings = false
                }) { Text(s.confirm) }
            },
            dismissButton = { TextButton(onClick = { showEngineSettings = false }) { Text(s.cancel) } }
        )
    }

    // "Why Blunder?" Interactive Refutation Dialog
    state.whyBlunderEval?.let { ev ->
        val startPos = remember(ev.fenBefore) { FenCodec.parse(ev.fenBefore) }
        val afterBlunder = remember(ev.fenBefore, ev.playedMoveUci) {
            val mv = MoveGenerator.fromUci(startPos, ev.playedMoveUci)
            if (mv != null) MoveGenerator.applyMove(startPos, mv) else startPos
        }
        val refPos = remember(afterBlunder, state.whyBlunderStep) {
            var p = afterBlunder
            for (u in ev.refutationPvUci.take(state.whyBlunderStep)) {
                val m = MoveGenerator.fromUci(p, u) ?: break
                p = MoveGenerator.applyMove(p, m)
            }
            p
        }
        AlertDialog(
            onDismissRequest = { viewModel.closeWhyBlunder() },
            title = { Text("${s.whyBlunder} (${ev.san}${ev.quality.symbol})", color = qualityColor(ev.quality)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChessBoard(
                        position = refPos,
                        boardTheme = settings.boardTheme,
                        pieceSet = settings.pieceSet,
                        flipped = !ev.isWhiteMove,
                        interactive = false,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(if (isVi) ev.coachExplanationVi else ev.coachExplanationEn, fontSize = 13.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { viewModel.stepWhyBlunder(-1) }, enabled = state.whyBlunderStep > 0) { Text(s.prev) }
                        Text("${state.whyBlunderStep}/${ev.refutationPvUci.size.coerceAtMost(6)}")
                        Button(onClick = { viewModel.stepWhyBlunder(1) }, enabled = state.whyBlunderStep < ev.refutationPvUci.size.coerceAtMost(6)) { Text(s.next) }
                    }
                }
            },
            confirmButton = { Button(onClick = { viewModel.closeWhyBlunder() }) { Text(s.close) } }
        )
    }

    // "Retry Mistakes" Interactive Drill Dialog
    val retryCur = state.retryQueue.getOrNull(state.retryIndex)
    if (retryCur != null) {
        val retryPos = remember(retryCur.fenBefore) { FenCodec.parse(retryCur.fenBefore) }
        AlertDialog(
            onDismissRequest = { viewModel.closeRetryMistakes() },
            title = { Text("${s.retryMistakes} (${state.retryIndex + 1}/${state.retryQueue.size})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${s.plyLabel} ${retryCur.ply}: ${retryCur.san}${retryCur.quality.symbol}", fontWeight = FontWeight.Bold)
                    ChessBoard(
                        position = retryPos,
                        boardTheme = settings.boardTheme,
                        pieceSet = settings.pieceSet,
                        flipped = !retryCur.isWhiteMove,
                        interactive = !state.retrySolved,
                        onMove = { viewModel.submitRetryMove(it) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    when {
                        state.retrySolved -> Text(s.correctMove, color = Color(0xFF4ADE80), fontWeight = FontWeight.Bold)
                        state.retryWrong -> Text(s.tryAgain, color = Color(0xFFF87171))
                    }
                }
            },
            confirmButton = {
                if (state.retrySolved) {
                    Button(onClick = { viewModel.nextRetryMistake() }) { Text(s.next) }
                } else {
                    TextButton(onClick = { viewModel.closeRetryMistakes() }) { Text(s.close) }
                }
            }
        )
    }
}
