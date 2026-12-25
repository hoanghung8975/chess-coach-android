package com.chesscoach.core.chess

object ZobristHash {
    private val pieceSquare = Array(13) { LongArray(64) }
    private val sideToMoveKey: Long
    private val castlingFileWhiteK = LongArray(8)
    private val castlingFileWhiteQ = LongArray(8)
    private val castlingFileBlackK = LongArray(8)
    private val castlingFileBlackQ = LongArray(8)
    private val enPassantFile = LongArray(8)

    init {
        // Deterministic SplitMix64 PRNG so hashes are stable across JVM runs and platforms.
        var seed = 0x517CC1B727220A95UL.toLong()
        fun nextLong(): Long {
            seed += 0x9E3779B97F4A7C15UL.toLong()
            var z = seed
            z = (z xor (z ushr 30)) * 0xBF58476D1CE4E5B9UL.toLong()
            z = (z xor (z ushr 27)) * 0x94D049BB133111EBUL.toLong()
            return z xor (z ushr 31)
        }

        for (p in 1..12) {
            for (sq in 0..63) {
                pieceSquare[p][sq] = nextLong()
            }
        }
        sideToMoveKey = nextLong()
        for (f in 0..7) {
            castlingFileWhiteK[f] = nextLong()
            castlingFileWhiteQ[f] = nextLong()
            castlingFileBlackK[f] = nextLong()
            castlingFileBlackQ[f] = nextLong()
            enPassantFile[f] = nextLong()
        }
    }

    fun compute(
        board: IntArray,
        sideToMove: Color,
        castling: CastlingRights,
        enPassantSquare: Square?
    ): Long {
        var h = 0L
        for (sq in 0..63) {
            val code = board[sq]
            if (code != 0) {
                h = h xor pieceSquare[code][sq]
            }
        }
        if (sideToMove == Color.BLACK) {
            h = h xor sideToMoveKey
        }
        castling.whiteKingsideFile?.let { h = h xor castlingFileWhiteK[it] }
        castling.whiteQueensideFile?.let { h = h xor castlingFileWhiteQ[it] }
        castling.blackKingsideFile?.let { h = h xor castlingFileBlackK[it] }
        castling.blackQueensideFile?.let { h = h xor castlingFileBlackQ[it] }
        enPassantSquare?.let { h = h xor enPassantFile[it.file] }
        return h
    }
}
