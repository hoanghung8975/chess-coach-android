package com.chesscoach.core.chess

object SanCodec {
    fun toSan(pos: Position, move: Move): String {
        val moving = pos.pieceAt(move.from)
            ?: throw IllegalArgumentException("No piece at ${move.from.algebraic}")

        val core = if (move.isCastle) {
            if (move.to.file == 6) "O-O" else "O-O-O"
        } else {
            val captured = pos.pieceAt(move.to) != null || move.isEnPassant
            val sb = StringBuilder()
            if (moving.type == PieceType.PAWN) {
                if (captured) {
                    sb.append('a' + move.from.file)
                    sb.append('x')
                }
                sb.append(move.to.algebraic)
                if (move.promotion != null) {
                    sb.append('=')
                    sb.append(move.promotion.fenChar)
                }
            } else {
                sb.append(moving.type.fenChar)
                val disambig = disambiguation(pos, move, moving)
                sb.append(disambig)
                if (captured) sb.append('x')
                sb.append(move.to.algebraic)
            }
            sb.toString()
        }

        val after = MoveGenerator.applyMove(pos, move)
        val suffix = if (MoveGenerator.isInCheck(after)) {
            if (MoveGenerator.generateLegalMoves(after).isEmpty()) "#" else "+"
        } else {
            ""
        }
        return core + suffix
    }

    private fun disambiguation(pos: Position, move: Move, moving: Piece): String {
        val others = MoveGenerator.generateLegalMoves(pos).filter {
            it.from != move.from && it.to == move.to && !it.isCastle &&
                pos.pieceAt(it.from) == moving
        }
        if (others.isEmpty()) return ""
        val sameFile = others.any { it.from.file == move.from.file }
        val sameRank = others.any { it.from.rank == move.from.rank }
        return when {
            !sameFile -> "${'a' + move.from.file}"
            !sameRank -> "${move.from.rank + 1}"
            else -> move.from.algebraic
        }
    }

    fun parseSan(pos: Position, rawSan: String): Move {
        val cleaned = rawSan.trim()
            .replace("0-0-0", "O-O-O")
            .replace("0-0", "O-O")
            .trimEnd('+', '#', '!', '?')
        require(cleaned.isNotEmpty()) { "Empty SAN move" }

        val legal = MoveGenerator.generateLegalMoves(pos)
        if (cleaned == "O-O") {
            return legal.firstOrNull { it.isCastle && it.to.file == 6 }
                ?: throw IllegalArgumentException("Illegal O-O in ${FenCodec.toFen(pos)}")
        }
        if (cleaned == "O-O-O") {
            return legal.firstOrNull { it.isCastle && it.to.file == 2 }
                ?: throw IllegalArgumentException("Illegal O-O-O in ${FenCodec.toFen(pos)}")
        }

        var s = cleaned
        var promotion: PieceType? = null
        val eqIdx = s.indexOf('=')
        if (eqIdx >= 0 && eqIdx + 1 < s.length) {
            promotion = PieceType.fromChar(s[eqIdx + 1])
            s = s.substring(0, eqIdx)
        } else if (s.length >= 3 && s.last() in "QRBNqrbn" && s[s.length - 2].isDigit()) {
            promotion = PieceType.fromChar(s.last())
            s = s.substring(0, s.length - 1)
        }

        s = s.replace("x", "")
        require(s.length >= 2) { "Invalid SAN: '$rawSan'" }

        val destStr = s.substring(s.length - 2)
        val dest = Square.fromAlgebraic(destStr)
            ?: throw IllegalArgumentException("Invalid destination square '$destStr' in SAN '$rawSan'")

        val prefix = s.substring(0, s.length - 2)
        val pieceType: PieceType
        val disambig: String
        if (prefix.isNotEmpty() && prefix[0] in "NBRQK") {
            pieceType = PieceType.fromChar(prefix[0])!!
            disambig = prefix.substring(1)
        } else {
            pieceType = PieceType.PAWN
            disambig = prefix
        }

        val disambigFile = disambig.firstOrNull { it in 'a'..'h' }?.let { it - 'a' }
        val disambigRank = disambig.firstOrNull { it in '1'..'8' }?.let { it - '1' }

        val candidates = legal.filter { m ->
            !m.isCastle &&
                m.to == dest &&
                m.promotion == promotion &&
                pos.pieceAt(m.from)?.type == pieceType &&
                (disambigFile == null || m.from.file == disambigFile) &&
                (disambigRank == null || m.from.rank == disambigRank)
        }

        return candidates.singleOrNull()
            ?: throw IllegalArgumentException("SAN '$rawSan' matched ${candidates.size} legal moves in ${FenCodec.toFen(pos)}")
    }
}
