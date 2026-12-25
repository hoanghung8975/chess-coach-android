package com.chesscoach.core.chess

import kotlin.random.Random

object Chess960 {
    /**
     * Generates the Chess960 (Fischer Random) starting position for Scharnagl ID [0..959].
     * ID 518 is the standard classical starting position.
     */
    fun positionForId(id: Int): Position {
        require(id in 0..959) { "Chess960 ID must be in 0..959, got $id" }
        val rank = arrayOfNulls<PieceType>(8)

        var n = id
        // Step 1: Light-square bishop (files b=1, d=3, f=5, h=7)
        val b1 = (n % 4) * 2 + 1
        n /= 4
        rank[b1] = PieceType.BISHOP

        // Step 2: Dark-square bishop (files a=0, c=2, e=4, g=6)
        val b2 = (n % 4) * 2
        n /= 4
        rank[b2] = PieceType.BISHOP

        // Step 3: Queen in one of the 6 remaining empty squares
        val qIdx = n % 6
        n /= 6
        placeInEmptySlot(rank, qIdx, PieceType.QUEEN)

        // Step 4: Two knights using standard Scharnagl table over the 5 remaining squares
        val knightTable = arrayOf(
            0 to 1, 0 to 2, 0 to 3, 0 to 4,
            1 to 2, 1 to 3, 1 to 4,
            2 to 3, 2 to 4,
            3 to 4
        )
        val (k1, k2) = knightTable[n]
        val emptyForKnights = rank.indices.filter { rank[it] == null }
        rank[emptyForKnights[k1]] = PieceType.KNIGHT
        rank[emptyForKnights[k2]] = PieceType.KNIGHT

        // Step 5: Remaining 3 squares receive Rook, King, Rook in order
        val rkr = rank.indices.filter { rank[it] == null }
        val leftRookFile = rkr[0]
        val kingFile = rkr[1]
        val rightRookFile = rkr[2]
        rank[leftRookFile] = PieceType.ROOK
        rank[kingFile] = PieceType.KING
        rank[rightRookFile] = PieceType.ROOK

        val board = IntArray(64)
        for (f in 0..7) {
            val type = rank[f]!!
            board[f] = Piece(Color.WHITE, type).encode()
            board[(1 shl 3) or f] = Piece(Color.WHITE, PieceType.PAWN).encode()
            board[(6 shl 3) or f] = Piece(Color.BLACK, PieceType.PAWN).encode()
            board[(7 shl 3) or f] = Piece(Color.BLACK, type).encode()
        }

        val castling = CastlingRights(
            whiteKingsideFile = rightRookFile,
            whiteQueensideFile = leftRookFile,
            blackKingsideFile = rightRookFile,
            blackQueensideFile = leftRookFile
        )

        return Position(
            board = board,
            sideToMove = Color.WHITE,
            castling = castling,
            enPassantSquare = null,
            halfMoveClock = 0,
            fullMoveNumber = 1,
            variant = if (id == 518) Variant.STANDARD else Variant.CHESS960
        )
    }

    private fun placeInEmptySlot(rank: Array<PieceType?>, slot: Int, type: PieceType) {
        var count = 0
        for (f in 0..7) {
            if (rank[f] == null) {
                if (count == slot) {
                    rank[f] = type
                    return
                }
                count++
            }
        }
    }

    fun randomId(rng: Random = Random.Default): Int = rng.nextInt(960)
}
