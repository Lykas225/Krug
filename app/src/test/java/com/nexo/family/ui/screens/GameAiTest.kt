package com.nexo.family.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameAiTest {
    @Test
    fun ticTacToeComputerTakesImmediateWin() {
        val board = listOf("O", "O", "", "X", "X", "", "", "", "")
        assertEquals(2, bestTicTacToeMove(board))
    }

    @Test
    fun ticTacToeComputerBlocksImmediateHumanWin() {
        val board = listOf("X", "X", "", "O", "", "", "", "O", "")
        assertEquals(2, bestTicTacToeMove(board))
    }

    @Test
    fun ticTacToeComputerNeverReturnsAnOccupiedCell() {
        val board = listOf("X", "O", "X", "O", "X", "O", "O", "", "X")
        val move = bestTicTacToeMove(board)
        assertTrue(move == null || board[move].isEmpty())
    }
}
