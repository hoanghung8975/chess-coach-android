package com.chesscoach.core.data.puzzles

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.pow
import kotlin.math.roundToInt

class PuzzlesRepository(private val context: Context) {
    private val dbMutex = Mutex()
    private var db: SQLiteDatabase? = null

    suspend fun ensureReady(): SQLiteDatabase = dbMutex.withLock {
        db?.takeIf { it.isOpen }?.let { return it }
        withContext(Dispatchers.IO) {
            val target = context.getDatabasePath(DB_NAME)
            if (!target.exists() || target.length() < 100_000L) {
                target.parentFile?.mkdirs()
                val tmp = File(target.parentFile, "$DB_NAME.tmp")
                context.assets.open(ASSET_NAME).use { assetStream ->
                    tmp.outputStream().use { out ->
                        assetStream.copyTo(out, bufferSize = 64 * 1024)
                    }
                }
                if (target.exists()) target.delete()
                tmp.renameTo(target)
            }
            SQLiteDatabase.openDatabase(target.absolutePath, null, SQLiteDatabase.OPEN_READONLY).also {
                db = it
            }
        }
    }

    suspend fun totalCount(): Int = withContext(Dispatchers.IO) {
        val database = ensureReady()
        database.rawQuery("SELECT COUNT(*) FROM puzzles", null).use { c ->
            if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    suspend fun queryRandomPuzzle(
        filter: PuzzleFilter,
        excludeIds: Set<String> = emptySet()
    ): Puzzle? = withContext(Dispatchers.IO) {
        val database = ensureReady()
        val requiredMask = PuzzleMotif.maskFor(filter.motifs)
        val args = mutableListOf(
            filter.minRating.coerceIn(400, 3500).toString(),
            filter.maxRating.coerceIn(400, 3500).toString()
        )
        val sql = buildString {
            append("SELECT id, fen, moves, rating, themes, theme_mask FROM puzzles ")
            append("WHERE rating BETWEEN ? AND ? ")
            if (requiredMask != 0) {
                append("AND (theme_mask & ?) = ? ")
                args.add(requiredMask.toString())
                args.add(requiredMask.toString())
            }
            append("ORDER BY RANDOM() LIMIT 25")
        }
        database.rawQuery(sql, args.toTypedArray()).use { cursor ->
            var fallback: Puzzle? = null
            while (cursor.moveToNext()) {
                val p = Puzzle(
                    id = cursor.getString(0),
                    fen = cursor.getString(1),
                    movesUci = cursor.getString(2).split(' ').filter { it.isNotBlank() },
                    rating = cursor.getInt(3),
                    themes = cursor.getString(4).split(' ').filter { it.isNotBlank() },
                    themeMask = cursor.getInt(5)
                )
                if (fallback == null) fallback = p
                if (p.id !in excludeIds) return@withContext p
            }
            fallback
        }
    }

    companion object {
        const val DB_NAME = "puzzles_v1.db"
        const val ASSET_NAME = "puzzles.db"

        /** Standard Elo rating update (K = 24). */
        fun computeEloDelta(userRating: Int, puzzleRating: Int, solved: Boolean): Int {
            val expected = 1.0 / (1.0 + 10.0.pow((puzzleRating - userRating) / 400.0))
            val actual = if (solved) 1.0 else 0.0
            return (24.0 * (actual - expected)).roundToInt()
        }
    }
}
