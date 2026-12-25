package com.chesscoach.core.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        GameEntity::class,
        GamePositionEntity::class,
        GameReviewEntity::class,
        FsrsCardEntity::class,
        LessonProgressEntity::class,
        PuzzleAttemptEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ChessCoachDatabase : RoomDatabase() {
    abstract fun gameDao(): GameDao
    abstract fun gameReviewDao(): GameReviewDao
    abstract fun fsrsDao(): FsrsDao
    abstract fun lessonProgressDao(): LessonProgressDao
    abstract fun puzzleAttemptDao(): PuzzleAttemptDao

    companion object {
        fun build(context: Context): ChessCoachDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                ChessCoachDatabase::class.java,
                "chesscoach.db"
            ).build()
    }
}
