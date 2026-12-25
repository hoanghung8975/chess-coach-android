package com.chesscoach.core.engine

sealed interface UciEvent {
    data class IdName(val name: String) : UciEvent
    data object UciOk : UciEvent
    data object ReadyOk : UciEvent
    data class Info(val line: EngineLine) : UciEvent
    data class BestMove(val moveUci: String, val ponderUci: String?) : UciEvent
}

object UciParser {
    fun parseLine(rawLine: String): UciEvent? {
        val line = rawLine.trim()
        if (line.isEmpty()) return null
        return when {
            line == "uciok" -> UciEvent.UciOk
            line == "readyok" -> UciEvent.ReadyOk
            line.startsWith("id name ") -> UciEvent.IdName(line.removePrefix("id name ").trim())
            line.startsWith("bestmove ") -> parseBestMove(line)
            line.startsWith("info ") -> parseInfo(line)
            else -> null
        }
    }

    private fun parseBestMove(line: String): UciEvent.BestMove? {
        val parts = line.split(Regex("\\s+"))
        val move = parts.getOrNull(1) ?: return null
        if (move == "(none)" || move == "0000") return UciEvent.BestMove("", null)
        val ponderIdx = parts.indexOf("ponder")
        val ponder = if (ponderIdx >= 0) parts.getOrNull(ponderIdx + 1) else null
        return UciEvent.BestMove(move, ponder)
    }

    private fun parseInfo(line: String): UciEvent.Info? {
        val parts = line.split(Regex("\\s+"))
        var depth = 0
        var multiPv = 1
        var scoreCp: Int? = null
        var scoreMate: Int? = null
        var nodes = 0L
        var nps = 0L
        var isBound = false
        var pvUci: List<String> = emptyList()

        var i = 1
        while (i < parts.size) {
            when (parts[i]) {
                "depth" -> {
                    depth = parts.getOrNull(++i)?.toIntOrNull() ?: depth
                }
                "multipv" -> {
                    multiPv = parts.getOrNull(++i)?.toIntOrNull() ?: multiPv
                }
                "score" -> {
                    val type = parts.getOrNull(++i)
                    val value = parts.getOrNull(++i)?.toIntOrNull()
                    when (type) {
                        "cp" -> scoreCp = value
                        "mate" -> scoreMate = value
                    }
                    val next = parts.getOrNull(i + 1)
                    if (next == "lowerbound" || next == "upperbound") {
                        isBound = true
                        i++
                    }
                }
                "nodes" -> {
                    nodes = parts.getOrNull(++i)?.toLongOrNull() ?: nodes
                }
                "nps" -> {
                    nps = parts.getOrNull(++i)?.toLongOrNull() ?: nps
                }
                "pv" -> {
                    pvUci = parts.subList(i + 1, parts.size).filter { it.length >= 4 }
                    i = parts.size
                }
                "string" -> return null
            }
            i++
        }

        if (pvUci.isEmpty() && scoreCp == null && scoreMate == null) return null
        return UciEvent.Info(
            EngineLine(
                multiPv = multiPv,
                depth = depth,
                scoreCp = scoreCp,
                scoreMate = scoreMate,
                nodes = nodes,
                nps = nps,
                pvUci = pvUci,
                isBound = isBound
            )
        )
    }
}
