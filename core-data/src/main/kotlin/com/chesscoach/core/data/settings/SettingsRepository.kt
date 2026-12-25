package com.chesscoach.core.data.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "chesscoach_settings")

enum class AppLanguage { VI, EN }
enum class ThemeMode { DARK, LIGHT, SYSTEM }
enum class BoardThemeId { EMERALD, WALNUT, SLATE, OCEAN, TOURNAMENT, MIDNIGHT }
enum class PieceSetId { CLASSIC, NEO, HIGH_CONTRAST }

data class AppSettings(
    val language: AppLanguage = AppLanguage.VI,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val boardTheme: BoardThemeId = BoardThemeId.EMERALD,
    val pieceSet: PieceSetId = PieceSetId.NEO,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val engineDepth: Int = 14,
    val engineThreads: Int = 2,
    val engineHashMb: Int = 32,
    val engineMultiPv: Int = 3,
    val puzzleRating: Int = 1200,
    val puzzleStreak: Int = 0,
    val lastPuzzleEpochDay: Long = 0L,
    val chessnutLastAddress: String? = null,
    val hasSeenOnboarding: Boolean = false
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val BOARD_THEME = stringPreferencesKey("board_theme")
        val PIECE_SET = stringPreferencesKey("piece_set")
        val SOUND = booleanPreferencesKey("sound_enabled")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val DEPTH = intPreferencesKey("engine_depth")
        val THREADS = intPreferencesKey("engine_threads")
        val HASH = intPreferencesKey("engine_hash_mb")
        val MULTIPV = intPreferencesKey("engine_multipv")
        val PUZZLE_RATING = intPreferencesKey("puzzle_rating")
        val PUZZLE_STREAK = intPreferencesKey("puzzle_streak")
        val LAST_PUZZLE_DAY = longPreferencesKey("last_puzzle_day")
        val CHESSNUT_ADDR = stringPreferencesKey("chessnut_last_addr")
        val HAS_SEEN_ONBOARDING = booleanPreferencesKey("has_seen_onboarding")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            language = enumOrDefault(p[Keys.LANGUAGE], AppLanguage.VI),
            themeMode = enumOrDefault(p[Keys.THEME_MODE], ThemeMode.DARK),
            boardTheme = enumOrDefault(p[Keys.BOARD_THEME], BoardThemeId.EMERALD),
            pieceSet = enumOrDefault(p[Keys.PIECE_SET], PieceSetId.NEO),
            soundEnabled = p[Keys.SOUND] ?: true,
            hapticsEnabled = p[Keys.HAPTICS] ?: true,
            engineDepth = (p[Keys.DEPTH] ?: 14).coerceIn(8, 24),
            engineThreads = (p[Keys.THREADS] ?: 2).coerceIn(1, 4),
            engineHashMb = (p[Keys.HASH] ?: 32).coerceIn(16, 128),
            engineMultiPv = (p[Keys.MULTIPV] ?: 3).coerceIn(1, 5),
            puzzleRating = (p[Keys.PUZZLE_RATING] ?: 1200).coerceIn(400, 3200),
            puzzleStreak = (p[Keys.PUZZLE_STREAK] ?: 0).coerceAtLeast(0),
            lastPuzzleEpochDay = p[Keys.LAST_PUZZLE_DAY] ?: 0L,
            chessnutLastAddress = p[Keys.CHESSNUT_ADDR],
            hasSeenOnboarding = p[Keys.HAS_SEEN_ONBOARDING] ?: false
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setBoardTheme(board: BoardThemeId) {
        context.dataStore.edit { it[Keys.BOARD_THEME] = board.name }
    }

    suspend fun setPieceSet(pieces: PieceSetId) {
        context.dataStore.edit { it[Keys.PIECE_SET] = pieces.name }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SOUND] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HAPTICS] = enabled }
    }

    suspend fun setEngineDefaults(depth: Int, threads: Int, hashMb: Int, multiPv: Int) {
        context.dataStore.edit {
            it[Keys.DEPTH] = depth.coerceIn(8, 24)
            it[Keys.THREADS] = threads.coerceIn(1, 4)
            it[Keys.HASH] = hashMb.coerceIn(16, 128)
            it[Keys.MULTIPV] = multiPv.coerceIn(1, 5)
        }
    }

    suspend fun updatePuzzleStats(newRating: Int, solved: Boolean, todayEpochDay: Long) {
        context.dataStore.edit { p ->
            p[Keys.PUZZLE_RATING] = newRating.coerceIn(400, 3200)
            val prevDay = p[Keys.LAST_PUZZLE_DAY] ?: 0L
            val prevStreak = p[Keys.PUZZLE_STREAK] ?: 0
            p[Keys.PUZZLE_STREAK] = if (solved) {
                when {
                    prevDay == todayEpochDay -> prevStreak.coerceAtLeast(1)
                    prevDay == todayEpochDay - 1L -> prevStreak + 1
                    else -> 1
                }
            } else {
                prevStreak
            }
            if (solved) p[Keys.LAST_PUZZLE_DAY] = todayEpochDay
        }
    }

    suspend fun setChessnutLastAddress(address: String?) {
        context.dataStore.edit {
            if (address == null) it.remove(Keys.CHESSNUT_ADDR)
            else it[Keys.CHESSNUT_ADDR] = address
        }
    }

    suspend fun setHasSeenOnboarding(seen: Boolean) {
        context.dataStore.edit { it[Keys.HAS_SEEN_ONBOARDING] = seen }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, default: T): T =
        raw?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: default
}
