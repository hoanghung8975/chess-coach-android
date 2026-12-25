package com.chesscoach.core.data.remote

import com.chesscoach.core.chess.GameTree
import com.chesscoach.core.chess.PgnCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

enum class ImportErrorType {
    OFFLINE,
    NOT_FOUND,
    RATE_LIMITED,
    PARSE_ERROR,
    NETWORK_ERROR
}

sealed class ImportResult {
    data class Success(val games: List<GameTree>, val source: String) : ImportResult()
    data class Error(val type: ImportErrorType, val message: String) : ImportResult()
}

@Serializable
private data class ChessComArchivesResponse(val archives: List<String> = emptyList())

@Serializable
private data class ChessComGamesResponse(val games: List<ChessComGameItem> = emptyList())

@Serializable
private data class ChessComGameItem(val pgn: String? = null)

class ExternalImportClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build(),
    private val chessComBaseUrl: String = "https://api.chess.com",
    private val lichessBaseUrl: String = "https://lichess.org"
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchChessComGames(username: String, maxGames: Int = 20): ImportResult = withContext(Dispatchers.IO) {
        val clean = username.trim().lowercase()
        if (clean.isEmpty()) return@withContext ImportResult.Error(ImportErrorType.NOT_FOUND, "Empty username")
        try {
            val archivesReq = Request.Builder()
                .url("$chessComBaseUrl/pub/player/$clean/games/archives")
                .header("User-Agent", "ChessCoachAndroid/1.0")
                .build()
            val archivesBody = client.newCall(archivesReq).execute().use { resp ->
                when {
                    resp.code == 404 -> return@withContext ImportResult.Error(ImportErrorType.NOT_FOUND, "Player not found on Chess.com")
                    resp.code == 429 -> return@withContext ImportResult.Error(ImportErrorType.RATE_LIMITED, "Rate limited by Chess.com")
                    !resp.isSuccessful -> return@withContext ImportResult.Error(ImportErrorType.NETWORK_ERROR, "HTTP ${resp.code}")
                    else -> resp.body?.string().orEmpty()
                }
            }
            val archives = json.decodeFromString<ChessComArchivesResponse>(archivesBody).archives
            if (archives.isEmpty()) {
                return@withContext ImportResult.Success(emptyList(), "Chess.com")
            }

            val collected = mutableListOf<GameTree>()
            for (url in archives.reversed().take(2)) {
                val monthReq = Request.Builder()
                    .url(url)
                    .header("User-Agent", "ChessCoachAndroid/1.0")
                    .build()
                val body = client.newCall(monthReq).execute().use { resp ->
                    if (!resp.isSuccessful) "" else resp.body?.string().orEmpty()
                }
                if (body.isEmpty()) continue
                val parsed = runCatching { json.decodeFromString<ChessComGamesResponse>(body) }.getOrNull() ?: continue
                for (item in parsed.games.reversed()) {
                    val pgn = item.pgn ?: continue
                    PgnCodec.parseSingle(pgn).getOrNull()?.let { collected.add(it) }
                    if (collected.size >= maxGames) break
                }
                if (collected.size >= maxGames) break
            }
            ImportResult.Success(collected, "Chess.com")
        } catch (e: UnknownHostException) {
            ImportResult.Error(ImportErrorType.OFFLINE, e.message ?: "Offline")
        } catch (e: IOException) {
            ImportResult.Error(ImportErrorType.NETWORK_ERROR, e.message ?: "Network error")
        } catch (e: Exception) {
            ImportResult.Error(ImportErrorType.PARSE_ERROR, e.message ?: "Parse error")
        }
    }

    suspend fun fetchLichessGames(username: String, maxGames: Int = 20): ImportResult = withContext(Dispatchers.IO) {
        val clean = username.trim()
        if (clean.isEmpty()) return@withContext ImportResult.Error(ImportErrorType.NOT_FOUND, "Empty username")
        try {
            val req = Request.Builder()
                .url("$lichessBaseUrl/api/games/user/$clean?max=${maxGames.coerceIn(1, 50)}&pgnInJson=false&evals=false&opening=true")
                .header("Accept", "application/x-chess-pgn")
                .header("User-Agent", "ChessCoachAndroid/1.0")
                .build()
            val pgnText = client.newCall(req).execute().use { resp ->
                when {
                    resp.code == 404 -> return@withContext ImportResult.Error(ImportErrorType.NOT_FOUND, "Player not found on Lichess")
                    resp.code == 429 -> return@withContext ImportResult.Error(ImportErrorType.RATE_LIMITED, "Rate limited by Lichess")
                    !resp.isSuccessful -> return@withContext ImportResult.Error(ImportErrorType.NETWORK_ERROR, "HTTP ${resp.code}")
                    else -> resp.body?.string().orEmpty()
                }
            }
            val games = PgnCodec.parseMany(pgnText)
            if (games.isEmpty() && pgnText.isNotBlank()) {
                ImportResult.Error(ImportErrorType.PARSE_ERROR, "Could not parse Lichess PGN")
            } else {
                ImportResult.Success(games, "Lichess")
            }
        } catch (e: UnknownHostException) {
            ImportResult.Error(ImportErrorType.OFFLINE, e.message ?: "Offline")
        } catch (e: IOException) {
            ImportResult.Error(ImportErrorType.NETWORK_ERROR, e.message ?: "Network error")
        } catch (e: Exception) {
            ImportResult.Error(ImportErrorType.PARSE_ERROR, e.message ?: "Parse error")
        }
    }
}
