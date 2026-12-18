package com.nexo.family.ui.screens

/**
 * Chooses the computer's move for a local tic-tac-toe game.
 * The computer plays O and uses minimax, so it never misses an immediate win or block.
 */
internal fun bestTicTacToeMove(cells: List<String>): Int? {
    if (cells.size != 9 || cells.none { it.isEmpty() }) return null

    val lines = listOf(
        listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8),
        listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8),
        listOf(0, 4, 8), listOf(2, 4, 6)
    )

    fun winner(board: List<String>): String? = lines.firstNotNullOfOrNull { line ->
        val mark = board[line[0]]
        mark.takeIf { it.isNotEmpty() && line.all { index -> board[index] == mark } }
    }
    if (winner(cells) != null) return null

    fun minimax(board: List<String>, turn: String, depth: Int): Int {
        when (winner(board)) {
            "X" -> return 10 - depth
            "O" -> return depth - 10
        }
        val emptyCells = board.indices.filter { board[it].isEmpty() }
        if (emptyCells.isEmpty()) return 0

        if (turn == "O") {
            var best = Int.MAX_VALUE
            for (index in emptyCells) {
                val next = board.toMutableList().also { it[index] = "O" }
                best = minOf(best, minimax(next, "X", depth + 1))
            }
            return best
        }

        var best = Int.MIN_VALUE
        for (index in emptyCells) {
            val next = board.toMutableList().also { it[index] = "X" }
            best = maxOf(best, minimax(next, "O", depth + 1))
        }
        return best
    }

    return cells.indices
        .filter { cells[it].isEmpty() }
        .minByOrNull { index ->
            val next = cells.toMutableList().also { it[index] = "O" }
            minimax(next, "X", 0)
        }
}
