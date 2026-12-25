package com.chesscoach.core.chess

import kotlin.math.max
import kotlin.math.min

object MoveGenerator {
    private val knightOffsets = arrayOf(
        1 to 2, 2 to 1, 2 to -1, 1 to -2,
        -1 to -2, -2 to -1, -2 to 1, -1 to 2
    )
    private val kingOffsets = arrayOf(
        1 to 1, 1 to 0, 1 to -1, 0 to 1,
        0 to -1, -1 to 1, -1 to 0, -1 to -1
    )
    private val bishopDirs = arrayOf(1 to 1, 1 to -1, -1 to 1, -1 to -1)
    private val rookDirs = arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
    private val promoTypes = arrayOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT)

    fun isSquareAttacked(pos: Position, sq: Square, byColor: Color): Boolean =
        isSquareAttackedBoard(pos.board, sq.index, byColor)

    private fun isSquareAttackedBoard(board: IntArray, sqIndex: Int, byColor: Color): Boolean {
        val file = sqIndex and 7
        val rank = sqIndex ushr 3

        val pawnCode = Piece(byColor, PieceType.PAWN).encode()
        val pawnRank = if (byColor == Color.WHITE) rank - 1 else rank + 1
        if (pawnRank in 0..7) {
            if (file - 1 >= 0 && board[(pawnRank shl 3) or (file - 1)] == pawnCode) return true
            if (file + 1 <= 7 && board[(pawnRank shl 3) or (file + 1)] == pawnCode) return true
        }

        val knightCode = Piece(byColor, PieceType.KNIGHT).encode()
        for ((df, dr) in knightOffsets) {
            val nf = file + df
            val nr = rank + dr
            if (nf in 0..7 && nr in 0..7 && board[(nr shl 3) or nf] == knightCode) return true
        }

        val kingCode = Piece(byColor, PieceType.KING).encode()
        for ((df, dr) in kingOffsets) {
            val nf = file + df
            val nr = rank + dr
            if (nf in 0..7 && nr in 0..7 && board[(nr shl 3) or nf] == kingCode) return true
        }

        val bishopCode = Piece(byColor, PieceType.BISHOP).encode()
        val queenCode = Piece(byColor, PieceType.QUEEN).encode()
        for ((df, dr) in bishopDirs) {
            var nf = file + df
            var nr = rank + dr
            while (nf in 0..7 && nr in 0..7) {
                val c = board[(nr shl 3) or nf]
                if (c != 0) {
                    if (c == bishopCode || c == queenCode) return true
                    break
                }
                nf += df
                nr += dr
            }
        }

        val rookCode = Piece(byColor, PieceType.ROOK).encode()
        for ((df, dr) in rookDirs) {
            var nf = file + df
            var nr = rank + dr
            while (nf in 0..7 && nr in 0..7) {
                val c = board[(nr shl 3) or nf]
                if (c != 0) {
                    if (c == rookCode || c == queenCode) return true
                    break
                }
                nf += df
                nr += dr
            }
        }

        return false
    }

    fun isInCheck(pos: Position, color: Color = pos.sideToMove): Boolean {
        val kSq = pos.kingSquare(color) ?: return false
        return isSquareAttacked(pos, kSq, color.opposite())
    }

    fun generateLegalMoves(pos: Position): List<Move> {
        val pseudo = mutableListOf<Move>()
        val us = pos.sideToMove
        val them = us.opposite()
        val board = pos.board

        for (sqIndex in 0..63) {
            val code = board[sqIndex]
            if (code == 0) continue
            val piece = Piece.decode(code) ?: continue
            if (piece.color != us) continue
            val sq = Square(sqIndex)
            when (piece.type) {
                PieceType.PAWN -> genPawnMoves(pos, sq, us, them, pseudo)
                PieceType.KNIGHT -> genStepMoves(board, sq, us, knightOffsets, pseudo)
                PieceType.BISHOP -> genSlideMoves(board, sq, us, bishopDirs, pseudo)
                PieceType.ROOK -> genSlideMoves(board, sq, us, rookDirs, pseudo)
                PieceType.QUEEN -> {
                    genSlideMoves(board, sq, us, bishopDirs, pseudo)
                    genSlideMoves(board, sq, us, rookDirs, pseudo)
                }
                PieceType.KING -> {
                    genStepMoves(board, sq, us, kingOffsets, pseudo)
                    genCastlingMoves(pos, sq, us, them, pseudo)
                }
            }
        }

        val legal = ArrayList<Move>(pseudo.size)
        for (move in pseudo) {
            if (move.isCastle) {
                // Castling legality is checked exhaustively in genCastlingMoves.
                legal.add(move)
            } else {
                val next = applyMoveUnchecked(pos, move)
                val kSq = findKingIndex(next.board, us)
                if (kSq >= 0 && !isSquareAttackedBoard(next.board, kSq, them)) {
                    legal.add(move)
                }
            }
        }
        return legal
    }

    private fun findKingIndex(board: IntArray, color: Color): Int {
        val kingCode = Piece(color, PieceType.KING).encode()
        for (i in 0..63) {
            if (board[i] == kingCode) return i
        }
        return -1
    }

    private fun genPawnMoves(pos: Position, sq: Square, us: Color, them: Color, out: MutableList<Move>) {
        val board = pos.board
        val dir = if (us == Color.WHITE) 1 else -1
        val startRank = if (us == Color.WHITE) 1 else 6
        val promoRank = if (us == Color.WHITE) 7 else 0
        val f = sq.file
        val r = sq.rank
        val nr = r + dir
        if (nr !in 0..7) return

        // Single push
        val forwardIdx = (nr shl 3) or f
        if (board[forwardIdx] == 0) {
            val target = Square(forwardIdx)
            if (nr == promoRank) {
                for (pt in promoTypes) out.add(Move(sq, target, promotion = pt))
            } else {
                out.add(Move(sq, target))
                // Double push
                if (r == startRank) {
                    val doubleIdx = ((r + dir * 2) shl 3) or f
                    if (board[doubleIdx] == 0) {
                        out.add(Move(sq, Square(doubleIdx)))
                    }
                }
            }
        }

        // Captures & En Passant
        for (df in intArrayOf(-1, 1)) {
            val nf = f + df
            if (nf !in 0..7) continue
            val capIdx = (nr shl 3) or nf
            val capPiece = Piece.decode(board[capIdx])
            val target = Square(capIdx)
            if (capPiece != null && capPiece.color == them) {
                if (nr == promoRank) {
                    for (pt in promoTypes) out.add(Move(sq, target, promotion = pt))
                } else {
                    out.add(Move(sq, target))
                }
            } else if (pos.enPassantSquare != null && pos.enPassantSquare.index == capIdx) {
                out.add(Move(sq, target, isEnPassant = true))
            }
        }
    }

    private fun genStepMoves(
        board: IntArray,
        sq: Square,
        us: Color,
        offsets: Array<Pair<Int, Int>>,
        out: MutableList<Move>
    ) {
        val f = sq.file
        val r = sq.rank
        for ((df, dr) in offsets) {
            val nf = f + df
            val nr = r + dr
            if (nf !in 0..7 || nr !in 0..7) continue
            val idx = (nr shl 3) or nf
            val targetPiece = Piece.decode(board[idx])
            if (targetPiece == null || targetPiece.color != us) {
                out.add(Move(sq, Square(idx)))
            }
        }
    }

    private fun genSlideMoves(
        board: IntArray,
        sq: Square,
        us: Color,
        dirs: Array<Pair<Int, Int>>,
        out: MutableList<Move>
    ) {
        val f = sq.file
        val r = sq.rank
        for ((df, dr) in dirs) {
            var nf = f + df
            var nr = r + dr
            while (nf in 0..7 && nr in 0..7) {
                val idx = (nr shl 3) or nf
                val targetPiece = Piece.decode(board[idx])
                if (targetPiece == null) {
                    out.add(Move(sq, Square(idx)))
                } else {
                    if (targetPiece.color != us) out.add(Move(sq, Square(idx)))
                    break
                }
                nf += df
                nr += dr
            }
        }
    }

    private fun genCastlingMoves(pos: Position, kingSq: Square, us: Color, them: Color, out: MutableList<Move>) {
        val backRank = if (us == Color.WHITE) 0 else 7
        if (kingSq.rank != backRank) return
        if (isSquareAttackedBoard(pos.board, kingSq.index, them)) return

        pos.castling.kingsideFile(us)?.let { rookFile ->
            tryAddCastle(pos, kingSq, rookFile, backRank, kingDestFile = 6, rookDestFile = 5, us, them, out)
        }
        pos.castling.queensideFile(us)?.let { rookFile ->
            tryAddCastle(pos, kingSq, rookFile, backRank, kingDestFile = 2, rookDestFile = 3, us, them, out)
        }
    }

    private fun tryAddCastle(
        pos: Position,
        kingSq: Square,
        rookFile: Int,
        backRank: Int,
        kingDestFile: Int,
        rookDestFile: Int,
        us: Color,
        them: Color,
        out: MutableList<Move>
    ) {
        val rookSq = Square.of(rookFile, backRank)
        val rookCode = Piece(us, PieceType.ROOK).encode()
        val kingCode = Piece(us, PieceType.KING).encode()
        if (pos.board[rookSq.index] != rookCode) return

        // All squares crossed by King or Rook (excluding King/Rook start squares) must be empty.
        val minF = minOf(kingSq.file, rookFile, kingDestFile, rookDestFile)
        val maxF = maxOf(kingSq.file, rookFile, kingDestFile, rookDestFile)
        for (f in minF..maxF) {
            if (f == kingSq.file || f == rookFile) continue
            if (pos.board[(backRank shl 3) or f] != 0) return
        }

        // Verify the king doesn't pass through or land on an attacked square (even after moving rook/king!).
        val kMin = min(kingSq.file, kingDestFile)
        val kMax = max(kingSq.file, kingDestFile)
        val boardWithoutRook = pos.board.copyOf()
        boardWithoutRook[kingSq.index] = 0
        boardWithoutRook[rookSq.index] = 0
        for (f in kMin..kMax) {
            val sqIdx = (backRank shl 3) or f
            if (isSquareAttackedBoard(boardWithoutRook, sqIdx, them)) return
        }

        // Final check: ensure resulting board has no check (handles pinned rook along back rank!).
        val finalBoard = boardWithoutRook.copyOf()
        val kingDest = Square.of(kingDestFile, backRank)
        val rookDest = Square.of(rookDestFile, backRank)
        finalBoard[kingDest.index] = kingCode
        finalBoard[rookDest.index] = rookCode
        if (isSquareAttackedBoard(finalBoard, kingDest.index, them)) return

        out.add(Move(kingSq, kingDest, isCastle = true, castleRookFrom = rookSq))
    }

    fun applyMove(pos: Position, move: Move): Position {
        return applyMoveUnchecked(pos, move)
    }

    private fun applyMoveUnchecked(pos: Position, move: Move): Position {
        val board = pos.board.copyOf()
        val us = pos.sideToMove
        val them = us.opposite()
        val movingCode = board[move.from.index]
        val movingPiece = Piece.decode(movingCode)
            ?: throw IllegalArgumentException("No piece on ${move.from.algebraic}")
        val capturedCode = board[move.to.index]

        var nextCastling = pos.castling
        var nextEnPassant: Square? = null
        var nextHalfMove = pos.halfMoveClock + 1

        if (move.isCastle && move.castleRookFrom != null) {
            val backRank = if (us == Color.WHITE) 0 else 7
            val rookFrom = move.castleRookFrom
            val kingDestFile = move.to.file
            val rookDestFile = if (kingDestFile == 6) 5 else 3
            val rookCode = board[rookFrom.index]
            board[move.from.index] = 0
            board[rookFrom.index] = 0
            board[move.to.index] = movingCode
            board[(backRank shl 3) or rookDestFile] = rookCode
            nextCastling = if (us == Color.WHITE) {
                nextCastling.copy(whiteKingsideFile = null, whiteQueensideFile = null)
            } else {
                nextCastling.copy(blackKingsideFile = null, blackQueensideFile = null)
            }
        } else {
            board[move.from.index] = 0
            if (move.isEnPassant) {
                val capRank = if (us == Color.WHITE) move.to.rank - 1 else move.to.rank + 1
                board[(capRank shl 3) or move.to.file] = 0
                nextHalfMove = 0
            } else if (capturedCode != 0) {
                nextHalfMove = 0
            }

            if (movingPiece.type == PieceType.PAWN) {
                nextHalfMove = 0
                val deltaRank = move.to.rank - move.from.rank
                if (deltaRank == 2 || deltaRank == -2) {
                    val epRank = (move.from.rank + move.to.rank) / 2
                    nextEnPassant = Square.of(move.from.file, epRank)
                }
            }

            val placedCode = if (move.promotion != null) Piece(us, move.promotion).encode() else movingCode
            board[move.to.index] = placedCode

            // Update castling rights when king or rook moves or rook is captured.
            if (movingPiece.type == PieceType.KING) {
                nextCastling = if (us == Color.WHITE) {
                    nextCastling.copy(whiteKingsideFile = null, whiteQueensideFile = null)
                } else {
                    nextCastling.copy(blackKingsideFile = null, blackQueensideFile = null)
                }
            } else if (movingPiece.type == PieceType.ROOK) {
                nextCastling = clearRookRight(nextCastling, us, move.from)
            }
            if (capturedCode != 0) {
                val capPiece = Piece.decode(capturedCode)
                if (capPiece?.type == PieceType.ROOK) {
                    nextCastling = clearRookRight(nextCastling, them, move.to)
                }
            }
        }

        val nextFullMove = if (us == Color.BLACK) pos.fullMoveNumber + 1 else pos.fullMoveNumber
        return Position(
            board = board,
            sideToMove = them,
            castling = nextCastling,
            enPassantSquare = nextEnPassant,
            halfMoveClock = nextHalfMove,
            fullMoveNumber = nextFullMove,
            variant = pos.variant
        )
    }

    private fun clearRookRight(rights: CastlingRights, color: Color, sq: Square): CastlingRights {
        val backRank = if (color == Color.WHITE) 0 else 7
        if (sq.rank != backRank) return rights
        return if (color == Color.WHITE) {
            rights.copy(
                whiteKingsideFile = if (rights.whiteKingsideFile == sq.file) null else rights.whiteKingsideFile,
                whiteQueensideFile = if (rights.whiteQueensideFile == sq.file) null else rights.whiteQueensideFile
            )
        } else {
            rights.copy(
                blackKingsideFile = if (rights.blackKingsideFile == sq.file) null else rights.blackKingsideFile,
                blackQueensideFile = if (rights.blackQueensideFile == sq.file) null else rights.blackQueensideFile
            )
        }
    }

    fun gameStatus(pos: Position, hashHistory: List<Long> = emptyList()): GameStatus {
        val legal = generateLegalMoves(pos)
        if (legal.isEmpty()) {
            return if (isInCheck(pos)) GameStatus.CHECKMATE else GameStatus.STALEMATE
        }
        if (pos.halfMoveClock >= 100) return GameStatus.DRAW_FIFTY_MOVE
        if (pos.isInsufficientMaterial()) return GameStatus.DRAW_INSUFFICIENT_MATERIAL
        if (hashHistory.isNotEmpty() && hashHistory.count { it == pos.zobristHash } >= 3) {
            return GameStatus.DRAW_THREEFOLD
        }
        return GameStatus.IN_PROGRESS
    }

    fun toUci(move: Move, variant: Variant = Variant.STANDARD): String {
        val dest = if (variant == Variant.CHESS960 && move.isCastle && move.castleRookFrom != null) {
            move.castleRookFrom
        } else {
            move.to
        }
        val promo = move.promotion?.fenChar?.lowercaseChar()?.toString() ?: ""
        return "${move.from.algebraic}${dest.algebraic}$promo"
    }

    fun fromUci(pos: Position, uci: String): Move? {
        val s = uci.trim()
        if (s.length < 4) return null
        val from = Square.fromAlgebraic(s.substring(0, 2)) ?: return null
        val to = Square.fromAlgebraic(s.substring(2, 4)) ?: return null
        val promo = if (s.length >= 5) PieceType.fromChar(s[4]) else null
        val legal = generateLegalMoves(pos)
        // Exact match on standard UCI destination or Chess960 king-captures-rook destination.
        return legal.firstOrNull {
            it.from == from && it.to == to && it.promotion == promo
        } ?: legal.firstOrNull {
            it.isCastle && it.from == from && it.castleRookFrom == to && promo == null
        }
    }
}
