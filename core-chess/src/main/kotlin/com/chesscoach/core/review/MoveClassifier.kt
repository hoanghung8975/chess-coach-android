package com.chesscoach.core.review

import com.chesscoach.core.chess.Color
import com.chesscoach.core.chess.Move
import com.chesscoach.core.chess.MoveGenerator
import com.chesscoach.core.chess.PieceType
import com.chesscoach.core.chess.Position
import com.chesscoach.core.chess.SanCodec
import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

@Serializable
enum class MoveQuality(val symbol: String, val nag: Int?) {
    BOOK("Book", null),
    BRILLIANT("!!", 3),
    GREAT("!", 1),
    BEST("★", null),
    EXCELLENT("✓", null),
    GOOD("○", null),
    INACCURACY("?!", 6),
    MISTAKE("?", 2),
    MISS("⊘", 2),
    BLUNDER("??", 4)
}

@Serializable
enum class GamePhase {
    OPENING,
    MIDDLEGAME,
    ENDGAME
}

data class PlyEvalInput(
    val ply: Int,
    val positionBefore: Position,
    val playedMove: Move,
    val positionAfter: Position,
    val evalBeforeBestCp: Int?,
    val evalBeforeBestMate: Int?,
    val evalBeforeSecondBestCp: Int?,
    val evalBeforeSecondBestMate: Int?,
    val bestMoveUci: String,
    val bestPvUci: List<String>,
    val evalAfterCp: Int?,
    val evalAfterMate: Int?,
    val refutationPvUci: List<String>,
    val isBookMove: Boolean
)

@Serializable
data class MoveEvaluation(
    val ply: Int,
    val san: String,
    val playedMoveUci: String,
    val bestMoveUci: String,
    val quality: MoveQuality,
    val winPctBefore: Double,
    val winPctAfter: Double,
    val winPctDrop: Double,
    val evalAfterCp: Int?,
    val evalAfterMate: Int?,
    val phase: GamePhase,
    val refutationPvUci: List<String>,
    val bestPvUci: List<String>,
    val isWhiteMove: Boolean = true,
    val missedMate: Int? = null,
    val walkedIntoMate: Int? = null,
    val winPctWhiteAfter: Double = 50.0,
    val fenBefore: String = "",
    val coachTitleVi: String = "",
    val coachTitleEn: String = "",
    val coachExplanationVi: String = "",
    val coachExplanationEn: String = ""
)

@Serializable
data class PhaseStats(
    val phase: GamePhase,
    val whiteAccuracy: Double,
    val blackAccuracy: Double,
    val moveCount: Int
)

@Serializable
data class KeyMoment(
    val ply: Int,
    val quality: MoveQuality,
    val titleVi: String,
    val titleEn: String,
    val explanationVi: String,
    val explanationEn: String,
    val bestMoveSan: String,
    val refutationSanLine: String,
    val winPctSwing: Double,
    val fenBefore: String = ""
)

@Serializable
data class GameReviewReport(
    val whiteAccuracy: Double,
    val blackAccuracy: Double,
    val whiteEstElo: Int,
    val blackEstElo: Int,
    val phaseStats: List<PhaseStats>,
    val evaluations: List<MoveEvaluation>,
    val keyMoments: List<KeyMoment>,
    val qualityCountsWhite: Map<String, Int>,
    val qualityCountsBlack: Map<String, Int>
)

object MoveClassifier {

    /** Converts centipawns or forced mate (from the side-to-evaluate perspective) into Win% [0..100]. */
    fun winPercent(cp: Int?, mate: Int?): Double {
        if (mate != null) {
            return when {
                mate > 0 -> 100.0
                mate < 0 -> 0.0
                else -> 50.0
            }
        }
        val clamped = (cp ?: 0).coerceIn(-1500, 1500).toDouble()
        return (50.0 + 50.0 * (2.0 / (1.0 + exp(-0.00368208 * clamped)) - 1.0)).coerceIn(0.0, 100.0)
    }

    fun moveAccuracy(winPctDrop: Double): Double {
        val drop = winPctDrop.coerceAtLeast(0.0)
        return (103.1668 * exp(-0.04354 * drop) - 3.1669).coerceIn(0.0, 100.0)
    }

    fun detectPhase(pos: Position, ply: Int): GamePhase {
        val nonPawnTotal = pos.nonPawnMaterialCount(Color.WHITE) + pos.nonPawnMaterialCount(Color.BLACK)
        if (nonPawnTotal <= 26) return GamePhase.ENDGAME
        if (ply <= 20) return GamePhase.OPENING
        return GamePhase.MIDDLEGAME
    }

    fun classifyPly(input: PlyEvalInput): MoveEvaluation {
        val us = input.positionBefore.sideToMove
        val playedUci = MoveGenerator.toUci(input.playedMove, input.positionBefore.variant)
        val san = SanCodec.toSan(input.positionBefore, input.playedMove)
        val phase = detectPhase(input.positionBefore, input.ply)

        val wpBest = winPercent(input.evalBeforeBestCp, input.evalBeforeBestMate)
        val wpSecond = if (input.evalBeforeSecondBestCp != null || input.evalBeforeSecondBestMate != null) {
            winPercent(input.evalBeforeSecondBestCp, input.evalBeforeSecondBestMate)
        } else {
            wpBest
        }
        val wpAfter = winPercent(input.evalAfterCp, input.evalAfterMate)
        val drop = (wpBest - wpAfter).coerceAtLeast(0.0)
        val gapToSecond = (wpBest - wpSecond).coerceAtLeast(0.0)
        val playedTopMove = playedUci == input.bestMoveUci
        val isSacrifice = isMaterialSacrifice(input.positionBefore, input.playedMove, input.positionAfter)
        val wpWhiteAfter = if (us == Color.WHITE) wpAfter else (100.0 - wpAfter)

        val missedMate = if (input.evalBeforeBestMate != null && input.evalBeforeBestMate > 0 &&
            (input.evalAfterMate == null || input.evalAfterMate <= 0)
        ) input.evalBeforeBestMate else null

        val walkedIntoMate = if (input.evalAfterMate != null && input.evalAfterMate < 0 &&
            (input.evalBeforeBestMate == null || input.evalBeforeBestMate >= 0)
        ) abs(input.evalAfterMate) else null

        val quality = when {
            input.isBookMove && drop <= 4.0 -> MoveQuality.BOOK
            isSacrifice && (playedTopMove || drop <= 2.5) && wpAfter >= 55.0 && gapToSecond >= 12.0 ->
                MoveQuality.BRILLIANT
            (playedTopMove || drop <= 1.0) && gapToSecond >= 18.0 && wpAfter >= 50.0 ->
                MoveQuality.GREAT
            playedTopMove || drop <= 0.5 -> MoveQuality.BEST
            drop <= 2.0 -> MoveQuality.EXCELLENT
            drop <= 5.0 -> MoveQuality.GOOD
            drop <= 10.0 -> MoveQuality.INACCURACY
            missedMate != null || (wpBest >= 80.0 && wpAfter in 45.0..65.0 && drop >= 15.0) ->
                MoveQuality.MISS
            walkedIntoMate != null || drop > 20.0 -> MoveQuality.BLUNDER
            else -> MoveQuality.MISTAKE
        }

        val partial = MoveEvaluation(
            ply = input.ply,
            san = san,
            playedMoveUci = playedUci,
            bestMoveUci = input.bestMoveUci,
            quality = quality,
            winPctBefore = wpBest,
            winPctAfter = wpAfter,
            winPctDrop = drop,
            evalAfterCp = input.evalAfterCp,
            evalAfterMate = input.evalAfterMate,
            phase = phase,
            refutationPvUci = input.refutationPvUci,
            bestPvUci = input.bestPvUci,
            isWhiteMove = us == Color.WHITE,
            missedMate = missedMate,
            walkedIntoMate = walkedIntoMate,
            winPctWhiteAfter = wpWhiteAfter,
            fenBefore = com.chesscoach.core.chess.FenCodec.toFen(input.positionBefore)
        )

        val commentary = CoachNarrator.explain(input.positionBefore, input.playedMove, input.positionAfter, partial)
        return partial.copy(
            coachTitleVi = commentary.titleVi,
            coachTitleEn = commentary.titleEn,
            coachExplanationVi = commentary.explanationVi,
            coachExplanationEn = commentary.explanationEn
        )
    }

    private fun isMaterialSacrifice(before: Position, move: Move, after: Position): Boolean {
        val mover = before.pieceAt(move.from) ?: return false
        if (mover.type == PieceType.PAWN || mover.type == PieceType.KING) return false
        val captured = before.pieceAt(move.to)?.type?.value ?: 0
        if (mover.type.value <= captured) return false
        // True if destination is attacked by opponent and either undefended or attacked by a cheaper piece
        return MoveGenerator.isSquareAttacked(after, move.to, mover.color.opposite())
    }

    fun estimateElo(accuracy: Double, avgDrop: Double): Int {
        val raw = 400.0 + (accuracy / 100.0) * 2150.0 - (avgDrop * 12.0)
        return raw.roundToInt().coerceIn(400, 2800)
    }

    fun buildReport(inputs: List<PlyEvalInput>): GameReviewReport {
        val evaluations = inputs.map { classifyPly(it) }
        val whiteEvals = evaluations.filter { it.isWhiteMove }
        val blackEvals = evaluations.filter { !it.isWhiteMove }

        val whiteAcc = if (whiteEvals.isEmpty()) 100.0 else whiteEvals.map { moveAccuracy(it.winPctDrop) }.average()
        val blackAcc = if (blackEvals.isEmpty()) 100.0 else blackEvals.map { moveAccuracy(it.winPctDrop) }.average()
        val whiteDrop = if (whiteEvals.isEmpty()) 0.0 else whiteEvals.map { it.winPctDrop }.average()
        val blackDrop = if (blackEvals.isEmpty()) 0.0 else blackEvals.map { it.winPctDrop }.average()

        val phaseStats = GamePhase.entries.map { phase ->
            val pAll = evaluations.filter { it.phase == phase }
            val pW = pAll.filter { it.isWhiteMove }
            val pB = pAll.filter { !it.isWhiteMove }
            PhaseStats(
                phase = phase,
                whiteAccuracy = if (pW.isEmpty()) 0.0 else pW.map { moveAccuracy(it.winPctDrop) }.average(),
                blackAccuracy = if (pB.isEmpty()) 0.0 else pB.map { moveAccuracy(it.winPctDrop) }.average(),
                moveCount = pAll.size
            )
        }

        val keyMoments = evaluations
            .filter {
                it.quality in setOf(
                    MoveQuality.BRILLIANT,
                    MoveQuality.GREAT,
                    MoveQuality.BLUNDER,
                    MoveQuality.MISS,
                    MoveQuality.MISTAKE
                )
            }
            .sortedByDescending {
                when (it.quality) {
                    MoveQuality.BRILLIANT -> 25.0 + it.winPctDrop
                    MoveQuality.GREAT -> 18.0 + it.winPctDrop
                    else -> it.winPctDrop
                }
            }
            .take(8)
            .sortedBy { it.ply }
            .map { ev ->
                val beforePos = runCatching { com.chesscoach.core.chess.FenCodec.parse(ev.fenBefore) }.getOrNull()
                val bestSan = beforePos?.let { p ->
                    MoveGenerator.fromUci(p, ev.bestMoveUci)?.let { SanCodec.toSan(p, it) }
                } ?: ev.bestMoveUci
                val refSan = buildSanLine(ev.fenBefore, ev.playedMoveUci, ev.refutationPvUci, 4)
                KeyMoment(
                    ply = ev.ply,
                    quality = ev.quality,
                    titleVi = ev.coachTitleVi,
                    titleEn = ev.coachTitleEn,
                    explanationVi = ev.coachExplanationVi,
                    explanationEn = ev.coachExplanationEn,
                    bestMoveSan = bestSan,
                    refutationSanLine = refSan,
                    winPctSwing = ev.winPctDrop,
                    fenBefore = ev.fenBefore
                )
            }

        val qWhite = MoveQuality.entries.associate { q ->
            q.name to whiteEvals.count { it.quality == q }
        }
        val qBlack = MoveQuality.entries.associate { q ->
            q.name to blackEvals.count { it.quality == q }
        }

        return GameReviewReport(
            whiteAccuracy = whiteAcc.coerceIn(0.0, 100.0),
            blackAccuracy = blackAcc.coerceIn(0.0, 100.0),
            whiteEstElo = estimateElo(whiteAcc, whiteDrop),
            blackEstElo = estimateElo(blackAcc, blackDrop),
            phaseStats = phaseStats,
            evaluations = evaluations,
            keyMoments = keyMoments,
            qualityCountsWhite = qWhite,
            qualityCountsBlack = qBlack
        )
    }

    private fun buildSanLine(fenBefore: String, playedUci: String, refUci: List<String>, maxPlies: Int): String {
        val start = runCatching { com.chesscoach.core.chess.FenCodec.parse(fenBefore) }.getOrNull() ?: return ""
        val first = MoveGenerator.fromUci(start, playedUci) ?: return ""
        var cur = MoveGenerator.applyMove(start, first)
        val sans = mutableListOf<String>()
        for (u in refUci.take(maxPlies)) {
            val m = MoveGenerator.fromUci(cur, u) ?: break
            sans.add(SanCodec.toSan(cur, m))
            cur = MoveGenerator.applyMove(cur, m)
        }
        return sans.joinToString(" ")
    }
}
