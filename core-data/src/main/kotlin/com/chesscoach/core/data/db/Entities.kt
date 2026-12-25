package com.chesscoach.core.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "games")
data class GameEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val white: String,
    val black: String,
    val result: String,
    val date: String,
    val eco: String?,
    val openingName: String?,
    val variant: String,
    val timeControl: String?,
    val pgn: String,
    val annotatedPgn: String?,
    val whiteAccuracy: Double?,
    val blackAccuracy: Double?,
    val whiteEstElo: Int?,
    val blackEstElo: Int?,
    val source: String,
    val createdAt: Long
)

@Entity(
    tableName = "game_positions",
    primaryKeys = ["gameId", "ply"],
    foreignKeys = [
        ForeignKey(
            entity = GameEntity::class,
            parentColumns = ["id"],
            childColumns = ["gameId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["positionHash"])]
)
data class GamePositionEntity(
    val gameId: Long,
    val ply: Int,
    val positionHash: Long,
    val normalizedFen: String,
    val whiteMove: Boolean
)

@Entity(
    tableName = "game_reviews",
    foreignKeys = [
        ForeignKey(
            entity = GameEntity::class,
            parentColumns = ["id"],
            childColumns = ["gameId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class GameReviewEntity(
    @PrimaryKey val gameId: Long,
    val depth: Int,
    val completedPlies: Int,
    val totalPlies: Int,
    val reportJson: String,
    val updatedAt: Long
)

@Entity(tableName = "fsrs_cards")
data class FsrsCardEntity(
    @PrimaryKey val cardId: String,
    val sourceType: String, // OPENING_GUIDE, OPENING_TRAP, GAME_MISTAKE, PUZZLE_MISS
    val sourceRefId: String,
    val fen: String,
    val expectedMovesUci: String, // comma-separated UCI sequence
    val titleVi: String,
    val titleEn: String,
    val explanationVi: String,
    val explanationEn: String,
    val stability: Double,
    val difficulty: Double,
    val reps: Int,
    val lapses: Int,
    val state: String, // NEW, LEARNING, REVIEW, RELEARNING
    val dueEpochDay: Long,
    val lastReviewEpochDay: Long
)

@Entity(tableName = "lesson_progress")
data class LessonProgressEntity(
    @PrimaryKey val lessonId: String,
    val completedExercises: Int,
    val totalExercises: Int,
    val completedAt: Long?
)

@Entity(tableName = "puzzle_attempts", indices = [Index(value = ["puzzleId"])])
data class PuzzleAttemptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val puzzleId: String,
    val rating: Int,
    val solved: Boolean,
    val usedHint: Boolean,
    val timestamp: Long
)
