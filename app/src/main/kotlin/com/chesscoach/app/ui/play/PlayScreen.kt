package com.chesscoach.app.ui.play

import android.content.res.Configuration
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Undo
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesscoach.app.i18n.LocalStrings
import com.chesscoach.app.ui.components.BoardArrow
import com.chesscoach.app.ui.components.ChessBoard
import com.chesscoach.app.ui.components.EvalBar
import com.chesscoach.app.ui.components.PlayerClockRow
import com.chesscoach.app.ui.components.SquareBadge
import com.chesscoach.app.ui.theme.qualityColor
import com.chesscoach.core.bot.BotStyle
import com.chesscoach.core.chess.Color as ChessColor
import com.chesscoach.core.chess.GameStatus
import com.chesscoach.core.data.settings.AppSettings
import com.chesscoach.core.review.MoveQuality
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlayScreen(
    viewModel: PlayViewModel,
    settings: AppSettings,
    onOpenSettings: () -> Unit,
    onOpenReview: (Long) -> Unit,
    onAnalyzeFen: (String) -> Unit
) {
    val s = LocalStrings.current
    val state by viewModel.state.collectAsState()
    val config = LocalConfiguration.current
    val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE

    var showControlDialog by remember { mutableStateOf(false) }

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
        if (state.config.whiteIsAi) "Stockfish ${state.config.botElo}" else s.white
    } else {
        if (state.config.blackIsAi) "Stockfish ${state.config.botElo}" else s.black
    }
    val botName = if (topIsWhite) {
        if (state.config.blackIsAi) "Stockfish ${state.config.botElo}" else s.black
    } else {
        if (state.config.whiteIsAi) "Stockfish ${state.config.botElo}" else s.white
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
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.bleOutOfSync) {
                Text(
                    text = s.syncBoardHint,
                    color = Color(0xFFF59E0B),
                    fontSize = 12.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x33F59E0B))
                        .padding(8.dp)
                )
            }

            // Compact move strip
            if (state.movesSan.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    state.movesSan.chunked(2).forEachIndexed { idx, pair ->
                        val text = if (pair.size == 2) "${idx + 1}. ${pair[0]} ${pair[1]}" else "${idx + 1}. ${pair[0]}"
                        Text(text = text, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // Primary action buttons row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                IconButton(onClick = { viewModel.openSetupSheet(true) }) {
                    Icon(Icons.Default.Add, contentDescription = s.newGame)
                }
                IconButton(onClick = { showControlDialog = true }) {
                    Icon(Icons.Default.SwapHoriz, contentDescription = s.switchControl)
                }
                IconButton(onClick = { viewModel.requestHint() }) {
                    Icon(Icons.Default.Lightbulb, contentDescription = s.hint)
                }
                IconButton(onClick = { viewModel.undo() }) {
                    Icon(Icons.Default.Undo, contentDescription = s.undo)
                }
                IconButton(onClick = { viewModel.toggleFlip() }) {
                    Icon(Icons.Default.ScreenRotation, contentDescription = s.flip)
                }
                IconButton(onClick = { viewModel.resign() }) {
                    Icon(Icons.Default.Flag, contentDescription = s.resign)
                }
            }

            // Quick chips for coach aids
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = state.config.blunderAlert,
                    onClick = { viewModel.toggleCoachSetting(blunderAlert = !state.config.blunderAlert) },
                    label = { Text(s.blunderAlert, fontSize = 12.sp) }
                )
                FilterChip(
                    selected = state.config.showEvalBar,
                    onClick = { viewModel.toggleCoachSetting(showEvalBar = !state.config.showEvalBar) },
                    label = { Text(s.showEvalBar, fontSize = 12.sp) }
                )
                FilterChip(
                    selected = state.config.showArrows,
                    onClick = { viewModel.toggleCoachSetting(showArrows = !state.config.showArrows) },
                    label = { Text(s.showArrows, fontSize = 12.sp) }
                )
                state.lastMoveQuality?.let { q ->
                    Text(
                        text = "${s.moveQualityLabel(q)} ${q.symbol}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier
                            .align(Alignment.CenterVertically)
                            .clip(RoundedCornerShape(8.dp))
                            .background(qualityColor(q))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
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
                                    state.savedGameId?.let(onOpenReview)
                                },
                                enabled = state.savedGameId != null
                            ) { Text(s.coachReview) }
                            OutlinedButton(onClick = { viewModel.openSetupSheet(true) }) { Text(s.newGame) }
                        }
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        // Header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(s.navPlay, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (state.config.chess960) {
                    Text(
                        "960",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.secondary)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Row {
                TextButton(onClick = { onAnalyzeFen(com.chesscoach.core.chess.FenCodec.toFen(state.position)) }) {
                    Text(s.analyzeNow)
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Default.Settings, contentDescription = s.settings)
                }
            }
        }

        if (isLandscape) {
            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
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
                    verticalArrangement = Arrangement.spacedBy(8.dp)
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
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PlayerClockRow(
                    name = topName,
                    isWhiteSide = topIsWhite,
                    isActive = (state.position.sideToMove == ChessColor.WHITE) == topIsWhite,
                    remainingMs = if (topIsWhite) state.whiteClockMs else state.blackClockMs,
                    badgeText = topBadge
                )
                if (state.config.showEvalBar) {
                    EvalBar(whiteCp = state.evalWhiteCp, whiteMate = state.evalWhiteMate, vertical = false)
                }
                boardContent(Modifier.fillMaxWidth())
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
                Text("${s.moveQualityLabel(warn.quality)} (-${warn.winPctDrop.roundToInt()}%). ${s.bestMoveLabel}: ${warn.bestMoveUci}")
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

    // New Game Setup Bottom Sheet
    if (state.showSetupSheet) {
        var vsBot by remember { mutableStateOf(state.config.whiteIsAi || state.config.blackIsAi) }
        var elo by remember { mutableIntStateOf(state.config.botElo) }
        var style by remember { mutableStateOf(state.config.botStyle) }
        var chess960 by remember { mutableStateOf(state.config.chess960) }
        var colorChoice by remember { mutableStateOf(PlayerColorChoice.WHITE) }
        var preset by remember { mutableStateOf(TimeControlPreset.RAPID_10_0) }
        var useCustom by remember { mutableStateOf(false) }
        var customMin by remember { mutableIntStateOf(5) }
        var customInc by remember { mutableIntStateOf(3) }

        ModalBottomSheet(onDismissRequest = { viewModel.openSetupSheet(false) }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(s.newGame, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = vsBot, onClick = { vsBot = true }, label = { Text(s.vsBot) })
                    FilterChip(selected = !vsBot, onClick = { vsBot = false }, label = { Text(s.twoPlayers) })
                    FilterChip(selected = chess960, onClick = { chess960 = !chess960 }, label = { Text(s.chess960) })
                }

                if (vsBot) {
                    Text("${s.botElo}: $elo", fontWeight = FontWeight.Medium)
                    Slider(
                        value = elo.toFloat(),
                        onValueChange = { elo = ((it / 50f).roundToInt() * 50).coerceIn(400, 3000) },
                        valueRange = 400f..3000f
                    )
                    Text(s.botStyle, fontWeight = FontWeight.Medium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BotStyle.entries.forEach { st ->
                            FilterChip(selected = style == st, onClick = { style = st }, label = { Text(s.botStyleLabel(st)) })
                        }
                    }
                    Text(s.playAs, fontWeight = FontWeight.Medium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = colorChoice == PlayerColorChoice.WHITE, onClick = { colorChoice = PlayerColorChoice.WHITE }, label = { Text(s.white) })
                        FilterChip(selected = colorChoice == PlayerColorChoice.BLACK, onClick = { colorChoice = PlayerColorChoice.BLACK }, label = { Text(s.black) })
                        FilterChip(selected = colorChoice == PlayerColorChoice.RANDOM, onClick = { colorChoice = PlayerColorChoice.RANDOM }, label = { Text(s.random) })
                    }
                }

                Text(s.timeControl, fontWeight = FontWeight.Medium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TimeControlPreset.entries.forEach { p ->
                        FilterChip(
                            selected = !useCustom && preset == p,
                            onClick = { useCustom = false; preset = p },
                            label = { Text(if (p.untimed) s.casual else p.label) }
                        )
                    }
                    FilterChip(selected = useCustom, onClick = { useCustom = true }, label = { Text(s.customClock) })
                }
                if (useCustom) {
                    Text("${s.minutesLabel}: $customMin  |  ${s.incrementSecLabel}: $customInc")
                    Slider(value = customMin.toFloat(), onValueChange = { customMin = it.roundToInt().coerceIn(1, 60) }, valueRange = 1f..60f)
                    Slider(value = customInc.toFloat(), onValueChange = { customInc = it.roundToInt().coerceIn(0, 30) }, valueRange = 0f..30f)
                }

                Spacer(Modifier.height(4.dp))
                Button(
                    modifier = Modifier.fillMaxWidth(),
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
                ) { Text(s.startGame) }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
