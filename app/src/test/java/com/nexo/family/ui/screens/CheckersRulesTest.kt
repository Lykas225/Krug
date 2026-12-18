package com.nexo.family.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CheckersRulesTest {
    private fun emptyBoard(): MutableList<String?> = MutableList(64) { null }

    @Test
    fun initialBoardHasTwelvePiecesPerSide() {
        val board = initialCheckersBoard()
        assertEquals(12, board.count { it == "r" })
        assertEquals(12, board.count { it == "b" })
        assertEquals(24, board.count { it != null })
    }

    @Test
    fun regularMenMoveForwardOnly() {
        val board = emptyBoard().apply {
            this[44] = "r" // red man at row 5, column 4
            this[19] = "b" // blue man at row 2, column 3
        }

        assertEquals(listOf(35, 37), checkerMoves(board, 44))
        assertEquals(listOf(26, 28), checkerMoves(board, 19))
    }

    @Test
    fun regularMenCaptureForwardOnly() {
        val board = emptyBoard().apply {
            this[26] = "r"
            this[33] = "b" // behind the red man; a backward capture is not allowed
        }

        assertTrue(checkerCaptureMoves(board, 26).isEmpty())

        board[17] = "b" // forward-left capture becomes available
        assertEquals(listOf(8), checkerCaptureMoves(board, 26))
    }

    @Test
    fun aCaptureIsMandatoryForEveryManOfThatSide() {
        val board = emptyBoard().apply {
            this[44] = "r"
            this[35] = "b"
            this[48] = "r" // this man has a simple move, but another red man can capture
        }

        assertEquals(listOf(26), checkerMoves(board, 44))
        assertTrue(checkerMoves(board, 48).isEmpty())
    }

    @Test
    fun kingMovesOneSquareInAllFourDiagonalDirections() {
        val board = emptyBoard().apply { this[27] = "R" }

        assertEquals(listOf(18, 20, 34, 36), checkerMoves(board, 27).sorted())
    }

    @Test
    fun kingCanCaptureInAllFourDiagonalDirections() {
        val board = emptyBoard().apply {
            this[27] = "R"
            this[18] = "b"
            this[20] = "b"
            this[34] = "b"
            this[36] = "b"
        }

        assertEquals(listOf(9, 13, 41, 45), checkerCaptureMoves(board, 27).sorted())
        assertEquals(listOf(9, 13, 41, 45), checkerMoves(board, 27).sorted())
    }

    @Test
    fun promotionDuringCaptureAllowsKingToContinueTheSameTurn() {
        val board = emptyBoard().apply {
            this[17] = "r"
            this[10] = "b"
            this[12] = "b"
        }

        val firstLanding = checkerCaptureMoves(board, 17).single()
        assertEquals(3, firstLanding)

        val afterFirstCapture = board.toMutableList().apply {
            this[firstLanding] = "R"
            this[17] = null
            this[10] = null
        }
        assertEquals(listOf(21), checkerCaptureMoves(afterFirstCapture, firstLanding))
    }

    @Test
    fun ownPiecesCannotBeCapturedAndBlockedLandingsAreRejected() {
        val board = emptyBoard().apply {
            this[44] = "r"
            this[35] = "R"
        }

        assertTrue(checkerCaptureMoves(board, 44).isEmpty())

        board[35] = "b"
        board[26] = "r"
        assertTrue(checkerCaptureMoves(board, 44).isEmpty())
    }

    @Test
    fun computerCompletesMandatoryMultiCaptureBeforeReturningTurn() {
        val board = emptyBoard().apply {
            this[17] = "b"
            this[26] = "r"
            this[44] = "r"
        }

        val result = chooseCheckersComputerTurn(board)

        assertEquals("b", result[53])
        assertEquals(0, result.count { it == "r" })
        assertEquals(1, result.count { it?.lowercase() == "b" })
    }

    @Test
    fun computerPromotesBluePieceWhenItReachesLastRow() {
        val board = emptyBoard().apply { this[49] = "b" }

        val result = chooseCheckersComputerTurn(board)

        assertTrue(result.any { it == "B" })
    }

    @Test
    fun sideWithoutAnyLegalMoveIsDetected() {
        val board = emptyBoard().apply {
            this[1] = "r"
            this[62] = "b"
        }

        assertFalse(hasCheckerMove(board, "r"))
        assertFalse(hasCheckerMove(board, "b"))
    }
}
