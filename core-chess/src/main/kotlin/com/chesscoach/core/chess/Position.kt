package com.chesscoach.core.chess

class Position(
    internal val board: IntArray,
    val sideToMove: Color,
    val castling: CastlingRights,
    val enPassantSquare: Square?,
    val halfMoveClock: Int,
    val fullMoveNumber: Int,
    val variant: Variant = Variant.STANDARD
) {
    init {
        require(board.size == 64) { "Board must have 64 squares" }
    }

    val zobristHash: Long = ZobristHash.compute(board, sideToMove, castling, enPassantSquare)

    fun pieceAt(sq: Square): Piece? = Piece.decode(board[sq.index])

    fun pieceCodeAt(index: Int): Int = board[index]

    fun boardCopy(): IntArray = board.copyOf()

    fun kingSquare(color: Color): Square? {
        val code = Piece(color, PieceType.KING).encode()
        for (i in 0..63) {
            if (board[i] == code) return Square(i)
        }
        return null
    }

    fun materialCount(color: Color): Int {
        var total = 0
        for (i in 0..63) {
            val p = Piece.decode(board[i]) ?: continue
            if (p.color == color && p.type != PieceType.KING) {
                total += p.type.value
            }
        }
        return total
    }

    fun nonPawnMaterialCount(color: Color): Int {
        var total = 0
        for (i in 0..63) {
            val p = Piece.decode(board[i]) ?: continue
            if (p.color == color && p.type != PieceType.KING && p.type != PieceType.PAWN) {
                total += p.type.value
            }
        }
        return total
    }

    fun isInsufficientMaterial(): Boolean {
        val minors = mutableListOf<Pair<Piece, Square>>()
        for (i in 0..63) {
            val p = Piece.decode(board[i]) ?: continue
            when (p.type) {
                PieceType.KING -> Unit
                PieceType.PAWN, PieceType.ROOK, PieceType.QUEEN -> return false
                PieceType.BISHOP, PieceType.KNIGHT -> minors += p to Square(i)
            }
        }
        if (minors.size <= 1) return true
        if (minors.size == 2) {
            val (p1, s1) = minors[0]
            val (p2, s2) = minors[1]
            // Two bishops on the same color square cannot force checkmate.
            if (p1.type == PieceType.BISHOP && p2.type == PieceType.BISHOP) {
                val c1 = (s1.file + s1.rank) and 1
                val c2 = (s2.file + s2.rank) and 1
                if (c1 == c2) return true
            }
        }
        return false
    }

    /** Normalized 4-field FEN key: "<placement> <side> <castling> <ep>". */
    fun normalizedFenKey(): String {
        val parts = FenCodec.toFen(this).split(' ')
        return "${parts[0]} ${parts[1]} ${parts[2]} ${parts[3]}"
    }

    /** Placement-only FEN (for Chessnut hardware matching). */
    fun placementFen(): String {
        val sb = StringBuilder(72)
        for (rank in 7 downTo 0) {
            var empty = 0
            for (file in 0..7) {
                val code = board[(rank shl 3) or file]
                if (code == 0) {
                    empty++
                } else {
                    if (empty > 0) {
                        sb.append(empty)
                        empty = 0
                    }
                    sb.append(Piece.decode(code)!!.fenChar)
                }
            }
            if (empty > 0) sb.append(empty)
            if (rank > 0) sb.append('/')
        }
        return sb.toString()
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Position) return false
        return zobristHash == other.zobristHash &&
            sideToMove == other.sideToMove &&
            castling == other.castling &&
            enPassantSquare == other.enPassantSquare &&
            halfMoveClock == other.halfMoveClock &&
            fullMoveNumber == other.fullMoveNumber &&
            variant == other.variant &&
            board.contentEquals(other.board)
    }

    override fun hashCode(): Int = zobristHash.hashCode()

    companion object {
        const val INITIAL_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

        fun initial(): Position = FenCodec.parse(INITIAL_FEN, Variant.STANDARD)
    }
}
