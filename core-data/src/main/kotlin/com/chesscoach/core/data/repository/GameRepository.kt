package com.chesscoach.core.data.repository

import com.chesscoach.core.chess.GameTree
import com.chesscoach.core.chess.PgnCodec
import com.chesscoach.core.chess.Position
import com.chesscoach.core.data.content.ContentRepository
import com.chesscoach.core.data.db.FsrsCardEntity
import com.chesscoach.core.data.db.FsrsDao
import com.chesscoach.core.data.db.GameDao
import com.chesscoach.core.data.db.GameEntity
import com.chesscoach.core.data.db.GamePositionEntity
import com.chesscoach.core.data.db.GamePositionMatch
import com.chesscoach.core.data.db.GameReviewDao
import com.chesscoach.core.data.db.GameReviewEntity
import com.chesscoach.core.data.db.OpeningStatsRow
import com.chesscoach.core.fsrs.FsrsState
import com.chesscoach.core.review.GameReviewReport
import com.chesscoach.core.review.MoveEvaluation
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate

class GameRepository(
    private val gameDao: GameDao,
    private val reviewDao: GameReviewDao,
    private val fsrsDao: FsrsDao,
    private val contentRepository: ContentRepository
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun observeAllGames(): Flow<List<GameEntity>> = gameDao.observeAll()

    fun searchGames(query: String): Flow<List<GameEntity>> =
        if (query.isBlank()) gameDao.observeAll() else gameDao.search(query.trim())

    suspend fun getGameById(id: Long): GameEntity? = gameDao.getById(id)

    suspend fun deleteGame(id: Long) = gameDao.deleteById(id)

    suspend fun saveGame(
        tree: GameTree,
        source: String,
        timeControl: String? = null
    ): Long {
        val mainNodes = tree.mainlineNodes()
        val detector = runCatching { contentRepository.openingDetector() }.getOrNull()
        val ecoMatch = if (tree.rootPosition.variant == com.chesscoach.core.chess.Variant.STANDARD) {
            detector?.detect(mainNodes)
        } else null

        val pgn = PgnCodec.export(tree, includeAnnotations = true)
        val todayStr = LocalDate.now().toString().replace('-', '.')
        val entity = GameEntity(
            white = tree.headers["White"] ?: "White",
            black = tree.headers["Black"] ?: "Black",
            result = tree.headers["Result"] ?: "*",
            date = tree.headers["Date"] ?: todayStr,
            eco = ecoMatch?.eco ?: tree.headers["ECO"],
            openingName = ecoMatch?.name ?: tree.headers["Opening"],
            variant = tree.rootPosition.variant.name,
            timeControl = timeControl ?: tree.headers["TimeControl"],
            pgn = pgn,
            annotatedPgn = null,
            whiteAccuracy = null,
            blackAccuracy = null,
            whiteEstElo = null,
            blackEstElo = null,
            source = source,
            createdAt = System.currentTimeMillis()
        )

        val gameId = gameDao.insert(entity)

        // Index initial position + every mainline ply for fast Zobrist FEN search & opening stats.
        val posEntities = ArrayList<GamePositionEntity>(mainNodes.size + 1)
        posEntities.add(
            GamePositionEntity(
                gameId = gameId,
                ply = 0,
                positionHash = tree.rootPosition.zobristHash,
                normalizedFen = tree.rootPosition.normalizedFenKey(),
                whiteMove = tree.rootPosition.sideToMove == com.chesscoach.core.chess.Color.WHITE
            )
        )
        for (node in mainNodes) {
            posEntities.add(
                GamePositionEntity(
                    gameId = gameId,
                    ply = node.ply,
                    positionHash = node.positionAfter.zobristHash,
                    normalizedFen = node.positionAfter.normalizedFenKey(),
                    whiteMove = node.positionAfter.sideToMove == com.chesscoach.core.chess.Color.WHITE
                )
            )
        }
        gameDao.insertPositions(posEntities)
        return gameId
    }

    suspend fun findGamesByPosition(position: Position): List<GamePositionMatch> =
        gameDao.findGamesByPositionHash(position.zobristHash, position.normalizedFenKey())

    suspend fun openingStatsForPosition(position: Position): OpeningStatsRow =
        gameDao.getOpeningStatsForPosition(position.zobristHash, position.normalizedFenKey())
            ?: OpeningStatsRow(0, 0, 0, 0)

    suspend fun getSavedReview(gameId: Long): GameReviewReport? {
        val row = reviewDao.getByGameId(gameId) ?: return null
        return runCatching { json.decodeFromString<GameReviewReport>(row.reportJson) }.getOrNull()
    }

    suspend fun saveReviewProgress(
        gameId: Long,
        depth: Int,
        completedPlies: Int,
        totalPlies: Int,
        report: GameReviewReport,
        originalTree: GameTree
    ) {
        val encoded = json.encodeToString(report)
        reviewDao.upsert(
            GameReviewEntity(
                gameId = gameId,
                depth = depth,
                completedPlies = completedPlies,
                totalPlies = totalPlies,
                reportJson = encoded,
                updatedAt = System.currentTimeMillis()
            )
        )
        if (completedPlies >= totalPlies && totalPlies > 0) {
            // Write annotated PGN with [%eval ...], NAG glyphs, and bilingual comments.
            val main = originalTree.mainlineNodes()
            val evalByPly = report.evaluations.associateBy { it.ply }
            for (node in main) {
                val ev = evalByPly[node.ply] ?: continue
                node.evalCp = ev.evalAfterCp
                node.evalMate = ev.evalAfterMate
                ev.quality.nag?.let { nag ->
                    if (!node.nags.contains(nag)) node.nags.add(nag)
                }
                if (ev.coachExplanationEn.isNotBlank()) {
                    node.comment = ev.coachExplanationEn
                }
            }
            val annotated = PgnCodec.export(originalTree, includeAnnotations = true)
            gameDao.updateReviewSummary(
                id = gameId,
                wAcc = report.whiteAccuracy,
                bAcc = report.blackAccuracy,
                wElo = report.whiteEstElo,
                bElo = report.blackEstElo,
                annotatedPgn = annotated
            )
        }
    }

    suspend fun saveMistakeToFsrs(gameId: Long, ev: MoveEvaluation) {
        val today = LocalDate.now().toEpochDay()
        val card = FsrsCardEntity(
            cardId = "game:$gameId:${ev.ply}",
            sourceType = "GAME_MISTAKE",
            sourceRefId = "$gameId:${ev.ply}",
            fen = ev.fenBefore,
            expectedMovesUci = ev.bestMoveUci,
            titleVi = "Sửa lỗi ván đấu — ${ev.san}",
            titleEn = "Game Mistake — ${ev.san}",
            explanationVi = ev.coachExplanationVi,
            explanationEn = ev.coachExplanationEn,
            stability = 0.0,
            difficulty = 0.0,
            reps = 0,
            lapses = 0,
            state = FsrsState.NEW.name,
            dueEpochDay = today,
            lastReviewEpochDay = today
        )
        fsrsDao.upsert(card)
    }

    suspend fun savePuzzleMissToFsrs(
        puzzleId: String,
        fen: String,
        solutionUci: List<String>,
        themes: List<String>
    ) {
        val today = LocalDate.now().toEpochDay()
        val themeText = themes.take(3).joinToString(", ")
        val card = FsrsCardEntity(
            cardId = "puzzle:$puzzleId",
            sourceType = "PUZZLE_MISS",
            sourceRefId = puzzleId,
            fen = fen,
            expectedMovesUci = solutionUci.joinToString(","),
            titleVi = "Bài tập cần ôn ($themeText)",
            titleEn = "Puzzle Review ($themeText)",
            explanationVi = "Giải lại chuỗi chiến thuật: ${solutionUci.joinToString(" ")}",
            explanationEn = "Replay the tactical sequence: ${solutionUci.joinToString(" ")}",
            stability = 0.0,
            difficulty = 0.0,
            reps = 0,
            lapses = 0,
            state = FsrsState.NEW.name,
            dueEpochDay = today,
            lastReviewEpochDay = today
        )
        fsrsDao.upsert(card)
    }
}
