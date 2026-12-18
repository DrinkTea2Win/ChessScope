package com.drinktea2win.chessscope.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecognizedBoardPositionTest {
    private fun board(
        override: (Int, Int) -> SquareClassification = { _, _ -> SquareClassification.Empty },
        confidence: Double = 1.0
    ) = RecognizedBoardPosition(
        (0..7).flatMap { rank ->
            (0..7).map { file ->
                RecognizedSquare(file, rank, override(file, rank), confidence)
            }
        }
    )

    @Test
    fun encodesAnEmptyBoardAsEightEmptySquaresPerRank() {
        assertEquals("8/8/8/8/8/8/8/8", board().toPlacementFen())
    }

    @Test
    fun encodesPiecesInFenRankOrder() {
        val position = board { file, rank ->
            when {
                rank == 0 && file == 4 -> SquareClassification.Piece(RecognizedPiece.WHITE_KING)
                rank == 7 && file == 4 -> SquareClassification.Piece(RecognizedPiece.BLACK_KING)
                rank == 1 -> SquareClassification.Piece(RecognizedPiece.WHITE_PAWN)
                rank == 6 -> SquareClassification.Piece(RecognizedPiece.BLACK_PAWN)
                else -> SquareClassification.Empty
            }
        }
        assertEquals("4k3/pppppppp/8/8/8/8/PPPPPPPP/4K3", position.toPlacementFen())
    }

    @Test
    fun refusesUnknownOrLowConfidenceSquares() {
        val unknown = board { file, rank ->
            if (file == 3 && rank == 3) SquareClassification.Unknown else SquareClassification.Empty
        }
        assertNull(unknown.toPlacementFen())
        assertNull(board(confidence = 0.84).toPlacementFen())
        assertEquals("8/8/8/8/8/8/8/8", board(confidence = 0.85).toPlacementFen())
    }

    @Test
    fun refusesDuplicateOrIncompleteCoordinates() {
        val squares = board().squares
        try {
            RecognizedBoardPosition(squares.dropLast(1))
            throw AssertionError("Expected incomplete board to be rejected")
        } catch (_: IllegalArgumentException) {
        }
        try {
            RecognizedBoardPosition(squares.dropLast(1) + squares.first())
            throw AssertionError("Expected duplicate square to be rejected")
        } catch (_: IllegalArgumentException) {
        }
    }
    @Test
    fun validatedPlacementRequiresExactlyOneKingPerSide() {
        val kings = board { file, rank ->
            when {
                file == 4 && rank == 0 -> SquareClassification.Piece(RecognizedPiece.WHITE_KING)
                file == 4 && rank == 7 -> SquareClassification.Piece(RecognizedPiece.BLACK_KING)
                else -> SquareClassification.Empty
            }
        }
        assertEquals(
            "4k3/8/8/8/8/8/8/4K3",
            kings.toValidatedPlacementFen()
        )
        assertNull(board().toValidatedPlacementFen())
    }

    @Test
    fun validatedPlacementRejectsTooManyPiecesAndBackRankPawns() {
        val tooManyWhite = board { file, rank ->
            when {
                file == 4 && rank == 0 -> SquareClassification.Piece(RecognizedPiece.WHITE_KING)
                file == 4 && rank == 7 -> SquareClassification.Piece(RecognizedPiece.BLACK_KING)
                rank == 1 -> SquareClassification.Piece(RecognizedPiece.WHITE_QUEEN)
                else -> SquareClassification.Empty
            }
        }
        assertNull(tooManyWhite.toValidatedPlacementFen())

        val backRankPawn = board { file, rank ->
            when {
                file == 4 && rank == 0 -> SquareClassification.Piece(RecognizedPiece.WHITE_KING)
                file == 4 && rank == 7 -> SquareClassification.Piece(RecognizedPiece.BLACK_KING)
                file == 0 && rank == 0 -> SquareClassification.Piece(RecognizedPiece.WHITE_PAWN)
                else -> SquareClassification.Empty
            }
        }
        assertNull(backRankPawn.toValidatedPlacementFen())
    }

    @Test
    fun validatedPlacementStillRejectsUncertainSquares() {
        val position = board { file, rank ->
            when {
                file == 4 && rank == 0 -> SquareClassification.Piece(RecognizedPiece.WHITE_KING)
                file == 4 && rank == 7 -> SquareClassification.Piece(RecognizedPiece.BLACK_KING)
                file == 2 && rank == 3 -> SquareClassification.Unknown
                else -> SquareClassification.Empty
            }
        }
        assertNull(position.toValidatedPlacementFen())
    }

}
