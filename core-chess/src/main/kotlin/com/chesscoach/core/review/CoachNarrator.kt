package com.chesscoach.core.review

import com.chesscoach.core.chess.Move
import com.chesscoach.core.chess.MoveGenerator
import com.chesscoach.core.chess.PieceType
import com.chesscoach.core.chess.Position
import com.chesscoach.core.chess.SanCodec

data class CoachCommentary(
    val titleVi: String,
    val titleEn: String,
    val explanationVi: String,
    val explanationEn: String
)

/**
 * Offline deterministic bilingual (VI/EN) chess coach explainer.
 * Inspects tactical & positional deltas between the played move, best move, and refutation PV.
 */
object CoachNarrator {

    fun explain(
        posBefore: Position,
        playedMove: Move,
        posAfter: Position,
        eval: MoveEvaluation
    ): CoachCommentary {
        val bestSan = MoveGenerator.fromUci(posBefore, eval.bestMoveUci)
            ?.let { SanCodec.toSan(posBefore, it) }
            ?: eval.bestMoveUci

        val firstRefMove = eval.refutationPvUci.firstOrNull()?.let { MoveGenerator.fromUci(posAfter, it) }
        val firstRefSan = firstRefMove?.let { SanCodec.toSan(posAfter, it) }

        val movedPiece = posBefore.pieceAt(playedMove.from)?.type
        val capturedByRef = firstRefMove?.let { posAfter.pieceAt(it.to)?.type }

        return when (eval.quality) {
            MoveQuality.BOOK -> CoachCommentary(
                titleVi = "Nước lý thuyết (${eval.san})",
                titleEn = "Book Move (${eval.san})",
                explanationVi = "Nước đi theo lý thuyết khai cuộc phổ biến, giúp kiểm soát trung tâm và phát triển quân hợp lý.",
                explanationEn = "A standard opening theory move that develops pieces harmoniously and contests the center."
            )
            MoveQuality.BRILLIANT -> CoachCommentary(
                titleVi = "Nước đi Tuyệt vời (${eval.san}!!)",
                titleEn = "Brilliant Move (${eval.san}!!)",
                explanationVi = "Thí quân chiến thuật rất táo bạo! Bạn chấp nhận mạo hiểm vật chất để giành ưu thế quyết định.",
                explanationEn = "A bold tactical sacrifice! You offer material to secure a decisive advantage."
            )
            MoveQuality.GREAT -> CoachCommentary(
                titleVi = "Nước đi Hay (${eval.san}!)",
                titleEn = "Great Move (${eval.san}!)",
                explanationVi = "Nước đi duy nhất giữ vững ưu thế — các phương án khác đều khiến thế cờ xấu đi rõ rệt.",
                explanationEn = "The only strong move keeping your advantage — alternatives lose significant ground."
            )
            MoveQuality.BEST -> CoachCommentary(
                titleVi = "Nước Tốt nhất (${eval.san})",
                titleEn = "Best Move (${eval.san})",
                explanationVi = "Bạn đã tìm ra lựa chọn chính xác nhất theo đánh giá của Stockfish 19.",
                explanationEn = "You found Stockfish 19's top choice in this position."
            )
            MoveQuality.EXCELLENT, MoveQuality.GOOD -> CoachCommentary(
                titleVi = if (eval.quality == MoveQuality.EXCELLENT) "Nước Xuất sắc" else "Nước Tốt",
                titleEn = if (eval.quality == MoveQuality.EXCELLENT) "Excellent Move" else "Good Move",
                explanationVi = "Nước đi chắc chắn. Phương án mạnh nhất của engine là $bestSan.",
                explanationEn = "A solid move. The engine's slight preference was $bestSan."
            )
            MoveQuality.MISS -> {
                if (eval.missedMate != null) {
                    CoachCommentary(
                        titleVi = "Bỏ lỡ chiếu hết!",
                        titleEn = "Missed Checkmate!",
                        explanationVi = "Bạn đã bỏ lỡ đường chiếu hết trong ${eval.missedMate} nước bằng $bestSan.",
                        explanationEn = "You missed a forced checkmate in ${eval.missedMate} starting with $bestSan."
                    )
                } else {
                    CoachCommentary(
                        titleVi = "Bỏ lỡ cơ hội thắng lớn",
                        titleEn = "Missed Big Chance",
                        explanationVi = "Thay vì ${eval.san}, nước $bestSan mang lại ưu thế áp đảo.",
                        explanationEn = "Instead of ${eval.san}, $bestSan would have given you a winning advantage."
                    )
                }
            }
            MoveQuality.INACCURACY -> CoachCommentary(
                titleVi = "Không chính xác (${eval.san}?!)",
                titleEn = "Inaccuracy (${eval.san}?!)",
                explanationVi = buildBlunderBodyVi(eval.san, bestSan, firstRefSan, movedPiece, capturedByRef, severe = false),
                explanationEn = buildBlunderBodyEn(eval.san, bestSan, firstRefSan, movedPiece, capturedByRef, severe = false)
            )
            MoveQuality.MISTAKE -> CoachCommentary(
                titleVi = "Sai lầm (${eval.san}?)",
                titleEn = "Mistake (${eval.san}?)",
                explanationVi = buildBlunderBodyVi(eval.san, bestSan, firstRefSan, movedPiece, capturedByRef, severe = true),
                explanationEn = buildBlunderBodyEn(eval.san, bestSan, firstRefSan, movedPiece, capturedByRef, severe = true)
            )
            MoveQuality.BLUNDER -> {
                if (eval.walkedIntoMate != null) {
                    CoachCommentary(
                        titleVi = "Sai lầm nghiêm trọng — dính chiếu hết!",
                        titleEn = "Blunder — Forced Mate Allowed!",
                        explanationVi = "${eval.san} cho phép đối thủ chiếu hết bắt buộc trong ${eval.walkedIntoMate} nước. Nên đi $bestSan để phòng thủ.",
                        explanationEn = "${eval.san} allows a forced mate in ${eval.walkedIntoMate}. Play $bestSan instead to defend."
                    )
                } else if (eval.missedMate != null) {
                    CoachCommentary(
                        titleVi = "Sai lầm nghiêm trọng — bỏ lỡ chiếu hết!",
                        titleEn = "Blunder — Missed Mate!",
                        explanationVi = "Bạn bỏ lỡ chiếu hết trong ${eval.missedMate} nước với $bestSan và đánh mất lợi thế.",
                        explanationEn = "You missed a mate in ${eval.missedMate} with $bestSan and gave away the win."
                    )
                } else {
                    CoachCommentary(
                        titleVi = "Sai lầm nghiêm trọng (${eval.san}??)",
                        titleEn = "Blunder (${eval.san}??)",
                        explanationVi = buildBlunderBodyVi(eval.san, bestSan, firstRefSan, movedPiece, capturedByRef, severe = true),
                        explanationEn = buildBlunderBodyEn(eval.san, bestSan, firstRefSan, movedPiece, capturedByRef, severe = true)
                    )
                }
            }
        }
    }

    private fun buildBlunderBodyVi(
        playedSan: String,
        bestSan: String,
        refSan: String?,
        movedPiece: PieceType?,
        capturedByRef: PieceType?,
        severe: Boolean
    ): String {
        val dropText = if (capturedByRef != null && refSan != null) {
            "Sau $playedSan, đối thủ có thể chơi $refSan và bắt ${pieceVi(capturedByRef)} của bạn."
        } else if (refSan != null) {
            "Sau $playedSan, đối thủ phản công mạnh bằng $refSan."
        } else if (movedPiece == PieceType.KING && severe) {
            "$playedSan làm suy yếu nghiêm trọng an toàn của Vua."
        } else {
            "$playedSan làm đánh mất lợi thế đáng kể trong thế cờ này."
        }
        return "$dropText Phương án tốt hơn là $bestSan."
    }

    private fun buildBlunderBodyEn(
        playedSan: String,
        bestSan: String,
        refSan: String?,
        movedPiece: PieceType?,
        capturedByRef: PieceType?,
        severe: Boolean
    ): String {
        val dropText = if (capturedByRef != null && refSan != null) {
            "After $playedSan, your opponent can play $refSan winning your ${pieceEn(capturedByRef)}."
        } else if (refSan != null) {
            "After $playedSan, your opponent hits back strongly with $refSan."
        } else if (movedPiece == PieceType.KING && severe) {
            "$playedSan seriously compromises your King safety."
        } else {
            "$playedSan gives up a significant amount of advantage."
        }
        return "$dropText Better was $bestSan."
    }

    private fun pieceVi(t: PieceType): String = when (t) {
        PieceType.PAWN -> "Tốt"
        PieceType.KNIGHT -> "Mã"
        PieceType.BISHOP -> "Tượng"
        PieceType.ROOK -> "Xe"
        PieceType.QUEEN -> "Hậu"
        PieceType.KING -> "Vua"
    }

    private fun pieceEn(t: PieceType): String = when (t) {
        PieceType.PAWN -> "Pawn"
        PieceType.KNIGHT -> "Knight"
        PieceType.BISHOP -> "Bishop"
        PieceType.ROOK -> "Rook"
        PieceType.QUEEN -> "Queen"
        PieceType.KING -> "King"
    }
}
