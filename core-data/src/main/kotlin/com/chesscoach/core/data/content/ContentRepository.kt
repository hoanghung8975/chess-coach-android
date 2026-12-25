package com.chesscoach.core.data.content

import android.content.Context
import com.chesscoach.core.chess.FenCodec
import com.chesscoach.core.chess.MoveGenerator
import com.chesscoach.core.chess.Position
import com.chesscoach.core.data.db.FsrsCardEntity
import com.chesscoach.core.data.db.FsrsDao
import com.chesscoach.core.fsrs.FsrsState
import com.chesscoach.core.opening.EcoEntry
import com.chesscoach.core.opening.OpeningDetector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.time.LocalDate

class ContentRepository(
    private val context: Context,
    private val fsrsDao: FsrsDao
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()

    @Volatile
    private var ecoEntriesCache: List<EcoEntry>? = null

    @Volatile
    private var detectorCache: OpeningDetector? = null

    @Volatile
    private var guidesCache: List<OpeningGuide>? = null

    @Volatile
    private var trapsCache: List<OpeningTrap>? = null

    @Volatile
    private var lessonsCache: List<Lesson>? = null

    suspend fun ecoEntries(): List<EcoEntry> = mutex.withLock {
        ecoEntriesCache ?: withContext(Dispatchers.IO) {
            val raw = context.assets.open("eco_openings.json").bufferedReader().use { it.readText() }
            json.decodeFromString<List<EcoEntry>>(raw)
        }.also { ecoEntriesCache = it }
    }

    suspend fun openingDetector(): OpeningDetector {
        detectorCache?.let { return it }
        val entries = ecoEntries()
        return mutex.withLock {
            detectorCache ?: withContext(Dispatchers.Default) {
                OpeningDetector.fromEntries(entries)
            }.also { detectorCache = it }
        }
    }

    suspend fun openingGuides(): List<OpeningGuide> = mutex.withLock {
        guidesCache ?: withContext(Dispatchers.IO) {
            val raw = context.assets.open("opening_guides.json").bufferedReader().use { it.readText() }
            json.decodeFromString<List<OpeningGuide>>(raw)
        }.also { guidesCache = it }
    }

    suspend fun openingTraps(): List<OpeningTrap> = mutex.withLock {
        trapsCache ?: withContext(Dispatchers.IO) {
            val raw = context.assets.open("opening_traps.json").bufferedReader().use { it.readText() }
            json.decodeFromString<List<OpeningTrap>>(raw)
        }.also { trapsCache = it }
    }

    suspend fun lessons(): List<Lesson> = mutex.withLock {
        lessonsCache ?: withContext(Dispatchers.IO) {
            val raw = context.assets.open("lessons.json").bufferedReader().use { it.readText() }
            json.decodeFromString<List<Lesson>>(raw)
        }.also { lessonsCache = it }
    }

    suspend fun addOpeningGuideToFsrs(guide: OpeningGuide) {
        val today = LocalDate.now().toEpochDay()
        val cards = mutableListOf<FsrsCardEntity>()
        var pos = Position.initial()
        // Create drill card at key decision points along the opening guide.
        for ((idx, move) in guide.mainLine.withIndex()) {
            if (idx >= 2) {
                cards.add(
                    FsrsCardEntity(
                        cardId = "guide:${guide.id}:$idx",
                        sourceType = "OPENING_GUIDE",
                        sourceRefId = guide.id,
                        fen = FenCodec.toFen(pos),
                        expectedMovesUci = move.uci,
                        titleVi = "${guide.nameVi} — ${move.san}",
                        titleEn = "${guide.nameEn} — ${move.san}",
                        explanationVi = move.noteVi,
                        explanationEn = move.noteEn,
                        stability = 0.0,
                        difficulty = 0.0,
                        reps = 0,
                        lapses = 0,
                        state = FsrsState.NEW.name,
                        dueEpochDay = today,
                        lastReviewEpochDay = today
                    )
                )
            }
            val legal = MoveGenerator.fromUci(pos, move.uci) ?: break
            pos = MoveGenerator.applyMove(pos, legal)
        }
        fsrsDao.insertAllIfAbsent(cards)
    }

    suspend fun addTrapToFsrs(trap: OpeningTrap) {
        val today = LocalDate.now().toEpochDay()
        var pos = Position.initial()
        for (u in trap.setupMovesUci) {
            val m = MoveGenerator.fromUci(pos, u) ?: return
            pos = MoveGenerator.applyMove(pos, m)
        }
        val firstMove = trap.trapMoves.firstOrNull() ?: return
        val card = FsrsCardEntity(
            cardId = "trap:${trap.id}",
            sourceType = "OPENING_TRAP",
            sourceRefId = trap.id,
            fen = FenCodec.toFen(pos),
            expectedMovesUci = firstMove.uci,
            titleVi = trap.nameVi,
            titleEn = trap.nameEn,
            explanationVi = "${firstMove.noteVi} — ${trap.summaryVi}",
            explanationEn = "${firstMove.noteEn} — ${trap.summaryEn}",
            stability = 0.0,
            difficulty = 0.0,
            reps = 0,
            lapses = 0,
            state = FsrsState.NEW.name,
            dueEpochDay = today,
            lastReviewEpochDay = today
        )
        fsrsDao.insertAllIfAbsent(listOf(card))
    }

    /** Seeds initial starter opening & trap FSRS cards on first run if deck is empty. */
    suspend fun seedStarterFsrsIfEmpty() {
        val today = LocalDate.now().toEpochDay()
        val existing = fsrsDao.getDueCards(today + 3650L)
        if (existing.isNotEmpty()) return
        val guides = openingGuides()
        guides.take(2).forEach { addOpeningGuideToFsrs(it) }
        val traps = openingTraps()
        traps.take(3).forEach { addTrapToFsrs(it) }
    }
}
