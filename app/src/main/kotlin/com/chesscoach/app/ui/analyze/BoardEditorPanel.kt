package com.chesscoach.app.ui.analyze

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesscoach.app.i18n.LocalStrings
import com.chesscoach.app.ui.components.ChessBoard
import com.chesscoach.app.ui.components.EvalBar
import com.chesscoach.app.ui.components.drawChessPiece
import com.chesscoach.core.chess.CastlingRights
import com.chesscoach.core.chess.Color as ChessColor
import com.chesscoach.core.chess.Piece
import com.chesscoach.core.chess.PieceType
import com.chesscoach.core.chess.Position
import com.chesscoach.core.data.settings.AppSettings

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BoardEditorPanel(
    state: AnalyzeUiState,
    viewModel: AnalyzeViewModel,
    settings: AppSettings,
    onAnalyzeFen: (String) -> Unit,
    onPlayFen: (String) -> Unit,
    onSearchFen: (String) -> Unit
) {
    val s = LocalStrings.current
    val clipboard = LocalClipboardManager.current
    val previewPos = Position(
        board = state.editorBoard,
        sideToMove = state.editorSide,
        castling = CastlingRights(
            if (state.editorWK) 7 else null,
            if (state.editorWQ) 0 else null,
            if (state.editorBK) 7 else null,
            if (state.editorBQ) 0 else null
        ),
        enPassantSquare = null,
        halfMoveClock = 0,
        fullMoveNumber = 1
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Edge-to-edge EvalBar + Board for maximum editing space and unobstructed drag-off-to-delete
        Column(modifier = Modifier.fillMaxWidth()) {
            EvalBar(
                whiteCp = state.editorEvalWhiteCp,
                whiteMate = state.editorEvalWhiteMate,
                vertical = false
            )
            ChessBoard(
                position = previewPos,
                boardTheme = settings.boardTheme,
                pieceSet = settings.pieceSet,
                flipped = state.flipped,
                interactive = false,
                editorMode = true,
                onSquareTap = { sq -> viewModel.onEditorSquareTap(sq) },
                onEditorDragMove = { from, to -> viewModel.onEditorDragMove(from, to) },
                modifier = Modifier.fillMaxWidth()
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!state.editorValidation.isValid) {
                Text(
                    "${s.invalidFen}: ${state.editorValidation.errors.joinToString(", ")}",
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 12.sp
                )
            }

            // Clear 1-line drag-off-to-delete instruction
            Text(
                text = s.editorDragHint,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )

            // Piece palette (White + Black — no separate Erase chip needed; drag off board to remove)
            val whitePieces = listOf(PieceType.KING, PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT, PieceType.PAWN)
                .map { Piece(ChessColor.WHITE, it) }
            val blackPieces = listOf(PieceType.KING, PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT, PieceType.PAWN)
                .map { Piece(ChessColor.BLACK, it) }

            listOf(whitePieces, blackPieces).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    row.forEach { piece ->
                        val selected = state.editorSelectedPiece == piece
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { viewModel.selectEditorPiece(piece) },
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.size(36.dp)) {
                                drawChessPiece(piece, Offset.Zero, size.width, settings.pieceSet)
                            }
                        }
                    }
                }
            }

            // Action row: Clear Board (kept!), Standard Setup, Flip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { viewModel.setEditorPreset(clear = true) },
                    modifier = Modifier.weight(1f)
                ) { Text(s.clearBoard, fontSize = 12.sp, maxLines = 1) }
                OutlinedButton(
                    onClick = { viewModel.setEditorPreset(clear = false) },
                    modifier = Modifier.weight(1f)
                ) { Text(s.standardSetup, fontSize = 12.sp, maxLines = 1) }
                OutlinedButton(
                    onClick = { viewModel.toggleFlip() },
                    modifier = Modifier.weight(1f)
                ) { Text(s.flip, fontSize = 12.sp, maxLines = 1) }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = state.editorSide == ChessColor.WHITE,
                        onClick = { viewModel.setEditorSide(ChessColor.WHITE) },
                        label = { Text(s.white, fontSize = 12.sp) }
                    )
                    FilterChip(
                        selected = state.editorSide == ChessColor.BLACK,
                        onClick = { viewModel.setEditorSide(ChessColor.BLACK) },
                        label = { Text(s.black, fontSize = 12.sp) }
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s.castlingRights, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Checkbox(checked = state.editorWK, onCheckedChange = { viewModel.setEditorCastling(wk = it) }); Text("K", fontSize = 12.sp)
                Checkbox(checked = state.editorWQ, onCheckedChange = { viewModel.setEditorCastling(wq = it) }); Text("Q", fontSize = 12.sp)
                Checkbox(checked = state.editorBK, onCheckedChange = { viewModel.setEditorCastling(bk = it) }); Text("k", fontSize = 12.sp)
                Checkbox(checked = state.editorBQ, onCheckedChange = { viewModel.setEditorCastling(bq = it) }); Text("q", fontSize = 12.sp)
            }

            OutlinedTextField(
                value = state.editorFenText,
                onValueChange = { viewModel.applyEditorFenText(it) },
                label = { Text("FEN") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { clipboard.setText(AnnotatedString(state.editorFenText)) }) { Text(s.copyFen) }
                OutlinedButton(onClick = { clipboard.getText()?.text?.let { viewModel.applyEditorFenText(it) } }) { Text(s.pasteFen) }
                Button(
                    enabled = state.editorValidation.isValid,
                    onClick = { onAnalyzeFen(state.editorFenText) }
                ) { Text(s.modeLiveAnalysis) }
                Button(
                    enabled = state.editorValidation.isValid,
                    onClick = { onPlayFen(state.editorFenText) }
                ) { Text(s.continueVsAi) }
                OutlinedButton(
                    enabled = state.editorValidation.isValid,
                    onClick = { onSearchFen(state.editorFenText) }
                ) { Text(s.searchFenHistory) }
            }
        }
    }
}
