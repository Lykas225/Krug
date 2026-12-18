package com.nexo.family.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ChessPositionKeyTest {
    private fun emptyBoard(): MutableList<String?> = MutableList(64) { null }

    @Test
    fun ignoresEnPassantTargetWhenNoPawnCanCapture() {
        val board = emptyBoard().apply {
            this[4] = "bK"
            this[60] = "wK"
            this[28] = "bP"
        }

        assertEquals(
            chessPositionKey(board, "white", "", null),
            chessPositionKey(board, "white", "", 20)
        )
        assertEquals(
            null,
            chessEffectiveEnPassantTarget(board, "white", "", 20)
        )
    }

    @Test
    fun includesEnPassantTargetWhenLegalCaptureExists() {
        val board = emptyBoard().apply {
            this[4] = "bK"
            this[60] = "wK"
            this[27] = "wP"
            this[28] = "bP"
        }

        assertEquals(20, chessEffectiveEnPassantTarget(board, "white", "", 20))
        assertNotEquals(
            chessPositionKey(board, "white", "", null),
            chessPositionKey(board, "white", "", 20)
        )
    }

    @Test
    fun ignoresEnPassantTargetWhenCaptureWouldExposeOwnKing() {
        val board = emptyBoard().apply {
            this[0] = "bK"
            this[28] = "wK"
            this[29] = "wP"
            this[30] = "bP"
            this[31] = "bR"
        }

        assertEquals(
            null,
            chessEffectiveEnPassantTarget(board, "white", "", 22)
        )
        assertEquals(
            chessPositionKey(board, "white", "", null),
            chessPositionKey(board, "white", "", 22)
        )
    }
}
