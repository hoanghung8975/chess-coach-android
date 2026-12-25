package com.chesscoach.core.chess

import kotlin.math.abs

object PgnCodec {
    private val headerRegex = Regex("""^\s*\[([A-Za-z0-9_]+)\s+"((?:\\.|[^"\\])*)"\]\s*$""")
    private val evalRegex = Regex("""\[%eval\s+([#]?[+-]?\d+(?:\.\d+)?)\]""")
    private val clkRegex = Regex("""\[%clk\s+(\d+):(\d+):(\d+(?:\.\d+)?)\]""")
    private val resultTokens = setOf("1-0", "0-1", "1/2-1/2", "*")

    fun parseSingle(pgn: String): Result<GameTree> = runCatching {
        val trimmed = pgn.trim()
        require(trimmed.isNotEmpty()) { "PGN is empty" }
        val (headers, moveText) = splitHeadersAndMoves(trimmed)
        parseGameBody(headers, moveText)
    }

    fun parseMany(pgn: String): List<GameTree> {
        val normalized = pgn.replace("\r\n", "\n").trim()
        if (normalized.isEmpty()) return emptyList()
        val games = mutableListOf<GameTree>()
        val chunks = splitIntoGames(normalized)
        for (chunk in chunks) {
            parseSingle(chunk).getOrNull()?.let { games.add(it) }
        }
        return games
    }

    private fun splitIntoGames(text: String): List<String> {
        val lines = text.lines()
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var sawMoves = false
        for (line in lines) {
            val isHeader = headerRegex.matches(line)
            if (isHeader && sawMoves && current.isNotBlank()) {
                result.add(current.toString().trim())
                current.clear()
                sawMoves = false
            }
            if (!isHeader && line.isNotBlank()) {
                sawMoves = true
            }
            current.appendLine(line)
        }
        if (current.isNotBlank()) result.add(current.toString().trim())
        return result
    }

    private fun splitHeadersAndMoves(pgn: String): Pair<MutableMap<String, String>, String> {
        val headers = linkedMapOf<String, String>()
        val moveBuilder = StringBuilder()
        var inHeaders = true
        for (rawLine in pgn.replace("\r\n", "\n").lines()) {
            val line = rawLine.trim()
            if (inHeaders) {
                val m = headerRegex.matchEntire(line)
                if (m != null) {
                    headers[m.groupValues[1]] = m.groupValues[2].replace("""\"""", "\"")
                    continue
                } else if (line.isEmpty()) {
                    continue
                } else {
                    inHeaders = false
                }
            }
            moveBuilder.append(rawLine).append('\n')
        }
        return headers to moveBuilder.toString()
    }

    private fun parseGameBody(headers: MutableMap<String, String>, moveText: String): GameTree {
        val variantStr = headers["Variant"]?.lowercase()
        val variant = if (variantStr != null && (variantStr.contains("960") || variantStr.contains("fischer"))) {
            Variant.CHESS960
        } else {
            Variant.STANDARD
        }
        val fen = headers["FEN"]
        val startPos = if (!fen.isNullOrBlank()) {
            FenCodec.parse(fen, variant)
        } else {
            Position.initial()
        }

        val tree = GameTree(headers, startPos)
        val tokens = tokenizeMoves(moveText)
        if (tokens.isEmpty() && headers.isEmpty()) {
            throw IllegalArgumentException("No moves or headers found in PGN")
        }

        val stack = ArrayDeque<MoveNode>()
        var current: MoveNode = tree.rootNode
        var lastMoved: MoveNode? = null

        for (tok in tokens) {
            when (tok) {
                is Token.OpenParen -> {
                    stack.addLast(current)
                    current = current.parent ?: tree.rootNode
                }
                is Token.CloseParen -> {
                    if (stack.isEmpty()) throw IllegalArgumentException("Unmatched ')' in PGN")
                    current = stack.removeLast()
                }
                is Token.Comment -> {
                    val target = lastMoved ?: current
                    parseInlineTags(tok.text, target)
                    val cleanComment = tok.text.trim()
                    target.comment = if (target.comment.isNullOrBlank()) cleanComment else "${target.comment} $cleanComment"
                }
                is Token.Nag -> {
                    val target = lastMoved ?: current
                    target.nags.add(tok.value)
                }
                is Token.ResultToken -> {
                    if (!headers.containsKey("Result")) {
                        headers["Result"] = tok.value
                    }
                }
                is Token.SanToken -> {
                    val move = SanCodec.parseSan(current.positionAfter, tok.san)
                    val node = tree.addMove(current, move)
                    // Inline ! / ? annotations translated to NAGs
                    val excl = tok.san.count { it == '!' }
                    val quest = tok.san.count { it == '?' }
                    when {
                        excl >= 2 -> node.nags.add(3)
                        quest >= 2 -> node.nags.add(4)
                        excl == 1 && quest == 1 -> node.nags.add(5)
                        excl == 1 -> node.nags.add(1)
                        quest == 1 -> node.nags.add(2)
                    }
                    current = node
                    lastMoved = node
                }
            }
        }
        if (stack.isNotEmpty()) {
            throw IllegalArgumentException("Unclosed '(' variation in PGN")
        }
        return tree
    }

    private fun parseInlineTags(comment: String, node: MoveNode) {
        evalRegex.find(comment)?.groupValues?.getOrNull(1)?.let { evalStr ->
            if (evalStr.startsWith("#")) {
                node.evalMate = evalStr.substring(1).toIntOrNull()
            } else {
                evalStr.toDoubleOrNull()?.let { d -> node.evalCp = (d * 100.0).toInt() }
            }
        }
        clkRegex.find(comment)?.let { m ->
            val h = m.groupValues[1].toDoubleOrNull() ?: 0.0
            val min = m.groupValues[2].toDoubleOrNull() ?: 0.0
            val sec = m.groupValues[3].toDoubleOrNull() ?: 0.0
            node.clockSeconds = h * 3600.0 + min * 60.0 + sec
        }
    }

    private sealed interface Token {
        data object OpenParen : Token
        data object CloseParen : Token
        data class Comment(val text: String) : Token
        data class Nag(val value: Int) : Token
        data class ResultToken(val value: String) : Token
        data class SanToken(val san: String) : Token
    }

    private fun tokenizeMoves(text: String): List<Token> {
        val tokens = mutableListOf<Token>()
        var i = 0
        val n = text.length
        while (i < n) {
            val c = text[i]
            when {
                c.isWhitespace() -> i++
                c == ';' -> {
                    while (i < n && text[i] != '\n') i++
                }
                c == '{' -> {
                    val start = i + 1
                    val end = text.indexOf('}', start)
                    if (end < 0) throw IllegalArgumentException("Unterminated '{' comment in PGN")
                    tokens.add(Token.Comment(text.substring(start, end)))
                    i = end + 1
                }
                c == '(' -> {
                    tokens.add(Token.OpenParen)
                    i++
                }
                c == ')' -> {
                    tokens.add(Token.CloseParen)
                    i++
                }
                c == '$' -> {
                    val start = i + 1
                    var j = start
                    while (j < n && text[j].isDigit()) j++
                    val num = text.substring(start, j).toIntOrNull()
                    if (num != null) tokens.add(Token.Nag(num))
                    i = j
                }
                else -> {
                    val start = i
                    while (i < n && !text[i].isWhitespace() && text[i] !in "{}()$") i++
                    val raw = text.substring(start, i)
                    when {
                        raw in resultTokens -> tokens.add(Token.ResultToken(raw))
                        raw.matches(Regex("""^\d+\.+$""")) -> Unit // Move number token like "1." or "12..."
                        else -> {
                            // Strip glued move number prefix such as "1.e4" or "12...Nf6"
                            val stripped = raw.replace(Regex("""^\d+\.+"""), "")
                            if (stripped.isNotEmpty() && stripped !in resultTokens) {
                                tokens.add(Token.SanToken(stripped))
                            } else if (stripped in resultTokens) {
                                tokens.add(Token.ResultToken(stripped))
                            }
                        }
                    }
                }
            }
        }
        return tokens
    }

    fun export(tree: GameTree, includeAnnotations: Boolean = true): String {
        val sb = StringBuilder()
        val headers = linkedMapOf<String, String>()
        headers["Event"] = tree.headers["Event"] ?: "ChessCoach Game"
        headers["Site"] = tree.headers["Site"] ?: "Local"
        headers["Date"] = tree.headers["Date"] ?: "????.??.??"
        headers["Round"] = tree.headers["Round"] ?: "?"
        headers["White"] = tree.headers["White"] ?: "White"
        headers["Black"] = tree.headers["Black"] ?: "Black"
        headers["Result"] = tree.headers["Result"] ?: "*"

        if (tree.rootPosition.variant == Variant.CHESS960) {
            headers["Variant"] = "Chess960"
        }
        val initialFen = FenCodec.toFen(tree.rootPosition)
        if (initialFen != Position.INITIAL_FEN) {
            headers["SetUp"] = "1"
            headers["FEN"] = initialFen
        }
        for ((k, v) in tree.headers) {
            if (!headers.containsKey(k)) headers[k] = v
        }

        for ((k, v) in headers) {
            sb.append('[').append(k).append(" \"").append(v.replace("\"", "\\\"")).append("\"]\n")
        }
        sb.append('\n')

        val body = StringBuilder()
        writeBranch(body, tree.rootNode, includeAnnotations, forceMoveNumber = true)
        val result = headers["Result"] ?: "*"
        if (body.isNotEmpty()) body.append(' ')
        body.append(result)
        sb.append(body.toString().trim())
        sb.append('\n')
        return sb.toString()
    }

    private fun writeBranch(
        sb: StringBuilder,
        parent: MoveNode,
        includeAnnotations: Boolean,
        forceMoveNumber: Boolean
    ) {
        var curParent = parent
        var needNum = forceMoveNumber
        while (curParent.children.isNotEmpty()) {
            val main = curParent.children[0]
            writeMoveNode(sb, curParent.positionAfter, main, includeAnnotations, needNum)
            needNum = false

            if (includeAnnotations && curParent.children.size > 1) {
                for (i in 1 until curParent.children.size) {
                    val alt = curParent.children[i]
                    sb.append(" (")
                    val altSb = StringBuilder()
                    writeMoveNode(altSb, curParent.positionAfter, alt, includeAnnotations = true, forceMoveNumber = true)
                    writeBranch(altSb, alt, includeAnnotations = true, forceMoveNumber = false)
                    sb.append(altSb.toString().trim())
                    sb.append(')')
                }
                needNum = true
            }
            curParent = main
        }
    }

    private fun writeMoveNode(
        sb: StringBuilder,
        posBefore: Position,
        node: MoveNode,
        includeAnnotations: Boolean,
        forceMoveNumber: Boolean
    ) {
        if (sb.isNotEmpty()) sb.append(' ')
        if (posBefore.sideToMove == Color.WHITE) {
            sb.append(posBefore.fullMoveNumber).append(". ")
        } else if (forceMoveNumber) {
            sb.append(posBefore.fullMoveNumber).append("... ")
        }
        sb.append(node.san ?: "")

        if (includeAnnotations) {
            for (nag in node.nags.distinct()) {
                sb.append(" $").append(nag)
            }
            val commentParts = mutableListOf<String>()
            val existingComment = node.comment?.trim().orEmpty()
            val hasEvalInComment = evalRegex.containsMatchIn(existingComment)
            if (!hasEvalInComment) {
                if (node.evalMate != null) {
                    commentParts.add("[%eval #${node.evalMate}]")
                } else if (node.evalCp != null) {
                    val pawns = node.evalCp!! / 100.0
                    val formatted = String.format(java.util.Locale.US, "%.2f", pawns)
                    commentParts.add("[%eval $formatted]")
                }
            }
            if (existingComment.isNotEmpty()) {
                commentParts.add(existingComment)
            }
            if (commentParts.isNotEmpty()) {
                sb.append(" {").append(commentParts.joinToString(" ")).append('}')
            }
        }
    }
}
