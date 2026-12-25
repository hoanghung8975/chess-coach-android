package com.chesscoach.app.ui.analyze

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesscoach.app.i18n.LocalStrings
import com.chesscoach.app.ui.components.ChessBoard
import com.chesscoach.app.ui.components.EvalBar
import com.chesscoach.core.bot.BotStyle
import com.chesscoach.core.chess.FenCodec
import com.chesscoach.core.chess.GameStatus
import com.chesscoach.core.data.settings.AppSettings
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EngineMatchPanel(
    state: AnalyzeUiState,
    viewModel: AnalyzeViewModel,
    settings: AppSettings,
    onTakeOver: (String, com.chesscoach.core.chess.Variant) -> Unit
) {
    val s = LocalStrings.current
    val cfg = state.matchConfig

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(modifier = Modifier.fillMaxWidth()) {
            EvalBar(whiteCp = state.matchEvalWhiteCp, whiteMate = state.matchEvalWhiteMate, vertical = false)
            ChessBoard(
                position = state.matchPosition,
                boardTheme = settings.boardTheme,
                pieceSet = settings.pieceSet,
                flipped = state.flipped,
                lastMove = state.matchLastMove,
                interactive = false,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (state.matchMovesSan.isNotEmpty()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .horizontalScroll(rememberScrollState())
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    state.matchMovesSan.chunked(2).forEachIndexed { idx, pair ->
                        Text(
                            if (pair.size == 2) "${idx + 1}. ${pair[0]} ${pair[1]}" else "${idx + 1}. ${pair[0]}",
                            fontSize = 12.sp
                        )
                    }
                }
            }
            if (state.matchStatus != GameStatus.IN_PROGRESS) {
                Text("${s.gameOver}: ${state.matchStatus.name}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!state.matchRunning) {
                    Button(onClick = { viewModel.startEngineMatch() }) { Text(s.startMatch) }
                } else {
                    OutlinedButton(onClick = { viewModel.stopEngineMatch() }) { Text(s.pauseMatch) }
                }
                OutlinedButton(onClick = { viewModel.resetEngineMatch() }) { Text(s.reset) }
                OutlinedButton(onClick = {
                    viewModel.stopEngineMatch()
                    onTakeOver(FenCodec.toFen(state.matchPosition), state.matchPosition.variant)
                }) { Text(s.takeOver) }
            }
            FilterChip(
                selected = cfg.chess960,
                onClick = { viewModel.updateMatchConfig(cfg.copy(chess960 = !cfg.chess960)) },
                label = { Text(s.chess960) }
            )
            Text("${s.engineWhite}: Elo ${cfg.whiteElo}", fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Slider(value = cfg.whiteElo.toFloat(), onValueChange = { viewModel.updateMatchConfig(cfg.copy(whiteElo = ((it / 50f).roundToInt() * 50).coerceIn(800, 3000))) }, valueRange = 800f..3000f)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BotStyle.entries.forEach { st ->
                    FilterChip(selected = cfg.whiteStyle == st, onClick = { viewModel.updateMatchConfig(cfg.copy(whiteStyle = st)) }, label = { Text(s.botStyleLabel(st), fontSize = 11.sp) })
                }
            }
            Text("${s.engineBlack}: Elo ${cfg.blackElo}", fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Slider(value = cfg.blackElo.toFloat(), onValueChange = { viewModel.updateMatchConfig(cfg.copy(blackElo = ((it / 50f).roundToInt() * 50).coerceIn(800, 3000))) }, valueRange = 800f..3000f)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BotStyle.entries.forEach { st ->
                    FilterChip(selected = cfg.blackStyle == st, onClick = { viewModel.updateMatchConfig(cfg.copy(blackStyle = st)) }, label = { Text(s.botStyleLabel(st), fontSize = 11.sp) })
                }
            }
        }
    }
}
