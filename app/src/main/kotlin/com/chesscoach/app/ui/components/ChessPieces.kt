package com.chesscoach.app.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import com.chesscoach.core.chess.Color as ChessColor
import com.chesscoach.core.chess.Piece
import com.chesscoach.core.chess.PieceType
import com.chesscoach.core.data.settings.PieceSetId

/**
 * Pure-Compose vector renderer for all 12 chess pieces across 3 genuinely distinct visual styles:
 * - CLASSIC: Carved Staunton silhouettes with warm ivory/walnut gradients and double-tier bases.
 * - NEO: Modern minimalist flat duotone geometry with crisp split shading and clean shapes.
 * - HIGH_CONTRAST: Bold chunky tournament silhouettes with thick black/gold rims for small screens.
 */
fun DrawScope.drawChessPiece(
    piece: Piece,
    topLeft: Offset,
    squareSize: Float,
    pieceSet: PieceSetId
) {
    when (pieceSet) {
        PieceSetId.CLASSIC -> drawClassicPiece(piece, topLeft, squareSize)
        PieceSetId.NEO -> drawNeoPiece(piece, topLeft, squareSize)
        PieceSetId.HIGH_CONTRAST -> drawHighContrastPiece(piece, topLeft, squareSize)
    }
}

// ================================================================================================
// 1. CLASSIC — Carved Staunton (warm ivory & dark walnut gradients, double-tier bases, gold trim)
// ================================================================================================
private fun DrawScope.drawClassicPiece(piece: Piece, topLeft: Offset, s: Float) {
    val isWhite = piece.color == ChessColor.WHITE
    val x0 = topLeft.x
    val y0 = topLeft.y
    fun px(fx: Float) = x0 + fx * s
    fun py(fy: Float) = y0 + fy * s

    val fillBrush = if (isWhite) {
        Brush.linearGradient(
            colors = listOf(Color(0xFFFFF8E7), Color(0xFFF3E2C1), Color(0xFFDFCAA4)),
            start = Offset(px(0.25f), py(0.15f)),
            end = Offset(px(0.80f), py(0.88f))
        )
    } else {
        Brush.linearGradient(
            colors = listOf(Color(0xFF5A3F30), Color(0xFF332118), Color(0xFF1C120D)),
            start = Offset(px(0.25f), py(0.15f)),
            end = Offset(px(0.80f), py(0.88f))
        )
    }
    val outline = if (isWhite) Color(0xFF3D2314) else Color(0xFF120B07)
    val trim = if (isWhite) Color(0xFF6B4423) else Color(0xFFD4AF7A)
    val highlight = if (isWhite) Color(0xCCFFFFFF) else Color(0x44EED6B5)
    val sw = (s * 0.036f).coerceAtLeast(1.1f)
    val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val trimStroke = Stroke(width = (sw * 0.72f).coerceAtLeast(0.8f), cap = StrokeCap.Round, join = StrokeJoin.Round)

    // Soft contact shadow under base
    drawOval(
        color = Color(0x44000000),
        topLeft = Offset(px(0.17f), py(0.84f)),
        size = Size(0.66f * s, 0.09f * s)
    )

    when (piece.type) {
        PieceType.PAWN -> {
            val base = Path().apply {
                moveTo(px(0.21f), py(0.88f))
                lineTo(px(0.79f), py(0.88f))
                quadraticTo(px(0.79f), py(0.79f), px(0.70f), py(0.76f))
                lineTo(px(0.68f), py(0.71f))
                quadraticTo(px(0.57f), py(0.61f), px(0.56f), py(0.47f))
                lineTo(px(0.44f), py(0.47f))
                quadraticTo(px(0.43f), py(0.61f), px(0.32f), py(0.71f))
                lineTo(px(0.30f), py(0.76f))
                quadraticTo(px(0.21f), py(0.79f), px(0.21f), py(0.88f))
                close()
            }
            drawPath(base, fillBrush)
            drawPath(base, outline, style = stroke)
            // Double-tier base groove
            drawLine(trim, Offset(px(0.24f), py(0.82f)), Offset(px(0.76f), py(0.82f)), strokeWidth = sw * 0.65f)
            drawLine(trim, Offset(px(0.31f), py(0.73f)), Offset(px(0.69f), py(0.73f)), strokeWidth = sw * 0.65f)
            // Flared collar
            drawOval(fillBrush, Offset(px(0.33f), py(0.41f)), Size(0.34f * s, 0.09f * s))
            drawOval(outline, Offset(px(0.33f), py(0.41f)), Size(0.34f * s, 0.09f * s), style = stroke)
            // Carved spherical head + sheen
            drawCircle(fillBrush, radius = 0.14f * s, center = Offset(px(0.50f), py(0.28f)))
            drawCircle(outline, radius = 0.14f * s, center = Offset(px(0.50f), py(0.28f)), style = stroke)
            drawCircle(highlight, radius = 0.042f * s, center = Offset(px(0.44f), py(0.23f)))
        }
        PieceType.ROOK -> {
            val body = Path().apply {
                moveTo(px(0.18f), py(0.88f))
                lineTo(px(0.82f), py(0.88f))
                lineTo(px(0.80f), py(0.78f))
                lineTo(px(0.72f), py(0.73f))
                lineTo(px(0.66f), py(0.67f))
                lineTo(px(0.64f), py(0.38f))
                lineTo(px(0.76f), py(0.31f))
                lineTo(px(0.76f), py(0.15f))
                lineTo(px(0.65f), py(0.15f))
                lineTo(px(0.65f), py(0.23f))
                lineTo(px(0.56f), py(0.23f))
                lineTo(px(0.56f), py(0.15f))
                lineTo(px(0.44f), py(0.15f))
                lineTo(px(0.44f), py(0.23f))
                lineTo(px(0.35f), py(0.23f))
                lineTo(px(0.35f), py(0.15f))
                lineTo(px(0.24f), py(0.15f))
                lineTo(px(0.24f), py(0.31f))
                lineTo(px(0.36f), py(0.38f))
                lineTo(px(0.34f), py(0.67f))
                lineTo(px(0.28f), py(0.73f))
                lineTo(px(0.20f), py(0.78f))
                close()
            }
            drawPath(body, fillBrush)
            drawPath(body, outline, style = stroke)
            drawLine(trim, Offset(px(0.22f), py(0.81f)), Offset(px(0.78f), py(0.81f)), strokeWidth = sw * 0.65f)
            drawLine(trim, Offset(px(0.30f), py(0.71f)), Offset(px(0.70f), py(0.71f)), strokeWidth = sw * 0.65f)
            drawLine(trim, Offset(px(0.27f), py(0.31f)), Offset(px(0.73f), py(0.31f)), strokeWidth = sw * 0.65f)
            drawLine(trim, Offset(px(0.36f), py(0.38f)), Offset(px(0.64f), py(0.38f)), strokeWidth = sw * 0.65f)
            drawLine(highlight, Offset(px(0.40f), py(0.42f)), Offset(px(0.39f), py(0.64f)), strokeWidth = sw * 0.7f, cap = StrokeCap.Round)
        }
        PieceType.KNIGHT -> {
            val body = Path().apply {
                moveTo(px(0.19f), py(0.88f))
                lineTo(px(0.81f), py(0.88f))
                lineTo(px(0.79f), py(0.78f))
                quadraticTo(px(0.73f), py(0.74f), px(0.72f), py(0.68f))
                // Arched classical mane curve
                cubicTo(px(0.78f), py(0.46f), px(0.71f), py(0.23f), px(0.55f), py(0.15f))
                lineTo(px(0.49f), py(0.10f))
                lineTo(px(0.46f), py(0.19f))
                lineTo(px(0.37f), py(0.13f))
                lineTo(px(0.35f), py(0.25f))
                // Forehead & snout
                cubicTo(px(0.28f), py(0.33f), px(0.21f), py(0.43f), px(0.17f), py(0.50f))
                quadraticTo(px(0.19f), py(0.60f), px(0.30f), py(0.57f))
                lineTo(px(0.42f), py(0.49f))
                // Jaw & arched chest
                quadraticTo(px(0.47f), py(0.62f), px(0.28f), py(0.73f))
                lineTo(px(0.21f), py(0.78f))
                close()
            }
            drawPath(body, fillBrush)
            drawPath(body, outline, style = stroke)
            // Base tiers
            drawLine(trim, Offset(px(0.22f), py(0.81f)), Offset(px(0.78f), py(0.81f)), strokeWidth = sw * 0.65f)
            drawLine(trim, Offset(px(0.28f), py(0.73f)), Offset(px(0.72f), py(0.73f)), strokeWidth = sw * 0.65f)
            // Carved mane notches
            val mane = Path().apply {
                moveTo(px(0.52f), py(0.20f))
                quadraticTo(px(0.66f), py(0.34f), px(0.65f), py(0.64f))
            }
            drawPath(mane, trim, style = trimStroke)
            drawCircle(trim, radius = 0.028f * s, center = Offset(px(0.38f), py(0.31f)))
            drawLine(trim, Offset(px(0.23f), py(0.50f)), Offset(px(0.26f), py(0.47f)), strokeWidth = sw * 0.65f, cap = StrokeCap.Round)
            drawLine(highlight, Offset(px(0.51f), py(0.27f)), Offset(px(0.58f), py(0.44f)), strokeWidth = sw * 0.6f, cap = StrokeCap.Round)
        }
        PieceType.BISHOP -> {
            val body = Path().apply {
                moveTo(px(0.19f), py(0.88f))
                lineTo(px(0.81f), py(0.88f))
                quadraticTo(px(0.79f), py(0.78f), px(0.70f), py(0.74f))
                quadraticTo(px(0.61f), py(0.70f), px(0.58f), py(0.62f))
                cubicTo(px(0.72f), py(0.46f), px(0.66f), py(0.27f), px(0.50f), py(0.19f))
                cubicTo(px(0.34f), py(0.27f), px(0.28f), py(0.46f), px(0.42f), py(0.62f))
                quadraticTo(px(0.39f), py(0.70f), px(0.30f), py(0.74f))
                quadraticTo(px(0.21f), py(0.78f), px(0.19f), py(0.88f))
                close()
            }
            drawPath(body, fillBrush)
            drawPath(body, outline, style = stroke)
            // Finial pearl
            drawCircle(fillBrush, radius = 0.052f * s, center = Offset(px(0.50f), py(0.135f)))
            drawCircle(outline, radius = 0.052f * s, center = Offset(px(0.50f), py(0.135f)), style = stroke)
            // Base & collar rings
            drawLine(trim, Offset(px(0.22f), py(0.81f)), Offset(px(0.78f), py(0.81f)), strokeWidth = sw * 0.65f)
            drawOval(fillBrush, Offset(px(0.36f), py(0.60f)), Size(0.28f * s, 0.065f * s))
            drawOval(trim, Offset(px(0.36f), py(0.60f)), Size(0.28f * s, 0.065f * s), style = trimStroke)
            // Diagonal mitre cut + sheen
            drawLine(trim, Offset(px(0.44f), py(0.47f)), Offset(px(0.57f), py(0.33f)), strokeWidth = sw * 0.85f, cap = StrokeCap.Round)
            drawCircle(highlight, radius = 0.036f * s, center = Offset(px(0.43f), py(0.32f)))
        }
        PieceType.QUEEN -> {
            val crown = Path().apply {
                moveTo(px(0.19f), py(0.88f))
                lineTo(px(0.81f), py(0.88f))
                lineTo(px(0.78f), py(0.77f))
                lineTo(px(0.72f), py(0.69f))
                lineTo(px(0.85f), py(0.29f))
                quadraticTo(px(0.71f), py(0.44f), px(0.66f), py(0.50f))
                lineTo(px(0.68f), py(0.19f))
                quadraticTo(px(0.56f), py(0.38f), px(0.50f), py(0.47f))
                lineTo(px(0.50f), py(0.16f))
                lineTo(px(0.49f), py(0.47f))
                quadraticTo(px(0.44f), py(0.38f), px(0.32f), py(0.19f))
                lineTo(px(0.34f), py(0.50f))
                quadraticTo(px(0.29f), py(0.44f), px(0.15f), py(0.29f))
                lineTo(px(0.28f), py(0.69f))
                lineTo(px(0.22f), py(0.77f))
                close()
            }
            drawPath(crown, fillBrush)
            drawPath(crown, outline, style = stroke)
            val pearls = listOf(0.15f to 0.27f, 0.32f to 0.17f, 0.50f to 0.14f, 0.68f to 0.17f, 0.85f to 0.27f)
            for ((fx, fy) in pearls) {
                drawCircle(fillBrush, radius = 0.044f * s, center = Offset(px(fx), py(fy)))
                drawCircle(outline, radius = 0.044f * s, center = Offset(px(fx), py(fy)), style = stroke)
            }
            drawLine(trim, Offset(px(0.23f), py(0.81f)), Offset(px(0.77f), py(0.81f)), strokeWidth = sw * 0.65f)
            drawLine(trim, Offset(px(0.27f), py(0.70f)), Offset(px(0.73f), py(0.70f)), strokeWidth = sw * 0.72f)
            drawLine(highlight, Offset(px(0.31f), py(0.63f)), Offset(px(0.69f), py(0.63f)), strokeWidth = sw * 0.55f)
        }
        PieceType.KING -> {
            // Flared imperial cross on top
            drawLine(trim, Offset(px(0.50f), py(0.08f)), Offset(px(0.50f), py(0.28f)), strokeWidth = sw * 1.45f, cap = StrokeCap.Round)
            drawLine(trim, Offset(px(0.40f), py(0.16f)), Offset(px(0.60f), py(0.16f)), strokeWidth = sw * 1.45f, cap = StrokeCap.Round)
            drawLine(outline, Offset(px(0.50f), py(0.08f)), Offset(px(0.50f), py(0.28f)), strokeWidth = sw * 0.7f, cap = StrokeCap.Round)
            drawLine(outline, Offset(px(0.40f), py(0.16f)), Offset(px(0.60f), py(0.16f)), strokeWidth = sw * 0.7f, cap = StrokeCap.Round)
            // Center dome
            drawOval(fillBrush, Offset(px(0.38f), py(0.24f)), Size(0.24f * s, 0.24f * s))
            drawOval(outline, Offset(px(0.38f), py(0.24f)), Size(0.24f * s, 0.24f * s), style = stroke)
            val body = Path().apply {
                moveTo(px(0.19f), py(0.88f))
                lineTo(px(0.81f), py(0.88f))
                lineTo(px(0.78f), py(0.77f))
                lineTo(px(0.72f), py(0.69f))
                cubicTo(px(0.91f), py(0.47f), px(0.80f), py(0.29f), px(0.61f), py(0.32f))
                quadraticTo(px(0.53f), py(0.34f), px(0.50f), py(0.42f))
                quadraticTo(px(0.47f), py(0.34f), px(0.39f), py(0.32f))
                cubicTo(px(0.20f), py(0.29f), px(0.09f), py(0.47f), px(0.28f), py(0.69f))
                lineTo(px(0.22f), py(0.77f))
                close()
            }
            drawPath(body, fillBrush)
            drawPath(body, outline, style = stroke)
            drawLine(trim, Offset(px(0.23f), py(0.81f)), Offset(px(0.77f), py(0.81f)), strokeWidth = sw * 0.65f)
            drawLine(trim, Offset(px(0.28f), py(0.70f)), Offset(px(0.72f), py(0.70f)), strokeWidth = sw * 0.72f)
            drawLine(trim, Offset(px(0.50f), py(0.42f)), Offset(px(0.50f), py(0.68f)), strokeWidth = sw * 0.65f)
            drawLine(highlight, Offset(px(0.28f), py(0.42f)), Offset(px(0.34f), py(0.58f)), strokeWidth = sw * 0.65f, cap = StrokeCap.Round)
        }
    }
}

// ================================================================================================
// 2. NEO — Modern Minimal Flat (crisp porcelain & midnight slate, split duotone shading, clean edges)
// ================================================================================================
private fun DrawScope.drawNeoPiece(piece: Piece, topLeft: Offset, s: Float) {
    val isWhite = piece.color == ChessColor.WHITE
    val x0 = topLeft.x
    val y0 = topLeft.y
    fun px(fx: Float) = x0 + fx * s
    fun py(fy: Float) = y0 + fy * s

    val mainFill = if (isWhite) Color(0xFFFFFFFF) else Color(0xFF334155)
    val shadeFill = if (isWhite) Color(0xFFD8E3EF) else Color(0xFF111827)
    val outline = if (isWhite) Color(0xFF334155) else Color(0xFF090E1A)
    val accent = if (isWhite) Color(0xFF475569) else Color(0xFFCBD5E1)
    val sw = (s * 0.032f).coerceAtLeast(1.0f)
    val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)

    fun drawDuotone(path: Path) {
        drawPath(path, mainFill)
        clipPath(path) {
            drawRect(shadeFill, topLeft = Offset(px(0.50f), y0), size = Size(0.50f * s, s))
        }
        drawPath(path, outline, style = stroke)
    }

    when (piece.type) {
        PieceType.PAWN -> {
            // Pill base + sleek cone body + geometric sphere
            val stem = Path().apply {
                moveTo(px(0.27f), py(0.84f))
                lineTo(px(0.73f), py(0.84f))
                lineTo(px(0.59f), py(0.45f))
                lineTo(px(0.41f), py(0.45f))
                close()
            }
            drawDuotone(stem)
            drawRoundRect(mainFill, Offset(px(0.23f), py(0.78f)), Size(0.54f * s, 0.10f * s), CornerRadius(0.05f * s))
            drawRoundRect(shadeFill, Offset(px(0.50f), py(0.78f)), Size(0.27f * s, 0.10f * s), CornerRadius(0.05f * s))
            drawRoundRect(outline, Offset(px(0.23f), py(0.78f)), Size(0.54f * s, 0.10f * s), CornerRadius(0.05f * s), style = stroke)

            val head = Path().apply {
                addOval(androidx.compose.ui.geometry.Rect(px(0.34f), py(0.18f), px(0.66f), py(0.50f)))
            }
            drawDuotone(head)
        }
        PieceType.ROOK -> {
            // Crisp blocky geometric tower
            val tower = Path().apply {
                moveTo(px(0.26f), py(0.80f))
                lineTo(px(0.74f), py(0.80f))
                lineTo(px(0.68f), py(0.36f))
                lineTo(px(0.76f), py(0.32f))
                lineTo(px(0.76f), py(0.16f))
                lineTo(px(0.63f), py(0.16f))
                lineTo(px(0.63f), py(0.25f))
                lineTo(px(0.56f), py(0.25f))
                lineTo(px(0.56f), py(0.16f))
                lineTo(px(0.44f), py(0.16f))
                lineTo(px(0.44f), py(0.25f))
                lineTo(px(0.37f), py(0.25f))
                lineTo(px(0.37f), py(0.16f))
                lineTo(px(0.24f), py(0.16f))
                lineTo(px(0.24f), py(0.32f))
                lineTo(px(0.32f), py(0.36f))
                close()
            }
            drawDuotone(tower)
            drawRoundRect(mainFill, Offset(px(0.20f), py(0.78f)), Size(0.60f * s, 0.10f * s), CornerRadius(0.05f * s))
            drawRoundRect(shadeFill, Offset(px(0.50f), py(0.78f)), Size(0.30f * s, 0.10f * s), CornerRadius(0.05f * s))
            drawRoundRect(outline, Offset(px(0.20f), py(0.78f)), Size(0.60f * s, 0.10f * s), CornerRadius(0.05f * s), style = stroke)
            drawLine(accent, Offset(px(0.34f), py(0.37f)), Offset(px(0.66f), py(0.37f)), strokeWidth = sw * 0.7f)
        }
        PieceType.KNIGHT -> {
            // Angular clean minimalist knight profile
            val horse = Path().apply {
                moveTo(px(0.25f), py(0.80f))
                lineTo(px(0.76f), py(0.80f))
                lineTo(px(0.73f), py(0.34f))
                lineTo(px(0.58f), py(0.15f))
                lineTo(px(0.44f), py(0.21f))
                lineTo(px(0.36f), py(0.15f))
                lineTo(px(0.34f), py(0.27f))
                lineTo(px(0.18f), py(0.49f))
                lineTo(px(0.28f), py(0.57f))
                lineTo(px(0.48f), py(0.45f))
                lineTo(px(0.44f), py(0.60f))
                close()
            }
            drawDuotone(horse)
            drawRoundRect(mainFill, Offset(px(0.20f), py(0.78f)), Size(0.60f * s, 0.10f * s), CornerRadius(0.05f * s))
            drawRoundRect(shadeFill, Offset(px(0.50f), py(0.78f)), Size(0.30f * s, 0.10f * s), CornerRadius(0.05f * s))
            drawRoundRect(outline, Offset(px(0.20f), py(0.78f)), Size(0.60f * s, 0.10f * s), CornerRadius(0.05f * s), style = stroke)
            drawCircle(accent, radius = 0.030f * s, center = Offset(px(0.40f), py(0.33f)))
        }
        PieceType.BISHOP -> {
            // Smooth minimalist teardrop
            val drop = Path().apply {
                moveTo(px(0.26f), py(0.80f))
                lineTo(px(0.74f), py(0.80f))
                lineTo(px(0.59f), py(0.64f))
                quadraticTo(px(0.74f), py(0.41f), px(0.50f), py(0.18f))
                quadraticTo(px(0.26f), py(0.41f), px(0.41f), py(0.64f))
                close()
            }
            drawDuotone(drop)
            drawCircle(mainFill, radius = 0.048f * s, center = Offset(px(0.50f), py(0.14f)))
            drawCircle(outline, radius = 0.048f * s, center = Offset(px(0.50f), py(0.14f)), style = stroke)
            drawRoundRect(mainFill, Offset(px(0.21f), py(0.78f)), Size(0.58f * s, 0.10f * s), CornerRadius(0.05f * s))
            drawRoundRect(shadeFill, Offset(px(0.50f), py(0.78f)), Size(0.29f * s, 0.10f * s), CornerRadius(0.05f * s))
            drawRoundRect(outline, Offset(px(0.21f), py(0.78f)), Size(0.58f * s, 0.10f * s), CornerRadius(0.05f * s), style = stroke)
            // Negative-space geometric diagonal slash
            drawLine(outline, Offset(px(0.44f), py(0.46f)), Offset(px(0.56f), py(0.32f)), strokeWidth = sw * 1.45f, cap = StrokeCap.Round)
        }
        PieceType.QUEEN -> {
            // Sleek 3-spire modern crown
            val crown = Path().apply {
                moveTo(px(0.24f), py(0.80f))
                lineTo(px(0.76f), py(0.80f))
                lineTo(px(0.84f), py(0.28f))
                lineTo(px(0.62f), py(0.50f))
                lineTo(px(0.50f), py(0.17f))
                lineTo(px(0.38f), py(0.50f))
                lineTo(px(0.16f), py(0.28f))
                close()
            }
            drawDuotone(crown)
            listOf(0.16f to 0.25f, 0.50f to 0.14f, 0.84f to 0.25f).forEach { (fx, fy) ->
                drawCircle(if (fx > 0.5f) shadeFill else mainFill, radius = 0.052f * s, center = Offset(px(fx), py(fy)))
                drawCircle(outline, radius = 0.052f * s, center = Offset(px(fx), py(fy)), style = stroke)
            }
            drawRoundRect(mainFill, Offset(px(0.20f), py(0.78f)), Size(0.60f * s, 0.10f * s), CornerRadius(0.05f * s))
            drawRoundRect(shadeFill, Offset(px(0.50f), py(0.78f)), Size(0.30f * s, 0.10f * s), CornerRadius(0.05f * s))
            drawRoundRect(outline, Offset(px(0.20f), py(0.78f)), Size(0.60f * s, 0.10f * s), CornerRadius(0.05f * s), style = stroke)
        }
        PieceType.KING -> {
            // Clean geometric plus + smooth dome
            drawLine(accent, Offset(px(0.50f), py(0.09f)), Offset(px(0.50f), py(0.29f)), strokeWidth = sw * 1.9f, cap = StrokeCap.Round)
            drawLine(accent, Offset(px(0.40f), py(0.18f)), Offset(px(0.60f), py(0.18f)), strokeWidth = sw * 1.9f, cap = StrokeCap.Round)
            val body = Path().apply {
                moveTo(px(0.24f), py(0.80f))
                lineTo(px(0.76f), py(0.80f))
                quadraticTo(px(0.90f), py(0.44f), px(0.66f), py(0.32f))
                quadraticTo(px(0.56f), py(0.29f), px(0.50f), py(0.39f))
                quadraticTo(px(0.44f), py(0.29f), px(0.34f), py(0.32f))
                quadraticTo(px(0.10f), py(0.44f), px(0.24f), py(0.80f))
                close()
            }
            drawDuotone(body)
            drawRoundRect(mainFill, Offset(px(0.20f), py(0.78f)), Size(0.60f * s, 0.10f * s), CornerRadius(0.05f * s))
            drawRoundRect(shadeFill, Offset(px(0.50f), py(0.78f)), Size(0.30f * s, 0.10f * s), CornerRadius(0.05f * s))
            drawRoundRect(outline, Offset(px(0.20f), py(0.78f)), Size(0.60f * s, 0.10f * s), CornerRadius(0.05f * s), style = stroke)
            drawLine(accent, Offset(px(0.50f), py(0.42f)), Offset(px(0.50f), py(0.70f)), strokeWidth = sw * 0.85f)
        }
    }
}

// ================================================================================================
// 3. HIGH_CONTRAST — Bold Tournament (chunky wide shapes, snow white+blue / obsidian+gold rims)
// ================================================================================================
private fun DrawScope.drawHighContrastPiece(piece: Piece, topLeft: Offset, s: Float) {
    val isWhite = piece.color == ChessColor.WHITE
    val x0 = topLeft.x
    val y0 = topLeft.y
    fun px(fx: Float) = x0 + fx * s
    fun py(fy: Float) = y0 + fy * s

    val fill = if (isWhite) Color(0xFFFFFFFF) else Color(0xFF09090B)
    val rim = if (isWhite) Color(0xFF000000) else Color(0xFFFACC15)
    val emblem = if (isWhite) Color(0xFF1D4ED8) else Color(0xFFFDE047)
    val sw = (s * 0.068f).coerceAtLeast(2.0f)
    val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)

    when (piece.type) {
        PieceType.PAWN -> {
            val body = Path().apply {
                moveTo(px(0.18f), py(0.88f))
                lineTo(px(0.82f), py(0.88f))
                lineTo(px(0.78f), py(0.74f))
                lineTo(px(0.62f), py(0.65f))
                lineTo(px(0.60f), py(0.46f))
                lineTo(px(0.40f), py(0.46f))
                lineTo(px(0.38f), py(0.65f))
                lineTo(px(0.22f), py(0.74f))
                close()
            }
            drawPath(body, fill)
            drawPath(body, rim, style = stroke)
            drawCircle(fill, radius = 0.19f * s, center = Offset(px(0.50f), py(0.29f)))
            drawCircle(rim, radius = 0.19f * s, center = Offset(px(0.50f), py(0.29f)), style = stroke)
            drawCircle(emblem, radius = 0.065f * s, center = Offset(px(0.50f), py(0.29f)))
        }
        PieceType.ROOK -> {
            val body = Path().apply {
                moveTo(px(0.15f), py(0.88f))
                lineTo(px(0.85f), py(0.88f))
                lineTo(px(0.82f), py(0.73f))
                lineTo(px(0.70f), py(0.67f))
                lineTo(px(0.68f), py(0.38f))
                lineTo(px(0.82f), py(0.32f))
                lineTo(px(0.82f), py(0.13f))
                lineTo(px(0.65f), py(0.13f))
                lineTo(px(0.65f), py(0.23f))
                lineTo(px(0.58f), py(0.23f))
                lineTo(px(0.58f), py(0.13f))
                lineTo(px(0.42f), py(0.13f))
                lineTo(px(0.42f), py(0.23f))
                lineTo(px(0.35f), py(0.23f))
                lineTo(px(0.35f), py(0.13f))
                lineTo(px(0.18f), py(0.13f))
                lineTo(px(0.18f), py(0.32f))
                lineTo(px(0.32f), py(0.38f))
                lineTo(px(0.30f), py(0.67f))
                lineTo(px(0.18f), py(0.73f))
                close()
            }
            drawPath(body, fill)
            drawPath(body, rim, style = stroke)
            drawRect(emblem, Offset(px(0.39f), py(0.47f)), Size(0.22f * s, 0.14f * s))
        }
        PieceType.KNIGHT -> {
            val body = Path().apply {
                moveTo(px(0.17f), py(0.88f))
                lineTo(px(0.84f), py(0.88f))
                lineTo(px(0.80f), py(0.71f))
                quadraticTo(px(0.83f), py(0.37f), px(0.64f), py(0.18f))
                lineTo(px(0.52f), py(0.09f))
                lineTo(px(0.44f), py(0.19f))
                lineTo(px(0.33f), py(0.13f))
                lineTo(px(0.31f), py(0.25f))
                lineTo(px(0.12f), py(0.50f))
                lineTo(px(0.28f), py(0.60f))
                lineTo(px(0.46f), py(0.49f))
                lineTo(px(0.24f), py(0.72f))
                close()
            }
            drawPath(body, fill)
            drawPath(body, rim, style = stroke)
            drawCircle(emblem, radius = 0.055f * s, center = Offset(px(0.42f), py(0.32f)))
            drawCircle(emblem, radius = 0.032f * s, center = Offset(px(0.23f), py(0.49f)))
        }
        PieceType.BISHOP -> {
            val body = Path().apply {
                moveTo(px(0.16f), py(0.88f))
                lineTo(px(0.84f), py(0.88f))
                lineTo(px(0.74f), py(0.71f))
                lineTo(px(0.61f), py(0.64f))
                quadraticTo(px(0.82f), py(0.40f), px(0.50f), py(0.18f))
                quadraticTo(px(0.18f), py(0.40f), px(0.39f), py(0.64f))
                lineTo(px(0.26f), py(0.71f))
                close()
            }
            drawPath(body, fill)
            drawPath(body, rim, style = stroke)
            drawCircle(fill, radius = 0.068f * s, center = Offset(px(0.50f), py(0.13f)))
            drawCircle(rim, radius = 0.068f * s, center = Offset(px(0.50f), py(0.13f)), style = stroke)
            // Bold contrasting cross emblem
            drawLine(emblem, Offset(px(0.50f), py(0.31f)), Offset(px(0.50f), py(0.53f)), strokeWidth = sw * 0.9f, cap = StrokeCap.Round)
            drawLine(emblem, Offset(px(0.39f), py(0.42f)), Offset(px(0.61f), py(0.42f)), strokeWidth = sw * 0.9f, cap = StrokeCap.Round)
        }
        PieceType.QUEEN -> {
            val crown = Path().apply {
                moveTo(px(0.16f), py(0.88f))
                lineTo(px(0.84f), py(0.88f))
                lineTo(px(0.78f), py(0.72f))
                lineTo(px(0.90f), py(0.28f))
                lineTo(px(0.66f), py(0.51f))
                lineTo(px(0.68f), py(0.19f))
                lineTo(px(0.50f), py(0.46f))
                lineTo(px(0.32f), py(0.19f))
                lineTo(px(0.34f), py(0.51f))
                lineTo(px(0.10f), py(0.28f))
                lineTo(px(0.22f), py(0.72f))
                close()
            }
            drawPath(crown, fill)
            drawPath(crown, rim, style = stroke)
            listOf(0.10f to 0.25f, 0.32f to 0.16f, 0.50f to 0.13f, 0.68f to 0.16f, 0.90f to 0.25f).forEach { (fx, fy) ->
                drawCircle(emblem, radius = 0.058f * s, center = Offset(px(fx), py(fy)))
                drawCircle(rim, radius = 0.058f * s, center = Offset(px(fx), py(fy)), style = Stroke(width = sw * 0.45f))
            }
            drawLine(emblem, Offset(px(0.26f), py(0.75f)), Offset(px(0.74f), py(0.75f)), strokeWidth = sw * 0.9f, cap = StrokeCap.Round)
        }
        PieceType.KING -> {
            // Bold oversized crown cross
            drawLine(rim, Offset(px(0.50f), py(0.06f)), Offset(px(0.50f), py(0.31f)), strokeWidth = sw * 2.1f, cap = StrokeCap.Round)
            drawLine(rim, Offset(px(0.36f), py(0.17f)), Offset(px(0.64f), py(0.17f)), strokeWidth = sw * 2.1f, cap = StrokeCap.Round)
            drawLine(emblem, Offset(px(0.50f), py(0.08f)), Offset(px(0.50f), py(0.29f)), strokeWidth = sw * 0.95f, cap = StrokeCap.Round)
            drawLine(emblem, Offset(px(0.38f), py(0.17f)), Offset(px(0.62f), py(0.17f)), strokeWidth = sw * 0.95f, cap = StrokeCap.Round)
            val body = Path().apply {
                moveTo(px(0.16f), py(0.88f))
                lineTo(px(0.84f), py(0.88f))
                lineTo(px(0.78f), py(0.71f))
                quadraticTo(px(0.96f), py(0.42f), px(0.70f), py(0.30f))
                quadraticTo(px(0.57f), py(0.27f), px(0.50f), py(0.41f))
                quadraticTo(px(0.43f), py(0.27f), px(0.30f), py(0.30f))
                quadraticTo(px(0.04f), py(0.42f), px(0.22f), py(0.71f))
                close()
            }
            drawPath(body, fill)
            drawPath(body, rim, style = stroke)
            drawLine(emblem, Offset(px(0.26f), py(0.74f)), Offset(px(0.74f), py(0.74f)), strokeWidth = sw * 0.9f, cap = StrokeCap.Round)
            drawCircle(emblem, radius = 0.055f * s, center = Offset(px(0.50f), py(0.57f)))
        }
    }
}
