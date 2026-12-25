package com.chesscoach.core.engine

import kotlinx.coroutines.flow.Flow
import java.io.Closeable

interface UciEngine : Closeable {
    val engineName: String?

    suspend fun start()
    suspend fun configure(config: EngineConfig)
    fun analyze(fen: String, config: EngineConfig): Flow<EngineAnalysis>
    suspend fun evaluatePosition(
        fen: String,
        depth: Int = 14,
        multiPv: Int = 2,
        chess960: Boolean = false,
        threads: Int = 2,
        hashMb: Int = 32
    ): EngineAnalysis

    suspend fun bestMove(
        fen: String,
        config: EngineConfig,
        moveTimeMs: Long? = null
    ): EngineAnalysis

    suspend fun stop()
}
