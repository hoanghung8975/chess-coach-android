package com.chesscoach.core.chess

class MoveNode(
    val id: Long,
    val ply: Int,
    val move: Move?,
    val san: String?,
    val positionAfter: Position,
    var comment: String? = null,
    val nags: MutableList<Int> = mutableListOf(),
    var evalCp: Int? = null,
    var evalMate: Int? = null,
    var clockSeconds: Double? = null,
    val parent: MoveNode? = null,
    val children: MutableList<MoveNode> = mutableListOf()
) {
    val isRoot: Boolean get() = parent == null
    val mainChild: MoveNode? get() = children.firstOrNull()
}

class GameTree(
    val headers: MutableMap<String, String> = linkedMapOf(),
    val rootPosition: Position = Position.initial()
) {
    private var nextId = 1L
    val rootNode: MoveNode = MoveNode(
        id = 0L,
        ply = 0,
        move = null,
        san = null,
        positionAfter = rootPosition
    )

    fun addMove(parent: MoveNode, move: Move, comment: String? = null): MoveNode {
        // Reuse existing identical branch if already present.
        val existing = parent.children.firstOrNull { it.move == move }
        if (existing != null) {
            if (!comment.isNullOrBlank()) existing.comment = comment
            return existing
        }
        val san = SanCodec.toSan(parent.positionAfter, move)
        val after = MoveGenerator.applyMove(parent.positionAfter, move)
        val node = MoveNode(
            id = nextId++,
            ply = parent.ply + 1,
            move = move,
            san = san,
            positionAfter = after,
            comment = comment,
            parent = parent
        )
        parent.children.add(node)
        return node
    }

    fun promoteVariation(node: MoveNode) {
        val parent = node.parent ?: return
        val idx = parent.children.indexOf(node)
        if (idx > 0) {
            parent.children.removeAt(idx)
            parent.children.add(0, node)
        }
    }

    fun deleteVariation(node: MoveNode): MoveNode? {
        val parent = node.parent ?: return null
        parent.children.remove(node)
        return parent
    }

    fun mainlineNodes(): List<MoveNode> {
        val list = mutableListOf<MoveNode>()
        var cur = rootNode.mainChild
        while (cur != null) {
            list.add(cur)
            cur = cur.mainChild
        }
        return list
    }

    fun pathTo(target: MoveNode): List<MoveNode> {
        val stack = ArrayDeque<MoveNode>()
        var cur: MoveNode? = target
        while (cur != null && !cur.isRoot) {
            stack.addFirst(cur)
            cur = cur.parent
        }
        return stack.toList()
    }

    fun hashHistoryTo(target: MoveNode): List<Long> {
        val history = mutableListOf(rootPosition.zobristHash)
        for (node in pathTo(target)) {
            history.add(node.positionAfter.zobristHash)
        }
        return history
    }

    fun findNodeById(id: Long): MoveNode? {
        fun dfs(node: MoveNode): MoveNode? {
            if (node.id == id) return node
            for (c in node.children) {
                dfs(c)?.let { return it }
            }
            return null
        }
        return dfs(rootNode)
    }

    companion object {
        fun fromUciMoves(
            uciMoves: List<String>,
            startPosition: Position = Position.initial(),
            headers: Map<String, String> = emptyMap()
        ): GameTree {
            val tree = GameTree(headers.toMutableMap(), startPosition)
            var cur = tree.rootNode
            for (uci in uciMoves) {
                val mv = MoveGenerator.fromUci(cur.positionAfter, uci) ?: break
                cur = tree.addMove(cur, mv)
            }
            return tree
        }
    }
}
