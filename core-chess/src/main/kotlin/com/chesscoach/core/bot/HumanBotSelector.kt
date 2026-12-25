package com.chesscoach.core.bot

import com.chesscoach.core.chess.MoveGenerator
import com.chesscoach.core.chess.PieceType
import com.chesscoach.core.chess.Position
import kotlin.math.exp
import kotlin.random.Random

enum class BotStyle {
    ATTACKING,
    DEFENSIVE,
    NATURAL,
    POSITIONAL
}

data class BotProfile(
    val elo: Int,
    val style: BotStyle
)

data class CandidateLine(
    val moveUci: String,
    val evalCp: Int?,
    val evalMate: Int?,
    val pv: List<String> = emptyList()
)

object HumanBotSelector {

    fun selectMove(
        pos: Position,
        candidates: List<CandidateLine>,
        profile: BotProfile,
        rng: Random = Random.Default
    ): String {
        if (candidates.isEmpty()) {
            return MoveGenerator.generateLegalMoves(pos).firstOrNull()?.let {
                MoveGenerator.toUci(it, pos.variant)
            } ?: error("No legal moves available")
        }
        if (candidates.size == 1 || profile.elo >= 2900) {
            return candidates.first().moveUci
        }

        // Convert Elo [400..2800] to softmax temperature (higher temperature = more human variance).
        val eloClamped = profile.elo.coerceIn(400, 2800).toDouble()
        val temperature = when {
            eloClamped >= 2700 -> 2.5
            eloClamped >= 2400 -> 10.0
            eloClamped >= 2000 -> 28.0
            eloClamped >= 1600 -> 55.0
            eloClamped >= 1200 -> 100.0
            else -> 180.0
        }

        // Style bonus weight shrinks as Elo approaches grandmaster strength.
        val styleScale = ((2800.0 - eloClamped) / 1800.0).coerceIn(0.05, 1.0)
        val bestScore = effectiveCp(candidates.first())

        val scores = candidates.map { line ->
            val cp = effectiveCp(line)
            val bonus = styleBonusCp(pos, line, profile.style) * styleScale
            (cp - bestScore) + bonus
        }
        val maxAdjusted = scores.maxOrNull() ?: 0.0
        val weights = scores.map { s -> exp(((s - maxAdjusted) / temperature).coerceIn(-40.0, 0.0)) }
        val sum = weights.sum()
        if (sum <= 0.0 || !sum.isFinite()) return candidates.first().moveUci

        var r = rng.nextDouble() * sum
        for (i in candidates.indices) {
            r -= weights[i]
            if (r <= 0.0) return candidates[i].moveUci
        }
        return candidates.first().moveUci
    }

    private fun effectiveCp(line: CandidateLine): Double {
        if (line.evalMate != null) {
            return if (line.evalMate > 0) 2000.0 - line.evalMate * 50.0 else -2000.0 - line.evalMate * 50.0
        }
        return (line.evalCp ?: 0).coerceIn(-1500, 1500).toDouble()
    }

    private fun styleBonusCp(pos: Position, line: CandidateLine, style: BotStyle): Double {
        val move = MoveGenerator.fromUci(pos, line.moveUci) ?: return 0.0
        val mover = pos.pieceAt(move.from) ?: return 0.0
        val isCapture = pos.pieceAt(move.to) != null || move.isEnPassant
        val after = MoveGenerator.applyMove(pos, move)
        val givesCheck = MoveGenerator.isInCheck(after)
        val advancesForward = (pos.sideToMove == com.chesscoach.core.chess.Color.WHITE && move.to.rank > move.from.rank) ||
            (pos.sideToMove == com.chesscoach.core.chess.Color.BLACK && move.to.rank < move.from.rank)
        val isCenter = move.to.file in 2..5 && move.to.rank in 2..5

        return when (style) {
            BotStyle.ATTACKING -> {
                var b = 0.0
                if (givesCheck) b += 110.0
                if (isCapture) b += 75.0
                if (advancesForward && mover.type != PieceType.KING) b += 25.0
                b
            }
            BotStyle.DEFENSIVE -> {
                var b = 0.0
                if (move.isCastle) b += 95.0
                if (!givesCheck && !isCapture) b += 45.0
                if (mover.type == PieceType.PAWN && (move.from.file in 0..2 || move.from.file in 5..7) && !isCapture) {
                    b += 20.0
                }
                if (givesCheck) b -= 40.0
                if (isCapture) b -= 25.0
                b
            }
            BotStyle.POSITIONAL -> {
                var b = 0.0
                if (isCenter) b += 45.0
                if (!isCapture && !givesCheck && mover.type in setOf(PieceType.KNIGHT, PieceType.BISHOP)) b += 40.0
                if (move.isCastle) b += 55.0
                b
            }
            BotStyle.NATURAL -> {
                if (isCenter) 12.0 else 0.0
            }
        }
    }
}
