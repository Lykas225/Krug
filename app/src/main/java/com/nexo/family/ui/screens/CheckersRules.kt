package com.nexo.family.ui.screens

/**
 * Rules for the app's short-king draughts variant.
 * Men move and capture forward only; kings move and capture one diagonal square.
 */
internal fun initialCheckersBoard(): List<String?> = List(64) { index ->
    val row = index / 8
    val col = index % 8
    when {
        (row + col) % 2 == 0 -> null
        row in 0..2 -> "b"
        row in 5..7 -> "r"
        else -> null
    }
}

internal fun checkerCaptureMoves(board: List<String?>, from: Int): List<Int> {
    val piece = board.getOrNull(from) ?: return emptyList()
    val side = piece.lowercase()
    val king = piece != side
    val row = from / 8
    val col = from % 8
    val directions = if (king) listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1)
        else if (side == "r") listOf(-1 to -1, -1 to 1) else listOf(1 to -1, 1 to 1)

    return directions.mapNotNull { (dr, dc) ->
        val middleRow = row + dr
        val middleCol = col + dc
        val landingRow = row + dr * 2
        val landingCol = col + dc * 2
        if (landingRow !in 0..7 || landingCol !in 0..7 || middleRow !in 0..7 || middleCol !in 0..7) {
            null
        } else {
            val middle = board[middleRow * 8 + middleCol]
            val landing = landingRow * 8 + landingCol
            if (middle != null && middle.lowercase() != side && board[landing] == null) landing else null
        }
    }
}

internal fun checkerMoves(board: List<String?>, from: Int): List<Int> {
    val piece = board.getOrNull(from) ?: return emptyList()
    val side = piece.lowercase()
    val king = piece != side
    val row = from / 8
    val col = from % 8
    val hasCapture = board.indices.any { i ->
        val candidate = board[i]
        candidate != null && candidate.lowercase() == side && checkerCaptureMoves(board, i).isNotEmpty()
    }
    val captures = checkerCaptureMoves(board, from)
    if (hasCapture) return captures

    val directions = if (king) listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1)
        else if (side == "r") listOf(-1 to -1, -1 to 1) else listOf(1 to -1, 1 to 1)
    return directions.mapNotNull { (dr, dc) ->
        val targetRow = row + dr
        val targetCol = col + dc
        if (targetRow in 0..7 && targetCol in 0..7 && board[targetRow * 8 + targetCol] == null) {
            targetRow * 8 + targetCol
        } else {
            null
        }
    }
}

internal fun hasCheckerMove(board: List<String?>, side: String): Boolean =
    board.indices.any { index ->
        board[index]?.lowercase() == side && checkerMoves(board, index).isNotEmpty()
    }
