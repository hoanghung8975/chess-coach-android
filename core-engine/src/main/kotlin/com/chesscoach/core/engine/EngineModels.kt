package com.chesscoach.core.engine

data class EngineConfig(
    val depth: Int = 14,
    val multiPv: Int = 3,
    val threads: Int = 2,
    val hashMb: Int = 32,
    val chess960: Boolean = false,
    val limitStrength: Boolean = false,
    val elo: Int = 1500,
    val skillLevel: Int? = null
)

data class EngineLine(
    val multiPv: Int,
    val depth: Int,
    val scoreCp: Int?,
    val scoreMate: Int?,
    val nodes: Long = 0L,
    val nps: Long = 0L,
    val pvUci: List<String> = emptyList(),
    val isBound: Boolean = false
)

data class EngineAnalysis(
    val generationId: Long,
    val fen: String,
    val depth: Int,
    val lines: List<EngineLine>,
    val bestMoveUci: String? = null,
    val ponderUci: String? = null,
    val isFinished: Boolean = false
)
