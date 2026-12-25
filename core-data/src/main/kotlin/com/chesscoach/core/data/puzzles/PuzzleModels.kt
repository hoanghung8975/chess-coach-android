package com.chesscoach.core.data.puzzles

/**
 * Bit positions MUST match scripts/build_puzzles_db.py MOTIFS exactly.
 */
enum class PuzzleMotif(
    val key: String,
    val bit: Int,
    val labelVi: String,
    val labelEn: String
) {
    FORK("fork", 1 shl 0, "Chĩa đôi", "Fork"),
    PIN("pin", 1 shl 1, "Ghim", "Pin"),
    SKEWER("skewer", 1 shl 2, "Xiên", "Skewer"),
    DISCOVERED_ATTACK("discoveredAttack", 1 shl 3, "Tấn công mở", "Discovered Attack"),
    MATE_IN_1("mateIn1", 1 shl 4, "Chiếu hết 1 nước", "Mate in 1"),
    MATE_IN_2("mateIn2", 1 shl 5, "Chiếu hết 2 nước", "Mate in 2"),
    MATE_IN_3("mateIn3", 1 shl 6, "Chiếu hết 3 nước", "Mate in 3"),
    MATE("mate", 1 shl 7, "Chiếu hết", "Checkmate"),
    BACK_RANK("backRankMate", 1 shl 8, "Hàng cuối", "Back-Rank Mate"),
    SACRIFICE("sacrifice", 1 shl 9, "Thí quân", "Sacrifice"),
    DEFLECTION("deflection", 1 shl 10, "Đánh lạc hướng", "Deflection"),
    TRAPPED_PIECE("trappedPiece", 1 shl 11, "Bẫy quân", "Trapped Piece"),
    ENDGAME("endgame", 1 shl 12, "Tàn cuộc", "Endgame"),
    OPENING("opening", 1 shl 13, "Khai cuộc", "Opening"),
    MIDDLEGAME("middlegame", 1 shl 14, "Trung cuộc", "Middlegame"),
    HANGING_PIECE("hangingPiece", 1 shl 18, "Quân treo", "Hanging Piece"),
    PROMOTION("promotion", 1 shl 21, "Phong cấp", "Promotion"),
    SMOTHERED_MATE("smotheredMate", 1 shl 23, "Thắt cổ", "Smothered Mate");

    companion object {
        fun maskFor(motifs: Set<PuzzleMotif>): Int {
            var mask = 0
            for (m in motifs) mask = mask or m.bit
            return mask
        }

        fun byKey(key: String): PuzzleMotif? = entries.firstOrNull { it.key == key }
    }
}

data class Puzzle(
    val id: String,
    val fen: String,
    val movesUci: List<String>,
    val rating: Int,
    val themes: List<String>,
    val themeMask: Int
)

data class PuzzleFilter(
    val minRating: Int = 800,
    val maxRating: Int = 3200,
    val motifs: Set<PuzzleMotif> = emptySet()
)
