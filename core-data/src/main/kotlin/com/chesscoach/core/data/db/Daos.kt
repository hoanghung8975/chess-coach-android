package com.chesscoach.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class GamePositionMatch(
    val id: Long,
    val white: String,
    val black: String,
    val result: String,
    val date: String,
    val eco: String?,
    val openingName: String?,
    val variant: String,
    val matchedPly: Int
)

data class OpeningStatsRow(
    val whiteWins: Int,
    val draws: Int,
    val blackWins: Int,
    val total: Int
)

@Dao
interface GameDao {
    @Query("SELECT * FROM games ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE white LIKE '%' || :q || '%' OR black LIKE '%' || :q || '%' OR IFNULL(eco, '') LIKE '%' || :q || '%' OR IFNULL(openingName, '') LIKE '%' || :q || '%' ORDER BY createdAt DESC")
    fun search(q: String): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE id = :id")
    suspend fun getById(id: Long): GameEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(game: GameEntity): Long

    @Update
    suspend fun update(game: GameEntity)

    @Query("DELETE FROM games WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPositions(positions: List<GamePositionEntity>)

    @Query(
        """
        SELECT g.id, g.white, g.black, g.result, g.date, g.eco, g.openingName, g.variant, p.ply AS matchedPly
        FROM games g
        INNER JOIN game_positions p ON g.id = p.gameId
        WHERE p.positionHash = :hash AND p.normalizedFen = :normalizedFen
        GROUP BY g.id
        ORDER BY g.createdAt DESC
        """
    )
    suspend fun findGamesByPositionHash(hash: Long, normalizedFen: String): List<GamePositionMatch>

    @Query(
        """
        SELECT
            SUM(CASE WHEN g.result = '1-0' THEN 1 ELSE 0 END) AS whiteWins,
            SUM(CASE WHEN g.result = '1/2-1/2' THEN 1 ELSE 0 END) AS draws,
            SUM(CASE WHEN g.result = '0-1' THEN 1 ELSE 0 END) AS blackWins,
            COUNT(DISTINCT g.id) AS total
        FROM games g
        INNER JOIN game_positions p ON g.id = p.gameId
        WHERE p.positionHash = :hash AND p.normalizedFen = :normalizedFen
        """
    )
    suspend fun getOpeningStatsForPosition(hash: Long, normalizedFen: String): OpeningStatsRow?

    @Query("UPDATE games SET whiteAccuracy = :wAcc, blackAccuracy = :bAcc, whiteEstElo = :wElo, blackEstElo = :bElo, annotatedPgn = :annotatedPgn WHERE id = :id")
    suspend fun updateReviewSummary(
        id: Long,
        wAcc: Double,
        bAcc: Double,
        wElo: Int,
        bElo: Int,
        annotatedPgn: String
    )
}

@Dao
interface GameReviewDao {
    @Query("SELECT * FROM game_reviews WHERE gameId = :gameId")
    suspend fun getByGameId(gameId: Long): GameReviewEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(review: GameReviewEntity)
}

@Dao
interface FsrsDao {
    @Query("SELECT * FROM fsrs_cards ORDER BY dueEpochDay ASC, cardId ASC")
    fun observeAll(): Flow<List<FsrsCardEntity>>

    @Query("SELECT * FROM fsrs_cards WHERE dueEpochDay <= :todayEpochDay ORDER BY dueEpochDay ASC, reps ASC")
    fun observeDueCards(todayEpochDay: Long): Flow<List<FsrsCardEntity>>

    @Query("SELECT * FROM fsrs_cards WHERE dueEpochDay <= :todayEpochDay ORDER BY dueEpochDay ASC, reps ASC")
    suspend fun getDueCards(todayEpochDay: Long): List<FsrsCardEntity>

    @Query("SELECT COUNT(*) FROM fsrs_cards WHERE dueEpochDay <= :todayEpochDay")
    fun observeDueCount(todayEpochDay: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM fsrs_cards WHERE stability >= 14.0")
    fun observeMasteredCount(): Flow<Int>

    @Query("SELECT * FROM fsrs_cards WHERE cardId = :cardId")
    suspend fun getById(cardId: String): FsrsCardEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(card: FsrsCardEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIfAbsent(cards: List<FsrsCardEntity>)

    @Query("DELETE FROM fsrs_cards WHERE cardId = :cardId")
    suspend fun deleteById(cardId: String)
}

@Dao
interface LessonProgressDao {
    @Query("SELECT * FROM lesson_progress")
    fun observeAll(): Flow<List<LessonProgressEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(progress: LessonProgressEntity)
}

@Dao
interface PuzzleAttemptDao {
    @Insert
    suspend fun insert(attempt: PuzzleAttemptEntity)

    @Query("SELECT puzzleId FROM puzzle_attempts WHERE solved = 1")
    suspend fun getSolvedPuzzleIds(): List<String>

    @Query("SELECT COUNT(*) FROM puzzle_attempts WHERE solved = 1")
    fun observeSolvedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM puzzle_attempts")
    fun observeTotalCount(): Flow<Int>
}
