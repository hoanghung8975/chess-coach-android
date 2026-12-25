package com.chesscoach.app.ui.play

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesscoach.app.i18n.LocalStrings
import com.chesscoach.app.ui.components.BoardArrow
import com.chesscoach.app.ui.components.ChessBoard
import com.chesscoach.app.ui.components.EvalBar
import com.chesscoach.app.ui.components.MoveQualityBadgeCircle
import com.chesscoach.app.ui.components.PlayerClockRow
import com.chesscoach.app.ui.components.SquareBadge
import com.chesscoach.app.ui.theme.qualityColor
import com.chesscoach.core.bot.BotStyle
import com.chesscoach.core.chess.Color as ChessColor
import com.chesscoach.core.chess.GameStatus
import com.chesscoach.core.data.settings.AppSettings
import com.chesscoach.core.review.MoveQuality
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayScreen(
    viewModel: PlayViewModel,
    settings: AppSettings,
    onOpenSettings: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenSymbolLegend: () -> Unit,
    onOpenReview: (Long) -> Unit,
    onAnalyzeGame: (pgn: String, openReview: Boolean, ply: Int, gameId: Long?) -> Unit
) {
    val s = LocalStrings.current
    val state by viewModel.state.collectAsState()
    val config = LocalConfiguration.current
    val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE

    var showControlDialog by remember { mutableStateOf(false) }
    val moveScroll = rememberScrollState()

    LaunchedEffect(state.movesSan.size) {
        moveScroll.animateScrollTo(moveScroll.maxValue)
    }

    val arrows = remember(state.hintMove, state.threatMove, state.config.showArrows) {
        buildList {
            if (state.config.showArrows) {
                state.hintMove?.let { add(BoardArrow(it.from, it.to, Color(0xFF22C55E))) }
                state.threatMove?.let { add(BoardArrow(it.from, it.to, Color(0xFFEF4444))) }
            }
        }
    }

    val topIsWhite = state.flipped
    val topName = if (topIsWhite) {
        if (state.config.whiteIsAi) "AI • Elo ${state.config.botElo}" else s.white
    } else {
        if (state.config.blackIsAi) "AI • Elo ${state.config.botElo}" else s.black
    }
    val botName = if (topIsWhite) {
        if (state.config.blackIsAi) "AI • Elo ${state.config.botElo}" else s.black
    } else {
        if (state.config.whiteIsAi) "AI • Elo ${state.config.botElo}" else s.white
    }
    val topBadge = if (state.isBotThinking && (state.position.sideToMove == ChessColor.WHITE) == topIsWhite) s.thinking else null
    val bottomBadge = if (state.isBotThinking && (state.position.sideToMove == ChessColor.WHITE) != topIsWhite) s.thinking else null

    val boardContent: @Composable (Modifier) -> Unit = { mod ->
        ChessBoard(
            position = state.position,
            modifier = mod,
            boardTheme = settings.boardTheme,
            pieceSet = settings.pieceSet,
            flipped = state.flipped,
            interactive = state.status == GameStatus.IN_PROGRESS && state.resignedBy == null && state.flaggedBy == null && !state.isBotThinking,
            hapticsEnabled = settings.hapticsEnabled,
            lastMove = state.lastMove,
            arrows = arrows,
            badge = state.lastMove?.let { mv ->
                state.lastMoveQuality?.let { q -> SquareBadge(mv.to, q) }
            },
            onMove = { viewModel.onUserMove(it) }
        )
    }

    val controlsContent: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            if (state.bleOutOfSync) {
                Text(
                    text = s.syncBoardHint,
                    color = Color(0xFFF59E0B),
                    fontSize = 11.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x33F59E0B))
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                )
            }

            // Compact 28dp auto-scrolling move strip with embedded clickable quality badge
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (state.movesSan.isEmpty()) {
                            Text(
                                text = s.tapPieceOrDragHint,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(moveScroll),
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                state.movesSan.chunked(2).forEachIndexed { idx, pair ->
                                    val text = if (pair.size == 2) "${idx + 1}. ${pair[0]} ${pair[1]}" else "${idx + 1}. ${pair[0]}"
                                    Text(
                                        text = text,
                                        fontSize = 11.sp,
                                        color = if (idx == (state.movesSan.size - 1) / 2) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (idx == (state.movesSan.size - 1) / 2) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }
                    state.lastMoveQuality?.let { q ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { onOpenSymbolLegend() }
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            MoveQualityBadgeCircle(q, size = 16.dp)
                            Text(
                                s.moveQualityLabel(q),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Unified 46dp Labeled Action Dock
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    DockActionButton(Icons.Default.Add, s.newGame, Modifier.weight(1f)) { viewModel.openSetupSheet(true) }
                    DockActionButton(Icons.Default.SwapHoriz, s.switchControl, Modifier.weight(1f)) { showControlDialog = true }
                    DockActionButton(Icons.Default.Lightbulb, s.hint, Modifier.weight(1f)) { viewModel.requestHint() }
                    DockActionButton(Icons.AutoMirrored.Filled.Undo, s.undo, Modifier.weight(1f)) { viewModel.undo() }
                    DockActionButton(Icons.Default.ScreenRotation, s.flip, Modifier.weight(1f)) { viewModel.toggleFlip() }
                    DockActionButton(Icons.Default.Flag, s.resign, Modifier.weight(1f)) { viewModel.resign() }
                }
            }

            // Sleek single-row Coach Control Bar (3 compact toggles + direct Analyze & Coach Review buttons)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    CompactTogglePill(
                        label = s.alertShort,
                        selected = state.config.blunderAlert,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.toggleCoachSetting(blunderAlert = !state.config.blunderAlert) }
                    )
                    CompactTogglePill(
                        label = s.evalShort,
                        selected = state.config.showEvalBar,
                        modifier = Modifier.weight(0.85f),
                        onClick = { viewModel.toggleCoachSetting(showEvalBar = !state.config.showEvalBar) }
                    )
                    CompactTogglePill(
                        label = s.arrowsShort,
                        selected = state.config.showArrows,
                        modifier = Modifier.weight(0.95f),
                        onClick = { viewModel.toggleCoachSetting(showArrows = !state.config.showArrows) }
                    )
                    CompactActionPill(
                        icon = Icons.Default.Analytics,
                        label = s.analyzeNow,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        onClick = {
                            onAnalyzeGame(
                                viewModel.exportCurrentGamePgn(),
                                false,
                                viewModel.currentPly(),
                                state.savedGameId
                            )
                        }
                    )
                    CompactActionPill(
                        icon = Icons.Default.School,
                        label = s.coachShort,
                        containerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f),
                        contentColor = MaterialTheme.colorScheme.secondary,
                        onClick = {
                            onAnalyzeGame(
                                viewModel.exportCurrentGamePgn(),
                                true,
                                viewModel.currentPly(),
                                state.savedGameId
                            )
                        }
                    )
                }
            }

            // Game over card
            val finished = state.status != GameStatus.IN_PROGRESS || state.resignedBy != null || state.flaggedBy != null
            if (finished) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val reason = when {
                            state.resignedBy != null -> "${s.resign} (${if (state.resignedBy == ChessColor.WHITE) s.white else s.black})"
                            state.flaggedBy != null -> "0:00 (${if (state.flaggedBy == ChessColor.WHITE) s.white else s.black})"
                            state.status == GameStatus.CHECKMATE -> s.checkmate
                            state.status == GameStatus.STALEMATE -> s.stalemate
                            else -> s.draw
                        }
                        Text("${s.gameOver}: $reason", fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    val gid = state.savedGameId
                                    if (gid != null) {
                                        onOpenReview(gid)
                                    } else {
                                        onAnalyzeGame(
                                            viewModel.exportCurrentGamePgn(),
                                            true,
                                            viewModel.currentPly(),
                                            null
                                        )
                                    }
                                }
                            ) { Text(s.coachReview) }
                            OutlinedButton(onClick = { viewModel.openSetupSheet(true) }) { Text(s.newGame) }
                        }
                    }
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Slim 38dp header row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(s.navPlay, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (state.config.chess960) {
                    Text(
                        "960",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.secondary)
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
            Row {
                IconButton(onClick = onOpenHelp, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = s.help, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onOpenSettings, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Settings, contentDescription = s.settings, modifier = Modifier.size(20.dp))
                }
            }
        }

        if (isLandscape) {
            Row(modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (state.config.showEvalBar) {
                    EvalBar(
                        whiteCp = state.evalWhiteCp,
                        whiteMate = state.evalWhiteMate,
                        vertical = true,
                        flipped = state.flipped,
                        modifier = Modifier.fillMaxHeight()
                    )
                }
                Box(modifier = Modifier.fillMaxHeight(), contentAlignment = Alignment.Center) {
                    boardContent(Modifier.fillMaxHeight())
                }
                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PlayerClockRow(
                        name = topName,
                        isWhiteSide = topIsWhite,
                        isActive = (state.position.sideToMove == ChessColor.WHITE) == topIsWhite,
                        remainingMs = if (topIsWhite) state.whiteClockMs else state.blackClockMs,
                        badgeText = topBadge
                    )
                    PlayerClockRow(
                        name = botName,
                        isWhiteSide = !topIsWhite,
                        isActive = (state.position.sideToMove == ChessColor.WHITE) != topIsWhite,
                        remainingMs = if (topIsWhite) state.blackClockMs else state.whiteClockMs,
                        badgeText = bottomBadge
                    )
                    controlsContent()
                }
            }
        } else {
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                PlayerClockRow(
                    name = topName,
                    isWhiteSide = topIsWhite,
                    isActive = (state.position.sideToMove == ChessColor.WHITE) == topIsWhite,
                    remainingMs = if (topIsWhite) state.whiteClockMs else state.blackClockMs,
                    badgeText = topBadge,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                // Edge-to-edge EvalBar flush above full-width ChessBoard (0dp horizontal padding!)
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (state.config.showEvalBar) {
                        EvalBar(whiteCp = state.evalWhiteCp, whiteMate = state.evalWhiteMate, vertical = false)
                    }
                    boardContent(Modifier.fillMaxWidth())
                }
                PlayerClockRow(
                    name = botName,
                    isWhiteSide = !topIsWhite,
                    isActive = (state.position.sideToMove == ChessColor.WHITE) != topIsWhite,
                    remainingMs = if (topIsWhite) state.blackClockMs else state.whiteClockMs,
                    badgeText = bottomBadge,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                Box(modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)) {
                    controlsContent()
                }
                Spacer(Modifier.height(4.dp))
            }
        }
    }

    // Blunder Alert dialog
    state.blunderWarning?.let { warn ->
        AlertDialog(
            onDismissRequest = { viewModel.cancelBlunderTakeBack() },
            title = {
                Text(
                    if (warn.quality == MoveQuality.BLUNDER) s.blunderDetectedTitle else s.mistakeDetectedTitle,
                    color = qualityColor(warn.quality),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MoveQualityBadgeCircle(warn.quality, size = 26.dp)
                        Text(
                            "${s.moveQualityLabel(warn.quality)} (${warn.quality.symbol}) • -${warn.winPctDrop.roundToInt()}%",
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(s.moveQualityDesc(warn.quality), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${s.bestMoveLabel}: ${warn.bestMoveUci}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
            },
            confirmButton = {
                Button(onClick = { viewModel.cancelBlunderTakeBack() }) { Text(s.takeBack) }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.confirmKeepBlunderMove() }) { Text(s.keepMove) }
            }
        )
    }

    // Mid-game Hot-Swap Dialog
    if (showControlDialog) {
        var wAi by remember { mutableStateOf(state.config.whiteIsAi) }
        var bAi by remember { mutableStateOf(state.config.blackIsAi) }
        AlertDialog(
            onDismissRequest = { showControlDialog = false },
            title = { Text(s.switchControlTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(s.whiteControl)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = !wAi, onClick = { wAi = false }, label = { Text(s.human) })
                            FilterChip(selected = wAi, onClick = { wAi = true }, label = { Text(s.ai) })
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(s.blackControl)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = !bAi, onClick = { bAi = false }, label = { Text(s.human) })
                            FilterChip(selected = bAi, onClick = { bAi = true }, label = { Text(s.ai) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.updateControl(wAi, bAi)
                    showControlDialog = false
                }) { Text(s.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { showControlDialog = false }) { Text(s.cancel) }
            }
        )
    }

    // Redesigned Modern New Game Setup Bottom Sheet (scrollable body + pinned Start button)
    if (state.showSetupSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var vsBot by remember { mutableStateOf(state.config.whiteIsAi || state.config.blackIsAi) }
        var elo by remember { mutableIntStateOf(state.config.botElo) }
        var style by remember { mutableStateOf(state.config.botStyle) }
        var chess960 by remember { mutableStateOf(state.config.chess960) }
        var colorChoice by remember {
            mutableStateOf(
                when {
                    state.config.whiteIsAi && !state.config.blackIsAi -> PlayerColorChoice.BLACK
                    else -> PlayerColorChoice.WHITE
                }
            )
        }
        val initialPreset = remember {
            TimeControlPreset.entries.firstOrNull {
                if (state.config.untimed) it.untimed
                else !it.untimed && it.baseMinutes == state.config.baseMinutes && it.incrementSec == state.config.incrementSec
            }
        }
        var preset by remember { mutableStateOf(initialPreset ?: TimeControlPreset.CASUAL) }
        var useCustom by remember { mutableStateOf(initialPreset == null && !state.config.untimed) }
        var customMin by remember { mutableIntStateOf(state.config.baseMinutes.coerceIn(1, 60)) }
        var customInc by remember { mutableIntStateOf(state.config.incrementSec.coerceIn(0, 30)) }

        ModalBottomSheet(
            onDismissRequest = { viewModel.openSetupSheet(false) },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 640.dp)
                    .padding(horizontal = 18.dp)
            ) {
                Text(
                    s.newGame,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 10.dp)
                )

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Mode Cards (Vs AI vs 2 Players)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SetupChoiceCard(
                            icon = Icons.Default.SmartToy,
                            title = s.vsBot,
                            subtitle = s.playVsAiSubtitle,
                            selected = vsBot,
                            modifier = Modifier.weight(1f),
                            onClick = { vsBot = true }
                        )
                        SetupChoiceCard(
                            icon = Icons.Default.Group,
                            title = s.twoPlayers,
                            subtitle = s.twoPlayersSubtitle,
                            selected = !vsBot,
                            modifier = Modifier.weight(1f),
                            onClick = { vsBot = false }
                        )
                    }

                    // Chess960 inline switch card
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(s.chess960, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text(s.chess960Desc, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = chess960, onCheckedChange = { chess960 = it })
                        }
                    }

                    if (vsBot) {
                        // AI Strength & Style Card
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(s.botElo, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text(
                                        "Elo $elo • ${s.eloTierLabel(elo)}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer)
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(600, 1200, 1800, 2500).forEach { presetElo ->
                                        CompactTogglePill(
                                            label = "$presetElo",
                                            selected = elo == presetElo,
                                            modifier = Modifier.weight(1f),
                                            onClick = { elo = presetElo }
                                        )
                                    }
                                }
                                Slider(
                                    value = elo.toFloat(),
                                    onValueChange = { elo = ((it / 50f).roundToInt() * 50).coerceIn(400, 3000) },
                                    valueRange = 400f..3000f
                                )

                                // 2x2 Playstyle grid
                                Text(s.botStyle, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                val styleRows = BotStyle.entries.chunked(2)
                                styleRows.forEach { rowItems ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        rowItems.forEach { st ->
                                            CompactTogglePill(
                                                label = s.botStyleLabel(st),
                                                selected = style == st,
                                                modifier = Modifier.weight(1f),
                                                heightDp = 34,
                                                onClick = { style = st }
                                            )
                                        }
                                    }
                                }

                                // 3 visual Color Cards
                                Text(s.playAs, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ColorChoiceCard(
                                        label = s.white,
                                        selected = colorChoice == PlayerColorChoice.WHITE,
                                        modifier = Modifier.weight(1f),
                                        iconContent = {
                                            Box(
                                                Modifier
                                                    .size(20.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFFF8FAFC))
                                                    .border(1.5.dp, Color(0xFF475569), CircleShape)
                                            )
                                        },
                                        onClick = { colorChoice = PlayerColorChoice.WHITE }
                                    )
                                    ColorChoiceCard(
                                        label = s.random,
                                        selected = colorChoice == PlayerColorChoice.RANDOM,
                                        modifier = Modifier.weight(1f),
                                        iconContent = {
                                            Icon(Icons.Default.Shuffle, contentDescription = null, modifier = Modifier.size(20.dp))
                                        },
                                        onClick = { colorChoice = PlayerColorChoice.RANDOM }
                                    )
                                    ColorChoiceCard(
                                        label = s.black,
                                        selected = colorChoice == PlayerColorChoice.BLACK,
                                        modifier = Modifier.weight(1f),
                                        iconContent = {
                                            Box(
                                                Modifier
                                                    .size(20.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFF0F172A))
                                                    .border(1.5.dp, Color(0xFF94A3B8), CircleShape)
                                            )
                                        },
                                        onClick = { colorChoice = PlayerColorChoice.BLACK }
                                    )
                                }
                            }
                        }
                    }

                    // Time Control Card
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(s.timeControl, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            val casualSelected = !useCustom && preset == TimeControlPreset.CASUAL
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (casualSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                                    .border(
                                        width = if (casualSelected) 1.5.dp else 1.dp,
                                        color = if (casualSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable { useCustom = false; preset = TimeControlPreset.CASUAL }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(s.casual, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text(s.casualSubtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }

                            val timedPresets = TimeControlPreset.entries.filter { !it.untimed }
                            val gridItems: List<TimeControlPreset?> = timedPresets + listOf(null) // null = Custom
                            gridItems.chunked(3).forEach { rowItems ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    rowItems.forEach { p ->
                                        if (p == null) {
                                            CompactTogglePill(
                                                label = s.customClock,
                                                selected = useCustom,
                                                modifier = Modifier.weight(1f),
                                                heightDp = 34,
                                                onClick = { useCustom = true }
                                            )
                                        } else {
                                            CompactTogglePill(
                                                label = p.label,
                                                selected = !useCustom && preset == p,
                                                modifier = Modifier.weight(1f),
                                                heightDp = 34,
                                                onClick = { useCustom = false; preset = p }
                                            )
                                        }
                                    }
                                }
                            }
                            if (useCustom) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("${s.minutesLabel}: $customMin  •  ${s.incrementSecLabel}: $customInc", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                    Slider(value = customMin.toFloat(), onValueChange = { customMin = it.roundToInt().coerceIn(1, 60) }, valueRange = 1f..60f)
                                    Slider(value = customInc.toFloat(), onValueChange = { customInc = it.roundToInt().coerceIn(0, 30) }, valueRange = 0f..30f)
                                }
                            }
                        }
                    }
                }

                // Pinned Start Match CTA
                Spacer(Modifier.height(10.dp))
                Button(
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    onClick = {
                        val cfg = PlayConfig(
                            whiteIsAi = false,
                            blackIsAi = vsBot,
                            botElo = elo,
                            botStyle = style,
                            chess960 = chess960,
                            baseMinutes = if (useCustom) customMin else preset.baseMinutes,
                            incrementSec = if (useCustom) customInc else preset.incrementSec,
                            untimed = !useCustom && preset.untimed,
                            blunderAlert = state.config.blunderAlert,
                            showEvalBar = state.config.showEvalBar,
                            showArrows = state.config.showArrows
                        )
                        viewModel.startNewGame(cfg, if (vsBot) colorChoice else PlayerColorChoice.WHITE)
                    }
                ) {
                    Text(s.startMatchNow, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}

@Composable
private fun SetupChoiceCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
        Text(subtitle, fontSize = 10.sp, lineHeight = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
    }
}

@Composable
private fun ColorChoiceCard(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    iconContent: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        iconContent()
        Text(label, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1, textAlign = TextAlign.Center)
    }
}

@Composable
private fun CompactTogglePill(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    heightDp: Int = 28,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(heightDp.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
            .border(
                width = if (selected) 1.dp else 0.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CompactActionPill(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .height(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(containerColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(icon, contentDescription = label, tint = contentColor, modifier = Modifier.size(13.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = contentColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
internal fun DockActionButton(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 3.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(19.dp)
        )
        Spacer(Modifier.height(1.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            letterSpacing = (-0.2).sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
