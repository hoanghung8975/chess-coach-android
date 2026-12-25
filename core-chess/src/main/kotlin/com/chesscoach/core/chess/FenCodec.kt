package com.chesscoach.core.chess

object FenCodec {
    fun parse(fen: String, variant: Variant = Variant.STANDARD): Position {
        val parts = fen.trim().split(Regex("\\s+"))
        require(parts.size >= 2) { "Invalid FEN: '$fen'" }

        val board = IntArray(64)
        val ranks = parts[0].split('/')
        require(ranks.size == 8) { "FEN must have 8 ranks: '$fen'" }

        for (r in 0..7) {
            val fenRank = ranks[7 - r]
            var file = 0
            for (ch in fenRank) {
                if (ch.isDigit()) {
                    file += ch - '0'
                } else {
                    val piece = Piece.fromFenChar(ch)
                        ?: throw IllegalArgumentException("Invalid piece '$ch' in FEN '$fen'")
                    require(file in 0..7) { "Rank overflow in FEN '$fen'" }
                    board[(r shl 3) or file] = piece.encode()
                    file++
                }
            }
            require(file == 8) { "Rank ${r + 1} does not have 8 squares in FEN '$fen'" }
        }

        val sideToMove = when (parts[1]) {
            "w" -> Color.WHITE
            "b" -> Color.BLACK
            else -> throw IllegalArgumentException("Invalid side to move '${parts[1]}' in FEN '$fen'")
        }

        val castlingStr = parts.getOrNull(2) ?: "-"
        val castling = parseCastling(castlingStr, board)

        val epStr = parts.getOrNull(3) ?: "-"
        val epSq = if (epStr == "-") null else Square.fromAlgebraic(epStr)

        val halfMove = parts.getOrNull(4)?.toIntOrNull() ?: 0
        val fullMove = (parts.getOrNull(5)?.toIntOrNull() ?: 1).coerceAtLeast(1)

        return Position(
            board = board,
            sideToMove = sideToMove,
            castling = castling,
            enPassantSquare = epSq,
            halfMoveClock = halfMove.coerceAtLeast(0),
            fullMoveNumber = fullMove,
            variant = variant
        )
    }

    private fun parseCastling(str: String, board: IntArray): CastlingRights {
        if (str == "-" || str.isEmpty()) return CastlingRights.NONE
        var wk: Int? = null
        var wq: Int? = null
        var bk: Int? = null
        var bq: Int? = null

        val wKingFile = findKingFile(board, Color.WHITE, 0)
        val bKingFile = findKingFile(board, Color.BLACK, 7)

        for (ch in str) {
            when (ch) {
                'K' -> {
                    wk = findOutermostRookFile(board, Color.WHITE, 0, fromRight = true, kingFile = wKingFile)
                        ?: 7
                }
                'Q' -> {
                    wq = findOutermostRookFile(board, Color.WHITE, 0, fromRight = false, kingFile = wKingFile)
                        ?: 0
                }
                'k' -> {
                    bk = findOutermostRookFile(board, Color.BLACK, 7, fromRight = true, kingFile = bKingFile)
                        ?: 7
                }
                'q' -> {
                    bq = findOutermostRookFile(board, Color.BLACK, 7, fromRight = false, kingFile = bKingFile)
                        ?: 0
                }
                in 'A'..'H' -> {
                    val file = ch - 'A'
                    if (wKingFile != null && file > wKingFile) wk = file
                    else if (wKingFile != null && file < wKingFile) wq = file
                    else if (file >= 4) wk = file else wq = file
                }
                in 'a'..'h' -> {
                    val file = ch - 'a'
                    if (bKingFile != null && file > bKingFile) bk = file
                    else if (bKingFile != null && file < bKingFile) bq = file
                    else if (file >= 4) bk = file else bq = file
                }
            }
        }
        return CastlingRights(wk, wq, bk, bq)
    }

    private fun findKingFile(board: IntArray, color: Color, rank: Int): Int? {
        val code = Piece(color, PieceType.KING).encode()
        for (f in 0..7) {
            if (board[(rank shl 3) or f] == code) return f
        }
        return null
    }

    private fun findOutermostRookFile(
        board: IntArray,
        color: Color,
        rank: Int,
        fromRight: Boolean,
        kingFile: Int?
    ): Int? {
        val rookCode = Piece(color, PieceType.ROOK).encode()
        val files = if (fromRight) 7 downTo 0 else 0..7
        for (f in files) {
            if (board[(rank shl 3) or f] == rookCode) {
                if (kingFile == null) return f
                if (fromRight && f > kingFile) return f
                if (!fromRight && f < kingFile) return f
            }
        }
        return null
    }

    fun toFen(pos: Position): String {
        val placement = pos.placementFen()
        val side = if (pos.sideToMove == Color.WHITE) "w" else "b"
        val castling = formatCastling(pos)
        val ep = pos.enPassantSquare?.algebraic ?: "-"
        return "$placement $side $castling $ep ${pos.halfMoveClock} ${pos.fullMoveNumber}"
    }

    private fun formatCastling(pos: Position): String {
        if (pos.castling.isEmpty()) return "-"
        val sb = StringBuilder(4)
        val useShredder = pos.variant == Variant.CHESS960
        pos.castling.whiteKingsideFile?.let { f ->
            sb.append(if (useShredder) ('A' + f) else 'K')
        }
        pos.castling.whiteQueensideFile?.let { f ->
            sb.append(if (useShredder) ('A' + f) else 'Q')
        }
        pos.castling.blackKingsideFile?.let { f ->
            sb.append(if (useShredder) ('a' + f) else 'k')
        }
        pos.castling.blackQueensideFile?.let { f ->
            sb.append(if (useShredder) ('a' + f) else 'q')
        }
        return if (sb.isEmpty()) "-" else sb.toString()
    }

    fun validateEditorPosition(pos: Position): PositionValidationResult {
        val errors = mutableListOf<String>()
        var whiteKings = 0
        var blackKings = 0
        var pawnOnBackRank = false

        for (i in 0..63) {
            val p = Piece.decode(pos.board[i]) ?: continue
            val rank = i ushr 3
            if (p.type == PieceType.KING) {
                if (p.color == Color.WHITE) whiteKings++ else blackKings++
            }
            if (p.type == PieceType.PAWN && (rank == 0 || rank == 7)) {
                pawnOnBackRank = true
            }
        }

        if (whiteKings != 1) errors += "WHITE_KING_COUNT"
        if (blackKings != 1) errors += "BLACK_KING_COUNT"
        if (pawnOnBackRank) errors += "PAWN_ON_BACK_RANK"

        if (whiteKings == 1 && blackKings == 1) {
            val opponent = pos.sideToMove.opposite()
            if (MoveGenerator.isInCheck(pos, opponent)) {
                errors += "OPPONENT_IN_CHECK"
            }
        }
        return PositionValidationResult(errors.isEmpty(), errors)
    }
}
