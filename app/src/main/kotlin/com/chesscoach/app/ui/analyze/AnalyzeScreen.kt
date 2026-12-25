package com.chesscoach.app.ui.analyze

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesscoach.app.i18n.LocalStrings
import com.chesscoach.app.ui.components.AdvantageGraph
import com.chesscoach.app.ui.components.BoardArrow
import com.chesscoach.app.ui.components.ChessBoard
import com.chesscoach.app.ui.components.EvalBar
import com.chesscoach.app.ui.components.MoveQualityBadgeCircle
import com.chesscoach.app.ui.components.SquareBadge
import com.chesscoach.app.ui.components.formatEval
import com.chesscoach.app.ui.play.DockActionButton
import com.chesscoach.app.ui.theme.qualityColor
import com.chesscoach.core.chess.Color as ChessColor
import com.chesscoach.core.chess.FenCodec
import com.chesscoach.core.chess.MoveGenerator
import com.chesscoach.core.chess.SanCodec
import com.chesscoach.core.chess.Variant
import com.chesscoach.core.data.settings.AppLanguage
import com.chesscoach.core.data.settings.AppSettings
import com.chesscoach.core.review.MoveQuality

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnalyzeScreen(
    viewModel: AnalyzeViewModel,
    settings: AppSettings,
    hasActivePlayGame: Boolean,
    onLoadActivePlayGame: (openReview: Boolean) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenSymbolLegend: () -> Unit,
    onContinueVsAi: (String, Variant) -> Unit,
    onSearchFenHistory: (String) -> Unit
) {
    val s = LocalStrings.current
    val state by viewModel.state.collectAsState()
    val isVi = settings.language == AppLanguage.VI
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    val evalByPly = remember(state.reviewReport) {
        state.reviewReport?.evaluations?.associateBy { it.ply }.orEmpty()
    }
    val curEval = evalByPly[state.mainlineNodes.firstOrNull { it.id == state.currentNodeId }?.ply ?: -1]

    val whiteIsAi = isAiPlayerName(state.whitePlayerName)
    val blackIsAi = isAiPlayerName(state.blackPlayerName)
    val isHumanVsAi = whiteIsAi xor blackIsAi
    val whiteSideTag = when {
        isHumanVsAi && !whiteIsAi -> "${s.white} (${s.youLabel})"
        isHumanVsAi && whiteIsAi -> "${s.white} (${s.ai})"
        else -> s.white
    }
    val blackSideTag = when {
        isHumanVsAi && !blackIsAi -> "${s.black} (${s.youLabel})"
        isHumanVsAi && blackIsAi -> "${s.black} (${s.ai})"
        else -> s.black
    }
    fun sideMatchesFocus(isWhiteMove: Boolean): Boolean = when (state.reviewFocusSide) {
        ReviewSideFilter.WHITE -> isWhiteMove
        ReviewSideFilter.BLACK -> !isWhiteMove
        ReviewSideFilter.BOTH -> true
    }
    fun moveNotation(ply: Int, san: String): String {
        val moveNum = (ply + 1) / 2
        return if (ply % 2 == 1) "$moveNum. $san" else "$moveNum... $san"
    }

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

            // Unified Labeled Transport Dock
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DockActionButton(Icons.Default.ChevronLeft, s.prev, Modifier.weight(1f)) { viewModel.stepBack() }
                    DockActionButton(Icons.Default.ChevronRight, s.next, Modifier.weight(1f)) { viewModel.stepForward() }
                    DockActionButton(Icons.Default.ScreenRotation, s.flip, Modifier.weight(1f)) { viewModel.toggleFlip() }
                    DockActionButton(
                        icon = if (state.engineEnabled) Icons.Default.Stop else Icons.Default.PlayArrow,
                        label = s.ai,
                        modifier = Modifier.weight(1f)
                    ) { viewModel.toggleEngine() }
                    DockActionButton(
                        icon = Icons.Default.SportsEsports,
                        label = if (isVi) "Đấu AI" else "Play AI",
                        modifier = Modifier.weight(1f)
                    ) { onContinueVsAi(FenCodec.toFen(state.position), state.position.variant) }
                }
            }

            // Quick 1-tap carry-over pill when user is in LIVE mode with no game loaded yet
            if (state.mode == AnalyzeMode.LIVE && hasActivePlayGame && state.activeGameId == null && state.mainlineNodes.isEmpty()) {
                OutlinedButton(
                    onClick = { onLoadActivePlayGame(false) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(s.loadActiveGame, fontSize = 12.sp) }
            }

            // Move strip
            if (state.activeBranchSan.isNotEmpty() || state.mainlineNodes.isNotEmpty()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    state.mainlineNodes.forEach { node ->
                        val selected = node.id == state.currentNodeId
                        val ev = evalByPly[node.ply]
                        val inFocus = state.mode != AnalyzeMode.REVIEW || sideMatchesFocus(node.ply % 2 == 1)
                        val qColor = ev?.let { qualityColor(it.quality) }
                        val symbolSuffix = if (inFocus) {
                            ev?.quality?.takeIf {
                                it != MoveQuality.GOOD && it != MoveQuality.EXCELLENT && it != MoveQuality.BOOK && it != MoveQuality.BEST
                            }?.symbol.orEmpty()
                        } else ""
                        Text(
                            text = "${if (node.ply % 2 == 1) "${(node.ply + 1) / 2}." else ""}${node.san ?: ""}$symbolSuffix",
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = when {
                                selected -> MaterialTheme.colorScheme.onPrimary
                                inFocus && qColor != null && ev.quality in setOf(MoveQuality.BLUNDER, MoveQuality.MISTAKE, MoveQuality.MISS, MoveQuality.BRILLIANT, MoveQuality.GREAT) -> qColor
                                !inFocus -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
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

            // Current Move Coach Banner (clearly identifies whether You or AI played this move)
            curEval?.let { ev ->
                val sym = if (ev.quality == MoveQuality.BOOK) "B" else ev.quality.symbol
                val matchesFocus = sideMatchesFocus(ev.isWhiteMove)
                val sideLabel = if (ev.isWhiteMove) whiteSideTag else blackSideTag
                val sideDot = if (ev.isWhiteMove) "⚪" else "⚫"
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth().alpha(if (matchesFocus) 1f else 0.72f)
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    "$sideDot $sideLabel",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (matchesFocus) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(
                                            if (matchesFocus) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                            else MaterialTheme.colorScheme.surfaceVariant
                                        )
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                                Text(
                                    moveNotation(ev.ply, ev.san),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                s.symbolGuideShort,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f))
                                    .clickable { onOpenSymbolLegend() }
                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MoveQualityBadgeCircle(ev.quality, size = 24.dp)
                            Text(
                                "${s.moveQualityLabel(ev.quality)} ($sym)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        val explanation = if (isVi) ev.coachExplanationVi else ev.coachExplanationEn
                        if (explanation.isNotBlank()) {
                            Text(explanation, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            if (state.mode == AnalyzeMode.LIVE) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(s.aiCoachSuggestions, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            val statusText = when {
                                !state.engineEnabled -> s.aiPaused
                                state.lines.isEmpty() -> s.aiAnalyzing
                                else -> s.aiReady
                            }
                            val statusColor = when {
                                !state.engineEnabled -> MaterialTheme.colorScheme.onSurfaceVariant
                                state.lines.isEmpty() -> MaterialTheme.colorScheme.secondary
                                else -> MaterialTheme.colorScheme.primary
                            }
                            Text(
                                statusText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = statusColor,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(statusColor.copy(alpha = 0.14f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (!state.engineEnabled) {
                            Text(s.engineOff, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            Text(s.tapMoveToPreview, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            state.lines.forEachIndexed { lineIdx, line ->
                                val wCp = line.scoreCp?.let { if (state.position.sideToMove == ChessColor.WHITE) it else -it }
                                val wMate = line.scoreMate?.let { if (state.position.sideToMove == ChessColor.WHITE) it else -it }
                                val scoreStr = formatEval(wCp, wMate)
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (lineIdx == 0) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                        )
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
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
                                            fontWeight = if (idx == 0) FontWeight.SemiBold else FontWeight.Normal,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(MaterialTheme.colorScheme.surface)
                                                .clickable { viewModel.playPvMove(line.pvUci, idx) }
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (state.mode == AnalyzeMode.REVIEW) {
                if (state.mainlineNodes.isEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                s.noGameLoadedForReview,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (hasActivePlayGame) {
                                    Button(onClick = { onLoadActivePlayGame(true) }) {
                                        Text(s.loadAndReviewActiveGame, fontSize = 12.sp)
                                    }
                                }
                                OutlinedButton(onClick = onOpenHistory) {
                                    Text(s.openFromHistory, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                } else {
                    // Coach Game Review summary & actions
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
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
                        OutlinedButton(onClick = onOpenSymbolLegend) { Text(s.symbolGuideShort) }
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
                    // Side focus filter bar (auto-selects human player side in AI games)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            s.reviewSideLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FilterChip(
                            selected = state.reviewFocusSide == ReviewSideFilter.WHITE,
                            onClick = { viewModel.setReviewFocusSide(ReviewSideFilter.WHITE) },
                            label = { Text("⚪ $whiteSideTag", fontSize = 11.sp, maxLines = 1) }
                        )
                        FilterChip(
                            selected = state.reviewFocusSide == ReviewSideFilter.BLACK,
                            onClick = { viewModel.setReviewFocusSide(ReviewSideFilter.BLACK) },
                            label = { Text("⚫ $blackSideTag", fontSize = 11.sp, maxLines = 1) }
                        )
                        FilterChip(
                            selected = state.reviewFocusSide == ReviewSideFilter.BOTH,
                            onClick = { viewModel.setReviewFocusSide(ReviewSideFilter.BOTH) },
                            label = { Text(s.bothSides, fontSize = 11.sp, maxLines = 1) }
                        )
                    }

                    val whiteFocused = state.reviewFocusSide == ReviewSideFilter.WHITE
                    val blackFocused = state.reviewFocusSide == ReviewSideFilter.BLACK
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (whiteFocused) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else Color.Transparent)
                                        .border(
                                            width = if (whiteFocused) 1.dp else 0.dp,
                                            color = if (whiteFocused) MaterialTheme.colorScheme.primary else Color.Transparent,
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable { viewModel.setReviewFocusSide(ReviewSideFilter.WHITE) }
                                        .padding(8.dp)
                                ) {
                                    Text("⚪ $whiteSideTag", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${s.accuracy}: ${"%.1f".format(report.whiteAccuracy)}%", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                                    Text("${s.estElo}: ${report.whiteEstElo}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (blackFocused) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else Color.Transparent)
                                        .border(
                                            width = if (blackFocused) 1.dp else 0.dp,
                                            color = if (blackFocused) MaterialTheme.colorScheme.primary else Color.Transparent,
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable { viewModel.setReviewFocusSide(ReviewSideFilter.BLACK) }
                                        .padding(8.dp)
                                ) {
                                    Text("⚫ $blackSideTag", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${s.accuracy}: ${"%.1f".format(report.blackAccuracy)}%", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                                    Text("${s.estElo}: ${report.blackEstElo}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

                    val displayedMoments = remember(report, state.reviewFocusSide) {
                        selectKeyMomentsForSide(report.evaluations, state.reviewFocusSide)
                    }
                    Text(
                        "${s.keyMoments} (${displayedMoments.size})",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall
                    )
                    if (displayedMoments.isEmpty() && !state.isReviewing) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                s.noKeyMomentsForSide,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else {
                        displayedMoments.forEach { ev ->
                            val sideDot = if (ev.isWhiteMove) "⚪" else "⚫"
                            val sideLabel = if (ev.isWhiteMove) whiteSideTag else blackSideTag
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable { viewModel.jumpToPly(ev.ply) },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f).padding(end = 6.dp)
                                        ) {
                                            Text(
                                                "$sideDot $sideLabel",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                                            )
                                            Text(
                                                moveNotation(ev.ply, ev.san),
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                color = qualityColor(ev.quality),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                                .clickable { onOpenSymbolLegend() }
                                                .padding(horizontal = 6.dp, vertical = 3.dp)
                                        ) {
                                            MoveQualityBadgeCircle(ev.quality, size = 20.dp)
                                            Text(
                                                s.moveQualityLabel(ev.quality),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    Text(
                                        if (isVi) ev.coachTitleVi else ev.coachTitleEn,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                        color = qualityColor(ev.quality)
                                    )
                                    Text(if (isVi) ev.coachExplanationVi else ev.coachExplanationEn, fontSize = 12.sp)
                                    if (ev.quality in setOf(MoveQuality.BLUNDER, MoveQuality.MISTAKE, MoveQuality.MISS)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                if (state.retryClearedAll) {
                    Text(s.allMistakesCleared, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(s.navAnalyze, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row {
                IconButton(onClick = onOpenHelp) { Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = s.help) }
                IconButton(onClick = onOpenSettings) { Icon(Icons.Default.Settings, contentDescription = s.settings) }
            }
        }

        TabRow(selectedTabIndex = state.mode.ordinal) {
            Tab(selected = state.mode == AnalyzeMode.LIVE, onClick = { viewModel.setMode(AnalyzeMode.LIVE) }, text = { Text(s.modeLiveAnalysis, maxLines = 1) })
            Tab(selected = state.mode == AnalyzeMode.REVIEW, onClick = { viewModel.setMode(AnalyzeMode.REVIEW) }, text = { Text(s.modeCoachReview, maxLines = 1) })
            Tab(selected = state.mode == AnalyzeMode.TOOLS, onClick = { viewModel.setMode(AnalyzeMode.TOOLS) }, text = { Text(s.modeTools, maxLines = 1) })
        }

        if (state.mode == AnalyzeMode.TOOLS) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 12.dp)
                ) {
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
                    ToolMode.IMPORT -> Box(Modifier.padding(horizontal = 12.dp)) {
                        ImportGamesPanel(state = state, viewModel = viewModel)
                    }
                }
            }
        } else if (isLandscape) {
            Row(Modifier.weight(1f).fillMaxWidth().padding(6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
            // Edge-to-edge EvalBar + Full-Width ChessBoard (0dp side margins!)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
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
                Box(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                    panelContent()
                }
            }
        }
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
        val refLastMove = remember(afterBlunder, state.whyBlunderStep) {
            if (state.whyBlunderStep == 0) null else {
                var p = afterBlunder
                var last: com.chesscoach.core.chess.Move? = null
                for (u in ev.refutationPvUci.take(state.whyBlunderStep)) {
                    val m = MoveGenerator.fromUci(p, u) ?: break
                    last = m
                    p = MoveGenerator.applyMove(p, m)
                }
                last
            }
        }
        val evSideLabel = if (ev.isWhiteMove) whiteSideTag else blackSideTag
        val whyFlipped = when (state.reviewFocusSide) {
            ReviewSideFilter.WHITE -> false
            ReviewSideFilter.BLACK -> true
            ReviewSideFilter.BOTH -> !ev.isWhiteMove
        }
        AlertDialog(
            onDismissRequest = { viewModel.closeWhyBlunder() },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MoveQualityBadgeCircle(ev.quality, size = 24.dp)
                    Column {
                        Text(
                            "${s.whyBlunder}: ${moveNotation(ev.ply, ev.san)}",
                            color = qualityColor(ev.quality),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "${if (ev.isWhiteMove) "⚪" else "⚫"} $evSideLabel",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChessBoard(
                        position = refPos,
                        boardTheme = settings.boardTheme,
                        pieceSet = settings.pieceSet,
                        flipped = whyFlipped,
                        lastMove = refLastMove,
                        cornerRadius = 6.dp,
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
        val retrySideLabel = if (retryCur.isWhiteMove) whiteSideTag else blackSideTag
        AlertDialog(
            onDismissRequest = { viewModel.closeRetryMistakes() },
            title = { Text("${s.retryMistakes} (${state.retryIndex + 1}/${state.retryQueue.size})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "${moveNotation(retryCur.ply, retryCur.san)} • ${if (retryCur.isWhiteMove) "⚪" else "⚫"} $retrySideLabel (${s.moveQualityLabel(retryCur.quality)})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    ChessBoard(
                        position = retryPos,
                        boardTheme = settings.boardTheme,
                        pieceSet = settings.pieceSet,
                        flipped = !retryCur.isWhiteMove,
                        cornerRadius = 6.dp,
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
