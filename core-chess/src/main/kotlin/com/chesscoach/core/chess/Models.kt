package com.chesscoach.core.chess

import kotlinx.serialization.Serializable

@Serializable
enum class Color {
    WHITE,
    BLACK;

    fun opposite(): Color = if (this == WHITE) BLACK else WHITE
}

@Serializable
enum class PieceType(val fenChar: Char, val value: Int) {
    PAWN('P', 1),
    KNIGHT('N', 3),
    BISHOP('B', 3),
    ROOK('R', 5),
    QUEEN('Q', 9),
    KING('K', 0);

    companion object {
        fun fromChar(c: Char): PieceType? = when (c.uppercaseChar()) {
            'P' -> PAWN
            'N' -> KNIGHT
            'B' -> BISHOP
            'R' -> ROOK
            'Q' -> QUEEN
            'K' -> KING
            else -> null
        }
    }
}

@Serializable
data class Piece(val color: Color, val type: PieceType) {
    val fenChar: Char
        get() = if (color == Color.WHITE) type.fenChar else type.fenChar.lowercaseChar()

    fun encode(): Int = type.ordinal + 1 + if (color == Color.BLACK) 6 else 0

    companion object {
        fun decode(code: Int): Piece? {
            if (code == 0) return null
            val color = if (code > 6) Color.BLACK else Color.WHITE
            val idx = if (code > 6) code - 7 else code - 1
            return if (idx in 0..5) Piece(color, PieceType.entries[idx]) else null
        }

        fun fromFenChar(c: Char): Piece? {
            val type = PieceType.fromChar(c) ?: return null
            return Piece(if (c.isUpperCase()) Color.WHITE else Color.BLACK, type)
        }
    }
}

@JvmInline
@Serializable
value class Square(val index: Int) {
    val file: Int get() = index and 7
    val rank: Int get() = index ushr 3
    val algebraic: String get() = "${('a' + file)}${rank + 1}"

    companion object {
        fun of(file: Int, rank: Int): Square {
            require(file in 0..7 && rank in 0..7) { "Invalid square ($file, $rank)" }
            return Square((rank shl 3) or file)
        }

        fun fromAlgebraic(s: String): Square? {
            if (s.length != 2) return null
            val f = s[0] - 'a'
            val r = s[1] - '1'
            if (f !in 0..7 || r !in 0..7) return null
            return of(f, r)
        }
    }
}

@Serializable
enum class Variant {
    STANDARD,
    CHESS960
}

@Serializable
enum class GameStatus {
    IN_PROGRESS,
    CHECKMATE,
    STALEMATE,
    DRAW_FIFTY_MOVE,
    DRAW_THREEFOLD,
    DRAW_INSUFFICIENT_MATERIAL
}

@Serializable
data class CastlingRights(
    val whiteKingsideFile: Int? = 7,
    val whiteQueensideFile: Int? = 0,
    val blackKingsideFile: Int? = 7,
    val blackQueensideFile: Int? = 0
) {
    fun isEmpty(): Boolean =
        whiteKingsideFile == null && whiteQueensideFile == null &&
            blackKingsideFile == null && blackQueensideFile == null

    fun kingsideFile(color: Color): Int? =
        if (color == Color.WHITE) whiteKingsideFile else blackKingsideFile

    fun queensideFile(color: Color): Int? =
        if (color == Color.WHITE) whiteQueensideFile else blackQueensideFile

    companion object {
        val NONE = CastlingRights(null, null, null, null)
        val STANDARD = CastlingRights(7, 0, 7, 0)
    }
}

@Serializable
data class Move(
    val from: Square,
    val to: Square,
    val promotion: PieceType? = null,
    val isCastle: Boolean = false,
    val castleRookFrom: Square? = null,
    val isEnPassant: Boolean = false
) {
    val isCaptureCandidate: Boolean get() = isEnPassant
}

data class PositionValidationResult(
    val isValid: Boolean,
    val errors: List<String> = emptyList()
)
