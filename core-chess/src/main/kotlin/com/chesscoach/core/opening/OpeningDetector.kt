package com.chesscoach.core.opening

import com.chesscoach.core.chess.MoveGenerator
import com.chesscoach.core.chess.MoveNode
import com.chesscoach.core.chess.Position
import com.chesscoach.core.chess.SanCodec
import kotlinx.serialization.Serializable

@Serializable
data class EcoEntry(
    val eco: String,
    val name: String,
    val pgn: String
)

class OpeningDetector private constructor(
    private val fenIndex: Map<String, EcoEntry>,
    private val uciIndex: Map<String, EcoEntry>
) {
    fun detect(nodes: List<MoveNode>): EcoEntry? {
        var best: EcoEntry? = null
        val uciBuilder = StringBuilder()
        for ((idx, node) in nodes.withIndex()) {
            if (idx > 0) uciBuilder.append(' ')
            node.move?.let { uciBuilder.append(MoveGenerator.toUci(it, node.positionAfter.variant)) }
            val uciMatch = uciIndex[uciBuilder.toString()]
            if (uciMatch != null) {
                best = uciMatch
            } else {
                val fenMatch = fenIndex[node.positionAfter.normalizedFenKey()]
                if (fenMatch != null) best = fenMatch
            }
            if (idx >= 32) break
        }
        return best
    }

    fun detectByUci(uciMoves: List<String>): EcoEntry? {
        var pos = Position.initial()
        var best: EcoEntry? = null
        val prefix = StringBuilder()
        for ((idx, uci) in uciMoves.withIndex()) {
            val move = MoveGenerator.fromUci(pos, uci) ?: break
            pos = MoveGenerator.applyMove(pos, move)
            if (idx > 0) prefix.append(' ')
            prefix.append(MoveGenerator.toUci(move, pos.variant))
            val match = uciIndex[prefix.toString()] ?: fenIndex[pos.normalizedFenKey()]
            if (match != null) best = match
        }
        return best
    }

    fun isBookPosition(pos: Position): Boolean = fenIndex.containsKey(pos.normalizedFenKey())

    companion object {
        fun fromEntries(entries: List<EcoEntry>): OpeningDetector {
            val fenMap = HashMap<String, EcoEntry>(entries.size * 2)
            val uciMap = HashMap<String, EcoEntry>(entries.size * 2)
            for (entry in entries) {
                var pos = Position.initial()
                val uciMoves = mutableListOf<String>()
                val tokens = entry.pgn
                    .replace(Regex("""\d+\.+"""), " ")
                    .split(Regex("\\s+"))
                    .filter { it.isNotBlank() && it !in setOf("1-0", "0-1", "1/2-1/2", "*") }
                var valid = true
                for (tok in tokens) {
                    val mv = runCatching { SanCodec.parseSan(pos, tok) }.getOrNull()
                    if (mv == null) {
                        valid = false
                        break
                    }
                    uciMoves.add(MoveGenerator.toUci(mv, pos.variant))
                    pos = MoveGenerator.applyMove(pos, mv)
                }
                if (valid && uciMoves.isNotEmpty()) {
                    val uciKey = uciMoves.joinToString(" ")
                    uciMap.putIfAbsent(uciKey, entry)
                    fenMap.putIfAbsent(pos.normalizedFenKey(), entry)
                }
            }
            return OpeningDetector(fenMap, uciMap)
        }
    }
}
