package com.chesscoach.app.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.chesscoach.core.chess.Color as ChessColor
import com.chesscoach.core.chess.Piece
import com.chesscoach.core.chess.PieceType
import com.chesscoach.core.data.settings.PieceSetId

/**
 * Pure-Compose vector renderer for all 12 chess pieces across 3 visual sets.
 * Zero dependency on platform Unicode fonts.
 */
fun DrawScope.drawChessPiece(
    piece: Piece,
    topLeft: Offset,
    squareSize: Float,
    pieceSet: PieceSetId
) {
    val isWhite = piece.color == ChessColor.WHITE
    val fill = when (pieceSet) {
        PieceSetId.CLASSIC -> if (isWhite) Color(0xFFFFF8EA) else Color(0xFF2B241E)
        PieceSetId.NEO -> if (isWhite) Color(0xFFFFFFFF) else Color(0xFF1F2937)
        PieceSetId.HIGH_CONTRAST -> if (isWhite) Color(0xFFFFFBEB) else Color(0xFF000000)
    }
    val strokeColor = when (pieceSet) {
        PieceSetId.CLASSIC -> if (isWhite) Color(0xFF3E2C1C) else Color(0xFFD6C2A8)
        PieceSetId.NEO -> if (isWhite) Color(0xFF1E293B) else Color(0xFFF3F4F6)
        PieceSetId.HIGH_CONTRAST -> if (isWhite) Color(0xFF000000) else Color(0xFFFDE047)
    }
    val sw = (squareSize * if (pieceSet == PieceSetId.HIGH_CONTRAST) 0.055f else 0.042f).coerceAtLeast(1.2f)
    val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val accent = if (isWhite) Color(0xFF334155) else Color(0xFFCBD5E1)

    val x0 = topLeft.x
    val y0 = topLeft.y
    val s = squareSize

    fun px(fx: Float) = x0 + fx * s
    fun py(fy: Float) = y0 + fy * s

    when (piece.type) {
        PieceType.PAWN -> {
            val body = Path().apply {
                moveTo(px(0.26f), py(0.86f))
                lineTo(px(0.74f), py(0.86f))
                lineTo(px(0.70f), py(0.76f))
                quadraticTo(px(0.58f), py(0.64f), px(0.56f), py(0.49f))
                lineTo(px(0.44f), py(0.49f))
                quadraticTo(px(0.42f), py(0.64f), px(0.30f), py(0.76f))
                close()
            }
            drawPath(body, fill)
            drawPath(body, strokeColor, style = stroke)
            drawRoundRect(
                color = fill,
                topLeft = Offset(px(0.34f), py(0.43f)),
                size = Size(0.32f * s, 0.08f * s),
                cornerRadius = CornerRadius(0.04f * s)
            )
            drawRoundRect(
                color = strokeColor,
                topLeft = Offset(px(0.34f), py(0.43f)),
                size = Size(0.32f * s, 0.08f * s),
                cornerRadius = CornerRadius(0.04f * s),
                style = stroke
            )
            drawCircle(fill, radius = 0.145f * s, center = Offset(px(0.5f), py(0.29f)))
            drawCircle(strokeColor, radius = 0.145f * s, center = Offset(px(0.5f), py(0.29f)), style = stroke)
        }
        PieceType.ROOK -> {
            val p = Path().apply {
                moveTo(px(0.21f), py(0.86f))
                lineTo(px(0.79f), py(0.86f))
                lineTo(px(0.74f), py(0.75f))
                lineTo(px(0.65f), py(0.70f))
                lineTo(px(0.63f), py(0.36f))
                lineTo(px(0.74f), py(0.29f))
                lineTo(px(0.74f), py(0.16f))
                lineTo(px(0.63f), py(0.16f))
                lineTo(px(0.63f), py(0.24f))
                lineTo(px(0.55f), py(0.24f))
                lineTo(px(0.55f), py(0.16f))
                lineTo(px(0.45f), py(0.16f))
                lineTo(px(0.45f), py(0.24f))
                lineTo(px(0.37f), py(0.24f))
                lineTo(px(0.37f), py(0.16f))
                lineTo(px(0.26f), py(0.16f))
                lineTo(px(0.26f), py(0.29f))
                lineTo(px(0.37f), py(0.36f))
                lineTo(px(0.35f), py(0.70f))
                lineTo(px(0.26f), py(0.75f))
                close()
            }
            drawPath(p, fill)
            drawPath(p, strokeColor, style = stroke)
            drawLine(strokeColor, Offset(px(0.35f), py(0.36f)), Offset(px(0.65f), py(0.36f)), strokeWidth = sw * 0.7f)
            drawLine(strokeColor, Offset(px(0.32f), py(0.73f)), Offset(px(0.68f), py(0.73f)), strokeWidth = sw * 0.7f)
        }
        PieceType.KNIGHT -> {
            val p = Path().apply {
                moveTo(px(0.23f), py(0.86f))
                lineTo(px(0.78f), py(0.86f))
                lineTo(px(0.74f), py(0.73f))
                quadraticTo(px(0.76f), py(0.42f), px(0.62f), py(0.24f))
                lineTo(px(0.55f), py(0.13f))
                lineTo(px(0.48f), py(0.20f))
                lineTo(px(0.38f), py(0.16f))
                lineTo(px(0.36f), py(0.26f))
                lineTo(px(0.20f), py(0.47f))
                quadraticTo(px(0.21f), py(0.58f), px(0.33f), py(0.54f))
                lineTo(px(0.46f), py(0.47f))
                quadraticTo(px(0.43f), py(0.62f), px(0.26f), py(0.74f))
                close()
            }
            drawPath(p, fill)
            drawPath(p, strokeColor, style = stroke)
            drawCircle(accent, radius = 0.032f * s, center = Offset(px(0.41f), py(0.31f)))
            drawLine(accent, Offset(px(0.27f), py(0.48f)), Offset(px(0.31f), py(0.45f)), strokeWidth = sw * 0.7f)
        }
        PieceType.BISHOP -> {
            val p = Path().apply {
                moveTo(px(0.22f), py(0.86f))
                lineTo(px(0.78f), py(0.86f))
                lineTo(px(0.70f), py(0.74f))
                lineTo(px(0.58f), py(0.68f))
                quadraticTo(px(0.71f), py(0.45f), px(0.50f), py(0.22f))
                quadraticTo(px(0.29f), py(0.45f), px(0.42f), py(0.68f))
                lineTo(px(0.30f), py(0.74f))
                close()
            }
            drawPath(p, fill)
            drawPath(p, strokeColor, style = stroke)
            drawCircle(fill, radius = 0.055f * s, center = Offset(px(0.50f), py(0.16f)))
            drawCircle(strokeColor, radius = 0.055f * s, center = Offset(px(0.50f), py(0.16f)), style = stroke)
            // Mitre slash
            drawLine(strokeColor, Offset(px(0.43f), py(0.46f)), Offset(px(0.57f), py(0.34f)), strokeWidth = sw * 0.85f)
            drawLine(strokeColor, Offset(px(0.37f), py(0.68f)), Offset(px(0.63f), py(0.68f)), strokeWidth = sw * 0.75f)
        }
        PieceType.QUEEN -> {
            val crown = Path().apply {
                moveTo(px(0.22f), py(0.85f))
                lineTo(px(0.78f), py(0.85f))
                lineTo(px(0.72f), py(0.71f))
                lineTo(px(0.84f), py(0.31f))
                lineTo(px(0.64f), py(0.52f))
                lineTo(px(0.66f), py(0.21f))
                lineTo(px(0.50f), py(0.48f))
                lineTo(px(0.34f), py(0.21f))
                lineTo(px(0.36f), py(0.52f))
                lineTo(px(0.16f), py(0.31f))
                lineTo(px(0.28f), py(0.71f))
                close()
            }
            drawPath(crown, fill)
            drawPath(crown, strokeColor, style = stroke)
            val tips = listOf(0.16f to 0.28f, 0.34f to 0.18f, 0.50f to 0.16f, 0.66f to 0.18f, 0.84f to 0.28f)
            for ((fx, fy) in tips) {
                drawCircle(fill, radius = 0.048f * s, center = Offset(px(fx), py(fy)))
                drawCircle(strokeColor, radius = 0.048f * s, center = Offset(px(fx), py(fy)), style = stroke)
            }
            drawLine(strokeColor, Offset(px(0.28f), py(0.73f)), Offset(px(0.72f), py(0.73f)), strokeWidth = sw * 0.8f)
        }
        PieceType.KING -> {
            // Cross on top
            drawLine(strokeColor, Offset(px(0.50f), py(0.11f)), Offset(px(0.50f), py(0.29f)), strokeWidth = sw * 1.4f, cap = StrokeCap.Round)
            drawLine(strokeColor, Offset(px(0.41f), py(0.18f)), Offset(px(0.59f), py(0.18f)), strokeWidth = sw * 1.4f, cap = StrokeCap.Round)
            val body = Path().apply {
                moveTo(px(0.23f), py(0.86f))
                lineTo(px(0.77f), py(0.86f))
                lineTo(px(0.71f), py(0.71f))
                quadraticTo(px(0.90f), py(0.44f), px(0.68f), py(0.32f))
                quadraticTo(px(0.56f), py(0.29f), px(0.50f), py(0.41f))
                quadraticTo(px(0.44f), py(0.29f), px(0.32f), py(0.32f))
                quadraticTo(px(0.10f), py(0.44f), px(0.29f), py(0.71f))
                close()
            }
            drawPath(body, fill)
            drawPath(body, strokeColor, style = stroke)
            drawLine(strokeColor, Offset(px(0.29f), py(0.72f)), Offset(px(0.71f), py(0.72f)), strokeWidth = sw * 0.8f)
            drawLine(strokeColor, Offset(px(0.50f), py(0.41f)), Offset(px(0.50f), py(0.68f)), strokeWidth = sw * 0.7f)
        }
    }
}
