package com.chesscoach.app.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.chesscoach.app.ui.theme.paletteFor
import com.chesscoach.app.ui.theme.qualityColor
import com.chesscoach.core.chess.Move
import com.chesscoach.core.chess.MoveGenerator
import com.chesscoach.core.chess.Piece
import com.chesscoach.core.chess.PieceType
import com.chesscoach.core.chess.Position
import com.chesscoach.core.chess.Square
import com.chesscoach.core.data.settings.BoardThemeId
import com.chesscoach.core.data.settings.PieceSetId
import com.chesscoach.core.review.MoveQuality
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

data class BoardArrow(
    val from: Square,
    val to: Square,
    val color: Color
)

data class SquareBadge(
    val square: Square,
    val quality: MoveQuality
)

@Composable
fun ChessBoard(
    position: Position,
    modifier: Modifier = Modifier,
    boardTheme: BoardThemeId = BoardThemeId.EMERALD,
    pieceSet: PieceSetId = PieceSetId.NEO,
    flipped: Boolean = false,
    interactive: Boolean = true,
    hapticsEnabled: Boolean = true,
    cornerRadius: Dp = 0.dp,
    editorMode: Boolean = false,
    lastMove: Move? = null,
    highlightSquares: Set<Square> = emptySet(),
    arrows: List<BoardArrow> = emptyList(),
    badge: SquareBadge? = null,
    onMove: (Move) -> Unit = {},
    onSquareTap: ((Square) -> Unit)? = null,
    onEditorDragMove: ((from: Square, to: Square?) -> Unit)? = null
) {
    val palette = paletteFor(boardTheme)
    val view = LocalView.current

    var selectedSquare by remember(position.zobristHash) { mutableStateOf<Square?>(null) }
    var dragOrigin by remember { mutableStateOf<Square?>(null) }
    var dragOffset by remember { mutableStateOf<Offset?>(null) }
    var pendingPromotion by remember { mutableStateOf<List<Move>?>(null) }

    // Smooth 60fps slide animation for tap-moves, bot replies, review steps & opening viewers.
    val animProgress = remember { Animatable(1f) }
    var animMove by remember { mutableStateOf<Move?>(null) }
    var initialized by remember { mutableStateOf(false) }
    var suppressNextAnim by remember { mutableStateOf(false) }

    // Cache native Paints outside Canvas to avoid per-frame allocations during animation/drag.
    val coordPaint = remember {
        android.graphics.Paint().apply {
            isAntiAlias = true
            isFakeBoldText = true
        }
    }
    val badgePaint = remember {
        android.graphics.Paint().apply {
            isAntiAlias = true
            isFakeBoldText = true
            textAlign = android.graphics.Paint.Align.CENTER
        }
    }

    LaunchedEffect(position.zobristHash, lastMove) {
        if (!initialized) {
            initialized = true
            return@LaunchedEffect
        }
        if (editorMode) {
            animMove = null
            animProgress.snapTo(1f)
            return@LaunchedEffect
        }
        if (suppressNextAnim) {
            suppressNextAnim = false
            animMove = null
            animProgress.snapTo(1f)
            return@LaunchedEffect
        }
        if (lastMove != null && position.pieceAt(lastMove.to) != null) {
            animMove = lastMove
            animProgress.snapTo(0f)
            animProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 210, easing = FastOutSlowInEasing)
            )
            animMove = null
        } else {
            animMove = null
            animProgress.snapTo(1f)
        }
    }

    val legalMoves = remember(position, interactive) {
        if (interactive) MoveGenerator.generateLegalMoves(position) else emptyList()
    }
    val checkKingSquare = remember(position) {
        if (MoveGenerator.isInCheck(position)) position.kingSquare(position.sideToMove) else null
    }
    val selectedLegalTargets = remember(selectedSquare, legalMoves) {
        selectedSquare?.let { sel -> legalMoves.filter { it.from == sel } } ?: emptyList()
    }

    fun submitOrPromote(candidates: List<Move>, fromDrag: Boolean = false) {
        if (candidates.isEmpty()) return
        if (candidates.size > 1 && candidates.all { it.promotion != null }) {
            pendingPromotion = candidates
        } else {
            if (fromDrag) suppressNextAnim = true
            if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            onMove(candidates.first())
        }
    }

    fun trySelectOrMove(sq: Square) {
        if (onSquareTap != null && !interactive) {
            onSquareTap(sq)
            return
        }
        if (onSquareTap != null && selectedSquare == null && position.pieceAt(sq)?.color != position.sideToMove) {
            onSquareTap(sq)
            return
        }
        if (!interactive) return

        val cur = selectedSquare
        if (cur != null) {
            val matches = legalMoves.filter { it.from == cur && it.to == sq }
            if (matches.isNotEmpty()) {
                selectedSquare = null
                submitOrPromote(matches, fromDrag = false)
                return
            }
            // Chess960 castling convenience: clicking own rook
            val castleMatch = legalMoves.filter { it.isCastle && it.from == cur && it.castleRookFrom == sq }
            if (castleMatch.isNotEmpty()) {
                selectedSquare = null
                submitOrPromote(castleMatch, fromDrag = false)
                return
            }
        }
        val piece = position.pieceAt(sq)
        if (piece != null && piece.color == position.sideToMove) {
            selectedSquare = if (selectedSquare == sq) null else sq
            if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        } else {
            selectedSquare = null
            onSquareTap?.invoke(sq)
        }
    }

    val boxModifier = if (!editorMode && cornerRadius > 0.dp) {
        modifier.aspectRatio(1f).clip(RoundedCornerShape(cornerRadius))
    } else {
        modifier.aspectRatio(1f)
    }

    BoxWithConstraints(modifier = boxModifier) {
        val boardPx = constraints.maxWidth.toFloat()
        val sqSize = boardPx / 8f

        fun pointToSquare(offset: Offset): Square? {
            if (offset.x < 0f || offset.y < 0f || offset.x >= boardPx || offset.y >= boardPx) return null
            val col = (offset.x / sqSize).toInt()
            val row = (offset.y / sqSize).toInt()
            if (col !in 0..7 || row !in 0..7) return null
            val file = if (flipped) 7 - col else col
            val rank = if (flipped) row else 7 - row
            return Square.of(file, rank)
        }

        fun squareTopLeft(sq: Square): Offset {
            val col = if (flipped) 7 - sq.file else sq.file
            val row = if (flipped) sq.rank else 7 - sq.rank
            return Offset(col * sqSize, row * sqSize)
        }

        fun squareCenter(sq: Square): Offset {
            val tl = squareTopLeft(sq)
            return Offset(tl.x + sqSize / 2f, tl.y + sqSize / 2f)
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(position, flipped, interactive, editorMode, onSquareTap) {
                    detectTapGestures { pos ->
                        pointToSquare(pos)?.let { trySelectOrMove(it) }
                    }
                }
                .pointerInput(position, flipped, interactive, editorMode, onEditorDragMove) {
                    if (!interactive && !editorMode) return@pointerInput
                    detectDragGestures(
                        onDragStart = { start ->
                            val sq = pointToSquare(start) ?: return@detectDragGestures
                            val piece = position.pieceAt(sq)
                            val canDrag = if (editorMode) piece != null else (piece != null && piece.color == position.sideToMove)
                            if (canDrag) {
                                dragOrigin = sq
                                if (!editorMode) selectedSquare = sq
                                dragOffset = start
                            }
                        },
                        onDrag = { change, _ ->
                            if (dragOrigin != null) {
                                change.consume()
                                dragOffset = change.position
                            }
                        },
                        onDragEnd = {
                            val from = dragOrigin
                            val dropPos = dragOffset
                            dragOrigin = null
                            dragOffset = null
                            if (from != null && dropPos != null) {
                                val to = pointToSquare(dropPos)
                                if (editorMode) {
                                    if (to == null) {
                                        if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        onEditorDragMove?.invoke(from, null)
                                    } else if (to != from) {
                                        if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        onEditorDragMove?.invoke(from, to)
                                    }
                                } else if (to != null && to != from) {
                                    val matches = legalMoves.filter {
                                        (it.from == from && it.to == to) ||
                                            (it.isCastle && it.from == from && it.castleRookFrom == to)
                                    }
                                    if (matches.isNotEmpty()) {
                                        selectedSquare = null
                                        submitOrPromote(matches, fromDrag = true)
                                    }
                                }
                            }
                        },
                        onDragCancel = {
                            dragOrigin = null
                            dragOffset = null
                        }
                    )
                }
        ) {
            val t = animProgress.value
            val activeAnim = animMove?.takeIf { t < 0.999f }
            val castleRookFrom = activeAnim?.takeIf { it.isCastle }?.castleRookFrom
            val castleRookTo = castleRookFrom?.let {
                Square.of(if (activeAnim.to.file == 6) 5 else 3, activeAnim.to.rank)
            }

            // 1. Squares
            for (rank in 0..7) {
                for (file in 0..7) {
                    val sq = Square.of(file, rank)
                    val isLight = (file + rank) % 2 == 1
                    val tl = squareTopLeft(sq)
                    drawRect(
                        color = if (isLight) palette.light else palette.dark,
                        topLeft = tl,
                        size = Size(sqSize, sqSize)
                    )
                    if (lastMove != null && (sq == lastMove.from || sq == lastMove.to)) {
                        drawRect(palette.highlight, topLeft = tl, size = Size(sqSize, sqSize))
                    }
                    if (sq in highlightSquares) {
                        drawRect(Color(0x663B82F6), topLeft = tl, size = Size(sqSize, sqSize))
                    }
                    if (sq == selectedSquare) {
                        drawRect(palette.selected, topLeft = tl, size = Size(sqSize, sqSize))
                    }
                    if (sq == checkKingSquare) {
                        val center = squareCenter(sq)
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xDDEF4444), Color(0x00EF4444)),
                                center = center,
                                radius = sqSize * 0.65f
                            ),
                            topLeft = tl,
                            size = Size(sqSize, sqSize)
                        )
                    }
                }
            }

            // 2. Coordinates (cached Paint)
            coordPaint.textSize = sqSize * 0.21f
            for (i in 0..7) {
                val fileChar = ('a' + if (flipped) 7 - i else i).toString()
                val fileSq = Square.of(if (flipped) 7 - i else i, if (flipped) 7 else 0)
                val isLightF = (fileSq.file + fileSq.rank) % 2 == 1
                coordPaint.color = if (isLightF) android.graphics.Color.argb(180, 50, 70, 50) else android.graphics.Color.argb(200, 240, 240, 230)
                drawContext.canvas.nativeCanvas.drawText(fileChar, (i + 0.76f) * sqSize, 7.92f * sqSize, coordPaint)

                val rankChar = (if (flipped) i + 1 else 8 - i).toString()
                val rankSq = Square.of(if (flipped) 7 else 0, if (flipped) i else 7 - i)
                val isLightR = (rankSq.file + rankSq.rank) % 2 == 1
                coordPaint.color = if (isLightR) android.graphics.Color.argb(180, 50, 70, 50) else android.graphics.Color.argb(200, 240, 240, 230)
                drawContext.canvas.nativeCanvas.drawText(rankChar, 0.06f * sqSize, (i + 0.24f) * sqSize, coordPaint)
            }

            // 3. Legal move indicators
            for (mv in selectedLegalTargets) {
                val c = squareCenter(mv.to)
                val hasTarget = position.pieceAt(mv.to) != null || mv.isEnPassant
                if (hasTarget) {
                    drawCircle(
                        color = Color(0x66000000),
                        radius = sqSize * 0.44f,
                        center = c,
                        style = Stroke(width = sqSize * 0.09f)
                    )
                } else {
                    drawCircle(
                        color = Color(0x55000000),
                        radius = sqSize * 0.16f,
                        center = c
                    )
                }
            }

            // Highlight target square under dragged piece
            val dOrigin = dragOrigin
            val dPos = dragOffset
            if (dOrigin != null && dPos != null) {
                pointToSquare(dPos)?.let { hoverSq ->
                    val htl = squareTopLeft(hoverSq)
                    drawRect(
                        color = Color(0xCCFFFFFF),
                        topLeft = Offset(htl.x + 2f, htl.y + 2f),
                        size = Size(sqSize - 4f, sqSize - 4f),
                        style = Stroke(width = (sqSize * 0.07f).coerceAtLeast(3f))
                    )
                }
            }

            // 4. Static pieces
            for (idx in 0..63) {
                val sq = Square(idx)
                if (sq == dOrigin && dPos != null) continue
                if (sq == activeAnim?.to || sq == castleRookTo) continue
                val piece = position.pieceAt(sq) ?: continue
                drawChessPiece(piece, squareTopLeft(sq), sqSize, pieceSet)
            }

            // 4b. Animated moving pieces (with subtle arc lift & shadow; rook animates on castling)
            if (activeAnim != null) {
                val arc = sin(t * PI).toFloat()
                val liftY = arc * sqSize * 0.06f
                val scaleBoost = 1f + arc * 0.06f

                if (castleRookFrom != null && castleRookTo != null) {
                    position.pieceAt(castleRookTo)?.let { rook ->
                        val rFrom = squareTopLeft(castleRookFrom)
                        val rTo = squareTopLeft(castleRookTo)
                        val rx = rFrom.x + (rTo.x - rFrom.x) * t
                        val ry = rFrom.y + (rTo.y - rFrom.y) * t
                        drawChessPiece(rook, Offset(rx, ry), sqSize, pieceSet)
                    }
                }

                position.pieceAt(activeAnim.to)?.let { movingPiece ->
                    val pFrom = squareTopLeft(activeAnim.from)
                    val pTo = squareTopLeft(activeAnim.to)
                    val px = pFrom.x + (pTo.x - pFrom.x) * t
                    val py = pFrom.y + (pTo.y - pFrom.y) * t
                    val scaled = sqSize * scaleBoost
                    val centerOffset = (scaled - sqSize) / 2f
                    // Soft floating ground shadow
                    drawOval(
                        color = Color(0x38000000),
                        topLeft = Offset(px + sqSize * 0.16f, py + sqSize * 0.80f),
                        size = Size(sqSize * 0.68f, sqSize * 0.16f)
                    )
                    drawChessPiece(
                        movingPiece,
                        Offset(px - centerOffset, py - centerOffset - liftY),
                        scaled,
                        pieceSet
                    )
                }
            }

            // 5. Coach & Threat Arrows
            for (arrow in arrows) {
                drawArrow(squareCenter(arrow.from), squareCenter(arrow.to), arrow.color, sqSize)
            }

            // 6. Move Quality Badge overlay
            if (badge != null) {
                val tl = squareTopLeft(badge.square)
                val r = sqSize * 0.22f
                val center = Offset(tl.x + sqSize - r * 0.85f, tl.y + r * 0.85f)
                val col = qualityColor(badge.quality)
                drawCircle(color = Color.White, radius = r + 1.8f, center = center)
                drawCircle(color = col, radius = r, center = center)
                val label = if (badge.quality == MoveQuality.BOOK) "B" else badge.quality.symbol
                badgePaint.color = badgeTextColor(badge.quality).toArgb()
                badgePaint.textSize = r * if (label.length > 1) 0.96f else 1.2f
                val fm = badgePaint.fontMetrics
                val textY = center.y - (fm.ascent + fm.descent) / 2f
                drawContext.canvas.nativeCanvas.drawText(label, center.x, textY, badgePaint)
            }

            // 7. Dragged piece floating on top (shadow + enlarged + lifted above thumb; delete halo in editorMode)
            if (dOrigin != null && dPos != null) {
                val isDeletingOffBoard = editorMode && pointToSquare(dPos) == null
                position.pieceAt(dOrigin)?.let { p ->
                    val scaled = sqSize * if (isDeletingOffBoard) 1.05f else 1.24f
                    val drawTopLeft = if (editorMode) {
                        Offset(dPos.x - scaled / 2f, dPos.y - scaled / 2f)
                    } else {
                        Offset(dPos.x - scaled / 2f, dPos.y - scaled * 0.64f)
                    }
                    if (isDeletingOffBoard) {
                        val center = Offset(dPos.x, dPos.y)
                        drawCircle(
                            color = Color(0x55EF4444),
                            radius = scaled * 0.60f,
                            center = center
                        )
                        drawCircle(
                            color = Color(0xFFEF4444),
                            radius = scaled * 0.60f,
                            center = center,
                            style = Stroke(width = 4f)
                        )
                    } else {
                        drawOval(
                            color = Color(0x44000000),
                            topLeft = Offset(dPos.x - sqSize * 0.34f, dPos.y - sqSize * 0.06f),
                            size = Size(sqSize * 0.68f, sqSize * 0.20f)
                        )
                    }
                    drawChessPiece(p, drawTopLeft, scaled, pieceSet)
                    if (isDeletingOffBoard) {
                        val xCenter = Offset(dPos.x + scaled * 0.38f, dPos.y - scaled * 0.38f)
                        val xr = sqSize * 0.20f
                        drawCircle(color = Color.White, radius = xr + 2f, center = xCenter)
                        drawCircle(color = Color(0xFFEF4444), radius = xr, center = xCenter)
                        badgePaint.color = android.graphics.Color.WHITE
                        badgePaint.textSize = xr * 1.25f
                        val fm = badgePaint.fontMetrics
                        val textY = xCenter.y - (fm.ascent + fm.descent) / 2f
                        drawContext.canvas.nativeCanvas.drawText("✕", xCenter.x, textY, badgePaint)
                    }
                }
            }
        }
    }

    pendingPromotion?.let { promos ->
        val color = position.sideToMove
        Dialog(onDismissRequest = { pendingPromotion = null }) {
            Surface(shape = RoundedCornerShape(16.dp), tonalElevation = 8.dp) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val ordered = listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT)
                    for (pt in ordered) {
                        val mv = promos.firstOrNull { it.promotion == pt } ?: continue
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable {
                                    pendingPromotion = null
                                    if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    onMove(mv)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.size(48.dp)) {
                                drawChessPiece(Piece(color, pt), Offset.Zero, size.width, pieceSet)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawArrow(from: Offset, to: Offset, color: Color, sqSize: Float) {
    if (from == to) return
    val angle = atan2((to.y - from.y).toDouble(), (to.x - from.x).toDouble())
    val headLen = sqSize * 0.34f
    val shaftEnd = Offset(
        (to.x - cos(angle) * headLen * 0.72).toFloat(),
        (to.y - sin(angle) * headLen * 0.72).toFloat()
    )
    drawLine(
        color = color.copy(alpha = 0.85f),
        start = from,
        end = shaftEnd,
        strokeWidth = sqSize * 0.14f,
        cap = StrokeCap.Round
    )
    val left = Offset(
        (to.x - cos(angle - 0.55) * headLen).toFloat(),
        (to.y - sin(angle - 0.55) * headLen).toFloat()
    )
    val right = Offset(
        (to.x - cos(angle + 0.55) * headLen).toFloat(),
        (to.y - sin(angle + 0.55) * headLen).toFloat()
    )
    val path = Path().apply {
        moveTo(to.x, to.y)
        lineTo(left.x, left.y)
        lineTo(right.x, right.y)
        close()
    }
    drawPath(path, color = color.copy(alpha = 0.9f))
}
