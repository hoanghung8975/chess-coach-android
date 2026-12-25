package com.chesscoach.app.ui.puzzles

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesscoach.app.i18n.LocalStrings
import com.chesscoach.app.ui.components.BoardArrow
import com.chesscoach.app.ui.components.ChessBoard
import com.chesscoach.app.ui.components.SquareBadge
import com.chesscoach.app.ui.play.DockActionButton
import com.chesscoach.core.chess.FenCodec
import com.chesscoach.core.chess.MoveGenerator
import com.chesscoach.core.data.puzzles.PuzzleFilter
import com.chesscoach.core.data.puzzles.PuzzleMotif
import com.chesscoach.core.data.settings.AppLanguage
import com.chesscoach.core.data.settings.AppSettings
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PuzzlesScreen(
    viewModel: PuzzlesViewModel,
    settings: AppSettings,
    onOpenHelp: () -> Unit,
    onOpenSettings: () -> Unit,
    onAnalyzeFen: (String) -> Unit
) {
    val s = LocalStrings.current
    val state by viewModel.state.collectAsState()
    val isVi = settings.language == AppLanguage.VI
    var showFilterSheet by remember { mutableStateOf(false) }

    val expectedMove = remember(state.currentPuzzle, state.solutionStep, state.position) {
        val uci = state.currentPuzzle?.movesUci?.getOrNull(state.solutionStep) ?: return@remember null
        MoveGenerator.fromUci(state.position, uci)
    }

    val hintHighlight = remember(state.hintLevel, expectedMove) {
        if (state.hintLevel >= 1 && expectedMove != null) setOf(expectedMove.from) else emptySet()
    }
    val hintArrows = remember(state.hintLevel, expectedMove) {
        if (state.hintLevel >= 2 && expectedMove != null) listOf(BoardArrow(expectedMove.from, expectedMove.to, Color(0xFF22C55E))) else emptyList()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(s.navPuzzles, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "${s.puzzleElo}: ${state.rating}  •  ${s.streak}: ${state.streak}  •  ${state.totalInDb}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row {
                IconButton(onClick = { showFilterSheet = true }) {
                    Icon(Icons.Default.FilterList, contentDescription = s.filter)
                }
                IconButton(onClick = onOpenHelp) {
                    Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = s.help)
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Default.Settings, contentDescription = s.settings)
                }
            }
        }

        when (state.status) {
            PuzzlePlayStatus.LOADING -> {
                Box(Modifier.fillMaxWidth().height(320.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator()
                        Text(s.loadingPuzzles, fontSize = 13.sp)
                    }
                }
            }
            PuzzlePlayStatus.EMPTY -> {
                Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(s.noPuzzlesMatch)
                        Button(onClick = { showFilterSheet = true }) { Text(s.filter) }
                    }
                }
            }
            else -> {
                state.currentPuzzle?.let { puzzle ->
                    Text(
                        "${s.yourTurn} (${if (state.userFlipped) s.black else s.white})  •  Elo ${puzzle.rating}",
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    // Full-width edge-to-edge board for maximum clarity
                    ChessBoard(
                        position = state.position,
                        boardTheme = settings.boardTheme,
                        pieceSet = settings.pieceSet,
                        flipped = state.userFlipped,
                        hapticsEnabled = settings.hapticsEnabled,
                        lastMove = state.lastMove,
                        highlightSquares = hintHighlight,
                        arrows = hintArrows,
                        badge = state.lastMove?.let { mv -> state.lastMoveQuality?.let { SquareBadge(mv.to, it) } },
                        interactive = state.status != PuzzlePlayStatus.SOLVED,
                        onMove = { viewModel.submitMove(it) },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (state.status == PuzzlePlayStatus.WRONG_TRY) {
                            Card(colors = CardDefaults.cardColors(containerColor = Color(0x33EF4444)), modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(s.puzzleFailed, color = Color(0xFFF87171), modifier = Modifier.weight(1f), fontSize = 13.sp)
                                    OutlinedButton(onClick = { viewModel.saveCurrentPuzzleToFsrs() }, enabled = !state.savedToFsrs) {
                                        Text(if (state.savedToFsrs) s.savedToFsrs else s.saveToFsrs, fontSize = 11.sp)
                                    }
                                }
                            }
                        }

                        if (state.status == PuzzlePlayStatus.SOLVED) {
                            Card(colors = CardDefaults.cardColors(containerColor = Color(0x3322C55E)), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    val deltaText = state.lastDelta?.let { if (it >= 0) " (+$it)" else " ($it)" } ?: ""
                                    Text("${s.puzzleSolved}$deltaText", color = Color(0xFF4ADE80), fontWeight = FontWeight.Bold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = { viewModel.loadNextPuzzle() }) { Text(s.nextPuzzle) }
                                        OutlinedButton(onClick = { onAnalyzeFen(FenCodec.toFen(state.position)) }) { Text(s.analyzeNow) }
                                    }
                                }
                            }
                        }

                        // Clean Action Dock
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                DockActionButton(Icons.Default.Lightbulb, s.hint, Modifier.weight(1f)) { viewModel.requestHint() }
                                DockActionButton(Icons.Default.SkipNext, s.nextPuzzle, Modifier.weight(1f)) { viewModel.loadNextPuzzle() }
                                DockActionButton(Icons.Default.Analytics, s.analyzeNow, Modifier.weight(1f)) { onAnalyzeFen(FenCodec.toFen(state.position)) }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
    }

    if (showFilterSheet) {
        var minR by remember { mutableStateOf(state.filter.minRating.toFloat()) }
        var maxR by remember { mutableStateOf(state.filter.maxRating.toFloat()) }
        var motifs by remember { mutableStateOf(state.filter.motifs) }
        ModalBottomSheet(onDismissRequest = { showFilterSheet = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("${s.eloRange}: ${minR.roundToInt()} – ${maxR.roundToInt()}", fontWeight = FontWeight.Bold)
                RangeSlider(
                    value = minR..maxR,
                    onValueChange = { r -> minR = r.start; maxR = r.endInclusive },
                    valueRange = 800f..3200f
                )
                Text(s.allMotifs, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PuzzleMotif.entries.forEach { m ->
                        val selected = m in motifs
                        FilterChip(
                            selected = selected,
                            onClick = { motifs = if (selected) motifs - m else motifs + m },
                            label = { Text(if (isVi) m.labelVi else m.labelEn, fontSize = 12.sp) }
                        )
                    }
                }
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        viewModel.applyFilter(PuzzleFilter(minR.roundToInt(), maxR.roundToInt(), motifs))
                        showFilterSheet = false
                    }
                ) { Text(s.applyFilter) }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}
